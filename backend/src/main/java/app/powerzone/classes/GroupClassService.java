package app.powerzone.classes;

import app.powerzone.classes.dto.ClassSessionRequest;
import app.powerzone.classes.dto.ClassSessionResponse;
import app.powerzone.classes.dto.GroupClassRequest;
import app.powerzone.classes.dto.GroupClassResponse;
import app.powerzone.common.ApiException;
import app.powerzone.notifications.NotificationService;
import app.powerzone.users.UserAccount;
import app.powerzone.users.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GroupClassService {

    private static final Set<String> CLASS_STATUSES = Set.of("ACTIVE", "INACTIVE");
    private static final Set<String> SESSION_STATUSES = Set.of("SCHEDULED", "CANCELLED", "COMPLETED");
    private static final Set<String> TRAINER_ROLES = Set.of("ADMIN", "TRAINER", "SUPER_ADMIN");

    private final GroupClassRepository classRepository;
    private final ClassSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final ClassWaitlistService waitlistService;
    private final NotificationService notificationService;

    public GroupClassService(GroupClassRepository classRepository,
                             ClassSessionRepository sessionRepository,
                             UserRepository userRepository) {
        this(classRepository, sessionRepository, userRepository, null, null);
    }

    @Autowired
    public GroupClassService(GroupClassRepository classRepository,
                             ClassSessionRepository sessionRepository,
                             UserRepository userRepository,
                             ClassWaitlistService waitlistService,
                             NotificationService notificationService) {
        this.classRepository = classRepository;
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.waitlistService = waitlistService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<GroupClassResponse> listClasses(long gymId) {
        return classRepository.findAll(gymId).stream().map(GroupClassResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public GroupClassResponse getClass(long gymId, long classId) {
        return GroupClassResponse.from(requireClass(gymId, classId));
    }

    @Transactional
    public GroupClassResponse createClass(long gymId, GroupClassRequest request) {
        validateClassRequest(request);
        validateTrainer(gymId, request.trainerId());
        String status = normalizeStatus(request.status(), "ACTIVE", CLASS_STATUSES, "CLASS_STATUS_INVALID", "Estado de clase invalido.");
        return GroupClassResponse.from(classRepository.insert(gymId, request, status));
    }

    @Transactional
    public GroupClassResponse updateClass(long gymId, long classId, GroupClassRequest request) {
        requireClass(gymId, classId);
        validateClassRequest(request);
        validateTrainer(gymId, request.trainerId());
        String status = normalizeStatus(request.status(), "ACTIVE", CLASS_STATUSES, "CLASS_STATUS_INVALID", "Estado de clase invalido.");
        GroupClass updated = classRepository.update(gymId, classId, request, status)
                .orElseThrow(() -> ApiException.notFound("CLASS_NOT_FOUND", "No se encontro la clase."));
        return GroupClassResponse.from(updated);
    }

    @Transactional(readOnly = true)
    public List<ClassSessionResponse> listSessions(long gymId, Long classId, Instant from, Instant to, Long currentUserId) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ApiException.badRequest("INVALID_DATE_RANGE", "La fecha inicial no puede ser posterior a la final.");
        }
        if (classId != null) {
            requireClass(gymId, classId);
        }
        return sessionRepository.search(gymId, classId, from, to, currentUserId).stream().map(ClassSessionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ClassSessionResponse getSession(long gymId, long sessionId, Long currentUserId) {
        return ClassSessionResponse.from(requireSession(gymId, sessionId, null));
    }

    @Transactional
    public ClassSessionResponse createSession(long gymId, long classId, ClassSessionRequest request) {
        GroupClass groupClass = requireClass(gymId, classId);
        validateSessionRequest(request);
        Long trainerId = resolveTrainerId(request.trainerId(), groupClass.trainerId());
        validateTrainer(gymId, trainerId);
        String status = normalizeStatus(request.status(), "SCHEDULED", SESSION_STATUSES, "SESSION_STATUS_INVALID", "Estado de sesion invalido.");
        sessionRepository.lockGym(gymId);
        if ("SCHEDULED".equals(status) && sessionRepository.existsOverlap(gymId, trainerId, request.startsAt(), request.endsAt(), null)) {
            throw ApiException.conflict("SESSION_OVERLAP", "El entrenador ya tiene una sesion programada en ese horario.");
        }
        ClassSessionRequest normalized = withTrainer(request, trainerId);
        long id = sessionRepository.insert(gymId, classId, normalized, status);
        return ClassSessionResponse.from(sessionRepository.getInserted(gymId, id));
    }

    @Transactional
    public ClassSessionResponse updateSession(long gymId, long sessionId, ClassSessionRequest request) {
        ClassSession existing = requireSession(gymId, sessionId, null);
        long classId = request.classId() != null ? request.classId() : existing.classId();
        GroupClass groupClass = requireClass(gymId, classId);
        validateSessionRequest(request);
        Long trainerId = resolveTrainerId(request.trainerId(), groupClass.trainerId());
        validateTrainer(gymId, trainerId);
        String status = normalizeStatus(request.status(), existing.status(), SESSION_STATUSES, "SESSION_STATUS_INVALID", "Estado de sesion invalido.");
        sessionRepository.lockGym(gymId);
        if ("SCHEDULED".equals(status) && sessionRepository.existsOverlap(gymId, trainerId, request.startsAt(), request.endsAt(), sessionId)) {
            throw ApiException.conflict("SESSION_OVERLAP", "El entrenador ya tiene una sesion programada en ese horario.");
        }
        sessionRepository.update(gymId, sessionId, classId, withTrainer(request, trainerId), status);
        notifyAttendees(gymId, sessionId, status);
        closeWaitlistIfNeeded(gymId, sessionId, status);
        return ClassSessionResponse.from(requireSession(gymId, sessionId, null));
    }

    @Transactional
    public ClassSessionResponse updateSessionStatus(long gymId, long sessionId, String rawStatus) {
        ClassSession existing = requireSession(gymId, sessionId, null);
        String status = normalizeStatus(rawStatus, null, SESSION_STATUSES, "SESSION_STATUS_INVALID", "Estado de sesion invalido.");
        sessionRepository.lockGym(gymId);
        if ("SCHEDULED".equals(status)
                && sessionRepository.existsOverlap(gymId, existing.trainerId(), existing.startsAt(), existing.endsAt(), sessionId)) {
            throw ApiException.conflict("SESSION_OVERLAP", "El entrenador ya tiene una sesion programada en ese horario.");
        }
        sessionRepository.updateStatus(gymId, sessionId, status);
        notifyAttendees(gymId, sessionId, status);
        closeWaitlistIfNeeded(gymId, sessionId, status);
        return ClassSessionResponse.from(requireSession(gymId, sessionId, null));
    }

    private void closeWaitlistIfNeeded(long gymId, long sessionId, String status) {
        if (waitlistService != null && !"SCHEDULED".equals(status)) {
            waitlistService.expireForSession(gymId, sessionId,
                    "Sesion " + status.toLowerCase(Locale.ROOT) + " por el personal.");
        }
    }

    private void notifyAttendees(long gymId, long sessionId, String status) {
        if (notificationService == null) {
            return;
        }
        ClassSession updated = requireSession(gymId, sessionId, null);
        notificationService.notifySessionChange(gymId, updated, status);
    }

    private GroupClass requireClass(long gymId, long classId) {
        return classRepository.findById(gymId, classId)
                .orElseThrow(() -> ApiException.notFound("CLASS_NOT_FOUND", "No se encontro la clase."));
    }

    private ClassSession requireSession(long gymId, long sessionId, Long currentUserId) {
        return sessionRepository.findById(gymId, sessionId, currentUserId)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "No se encontro la sesion."));
    }

    private void validateClassRequest(GroupClassRequest request) {
        if (request.capacity() <= 0) {
            throw ApiException.badRequest("INVALID_CAPACITY", "La capacidad debe ser mayor a cero.");
        }
        if (request.name() == null || request.name().isBlank()) {
            throw ApiException.badRequest("NAME_REQUIRED", "El nombre es obligatorio.");
        }
    }

    private void validateSessionRequest(ClassSessionRequest request) {
        if (request.startsAt() == null || request.endsAt() == null) {
            throw ApiException.badRequest("INVALID_SCHEDULE", "La hora de inicio y fin son obligatorias.");
        }
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw ApiException.badRequest("INVALID_SCHEDULE", "La hora de fin debe ser posterior al inicio.");
        }
        if (request.capacity() <= 0) {
            throw ApiException.badRequest("INVALID_CAPACITY", "La capacidad debe ser mayor a cero.");
        }
    }

    private void validateTrainer(long gymId, Long trainerId) {
        if (trainerId == null) {
            return;
        }
        UserAccount user = userRepository.findByIdAndGym(trainerId, gymId)
                .orElseThrow(() -> ApiException.badRequest("TRAINER_NOT_FOUND", "El entrenador no pertenece a esta sede."));
        if (!user.active() || !TRAINER_ROLES.contains(user.role())) {
            throw ApiException.badRequest("TRAINER_INVALID", "El usuario seleccionado no puede dictar clases.");
        }
    }

    private static Long resolveTrainerId(Long requested, Long classTrainerId) {
        return requested != null ? requested : classTrainerId;
    }

    private static ClassSessionRequest withTrainer(ClassSessionRequest request, Long trainerId) {
        return new ClassSessionRequest(request.classId(), trainerId, request.startsAt(), request.endsAt(),
                request.capacity(), request.notes(), request.status());
    }

    private static String normalizeStatus(String value, String defaultValue, Set<String> allowed, String code, String message) {
        String raw = value == null || value.isBlank() ? defaultValue : value.trim().toUpperCase(Locale.ROOT);
        if (raw == null || !allowed.contains(raw)) {
            throw ApiException.badRequest(code, message);
        }
        return raw;
    }
}


