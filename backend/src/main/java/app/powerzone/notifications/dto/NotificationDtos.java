package app.powerzone.notifications.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/** Contratos del centro de notificaciones y preferencias (Sprint 9 - PPP-39). */
public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(
            long id,
            String eventType,
            String category,
            String title,
            String body,
            String link,
            Instant createdAt,
            Instant readAt) {
    }

    public record UnreadCountResponse(long unread) {
    }

    public record PreferenceRequest(
            @NotBlank @Size(max = 48) String eventType,
            @NotBlank @Size(max = 16) String channel,
            @NotNull Boolean enabled) {
    }

    public record PreferenceResponse(
            long id,
            String eventType,
            String channel,
            boolean enabled) {
    }

    public record PushSubscriptionRequest(
            @NotBlank String endpoint,
            @NotBlank String p256dh,
            @NotBlank String auth,
            @Size(max = 255) String userAgent) {
    }

    public record PushSubscriptionResponse(
            long id,
            String endpoint) {
    }

    public record DeliveryResponse(
            long id,
            long notificationId,
            long userId,
            String channel,
            String status,
            String detail,
            Instant createdAt) {
    }

    public record PublishRequest(
            @Size(max = 48) String eventType,
            @Size(max = 24) String category,
            @NotBlank @Size(max = 160) String title,
            @NotBlank String body,
            @Size(max = 255) String link,
            @Size(max = 160) String dedupKey,
            String audienceType,
            String targetRole,
            List<Long> userIds) {
    }

    public record TemplateRequest(
            @NotBlank @Size(max = 60) String code,
            @NotBlank @Size(max = 16) String kind,
            @NotBlank @Size(max = 160) String title,
            @NotBlank String body,
            Boolean active) {
    }

    public record TemplateResponse(
            long id,
            String code,
            String kind,
            String title,
            String body,
            boolean active) {
    }

    public record VapidKeyResponse(String publicKey) {
    }
}
