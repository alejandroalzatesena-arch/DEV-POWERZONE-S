package app.powerzone.assignments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.powerzone.assignments.dto.CreateAssignmentRequest;
import app.powerzone.common.ApiException;
import app.powerzone.routines.Routine;
import app.powerzone.routines.RoutineRepository;
import app.powerzone.users.UserAccount;
import app.powerzone.users.UserRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class AssignmentServiceTest {

    @Mock
    private AssignmentRepository assignments;
    @Mock
    private RoutineRepository routines;
    @Mock
    private UserRepository users;

    private AssignmentService service;

    @BeforeEach
    void setUp() {
        service = new AssignmentService(assignments, routines, users);
    }

    @Test
    @DisplayName("asigna una rutina del gimnasio y reemplaza la activa anterior")
    void assignsRoutineAndReplacesPrevious() {
        when(routines.findByIdAndGym(10L, 1L)).thenReturn(Optional.of(routine(10L)));
        when(users.findByIdAndGym(5L, 1L)).thenReturn(Optional.of(member(5L, true)));
        when(assignments.insert(1L, 10L, 5L, 99L, "Fuerza")).thenReturn(7L);
        when(assignments.findByIdAndGym(7L, 1L)).thenReturn(Optional.of(response(7L, 5L)));

        var result = service.assign(99L, 1L, new CreateAssignmentRequest(10L, 5L, "  Fuerza  "));

        assertThat(result.id()).isEqualTo(7L);
        assertThat(result.routineName()).isEqualTo("Fuerza 4 dias");
        verify(assignments).replaceActive(10L, 5L);
    }

    @Test
    @DisplayName("rechaza asignar a un miembro inactivo")
    void rejectsInactiveMember() {
        when(routines.findByIdAndGym(10L, 1L)).thenReturn(Optional.of(routine(10L)));
        when(users.findByIdAndGym(5L, 1L)).thenReturn(Optional.of(member(5L, false)));

        assertThatThrownBy(() -> service.assign(
                99L, 1L, new CreateAssignmentRequest(10L, 5L, null)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> {
                    ApiException api = (ApiException) error;
                    assertThat(api.code()).isEqualTo("MEMBER_INACTIVE");
                    assertThat(api.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                });

        verify(assignments, never()).insert(anyLong(), anyLong(), anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("un miembro no puede consultar asignaciones ajenas")
    void rejectsForeignLookup() {
        assertThatThrownBy(() -> service.list(5L, 1L, false, 6L))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo("ASSIGNMENT_FORBIDDEN"));
    }

    @Test
    @DisplayName("un miembro no puede desasignar una rutina ajena")
    void rejectsForeignRemoval() {
        when(assignments.findByIdAndGym(7L, 1L)).thenReturn(Optional.of(response(7L, 6L)));

        assertThatThrownBy(() -> service.remove(7L, 5L, 1L, false))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo("ASSIGNMENT_FORBIDDEN"));

        verify(assignments, never()).markRemoved(7L);
    }

    private static Routine routine(long id) {
        Instant now = Instant.parse("2026-11-30T10:00:00Z");
        return new Routine(id, 1L, 5L, "Fuerza 4 dias", "STRENGTH",
                "INTERMEDIATE", 4, "ACTIVE", "GENERATED", now, now);
    }

    private static UserAccount member(long id, boolean active) {
        return new UserAccount(id, 1L, "member@powerzone.test", "hash",
                "Ana", "Perez", null, "MEMBER", active, null, null, null,
                null, null, null);
    }

    private static AssignmentResponse response(long id, long userId) {
        Instant now = Instant.parse("2026-11-30T10:00:00Z");
        return new AssignmentResponse(id, 1L, 10L, "Fuerza 4 dias", userId,
                "Ana Perez", 99L, "Coach", "ACTIVE", null, now, now);
    }
}
