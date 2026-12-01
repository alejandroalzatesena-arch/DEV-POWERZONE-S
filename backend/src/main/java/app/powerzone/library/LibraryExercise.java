package app.powerzone.library;

/**
 * Proyeccion de un ejercicio para el catalogo y el buscador. Incluye la
 * categoria, las etiquetas y si tiene guia multimedia asociada.
 */
public record LibraryExercise(
        long id,
        String name,
        String muscleGroup,
        String equipment,
        String difficulty,
        String description,
        String category,
        String tags,
        boolean active,
        boolean hasGuide,
        String videoUrl) {
}
