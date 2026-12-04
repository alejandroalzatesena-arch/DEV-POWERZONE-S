package app.powerzone.access.dto;

import app.powerzone.access.AccessDevice;
import java.time.Instant;

/** Dispositivo de recepcion. */
public record DeviceResponse(
        long id,
        String name,
        String code,
        boolean active,
        Instant lastSeenAt,
        Instant createdAt) {

    public static DeviceResponse from(AccessDevice device) {
        return new DeviceResponse(
                device.id(),
                device.name(),
                device.code(),
                device.active(),
                device.lastSeenAt(),
                device.createdAt());
    }
}
