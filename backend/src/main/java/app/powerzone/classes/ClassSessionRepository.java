package app.powerzone.classes;

import app.powerzone.classes.dto.ClassSessionRequest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ClassSessionRepository {

    private static final RowMapper<ClassSession> MAPPER = (rs, rowNum) -> new ClassSession(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getLong("class_id"),
            (Long) rs.getObject("trainer_id"),
            rs.getTimestamp("starts_at").toInstant(),
            rs.getTimestamp("ends_at").toInstant(),
            rs.getInt("capacity"),
            rs.getString("status"),
            rs.getString("notes"),
            rs.getString("class_name"),
            rs.getString("location"),
            rs.getString("trainer_name"));

    private final JdbcTemplate jdbc;

    public ClassSessionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ClassSession> search(long gymId, Long classId, Instant from, Instant to) {
        StringBuilder sql = new StringBuilder(baseSelect() + " WHERE s.gym_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(gymId);
        if (classId != null) {
            sql.append(" AND s.class_id = ?");
            params.add(classId);
        }
        if (from != null) {
            sql.append(" AND s.starts_at >= ?");
            params.add(Timestamp.from(from));
        }
        if (to != null) {
            sql.append(" AND s.starts_at <= ?");
            params.add(Timestamp.from(to));
        }
        sql.append(" ORDER BY s.starts_at ASC, s.id ASC");
        return jdbc.query(sql.toString(), MAPPER, params.toArray());
    }

    public Optional<ClassSession> findById(long gymId, long id) {
        return jdbc.query(baseSelect() + " WHERE s.gym_id = ? AND s.id = ?",
                MAPPER, gymId, id).stream().findFirst();
    }

    public long insert(long gymId, long classId, ClassSessionRequest request, String status) {
        Long id = jdbc.queryForObject("""
                INSERT INTO class_sessions (gym_id, class_id, trainer_id, starts_at, ends_at, capacity, status, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"),
                gymId, classId, request.trainerId(), Timestamp.from(request.startsAt()), Timestamp.from(request.endsAt()),
                request.capacity(), status, trimToNull(request.notes()));
        if (id == null) {
            throw new IllegalStateException("No se pudo crear la sesion");
        }
        return id;
    }

    public ClassSession getInserted(long gymId, long id) {
        return findById(gymId, id).orElseThrow(() -> new IllegalStateException("No se pudo recuperar la sesion creada"));
    }

    public Optional<ClassSession> update(long gymId, long id, long classId, ClassSessionRequest request, String status) {
        jdbc.update("""
                UPDATE class_sessions
                   SET class_id = ?, trainer_id = ?, starts_at = ?, ends_at = ?, capacity = ?, status = ?, notes = ?
                 WHERE gym_id = ? AND id = ?
                """, classId, request.trainerId(), Timestamp.from(request.startsAt()), Timestamp.from(request.endsAt()),
                request.capacity(), status, trimToNull(request.notes()), gymId, id);
        return findById(gymId, id);
    }

    public Optional<ClassSession> updateStatus(long gymId, long id, String status) {
        jdbc.update("UPDATE class_sessions SET status = ? WHERE gym_id = ? AND id = ?", status, gymId, id);
        return findById(gymId, id);
    }

    public boolean existsOverlap(long gymId, Long trainerId, Instant startsAt, Instant endsAt, Long excludeSessionId) {
        if (trainerId == null) {
            return false;
        }
        StringBuilder sql = new StringBuilder("""
                SELECT EXISTS (
                    SELECT 1 FROM class_sessions
                     WHERE gym_id = ?
                       AND trainer_id = ?
                       AND status = 'SCHEDULED'
                       AND starts_at < ?
                       AND ends_at > ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(gymId);
        params.add(trainerId);
        params.add(Timestamp.from(endsAt));
        params.add(Timestamp.from(startsAt));
        if (excludeSessionId != null) {
            sql.append(" AND id <> ?");
            params.add(excludeSessionId);
        }
        sql.append(")");
        Boolean exists = jdbc.queryForObject(sql.toString(), Boolean.class, params.toArray());
        return Boolean.TRUE.equals(exists);
    }

    public void lockGym(long gymId) {
        jdbc.queryForObject("SELECT id FROM gyms WHERE id = ? FOR UPDATE", Long.class, gymId);
    }

    private static String baseSelect() {
        return """
                SELECT s.id, s.gym_id, s.class_id, s.trainer_id, s.starts_at, s.ends_at,
                       s.capacity, s.status, s.notes,
                       c.name AS class_name, c.location,
                       CASE WHEN u.id IS NULL THEN NULL ELSE u.first_name || ' ' || u.last_name END AS trainer_name
                  FROM class_sessions s
                  JOIN group_classes c ON c.id = s.class_id
                  LEFT JOIN users u ON u.id = s.trainer_id
                """;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

