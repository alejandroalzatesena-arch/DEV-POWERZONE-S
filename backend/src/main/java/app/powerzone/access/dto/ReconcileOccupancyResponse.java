package app.powerzone.access.dto;

import app.powerzone.access.AttendanceService.Reconciliation;
import java.time.Instant;

/** Resultado de reconciliar el aforo de una sede. */
public record ReconcileOccupancyResponse(
        int closedSessions,
        Instant closedBefore,
        OccupancyResponse occupancy,
        Instant reconciledAt) {

    public static ReconcileOccupancyResponse from(Reconciliation reconciliation, Instant reconciledAt) {
        return new ReconcileOccupancyResponse(
                reconciliation.closedSessions(),
                reconciliation.closedBefore(),
                OccupancyResponse.from(reconciliation.occupancy()),
                reconciledAt);
    }
}
