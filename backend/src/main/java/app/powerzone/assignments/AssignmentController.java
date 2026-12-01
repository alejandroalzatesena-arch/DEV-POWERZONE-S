package app.powerzone.assignments;

import app.powerzone.assignments.dto.CreateAssignmentRequest;
import app.powerzone.assignments.dto.BulkAssignmentRequest;
import app.powerzone.common.SecurityUtils;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assignments")
public class AssignmentController {

    private final AssignmentService service;

    public AssignmentController(AssignmentService service) {
        this.service = service;
    }

    @GetMapping
    public List<AssignmentResponse> list(@RequestParam(required = false) Long userId) {
        return service.list(
                SecurityUtils.currentUserId(),
                SecurityUtils.currentGymId(),
                SecurityUtils.isStaff(),
                userId);
    }

    /** El personal asigna una rutina a un miembro del gimnasio. */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAINER', 'SUPER_ADMIN')")
    public ResponseEntity<AssignmentResponse> assign(
            @Valid @RequestBody CreateAssignmentRequest request) {
        AssignmentResponse response = service.assign(
                SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), request);
        return ResponseEntity.created(URI.create("/api/v1/assignments/" + response.id()))
                .body(response);
    }

    /** Asigna la misma rutina a varios miembros en una sola operacion. */
    @PostMapping("/bulk")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAINER', 'SUPER_ADMIN')")
    public ResponseEntity<List<AssignmentResponse>> assignBulk(
            @Valid @RequestBody BulkAssignmentRequest request) {
        List<AssignmentResponse> response = service.assignBulk(
                SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{assignmentId}")
    public ResponseEntity<Void> remove(@PathVariable long assignmentId) {
        service.remove(
                assignmentId,
                SecurityUtils.currentUserId(),
                SecurityUtils.currentGymId(),
                SecurityUtils.isStaff());
        return ResponseEntity.noContent().build();
    }
}
