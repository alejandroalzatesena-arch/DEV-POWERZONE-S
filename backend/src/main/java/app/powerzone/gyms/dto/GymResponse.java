package app.powerzone.gyms.dto;

import app.powerzone.gyms.Gym;
import java.time.Instant;
import java.time.LocalTime;

public record GymResponse(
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

    public static GymResponse from(Gym gym) {
        return new GymResponse(
                gym.id(), gym.name(), gym.slug(), gym.legalName(), gym.email(), gym.phone(),
                gym.address(), gym.city(), gym.country(), gym.timezone(), gym.logoUrl(),
                gym.primaryColor(), gym.accentColor(), gym.openingTime(), gym.closingTime(),
                gym.maxCapacity(), gym.active(), gym.createdAt(), gym.updatedAt());
    }
}
