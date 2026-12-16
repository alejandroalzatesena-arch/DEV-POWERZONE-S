# Auditoria de subtareas en Jira

> **Actualizado el 2026-12-04.** Las cifras de este documento son el snapshot
> del 2026-12-03 (limpieza de duplicados y Sprint 7). La reconciliacion final de
> las 79 subtareas historicas esta en `docs/JIRA-HISTORICAL-AUDIT.md`: **63
> cerradas con evidencia y 16 abiertas**, total S1-S6 **169/185 Done**.

Fecha: 2026-12-03
Proyecto: PPP (PowerZone)
Alcance: subtareas de las historias PPP-17 a PPP-36 y PPP-44 a PPP-46

## Resumen

| Metrica | Valor |
|---|---|
| Subtareas totales | 245 |
| `Done` | 91 |
| En grupos duplicados | 38 |
| Pendientes unicas (sin duplicado) | 116 |
| Grupos de duplicados | 10 |
| Issues a cerrar como duplicado | 28 |

El dato de `89 Done / 72 pendientes de 161` que usa `docs/PROGRESS-TRACKING.md` corresponde solo a las 15 historias PPP-22 a PPP-36. Las historias legacy PPP-17 a PPP-21 y las de acceso PPP-44 a PPP-46 quedan fuera de ese conteo.

## Distribucion por sprint

| Sprint | Subtareas | Done | En grupos duplicados | Pendientes unicas |
|---|---|---|---|---|
| S1 - Auth | 27 | 1 | 5 | 21 |
| S2 - Rutinas | 20 | 0 | 3 | 17 |
| S3 - Pagos | 32 | 10 | 7 | 15 |
| S4.1 - Complemento M4 | 34 | 23 | 5 | 6 |
| S5 - Biblioteca | 42 | 21 | 9 | 12 |
| S6 - Tracking | 30 | 19 | 5 | 6 |
| S7 - Control de acceso | 60 | 17 | 4 | 39 |
| S0, S4 | 0 | 0 | 0 | 0 |

## Grupos de duplicados

Los duplicados vienen de la importacion inicial: el mismo texto se repitio en cada historia como plantilla generica.

| Tema | Issues | Conservar | Cerrar |
|---|---|---|---|
| JWT + refresh tokens | 2 | PPP-57 | PPP-61 |
| RBAC | 4 | PPP-58 (Done) | PPP-62, PPP-86, PPP-90 |
| Frontend base | 6 | PPP-63 | PPP-67, PPP-77, PPP-87, PPP-95, PPP-106 |
| Motor de generacion de rutinas | 3 | PPP-64 | PPP-93, PPP-99 |
| Esquema multi-tenant | 2 | PPP-66 | PPP-88 |
| Crear API base | 11 | PPP-70 | PPP-76, PPP-80, PPP-83, PPP-92, PPP-98, PPP-100, PPP-102, PPP-104, PPP-108, PPP-110 |
| Cifrado de datos sensibles | 2 | PPP-71 | PPP-73 |
| Integrar pasarela de pagos | 2 | PPP-72 | PPP-75 |
| Biblioteca + multimedia | 4 | PPP-79 | PPP-81, PPP-94, PPP-96 |
| Tracking de progreso | 2 | PPP-101 | PPP-105 |

Total a cerrar: **28**. Total conservado: **10**.

## Canonicales que representan trabajo ya entregado

Estos se conservan y, tras verificacion, deberian pasar a `Done` con evidencia:

| Issue | Tema | Evidencia en el repositorio |
|---|---|---|
| PPP-57 | JWT + refresh | modulo `auth`, `JwtService`, tests |
| PPP-58 | RBAC | `SecurityConfig`, roles y `PreAuthorize` (ya esta `Done`) |
| PPP-63 | Frontend base | app Angular con rutas y build |
| PPP-64 | Motor de rutinas | `RoutineGeneratorService` y tests |
| PPP-66 | Esquema multi-tenant | V1-V8 con `gym_id` y RLS |
| PPP-70 | API base | 62 endpoints en OpenAPI |
| PPP-72 | Pasarela de pagos | modulo `billing` y `SandboxPaymentGateway` |
| PPP-79 | Biblioteca de ejercicios | modulo `library` |
| PPP-101 | Tracking de progreso | modulo `progress` y graficos |
| PPP-71 | Cifrado de datos sensibles | **Sin verificar** |

## Trabajo real pendiente en Sprint 7

Tras descontar los 4 duplicados (PPP-106, PPP-105, PPP-108, PPP-110), el Sprint 7 queda en **39 subtareas pendientes unicas**:

