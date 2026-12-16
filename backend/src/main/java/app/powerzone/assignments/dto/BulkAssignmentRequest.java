package app.powerzone.assignments.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Asignacion masiva de una rutina a varios miembros del gimnasio. */
public record BulkAssignmentRequest(
        @NotNull Long routineId,
        @NotEmpty @Size(max = 100) List<@NotNull Long> userIds,
        @Size(max = 300) String notes) {
}
