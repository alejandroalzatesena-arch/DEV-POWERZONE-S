package app.powerzone.notifications;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.ECGenParameterSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WebPushSenderTest {

    @Test
    @DisplayName("genera clave VAPID publica de 65 bytes sin configuracion externa")
    void claveVapidEfimera() {
        WebPushSender sender = new WebPushSender("", "", "mailto:test@powerzone.app");
        byte[] decoded = java.util.Base64.getUrlDecoder().decode(sender.publicKey());
        assertThat(decoded).hasSize(65);
        assertThat(decoded[0]).isEqualTo((byte) 0x04);
    }

    @Test
    @DisplayName("convierte firma DER ECDSA a formato JWS R||S de 64 bytes")
    void firmaDerToRaw() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair pair = generator.generateKeyPair();
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(pair.getPrivate());
        signature.update("payload".getBytes());
        byte[] raw = WebPushSender.derToRaw(signature.sign());
        assertThat(raw).hasSize(64);
    }
}
