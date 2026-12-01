package app.powerzone.assignments;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class AssignmentRepository {

    private static final String SELECT = """
            SELECT a.id, a.gym_id, a.routine_id, r.name AS routine_name,
                   a.user_id,
                   (u.first_name || ' ' || u.last_name) AS member_name,
                   a.assigned_by,
                   NULLIF(trim(COALESCE(ab.first_name, '') || ' ' || COALESCE(ab.last_name, '')), '') AS assigned_by_name,
                   a.status, a.notes, a.created_at, a.updated_at
              FROM routine_assignments a
              JOIN routines r ON r.id = a.routine_id
              JOIN users u ON u.id = a.user_id
              LEFT JOIN users ab ON ab.id = a.assigned_by
            """;

    private static final RowMapper<AssignmentResponse> MAPPER = (rs, rowNum) -> new AssignmentResponse(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getLong("routine_id"),
            rs.getString("routine_name"),
            rs.getLong("user_id"),
            rs.getString("member_name"),
            nullableLong(rs.getObject("assigned_by")),
            rs.getString("assigned_by_name"),
            rs.getString("status"),
            rs.getString("notes"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    private final JdbcTemplate jdbc;

    public AssignmentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insert(long gymId, long routineId, long userId, long assignedBy, String notes) {
        Long id = jdbc.query("""
                INSERT INTO routine_assignments (gym_id, routine_id, user_id, assigned_by, notes)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """,
                rs -> rs.next() ? rs.getLong("id") : null,
                gymId, routineId, userId, assignedBy, notes);
        if (id == null) {
            throw new IllegalStateException("No se pudo obtener el id de la asignacion");
        }
        return id;
    }

    public Optional<AssignmentResponse> findById(long id) {
        return jdbc.query(SELECT + " WHERE a.id = ?", MAPPER, id).stream().findFirst();
    }

    public Optional<AssignmentResponse> findByIdAndGym(long id, long gymId) {
        return jdbc.query(SELECT + " WHERE a.id = ? AND a.gym_id = ?", MAPPER, id, gymId)
                .stream().findFirst();
    }

    public List<AssignmentResponse> findActiveByUser(long userId) {
        return jdbc.query(SELECT + " WHERE a.user_id = ? AND a.status = 'ACTIVE'"
                + " ORDER BY a.created_at DESC", MAPPER, userId);
    }

    public List<AssignmentResponse> findByGym(long gymId) {
        return jdbc.query(SELECT + " WHERE a.gym_id = ? ORDER BY a.created_at DESC",
                MAPPER, gymId);
    }

    public boolean existsActive(long routineId, long userId) {
        Boolean exists = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM routine_assignments
                     WHERE routine_id = ? AND user_id = ? AND status = 'ACTIVE')
                """, Boolean.class, routineId, userId);
        return Boolean.TRUE.equals(exists);
    }

    /** Marca como reemplazadas las asignaciones activas de la misma rutina y miembro. */
    public int replaceActive(long routineId, long userId) {
        return jdbc.update("""
                UPDATE routine_assignments
                   SET status = 'REPLACED'
                 WHERE routine_id = ? AND user_id = ? AND status = 'ACTIVE'
                """, routineId, userId);
    }

    public int markRemoved(long id) {
        return jdbc.update("""
                UPDATE routine_assignments
                   SET status = 'REMOVED'
                 WHERE id = ? AND status = 'ACTIVE'
                """, id);
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
