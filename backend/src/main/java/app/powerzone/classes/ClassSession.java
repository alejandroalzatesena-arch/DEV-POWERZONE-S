package app.powerzone.classes;

import java.time.Instant;

public record ClassSession(
        long id,
        long gymId,
        long classId,
        Long trainerId,
        Instant startsAt,
        Instant endsAt,
        int capacity,
        String status,
        String notes,
        String className,
        String location,
        String trainerName,
        int bookedCount,
        Long myBookingId) {
}
