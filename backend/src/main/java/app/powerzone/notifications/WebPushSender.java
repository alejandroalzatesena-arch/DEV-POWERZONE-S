package app.powerzone.notifications;

import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Envio de Web Push (RFC 8292 / VAPID) usando unicamente el JDK: firma ES256
 * sobre una clave ECDSA P-256 y POST "tickle" al endpoint del navegador. El
 * service worker descarga luego el contenido desde el centro de notificaciones,
 * por lo que no se requiere cifrado AES-GCM del payload ni librerias externas.
 */
@Component
public class WebPushSender {

    private static final Logger log = LoggerFactory.getLogger(WebPushSender.class);
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    public record PushResult(boolean ok, boolean stale, String detail) {
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final String subject;
    private final ECPrivateKey privateKey;
    private final String publicKeyBase64Url;

    public WebPushSender(
            @Value("${powerzone.notifications.vapid-public-key:}") String configuredPublic,
            @Value("${powerzone.notifications.vapid-private-key:}") String configuredPrivate,
            @Value("${powerzone.notifications.vapid-subject:mailto:notificaciones@powerzone.app}") String subject) {
        this(resolveKeys(configuredPublic, configuredPrivate), subject);
    }

    public WebPushSender(ECPrivateKey privateKey, String publicKeyBase64Url, String subject) {
        this.subject = subject;
        this.privateKey = privateKey;
        this.publicKeyBase64Url = publicKeyBase64Url;
    }

    private record Keys(ECPrivateKey privateKey, String publicKeyBase64Url) {
    }

    private static Keys resolveKeys(String configuredPublic, String configuredPrivate) {
        if (!configuredPublic.isBlank() && !configuredPrivate.isBlank()) {
            try {
                KeyFactory factory = KeyFactory.getInstance("EC");
                return new Keys((ECPrivateKey) factory.generatePrivate(
                        new PKCS8EncodedKeySpec(B64D.decode(configuredPrivate))),
                        normalizePublic(configuredPublic));
            } catch (Exception e) {
                log.warn("Claves VAPID configuradas invalidas; se generan efimeras: {}", e.getMessage());
            }
        }
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            KeyPair pair = generator.generateKeyPair();
            String publicKey = encodePublic((ECPublicKey) pair.getPublic());
            log.info("VAPID public key (efimera, configurar en produccion): {}", publicKey);
            return new Keys((ECPrivateKey) pair.getPrivate(), publicKey);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo inicializar VAPID", e);
        }
    }

    private WebPushSender(Keys keys, String subject) {
        this.subject = subject;
        this.privateKey = keys.privateKey();
        this.publicKeyBase64Url = keys.publicKeyBase64Url();
    }

    public String publicKey() {
        return publicKeyBase64Url;
    }

    public PushResult send(String endpoint, String p256dh, String auth) {
        try {
            String origin = URI.create(endpoint).getScheme() + "://" + URI.create(endpoint).getAuthority();
            String token = vapidJwt(origin);
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(5))
                    .header("Authorization", "vapid t=" + token + ", k=" + publicKeyBase64Url)
                    .header("TTL", "60")
                    .header("Urgency", "high")
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            int code = response.statusCode();
            boolean stale = code == 404 || code == 410;
            return new PushResult(code >= 200 && code < 300, stale, "HTTP " + code);
        } catch (Exception e) {
            return new PushResult(false, false, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private String vapidJwt(String audience) throws Exception {
        String header = B64.encodeToString("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
        String payload = B64.encodeToString(("{\"aud\":\"" + audience + "\",\"exp\":"
                + (Instant.now().getEpochSecond() + 43200) + ",\"sub\":\"" + subject + "\"}")
                .getBytes(StandardCharsets.UTF_8));
        String signingInput = header + "." + payload;
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(privateKey);
        signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
        byte[] der = signature.sign();
        String rawSignature = B64.encodeToString(derToRaw(der));
        return signingInput + "." + rawSignature;
    }

    /** Convierte la firma DER de JCA a R||S de 64 bytes exigido por ES256 (JWS). */
    static byte[] derToRaw(byte[] der) {
        byte[] raw = new byte[64];
        int pos = 2; // SEQUENCE tag + length
        if (pos >= der.length || der[pos] != 0x02) {
            throw new IllegalArgumentException("Firma DER invalida");
        }
        int rLen = der[pos + 1] & 0xFF;
        byte[] r = java.util.Arrays.copyOfRange(der, pos + 2, pos + 2 + rLen);
        pos += 2 + rLen;
        if (pos >= der.length || der[pos] != 0x02) {
            throw new IllegalArgumentException("Firma DER invalida");
        }
        int sLen = der[pos + 1] & 0xFF;
        byte[] s = java.util.Arrays.copyOfRange(der, pos + 2, pos + 2 + sLen);
        copyTrailing(new BigInteger(r), raw, 0);
        copyTrailing(new BigInteger(s), raw, 32);
        return raw;
    }

    private static void copyTrailing(BigInteger value, byte[] target, int offset) {
        byte[] bytes = value.toByteArray();
        int len = Math.min(32, bytes.length);
        System.arraycopy(bytes, bytes.length - len, target, offset + (32 - len), len);
    }

    private static String encodePublic(ECPublicKey key) {
        byte[] out = new byte[65];
        out[0] = 0x04;
        copyFixed(key.getW().getAffineX(), out, 1);
        copyFixed(key.getW().getAffineY(), out, 33);
        return B64.encodeToString(out);
    }

    private static void copyFixed(BigInteger value, byte[] target, int offset) {
        byte[] bytes = value.toByteArray();
        int len = Math.min(32, bytes.length);
        System.arraycopy(bytes, bytes.length - len, target, offset + (32 - len), len);
    }

    private static String normalizePublic(String value) {
        return B64.encodeToString(B64D.decode(value.trim()));
    }
}
