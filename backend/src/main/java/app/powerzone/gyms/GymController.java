package app.powerzone.gyms;

import app.powerzone.common.TenantContext;
import app.powerzone.gyms.dto.GymRequest;
import app.powerzone.gyms.dto.GymResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/gyms")
public class GymController {

    private final GymService gymService;

    public GymController(GymService gymService) {
        this.gymService = gymService;
    }

    @GetMapping("/current")
    public GymResponse current() {
        return gymService.current(TenantContext.requireGymId());
    }

    @PutMapping("/current")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public GymResponse updateCurrent(@Valid @RequestBody app.powerzone.gyms.dto.GymConfigRequest request) {
        return gymService.updateConfig(TenantContext.requireGymId(), request);
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<GymResponse> list() {
        return gymService.findAll();
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<GymResponse> create(@Valid @RequestBody GymRequest request) {
        return ResponseEntity.status(201).body(gymService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public GymResponse update(@PathVariable long id, @Valid @RequestBody GymRequest request) {
        return gymService.update(id, request);
    }
}
