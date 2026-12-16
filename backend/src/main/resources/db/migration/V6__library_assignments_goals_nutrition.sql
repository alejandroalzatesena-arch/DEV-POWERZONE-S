-- V6: biblioteca y guias, asignacion de rutinas, metas/logros y nutricion
-- Sprint 5/6/7 - cierre de avance 2026-12-02
--
-- Mantiene el aislamiento multi-gimnasio: las tablas con gym_id reciben una
-- politica RLS igual que las tablas de V4. `exercises`, `exercise_guides` y
-- `foods` son catalogos globales compartidos por todos los gimnasios.

-- ---------------------------------------------------------------------------
-- Biblioteca de ejercicios: categoria y etiquetas para el buscador
-- ---------------------------------------------------------------------------

ALTER TABLE exercises
    ADD COLUMN IF NOT EXISTS category VARCHAR(40) NOT NULL DEFAULT 'STRENGTH',
    ADD COLUMN IF NOT EXISTS tags VARCHAR(200);

UPDATE exercises
   SET category = CASE muscle_group
                      WHEN 'CARDIO' THEN 'CARDIO'
                      WHEN 'FULL_BODY' THEN 'FUNCTIONAL'
                      WHEN 'CORE' THEN 'CORE'
                      ELSE 'STRENGTH'
                  END
 WHERE category = 'STRENGTH';

UPDATE exercises
   SET tags = lower(muscle_group) || ',' || lower(equipment)
 WHERE tags IS NULL;

CREATE INDEX IF NOT EXISTS idx_exercises_category ON exercises (category);

-- ---------------------------------------------------------------------------
-- Guias multimedia
-- ---------------------------------------------------------------------------

