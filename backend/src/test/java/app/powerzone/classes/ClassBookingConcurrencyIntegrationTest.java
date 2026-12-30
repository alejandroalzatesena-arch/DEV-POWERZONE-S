package app.powerzone.classes;

import static org.assertj.core.api.Assertions.assertThat;

import app.powerzone.common.TenantContext;
import app.powerzone.common.TenantDataSourcePostProcessor;
import app.powerzone.billing.MembershipRepository;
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
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class ClassBookingConcurrencyIntegrationTest {

    private static final String APP_USER = "powerzone_app_bookings";
    private static final String APP_PASSWORD = "powerzone_app_bookings";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static HikariDataSource pool;
    private static long gymId;
    private static long sessionId;
    private static long userA;
    private static long userB;

    @BeforeAll
    static void setUp() throws SQLException {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").load().migrate();
        try (Connection owner = ownerConnection(); Statement st = owner.createStatement()) {
            st.executeUpdate("INSERT INTO gyms (name, slug) VALUES ('Gym Book', 'gym-book')");
            gymId = id(owner, "SELECT id FROM gyms WHERE slug='gym-book'");
            long trainer = insertUser(owner, gymId, "TRAINER", "t@b.test", "T", "R");
            userA = insertUser(owner, gymId, "MEMBER", "a@b.test", "A", "A");
            userB = insertUser(owner, gymId, "MEMBER", "b@b.test", "B", "B");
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
            // active memberships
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
        config.setMaximumPoolSize(5);
        pool = new HikariDataSource(config);
    }

    @AfterAll
    static void tearDown() { TenantContext.clear(); if (pool != null) pool.close(); }
    @AfterEach
    void reset() { TenantContext.clear(); }

    @Test
    @DisplayName("dos reservas simultaneas con 1 cupo solo crean una reserva")
    void soloUnaReserva() throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<Boolean>> results = executor.invokeAll(List.of(attempt(userA, start), attempt(userB, start)));
            long booked = 0;
            for (Future<Boolean> r : results) if (r.get(10, TimeUnit.SECONDS)) booked++;
            assertThat(booked).isEqualTo(1);
            try (Connection c = ownerConnection(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM class_bookings WHERE session_id=" + sessionId + " AND status='BOOKED'")) {
                rs.next();
                assertThat(rs.getInt(1)).isEqualTo(1);
            }
        } finally { executor.shutdownNow(); }
    }

    private static Callable<Boolean> attempt(long userId, CyclicBarrier start) {
        return () -> {
            TenantContext.setGymId(gymId);
            try {
                DataSource ds = (DataSource) new TenantDataSourcePostProcessor().postProcessAfterInitialization(pool, "dataSource");
                JdbcTemplate jdbc = new JdbcTemplate(ds);
                ClassBookingService svc = new ClassBookingService(new ClassBookingRepository(jdbc), new ClassSessionRepository(jdbc), new MembershipRepository(jdbc), Clock.fixed(Instant.parse("2026-12-20T08:00:00Z"), ZoneOffset.UTC));
                TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
                start.await(5, TimeUnit.SECONDS);
                tx.executeWithoutResult(status -> svc.book(gymId, sessionId, userId, false));
                return true;
            } catch (Exception e) {
                return false;
            } finally {
                TenantContext.clear();
            }
        };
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



