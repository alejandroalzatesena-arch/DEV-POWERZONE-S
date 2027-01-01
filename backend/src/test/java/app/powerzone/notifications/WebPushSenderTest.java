package app.powerzone.notifications;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class WebPushSenderTest {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    private static KeyPair ecPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    private static String uncompressedPublic(ECPublicKey key) {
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

    @Test
    @DisplayName("genera clave VAPID publica de 65 bytes sin configuracion externa")
    void claveVapidEfimera() {
        WebPushSender sender = new WebPushSender("", "", "mailto:test@powerzone.app");
        byte[] decoded = Base64.getUrlDecoder().decode(sender.publicKey());
        assertThat(decoded).hasSize(65);
        assertThat(decoded[0]).isEqualTo((byte) 0x04);
    }

    @Test
    @DisplayName("Spring instancia WebPushSender como bean con multiples constructores")
    void beanSpring() {
        try (var context = new AnnotationConfigApplicationContext(WebPushSender.class)) {
            assertThat(context.getBean(WebPushSender.class).publicKey()).isNotBlank();
        }
    }

    @Test
    @DisplayName("envia payload cifrado RFC 8291 (aes128gcm) con autorizacion VAPID")
    void enviaPayloadCifrado() throws Exception {
        AtomicReference<String> encoding = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> ttl = new AtomicReference<>();
        AtomicReference<byte[]> body = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/push", exchange -> {
            encoding.set(exchange.getRequestHeaders().getFirst("Content-Encoding"));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            ttl.set(exchange.getRequestHeaders().getFirst("TTL"));
            body.set(exchange.getRequestBody().readAllBytes());
            exchange.sendResponseHeaders(201, -1);
            exchange.close();
        });
        server.start();
        try {
            KeyPair vapid = ecPair();
            WebPushSender sender = new WebPushSender((ECPrivateKey) vapid.getPrivate(),
                    uncompressedPublic((ECPublicKey) vapid.getPublic()), "mailto:test@powerzone.app");
            KeyPair ua = ecPair();
            byte[] authSecret = new byte[16];
            new SecureRandom().nextBytes(authSecret);
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/push";

            WebPushSender.PushResult result = sender.send(endpoint,
                    uncompressedPublic((ECPublicKey) ua.getPublic()), B64.encodeToString(authSecret),
                    "Recordatorio de Spinning", "Tu clase comienza en 1 hora.", "/app/classes");

            assertThat(result.ok()).isTrue();
            assertThat(result.stale()).isFalse();
            assertThat(encoding.get()).isEqualTo("aes128gcm");
            assertThat(authorization.get()).startsWith("vapid t=").contains("k=" + sender.publicKey());
            assertThat(ttl.get()).isNotBlank();
            assertThat(body.get()).isNotEmpty();
            assertThat(new String(body.get(), StandardCharsets.UTF_8))
                    .doesNotContain("Recordatorio de Spinning");
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("marca como obsoleta una suscripcion que responde 410 Gone")
    void suscripcionObsoleta() throws Exception {
        AtomicInteger status = new AtomicInteger(410);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/push", exchange -> {
            exchange.sendResponseHeaders(status.get(), -1);
            exchange.close();
        });
        server.start();
        try {
            KeyPair vapid = ecPair();
            WebPushSender sender = new WebPushSender((ECPrivateKey) vapid.getPrivate(),
                    uncompressedPublic((ECPublicKey) vapid.getPublic()), "mailto:test@powerzone.app");
            KeyPair ua = ecPair();
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/push";
            WebPushSender.PushResult result = sender.send(endpoint,
                    uncompressedPublic((ECPublicKey) ua.getPublic()), B64.encodeToString(new byte[16]),
                    "Aviso", "Cuerpo", "/app/notifications");
            assertThat(result.ok()).isFalse();
            assertThat(result.stale()).isTrue();
            assertThat(result.detail()).isEqualTo("HTTP 410");
        } finally {
            server.stop(0);
        }
    }
}
