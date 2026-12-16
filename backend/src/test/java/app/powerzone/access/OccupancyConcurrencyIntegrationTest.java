package app.powerzone.access;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Verifica contra PostgreSQL real que el bloqueo de la sede serializa dos
 * check-in simultaneos: con una sola plaza libre, solo uno debe entrar.
 *
 * <p>Sin Docker el test se omite y se marca como skipped, nunca como
 * aprobado.</p>
 */
@Testcontainers(disabledWithoutDocker = true)
class OccupancyConcurrencyIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    private static long gymId;
    private static long userA;
    private static long userB;

    @BeforeAll
    static void setUp() throws SQLException {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();

        try (Connection connection = ownerConnection();
             Statement st = connection.createStatement()) {
            st.executeUpdate("INSERT INTO gyms (name, slug, max_capacity)"
                    + " VALUES ('Concurrencia', 'concurrencia', 1)");
            gymId = gymId(connection, "concurrencia");
            userA = insertMember(connection, "a@concurrency.test", "Ana", "A");
            userB = insertMember(connection, "b@concurrency.test", "Beto", "B");
        }
    }

    @Test
    @DisplayName("dos check-in simultaneos con una plaza libre solo dejan entrar a uno")
    void soloUnCheckInCuandoQuedaUnaPlaza() throws Exception {
        int capacity = 1;
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<Boolean>> results = executor.invokeAll(List.of(
                    attempt(userA, capacity, start),
                    attempt(userB, capacity, start)));

            long opened = 0;
            for (Future<Boolean> result : results) {
                if (result.get(10, TimeUnit.SECONDS)) {
                    opened++;
                }
            }

            assertThat(opened).isEqualTo(1);
            try (Connection connection = ownerConnection();
                 Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT COUNT(*) FROM attendance_sessions"
                                 + " WHERE gym_id = " + gymId + " AND check_out_at IS NULL")) {
                rs.next();
                assertThat(rs.getInt(1)).isEqualTo(1);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    private static Callable<Boolean> attempt(long userId,
                                             int capacity,
                                             CyclicBarrier start) {
        return () -> {
            try (Connection connection = DriverManager.getConnection(
                    POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
                connection.setAutoCommit(false);
                SingleConnectionDataSource dataSource =
                        new SingleConnectionDataSource(connection, true);
                AttendanceRepository repository =
                        new AttendanceRepository(new JdbcTemplate(dataSource));

                start.await(5, TimeUnit.SECONDS);

                // El lock de la sede serializa a los dos receptores.
                repository.lockGym(gymId);
                boolean opened = false;
                if (repository.countOpen(gymId) < capacity) {
                    repository.open(gymId, userId, null);
                    opened = true;
                }
                // Mantiene el lock para que el otro hilo espere y vea el aforo real.
                Thread.sleep(200);
                connection.commit();
                return opened;
            }
        };
    }

    private static long insertMember(Connection connection,
                                     String email,
                                     String firstName,
                                     String lastName) throws SQLException {
        try (var ps = connection.prepareStatement("""
                INSERT INTO users (gym_id, role_id, email, password_hash, first_name, last_name)
                SELECT ?, r.id, ?, 'hash', ?, ?
                  FROM roles r
                 WHERE r.code = 'MEMBER'
                RETURNING id
                """)) {
            ps.setLong(1, gymId);
            ps.setString(2, email);
            ps.setString(3, firstName);
            ps.setString(4, lastName);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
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
}
