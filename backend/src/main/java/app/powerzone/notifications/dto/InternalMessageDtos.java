package app.powerzone.notifications.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/** Contratos de mensajeria interna (Sprint 9 - PPP-40). */
public final class InternalMessageDtos {

    private InternalMessageDtos() {
    }

    public record SendMessageRequest(
            @NotBlank @Size(max = 16) String audienceType,
            @Size(max = 24) String targetRole,
            List<Long> userIds,
            @NotBlank @Size(max = 160) String title,
            @NotBlank String body,
            @Size(max = 1000) String attachmentUrl,
            @Size(max = 255) String link,
            @Size(max = 60) String templateCode,
            Boolean sendNotification) {
    }

    public record MessageResponse(
            long id,
            long senderId,
            String senderName,
            String audienceType,
            String targetRole,
            String title,
            String body,
            String attachmentUrl,
            String link,
            String templateCode,
            Instant sentAt,
            long recipientCount,
            long readCount,
            long ackCount,
            Boolean readByMe,
            Boolean ackByMe) {
    }

    public record RecipientResponse(
            long messageId,
            long userId,
            String userName,
            Instant readAt,
            Instant ackAt,
            Instant deliveredAt) {
    }
}
