-- V7: peso corporal, objetivo nutricional y alimentos personalizados
-- Sprint 6/7 - cierre de avance 2026-12-02
--
-- Igual que V4/V5/V6, toda tabla con gym_id recibe politica RLS y FORCE RLS.

-- ---------------------------------------------------------------------------
-- Historial de peso corporal
-- ---------------------------------------------------------------------------

CREATE TABLE body_weight_entries (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT       NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id     BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    measured_on DATE         NOT NULL DEFAULT CURRENT_DATE,
    weight_kg   NUMERIC(5, 2) NOT NULL,
    notes       VARCHAR(200),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_weight_user_day UNIQUE (user_id, measured_on),
    CONSTRAINT ck_weight_positive CHECK (weight_kg > 0 AND weight_kg < 500)
);

CREATE INDEX idx_weight_user_date ON body_weight_entries (user_id, measured_on DESC);

-- ---------------------------------------------------------------------------
-- Objetivo diario de calorias y macros
-- ---------------------------------------------------------------------------

CREATE TABLE nutrition_targets (
    id         BIGSERIAL PRIMARY KEY,
    gym_id     BIGINT        NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id    BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    calories   INTEGER       NOT NULL,
    protein_g  NUMERIC(5, 1) NOT NULL DEFAULT 0,
    carbs_g    NUMERIC(5, 1) NOT NULL DEFAULT 0,
    fat_g      NUMERIC(5, 1) NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_target_user UNIQUE (user_id),
    CONSTRAINT ck_target_calories CHECK (calories > 0 AND calories < 20000),
    CONSTRAINT ck_target_macros CHECK (protein_g >= 0 AND carbs_g >= 0 AND fat_g >= 0)
);

-- ---------------------------------------------------------------------------
-- Alimentos personalizados creados por el usuario
-- ---------------------------------------------------------------------------

ALTER TABLE foods
    ADD COLUMN IF NOT EXISTS created_by BIGINT REFERENCES users (id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS custom BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_foods_created_by ON foods (created_by) WHERE custom;

-- ---------------------------------------------------------------------------
-- RLS
-- ---------------------------------------------------------------------------

ALTER TABLE body_weight_entries ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_body_weight_entries ON body_weight_entries;
CREATE POLICY tenant_body_weight_entries ON body_weight_entries
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE nutrition_targets ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_nutrition_targets ON nutrition_targets;
CREATE POLICY tenant_nutrition_targets ON nutrition_targets
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE body_weight_entries FORCE ROW LEVEL SECURITY;
ALTER TABLE nutrition_targets FORCE ROW LEVEL SECURITY;
