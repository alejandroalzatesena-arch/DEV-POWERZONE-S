package app.powerzone.notifications;

import app.powerzone.common.ApiException;
import app.powerzone.common.SecurityUtils;
import app.powerzone.notifications.dto.NotificationDtos.DeliveryResponse;
import app.powerzone.notifications.dto.NotificationDtos.NotificationResponse;
import app.powerzone.notifications.dto.NotificationDtos.PreferenceRequest;
import app.powerzone.notifications.dto.NotificationDtos.PreferenceResponse;
import app.powerzone.notifications.dto.NotificationDtos.PublishRequest;
import app.powerzone.notifications.dto.NotificationDtos.PushSubscriptionRequest;
import app.powerzone.notifications.dto.NotificationDtos.PushSubscriptionResponse;
import app.powerzone.notifications.dto.NotificationDtos.TemplateRequest;
import app.powerzone.notifications.dto.NotificationDtos.TemplateResponse;
import app.powerzone.notifications.dto.NotificationDtos.UnreadCountResponse;
import app.powerzone.notifications.dto.NotificationDtos.VapidKeyResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Centro de notificaciones, preferencias, suscripciones push y Delivery log. */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationRepository notifications;
    private final NotificationPreferenceRepository preferences;
    private final PushSubscriptionRepository subscriptions;
    private final NotificationDeliveryRepository deliveries;
    private final NotificationService service;
    private final WebPushSender webPush;

    public NotificationController(NotificationRepository notifications,
                                  NotificationPreferenceRepository preferences,
                                  PushSubscriptionRepository subscriptions,
                                  NotificationDeliveryRepository deliveries,
                                  NotificationService service,
                                  WebPushSender webPush) {
        this.notifications = notifications;
        this.preferences = preferences;
        this.subscriptions = subscriptions;
        this.deliveries = deliveries;
        this.service = service;
        this.webPush = webPush;
    }

    @GetMapping
    public Map<String, Object> mine(@RequestParam(defaultValue = "50") int limit) {
        long gymId = SecurityUtils.currentGymId();
        long userId = SecurityUtils.currentUserId();
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return Map.of(
                "items", notifications.findByUser(gymId, userId, safeLimit),
                "unread", notifications.unreadCount(gymId, userId));
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount() {
        return new UnreadCountResponse(notifications.unreadCount(
                SecurityUtils.currentGymId(), SecurityUtils.currentUserId()));
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(@PathVariable long id) {
        return notifications.markRead(SecurityUtils.currentGymId(), SecurityUtils.currentUserId(), id)
                .orElseThrow(() -> ApiException.notFound("NOTIFICATION_NOT_FOUND", "No se encontro la notificacion."));
    }

    @PatchMapping("/read-all")
    public Map<String, Object> markAllRead() {
        int updated = notifications.markAllRead(SecurityUtils.currentGymId(), SecurityUtils.currentUserId());
        return Map.of("updated", updated);
    }

    @GetMapping("/preferences")
    public List<PreferenceResponse> getPreferences() {
        return preferences.findByUser(SecurityUtils.currentGymId(), SecurityUtils.currentUserId());
    }

    @PutMapping("/preferences")
    public PreferenceResponse savePreference(@Valid @RequestBody PreferenceRequest request) {
        if (!NotificationService.CHANNELS.contains(request.channel())) {
            throw ApiException.badRequest("INVALID_CHANNEL", "Canal de notificacion invalido.");
        }
        if (!NotificationService.EVENT_TYPES.contains(request.eventType())) {
            throw ApiException.badRequest("INVALID_EVENT_TYPE", "Tipo de evento invalido.");
        }
        return preferences.upsert(SecurityUtils.currentGymId(), SecurityUtils.currentUserId(),
                request.eventType(), request.channel(), request.enabled());
    }

    @GetMapping("/vapid-public-key")
    public VapidKeyResponse vapidPublicKey() {
        return new VapidKeyResponse(webPush.publicKey());
    }

    @PostMapping("/push-subscriptions")
    public PushSubscriptionResponse subscribe(@Valid @RequestBody PushSubscriptionRequest request) {
        return subscriptions.upsert(SecurityUtils.currentGymId(), SecurityUtils.currentUserId(), request);
    }

    @DeleteMapping("/push-subscriptions")
    public Map<String, Object> unsubscribe(@RequestParam String endpoint) {
        int removed = subscriptions.delete(SecurityUtils.currentGymId(), SecurityUtils.currentUserId(), endpoint);
        return Map.of("removed", removed);
    }

    @DeleteMapping("/push-subscriptions/{id}")
    public Map<String, Object> unsubscribeById(@PathVariable long id) {
        int removed = subscriptions.deleteById(SecurityUtils.currentGymId(), id);
        return Map.of("removed", removed);
    }

    @GetMapping("/deliveries")
    public List<DeliveryResponse> deliveries(@RequestParam(defaultValue = "100") int limit) {
        requireStaff();
        return deliveries.findRecent(SecurityUtils.currentGymId(), Math.max(1, Math.min(limit, 200)));
    }

    @PostMapping("/publish")
    public Map<String, Object> publish(@Valid @RequestBody PublishRequest request) {
        requireStaff();
        List<Long> recipients = service.publish(SecurityUtils.currentGymId(), request);
        return Map.of("recipients", recipients.size());
    }

    @GetMapping("/templates")
    public List<TemplateResponse> templates(@RequestParam(required = false) String kind) {
        requireStaff();
        return service.templates(SecurityUtils.currentGymId(), kind);
    }

    @PostMapping("/templates")
    public TemplateResponse saveTemplate(@Valid @RequestBody TemplateRequest request) {
        requireStaff();
        return service.saveTemplate(SecurityUtils.currentGymId(), request,
                request.active() == null || request.active());
    }

    private static void requireStaff() {
        if (!SecurityUtils.isStaff()) {
            throw ApiException.forbidden("STAFF_ONLY", "Solo el personal puede realizar esta accion.");
        }
    }
}
