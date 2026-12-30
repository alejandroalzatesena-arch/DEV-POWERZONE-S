package app.powerzone.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.powerzone.billing.Membership;
import app.powerzone.billing.MembershipRepository;
import app.powerzone.classes.dto.BookingResponse;
import app.powerzone.classes.dto.WaitlistResponse;
import app.powerzone.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ClassWaitlistServiceTest {

    private static final long GYM = 1L;
    private static final long SESSION = 10L;
    private static final long USER_A = 50L;
    private static final long USER_B = 51L;
    private static final Instant NOW = Instant.parse("2026-12-20T08:00:00Z");

    @Mock private ClassWaitlistRepository waitlistRepository;
    @Mock private ClassBookingRepository bookingRepository;
    @Mock private ClassSessionRepository sessionRepository;
    @Mock private ClassNotificationRepository notificationRepository;
    @Mock private MembershipRepository membershipRepository;

    private ClassWaitlistService service;

    @BeforeEach
    void setUp() {
        service = new ClassWaitlistService(waitlistRepository, bookingRepository, sessionRepository,
                notificationRepository, membershipRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("rechaza entrada en espera si aun hay cupos")
    void rechazaConCupos() {
        when(sessionRepository.findById(GYM, SESSION, null)).thenReturn(Optional.of(session(1)));
        when(membershipRepository.findByUser(GYM, USER_A)).thenReturn(Optional.of(activeMembership(USER_A)));
        when(bookingRepository.findActiveBySessionAndUser(GYM, SESSION, USER_A)).thenReturn(Optional.empty());
        when(waitlistRepository.findActive(GYM, SESSION, USER_A)).thenReturn(Optional.empty());
        when(sessionRepository.countActiveBookings(GYM, SESSION)).thenReturn(0);

        assertThatThrownBy(() -> service.join(GYM, SESSION, USER_A, false))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("SPOTS_AVAILABLE"));
        verify(waitlistRepository, never()).insert(anyLong(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("permite unirse a espera cuando la sesion esta llena")
    void uneCuandoLlena() {
        when(sessionRepository.findById(GYM, SESSION, null)).thenReturn(Optional.of(session(1)));
        when(membershipRepository.findByUser(GYM, USER_A)).thenReturn(Optional.of(activeMembership(USER_A)));
        when(bookingRepository.findActiveBySessionAndUser(GYM, SESSION, USER_A)).thenReturn(Optional.empty());
        when(waitlistRepository.findActive(GYM, SESSION, USER_A)).thenReturn(Optional.empty());
        when(sessionRepository.countActiveBookings(GYM, SESSION)).thenReturn(1);
        when(waitlistRepository.countActiveByUser(GYM, USER_A)).thenReturn(0);
        when(waitlistRepository.insert(GYM, SESSION, USER_A)).thenReturn(entry(7L, USER_A, 1, 1));

        var res = service.join(GYM, SESSION, USER_A, false);
        assertThat(res.id()).isEqualTo(7L);
        verify(sessionRepository).lockGym(GYM);
        verify(sessionRepository).lockSession(GYM, SESSION);
    }

    @Test
    @DisplayName("asigna cupo al primer candidato valido y notifica; omite a candidato sin membresia")
    void asignaFifoConValidacion() {
        ClassSession fullSession = session(1);
        when(sessionRepository.gymPolicy(GYM)).thenReturn(new ClassSessionRepository.GymClassPolicy("America/Bogota", 2));
        when(sessionRepository.countActiveBookings(GYM, SESSION)).thenReturn(0, 0, 1);
        when(waitlistRepository.findFirstWaitingForUpdate(GYM, SESSION))
                .thenReturn(Optional.of(entry(1L, USER_A, 1, 2)))
                .thenReturn(Optional.of(entry(2L, USER_B, 2, 2)));
        when(membershipRepository.findByUser(GYM, USER_A)).thenReturn(Optional.empty());
        when(membershipRepository.findByUser(GYM, USER_B)).thenReturn(Optional.of(activeMembership(USER_B)));
        when(bookingRepository.findActiveBySessionAndUser(GYM, SESSION, USER_B)).thenReturn(Optional.empty());
        when(bookingRepository.hasOverlappingBooking(eq(GYM), eq(USER_B), any(), any())).thenReturn(false);
        when(bookingRepository.countActiveFutureByUser(eq(GYM), eq(USER_B), any())).thenReturn(0);
        when(bookingRepository.insert(GYM, SESSION, USER_B, "WAITLIST")).thenReturn(booking(99L, USER_B));

        List<BookingResponse> assigned = service.assignAvailableSpot(GYM, fullSession, NOW);

        assertThat(assigned).hasSize(1);
        assertThat(assigned.get(0).origin()).isEqualTo("WAITLIST");
        verify(waitlistRepository).markSkipped(eq(GYM), eq(1L), any());
        verify(waitlistRepository).markAssigned(GYM, 2L, 99L);
        verify(notificationRepository).insertOnce(eq(GYM), eq(USER_B), eq(SESSION), eq(99L),
                eq("SPOT_ASSIGNED"), any(), any());
    }

    @Test
    @DisplayName("permite salir voluntariamente de la lista de espera")
    void saleDeEspera() {
        when(sessionRepository.findById(GYM, SESSION, null)).thenReturn(Optional.of(session(1)));
        when(waitlistRepository.leaveActive(GYM, SESSION, USER_A)).thenReturn(Optional.of(entry(7L, USER_A, 1, 1)));

        var res = service.leave(GYM, SESSION, USER_A);
        assertThat(res.id()).isEqualTo(7L);
        verify(waitlistRepository).leaveActive(GYM, SESSION, USER_A);
    }

    @Test
    @DisplayName("rechaza consulta completa de espera a usuarios no staff")
    void esperaSoloStaff() {
        when(sessionRepository.findById(GYM, SESSION, null)).thenReturn(Optional.of(session(1)));
        assertThatThrownBy(() -> service.sessionEntries(GYM, SESSION, false))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("STAFF_ONLY"));
    }

    private static ClassSession session(int booked) {
        return new ClassSession(SESSION, GYM, 7L, 10L, NOW.plusSeconds(3600 * 5), NOW.plusSeconds(3600 * 6),
                1, "SCHEDULED", null, "HIIT", "Sala 1", "Coach", booked, null);
    }

    private static Membership activeMembership(long userId) {
        return new Membership(1L, GYM, userId, 2L, "Mensual", LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"), NOW);
    }

    private static WaitlistResponse entry(long id, long userId, int position, int total) {
        return new WaitlistResponse(id, SESSION, userId, "WAITING", position, total, NOW, null, null,
                "HIIT", "Sala 1", NOW.plusSeconds(3600 * 5), NOW.plusSeconds(3600 * 6));
    }

    private static BookingResponse booking(long id, long userId) {
        return new BookingResponse(id, SESSION, userId, "BOOKED", "WAITLIST", NOW, null,
                "HIIT", "Sala 1", NOW.plusSeconds(3600 * 5), NOW.plusSeconds(3600 * 6));
    }
}
