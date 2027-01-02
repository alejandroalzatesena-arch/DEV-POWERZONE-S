package app.powerzone.notifications;

import app.powerzone.access.MemberProfileRepository;
import app.powerzone.auth.mail.MailService;
import app.powerzone.classes.ClassSession;
import app.powerzone.classes.ClassSessionRepository;
import app.powerzone.common.ApiException;
import app.powerzone.common.TenantContext;
import app.powerzone.notifications.dto.NotificationDtos.NotificationResponse;
import app.powerzone.notifications.dto.NotificationDtos.PublishRequest;
import app.powerzone.notifications.dto.NotificationDtos.TemplateRequest;
import app.powerzone.notifications.dto.NotificationDtos.TemplateResponse;
import java.sql.Array;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Servicio central de notificaciones: preferencias, dedup, despacho multicanal y recordatorios. */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public static final Set<String> CHANNELS = Set.of("IN_APP", "PUSH", "EMAIL");
    public static final Set<String> EVENT_TYPES = Set.of(
            "BOOKING_CONFIRMED", "BOOKING_REMINDER", "CLASS_UPDATED", "CLASS_CANCELLED",
            "SPOT_ASSIGNED", "WAITLIST_EXPIRED", "PAYMENT", "ROUTINE", "PROMOTION",
            "INTERNAL_MESSAGE", "OCCUPANCY_ALERT", "MAINTENANCE_ALERT", "GENERAL");

    private final NotificationRepository repository;
    private final NotificationPreferenceRepository preferences;
    private final PushSubscriptionRepository subscriptions;
    private final NotificationDeliveryRepository deliveries;
    private final ScheduledNotificationRepository scheduled;
    private final NotificationTemplateRepository templates;
    private final NotificationWebSocketHandler websocket;
    private final WebPushSender webPush;
    private final MailService mail;
    private final MemberProfileRepository profiles;
    private final ClassSessionRepository sessionRepository;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public NotificationService(NotificationRepository repository,
                               NotificationPreferenceRepository preferences,
                               PushSubscriptionRepository subscriptions,
                               NotificationDeliveryRepository deliveries,
                               ScheduledNotificationRepository scheduled,
                               NotificationTemplateRepository templates,
                               NotificationWebSocketHandler websocket,
                               WebPushSender webPush,
                               MailService mail,
                               MemberProfileRepository profiles,
                               ClassSessionRepository sessionRepository,
                               JdbcTemplate jdbc,
                               Clock clock) {
        this.repository = repository;
        this.preferences = preferences;
        this.subscriptions = subscriptions;
        this.deliveries = deliveries;
        this.scheduled = scheduled;
        this.templates = templates;
        this.websocket = websocket;
        this.webPush = webPush;
        this.mail = mail;
        this.profiles = profiles;
        this.sessionRepository = sessionRepository;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Crea una notificacion in-app y despacha push/email segun preferencias, tras confirmar la transaccion. */
    public Optional<NotificationResponse> notify(long gymId, long userId, String eventType, String category,
                                                 String title, String body, String link, String dedupKey) {
        String safeEvent = validateEventType(eventType);
        String safeCategory = category == null || category.isBlank() ? "GENERAL" : category.trim().toUpperCase();
        if (!preferences.isEnabled(gymId, userId, safeEvent, "IN_APP")) {
            return Optional.empty();
        }
        Optional<NotificationResponse> created = repository.insertOnce(
                gymId, userId, safeEvent, safeCategory, title, body, link, dedupKey);
        if (created.isEmpty()) {
            return Optional.empty();
        }
        NotificationResponse n = created.get();
        deliveries.insert(gymId, n.id(), userId, "IN_APP", "SENT", null);
        afterCommit(() -> {
            websocket.sendToUser(gymId, userId, java.util.Map.of(
                    "type", "notification", "gymId", gymId, "notification", n));
            dispatchPushAndEmail(gymId, userId, safeEvent, n.id(), n.title(), n.body(), n.link());
        });
        return created;
    }

    public void notifyUsers(long gymId, List<Long> userIds, String eventType, String category,
                            String title, String body, String link, String dedupKey) {
        for (Long userId : new LinkedHashSet<>(userIds)) {
            notify(gymId, userId, eventType, category, title, body, link, dedupKey);
        }
    }

    /** Publicacion manual o automatica a una audiencia resuelta dentro de la sede. */
    @Transactional
    public List<Long> publish(long gymId, PublishRequest request) {
        String eventType = validateEventType(request.eventType() == null ? "GENERAL" : request.eventType());
        String category = request.category() == null || request.category().isBlank()
                ? "GENERAL" : request.category().trim().toUpperCase();
        List<Long> recipients = resolveAudience(gymId, request.audienceType(), request.targetRole(), request.userIds());
        String baseDedup = request.dedupKey();
        for (long userId : recipients) {
            String dedup = baseDedup == null || baseDedup.isBlank() ? null : baseDedup + ":" + userId;
            notify(gymId, userId, eventType, category, request.title(), request.body(), request.link(), dedup);
        }
        return recipients;
    }

    /** Programa recordatorios configurables por sede (default 24h y 1h antes), sin duplicados. */
    @Transactional
    public void scheduleBookingReminders(long gymId, long userId, long sessionId, long bookingId,
                                         Instant startsAt) {
        GymReminderConfig config = reminderConfig(gymId);
        if (!config.enabled()) {
            return;
        }
        Instant now = clock.instant();
        for (int hours : config.hoursBefore()) {
            if (hours <= 0) {
                continue;
            }
            Instant sendAt = startsAt.minus(hours, ChronoUnit.HOURS);
            if (!sendAt.isAfter(now)) {
                continue;
            }
            String dedup = "REMINDER:" + bookingId + ":" + hours;
            scheduled.insertOnce(gymId, userId, sessionId, bookingId,
                    "BOOKING_REMINDER", sendAt, dedup);
        }
    }

    /** Avisa a inscritos y lista de espera ante modificacion o cancelacion de una sesion (PPP-167). */
    @Transactional
    public void notifySessionChange(long gymId, ClassSession session, String status) {
        boolean cancelled = "CANCELLED".equals(status);
        String eventType = cancelled ? "CLASS_CANCELLED" : "CLASS_UPDATED";
        String title = cancelled ? "Clase cancelada: " + session.className()
                : "Cambio en tu clase: " + session.className();
        String body = cancelled
                ? "La sesion de " + session.className() + " fue cancelada por el personal."
                : "La sesion de " + session.className() + " fue modificada por el personal; revisa el nuevo horario.";
        String dedup = "SESSION_CHANGE:" + session.id() + ":" + status + ":" + session.startsAt();
        List<Long> recipients = jdbc.queryForList("""
                SELECT user_id FROM class_bookings
                 WHERE gym_id = ? AND session_id = ? AND status = 'BOOKED'
                """, Long.class, gymId, session.id());
        List<Long> waiting = jdbc.queryForList("""
                SELECT user_id FROM class_waitlist
                 WHERE gym_id = ? AND session_id = ? AND status = 'WAITING'
                """, Long.class, gymId, session.id());
        Set<Long> all = new LinkedHashSet<>(recipients);
        all.addAll(waiting);
        notifyUsers(gymId, new ArrayList<>(all), eventType, "CLASS", title, body, "/app/classes", dedup);
        scheduled.cancelForSession(gymId, session.id());
    }

    /** Job idempotente de recordatorios: respeta tenant y cancela avisos de reservas/sesiones muertas. */
    @Transactional
    public int processDueReminders(Instant now) {
        List<ScheduledNotificationRepository.Due> due = scheduled.findDue(now, 100);
        int processed = 0;
        for (ScheduledNotificationRepository.Due item : due) {
            try {
                TenantContext.setGymId(item.gymId());
                if (scheduled.markSent(item.id(), now) == 0) {
                    continue;
                }
                if (!isBookingStillActive(item.gymId(), item.bookingId())) {
                    continue;
                }
                ClassSession session = item.sessionId() == null ? null
                        : sessionRepository.findById(item.gymId(), item.sessionId(), null).orElse(null);
                if (item.sessionId() != null && (session == null || !"SCHEDULED".equals(session.status()))) {
                    continue;
                }
                String className = session == null ? "tu clase" : session.className();
                int hours = hoursFromDedup(item.dedupKey());
                String title = "Recordatorio de " + className;
                String body = "Tu clase " + className + " comienza en " + hours + " horas.";
                notify(item.gymId(), item.userId(), "BOOKING_REMINDER", "CLASS", title, body,
                        "/app/classes", "REMINDER_DELIVERY:" + item.dedupKey());
                processed++;
            } finally {
                TenantContext.clear();
            }
        }
        return processed;
    }

    public void cancelRemindersForBooking(long gymId, long bookingId) {
        scheduled.cancelForBooking(gymId, bookingId);
    }

    public List<TemplateResponse> templates(long gymId, String kind) {
        return templates.findByGym(gymId, kind);
    }

    public TemplateResponse saveTemplate(long gymId, TemplateRequest request, boolean active) {
        if (!Set.of("NOTIFICATION", "MESSAGE").contains(request.kind())) {
            throw ApiException.badRequest("INVALID_TEMPLATE_KIND", "Tipo de plantilla invalido.");
        }
        return templates.upsert(gymId, request, active);
    }

    private void dispatchPushAndEmail(long gymId, long userId, String eventType,
                                      long notificationId, String title, String body, String link) {
        if (preferences.isEnabled(gymId, userId, eventType, "PUSH")) {
            List<PushSubscriptionRepository.Subscription> subs = subscriptions.findByUser(gymId, userId);
            if (subs.isEmpty()) {
                deliveries.insert(gymId, notificationId, userId, "PUSH", "SKIPPED_NO_SUBSCRIPTION", null);
            } else {
                for (PushSubscriptionRepository.Subscription sub : subs) {
                    WebPushSender.PushResult result = webPush.send(
                            sub.endpoint(), sub.p256dh(), sub.auth(), title, body, link);
                    deliveries.insert(gymId, notificationId, userId, "PUSH",
                            result.ok() ? "SENT" : "FAILED", result.detail());
                    if (result.stale()) {
                        subscriptions.deleteById(gymId, sub.id());
                    }
                }
            }
        } else {
            deliveries.insert(gymId, notificationId, userId, "PUSH", "SKIPPED_DISABLED", null);
        }

        if (preferences.isEnabled(gymId, userId, eventType, "EMAIL")) {
            String email = profiles.find(gymId, userId).map(app.powerzone.access.MemberProfile::email).orElse(null);
            if (email == null || email.isBlank()) {
                deliveries.insert(gymId, notificationId, userId, "EMAIL", "SKIPPED_NO_EMAIL", null);
            } else {
                try {
                    mail.sendNotification(email, title, body, link);
                    deliveries.insert(gymId, notificationId, userId, "EMAIL", "SENT", null);
                } catch (Exception e) {
                    log.warn("Fallo al enviar correo de notificacion a {}: {}", email, e.getMessage());
                    deliveries.insert(gymId, notificationId, userId, "EMAIL", "FAILED", truncate(e.getMessage()));
                }
            }
        } else {
            deliveries.insert(gymId, notificationId, userId, "EMAIL", "SKIPPED_DISABLED", null);
        }
    }

    public List<Long> resolveAudienceForMessages(long gymId, String audienceType, String targetRole, List<Long> userIds) {
        return resolveAudience(gymId, audienceType, targetRole, userIds);
    }

    private List<Long> resolveAudience(long gymId, String audienceType, String targetRole, List<Long> userIds) {
        String type = audienceType == null || audienceType.isBlank() ? "INDIVIDUAL" : audienceType.trim().toUpperCase();
        if (!Set.of("INDIVIDUAL", "ROLE", "GROUP", "ALL").contains(type)) {
            throw ApiException.badRequest("INVALID_AUDIENCE", "Tipo de audiencia invalido.");
        }
        if (type.equals("INDIVIDUAL") || type.equals("GROUP")) {
            if (userIds == null || userIds.isEmpty()) {
                throw ApiException.badRequest("RECIPIENTS_REQUIRED", "Debe indicar al menos un usuario.");
            }
            return jdbc.query("""
                    SELECT id FROM users WHERE gym_id = ? AND id IN (%s) AND active = TRUE
                    """.formatted(userIds.stream().map(id -> "?").reduce((a, b) -> a + "," + b).orElse("?")),
                    (rs, rowNum) -> rs.getLong("id"),
                    prepend(gymId, userIds));
        }
        if (type.equals("ROLE")) {
            if (targetRole == null || targetRole.isBlank()) {
                throw ApiException.badRequest("ROLE_REQUIRED", "Debe indicar el rol destino.");
            }
            return jdbc.query("""
                    SELECT u.id FROM users u JOIN roles r ON r.id = u.role_id
                     WHERE u.gym_id = ? AND r.code = ? AND u.active = TRUE
                    """, (rs, rowNum) -> rs.getLong("id"), gymId, targetRole.trim().toUpperCase());
        }
        return jdbc.query("SELECT id FROM users WHERE gym_id = ? AND active = TRUE",
                (rs, rowNum) -> rs.getLong("id"), gymId);
    }

    private static Object[] prepend(long gymId, List<Long> ids) {
        Object[] args = new Object[ids.size() + 1];
        args[0] = gymId;
        for (int i = 0; i < ids.size(); i++) {
            args[i + 1] = ids.get(i);
        }
        return args;
    }

    private GymReminderConfig reminderConfig(long gymId) {
        Boolean enabled = jdbc.queryForObject("SELECT reminder_enabled FROM gyms WHERE id = ?", Boolean.class, gymId);
        Array raw = jdbc.queryForObject("SELECT reminder_hours_before FROM gyms WHERE id = ?", Array.class, gymId);
        List<Integer> hours = new ArrayList<>();
        if (raw != null) {
            try {
                for (Object value : (Object[]) raw.getArray()) {
                    hours.add(((Number) value).intValue());
                }
            } catch (Exception e) {
                hours.addAll(List.of(24, 1));
            }
        } else {
            hours.addAll(List.of(24, 1));
        }
        return new GymReminderConfig(Boolean.TRUE.equals(enabled), hours);
    }

    private record GymReminderConfig(boolean enabled, List<Integer> hoursBefore) {
    }

    private boolean isBookingStillActive(long gymId, Long bookingId) {
        if (bookingId == null) {
            return true;
        }
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM class_bookings WHERE gym_id = ? AND id = ? AND status = 'BOOKED'
                """, Integer.class, gymId, bookingId);
        return count != null && count > 0;
    }

    private static int hoursFromDedup(String dedupKey) {
        String[] parts = dedupKey.split(":");
        if (parts.length >= 3) {
            try {
                return Integer.parseInt(parts[parts.length - 1]);
            } catch (NumberFormatException ignored) {
                return 1;
            }
        }
        return 1;
    }

    private static String validateEventType(String eventType) {
        String value = eventType == null || eventType.isBlank() ? "GENERAL" : eventType.trim().toUpperCase();
        if (!EVENT_TYPES.contains(value)) {
            throw ApiException.badRequest("INVALID_EVENT_TYPE", "Tipo de evento de notificacion invalido.");
        }
        return value;
    }

    private static String truncate(String text) {
        if (text == null) {
            return null;
        }
        return text.length() > 240 ? text.substring(0, 240) : text;
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
