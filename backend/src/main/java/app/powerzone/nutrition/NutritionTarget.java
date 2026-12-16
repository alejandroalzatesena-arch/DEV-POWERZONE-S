package app.powerzone.nutrition;

import java.math.BigDecimal;

/** Objetivo diario de calorias y macros del usuario. */
public record NutritionTarget(
        long userId,
        int calories,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG) {
}
