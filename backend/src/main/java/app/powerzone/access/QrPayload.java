package app.powerzone.access;

import java.time.Instant;

/**
 * Contenido de un QR de acceso ya validado.
 *
 * @param userId       miembro al que pertenece la credencial
 * @param gymId        gimnasio emisor (no se acepta en otro gimnasio)
 * @param credentialId credencial que respalda el token
 * @param jti          identificador unico del token (un solo uso)
 * @param issuedAt     momento de emision
 * @param expiresAt    momento de expiracion
 */
public record QrPayload(
        long userId,
        long gymId,
        long credentialId,
        String jti,
        Instant issuedAt,
        Instant expiresAt) {
}
