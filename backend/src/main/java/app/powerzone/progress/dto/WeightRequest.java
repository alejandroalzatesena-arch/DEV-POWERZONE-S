package app.powerzone.progress.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Registro de peso corporal del usuario. */
public record WeightRequest(
        LocalDate measuredOn,
        @NotNull(message = "El peso es obligatorio")
        @DecimalMin(value = "20", message = "El peso minimo es 20 kg")
        @DecimalMax(value = "400", message = "El peso maximo es 400 kg")
        BigDecimal weightKg,
        @Size(max = 200, message = "La nota no puede superar 200 caracteres")
        String notes) {
}
