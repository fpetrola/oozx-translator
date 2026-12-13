# Estado: velocidad de las corridas del traductor

- **Current Phase**: ninguna. El plan está escrito y espera la revisión.
- **Plan Phases**: 0 de 6 (1, 2, 3a, 3b, 3c condicional, 4)
- **Last Action**: se escribió `velocidad-traduccion-plan.md` (2026-12-12).
- **Next Action**: fase 1 (`slot.sh`, `bench.sh`, `check-all` con `JOBS=2`). Al mismo tiempo, commitear 12e y el
  arreglo de Rainbow Islands. Después, la corrida de referencia sobre B.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 1 | Turnos de JVM pesada, `check-all` en paralelo, `-Xmx1500m`, banco de medición (solo `nightly`) | ✅ Hecha (scripts del nightly, fuera del repo) |
| 2 | Clave de huella solo con lo que corre la réplica; escritura atómica | ✅ Commiteada (807c248) |
| 3a | `findRoutineAt` con memo por dirección y sello de versión | ✅ 3a y 3b commiteadas; 3c no (ver notas) |
| 3b | Índices inversos de `instructions` y memo de `callSitesByTarget` | ✅ 3a y 3b commiteadas; 3c no (ver notas) |
| 3c | (condicional) memo de `flow`, `ancestorJumps` y `routinesThatMayUnwind` | ✅ 3a y 3b commiteadas; 3c no (ver notas) |
| 4 | Ganchos de grabación baratos (fetch y `StackAnalyzer`) | 🔄 Implementando |

## Mediciones (pared en s / RSS máximo), con `bench.sh`

| Momento | TR frío | TR tibio | Sir Fred frío | Sir Fred tibio | Rainbow frío | Rainbow tibio |
|---|---|---|---|---|---|---|
| Perfilado `cc849f4` (con JFR, `-Xmx3g`) | 99 | 14 | 82 | — | 266 | — |
| Base B (fase 1) | | | | | | |
| Después de 2 | | | | | | |
| Después de 3 | | | | | | |
| Después de 4 | | | | | | |

## Verificación byte a byte (14 juegos contra `runs/vel-ref`)

| Fase | Clases idénticas | `ENTRY`/`CUT` idénticas | Últimos cuadros | Batería | cerco | Huellas `.ser` |
|---|---|---|---|---|---|---|
| 2 | | | | | | ✅ Commiteada (807c248) |
| 3 | | | | | | ✅ 3a y 3b commiteadas; 3c no (ver notas) |
| 4 | | | | | | 🔄 Implementando |

## Decisiones del usuario (2026-12-12)
- P1: las fases 3 y 4 esperan los commits de 12e y Rainbow Islands; la fase 2 se escribe ya en un worktree desde cc849f4 y se aplica después; la fase 1 va ya.
- P2: RoutineManager: primero hacer lugar adentro; si no alcanza, preguntar antes de crear una clase.
- P3: SLOTS=2, JOBS=2, -Xmx1500m, MIN_FREE_MB=1300 (se revisan con la memoria medida la primera noche).
- P4: 3c se decide con el perfil después de 3b.
- P5: la clave de huellas incluye las clases de routines que la reproducción carga, aunque invalide más seguido.

## Fase 3 (2026-12-13)

- 3a (memo de `findRoutineAt`) y 3b (índices `fallenFrom` y `jumpSites`, reconstruidos cuando cambia una instrucción grabada). vel-f3b: 15 clases idénticas byte a byte a dm-ri; batería 412; cerco sin hallazgos nuevos; producción −21 líneas; `RoutineManager` 851/866.
- Bench intercalado (s): Target Renegade frío 98→84, tibio 13,6→8,6; Sir Fred frío 70→53, tibio inestable (23–40); Rainbow Islands frío 305→234, tibio 24,7→12,8.
- **Supuesto del plan falso:** la generación recalcula los destinos de salto de las instrucciones grabadas (`calculateJumpAddress`), así que un índice por destino queda viejo (cambió Renegade 128 en la primera prueba). Los destinos se leen en vivo y la memo de `callSitesByTarget` no se hizo. Para la parada 5: que `RoutineManager` se entere del recálculo, o que la generación no modifique lo grabado.
- 3c no: el frío sigue dominando (fase 4).
- Revisión: APPROVED; endurecimiento opcional (`membershipChanged()` cuando `growBlockTo` agranda un bloque) pasa a la fase 4.
