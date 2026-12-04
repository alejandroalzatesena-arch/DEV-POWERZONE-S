package app.powerzone.access;

import app.powerzone.access.dto.AccessDecision;
import app.powerzone.access.dto.AttemptResponse;
import app.powerzone.access.dto.CreateDeviceRequest;
import app.powerzone.access.dto.DeviceResponse;
import app.powerzone.access.dto.QrResponse;
import app.powerzone.access.dto.ValidateAccessRequest;
import app.powerzone.billing.MembershipRepository;
import app.powerzone.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Control de acceso por QR dinamico.
 *
 * <p>El primer escaneo abre la sesion de asistencia (entrada) y el segundo la
 * cierra (salida). Cada token lleva un {@code jti} de un solo uso, asi que el
 * mismo QR no sirve dos veces: la app debe mostrar uno nuevo.</p>
 */
@Service
public class AccessService {

    private static final String ALLOW = "ALLOW";
    private static final String DENY = "DENY";
    private static final String SOURCE_QR = "QR";

    private final QrTokenService qrTokenService;
    private final AccessCredentialRepository credentialRepository;
    private final AccessDeviceRepository deviceRepository;
    private final AccessAttemptRepository attemptRepository;
    private final AttendanceRepository attendanceRepository;
    private final MembershipRepository membershipRepository;
    private final MemberProfileRepository memberRepository;
    private final AttendanceService attendanceService;
    private final Clock clock;

    public AccessService(QrTokenService qrTokenService,
                         AccessCredentialRepository credentialRepository,
                         AccessDeviceRepository deviceRepository,
                         AccessAttemptRepository attemptRepository,
                         AttendanceRepository attendanceRepository,
                         MembershipRepository membershipRepository,
                         MemberProfileRepository memberRepository,
                         AttendanceService attendanceService,
                         Clock clock) {
        this.qrTokenService = qrTokenService;
        this.credentialRepository = credentialRepository;
        this.deviceRepository = deviceRepository;
        this.attemptRepository = attemptRepository;
        this.attendanceRepository = attendanceRepository;
        this.membershipRepository = membershipRepository;
        this.memberRepository = memberRepository;
        this.attendanceService = attendanceService;
        this.clock = clock;
    }

    /** Emite el QR vigente del miembro autenticado, creando su credencial. */
    @Transactional
    public QrResponse issueQr(long userId, long gymId) {
        AccessCredential credential = credentialRepository.ensure(gymId, userId);
        if (!credential.usable()) {
            throw ApiException.conflict(
                    "CREDENTIAL_REVOKED",
                    "La credencial de acceso esta revocada. Contacta a recepcion.");
        }
        Instant expiresAt = clock.instant().plusSeconds(qrTokenService.ttlSeconds());
        String token = qrTokenService.generate(userId, gymId, credential.id());
        return new QrResponse(token, expiresAt, credential.id());
    }

    /**
     * Valida un escaneo. Los rechazos de negocio se devuelven como decision
     * (`allowed = false`) y quedan auditados; solo los fallos de formato del
     * token o de sede lanzan excepcion.
     */
    @Transactional
    public AccessDecision validate(long gymId, ValidateAccessRequest request) {
        QrPayload payload = qrTokenService.verify(request.token());
        if (payload.gymId() != gymId) {
            throw ApiException.forbidden(
                    "QR_WRONG_GYM",
                    "El codigo pertenece a otro gimnasio.");
        }

        AccessCredential credential = credentialRepository
                .findById(gymId, payload.credentialId())
                .filter(found -> found.userId() == payload.userId())
                .orElseThrow(() -> ApiException.notFound(
                        "CREDENTIAL_NOT_FOUND",
                        "La credencial del codigo no existe."));

        MemberProfile member = memberRepository.find(gymId, payload.userId())
                .orElseThrow(() -> ApiException.notFound(
                        "MEMBER_NOT_FOUND",
                        "El miembro del codigo no existe en la sede."));

        AccessDevice device = resolveDevice(gymId, request.deviceCode());

        // Serializa entradas y salidas de la sede para que el aforo no se
        // desborde por dos tablets validando al mismo tiempo.
        attendanceRepository.lockGym(gymId);

        if (attemptRepository.existsAllowed(gymId, payload.jti())) {
            return deny(gymId, member, device, credential, payload,
                    "QR_ALREADY_USED",
                    "Este codigo ya se uso. Actualiza el QR en la app.");
        }

        if (!credential.usable()) {
            return deny(gymId, member, device, credential, payload,
                    "CREDENTIAL_REVOKED",
                    "Credencial revocada. Pasa a recepcion.");
        }

        String membershipState = membershipState(gymId, member);
        if ("INACTIVE".equals(membershipState)) {
            return deny(gymId, member, device, credential, payload,
                    "MEMBERSHIP_INACTIVE",
                    "Membresia vencida o inexistente. Pasa a recepcion.");
        }

        Optional<AttendanceSession> open = attendanceRepository.findOpen(gymId, member.id());
        if (open.isPresent()) {
            AttendanceSession session = open.get();
            attendanceRepository.close(session.id(), deviceId(device));
            touch(device);
            record(gymId, member, device, credential, payload, ALLOW, "CHECK_OUT");
            return allow(gymId, member, membershipState, "CHECK_OUT", session.checkInAt(),
                    "Salida registrada. Hasta pronto.");
        }

        Occupancy before = attendanceService.occupancy(gymId);
        if (before.maxCapacity() > 0 && before.current() >= before.maxCapacity()) {
            return deny(gymId, member, device, credential, payload,
                    "OCCUPANCY_FULL",
                    "Aforo completo. Espera a que alguien salga.");
        }

        AttendanceSession session = attendanceRepository.open(
                gymId, member.id(), deviceId(device));
        touch(device);
        record(gymId, member, device, credential, payload, ALLOW, "CHECK_IN");
        return allow(gymId, member, membershipState, "CHECK_IN", session.checkInAt(),
                "Acceso autorizado. Entrada registrada.");
    }

