package app.powerzone.gyms;

import app.powerzone.common.ApiException;
import app.powerzone.gyms.dto.GymRequest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class GymRepository {

    private static final RowMapper<Gym> MAPPER = GymRepository::map;

    private final JdbcTemplate jdbc;

    public GymRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long defaultGymId() {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM gyms WHERE active = TRUE ORDER BY id LIMIT 1", Long.class);
        if (ids.isEmpty()) {
            throw ApiException.notFound("GYM_NOT_FOUND", "No hay un gimnasio activo configurado.");
        }
        return ids.get(0);
    }

    public boolean exists(long gymId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM gyms WHERE id = ? AND active = TRUE", Integer.class, gymId);
        return count != null && count > 0;
    }

    public Optional<String> findName(long gymId) {
        return jdbc.query("SELECT name FROM gyms WHERE id = ?",
                (rs, rowNum) -> rs.getString("name"), gymId).stream().findFirst();
    }

    public List<Gym> findAll() {
        return jdbc.query(baseSelect() + " ORDER BY id", MAPPER);
    }

    public Optional<Gym> findById(long id) {
        return jdbc.query(baseSelect() + " WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public Optional<Gym> findActiveById(long id) {
        return jdbc.query(baseSelect() + " WHERE id = ? AND active = TRUE", MAPPER, id)
                .stream().findFirst();
    }

    public Optional<Gym> findBySlug(String slug) {
        return jdbc.query(baseSelect() + " WHERE slug = ?", MAPPER, slug).stream().findFirst();
    }

    public long insert(GymRequest request) {
        Long id = jdbc.query("""
                INSERT INTO gyms (name, slug, legal_name, email, phone, address, city, country, timezone,
                                  logo_url, primary_color, accent_color, opening_time, closing_time,
                                  max_capacity, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """,
                rs -> rs.next() ? rs.getLong("id") : null,
                request.name().trim(),
                request.slug().trim().toLowerCase(),
                blankToNull(request.legalName()),
                blankToNull(request.email()),
                blankToNull(request.phone()),
                blankToNull(request.address()),
                blankToNull(request.city()),
                defaultString(request.country(), "CO"),
                request.timezone().trim(),
                blankToNull(request.logoUrl()),
                defaultString(request.primaryColor(), "#E53935"),
                defaultString(request.accentColor(), "#111827"),
                Time.valueOf(defaultTime(request.openingTime(), LocalTime.of(5, 0))),
                Time.valueOf(defaultTime(request.closingTime(), LocalTime.of(22, 0))),
                request.maxCapacity() == null ? 200 : request.maxCapacity(),
                request.active() == null || request.active());
        if (id == null) {
            throw new IllegalStateException("No se pudo crear el gimnasio");
        }
        return id;
    }

    public void update(long id, GymRequest request) {
        jdbc.update("""
                UPDATE gyms
                   SET name = ?, slug = ?, legal_name = ?, email = ?, phone = ?, address = ?,
                       city = ?, country = ?, timezone = ?, logo_url = ?, primary_color = ?,
                       accent_color = ?, opening_time = ?, closing_time = ?, max_capacity = ?, active = ?
                 WHERE id = ?
                """,
                request.name().trim(),
                request.slug().trim().toLowerCase(),
                blankToNull(request.legalName()),
                blankToNull(request.email()),
                blankToNull(request.phone()),
                blankToNull(request.address()),
                blankToNull(request.city()),
                defaultString(request.country(), "CO"),
                request.timezone().trim(),
                blankToNull(request.logoUrl()),
                defaultString(request.primaryColor(), "#E53935"),
                defaultString(request.accentColor(), "#111827"),
                Time.valueOf(defaultTime(request.openingTime(), LocalTime.of(5, 0))),
                Time.valueOf(defaultTime(request.closingTime(), LocalTime.of(22, 0))),
                request.maxCapacity() == null ? 200 : request.maxCapacity(),
                request.active() == null || request.active(),
                id);
    }

    private static String baseSelect() {
        return """
                SELECT id, name, slug, legal_name, email, phone, address, city, country, timezone,
                       logo_url, primary_color, accent_color, opening_time, closing_time,
                       max_capacity, active, created_at, updated_at
                  FROM gyms
                """;
    }

    private static Gym map(ResultSet rs, int rowNum) throws SQLException {
        return new Gym(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("slug"),
                rs.getString("legal_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("address"),
                rs.getString("city"),
                rs.getString("country"),
                rs.getString("timezone"),
                rs.getString("logo_url"),
                rs.getString("primary_color"),
                rs.getString("accent_color"),
                rs.getTime("opening_time").toLocalTime(),
                rs.getTime("closing_time").toLocalTime(),
                rs.getInt("max_capacity"),
                rs.getBoolean("active"),
                rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at") == null ? null : rs.getTimestamp("updated_at").toInstant());
    }

    private static String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String defaultString(String value, String fallback) {
        String v = blankToNull(value);
        return v == null ? fallback : v;
    }

    private static LocalTime defaultTime(LocalTime value, LocalTime fallback) {
        return value == null ? fallback : value;
    }
}
