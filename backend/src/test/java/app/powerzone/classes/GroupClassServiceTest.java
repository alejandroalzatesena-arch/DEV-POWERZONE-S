package app.powerzone.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.powerzone.classes.dto.ClassSessionRequest;
import app.powerzone.classes.dto.GroupClassRequest;
import app.powerzone.common.ApiException;
import app.powerzone.users.UserAccount;
import app.powerzone.users.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GroupClassServiceTest {

    private static final long GYM = 1L;

    @Mock
    private GroupClassRepository classRepository;
    @Mock
    private ClassSessionRepository sessionRepository;
    @Mock
    private UserRepository userRepository;

    private GroupClassService service;

    @BeforeEach
    void setUp() {
        service = new GroupClassService(classRepository, sessionRepository, userRepository);
    }

    @Test
    @DisplayName("crea una clase cuando el entrenador pertenece al gym y es staff")
    void creaClase() {
        when(userRepository.findByIdAndGym(10L, GYM)).thenReturn(Optional.of(trainer(10L)));
        when(classRepository.insert(eq(GYM), any(GroupClassRequest.class), eq("ACTIVE")))
                .thenReturn(new GroupClass(5L, GYM, "HIIT", "Alta intensidad", 10L, "Sala 1", 20, "ACTIVE", Instant.now()));

        var response = service.createClass(GYM, new GroupClassRequest("HIIT", "Alta intensidad", 10L, "Sala 1", 20, "ACTIVE"));

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.name()).isEqualTo("HIIT");
    }

    @Test
    @DisplayName("rechaza entrenador de otro gym")
    void rechazaEntrenadorDeOtroGym() {
        when(userRepository.findByIdAndGym(99L, GYM)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createClass(GYM, new GroupClassRequest("Yoga", null, 99L, "Sala", 10, "ACTIVE")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("TRAINER_NOT_FOUND"));
        verify(classRepository, never()).insert(anyLong(), any(), any());
    }

    @Test
    @DisplayName("rechaza usuario sin rol de staff como entrenador")
    void rechazaEntrenadorNoStaff() {
        when(userRepository.findByIdAndGym(20L, GYM)).thenReturn(Optional.of(member(20L)));

        assertThatThrownBy(() -> service.createClass(GYM, new GroupClassRequest("Yoga", null, 20L, "Sala", 10, "ACTIVE")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("TRAINER_INVALID"));
    }

    @Test
    @DisplayName("rechaza sesion con horario invalido")
    void rechazaHorarioInvalido() {
        when(classRepository.findById(GYM, 5L)).thenReturn(Optional.of(groupClass(5L, 10L)));
        Instant start = Instant.parse("2026-12-20T10:00:00Z");

        assertThatThrownBy(() -> service.createSession(GYM, 5L,
                new ClassSessionRequest(null, null, start, start, 15, null, "SCHEDULED")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("INVALID_SCHEDULE"));
    }

    @Test
    @DisplayName("rechaza solapamiento del entrenador")
    void rechazaSolapamiento() {
        when(classRepository.findById(GYM, 5L)).thenReturn(Optional.of(groupClass(5L, 10L)));
        when(userRepository.findByIdAndGym(10L, GYM)).thenReturn(Optional.of(trainer(10L)));
        when(sessionRepository.existsOverlap(eq(GYM), eq(10L), any(), any(), isNull())).thenReturn(true);
        Instant start = Instant.parse("2026-12-20T10:00:00Z");
        Instant end = Instant.parse("2026-12-20T11:00:00Z");

        assertThatThrownBy(() -> service.createSession(GYM, 5L,
                new ClassSessionRequest(null, null, start, end, 15, null, "SCHEDULED")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("SESSION_OVERLAP"));
        verify(sessionRepository, never()).insert(anyLong(), anyLong(), any(), any());
    }

    @Test
    @DisplayName("crea sesion usando entrenador por defecto de la clase")
    void creaSesionConEntrenadorPorDefecto() {
        when(classRepository.findById(GYM, 5L)).thenReturn(Optional.of(groupClass(5L, 10L)));
        when(userRepository.findByIdAndGym(10L, GYM)).thenReturn(Optional.of(trainer(10L)));
        when(sessionRepository.existsOverlap(eq(GYM), eq(10L), any(), any(), isNull())).thenReturn(false);
        when(sessionRepository.insert(eq(GYM), eq(5L), any(ClassSessionRequest.class), eq("SCHEDULED"))).thenReturn(77L);
        when(sessionRepository.getInserted(GYM, 77L)).thenReturn(new ClassSession(77L, GYM, 5L, 10L,
                Instant.parse("2026-12-20T10:00:00Z"), Instant.parse("2026-12-20T11:00:00Z"),
                15, "SCHEDULED", null, "HIIT", "Sala 1", "Ana Coach", 0, null));

        var response = service.createSession(GYM, 5L,
                new ClassSessionRequest(null, null,
                        Instant.parse("2026-12-20T10:00:00Z"), Instant.parse("2026-12-20T11:00:00Z"), 15, null, null));

        assertThat(response.id()).isEqualTo(77L);
        assertThat(response.trainerId()).isEqualTo(10L);
        verify(sessionRepository).lockGym(GYM);
    }

    private static GroupClass groupClass(long id, Long trainerId) {
        return new GroupClass(id, GYM, "HIIT", "Desc", trainerId, "Sala 1", 20, "ACTIVE", Instant.now());
    }

    private static UserAccount trainer(long id) {
        return new UserAccount(id, GYM, "coach@powerzone.app", "hash", "Ana", "Coach", null, "TRAINER", true,
                null, null, null, null, null, null);
    }

    private static UserAccount member(long id) {
        return new UserAccount(id, GYM, "member@powerzone.app", "hash", "M", "User", null, "MEMBER", true,
                null, null, null, null, null, null);
    }
}
