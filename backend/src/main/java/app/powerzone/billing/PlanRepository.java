package app.powerzone.billing;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Catalogo de planes de membresia del gimnasio. */
@Repository
public class PlanRepository {

    private static final RowMapper<Plan> MAPPER = (rs, rowNum) -> new Plan(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getString("code"),
            rs.getString("name"),
            rs.getString("description"),
            rs.getInt("price_cents"),
            rs.getString("currency"),
            rs.getInt("duration_days"),
            rs.getBoolean("active"));

    private final JdbcTemplate jdbc;

    public PlanRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Plan> findActiveByGym(long gymId) {
        return jdbc.query("""
                SELECT id, gym_id, code, name, description, price_cents, currency,
                       duration_days, active
                  FROM membership_plans
                 WHERE gym_id = ? AND active = TRUE
                 ORDER BY duration_days, price_cents
                """, MAPPER, gymId);
    }

    public Optional<Plan> findActiveById(long planId, long gymId) {
        return jdbc.query("""
                SELECT id, gym_id, code, name, description, price_cents, currency,
                       duration_days, active
                  FROM membership_plans
                 WHERE id = ? AND gym_id = ? AND active = TRUE
                """, MAPPER, planId, gymId).stream().findFirst();
    }

    public List<Plan> findAllByGym(long gymId) {
        return jdbc.query("""
                SELECT id, gym_id, code, name, description, price_cents, currency,
                       duration_days, active
                  FROM membership_plans
                 WHERE gym_id = ?
                 ORDER BY active DESC, duration_days, price_cents
                """, MAPPER, gymId);
    }

    public Optional<Plan> findById(long planId, long gymId) {
        return jdbc.query("""
                SELECT id, gym_id, code, name, description, price_cents, currency,
                       duration_days, active
                  FROM membership_plans
                 WHERE id = ? AND gym_id = ?
                """, MAPPER, planId, gymId).stream().findFirst();
    }

    public long insert(long gymId, app.powerzone.billing.dto.PlanUpsertRequest r) {
        Long id = jdbc.query("""
                INSERT INTO membership_plans (gym_id, code, name, description, price_cents, currency, duration_days, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """, rs -> rs.next() ? rs.getLong("id") : null,
                gymId, r.code().trim().toUpperCase(), r.name().trim(), blank(r.description()),
                r.priceCents(), r.currency().trim().toUpperCase(), r.durationDays(), r.active() == null || r.active());
        if (id == null) throw new IllegalStateException("No se pudo crear el plan");
        return id;
    }

    public void update(long planId, long gymId, app.powerzone.billing.dto.PlanUpsertRequest r) {
        jdbc.update("""
                UPDATE membership_plans
                   SET code=?, name=?, description=?, price_cents=?, currency=?, duration_days=?, active=?
                 WHERE id=? AND gym_id=?
                """, r.code().trim().toUpperCase(), r.name().trim(), blank(r.description()),
                r.priceCents(), r.currency().trim().toUpperCase(), r.durationDays(), r.active() == null || r.active(),
                planId, gymId);
    }

    private static String blank(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}
