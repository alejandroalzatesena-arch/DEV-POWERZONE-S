# PowerZone

Plataforma de gestion integral para gimnasios: registro de miembros, rutinas
personalizadas, seguimiento de progreso, membresias, pagos, control de acceso y
analitica. Proyecto academico del programa **ADSO - SENA**, construido por
sprints con Scrum.

## Stack

| Capa | Tecnologia |
|---|---|
| Frontend | Angular 22 (standalone, signals, zoneless) + SCSS |
| Backend | Java 21 + Spring Boot 3.5 (monolito modular) |
| Base de datos | PostgreSQL 16 + Flyway |
| Servicio de IA | Python 3.12 + FastAPI |
| Tiempo real | WebSocket nativo |
| Documentacion de API | OpenAPI 3 + Swagger UI |
| Infraestructura | Docker Compose + GitHub Actions |

## Estructura

```
backend/       API REST, seguridad y logica de dominio
frontend/      Aplicacion Angular y design system
ai-service/    Microservicio de recomendaciones con FastAPI
docs/          Arquitectura, modelo de datos, ramas y sprints
```

## Puesta en marcha

### Todo con Docker

```bash
cp .env.example .env
docker compose up --build
```

| Servicio | URL |
|---|---|
| Web | http://localhost:4200 |
| API | http://localhost:3000 |
| Swagger UI | http://localhost:3000/api/docs |
| Salud | http://localhost:3000/api/v1/health |
| Servicio de IA | http://localhost:8000/health |

### Backend por separado

Requiere JDK 21 y una instancia de PostgreSQL accesible.

```bash
cd backend
mvn spring-boot:run
```

Variables principales: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`,
`DB_PASSWORD`, `JWT_SECRET`, `CORS_ORIGINS`, `PAYMENTS_WEBHOOK_SECRET` y
`STRIPE_SECRET_KEY`. El detalle esta en `.env.example`,
`backend/src/main/resources/application.yml` y `docs/PAYMENTS.md`.

### Frontend por separado

```bash
cd frontend
npm install
npm start
```

El proxy de desarrollo redirige `/api` hacia `http://localhost:3000`.

### Servicio de IA

