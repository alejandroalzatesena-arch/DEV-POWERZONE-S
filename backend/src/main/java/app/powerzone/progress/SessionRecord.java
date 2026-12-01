package app.powerzone.progress;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Serie de una sesion para el historial de un ejercicio. */
public record SessionRecord(
        LocalDate date,
        BigDecimal weightKg,
        Integer reps,
        Integer sets,
        BigDecimal volumeKg,
        BigDecimal estimatedOneRepMaxKg) {
}
