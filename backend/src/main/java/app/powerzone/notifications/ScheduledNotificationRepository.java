package app.powerzone.notifications;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ScheduledNotificationRepository {

    public record Due(long id, long gymId, long userId, Long sessionId, Long bookingId,
                      String eventType, String dedupKey) {
    }

    private static final RowMapper<Due> MAPPER = (rs, rowNum) -> new Due(
            rs.getLong("id"), rs.getLong("gym_id"), rs.getLong("user_id"),
            (Long) rs.getObject("session_id"), (Long) rs.getObject("booking_id"),
            rs.getString("event_type"), rs.getString("dedup_key"));

    private final JdbcTemplate jdbc;

    public ScheduledNotificationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insertOnce(long gymId, long userId, Long sessionId, Long bookingId,
                           String eventType, Instant sendAt, String dedupKey) {
        jdbc.update("""
                INSERT INTO scheduled_notifications (gym_id, user_id, session_id, booking_id, event_type, send_at, dedup_key)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (gym_id, dedup_key) DO NOTHING
                """, gymId, userId, sessionId, bookingId, eventType, java.sql.Timestamp.from(sendAt), dedupKey);
    }

    /** Consulta sin GUC para permitir el barrido de todos los gimnasios desde el job. */
    public List<Due> findDue(Instant now, int limit) {
        return jdbc.query("""
                SELECT id, gym_id, user_id, session_id, booking_id, event_type, dedup_key
                  FROM scheduled_notifications
                 WHERE status = 'PENDING' AND send_at <= ?
                 ORDER BY send_at, id LIMIT ?
                """, MAPPER, java.sql.Timestamp.from(now), limit);
    }

    public int markSent(long id, Instant now) {
        return jdbc.update("""
                UPDATE scheduled_notifications SET status = 'SENT', sent_at = ?
                 WHERE id = ? AND status = 'PENDING'
                """, java.sql.Timestamp.from(now), id);
    }

    public int cancelForBooking(long gymId, long bookingId) {
        return jdbc.update("""
                UPDATE scheduled_notifications SET status = 'CANCELLED'
                 WHERE gym_id = ? AND booking_id = ? AND status = 'PENDING'
                """, gymId, bookingId);
    }

    public int cancelForSession(long gymId, long sessionId) {
        return jdbc.update("""
                UPDATE scheduled_notifications SET status = 'CANCELLED'
                 WHERE gym_id = ? AND session_id = ? AND status = 'PENDING'
                """, gymId, sessionId);
    }

    public Optional<Due> findById(long id) {
        return jdbc.query("""
                SELECT id, gym_id, user_id, session_id, booking_id, event_type, dedup_key
                  FROM scheduled_notifications WHERE id = ?
                """, MAPPER, id).stream().findFirst();
    }
}
