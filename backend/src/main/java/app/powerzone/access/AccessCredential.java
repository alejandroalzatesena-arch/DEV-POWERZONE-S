package app.powerzone.access;

import java.time.Instant;

/** Credencial de acceso de un miembro. Revocarla invalida sus QR. */
public record AccessCredential(
        long id,
        long gymId,
        long userId,
        boolean active,
        Instant revokedAt,
        Instant createdAt) {

    public boolean usable() {
        return active && revokedAt == null;
    }
}
