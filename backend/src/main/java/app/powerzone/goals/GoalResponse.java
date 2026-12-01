package app.powerzone.goals;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Meta con el avance calculado a partir de los datos del usuario. */
public record GoalResponse(
        long id,
        String title,
        String metric,
        Long exerciseId,
        String exerciseName,
        BigDecimal targetValue,
        BigDecimal currentValue,
        String unit,
        int progressPercent,
        boolean achieved,
        LocalDate dueDate,
        String status,
        LocalDate createdAt) {
}
