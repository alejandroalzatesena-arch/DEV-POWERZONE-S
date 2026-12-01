package app.powerzone.assignments;

import java.time.Instant;

/** Asignacion de una rutina a un miembro, con datos de apoyo para la UI. */
public record AssignmentResponse(
        long id,
        long gymId,
        long routineId,
        String routineName,
        long userId,
        String memberName,
        Long assignedBy,
        String assignedByName,
        String status,
        String notes,
        Instant createdAt,
        Instant updatedAt) {
}
