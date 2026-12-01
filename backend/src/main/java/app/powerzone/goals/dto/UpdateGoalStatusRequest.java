package app.powerzone.goals.dto;

import jakarta.validation.constraints.Pattern;

/** Cambio de estado de una meta (completada o cancelada). */
public record UpdateGoalStatusRequest(
        @Pattern(regexp = "ACTIVE|COMPLETED|CANCELLED", message = "Estado no soportado")
        String status) {
}
