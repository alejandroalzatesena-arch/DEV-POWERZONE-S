# Mapeo de Sprints - PowerZone

Fuente de verdad: Jira **PPP - PowerZone Project Planing** y Notion
"Plan de desarrollo y gobierno de Jira".

Fecha de corte de avance: **4 de diciembre de 2026** (Sprint 7 en curso).

Último corte del año: **16 de diciembre de 2026** (cierre del Sprint 7, `v0.9.0`).

Entrega final planificada: **31 de marzo de 2027** (Sprint 12).

## Estado del tablero en Jira (2026-12-04)

- **Sprint 7** esta **activo** en Jira (`2026-11-30T10:00Z -> 2026-12-17T04:59Z`) y cierra el 16 de diciembre de 2026.
- **Sprint 5** tenia fechas erroneas (`2027-01-29 -> 2027-02-13`); quedaron corregidas a `2026-11-16 -> 2026-11-23`.
- Los sprints 0 a 6 siguen en estado `future` en Jira aunque este documento los marca como cerrados: el trabajo se ejecuto, pero el tablero nunca se inicio. No se cerraron en masa porque el cierre es irreversible y reubica subtareas abiertas.
- Se cerraron 28 subtareas duplicadas y se marcaron 9 canonicos entregados. Detalle en `docs/JIRA-SUBTASK-AUDIT.md`.
- **Reconciliacion historica (2026-12-04):** de las 79 subtareas abiertas de S1-S6, **63 se cerraron con codigo y pruebas** y **16 siguen abiertas**. Total S1-S6: **169/185 Done**. Detalle por issue en `docs/JIRA-HISTORICAL-AUDIT.md`.
- Las 16 abiertas estan en S1 (PPP-59, 258), S2 (PPP-279, 282), S3 (PPP-71, 74), S5 (PPP-78, 349, 350, 424, 428, 431, 432) y S6 (PPP-365, 382, 385). Son cifrado en reposo, correo real, estado completado por ejercicio, CD, almacenamiento/media, catalogo ampliado y notificaciones.
- Historias de S1-S6: **16 `Done`**, incluida PPP-21 "Registro de Pagos (Backend)".
- El alcance funcional del Sprint 7 (acceso QR, asistencia y aforo) son **26 subtareas**, todas `Done` al 4 de diciembre. Con PPP-239 (`sin-hardware`) el sprint queda **27/27 Done**; PPP-242 se movio al Sprint 8 (modo offline).
- Las otras **10 subtareas** (PPP-389, 390, 392, 393, 419, 403, 406, 407, 408 y 410) pertenecen a PPP-34/35/36 (progreso, comidas y base de alimentos). Se verifico que **no estan en el Sprint 7**; siguen en sus historias de origen.

| Sprint | Fechas | Alcance | Estado |
|---|---|---|---|
| 0 - Foundation | 2026-10-05 → 2026-10-11 | Estructura, API base, esquema, frontend base, CI, IA | Cerrado |
| 1 - Auth y Usuarios | 2026-10-12 → 2026-10-18 | Registro, login, JWT, RBAC, recuperacion | Cerrado |
| 2 - Rutinas | 2026-10-19 → 2026-10-25 | Modelo, motor de rutinas, API, vistas | Cerrado |
| 3 - Pagos | 2026-10-26 → 2026-11-01 | Pasarela, membresias, historial, comprobantes | Cerrado |
| 4 - Administracion y CI | 2026-11-02 → 2026-11-08 | Rediseño, Postman, RBAC y panel por rol | Cerrado |
| 4.1 - Complemento M4 | 2026-11-09 → 2026-11-15 | Multi-tenant, admin y reportes | Cerrado |
| 5 - Biblioteca y creador | 2026-11-16 → 2026-11-22 | Catalogo, guias, buscador y rutinas manuales | Cerrado |
| 6 - Tracking | 2026-11-23 → 2026-11-29 | Asignacion, progreso, metas, graficos y nutricion | Cerrado |
| 7 - Control de acceso | 2026-11-30 → 2026-12-16 | Acceso, asistencia, aforo y cierre anual | Cerrado (`sprint-7` / `v0.9.0`) |
| 8 - Clases y reservas | 2026-12-17 → 2027-01-06 | Clases, reservas y lista de espera | Cerrado en `develop` (release `sprint-8` pendiente) |
| 9 - Notificaciones | 2027-01-07 → 2027-01-27 | Push, mensajeria y chatbot | Planificado |
| 10 - Inventario y guias | 2027-01-28 → 2027-02-17 | Inventario y mantenimiento | Planificado |
| 11 - IA y marketing | 2027-02-18 → 2027-03-10 | Recomendaciones, campanas y segmentacion | Planificado |
| 12 - Reportes y cierre | 2027-03-11 → 2027-03-31 | Reportes avanzados, dashboard y cierre | Planificado |

