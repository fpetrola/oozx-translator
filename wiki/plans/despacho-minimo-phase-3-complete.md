## Phase 3 Complete: Ciclos enteros en la cabeza (con la condición prudente)

Las rutinas que se saltan entre sí en ciclo pasan a ser código del método de la cabeza, con saltos a etiquetas. `foldJumpCyclesIntoTheirHeads` corre antes del corte por tamaño y absorbe toda tarea salvo las que tienen un aterrizaje propio o descartan un retorno (la condición prudente). Esas quedan aparte como partes, hasta la fase 8. Se borraron el tope de la cabeza (`translation.headBytes`), `isStretchOf`, el corte "too big for one method" (que dejaba el ciclo como `runJumps`) y `foldedBytes` con sus constantes. Después del plegado, una cabeza que pasa `methodBytes` saca sus tramos rectos como en la fase 2. Los 8 juegos y JSW pasan con los mismos cuadros. Ningún juego tuvo `Inconsistent stackmap frames`.

**Files created/changed:**
- `bytecode/.../generators/StateBytecodeGenerator.java` (−32: el plegado va antes de `splitIfTooLargeForOneMethod`; fuera `maxHeadBytes`, `isStretchOf`, `foldedBytes`, `PART_BYTES`, `EXIT_BYTES` y el corte por tamaño del ciclo)
- `bytecode/.../generators/RoutineBytecodeGenerator.java` (−3: `tailJump` con etiqueta propia es `goTo`, +2; se compensó simplificando `addField`, −5, que tenía un `|| true` y un comentario muerto)
- `bytecode/.../generators/InstructionsBytecodeGenerator.java` (−3: `visitingRet` ya no pregunta por la etiqueta antes de `tailJump`, que ahora lo hace él; Sir Fred y Emlyn dan clases idénticas byte a byte a las de `dm-f3-a`, en `runs/dm-f3-b`)
- `routines/.../Routine.java` (0: `absorb` lleva los bloques y, con `handOverFacts`, los `virtualPop` y `returnPointsDropped`; se compensó sacando código muerto de `addBlock` y un comentario de `splitBlocksIfRequired`)
- `routines/.../RoutineManager.java` (0; sigue en 876: `merge` llama a `absorb`, y `pushedForReal` cambia dentro de su línea)
- `translator/src/test/.../RecordedProgramTests.java` (+256, casi todo textos esperados del descompilado; 4 tests menos y 2 nuevos)
- **Neto de código:** −38 líneas.

**Functions created/changed:**
- `StateBytecodeGenerator.foldJumpCyclesIntoTheirHeads`: la elección de cabeza y el caso de "salta a un ancestro" no cambian. Las partes son los miembros con `returnPointsDropped` o con un aterrizaje (`landingsOf`) dentro de ellos mismos. Todo lo demás se fusiona con `merge`. `hasParts(task)` ya no se pregunta: antes del corte ninguna rutina tiene partes.
- `Routine.absorb` (reusa `addBlock` y `handOverFacts`). `RoutineManager.merge` lo usa, así que también `outline` lleva ahora los hechos cuando vuelve a unir pedazos (antes se perdían los del resto que volvía a la madre).
- `RoutineBytecodeGenerator.tailJump`: después del caso de desenrollar a un ancestro, un destino con etiqueta en la rutina es `goTo`. Esto cubre la copia de una región reescrita que quedó en la misma rutina.
- `RoutineManager.pushedForReal` (tercer hueco): un PUSH que planta una continuación sigue siendo real si el RET que la toma también vuelve a quien llamó. Así el RET mira la pila (`dataValuesTakenBy`) en vez de saltar siempre a la continuación.
- Segundo hueco: sigue cerrado (89f6784). Después de fusionar, el `CALL` al interior propio se despacha (`isNextPC(0x8105)`).

