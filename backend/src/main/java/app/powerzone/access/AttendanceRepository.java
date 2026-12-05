package app.powerzone.access;

import app.powerzone.access.dto.AttendanceResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Sesiones de asistencia y consultas de aforo. */
@Repository
public class AttendanceRepository {

    /** Franja cruda de los agregados, sin la ocupacion acumulada. */
    public record BucketRow(Instant bucket, int entries, int exits, int uniqueMembers) {
    }

    /** Totales del rango, independientes de la granularidad. */
    public record Totals(long totalEntries, long totalExits, long uniqueMembers) {
    }

    private static final RowMapper<AttendanceSession> MAPPER = (rs, rowNum) -> new AttendanceSession(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getLong("user_id"),
            rs.getTimestamp("check_in_at").toInstant(),
            instant(rs.getTimestamp("check_out_at")),
            nullableLong(rs.getObject("check_in_device_id")),
            nullableLong(rs.getObject("check_out_device_id")));

    private static final RowMapper<AttendanceResponse> VIEW_MAPPER = (rs, rowNum) -> {
        Instant checkIn = rs.getTimestamp("check_in_at").toInstant();
        Instant checkOut = instant(rs.getTimestamp("check_out_at"));
        Long minutes = checkOut == null
                ? null
                : Duration.between(checkIn, checkOut).toMinutes();
        return new AttendanceResponse(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("member_name"),
                checkIn,
                checkOut,
                minutes);
    };

    private final JdbcTemplate jdbc;

    public AttendanceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<AttendanceSession> findOpen(long gymId, long userId) {
        return jdbc.query("""
                SELECT id, gym_id, user_id, check_in_at, check_out_at,
                       check_in_device_id, check_out_device_id
                  FROM attendance_sessions
                 WHERE gym_id = ? AND user_id = ? AND check_out_at IS NULL
                 ORDER BY check_in_at DESC
                 LIMIT 1
                """, MAPPER, gymId, userId).stream().findFirst();
    }

    public AttendanceSession open(long gymId, long userId, Long deviceId) {
        return jdbc.query("""
                INSERT INTO attendance_sessions (gym_id, user_id, check_in_device_id)
                VALUES (?, ?, ?)
                RETURNING id, check_in_at
                """, rs -> {
            if (!rs.next()) {
                throw new IllegalStateException("No se pudo registrar la entrada");
            }
            return new AttendanceSession(
                    rs.getLong("id"), gymId, userId,
                    rs.getTimestamp("check_in_at").toInstant(), null,
                    deviceId, null);
        }, gymId, userId, deviceId);
    }

    public void close(long sessionId, Long deviceId) {
        jdbc.update("""
                UPDATE attendance_sessions
                   SET check_out_at = now(), check_out_device_id = ?
                 WHERE id = ? AND check_out_at IS NULL
                """, deviceId, sessionId);
    }

    /**
     * Cierra las sesiones que siguen abiertas y empezaron antes del umbral.
     * Se usa en la reconciliacion manual del aforo para liberar plazas de
     * miembros que olvidaron marcar su salida.
     */
    public int closeOpenBefore(long gymId, Instant before) {
        Timestamp limit = Timestamp.from(before);
        return jdbc.update("""
                UPDATE attendance_sessions
                   SET check_out_at = ?,
                       check_out_device_id = NULL
                 WHERE gym_id = ?
                   AND check_out_at IS NULL
                   AND check_in_at < ?
                """, limit, gymId, limit);
    }

