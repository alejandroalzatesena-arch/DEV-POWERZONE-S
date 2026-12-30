-- V11: politica de cancelacion, lista de espera y notificaciones internas de clases (Sprint 8 - PPP-49)
-- Toda tabla con gym_id recibe RLS y FORCE RLS.

ALTER TABLE gyms ADD COLUMN class_cancellation_hours INT NOT NULL DEFAULT 2;
ALTER TABLE class_bookings ADD COLUMN cancellation_reason VARCHAR(160);
ALTER TABLE class_bookings ADD COLUMN cancelled_by BIGINT REFERENCES users (id);
ALTER TABLE class_bookings ADD COLUMN booking_origin VARCHAR(20) NOT NULL DEFAULT 'DIRECT';

ALTER TABLE class_bookings
    ADD CONSTRAINT ck_class_bookings_origin CHECK (booking_origin IN ('DIRECT', 'WAITLIST'));

CREATE TABLE class_waitlist (
    id                 BIGSERIAL PRIMARY KEY,
    gym_id             BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    session_id         BIGINT      NOT NULL REFERENCES class_sessions (id) ON DELETE CASCADE,
    user_id            BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status             VARCHAR(20) NOT NULL DEFAULT 'WAITING',
    joined_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    assigned_at        TIMESTAMPTZ,
    assigned_booking_id BIGINT     REFERENCES class_bookings (id),
    left_at            TIMESTAMPTZ,
    expired_at         TIMESTAMPTZ,
    reason             VARCHAR(200),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_class_waitlist_status CHECK (status IN ('WAITING', 'ASSIGNED', 'LEFT', 'EXPIRED'))
);

-- Un usuario solo puede estar una vez en espera activa por sesion.
CREATE UNIQUE INDEX uq_class_waitlist_active
    ON class_waitlist (session_id, user_id)
    WHERE status = 'WAITING';

CREATE INDEX idx_class_waitlist_fifo
    ON class_waitlist (gym_id, session_id, status, joined_at, id);

CREATE INDEX idx_class_waitlist_user
    ON class_waitlist (gym_id, user_id, joined_at DESC);

DROP TRIGGER IF EXISTS trg_class_waitlist_updated_at ON class_waitlist;
CREATE TRIGGER trg_class_waitlist_updated_at
    BEFORE UPDATE ON class_waitlist
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();

CREATE TABLE class_notifications (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type        VARCHAR(40) NOT NULL,
    session_id  BIGINT      REFERENCES class_sessions (id) ON DELETE CASCADE,
    booking_id  BIGINT      REFERENCES class_bookings (id) ON DELETE SET NULL,
    title       VARCHAR(160) NOT NULL,
    message     TEXT        NOT NULL,
    read_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_class_notifications_dedup UNIQUE (gym_id, user_id, session_id, type)
);

CREATE INDEX idx_class_notifications_user
    ON class_notifications (gym_id, user_id, created_at DESC);

ALTER TABLE class_waitlist ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_class_waitlist ON class_waitlist;
CREATE POLICY tenant_class_waitlist ON class_waitlist
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );
ALTER TABLE class_waitlist FORCE ROW LEVEL SECURITY;

ALTER TABLE class_notifications ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_class_notifications ON class_notifications;
CREATE POLICY tenant_class_notifications ON class_notifications
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );
ALTER TABLE class_notifications FORCE ROW LEVEL SECURITY;
