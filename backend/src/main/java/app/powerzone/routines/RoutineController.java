package app.powerzone.routines;

import app.powerzone.routines.dto.GenerateRoutineRequest;
import app.powerzone.routines.dto.RoutineDayResponse;
import app.powerzone.routines.dto.RoutineDetailResponse;
import app.powerzone.routines.dto.RoutineSummaryResponse;
import app.powerzone.routines.dto.RoutineWeekResponse;
import app.powerzone.routines.dto.UpdatePrescriptionRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import app.powerzone.common.SecurityUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/routines")
public class RoutineController {

    private final RoutineService routineService;

    public RoutineController(RoutineService routineService) {
        this.routineService = routineService;
    }

    /** Genera una rutina para el solicitante o, si es personal, para un miembro. */
    @PostMapping("/generate")
    public ResponseEntity<RoutineDetailResponse> generate(@RequestBody(required = false) GenerateRoutineRequest request) {
        Long targetUserId = request == null ? null : request.userId();
        RoutineDetailResponse routine = routineService.generate(
                SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), SecurityUtils.isStaff(), targetUserId);
        return ResponseEntity.created(URI.create("/api/v1/routines/" + routine.id()))
                .body(routine);
    }

    @GetMapping
    public List<RoutineSummaryResponse> list(@RequestParam(required = false) Long userId) {
        return routineService.list(SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), SecurityUtils.isStaff(), userId);
    }

    /** Catalogo de rutinas del gimnasio para asignarlas a miembros. */
    @GetMapping("/catalog")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAINER', 'SUPER_ADMIN')")
    public List<RoutineSummaryResponse> catalog() {
        return routineService.catalog(SecurityUtils.currentGymId(), SecurityUtils.isStaff());
    }

    @GetMapping("/{routineId}")
    public RoutineDetailResponse detail(@PathVariable long routineId) {
        return routineService.detail(routineId, SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), SecurityUtils.isStaff());
    }

    @GetMapping("/{routineId}/week")
    public RoutineWeekResponse week(@PathVariable long routineId) {
        return routineService.week(routineId, SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), SecurityUtils.isStaff());
    }

    @GetMapping("/{routineId}/days/{dayNumber}")
    public RoutineDayResponse day(@PathVariable long routineId, @PathVariable int dayNumber) {
        return routineService.day(
                routineId, dayNumber, SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), SecurityUtils.isStaff());
    }

    /** Ajuste de series, repeticiones y descanso por entrenador o administrador. */
    @PutMapping("/{routineId}/exercises/{routineExerciseId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAINER', 'SUPER_ADMIN')")
    public ResponseEntity<Void> updatePrescription(
            @PathVariable long routineId,
            @PathVariable long routineExerciseId,
            @Valid @RequestBody UpdatePrescriptionRequest request) {
        routineService.updatePrescription(
                routineId, SecurityUtils.currentGymId(), routineExerciseId, request);
        return ResponseEntity.noContent().build();
    }

    /** Archiva la rutina conservando el historial de progreso asociado. */
    @DeleteMapping("/{routineId}")
    public ResponseEntity<Void> archive(@PathVariable long routineId) {
        routineService.archive(routineId, SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), SecurityUtils.isStaff());
        return ResponseEntity.noContent().build();
    }
}
