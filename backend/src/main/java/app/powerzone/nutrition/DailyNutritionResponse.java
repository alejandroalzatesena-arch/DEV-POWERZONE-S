package app.powerzone.nutrition;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Resumen diario de calorias y macronutrientes. */
public record DailyNutritionResponse(
        LocalDate date,
        BigDecimal calories,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        NutritionTarget target,
        List<MealEntryResponse> entries) {
}
