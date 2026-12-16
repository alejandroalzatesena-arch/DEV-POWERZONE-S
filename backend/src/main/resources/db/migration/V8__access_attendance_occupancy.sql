-- V8: control de acceso por QR, asistencia y aforo
-- Sprint 7 - cierre 2026-12-16
--
-- El control de acceso es 100 % QR: la tablet de recepcion escanea el codigo
-- dinamico que muestra la app del miembro. No hay integracion con torniquetes
-- ni hardware fisico.
--
-- Igual que V4/V5/V6/V7, toda tabla con gym_id recibe politica RLS y FORCE RLS.

-- ---------------------------------------------------------------------------
-- Dispositivos autorizados (tablets / celulares de recepcion)
-- ---------------------------------------------------------------------------

CREATE TABLE access_devices (
    id           BIGSERIAL PRIMARY KEY,
    gym_id       BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    name         VARCHAR(80) NOT NULL,
    code         VARCHAR(60) NOT NULL,
    active       BOOLEAN     NOT NULL DEFAULT TRUE,
    last_seen_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_access_devices_gym_code UNIQUE (gym_id, code)
);

CREATE INDEX idx_access_devices_gym ON access_devices (gym_id) WHERE active;

-- ---------------------------------------------------------------------------
-- Credencial de acceso por miembro
--
-- El QR es un token firmado que incluye el id de la credencial. Revocarla
-- invalida de inmediato todos los QR emitidos para ese miembro.
-- ---------------------------------------------------------------------------

CREATE TABLE access_credentials (
    id         BIGSERIAL PRIMARY KEY,
    gym_id     BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    active     BOOLEAN     NOT NULL DEFAULT TRUE,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_access_credentials_user UNIQUE (gym_id, user_id),
    CONSTRAINT ck_access_credentials_revoked
        CHECK ((active AND revoked_at IS NULL) OR (NOT active AND revoked_at IS NOT NULL))
);

CREATE INDEX idx_access_credentials_user ON access_credentials (user_id);

-- ---------------------------------------------------------------------------
-- Auditoria de cada intento de acceso (exitoso o fallido)
--
-- token_jti identifica el token usado. El indice unico parcial impide que un
-- mismo token se acepte dos veces (replay). Los intentos denegados no entran
-- en el indice para poder registrar el rechazo sin romper la unicidad.
-- ---------------------------------------------------------------------------

CREATE TABLE access_attempts (
    id            BIGSERIAL PRIMARY KEY,
    gym_id        BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id       BIGINT      REFERENCES users (id) ON DELETE SET NULL,
    device_id     BIGINT      REFERENCES access_devices (id) ON DELETE SET NULL,
    credential_id BIGINT      REFERENCES access_credentials (id) ON DELETE SET NULL,
    token_jti     VARCHAR(64),
    source        VARCHAR(10) NOT NULL DEFAULT 'QR',
    result        VARCHAR(10) NOT NULL,
    reason        VARCHAR(40),
    occurred_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_access_attempts_result CHECK (result IN ('ALLOW', 'DENY')),
    CONSTRAINT ck_access_attempts_source CHECK (source IN ('QR', 'MANUAL'))
);

CREATE INDEX idx_access_attempts_gym_time ON access_attempts (gym_id, occurred_at DESC);
CREATE INDEX idx_access_attempts_user_time ON access_attempts (user_id, occurred_at DESC);
CREATE UNIQUE INDEX uq_access_attempts_jti
    ON access_attempts (gym_id, token_jti)
    WHERE token_jti IS NOT NULL AND result = 'ALLOW';

-- ---------------------------------------------------------------------------
-- Sesiones de asistencia (entrada / salida)
--
-- El segundo escaneo cierra la sesion abierta. El indice unico parcial impide
-- mas de una sesion abierta por usuario.
-- ---------------------------------------------------------------------------

CREATE TABLE attendance_sessions (
    id                  BIGSERIAL PRIMARY KEY,
    gym_id              BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    user_id             BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    check_in_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    check_out_at        TIMESTAMPTZ,
    check_in_device_id  BIGINT      REFERENCES access_devices (id) ON DELETE SET NULL,
    check_out_device_id BIGINT      REFERENCES access_devices (id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_attendance_range
        CHECK (check_out_at IS NULL OR check_out_at > check_in_at)
);

CREATE UNIQUE INDEX uq_attendance_open_session
    ON attendance_sessions (user_id)
    WHERE check_out_at IS NULL;

CREATE INDEX idx_attendance_gym_time ON attendance_sessions (gym_id, check_in_at DESC);
CREATE INDEX idx_attendance_open_gym ON attendance_sessions (gym_id) WHERE check_out_at IS NULL;

-- ---------------------------------------------------------------------------
-- Triggers de updated_at
-- ---------------------------------------------------------------------------

DROP TRIGGER IF EXISTS trg_access_devices_updated_at ON access_devices;
CREATE TRIGGER trg_access_devices_updated_at
    BEFORE UPDATE ON access_devices
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();

DROP TRIGGER IF EXISTS trg_access_credentials_updated_at ON access_credentials;
CREATE TRIGGER trg_access_credentials_updated_at
    BEFORE UPDATE ON access_credentials
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();

DROP TRIGGER IF EXISTS trg_attendance_sessions_updated_at ON attendance_sessions;
CREATE TRIGGER trg_attendance_sessions_updated_at
    BEFORE UPDATE ON attendance_sessions
    FOR EACH ROW
    EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------------------------
-- RLS
-- ---------------------------------------------------------------------------

ALTER TABLE access_devices ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_access_devices ON access_devices;
CREATE POLICY tenant_access_devices ON access_devices
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE access_credentials ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_access_credentials ON access_credentials;
CREATE POLICY tenant_access_credentials ON access_credentials
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE access_attempts ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_access_attempts ON access_attempts;
CREATE POLICY tenant_access_attempts ON access_attempts
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE attendance_sessions ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_attendance_sessions ON attendance_sessions;
CREATE POLICY tenant_attendance_sessions ON attendance_sessions
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );

ALTER TABLE access_devices FORCE ROW LEVEL SECURITY;
ALTER TABLE access_credentials FORCE ROW LEVEL SECURITY;
ALTER TABLE access_attempts FORCE ROW LEVEL SECURITY;
ALTER TABLE attendance_sessions FORCE ROW LEVEL SECURITY;
