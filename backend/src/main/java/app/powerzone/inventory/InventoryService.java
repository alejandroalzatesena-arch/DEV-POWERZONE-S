package app.powerzone.inventory;

import app.powerzone.common.ApiException;
import app.powerzone.inventory.dto.InventoryDtos.AlertResponse;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentRequest;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentResponse;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentStatusRequest;
import app.powerzone.inventory.dto.InventoryDtos.GuideRequest;
import app.powerzone.inventory.dto.InventoryDtos.GuideResponse;
import app.powerzone.inventory.dto.InventoryDtos.MaintenanceRequest;
import app.powerzone.inventory.dto.InventoryDtos.MaintenanceResponse;
import app.powerzone.notifications.NotificationService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gestion de inventario, mantenimiento, guias de maquina y alertas preventivas (Sprint 10). */
@Service
public class InventoryService {

    private static final Set<String> EQUIPMENT_TYPES =
            Set.of("CARDIO", "STRENGTH", "FUNCTIONAL", "FREE_WEIGHT", "OTHER");
    private static final Set<String> EQUIPMENT_STATUSES =
            Set.of("OPERATIVE", "MAINTENANCE", "OUT_OF_SERVICE");
    private static final Set<String> GUIDE_STATUSES = Set.of("DRAFT", "PUBLISHED");

