## Phase 5 Complete: Entradas fuera de un bucle como rutinas propias (P3)

Una entrada que no está en un bucle deja de ser una dirección despachada. Su región (lo que domina con todas las entradas colgadas de una raíz común) pasa a ser una rutina, y quien entraba por número ahora la llama: es la llamada de cola que ya existía. La regla corre después de plegar los ciclos y antes del corte por tamaño. Los 8 juegos y JSW pasan con los mismos cuadros. M1 y M2 bajan en todos los que cambian. Con la opción A (Fernando, 2026-12-08) quedan dos reglas, cada una con una línea de javadoc que nombra a la otra:
- `RoutineManager.splitAtEntriesFromOutside` es la de los trucos de pila: corta la cola después de un retorno sacado o descartado.
- `ControlFlowStructuring.ownedByEntries` corta las demás entradas.

**Files created/changed:**
- `bytecode/.../generators/ControlFlowStructuring.java` (+36):
  - `ownedByEntries`, nuevo.
  - `sharingBytes`: sale de `straightRuns` (−1 ahí) y lo usan las dos.
  - Campo `entries`: las entradas que recibe el constructor, aparte de las raíces.
- `bytecode/.../generators/StateBytecodeGenerator.java` (+26):
  - `takeOutTheRegionsOfTheirEntries`, nuevo.
  - `entriesOf` y `structuringOf` salen de `cut`, que ahora los usa.
  - Se borró una línea comentada de `translate`, para que el método no pase su techo de cerco (120).
- `routines/.../RoutineManager.java` (−3):
  - `caughtBy`, nuevo: lo que ataja el marco de la rutina (aterrizajes, retornos descartados y lo que sigue a sus POP virtuales). Antes esa lista estaba armada a mano en `BytecodeGenerationContext.enteredByAddress`.
  - Javadoc de una línea en `splitAtEntriesFromOutside`.
  - Se borraron el `println("dfasfasf!!!!")` de `addRoutine` y el `println("agdgdag")` de `getRoutinesInDepth`, que quedó en una línea.
  - Pasa de 876 a 873: queda en su techo.
- `bytecode/.../helpers/BytecodeGenerationContext.java` (−4): `enteredByAddress` usa `caughtBy`.
- `translator/src/test/.../RecordedProgramTests.java` (+24): dos tests nuevos, uno reescrito, cinco esperados cambiados y el helper `callsTo`.
- **Neto de código:** +55 líneas. Está arriba de lo que estimaba el plan (+40 a −10): no se borra nada de `splitAtEntriesFromOutside` (opción A).

**Functions created/changed:**
- `ControlFlowStructuring.ownedByEntries(caught)`:
  - **Árbol:** usa los dominadores con todas las raíces que son nodos colgadas de −1 (reusa `immediateDominators` y `dominated`). Cada hijo de −1 encabeza una región.
  - **Regiones candidatas:** la cabeza no es la entrada de la rutina ni está en `caught`, la región no tiene partes y no comparte bytes con instrucciones de afuera.
  - **Regiones que terminan:** se calcula un punto fijo con las regiones que, dentro de la rutina, solo siguen en otras que terminan. No vuelven nunca.
  - **Regiones que salen:** las que terminan y empiezan en una entrada (`entries`), más las regiones que terminan a las que esas siguen.
  - Una dirección a la que solo va un salto por registro o un RET de la misma rutina es raíz, pero no entrada: no se toma por sí sola.
- `StateBytecodeGenerator.takeOutTheRegionsOfTheirEntries`:
  - Recorre una vez las rutinas que no son partes. `caught` = `caughtBy` + `catchPointsOfCallsIn`. Con `caughtBy` entran también las continuaciones de los POP virtuales, que la primera versión no tenía; en Sir Fred y Emlyn no cambia ninguna línea `ENTRIES` ni la clase.
  - Cada región sale con `routineManager.outline` y se saca de `outlined`, así queda como una rutina común. Es un olor conocido: `outline` arma una parte y acá se la deshace. Lo correcto sería que `RoutineManager` tenga un corte que no registre la parte.
  - `ancestorJumps` y `routinesThatMayUnwind` se calculan una vez por pasada y de nuevo solo después de una rutina que perdió regiones.
  - Imprime `ENTRIES` con `translation.reportRoutines`.
