package app.powerzone.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.powerzone.classes.dto.ClassSessionRequest;
import app.powerzone.classes.dto.GroupClassRequest;
import app.powerzone.common.ApiException;
import app.powerzone.common.TenantContext;
import app.powerzone.common.TenantDataSourcePostProcessor;
import app.powerzone.users.UserRepository;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class GroupClassIntegrationTest {

    private static final String APP_USER = "powerzone_app_classes";
    private static final String APP_PASSWORD = "powerzone_app_classes";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static HikariDataSource pool;
    private static GroupClassService service;
    private static long gymA;
    private static long gymB;
    private static long trainerA;
    private static long trainerB;

    @BeforeAll
    static void setUp() throws SQLException {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();

        try (Connection owner = ownerConnection(); Statement st = owner.createStatement()) {
            st.executeUpdate("INSERT INTO gyms (name, slug) VALUES ('Gym A', 'gym-a'), ('Gym B', 'gym-b')");
            gymA = gymId(owner, "gym-a");
            gymB = gymId(owner, "gym-b");
            trainerA = insertUser(owner, gymA, "TRAINER", "trainer-a@powerzone.test", "Ana", "A");
            trainerB = insertUser(owner, gymB, "TRAINER", "trainer-b@powerzone.test", "Beto", "B");

            st.execute("CREATE ROLE " + APP_USER + " LOGIN PASSWORD '" + APP_PASSWORD + "'");
            st.execute("GRANT USAGE ON SCHEMA public TO " + APP_USER);
            st.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO " + APP_USER);
            st.execute("GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO " + APP_USER);
        }

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(APP_USER);
        config.setPassword(APP_PASSWORD);
        config.setMaximumPoolSize(4);
        pool = new HikariDataSource(config);
        DataSource ds = (DataSource) new TenantDataSourcePostProcessor().postProcessAfterInitialization(pool, "dataSource");
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        service = new GroupClassService(new GroupClassRepository(jdbc), new ClassSessionRepository(jdbc),
                new UserRepository(jdbc));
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
    @DisplayName("CRUD basico de clase y sesion por gym")
    void crudBasico() {
        TenantContext.setGymId(gymA);
        var created = service.createClass(gymA, new GroupClassRequest("HIIT", "Cardio", trainerA, "Sala 1", 12, "ACTIVE"));
        assertThat(created.id()).isPositive();

        var updated = service.updateClass(gymA, created.id(), new GroupClassRequest("HIIT Plus", "Cardio", trainerA, "Sala 2", 15, "ACTIVE"));
        assertThat(updated.name()).isEqualTo("HIIT Plus");
        assertThat(updated.capacity()).isEqualTo(15);

        var session = service.createSession(gymA, created.id(), new ClassSessionRequest(null, null,
                Instant.parse("2026-12-20T10:00:00Z"), Instant.parse("2026-12-20T11:00:00Z"), 15, "Traer toalla", "SCHEDULED"));
        assertThat(session.status()).isEqualTo("SCHEDULED");
        assertThat(service.listSessions(gymA, created.id(), null, null, null)).hasSize(1);
    }

    @Test
    @DisplayName("no permite solapamiento de entrenador en sesiones programadas")
    void noSolapaEntrenador() {
        TenantContext.setGymId(gymA);
        var created = service.createClass(gymA, new GroupClassRequest("Yoga", null, trainerA, "Sala 1", 10, "ACTIVE"));
        service.createSession(gymA, created.id(), new ClassSessionRequest(null, null,
                Instant.parse("2026-12-21T10:00:00Z"), Instant.parse("2026-12-21T11:00:00Z"), 10, null, "SCHEDULED"));

        assertThatThrownBy(() -> service.createSession(gymA, created.id(), new ClassSessionRequest(null, null,
                Instant.parse("2026-12-21T10:30:00Z"), Instant.parse("2026-12-21T11:30:00Z"), 10, null, "SCHEDULED")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("SESSION_OVERLAP"));
    }

    @Test
    @DisplayName("rechaza entrenador de otro gym y aisla datos por tenant")
    void aislamientoYGym() {
        TenantContext.setGymId(gymA);
        assertThatThrownBy(() -> service.createClass(gymA, new GroupClassRequest("Cross", null, trainerB, "Sala", 10, "ACTIVE")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("TRAINER_NOT_FOUND"));

        var classA = service.createClass(gymA, new GroupClassRequest("Box", null, trainerA, "Sala", 10, "ACTIVE"));
        TenantContext.setGymId(gymB);
        assertThat(service.listClasses(gymB)).noneMatch(c -> c.id() == classA.id());
    }

    private static long insertUser(Connection connection, long gymId, String role, String email, String first, String last) throws SQLException {
        try (var ps = connection.prepareStatement("""
                INSERT INTO users (gym_id, role_id, email, password_hash, first_name, last_name)
                SELECT ?, r.id, ?, 'hash', ?, ?
                  FROM roles r WHERE r.code = ?
                RETURNING id
                """)) {
            ps.setLong(1, gymId);
            ps.setString(2, email);
            ps.setString(3, first);
            ps.setString(4, last);
            ps.setString(5, role);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static Connection ownerConnection() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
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
}


