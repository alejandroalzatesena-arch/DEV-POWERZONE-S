package app.powerzone.notifications;

import app.powerzone.notifications.dto.NotificationDtos.NotificationResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationRepository {

    private static final String COLUMNS = "id, event_type, category, title, body, link, created_at, read_at";

    private static final RowMapper<NotificationResponse> MAPPER = (rs, rowNum) -> new NotificationResponse(
            rs.getLong("id"),
            rs.getString("event_type"),
            rs.getString("category"),
            rs.getString("title"),
            rs.getString("body"),
            rs.getString("link"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("read_at") == null ? null : rs.getTimestamp("read_at").toInstant());

    private final JdbcTemplate jdbc;

    public NotificationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Inserta de forma idempotente cuando se suministra dedupKey. */
    public Optional<NotificationResponse> insertOnce(long gymId, long userId, String eventType,
                                                     String category, String title, String body,
                                                     String link, String dedupKey) {
        return jdbc.query("""
                INSERT INTO app_notifications (gym_id, user_id, event_type, category, title, body, link, dedup_key)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (gym_id, user_id, dedup_key) WHERE dedup_key IS NOT NULL DO NOTHING
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"),
                gymId, userId, eventType, category, title, body, link, dedupKey)
                .stream().findFirst()
                .flatMap(id -> findById(gymId, id));
    }

    public List<NotificationResponse> findByUser(long gymId, long userId, int limit) {
        return jdbc.query("""
                SELECT id, event_type, category, title, body, link, created_at, read_at
                  FROM app_notifications
                 WHERE gym_id = ? AND user_id = ?
                 ORDER BY created_at DESC, id DESC LIMIT ?
                """, MAPPER, gymId, userId, limit);
    }

    public long unreadCount(long gymId, long userId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM app_notifications
                 WHERE gym_id = ? AND user_id = ? AND read_at IS NULL
                """, Long.class, gymId, userId);
        return count == null ? 0L : count;
    }

    public Optional<NotificationResponse> markRead(long gymId, long userId, long id) {
        jdbc.update("""
                UPDATE app_notifications SET read_at = COALESCE(read_at, now())
                 WHERE gym_id = ? AND user_id = ? AND id = ?
                """, gymId, userId, id);
        return findById(gymId, id);
    }

    public int markAllRead(long gymId, long userId) {
        return jdbc.update("""
                UPDATE app_notifications SET read_at = now()
                 WHERE gym_id = ? AND user_id = ? AND read_at IS NULL
                """, gymId, userId);
    }

    public Optional<NotificationResponse> findById(long gymId, long id) {
        return jdbc.query("""
                SELECT id, event_type, category, title, body, link, created_at, read_at
                  FROM app_notifications WHERE gym_id = ? AND id = ?
                """, MAPPER, gymId, id).stream().findFirst();
    }
}