CREATE TABLE exercise_guides (
    exercise_id      BIGINT       PRIMARY KEY REFERENCES exercises (id) ON DELETE CASCADE,
    overview         VARCHAR(600) NOT NULL,
    instructions     TEXT         NOT NULL,
    common_mistakes  VARCHAR(600),
    video_url        VARCHAR(500),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

INSERT INTO exercise_guides (exercise_id, overview, instructions, common_mistakes)
SELECT id,
       COALESCE(description, name),
       '1. Ajusta el peso y la posicion inicial.' || chr(10) ||
       '2. Ejecuta el movimiento de forma controlada.' || chr(10) ||
       '3. Respira y completa las series sin perder la tecnica.',
       'Evita cargas excesivas, rangos incompletos y balanceo del tronco.'
  FROM exercises
ON CONFLICT (exercise_id) DO NOTHING;

-- ---------------------------------------------------------------------------
-- Asignacion de rutinas a miembros
-- ---------------------------------------------------------------------------

CREATE TABLE routine_assignments (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    routine_id  BIGINT      NOT NULL REFERENCES routines (id) ON DELETE CASCADE,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    assigned_by BIGINT      REFERENCES users (id) ON DELETE SET NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    notes       VARCHAR(300),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_assignments_status CHECK (status IN ('ACTIVE', 'REPLACED', 'REMOVED'))
);

CREATE INDEX idx_assignments_gym ON routine_assignments (gym_id, created_at DESC);
CREATE INDEX idx_assignments_user ON routine_assignments (user_id, created_at DESC);
CREATE UNIQUE INDEX uq_assignments_active
    ON routine_assignments (routine_id, user_id)
    WHERE status = 'ACTIVE';

-- ---------------------------------------------------------------------------
-- Metas y logros
-- ---------------------------------------------------------------------------

CREATE TABLE goals (
    id           BIGSERIAL PRIMARY KEY,
    gym_id       BIGINT        NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id      BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title        VARCHAR(120)  NOT NULL,
    metric       VARCHAR(30)   NOT NULL,
    exercise_id  BIGINT        REFERENCES exercises (id),
    target_value NUMERIC(8, 2) NOT NULL,
    unit         VARCHAR(20)   NOT NULL,
    due_date     DATE,
    status       VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_goals_metric CHECK (metric IN (
        'BODY_WEIGHT', 'SESSIONS', 'EXERCISE_WEIGHT')),
    CONSTRAINT ck_goals_status CHECK (status IN ('ACTIVE', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_goals_target CHECK (target_value > 0)
);

CREATE INDEX idx_goals_user ON goals (user_id, created_at DESC);

-- ---------------------------------------------------------------------------
-- Nutricion: alimentos, comidas y macros
-- ---------------------------------------------------------------------------

CREATE TABLE foods (
    id        BIGSERIAL PRIMARY KEY,
    name      VARCHAR(120) NOT NULL,
    category  VARCHAR(40)  NOT NULL DEFAULT 'GENERAL',
    serving   VARCHAR(40)  NOT NULL DEFAULT '100 g',
    calories  SMALLINT     NOT NULL,
    protein_g NUMERIC(5, 1) NOT NULL DEFAULT 0,
    carbs_g   NUMERIC(5, 1) NOT NULL DEFAULT 0,
    fat_g     NUMERIC(5, 1) NOT NULL DEFAULT 0,
    active    BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_foods_name UNIQUE (name),
    CONSTRAINT ck_foods_calories CHECK (calories >= 0),
    CONSTRAINT ck_foods_macros CHECK (protein_g >= 0 AND carbs_g >= 0 AND fat_g >= 0)
);

CREATE INDEX idx_foods_category ON foods (category) WHERE active;

INSERT INTO foods (name, category, serving, calories, protein_g, carbs_g, fat_g) VALUES
    ('Pechuga de pollo',      'PROTEIN',  '100 g', 165, 31.0,  0.0,  3.6),
    ('Huevo entero',          'PROTEIN',  '1 unidad', 78, 6.3,  0.6,  5.3),
    ('Atun en agua',          'PROTEIN',  '100 g', 116, 25.5,  0.0,  0.8),
    ('Arroz blanco cocido',   'CARB',     '100 g', 130, 2.7, 28.2,  0.3),
    ('Avena en hojuelas',     'CARB',     '100 g', 389, 16.9, 66.3,  6.9),
    ('Platano',               'FRUIT',    '1 unidad', 105, 1.3, 27.0,  0.4),
    ('Aguacate',              'FAT',      '100 g', 160, 2.0,  8.5, 14.7),
    ('Almendra',              'FAT',      '30 g', 174, 6.4,  6.1, 15.0),
    ('Brocoli',               'VEGETABLE','100 g', 34, 2.8,  6.6,  0.4),
    ('Yogur griego natural',  'DAIRY',    '100 g', 59, 10.0, 3.6,  0.4),
    ('Leche descremada',      'DAIRY',    '200 ml', 66, 6.8, 9.6,  0.2),
    ('Proteina whey',         'SUPPLEMENT','30 g', 120, 24.0, 3.0,  1.5);

CREATE TABLE meal_entries (
    id         BIGSERIAL PRIMARY KEY,
    gym_id     BIGINT       NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    entry_date DATE         NOT NULL DEFAULT CURRENT_DATE,
    meal_type  VARCHAR(20)  NOT NULL,
    food_id    BIGINT       NOT NULL REFERENCES foods (id),
    quantity   NUMERIC(5, 2) NOT NULL DEFAULT 1,
    notes      VARCHAR(200),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_meals_type CHECK (meal_type IN (
        'BREAKFAST', 'LUNCH', 'DINNER', 'SNACK')),
    CONSTRAINT ck_meals_quantity CHECK (quantity > 0 AND quantity <= 20)
);

CREATE INDEX idx_meals_user_date ON meal_entries (user_id, entry_date DESC);

-- ---------------------------------------------------------------------------
-- RLS para las tablas nuevas con gym_id
-- ---------------------------------------------------------------------------

ALTER TABLE routine_assignments ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_routine_assignments ON routine_assignments;
CREATE POLICY tenant_routine_assignments ON routine_assignments
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE goals ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_goals ON goals;
CREATE POLICY tenant_goals ON goals
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE meal_entries ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_meal_entries ON meal_entries;
CREATE POLICY tenant_meal_entries ON meal_entries
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE routine_assignments FORCE ROW LEVEL SECURITY;
ALTER TABLE goals FORCE ROW LEVEL SECURITY;
ALTER TABLE meal_entries FORCE ROW LEVEL SECURITY;

CREATE TRIGGER trg_assignments_updated_at
    BEFORE UPDATE ON routine_assignments
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_goals_updated_at
    BEFORE UPDATE ON goals
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();
