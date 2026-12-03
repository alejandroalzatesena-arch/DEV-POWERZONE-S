# Auditoria de subtareas en Jira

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
