package app.powerzone.access;

/** Aforo instantaneo de una sede. */
public record Occupancy(
        long gymId,
        int current,
        int maxCapacity,
        int percent,
        String level) {
}
