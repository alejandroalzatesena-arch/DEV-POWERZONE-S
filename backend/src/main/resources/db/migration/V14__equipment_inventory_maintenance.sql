-- V14: inventario de equipos, mantenimiento y guias de maquina (Sprint 10)
-- Toda tabla con gym_id recibe RLS y FORCE RLS.

CREATE TABLE gym_equipment (
    id                    BIGSERIAL PRIMARY KEY,
    gym_id                BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    code                  VARCHAR(32) NOT NULL,
    qr_token              VARCHAR(64) NOT NULL,
    name                  VARCHAR(120) NOT NULL,
    type                  VARCHAR(32) NOT NULL,
    location              VARCHAR(120) NOT NULL,
    purchase_date         DATE,
    status                VARCHAR(28) NOT NULL DEFAULT 'OPERATIVE',
    next_maintenance_date DATE,
    notes                 TEXT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_gym_equipment_code UNIQUE (gym_id, code),
    CONSTRAINT uq_gym_equipment_qr_token UNIQUE (qr_token),
    CONSTRAINT ck_gym_equipment_type CHECK (type IN ('CARDIO','STRENGTH','FUNCTIONAL','FREE_WEIGHT','OTHER')),
    CONSTRAINT ck_gym_equipment_status CHECK (status IN ('OPERATIVE','MAINTENANCE','OUT_OF_SERVICE'))
);
CREATE INDEX idx_gym_equipment_filters ON gym_equipment (gym_id, status, type, location);
CREATE INDEX idx_gym_equipment_due ON gym_equipment (gym_id, next_maintenance_date)
    WHERE next_maintenance_date IS NOT NULL;

CREATE TABLE equipment_maintenance_logs (
    id               BIGSERIAL      PRIMARY KEY,
    gym_id           BIGINT         NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    equipment_id     BIGINT         NOT NULL REFERENCES gym_equipment (id) ON DELETE CASCADE,
    maintenance_date DATE           NOT NULL DEFAULT CURRENT_DATE,
    technician       VARCHAR(120)   NOT NULL,
    description      TEXT           NOT NULL,
    cost             NUMERIC(12, 2) NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_equipment_logs_cost CHECK (cost >= 0)
);
CREATE INDEX idx_equipment_logs_equipment
    ON equipment_maintenance_logs (gym_id, equipment_id, maintenance_date DESC, id DESC);

-- Guia de uso de la maquina (puente con la biblioteca de ejercicios, M03).
CREATE TABLE equipment_guides (
    id                   BIGSERIAL PRIMARY KEY,
    gym_id               BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    equipment_id         BIGINT      NOT NULL UNIQUE REFERENCES gym_equipment (id) ON DELETE CASCADE,
    instructions         TEXT        NOT NULL,
    settings_recommended TEXT,
    safety_tips          TEXT        NOT NULL,
    common_mistakes      TEXT,
    video_url            VARCHAR(500),
    status               VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_equipment_guides_status CHECK (status IN ('DRAFT','PUBLISHED'))
);

CREATE TABLE equipment_exercises (
    gym_id       BIGINT NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    equipment_id BIGINT NOT NULL REFERENCES gym_equipment (id) ON DELETE CASCADE,
    exercise_id  BIGINT NOT NULL REFERENCES exercises (id) ON DELETE CASCADE,
    PRIMARY KEY (gym_id, equipment_id, exercise_id)
);

DROP TRIGGER IF EXISTS trg_gym_equipment_updated_at ON gym_equipment;
CREATE TRIGGER trg_gym_equipment_updated_at
    BEFORE UPDATE ON gym_equipment
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

DROP TRIGGER IF EXISTS trg_equipment_guides_updated_at ON equipment_guides;
CREATE TRIGGER trg_equipment_guides_updated_at
    BEFORE UPDATE ON equipment_guides
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- RLS por tenant en todas las tablas nuevas.
DO $$
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'gym_equipment', 'equipment_maintenance_logs',
        'equipment_guides', 'equipment_exercises'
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