- `cut` usa `entriesOf` y `structuringOf`: mismo comportamiento.

**Tests created/changed:**
- Nuevo, en rojo primero: `aRoutineEnteredInItsMiddleByTheEmulatorOutsideALoopIsTwoMethodsWithoutDispatch`. A 8018 se entra con `CALL` a un `JP (HL)`, que la deja en `externalEntries`. Afirma dos métodos y ningún `setNextAddress`. Rojo: `expected:<8000 8010 80[18 80]30> but was:<8000 8010 80[]30>`.
- Reescrito, en rojo primero: `aRoutineEnteredInItsMiddleWhoseHeadJumpsPastTheEntryRunsFromBothEntries` (dos entradas cuyos caminos se juntan).
  - 8014 era de la rutina 8020 (`RoutineFinder`). La región donde se juntan, 8016, es la tercera rutina: `8000 8010 8016 8020`.
  - También afirma que no hay ningún `setNextAddress`.
  - Rojo: `expected:<8000 8010 80[16 80]20> but was:<8000 8010 80[]20>`.
- Las regiones que no salen se probaron con mutantes sobre tests que ya existían, que se pusieron en rojo:
  - **Vuelve a la rutina:** con el punto fijo cambiado por "todas terminan", `aRoutineEnteredInItsMiddleWhoseTailLoopsBackToItsHeadIsALoopInTheHeadsMethod` falla.
  - **Encabezada por un aterrizaje, una vuelta de llamada o un retorno descartado:** con `caught` vacío la batería da 20 fallas, 3 al ejecutar:
    - `membersOfALoopWhereAJumpBackLandsStayParts…` ("after $801F");
    - `aLoopComesBackAtTheReturnsOfItsCallsThatNonLocalReturnsGoBackTo` ("after $801B");
    - `theReturnOfACallAPartWentOutThroughIsDispatchedOnceAtTheStartOfItsLoop` ("no translated routine at 8200").
  - **Una entrada sin instrucción grabada no rompe el grafo:** sin filtrar las raíces por nodo, `aJumpOfCodeInAnotherBankIntoWhatTheStartingBankRunsAsOperandsIsKept` y `aJumpFromTheStartingBanksCodeIntoAnotherBanksCodeReachesThatBanksCopy` dan `NullPointerException` (C001 y C008).
- **Bytes compartidos**, nuevo, test armado en la revisión: `anEntryWhoseCodeSharesBytesWithAnotherStaysInItsRoutine`.
  - El `JP (HL)` de 8030 entra en 8040 y en 8043, que es `INC B` y a la vez el operando de `LD A,04`.
  - Afirma `8000 8030`, B=1 y A=4.
  - Rojo sin la condición `region.containsAll(shared…)`: parte en `[8040/2, 8043/1, 8044/1]` y da `NoSuchElementException`, porque `outline` deja a una región sin direcciones.
- Esperados cambiados. Los 6 [V] del plan; en todos una entrada pasa a ser rutina:
  - `aCallToAJumpThroughHlInTheGameCallsTheTarget`: `8000 8008 8030`.
  - `aConditionalJumpWhoseTargetIsRewrittenSwitchesOverTheTargets`: `8000 8018 8020 8023`.
  - `aRomRoutineReachedThroughARegisterJumpIsTranslated`: `10 20 8000`. El comentario dice ahora "a routine of its own".
  - `aJumpThroughARegisterIntoTheMiddleOfItsOwnRoutineGoesToThatLabel` → `…OutsideALoopGoesToARoutineThere`: `310 320 323 8000`.
  - `aRoutineEnteredInItsMiddleWhoseHeadJumpsPastTheEntryRunsFromBothEntries`: ver arriba.
  - `skoolDaze6921GoesBackToTheMainLoopOnlyWhereTheExplorationGoes`: `$6226` ya no despacha 691A con `isNextPC`, llama a `$691A()`; `$8000` llama a `$691A()` en vez de `setNextAddress(0x691A); $6226()`. Se va el envoltorio `$691A`. Es el mismo programa.
