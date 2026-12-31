package app.powerzone.notifications;

import app.powerzone.common.ApiException;
import app.powerzone.common.SecurityUtils;
import app.powerzone.notifications.dto.InternalMessageDtos.MessageResponse;
import app.powerzone.notifications.dto.InternalMessageDtos.RecipientResponse;
import app.powerzone.notifications.dto.InternalMessageDtos.SendMessageRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Bandeja y envio de mensajeria interna. */
@RestController
@RequestMapping("/api/v1/messages")
public class InternalMessageController {

    private final InternalMessageService service;
    private final InternalMessageRepository repository;

    public InternalMessageController(InternalMessageService service, InternalMessageRepository repository) {
        this.service = service;
        this.repository = repository;
    }

    @GetMapping("/inbox")
    public Map<String, Object> inbox(@RequestParam(defaultValue = "false") boolean unread,
                                     @RequestParam(defaultValue = "50") int limit) {
        long gymId = SecurityUtils.currentGymId();
        long userId = SecurityUtils.currentUserId();
        return Map.of(
                "items", service.inbox(gymId, userId, unread, limit),
                "unread", repository.unreadCount(gymId, userId));
    }

    @GetMapping("/unread-count")
    public Map<String, Object> unreadCount() {
        return Map.of("unread", repository.unreadCount(
                SecurityUtils.currentGymId(), SecurityUtils.currentUserId()));
    }

    @GetMapping("/sent")
    public List<MessageResponse> sent(@RequestParam(defaultValue = "50") int limit) {
        requireStaff();
        return service.sent(SecurityUtils.currentGymId(), limit);
    }

    @GetMapping("/{id}")
    public MessageResponse get(@PathVariable long id) {
        return service.get(SecurityUtils.currentGymId(), id, SecurityUtils.currentUserId());
    }

    @GetMapping("/{id}/recipients")
    public List<RecipientResponse> recipients(@PathVariable long id) {
        requireStaff();
        return repository.recipients(SecurityUtils.currentGymId(), id);
    }

    @PostMapping
    public MessageResponse send(@Valid @RequestBody SendMessageRequest request) {
        requireStaff();
        return service.send(SecurityUtils.currentGymId(), SecurityUtils.currentUserId(), request);
    }

    @PatchMapping("/{id}/read")
    public MessageResponse markRead(@PathVariable long id) {
        return service.markRead(SecurityUtils.currentGymId(), id, SecurityUtils.currentUserId());
    }

    @PatchMapping("/{id}/ack")
    public MessageResponse markAck(@PathVariable long id) {
        return service.markAck(SecurityUtils.currentGymId(), id, SecurityUtils.currentUserId());
    }

    private static void requireStaff() {
        if (!SecurityUtils.isStaff()) {
            throw ApiException.forbidden("STAFF_ONLY", "Solo el personal puede realizar esta accion.");
        }
    }
}
