package app.powerzone.nutrition;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class NutritionTargetRepository {

    private static final RowMapper<NutritionTarget> MAPPER = (rs, rowNum) -> new NutritionTarget(
            rs.getLong("user_id"),
            rs.getInt("calories"),
            rs.getBigDecimal("protein_g"),
            rs.getBigDecimal("carbs_g"),
            rs.getBigDecimal("fat_g"));

    private final JdbcTemplate jdbc;

    public NutritionTargetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<NutritionTarget> findByUser(long userId) {
        return jdbc.query(
                "SELECT user_id, calories, protein_g, carbs_g, fat_g"
                        + " FROM nutrition_targets WHERE user_id = ?",
                MAPPER, userId).stream().findFirst();
    }

    public NutritionTarget upsert(long gymId,
                                  long userId,
                                  int calories,
                                  BigDecimal proteinG,
                                  BigDecimal carbsG,
                                  BigDecimal fatG) {
        return jdbc.query("""
                INSERT INTO nutrition_targets (gym_id, user_id, calories, protein_g, carbs_g, fat_g)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (user_id) DO UPDATE
                   SET calories = EXCLUDED.calories,
                       protein_g = EXCLUDED.protein_g,
                       carbs_g = EXCLUDED.carbs_g,
                       fat_g = EXCLUDED.fat_g,
                       updated_at = now()
                RETURNING user_id, calories, protein_g, carbs_g, fat_g
                """,
                MAPPER, gymId, userId, calories, proteinG, carbsG, fatG).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No se pudo guardar el objetivo nutricional"));
    }
}