## Sprint 0 - Foundation

| Jira | Entregable |
|---|---|
| PPP-1 | Estructura del monorepo, Docker Compose y servicio de IA base |
| PPP-65 | API base: errores RFC 7807, OpenAPI, actuator |
| PPP-66 | Esquema inicial multi-tenant con Flyway |
| PPP-59 | Seguridad base: CORS, headers, rate limit |
| PPP-60 | Frontend Angular 22: routing, design system, layout |
| PPP-74 | Pipeline de CI |
| PPP-304 | Politica de ramas, PR y Conventional Commits |

## Sprint 1 - Auth y Usuarios

| Jira | Entregable |
|---|---|
| PPP-17 | Registro de usuario |
| PPP-18 | Inicio de sesion |
| PPP-57 / PPP-288 | JWT y refresh tokens con rotacion |
| PPP-58 | RBAC por roles |
| PPP-268 / PPP-269 | Sesion segura y "Recordarme" |
| PPP-285 → PPP-291 | Formularios, guards, interceptor y pruebas |

## Sprint 2 - Rutinas

| Jira | Entregable |
|---|---|
| PPP-270 | Modelo de rutinas, catalogo de ejercicios y progreso (Flyway V2) |
| PPP-271 → PPP-273 | Reglas de prescripcion, split y motor de generacion |
| PPP-274 / PPP-278 | API de generacion, consulta semanal, ajuste y archivado |
| PPP-279 | Registro, historial y resumen de progreso |
| PPP-276 / PPP-280 → PPP-282 | Vistas Angular de generacion, rutina diaria y progreso |
| PPP-277 / PPP-284 | 58 pruebas backend y 35 frontend integradas al CI |

## Sprint 3 - Pagos

| Jira | Entregable |
|---|---|
| PPP-22 | Integracion de pasarela de pago |
| PPP-305 / PPP-306 | Migracion V3: planes, pagos, eventos, membresias y comprobantes |
| PPP-307 / PPP-308 | Puerto `PaymentGateway`, sandbox HMAC y adaptador Stripe por configuracion |
| PPP-309 | Checkout, estado de membresia, historial, comprobante PDF y job de expiracion |
| PPP-310 | Pantalla de planes, checkout y metodos de pago en Angular |
| PPP-311 | 85 pruebas de backend del modulo de pagos |
| PPP-23 | Historial de pagos y estado de membresia |
| PPP-312 / PPP-313 | Historial paginado con filtros, permisos por rol y detalle de pago |
| PPP-314 | Comprobante PDF numerado e idempotencia del webhook |
| PPP-315 → PPP-317 | Vistas `/app/payments`, tarjeta de membresia y descarga de comprobantes |
| PPP-318 | 48 pruebas de frontend del dominio de pagos |
| PPP-22 / PPP-23 | Detalle tecnico en `docs/PAYMENTS.md` |

## Sprint 4 - Administracion y CI

| Jira | Entregable |
|---|---|
| PPP-58 | Correccion de autorizacion para `SUPER_ADMIN` en seguridad y controladores |
| PPP-467 | Coleccion y entorno de Postman para la API `/api/v1` |
| PPP-466 | Rediseño visual del frontend y sistema documentado en `DESIGN.md` |
| PPP-323 | Navegacion por rol, `roleGuard` y service de autenticación por rol |
| PPP-235 | Panel de miembro y panel de staff con datos reales de la API |

## Sprint 7 - Control de acceso (cerrado)

Implementado en `develop` y liberado (`sprint-7` / `v0.9.0`, `main`=`develop`=`6e10f0d`):

