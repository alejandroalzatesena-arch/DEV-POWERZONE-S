-- V12: modo offline con sincronizacion posterior de intentos de acceso (Sprint 8 - PPP-242)
-- Toda tabla con gym_id recibe RLS y FORCE RLS.

ALTER TABLE access_attempts ADD COLUMN offline_at TIMESTAMPTZ;
ALTER TABLE access_attempts DROP CONSTRAINT ck_access_attempts_source;
ALTER TABLE access_attempts
    ADD CONSTRAINT ck_access_attempts_source CHECK (source IN ('QR', 'MANUAL', 'OFFLINE'));

CREATE INDEX idx_access_attempts_offline ON access_attempts (gym_id, offline_at DESC)
    WHERE source = 'OFFLINE';

-- Registro de idempotencia de cada intento capturado sin conexion.
-- client_id es generado por el dispositivo y permite reintentar la sincronizacion
-- sin duplicar la validacion ni la auditoria.
CREATE TABLE offline_access_sync_items (
    id          BIGSERIAL PRIMARY KEY,
    gym_id      BIGINT      NOT NULL REFERENCES gyms (id) ON DELETE CASCADE,
    client_id   VARCHAR(64) NOT NULL,
    user_id     BIGINT      REFERENCES users (id) ON DELETE SET NULL,
    token_jti   VARCHAR(64),
    result      VARCHAR(10) NOT NULL,
    reason      VARCHAR(40),
    synced_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_offline_access_sync_client UNIQUE (gym_id, client_id),
    CONSTRAINT ck_offline_access_sync_result CHECK (result IN ('ALLOW', 'DENY'))
);

CREATE INDEX idx_offline_access_sync_gym ON offline_access_sync_items (gym_id, synced_at DESC);

ALTER TABLE offline_access_sync_items ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS tenant_offline_access_sync_items ON offline_access_sync_items;
CREATE POLICY tenant_offline_access_sync_items ON offline_access_sync_items
    USING (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    )
    WITH CHECK (
        NULLIF(current_setting('app.current_gym_id', true), '') IS NULL
        OR gym_id = NULLIF(current_setting('app.current_gym_id', true), '')::BIGINT
    );
ALTER TABLE offline_access_sync_items FORCE ROW LEVEL SECURITY;
