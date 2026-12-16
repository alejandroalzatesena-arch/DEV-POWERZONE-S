package app.powerzone.access.dto;

import app.powerzone.access.Occupancy;

/** Aforo actual con porcentaje y nivel de alerta. */
public record OccupancyResponse(
        int current,
        int maxCapacity,
        int percent,
        String level) {

    public static OccupancyResponse from(Occupancy occupancy) {
        return new OccupancyResponse(
                occupancy.current(),
                occupancy.maxCapacity(),
                occupancy.percent(),
                occupancy.level());
    }
}
