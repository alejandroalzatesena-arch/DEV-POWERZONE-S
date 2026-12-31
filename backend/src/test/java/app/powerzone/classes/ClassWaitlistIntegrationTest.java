package app.powerzone.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.powerzone.billing.MembershipRepository;
import app.powerzone.common.ApiException;
import app.powerzone.common.TenantContext;
import app.powerzone.common.TenantDataSourcePostProcessor;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class ClassWaitlistIntegrationTest {

    private static final String APP_USER = "powerzone_app_waitlist";
    private static final String APP_PASSWORD = "powerzone_app_waitlist";
    private static final Instant NOW = Instant.parse("2026-12-20T08:00:00Z");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static HikariDataSource pool;
    private static ClassBookingService bookingService;
    private static ClassWaitlistService waitlistService;
    private static ClassNotificationRepository notificationRepository;
    private static long gymId;
    private static long sessionId;
    private static long userA;
    private static long userB;

    @BeforeAll
    static void setUp() throws SQLException {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").load().migrate();
        try (Connection owner = ownerConnection(); Statement st = owner.createStatement()) {
            st.executeUpdate("INSERT INTO gyms (name, slug) VALUES ('Gym Wait', 'gym-wait')");
            gymId = id(owner, "SELECT id FROM gyms WHERE slug='gym-wait'");
            long trainer = insertUser(owner, gymId, "TRAINER", "t@wait.test", "T", "R");
            userA = insertUser(owner, gymId, "MEMBER", "a@wait.test", "A", "A");
            userB = insertUser(owner, gymId, "MEMBER", "b@wait.test", "B", "B");
            long classId;
            try (var ps = owner.prepareStatement("INSERT INTO group_classes (gym_id,name,trainer_id,location,capacity,status) VALUES (?,?,?,?,?, 'ACTIVE') RETURNING id")) {
                ps.setLong(1, gymId); ps.setString(2, "HIIT"); ps.setLong(3, trainer); ps.setString(4, "Sala"); ps.setInt(5, 1);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); classId = rs.getLong(1); }
            }
            try (var ps = owner.prepareStatement("INSERT INTO class_sessions (gym_id,class_id,trainer_id,starts_at,ends_at,capacity,status) VALUES (?,?,?,?,?,?, 'SCHEDULED') RETURNING id")) {
                ps.setLong(1, gymId); ps.setLong(2, classId); ps.setLong(3, trainer);
                ps.setTimestamp(4, Timestamp.from(Instant.parse("2026-12-25T10:00:00Z")));
                ps.setTimestamp(5, Timestamp.from(Instant.parse("2026-12-25T11:00:00Z")));
                ps.setInt(6, 1);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); sessionId = rs.getLong(1); }
            }
            insertMembership(owner, gymId, userA);
            insertMembership(owner, gymId, userB);
            st.execute("CREATE ROLE " + APP_USER + " LOGIN PASSWORD '" + APP_PASSWORD + "'");
            st.execute("GRANT USAGE ON SCHEMA public TO " + APP_USER);
            st.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO " + APP_USER);
            st.execute("GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO " + APP_USER);
        }

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(APP_USER);
        config.setPassword(APP_PASSWORD);
        config.setMaximumPoolSize(3);
        pool = new HikariDataSource(config);
        DataSource ds = (DataSource) new TenantDataSourcePostProcessor().postProcessAfterInitialization(pool, "dataSource");
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        ClassBookingRepository bookingRepo = new ClassBookingRepository(jdbc);
        ClassSessionRepository sessionRepo = new ClassSessionRepository(jdbc);
        ClassWaitlistRepository waitlistRepo = new ClassWaitlistRepository(jdbc);
        notificationRepository = new ClassNotificationRepository(jdbc);
        waitlistService = new ClassWaitlistService(waitlistRepo, bookingRepo, sessionRepo,
                notificationRepository, new MembershipRepository(jdbc), Clock.fixed(NOW, ZoneOffset.UTC));
        bookingService = new ClassBookingService(bookingRepo, sessionRepo, new MembershipRepository(jdbc),
                waitlistService, null, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @AfterAll
    static void tearDown() { TenantContext.clear(); if (pool != null) pool.close(); }

    @BeforeEach
    void cleanBookings() throws SQLException {
        try (Connection c = ownerConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM class_notifications WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM class_waitlist WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM class_bookings WHERE gym_id=" + gymId);
        }
    }

    @AfterEach
    void reset() { TenantContext.clear(); }

    @Test
    @DisplayName("cancelacion promueve automaticamente al primero de la lista de espera y notifica")
    void promocionAutomatica() {
        TenantContext.setGymId(gymId);
        var first = bookingService.book(gymId, sessionId, userA, false);
        var waiting = waitlistService.join(gymId, sessionId, userB, false);
        assertThat(waiting.position()).isEqualTo(1);
        assertThat(waitlistService.myEntries(gymId, userB)).hasSize(1);

        bookingService.cancel(gymId, sessionId, userA, false);

        assertThat(waitlistService.myEntries(gymId, userB)).extracting("status").containsExactly("ASSIGNED");
        assertThat(notificationRepository.findByUser(gymId, userB))
                .anySatisfy(n -> assertThat(n.type()).isEqualTo("SPOT_ASSIGNED"));
        assertThat(first.id()).isPositive();
        try (Connection c = ownerConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM class_bookings WHERE session_id=" + sessionId + " AND status='BOOKED'")) {
            rs.next();
            assertThat(rs.getInt(1)).isEqualTo(1);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    @DisplayName("salir de la lista de espera libera el lugar")
    void salirDeEspera() {
        TenantContext.setGymId(gymId);
        bookingService.book(gymId, sessionId, userA, false);
        waitlistService.join(gymId, sessionId, userB, false);
        waitlistService.leave(gymId, sessionId, userB);
        assertThat(waitlistService.myEntries(gymId, userB)).extracting("status").containsExactly("LEFT");
        assertThatThrownBy(() -> waitlistService.leave(gymId, sessionId, userB))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("WAITLIST_ENTRY_NOT_FOUND"));
    }

    private static void insertMembership(Connection connection, long gymId, long userId) throws SQLException {
        try (var plan = connection.prepareStatement(
                "INSERT INTO membership_plans (gym_id, code, name, description, price_cents, currency, duration_days, active) "
                        + "VALUES (?, 'test-monthly', 'Mensual', 'Plan de prueba', 100000, 'COP', 30, true) "
                        + "ON CONFLICT (gym_id, code) DO NOTHING")) {
            plan.setLong(1, gymId);
            plan.executeUpdate();
        }
        try (var ps = connection.prepareStatement(
                "INSERT INTO memberships (gym_id,user_id,plan_id,starts_at,ends_at) "
                        + "VALUES (?,?,(SELECT id FROM membership_plans WHERE gym_id=? AND code='test-monthly'), DATE '2026-12-01', DATE '2026-12-31') "
                        + "ON CONFLICT (gym_id, user_id) DO NOTHING")) {
            ps.setLong(1, gymId);
            ps.setLong(2, userId);
            ps.setLong(3, gymId);
            ps.executeUpdate();
        }
    }

    private static long insertUser(Connection connection, long gymId, String role, String email, String first, String last) throws SQLException {
        try (var ps = connection.prepareStatement("INSERT INTO users (gym_id, role_id, email, password_hash, first_name, last_name) SELECT ?, r.id, ?, 'hash', ?, ? FROM roles r WHERE r.code=? RETURNING id")) {
            ps.setLong(1, gymId); ps.setString(2, email); ps.setString(3, first); ps.setString(4, last); ps.setString(5, role);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getLong(1); }
        }
    }
    private static long id(Connection c, String sql) throws SQLException { try (Statement st=c.createStatement(); ResultSet rs=st.executeQuery(sql)){ rs.next(); return rs.getLong(1);} }
    private static Connection ownerConnection() throws SQLException { return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()); }
}
