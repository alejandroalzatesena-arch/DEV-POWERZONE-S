package app.powerzone.inventory;

import java.time.Instant;
import java.util.List;

/** Guia de uso de una maquina, conectada opcionalmente con ejercicios del catalogo. */
public record EquipmentGuide(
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
}
