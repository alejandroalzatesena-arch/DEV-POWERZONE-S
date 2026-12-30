package app.powerzone.classes.dto;

import app.powerzone.classes.ClassSession;
import java.time.Instant;

public record ClassSessionResponse(
        long id,
        long classId,
        String className,
        String location,
        Long trainerId,
        String trainerName,
        Instant startsAt,
        Instant endsAt,
        int capacity,
        int bookedCount,
        int availableSpots,
        boolean bookedByMe,
        Long myBookingId,
        String status,
        String notes) {

    public static ClassSessionResponse from(ClassSession value) {
        int available = Math.max(0, value.capacity() - value.bookedCount());
        return new ClassSessionResponse(
                value.id(),
                value.classId(),
                value.className(),
                value.location(),
                value.trainerId(),
                value.trainerName(),
                value.startsAt(),
                value.endsAt(),
                value.capacity(),
                value.bookedCount(),
                available,
                value.myBookingId() != null,
                value.myBookingId(),
                value.status(),
                value.notes());
    }
}
