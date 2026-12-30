-- V10: reservas de clases grupales (Sprint 8 - PPP-48)
-- Toda tabla con gym_id recibe RLS y FORCE RLS.

CREATE TABLE class_bookings (
    id           BIGSERIAL PRIMARY KEY,
    gym_id       BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    session_id   BIGINT      NOT NULL REFERENCES class_sessions (id) ON DELETE CASCADE,
    user_id      BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status       VARCHAR(20) NOT NULL DEFAULT 'BOOKED',
    booked_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    cancelled_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_class_bookings_status CHECK (status IN ('BOOKED', 'CANCELLED'))
);

-- Una reserva activa por usuario y sesion.
CREATE UNIQUE INDEX uq_class_bookings_active
    ON class_bookings (session_id, user_id)
    WHERE status = 'BOOKED';

CREATE INDEX idx_class_bookings_gym_session ON class_bookings (gym_id, session_id);
CREATE INDEX idx_class_bookings_user_time ON class_bookings (user_id, booked_at DESC);

DROP TRIGGER IF EXISTS trg_class_bookings_updated_at ON class_bookings;
CREATE TRIGGER trg_class_bookings_updated_at
    BEFORE UPDATE ON class_bookings
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();

ALTER TABLE class_bookings ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_class_bookings ON class_bookings;
CREATE POLICY tenant_class_bookings ON class_bookings
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE class_bookings FORCE ROW LEVEL SECURITY;
