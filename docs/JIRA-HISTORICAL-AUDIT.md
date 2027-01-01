# Reconciliacion de subtareas historicas (Sprints 1 a 6)

Fecha de auditoria: **2026-12-04**
Base: `develop` `4b0f4ae`
Alcance: las **79 subtareas abiertas** de los sprints 1 a 6 (S1, S2, S3,
S4.1, S5 y S6) que quedaron en `To Do` cuando el tablero historico no se
cerro. Sprint 7 se audito por separado en `docs/JIRA-SUBTASK-AUDIT.md` y
`docs/PROGRESS-TRACKING.md`.

## Regla aplicada

Una subtarea pasa a `Done` solo si existe **codigo implementado y una prueba
automatizada** que lo respalde. En subtareas de testing se acepta cobertura
backend mas Angular a nivel de servicio o pagina. Si no hay prueba, o el
alcance no existe, la subtarea queda abierta con un comentario que explica el
faltante. No se escribieron specs nuevos en esta pasada: el objetivo era
reconciliar Jira con lo ya construido, no ampliar alcance.

Evidencia ejecutada el 2026-12-04:

- Backend: `mvn -o test` -> **201 tests, 0 fallos, 3 omitidos**. Los omitidos
  son `TenantRlsIntegrationTest` (Testcontainers sin Docker en el proceso de
  Maven); corren en CI.
- Frontend: `npm test -- --watch=false` -> **105 tests en 23 archivos, 0 fallos**.
- `npm run build` del frontend ya estaba verificado en el Sprint 7.

## Resultado

| Sprint | Subtareas | Done antes | Cerradas hoy | Abiertas | Done final |
|---|---:|---:|---:|---:|---:|
| S1 - Auth y usuarios | 27 | 5 | 20 | 2 | 25 |
| S2 - Rutinas | 20 | 3 | 15 | 2 | 18 |
| S3 - Pagos | 32 | 16 | 14 | 2 | 30 |
| S4.1 - Complemento M4 | 34 | 28 | 6 | 0 | 34 |
| S5 - Biblioteca y creador | 42 | 30 | 5 | 7 | 35 |
| S6 - Tracking | 30 | 24 | 3 | 3 | 27 |
| **Total** | **185** | **106** | **63** | **16** | **169** |

Historias de estos sprints: **15 `Done`** y **PPP-21 "Registro de Pagos
(Backend)" en `To Do`**. Los sprints siguen en estado `future` en Jira: no se
cerraron para no registrar el 2026-12-04 como fecha real de cierre.

## Detalle por sprint

### Sprint 1 - Auth y usuarios (25/27 Done)

| Issue | Resumen | Evidencia | Veredicto |
|---|---|---|---|
| PPP-59 | Cifrado de datos sensibles y buenas practicas | No hay AES/GCM ni cifrado de columnas; solo BCrypt para contrasenas | Abierta |
| PPP-60 | Frontend base (estructura, routing, auth, design system) | App Angular standalone, routing, layout, guards e interceptor; `auth.guard.spec`, `api.service.spec` | Done |
| PPP-257 | Validar campos y reglas del registro | `RegisterRequest` + `AuthServiceTest.registersMember` | Done |
| PPP-258 | Envio de correo de confirmacion de registro | `AuthService` invoca `MailService`, pero la unica implementacion es `LoggingMailService` (escribe al log); no hay SMTP | Abierta |
| PPP-259 | Perfil con datos corporales | Columnas en `users` (altura, peso, objetivo, nivel, dias) y `UserService`/`UserController` | Done |
| PPP-260 | Endpoint de registro | `POST /api/v1/auth/register` en `AuthController` | Done |
| PPP-261 | Unicidad y formato del email | `uq_users_gym_email`, validacion de `RegisterRequest`, `rejectsDuplicatedEmail` | Done |
| PPP-262 | Almacenamiento seguro de contrasenas | BCrypt en `AuthService`; nunca texto plano | Done |
| PPP-263 | Error claro de credenciales invalidas | `INVALID_CREDENTIALS` + `rejectsInvalidPassword` | Done |
| PPP-264 | Bloqueo temporal por intentos fallidos | `LoginAttemptService` (5 intentos / 15 min) + `rejectsLockedAccount` | Done |
| PPP-265 | Verificar contrasena contra el hash | `BCrypt.matches` en `AuthService.login` | Done |
| PPP-266 | Endpoint de inicio de sesion | `POST /api/v1/auth/login` en `AuthController` | Done |
| PPP-267 | Recuperacion de contrasena | `PasswordResetService`, `PasswordResetTokenRepository`, endpoints forgot/reset; 4 tests | Done |
| PPP-268 | Almacenamiento seguro de la sesion | Refresh token en cookie `pz_refresh` HttpOnly/SameSite; access token en memoria (`token.service.ts`) | Done |
| PPP-269 | Soporte backend de "Recordarme" | `LoginRequest.rememberMe` y TTL extendido; `rememberMeUsesExtendedTtl` | Done |
| PPP-285 | Formulario Angular de registro | Pagina `pages/auth/register` con validaciones; `pz-register.spec` | Done |
| PPP-286 | Redireccion tras registro | Redireccion a onboarding o dashboard en `pz-register`/`AuthService` | Done |
| PPP-287 | Pruebas del flujo de registro | `AuthServiceTest` + `pz-register.spec` | Done |
| PPP-288 | JWT con expiracion y refresh | `JwtService` y `RefreshTokenService`; `refreshesSession` | Done |
| PPP-289 | Pantalla de login, recordarme y recuperacion | `pz-login`, `pz-forgot-password`, `pz-reset-password` | Done |
| PPP-290 | Interceptor, refresh automatico y guards | `auth.interceptor.ts`, `auth.guard.ts`; `auth.guard.spec` | Done |
| PPP-291 | Pruebas de login, sesion y recuperacion | `AuthServiceTest`, `PasswordResetServiceTest`, `auth.guard.spec`, `auth.service.spec` | Done |

