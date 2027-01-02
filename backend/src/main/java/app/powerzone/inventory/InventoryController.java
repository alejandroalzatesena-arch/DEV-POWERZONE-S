package app.powerzone.inventory;

import app.powerzone.common.SecurityUtils;
import app.powerzone.inventory.dto.InventoryDtos.AlertResponse;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentRequest;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentResponse;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentStatusRequest;
import app.powerzone.inventory.dto.InventoryDtos.GuideRequest;
import app.powerzone.inventory.dto.InventoryDtos.GuideResponse;
import app.powerzone.inventory.dto.InventoryDtos.MaintenanceRequest;
import app.powerzone.inventory.dto.InventoryDtos.MaintenanceResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API de inventario, mantenimiento, guias de maquina y panel de alertas (Sprint 10). */
@RestController
@RequestMapping("/api/v1/inventory")
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','TRAINER')")
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @GetMapping
    public List<EquipmentResponse> list(@RequestParam(required = false) String status,
                                        @RequestParam(required = false) String type,
                                        @RequestParam(required = false) String q) {
        return service.search(SecurityUtils.currentGymId(), status, type, q);
    }

    @GetMapping("/alerts")
    public List<AlertResponse> alerts(@RequestParam(defaultValue = "7") int days) {
        return service.alerts(SecurityUtils.currentGymId(), days);
    }

    @GetMapping("/qr/{token}")
    public EquipmentResponse byQr(@PathVariable String token) {
        return service.getByQr(SecurityUtils.currentGymId(), token);
    }

    @GetMapping("/{equipmentId}")
    public EquipmentResponse get(@PathVariable long equipmentId) {
        return service.get(SecurityUtils.currentGymId(), equipmentId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<EquipmentResponse> create(@Valid @RequestBody EquipmentRequest request) {
        EquipmentResponse created = service.create(SecurityUtils.currentGymId(), request);
        return ResponseEntity.created(URI.create("/api/v1/inventory/" + created.id())).body(created);
    }

    @PutMapping("/{equipmentId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public EquipmentResponse update(@PathVariable long equipmentId, @Valid @RequestBody EquipmentRequest request) {
        return service.update(SecurityUtils.currentGymId(), equipmentId, request);
    }

    @PatchMapping("/{equipmentId}/status")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public EquipmentResponse updateStatus(@PathVariable long equipmentId,
                                          @Valid @RequestBody EquipmentStatusRequest request) {
        return service.updateStatus(SecurityUtils.currentGymId(), equipmentId, request);
    }

    @DeleteMapping("/{equipmentId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable long equipmentId) {
        service.delete(SecurityUtils.currentGymId(), equipmentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{equipmentId}/maintenance")
    public List<MaintenanceResponse> maintenance(@PathVariable long equipmentId) {
        return service.listMaintenance(SecurityUtils.currentGymId(), equipmentId);
    }

    @PostMapping("/{equipmentId}/maintenance")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<MaintenanceResponse> recordMaintenance(@PathVariable long equipmentId,
                                                                 @Valid @RequestBody MaintenanceRequest request) {
        MaintenanceResponse created = service.recordMaintenance(SecurityUtils.currentGymId(), equipmentId, request);
        return ResponseEntity.created(URI.create("/api/v1/inventory/" + equipmentId + "/maintenance/" + created.id()))
                .body(created);
    }

    @GetMapping("/{equipmentId}/guide")
    public GuideResponse guide(@PathVariable long equipmentId) {
        return service.getGuide(SecurityUtils.currentGymId(), equipmentId);
    }

    @PutMapping("/{equipmentId}/guide")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public GuideResponse saveGuide(@PathVariable long equipmentId, @Valid @RequestBody GuideRequest request) {
        return service.saveGuide(SecurityUtils.currentGymId(), equipmentId, request);
    }
}
