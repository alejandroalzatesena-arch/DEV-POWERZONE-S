package app.powerzone.nutrition;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Registro de comida con los macros calculados segun la cantidad. */
public record MealEntryResponse(
        long id,
        LocalDate entryDate,
        String mealType,
        long foodId,
        String foodName,
        String serving,
        BigDecimal quantity,
        BigDecimal calories,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        String notes) {
}