### Sprint 2 - Rutinas (18/20 Done)

| Issue | Resumen | Evidencia | Veredicto |
|---|---|---|---|
| PPP-65 | API base (estructura, versionado, errores) | Modulo `common`, ProblemDetail, OpenAPI y controladores `/api/v1`; `TenantFilterTest`, `api.service.spec` | Done |
| PPP-270 | Modelo de rutinas | `V2__routine_model.sql` y entidades `Routine`, `RoutineDay`, `RoutineExercise` | Done |
| PPP-271 | Reglas y parametros del algoritmo | `RoutineRules`; `RoutineRulesTest` (16) | Done |
| PPP-272 | Motor de generacion | `RoutineGeneratorService`; `RoutineGeneratorServiceTest` (5) | Done |
| PPP-273 | Validar perfil completo | `validateProfile` con `PROFILE_INCOMPLETE` | Done |
| PPP-274 | Endpoints de rutinas | `RoutineController`: generar, listar, catalogo, detalle, semana, dia, ajustar y archivar | Done |
| PPP-275 | Ajuste por entrenador | `PUT /routines/{id}/exercises/{exerciseId}` + `UpdatePrescriptionRequest` + UI | Done |
| PPP-276 | Pantalla de generacion y visualizacion | Pagina `pages/routines` (`pz-routines`) | Done |
| PPP-277 | Pruebas del motor y endpoints | `RoutineGeneratorServiceTest`, `RoutineRulesTest`, `RoutineServiceTest` (17) | Done |
| PPP-68 | Duplicado de "Crear API base" | Mismo alcance que PPP-65; etiquetas `duplicado`, `obsoleta-duplicada` | Done (duplicado) |
| PPP-278 | Endpoints diario y semanal | `GET /routines/{id}/week` y `/days/{day}` | Done |
| PPP-279 | Estado completado/pendiente por ejercicio | `routine_exercises` no tiene estado; el progreso se registra por sesion en `progress` | Abierta |
| PPP-280 | Vistas diaria y semanal | Vistas en `pz-routines` | Done |
| PPP-281 | Detalle de ejercicio | `pz-routine-detail` | Done |
| PPP-282 | Indicador de completados y navegacion | No hay indicador de completados por ejercicio; depende de PPP-279 | Abierta |
| PPP-283 | Diseno responsive de rutinas | SCSS responsive en `pz-routines` y `pz-routine-detail` | Done |
| PPP-284 | Pruebas de visualizacion | `RoutineServiceTest` + `pz-routines.spec` y `pz-routine-detail.spec` | Done |

### Sprint 3 - Pagos (30/32 Done)