**Tests created/changed:**
- Nuevos o reescritos, en rojo primero:
  - `routinesThatJumpToEachOtherInACycleAreOneMethodWithLabelsWhateverTheirSize`: tres rutinas en ciclo, una de 723 bytes, más grande que el tope viejo de 700. Reemplaza a los cuatro `aTaskOfALoop…`. Rojo: `expected:<8000 8100 8[]600> but was:<8000 8100 8[10A 810E 8]600>`.
  - `aLoopTooBigForOneJavaMethodIsOneMethodWithItsStraightRunsOut` (antes `…StaysAStateMachine`, ahora afirma lo contrario). Rojo: 8200 era otra rutina, con `runJumps`.
  - `aCallFromALoopIntoItsOwnMiddleEntersItThere` (antes `aCallFromATaskToItselfEntersTheLoopAtTheTask`, el caso E81E en 5D01 reducido). Rojo: 8105 era otra rutina.
- Rojos que dieron tests que ya existían, con el plegado y sin el arreglo de cada caso:
  - `theCopiesOfARewrittenJumpInALoopAreMembersOfTheLoop` (Sir Fred 9F62, región reescrita con su copia en la misma rutina): sin el arreglo de `tailJump` daba "11 translated routines nested in Java for 0 words: a jump became a call".
  - `aLoopWhoseMembersEachLeaveDataForTheNextOnesRet…` y `aDispatchingRetOfALoop…` (PUSH en una tarea, RET en otra, que además vuelve a quien llamó): sin el arreglo de `pushedForReal`, el RET iba a la continuación (z80 PC=8006, java PC=8100; z80 PC=8003, java PC=8100).
  - La condición prudente: sin ella, `renegade128At7C46…` falla al ejecutar ("22 translated routines nested in Java for 1 words") y cambia el texto de `renegadeF28C…`.
- Nuevo después de la revisión: `membersOfALoopWhereAJumpBackLandsStayPartsThatCatchTheirOwnCallsAndGoOnAtEachOtherAsExits`. Dos tareas que quedan aparte por la condición prudente (una rutina que llaman saca el retorno y vuelve a ellas). Afirma:
  - la cabeza aterriza en 8014 y no en 8018, el retorno de la llamada que la parte todavía espera (la regla que hizo crecer 9F25 de Sir Fred de 22 K a 56 K);
  - `returnsOfCallsInTakenByNonLocalReturns(loop, true)` es {801B}: la parte salió por su llamada de 8018 y no por la de 8015;
  - `$8014` no llama a su hermana `$8090` (Batman D1F1).

  Recupera lo que habían perdido `aLoopComesBack…` y `membersOfALoopThatJumpToEachOther…`, y le da a la condición prudente un test chico. Rojo:
  - sin el chequeo `exit.from() == site` de `returnsOfCallsInTakenByNonLocalReturns` da `[8094, 8018, 801B]`;
  - sin la salida de la parte en `tailJump` (`exit = -1`) falla al ejecutar, después de 8075.
- Esperados cambiados. En todos el programa nuevo es el mismo con las tareas adentro, y ninguno afloja la afirmación de marcos (la del paso 50 de `assertRunsLikeTheEmulator` no se tocó):
  - `aMemberThatLeavesAContinuation…`, `aLoopWhoseMembersEachLeaveData…`, `aRetOfTheLoopThatAlsoReturnsToCallers…`, `aDispatchingRetOfALoop…` y `twoCalledRoutinesThatJumpToEachOther…`. La parte que informaba con `return 0/1/-1` pasa a ser código de la cabeza con `peek()`/`pop()` o `return` en el lugar.
  - `routinesJumpingToEachOtherAroundAHeadAreALoopInTheHeadsMethod` (renombrado): afirma `8000 8100`, con la cabeza en la llamada.
  - `aRoutineEnteredInItsMiddleWhoseTailLoopsBackToItsHead…` (`8000 8010 8020`) y `aCallIntoTheMiddleOfALoopRoutineEntersItThere` (`8000 8020`).
  - `aLoopComesBackAtTheReturnsOfItsCallsThatNonLocalReturnsGoBackTo` (antes `aLoopComesBackAtTheReturnOfACallInOneOfItsTasksOnly…`). Con la tarea adentro, la cabeza aterriza en 8014 y en 8018. La regla "solo cuando la tarea salió por esa llamada" queda cubierta por el test nuevo.