| Jira | Entregable | Estado |
|---|---|---|
| PPP-240, PPP-241, PPP-243, PPP-244 | Verificacion de membresia, API de validacion, auditoria y mensajes de decision | Done |
| PPP-438, PPP-439, PPP-440 | Dispositivos y credenciales, comunicacion con la API y administracion Angular | Done |
| PPP-245, PPP-246, PPP-247, PPP-248 | Servicio, esquema y consultas de asistencia; check-in automatico | Done |
| PPP-442, PPP-443, PPP-445 | Check-out, anti-duplicados y historial Angular | Done |
| PPP-249, PPP-250, PPP-251, PPP-252, PPP-447, PPP-449 | Aforo actual, capacidad, panel staff e historico por hora | Done |
| PPP-441, PPP-446, PPP-450 | Pruebas del flujo QR, asistencia y aforo, incluida concurrencia | Done |
| PPP-253 | Alertas por cercania o superacion de aforo | Done (niveles y badges; notificacion proactiva al Sprint 9) |
| PPP-444 | Agregados operativos para reportes | Done (`/attendance/occupancy/aggregates`) |
| PPP-448 | Reconciliar / reiniciar contador de aforo | Done (`/attendance/occupancy/reconcile`) |
| PPP-239 | Integracion con hardware fisico | Done (descartado, `sin-hardware`) |
| PPP-242 | Modo offline con sincronizacion | Movido a Sprint 8 y entregado en `develop` (PRs #44/#45) |

Evidencia tecnica: `V8__access_attendance_occupancy.sql`, `AccessService`,
`AttendanceService`, `AccessController`, `QrTokenService`, `ReconcileOccupancy`
y las pantallas `access-qr`, `reception`, `attendance` y `access-devices`.
Suite backend: **210 tests, 0 fallos, 0 omitidos** (Testcontainers ejecutados
contra PostgreSQL 16); frontend: **122 tests, 0 fallos** en 27 archivos.

Smoke test del flujo QR contra stack real (PostgreSQL 16 + API) ejecutado el
**2026-12-04**: login, emision de QR, entrada/salida, rechazo de reuso,
historial staff/miembro, agregados por hora/dia, reconciliacion de aforo y
permisos por rol.

## Sprint 8 - Clases y reservas (implementado en `develop`, release pendiente)

| Jira | Entregable | Evidencia |
|---|---|---|
| PPP-47 | Clases grupales + sesiones por fecha/hora + UI staff de administración | PRs #38, #39; V9; `/api/v1/classes`; `/app/classes`; backend 219 tests; frontend 125 tests/build |
| PPP-48 | Reserva/cancelación de cupos (membresía activa, no duplicado/solape, máx. 10, capacidad, locks) + UI miembro | PRs #40, #41; V10 `class_bookings`; `/api/v1/classes/sessions/{id}/bookings`; backend 225 tests; frontend 126 tests/build |
| PPP-49 | Cancelación con política de tiempo mínimo configurable (`class_cancellation_hours`, default 2), lista de espera FIFO, asignación automática al liberar cupo, notificación inmediata y salir de espera + UI | PRs #42, #43, #47; V11; waitlist/notification endpoints; frontend 128 tests/build |
| PPP-242 | Modo offline de acceso con cola local y sincronización diferida idempotente (backend+frontend) | PRs #44, #45; V12 `offline_access_sync_items` + `access_attempts` source OFFLINE; `/api/v1/access/offline-sync`; recepción en modo offline; frontend 129 tests/build |

Notas:
- Suite backend final con Docker activo: **238 tests, 0 fallos, 0 errores, 0 omitidos** (incluye los 10 tests de integración Testcontainers).
- No se marcaron historias/subtareas Jira como `Done` desde este entorno.
- PPP-167/175/398 (notificaciones/push) quedan diferidas/minimal-stub: Sprint 8 entrega notificación in-app de cupo asignado/expiración; push/email queda para Sprint 9.
- Release: PR `release/sprint-8` (#46) a `main`, tags `sprint-8`/`v0.10.0`, `develop` sincronizado con `main`.

El calendario ya no tiene fechas solapadas; el ajuste de PPP-302 queda resuelto con
esta replanificación. El estado verificable de las subtareas está en
`docs/PROGRESS-TRACKING.md` (corte histórico) y en
`docs/JIRA-HISTORICAL-AUDIT.md` (reconciliación 2026-12-04: 169/185 en S1-S6);
las 15 historias del corte y sus subtareas quedaron asignadas a los sprints del
nuevo calendario.
