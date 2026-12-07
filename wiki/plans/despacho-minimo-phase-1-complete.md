## Phase 1 Complete: Saltos directos (fuera regiones y copias)

Un salto dentro de un método va a la etiqueta de su destino, y cada dirección a la que se entra desde afuera se despacha una sola vez, al principio. Las regiones y las copias se borraron. El conjunto de direcciones por las que se entra a un método ahora tiene un solo dueño, `BytecodeGenerationContext`, que leen el despacho y `runTranslated`. Los 8 juegos de verificación pasan, y M1 baja mucho (Sir Fred 583 → 124, Emlyn 318 → 131, Manic Miner 203 → 31). Antes de la fase, en `89f6784`, se commiteó aparte el arreglo del segundo hueco.

**Files created/changed:**
- `bytecode/.../generators/ControlFlowStructuring.java` (−152: regiones, copias y `reachable`)
- `bytecode/.../generators/RoutineBytecodeGenerator.java` (1025 → 954, debajo del techo de 956)
- `bytecode/.../generators/StateBytecodeGenerator.java` (−8)
- `bytecode/.../generators/InstructionsBytecodeGenerator.java` (−1)
- `bytecode/.../helpers/BytecodeGenerationContext.java` (+50: dueño de "se entra por dirección")
- `routines/.../RoutineManager.java` (0; sigue en 876)
- `translator/src/test/.../RecordedProgramTests.java`, `RoutinesTests.java`

**Functions created/changed:**
- `BytecodeGenerationContext.enteredByAddress`, `jumpedToByAddress`, `jumpedToFromOutside`, `emulatedTargets` (precalculado con `runsInTheEmulator`)
- `RoutineBytecodeGenerator.goTo` (parte → `callPart`, si no, etiqueta), `entriesOf`, `dispatchEntries`, `reportEntries` (sin causa 3 ni `tail=`), `enter` (una dirección sin instrucción va al emulador)
- `RoutineManager.isEnteredAt` y `entriesFromOutside`
- Borrados: `structure`, `components`, `chooseCopies`, `stretch`, `tail`, `copy`, `bytesToCopy`, `regions`, `headerFor`, `Region`, `regionsOfEntry`, `copies`, `reachable`, `emitCopy`, `dispatchRegion`, `copyStarts`, `copyLabels`, `mayUnwindAt`, `translation.copyBytes`

**Tests created/changed:**
- Nuevos, todos en rojo primero:
  - `aLoopEnteredInTheMiddleIsEnteredByAJumpToItsLabelThere`
  - `nestedLoopsEachEnteredInTheMiddleAreEnteredByJumpsToTheirLabels`
  - `aLoopEnteredInTheMiddleFromAnotherRoutineIsDispatchedOnceAtTheStart`
  - `aPartEntryOnlyItsParentJumpsToThroughARegisterIsDispatchedForTheRunTime`
- Control estructural `assertEveryAddressCarriedIntoAMethodIsDispatchedThere`, dentro de cada `translate()`.
- Reemplazados o fundidos: los dos `aLoopEnteredInTheMiddle…`, los dos `nestedLoops…` y `anEntryTheHeaderOfItsLoopDispatches…`.
- Renombrados: `aCycleTheHead…IsEnteredAtBothByJumps` y `theReturnOfACall…IsDispatchedOnceAtTheStartOfItsLoop`.
- 10 esperados reescritos a mano que el plan tenía en la fase 3. En todos, la entrada del método es también la cabecera de un bucle, y ahora se despacha una vez antes del bucle en lugar de en cada vuelta.

**Verificación** (`runs/dm-f1-c` contra `runs/dm-f1-fix`):
- **Lockstep:** pasan los 8 juegos con los mismos cuadros, y JSW traduce bien. M6 de Sir Fred y Emlyn sin cambios.
- **M1 y M2 bajan en todos:**

  | Juego | M1 | M2 |
  |---|---|---|
  | Sir Fred | 583 → 124 | 610 → 228 |
  | Emlyn | 318 → 131 | 438 → 212 |
  | Turbo Esprit | 206 → 96 | 373 → 195 |
  | Manic Miner | 203 → 31 | 238 → 61 |
  | Renegade | 95 → 60 | 164 → 120 |
  | JSW | 14 → 6 | 20 → 12 |

- **Lo que sube, con su explicación:**
  - Regiones irreducibles, por ejemplo Emlyn 1 → 26 y Turbo Esprit 0 → 28. Es lo esperado con saltos directos, y no es condición de commit.
  - El método más grande de Emlyn: 33563 → 60365 bytes (`$963E`), y un `goto_w`. Es un riesgo para las fases 2 a 4.
  - M3 de Renegade 76 → 77: una entrada de parte a la que se entra de verdad por dirección.
- **Direcciones que se llevan a un método que no las despacha:** queda una en Sir Fred (`0x78FC`) y una en Emlyn (`0xFD20`). Las dos son de antes de la fase y van en un `fix` aparte.
- **Batería:** 357/0.
- **cerco:** `routines` igual que la base. `bytecode` baja de 5 a 1.
- **Neto de código:** −182 líneas.

**Review Status:** APPROVED (Queen of Hearts, en Fable, después de dos vueltas de revisión: entradas de `runTranslated` sin despacho, y la regla del interior limitada a las partes).

**Git Commit Message:**
```
feature: Jump straight to labels inside a method

- Delete regions and copies from the control flow structuring
- Dispatch each address entered from outside once, at the start
- Own the addresses entered by address in the generation context
- Check that every address carried into a method is dispatched
```
