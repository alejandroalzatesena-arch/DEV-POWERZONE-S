package app.powerzone.classes;

import app.powerzone.classes.dto.BookingResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ClassBookingRepository {

    private static final RowMapper<BookingResponse> MAPPER = (rs, rowNum) -> new BookingResponse(
            rs.getLong("id"),
            rs.getLong("session_id"),
            rs.getLong("user_id"),
            rs.getString("status"),
            rs.getString("booking_origin"),
            rs.getTimestamp("booked_at").toInstant(),
            rs.getTimestamp("cancelled_at") == null ? null : rs.getTimestamp("cancelled_at").toInstant(),
            rs.getString("class_name"),
            rs.getString("location"),
            rs.getTimestamp("starts_at").toInstant(),
            rs.getTimestamp("ends_at").toInstant());

    private final JdbcTemplate jdbc;

    public ClassBookingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<BookingResponse> findActiveBySessionAndUser(long gymId, long sessionId, long userId) {
        return jdbc.query(baseSelect() + " WHERE b.gym_id = ? AND b.session_id = ? AND b.user_id = ? AND b.status = 'BOOKED'",
                MAPPER, gymId, sessionId, userId).stream().findFirst();
    }

    public Optional<BookingResponse> findLatestBySessionAndUser(long gymId, long sessionId, long userId) {
        return jdbc.query(baseSelect()
                        + " WHERE b.gym_id = ? AND b.session_id = ? AND b.user_id = ? ORDER BY b.id DESC LIMIT 1",
                MAPPER, gymId, sessionId, userId).stream().findFirst();
    }

    public Optional<BookingResponse> findById(long gymId, long bookingId) {
        return jdbc.query(baseSelect() + " WHERE b.gym_id = ? AND b.id = ?", MAPPER, gymId, bookingId).stream().findFirst();
    }

    public List<BookingResponse> findByUser(long gymId, long userId, Instant from, Instant to) {
        StringBuilder sql = new StringBuilder(baseSelect() + " WHERE b.gym_id = ? AND b.user_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(gymId);
        params.add(userId);
        if (from != null) {
            sql.append(" AND s.starts_at >= ?");
            params.add(Timestamp.from(from));
        }
        if (to != null) {
            sql.append(" AND s.starts_at <= ?");
            params.add(Timestamp.from(to));
        }
        sql.append(" ORDER BY s.starts_at ASC, b.id DESC");
        return jdbc.query(sql.toString(), MAPPER, params.toArray());
    }

    public BookingResponse insert(long gymId, long sessionId, long userId) {
        return insert(gymId, sessionId, userId, "DIRECT");
    }

    public BookingResponse insert(long gymId, long sessionId, long userId, String origin) {
        Long id = jdbc.queryForObject("""
                INSERT INTO class_bookings (gym_id, session_id, user_id, status, booking_origin)
                VALUES (?, ?, ?, 'BOOKED', ?)
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"), gymId, sessionId, userId, origin);
        if (id == null) {
            throw new IllegalStateException("No se pudo crear la reserva");
        }
        return findById(gymId, id).orElseThrow(() -> new IllegalStateException("No se pudo recuperar la reserva creada"));
    }

    public Optional<BookingResponse> cancelActive(long gymId, long sessionId, long userId) {
        return cancelActive(gymId, sessionId, userId, null, null);
    }

    public Optional<BookingResponse> cancelActive(long gymId, long sessionId, long userId, Long cancelledBy, String reason) {
        return jdbc.query("""
                UPDATE class_bookings
                   SET status = 'CANCELLED', cancelled_at = now(), cancelled_by = ?, cancellation_reason = ?
                 WHERE gym_id = ? AND session_id = ? AND user_id = ? AND status = 'BOOKED'
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"), cancelledBy, reason, gymId, sessionId, userId).stream()
                .findFirst()
                .flatMap(id -> findById(gymId, id));
    }

    public int countActiveFutureByUser(long gymId, long userId, Instant now) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM class_bookings b
                  JOIN class_sessions s ON s.id = b.session_id
                 WHERE b.gym_id = ? AND b.user_id = ? AND b.status = 'BOOKED'
                   AND s.starts_at >= ?
                """, Integer.class, gymId, userId, Timestamp.from(now));
        return count == null ? 0 : count;
    }

    public boolean hasOverlappingBooking(long gymId, long userId, Instant startsAt, Instant endsAt) {
        Boolean exists = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM class_bookings b
                    JOIN class_sessions s ON s.id = b.session_id
                     WHERE b.gym_id = ? AND b.user_id = ? AND b.status = 'BOOKED'
                       AND s.starts_at < ? AND s.ends_at > ?
                )
                """, Boolean.class, gymId, userId, Timestamp.from(endsAt), Timestamp.from(startsAt));
        return Boolean.TRUE.equals(exists);
    }

    private static String baseSelect() {
        return """
                SELECT b.id, b.session_id, b.user_id, b.status, b.booking_origin, b.booked_at, b.cancelled_at,
                       c.name AS class_name, c.location, s.starts_at, s.ends_at
                  FROM class_bookings b
                  JOIN class_sessions s ON s.id = b.session_id
                  JOIN group_classes c ON c.id = s.class_id
                """;
    }
}