- PPP-34: 4 pendientes (graficos ya implementados; revisar cierre)
- PPP-35: 2 pendientes
- PPP-36: 6 pendientes
- PPP-44: 9 pendientes (acceso por QR)
- PPP-45: 9 pendientes (asistencia)
- PPP-46: 9 pendientes (aforo)

## Acciones propuestas

1. Cerrar los **28 duplicados** con comentario "Duplicado de PPP-XX" y etiqueta `duplicado`.
2. Verificar y marcar `Done` los **8 canonicales entregados** (todos menos PPP-71).
3. Revisar PPP-71 (cifrado de datos sensibles): confirmar si esta implementado o si sigue pendiente.
4. Recalcular el avance real con el inventario limpio.
5. Solo entonces corregir la fecha del Sprint 5 y decidir el cierre de sprints anteriores.

## Riesgos

- Cerrar un issue es reversible via transicion, pero deja rastro en el historial.
- Los duplicados conservan su historia; nada se borra.
- Si un canonical se marca `Done` sin verificar el codigo, se repite el problema que estamos corrigiendo.

## Ejecucion 2026-12-03

### Duplicados cerrados

Se cerraron **28** subtareas con transicion a `Done`, etiqueta `duplicado` y comentario que apunta al issue canonico. Verificado: las 28 responden `status = Done`.

| Canonico | Duplicados cerrados |
|---|---|
| PPP-57 | PPP-61 |
| PPP-58 | PPP-62, PPP-86, PPP-90 |
| PPP-63 | PPP-67, PPP-77, PPP-87, PPP-95, PPP-106 |
| PPP-64 | PPP-93, PPP-99 |
| PPP-66 | PPP-88 |
| PPP-70 | PPP-76, PPP-80, PPP-83, PPP-92, PPP-98, PPP-100, PPP-102, PPP-104, PPP-108, PPP-110 |
| PPP-71 | PPP-73 |
| PPP-72 | PPP-75 |
| PPP-79 | PPP-81, PPP-94, PPP-96 |
| PPP-101 | PPP-105 |

### Canonicos verificados y marcados `Done`

Se transicionaron 9 subtareas legacy que ya estaban entregadas en el repositorio, con comentario de evidencia:

| Issue | Evidencia |
|---|---|
| PPP-57 | modulo `auth`, `JwtService`, refresh tokens, tests |
| PPP-58 | `SecurityConfig`, RBAC (ya estaba `Done`) |
| PPP-63 | app Angular con rutas y build |
| PPP-64 | `RoutineGeneratorService` y tests |
| PPP-66 | migraciones V1-V8 con `gym_id`, RLS y FORCE RLS |
| PPP-70 | 62 endpoints en OpenAPI `/api/docs` |
| PPP-72 | modulo `billing`, `SandboxPaymentGateway` |
| PPP-79 | modulo `library` |
| PPP-101 | modulo `progress` y `ProgressServiceTest` |

**PPP-71** "Implementar cifrado de datos sensibles" queda en `To Do` con etiqueta `pendiente-verificacion`: solo existe hashing de contrasenas con BCrypt, no cifrado de datos sensibles a nivel de aplicacion.

### Estado del tablero

- **Sprint 5** (id 8): fechas corregidas de `2027-01-29 -> 2027-02-13` a **`2026-11-16 -> 2026-11-23`** (16 al 22 de noviembre en Bogota).
- **Sprint 7** (id 10): **iniciado** (`state = active`) con fechas `2026-11-30 -> 2026-12-17T04:59Z` (cierre 16 de diciembre en Bogota).
- Sprints 0 a 6 permanecen en `future` en Jira. No se cerraron en masa porque cada cierre reubica las subtareas abiertas y es irreversible.

## Estado real tras la limpieza

| Metrica | Valor |
|---|---|
| Subtareas totales | 245 |
| `Done` | 127 |
| `To Do` | 118 |
| De las `To Do`, etiquetadas como obsoletas/duplicadas/diferidas | 11 |
| De las `To Do`, trabajo unico en Sprint 7 | 36 |
| De las `To Do`, historicas sin verificar | 71 |

### Sprint 7: 36 subtareas unicas en alcance

| Historia | Pendientes | Detalle |
|---|---|---|
| PPP-34 Graficos | 4 | PPP-389, PPP-390, PPP-392, PPP-393 |
| PPP-35 Comidas | 1 | PPP-419 (pruebas) |
| PPP-36 Alimentos | 5 | PPP-403, PPP-406, PPP-407, PPP-408, PPP-410 |
| PPP-44 Acceso QR | 8 | PPP-240, PPP-241, PPP-243, PPP-244, PPP-438, PPP-439, PPP-440, PPP-441 |
| PPP-45 Asistencia | 9 | PPP-245 a PPP-248 y PPP-442 a PPP-446 |
| PPP-46 Aforo | 9 | PPP-249 a PPP-253 y PPP-447 a PPP-450 |