| Issue | Resumen | Evidencia | Veredicto |
|---|---|---|---|
| PPP-69 | Integrar pasarela de pagos | `PaymentGateway` con `SandboxPaymentGateway` y `StripePaymentGateway` (Checkout hospedado); `SandboxPaymentGatewayTest` (10) | Done |
| PPP-71 | Cifrado de datos sensibles | Sin AES/GCM ni cifrado de columnas en reposo | Abierta |
| PPP-292 | Modelo de pagos y membresias | `V3__payments_and_memberships.sql` y entidades `Payment`, `Membership`, `Plan` | Done |
| PPP-293 | Estados y transiciones del pago | `PaymentStatus` + validacion en `PaymentService`; `PaymentServiceTest` (33) | Done |
| PPP-294 | Historial inmutable de transacciones | `payment_events` con `event_id` unico (idempotencia) y `PaymentEventRepository` | Done |
| PPP-295 | Endpoints de pagos | `BillingController`: `POST /checkout`, `GET /payments`, `GET /payments/{id}` | Done |
| PPP-296 | Pago asociado a membresia y vigencia | `MembershipService` crea o renueva membresia al completarse el pago; 11 tests | Done |
| PPP-297 | Notificacion interna de pagos fallidos | `PaymentFailedEvent` + `BillingEventLogger` registra el fallo y su motivo | Done |
| PPP-298 | Pruebas del registro de pagos | `PaymentServiceTest` + `pz-payments.spec` y `pz-checkout.spec` | Done |
| PPP-299 | Configurar sandbox | `BillingConfig` + `SandboxPaymentGateway` (checkout, firma y webhook simulados) | Done |
| PPP-300 | Creacion de sesion o intencion de pago | `PaymentService.createCheckout`, `CheckoutCommand`/`CheckoutSession` y gateways | Done |
| PPP-308 | Medidas PCI-DSS | Checkout hospedado, sin almacenar PAN/CVV, webhooks firmados con tolerancia y cookie HttpOnly/SameSite; `docs/PAYMENTS.md` (SAQ-A) | Done |
| PPP-309 | Tarjetas y metodos locales | `payment_methods` siembra CARD_CREDIT, CARD_DEBIT, PSE y NEQUI; el checkout acepta `methodCode` | Done |
| PPP-311 | Pruebas de sandbox y webhooks | `PaymentWebhookServiceTest` (12) + `SandboxPaymentGatewayTest` (firma, ventana, payload alterado) | Done |
| PPP-318 | Pruebas de historial y membresia | `PaymentServiceTest`, `MembershipServiceTest` y `pz-payments.spec` | Done |
| PPP-74 | Continuous Deployment (CD) | `.github/workflows/ci.yml` solo compila y prueba; no hay job de despliegue | Abierta |

### Sprint 4.1 - Complemento M4 (34/34 Done)

| Issue | Resumen | Evidencia | Veredicto |
|---|---|---|---|
| PPP-85 | Panel administrativo y CRUD base | `AdminController` (`GET /api/v1/admin/kpis`) y pantallas `members`, `gyms`, `plans`, `settings` | Done |
| PPP-327 | Pruebas del panel administrativo | `AdminControllerTest`, `admin.service.spec`, `gyms.service.spec`, `pz-plans.spec` | Done |
| PPP-89 | Aislamiento multi-gimnasio end-to-end | `TenantFilter` fija `gym_id` desde el JWT, `TenantContext` y RLS con `FORCE ROW LEVEL SECURITY` en V1-V8; `TenantFilterTest` (3) y `TenantRlsIntegrationTest` | Done |
| PPP-336 | Pruebas de aislamiento entre gimnasios | `TenantRlsIntegrationTest`: dos gimnasios, rol sin BYPASSRLS, limpieza del tenant y FORCE RLS en V5; corre en CI con Docker | Done |
| PPP-91 | Generacion de reportes (backend) | `ReportController` + `ReportRepository` (ingresos, usuarios, uso de rutinas) y export CSV/XLSX/PDF; 4 tests | Done |
| PPP-344 | Pruebas de reportes y exportaciones | `ReportControllerTest` (CSV, XLSX con Apache POI, formato invalido) y `reports.service.spec` | Done |

### Sprint 5 - Biblioteca y creador (35/42 Done)

