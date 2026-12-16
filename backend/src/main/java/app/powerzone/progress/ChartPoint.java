package app.powerzone.progress;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Punto de la serie de progreso para los graficos del tablero. */
public record ChartPoint(
        LocalDate date,
        int sessions,
        BigDecimal maxWeightKg,
        BigDecimal volumeKg) {
}
