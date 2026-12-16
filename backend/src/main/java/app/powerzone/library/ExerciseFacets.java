package app.powerzone.library;

import java.util.Map;

/** Conteos por filtro para el panel del buscador de ejercicios. */
public record ExerciseFacets(
        long total,
        Map<String, Long> byEquipment,
        Map<String, Long> byMuscleGroup,
        Map<String, Long> byCategory) {
}
