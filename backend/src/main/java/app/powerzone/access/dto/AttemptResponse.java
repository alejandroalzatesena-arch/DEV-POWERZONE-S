package app.powerzone.access.dto;

import java.time.Instant;

/** Intento de acceso para la vista de auditoria. */
public record AttemptResponse(
        long id,
        Long userId,
        String memberName,
        Long deviceId,
        String deviceName,
        String result,
        String reason,
        String source,
        Instant occurredAt) {
}
