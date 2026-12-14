# Estado: velocidad de las corridas del traductor

- **Current Phase**: Completo (fases 1, 2, 3a, 3b y 4).
- **Plan Phases**: 5 de 6 (3c no se hace por ahora)
- **Last Action**: fase 4 commiteada (2026-12-13).
- **Next Action**: la corrida final de los 32 juegos del plan de despacho mínimo usa todo esto. Pendientes: 3c y la memo de `callSitesByTarget` (parada 5); sacar la cadena muerta `ExecutionTracker`/`growBlockTo`; guarda `address & 0xffff` y test de `copyEntries`/`restoreEntries` cerca de FFFF.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 1 | Turnos de JVM pesada, `check-all` en paralelo, `-Xmx1500m`, banco de medición (solo `nightly`) | ✅ Hecha (scripts del nightly, fuera del repo) |
| 2 | Clave de huella solo con lo que corre la réplica; escritura atómica | ✅ Commiteada (807c248, con bef9a76 juntos) |
| 3a | `findRoutineAt` con memo por dirección y sello de versión | ✅ Commiteada (3761fe9) |
| 3b | Índices inversos de `instructions` y memo de `callSitesByTarget` | ✅ Commiteada (3761fe9), sin la memo de `callSitesByTarget` (ver Fase 3) |
| 3c | (condicional) memo de `flow`, `ancestorJumps` y `routinesThatMayUnwind` | ⬜ No se hace por ahora (el frío domina; ver notas) |
| 4 | Ganchos de grabación baratos (fetch y `StackAnalyzer`) | ✅ Commiteada |

## Mediciones (pared en s / RSS máximo), con `bench.sh`

| Momento | TR frío | TR tibio | Sir Fred frío | Sir Fred tibio | Rainbow frío | Rainbow tibio |
|---|---|---|---|---|---|---|
| Perfilado `cc849f4` (con JFR, `-Xmx3g`) | 99 | 14 | 82 | — | 266 | — |
| Después de 2 (intercalado, antes de 3) | 97,9 / 739 | 13,6 / 720 | 69,9 / 681 | 39,2 / 679 | 304,9 / 735 | 24,7 / 703 |
| Después de 3 (intercalado) | 83,9 / 739 | 8,6 / 693 | 52,9 / 710 | 40,1 / 676 (inestable: 22,9 en otra vuelta) | 234,0 / 731 | 12,8 / 770 |
| Antes de 4 (intercalado, otra vuelta) | 81,9 / 737 | 8,7 / 716 | 83,4 / 750 | 26,3 / 696 | 312,2 / 721 | 14,5 / 735 |
| Después de 4 (intercalado) | 59,6 / 725 | 9,0 / 728 | 48,1 / 814 | 26,1 / 689 | 201,1 / 740 | 15,7 / 711 |

## Verificación byte a byte (contra `runs/dm-ri`, que hace de referencia en lugar de `runs/vel-ref`)

| Fase | Clases idénticas | `ENTRY`/`CUT` idénticas | Últimos cuadros | Batería | cerco | Huellas `.ser` |
|---|---|---|---|---|---|---|
| 2 | ✅ (`dm-ri`: 14 juegos idénticos a `dm-f12e2`) | — (no se comparó) | ✅ | ✅ 410 | — (no se corrió) | huellas recalculadas por el cambio de clave |
| 3 | ✅ 15 de 15 (`vel-f3b`) | ✅ (solo cambia el orden de algunas `LOOP`, igual que entre dos corridas del código viejo) | ✅ 13 de 13 | ✅ 412 | sin hallazgos nuevos | n/a |
| 4 | ✅ 15 de 15 (`vel-f4`, en frío) | ✅ (mismo conjunto; orden de `LOOP` como entre corridas viejas) | ✅ 13 de 13 | ✅ 414 | sin hallazgos nuevos (3 resueltos) | mismo contenido canónico en 15 grabaciones (`FootprintDump`) |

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

## Fase 4 (2026-12-13)

- Gancho de fetch sin arreglo por instrucción (`recordVersion` compartido con `combine`); `StackAnalyzer` con arreglos de 0x10000, visitantes fijos y atajos `slotsAdded`/`lastTopAt`; se borró `emulateRecording`. Neto de producción 0.
- En frío: Target Renegade −27 %, Sir Fred −42 %, Rainbow Islands −36 %. En tibio no cambia.
- Revisión: APPROVED. Menores: el listener de escritura indexa sin `& 0xffff`; falta un test de `copyEntries`/`restoreEntries` cerca de FFFF.
- El endurecimiento `membershipChanged()` no hizo falta: `ExecutionTracker` nunca se crea y esa rama no agranda bloques.
