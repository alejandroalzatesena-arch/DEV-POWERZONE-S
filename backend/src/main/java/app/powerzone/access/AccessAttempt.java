package app.powerzone.access;

import java.time.Instant;

/** Intento de acceso auditado, exitoso o denegado. */
public record AccessAttempt(
        long id,
        long gymId,
        Long userId,
        Long deviceId,
        Long credentialId,
        String tokenJti,
        String source,
        String result,
        String reason,
        Instant occurredAt) {
}