    public int countOpen(long gymId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM attendance_sessions
                 WHERE gym_id = ? AND check_out_at IS NULL
                """, Integer.class, gymId);
        return count == null ? 0 : count;
    }

    /** Ocupacion instantanea en un momento dado (para sembrar el historico). */
    public int countOpenAt(long gymId, Instant at) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM attendance_sessions
                 WHERE gym_id = ?
                   AND check_in_at <= ?
                   AND (check_out_at IS NULL OR check_out_at > ?)
                """, Integer.class, gymId, Timestamp.from(at), Timestamp.from(at));
        return count == null ? 0 : count;
    }

    public int maxCapacity(long gymId) {
        Integer capacity = jdbc.queryForObject(
                "SELECT max_capacity FROM gyms WHERE id = ?", Integer.class, gymId);
        return capacity == null ? 0 : capacity;
    }

    /**
     * Bloquea la fila del gimnasio para serializar entradas y salidas. Evita
     * que dos tablets validen a la vez y superen el aforo por carrera.
     */
    public void lockGym(long gymId) {
        jdbc.queryForObject(
                "SELECT id FROM gyms WHERE id = ? FOR UPDATE", Long.class, gymId);
    }

    public List<AttendanceResponse> search(long gymId,
                                           Long userId,
                                           Instant from,
                                           Instant to,
                                           int limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT a.id, a.user_id,
                       u.first_name || ' ' || u.last_name AS member_name,
                       a.check_in_at, a.check_out_at
                  FROM attendance_sessions a
                  JOIN users u ON u.id = a.user_id
                 WHERE a.gym_id = ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(gymId);

        if (userId != null) {
            sql.append(" AND a.user_id = ?");
            params.add(userId);
        }
        if (from != null) {
            sql.append(" AND a.check_in_at >= ?");
            params.add(Timestamp.from(from));
        }
        if (to != null) {
            sql.append(" AND a.check_in_at <= ?");
            params.add(Timestamp.from(to));
        }
        sql.append(" ORDER BY a.check_in_at DESC, a.id DESC LIMIT ?");
        params.add(Math.max(1, Math.min(limit, 500)));

        return jdbc.query(sql.toString(), VIEW_MAPPER, params.toArray());
    }

    /** Entradas y salidas por hora dentro del rango solicitado. */
    public List<OccupancyPoint> hourly(long gymId, Instant from, Instant to) {
        return jdbc.query("""
                SELECT date_trunc('hour', ts) AS bucket,
                       SUM(CASE WHEN kind = 'in' THEN 1 ELSE 0 END) AS entries,
                       SUM(CASE WHEN kind = 'out' THEN 1 ELSE 0 END) AS exits
                  FROM (
                        SELECT check_in_at AS ts, 'in' AS kind
                          FROM attendance_sessions
                         WHERE gym_id = ? AND check_in_at >= ? AND check_in_at <= ?
                        UNION ALL
                        SELECT check_out_at AS ts, 'out' AS kind
                          FROM attendance_sessions
                         WHERE gym_id = ? AND check_out_at IS NOT NULL
                           AND check_out_at >= ? AND check_out_at <= ?
                       ) events
                 GROUP BY bucket
                 ORDER BY bucket
                """, (rs, rowNum) -> new OccupancyPoint(
                rs.getTimestamp("bucket").toInstant(),
                rs.getInt("entries"),
                rs.getInt("exits"),
                0),
                gymId, Timestamp.from(from), Timestamp.from(to),
                gymId, Timestamp.from(from), Timestamp.from(to));
    }

    /** Entradas, salidas y miembros unicos agrupados por hora o por dia. */
    public List<BucketRow> aggregateBuckets(long gymId,
                                            Instant from,
                                            Instant to,
                                            String granularity) {
        return jdbc.query("""
                SELECT date_trunc(?, ts) AS bucket,
                       SUM(CASE WHEN kind = 'in' THEN 1 ELSE 0 END) AS entries,
                       SUM(CASE WHEN kind = 'out' THEN 1 ELSE 0 END) AS exits,
                       COUNT(DISTINCT user_id) AS unique_members
                  FROM (
                        SELECT check_in_at AS ts, 'in' AS kind, user_id
                          FROM attendance_sessions
                         WHERE gym_id = ? AND check_in_at >= ? AND check_in_at <= ?
                        UNION ALL
                        SELECT check_out_at AS ts, 'out' AS kind, user_id
                          FROM attendance_sessions
                         WHERE gym_id = ? AND check_out_at IS NOT NULL
                           AND check_out_at >= ? AND check_out_at <= ?
                       ) events
                 GROUP BY bucket
                 ORDER BY bucket
                """, (rs, rowNum) -> new BucketRow(
                rs.getTimestamp("bucket").toInstant(),
                rs.getInt("entries"),
                rs.getInt("exits"),
                rs.getInt("unique_members")),
                granularity,
                gymId, Timestamp.from(from), Timestamp.from(to),
                gymId, Timestamp.from(from), Timestamp.from(to));
    }

    /** Totales del rango: entradas, salidas y miembros que entraron. */
    public Totals aggregateTotals(long gymId, Instant from, Instant to) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(CASE WHEN kind = 'in' THEN 1 ELSE 0 END), 0) AS entries,
                       COALESCE(SUM(CASE WHEN kind = 'out' THEN 1 ELSE 0 END), 0) AS exits,
                       COUNT(DISTINCT CASE WHEN kind = 'in' THEN user_id END) AS unique_members
                  FROM (
                        SELECT check_in_at AS ts, 'in' AS kind, user_id
                          FROM attendance_sessions
                         WHERE gym_id = ? AND check_in_at >= ? AND check_in_at <= ?
                        UNION ALL
                        SELECT check_out_at AS ts, 'out' AS kind, user_id
                          FROM attendance_sessions
                         WHERE gym_id = ? AND check_out_at IS NOT NULL
                           AND check_out_at >= ? AND check_out_at <= ?
                       ) events
                """, (rs, rowNum) -> new Totals(
                rs.getLong("entries"),
                rs.getLong("exits"),
                rs.getLong("unique_members")),
                gymId, Timestamp.from(from), Timestamp.from(to),
                gymId, Timestamp.from(from), Timestamp.from(to));
    }

    private static Long nullableLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
