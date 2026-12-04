package app.powerzone.access;

import app.powerzone.access.dto.AttendanceResponse;
import app.powerzone.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consultas de asistencia y calculo de aforo. */
@Service
public class AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final Clock clock;

    public AttendanceService(AttendanceRepository attendanceRepository, Clock clock) {
        this.attendanceRepository = attendanceRepository;
        this.clock = clock;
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
        Long filter = staff ? userId : currentUserId;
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

    private static void validateRange(Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ApiException.badRequest(
                    "INVALID_DATE_RANGE",
                    "La fecha inicial no puede ser posterior a la final.");
        }
    }
}
