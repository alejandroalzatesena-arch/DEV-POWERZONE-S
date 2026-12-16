package app.powerzone.access;

import java.time.Instant;

/** Tablet o celular de recepcion autorizado a validar accesos. */
public record AccessDevice(
        long id,
        long gymId,
        String name,
        String code,
        boolean active,
        Instant lastSeenAt,
        Instant createdAt) {
}
