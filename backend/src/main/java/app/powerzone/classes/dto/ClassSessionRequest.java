package app.powerzone.classes.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record ClassSessionRequest(
        Long classId,

        Long trainerId,

        @NotNull(message = "La hora de inicio es obligatoria")
        Instant startsAt,

        @NotNull(message = "La hora de fin es obligatoria")
        Instant endsAt,

        @Min(value = 1, message = "La capacidad debe ser mayor a cero")
        int capacity,

        @Size(max = 500, message = "Las notas no pueden superar 500 caracteres")
        String notes,

        String status) {
}
