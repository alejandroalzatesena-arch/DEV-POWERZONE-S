package app.powerzone.library;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Consultas de solo lectura sobre el catalogo global de ejercicios y sus
 * guias. El filtrado se resuelve en SQL para que el buscador responda igual
 * con cualquier tamano de catalogo.
 */
@Repository
public class ExerciseLibraryRepository {

    private static final String SELECT = """
            SELECT x.id, x.name, x.muscle_group, x.equipment, x.difficulty,
                   x.description, x.category, x.tags, x.active,
                   (g.exercise_id IS NOT NULL) AS has_guide,
                   g.video_url
              FROM exercises x
              LEFT JOIN exercise_guides g ON g.exercise_id = x.id
            """;

    private static final RowMapper<LibraryExercise> MAPPER = (rs, rowNum) -> new LibraryExercise(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("muscle_group"),
            rs.getString("equipment"),
            rs.getString("difficulty"),
            rs.getString("description"),
            rs.getString("category"),
            rs.getString("tags"),
            rs.getBoolean("active"),
            rs.getBoolean("has_guide"),
            rs.getString("video_url"));

    private static final RowMapper<ExerciseGuide> GUIDE_MAPPER = (rs, rowNum) -> new ExerciseGuide(
            rs.getLong("exercise_id"),
            rs.getString("overview"),
            rs.getString("instructions"),
            rs.getString("common_mistakes"),
            rs.getString("video_url"));

    private final JdbcTemplate jdbc;

    public ExerciseLibraryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<LibraryExercise> search(String term,
                                        String muscleGroup,
                                        String equipment,
                                        String difficulty,
                                        String category) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE x.active = TRUE");
        List<Object> params = new ArrayList<>();

        if (term != null && !term.isBlank()) {
            sql.append(" AND (lower(x.name) LIKE ? OR lower(x.description) LIKE ?"
                    + " OR lower(x.tags) LIKE ?)");
            String like = "%" + term.trim().toLowerCase() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (muscleGroup != null && !muscleGroup.isBlank()) {
            sql.append(" AND x.muscle_group = ?");
            params.add(muscleGroup.trim().toUpperCase());
        }
        if (equipment != null && !equipment.isBlank()) {
            sql.append(" AND x.equipment = ?");
            params.add(equipment.trim().toUpperCase());
        }
        if (difficulty != null && !difficulty.isBlank()) {
            sql.append(" AND x.difficulty = ?");
            params.add(difficulty.trim().toUpperCase());
        }
        if (category != null && !category.isBlank()) {
            sql.append(" AND x.category = ?");
            params.add(category.trim().toUpperCase());
        }
        sql.append(" ORDER BY x.muscle_group, x.name");

        return jdbc.query(sql.toString(), MAPPER, params.toArray());
    }

    public Optional<LibraryExercise> findById(long exerciseId) {
        return jdbc.query(SELECT + " WHERE x.id = ?", MAPPER, exerciseId)
                .stream()
                .findFirst();
    }

    public Optional<ExerciseGuide> findGuide(long exerciseId) {
        return jdbc.query("""
                SELECT exercise_id, overview, instructions, common_mistakes, video_url
                  FROM exercise_guides
                 WHERE exercise_id = ?
                """, GUIDE_MAPPER, exerciseId).stream().findFirst();
    }

    public List<String> categories() {
        return jdbc.queryForList(
                "SELECT DISTINCT category FROM exercises WHERE active = TRUE ORDER BY category",
                String.class);
    }

    /** Conteos por equipo, grupo muscular y categoria para los filtros. */
    public ExerciseFacets facets(String term, String muscleGroup, String equipment,
                                 String difficulty, String category) {
        Filter filter = filter(term, muscleGroup, equipment, difficulty, category);
        String where = " WHERE x.active = TRUE" + filter.sql();
        Object[] params = filter.params().toArray();

        long total = count("SELECT COUNT(*) FROM exercises x" + where, params);
        return new ExerciseFacets(
                total,
                counts("equipment", where, params),
                counts("muscle_group", where, params),
                counts("category", where, params));
    }

    /** Sugerencias por palabras del termino cuando la busqueda no devuelve filas. */
    public List<String> suggestions(String term, int limit) {
        if (term == null || term.isBlank()) {
            return List.of();
        }
        String[] words = term.trim().toLowerCase().split("\\s+");
        StringBuilder sql = new StringBuilder(
                "SELECT DISTINCT x.name FROM exercises x WHERE x.active = TRUE");
        List<Object> params = new ArrayList<>();
        for (String word : words) {
            if (word.length() < 2) {
                continue;
            }
            sql.append(" AND (lower(x.name) LIKE ? OR lower(x.tags) LIKE ?)");
            params.add("%" + word + "%");
            params.add("%" + word + "%");
        }
        sql.append(" ORDER BY x.name LIMIT ?");
        params.add(Math.max(1, Math.min(limit, 10)));
        return jdbc.queryForList(sql.toString(), String.class, params.toArray());
    }

    private Map<String, Long> counts(String column, String where, Object[] params) {
        Map<String, Long> values = new java.util.LinkedHashMap<>();
        jdbc.query("SELECT x." + column + " AS value, COUNT(*) AS total FROM exercises x"
                        + where + " GROUP BY x." + column + " ORDER BY total DESC",
                rs -> {
                    values.put(rs.getString("value"), rs.getLong("total"));
                }, params);
        return values;
    }

    private long count(String sql, Object[] params) {
        Long value = jdbc.queryForObject(sql, Long.class, params);
        return value == null ? 0 : value;
    }

    private static Filter filter(String term, String muscleGroup, String equipment,
                                 String difficulty, String category) {
        StringBuilder sql = new StringBuilder();
        List<Object> params = new ArrayList<>();
        if (term != null && !term.isBlank()) {
            sql.append(" AND (lower(x.name) LIKE ? OR lower(x.description) LIKE ?"
                    + " OR lower(x.tags) LIKE ?)");
            String like = "%" + term.trim().toLowerCase() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (muscleGroup != null && !muscleGroup.isBlank()) {
            sql.append(" AND x.muscle_group = ?");
            params.add(muscleGroup.trim().toUpperCase());
        }
        if (equipment != null && !equipment.isBlank()) {
            sql.append(" AND x.equipment = ?");
            params.add(equipment.trim().toUpperCase());
        }
        if (difficulty != null && !difficulty.isBlank()) {
            sql.append(" AND x.difficulty = ?");
            params.add(difficulty.trim().toUpperCase());
        }
        if (category != null && !category.isBlank()) {
            sql.append(" AND x.category = ?");
            params.add(category.trim().toUpperCase());
        }
        return new Filter(sql.toString(), params);
    }

    private record Filter(String sql, List<Object> params) {
    }
}
