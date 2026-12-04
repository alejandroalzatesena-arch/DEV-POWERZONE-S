package app.powerzone.access;

import java.time.Instant;

/** Sesion de asistencia. Sin `checkOutAt` la sesion sigue abierta. */
public record AttendanceSession(
        long id,
        long gymId,
        long userId,
        Instant checkInAt,
        Instant checkOutAt,
        Long checkInDeviceId,
        Long checkOutDeviceId) {

    public boolean open() {
        return checkOutAt == null;
    }
}