Fuera de alcance: PPP-239 (descartado, sin hardware) y PPP-242 (diferido al Sprint 8).

### Hallazgo pendiente: subtareas historicas nuevas

Las historias de los sprints 1 a 6 tienen una segunda generacion de subtareas detalladas (por ejemplo PPP-257 a PPP-291, PPP-270 a PPP-284, PPP-292 a PPP-300) que **siguen en `To Do`** aunque el codigo y los tests existen segun `docs/SPRINT-MAPPING.md`.

No se marcaron en masa porque la regla del proyecto es no pasar a `Done` sin verificar codigo y tests uno por uno. Quedaban **71 subtareas historicas sin verificar**; la reconciliacion del 2026-12-04 cerro 63 de las 79 abiertas y dejo 16 con deuda documentada (`docs/JIRA-HISTORICAL-AUDIT.md`).

## Correccion al conteo anterior

El informe inicial decia "116 pendientes unicas". Tras cerrar duplicados y verificar canonicos, el numero real es:

- **36** pendientes unicas de Sprint 7 (26 de acceso + 10 ajenas al alcance).
- **71** historicas sin verificar (sprints 1 a 6).
- **11** etiquetadas como obsoletas, diferidas o pendientes de verificacion.

## Actualizacion 2026-12-04: Sprint 7 con evidencia

Se reviso el codigo y las pruebas del modulo de acceso y se cerro el alcance
funcional con comentario de evidencia por subtarea:

| Estado | Cantidad | Subtareas |
|---|---:|---|
| Done | 27 | Las 26 de acceso (PPP-240, 241, 243, 244, 245, 246, 247, 248, 249, 250, 251, 252, 253, 438, 439, 440, 441, 442, 443, 444, 445, 446, 447, 448, 449, 450) + PPP-239 (`sin-hardware`) |
| Diferida | 1 | PPP-242 (modo offline, trasladada al Sprint 8) |

- **PPP-441/446/450:** cerradas con specs Angular (`access-qr`, `reception`,
  `attendance`, `access-devices`) y prueba de concurrencia del check-in
  (`OccupancyConcurrencyIntegrationTest` + orden de bloqueo en
  `AccessServiceTest`).
- **PPP-253:** niveles y badges implementados; notificacion proactiva diferida
  al Sprint 9.
- **PPP-444:** endpoint `/attendance/occupancy/aggregates` y UI de resumen.
- **PPP-448:** endpoint `/attendance/occupancy/reconcile` y boton de
  reconciliacion con auditoria.
- **Suma de control:** las 10 subtareas de PPP-34/35/36 (389, 390, 392, 393,
  419, 403, 406, 407, 408, 410) se verificaron fuera del Sprint 7 y siguen en
  sus historias de origen.
- **Fuera de alcance:** PPP-239 `Done` (sin hardware) y PPP-242 al Sprint 8.

Inventario Jira al 2026-12-04 tras el cierre: **466 issues**; 404 subtareas
(217 `Done`, 187 abiertas) y 40 historias (20 `Done`, 20 abiertas).

## Actualizacion 2026-12-04: reconciliacion historica

Se auditaron una por una las 79 subtareas historicas abiertas de S1-S6 contra
codigo y pruebas. Resultado: **63 cerradas con comentario de evidencia** y
**16 abiertas** con comentario de faltante.

| Sprint | Done final | Total | Abiertas |
|---|---:|---:|---:|
| S1 - Auth y usuarios | 25 | 27 | 2 |
| S2 - Rutinas | 18 | 20 | 2 |
| S3 - Pagos | 30 | 32 | 2 |
| S4.1 - Complemento M4 | 34 | 34 | 0 |
| S5 - Biblioteca y creador | 35 | 42 | 7 |
| S6 - Tracking | 27 | 30 | 3 |
| **Total** | **169** | **185** | **16** |

Abiertas: PPP-59, 258, 279, 282, 71, 74, 78, 349, 350, 424, 428, 431, 432,
365, 382 y 385. El detalle por issue y la evidencia estan en
`docs/JIRA-HISTORICAL-AUDIT.md`. Las historias de S1-S6 quedan en 15 `Done` al
momento de esa reconciliacion; el cierre posterior de PPP-21 (2026-12-04) lleva
el total a 16 `Done`. Los sprints siguen en `future` para no falsear la fecha de
cierre.
