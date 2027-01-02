package app.powerzone.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.powerzone.access.MemberProfileRepository;
import app.powerzone.auth.mail.MailService;
import app.powerzone.classes.ClassSessionRepository;
import app.powerzone.common.ApiException;
import app.powerzone.common.TenantContext;
import app.powerzone.common.TenantDataSourcePostProcessor;
import app.powerzone.inventory.dto.InventoryDtos.AlertResponse;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentRequest;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentResponse;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentStatusRequest;
import app.powerzone.inventory.dto.InventoryDtos.GuideRequest;
import app.powerzone.inventory.dto.InventoryDtos.GuideResponse;
import app.powerzone.inventory.dto.InventoryDtos.MaintenanceRequest;
import app.powerzone.inventory.dto.InventoryDtos.MaintenanceResponse;
import app.powerzone.notifications.NotificationDeliveryRepository;
import app.powerzone.notifications.NotificationPreferenceRepository;
import app.powerzone.notifications.NotificationRepository;
import app.powerzone.notifications.NotificationService;
import app.powerzone.notifications.NotificationTemplateRepository;
import app.powerzone.notifications.NotificationWebSocketHandler;
import app.powerzone.notifications.PushSubscriptionRepository;
import app.powerzone.notifications.ScheduledNotificationRepository;
import app.powerzone.notifications.WebPushSender;
import app.powerzone.notifications.dto.NotificationDtos.NotificationResponse;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class InventoryIntegrationTest {

    private static final String APP_USER = "powerzone_app_inventory";
    private static final String APP_PASSWORD = "powerzone_app_inventory";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-01T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.parse("2027-01-01");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static HikariDataSource pool;
    private static InventoryService service;
    private static EquipmentRepository equipmentRepository;
    private static NotificationRepository notificationRepository;
    private static NotificationDeliveryRepository deliveryRepository;
    private static MaintenanceAlertJob alertJob;
    private static long gymA;
    private static long gymB;
    private static long adminA;
    private static long superAdminA;
    private static long trainerA;
    private static long exerciseId;

    @BeforeAll
    static void setUp() throws SQLException {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").load().migrate();
        try (Connection owner = ownerConnection(); Statement st = owner.createStatement()) {
            st.executeUpdate("INSERT INTO gyms (name, slug) VALUES ('Gym A', 'inv-a'), ('Gym B', 'inv-b')");
            gymA = id(owner, "SELECT id FROM gyms WHERE slug='inv-a'");
            gymB = id(owner, "SELECT id FROM gyms WHERE slug='inv-b'");
            adminA = insertUser(owner, gymA, "ADMIN", "admin@inv.test", "Ana", "Admin");
            superAdminA = insertUser(owner, gymA, "SUPER_ADMIN", "root@inv.test", "Super", "Admin");
            trainerA = insertUser(owner, gymA, "TRAINER", "tr@inv.test", "Toni", "Trainer");
            insertUser(owner, gymA, "MEMBER", "mem@inv.test", "Mia", "Member");
            insertUser(owner, gymB, "ADMIN", "admin-b@inv.test", "B", "Admin");
            exerciseId = id(owner, "SELECT id FROM exercises ORDER BY id LIMIT 1");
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

        MailService mail = new MailService() {
            @Override public void sendRegistrationConfirmation(String to, String firstName) { }
            @Override public void sendPasswordReset(String to, String firstName, String resetUrl) { }
            @Override public void sendNotification(String to, String title, String body, String link) { }
        };
        notificationRepository = new NotificationRepository(jdbc);
        deliveryRepository = new NotificationDeliveryRepository(jdbc);
        NotificationService notificationService = new NotificationService(
                notificationRepository, new NotificationPreferenceRepository(jdbc),
                new PushSubscriptionRepository(jdbc), deliveryRepository,
                new ScheduledNotificationRepository(jdbc), new NotificationTemplateRepository(jdbc),
                new NotificationWebSocketHandler(new com.fasterxml.jackson.databind.ObjectMapper()),
                new WebPushSender("", "", "mailto:test@powerzone.app"),
                mail, new MemberProfileRepository(jdbc), new ClassSessionRepository(jdbc), jdbc, CLOCK);
        equipmentRepository = new EquipmentRepository(jdbc);
        service = new InventoryService(equipmentRepository, new MaintenanceLogRepository(jdbc),
                new EquipmentGuideRepository(jdbc), notificationService, jdbc, CLOCK);
        alertJob = new MaintenanceAlertJob(service, equipmentRepository, CLOCK);
    }

    @AfterAll
    static void tearDown() { TenantContext.clear(); if (pool != null) pool.close(); }

    @BeforeEach
    void clean() throws SQLException {
        try (Connection c = ownerConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM notification_deliveries");
            st.executeUpdate("DELETE FROM app_notifications");
            st.executeUpdate("DELETE FROM equipment_exercises");
            st.executeUpdate("DELETE FROM equipment_guides");
            st.executeUpdate("DELETE FROM equipment_maintenance_logs");
            st.executeUpdate("DELETE FROM gym_equipment");
        }
    }

    @AfterEach
    void reset() { TenantContext.clear(); }

    @Test
    @DisplayName("CRUD de equipos con codigo unico por sede, QR real y aislamiento RLS")
    void crudQrYRls() throws SQLException {
        TenantContext.setGymId(gymA);
        EquipmentResponse created = service.create(gymA, request("eq-01", "Prensa pierna", "STRENGTH", "Sala peso"));
        assertThat(created.code()).isEqualTo("EQ-01");
        assertThat(created.qrToken()).hasSize(32);
        assertThat(created.qrPayload()).isEqualTo("PZ-EQ:" + created.qrToken());
        assertThat(created.status()).isEqualTo("OPERATIVE");

        assertThatThrownBy(() -> service.create(gymA, request("EQ-01", "Otra", "CARDIO", "Sala 1")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).code()).isEqualTo("EQUIPMENT_CODE_DUPLICATE");

        assertThat(service.getByQr(gymA, created.qrPayload()).id()).isEqualTo(created.id());
        assertThat(service.getByQr(gymA, created.qrToken()).id()).isEqualTo(created.id());

        EquipmentResponse updated = service.update(gymA, created.id(),
                request("EQ-02", "Prensa pierna 45", "STRENGTH", "Zona 2"));
        assertThat(updated.code()).isEqualTo("EQ-02");
        assertThat(service.updateStatus(gymA, created.id(), new EquipmentStatusRequest("MAINTENANCE", TODAY.plusDays(3)))
                .status()).isEqualTo("MAINTENANCE");
        assertThat(service.search(gymA, "MAINTENANCE", "STRENGTH", "prensa")).hasSize(1);
        assertThat(service.search(gymA, null, null, "EQ-02")).hasSize(1);

        // Misma sede B puede repetir codigo, pero no puede ver ni escanear el equipo de A.
        TenantContext.setGymId(gymB);
        assertThat(service.create(gymB, request("EQ-01", "Bicicleta B", "CARDIO", "Sala B")).id()).isPositive();
        assertThat(service.search(gymB, null, null, null)).hasSize(1);
        assertThatThrownBy(() -> service.get(gymB, created.id()))
                .isInstanceOf(ApiException.class).extracting(e -> ((ApiException) e).code())
                .isEqualTo("EQUIPMENT_NOT_FOUND");
        assertThatThrownBy(() -> service.getByQr(gymB, created.qrToken()))
                .isInstanceOf(ApiException.class).extracting(e -> ((ApiException) e).code())
                .isEqualTo("EQUIPMENT_QR_NOT_FOUND");

        TenantContext.setGymId(gymA);
        service.delete(gymA, created.id());
        assertThat(service.search(gymA, null, null, null)).isEmpty();
    }

    @Test
    @DisplayName("historial de mantenimiento actualiza estado y guia vincula ejercicios del catalogo")
    void mantenimientoYGuia() {
        TenantContext.setGymId(gymA);
        EquipmentResponse eq = service.create(gymA, request("EQ-10", "Cinta", "CARDIO", "Sala cardio"));
        MaintenanceResponse log = service.recordMaintenance(gymA, eq.id(), new MaintenanceRequest(
                TODAY, "Tecnico Luis", "Cambio de banda y calibracion", new BigDecimal("85000.00"),
                "OPERATIVE", TODAY.plusDays(90)));
        assertThat(log.cost()).isEqualByComparingTo("85000.00");
        assertThat(service.listMaintenance(gymA, eq.id())).hasSize(1);
        assertThat(service.get(gymA, eq.id()).nextMaintenanceDate()).isEqualTo(TODAY.plusDays(90));

        GuideResponse guide = service.saveGuide(gymA, eq.id(), new GuideRequest(
                "Calentar 5 minutos antes de incrementar velocidad.", "Inclinacion 2%, velocidad 6 km/h",
                "Usar clip de seguridad.", "Apoyarse demasiado en el pasamanos",
                "https://powerzone.app/guides/cinta", "PUBLISHED", List.of(exerciseId)));
        assertThat(guide.status()).isEqualTo("PUBLISHED");
        assertThat(guide.exerciseIds()).containsExactly(exerciseId);
        assertThat(service.getGuide(gymA, eq.id()).instructions()).contains("Calentar");

        assertThatThrownBy(() -> service.saveGuide(gymA, eq.id(), new GuideRequest(
                "Instrucciones", null, "Seguridad", null, null, "PUBLISHED", List.of(999999L))))
                .isInstanceOf(ApiException.class).extracting(e -> ((ApiException) e).code())
                .isEqualTo("EXERCISE_NOT_FOUND");
    }

    @Test
    @DisplayName("panel de alertas y job notifican una sola vez por maquina y fecha a administradores")
    void alertasYNotificacionesIdempotentes() throws SQLException {
        TenantContext.setGymId(gymA);
        EquipmentResponse overdue = service.create(gymA, request("EQ-20", "Banco press", "STRENGTH", "Zona 1"));
        equipmentRepository.updateStatus(gymA, overdue.id(), "OPERATIVE", TODAY.minusDays(2));
        EquipmentResponse upcoming = service.create(gymA, request("EQ-21", "Eliptica", "CARDIO", "Zona 2"));
        equipmentRepository.updateStatus(gymA, upcoming.id(), "OPERATIVE", TODAY.plusDays(3));
        EquipmentResponse far = service.create(gymA, request("EQ-22", "Remo", "STRENGTH", "Zona 1"));
        equipmentRepository.updateStatus(gymA, far.id(), "OPERATIVE", TODAY.plusDays(30));

        List<AlertResponse> panel = service.alerts(gymA, 7);
        assertThat(panel).extracting(AlertResponse::code).containsExactly("EQ-20", "EQ-21");
        assertThat(panel.get(0).daysUntilDue()).isEqualTo(-2);
        assertThat(panel.get(0).reason()).contains("vencido");
        assertThat(panel.get(1).daysUntilDue()).isEqualTo(3);

        // El job recorre sedes fijando tenant y usa el dedup MAINT_DUE:<equipmentId>:<fecha>.
        alertJob.scan();
        long adminNotifications = count("SELECT COUNT(*) FROM app_notifications WHERE gym_id=" + gymA
                + " AND event_type='MAINTENANCE_ALERT'");
        assertThat(adminNotifications).isEqualTo(2); // 1 equipo vencido x 2 administradores
        assertThat(count("SELECT COUNT(*) FROM app_notifications WHERE gym_id=" + gymA
                + " AND event_type='MAINTENANCE_ALERT' AND user_id=" + trainerA)).isZero();
        assertThat(count("SELECT COUNT(*) FROM app_notifications WHERE gym_id=" + gymA
                + " AND event_type='MAINTENANCE_ALERT' AND dedup_key LIKE 'MAINT_DUE:%'")).isEqualTo(2);
        assertThat(deliveryRepository.findRecent(gymA, 50))
                .anySatisfy(d -> assertThat(d.channel()).isEqualTo("IN_APP"));
        List<NotificationResponse> forAdmin = notificationRepository.findByUser(gymA, adminA, 50);
        assertThat(forAdmin).anySatisfy(n -> {
            assertThat(n.eventType()).isEqualTo("MAINTENANCE_ALERT");
            assertThat(n.link()).isEqualTo("/app/inventory");
        });
        assertThat(count("SELECT COUNT(*) FROM app_notifications WHERE gym_id=" + gymA
                + " AND event_type='MAINTENANCE_ALERT' AND user_id=" + superAdminA)).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM app_notifications WHERE gym_id=" + gymA
                + " AND dedup_key='MAINT_DUE:" + overdue.id() + ":" + TODAY.minusDays(2) + "'")).isEqualTo(2);

        alertJob.scan();
        assertThat(count("SELECT COUNT(*) FROM app_notifications WHERE gym_id=" + gymA
                + " AND event_type='MAINTENANCE_ALERT'")).isEqualTo(2);
    }

    private static EquipmentRequest request(String code, String name, String type, String location) {
        return new EquipmentRequest(code, name, type, location, null, "OPERATIVE", null, "Observaciones");
    }

    private static long count(String sql) throws SQLException {
        try (Connection c = ownerConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static Connection ownerConnection() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static long id(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static long insertUser(Connection c, long gymId, String role, String email, String first, String last)
            throws SQLException {
        try (var ps = c.prepareStatement("""
                INSERT INTO users (gym_id, role_id, email, password_hash, first_name, last_name)
                SELECT ?, r.id, ?, 'hash', ?, ? FROM roles r WHERE r.code=? RETURNING id
                """)) {
            ps.setLong(1, gymId); ps.setString(2, email); ps.setString(3, first);
            ps.setString(4, last); ps.setString(5, role);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getLong(1); }
        }
    }
}
