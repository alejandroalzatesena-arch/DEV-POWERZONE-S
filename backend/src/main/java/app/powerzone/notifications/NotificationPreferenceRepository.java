package app.powerzone.notifications;

import app.powerzone.notifications.dto.NotificationDtos.PreferenceResponse;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationPreferenceRepository {

    private static final RowMapper<PreferenceResponse> MAPPER = (rs, rowNum) -> new PreferenceResponse(
            rs.getLong("id"), rs.getString("event_type"), rs.getString("channel"), rs.getBoolean("enabled"));

    private final JdbcTemplate jdbc;

    public NotificationPreferenceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<PreferenceResponse> findByUser(long gymId, long userId) {
        return jdbc.query("""
                SELECT id, event_type, channel, enabled FROM notification_preferences
                 WHERE gym_id = ? AND user_id = ? ORDER BY event_type, channel
                """, MAPPER, gymId, userId);
    }

    /** Si no existe preferencia explicita, el canal esta habilitado por defecto. */
    public boolean isEnabled(long gymId, long userId, String eventType, String channel) {
        Boolean allowed = jdbc.queryForObject("""
                SELECT COALESCE(
                    (SELECT enabled FROM notification_preferences
                      WHERE gym_id = ? AND user_id = ? AND event_type = ? AND channel = ?),
                    TRUE)
                """, Boolean.class, gymId, userId, eventType, channel);
        return Boolean.TRUE.equals(allowed);
    }

    public PreferenceResponse upsert(long gymId, long userId, String eventType, String channel, boolean enabled) {
        jdbc.update("""
                INSERT INTO notification_preferences (gym_id, user_id, event_type, channel, enabled)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (gym_id, user_id, event_type, channel)
                DO UPDATE SET enabled = EXCLUDED.enabled, updated_at = now()
                """, gymId, userId, eventType, channel, enabled);
        return jdbc.queryForObject("""
                SELECT id, event_type, channel, enabled FROM notification_preferences
                 WHERE gym_id = ? AND user_id = ? AND event_type = ? AND channel = ?
                """, MAPPER, gymId, userId, eventType, channel);
    }
}
