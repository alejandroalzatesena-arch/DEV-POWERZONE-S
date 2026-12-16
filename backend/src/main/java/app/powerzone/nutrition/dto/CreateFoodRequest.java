package app.powerzone.nutrition.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Alimento personalizado creado por el propio usuario. */
public record CreateFoodRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
        String name,
        @Size(max = 40, message = "La categoria no puede superar 40 caracteres")
        String category,
        @NotBlank(message = "La porcion es obligatoria")
        @Size(max = 60, message = "La porcion no puede superar 60 caracteres")
        String serving,
        @NotNull(message = "Las calorias son obligatorias")
        @Min(value = 0, message = "Las calorias no pueden ser negativas")
        @Max(value = 5000, message = "Las calorias maximas son 5000 por porcion")
        Integer calories,
        @DecimalMin(value = "0", message = "La proteina no puede ser negativa")
        @DecimalMax(value = "500", message = "La proteina maxima es 500 g")
        BigDecimal proteinG,
        @DecimalMin(value = "0", message = "Los carbohidratos no pueden ser negativos")
        @DecimalMax(value = "500", message = "Los carbohidratos maximos son 500 g")
        BigDecimal carbsG,
        @DecimalMin(value = "0", message = "La grasa no puede ser negativa")
        @DecimalMax(value = "500", message = "La grasa maxima es 500 g")
        BigDecimal fatG) {
}