- Esperado cambiado fuera de la lista (el test es posterior al experimento): `anRstToTheMiddleOfItsOwnRoutineEntersItThere` → `anRstToTheMiddleOfItsOwnRoutineOutsideALoopCallsARoutineThere`. Da `26 28 8000`, y ahora afirma que **no** hay `isNextPC(0x0028)`: el RST llama a la rutina 0028.
- Mirado y descartado: la primera versión tomaba toda raíz, también los destinos de un salto por registro o de un RET de la misma rutina. Cambiaba 8 tests más, entre ellos tres cosas que tienen que seguir así:
  - en `anUnrolledLoopReenteredThroughCopies…StaysInThatRoutine`, el RL de R-Type quedaba en otra rutina;
  - en `aPushedAddressIsAPlantedContinuation` y en `aDispatchingReturnKeepsTheTargets…`, el RET pasaba de `DISPATCH` a `CONTINUATION`.

  Por eso salen solo las regiones de las entradas, como en el experimento.

**Verificación** (`runs/dm-f5-a` contra `runs/dm-f4-a`):
- **Lockstep:** los 8 juegos con los mismos cuadros: Emlyn 71451, Sir Fred 21576, Turbo Esprit 36888, Dynamite Dan 52879, Lords of Midnight 42451, Renegade 29994, Manic Miner 67812 y Bruce Lee 31264. JSW sin ningún contador cambiado. No hubo `Inconsistent stackmap frames` y los intentos no cambian.
- **Regiones que salen** (líneas `ENTRIES`): Sir Fred 35, Emlyn 16 (las mismas cantidades que el experimento), Bruce Lee 25, Turbo Esprit 17, Renegade 7, Dynamite Dan 2, Lords of Midnight 2, Manic Miner 0 y JSW 0.
- **Contadores:**

  | Juego | M1 | M2 | M3 | Método más grande | goto_w | Métodos | Chequeos de unwinding |
  |---|---|---|---|---|---|---|---|
  | Sir Fred | 120 → 87 | 167 → 105 | = 134 | 16846 → 16685 `$9F25_body` | 0 | 938 → 940 | 725 → 715 |
  | Emlyn | 76 → 62 | 93 → 73 | = 110 | = 31971 `$BA29_body` | 0 | 1423 → 1425 | 186 → 209 |
  | Turbo Esprit | 84 → 68 | 130 → 100 | = 127 | = 13445 `$8937` | 0 | 750 → 751 | 641 → 651 |
  | Renegade | 49 → 43 | 67 → 53 | = 73 | = 7048 | 0 | 291 → 292 | 200 → 201 |
  | Bruce Lee | 27 → 5 | 29 → 6 | = 28 | = 15778 | 0 | 121 → 124 | = 25 |
  | Dynamite Dan | 19 → 17 | 23 → 19 | = 25 | = | 0 | = | = |
  | Lords of Midnight | 5 → 3 | 7 → 4 | = 9 | = | 0 | = | = |
  | Manic Miner, JSW | = | = | = | = | 0 | = | = |

  - M2 no sube en ningún juego, así que no hace falta separar envoltorios de los otros sitios.
  - Los `switch` bajan: Sir Fred 32 → 27, Bruce Lee, Renegade y Turbo Esprit −1.
  - Suben los chequeos `unwinding()` en Emlyn (+23), Turbo Esprit (+10) y Renegade (+1). Medido en la revisión: los +23 de Emlyn y 8 de los +10 de Turbo Esprit son chequeos de cola redundantes (`invoke; unwinding(); ifeq L; return; L: return`). Los pone `RoutineBytecodeGenerator.afterInvoke`, que es anterior a esta fase, después de la llamada de cola a la rutina nueva. Sacarlos es una limpieza aparte.
