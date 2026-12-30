package app.powerzone.classes;

import app.powerzone.classes.dto.GroupClassRequest;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class GroupClassRepository {

    private static final RowMapper<GroupClass> MAPPER = (rs, rowNum) -> new GroupClass(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getString("name"),
            rs.getString("description"),
            (Long) rs.getObject("trainer_id"),
            rs.getString("location"),
            rs.getInt("capacity"),
            rs.getString("status"),
            rs.getTimestamp("created_at").toInstant());

    private final JdbcTemplate jdbc;

    public GroupClassRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<GroupClass> findAll(long gymId) {
        return jdbc.query("""
                SELECT id, gym_id, name, description, trainer_id, location, capacity, status, created_at
                  FROM group_classes
                 WHERE gym_id = ?
                 ORDER BY created_at DESC, id DESC
                """, MAPPER, gymId);
    }

    public Optional<GroupClass> findById(long gymId, long id) {
        return jdbc.query("""
                SELECT id, gym_id, name, description, trainer_id, location, capacity, status, created_at
                  FROM group_classes
                 WHERE gym_id = ? AND id = ?
                """, MAPPER, gymId, id).stream().findFirst();
    }

    public GroupClass insert(long gymId, GroupClassRequest request, String status) {
        return jdbc.queryForObject("""
                INSERT INTO group_classes (gym_id, name, description, trainer_id, location, capacity, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                RETURNING id, gym_id, name, description, trainer_id, location, capacity, status, created_at
                """, MAPPER, gymId, trim(request.name()), trimToNull(request.description()), request.trainerId(),
                trimToNull(request.location()), request.capacity(), status);
    }

    public Optional<GroupClass> update(long gymId, long id, GroupClassRequest request, String status) {
        return jdbc.query("""
                UPDATE group_classes
                   SET name = ?, description = ?, trainer_id = ?, location = ?, capacity = ?, status = ?
                 WHERE gym_id = ? AND id = ?
                RETURNING id, gym_id, name, description, trainer_id, location, capacity, status, created_at
                """, MAPPER, trim(request.name()), trimToNull(request.description()), request.trainerId(),
                trimToNull(request.location()), request.capacity(), status, gymId, id).stream().findFirst();
    }

    public boolean exists(long gymId, long id) {
        Boolean exists = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM group_classes WHERE gym_id = ? AND id = ?)",
                Boolean.class, gymId, id);
        return Boolean.TRUE.equals(exists);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
