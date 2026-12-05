# Seguimiento del corte de avance (2 de diciembre de 2026)

> Actualizado el **4 de diciembre de 2026** con el avance real del Sprint 7 y
> la reconciliacion de las subtareas historicas de S1-S6.

## Reconciliacion 2026-12-04 (estado actual)

Se auditaron las **79 subtareas historicas abiertas** de los sprints 1 a 6
contra codigo y pruebas automatizadas: **63 se cerraron con evidencia** y **16
siguen abiertas**. El total historico S1-S6 queda en **169/185 Done**.

| Sprint | Done | Total |
|---|---:|---:|
| S1 - Auth y usuarios | 25 | 27 |
| S2 - Rutinas | 18 | 20 |
| S3 - Pagos | 30 | 32 |
| S4.1 - Complemento M4 | 34 | 34 |
| S5 - Biblioteca y creador | 35 | 42 |
| S6 - Tracking | 27 | 30 |
| **Total S1-S6** | **169** | **185** |

- Sprint 7: **27/27 Done**. Las 26 subtareas de acceso estan cerradas; PPP-239
  se descarto (`sin-hardware`) y PPP-242 se traslado al Sprint 8.
- Historias: **20 `Done`** de 40, incluida PPP-21 "Registro de Pagos (Backend)".
- Inventario Jira: **466 issues**; 404 subtareas (217 `Done`, 187 abiertas) y
  40 historias (20 `Done`, 20 abiertas).
- Las 16 abiertas son: PPP-59, 258, 279, 282, 71, 74, 78, 349, 350, 424, 428,
  431, 432, 365, 382 y 385. Motivos y evidencia en
  `docs/JIRA-HISTORICAL-AUDIT.md`.

El resto de este documento describe el **corte historico del 2026-12-01** y se
conserva como registro. Ese corte midio un subconjunto de 161 subtareas
(PPP-305..PPP-465); el proyecto completo tiene hoy 404.

Fuente de verdad: Jira **PPP - PowerZone Project Planing**. El corte historico
uso 161 subtareas (79 backend, 47 frontend y 35 de QA).

El corte acordado mide el avance de **desarrollo** (backend + frontend = 126
subtareas); las subtareas de QA se reportan por separado.

| Ámbito | Done | Total | Avance |
|---|---:|---:|---:|
| Backend | 56 | 79 | 70,9% |
| Frontend | 33 | 47 | 70,2% |
| Desarrollo (corte) | 89 | 126 | 70,6% |
| QA (revisión cruzada) | 0 | 35 | 0% |

Estado del corte historico (2026-12-01): **89 subtareas Done** y **72 pendientes**
dentro del rango PPP-305..PPP-465. Las 12 historias del corte (PPP-22..PPP-33)
están `Done`. En Jira, PPP-34, PPP-35 y PPP-36 ya figuran `Done`, aunque varias
de sus subtareas siguen `To Do`; esa inconsistencia se documenta abajo.

## Actualizacion Sprint 7 (2026-12-04)

El alcance funcional del Sprint 7 (acceso QR, asistencia y aforo) son **26
subtareas**. Tras revisar el codigo y las pruebas se actualizo Jira con evidencia
real:

| Estado | Cantidad | Subtareas |
|---|---:|---|
| Done | 27 | Las 26 subtareas de acceso (PPP-240, 241, 243, 244, 245, 246, 247, 248, 249, 250, 251, 252, 253, 438, 439, 440, 441, 442, 443, 444, 445, 446, 447, 448, 449, 450) + PPP-239 (`sin-hardware`) |
| Diferida | 1 | PPP-242 (modo offline, trasladada al Sprint 8) |

- **Cerradas el 2026-12-04:** PPP-441/446/450 con specs Angular y pruebas de
  concurrencia; PPP-444 con el endpoint de agregados operativos; PPP-448 con la
  reconciliacion manual del aforo; PPP-253 con niveles/badges y la notificacion
  proactiva diferida al Sprint 9.
- **Fuera de alcance:** PPP-239 `Done` (`sin-hardware`) y PPP-242 diferida al
  Sprint 8.
- **Subtareas ajenas al Sprint 7:** PPP-389, 390, 392, 393, 419, 403, 406, 407,
  408 y 410 pertenecen a PPP-34/35/36 (progreso, comidas y alimentos). Se
  verifico que **no estan en el Sprint 7** y permanecen en sus historias de
  origen.

Evidencia: modulo `app.powerzone.access`, migracion `V8`, endpoints
`/attendance/occupancy/reconcile` y `/attendance/occupancy/aggregates`, y
pantallas `access-qr`, `reception`, `attendance` y `access-devices`. Suite
backend: **210 tests, 0 fallos, 0 omitidos** (Testcontainers ejecutados contra
PostgreSQL 16); frontend: **122 tests, 0 fallos** en 27 archivos.

Inventario Jira tras el cierre del 2026-12-04: **466 issues**; 404 subtareas
(217 `Done`, 187 abiertas) y 40 historias (20 `Done`, 20 abiertas).

## Subtareas Done (89)

PPP-305, PPP-306, PPP-307, PPP-310, PPP-312, PPP-313, PPP-314, PPP-315,
PPP-316, PPP-317, PPP-319, PPP-320, PPP-321, PPP-322, PPP-323, PPP-324,
PPP-325, PPP-326, PPP-328, PPP-329, PPP-330, PPP-331, PPP-332, PPP-333,
PPP-334, PPP-335, PPP-337, PPP-338, PPP-339, PPP-340, PPP-341, PPP-342,
PPP-343, PPP-345, PPP-346, PPP-347, PPP-348, PPP-351, PPP-352, PPP-354,
PPP-355, PPP-356, PPP-357, PPP-358, PPP-359, PPP-360, PPP-362, PPP-363,
PPP-364, PPP-366, PPP-367, PPP-368, PPP-370, PPP-371, PPP-372, PPP-373,
PPP-374, PPP-375, PPP-377, PPP-378, PPP-379, PPP-380, PPP-381, PPP-383,
PPP-384, PPP-386, PPP-387, PPP-388, PPP-391, PPP-402, PPP-404, PPP-405,
PPP-409, PPP-411, PPP-412, PPP-413, PPP-414, PPP-415, PPP-416, PPP-417,
PPP-418, PPP-420, PPP-421, PPP-422, PPP-423, PPP-426, PPP-427, PPP-429,
PPP-430.

Además, las subtareas heredadas PPP-17, PPP-18, PPP-19, PPP-20, PPP-58,
PPP-235, PPP-466 y PPP-467 ya estaban `Done` antes del corte.

## Subtareas pendientes (72)

PPP-308, PPP-309, PPP-311, PPP-318, PPP-327, PPP-336, PPP-344, PPP-349,
PPP-350, PPP-353, PPP-361, PPP-365, PPP-369, PPP-376, PPP-382, PPP-385,
PPP-389, PPP-390, PPP-392..PPP-401, PPP-403, PPP-406..PPP-408, PPP-410,
PPP-419, PPP-424, PPP-425, PPP-428, PPP-431..PPP-465.

## Replanificación aplicada

Las fechas y la asignación a sprints se ajustaron una sola vez para eliminar
solapes: Sprint 4.1 (2026-11-09 → 2026-11-15), Sprint 7 (2026-11-30 →
2026-12-16) y entrega final en Sprint 12 (2027-03-31). Las 15 historias del
corte y sus subtareas se reasignaron al sprint correspondiente del nuevo
calendario; no se reescribió el contenido de los sprints ya cerrados.
