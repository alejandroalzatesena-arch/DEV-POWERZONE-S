package app.powerzone.goals;

import app.powerzone.common.SecurityUtils;
import app.powerzone.goals.dto.CreateGoalRequest;
import app.powerzone.goals.dto.UpdateGoalStatusRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/goals")
public class GoalController {

    private final GoalService service;

    public GoalController(GoalService service) {
        this.service = service;
    }

    @GetMapping
    public List<GoalResponse> list(@RequestParam(required = false) Long userId) {
        long actor = SecurityUtils.currentUserId();
        long target = userId == null ? actor : userId;
        if (target != actor && !SecurityUtils.isStaff()) {
            throw app.powerzone.common.ApiException.forbidden(
                    "GOAL_FORBIDDEN", "Solo puedes consultar tus propias metas.");
        }
        return service.list(target);
    }

    @PostMapping
    public ResponseEntity<GoalResponse> create(@Valid @RequestBody CreateGoalRequest request) {
        GoalResponse response = service.create(
                SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), request);
        return ResponseEntity.created(URI.create("/api/v1/goals/" + response.id()))
                .body(response);
    }

    @PatchMapping("/{goalId}/status")
    public GoalResponse updateStatus(@PathVariable long goalId,
                                     @Valid @RequestBody UpdateGoalStatusRequest request) {
        return service.updateStatus(
                goalId, SecurityUtils.currentUserId(), request.status());
    }

    @DeleteMapping("/{goalId}")
    public ResponseEntity<Void> remove(@PathVariable long goalId) {
        service.remove(goalId, SecurityUtils.currentUserId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/achievements")
    public List<Achievement> achievements() {
        return service.achievements(SecurityUtils.currentUserId());
    }
}
