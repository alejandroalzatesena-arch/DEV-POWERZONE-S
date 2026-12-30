package app.powerzone.classes.dto;

import app.powerzone.classes.GroupClass;
import java.time.Instant;

public record GroupClassResponse(
        long id,
        String name,
        String description,
        Long trainerId,
        String location,
        int capacity,
        String status,
        Instant createdAt) {

    public static GroupClassResponse from(GroupClass value) {
        return new GroupClassResponse(
                value.id(),
                value.name(),
                value.description(),
                value.trainerId(),
                value.location(),
                value.capacity(),
                value.status(),
                value.createdAt());
    }
}
