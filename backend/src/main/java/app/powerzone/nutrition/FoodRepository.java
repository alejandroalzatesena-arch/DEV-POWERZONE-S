package app.powerzone.nutrition;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class FoodRepository {

    private static final RowMapper<Food> MAPPER = (rs, rowNum) -> new Food(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("category"),
            rs.getString("serving"),
            rs.getInt("calories"),
            rs.getBigDecimal("protein_g"),
            rs.getBigDecimal("carbs_g"),
            rs.getBigDecimal("fat_g"),
            rs.getBoolean("active"));

    private final JdbcTemplate jdbc;

    public FoodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Catalogo global mas los alimentos personalizados del propio usuario. */
    public List<Food> search(String term, long userId) {
        if (term == null || term.isBlank()) {
            return jdbc.query(
                    "SELECT * FROM foods WHERE active = TRUE"
                            + " AND (custom = FALSE OR created_by = ?)"
                            + " ORDER BY custom DESC, category, name",
                    MAPPER, userId);
        }
        String like = "%" + term.trim().toLowerCase() + "%";
        return jdbc.query(
                "SELECT * FROM foods WHERE active = TRUE"
                        + " AND (custom = FALSE OR created_by = ?)"
                        + " AND (lower(name) LIKE ? OR lower(category) LIKE ?)"
                        + " ORDER BY custom DESC, category, name",
                MAPPER, userId, like, like);
    }

    public Optional<Food> findById(long id) {
        return jdbc.query("SELECT * FROM foods WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    /** Un usuario solo puede usar alimentos globales o los que el mismo creo. */
    public Optional<Food> findByIdForUser(long id, long userId) {
        return jdbc.query(
                "SELECT * FROM foods WHERE id = ?"
                        + " AND (custom = FALSE OR created_by = ?)",
                MAPPER, id, userId).stream().findFirst();
    }

    public Food insertCustom(long userId,
                             String name,
                             String category,
                             String serving,
                             int calories,
                             BigDecimal proteinG,
                             BigDecimal carbsG,
                             BigDecimal fatG) {
        return jdbc.query("""
                INSERT INTO foods (name, category, serving, calories, protein_g,
                                   carbs_g, fat_g, active, created_by, custom)
                VALUES (?, ?, ?, ?, ?, ?, ?, TRUE, ?, TRUE)
                RETURNING *
                """,
                MAPPER, name, category, serving, calories, proteinG, carbsG, fatG, userId)
                .stream().findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No se pudo crear el alimento personalizado"));
    }

    /** Macros ya multiplicados por la cantidad registrada. */
    public static BigDecimal scaled(BigDecimal perServing, BigDecimal quantity) {
        return perServing.multiply(quantity);
    }
}
