package app.powerzone.access.dto;

import java.time.Instant;

/** Sesion de asistencia para el historial. */
public record AttendanceResponse(
        long id,
        long userId,
        String memberName,
        Instant checkInAt,
        Instant checkOutAt,
        Long minutes) {
}
