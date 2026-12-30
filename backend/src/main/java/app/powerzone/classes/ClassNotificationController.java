package app.powerzone.classes;

import app.powerzone.classes.dto.ClassNotificationResponse;
import app.powerzone.common.ApiException;
import app.powerzone.common.SecurityUtils;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ClassNotificationController {

    private final ClassNotificationRepository repository;

    public ClassNotificationController(ClassNotificationRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/me/class-notifications")
    public List<ClassNotificationResponse> mine() {
        return repository.findByUser(SecurityUtils.currentGymId(), SecurityUtils.currentUserId());
    }

    @PatchMapping("/me/class-notifications/{id}/read")
    public ClassNotificationResponse markRead(@PathVariable long id) {
        return repository.markRead(SecurityUtils.currentGymId(), SecurityUtils.currentUserId(), id)
                .orElseThrow(() -> ApiException.notFound("NOTIFICATION_NOT_FOUND", "No se encontro la notificacion."));
    }
}
