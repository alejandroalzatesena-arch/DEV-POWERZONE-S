package app.powerzone.nutrition.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Cuerpo para registrar una comida del dia. */
public record CreateMealRequest(
        LocalDate entryDate,
        @NotNull(message = "El tipo de comida es obligatorio")
        @Pattern(regexp = "BREAKFAST|LUNCH|DINNER|SNACK", message = "Tipo de comida no soportado")
        String mealType,
        @NotNull(message = "El alimento es obligatorio")
        Long foodId,
        @NotNull(message = "La cantidad es obligatoria")
        @DecimalMin(value = "0.1", message = "La cantidad debe ser mayor que cero")
        @DecimalMax(value = "20", message = "La cantidad maxima es 20 porciones")
        BigDecimal quantity,
        @Size(max = 200, message = "La nota no puede superar 200 caracteres")
        String notes) {
}