    private final EquipmentRepository equipmentRepository;
    private final MaintenanceLogRepository maintenanceRepository;
    private final EquipmentGuideRepository guideRepository;
    private final NotificationService notificationService;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public InventoryService(EquipmentRepository equipmentRepository,
                            MaintenanceLogRepository maintenanceRepository,
                            EquipmentGuideRepository guideRepository,
                            NotificationService notificationService,
                            JdbcTemplate jdbc,
                            Clock clock) {
        this.equipmentRepository = equipmentRepository;
        this.maintenanceRepository = maintenanceRepository;
        this.guideRepository = guideRepository;
        this.notificationService = notificationService;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<EquipmentResponse> search(long gymId, String status, String type, String q) {
        return equipmentRepository.search(gymId, status, type, q).stream()
                .map(EquipmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public EquipmentResponse get(long gymId, long equipmentId) {
        return EquipmentResponse.from(requireEquipment(gymId, equipmentId));
    }

    @Transactional(readOnly = true)
    public EquipmentResponse getByQr(long gymId, String rawToken) {
        String token = rawToken == null ? "" : rawToken.trim();
        if (token.startsWith("PZ-EQ:")) {
            token = token.substring("PZ-EQ:".length());
        }
        return equipmentRepository.findByQrToken(gymId, token)
                .map(EquipmentResponse::from)
                .orElseThrow(() -> ApiException.notFound("EQUIPMENT_QR_NOT_FOUND", "No se encontro una maquina para ese QR."));
    }

    @Transactional
    public EquipmentResponse create(long gymId, EquipmentRequest request) {
        String code = normalizeCode(request.code());
        if (equipmentRepository.codeExists(gymId, code, null)) {
            throw ApiException.conflict("EQUIPMENT_CODE_DUPLICATE", "Ya existe una maquina con ese codigo en la sede.");
        }
        String type = normalize(request.type(), null, EQUIPMENT_TYPES, "EQUIPMENT_TYPE_INVALID", "Tipo de maquina invalido.");
        String status = normalize(request.status(), "OPERATIVE", EQUIPMENT_STATUSES,
                "EQUIPMENT_STATUS_INVALID", "Estado de maquina invalido.");
        requireText(request.name(), "NAME_REQUIRED", "El nombre de la maquina es obligatorio.");
        requireText(request.location(), "LOCATION_REQUIRED", "La ubicacion es obligatoria.");
        String qrToken = UUID.randomUUID().toString().replace("-", "");
        Equipment created = equipmentRepository.insert(gymId, code, qrToken, request, status);
        return EquipmentResponse.from(created);
    }

    @Transactional
    public EquipmentResponse update(long gymId, long equipmentId, EquipmentRequest request) {
        requireEquipment(gymId, equipmentId);
        String code = normalizeCode(request.code());
        if (equipmentRepository.codeExists(gymId, code, equipmentId)) {
            throw ApiException.conflict("EQUIPMENT_CODE_DUPLICATE", "Ya existe una maquina con ese codigo en la sede.");
        }
        String type = normalize(request.type(), null, EQUIPMENT_TYPES, "EQUIPMENT_TYPE_INVALID", "Tipo de maquina invalido.");
        String status = normalize(request.status(), "OPERATIVE", EQUIPMENT_STATUSES,
                "EQUIPMENT_STATUS_INVALID", "Estado de maquina invalido.");
        requireText(request.name(), "NAME_REQUIRED", "El nombre de la maquina es obligatorio.");
        requireText(request.location(), "LOCATION_REQUIRED", "La ubicacion es obligatoria.");
        return equipmentRepository.update(gymId, equipmentId, code, request, status)
                .map(EquipmentResponse::from)
                .orElseThrow(() -> ApiException.notFound("EQUIPMENT_NOT_FOUND", "No se encontro la maquina."));
    }

    @Transactional
    public EquipmentResponse updateStatus(long gymId, long equipmentId, EquipmentStatusRequest request) {
        requireEquipment(gymId, equipmentId);
        String status = normalize(request.status(), null, EQUIPMENT_STATUSES,
                "EQUIPMENT_STATUS_INVALID", "Estado de maquina invalido.");
        return equipmentRepository.updateStatus(gymId, equipmentId, status, request.nextMaintenanceDate())
                .map(EquipmentResponse::from)
                .orElseThrow(() -> ApiException.notFound("EQUIPMENT_NOT_FOUND", "No se encontro la maquina."));
    }

    @Transactional
    public void delete(long gymId, long equipmentId) {
        requireEquipment(gymId, equipmentId);
        equipmentRepository.delete(gymId, equipmentId);
    }

    @Transactional(readOnly = true)
    public List<MaintenanceResponse> listMaintenance(long gymId, long equipmentId) {
        requireEquipment(gymId, equipmentId);
        return maintenanceRepository.findByEquipment(gymId, equipmentId).stream()
                .map(MaintenanceResponse::from).toList();
    }

    @Transactional
    public MaintenanceResponse recordMaintenance(long gymId, long equipmentId, MaintenanceRequest request) {
        Equipment equipment = requireEquipment(gymId, equipmentId);
        LocalDate date = request.maintenanceDate() == null ? LocalDate.now(clock) : request.maintenanceDate();
        requireText(request.technician(), "TECHNICIAN_REQUIRED", "El tecnico es obligatorio.");
        requireText(request.description(), "DESCRIPTION_REQUIRED", "La descripcion del mantenimiento es obligatoria.");
        MaintenanceLog log = maintenanceRepository.insert(gymId, equipmentId, date,
                request.technician().trim(), request.description().trim(), request.cost());
        if (request.status() != null && !request.status().isBlank()) {
            String status = normalize(request.status(), null, EQUIPMENT_STATUSES,
                    "EQUIPMENT_STATUS_INVALID", "Estado de maquina invalido.");
            equipmentRepository.updateStatus(gymId, equipmentId, status, request.nextMaintenanceDate());
        } else if (request.nextMaintenanceDate() != null) {
            equipmentRepository.updateStatus(gymId, equipmentId, equipment.status(), request.nextMaintenanceDate());
        }
        return MaintenanceResponse.from(log);
    }

    @Transactional(readOnly = true)
    public GuideResponse getGuide(long gymId, long equipmentId) {
        requireEquipment(gymId, equipmentId);
        return guideRepository.findByEquipment(gymId, equipmentId)
                .map(GuideResponse::from)
                .orElseThrow(() -> ApiException.notFound("GUIDE_NOT_FOUND", "La maquina todavia no tiene guia de uso."));
    }

    @Transactional
    public GuideResponse saveGuide(long gymId, long equipmentId, GuideRequest request) {
        requireEquipment(gymId, equipmentId);
        requireText(request.instructions(), "INSTRUCTIONS_REQUIRED", "Las instrucciones de uso son obligatorias.");
        requireText(request.safetyTips(), "SAFETY_TIPS_REQUIRED", "Las recomendaciones de seguridad son obligatorias.");
        String status = normalize(request.status(), "PUBLISHED", GUIDE_STATUSES,
                "GUIDE_STATUS_INVALID", "Estado de guia invalido.");
        if (request.videoUrl() != null && !request.videoUrl().isBlank()
                && !(request.videoUrl().startsWith("https://") || request.videoUrl().startsWith("http://"))) {
            throw ApiException.badRequest("VIDEO_URL_INVALID", "La URL del video debe comenzar por http:// o https://.");
        }
        return GuideResponse.from(guideRepository.upsert(gymId, equipmentId, request.instructions().trim(),
                trimToNull(request.settingsRecommended()), request.safetyTips().trim(),
                trimToNull(request.commonMistakes()), trimToNull(request.videoUrl()),
                status, request.exerciseIds() == null ? List.of() : request.exerciseIds()));
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> alerts(long gymId, int windowDays) {
        int safeWindow = Math.max(0, Math.min(windowDays, 90));
        LocalDate today = LocalDate.now(clock);
        return equipmentRepository.findDue(gymId, today.plusDays(safeWindow)).stream()
                .map(e -> {
                    long days = ChronoUnit.DAYS.between(today, e.nextMaintenanceDate());
                    return new AlertResponse(e.id(), e.code(), e.name(), e.location(), e.status(),
                            e.nextMaintenanceDate(), days, reason(days));
                }).toList();
    }

    /** Notifica una sola vez por maquina y fecha de vencimiento a los administradores activos de la sede. */
    @Transactional
    public int processDueAlertsForGym(long gymId, LocalDate today) {
        List<Long> admins = jdbc.queryForList("""
                SELECT u.id FROM users u JOIN roles r ON r.id = u.role_id
                 WHERE u.gym_id = ? AND u.active = TRUE AND r.code IN ('ADMIN', 'SUPER_ADMIN')
                """, Long.class, gymId);
        if (admins.isEmpty()) {
            return 0;
        }
        int emitted = 0;
        for (Equipment e : equipmentRepository.findDue(gymId, today)) {
            String date = e.nextMaintenanceDate().toString();
            String dedupKey = "MAINT_DUE:" + e.id() + ":" + date;
            String title = "Mantenimiento pendiente: " + e.name();
            String body = "La maquina " + e.code() + " (" + e.location() + ") requiere mantenimiento el " + date + ".";
            for (Long userId : admins) {
                if (notificationService.notify(gymId, userId, "MAINTENANCE_ALERT", "INVENTORY",
                        title, body, "/app/inventory", dedupKey).isPresent()) {
                    emitted++;
                }
            }
        }
        return emitted;
    }

    private static String reason(long days) {
        if (days < 0) return "Mantenimiento vencido hace " + Math.abs(days) + " dias";
        if (days == 0) return "Mantenimiento programado para hoy";
        if (days == 1) return "Mantenimiento programado para manana";
        return "Mantenimiento en " + days + " dias";
    }

    private Equipment requireEquipment(long gymId, long equipmentId) {
        return equipmentRepository.findById(gymId, equipmentId)
                .orElseThrow(() -> ApiException.notFound("EQUIPMENT_NOT_FOUND", "No se encontro la maquina."));
    }

    private static String normalizeCode(String code) {
        requireText(code, "CODE_REQUIRED", "El codigo de la maquina es obligatorio.");
        String value = code.trim().toUpperCase(Locale.ROOT);
        if (!value.matches("[A-Z0-9_-]{2,32}")) {
            throw ApiException.badRequest("EQUIPMENT_CODE_INVALID",
                    "El codigo solo admite letras, numeros, guion y guion bajo (2-32 caracteres).");
        }
        return value;
    }

    private static String normalize(String raw, String fallback, Set<String> allowed, String code, String message) {
        String value = raw == null || raw.isBlank() ? fallback : raw.trim().toUpperCase(Locale.ROOT);
        if (value == null || !allowed.contains(value)) {
            throw ApiException.badRequest(code, message);
        }
        return value;
    }

    private static void requireText(String value, String code, String message) {
        if (value == null || value.isBlank()) {
            throw ApiException.badRequest(code, message);
        }
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
