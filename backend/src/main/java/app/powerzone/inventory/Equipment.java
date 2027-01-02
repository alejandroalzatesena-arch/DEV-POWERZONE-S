package app.powerzone.inventory;

import java.time.Instant;
import java.time.LocalDate;

/** Equipo o maquina de una sede, identificado por codigo unico y token QR. */
public record Equipment(
        long id,
        long gymId,
        String code,
        String qrToken,
        String name,
        String type,
        String location,
        LocalDate purchaseDate,
        String status,
        LocalDate nextMaintenanceDate,
        String notes,
        Instant createdAt,
        Instant updatedAt) {
}
