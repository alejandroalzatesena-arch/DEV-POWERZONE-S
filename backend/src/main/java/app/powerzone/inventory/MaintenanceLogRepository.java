package app.powerzone.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class MaintenanceLogRepository {

    private static final RowMapper<MaintenanceLog> MAPPER = (rs, rowNum) -> new MaintenanceLog(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getLong("equipment_id"),
            rs.getDate("maintenance_date").toLocalDate(),
            rs.getString("technician"),
            rs.getString("description"),
            rs.getBigDecimal("cost"),
            rs.getTimestamp("created_at").toInstant());

    private final JdbcTemplate jdbc;

    public MaintenanceLogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<MaintenanceLog> findByEquipment(long gymId, long equipmentId) {
        return jdbc.query("""
                SELECT id, gym_id, equipment_id, maintenance_date, technician, description, cost, created_at
                  FROM equipment_maintenance_logs
                 WHERE gym_id = ? AND equipment_id = ?
                 ORDER BY maintenance_date DESC, id DESC
                """, MAPPER, gymId, equipmentId);
    }

    public MaintenanceLog insert(long gymId, long equipmentId, LocalDate date, String technician,
                                 String description, BigDecimal cost) {
        return jdbc.queryForObject("""
                INSERT INTO equipment_maintenance_logs
                    (gym_id, equipment_id, maintenance_date, technician, description, cost)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id, gym_id, equipment_id, maintenance_date, technician, description, cost, created_at
                """, MAPPER, gymId, equipmentId, date, technician, description,
                cost == null ? BigDecimal.ZERO : cost);
    }

    public LocalDate latestDate(long gymId, long equipmentId) {
        return jdbc.query("""
                SELECT maintenance_date FROM equipment_maintenance_logs
                 WHERE gym_id = ? AND equipment_id = ?
                 ORDER BY maintenance_date DESC, id DESC LIMIT 1
                """, (rs, rowNum) -> rs.getDate(1).toLocalDate(), gymId, equipmentId)
                .stream().findFirst().orElse(null);
    }
}
