package app.powerzone.notifications;

import app.powerzone.notifications.dto.NotificationDtos.DeliveryResponse;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationDeliveryRepository {

    private static final RowMapper<DeliveryResponse> MAPPER = (rs, rowNum) -> new DeliveryResponse(
            rs.getLong("id"), rs.getLong("notification_id"), rs.getLong("user_id"),
            rs.getString("channel"), rs.getString("status"), rs.getString("detail"),
            rs.getTimestamp("created_at").toInstant());

    private final JdbcTemplate jdbc;

    public NotificationDeliveryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(long gymId, long notificationId, long userId, String channel, String status, String detail) {
        jdbc.update("""
                INSERT INTO notification_deliveries (gym_id, notification_id, user_id, channel, status, detail)
                VALUES (?, ?, ?, ?, ?, ?)
                """, gymId, notificationId, userId, channel, status, detail);
    }

    public List<DeliveryResponse> findRecent(long gymId, int limit) {
        return jdbc.query("""
                SELECT id, notification_id, user_id, channel, status, detail, created_at
                  FROM notification_deliveries WHERE gym_id = ?
                 ORDER BY created_at DESC, id DESC LIMIT ?
                """, MAPPER, gymId, limit);
    }
}
