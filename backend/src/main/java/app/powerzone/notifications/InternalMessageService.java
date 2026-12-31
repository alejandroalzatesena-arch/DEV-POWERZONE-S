package app.powerzone.notifications;

import app.powerzone.common.ApiException;
import app.powerzone.notifications.dto.InternalMessageDtos.MessageResponse;
import app.powerzone.notifications.dto.InternalMessageDtos.SendMessageRequest;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Envio, bandeja, lectura y confirmacion de mensajes internos (PPP-40). */
@Service
public class InternalMessageService {

    private final InternalMessageRepository repository;
    private final NotificationService notifications;
    private final NotificationTemplateRepository templates;
    private final JdbcTemplate jdbc;

    public InternalMessageService(InternalMessageRepository repository,
                                  NotificationService notifications,
                                  NotificationTemplateRepository templates,
                                  JdbcTemplate jdbc) {
        this.repository = repository;
        this.notifications = notifications;
        this.templates = templates;
        this.jdbc = jdbc;
    }

    @Transactional
    public MessageResponse send(long gymId, long senderId, SendMessageRequest request) {
        String title = request.title();
        String body = request.body();
        if (request.templateCode() != null && !request.templateCode().isBlank()) {
            var template = templates.findByCode(gymId, request.templateCode(), "MESSAGE")
                    .filter(t -> t.active())
                    .orElseThrow(() -> ApiException.badRequest("TEMPLATE_NOT_FOUND",
                            "No se encontro una plantilla de mensaje activa con ese codigo."));
            body = template.body().replace("{body}", body).replace("{gym}", "PowerZone");
            if (title.isBlank()) {
                title = template.title().replace("{gym}", "PowerZone");
            }
        }
        List<Long> recipients = notifications.resolveAudienceForMessages(
                gymId, request.audienceType(), request.targetRole(), request.userIds());
        long id = repository.insert(gymId, senderId, request.audienceType().trim().toUpperCase(),
                request.targetRole(), title, body, request.attachmentUrl(), request.link(),
                request.templateCode());
        for (long userId : recipients) {
            repository.insertRecipient(gymId, id, userId);
            if (request.sendNotification() == null || request.sendNotification()) {
                notifications.notify(gymId, userId, "INTERNAL_MESSAGE", "MESSAGE",
                        title, body, request.link() != null ? request.link() : "/app/messages",
                        "INTERNAL_MESSAGE:" + id + ":" + userId);
            }
        }
        return repository.findById(gymId, id, senderId)
                .orElseThrow(() -> new IllegalStateException("No se pudo recuperar el mensaje enviado"));
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> inbox(long gymId, long userId, boolean onlyUnread, int limit) {
        return repository.inbox(gymId, userId, onlyUnread, limit);
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> sent(long gymId, int limit) {
        return repository.sent(gymId, limit);
    }

    @Transactional(readOnly = true)
    public MessageResponse get(long gymId, long messageId, long userId) {
        return repository.findById(gymId, messageId, userId)
                .orElseThrow(() -> ApiException.notFound("MESSAGE_NOT_FOUND", "No se encontro el mensaje."));
    }

    @Transactional
    public MessageResponse markRead(long gymId, long messageId, long userId) {
        requireRecipient(gymId, messageId, userId);
        repository.markRead(gymId, messageId, userId);
        return get(gymId, messageId, userId);
    }

    @Transactional
    public MessageResponse markAck(long gymId, long messageId, long userId) {
        requireRecipient(gymId, messageId, userId);
        repository.markAck(gymId, messageId, userId);
        return get(gymId, messageId, userId);
    }

    private void requireRecipient(long gymId, long messageId, long userId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM internal_message_recipients
                 WHERE gym_id = ? AND message_id = ? AND user_id = ?
                """, Integer.class, gymId, messageId, userId);
        if (count == null || count == 0) {
            throw ApiException.notFound("MESSAGE_NOT_FOUND", "No tienes este mensaje en tu bandeja.");
        }
    }
}
