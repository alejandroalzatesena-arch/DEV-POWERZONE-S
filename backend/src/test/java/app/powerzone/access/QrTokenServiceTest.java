package app.powerzone.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import app.powerzone.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class QrTokenServiceTest {

    private static final String SECRET = "powerzone-access-test-secret-32-bytes";
    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    private QrTokenService serviceAt(Instant instant) {
        return new QrTokenService(SECRET, 60, Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void generaYVerificaElToken() {
        QrTokenService service = serviceAt(NOW);
        String token = service.generate(7L, 1L, 42L);

        QrPayload payload = service.verify(token);

        assertEquals(7L, payload.userId());
        assertEquals(1L, payload.gymId());
        assertEquals(42L, payload.credentialId());
        assertEquals(NOW, payload.issuedAt());
        assertEquals(NOW.plusSeconds(60), payload.expiresAt());
        assertFalse(payload.jti().isBlank());
    }

    @Test
    void elFormatoNoExponeDatosPersonales() {
        String token = serviceAt(NOW).generate(7L, 1L, 42L);

        assertTrue(token.startsWith("v1."));
        assertFalse(token.contains("@"));
        assertFalse(token.contains("demo"));
    }

    @Test
    void rechazaTokenManipulado() {
        QrTokenService service = serviceAt(NOW);
        String token = service.generate(7L, 1L, 42L);
        String[] parts = token.split("\\.");
        char first = parts[1].charAt(0);
        char changed = first == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + changed + parts[1].substring(1) + "." + parts[2];

        ApiException ex = assertThrows(ApiException.class, () -> service.verify(tampered));
        assertEquals("INVALID_QR", ex.code());
    }

    @Test
    void rechazaFirmaDeOtroSecreto() {
        String token = serviceAt(NOW).generate(7L, 1L, 42L);
        QrTokenService other = new QrTokenService(
                "otro-secreto-distinto-de-32-bytes", 60, Clock.fixed(NOW, ZoneOffset.UTC));

        ApiException ex = assertThrows(ApiException.class, () -> other.verify(token));
        assertEquals("INVALID_QR", ex.code());
    }

    @Test
    void rechazaTokenExpirado() {
        String token = serviceAt(NOW).generate(7L, 1L, 42L);
        QrTokenService later = serviceAt(NOW.plusSeconds(61));

        ApiException ex = assertThrows(ApiException.class, () -> later.verify(token));
        assertEquals("QR_EXPIRED", ex.code());
    }

    @Test
    void rechazaTokenMalFormado() {
        QrTokenService service = serviceAt(NOW);

        assertEquals("INVALID_QR",
                assertThrows(ApiException.class, () -> service.verify("no-es-un-qr")).code());
        assertEquals("INVALID_QR",
                assertThrows(ApiException.class, () -> service.verify("")).code());
        assertEquals("INVALID_QR",
                assertThrows(ApiException.class, () -> service.verify("v1.a.b")).code());
    }
}
