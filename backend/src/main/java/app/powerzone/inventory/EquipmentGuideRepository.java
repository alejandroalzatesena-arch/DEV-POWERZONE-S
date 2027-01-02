package app.powerzone.inventory;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class EquipmentGuideRepository {

    private static final RowMapper<EquipmentGuide> MAPPER = (rs, rowNum) -> new EquipmentGuide(
            rs.getLong("id"),
            rs.getLong("gym_id"),
            rs.getLong("equipment_id"),
            rs.getString("instructions"),
            rs.getString("settings_recommended"),
            rs.getString("safety_tips"),
            rs.getString("common_mistakes"),
            rs.getString("video_url"),
            rs.getString("status"),
            List.of(),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());

    private final JdbcTemplate jdbc;

    public EquipmentGuideRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<EquipmentGuide> findByEquipment(long gymId, long equipmentId) {
        Optional<EquipmentGuide> guide = jdbc.query("""
                SELECT id, gym_id, equipment_id, instructions, settings_recommended, safety_tips,
                       common_mistakes, video_url, status, created_at, updated_at
                  FROM equipment_guides
                 WHERE gym_id = ? AND equipment_id = ?
                """, MAPPER, gymId, equipmentId).stream().findFirst();
        return guide.map(g -> new EquipmentGuide(g.id(), g.gymId(), g.equipmentId(), g.instructions(),
                g.settingsRecommended(), g.safetyTips(), g.commonMistakes(), g.videoUrl(), g.status(),
                exerciseIds(gymId, equipmentId), g.createdAt(), g.updatedAt()));
    }

    public EquipmentGuide upsert(long gymId, long equipmentId, String instructions,
                                 String settingsRecommended, String safetyTips, String commonMistakes,
                                 String videoUrl, String status, List<Long> exerciseIds) {
        jdbc.update("""
                INSERT INTO equipment_guides
                    (gym_id, equipment_id, instructions, settings_recommended, safety_tips,
                     common_mistakes, video_url, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (equipment_id) DO UPDATE SET
                    instructions = EXCLUDED.instructions,
                    settings_recommended = EXCLUDED.settings_recommended,
                    safety_tips = EXCLUDED.safety_tips,
                    common_mistakes = EXCLUDED.common_mistakes,
                    video_url = EXCLUDED.video_url,
                    status = EXCLUDED.status
                """, gymId, equipmentId, instructions, settingsRecommended, safetyTips,
                commonMistakes, videoUrl, status);
        replaceExercises(gymId, equipmentId, exerciseIds);
        return findByEquipment(gymId, equipmentId).orElseThrow();
    }

    public List<Long> exerciseIds(long gymId, long equipmentId) {
        return jdbc.queryForList("""
                SELECT exercise_id FROM equipment_exercises
                 WHERE gym_id = ? AND equipment_id = ? ORDER BY exercise_id
                """, Long.class, gymId, equipmentId);
    }

    public List<Long> existingExerciseIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        String placeholders = ids.stream().map(i -> "?").reduce((a, b) -> a + "," + b).orElse("?");
        return jdbc.queryForList("SELECT id FROM exercises WHERE id IN (" + placeholders + ") AND active = TRUE",
                Long.class, ids.toArray());
    }

    private void replaceExercises(long gymId, long equipmentId, List<Long> exerciseIds) {
        jdbc.update("DELETE FROM equipment_exercises WHERE gym_id = ? AND equipment_id = ?", gymId, equipmentId);
        if (exerciseIds == null || exerciseIds.isEmpty()) return;
        List<Long> valid = existingExerciseIds(exerciseIds);
        if (valid.size() != new java.util.LinkedHashSet<>(exerciseIds).size()) {
            throw app.powerzone.common.ApiException.badRequest("EXERCISE_NOT_FOUND",
                    "Algunos ejercicios indicados no existen o estan inactivos.");
        }
        for (Long exerciseId : new java.util.LinkedHashSet<>(valid)) {
            jdbc.update("""
                    INSERT INTO equipment_exercises (gym_id, equipment_id, exercise_id)
                    VALUES (?, ?, ?) ON CONFLICT DO NOTHING
                    """, gymId, equipmentId, exerciseId);
        }
    }
}
