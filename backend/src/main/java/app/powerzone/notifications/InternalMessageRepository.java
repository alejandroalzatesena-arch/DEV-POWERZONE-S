package app.powerzone.notifications;

import app.powerzone.notifications.dto.InternalMessageDtos.MessageResponse;
import app.powerzone.notifications.dto.InternalMessageDtos.RecipientResponse;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class InternalMessageRepository {

    private static final String BASE_SELECT = """
            SELECT m.id, m.sender_id, u.first_name || ' ' || u.last_name AS sender_name,
                   m.audience_type, m.target_role, m.title, m.body, m.attachment_url,
                   m.link, m.template_code, m.sent_at,
                   (SELECT COUNT(*) FROM internal_message_recipients r
                     WHERE r.gym_id = m.gym_id AND r.message_id = m.id) AS recipient_count,
                   (SELECT COUNT(*) FROM internal_message_recipients r
                     WHERE r.gym_id = m.gym_id AND r.message_id = m.id AND r.read_at IS NOT NULL) AS read_count,
                   (SELECT COUNT(*) FROM internal_message_recipients r
                     WHERE r.gym_id = m.gym_id AND r.message_id = m.id AND r.ack_at IS NOT NULL) AS ack_count,
                   mr.read_at AS my_read_at, mr.ack_at AS my_ack_at
              FROM internal_messages m
              JOIN users u ON u.id = m.sender_id
              LEFT JOIN internal_message_recipients mr
                ON mr.gym_id = m.gym_id AND mr.message_id = m.id AND mr.user_id = ?
            """;

    private final RowMapper<MessageResponse> mapper = (rs, rowNum) -> new MessageResponse(
            rs.getLong("id"), rs.getLong("sender_id"), rs.getString("sender_name"),
            rs.getString("audience_type"), rs.getString("target_role"),
            rs.getString("title"), rs.getString("body"), rs.getString("attachment_url"),
            rs.getString("link"), rs.getString("template_code"),
            rs.getTimestamp("sent_at").toInstant(),
            rs.getLong("recipient_count"), rs.getLong("read_count"), rs.getLong("ack_count"),
            rs.getObject("my_read_at", java.sql.Timestamp.class) != null,
            rs.getObject("my_ack_at", java.sql.Timestamp.class) != null);

    private static final RowMapper<RecipientResponse> RECIPIENT_MAPPER = (rs, rowNum) -> new RecipientResponse(
            rs.getLong("message_id"), rs.getLong("user_id"), rs.getString("user_name"),
            rs.getTimestamp("read_at") == null ? null : rs.getTimestamp("read_at").toInstant(),
            rs.getTimestamp("ack_at") == null ? null : rs.getTimestamp("ack_at").toInstant(),
            rs.getTimestamp("delivered_at") == null ? null : rs.getTimestamp("delivered_at").toInstant());

    private final JdbcTemplate jdbc;

    public InternalMessageRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insert(long gymId, long senderId, String audienceType, String targetRole,
                       String title, String body, String attachmentUrl, String link, String templateCode) {
        Long id = jdbc.queryForObject("""
                INSERT INTO internal_messages
                    (gym_id, sender_id, audience_type, target_role, title, body, attachment_url, link, template_code)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"),
                gymId, senderId, audienceType, targetRole, title, body, attachmentUrl, link, templateCode);
        if (id == null) {
            throw new IllegalStateException("No se pudo crear el mensaje interno");
        }
        return id;
    }

    public void insertRecipient(long gymId, long messageId, long userId) {
        jdbc.update("""
                INSERT INTO internal_message_recipients (gym_id, message_id, user_id, delivered_at)
                VALUES (?, ?, ?, now())
                ON CONFLICT (gym_id, message_id, user_id) DO NOTHING
                """, gymId, messageId, userId);
    }

    public List<MessageResponse> inbox(long gymId, long userId, boolean onlyUnread, int limit) {
        String sql = BASE_SELECT
                + " WHERE m.gym_id = ? AND mr.user_id = ?"
                + (onlyUnread ? " AND mr.read_at IS NULL" : "")
                + " ORDER BY m.sent_at DESC, m.id DESC LIMIT ?";
        return jdbc.query(sql, mapper, userId, gymId, userId, Math.max(1, Math.min(limit, 100)));
    }

    public List<MessageResponse> sent(long gymId, int limit) {
        String sql = BASE_SELECT + " WHERE m.gym_id = ? ORDER BY m.sent_at DESC, m.id DESC LIMIT ?";
        return jdbc.query(sql, mapper, 0L, gymId, Math.max(1, Math.min(limit, 100)));
    }

    public Optional<MessageResponse> findById(long gymId, long messageId, long userId) {
        return jdbc.query(BASE_SELECT + " WHERE m.gym_id = ? AND m.id = ?",
                mapper, userId, gymId, messageId).stream().findFirst();
    }

    public List<RecipientResponse> recipients(long gymId, long messageId) {
        return jdbc.query("""
                SELECT r.message_id, r.user_id, u.first_name || ' ' || u.last_name AS user_name,
                       r.read_at, r.ack_at, r.delivered_at
                  FROM internal_message_recipients r
                  JOIN users u ON u.id = r.user_id
                 WHERE r.gym_id = ? AND r.message_id = ?
                 ORDER BY u.last_name, u.first_name
                """, RECIPIENT_MAPPER, gymId, messageId);
    }

    public int markRead(long gymId, long messageId, long userId) {
        return jdbc.update("""
                UPDATE internal_message_recipients SET read_at = COALESCE(read_at, now())
                 WHERE gym_id = ? AND message_id = ? AND user_id = ?
                """, gymId, messageId, userId);
    }

    public int markAck(long gymId, long messageId, long userId) {
        return jdbc.update("""
                UPDATE internal_message_recipients
                   SET ack_at = COALESCE(ack_at, now()), read_at = COALESCE(read_at, now())
                 WHERE gym_id = ? AND message_id = ? AND user_id = ?
                """, gymId, messageId, userId);
    }

    public long unreadCount(long gymId, long userId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM internal_message_recipients
                 WHERE gym_id = ? AND user_id = ? AND read_at IS NULL
                """, Long.class, gymId, userId);
        return count == null ? 0L : count;
    }
}
