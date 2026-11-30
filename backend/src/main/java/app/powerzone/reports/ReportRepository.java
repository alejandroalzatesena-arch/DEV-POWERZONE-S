package app.powerzone.reports;

import app.powerzone.reports.dto.RevenueReportRow;
import app.powerzone.reports.dto.RoutineUsageRow;
import app.powerzone.reports.dto.UserReportRow;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReportRepository {

    private final JdbcTemplate jdbc;

    public ReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<RevenueReportRow> revenue(long gymId, LocalDate from, LocalDate to) {
        return jdbc.query("""
                SELECT to_char(date_trunc('month', completed_at), 'YYYY-MM') AS period,
                       COUNT(*) AS payments,
                       COALESCE(SUM(amount_cents),0) AS amount_cents
                  FROM payments
                 WHERE gym_id=? AND status='COMPLETED' AND completed_at >= ? AND completed_at < ?
                 GROUP BY 1 ORDER BY 1
                """, (rs, rn) -> new RevenueReportRow(rs.getString("period"), rs.getLong("payments"), rs.getLong("amount_cents")),
                gymId, ts(from), ts(to.plusDays(1)));
    }

    public List<UserReportRow> newUsers(long gymId, LocalDate from, LocalDate to) {
        return jdbc.query("""
                SELECT to_char(date_trunc('month', created_at), 'YYYY-MM') AS period,
                       COUNT(*) AS new_users,
                       COUNT(*) FILTER (WHERE active = TRUE) AS active_users
                  FROM users
                 WHERE gym_id=? AND created_at >= ? AND created_at < ?
                 GROUP BY 1 ORDER BY 1
                """, (rs, rn) -> new UserReportRow(rs.getString("period"), rs.getLong("new_users"), rs.getLong("active_users")),
                gymId, ts(from), ts(to.plusDays(1)));
    }

    public List<RoutineUsageRow> routineUsage(long gymId) {
        return jdbc.query("""
                SELECT r.name AS routine_name,
                       COUNT(*) AS assignments,
                       COUNT(*) FILTER (WHERE r.status='ACTIVE') AS active_assignments
                  FROM routines r
                 WHERE r.gym_id = ?
                 GROUP BY r.name
                 ORDER BY assignments DESC, r.name
                 LIMIT 20
                """, (rs, rn) -> new RoutineUsageRow(rs.getString("routine_name"), rs.getLong("assignments"), rs.getLong("active_assignments")),
                gymId);
    }

    private static Timestamp ts(LocalDate d) {
        return Timestamp.from(d.atStartOfDay().toInstant(ZoneOffset.UTC));
    }
}
