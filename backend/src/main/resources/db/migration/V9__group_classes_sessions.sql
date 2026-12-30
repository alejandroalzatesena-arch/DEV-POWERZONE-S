-- V9: clases grupales y sesiones (Sprint 8 - Clases y Reservas)
-- PPP-47: gestion de clases grupales.
-- Modelo recomendado: sesiones concretas por fecha/hora (facilita reservas/cupos).
-- Toda tabla con gym_id recibe RLS y FORCE RLS (patron V4/V5/V8).

CREATE TABLE group_classes (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT       NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    trainer_id  BIGINT       REFERENCES users (id) ON DELETE SET NULL,
    location    VARCHAR(120),
    capacity    INTEGER      NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_group_classes_capacity CHECK (capacity > 0),
    CONSTRAINT ck_group_classes_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_group_classes_gym ON group_classes (gym_id, status);

CREATE TABLE class_sessions (
    id         BIGSERIAL PRIMARY KEY,
    gym_id     BIGINT       NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    class_id   BIGINT       NOT NULL REFERENCES group_classes (id) ON DELETE CASCADE,
    trainer_id BIGINT       REFERENCES users (id) ON DELETE SET NULL,
    starts_at  TIMESTAMPTZ  NOT NULL,
    ends_at    TIMESTAMPTZ  NOT NULL,
    capacity   INTEGER      NOT NULL,
    status     VARCHAR(20)  NOT NULL DEFAULT 'SCHEDULED',
    notes      VARCHAR(500),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_class_sessions_range CHECK (ends_at > starts_at),
    CONSTRAINT ck_class_sessions_capacity CHECK (capacity > 0),
    CONSTRAINT ck_class_sessions_status CHECK (status IN ('SCHEDULED', 'CANCELLED', 'COMPLETED'))
);

CREATE INDEX idx_class_sessions_gym_start ON class_sessions (gym_id, starts_at);
CREATE INDEX idx_class_sessions_class ON class_sessions (class_id, starts_at);
CREATE INDEX idx_class_sessions_trainer_start ON class_sessions (trainer_id, starts_at);

-- Triggers updated_at
DROP TRIGGER IF EXISTS trg_group_classes_updated_at ON group_classes;
CREATE TRIGGER trg_group_classes_updated_at
    BEFORE UPDATE ON group_classes
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();

DROP TRIGGER IF EXISTS trg_class_sessions_updated_at ON class_sessions;
CREATE TRIGGER trg_class_sessions_updated_at
    BEFORE UPDATE ON class_sessions
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();

-- RLS
ALTER TABLE group_classes ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_group_classes ON group_classes;
CREATE POLICY tenant_group_classes ON group_classes
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE class_sessions ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_class_sessions ON class_sessions;
CREATE POLICY tenant_class_sessions ON class_sessions
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE group_classes FORCE ROW LEVEL SECURITY;
ALTER TABLE class_sessions FORCE ROW LEVEL SECURITY;
