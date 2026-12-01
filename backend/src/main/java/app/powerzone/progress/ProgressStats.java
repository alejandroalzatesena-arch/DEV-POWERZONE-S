package app.powerzone.progress;

import java.math.BigDecimal;
import java.util.List;

/**
 * Historial agregado por ejercicio: volumen, mejor carga, 1RM estimado,
 * records por sesion y comparacion con la sesion anterior.
 */
public record ProgressStats(
        long exerciseId,
        String exerciseName,
        int sessions,
        BigDecimal totalVolumeKg,
        BigDecimal bestWeightKg,
        BigDecimal estimatedOneRepMaxKg,
        BigDecimal lastWeightKg,
        BigDecimal previousWeightKg,
        BigDecimal deltaKg,
        String trend,
        List<SessionRecord> records) {
}
