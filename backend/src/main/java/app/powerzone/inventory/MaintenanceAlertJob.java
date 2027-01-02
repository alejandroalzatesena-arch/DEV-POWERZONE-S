package app.powerzone.inventory;

import app.powerzone.common.TenantContext;
import java.time.Clock;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Barrido periodico de mantenimientos vencidos con notificacion idempotente (PPP-488). */
@Component
public class MaintenanceAlertJob {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceAlertJob.class);

    private final InventoryService service;
    private final EquipmentRepository equipmentRepository;
    private final Clock clock;

    public MaintenanceAlertJob(InventoryService service, EquipmentRepository equipmentRepository, Clock clock) {
        this.service = service;
        this.equipmentRepository = equipmentRepository;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${powerzone.inventory.alert-scan-ms:3600000}",
            initialDelayString = "${powerzone.inventory.alert-scan-ms:3600000}")
    public void scan() {
        LocalDate today = LocalDate.now(clock);
        int total = 0;
        for (Long gymId : equipmentRepository.findActiveAdminGyms()) {
            try {
                TenantContext.setGymId(gymId);
                total += service.processDueAlertsForGym(gymId, today);
            } catch (RuntimeException ex) {
                log.warn("Fallo al procesar alertas de mantenimiento de la sede {}: {}", gymId, ex.getMessage());
            } finally {
                TenantContext.clear();
            }
        }
        if (total > 0) {
            log.info("Alertas de mantenimiento emitidas: {}", total);
        }
    }
}
