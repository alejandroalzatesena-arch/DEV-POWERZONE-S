package app.powerzone.goals;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class GoalRepository {

    private static final String SELECT = """
            SELECT g.id, g.gym_id, g.user_id, g.title, g.metric, g.exercise_id,
                   x.name AS exercise_name, g.target_value, g.unit, g.due_date,
                   g.status, g.created_at, g.updated_at
              FROM goals g
              LEFT JOIN exercises x ON x.id = g.exercise_id
            """;

    private static final RowMapper<Goal> MAPPER = (rs, rowNum) -> new Goal(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getLong("user_id"),
            rs.getString("title"),
            rs.getString("metric"),
            nullableLong(rs.getObject("exercise_id")),
            rs.getString("exercise_name"),
            rs.getBigDecimal("target_value"),
            rs.getString("unit"),
            rs.getObject("due_date", LocalDate.class),
            rs.getString("status"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    private final JdbcTemplate jdbc;

    public GoalRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insert(long gymId,
                       long userId,
                       String title,
                       String metric,
                       Long exerciseId,
                       BigDecimal targetValue,
                       String unit,
                       LocalDate dueDate) {
        Long id = jdbc.query("""
                INSERT INTO goals (gym_id, user_id, title, metric, exercise_id,
                                   target_value, unit, due_date)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """,
                rs -> rs.next() ? rs.getLong("id") : null,
                gymId, userId, title, metric, exerciseId, targetValue, unit, dueDate);
        if (id == null) {
            throw new IllegalStateException("No se pudo obtener el id de la meta");
        }
        return id;
    }

    public Optional<Goal> findByIdAndUser(long id, long userId) {
        return jdbc.query(SELECT + " WHERE g.id = ? AND g.user_id = ?", MAPPER, id, userId)
                .stream().findFirst();
    }

    public List<Goal> findByUser(long userId) {
        return jdbc.query(SELECT + " WHERE g.user_id = ? ORDER BY g.created_at DESC",
                MAPPER, userId);
    }

    public void updateStatus(long id, long userId, String status) {
        jdbc.update("UPDATE goals SET status = ? WHERE id = ? AND user_id = ?",
                status, id, userId);
    }

    public void delete(long id, long userId) {
        jdbc.update("DELETE FROM goals WHERE id = ? AND user_id = ?", id, userId);
    }

    public int countCompleted(long userId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM goals WHERE user_id = ? AND status = 'COMPLETED'",
                Integer.class, userId);
        return count == null ? 0 : count;
    }

    /** Avance actual de la meta segun su metrica. */
    public BigDecimal currentValue(long userId, String metric, Long exerciseId) {
        BigDecimal value = switch (metric) {
            case "BODY_WEIGHT" -> jdbc.query(
                    "SELECT weight_kg FROM users WHERE id = ?",
                    rs -> rs.next() ? rs.getBigDecimal("weight_kg") : null,
                    userId);
            case "SESSIONS" -> {
                Integer count = jdbc.queryForObject(
                        "SELECT COUNT(*) FROM exercise_progress WHERE user_id = ?",
                        Integer.class, userId);
                yield BigDecimal.valueOf(count == null ? 0 : count);
            }
            case "EXERCISE_WEIGHT" -> jdbc.query(
                    "SELECT MAX(weight_kg) FROM exercise_progress WHERE user_id = ? AND exercise_id = ?",
                    rs -> rs.next() ? rs.getBigDecimal(1) : null,
                    userId, exerciseId);
            default -> null;
        };
        return value == null ? BigDecimal.ZERO : value;
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