    @Transactional(readOnly = true)
    public List<DeviceResponse> devices(long gymId) {
        return deviceRepository.findAll(gymId).stream()
                .map(DeviceResponse::from)
                .toList();
    }

    @Transactional
    public DeviceResponse createDevice(long gymId, CreateDeviceRequest request) {
        AccessDevice created = deviceRepository.create(
                gymId, request.name().trim(), request.code().trim());
        return DeviceResponse.from(created);
    }

    @Transactional
    public DeviceResponse setDeviceActive(long gymId, long deviceId, boolean active) {
        deviceRepository.findById(gymId, deviceId)
                .orElseThrow(() -> ApiException.notFound(
                        "DEVICE_NOT_FOUND", "No se encontro el dispositivo."));
        deviceRepository.setActive(gymId, deviceId, active);
        return deviceRepository.findById(gymId, deviceId)
                .map(DeviceResponse::from)
                .orElseThrow(() -> new IllegalStateException(
                        "No se pudo recuperar el dispositivo actualizado"));
    }

    @Transactional(readOnly = true)
    public List<AttemptResponse> attempts(long gymId,
                                          Long userId,
                                          String result,
                                          Instant from,
                                          Instant to,
                                          int limit) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ApiException.badRequest(
                    "INVALID_DATE_RANGE",
                    "La fecha inicial no puede ser posterior a la final.");
        }
        return attemptRepository.search(gymId, userId, result, from, to, limit);
    }

    private AccessDecision allow(long gymId,
                                 MemberProfile member,
                                 String membershipState,
                                 String state,
                                 Instant since,
                                 String message) {
        Occupancy occupancy = attendanceService.occupancy(gymId);
        return new AccessDecision(
                true, ALLOW, state, message,
                member.id(), member.fullName(), membershipState,
                state, since, occupancy);
    }

    private AccessDecision deny(long gymId,
                                MemberProfile member,
                                AccessDevice device,
                                AccessCredential credential,
                                QrPayload payload,
                                String reason,
                                String message) {
        record(gymId, member, device, credential, payload, DENY, reason);
        touch(device);
        Occupancy occupancy = attendanceService.occupancy(gymId);
        return new AccessDecision(
                false, DENY, reason, message,
                member.id(), member.fullName(), membershipState(gymId, member),
                null, null, occupancy);
    }

    private String membershipState(long gymId, MemberProfile member) {
        if (member.staff()) {
            return "STAFF";
        }
        LocalDate today = LocalDate.now(clock);
        return membershipRepository.findByUser(gymId, member.id())
                .filter(membership -> !membership.startsAt().isAfter(today)
                        && membership.endsAt().isAfter(today))
                .map(membership -> "ACTIVE")
                .orElse("INACTIVE");
    }

    private AccessDevice resolveDevice(long gymId, String code) {
        String normalized = code == null ? null : code.trim();
        if (normalized == null || normalized.isEmpty()) {
            return null;
        }
        return deviceRepository.findByCode(gymId, normalized)
                .orElseThrow(() -> ApiException.forbidden(
                        "DEVICE_NOT_REGISTERED",
                        "El dispositivo no esta registrado en esta sede."));
    }

    private void record(long gymId,
                        MemberProfile member,
                        AccessDevice device,
                        AccessCredential credential,
                        QrPayload payload,
                        String result,
                        String reason) {
        attemptRepository.insert(
                gymId,
                member.id(),
                deviceId(device),
                credential.id(),
                payload.jti(),
                SOURCE_QR,
                result,
                reason);
    }

    private void touch(AccessDevice device) {
        if (device != null) {
            deviceRepository.touch(device.id());
        }
    }

    private static Long deviceId(AccessDevice device) {
        return device == null ? null : device.id();
    }
}
