package app.powerzone.nutrition;

import java.math.BigDecimal;

/** Alimento del catalogo con sus macros por porcion. */
public record Food(
        long id,
        String name,
        String category,
        String serving,
        int calories,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        boolean active) {
}
