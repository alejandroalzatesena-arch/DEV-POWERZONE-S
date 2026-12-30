package app.powerzone.access.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;

/** Intento de acceso capturado localmente sin conexion. */
public record OfflineAttemptRequest(
        @NotBlank String clientId,
        @NotBlank String token,
        String deviceCode,
        Instant occurredAt) {
}
