package app.powerzone.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.powerzone.access.dto.AttendanceResponse;
import app.powerzone.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");
    private static final long GYM = 1L;

    @Mock
    private AttendanceRepository attendanceRepository;

    private AttendanceService service;

    @BeforeEach
    void setUp() {
        service = new AttendanceService(
                attendanceRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("calcula el aforo con porcentaje y nivel")
    void calculaAforo() {
        when(attendanceRepository.countOpen(GYM)).thenReturn(50);
        when(attendanceRepository.maxCapacity(GYM)).thenReturn(100);

        Occupancy occupancy = service.occupancy(GYM);

        assertThat(occupancy.current()).isEqualTo(50);
        assertThat(occupancy.maxCapacity()).isEqualTo(100);
        assertThat(occupancy.percent()).isEqualTo(50);
        assertThat(occupancy.level()).isEqualTo("DISPONIBLE");
    }

    @Test
    @DisplayName("marca el aforo lleno y excedido")
    void marcaNivelesAltos() {
        assertThat(AttendanceService.build(GYM, 86, 100).level()).isEqualTo("ALTO");
        assertThat(AttendanceService.build(GYM, 100, 100).level()).isEqualTo("LLENO");
        assertThat(AttendanceService.build(GYM, 101, 100).level()).isEqualTo("EXCEDIDO");
        assertThat(AttendanceService.build(GYM, 3, 0).level()).isEqualTo("SIN_LIMITE");
    }

    @Test
    @DisplayName("un miembro solo ve su propio historial")
    void filtraHistorialDelMiembro() {
        List<AttendanceResponse> expected = List.of();
        when(attendanceRepository.search(eq(GYM), eq(7L), isNull(), isNull(), eq(100)))
                .thenReturn(expected);

        assertThat(service.history(GYM, 7L, false, 99L, null, null, 100))
                .isSameAs(expected);
        verify(attendanceRepository).search(GYM, 7L, null, null, 100);
    }

    @Test
    @DisplayName("el personal puede filtrar por cualquier usuario")
    void elPersonalFiltraPorUsuario() {
        when(attendanceRepository.search(eq(GYM), eq(99L), any(), any(), eq(100)))
                .thenReturn(List.of());

        service.history(GYM, 7L, true, 99L, null, null, 100);

        verify(attendanceRepository).search(GYM, 99L, null, null, 100);
    }

    @Test
    @DisplayName("el historico arranca con las sesiones abiertas al inicio")
    void calculaOcupacionAcumulada() {
        Instant start = Instant.parse("2026-12-03T08:00:00Z");
        Instant end = Instant.parse("2026-12-03T11:00:00Z");
        when(attendanceRepository.countOpenAt(GYM, start)).thenReturn(10);
        when(attendanceRepository.hourly(GYM, start, end)).thenReturn(List.of(
                new OccupancyPoint(Instant.parse("2026-12-03T09:00:00Z"), 5, 2, 0),
                new OccupancyPoint(Instant.parse("2026-12-03T10:00:00Z"), 1, 4, 0)));

        List<OccupancyPoint> points = service.occupancyHistory(GYM, start, end);

        assertThat(points).hasSize(2);
        assertThat(points.get(0).occupancy()).isEqualTo(13);
        assertThat(points.get(1).occupancy()).isEqualTo(10);
    }

    @Test
    @DisplayName("la ocupacion nunca baja de cero")
    void noBajaDeCero() {
        Instant start = Instant.parse("2026-12-03T08:00:00Z");
        Instant end = Instant.parse("2026-12-03T09:00:00Z");
        when(attendanceRepository.countOpenAt(GYM, start)).thenReturn(0);
        when(attendanceRepository.hourly(GYM, start, end)).thenReturn(List.of(
                new OccupancyPoint(Instant.parse("2026-12-03T08:00:00Z"), 0, 3, 0)));

        assertThat(service.occupancyHistory(GYM, start, end).get(0).occupancy()).isZero();
    }

    @Test
    @DisplayName("rechaza un rango invertido")
    void rechazaRangoInvertido() {
        assertThatThrownBy(() -> service.occupancyHistory(
                GYM, NOW, NOW.minusSeconds(60)))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).code())
                .isEqualTo("INVALID_DATE_RANGE");
    }
}
