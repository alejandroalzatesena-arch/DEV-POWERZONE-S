-- V4: complemento multi-gimnasio (PPP-27)
-- Extiende gyms para administración/configuración y agrega aislamiento RLS.

ALTER TABLE gyms
    ADD COLUMN IF NOT EXISTS legal_name VARCHAR(160),
    ADD COLUMN IF NOT EXISTS email VARCHAR(160),
    ADD COLUMN IF NOT EXISTS phone VARCHAR(40),
    ADD COLUMN IF NOT EXISTS address VARCHAR(240),
    ADD COLUMN IF NOT EXISTS city VARCHAR(120),
    ADD COLUMN IF NOT EXISTS country VARCHAR(80) NOT NULL DEFAULT 'CO',
    ADD COLUMN IF NOT EXISTS logo_url VARCHAR(500),
    ADD COLUMN IF NOT EXISTS primary_color VARCHAR(20) NOT NULL DEFAULT '#E53935',
    ADD COLUMN IF NOT EXISTS accent_color VARCHAR(20) NOT NULL DEFAULT '#111827',
    ADD COLUMN IF NOT EXISTS opening_time TIME NOT NULL DEFAULT '05:00',
    ADD COLUMN IF NOT EXISTS closing_time TIME NOT NULL DEFAULT '22:00',
    ADD COLUMN IF NOT EXISTS max_capacity INTEGER NOT NULL DEFAULT 200,
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT now();

UPDATE gyms
   SET legal_name = COALESCE(legal_name, name),
       city = COALESCE(city, 'Medellin'),
       country = COALESCE(country, 'CO')
 WHERE slug = 'powerzone-centro';

DROP TRIGGER IF EXISTS trg_gyms_updated_at ON gyms;
CREATE TRIGGER trg_gyms_updated_at
    BEFORE UPDATE ON gyms
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();

-- Aislamiento por fila (segunda capa). La app fija app.current_gym_id por conexión.
-- Si no hay tenant configurado (migraciones/bootstrap), se permite el acceso.

ALTER TABLE users ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_users ON users;
CREATE POLICY tenant_users ON users
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE routines ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_routines ON routines;
CREATE POLICY tenant_routines ON routines
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE membership_plans ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_membership_plans ON membership_plans;
CREATE POLICY tenant_membership_plans ON membership_plans
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE gym_payment_methods ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_gym_payment_methods ON gym_payment_methods;
CREATE POLICY tenant_gym_payment_methods ON gym_payment_methods
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE payments ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_payments ON payments;
CREATE POLICY tenant_payments ON payments
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE memberships ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_memberships ON memberships;
CREATE POLICY tenant_memberships ON memberships
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE payment_events ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_payment_events ON payment_events;
CREATE POLICY tenant_payment_events ON payment_events
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM payments p
             WHERE p.id = payment_events.payment_id
               AND p.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
        OR payment_events.payment_id IS NULL
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR payment_events.payment_id IS NULL
        OR EXISTS (
            SELECT 1 FROM payments p
             WHERE p.id = payment_events.payment_id
               AND p.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    );

ALTER TABLE payment_receipts ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_payment_receipts ON payment_receipts;
CREATE POLICY tenant_payment_receipts ON payment_receipts
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM payments p
             WHERE p.id = payment_receipts.payment_id
               AND p.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM payments p
             WHERE p.id = payment_receipts.payment_id
               AND p.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    );

-- Tablas hijas sin gym_id: aislamiento por la entidad padre.

ALTER TABLE routine_days ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_routine_days ON routine_days;
CREATE POLICY tenant_routine_days ON routine_days
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM routines r
             WHERE r.id = routine_days.routine_id
               AND r.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM routines r
             WHERE r.id = routine_days.routine_id
               AND r.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    );

ALTER TABLE routine_exercises ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_routine_exercises ON routine_exercises;
CREATE POLICY tenant_routine_exercises ON routine_exercises
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1
              FROM routine_days rd
              JOIN routines r ON r.id = rd.routine_id
             WHERE rd.id = routine_exercises.routine_day_id
               AND r.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1
              FROM routine_days rd
              JOIN routines r ON r.id = rd.routine_id
             WHERE rd.id = routine_exercises.routine_day_id
               AND r.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    );

ALTER TABLE exercise_progress ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_exercise_progress ON exercise_progress;
CREATE POLICY tenant_exercise_progress ON exercise_progress
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM users u
             WHERE u.id = exercise_progress.user_id
               AND u.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM users u
             WHERE u.id = exercise_progress.user_id
               AND u.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    );

ALTER TABLE refresh_tokens ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_refresh_tokens ON refresh_tokens;
CREATE POLICY tenant_refresh_tokens ON refresh_tokens
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM users u
             WHERE u.id = refresh_tokens.user_id
               AND u.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM users u
             WHERE u.id = refresh_tokens.user_id
               AND u.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    );

ALTER TABLE password_reset_tokens ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_password_reset_tokens ON password_reset_tokens;
CREATE POLICY tenant_password_reset_tokens ON password_reset_tokens
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM users u
             WHERE u.id = password_reset_tokens.user_id
               AND u.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR EXISTS (
            SELECT 1 FROM users u
             WHERE u.id = password_reset_tokens.user_id
               AND u.gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
        )
    );
