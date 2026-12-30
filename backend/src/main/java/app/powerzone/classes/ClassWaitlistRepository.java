package app.powerzone.classes;

import app.powerzone.classes.dto.WaitlistResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ClassWaitlistRepository {

    private static final RowMapper<WaitlistResponse> MAPPER = (rs, rowNum) -> new WaitlistResponse(
            rs.getLong("id"),
            rs.getLong("session_id"),
            rs.getLong("user_id"),
            rs.getString("status"),
            rs.getInt("position"),
            rs.getInt("total_waiting"),
            rs.getTimestamp("joined_at").toInstant(),
            rs.getTimestamp("assigned_at") == null ? null : rs.getTimestamp("assigned_at").toInstant(),
            (Long) rs.getObject("assigned_booking_id"),
            rs.getString("class_name"),
            rs.getString("location"),
            rs.getTimestamp("starts_at").toInstant(),
            rs.getTimestamp("ends_at").toInstant());

    private static final String POSITION_SUBQUERY = """
            (SELECT COUNT(*)::int FROM class_waitlist w2
              WHERE w2.session_id = w.session_id AND w2.status = 'WAITING'
                AND (w2.joined_at < w.joined_at OR (w2.joined_at = w.joined_at AND w2.id <= w.id))) AS position,
            (SELECT COUNT(*)::int FROM class_waitlist w3
              WHERE w3.session_id = w.session_id AND w3.status = 'WAITING') AS total_waiting
            """;

    private final JdbcTemplate jdbc;

    public ClassWaitlistRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<WaitlistResponse> findActive(long gymId, long sessionId, long userId) {
        String sql = baseSelect(POSITION_SUBQUERY)
                + " WHERE w.gym_id = ? AND w.session_id = ? AND w.user_id = ? AND w.status = 'WAITING'";
        return jdbc.query(sql, MAPPER, gymId, sessionId, userId).stream().findFirst();
    }

    public List<WaitlistResponse> findByUser(long gymId, long userId) {
        return jdbc.query(baseSelect(POSITION_SUBQUERY)
                        + " WHERE w.gym_id = ? AND w.user_id = ? ORDER BY s.starts_at ASC, w.id DESC",
                MAPPER, gymId, userId);
    }

    public List<WaitlistResponse> findBySession(long gymId, long sessionId) {
        return jdbc.query(baseSelect(POSITION_SUBQUERY)
                        + " WHERE w.gym_id = ? AND w.session_id = ? AND w.status = 'WAITING' ORDER BY w.joined_at ASC, w.id ASC",
                MAPPER, gymId, sessionId);
    }

    public int countActiveByUser(long gymId, long userId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM class_waitlist WHERE gym_id = ? AND user_id = ? AND status = 'WAITING'",
                Integer.class, gymId, userId);
        return count == null ? 0 : count;
    }

    public WaitlistResponse insert(long gymId, long sessionId, long userId) {
        Long id = jdbc.queryForObject("""
                INSERT INTO class_waitlist (gym_id, session_id, user_id, status)
                VALUES (?, ?, ?, 'WAITING')
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"), gymId, sessionId, userId);
        if (id == null) {
            throw new IllegalStateException("No se pudo crear la entrada en lista de espera");
        }
        return jdbc.query(baseSelect(POSITION_SUBQUERY) + " WHERE w.gym_id = ? AND w.id = ?",
                MAPPER, gymId, id).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("No se pudo recuperar la entrada en lista de espera"));
    }

    public Optional<WaitlistResponse> leaveActive(long gymId, long sessionId, long userId) {
        return jdbc.query("""
                UPDATE class_waitlist
                   SET status = 'LEFT', left_at = now(), reason = 'Salida voluntaria'
                 WHERE gym_id = ? AND session_id = ? AND user_id = ? AND status = 'WAITING'
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"), gymId, sessionId, userId).stream()
                .findFirst()
                .flatMap(id -> jdbc.query(baseSelect(POSITION_SUBQUERY) + " WHERE w.gym_id = ? AND w.id = ?",
                        MAPPER, gymId, id).stream().findFirst());
    }

    /** Obtiene el siguiente candidato FIFO con bloqueo de fila, omitiendo filas bloqueadas por otras transacciones. */
    public Optional<WaitlistResponse> findFirstWaitingForUpdate(long gymId, long sessionId) {
        String sql = baseSelect("""
                0 AS position,
                (SELECT COUNT(*)::int FROM class_waitlist w3
                  WHERE w3.session_id = w.session_id AND w3.status = 'WAITING') AS total_waiting
                """)
                + " WHERE w.gym_id = ? AND w.session_id = ? AND w.status = 'WAITING'"
                + " ORDER BY w.joined_at ASC, w.id ASC LIMIT 1 FOR UPDATE OF w SKIP LOCKED";
        return jdbc.query(sql, MAPPER, gymId, sessionId).stream().findFirst();
    }

    public void markAssigned(long gymId, long entryId, long bookingId) {
        jdbc.update("""
                UPDATE class_waitlist
                   SET status = 'ASSIGNED', assigned_at = now(), assigned_booking_id = ?
                 WHERE gym_id = ? AND id = ? AND status = 'WAITING'
                """, bookingId, gymId, entryId);
    }

    public void markSkipped(long gymId, long entryId, String reason) {
        jdbc.update("""
                UPDATE class_waitlist
                   SET status = 'EXPIRED', expired_at = now(), reason = ?
                 WHERE gym_id = ? AND id = ? AND status = 'WAITING'
                """, trim(reason), gymId, entryId);
    }

    public List<WaitlistResponse> expireForSession(long gymId, long sessionId, String reason) {
        List<Long> ids = jdbc.queryForList("""
                UPDATE class_waitlist
                   SET status = 'EXPIRED', expired_at = now(), reason = ?
                 WHERE gym_id = ? AND session_id = ? AND status = 'WAITING'
                RETURNING id
                """, Long.class, trim(reason), gymId, sessionId);
        if (ids.isEmpty()) {
            return List.of();
        }
        List<WaitlistResponse> result = new ArrayList<>();
        for (Long id : ids) {
            jdbc.query(baseSelect("0 AS position, 0 AS total_waiting") + " WHERE w.gym_id = ? AND w.id = ?",
                    MAPPER, gymId, id).stream().findFirst().ifPresent(result::add);
        }
        return result;
    }

    private static String baseSelect(String extra) {
        return """
                SELECT w.id, w.session_id, w.user_id, w.status, w.joined_at, w.assigned_at,
                       w.assigned_booking_id, c.name AS class_name, c.location, s.starts_at, s.ends_at,
                """ + extra + """
                  FROM class_waitlist w
                  JOIN class_sessions s ON s.id = w.session_id
                  JOIN group_classes c ON c.id = s.class_id
                """;
    }

    private static String trim(String value) {
        if (value == null) return null;
        String t = value.trim();
        if (t.isEmpty()) return null;
        return t.length() > 200 ? t.substring(0, 200) : t;
    }
}
