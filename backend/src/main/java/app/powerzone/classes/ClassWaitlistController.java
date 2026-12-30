package app.powerzone.classes;

import app.powerzone.classes.dto.WaitlistResponse;
import app.powerzone.common.SecurityUtils;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ClassWaitlistController {

    private final ClassWaitlistService service;

    public ClassWaitlistController(ClassWaitlistService service) {
        this.service = service;
    }

    @PostMapping("/classes/sessions/{sessionId}/waitlist")
    public ResponseEntity<WaitlistResponse> join(@PathVariable long sessionId) {
        WaitlistResponse created = service.join(SecurityUtils.currentGymId(), sessionId,
                SecurityUtils.currentUserId(), SecurityUtils.isStaff());
        return ResponseEntity.status(201).body(created);
    }

    @DeleteMapping("/classes/sessions/{sessionId}/waitlist/me")
    public WaitlistResponse leave(@PathVariable long sessionId) {
        return service.leave(SecurityUtils.currentGymId(), sessionId, SecurityUtils.currentUserId());
    }

    @GetMapping("/me/class-waitlist")
    public List<WaitlistResponse> mine() {
        return service.myEntries(SecurityUtils.currentGymId(), SecurityUtils.currentUserId());
    }

    @GetMapping("/classes/sessions/{sessionId}/waitlist")
    public List<WaitlistResponse> sessionEntries(@PathVariable long sessionId) {
        return service.sessionEntries(SecurityUtils.currentGymId(), sessionId, SecurityUtils.isStaff());
    }
}
