package app.powerzone.goals;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Meta de entrenamiento almacenada para un usuario. */
public record Goal(
        long id,
        long gymId,
        long userId,
        String title,
        String metric,
        Long exerciseId,
        String exerciseName,
        BigDecimal targetValue,
        String unit,
        LocalDate dueDate,
        String status,
        Instant createdAt,
        Instant updatedAt) {
}
