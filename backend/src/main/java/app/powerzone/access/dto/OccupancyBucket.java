package app.powerzone.access.dto;

import java.time.Instant;

/** Franja de los agregados de asistencia. */
public record OccupancyBucket(
        Instant bucket,
        int entries,
        int exits,
        int uniqueMembers,
        int occupancy) {
}
