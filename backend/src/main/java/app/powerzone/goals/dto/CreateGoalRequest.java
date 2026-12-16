package app.powerzone.goals.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Cuerpo para crear una meta. */
public record CreateGoalRequest(
        @NotBlank(message = "El titulo es obligatorio")
        @Size(max = 120, message = "El titulo no puede superar 120 caracteres")
        String title,
        @NotNull(message = "La metrica es obligatoria")
        @Pattern(regexp = "BODY_WEIGHT|SESSIONS|EXERCISE_WEIGHT",
                message = "Metrica no soportada")
        String metric,
        Long exerciseId,
        @NotNull(message = "El valor objetivo es obligatorio")
        @DecimalMin(value = "0.01", message = "El objetivo debe ser mayor que cero")
        BigDecimal targetValue,
        @NotBlank(message = "La unidad es obligatoria")
        @Size(max = 20, message = "La unidad no puede superar 20 caracteres")
        String unit,
        LocalDate dueDate) {
}
