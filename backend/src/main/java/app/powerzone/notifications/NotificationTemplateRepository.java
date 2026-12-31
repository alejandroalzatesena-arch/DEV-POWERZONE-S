package app.powerzone.notifications;

import app.powerzone.notifications.dto.NotificationDtos.TemplateRequest;
import app.powerzone.notifications.dto.NotificationDtos.TemplateResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationTemplateRepository {

    private static final RowMapper<TemplateResponse> MAPPER = (rs, rowNum) -> new TemplateResponse(
            rs.getLong("id"), rs.getString("code"), rs.getString("kind"),
            rs.getString("title"), rs.getString("body"), rs.getBoolean("active"));

    /** Plantillas base para sedes creadas despues de la migracion V13. */
    private static final List<String[]> DEFAULT_TEMPLATES = List.of(
            new String[] {"BOOKING_CONFIRMED", "NOTIFICATION", "Reserva confirmada", "Tu reserva para {class} el {when} fue confirmada."},
            new String[] {"BOOKING_REMINDER", "NOTIFICATION", "Recordatorio de clase", "Tu clase {class} comienza en {hours} horas."},
            new String[] {"CLASS_UPDATED", "NOTIFICATION", "Cambio en tu clase", "La sesion {class} fue modificada por el personal."},
            new String[] {"CLASS_CANCELLED", "NOTIFICATION", "Clase cancelada", "La sesion {class} fue cancelada por el personal."},
            new String[] {"SPOT_ASSIGNED", "NOTIFICATION", "Cupo asignado", "Se libero un cupo y fuiste inscrito automaticamente en {class}."},
            new String[] {"WAITLIST_EXPIRED", "NOTIFICATION", "Lista de espera cerrada", "Tu lugar en espera para {class} se cerro."},
            new String[] {"INTERNAL_MESSAGE", "NOTIFICATION", "Mensaje de {gym}", "Tienes un mensaje nuevo: {title}"},
            new String[] {"ANNOUNCEMENT", "MESSAGE", "Aviso para la sede", "Estimado miembro: {body}"},
            new String[] {"CLASS_CHANGE", "MESSAGE", "Cambio de horario", "Se actualizo la programacion de clases de {gym}."});

    private final JdbcTemplate jdbc;

    public NotificationTemplateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Garantiza que cada sede tenga las plantillas base sin depender de cuando fue creada. */
    public void ensureSeeded(long gymId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification_templates WHERE gym_id = ?", Integer.class, gymId);
        if (count != null && count > 0) {
            return;
        }
        for (String[] template : DEFAULT_TEMPLATES) {
            jdbc.update("""
                    INSERT INTO notification_templates (gym_id, code, kind, title, body)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (gym_id, code, kind) DO NOTHING
                    """, gymId, template[0], template[1], template[2], template[3]);
        }
    }

    public List<TemplateResponse> findByGym(long gymId, String kind) {
        ensureSeeded(gymId);
        if (kind == null || kind.isBlank()) {
            return jdbc.query("""
                    SELECT id, code, kind, title, body, active FROM notification_templates
                     WHERE gym_id = ? ORDER BY kind, code
                    """, MAPPER, gymId);
        }
        return jdbc.query("""
                SELECT id, code, kind, title, body, active FROM notification_templates
                 WHERE gym_id = ? AND kind = ? ORDER BY code
                """, MAPPER, gymId, kind);
    }

    public Optional<TemplateResponse> findByCode(long gymId, String code, String kind) {
        ensureSeeded(gymId);
        return jdbc.query("""
                SELECT id, code, kind, title, body, active FROM notification_templates
                 WHERE gym_id = ? AND code = ? AND kind = ?
                """, MAPPER, gymId, code, kind).stream().findFirst();
    }

    public TemplateResponse upsert(long gymId, TemplateRequest request, boolean active) {
        jdbc.update("""
                INSERT INTO notification_templates (gym_id, code, kind, title, body, active)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (gym_id, code, kind)
                DO UPDATE SET title = EXCLUDED.title, body = EXCLUDED.body,
                              active = EXCLUDED.active, updated_at = now()
                """, gymId, request.code(), request.kind(), request.title(), request.body(), active);
        return findByCode(gymId, request.code(), request.kind())
                .orElseThrow(() -> new IllegalStateException("No se pudo guardar la plantilla"));
    }
}
