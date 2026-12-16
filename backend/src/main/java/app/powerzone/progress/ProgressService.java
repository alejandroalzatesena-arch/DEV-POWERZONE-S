package app.powerzone.progress;

import app.powerzone.common.ApiException;
import app.powerzone.progress.dto.ProgressRequest;
import app.powerzone.progress.dto.ProgressResponse;
import app.powerzone.progress.dto.ProgressSummaryResponse;
import app.powerzone.routines.Exercise;
import app.powerzone.routines.ExerciseRepository;
import app.powerzone.routines.RoutineRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro de cargas y resumen de evolucion por ejercicio. Cada entrada
 * pertenece siempre al usuario autenticado; no se acepta `userId` en el cuerpo.
 */
@Service
public class ProgressService {

    private final ProgressRepository progressRepository;
    private final ExerciseRepository exerciseRepository;
    private final RoutineRepository routineRepository;
    private final WeightRepository weightRepository;

    public ProgressService(ProgressRepository progressRepository,
                           ExerciseRepository exerciseRepository,
                           RoutineRepository routineRepository,
                           WeightRepository weightRepository) {
        this.progressRepository = progressRepository;
        this.exerciseRepository = exerciseRepository;
        this.routineRepository = routineRepository;
        this.weightRepository = weightRepository;
    }

    @Transactional
    public ProgressResponse register(long userId, long gymId, ProgressRequest request) {
        if (request.weightKg() == null && request.reps() == null && request.sets() == null) {
            throw ApiException.badRequest(
                    "EMPTY_PROGRESS",
                    "Registra al menos peso, repeticiones o series.");
        }

        Exercise exercise = exerciseRepository.findById(request.exerciseId())
                .filter(Exercise::active)
                .orElseThrow(() -> ApiException.notFound(
                        "EXERCISE_NOT_FOUND", "No se encontro el ejercicio solicitado."));

        if (request.routineExerciseId() != null
                && !routineRepository.belongsToUser(request.routineExerciseId(), userId)) {
            throw ApiException.forbidden(
                    "PROGRESS_FORBIDDEN",
                    "El ejercicio prescrito no pertenece a una rutina del usuario.");
        }

        LocalDate performedOn = request.performedOn() == null
                ? LocalDate.now()
                : request.performedOn();

        long id = progressRepository.insert(
                userId,
                exercise.id(),
                request.routineExerciseId(),
                performedOn,
                request.weightKg(),
                request.reps(),
                request.sets(),
                blankToNull(request.notes()));

        return progressRepository.findByIdAndGym(id, gymId)
                .map(ProgressResponse::from)
                .orElseThrow(() -> new IllegalStateException(
                        "El progreso registrado no se pudo recuperar"));
    }

