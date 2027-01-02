# Mapeo de Sprints - PowerZone

Fuente de verdad: Jira **PPP - PowerZone Project Planing** y Notion
"Plan de desarrollo y gobierno de Jira".

Fecha de corte de avance: **31 de diciembre de 2026** (Sprint 9 cerrado y liberado, `v0.11.0`).

Último corte del año: **16 de diciembre de 2026** (cierre del Sprint 7, `v0.9.0`).

Entrega objetivo: **5 de marzo de 2027** (Sprint 13, QA M01-M14 del plan PT-PP-03 de Notion).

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
| 8 - Clases y reservas | 2026-12-17 → 2027-01-06 | Clases, reservas y lista de espera | Cerrado (`sprint-8` / `v0.10.0`) |
| 9 - Notificaciones | 2026-12-31 → 2027-01-16 | Centro unificado, push, recordatorios y mensajeria | Cerrado (`sprint-9` / `v0.11.0`) |
| 10 - Inventario y guias | 2027-01-01 → 2027-02-05 | Inventario, mantenimiento, QR y guía de máquina | En curso |
| 11 - IA y marketing | 2027-02-06 → 2027-02-19 | Recomendaciones, campanas y segmentacion | Planificado |
| 12 - Reportes y cierre | 2027-02-20 → 2027-02-26 | Reportes avanzados y dashboard | Planificado |
| 13 - QA M01-M14 | 2027-02-27 → 2027-03-05 | Plan PT-PP-03 de Notion (120 casos) | Planificado (14 `Task` PPP-468…PPP-481) |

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

## Sprint 8 - Clases y reservas (cerrado)

| Jira | Entregable | Evidencia |
|---|---|---|
| PPP-47 | Clases grupales + sesiones por fecha/hora + UI staff de administración | PRs #38, #39; V9; `/api/v1/classes`; `/app/classes`; backend 219 tests; frontend 125 tests/build |
| PPP-48 | Reserva/cancelación de cupos (membresía activa, no duplicado/solape, máx. 10, capacidad, locks) + UI miembro | PRs #40, #41; V10 `class_bookings`; `/api/v1/classes/sessions/{id}/bookings`; backend 225 tests; frontend 126 tests/build |
| PPP-49 | Cancelación con política de tiempo mínimo configurable (`class_cancellation_hours`, default 2), lista de espera FIFO, asignación automática al liberar cupo, notificación inmediata y salir de espera + UI | PRs #42, #43, #47; V11; waitlist/notification endpoints; frontend 128 tests/build |
| PPP-242 | Modo offline de acceso con cola local y sincronización diferida idempotente (backend+frontend) | PRs #44, #45; V12 `offline_access_sync_items` + `access_attempts` source OFFLINE; `/api/v1/access/offline-sync`; recepción en modo offline; frontend 129 tests/build |

