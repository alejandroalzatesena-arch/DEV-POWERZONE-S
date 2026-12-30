package app.powerzone.access;

import app.powerzone.access.dto.AccessDecision;
import app.powerzone.access.dto.AttemptResponse;
import app.powerzone.access.dto.AttendanceResponse;
import app.powerzone.access.dto.CreateDeviceRequest;
import app.powerzone.access.dto.DeviceResponse;
import app.powerzone.access.dto.OccupancyAggregateResponse;
import app.powerzone.access.dto.OccupancyResponse;
import app.powerzone.access.dto.OfflineSyncRequest;
import app.powerzone.access.dto.OfflineSyncResponse;
import app.powerzone.access.dto.QrResponse;
import app.powerzone.access.dto.ReconcileOccupancyRequest;
import app.powerzone.access.dto.ReconcileOccupancyResponse;
import app.powerzone.access.dto.ValidateAccessRequest;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API del Sprint 7: QR dinamico, validacion en recepcion, asistencia y aforo.
 *
 * <p>El miembro emite su QR con {@code GET /me/access-qr}. Recepcion lo valida
 * con {@code POST /access/validate} y recibe una decision con el estado de la
 * membresia y del aforo. El resto de consultas es solo para el personal.</p>
 */
@RestController
@RequestMapping("/api/v1")
public class AccessController {

    private final AccessService accessService;
    private final AttendanceService attendanceService;
    private final OfflineAccessSyncService offlineSyncService;

    public AccessController(AccessService accessService,
                            AttendanceService attendanceService,
                            OfflineAccessSyncService offlineSyncService) {
        this.accessService = accessService;
        this.attendanceService = attendanceService;
        this.offlineSyncService = offlineSyncService;
    }

    /** QR vigente del miembro autenticado. Se regenera cuando expira. */
    @GetMapping("/me/access-qr")
    public QrResponse qr() {
        return accessService.issueQr(
                SecurityUtils.currentUserId(),
                SecurityUtils.currentGymId());
    }

    /** Escaneo desde la tablet o celular de recepcion. */
    @PostMapping("/access/validate")
    @PreAuthorize("hasAnyRole('ADMIN','TRAINER','SUPER_ADMIN')")
    public AccessDecision validate(@Valid @RequestBody ValidateAccessRequest request) {
        return accessService.validate(SecurityUtils.currentGymId(), request);
    }

    /** Sincroniza intentos capturados sin conexion (PPP-242), de forma idempotente. */
    @PostMapping("/access/offline-sync")
    @PreAuthorize("hasAnyRole('ADMIN','TRAINER','SUPER_ADMIN')")
    public OfflineSyncResponse syncOffline(@Valid @RequestBody OfflineSyncRequest request) {
        return offlineSyncService.sync(SecurityUtils.currentGymId(), request);
    }

    /** Auditoria de intentos autorizados y denegados. */
    @GetMapping("/access/attempts")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public List<AttemptResponse> attempts(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String result,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "100") int limit) {
        return accessService.attempts(
                SecurityUtils.currentGymId(), userId, result, from, to, limit);
    }

    @GetMapping("/access/devices")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public List<DeviceResponse> devices() {
        return accessService.devices(SecurityUtils.currentGymId());
    }

    @PostMapping("/access/devices")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<DeviceResponse> createDevice(
            @Valid @RequestBody CreateDeviceRequest request) {
        DeviceResponse device = accessService.createDevice(
                SecurityUtils.currentGymId(), request);
        return ResponseEntity.created(URI.create("/api/v1/access/devices/" + device.id()))
                .body(device);
    }

    @PatchMapping("/access/devices/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public DeviceResponse updateDevice(
            @PathVariable long id,
            @RequestParam boolean active) {
        return accessService.setDeviceActive(SecurityUtils.currentGymId(), id, active);
    }

    /** Historial de asistencia: cada quien ve el suyo, el personal filtra. */
    @GetMapping("/attendance")
    public List<AttendanceResponse> attendance(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "100") int limit) {
        return attendanceService.history(
                SecurityUtils.currentGymId(),
                SecurityUtils.currentUserId(),
                SecurityUtils.isStaff(),
                userId, from, to, limit);
    }

    /** Aforo instantaneo de la sede. */
    @GetMapping("/attendance/occupancy")
    public OccupancyResponse occupancy() {
        return OccupancyResponse.from(attendanceService.occupancy(SecurityUtils.currentGymId()));
    }

    /** Serie por hora con entradas, salidas y ocupacion resultante. */
    @GetMapping("/attendance/occupancy/history")
    @PreAuthorize("hasAnyRole('ADMIN','TRAINER','SUPER_ADMIN')")
    public List<OccupancyPoint> occupancyHistory(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return attendanceService.occupancyHistory(SecurityUtils.currentGymId(), from, to);
    }

    /**
     * Agregados operativos del rango: entradas, salidas, miembros unicos,
     * pico y promedio de ocupacion, con franjas por hora o por dia.
     */
    @GetMapping("/attendance/occupancy/aggregates")
    @PreAuthorize("hasAnyRole('ADMIN','TRAINER','SUPER_ADMIN')")
    public OccupancyAggregateResponse occupancyAggregates(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "hour") String granularity) {
        return attendanceService.aggregates(
                SecurityUtils.currentGymId(), from, to, granularity);
    }

    /**
     * Reconcilia el aforo cerrando sesiones abiertas obsoletas. Es una accion
     * administrativa y queda auditada como un intento manual.
     */
    @PostMapping("/attendance/occupancy/reconcile")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ReconcileOccupancyResponse reconcileOccupancy(
            @RequestBody(required = false) ReconcileOccupancyRequest request) {
        Instant closeBefore = request == null ? null : request.closeBefore();
        AttendanceService.Reconciliation reconciliation = attendanceService.reconcile(
                SecurityUtils.currentGymId(), closeBefore, SecurityUtils.currentUserId());
        return ReconcileOccupancyResponse.from(reconciliation, Instant.now());
    }
}
