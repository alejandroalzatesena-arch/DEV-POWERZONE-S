package app.powerzone.access;

import app.powerzone.access.dto.AttemptResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Auditoria de intentos de acceso. */
@Repository
public class AccessAttemptRepository {

    private static final RowMapper<AttemptResponse> VIEW_MAPPER = (rs, rowNum) -> new AttemptResponse(
            rs.getLong("id"),
            nullableLong(rs.getObject("user_id")),
            rs.getString("member_name"),
            nullableLong(rs.getObject("device_id")),
            rs.getString("device_name"),
            rs.getString("result"),
            rs.getString("reason"),
            rs.getString("source"),
            rs.getTimestamp("occurred_at").toInstant());

    private final JdbcTemplate jdbc;

    public AccessAttemptRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insert(long gymId,
                       Long userId,
                       Long deviceId,
                       Long credentialId,
                       String tokenJti,
                       String source,
                       String result,
                       String reason) {
        Long id = jdbc.query("""
                INSERT INTO access_attempts (
                    gym_id, user_id, device_id, credential_id, token_jti,
                    source, result, reason
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """, rs -> rs.next() ? rs.getLong("id") : null,
                gymId, userId, deviceId, credentialId, tokenJti, source, result, reason);
        if (id == null) {
            throw new IllegalStateException("No se pudo registrar el intento de acceso");
        }
        return id;
    }

    /** Marca el intento recien registrado como capturado offline, conservando la hora local. */
    public void markOffline(long gymId, String tokenJti, Instant occurredAt) {
        if (tokenJti == null) {
            return;
        }
        jdbc.update("""
                UPDATE access_attempts
                   SET source = 'OFFLINE', offline_at = ?
                 WHERE id = (
                     SELECT id FROM access_attempts
                      WHERE gym_id = ? AND token_jti = ?
                      ORDER BY id DESC LIMIT 1
                 )
                """, occurredAt == null ? null : Timestamp.from(occurredAt), gymId, tokenJti);
    }

    /** Un token solo puede usarse una vez en un acceso autorizado. */
    public boolean existsAllowed(long gymId, String tokenJti) {
        Boolean exists = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM access_attempts
                     WHERE gym_id = ? AND token_jti = ? AND result = 'ALLOW'
                )
                """, Boolean.class, gymId, tokenJti);
        return Boolean.TRUE.equals(exists);
    }

    public List<AttemptResponse> search(long gymId,
                                        Long userId,
                                        String result,
                                        Instant from,
                                        Instant to,
                                        int limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT a.id, a.user_id,
                       CASE WHEN u.id IS NULL THEN NULL
                            ELSE u.first_name || ' ' || u.last_name END AS member_name,
                       a.device_id, d.name AS device_name,
                       a.result, a.reason, a.source, a.occurred_at
                  FROM access_attempts a
                  LEFT JOIN users u ON u.id = a.user_id
                  LEFT JOIN access_devices d ON d.id = a.device_id
                 WHERE a.gym_id = ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(gymId);

        if (userId != null) {
            sql.append(" AND a.user_id = ?");
            params.add(userId);
        }
        if (result != null && !result.isBlank()) {
            sql.append(" AND a.result = ?");
            params.add(result.trim().toUpperCase());
        }
        if (from != null) {
            sql.append(" AND a.occurred_at >= ?");
            params.add(Timestamp.from(from));
        }
        if (to != null) {
            sql.append(" AND a.occurred_at <= ?");
            params.add(Timestamp.from(to));
        }
        sql.append(" ORDER BY a.occurred_at DESC, a.id DESC LIMIT ?");
        params.add(Math.max(1, Math.min(limit, 200)));

        return jdbc.query(sql.toString(), VIEW_MAPPER, params.toArray());
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
