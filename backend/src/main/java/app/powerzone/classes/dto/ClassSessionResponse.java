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
        String status,
        String notes) {

    public static ClassSessionResponse from(ClassSession value) {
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
                value.status(),
                value.notes());
    }
}
