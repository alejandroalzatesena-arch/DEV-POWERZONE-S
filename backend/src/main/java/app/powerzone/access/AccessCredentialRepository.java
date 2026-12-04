package app.powerzone.access;

import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Credenciales de acceso por miembro. */
@Repository
public class AccessCredentialRepository {

    private static final RowMapper<AccessCredential> MAPPER = (rs, rowNum) -> new AccessCredential(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getLong("user_id"),
            rs.getBoolean("active"),
            instant(rs.getTimestamp("revoked_at")),
            instant(rs.getTimestamp("created_at")));

    private final JdbcTemplate jdbc;

    public AccessCredentialRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Devuelve la credencial del miembro y la crea si aun no existe. La
     * operacion es idempotente gracias al indice unico (gym_id, user_id).
     */
    public AccessCredential ensure(long gymId, long userId) {
        jdbc.update("""
                INSERT INTO access_credentials (gym_id, user_id)
                VALUES (?, ?)
                ON CONFLICT (gym_id, user_id) DO NOTHING
                """, gymId, userId);
        return findByUser(gymId, userId)
                .orElseThrow(() -> new IllegalStateException(
                        "No se pudo crear la credencial de acceso"));
    }

    public Optional<AccessCredential> findByUser(long gymId, long userId) {
        return jdbc.query("""
                SELECT id, gym_id, user_id, active, revoked_at, created_at
                  FROM access_credentials
                 WHERE gym_id = ? AND user_id = ?
                """, MAPPER, gymId, userId).stream().findFirst();
    }

    public Optional<AccessCredential> findById(long gymId, long id) {
        return jdbc.query("""
                SELECT id, gym_id, user_id, active, revoked_at, created_at
                  FROM access_credentials
                 WHERE gym_id = ? AND id = ?
                """, MAPPER, gymId, id).stream().findFirst();
    }

    public void revoke(long gymId, long userId) {
        jdbc.update("""
                UPDATE access_credentials
                   SET active = false, revoked_at = now()
                 WHERE gym_id = ? AND user_id = ? AND active
                """, gymId, userId);
    }

    public void reactivate(long gymId, long userId) {
        jdbc.update("""
                UPDATE access_credentials
                   SET active = true, revoked_at = NULL
                 WHERE gym_id = ? AND user_id = ? AND NOT active
                """, gymId, userId);
    }

    private static Instant instant(java.sql.Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
