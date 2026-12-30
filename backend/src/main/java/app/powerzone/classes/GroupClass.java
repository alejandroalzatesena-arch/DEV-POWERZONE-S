package app.powerzone.classes;

import java.time.Instant;

public record GroupClass(
        long id,
        long gymId,
        String name,
        String description,
        Long trainerId,
        String location,
        int capacity,
        String status,
        Instant createdAt) {
}
