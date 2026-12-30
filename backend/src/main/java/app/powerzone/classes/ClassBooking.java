package app.powerzone.classes;

import java.time.Instant;

public record ClassBooking(
        long id,
        long gymId,
        long sessionId,
        long userId,
        String status,
        String origin,
        Instant bookedAt,
        Instant cancelledAt,
        String className,
        String location,
        Instant startsAt,
        Instant endsAt) {
}