- Esperados que cambiaron fuera de la lista del plan:
  - `aLoopEnteredInTheMiddleFromAnotherRoutineIsDispatchedOnceAtTheStart` (fase 1): 8109 era una tarea. Ahora el bucle es `while(true)` y no `do {`. El `isNextPC` sigue siendo uno y antes del bucle.
  - `aPartOfALoopNeverCallsItsSiblings…` → `membersOfALoopThatJumpToEachOtherWithoutItsHeadAreCodeOfTheHeadsMethod`: ya no hay partes, y afirma `8000 8100` con el texto nuevo.
- De la lista del plan siguen sin cambios: `droppingReturnAddresses`, `greatEscape691A…`, `renegadeF28C…`, `renegade128At7C46…`, `aRetRightAfterThePop…` y `aCalleeThatPopsItsReturnAndJumpsBack…`. Sus tareas tienen aterrizaje, así que quedan aparte por la condición prudente.

**Verificación** (`runs/dm-f3-a` contra `runs/dm-f2-e`):
- **Lockstep:** los 8 juegos dan los mismos cuadros (Sir Fred 21576, Turbo Esprit 36888, Emlyn 71451, Dynamite Dan 52879…). JSW sin ningún contador cambiado. No hubo `Inconsistent stackmap frames`. Los intentos de generación no cambian.
- **Contadores:**

  | Juego | M1 | M2 | M3 | Método más grande | goto_w | Métodos | Chequeos de unwinding |
  |---|---|---|---|---|---|---|---|
  | Emlyn | 93 → 76 | 162 → 159 | 111 → 110 | = 33588 `$BA29_body` (segundo: 24773 `$c0_9BBF`, nuevo) | 2 = | 1439 → 1423 | 225 → 186 |
  | Sir Fred | 124 → 120 | 226 → 231 | 138 → 134 | 10201 → 17368 `$9F25_body` | 0 | 751 → 938 | 795 → 725 |
  | Turbo Esprit | 87 → 84 | 184 → 189 | = 127 | = 16352 | 0 | 760 → 750 | 642 → 641 |
  | Renegade | 60 → 49 | 118 → 107 | 77 → 73 | = 7620 | 0 | 300 → 291 | 214 → 200 |
  | Dynamite Dan / Manic Miner | = | +1 / +1 | = | = | 0 | −1 / −1 | = |
  | Lords of Midnight, Bruce Lee, JSW | = | = | = | = | 0 | = | = |

  - Los `switch` bajan en todos los que cambian (Sir Fred 79 → 32, Emlyn 26 → 7).
  - Los números del plan (Sir Fred 264/145, Emlyn 199/90) se midieron sobre la base del experimento, con otra cuenta. Acá se compara contra dm-f2-e.
  - M2 sube en Sir Fred (+5) y en Turbo Esprit (+5) solo por los envoltorios `$XXXX() { setNextAddress(X); $cabeza(); }`, que `StateBytecodeGenerator.translate` crea para `externalEntries`, `dispatchedEntries` y `emulatedTargets`: los miembros fusionados a los que se entra por dirección ahora tienen uno.
    - Sir Fred: los envoltorios pasan de 74 a 83. Son nuevos `$68EE`, `$8C8A`, `$9D3A`, `$A3AA`, `$B7DB`, `$E9F9`, `$ECD9`, `$F122` y `$c0_9F62`. Salen 4 sitios de `runTranslated` (7E4D, 824F, 8645 y 9FBB).
    - Turbo Esprit: los envoltorios pasan de 69 a 76.
    - Sin contar los envoltorios, M2 baja: Sir Fred 152 → 148, Turbo Esprit 115 → 113. La duplicación la saca la fase 9 ("un solo lugar por dirección").
  - Los métodos de Sir Fred (751 → 938) son los tramos rectos de `$9F25`: con sus tareas adentro pasa los 1500 bytes y se corta.
  - Sube "cause in landing" en Turbo Esprit (+4): la cabeza ahora ataja los aterrizajes que antes atajaba el marco de la tarea.
