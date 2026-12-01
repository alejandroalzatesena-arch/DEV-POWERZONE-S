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

    public List<Food> search(String term) {
        if (term == null || term.isBlank()) {
            return jdbc.query(
                    "SELECT * FROM foods WHERE active = TRUE ORDER BY category, name", MAPPER);
        }
        String like = "%" + term.trim().toLowerCase() + "%";
        return jdbc.query(
                "SELECT * FROM foods WHERE active = TRUE"
                        + " AND (lower(name) LIKE ? OR lower(category) LIKE ?)"
                        + " ORDER BY category, name",
                MAPPER, like, like);
    }

    public Optional<Food> findById(long id) {
        return jdbc.query("SELECT * FROM foods WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    /** Macros ya multiplicados por la cantidad registrada. */
    public static BigDecimal scaled(BigDecimal perServing, BigDecimal quantity) {
        return perServing.multiply(quantity);
    }
}
