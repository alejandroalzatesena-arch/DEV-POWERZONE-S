package app.powerzone.assignments;

import app.powerzone.assignments.dto.CreateAssignmentRequest;
import app.powerzone.assignments.dto.BulkAssignmentRequest;
import app.powerzone.common.ApiException;
import app.powerzone.routines.Routine;
import app.powerzone.routines.RoutineRepository;
import app.powerzone.users.UserAccount;
import app.powerzone.users.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Asignacion de rutinas. El personal (ADMIN / TRAINER) asigna y consulta las
 * del gimnasio; el miembro solo ve y desasigna las propias.
 */
@Service
public class AssignmentService {

    private final AssignmentRepository assignments;
    private final RoutineRepository routines;
    private final UserRepository users;

    public AssignmentService(AssignmentRepository assignments,
                             RoutineRepository routines,
                             UserRepository users) {
        this.assignments = assignments;
        this.routines = routines;
        this.users = users;
    }

    @Transactional
    public AssignmentResponse assign(long actorId,
                                     long gymId,
                                     CreateAssignmentRequest request) {
        Routine routine = routines.findByIdAndGym(request.routineId(), gymId)
                .orElseThrow(() -> ApiException.notFound(
                        "ROUTINE_NOT_FOUND", "No se encontro la rutina en este gimnasio."));

        UserAccount member = users.findByIdAndGym(request.userId(), gymId)
                .orElseThrow(() -> ApiException.notFound(
                        "MEMBER_NOT_FOUND", "No se encontro el miembro en este gimnasio."));

        if (!member.active()) {
            throw ApiException.badRequest(
                    "MEMBER_INACTIVE", "No se puede asignar una rutina a un miembro inactivo.");
        }

        assignments.replaceActive(routine.id(), member.id());
        long id = assignments.insert(
                gymId, routine.id(), member.id(), actorId, blankToNull(request.notes()));

        return assignments.findByIdAndGym(id, gymId)
                .orElseThrow(() -> new IllegalStateException(
                        "La asignacion creada no se pudo recuperar"));
    }

    @Transactional(readOnly = true)
    public List<AssignmentResponse> list(long actorId,
                                         long gymId,
                                         boolean staff,
                                         Long userId) {
        if (userId != null) {
            if (!staff && userId != actorId) {
                throw ApiException.forbidden(
                        "ASSIGNMENT_FORBIDDEN",
                        "Solo puedes consultar tus propias asignaciones.");
            }
            return assignments.findActiveByUser(userId);
        }
        return staff
                ? assignments.findByGym(gymId)
                : assignments.findActiveByUser(actorId);
    }

    /** Asigna la misma rutina a varios miembros; cada asignacion es independiente. */
    @Transactional
    public List<AssignmentResponse> assignBulk(long actorId, long gymId, BulkAssignmentRequest request) {
        List<AssignmentResponse> created = new java.util.ArrayList<>();
        for (Long userId : request.userIds().stream().distinct().toList()) {
            created.add(assign(actorId, gymId,
                    new CreateAssignmentRequest(request.routineId(), userId, request.notes())));
        }
        return created;
    }

    @Transactional
    public void remove(long id, long actorId, long gymId, boolean staff) {
        AssignmentResponse assignment = assignments.findByIdAndGym(id, gymId)
                .orElseThrow(() -> ApiException.notFound(
                        "ASSIGNMENT_NOT_FOUND", "No se encontro la asignacion solicitada."));

        if (!staff && assignment.userId() != actorId) {
            throw ApiException.forbidden(
                    "ASSIGNMENT_FORBIDDEN",
                    "Solo puedes desasignar tus propias rutinas.");
        }
        assignments.markRemoved(id);
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
