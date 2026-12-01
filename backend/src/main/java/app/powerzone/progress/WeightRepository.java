package app.powerzone.progress;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class WeightRepository {

    private static final RowMapper<WeightEntry> MAPPER = (rs, rowNum) -> new WeightEntry(
            rs.getLong("id"),
            rs.getDate("measured_on").toLocalDate(),
            rs.getBigDecimal("weight_kg"),
            rs.getString("notes"));

    private final JdbcTemplate jdbc;

    public WeightRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public WeightEntry upsert(long gymId, long userId, LocalDate date,
                              BigDecimal weightKg, String notes) {
        return jdbc.query("""
                INSERT INTO body_weight_entries (gym_id, user_id, measured_on, weight_kg, notes)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (user_id, measured_on) DO UPDATE
                   SET weight_kg = EXCLUDED.weight_kg,
                       notes = EXCLUDED.notes
                RETURNING id, measured_on, weight_kg, notes
                """, MAPPER, gymId, userId, date, weightKg, notes).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("No se pudo guardar el peso"));
    }

    public List<WeightEntry> list(long userId, int limit) {
        return jdbc.query("""
                SELECT id, measured_on, weight_kg, notes
                  FROM body_weight_entries
                 WHERE user_id = ?
                 ORDER BY measured_on DESC
                 LIMIT ?
                """, MAPPER, userId, Math.max(1, Math.min(limit, 365)));
    }

    public Optional<WeightEntry> latest(long userId) {
        return list(userId, 1).stream().findFirst();
    }
}
