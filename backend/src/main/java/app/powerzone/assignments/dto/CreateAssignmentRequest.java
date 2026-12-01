package app.powerzone.assignments.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cuerpo para asignar una rutina existente a un miembro del gimnasio. */
public record CreateAssignmentRequest(
        @NotNull(message = "La rutina es obligatoria")
        Long routineId,
        @NotNull(message = "El miembro es obligatorio")
        Long userId,
        @Size(max = 300, message = "La nota no puede superar 300 caracteres")
        String notes) {
}
