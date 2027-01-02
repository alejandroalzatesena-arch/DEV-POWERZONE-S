package app.powerzone.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Registro historico de mantenimiento preventivo o correctivo de una maquina. */
public record MaintenanceLog(
        long id,
        long gymId,
        long equipmentId,
        LocalDate maintenanceDate,
        String technician,
        String description,
        BigDecimal cost,
        Instant createdAt) {
}
