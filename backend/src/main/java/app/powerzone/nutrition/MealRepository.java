package app.powerzone.nutrition;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class MealRepository {

    private static final String SELECT = """
            SELECT m.id, m.entry_date, m.meal_type, m.food_id,
                   f.name AS food_name, f.serving, m.quantity,
                   ROUND(f.calories * m.quantity) AS calories,
                   ROUND(f.protein_g * m.quantity, 1) AS protein_g,
                   ROUND(f.carbs_g * m.quantity, 1) AS carbs_g,
                   ROUND(f.fat_g * m.quantity, 1) AS fat_g,
                   m.notes
              FROM meal_entries m
              JOIN foods f ON f.id = m.food_id
            """;

    private static final RowMapper<MealEntryResponse> MAPPER = (rs, rowNum) -> new MealEntryResponse(
            rs.getLong("id"),
            rs.getObject("entry_date", LocalDate.class),
            rs.getString("meal_type"),
            rs.getLong("food_id"),
            rs.getString("food_name"),
            rs.getString("serving"),
            rs.getBigDecimal("quantity"),
            rs.getBigDecimal("calories"),
            rs.getBigDecimal("protein_g"),
            rs.getBigDecimal("carbs_g"),
            rs.getBigDecimal("fat_g"),
            rs.getString("notes"));

    private final JdbcTemplate jdbc;

    public MealRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long insert(long gymId,
                       long userId,
                       LocalDate entryDate,
                       String mealType,
                       long foodId,
                       BigDecimal quantity,
                       String notes) {
        Long id = jdbc.query("""
                INSERT INTO meal_entries (gym_id, user_id, entry_date, meal_type, food_id, quantity, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """,
                rs -> rs.next() ? rs.getLong("id") : null,
                gymId, userId, entryDate, mealType, foodId, quantity, notes);
        if (id == null) {
            throw new IllegalStateException("No se pudo obtener el id de la comida");
        }
        return id;
    }

    public Optional<MealEntryResponse> findByIdAndUser(long id, long userId) {
        return jdbc.query(SELECT + " WHERE m.id = ? AND m.user_id = ?", MAPPER, id, userId)
                .stream().findFirst();
    }

    public List<MealEntryResponse> findByUserAndDate(long userId, LocalDate date) {
        return jdbc.query(
                SELECT + " WHERE m.user_id = ? AND m.entry_date = ? ORDER BY m.created_at",
                MAPPER, userId, date);
    }

    public void delete(long id, long userId) {
        jdbc.update("DELETE FROM meal_entries WHERE id = ? AND user_id = ?", id, userId);
    }
}
