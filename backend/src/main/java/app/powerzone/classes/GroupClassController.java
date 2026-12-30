package app.powerzone.classes;

import app.powerzone.classes.dto.ClassSessionRequest;
import app.powerzone.classes.dto.ClassSessionResponse;
import app.powerzone.classes.dto.GroupClassRequest;
import app.powerzone.classes.dto.GroupClassResponse;
import app.powerzone.classes.dto.SessionStatusRequest;
import app.powerzone.common.SecurityUtils;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/classes")
public class GroupClassController {

    private final GroupClassService service;

    public GroupClassController(GroupClassService service) {
        this.service = service;
    }

    @GetMapping
    public List<GroupClassResponse> listClasses() {
        return service.listClasses(SecurityUtils.currentGymId());
    }

    @GetMapping("/{classId}")
    public GroupClassResponse getClass(@PathVariable long classId) {
        return service.getClass(SecurityUtils.currentGymId(), classId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','TRAINER','SUPER_ADMIN')")
    public ResponseEntity<GroupClassResponse> createClass(@Valid @RequestBody GroupClassRequest request) {
        GroupClassResponse created = service.createClass(SecurityUtils.currentGymId(), request);
        return ResponseEntity.created(URI.create("/api/v1/classes/" + created.id())).body(created);
    }

    @PutMapping("/{classId}")
    @PreAuthorize("hasAnyRole('ADMIN','TRAINER','SUPER_ADMIN')")
    public GroupClassResponse updateClass(@PathVariable long classId, @Valid @RequestBody GroupClassRequest request) {
        return service.updateClass(SecurityUtils.currentGymId(), classId, request);
    }

    @GetMapping("/sessions")
    public List<ClassSessionResponse> listSessions(
            @RequestParam(required = false) Long classId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return service.listSessions(SecurityUtils.currentGymId(), classId, from, to, SecurityUtils.currentUserId());
    }

    @GetMapping("/sessions/{sessionId}")
    public ClassSessionResponse getSession(@PathVariable long sessionId) {
        return service.getSession(SecurityUtils.currentGymId(), sessionId, SecurityUtils.currentUserId());
    }

    @PostMapping("/{classId}/sessions")
    @PreAuthorize("hasAnyRole('ADMIN','TRAINER','SUPER_ADMIN')")
    public ResponseEntity<ClassSessionResponse> createSession(@PathVariable long classId,
                                                              @Valid @RequestBody ClassSessionRequest request) {
        ClassSessionResponse created = service.createSession(SecurityUtils.currentGymId(), classId, request);
        return ResponseEntity.created(URI.create("/api/v1/classes/sessions/" + created.id())).body(created);
    }

    @PutMapping("/sessions/{sessionId}")
    @PreAuthorize("hasAnyRole('ADMIN','TRAINER','SUPER_ADMIN')")
    public ClassSessionResponse updateSession(@PathVariable long sessionId,
                                              @Valid @RequestBody ClassSessionRequest request) {
        return service.updateSession(SecurityUtils.currentGymId(), sessionId, request);
    }

    @PatchMapping("/sessions/{sessionId}/status")
    @PreAuthorize("hasAnyRole('ADMIN','TRAINER','SUPER_ADMIN')")
    public ClassSessionResponse updateSessionStatus(@PathVariable long sessionId,
                                                    @Valid @RequestBody SessionStatusRequest request) {
        return service.updateSessionStatus(SecurityUtils.currentGymId(), sessionId, request.status());
    }
}

