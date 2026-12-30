package app.powerzone.classes.dto;

import java.time.Instant;

public record ClassNotificationResponse(
        long id,
        String type,
        long sessionId,
        Long bookingId,
        String title,
        String message,
        Instant createdAt,
        Instant readAt) {
}