| Issue | Resumen | Evidencia | Veredicto |
|---|---|---|---|
| PPP-78 | Almacenamiento de archivos | No hay S3/MinIO/local ni endpoints de subida; las guias solo guardan URLs externas | Abierta |
| PPP-97 | Duplicado de almacenamiento de archivos | Mismo alcance que PPP-78; etiquetas `duplicado`, `obsoleta-duplicada` | Done (duplicado) |
| PPP-349 | Almacenamiento y entrega de videos e imagenes | Las guias guardan `video_url` externa; no hay storage ni entrega propia | Abierta |
| PPP-350 | Catalogo inicial de 50 a 100 ejercicios | `V2__routine_model.sql` tiene 29 ejercicios, por debajo del rango | Abierta |
| PPP-428 | Reproductor de video embebido y optimizado | La biblioteca solo enlaza `videoUrl` externo ("Ver video demostrativo") | Abierta |
| PPP-431 | Gestion de guias para admin/entrenador | `ExerciseLibraryController` es solo lectura (`GET /exercises`, `/guide`); no hay CRUD | Abierta |
| PPP-432 | Pruebas de guias desde rutina y buscador | `ExerciseLibraryServiceTest` cubre consulta y `GUIDE_NOT_FOUND`; falta gestion y acceso desde rutina/buscador | Abierta |
| PPP-84 | Duplicado de frontend base | Mismo alcance que PPP-60; etiquetas `obsoleta-duplicada` | Done (duplicado) |
| PPP-424 | Resultados con miniatura y estado vacio con sugerencias | Hay estado vacio ("Sin resultados"), pero no miniaturas ni endpoint de sugerencias | Abierta |
| PPP-425 | Pruebas del buscador | `ExerciseLibraryServiceTest` (filtros, facetas, sugerencias) + `library.service.spec` | Done |
| PPP-361 | Pruebas de rutinas por entrenador | `RoutineServiceTest` + `pz-routines.spec` y `pz-routine-detail.spec` | Done |
| PPP-353 | Pruebas de la biblioteca | `ExerciseLibraryServiceTest` (3) + `library.service.spec` | Done |

### Sprint 6 - Tracking (27/30 Done)

| Issue | Resumen | Evidencia | Veredicto |
|---|---|---|---|
| PPP-365 | Notificacion al asignar, reemplazar o retirar rutina | No existe modulo de notificaciones; `AssignmentService` no publica eventos | Abierta |
| PPP-369 | Pruebas de asignacion de rutinas | `AssignmentServiceTest` (4) + `assignment.service.spec` | Done |
| PPP-376 | Pruebas de registro de progreso | `ProgressServiceTest` (11) + `pz-progress.spec` | Done |
| PPP-382 | Notificacion al alcanzar meta o logro | No existe modulo de notificaciones; `GoalService` no publica eventos | Abierta |
| PPP-385 | Pruebas de metas, logros y notificaciones | Metas y logros cubiertos por `GoalServiceTest` (6) y `goal.service.spec`; las notificaciones no existen | Abierta |
| PPP-103 | Tracking de progreso y graficos | Modulo `progress` (`ProgressController`, `ProgressService`, `ProgressRepository`) y pagina `/app/progress`; 11 tests + `pz-progress.spec` | Done |

## Las 16 subtareas que siguen abiertas

| Issue | Sprint | Motivo | Siguiente paso |
|---|---|---|---|
| PPP-59 | S1 | Sin cifrado de datos en reposo | Definir alcance de cifrado (columnas o disco) y prueba |
| PPP-258 | S1 | Solo `LoggingMailService` | Integrar proveedor SMTP real y prueba de envio |
| PPP-279 | S2 | Sin estado completado/pendiente en `routine_exercises` | Anadir estado y endpoint; cubrir con tests |
| PPP-282 | S2 | Depende de PPP-279 | Implementar indicador tras PPP-279 |
| PPP-71 | S3 | Sin cifrado de datos en reposo | Igual que PPP-59 |
| PPP-74 | S3 | Solo CI, sin CD | Definir destino de despliegue y job de CD |
| PPP-78 | S5 | Sin almacenamiento de archivos | Elegir S3/MinIO/local y endpoints de subida |
| PPP-349 | S5 | Sin storage ni entrega de media | Depende de PPP-78 |
| PPP-350 | S5 | 29 ejercicios, faltan 21-71 | Cargar catalogo hasta 50-100 |
| PPP-424 | S5 | Sin miniaturas ni sugerencias | Consumir endpoint de sugerencias y mostrar thumbnails |
| PPP-428 | S5 | Sin reproductor embebido | Implementar player tras PPP-78/349 |
| PPP-431 | S5 | Biblioteca solo lectura | CRUD de guias con roles admin/entrenador |
| PPP-432 | S5 | Cobertura parcial | Probar gestion y acceso desde rutina/buscador |
| PPP-365 | S6 | Sin modulo de notificaciones | Implementar notificaciones de asignacion |
| PPP-382 | S6 | Sin modulo de notificaciones | Implementar notificaciones de metas/logros |
| PPP-385 | S6 | Notificaciones inexistentes | Completar tras PPP-365/382 |

