package app.powerzone.access;

import app.powerzone.access.dto.AttendanceResponse;
import app.powerzone.access.dto.OccupancyAggregateResponse;
import app.powerzone.access.dto.OccupancyBucket;
import app.powerzone.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consultas de asistencia, calculo de aforo y agregados operativos. */
@Service
public class AttendanceService {

    private static final String SOURCE_MANUAL = "MANUAL";
    private static final String RESULT_ALLOW = "ALLOW";
    private static final String RECONCILE_REASON = "OCCUPANCY_RECONCILED";
    private static final int STALE_HOURS = 12;

    private final AttendanceRepository attendanceRepository;
    private final AccessAttemptRepository attemptRepository;
    private final Clock clock;

    public AttendanceService(AttendanceRepository attendanceRepository,
                             AccessAttemptRepository attemptRepository,
                             Clock clock) {
        this.attendanceRepository = attendanceRepository;
        this.attemptRepository = attemptRepository;
        this.clock = clock;
    }

    /** Resultado interno de una reconciliacion de aforo. */
    public record Reconciliation(int closedSessions, Instant closedBefore, Occupancy occupancy) {
    }


    /**
     * Historial de asistencia. Un miembro solo ve sus propias sesiones; el
     * personal puede filtrar por cualquier usuario.
     */
    @Transactional(readOnly = true)
    public List<AttendanceResponse> history(long gymId,
                                            long currentUserId,
                                            boolean staff,
                                            Long userId,
                                            Instant from,
                                            Instant to,
                                            int limit) {
        validateRange(from, to);
        // El ternario debe conservar el tipo Long: si mezcla Long y long, Java
        // desembolsa userId y lanza NPE cuando el personal consulta sin filtro.
        Long filter = staff ? userId : Long.valueOf(currentUserId);
        return attendanceRepository.search(gymId, filter, from, to, limit);
    }

    @Transactional(readOnly = true)
    public Occupancy occupancy(long gymId) {
        int current = attendanceRepository.countOpen(gymId);
        int max = attendanceRepository.maxCapacity(gymId);
        return build(gymId, current, max);
    }

    /**
     * Historico por hora. La ocupacion arranca con las sesiones que ya estaban
     * abiertas al inicio del rango y se actualiza con cada entrada y salida.
     */
    @Transactional(readOnly = true)
    public List<OccupancyPoint> occupancyHistory(long gymId, Instant from, Instant to) {
        Instant end = to == null ? clock.instant() : to;
        Instant start = from == null ? end.minus(7, ChronoUnit.DAYS) : from;
        validateRange(start, end);

        int running = attendanceRepository.countOpenAt(gymId, start);
        List<OccupancyPoint> raw = attendanceRepository.hourly(gymId, start, end);
        List<OccupancyPoint> points = new ArrayList<>(raw.size());
        for (OccupancyPoint point : raw) {
            running = Math.max(0, running + point.entries() - point.exits());
            points.add(new OccupancyPoint(
                    point.bucket(), point.entries(), point.exits(), running));
        }
        return points;
    }

    /**
     * Reconciliacion manual del aforo: cierra las sesiones abiertas que
     * empezaron antes del umbral y deja un registro de auditoria. El aforo se
     * deriva de las sesiones abiertas, asi que cerrar las obsoletas lo corrige.
     */
    @Transactional
    public Reconciliation reconcile(long gymId, Instant closeBefore, long adminUserId) {
        Instant now = clock.instant();
        Instant limit = closeBefore == null
                ? now.minus(STALE_HOURS, ChronoUnit.HOURS)
                : closeBefore;
        if (limit.isAfter(now)) {
            throw ApiException.badRequest(
                    "INVALID_RECONCILE_DATE",
                    "La fecha de corte no puede ser futura.");
        }

        attendanceRepository.lockGym(gymId);
        int closed = attendanceRepository.closeOpenBefore(gymId, limit);
        attemptRepository.insert(
                gymId, adminUserId, null, null, null,
                SOURCE_MANUAL, RESULT_ALLOW, RECONCILE_REASON);
        return new Reconciliation(closed, limit, occupancy(gymId));
    }

    /**
     * Agregados del rango: totales, pico y promedio de ocupacion, y franjas
     * por hora o por dia. La ocupacion de cada franja se calcula con el mismo
     * criterio acumulado del historico.
     */
    @Transactional(readOnly = true)
    public OccupancyAggregateResponse aggregates(long gymId,
                                                 Instant from,
                                                 Instant to,
                                                 String granularity) {
        Instant end = to == null ? clock.instant() : to;
        Instant start = from == null ? end.minus(7, ChronoUnit.DAYS) : from;
        validateRange(start, end);
        String unit = normalizeGranularity(granularity);

        int running = attendanceRepository.countOpenAt(gymId, start);
        int peak = running;
        List<AttendanceRepository.BucketRow> raw =
                attendanceRepository.aggregateBuckets(gymId, start, end, unit);
        List<OccupancyBucket> buckets = new ArrayList<>(raw.size());
        for (AttendanceRepository.BucketRow row : raw) {
            running = Math.max(0, running + row.entries() - row.exits());
            peak = Math.max(peak, running);
            buckets.add(new OccupancyBucket(
                    row.bucket(), row.entries(), row.exits(), row.uniqueMembers(), running));
        }

        AttendanceRepository.Totals totals =
                attendanceRepository.aggregateTotals(gymId, start, end);
        double average = buckets.isEmpty()
                ? running
                : buckets.stream().mapToInt(OccupancyBucket::occupancy).average().orElse(running);

        return new OccupancyAggregateResponse(
                start, end, unit,
                totals.totalEntries(), totals.totalExits(), totals.uniqueMembers(),
                peak, roundOneDecimal(average), buckets);
    }

    public static Occupancy build(long gymId, int current, int maxCapacity) {
        if (maxCapacity <= 0) {
            return new Occupancy(gymId, current, 0, 0, "SIN_LIMITE");
        }
        int percent = (int) Math.round(current * 100.0 / maxCapacity);
        String level = current > maxCapacity ? "EXCEDIDO"
                : current >= maxCapacity ? "LLENO"
                : percent >= 85 ? "ALTO"
                : "DISPONIBLE";
        return new Occupancy(gymId, current, maxCapacity, percent, level);
    }

    private static String normalizeGranularity(String granularity) {
        String unit = granularity == null || granularity.isBlank()
                ? "hour"
                : granularity.trim().toLowerCase();
        if (!unit.equals("hour") && !unit.equals("day")) {
            throw ApiException.badRequest(
                    "INVALID_GRANULARITY",
                    "La granularidad solo admite hour o day.");
        }
        return unit;
    }

    private static double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static void validateRange(Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ApiException.badRequest(
                    "INVALID_DATE_RANGE",
                    "La fecha inicial no puede ser posterior a la final.");
        }
    }
}