    @Transactional(readOnly = true)
    public List<ProgressResponse> list(long userId,
                                       Long exerciseId,
                                       LocalDate from,
                                       LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ApiException.badRequest(
                    "INVALID_DATE_RANGE",
                    "La fecha inicial no puede ser posterior a la final.");
        }
        return progressRepository.findByUser(userId, exerciseId, from, to).stream()
                .map(ProgressResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProgressSummaryResponse> summary(long userId) {
        return progressRepository.summaryByUser(userId).stream()
                .map(ProgressSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChartPoint> chart(long userId,
                                  Long exerciseId,
                                  LocalDate from,
                                  LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ApiException.badRequest(
                    "INVALID_DATE_RANGE",
                    "La fecha inicial no puede ser posterior a la final.");
        }
        return progressRepository.chartByUser(userId, exerciseId, from, to);
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** Historial agregado por ejercicio con 1RM estimado y records por sesion. */
    @Transactional(readOnly = true)
    public ProgressStats stats(long userId, long exerciseId) {
        Exercise exercise = exerciseRepository.findById(exerciseId)
                .filter(Exercise::active)
                .orElseThrow(() -> ApiException.notFound(
                        "EXERCISE_NOT_FOUND", "No se encontro el ejercicio solicitado."));

        List<ProgressEntry> entries = progressRepository
                .findByUser(userId, exerciseId, null, null)
                .stream()
                .filter(entry -> entry.performedOn() != null)
                .toList();

        Map<LocalDate, List<ProgressEntry>> byDate = new LinkedHashMap<>();
        for (ProgressEntry entry : entries) {
            byDate.computeIfAbsent(entry.performedOn(), key -> new ArrayList<>()).add(entry);
        }

        List<SessionRecord> records = byDate.entrySet().stream()
                .sorted(Map.Entry.<LocalDate, List<ProgressEntry>>comparingByKey().reversed())
                .map(entry -> session(entry.getKey(), entry.getValue()))
                .limit(10)
                .toList();

        BigDecimal totalVolume = records.stream()
                .map(SessionRecord::volumeKg)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal bestWeight = entries.stream()
                .map(ProgressEntry::weightKg)
                .filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
        BigDecimal oneRepMax = records.stream()
                .map(SessionRecord::estimatedOneRepMaxKg)
                .filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);

        List<ProgressEntry> weighted = entries.stream()
                .filter(entry -> entry.weightKg() != null)
                .sorted(Comparator.comparing(ProgressEntry::performedOn).reversed()
                        .thenComparing(ProgressEntry::id, Comparator.reverseOrder()))
                .toList();
        BigDecimal lastWeight = weighted.isEmpty() ? null : weighted.get(0).weightKg();
        BigDecimal previousWeight = weighted.stream()
                .filter(entry -> lastWeight != null && entry != weighted.get(0))
                .filter(entry -> !entry.performedOn().equals(weighted.get(0).performedOn()))
                .map(ProgressEntry::weightKg)
                .findFirst()
                .orElse(null);
        BigDecimal delta = lastWeight == null || previousWeight == null
                ? null
                : lastWeight.subtract(previousWeight).setScale(2, RoundingMode.HALF_UP);
        String trend = delta == null ? "SIN_DATOS"
                : delta.compareTo(new BigDecimal("0.5")) > 0 ? "SUBE"
                : delta.compareTo(new BigDecimal("-0.5")) < 0 ? "BAJA" : "IGUAL";

        return new ProgressStats(
                exercise.id(),
                exercise.name(),
                byDate.size(),
                totalVolume.setScale(1, RoundingMode.HALF_UP),
                bestWeight.setScale(2, RoundingMode.HALF_UP),
                oneRepMax.setScale(2, RoundingMode.HALF_UP),
                lastWeight,
                previousWeight,
                delta,
                trend,
                records);
    }

    private static SessionRecord session(LocalDate date, List<ProgressEntry> entries) {
        BigDecimal volume = BigDecimal.ZERO;
        BigDecimal weight = BigDecimal.ZERO;
        BigDecimal oneRepMax = BigDecimal.ZERO;
        Integer reps = null;
        Integer sets = null;
        for (ProgressEntry entry : entries) {
            BigDecimal entryWeight = entry.weightKg() == null ? BigDecimal.ZERO : entry.weightKg();
            int entryReps = entry.reps() == null ? 1 : entry.reps();
            int entrySets = entry.sets() == null ? 1 : entry.sets();
            volume = volume.add(entryWeight
                    .multiply(BigDecimal.valueOf(entryReps))
                    .multiply(BigDecimal.valueOf(entrySets)));
            weight = weight.max(entryWeight);
            if (entry.weightKg() != null && entry.reps() != null && entry.reps() > 0) {
                BigDecimal estimate = entry.weightKg()
                        .multiply(BigDecimal.ONE.add(
                                BigDecimal.valueOf(entry.reps()).divide(BigDecimal.valueOf(30), 4, RoundingMode.HALF_UP)));
                oneRepMax = oneRepMax.max(estimate);
            }
            reps = entry.reps() == null ? reps : entry.reps();
            sets = entry.sets() == null ? sets : entry.sets();
        }
        return new SessionRecord(
                date,
                weight.setScale(2, RoundingMode.HALF_UP),
                reps,
                sets,
                volume.setScale(1, RoundingMode.HALF_UP),
                oneRepMax.setScale(2, RoundingMode.HALF_UP));
    }

    /** Insights por reglas: volumen, records, peso y constancia. */
    @Transactional(readOnly = true)
    public List<Insight> insights(long userId) {
        List<Insight> insights = new ArrayList<>();
        LocalDate today = LocalDate.now();
        List<ChartPoint> last60 = progressRepository
                .chartByUser(userId, null, today.minusDays(59), today);
        List<ChartPoint> previous30 = last60.stream()
                .filter(point -> point.date().isBefore(today.minusDays(29)))
                .toList();
        List<ChartPoint> current30 = last60.stream()
                .filter(point -> !point.date().isBefore(today.minusDays(29)))
                .toList();

        BigDecimal currentVolume = current30.stream()
                .map(point -> point.volumeKg() == null ? BigDecimal.ZERO : point.volumeKg())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal previousVolume = previous30.stream()
                .map(point -> point.volumeKg() == null ? BigDecimal.ZERO : point.volumeKg())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (progressRepository.countByUser(userId) == 0) {
            insights.add(new Insight("info", "Empieza tu historial",
                    "Registra tu primera serie para ver volumen, records e insights."));
            return insights;
        }

        if (previousVolume.signum() > 0 && currentVolume.compareTo(previousVolume) > 0) {
            insights.add(new Insight("positive", "Volumen en ascenso",
                    "En los ultimos 30 dias moviste un " + percent(currentVolume, previousVolume)
                            + " mas de volumen que en el periodo anterior."));
        } else if (previousVolume.signum() > 0 && currentVolume.compareTo(previousVolume) < 0) {
            insights.add(new Insight("warning", "Volumen a la baja",
                    "Tu volumen de los ultimos 30 dias cayo un " + percent(previousVolume, currentVolume)
                            + " frente al periodo anterior."));
        }

        int sessions7 = progressRepository
                .chartByUser(userId, null, today.minusDays(6), today).stream()
                .mapToInt(ChartPoint::sessions)
                .sum();
        if (sessions7 >= 3) {
            insights.add(new Insight("positive", "Constancia",
                    "Registraste " + sessions7 + " sesiones en los ultimos 7 dias."));
        } else if (sessions7 > 0) {
            insights.add(new Insight("info", "Mantiene el ritmo",
                    "Llevas " + sessions7 + " sesion(es) esta semana; apunta a tres."));
        }

        weightRepository.latest(userId).ifPresent(latest -> insights.add(new Insight(
                "info", "Peso corporal",
                "Ultimo registro: " + latest.weightKg().stripTrailingZeros().toPlainString()
                        + " kg el " + latest.measuredOn() + ".")));

        return insights;
    }

    private static String percent(BigDecimal base, BigDecimal value) {
        if (base.signum() == 0) {
            return "0%";
        }
        return value.subtract(base)
                .multiply(BigDecimal.valueOf(100))
                .divide(base, 0, RoundingMode.HALF_UP)
                .abs()
                .toPlainString() + "%";
    }

    @Transactional(readOnly = true)
    public List<WeightEntry> weightHistory(long userId, int limit) {
        return weightRepository.list(userId, limit);
    }

    @Transactional
    public WeightEntry registerWeight(long userId, long gymId, LocalDate date,
                                      BigDecimal weightKg, String notes) {
        if (weightKg == null || weightKg.signum() <= 0) {
            throw ApiException.badRequest("INVALID_WEIGHT", "El peso debe ser mayor que cero.");
        }
        return weightRepository.upsert(
                gymId, userId, date == null ? LocalDate.now() : date,
                weightKg, blankToNull(notes));
    }
}
