package app.powerzone.goals;

/** Logro calculado a partir de la actividad del usuario. */
public record Achievement(
        String code,
        String title,
        String description,
        boolean earned) {
}
