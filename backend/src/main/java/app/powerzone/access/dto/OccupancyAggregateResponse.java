package app.powerzone.access.dto;

import java.time.Instant;
import java.util.List;

/** Agregados operativos de asistencia para un rango y granularidad. */
public record OccupancyAggregateResponse(
        Instant from,
        Instant to,
        String granularity,
        long totalEntries,
        long totalExits,
        long uniqueMembers,
        int peakOccupancy,
        double averageOccupancy,
        List<OccupancyBucket> buckets) {
}
