-- V13: centro de notificaciones, preferencias, push, recordatorios y mensajeria interna (Sprint 9)
-- Toda tabla con gym_id recibe RLS y FORCE RLS.

ALTER TABLE gyms ADD COLUMN reminder_enabled BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE gyms ADD COLUMN reminder_hours_before INT[] NOT NULL DEFAULT ARRAY[24, 1];

CREATE TABLE notification_preferences (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    event_type  VARCHAR(48) NOT NULL,
    channel     VARCHAR(16) NOT NULL,
    enabled     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_notification_preferences UNIQUE (gym_id, user_id, event_type, channel),
    CONSTRAINT ck_notification_preferences_channel CHECK (channel IN ('IN_APP', 'PUSH', 'EMAIL'))
);

CREATE TABLE app_notifications (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    event_type  VARCHAR(48) NOT NULL,
    category    VARCHAR(24) NOT NULL DEFAULT 'GENERAL',
    title       VARCHAR(160) NOT NULL,
    body        TEXT        NOT NULL,
    link        VARCHAR(255),
    dedup_key   VARCHAR(160),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    read_at     TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_app_notifications_dedup
    ON app_notifications (gym_id, user_id, dedup_key)
    WHERE dedup_key IS NOT NULL;
CREATE INDEX idx_app_notifications_user ON app_notifications (gym_id, user_id, created_at DESC, id DESC);
CREATE INDEX idx_app_notifications_unread ON app_notifications (gym_id, user_id) WHERE read_at IS NULL;

CREATE TABLE push_subscriptions (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    endpoint    TEXT        NOT NULL,
    p256dh      TEXT        NOT NULL,
    auth        TEXT        NOT NULL,
    user_agent  VARCHAR(255),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_used_at TIMESTAMPTZ,
    CONSTRAINT uq_push_subscriptions UNIQUE (gym_id, user_id, endpoint)
);
CREATE INDEX idx_push_subscriptions_user ON push_subscriptions (gym_id, user_id);

CREATE TABLE notification_deliveries (
    id              BIGSERIAL PRIMARY KEY,
    gym_id          BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    notification_id BIGINT      NOT NULL REFERENCES app_notifications (id) ON DELETE CASCADE,
    user_id         BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    channel         VARCHAR(16) NOT NULL,
    status          VARCHAR(28) NOT NULL,
    detail          VARCHAR(255),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_notification_deliveries_channel CHECK (channel IN ('IN_APP', 'PUSH', 'EMAIL')),
    CONSTRAINT ck_notification_deliveries_status CHECK (status IN (
        'SENT', 'DELIVERED', 'SKIPPED_DISABLED', 'SKIPPED_NO_SUBSCRIPTION',
        'SKIPPED_NO_EMAIL', 'FAILED'))
);
CREATE INDEX idx_notification_deliveries_gym ON notification_deliveries (gym_id, created_at DESC);

CREATE TABLE scheduled_notifications (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    session_id  BIGINT      REFERENCES class_sessions (id) ON DELETE CASCADE,
    booking_id  BIGINT      REFERENCES class_bookings (id) ON DELETE CASCADE,
    event_type  VARCHAR(48) NOT NULL,
    send_at     TIMESTAMPTZ NOT NULL,
    status      VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    dedup_key   VARCHAR(160) NOT NULL,
    sent_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_scheduled_notifications_dedup UNIQUE (gym_id, dedup_key),
    CONSTRAINT ck_scheduled_notifications_status CHECK (status IN ('PENDING', 'SENT', 'CANCELLED'))
);
CREATE INDEX idx_scheduled_notifications_due ON scheduled_notifications (status, send_at) WHERE status = 'PENDING';

CREATE TABLE notification_templates (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    code        VARCHAR(60) NOT NULL,
    kind        VARCHAR(16) NOT NULL,
    title       VARCHAR(160) NOT NULL,
    body        TEXT        NOT NULL,
    active      BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_notification_templates UNIQUE (gym_id, code, kind),
    CONSTRAINT ck_notification_templates_kind CHECK (kind IN ('NOTIFICATION', 'MESSAGE'))
);

CREATE TABLE internal_messages (
    id              BIGSERIAL PRIMARY KEY,
    gym_id          BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    sender_id       BIGINT      NOT NULL REFERENCES users (id),
    audience_type   VARCHAR(16) NOT NULL,
    target_role     VARCHAR(24),
    title           VARCHAR(160) NOT NULL,
    body            TEXT        NOT NULL,
    attachment_url  TEXT,
    link            VARCHAR(255),
    template_code   VARCHAR(60),
    sent_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_internal_messages_audience CHECK (audience_type IN ('INDIVIDUAL', 'ROLE', 'GROUP', 'ALL'))
);
CREATE INDEX idx_internal_messages_gym ON internal_messages (gym_id, sent_at DESC);

CREATE TABLE internal_message_recipients (
    id            BIGSERIAL PRIMARY KEY,
    gym_id        BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    message_id    BIGINT      NOT NULL REFERENCES internal_messages (id) ON DELETE CASCADE,
    user_id       BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    read_at       TIMESTAMPTZ,
    ack_at        TIMESTAMPTZ,
    delivered_at  TIMESTAMPTZ,
    CONSTRAINT uq_internal_message_recipients UNIQUE (gym_id, message_id, user_id)
);
CREATE INDEX idx_internal_message_recipients_user ON internal_message_recipients (gym_id, user_id, read_at);

DROP TRIGGER IF EXISTS trg_notification_preferences_updated_at ON notification_preferences;
CREATE TRIGGER trg_notification_preferences_updated_at
    BEFORE UPDATE ON notification_preferences
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

DROP TRIGGER IF EXISTS trg_notification_templates_updated_at ON notification_templates;
CREATE TRIGGER trg_notification_templates_updated_at
    BEFORE UPDATE ON notification_templates
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Plantillas reutilizables por sede (PPP-130 / PPP-141).
INSERT INTO notification_templates (gym_id, code, kind, title, body)
SELECT g.id, t.code, t.kind, t.title, t.body
  FROM gyms g
 CROSS JOIN (VALUES
    ('BOOKING_CONFIRMED', 'NOTIFICATION', 'Reserva confirmada', 'Tu reserva para {class} el {when} fue confirmada.'),
    ('BOOKING_REMINDER', 'NOTIFICATION', 'Recordatorio de clase', 'Tu clase {class} comienza en {hours} horas.'),
    ('CLASS_UPDATED', 'NOTIFICATION', 'Cambio en tu clase', 'La sesion {class} fue modificada por el personal.'),
    ('CLASS_CANCELLED', 'NOTIFICATION', 'Clase cancelada', 'La sesion {class} fue cancelada por el personal.'),
    ('SPOT_ASSIGNED', 'NOTIFICATION', 'Cupo asignado', 'Se libero un cupo y fuiste inscrito automaticamente en {class}.'),
    ('WAITLIST_EXPIRED', 'NOTIFICATION', 'Lista de espera cerrada', 'Tu lugar en espera para {class} se cerro.'),
    ('INTERNAL_MESSAGE', 'NOTIFICATION', 'Mensaje de {gym}', 'Tienes un mensaje nuevo: {title}'),
    ('ANNOUNCEMENT', 'MESSAGE', 'Aviso para la sede', 'Estimado miembro: {body}'),
    ('CLASS_CHANGE', 'MESSAGE', 'Cambio de horario', 'Se actualizo la programacion de clases de {gym}.')
 ) AS t(code, kind, title, body)
 ON CONFLICT (gym_id, code, kind) DO NOTHING;

-- RLS por tenant en todas las tablas nuevas.
DO $$
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'notification_preferences', 'app_notifications', 'push_subscriptions',
        'notification_deliveries', 'scheduled_notifications', 'notification_templates',
        'internal_messages', 'internal_message_recipients'
    ] LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', tbl);
        EXECUTE format('DROP POLICY IF EXISTS tenant_%I ON %I', tbl, tbl);
        EXECUTE format($p$
            CREATE POLICY tenant_%1$I ON %1$I
                USING (
                    NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
                    OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
                )
                WITH CHECK (
                    NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
                    OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
                )
        $p$, tbl);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', tbl);
    END LOOP;
END $$;
