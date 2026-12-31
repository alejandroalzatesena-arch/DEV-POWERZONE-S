package app.powerzone.classes;

import app.powerzone.billing.MembershipRepository;
import app.powerzone.classes.dto.BookingResponse;
import app.powerzone.common.ApiException;
import app.powerzone.notifications.NotificationService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClassBookingService {

    private static final int MAX_ACTIVE_FUTURE_BOOKINGS = 10;

    private final ClassBookingRepository bookingRepository;
    private final ClassSessionRepository sessionRepository;
    private final MembershipRepository membershipRepository;
    private final ClassWaitlistService waitlistService;
    private final NotificationService notificationService;
    private final Clock clock;

    public ClassBookingService(ClassBookingRepository bookingRepository,
                               ClassSessionRepository sessionRepository,
                               MembershipRepository membershipRepository,
                               Clock clock) {
        this(bookingRepository, sessionRepository, membershipRepository, null, null, clock);
    }

    @Autowired
    public ClassBookingService(ClassBookingRepository bookingRepository,
                               ClassSessionRepository sessionRepository,
                               MembershipRepository membershipRepository,
                               ClassWaitlistService waitlistService,
                               NotificationService notificationService,
                               Clock clock) {
        this.bookingRepository = bookingRepository;
        this.sessionRepository = sessionRepository;
        this.membershipRepository = membershipRepository;
        this.waitlistService = waitlistService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    @Transactional
    public BookingResponse book(long gymId, long sessionId, long userId, boolean staff) {
        sessionRepository.lockGym(gymId);
        sessionRepository.lockSession(gymId, sessionId);
        ClassSession session = sessionRepository.findById(gymId, sessionId, userId)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "No se encontro la sesion."));
        if (!"SCHEDULED".equals(session.status())) {
            throw ApiException.conflict("SESSION_NOT_BOOKABLE", "La sesion no esta disponible para reservas.");
        }
        Instant now = clock.instant();
        if (!session.startsAt().isAfter(now)) {
            throw ApiException.conflict("SESSION_ALREADY_STARTED", "La sesion ya inicio o ya finalizo.");
        }
        ensureActiveMembership(gymId, userId, staff);
        bookingRepository.findActiveBySessionAndUser(gymId, sessionId, userId).ifPresent(existing -> {
            throw ApiException.conflict("BOOKING_ALREADY_EXISTS", "Ya tienes una reserva activa para esta sesion.");
        });
        int active = bookingRepository.countActiveFutureByUser(gymId, userId, now);
        if (active >= MAX_ACTIVE_FUTURE_BOOKINGS) {
            throw ApiException.conflict("BOOKING_LIMIT_REACHED", "Alcanzaste el maximo de reservas futuras activas.");
        }
        int booked = sessionRepository.countActiveBookings(gymId, sessionId);
        if (booked >= session.capacity()) {
            throw ApiException.conflict("SESSION_FULL", "No hay cupos disponibles para esta sesion.");
        }
        BookingResponse booking = bookingRepository.insert(gymId, sessionId, userId);
        if (notificationService != null) {
            notificationService.notify(gymId, userId, "BOOKING_CONFIRMED", "CLASS",
                    "Reserva confirmada: " + session.className(),
                    "Tu reserva para " + session.className() + " fue confirmada (reserva #" + booking.id() + ").",
                    "/app/classes", "BOOKING_CONFIRMED:" + booking.id());
            notificationService.scheduleBookingReminders(gymId, userId, sessionId, booking.id(), session.startsAt());
        }
        return booking;
    }

    @Transactional
    public BookingResponse cancel(long gymId, long sessionId, long userId, boolean staff) {
        sessionRepository.lockGym(gymId);
        sessionRepository.lockSession(gymId, sessionId);
        ClassSession session = sessionRepository.findById(gymId, sessionId, userId)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "No se encontro la sesion."));
        Instant now = clock.instant();
        if (!staff && !session.startsAt().isAfter(now)) {
            throw ApiException.conflict("SESSION_ALREADY_STARTED", "No puedes cancelar una sesion que ya inicio.");
        }
        if (!staff) {
            int hours = sessionRepository.gymPolicy(gymId).cancellationHours();
            if (hours > 0 && session.startsAt().isBefore(now.plus(hours, ChronoUnit.HOURS))) {
                throw ApiException.conflict("CANCELLATION_TOO_LATE",
                        "Las cancelaciones deben realizarse al menos " + hours + " horas antes del inicio.");
            }
        }
        BookingResponse cancelled = bookingRepository.cancelActive(gymId, sessionId, userId, userId, "Cancelacion por usuario")
                .orElseThrow(() -> ApiException.notFound("BOOKING_NOT_FOUND", "No tienes una reserva activa para esta sesion."));
        // Dentro de la misma transaccion y con la sesion bloqueada, se promueve al primero en espera.
        if (notificationService != null) {
            notificationService.cancelRemindersForBooking(gymId, cancelled.id());
        }
        if (waitlistService != null) {
            waitlistService.assignAvailableSpot(gymId, session, now);
        }
        return cancelled;
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> myBookings(long gymId, long userId, Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ApiException.badRequest("INVALID_DATE_RANGE", "La fecha inicial no puede ser posterior a la final.");
        }
        return bookingRepository.findByUser(gymId, userId, from, to);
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
}