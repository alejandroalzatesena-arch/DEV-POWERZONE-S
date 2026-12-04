package app.powerzone.access;

import app.powerzone.common.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Firma y valida los QR dinamicos de control de acceso.
 *
 * <p>Formato del token:
 * <pre>v1.&lt;payload&gt;.&lt;firma&gt;</pre>
 * donde {@code payload} es el JSON codificado en base64url y {@code firma} es
 * el HMAC-SHA256 de {@code v1.&lt;payload&gt;} con el secreto del servidor.</p>
 *
 * <p>El QR no contiene datos personales legibles: solo ids internos, un
 * identificador unico ({@code jti}) y los timestamps de emision y expiracion.
 * La firma impide fabricar o alterar tokens y el {@code jti} permite rechazar
 * la reutilizacion de un mismo codigo.</p>
 */
@Service
public class QrTokenService {

    private static final String VERSION = "v1";
    private static final String ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final byte[] secret;
    private final long ttlSeconds;
    private final Clock clock;
    private final ObjectMapper mapper = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired
    public QrTokenService(
            @Value("${powerzone.access.qr-secret}") String secret,
            @Value("${powerzone.access.qr-ttl-seconds:60}") long ttlSeconds) {
        this(secret, ttlSeconds, Clock.systemUTC());
    }

    /** Constructor para pruebas con reloj controlado. */
    QrTokenService(String secret, long ttlSeconds, Clock clock) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("powerzone.access.qr-secret no puede estar vacio");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = ttlSeconds;
        this.clock = clock;
    }

    /** Emite un token vigente para la credencial indicada. */
    public String generate(long userId, long gymId, long credentialId) {
        Instant now = clock.instant();
        Instant expiresAt = now.plusSeconds(ttlSeconds);

        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("v", 1);
        claims.put("uid", userId);
        claims.put("gid", gymId);
        claims.put("cid", credentialId);
        claims.put("jti", UUID.randomUUID().toString());
        claims.put("iat", now.getEpochSecond());
        claims.put("exp", expiresAt.getEpochSecond());

        String payload = encodeJson(claims);
        return VERSION + "." + payload + "." + sign(VERSION + "." + payload);
    }

    /**
     * Valida firma y vigencia y devuelve el contenido del token.
     *
     * @throws ApiException {@code INVALID_QR} si el token esta mal formado o
     *                      la firma no coincide; {@code QR_EXPIRED} si ya
     *                      expiro.
     */
    public QrPayload verify(String token) {
        if (token == null || token.isBlank()) {
            throw invalid();
        }

        String[] parts = token.trim().split("\\.");
        if (parts.length != 3 || !VERSION.equals(parts[0])) {
            throw invalid();
        }

        String signed = parts[0] + "." + parts[1];
        byte[] expected = sign(signed).getBytes(StandardCharsets.UTF_8);
        byte[] received = parts[2].getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, received)) {
            throw invalid();
        }

        JsonNode node;
        try {
            node = mapper.readTree(DECODER.decode(parts[1]));
        } catch (Exception ex) {
            throw invalid();
        }

        Instant issuedAt = Instant.ofEpochSecond(requireLong(node, "iat"));
        Instant expiresAt = Instant.ofEpochSecond(requireLong(node, "exp"));
        String jti = requireText(node, "jti");

        if (clock.instant().isAfter(expiresAt)) {
            throw ApiException.badRequest(
                    "QR_EXPIRED",
                    "El codigo QR expiro. Actualiza la pantalla e intenta de nuevo.");
        }

        return new QrPayload(
                requireLong(node, "uid"),
                requireLong(node, "gid"),
                requireLong(node, "cid"),
                jti,
                issuedAt,
                expiresAt);
    }

    /** Vigencia configurada de cada token, en segundos. */
    public long ttlSeconds() {
        return ttlSeconds;
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            return ENCODER.encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo firmar el QR de acceso", ex);
        }
    }

    private String encodeJson(Map<String, Object> claims) {
        try {
            return ENCODER.encodeToString(mapper.writeValueAsBytes(claims));
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo serializar el QR de acceso", ex);
        }
    }

    private static long requireLong(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.canConvertToLong()) {
            throw invalid();
        }
        return value.asLong();
    }

    private static String requireText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw invalid();
        }
        return value.asText();
    }

    private static ApiException invalid() {
        return ApiException.badRequest("INVALID_QR", "El codigo QR no es valido.");
    }
}
