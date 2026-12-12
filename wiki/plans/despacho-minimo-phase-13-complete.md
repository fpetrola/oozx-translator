## Phase 13 Complete (limpieza): lo que nadie usa del runtime

**TL;DR:** se borraron 298 líneas del runtime (`SpectrumApplication`, `MiniZX`, `DefaultMiniZXIO`) y dos clases enteras (`SyncSpectrumApplication`, `sync/SyncChecker`), todo sin uso en el código generado, el catálogo, los tests y las herramientas de `nightly`. Generador sin cambios: las clases de `runs/dm-f13` son idénticas byte a byte a las de `runs/dm-f12d4` en los 7 juegos que esa corrida tradujo. Los 12 llegan a sus cuadros finales y M1/M2/M3/M3b son iguales a dm-f12d3. Tres candidatos del plan **no** se borran porque algo los sigue usando (ver "Lo que queda").

**Cómo se supo qué usa el código generado:** `javap -c -p` de las 14 clases de `dm-f12d3` (12 juegos, JSW, Bomb Jack) y de las 30 de `dm-b-close` (los 32 de la etapa B), y la lista de referencias `Method`/`Field` contra los miembros de `SpectrumApplication` y `MiniZX`. Para cada candidato se buscó además en `emulation/` (el catálogo compilado), en los tests, en los demás módulos y en `investigacion/tools/traduccion` (Lockstep, RunOne, depth-check, half, foot).

**Borrado (sin uso en ninguna de esas fuentes):**
- `SpectrumApplication`: `A_16`, `AF_8`, `B_16()`/`B_16(int)`, `C_16()`/`C_16(int)`, `BC_8`, `D_16`, `E_16`, `DE_8`, `H_16`, `L_16`, `HL_8` (accesores de una traducción vieja), `getMem`, `pair`, `getR`/`setR` (duplicados de `R()`/`R(int)`), `waitNanos`, `pc(char)`, los campos `methodStack`, `lastStackDepth`, `initial` y el campo `syncChecker`.
- `MiniZX`: los constructores `MiniZX(MiniZXIO)` y `MiniZX(MiniZXIO, Predicate)` (ninguna subclase los llama), `enterMethod`/`exitMethod` (vacíos), el código comentado de `pc` y `syncChecker.init(this)`.
- `SyncSpectrumApplication` (ninguna clase la extiende) y `sync/SyncChecker` (solo métodos por defecto; lo usaban el campo `syncChecker`, que solo llamaba a `init` vacío, y esa clase).
- `DefaultMiniZXIO.in2`: su único llamador era `SyncSpectrumApplication`.

**Se intentaron borrar y se volvieron a poner:**
- `IXL`, `IXH`, `IYL`, `IYH`, `IR`, `VIRTUAL`, `MEMPTR` (campos): el generador pide un campo por cada `RegisterName` (`RoutineBytecodeGenerator.addField`, `mm.field(name)`) aunque el bytecode emitido no los lea. Sin ellos falla la generación: 329 errores en `RecordedProgramTests` y 28 en `RoutinesTests`, todos `Field not found in Program: IXH`.
- `isIff()`: lo llaman el Lockstep de `nightly` (`check/Lockstep.java` y el de `depth-check`, ya compilado) y `half/`.

