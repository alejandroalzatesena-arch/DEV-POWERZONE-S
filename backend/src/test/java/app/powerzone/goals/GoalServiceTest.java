package app.powerzone.goals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.powerzone.common.ApiException;
import app.powerzone.goals.dto.CreateGoalRequest;
import app.powerzone.progress.ProgressRepository;
import app.powerzone.routines.Exercise;
import app.powerzone.routines.ExerciseRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GoalServiceTest {

    @Mock
    private GoalRepository goals;
    @Mock
    private ProgressRepository progress;
    @Mock
    private ExerciseRepository exercises;

    private GoalService service;

    @BeforeEach
    void setUp() {
        service = new GoalService(goals, progress, exercises);
    }

    @Test
    @DisplayName("exige ejercicio cuando la metrica es por carga")
    void requiresExerciseForWeightGoal() {
        assertThatThrownBy(() -> service.create(5L, 1L, new CreateGoalRequest(
                "Press 100", "EXERCISE_WEIGHT", null,
                new BigDecimal("100"), "kg", null)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo("EXERCISE_REQUIRED"));

        verifyNoInteractions(goals);
    }

    @Test
    @DisplayName("calcula el porcentaje de avance de la meta")
    void calculatesProgressPercent() {
        when(goals.insert(1L, 5L, "10 sesiones", "SESSIONS", null,
                new BigDecimal("10"), "sesiones", null)).thenReturn(3L);
        when(goals.findByIdAndUser(3L, 5L)).thenReturn(Optional.of(goal(3L, "SESSIONS", null)));
        when(goals.currentValue(5L, "SESSIONS", null)).thenReturn(new BigDecimal("4"));

        var response = service.create(5L, 1L, new CreateGoalRequest(
                "10 sesiones", "SESSIONS", null, new BigDecimal("10"), "sesiones", null));

        assertThat(response.progressPercent()).isEqualTo(40);
        assertThat(response.achieved()).isFalse();
    }

    @Test
    @DisplayName("marca la meta como lograda al alcanzar el objetivo")
    void marksGoalAchieved() {
        when(goals.insert(1L, 5L, "Press 100", "EXERCISE_WEIGHT", 10L,
                new BigDecimal("100"), "kg", null)).thenReturn(4L);
        when(exercises.findById(10L)).thenReturn(Optional.of(exercise()));
        when(goals.findByIdAndUser(4L, 5L)).thenReturn(Optional.of(goal(4L, "EXERCISE_WEIGHT", 10L)));
        when(goals.currentValue(5L, "EXERCISE_WEIGHT", 10L))
                .thenReturn(new BigDecimal("105"));

        var response = service.create(5L, 1L, new CreateGoalRequest(
                "Press 100", "EXERCISE_WEIGHT", 10L,
                new BigDecimal("100"), "kg", null));

        assertThat(response.achieved()).isTrue();
        assertThat(response.progressPercent()).isEqualTo(100);
        assertThat(response.exerciseName()).isEqualTo("Press banca");
    }

    @Test
    @DisplayName("desbloquea logros segun sesiones y metas completadas")
    void unlocksAchievements() {
        when(progress.countByUser(5L)).thenReturn(10);
        when(goals.countCompleted(5L)).thenReturn(1);

        var achievements = service.achievements(5L);

        assertThat(achievements).extracting(Achievement::code)
                .contains("FIRST_SESSION", "TEN_SESSIONS", "FIRST_GOAL");
        assertThat(achievements).filteredOn(a -> a.code().equals("FIFTY_SESSIONS"))
                .singleElement()
                .satisfies(a -> assertThat(a.earned()).isFalse());
        assertThat(achievements).filteredOn(a -> a.code().equals("TEN_SESSIONS"))
                .singleElement()
                .satisfies(a -> assertThat(a.earned()).isTrue());
    }

    @Test
    @DisplayName("rechaza estados vacios al actualizar una meta")
    void rejectsBlankStatus() {
        assertThatThrownBy(() -> service.updateStatus(3L, 5L, "  "))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo("GOAL_STATUS_REQUIRED"));

        verify(goals, never()).updateStatus(anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("no elimina metas de otro usuario")
    void rejectsForeignRemoval() {
        when(goals.findByIdAndUser(3L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(3L, 5L))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo("GOAL_NOT_FOUND"));

        verify(goals, never()).delete(3L, 5L);
    }

    private static Goal goal(long id, String metric, Long exerciseId) {
        Instant now = Instant.parse("2026-11-30T10:00:00Z");
        return new Goal(id, 1L, 5L, "Meta", metric, exerciseId,
                exerciseId == null ? null : "Press banca",
                new BigDecimal("10"), "sesiones", null, "ACTIVE", now, now);
    }

    private static Exercise exercise() {
        return new Exercise(10L, "Press banca", "CHEST", "BARBELL",
                "INTERMEDIATE", "Empuje horizontal", true);
    }
}
