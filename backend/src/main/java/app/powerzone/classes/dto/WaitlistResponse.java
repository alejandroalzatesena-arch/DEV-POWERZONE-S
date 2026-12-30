package app.powerzone.classes.dto;

import java.time.Instant;

public record WaitlistResponse(
        long id,
        long sessionId,
        long userId,
        String status,
        int position,
        int totalWaiting,
        Instant joinedAt,
        Instant assignedAt,
        Long assignedBookingId,
        String className,
        String location,
        Instant startsAt,
        Instant endsAt) {
}
