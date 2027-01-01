package app.powerzone.notifications;

import com.zerodeplibs.webpush.PushSubscription;
import com.zerodeplibs.webpush.VAPIDKeyPair;
import com.zerodeplibs.webpush.VAPIDKeyPairs;
import com.zerodeplibs.webpush.httpclient.StandardHttpClientRequestPreparer;
import com.zerodeplibs.webpush.key.PrivateKeySources;
import com.zerodeplibs.webpush.key.PublicKeySources;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Envio de Web Push con VAPID (RFC 8292) y cifrado de payload aes128gcm
 * (RFC 8291) mediante zerodep-web-push-java. El mensaje viaja cifrado hasta
 * el push service y el service worker lo muestra aunque la app este cerrada.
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
    private final VAPIDKeyPair vapidKeyPair;

    @Autowired
    public WebPushSender(
            @Value("${powerzone.notifications.vapid-public-key:}") String configuredPublic,
            @Value("${powerzone.notifications.vapid-private-key:}") String configuredPrivate,
            @Value("${powerzone.notifications.vapid-subject:mailto:notificaciones@powerzone.app}") String subject) {
        this(resolveKeys(configuredPublic, configuredPrivate), subject);
    }

    public WebPushSender(ECPrivateKey privateKey, String publicKeyBase64Url, String subject) {
        this.subject = subject;
        this.vapidKeyPair = VAPIDKeyPairs.of(
                PrivateKeySources.ofECPrivateKey(privateKey),
                PublicKeySources.ofUncompressedBytes(B64D.decode(publicKeyBase64Url.trim())));
    }

    private record Keys(ECPrivateKey privateKey, String publicKeyBase64Url) {
    }

    private static Keys resolveKeys(String configuredPublic, String configuredPrivate) {
        if (!configuredPublic.isBlank() && !configuredPrivate.isBlank()) {
            try {
                var factory = java.security.KeyFactory.getInstance("EC");
                var privateKey = (ECPrivateKey) factory.generatePrivate(
                        new PKCS8EncodedKeySpec(B64D.decode(configuredPrivate.trim())));
                return new Keys(privateKey, normalizePublic(configuredPublic));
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
        this.vapidKeyPair = VAPIDKeyPairs.of(
                PrivateKeySources.ofECPrivateKey(keys.privateKey()),
                PublicKeySources.ofUncompressedBytes(B64D.decode(keys.publicKeyBase64Url())));
    }

    public String publicKey() {
        return B64.encodeToString(vapidKeyPair.extractPublicKeyInUncompressedForm());
    }

    public PushResult send(String endpoint, String p256dh, String auth, String title, String body, String link) {
        try {
            PushSubscription subscription = new PushSubscription();
            subscription.setEndpoint(endpoint);
            PushSubscription.Keys keys = new PushSubscription.Keys();
            keys.setP256dh(p256dh);
            keys.setAuth(auth);
            subscription.setKeys(keys);

            String payload = "{\"title\":" + json(title) + ",\"body\":" + json(body)
                    + ",\"url\":" + json(link == null || link.isBlank() ? "/app/notifications" : link) + "}";
            HttpRequest request = StandardHttpClientRequestPreparer.getBuilder()
                    .pushSubscription(subscription)
                    .vapidJWTExpiresAfter(15, TimeUnit.MINUTES)
                    .vapidJWTSubject(subject)
                    .pushMessage(payload)
                    .ttl(1, TimeUnit.HOURS)
                    .urgencyHigh()
                    .build(vapidKeyPair)
                    .toRequestBuilder()
                    .timeout(Duration.ofSeconds(5))
                    .build();

            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            int code = response.statusCode();
            boolean stale = code == 404 || code == 410;
            return new PushResult(code >= 200 && code < 300, stale, "HTTP " + code);
        } catch (Exception e) {
            return new PushResult(false, false, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static String json(String value) {
        StringBuilder out = new StringBuilder("\"");
        if (value != null) {
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                switch (c) {
                    case '"' -> out.append("\\\"");
                    case '\\' -> out.append("\\\\");
                    case '\n' -> out.append("\\n");
                    case '\r' -> out.append("\\r");
                    case '\t' -> out.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            out.append(String.format("\\u%04x", (int) c));
                        } else {
                            out.append(c);
                        }
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private static String encodePublic(ECPublicKey key) {
        byte[] out = new byte[65];
        out[0] = 0x04;
        copyFixed(key.getW().getAffineX(), out, 1);
        copyFixed(key.getW().getAffineY(), out, 33);
        return B64.encodeToString(out);
    }

    private static void copyFixed(java.math.BigInteger value, byte[] target, int offset) {
        byte[] bytes = value.toByteArray();
        int len = Math.min(32, bytes.length);
        System.arraycopy(bytes, bytes.length - len, target, offset + (32 - len), len);
    }

    private static String normalizePublic(String value) {
        return B64.encodeToString(B64D.decode(value.trim()));
    }
}
