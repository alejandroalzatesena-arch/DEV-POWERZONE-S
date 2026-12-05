package app.powerzone.access.dto;

import java.time.Instant;

/**
 * Cuerpo opcional para reconciliar el aforo. Si no se indica
 * {@code closeBefore}, el servicio cierra las sesiones abiertas con mas de 12
 * horas de antiguedad.
 */
public record ReconcileOccupancyRequest(Instant closeBefore) {
}