## Notas de reconciliacion

- **Duplicados:** PPP-68 y PPP-97 se cerraron como `Done` conservando la
  etiqueta `obsoleta-duplicada` y anadiendo `duplicado`. El trabajo real vive en
  PPP-65 y PPP-78 respectivamente. PPP-60 y PPP-84 son el mismo frontend base;
  PPP-84 se cerro como duplicado.
- **Notificacion interna vs. modulo de notificaciones:** PPP-297 si se cerro
  porque el evento de pago fallido y su logger existen y tienen consumidor. Las
  notificaciones al usuario (PPP-365, PPP-382, PPP-385) no existen y quedan
  abiertas.
- **Relacion con Sprint 7:** las decisiones del Sprint 7 no se tocaron en esta
  auditoria. PPP-239 sigue `Done` con `sin-hardware` y PPP-242 sigue `To Do`
  con `diferido-sprint-8`.
- **Sprints historicos:** siguen en `future`. Cerrarlos hoy registraria
  `2026-12-04` como fecha de cierre y falsearia el historico. Si se decide
  cerrarlos, las 16 abiertas deben moverse al Backlog con la etiqueta
  `deuda-historica` antes de completar el cierre.

## Saneamiento de M12 / Sprint 8 (2027-01-01)

El epico **PPP-13 «M12: Gestión de Clases y Reservas»** y sus 3 historias
(PPP-47, PPP-48, PPP-49) estaban cerradas funcionalmente en Sprint 8
(`sprint-8` / `v0.10.0`), pero **24 de sus 27 subtareas** seguian `To Do` o
`In Progress` dentro del Sprint 8 ya `closed` (solo PPP-167, PPP-175 y PPP-398
se habian movido y cerrado en Sprint 9).

Se realizo una reconciliacion **issue por issue**, sin reabrir el Sprint 8 ni
mover issues de sprint:

| Historia | Subtareas cerradas | Evidencia de codigo y pruebas |
|---|---|---|
| PPP-47 | 8 (`PPP-161…166`, `PPP-168`, `PPP-457`; `PPP-167` ya Done) | `V9__group_classes_sessions.sql`, `GroupClass{Controller,Service,Repository}`, `pz-classes.{ts,html,scss}`, `GroupClassServiceTest`, `GroupClassIntegrationTest`, `pz-classes.spec.ts` |
| PPP-48 | 8 (`PPP-169…174`, `PPP-176`, `PPP-458`; `PPP-175` ya Done) | `V10__class_bookings.sql`, `ClassBooking{Controller,Service,Repository}`, `ClassWaitlist{Service,Repository}`, `ClassBookingServiceTest`, `ClassBookingConcurrencyIntegrationTest`, `pz-classes.spec.ts` |
| PPP-49 | 8 (`PPP-177`, `PPP-394…397`, `PPP-399…401`; `PPP-398` ya Done) | `V11__class_waitlist_cancellation_policy.sql`, `ClassWaitlist{Controller,Service,Repository}`, `class_cancellation_hours`, `ClassWaitlistServiceTest`, `ClassWaitlistIntegrationTest`, `pz-classes.spec.ts` |

- Cada subtarea recibio un **comentario individual de evidencia** en la
  transicion a `Done` (PRs #38-#43/#47 y archivos/tests concretos).
- Certificacion sobre el HEAD actual: backend **247 tests, 0 fallos, 0 errores**
  y frontend **141 tests, 0 fallos**.
- **PPP-13 paso a `Done`**. Verificacion:
  `parent in (PPP-47, PPP-48, PPP-49) AND status != Done` → **0 resultados**.
- **PPP-479 (QA M12, 9 casos PT-PP-03) permanece `To Do` en Sprint 13**; no se
  cierra sin ejecutar los casos de prueba.
- El resto de epicos M01-M14 y las 16 subtareas abiertas de S1-S6 no se tocaron.
