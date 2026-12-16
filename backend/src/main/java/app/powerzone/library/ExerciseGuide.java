package app.powerzone.library;

/** Guia multimedia asociada a un ejercicio del catalogo. */
public record ExerciseGuide(
        long exerciseId,
        String overview,
        String instructions,
        String commonMistakes,
        String videoUrl) {
}
