package app.powerzone.classes;

import app.powerzone.classes.dto.ClassNotificationResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ClassNotificationRepository {

    private static final RowMapper<ClassNotificationResponse> MAPPER = (rs, rowNum) -> new ClassNotificationResponse(
            rs.getLong("id"),
            rs.getString("type"),
            rs.getLong("session_id"),
            (Long) rs.getObject("booking_id"),
            rs.getString("title"),
            rs.getString("message"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("read_at") == null ? null : rs.getTimestamp("read_at").toInstant());

    private final JdbcTemplate jdbc;

    public ClassNotificationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Inserta una notificacion dentro de la aplicacion; ignora duplicados por evento/usuario/sesion. */
    public Optional<ClassNotificationResponse> insertOnce(long gymId, long userId, long sessionId,
                                                          Long bookingId, String type, String title, String message) {
        return jdbc.query("""
                INSERT INTO class_notifications (gym_id, user_id, session_id, booking_id, type, title, message)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (gym_id, user_id, session_id, type) DO NOTHING
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"), gymId, userId, sessionId, bookingId, type, title, message)
                .stream().findFirst()
                .flatMap(id -> findById(gymId, id));
    }

    public List<ClassNotificationResponse> findByUser(long gymId, long userId) {
        return jdbc.query("""
                SELECT id, type, session_id, booking_id, title, message, created_at, read_at
                  FROM class_notifications
                 WHERE gym_id = ? AND user_id = ?
                ORDER BY created_at DESC, id DESC LIMIT 50
                """, MAPPER, gymId, userId);
    }

    public Optional<ClassNotificationResponse> markRead(long gymId, long userId, long id) {
        return jdbc.query("""
                UPDATE class_notifications SET read_at = now()
                 WHERE gym_id = ? AND user_id = ? AND id = ? AND read_at IS NULL
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"), gymId, userId, id).stream().findFirst()
                .flatMap(ignored -> findById(gymId, id));
    }

    private Optional<ClassNotificationResponse> findById(long gymId, long id) {
        return jdbc.query("""
                SELECT id, type, session_id, booking_id, title, message, created_at, read_at
                  FROM class_notifications WHERE gym_id = ? AND id = ?
                """, MAPPER, gymId, id).stream().findFirst();
    }
}
