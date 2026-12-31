package app.powerzone.notifications;

import static org.assertj.core.api.Assertions.assertThat;

import app.powerzone.auth.mail.MailService;
import app.powerzone.billing.MembershipRepository;
import app.powerzone.classes.ClassBookingRepository;
import app.powerzone.classes.ClassBookingService;
import app.powerzone.classes.ClassNotificationRepository;
import app.powerzone.classes.ClassSessionRepository;
import app.powerzone.classes.ClassWaitlistRepository;
import app.powerzone.classes.ClassWaitlistService;
import app.powerzone.classes.GroupClassRepository;
import app.powerzone.classes.GroupClassService;
import app.powerzone.common.TenantContext;
import app.powerzone.common.TenantDataSourcePostProcessor;
import app.powerzone.notifications.dto.InternalMessageDtos.MessageResponse;
import app.powerzone.notifications.dto.InternalMessageDtos.SendMessageRequest;
import app.powerzone.notifications.dto.NotificationDtos.NotificationResponse;
import app.powerzone.users.UserRepository;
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
class NotificationsIntegrationTest {

    private static final String APP_USER = "powerzone_app_notif";
    private static final String APP_PASSWORD = "powerzone_app_notif";
    private static final Instant NOW = Instant.parse("2026-12-20T08:00:00Z");
    private static final Instant SESSION_START = Instant.parse("2026-12-25T10:00:00Z");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static HikariDataSource pool;
    private static NotificationService notificationService;
    private static InternalMessageService messageService;
    private static NotificationRepository notificationRepository;
    private static InternalMessageRepository messageRepository;
    private static ClassBookingService bookingService;
    private static ClassWaitlistService waitlistService;
    private static GroupClassService groupClassService;
    private static long gymId;
    private static long sessionId;
    private static long memberA;
    private static long memberB;
    private static long trainer;

