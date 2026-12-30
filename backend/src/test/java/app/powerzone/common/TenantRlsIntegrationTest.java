package app.powerzone.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Verifica contra PostgreSQL real que:
 * <ul>
 *   <li>las politicas RLS solo devuelven filas del gimnasio fijado;</li>
 *   <li>la conexion devuelta al pool no conserva el tenant anterior;</li>
 *   <li>V5 activo FORCE ROW LEVEL SECURITY en todas las tablas con politicas.</li>
 * </ul>
 *
 * <p>El usuario de pruebas es un rol LOGIN normal (sin superusuario ni
 * BYPASSRLS), igual que el usuario de aplicacion documentado. Sin Docker el
 * test se omite y se marca como skipped, nunca como aprobado.</p>
 */
@Testcontainers(disabledWithoutDocker = true)
class TenantRlsIntegrationTest {

    private static final String APP_USER = "powerzone_app";
    private static final String APP_PASSWORD = "powerzone_app";

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    private static HikariDataSource pool;
    private static DataSource tenantAware;
    private static long gymA;
    private static long gymB;

    @BeforeAll
    static void setUp() throws SQLException {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();

        try (Connection owner = ownerConnection(); Statement st = owner.createStatement()) {
            st.executeUpdate("INSERT INTO gyms (name, slug) VALUES"
                    + " ('Gimnasio A', 'gym-a'), ('Gimnasio B', 'gym-b')");
            gymA = gymId(owner, "gym-a");
            gymB = gymId(owner, "gym-b");
            st.executeUpdate("INSERT INTO users (gym_id, role_id, email, password_hash, first_name, last_name)"
                    + " SELECT g.id, r.id, 'a@powerzone.test', 'hash', 'Ana', 'A'"
                    + " FROM gyms g JOIN roles r ON r.code = 'MEMBER' WHERE g.slug = 'gym-a'");
            st.executeUpdate("INSERT INTO users (gym_id, role_id, email, password_hash, first_name, last_name)"
                    + " SELECT g.id, r.id, 'b@powerzone.test', 'hash', 'Beto', 'B'"
                    + " FROM gyms g JOIN roles r ON r.code = 'MEMBER' WHERE g.slug = 'gym-b'");

            st.execute("CREATE ROLE " + APP_USER + " LOGIN PASSWORD '" + APP_PASSWORD + "'");
            st.execute("GRANT USAGE ON SCHEMA public TO " + APP_USER);
            st.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO " + APP_USER);
            st.execute("GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO " + APP_USER);
        }

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(APP_USER);
        config.setPassword(APP_PASSWORD);
        // Una sola conexion fisica: obliga a reutilizarla y expone fugas de tenant.
        config.setMaximumPoolSize(1);
        config.setMinimumIdle(1);
        pool = new HikariDataSource(config);
        tenantAware = (DataSource) new TenantDataSourcePostProcessor()
                .postProcessAfterInitialization(pool, "dataSource");
    }

    @AfterAll
    static void tearDown() {
        TenantContext.clear();
        if (pool != null) {
            pool.close();
        }
    }

    @AfterEach
    void resetTenant() {
        TenantContext.clear();
    }

    @Test
    void tenantScopedQueriesOnlySeeOwnGym() throws SQLException {
        TenantContext.setGymId(gymA);
        try (Connection connection = tenantAware.getConnection()) {
            assertThat(currentGym(connection)).isEqualTo(Long.toString(gymA));
            assertThat(emails(connection)).containsExactly("a@powerzone.test");
        }

        TenantContext.setGymId(gymB);
        try (Connection connection = tenantAware.getConnection()) {
            assertThat(emails(connection)).containsExactly("b@powerzone.test");
        }
    }

    @Test
    void connectionReturnedToPoolDoesNotKeepPreviousTenant() throws SQLException {
        TenantContext.setGymId(gymA);
        try (Connection connection = tenantAware.getConnection()) {
            assertThat(emails(connection)).containsExactly("a@powerzone.test");
        }

        TenantContext.clear();
        try (Connection connection = tenantAware.getConnection()) {
            assertThat(currentGym(connection)).isEmpty();
            assertThat(emails(connection))
                    .containsExactlyInAnyOrder("a@powerzone.test", "b@powerzone.test");
        }
    }

    @Test
    void forceRlsIsEnabledOnEveryTenantTable() throws SQLException {
        List<String> tables = List.of(
                "users", "routines", "membership_plans", "gym_payment_methods",
                "payments", "memberships", "payment_events", "payment_receipts",
                "routine_days", "routine_exercises", "exercise_progress",
                "refresh_tokens", "password_reset_tokens",
                "access_devices", "access_credentials", "access_attempts",
                "attendance_sessions", "group_classes", "class_sessions", "class_bookings");

        try (Connection owner = ownerConnection();
             Statement st = owner.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT relname FROM pg_class WHERE relkind = 'r' AND relforcerowsecurity = true")) {
            List<String> forced = new ArrayList<>();
            while (rs.next()) {
                forced.add(rs.getString("relname"));
            }
            assertThat(forced).containsAll(tables);
        }
    }

    private static Connection ownerConnection() throws SQLException {
        return DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static long gymId(Connection connection, String slug) throws SQLException {
        try (var ps = connection.prepareStatement("SELECT id FROM gyms WHERE slug = ?")) {
            ps.setString(1, slug);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static String currentGym(Connection connection) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT current_setting('app.current_gym_id', true)")) {
            rs.next();
            return rs.getString(1);
        }
    }

    private static List<String> emails(Connection connection) throws SQLException {
        List<String> emails = new ArrayList<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT email FROM users ORDER BY email")) {
            while (rs.next()) {
                emails.add(rs.getString(1));
            }
        }
        return emails;
    }
}
