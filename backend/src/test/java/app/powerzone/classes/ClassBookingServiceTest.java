package app.powerzone.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.powerzone.billing.Membership;
import app.powerzone.billing.MembershipRepository;
import app.powerzone.classes.dto.BookingResponse;
import app.powerzone.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ClassBookingServiceTest {

    private static final long GYM = 1L;
    private static final long USER = 50L;
    private static final Instant NOW = Instant.parse("2026-12-20T08:00:00Z");

    @Mock private ClassBookingRepository bookingRepository;
    @Mock private ClassSessionRepository sessionRepository;
    @Mock private MembershipRepository membershipRepository;

    private ClassBookingService service;

    @BeforeEach
    void setUp() {
        service = new ClassBookingService(bookingRepository, sessionRepository, membershipRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("reserva cuando hay cupo y membresia activa")
    void reservaOk() {
        when(sessionRepository.findById(GYM, 10L, USER)).thenReturn(Optional.of(session(10L, 2, 0)));
        when(membershipRepository.findByUser(GYM, USER)).thenReturn(Optional.of(activeMembership()));
        when(bookingRepository.findActiveBySessionAndUser(GYM, 10L, USER)).thenReturn(Optional.empty());
        when(bookingRepository.countActiveFutureByUser(eq(GYM), eq(USER), any())).thenReturn(0);
        when(sessionRepository.countActiveBookings(GYM, 10L)).thenReturn(0);
        when(bookingRepository.insert(GYM, 10L, USER)).thenReturn(booking(99L, 10L, USER));

        BookingResponse res = service.book(GYM, 10L, USER, false);
        assertThat(res.id()).isEqualTo(99L);
        verify(sessionRepository).lockGym(GYM);
        verify(sessionRepository).lockSession(GYM, 10L);
    }

    @Test
    @DisplayName("rechaza cuando la sesion esta llena")
    void rechazaLlena() {
        when(sessionRepository.findById(GYM, 10L, USER)).thenReturn(Optional.of(session(10L, 1, 1)));
        when(membershipRepository.findByUser(GYM, USER)).thenReturn(Optional.of(activeMembership()));
        when(bookingRepository.findActiveBySessionAndUser(GYM, 10L, USER)).thenReturn(Optional.empty());
        when(bookingRepository.countActiveFutureByUser(eq(GYM), eq(USER), any())).thenReturn(0);
        when(sessionRepository.countActiveBookings(GYM, 10L)).thenReturn(1);

        assertThatThrownBy(() -> service.book(GYM, 10L, USER, false))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("SESSION_FULL"));
        verify(bookingRepository, never()).insert(anyLong(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("rechaza reserva duplicada")
    void rechazaDuplicada() {
        when(sessionRepository.findById(GYM, 10L, USER)).thenReturn(Optional.of(session(10L, 5, 1)));
        when(membershipRepository.findByUser(GYM, USER)).thenReturn(Optional.of(activeMembership()));
        when(bookingRepository.findActiveBySessionAndUser(GYM, 10L, USER)).thenReturn(Optional.of(booking(1L, 10L, USER)));

        assertThatThrownBy(() -> service.book(GYM, 10L, USER, false))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("BOOKING_ALREADY_EXISTS"));
    }

    @Test
    @DisplayName("rechaza cuando no hay membresia activa")
    void rechazaMembresiaInactiva() {
        when(sessionRepository.findById(GYM, 10L, USER)).thenReturn(Optional.of(session(10L, 5, 0)));
        when(membershipRepository.findByUser(GYM, USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.book(GYM, 10L, USER, false))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("MEMBERSHIP_INACTIVE"));
    }

    @Test
    @DisplayName("cancela reserva activa cumpliendo la politica de 2 horas")
    void cancela() {
        when(sessionRepository.findById(GYM, 10L, USER)).thenReturn(Optional.of(session(10L, 5, 1, NOW.plusSeconds(3600 * 3))));
        when(sessionRepository.gymPolicy(GYM)).thenReturn(new ClassSessionRepository.GymClassPolicy("America/Bogota", 2));
        when(bookingRepository.cancelActive(GYM, 10L, USER, USER, "Cancelacion por usuario"))
                .thenReturn(Optional.of(booking(1L, 10L, USER)));

        BookingResponse res = service.cancel(GYM, 10L, USER, false);
        assertThat(res.id()).isEqualTo(1L);
    }

    @Test
    @DisplayName("rechaza cancelacion fuera de la politica de tiempo minimo")
    void rechazaCancelacionTardia() {
        when(sessionRepository.findById(GYM, 10L, USER)).thenReturn(Optional.of(session(10L, 5, 1)));
        when(sessionRepository.gymPolicy(GYM)).thenReturn(new ClassSessionRepository.GymClassPolicy("America/Bogota", 2));

        assertThatThrownBy(() -> service.cancel(GYM, 10L, USER, false))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("CANCELLATION_TOO_LATE"));
        verify(bookingRepository, never()).cancelActive(anyLong(), anyLong(), anyLong(), any(), any());
    }

    @Test
    @DisplayName("staff puede cancelar fuera de la politica de tiempo minimo")
    void staffCancelaFueraDePolitica() {
        when(sessionRepository.findById(GYM, 10L, USER)).thenReturn(Optional.of(session(10L, 5, 1, NOW.plusSeconds(3600))));
        when(bookingRepository.cancelActive(GYM, 10L, USER, USER, "Cancelacion por usuario"))
                .thenReturn(Optional.of(booking(1L, 10L, USER)));

        BookingResponse res = service.cancel(GYM, 10L, USER, true);
        assertThat(res.id()).isEqualTo(1L);
    }

    private static ClassSession session(long id, int capacity, int booked) {
        return session(id, capacity, booked, NOW.plusSeconds(3600));
    }

    private static ClassSession session(long id, int capacity, int booked, Instant startsAt) {
        return new ClassSession(id, GYM, 7L, 10L, startsAt, startsAt.plusSeconds(3600), capacity,
                "SCHEDULED", null, "HIIT", "Sala 1", "Coach", booked, null);
    }

    private static Membership activeMembership() {
        return new Membership(1L, GYM, USER, 2L, "Mensual", LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"), NOW);
    }

    private static BookingResponse booking(long id, long sessionId, long userId) {
        return new BookingResponse(id, sessionId, userId, "BOOKED", "DIRECT", NOW, null, "HIIT", "Sala 1", NOW.plusSeconds(3600), NOW.plusSeconds(7200));
    }
}