- **Profundidad:** Emlyn y Sir Fred dan los mismos mínimos por tramo (Emlyn primero 2 y último 18; Sir Fred primero 7 y último 10).
- **Batería:** 371/0 (369 + 2 nuevos). Sir Fred y Emlyn con `caughtBy` (`runs/dm-f5-b`): mismas líneas `ENTRIES`, clases idénticas byte a byte a las de `dm-f5-a`, mismos cuadros.
- **cerco:** `bytecode` da 1 hallazgo, el mismo de antes (`Decompiler.routinesNamedIn`). `translate()` había pasado a 121 líneas, sobre un techo de 120, y se compensó. `routines` baja de 12 a 11: desaparece el de largo de `RoutineManager`, que queda en 873, su techo (antes 876). Los otros 11 son los de antes. Hay 7 autopsias pendientes, como antes.

**Cambios fuera de la letra del plan:**
- Las regiones se toman solo desde las entradas (`entriesFromOutside` + vueltas de llamadas, que igual son `caught`). Un destino de un salto por registro o de un RET de la misma rutina no alcanza: cambiaba la forma de las continuaciones plantadas (ver arriba).
- Las partes (tareas de un ciclo que quedan aparte por la condición prudente) no se parten: sus salidas están en `outlined`.
- La regla del experimento "una entrada a la que nada más salta sale también si sigue en el principio de la rutina o en otras entradas" no entró: el plan dice solo "sale la que solo sigue en regiones que también salen". Igual se llega a 35 y 16 regiones.

**Riesgos:**
- **`Routine.splitVirtualRoutines` es la regla de "una sola regla" que el plan llama `RoutineFinder`. La regla nueva no la cubre; Fernando decidió (2026-12-08) dejarla como está y revisarla en la fase 8.**
  - Corre al crear las rutinas virtuales, antes de `planEntries`.
  - Parte en los destinos de `JP`/`JR`/`DJNZ` fijos y de un RET que toma datos, cuando el salto viene de otra rutina. Corta hasta el fin del bloque, sin ninguna condición sobre el flujo (se ve en `aRoutineEnteredInTheMiddleFromAnotherRoutineIsSplitThere`).
  - La regla nueva no puede reemplazarla: no saca regiones en un bucle ni las que vuelven a la rutina.
  - (`RoutineFinder` en sí solo parte en destinos de `CALL`/`RST` y de llamadas simuladas: un destino de llamada empieza una rutina.)
- La regla corre después de `planEntries`, así que los hechos que dependen de qué rutina es dueña de qué no se recalculan para las rutinas nuevas: `dataConsumedBy` entre rutinas y `callContinuations`. El argumento de la revisión de por qué no hace falta:
  - Las regiones que salen son "terminales": no vuelven a la rutina. Toda entrada que agregaría un recálculo ya es la entrada de una rutina.
  - Los destinos de afuera ya los había partido `splitVirtualRoutines`.

  Los 8 juegos pasan. Igual es lo primero a mirar si uno de los 32 falla en la parada 2.
- En `ownedByEntries`, `next` se guarda también para las regiones que no son candidatas. Guardarlo solo para las candidatas no ahorra líneas, así que quedó así.
- El neto es +55.

**Review Status:** NEEDS_REVISION en la primera vuelta. Corregido: test de bytes compartidos, `caughtBy` (un solo dueño de lo que ataja el marco), `splitVirtualRoutines` como el punto de "una sola regla", chequeos de `unwinding()` medidos.

**Git Commit Message:**
```
feature: Make entries outside loops own routines

- Regions an entry dominates become routines when they never
  come back; jumps by number to them become tail calls
- Keep landings, call returns and dropped returns in the frame
- Leave entries only a register jump or own RET reaches
- splitAtEntriesFromOutside keeps the stack-trick cuts
- One owner for what a routine's frame catches: caughtBy
- Share the byte-overlap check with straight runs
- Remove debug prints and a commented line
```
