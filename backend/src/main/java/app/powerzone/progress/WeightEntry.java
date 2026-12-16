package app.powerzone.progress;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Peso corporal registrado por el usuario. */
public record WeightEntry(
        long id,
        LocalDate measuredOn,
        BigDecimal weightKg,
        String notes) {
}
