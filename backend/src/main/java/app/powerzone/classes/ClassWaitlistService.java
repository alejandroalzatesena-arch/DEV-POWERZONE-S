package app.powerzone.classes;

import app.powerzone.billing.MembershipRepository;
import app.powerzone.classes.dto.BookingResponse;
import app.powerzone.classes.dto.ClassNotificationResponse;
import app.powerzone.classes.dto.WaitlistResponse;
import app.powerzone.common.ApiException;
import app.powerzone.notifications.NotificationService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClassWaitlistService {

    private static final int MAX_ACTIVE_WAITLISTS = 10;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ClassWaitlistRepository waitlistRepository;
    private final ClassBookingRepository bookingRepository;
    private final ClassSessionRepository sessionRepository;
    private final ClassNotificationRepository notificationRepository;
    private final MembershipRepository membershipRepository;
    private final NotificationService notificationService;
    private final Clock clock;

    public ClassWaitlistService(ClassWaitlistRepository waitlistRepository,
                                ClassBookingRepository bookingRepository,
                                ClassSessionRepository sessionRepository,
                                ClassNotificationRepository notificationRepository,
                                MembershipRepository membershipRepository,
                                Clock clock) {
        this(waitlistRepository, bookingRepository, sessionRepository, notificationRepository,
                membershipRepository, null, clock);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ClassWaitlistService(ClassWaitlistRepository waitlistRepository,
                                ClassBookingRepository bookingRepository,
                                ClassSessionRepository sessionRepository,
                                ClassNotificationRepository notificationRepository,
                                MembershipRepository membershipRepository,
                                NotificationService notificationService,
                                Clock clock) {
        this.waitlistRepository = waitlistRepository;
        this.bookingRepository = bookingRepository;
        this.sessionRepository = sessionRepository;
        this.notificationRepository = notificationRepository;
        this.membershipRepository = membershipRepository;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    @Transactional
    public WaitlistResponse join(long gymId, long sessionId, long userId, boolean staff) {
        sessionRepository.lockGym(gymId);
        sessionRepository.lockSession(gymId, sessionId);
        ClassSession session = requireSession(gymId, sessionId);
        Instant now = clock.instant();
        if (!"SCHEDULED".equals(session.status()) || !session.startsAt().isAfter(now)) {
            throw ApiException.conflict("SESSION_NOT_WAITLISTABLE", "La sesion no admite lista de espera.");
        }
        ensureActiveMembership(gymId, userId, staff);
        bookingRepository.findActiveBySessionAndUser(gymId, sessionId, userId).ifPresent(existing -> {
            throw ApiException.conflict("BOOKING_ALREADY_EXISTS", "Ya tienes una reserva activa para esta sesion.");
        });
        waitlistRepository.findActive(gymId, sessionId, userId).ifPresent(existing -> {
            throw ApiException.conflict("ALREADY_IN_WAITLIST", "Ya estás en la lista de espera de esta sesion.");
        });
        int booked = sessionRepository.countActiveBookings(gymId, sessionId);
        if (booked < session.capacity()) {
            throw ApiException.conflict("SPOTS_AVAILABLE", "Aun hay cupos disponibles; reserva directamente.");
        }
        if (waitlistRepository.countActiveByUser(gymId, userId) >= MAX_ACTIVE_WAITLISTS) {
            throw ApiException.conflict("WAITLIST_LIMIT_REACHED", "Alcanzaste el maximo de listas de espera activas.");
        }
        return waitlistRepository.insert(gymId, sessionId, userId);
    }

    @Transactional
    public WaitlistResponse leave(long gymId, long sessionId, long userId) {
        sessionRepository.lockGym(gymId);
        sessionRepository.lockSession(gymId, sessionId);
        requireSession(gymId, sessionId);
        return waitlistRepository.leaveActive(gymId, sessionId, userId)
                .orElseThrow(() -> ApiException.notFound("WAITLIST_ENTRY_NOT_FOUND", "No estas en la lista de espera de esta sesion."));
    }

    @Transactional(readOnly = true)
    public List<WaitlistResponse> myEntries(long gymId, long userId) {
        return waitlistRepository.findByUser(gymId, userId);
    }

    @Transactional(readOnly = true)
    public List<WaitlistResponse> sessionEntries(long gymId, long sessionId, boolean staff) {
        requireSession(gymId, sessionId);
        if (!staff) {
            throw ApiException.forbidden("STAFF_ONLY", "Solo el personal puede consultar la lista completa.");
        }
        return waitlistRepository.findBySession(gymId, sessionId);
    }

    /**
     * Asigna cupos liberados al primer usuario valido de la lista de espera (FIFO).
     * Debe invocarse dentro de la transaccion que libero el cupo, con la fila de la
     * sesion bloqueada, para garantizar que no se exceda la capacidad ni se duplique
     * una asignacion ante cancelaciones concurrentes.
     */
    public List<BookingResponse> assignAvailableSpot(long gymId, ClassSession session, Instant now) {
        if (!"SCHEDULED".equals(session.status()) || !session.startsAt().isAfter(now)) {
            return List.of();
        }
        ClassSessionRepository.GymClassPolicy policy = sessionRepository.gymPolicy(gymId);
        List<BookingResponse> assigned = new java.util.ArrayList<>();
        while (sessionRepository.countActiveBookings(gymId, session.id()) < session.capacity()) {
            Optional<WaitlistResponse> next = waitlistRepository.findFirstWaitingForUpdate(gymId, session.id());
            if (next.isEmpty()) {
                break;
            }
            WaitlistResponse entry = next.get();
            String skipReason = validateCandidate(gymId, entry.userId(), session, policy, now);
            if (skipReason != null) {
                waitlistRepository.markSkipped(gymId, entry.id(), skipReason);
                continue;
            }
            BookingResponse booking = bookingRepository.insert(gymId, session.id(), entry.userId(), "WAITLIST");
            waitlistRepository.markAssigned(gymId, entry.id(), booking.id());
            String when = session.startsAt().atZone(ZoneId.of(policy.timezone())).format(DATE_TIME);
            notificationRepository.insertOnce(gymId, entry.userId(), session.id(), booking.id(),
                    "SPOT_ASSIGNED", "Cupo asignado en " + session.className(),
                    "Se libero un cupo y fuiste inscrito automaticamente para " + session.className()
                            + " el " + when + ". reserva #" + booking.id() + ".");
            if (notificationService != null) {
                notificationService.notify(gymId, entry.userId(), "SPOT_ASSIGNED", "CLASS",
                        "Cupo asignado en " + session.className(),
                        "Se libero un cupo y fuiste inscrito automaticamente para " + session.className()
                                + " el " + when + ". reserva #" + booking.id() + ".",
                        "/app/classes", "SPOT_ASSIGNED:" + booking.id());
                notificationService.scheduleBookingReminders(gymId, entry.userId(), session.id(), booking.id(),
                        session.startsAt());
            }
            assigned.add(booking);
        }
        return assigned;
    }

    /** Cierra la lista de espera cuando la sesion se cancela o finaliza. */
    @Transactional
    public List<ClassNotificationResponse> expireForSession(long gymId, long sessionId, String reason) {
        List<WaitlistResponse> expired = waitlistRepository.expireForSession(gymId, sessionId, reason);
        ClassSession session = requireSession(gymId, sessionId);
        ClassSessionRepository.GymClassPolicy policy = sessionRepository.gymPolicy(gymId);
        String when = session.startsAt().atZone(ZoneId.of(policy.timezone())).format(DATE_TIME);
        List<ClassNotificationResponse> legacy = expired.stream()
                .map(e -> notificationRepository.insertOnce(gymId, e.userId(), sessionId, null,
                        "WAITLIST_EXPIRED", "Lista de espera cerrada: " + session.className(),
                        "Tu lugar en espera para " + session.className() + " (" + when + ") se cerro: " + reason + "."))
                .flatMap(Optional::stream)
                .toList();
        if (notificationService != null) {
            for (WaitlistResponse e : expired) {
                notificationService.notify(gymId, e.userId(), "WAITLIST_EXPIRED", "CLASS",
                        "Lista de espera cerrada: " + session.className(),
                        "Tu lugar en espera para " + session.className() + " (" + when + ") se cerro: " + reason + ".",
                        "/app/classes", "WAITLIST_EXPIRED:" + sessionId + ":" + e.userId());
            }
        }
        return legacy;
    }

    private String validateCandidate(long gymId, long userId, ClassSession session,
                                     ClassSessionRepository.GymClassPolicy policy, Instant now) {
        LocalDate today = LocalDate.now(clock);
        boolean active = membershipRepository.findByUser(gymId, userId)
                .filter(m -> !m.startsAt().isAfter(today) && m.endsAt().isAfter(today))
                .isPresent();
        if (!active) {
            return "Membresia no vigente al asignar el cupo";
        }
        if (bookingRepository.findActiveBySessionAndUser(gymId, session.id(), userId).isPresent()) {
            return "Ya tenia una reserva activa";
        }
        if (bookingRepository.hasOverlappingBooking(gymId, userId, session.startsAt(), session.endsAt())) {
            return "Tenía otra reserva en horario coincidente";
        }
        if (bookingRepository.countActiveFutureByUser(gymId, userId, now) >= 10) {
            return "Supero el limite de reservas futuras";
        }
        return null;
    }

    private void ensureActiveMembership(long gymId, long userId, boolean staff) {
        if (staff) {
            return;
        }
        LocalDate today = LocalDate.now(clock);
        boolean active = membershipRepository.findByUser(gymId, userId)
                .filter(m -> !m.startsAt().isAfter(today) && m.endsAt().isAfter(today))
                .isPresent();
        if (!active) {
            throw ApiException.conflict("MEMBERSHIP_INACTIVE", "Necesitas una membresia activa para reservar clases.");
        }
    }

    private ClassSession requireSession(long gymId, long sessionId) {
        return sessionRepository.findById(gymId, sessionId, null)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "No se encontro la sesion."));
    }
}