    @BeforeAll
    static void setUp() throws SQLException {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").load().migrate();
        try (Connection owner = ownerConnection(); Statement st = owner.createStatement()) {
            st.executeUpdate("INSERT INTO gyms (name, slug) VALUES ('Gym Notif', 'gym-notif')");
            gymId = id(owner, "SELECT id FROM gyms WHERE slug='gym-notif'");
            trainer = insertUser(owner, gymId, "TRAINER", "tr@notif.test", "T", "R");
            memberA = insertUser(owner, gymId, "MEMBER", "a@notif.test", "A", "A");
            memberB = insertUser(owner, gymId, "MEMBER", "b@notif.test", "B", "B");
            long classId;
            try (var ps = owner.prepareStatement("""
                    INSERT INTO group_classes (gym_id,name,trainer_id,location,capacity,status)
                    VALUES (?,?,?,?,?, 'ACTIVE') RETURNING id
                    """)) {
                ps.setLong(1, gymId); ps.setString(2, "HIIT"); ps.setLong(3, trainer);
                ps.setString(4, "Sala"); ps.setInt(5, 1);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); classId = rs.getLong(1); }
            }
            try (var ps = owner.prepareStatement("""
                    INSERT INTO class_sessions (gym_id,class_id,trainer_id,starts_at,ends_at,capacity,status)
                    VALUES (?,?,?,?,?,?, 'SCHEDULED') RETURNING id
                    """)) {
                ps.setLong(1, gymId); ps.setLong(2, classId); ps.setLong(3, trainer);
                ps.setTimestamp(4, Timestamp.from(SESSION_START));
                ps.setTimestamp(5, Timestamp.from(SESSION_START.plusSeconds(3600)));
                ps.setInt(6, 1);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); sessionId = rs.getLong(1); }
            }
            insertMembership(owner, gymId, memberA);
            insertMembership(owner, gymId, memberB);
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
        WebPushSender webPush = new WebPushSender("", "", "mailto:test@powerzone.app");
        NotificationWebSocketHandler websocket = new NotificationWebSocketHandler(
                new com.fasterxml.jackson.databind.ObjectMapper());
        notificationRepository = new NotificationRepository(jdbc);
        NotificationPreferenceRepository preferenceRepository = new NotificationPreferenceRepository(jdbc);
        PushSubscriptionRepository subscriptionRepository = new PushSubscriptionRepository(jdbc);
        NotificationDeliveryRepository deliveryRepository = new NotificationDeliveryRepository(jdbc);
        ScheduledNotificationRepository scheduledRepository = new ScheduledNotificationRepository(jdbc);
        NotificationTemplateRepository templateRepository = new NotificationTemplateRepository(jdbc);
        notificationService = new NotificationService(notificationRepository, preferenceRepository,
                subscriptionRepository, deliveryRepository, scheduledRepository, templateRepository,
                websocket, webPush, mail, new app.powerzone.access.MemberProfileRepository(jdbc),
                new ClassSessionRepository(jdbc), jdbc, Clock.fixed(NOW, ZoneOffset.UTC));
        messageRepository = new InternalMessageRepository(jdbc);
        messageService = new InternalMessageService(messageRepository, notificationService, templateRepository, jdbc);

        ClassBookingRepository bookingRepo = new ClassBookingRepository(jdbc);
        ClassSessionRepository sessionRepo = new ClassSessionRepository(jdbc);
        ClassWaitlistRepository waitlistRepo = new ClassWaitlistRepository(jdbc);
        ClassNotificationRepository legacyNotifications = new ClassNotificationRepository(jdbc);
        waitlistService = new ClassWaitlistService(waitlistRepo, bookingRepo, sessionRepo, legacyNotifications,
                new MembershipRepository(jdbc), notificationService, Clock.fixed(NOW, ZoneOffset.UTC));
        bookingService = new ClassBookingService(bookingRepo, sessionRepo, new MembershipRepository(jdbc),
                waitlistService, notificationService, Clock.fixed(NOW, ZoneOffset.UTC));
        groupClassService = new GroupClassService(new GroupClassRepository(jdbc), sessionRepo,
                new UserRepository(jdbc), waitlistService, notificationService);
    }

    @AfterAll
    static void tearDown() { TenantContext.clear(); if (pool != null) pool.close(); }

    @BeforeEach
    void clean() throws SQLException {
        try (Connection c = ownerConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM notification_deliveries WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM app_notifications WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM scheduled_notifications WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM notification_preferences WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM internal_message_recipients WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM internal_messages WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM class_notifications WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM class_waitlist WHERE gym_id=" + gymId);
            st.executeUpdate("DELETE FROM class_bookings WHERE gym_id=" + gymId);
            st.executeUpdate("UPDATE class_sessions SET status='SCHEDULED', capacity=1, starts_at='2026-12-25T10:00:00Z' WHERE id=" + sessionId);
        }
    }

    @AfterEach
    void reset() { TenantContext.clear(); }

    @Test
    @DisplayName("reserva confirma y programa recordatorios 24h y 1h; job envia sin duplicar")
    void reservaYRecordatorios() throws SQLException {
        TenantContext.setGymId(gymId);
        bookingService.book(gymId, sessionId, memberA, false);

        assertThat(notificationService.templates(gymId, "MESSAGE")).isNotEmpty();
        assertThat(notificationRepository.findByUser(gymId, memberA, 50))
                .anySatisfy(n -> assertThat(n.eventType()).isEqualTo("BOOKING_CONFIRMED"));
        long pending = count("SELECT COUNT(*) FROM scheduled_notifications WHERE gym_id=" + gymId + " AND status='PENDING'");
        assertThat(pending).isEqualTo(2);

        assertThat(notificationService.processDueReminders(SESSION_START.minusSeconds(25 * 3600))).isZero();
        assertThat(notificationService.processDueReminders(SESSION_START.minusSeconds(24 * 3600))).isEqualTo(1);
        assertThat(notificationService.processDueReminders(SESSION_START.minusSeconds(24 * 3600))).isZero();
        assertThat(notificationService.processDueReminders(SESSION_START.minusSeconds(3600))).isEqualTo(1);
        assertThat(notificationRepository.findByUser(gymId, memberA, 50).stream()
                .filter(n -> n.eventType().equals("BOOKING_REMINDER"))).hasSize(2);
        assertThat(deliveries(gymId)).anySatisfy(d -> assertThat(d.channel()).isEqualTo("IN_APP"));
    }

    @Test
    @DisplayName("preferencias y dedup controlan el centro de notificaciones")
    void preferenciasYDebup() {
        TenantContext.setGymId(gymId);
        assertThat(notificationService.notify(gymId, memberA, "GENERAL", "GENERAL",
                "Aviso", "Cuerpo", null, "UNIQUE:1")).isPresent();
        assertThat(notificationService.notify(gymId, memberA, "GENERAL", "GENERAL",
                "Aviso", "Cuerpo", null, "UNIQUE:1")).isEmpty();

        notificationService.notify(gymId, memberB, "PROMOTION", "PROMO",
                "Promo", "Cuerpo", null, "UNIQUE:2");
        assertThat(notificationRepository.unreadCount(gymId, memberB)).isEqualTo(1);
        notificationRepository.markRead(gymId, memberB,
                notificationRepository.findByUser(gymId, memberB, 10).getFirst().id());
        assertThat(notificationRepository.unreadCount(gymId, memberB)).isZero();
    }

    @Test
    @DisplayName("cupo desde lista de espera notifica al promovido en el centro unificado")
    void cupoDesdeEspera() {
        TenantContext.setGymId(gymId);
        bookingService.book(gymId, sessionId, memberA, false);
        waitlistService.join(gymId, sessionId, memberB, false);
        bookingService.cancel(gymId, sessionId, memberA, false);

        assertThat(notificationRepository.findByUser(gymId, memberB, 50))
                .anySatisfy(n -> assertThat(n.eventType()).isEqualTo("SPOT_ASSIGNED"));
        assertThat(notificationService.processDueReminders(SESSION_START.minusSeconds(24 * 3600))).isEqualTo(1);
    }

    @Test
    @DisplayName("cancelar sesion avisa a inscritos y lista de espera (PPP-167)")
    void avisoPorCancelacionDeSesion() {
        TenantContext.setGymId(gymId);
        bookingService.book(gymId, sessionId, memberA, false);
        waitlistService.join(gymId, sessionId, memberB, false);

        groupClassService.updateSessionStatus(gymId, sessionId, "CANCELLED");

        assertThat(notificationRepository.findByUser(gymId, memberA, 50))
                .anySatisfy(n -> assertThat(n.eventType()).isEqualTo("CLASS_CANCELLED"));
        assertThat(notificationRepository.findByUser(gymId, memberB, 50))
                .anySatisfy(n -> assertThat(n.eventType()).isEqualTo("CLASS_CANCELLED"));
    }

    @Test
    @DisplayName("mensajeria interna individual y por rol con lectura y confirmacion (PPP-40)")
    void mensajeriaInterna() {
        TenantContext.setGymId(gymId);
        MessageResponse sent = messageService.send(gymId, trainer, new SendMessageRequest(
                "INDIVIDUAL", null, List.of(memberA), "Aviso de horario",
                "La sala cambia el lunes", "https://powerzone.app/doc.pdf", "/app/messages",
                null, true));
        assertThat(sent.recipientCount()).isEqualTo(1);
        assertThat(messageService.inbox(gymId, memberA, true, 20)).hasSize(1);
        assertThat(messageService.inbox(gymId, memberB, true, 20)).isEmpty();

        messageService.markRead(gymId, sent.id(), memberA);
        assertThat(messageService.inbox(gymId, memberA, true, 20)).isEmpty();
        assertThat(messageService.markAck(gymId, sent.id(), memberA).ackByMe()).isTrue();
        assertThat(messageRepository.recipients(gymId, sent.id())).hasSize(1);

        MessageResponse byRole = messageService.send(gymId, trainer, new SendMessageRequest(
                "ROLE", "MEMBER", null, "Aviso general", "Mensaje a miembros",
                null, null, "ANNOUNCEMENT", false));
        assertThat(byRole.recipientCount()).isEqualTo(2);
        assertThat(messageService.sent(gymId, 20)).hasSize(2);
    }

    private static List<app.powerzone.notifications.dto.NotificationDtos.DeliveryResponse> deliveries(long gymId) {
        return new NotificationDeliveryRepository(
                new JdbcTemplate((DataSource) new TenantDataSourcePostProcessor()
                        .postProcessAfterInitialization(pool, "dataSource"))).findRecent(gymId, 100);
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

    private static long insertUser(Connection c, long gymId, String role, String email, String first, String last) throws SQLException {
        try (var ps = c.prepareStatement("""
                INSERT INTO users (gym_id, role_id, email, password_hash, first_name, last_name)
                SELECT ?, r.id, ?, 'hash', ?, ? FROM roles r WHERE r.code=? RETURNING id
                """)) {
            ps.setLong(1, gymId); ps.setString(2, email); ps.setString(3, first);
            ps.setString(4, last); ps.setString(5, role);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getLong(1); }
        }
    }

    private static void insertMembership(Connection c, long gymId, long userId) throws SQLException {
        try (var plan = c.prepareStatement("""
                INSERT INTO membership_plans (gym_id, code, name, description, price_cents, currency, duration_days, active)
                VALUES (?, 'notif-monthly', 'Mensual', 'Plan de prueba', 100000, 'COP', 30, true)
                ON CONFLICT (gym_id, code) DO NOTHING
                """)) {
            plan.setLong(1, gymId);
            plan.executeUpdate();
        }
        try (var ps = c.prepareStatement("""
                INSERT INTO memberships (gym_id,user_id,plan_id,starts_at,ends_at)
                VALUES (?,?,(SELECT id FROM membership_plans WHERE gym_id=? AND code='notif-monthly'),
                        DATE '2026-12-01', DATE '2026-12-31')
                ON CONFLICT (gym_id, user_id) DO NOTHING
                """)) {
            ps.setLong(1, gymId); ps.setLong(2, userId); ps.setLong(3, gymId);
            ps.executeUpdate();
        }
    }
}
