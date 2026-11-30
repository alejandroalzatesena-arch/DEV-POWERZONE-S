package app.powerzone.gyms;

import java.time.Instant;
import java.time.LocalTime;

public record Gym(
        long id,
        String name,
        String slug,
        String legalName,
        String email,
        String phone,
        String address,
        String city,
        String country,
        String timezone,
        String logoUrl,
        String primaryColor,
        String accentColor,
        LocalTime openingTime,
        LocalTime closingTime,
        int maxCapacity,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {
}
