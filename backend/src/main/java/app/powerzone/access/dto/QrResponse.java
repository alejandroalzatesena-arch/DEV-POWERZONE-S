package app.powerzone.access.dto;

import java.time.Instant;

/** QR dinamico vigente del miembro autenticado. */
public record QrResponse(
        String token,
        Instant expiresAt,
        long credentialId) {
}
