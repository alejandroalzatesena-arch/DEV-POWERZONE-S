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
- Historias de S1-S6: **15 `Done`**; PPP-21 "Registro de Pagos (Backend)" sigue `To Do`.
- El alcance funcional del Sprint 7 (acceso QR, asistencia y aforo) son **26 subtareas**: **20 Done**, **5 In Progress** y **1 To Do**. PPP-239 se descarto (sin hardware) y PPP-242 se difirio al Sprint 8 (modo offline).
- Las otras **10 subtareas** que Jira muestra en el Sprint 7 pertenecen a PPP-34/35/36 (progreso, comidas y base de alimentos), historias ya `Done`; estan fuera del alcance de acceso y requieren verificacion y reubicacion de sprint.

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
| 7 - Control de acceso | 2026-11-30 → 2026-12-16 | Acceso, asistencia, aforo y cierre anual | En curso (20/26 Done al 4 dic) |
| 8 - Clases y reservas | 2026-12-17 → 2027-01-06 | Clases, reservas y lista de espera | Planificado |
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

## Sprint 7 - Control de acceso (en curso al 2026-12-04)

Implementado en `develop` (`5c82738`, rama `feat/PPP-34-46-access-qr-attendance`):

| Jira | Entregable | Estado |
|---|---|---|
| PPP-240, PPP-241, PPP-243, PPP-244 | Verificacion de membresia, API de validacion, auditoria y mensajes de decision | Done |
| PPP-438, PPP-439, PPP-440 | Dispositivos y credenciales, comunicacion con la API y administracion Angular | Done |
| PPP-245, PPP-246, PPP-247, PPP-248 | Servicio, esquema y consultas de asistencia; check-in automatico | Done |
| PPP-442, PPP-443, PPP-445 | Check-out, anti-duplicados y historial Angular | Done |
| PPP-249, PPP-250, PPP-251, PPP-252, PPP-447, PPP-449 | Aforo actual, capacidad, panel staff e historico por hora | Done |
| PPP-441, PPP-446, PPP-450 | Pruebas del flujo QR, asistencia y aforo | In Progress (backend listo; faltan specs Angular y concurrencia) |
| PPP-253 | Alertas por cercania o superacion de aforo | In Progress (niveles y badges; falta notificacion) |
| PPP-444 | Agregados operativos para reportes | In Progress (listado y ocupacion por hora; falta endpoint de agregados) |
| PPP-448 | Reconciliar / reiniciar contador de aforo | To Do |
| PPP-239 | Integracion con hardware fisico | Done (descartado, `sin-hardware`) |
| PPP-242 | Modo offline con sincronizacion | Diferido al Sprint 8 (`diferido-sprint-8`) |

Evidencia tecnica: `V8__access_attendance_occupancy.sql`, `AccessService`,
`AttendanceService`, `AccessController`, `QrTokenService` y las pantallas
`access-qr`, `reception`, `attendance` y `access-devices`. Suite backend:
**201 tests, 0 fallos**.

## Pendiente para la siguiente sesion

El Sprint 7 cierra el **16 de diciembre de 2026** con el release `sprint-7` /
`v0.9.0`. Antes del cierre falta: specs Angular del modulo de acceso, smoke test
real del flujo QR con camara, endpoint de agregados operativos (PPP-444),
reconciliacion de aforo (PPP-448) y alertas proactivas (PPP-253).

Comenzar en **Sprint 8 - Clases y reservas** (2026-12-17 → 2027-01-06) usando el
mismo flujo: rama por funcionalidad, PR a `develop`, release a `main` y tag
`sprint-8`.

El calendario ya no tiene fechas solapadas; el ajuste de PPP-302 queda resuelto con
esta replanificación. El estado verificable de las subtareas está en
`docs/PROGRESS-TRACKING.md` (corte histórico) y en
`docs/JIRA-HISTORICAL-AUDIT.md` (reconciliación 2026-12-04: 169/185 en S1-S6);
las 15 historias del corte y sus subtareas quedaron asignadas a los sprints del
nuevo calendario.
