package app.powerzone.goals;

import app.powerzone.common.ApiException;
import app.powerzone.goals.dto.CreateGoalRequest;
import app.powerzone.progress.ProgressRepository;
import app.powerzone.routines.Exercise;
import app.powerzone.routines.ExerciseRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Metas personales y logros calculados a partir del avance real. */
@Service
public class GoalService {

    private final GoalRepository goals;
    private final ProgressRepository progress;
    private final ExerciseRepository exercises;

    public GoalService(GoalRepository goals,
                       ProgressRepository progress,
                       ExerciseRepository exercises) {
        this.goals = goals;
        this.progress = progress;
        this.exercises = exercises;
    }

    @Transactional
    public GoalResponse create(long userId, long gymId, CreateGoalRequest request) {
        Long exerciseId = request.exerciseId();
        if ("EXERCISE_WEIGHT".equals(request.metric())) {
            if (exerciseId == null) {
                throw ApiException.badRequest(
                        "EXERCISE_REQUIRED",
                        "Elige el ejercicio sobre el que se mide la meta.");
            }
            Exercise exercise = exercises.findById(exerciseId)
                    .filter(Exercise::active)
                    .orElseThrow(() -> ApiException.notFound(
                            "EXERCISE_NOT_FOUND", "No se encontro el ejercicio solicitado."));
            exerciseId = exercise.id();
        } else {
            exerciseId = null;
        }

        long id = goals.insert(
                gymId,
                userId,
                request.title().trim(),
                request.metric(),
                exerciseId,
                request.targetValue(),
                request.unit().trim(),
                request.dueDate());

        return goals.findByIdAndUser(id, userId)
                .map(this::toResponse)
                .orElseThrow(() -> new IllegalStateException(
                        "La meta creada no se pudo recuperar"));
    }

    @Transactional(readOnly = true)
    public List<GoalResponse> list(long userId) {
        return goals.findByUser(userId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public GoalResponse updateStatus(long id, long userId, String status) {
        if (status == null || status.isBlank()) {
            throw ApiException.badRequest("GOAL_STATUS_REQUIRED", "Indica el nuevo estado.");
        }
        Goal goal = goals.findByIdAndUser(id, userId)
                .orElseThrow(() -> ApiException.notFound(
                        "GOAL_NOT_FOUND", "No se encontro la meta solicitada."));
        goals.updateStatus(id, userId, status);
        return goals.findByIdAndUser(goal.id(), userId)
                .map(this::toResponse)
                .orElseThrow(() -> new IllegalStateException(
                        "La meta actualizada no se pudo recuperar"));
    }

    @Transactional
    public void remove(long id, long userId) {
        goals.findByIdAndUser(id, userId)
                .orElseThrow(() -> ApiException.notFound(
                        "GOAL_NOT_FOUND", "No se encontro la meta solicitada."));
        goals.delete(id, userId);
    }

    @Transactional(readOnly = true)
    public List<Achievement> achievements(long userId) {
        int sessions = progress.countByUser(userId);
        int completed = goals.countCompleted(userId);

        return List.of(
                new Achievement("FIRST_SESSION", "Primer entrenamiento",
                        "Registra tu primera sesion de entrenamiento.", sessions >= 1),
                new Achievement("TEN_SESSIONS", "Constancia",
                        "Acumula 10 sesiones registradas.", sessions >= 10),
                new Achievement("FIFTY_SESSIONS", "Veterano",
                        "Acumula 50 sesiones registradas.", sessions >= 50),
                new Achievement("FIRST_GOAL", "Primera meta",
                        "Completa tu primera meta.", completed >= 1),
                new Achievement("GOAL_HUNTER", "Cazador de metas",
                        "Completa cinco metas.", completed >= 5));
    }

    private GoalResponse toResponse(Goal goal) {
        BigDecimal current = goals.currentValue(
                goal.userId(), goal.metric(), goal.exerciseId());
        if (current == null) {
            current = BigDecimal.ZERO;
        }
        int percent = goal.targetValue() == null || goal.targetValue().signum() <= 0
                ? 0
                : current.multiply(BigDecimal.valueOf(100))
                        .divide(goal.targetValue(), 0, RoundingMode.HALF_UP)
                        .min(BigDecimal.valueOf(100))
                        .intValue();

        return new GoalResponse(
                goal.id(),
                goal.title(),
                goal.metric(),
                goal.exerciseId(),
                goal.exerciseName(),
                goal.targetValue(),
                current,
                goal.unit(),
                percent,
                current.compareTo(goal.targetValue()) >= 0,
                goal.dueDate(),
                goal.status(),
                goal.createdAt() == null ? null
                        : goal.createdAt().atZone(java.time.ZoneOffset.UTC).toLocalDate());
    }
}
