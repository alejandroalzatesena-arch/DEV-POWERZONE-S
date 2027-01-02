package app.powerzone.inventory.dto;

import app.powerzone.inventory.Equipment;
import app.powerzone.inventory.EquipmentGuide;
import app.powerzone.inventory.MaintenanceLog;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Contratos REST del modulo de inventario, mantenimiento y guias de maquina. */
public final class InventoryDtos {

    private InventoryDtos() {
    }

    public record EquipmentRequest(
            @NotBlank @Size(max = 32) String code,
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 32) String type,
            @NotBlank @Size(max = 120) String location,
            LocalDate purchaseDate,
            String status,
            LocalDate nextMaintenanceDate,
            @Size(max = 1000) String notes) {
    }

    public record EquipmentStatusRequest(
            @NotBlank @Size(max = 28) String status,
            LocalDate nextMaintenanceDate) {
    }

    public record EquipmentResponse(
            long id,
            long gymId,
            String code,
            String qrToken,
            String qrPayload,
            String name,
            String type,
            String location,
            LocalDate purchaseDate,
            String status,
            LocalDate nextMaintenanceDate,
            String notes,
            Instant createdAt,
            Instant updatedAt) {

        public static EquipmentResponse from(Equipment e) {
            return new EquipmentResponse(e.id(), e.gymId(), e.code(), e.qrToken(), "PZ-EQ:" + e.qrToken(),
                    e.name(), e.type(), e.location(), e.purchaseDate(), e.status(),
                    e.nextMaintenanceDate(), e.notes(), e.createdAt(), e.updatedAt());
        }
    }

    public record MaintenanceRequest(
            LocalDate maintenanceDate,
            @NotBlank @Size(max = 120) String technician,
            @NotBlank @Size(max = 2000) String description,
            @DecimalMin("0.00") BigDecimal cost,
            String status,
            LocalDate nextMaintenanceDate) {
    }

    public record MaintenanceResponse(
            long id,
            long gymId,
            long equipmentId,
            LocalDate maintenanceDate,
            String technician,
            String description,
            BigDecimal cost,
            Instant createdAt) {

        public static MaintenanceResponse from(MaintenanceLog log) {
            return new MaintenanceResponse(log.id(), log.gymId(), log.equipmentId(), log.maintenanceDate(),
                    log.technician(), log.description(), log.cost(), log.createdAt());
        }
    }

    public record GuideRequest(
            @NotBlank @Size(max = 5000) String instructions,
            @Size(max = 2000) String settingsRecommended,
            @NotBlank @Size(max = 2000) String safetyTips,
            @Size(max = 2000) String commonMistakes,
            @Size(max = 500) String videoUrl,
            String status,
            List<Long> exerciseIds) {
    }

    public record GuideResponse(
            long id,
            long gymId,
            long equipmentId,
            String instructions,
            String settingsRecommended,
            String safetyTips,
            String commonMistakes,
            String videoUrl,
            String status,
            List<Long> exerciseIds,
            Instant createdAt,
            Instant updatedAt) {

        public static GuideResponse from(EquipmentGuide guide) {
            return new GuideResponse(guide.id(), guide.gymId(), guide.equipmentId(), guide.instructions(),
                    guide.settingsRecommended(), guide.safetyTips(), guide.commonMistakes(), guide.videoUrl(),
                    guide.status(), guide.exerciseIds(), guide.createdAt(), guide.updatedAt());
        }
    }

    public record AlertResponse(
            long equipmentId,
            String code,
            String name,
            String location,
            String status,
            LocalDate nextMaintenanceDate,
            long daysUntilDue,
            String reason) {
    }
}
