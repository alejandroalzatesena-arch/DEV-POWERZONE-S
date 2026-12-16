-- V5: refuerza el aislamiento por fila (PPP-27).
--
-- V4 habilito RLS, pero en PostgreSQL el dueno de una tabla sigue ignorando las
-- politicas salvo que se use FORCE ROW LEVEL SECURITY. Esto protege entornos
-- donde la app se conecta con el mismo rol que creo las tablas.
--
-- Requisitos de despliegue:
--   * El usuario de la aplicacion NO debe ser superusuario ni tener BYPASSRLS.
--   * Flyway puede seguir ejecutando migraciones: las politicas permiten acceso
--     cuando app.current_gym_id esta vacia (bootstrap, login y webhooks).
--   * El usuario de la aplicacion si fija app.current_gym_id por conexion a
--     traves de TenantDataSourcePostProcessor.

ALTER TABLE users FORCE ROW LEVEL SECURITY;
ALTER TABLE routines FORCE ROW LEVEL SECURITY;
ALTER TABLE membership_plans FORCE ROW LEVEL SECURITY;
ALTER TABLE gym_payment_methods FORCE ROW LEVEL SECURITY;
ALTER TABLE payments FORCE ROW LEVEL SECURITY;
ALTER TABLE memberships FORCE ROW LEVEL SECURITY;
ALTER TABLE payment_events FORCE ROW LEVEL SECURITY;
ALTER TABLE payment_receipts FORCE ROW LEVEL SECURITY;
ALTER TABLE routine_days FORCE ROW LEVEL SECURITY;
ALTER TABLE routine_exercises FORCE ROW LEVEL SECURITY;
ALTER TABLE exercise_progress FORCE ROW LEVEL SECURITY;
ALTER TABLE refresh_tokens FORCE ROW LEVEL SECURITY;
ALTER TABLE password_reset_tokens FORCE ROW LEVEL SECURITY;