```bash
cd ai-service
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

## Comandos utiles

| Objetivo | Comando |
|---|---|
| Compilar y probar backend | `cd backend && mvn -B verify` |
| Compilar frontend | `cd frontend && npm run build` |
| Ejecutar pruebas de frontend | `cd frontend && npm test` |
| Levantar base de datos | `docker compose up -d db` |
| Aplicar migraciones | Automatico al iniciar el backend (Flyway) |

## Calidad

- **Conventional Commits** con referencia Jira (`Refs: PPP-000`).
- **Rama por funcionalidad** y pull request obligatorio hacia `develop`.
- **CI** con backend, frontend y servicio de IA en cada push y PR.
- **Errores de API** en formato RFC 7807 (`ProblemDetail`).
- **Migraciones inmutables**: los cambios de esquema se agregan como nuevas
  versiones de Flyway.

Ver `docs/BRANCHING.md` y `docs/COMMITS.md` para el detalle del proceso.

## Documentacion

| Documento | Contenido |
|---|---|
| `docs/ARCHITECTURE.md` | Vision, modulos, multi-tenant y decisiones |
| `docs/DATA-MODEL.md` | Tablas y reglas de persistencia |
| `docs/PAYMENTS.md` | Contrato de pagos, pasarela, membresias y PCI-DSS |
| `docs/SPRINT-MAPPING.md` | Alcance y estado de cada sprint |
| `docs/PROGRESS-TRACKING.md` | Avance actual, Sprint 7 y reconciliacion historica |
| `docs/JIRA-SUBTASK-AUDIT.md` | Auditoria de duplicados, canonicos y Sprint 7 |
| `docs/JIRA-HISTORICAL-AUDIT.md` | Reconciliacion de las 79 subtareas abiertas de S1-S6 |
| `docs/BRANCHING.md` | Ramas, PR, releases y protecciones |
| `docs/COMMITS.md` | Convencion de mensajes y trazabilidad |

## Estado del proyecto

Entrega acumulada hasta **Sprint 7 / v0.9.0** (corte actualizado 2026-12-04,
cierre anual 2026-12-16):

- Historico S1-S6: **169 / 185 subtareas Done (91,4%)** tras la reconciliacion
  del 2026-12-04; quedan **16 abiertas** con deuda documentada.
- Sprint 7 (acceso, asistencia y aforo): **27 / 27 subtareas Done**. Las 26
  subtareas de acceso estan cerradas y PPP-239 se descarto por falta de
  hardware; PPP-242 (modo offline) se traslado al Sprint 8.
- Historias S1-S6: **16 / 16 Done**, incluida PPP-21 "Registro de Pagos
  (Backend)".
- Deuda historica abierta: cifrado en reposo, correo real, estado completado
  por ejercicio, CD, almacenamiento/media, catalogo ampliado y notificaciones.
  Detalle en `docs/JIRA-HISTORICAL-AUDIT.md`.

| Sprint | Fechas | Estado |
|---|---|---|
| 0 - Foundation | 05 - 11 oct 2026 | Cerrado |
| 1 - Autenticacion y usuarios | 12 - 18 oct 2026 | Cerrado |
| 2 - Rutinas | 19 - 25 oct 2026 | Cerrado |
| 3 - Pagos y membresias | 26 oct - 01 nov 2026 | Cerrado |
| 4 - Administracion y CI | 02 - 08 nov 2026 | Cerrado (v0.5.0, tag sprint-4) |
| 4.1 - Complemento M4 | 09 - 15 nov 2026 | Cerrado (v0.6.0, tag sprint-4.1) |
| 5 - Biblioteca y creador | 16 - 22 nov 2026 | Cerrado (v0.7.0, tag sprint-5) |
| 6 - Tracking | 23 - 29 nov 2026 | Cerrado (v0.8.0, tag sprint-6) |
| 7 - Control de acceso | 30 nov - 16 dic 2026 | En curso (27/27 Done al 4 dic; cierra el 16 dic con v0.9.0, tag sprint-7) |
| 8 - Clases y reservas | 17 dic 2026 - 06 ene 2027 | Planificado |
| 9 - Notificaciones | 07 - 27 ene 2027 | Planificado |
| 10 - Inventario y guias | 28 ene - 17 feb 2027 | Planificado |
| 11 - IA y marketing | 18 feb - 10 mar 2027 | Planificado |
| 12 - Reportes y cierre | 11 - 31 mar 2027 | Planificado (entrega final) |

Los sprints 8 a 12 quedan planificados en Jira para el cierre del 31 de marzo
de 2027.

### Control de acceso (Sprint 7)

- QR dinamico firmado con HMAC-SHA256, TTL configurable y token de un solo uso;
  el miembro lo muestra en `/app/access`.
- Recepcion escanea con la camara desde `/app/reception`; el primer escaneo
  registra entrada y el segundo salida.
- Aforo en tiempo real e historico por hora en `/app/attendance`, con capacidad
  maxima por sede y bloqueo de fila para evitar sobrecupo por concurrencia.
- Auditoria de intentos ALLOW/DENY y administracion de dispositivos autorizados
  en `/app/access-devices` (SUPER_ADMIN).
- Reconciliacion manual del aforo (PPP-448): `POST
  /api/v1/attendance/occupancy/reconcile` cierra sesiones abiertas obsoletas y
  audita la accion; boton «Reconciliar aforo» en `/app/attendance`.
- Agregados operativos (PPP-444): `GET
  /api/v1/attendance/occupancy/aggregates?from&to&granularity=hour|day` con
  entradas/salidas, miembros unicos, pico y promedio, y tabla en
  `/app/attendance`.
- Endpoints: `GET /api/v1/me/access-qr`, `POST /api/v1/access/validate`,
  `GET /api/v1/access/attempts`, `GET|POST /api/v1/access/devices`,
  `PATCH /api/v1/access/devices/{id}`, `GET /api/v1/attendance`,
  `GET /api/v1/attendance/occupancy`,
  `GET /api/v1/attendance/occupancy/history` y
  `GET /api/v1/attendance/occupancy/aggregates`.
- Pruebas: backend **210 tests, 0 fallos, 0 omitidos** (Testcontainers contra
  PostgreSQL 16 real) y frontend **122 tests, 0 fallos** en 27 archivos.

### Complemento M4 (Sprint 4.1)

- Multi-tenant: tenant por JWT, override X-Gym-Id solo para SUPER_ADMIN, RLS PostgreSQL y CRUD/config de gimnasios.
- Administraci?n: KPIs, gesti?n de usuarios/roles/estado y CRUD de planes por gimnasio.
- Reportes: ingresos, usuarios y rutinas con filtros y exportaci?n CSV/PDF/XLSX.

### Modulo de pagos

- Pasarela simulada (`SandboxPaymentGateway`) con checkout alojado y webhook
  firmado con HMAC-SHA256 para desarrollo y demostracion.
- `StripePaymentGateway` se activa automaticamente al definir
  `STRIPE_SECRET_KEY`; el resto de la aplicacion no cambia.
- Planes, metodos de pago, historial paginado, estado de membresia y
  comprobante PDF (OpenPDF).
- Idempotencia por `payment_events.event_id` y activacion de membresia en la
  misma transaccion del webhook.
- Variables nuevas: `PAYMENTS_WEBHOOK_SECRET`, `PAYMENTS_CHECKOUT_MINUTES`,
  `PAYMENTS_MAX_ATTEMPTS`, `PAYMENTS_EXPIRING_DAYS`, `PAYMENTS_CHECKOUT_LIMIT`.
  El detalle esta en `docs/PAYMENTS.md`.

## Equipo

| Integrante | Rol |
|---|---|
| Alejandro Alzate | Lider tecnico y arquitectura |
| Juan Jose Guarumo | Backend |
| Juan Diego | Frontend |

## Licencia

Uso academico. Proyecto formativo SENA ADSO, 2026.
