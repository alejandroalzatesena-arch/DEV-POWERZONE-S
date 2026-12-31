package app.powerzone.notifications;

import app.powerzone.notifications.dto.NotificationDtos.PushSubscriptionRequest;
import app.powerzone.notifications.dto.NotificationDtos.PushSubscriptionResponse;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class PushSubscriptionRepository {

    public record Subscription(long id, long gymId, long userId, String endpoint, String p256dh, String auth) {
    }

    private static final RowMapper<Subscription> MAPPER = (rs, rowNum) -> new Subscription(
            rs.getLong("id"), rs.getLong("gym_id"), rs.getLong("user_id"),
            rs.getString("endpoint"), rs.getString("p256dh"), rs.getString("auth"));

    private final JdbcTemplate jdbc;

    public PushSubscriptionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public PushSubscriptionResponse upsert(long gymId, long userId, PushSubscriptionRequest request) {
        jdbc.update("""
                INSERT INTO push_subscriptions (gym_id, user_id, endpoint, p256dh, auth, user_agent, last_used_at)
                VALUES (?, ?, ?, ?, ?, ?, now())
                ON CONFLICT (gym_id, user_id, endpoint)
                DO UPDATE SET p256dh = EXCLUDED.p256dh, auth = EXCLUDED.auth,
                              user_agent = EXCLUDED.user_agent, last_used_at = now()
                """, gymId, userId, request.endpoint(), request.p256dh(), request.auth(), request.userAgent());
        Long id = jdbc.queryForObject("""
                SELECT id FROM push_subscriptions WHERE gym_id = ? AND user_id = ? AND endpoint = ?
                """, Long.class, gymId, userId, request.endpoint());
        return new PushSubscriptionResponse(id == null ? 0L : id, request.endpoint());
    }

    public List<Subscription> findByUser(long gymId, long userId) {
        return jdbc.query("""
                SELECT id, gym_id, user_id, endpoint, p256dh, auth FROM push_subscriptions
                 WHERE gym_id = ? AND user_id = ?
                """, MAPPER, gymId, userId);
    }

    public int delete(long gymId, long userId, String endpoint) {
        return jdbc.update("""
                DELETE FROM push_subscriptions WHERE gym_id = ? AND user_id = ? AND endpoint = ?
                """, gymId, userId, endpoint);
    }

    public int deleteById(long gymId, long id) {
        return jdbc.update("DELETE FROM push_subscriptions WHERE gym_id = ? AND id = ?", gymId, id);
    }
}
