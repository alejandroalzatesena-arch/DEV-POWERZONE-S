package app.powerzone.access;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Dispositivos (tablets y celulares) autorizados en recepcion. */
@Repository
public class AccessDeviceRepository {

    private static final RowMapper<AccessDevice> MAPPER = (rs, rowNum) -> new AccessDevice(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getString("name"),
            rs.getString("code"),
            rs.getBoolean("active"),
            instant(rs.getTimestamp("last_seen_at")),
            instant(rs.getTimestamp("created_at")));

    private final JdbcTemplate jdbc;

    public AccessDeviceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<AccessDevice> findByCode(long gymId, String code) {
        return jdbc.query("""
                SELECT id, gym_id, name, code, active, last_seen_at, created_at
                  FROM access_devices
                 WHERE gym_id = ? AND LOWER(code) = LOWER(?) AND active
                """, MAPPER, gymId, code).stream().findFirst();
    }

    public Optional<AccessDevice> findById(long gymId, long id) {
        return jdbc.query("""
                SELECT id, gym_id, name, code, active, last_seen_at, created_at
                  FROM access_devices
                 WHERE gym_id = ? AND id = ?
                """, MAPPER, gymId, id).stream().findFirst();
    }

    public List<AccessDevice> findAll(long gymId) {
        return jdbc.query("""
                SELECT id, gym_id, name, code, active, last_seen_at, created_at
                  FROM access_devices
                 WHERE gym_id = ?
                 ORDER BY active DESC, name
                """, MAPPER, gymId);
    }

    public AccessDevice create(long gymId, String name, String code) {
        Long id = jdbc.query("""
                INSERT INTO access_devices (gym_id, name, code)
                VALUES (?, ?, ?)
                RETURNING id
                """, rs -> rs.next() ? rs.getLong("id") : null, gymId, name, code);
        if (id == null) {
            throw new IllegalStateException("No se pudo crear el dispositivo de acceso");
        }
        return findById(gymId, id)
                .orElseThrow(() -> new IllegalStateException(
                        "No se pudo recuperar el dispositivo creado"));
    }

    public void touch(long id) {
        jdbc.update("UPDATE access_devices SET last_seen_at = now() WHERE id = ?", id);
    }

    public void setActive(long gymId, long id, boolean active) {
        jdbc.update("""
                UPDATE access_devices SET active = ?
                 WHERE gym_id = ? AND id = ?
                """, active, gymId, id);
    }

    private static Instant instant(java.sql.Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
