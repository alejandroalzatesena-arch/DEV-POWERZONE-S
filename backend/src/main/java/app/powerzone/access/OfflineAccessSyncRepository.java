package app.powerzone.access;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Registro de idempotencia para la sincronizacion de intentos offline. */
@Repository
public class OfflineAccessSyncRepository {

    private static final RowMapper<Entry> MAPPER = (rs, rowNum) -> new Entry(
            rs.getString("client_id"),
            rs.getString("result"),
            rs.getString("reason"),
            rs.getTimestamp("synced_at").toInstant());

    public record Entry(String clientId, String result, String reason, Instant syncedAt) {
    }

    private final JdbcTemplate jdbc;

    public OfflineAccessSyncRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Entry> findByClientId(long gymId, String clientId) {
        return jdbc.query("""
                SELECT client_id, result, reason, synced_at
                  FROM offline_access_sync_items
                 WHERE gym_id = ? AND client_id = ?
                """, MAPPER, gymId, clientId).stream().findFirst();
    }

    public void insert(long gymId, String clientId, Long userId, String tokenJti, String result, String reason) {
        jdbc.update("""
                INSERT INTO offline_access_sync_items (gym_id, client_id, user_id, token_jti, result, reason)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (gym_id, client_id) DO NOTHING
                """, gymId, clientId, userId, tokenJti, result, reason);
    }

    public List<Entry> recent(long gymId, int limit) {
        return jdbc.query("""
                SELECT client_id, result, reason, synced_at
                  FROM offline_access_sync_items
                 WHERE gym_id = ?
                ORDER BY synced_at DESC LIMIT ?
                """, MAPPER, gymId, Math.max(1, Math.min(limit, 200)));
    }
}
