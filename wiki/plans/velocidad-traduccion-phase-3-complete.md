# Fase 3 completa: índices de `RoutineManager` (3a y 3b)

## Qué cambió

**3a. `findRoutineAt` con memo.** `owners` (`Map<Integer, Optional<Routine>>`) guarda la respuesta por
dirección. Se reemplaza por un mapa nuevo en `membershipChanged()`, que llaman `addRoutine`, `removeRoutine`,
`reset`, `Routine.addBlock` y `Routine.removeBlocks`. Los `split` y `join` de bloques siempre pasan por alguno
de esos métodos. El barrido de primera coincidencia sigue siendo la única definición.
- `Routine.getBlocks()` devuelve una vista no modificable. `Routine.findRoutineAt`, que devolvía `this`, se borró.
- `ExecutionTracker` no lo usa nadie (es código muerto), así que no hace falta invalidar ahí.
- Primero se probó con los arreglos `seenAt`/`ownerAt` del plan. cerco dio un hallazgo nuevo (`kept-by-index`
  en `findRoutineAt(int)`). El mapa, en cambio, no da hallazgos y es más corto.

**3b. Índices inversos de `instructions`.** Se construyen perezosos cuando cambia `instructionEdits`. Lo suben
`recordInstruction`, `forgetCode` y `reset`.
- `fallenFrom` (dirección siguiente → sitios que caen ahí) reemplaza el barrido de `isEnteredFromOutside`.
  También da los candidatos de caída de `entriesFromOutside` y de `splitAtEntriesFromOutside`.
- `jumpSites`: los sitios con destino fijo. **El destino se lee en vivo, no se indexa.**
  - Motivo: los generadores recalculan el destino al generar (`JumpLabelVisitor` e
    `InstructionsBytecodeGenerator` llaman a `calculateJumpAddress()` sobre las instrucciones grabadas).
  - Ejemplo en Renegade 128: el `JR` de 70AF pasó de 704C a 7121, y el `CALL S` de 7034 pasó de 87CE a 1DFE.
  - Un índice por destino quedaba viejo. La primera corrida con ese índice cambió `Renegade128.class` (`ENTRY 70E2 7121`
    perdió `cause=1`, apareció `ENTRY 844F 87CE`). Las variantes con los arreglos por partes lo ubicaron en los
    índices de 3b, no en el memo de 3a.
  - Lo que no cambia es la clase y el largo de la instrucción, así que `jumpSites` y `fallenFrom` son exactos.
  - Sobre `jumpSites` se reescriben `isJumpedIntoFromOtherRoutine`, `isReturnPointOfCallFromOutside`, los
    candidatos de `entriesFromOutside` y `splitAtEntriesFromOutside`, `entriesInto` y `reachesOnlyItsOwnTail`.
- **El memo de `callSitesByTarget` no se hizo**, por la misma razón: el destino de un `Call` cambia al generar.
  `BytecodeGenerationContext` conserva el memo que ya tenía.

Para hacer lugar dentro de `RoutineManager` (P2):
- `reset` agrupa los `clear` por tipo de colección;
- `createVirtualRoutines` queda en una línea, con el `reduce(false, Boolean::logicalOr)` que ya usa `RealCodeBytecodeCreationBase`;
- `Outlined.exit` usa un stream con la misma semántica (la primera coincidencia exacta y, si no hay, la primera por dirección);
- el grafo de `jumpCycleComponents` usa `Graphs.addEdgeWithVertices`;
- se borró un javadoc duplicado.

## Tests (`RoutinesTests`)
- `findRoutineAtFollowsSplitsMergesAndRemovals`: compara `findRoutineAt` contra el barrido del test después de
  un `split`, un `merge`, un `splitAt` y un `removeRoutine`. Falla si `membershipChanged` no invalida.
- `inverseIndexesAnswerAsTheScansDidAlsoWhenATargetIsRecomputed`: compara `callSitesByTarget`,
  `entriesFromOutside`, `isEnteredFromOutside` e `isJumpedIntoFromOtherRoutine` contra los barridos viejos
  (oráculos del test). Lo hace en tres momentos: después de explorar, después de `forgetCode` +
  `recordInstruction`, y después de cambiar el destino de un salto con `setJumpAddress`.
  - Falla si no se sube `instructionEdits`.
  - Falla si el destino se congela al indexar.
- Batería: `OK (412 tests)`.

## Verificación byte a byte (`runs/vel-f3b` contra `runs/dm-ri`)
- 15 clases (`work/*.class` y `controls/JetSetWilly.class`): las 15 idénticas.
- Líneas `ENTRY|CUT|LOOP|RT|JUMP CYCLE`: el mismo conjunto en los 14 logs más JSW.
  - Solo cambia el orden de algunas líneas `LOOP`. Ese orden también cambia entre dos corridas del código viejo:
    Renegade 128 de `dm-ri` contra `vel-f3-before`, con 4 líneas `LOOP` y ninguna otra.
- Últimos cuadros y `STOP`: idénticos en los 13 locksteps, todos con `rzx finished`.
- cerco, en una copia (`runs/vel-f3-cerco/new3`): los mismos hallazgos que el código de HEAD (11 en `routines` y 1
  en `bytecode`, todos ya existentes) y ninguno nuevo.
  - Quedan resueltos `handed-out-whole` de `getBlocks()` y los dos `return null` de `findRoutineAt`.
  - En la copia, el techo de `RoutineManager` baja de 866 a 851.

## Líneas
- `RoutineManager.java`: +50 / −65 (neto −15), de 866 a 851 líneas, contra el techo de 866.
- `Routine.java`: +4 / −10 (neto −6).
- Código de producción: neto −21. Tests: +111.
- Lo que se reusó: `fixedJumpTarget`, `fallsThrough`, `addressAfter` y `jumpsTo` (como filtro), el idioma
  `reduce(false, Boolean::logicalOr)` y `Graphs.addEdgeWithVertices` de jgrapht.

## Medición
Pared en s / RSS en MB, con `bench.sh`.
- La ronda intercalada (`runs/vel-f3b/bench2.out`) es la comparable.
- La primera ronda de "antes" corrió con la otra sesión y con mis compilaciones activas: es ruido.

| | TR frío | TR tibio | Sir Fred frío | Sir Fred tibio | Rainbow frío | Rainbow tibio |
|---|---|---|---|---|---|---|
| Antes, intercalado | 97.9 / 739 | 13.6 / 720 | 69.9 / 681 | 39.2 / 679 | 304.9 / 735 | 24.7 / 703 |
| Después, intercalado | 83.9 / 739 | 8.6 / 693 | 52.9 / 710 | 40.1 / 676 | 234.0 / 731 | 12.8 / 770 |
| Antes, 1.ª ronda (ruidosa) | 164.2 / 801 | 29.3 / 726 | 170.8 / 687 | 50.0 / 680 | 282.8 / 719 | 24.4 / 686 |
| Después, 1.ª ronda (`vel-f3b-bench/bench.out`) | 83.3 / 716 | 10.4 / 720 | 57.6 / 699 | 22.9 / 699 | 287.5 / 726 | 16.8 / 715 |

Sir Fred tibio no es estable entre rondas con el mismo código (22.9 y 40.1). Hay que repetirlo antes de sacar
conclusiones.

## Pendiente para decidir
- 3c (P4) se decide con el perfil.
- Para indexar los destinos y memorizar `callSitesByTarget`, `RoutineManager` tendría que enterarse cuando un
  generador recalcula un destino. Si no, esos recálculos tendrían que dejar de mutar las instrucciones grabadas.
  Hoy la salida depende de ese recálculo (Renegade 128 87CE/1DFE).
