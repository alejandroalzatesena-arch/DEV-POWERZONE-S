package app.powerzone.access;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Perfil minimo del miembro que se muestra al validar un QR. */
@Repository
public class MemberProfileRepository {

    private static final RowMapper<MemberProfile> MAPPER = (rs, rowNum) -> new MemberProfile(
            rs.getLong("id"),
            rs.getString("first_name"),
            rs.getString("last_name"),
            rs.getString("email"),
            rs.getString("role_code"));

    private final JdbcTemplate jdbc;

    public MemberProfileRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<MemberProfile> find(long gymId, long userId) {
        return jdbc.query("""
                SELECT u.id, u.first_name, u.last_name, u.email, r.code AS role_code
                  FROM users u
                  JOIN roles r ON r.id = u.role_id
                 WHERE u.id = ? AND u.gym_id = ?
                """, MAPPER, userId, gymId).stream().findFirst();
    }
}
