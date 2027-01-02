package app.powerzone.inventory;

import app.powerzone.inventory.dto.InventoryDtos.EquipmentRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class EquipmentRepository {

    private static final String COLUMNS = """
            id, gym_id, code, qr_token, name, type, location, purchase_date,
            status, next_maintenance_date, notes, created_at, updated_at
            """;

    private static final String SELECT = "SELECT " + COLUMNS + "\n";
    private static final String RETURNING = " RETURNING " + COLUMNS;

    private static final RowMapper<Equipment> MAPPER = (rs, rowNum) -> new Equipment(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getString("code"),
            rs.getString("qr_token"),
            rs.getString("name"),
            rs.getString("type"),
            rs.getString("location"),
            rs.getDate("purchase_date") == null ? null : rs.getDate("purchase_date").toLocalDate(),
            rs.getString("status"),
            rs.getDate("next_maintenance_date") == null ? null : rs.getDate("next_maintenance_date").toLocalDate(),
            rs.getString("notes"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    private final JdbcTemplate jdbc;

    public EquipmentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Equipment> search(long gymId, String status, String type, String q) {
        StringBuilder sql = new StringBuilder("SELECT ").append(COLUMNS)
                .append(" FROM gym_equipment WHERE gym_id = ?");
        List<Object> args = new java.util.ArrayList<>();
        args.add(gymId);
        if (status != null && !status.isBlank()) {
            sql.append(" AND status = ?");
            args.add(status.trim().toUpperCase(java.util.Locale.ROOT));
        }
        if (type != null && !type.isBlank()) {
            sql.append(" AND type = ?");
            args.add(type.trim().toUpperCase(java.util.Locale.ROOT));
        }
        if (q != null && !q.isBlank()) {
            sql.append(" AND (LOWER(code) LIKE ? OR LOWER(name) LIKE ? OR LOWER(location) LIKE ?)");
            String like = "%" + q.trim().toLowerCase(java.util.Locale.ROOT) + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY name ASC, id ASC");
        return jdbc.query(sql.toString(), MAPPER, args.toArray());
    }

    public Optional<Equipment> findById(long gymId, long id) {
        return jdbc.query("""
                """ + SELECT + """
                  FROM gym_equipment
                 WHERE gym_id = ? AND id = ?
                """, MAPPER, gymId, id).stream().findFirst();
    }

    public Optional<Equipment> findByQrToken(long gymId, String token) {
        return jdbc.query("""
                """ + SELECT + """
                  FROM gym_equipment
                 WHERE gym_id = ? AND qr_token = ?
                """, MAPPER, gymId, token).stream().findFirst();
    }

    public boolean codeExists(long gymId, String code, Long excludeId) {
        String sql = "SELECT EXISTS (SELECT 1 FROM gym_equipment WHERE gym_id = ? AND UPPER(code) = UPPER(?)"
                + (excludeId == null ? "" : " AND id <> ?") + ")";
        Object[] args = excludeId == null ? new Object[] {gymId, code} : new Object[] {gymId, code, excludeId};
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, args));
    }

    public Equipment insert(long gymId, String code, String qrToken, EquipmentRequest request, String status) {
        return jdbc.queryForObject("""
                INSERT INTO gym_equipment
                    (gym_id, code, qr_token, name, type, location, purchase_date, status, next_maintenance_date, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """ + RETURNING, MAPPER,
                gymId, code, qrToken, trim(request.name()), request.type(), trim(request.location()),
                request.purchaseDate(), status, request.nextMaintenanceDate(), trimToNull(request.notes()));
    }

    public Optional<Equipment> update(long gymId, long id, String code, EquipmentRequest request, String status) {
        return jdbc.query("""
                UPDATE gym_equipment
                   SET code = ?, name = ?, type = ?, location = ?, purchase_date = ?, status = ?,
                       next_maintenance_date = ?, notes = ?
                 WHERE gym_id = ? AND id = ?
                """ + RETURNING, MAPPER,
                code, trim(request.name()), request.type(), trim(request.location()), request.purchaseDate(),
                status, request.nextMaintenanceDate(), trimToNull(request.notes()), gymId, id).stream().findFirst();
    }

    public Optional<Equipment> updateStatus(long gymId, long id, String status, LocalDate nextMaintenanceDate) {
        return jdbc.query("""
                UPDATE gym_equipment
                   SET status = ?, next_maintenance_date = ?
                 WHERE gym_id = ? AND id = ?
                """ + RETURNING, MAPPER, status, nextMaintenanceDate, gymId, id).stream().findFirst();
    }

    public int delete(long gymId, long id) {
        return jdbc.update("DELETE FROM gym_equipment WHERE gym_id = ? AND id = ?", gymId, id);
    }

    public List<Equipment> findDue(long gymId, LocalDate through) {
        return jdbc.query("""
                """ + SELECT + """
                  FROM gym_equipment
                 WHERE gym_id = ? AND next_maintenance_date IS NOT NULL
                   AND next_maintenance_date <= ?
                   AND status <> 'OUT_OF_SERVICE'
                 ORDER BY next_maintenance_date ASC, id ASC
                """, MAPPER, gymId, through);
    }

    public List<Long> findActiveAdminGyms() {
        return jdbc.queryForList("SELECT id FROM gyms ORDER BY id", Long.class);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
