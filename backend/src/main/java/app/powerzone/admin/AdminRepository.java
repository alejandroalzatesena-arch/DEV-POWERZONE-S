package app.powerzone.admin;

import app.powerzone.admin.dto.AdminKpiResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AdminRepository {

    private final JdbcTemplate jdbc;

    public AdminRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public AdminKpiResponse kpis(long gymId) {
        Instant now = Instant.now();
        Instant from30 = now.minus(30, ChronoUnit.DAYS);
        Instant to7 = now.plus(7, ChronoUnit.DAYS);
        long activeMembers = count("SELECT COUNT(*) FROM users u JOIN roles r ON r.id=u.role_id WHERE u.gym_id=? AND u.active=TRUE AND r.code='MEMBER'", gymId);
        long newMembers30d = count("SELECT COUNT(*) FROM users u JOIN roles r ON r.id=u.role_id WHERE u.gym_id=? AND r.code='MEMBER' AND u.created_at >= ?", gymId, Timestamp.from(from30));
        long activeRoutines = count("SELECT COUNT(*) FROM routines WHERE gym_id=? AND status='ACTIVE'", gymId);
        long paymentsCompleted30d = count("SELECT COUNT(*) FROM payments WHERE gym_id=? AND status='COMPLETED' AND completed_at >= ?", gymId, Timestamp.from(from30));
        Long revenue = jdbc.queryForObject("SELECT COALESCE(SUM(amount_cents),0) FROM payments WHERE gym_id=? AND status='COMPLETED' AND completed_at >= ?", Long.class, gymId, Timestamp.from(from30));
        long expiring7d = count("SELECT COUNT(*) FROM memberships WHERE gym_id=? AND ends_at >= CURRENT_DATE AND ends_at <= ?", gymId, java.sql.Date.valueOf(java.time.LocalDate.now().plusDays(7)));
        return new AdminKpiResponse(activeMembers, newMembers30d, activeRoutines, paymentsCompleted30d, revenue == null ? 0 : revenue, expiring7d);
    }

    private long count(String sql, Object... args) {
        Long v = jdbc.queryForObject(sql, Long.class, args);
        return v == null ? 0 : v;
    }
}
