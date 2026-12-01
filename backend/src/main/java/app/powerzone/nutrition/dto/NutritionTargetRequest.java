package app.powerzone.nutrition.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** Objetivo diario de calorias y macros. */
public record NutritionTargetRequest(
        @NotNull(message = "Las calorias son obligatorias")
        @Min(value = 500, message = "Las calorias minimas son 500")
        @Max(value = 20000, message = "Las calorias maximas son 20000")
        Integer calories,
        @DecimalMin(value = "0", message = "La proteina no puede ser negativa")
        @DecimalMax(value = "1000", message = "La proteina maxima es 1000 g")
        BigDecimal proteinG,
        @DecimalMin(value = "0", message = "Los carbohidratos no pueden ser negativos")
        @DecimalMax(value = "2000", message = "Los carbohidratos maximos son 2000 g")
        BigDecimal carbsG,
        @DecimalMin(value = "0", message = "La grasa no puede ser negativa")
        @DecimalMax(value = "1000", message = "La grasa maxima es 1000 g")
        BigDecimal fatG) {
}