**Lo que queda (candidatos del plan que siguen en uso):**
- `isOwnAddress(int...)`, `ownAddress(int...)`, `isOwnAddress(StackException, ...)`, `ownAddress(StackException, ...)`: el generador actual no los emite (ni en los 14 de hoy; `isOwnAddress([I)Z`/`ownAddress([I)I` solo en las clases viejas de dm-b-close), pero las fuentes del catálogo (`minizx/emulation/*.java`, que se compilan) los llaman en 28 archivos. Se borran cuando el plan de la fuente regenere el catálogo (decisión F). Ídem `StackException`: además la tiran `MiniZX.interrupt` y `Game.java`.
- `runJumps`: ningún juego lo genera (ninguna clase de dm-f12d3 ni de dm-b-close tiene `runJumps`; ningún log tiene `LOOP kept as runJumps`). Pero el generador lo sigue alcanzando por el último recurso que Fernando decidió dejar en la parada 2 (`Code limit reached` → `splitBiggestRoutine` → `splitRoutineAt` → `cut`, que sin partes corta por bloques y arma ciclos de saltos) y por el reintento de Fernflower de `getDecompiledSource`; lo cubre `aJumpNeverTakenIntoTheMiddleOfAnInstructionOfAJumpCycleMemberIsNotTranslated`.
- Partes de varias salidas (`Outlined.reports`, el `switch` de `callPart`, las partes que devuelven `int`): ningún juego de los 14 ni de los 32 tiene una (ninguna línea `CUT` con dos salidas o `leaves`; ningún método `int $X()` en dm-f12d3; ningún `CODE LIMIT` en dm-b-close ni en dm-f12d3). Las produce solo `ControlFlowStructuring.outlines`, que llama `splitRoutineAt`: el mismo último recurso y el reintento de Fernflower, y 8 tests de la batería (`translateRejecting`). La decisión I se cumple para el bytecode, pero borrarlas cambia el comportamiento de esos dos caminos: queda para decidir (opciones en el reporte).
- Propiedades de traducción: las cuatro que lee el código (`methodBytes`, `reportRoutines`, `reportJumpCycles`, `skipDecompile`) las usan scripts o tests. `blockBytes`, `directJumps`, `splitEntries` y `wholeLoops` aparecen solo en scripts viejos de `nightly`, y el código ya no las lee.
- Causas de `reportEntries`/`reportRunTranslated`: las cinco siguen apareciendo (causa 4, parte, en 6 entradas de dm-f12d3). `jumpsOutsideTheFlow` no aparece como fuente de ningún `RT` en los 14, pero es un concepto vivo de `RoutineManager`.

**Archivos:**
- `translator/.../minizx/SpectrumApplication.java` (−105)
- `translator/.../minizx/MiniZX.java` (−25)
- `translator/.../minizx/DefaultMiniZXIO.java` (−14)
- `translator/.../minizx/SyncSpectrumApplication.java` (borrado, −108)
- `translator/.../minizx/sync/SyncChecker.java` (borrado, −46)
- **Neto de la fase:** código **−298**, tests 0. No se reusó nada: solo se borró.

**Tests:** ninguno nuevo ni borrado; ningún test afirmaba solo cosas borradas. Batería (`RecordedProgramTests,RoutinesTests,SpectrumApplicationTest,CodeVersionsTest` con el reactor): 407 corridos, 0 fallas, 3 salteados.

**Verificación** (`runs/dm-f13`, mismos pasos que dm-f12d3, sobre f46cfe1 más este cambio):
- Últimos cuadros: Emlyn 71451, Sir Fred 21576, Turbo Esprit 36888, Dynamite Dan 52879, Lords of Midnight 42451, Renegade 29994, Manic Miner 67812, Bruce Lee 31264, Head over Heels 174364, Renegade 128 111690, Zynaps 75680, Skool Daze 133033: todos iguales. JSW y Bomb Jack traducen.
- Clases idénticas byte a byte a dm-f12d4 (Emlyn, Sir Fred, Head over Heels, Renegade 128, Zynaps, Skool Daze, JSW). Contra dm-f12d3 difieren solo en lo que la versión final de 12d (f46cfe1) cambió después de esa corrida: `start`/`interruptTo` comparan `pagedCopy(var1)`, y Dynamite Dan, Manic Miner y JSW ya no tienen el `interruptTo` que solo llamaba a `jump` (por eso M5 `jump` baja en uno en esos tres).
- M3, M3b y M2 iguales a dm-f12d3 en los 14. `depth/` (Sir Fred, Emlyn, Renegade, `emlyn-6e0e`, `renegade-f28c`) idénticos a dm-f12d3.
- cerco: `routines` 11, `bytecode` 1, `translator` 1154 (lo mismo que la base). El check reescribe solo `.cerco/sealed/`; no se tocó a mano.

**Herramienta afectada (fuera del repo):** `investigacion/tools/traduccion/check/LiveStep.java` llama `game.getR()`. Ningún script la usa; si se vuelve a usar, cambiar por `game.R()`.

**Review status:** pendiente.

**Git Commit Message:**
```
chore: Remove runtime members nothing calls

- Drop the register accessors of an old translation (A_16, HL_8 and
  the rest), getMem, pair, getR/setR, waitNanos and pc(char) from
  SpectrumApplication, with the fields only they used
- Drop the MiniZX constructors no subclass calls, the empty
  enterMethod/exitMethod hooks and commented-out code
- Delete SyncSpectrumApplication and SyncChecker, which no class
  extends or implements beyond no-op defaults, and DefaultMiniZXIO.in2,
  which only they called
```