- **chk.py:**
  - Emlyn 4 → 0 y Renegade 1 → 0.
  - Turbo Esprit 2 → 1 y Bruce Lee 1 = 1.
  - Sir Fred 7 → 9.
  - Todos los pares que marca chk.py, los 7 viejos y los 9 nuevos, son falsos positivos del recorrido lineal. La revisión siguió los `goto` después de cada `setNextAddress`, y todos llegan a un método que despacha la dirección: Sir Fred 231/231 y Turbo Esprit 189/189. No queda ninguna dirección sin despachar.
- **Profundidad:** los mínimos bajan. Emlyn: primero 2 → 1, último 22 → 18. Sir Fred: último 11 → 10.
- **Batería:** 368/0 (370 − 4 borrados + 2 nuevos).
- **cerco:** `bytecode` y `routines` dan la misma salida que en la fase 2: ningún hallazgo nuevo y los mismos techos (`RoutineBytecodeGenerator` 951 contra 954, `Routine` 406 contra 406).

**Cambios fuera de la letra del plan:**
- El caso de `tailJump` va después del de desenrollar a un ancestro y no primero, como en el experimento. Un salto que vuelve a un marco de arriba no puede ser un `goto` dentro del marco de abajo.
- `merge` lleva los hechos también cuando `outline` vuelve a unir pedazos.
- Para no crecer, se sacó código muerto de `addField` (`RoutineBytecodeGenerator`) y de `addBlock` (`Routine`).
- `visitingRet` delega en `tailJump` el salto a una etiqueta propia (sugerido en la revisión).

**Riesgos:**
- `$9F25_body` de Sir Fred pasa de 6,6 KB a 17,4 KB. Emlyn tiene un método nuevo de 24,8 KB (`$c0_9BBF`, la copia de una región con su ciclo) y `$BA29_body` sigue en 33588 con 2 `goto_w`. Ningún juego dio el error de cojen, pero el margen es el mismo que en la fase 2. Esto queda para la fase 4.
- La cabeza fusionada ataja aterrizajes que antes atajaba el marco de la tarea: es la causa de lo que advertía el comentario viejo de 9F25, cuando creció de 22 K a 56 K. Hoy entra, pero es lo primero a mirar si un juego crece.
- Para la fase 4: la condición de parada de 4b no se disparó. `$9F25_body` mide 17,4 KB, `$c0_9BBF` 24,8 KB, y `$BA29_body` 33588 bytes con 2 `goto_w`.
- `pushedForReal` deja reales más PUSH (los que toma un RET que también vuelve): más `peek()`/`pop()` en el lugar.
- No se extrajo `returnsConsumedBy.get(ret)…anyMatch(callSite -> callSite != -1)`, que está dos veces en `RoutineManager` (`pushedForReal` y `exitOf`): el método nuevo sumaba 3 líneas a un archivo que ya está en 876, sobre un techo de 873.

**Review Status:** NEEDS_REVISION en la primera vuelta (tests y documento). Corregido: test de las partes que quedan aparte, explicación de M2, javadoc de `handOverFacts` y `visitingRet`.

**Git Commit Message:**
```
feature: Fold jump cycles into one method

- Absorb every cycle member before cutting by size
- Keep apart members with own landings or dropped returns
- Drop the head byte limit and the runJumps size fallback
- Merging carries virtual pops and dropped return points
- A tail jump to an own label is a goto
- A push a returning RET also takes stays on the stack
- Remove dead code in addField and addBlock
```