Notas:
- Suite backend final con Docker activo: **238 tests, 0 fallos, 0 errores, 0 omitidos** (incluye los 10 tests de integración Testcontainers).
- Release: PR `release/sprint-8` (#46) a `main`, tags `sprint-8`/`v0.10.0`, `develop` sincronizado con `main` (`main`=`ec43af0`).
- PPP-167/175/398 (notificaciones/push) quedaron para Sprint 9; Sprint 8 entregó notificación in-app de cupo asignado/expiración.
- Saneamiento de Jira (2027-01-01): las 24 subtareas abiertas de PPP-47/48/49 se cerraron en `Done` con evidencia issue por issue sin reabrir Sprint 8, y el épico `PPP-13` (M12) pasó a `Done`. Detalle en `docs/JIRA-HISTORICAL-AUDIT.md`. `PPP-479` (QA M12) sigue `To Do` en Sprint 13.

El calendario ya no tiene fechas solapadas; el ajuste de PPP-302 queda resuelto con
esta replanificación. El estado verificable de las subtareas está en
`docs/PROGRESS-TRACKING.md` (corte histórico) y en
`docs/JIRA-HISTORICAL-AUDIT.md` (reconciliación 2026-12-04: 169/185 en S1-S6);
las 15 historias del corte y sus subtareas quedaron asignadas a los sprints del
nuevo calendario.

## Sprint 9 - Notificaciones y mensajería (cerrado)

| Jira | Entregable | Evidencia |
|---|---|---|
| PPP-39 | Centro de notificaciones in-app, preferencias por evento/canal, Web Push VAPID, WebSocket y recordatorios | PRs #49, #50; V13 `app_notifications`, `notification_preferences`, `push_subscriptions`, `notification_deliveries`, `scheduled_notifications`, `notification_templates`; `/api/v1/notifications`; `/app/notifications`; `push-sw.js` |
| PPP-40 | Mensajería interna (envío individual/rol/grupo/todos, bandeja, lectura y confirmación) | PRs #49, #50; V13 `internal_messages` + `internal_message_recipients`; `/api/v1/messages`; `/app/messages` |
| PPP-167 | Notificaciones a inscritos y lista de espera ante cambios/cancelación de sesión | PR #49; `GroupClassService` → `CLASS_UPDATED` / `CLASS_CANCELLED` |
| PPP-175 | Confirmación de reserva y recordatorios automáticos 24 h / 1 h antes | PR #49; `ClassBookingService` + `ReminderScheduler` idempotente con dedup |
| PPP-398 | Notificación inmediata al obtener cupo desde lista de espera + recordatorios | PR #49; `ClassWaitlistService` → `SPOT_ASSIGNED` |
| PPP-126…134, PPP-135…145, PPP-453, PPP-454 | 22 subtareas de PPP-39/PPP-40 movidas al Sprint 9 y cerradas con evidencia | PRs #49/#50/#52; suite backend 246 tests y frontend 141 tests |

Notas técnicas:
- Web Push con **VAPID (RFC 8292) + payload cifrado `aes128gcm` (RFC 8291)** mediante `com.zerodeplibs:zerodep-web-push-java:2.1.5` (MIT, sin dependencias transitivas) y `java.net.http.HttpClient`. El título, cuerpo y enlace viajan cifrados hasta el navegador, por lo que `push-sw.js` muestra el aviso real incluso con la app cerrada; el caché del WebSocket y el aviso genérico quedan como respaldo. Sin cuentas externas obligatorias.
- WebSocket `/ws/notifications` autentica el JWT en el handshake (`?token=`); actualiza badges y bandeja en tiempo real.
- Correo opcional por SMTP (`powerzone.notifications.smtp-enabled`, `false` por defecto → `LoggingMailService`).

Evidencia de pruebas:
- Backend `mvn -o test` con Docker/PostgreSQL 16: **247 tests, 0 failures, 0 errors, 0 skipped** (`NotificationsIntegrationTest` + `WebPushSenderTest` incluidos; `WebPushSenderTest` verifica cabecera `aes128gcm`, autorización VAPID, payload cifrado, `410 Gone` e instanciación del bean por Spring).
- Frontend `npm test -- --watch=false`: **141 tests, 0 fallos** (15 nuevos); `npm run build` OK.
- **E2E en Chrome real (2027-01-01)**: suscripción VAPID con endpoint FCM, `deliveries` `PUSH=SENT (HTTP 201)` con la pestaña de la app cerrada y `ServiceWorkerRegistration.getNotifications()` devolvió el aviso con título/cuerpo reales descifrados y `data.url`. Al cerrar por completo el proceso de Chrome, FCM respondió `410 Gone` y el backend retiró la suscripción obsoleta (comportamiento esperado).

Release: PR `release/sprint-9` (#53) a `main`, tags `sprint-9`/`v0.11.0`; hotfix de arranque Spring de `WebPushSender` (#56 → `develop`, #57 → `main`, suite 247 tests). Sprint 9 cerrado en Jira (`state=closed`) y Sprint 10 activado (`2027-01-01 → 2027-02-05`).

El plan detallado PT-PP-03 de Notion (120 casos M01–M14) queda enmarcado en el Sprint 13 (`PPP-468`…`PPP-481`); no se cierran sprints históricos en masa.

## Sprint 10 - Inventario y guías (en curso)

| Jira | Entregable | Evidencia |
|---|---|---|
| PPP-37 | Inventario de máquinas con `code` único por sede, QR real, ficha, filtros y puente ligero de guía de máquina | V14 `gym_equipment`, `equipment_guides`, `equipment_exercises`; `/api/v1/inventory`; `/app/inventory` |
| PPP-482…485 | 4 subtareas de PPP-37 (modelo/RLS, API+QR+guía, frontend, pruebas) | `InventoryIntegrationTest`, `InventoryControllerTest`, `pz-inventory.spec.ts` |
| PPP-38 | Historial de mantenimiento, estados de máquina, panel de alertas preventivas y notificación automática idempotente | V14 `equipment_maintenance_logs`; `MaintenanceAlertJob`; `NotificationService` (`MAINTENANCE_ALERT`, dedup `MAINT_DUE:<equipmentId>:<fecha>`) |
| PPP-486…489 | 4 subtareas de PPP-38 (modelo, API, alertas, pruebas) | `InventoryIntegrationTest`, `pz-inventory.spec.ts` |

Decisiones técnicas:
- **RLS + FORCE RLS por `gym_id`** en las cuatro tablas nuevas de V14; `qr_token` único global y `code` único por sede (`UPPER(code)`), QR real generado con `QRCode.toDataURL` y leído con `@zxing/browser` (`BrowserQRCodeReader`).
- RBAC: lectura `ADMIN`/`SUPER_ADMIN`/`TRAINER`, escritura `ADMIN`/`SUPER_ADMIN`; ruta `/app/inventory` protegida con `roleGuard` equivalente.
- Alertas: `GET /api/v1/inventory/alerts?days=7` (vencidas y próximas) y `MaintenanceAlertJob` `@Scheduled` que recorre sedes fijando `TenantContext` y notifica a administradores activos reutilizando `NotificationService` (sin SMTP: `LoggingMailService` mientras no haya SMTP real o Mailpit).
- El puente de guía de máquina (`instructions`, `settings_recommended`, `safety_tips`, `common_mistakes`, `video_url` y relación con `exercises`) no reabre PPP-431/432 ni sustituye el formulario multimedia de Sprint 5.

Evidencia de pruebas:
- Backend `mvn -o test` con Docker/PostgreSQL 16: **252 tests, 0 fallos, 0 errores** (5 nuevos: 3 integración Testcontainers sobre V14 + 2 de controlador/RBAC).
- Frontend `npm test -- --watch=false`: **147 tests, 0 fallos** (6 nuevos de `/app/inventory`); `npm run build` OK.
- Verificación en vivo (API arrancada contra PostgreSQL 16 con V14 aplicada): alta de máquina con `code` único → `PZ-EQ:<uuid>`, consulta por QR, alta de guía y de mantenimiento, alertas `GET /api/v1/inventory/alerts?days=7` y `MaintenanceAlertJob` (intervalo reducido a 4 s para la prueba) emitiendo 2 `MAINTENANCE_ALERT` con `dedup_key=MAINT_DUE:2:2026-12-25` visibles en el buzón de notificaciones con `link=/app/inventory`. SMTP apagado (`LoggingMailService`).
