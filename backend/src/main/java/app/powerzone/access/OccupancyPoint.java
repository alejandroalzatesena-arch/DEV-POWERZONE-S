package app.powerzone.access;

import java.time.Instant;

/**
 * Punto del historico de ocupacion: entradas, salidas y ocupacion resultante
 * al cierre de la franja.
 */
public record OccupancyPoint(
        Instant bucket,
        int entries,
        int exits,
        int occupancy) {
}
