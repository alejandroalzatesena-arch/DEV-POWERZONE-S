package app.powerzone.access.dto;

import app.powerzone.access.Occupancy;
import java.time.Instant;

/**
 * Respuesta de una validacion de acceso. Un rechazo de negocio llega con
 * `allowed = false` y un `reason` estable para que la tablet muestre el
 * mensaje correcto sin tratarlo como error de red.
 */
public record AccessDecision(
        boolean allowed,
        String result,
        String reason,
        String message,
        Long userId,
        String memberName,
        String membershipState,
        String attendanceState,
        Instant attendanceSince,
        Occupancy occupancy) {
}
