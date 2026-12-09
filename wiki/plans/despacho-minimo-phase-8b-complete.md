## Phase 8b Complete: fuera la condición prudente; la fase 5 saca también las regiones de un aterrizaje

Toda tarea de un ciclo se absorbe en su cabeza: con el marco que ataja elegido por la pila (8a), una tarea donde aterriza un desenrollado o que descarta un retorno ya no tiene que quedar aparte como parte. La fase 5 pierde su exclusión de pila (`caught`): una región que termina sale como rutina propia aunque la encabece un aterrizaje, un retorno descartado o la vuelta de una llamada. Para que el marco la siga atajando, un retorno descartado cuyo destino es el principio de la región queda en la rutina de la que sale: su marco ataja por la pila y llama a la región. Eso lo decide `handOverFacts`, única dueña de a qué rutina va un retorno descartado. Los 12 juegos pasan con los mismos cuadros y JSW traduce. M1 baja en 12 de 13 (Sir Fred 87 → 52, Emlyn 62 → 57). `splitAtEntriesFromOutside` y `splitVirtualRoutines` quedan: los dos siguen cortando cosas que la regla nueva no toma (abajo).

**Files created/changed:**
- `bytecode/.../generators/StateBytecodeGenerator.java` (334 → 327, −7; sin techo de archivo; `split` pasa −1):
  - `foldJumpCyclesIntoTheirHeads`: se borra la condición prudente y la lista `parts`; todo miembro que no es la cabeza se fusiona con `merge`. La línea `LOOP` del reporte da los miembros en vez de las partes.
  - `takeOutTheRegionsOfTheirEntries`: ya no arma `caught` (`caughtBy` + `catchPointsOfCallsIn`).
- `bytecode/.../generators/ControlFlowStructuring.java` (270 → 264, −6): `ownedByEntries()` sin parámetro ni la condición `!caught.contains(head)`; se borra `whole()`, que solo usaban las tareas como partes.
- `bytecode/.../generators/RoutineBytecodeGenerator.java` (894 → 894, 0; techo 894): `pushesReturnAddress` dice explícito el caso del trampolín: `(callee == null ? trampoline : mayUnwind(topParent(callee))) || …`. No se usó la forma `trampoline || callee != null && …` de la revisión: cuando el destino es a la vez una rutina traducida y un trampolín (`call` invoca la rutina), esa forma empujaría siempre; la elegida da el mismo resultado que antes en todos los casos y no depende de que `mayUnwind(null)` sea cierto.
- `routines/.../RoutineManager.java` (873 → 867, −6; techo 873, cerco lo bajó a 867):
  - `outline` parte con `parent.split(first, entry)`: el padre llama a la pieza en `entry`.
  - `splitAtEntriesFromOutside`: javadoc al día (ya no espera la regla de pila); `followsAVirtualPop(a)` se reemplaza por `isVirtualPop(addressBefore(a))`, que es lo mismo (`addressBefore` da −1 cuando no hay instrucción y ningún POP está en −1).
- `routines/.../Routine.java` (406 → 399, −7; techo 406):
  - `handOverFacts(routine, calledAt)`: un retorno descartado pasa a `routine` cuando `routine` tiene su destino, salvo en `calledAt`, donde este marco llama a `routine` y lo ataja; si ninguna de las dos tiene el destino, queda donde estaba. Antes cada corte o fusión borraba de las dos rutinas los retornos cuyo destino no tenían, y con eso un segundo corte del mismo padre perdía el retorno de la primera región (ver el test nuevo).
  - `split(address, calledAt)`; `createRoutineFromSplit`, `absorb`, la exploración (`RoutineFinder`), el reintento por bloques (`StateBytecodeGenerator.split`) y la cola de `outline` pasan −1.
  - Se borró código muerto de `addInstructionAt` (−9): el `println("eb55")`, las dos ramas `System.out.hashCode()` y una llamada comentada. cerco da por resuelto el `if-chain` de `addInstructionAt`.
- `routines/.../RoutineFinder.java` (406 → 406): `split(startAddress, -1)`.
- `bytecode/.../generators/helpers/BytecodeGenerationContext.java` (130 → 130): `mayUnwind` sin la cláusula `routine == null ||`, que ya nadie usaba.
- `translator/src/test/.../RecordedProgramTests.java` (9497 → 9502): un test nuevo, uno reescrito, uno de `antes`, uno renombrado y siete esperados.
- `translator/src/test/.../RoutinesTests.java` (2191 → 2200): cinco esperados; las afirmaciones de límites de rutina pasan a una línea por test (`layout`).
- **Neto de código:** −26 (SBG −7, Routine −7, CFS −6, RM −6, RBG 0, RoutineFinder 0, BytecodeGenerationContext 0). El plan estimaba −15 a −60.
- **Reuso:** `merge` para absorber las tareas; `outline` como único corte de una región; `emitUnwound` / `tailJump` (el bloque que ataja y llama a una rutina sin etiqueta propia) para atajar la región que sale; `returnPointsDropped` y `handOverFacts` como único lugar que decide a qué rutina va un retorno descartado (se le agrega el caso del principio de la pieza y deja de borrar lo que no reparte); `isVirtualPop` y `addressBefore` en la regla vieja.

**Functions created/changed:**
- `Routine.handOverFacts(routine, calledAt)`: con la regla vieja ("va con la rutina que tiene el destino") el retorno descartado del principio de la región iba a la pieza, y ahí el único que lo atajaba era la pieza misma, que nadie llama antes del desenrollado. Sin el caso de `calledAt` la batería da 3 fallas al ejecutar (abajo). La primera versión de 8b lo resolvía con un `keepDroppedReturnsAt` aparte que `outline` llamaba al final: era un segundo dueño, y el `handOverFacts` del corte siguiente del mismo padre lo deshacía.
- `ControlFlowStructuring.ownedByEntries()`: sin exclusiones de pila. Siguen fuera la entrada de la rutina, las regiones con partes y las que comparten bytes con afuera.

**Tests created/changed** (`RecordedProgramTests`):
- Nuevo `theLandingOfAStackResetIsARoutineTheFrameThatCatchesItCalls` (Zynaps: 8030 guarda el SP, la rutina que llama lo repone y el `RET` de 8043 sigue): afirma que 8043 es rutina, que `$8030` no despacha 8043 con `isNextPC` y que `$8030` llama a `$8043`. **Rojo en HEAD**: `8000 8010 8030 803A expected:<32835> but was:<32816>` (8043 sigue dentro de 8030).
- Reescrito `membersOfALoopWhereAJumpBackLandsStayParts…` → `membersOfALoopWhereAJumpBackLandsAreCodeOfTheHeadsMethod`: afirma que 8014 es del bucle, que no hay partes (`outlined` vacío), que el bucle ataja 8018 y que `returnsOfCallsInTakenByNonLocalReturns(loop, true)` es vacío. **Rojo en HEAD**: `8000 8010 8014 8030 803A 8050 805A 8070 8090 80A0` (8014 y 8090 son partes). 8090 no se afirma: Fernflower no puede con el bucle y el reintento lo corta por bloques; es de la fuente, no de 8b.
- Nuevo `aFrameThatMovedItsStackAboveWhereItEnteredCatchesTheUnwindingOfItsCallAndReturns`: **el test de `antes`** (plazo de la revisión de 8a). Pasa con el código; con `stackBefore` forzado a la entrada falla al ejecutar (`no translated routine at 8100`). Pasa también en `a0462ac`: lo que prueba es de 8a. Detalle en R2 de `regla-de-pila.md`. Que el camino grabado no caiga al emulador ya lo afirma el arnés en todo `translate` (`assertRunsLikeTheEmulator`: "the recorded path falls back to the emulator", con `fallsBackToTheEmulator` falso salvo que el test lo pida); este test no lo pide.
- Renombrado `theLandingOfAStackResetThatDropsAReturnIsEnteredByNumberThroughItsOwnMethodOnly` → `…IsARoutineEnteredWithoutDispatch`: 8054 es rutina y no queda ningún `setNextAddress(0x8054)` (antes 1, el del envoltorio).
- Nuevo `theFrameKeepsCatchingAtTheLandingOfAStackResetWhenAnotherRegionIsTakenOutAfterIt`: 8030 tiene dos aterrizajes de `LD SP` (8063 y 8083), cada uno una región que sale; al sacar la segunda el padre no debe perder el retorno descartado de la primera. **Rojo en el árbol de la primera versión de 8b** (`keepDroppedReturnsAt`): `IllegalStateException: no translated routine at 8010`. Verde con `handOverFacts` como única dueña.
- **Mutante del caso del principio de la pieza** (primera versión: `keepDroppedReturnsAt` con cuerpo vacío, en una clase superpuesta): fallan el test nuevo ("the recorded path falls back to the emulator"), `aLoopComesBackAtTheReturnsOfItsCallsThatNonLocalReturnsGoBackTo` y `membersOfALoop…` ("no translated routine at 8010"), y `theReturnOfACallAPartWentOutThroughIsTakenAfterThePartAndNotDispatched` ("… at 8200"). Son las mismas 3 fallas al ejecutar que dio la fase 5 con `caught` vacío.
- **Esperados que cambian** (todos con el lockstep del bytecode pasando antes de comparar el texto; en todos baja o queda igual el despacho):
  - Tareas adentro del bucle: `renegade128At7C46…` (los `int` y `runJumps` se van; `isNextPC` 6 → 3, `ownAddress` 8 → 1, `switch` 6 → 1) y `renegadeF28C…` (igual: 6 → 3, 8 → 1, 6 → 1). `renegade128At7C46` ya no falla al ejecutar sin la condición: es el efecto de 8a.
  - Regiones de un aterrizaje de `LD SP` o de un retorno descartado que salen como rutina que el marco llama: `batman61BA…`, `headOverHeels7049…`, `targetRenegade5B34…` (`isNextPC` 1 → 0), `targetRenegadeDA70…` (`$DB9B`), `aStackResetDroppingTheReturnOfARoutineNoLongerRunningIsNotAReturnToIt` (`8000 8050 8060 8063`), `resetStackInSharedCodeFromDifferentRoutines` (`isNextPC` 2 → 1).
  - Vueltas de llamadas que un POP tomó: `poppingReturnAddress` (`$4`, `$11`), `poppingReturnAddressWithPendingBranches` (`$5`, `$17`), `popping2ReturnAddresses` (3 → 6 rutinas, `isNextPC` 1 → 0), `popping2ReturnAddressesB` (4 → 8 rutinas, `isNextPC` 1 → 0). En estos programas chicos toda cola que termina pasa a rutina: más métodos, ningún despacho.
- **Batería:** OK, 385 tests (382 + el de la pila de un aterrizaje + el de `antes` + el de las dos regiones).

**Verificación** (`runs/dm-f8b` contra `runs/dm-f8a-b`, mismos scripts):
- **Lockstep por bytecode, iguales:** Emlyn 71451, Sir Fred 21576, Turbo Esprit 36888, Dynamite Dan 52879, Lords of Midnight 42451, Renegade 29994, Manic Miner 67812, Bruce Lee 31264, Head over Heels 174364, Renegade 128 111690, Zynaps 75680, Skool Daze 133033. JSW traduce y corre (`ok=true`).

| juego | M1 `isNextPC` | M2 `setNextAddress` | M3 | M4 `ownAddress` | métodos | `switch` | irreducibles | método más grande |
|---|---|---|---|---|---|---|---|---|
| Sir Fred | 87 → 52 | 123 → 66 | 134 → 132 | 97 → 98 | 900 → 980 | 27 → 5 | 23 → 13 | `$9F25` 18998 → 28887 |
| Emlyn | 62 → 57 | 74 → 68 | = 110 | 30 → 37 | 1420 → 1421 | 7 → 5 | 19 → 18 | `$BA29` = 32230 |
| Turbo Esprit | 68 → 52 | 100 → 82 | = 127 | 377 → 388 | 721 → 719 | 19 → 12 | 33 → 25 | `$8937` = 13476 |
| Renegade | 44 → 41 | 59 → 51 | 73 → 77 | 43 → 45 | 284 → 175 | = 8 | = 11 | `$883E` 7652 → 15507 |
| Renegade 128 | 87 → 66 | 107 → 89 | 149 → 141 | 102 → 97 | 507 → 501 | 13 → 8 | 14 → 9 | `$6CF1` 18111 → `$844F` 18214 |
| Skool Daze | 132 → 96 | 182 → 125 | 157 → 153 | 141 → 135 | 523 → 564 | 18 → 5 | 16 → 11 | `$7DEA` 16775 → 21969 |
| Head over Heels | 51 → 25 | 69 → 39 | 193 → 199 | 130 → 142 | 493 → 499 | 10 → 4 | 19 → 14 | `$A12F` = 11526 |
| Manic Miner | 31 → 20 | 31 → 20 | 32 → 33 | 51 → 72 | 63 → 65 | 6 → 3 | 7 → 4 | `$8636` = 20283 |
| Dynamite Dan | 17 → 4 | 19 → 6 | 25 → 27 | 28 → 43 | 149 → 159 | 4 → 2 | 5 → 2 | `$53209` 8403 → `$51803` 5949 |
| Bruce Lee | 5 → 4 | 7 → 5 | = 28 | 2 → 1 | = 122 | = 2 | 4 → 3 | = 15778 |
| Zynaps | 16 → 15 | = 17 | 44 → 43 | 20 → 19 | 385 → 386 | = 4 | 8 → 7 | = 12157 |
| Lords of Midnight | = 3 | = 4 | = 9 | = 3 | = 262 | = 2 | = 4 | = 13633 |
| JSW | 6 → 5 | 6 → 5 | 7 → 8 | = 21 | 38 → 39 | = 2 | = 2 | = 15907 |

- **M5** (`jump`, `codeHash`, `goOnFrom`): iguales en todos.
- **Regiones que salen** (líneas `ENTRIES`): Sir Fred 35 → 43 y Emlyn 16 → 22, justo las 8 y 6 que el brief decía que la regla de pila impedía separar; Turbo Esprit 17 → 30, Dynamite Dan 2 → 25, Renegade 6 → 16, Manic Miner 0 → 13. Las tareas que quedaban aparte en `dm-f8a-b`: Sir Fred 22, Turbo Esprit 6, Renegade 2, Emlyn 1, Bruce Lee 1; ahora 0.
- **Sir Fred no llega a unas 30:** de los 52 `isNextPC`, 37 son casos de `$9F25`, y 32 de las 52 entradas son aterrizajes (causa 2), casi todos adentro de ese bucle, que no puede salir como región. Siguen despachados al principio por la decisión de la fase 6 (solo H): sacarlos es de después de la fase 10. Las entradas de causa 4 (partes) pasan de 62 a 1.
- **M3 sube** en Renegade (+4), Head over Heels (+6), Dynamite Dan (+2), Manic Miner y JSW (+1): un aterrizaje que sale como rutina tiene método y está en `enteredByAddress`, así que pasa a ser caso de `runTranslated` (antes no tenía método y no era caso). Es lo que poda la fase 10.
- **Tamaños:** `$BA29` de Emlyn sigue en 32230, debajo de 32 KB. `$9F25` de Sir Fred crece de 18998 a 28887 bytes (28,9 KB; `regla-de-pila.md` estimaba 28,2 KB): todas sus tareas adentro; debajo de 32 KB pero ya cerca, a mirar con la fase 4 si sigue creciendo. Sin `goto_w` en ningún juego. Renegade: el corte por regiones deja a `{863E:A65F}` debajo de `methodBytes` y ya no se corta en tramos (−109 métodos, `$883E` entero en 15,5 KB).
- **Irreducibles:** bajan en 10 de 13 (Sir Fred 23 → 13, Turbo Esprit 33 → 25), iguales en Renegade, Lords of Midnight y JSW.
- **M6** (`depth.sh`, mismas ventanas): mínimos iguales ventana por ventana (Sir Fred 5, 2, 2, 2, 5; Emlyn 2, 1, 8, 8, 13, 18; Renegade 3, 1, 1, 1, 1, 1). Medias y máximos iguales o más bajos: Sir Fred máximo 22, 22, 23, 28 → 21, 21, 22, 27; Renegade la última ventana 33 → 29; Emlyn igual en todas. Lo único que sube es un máximo de Renegade (frame 10000 a 15000: 14 → 15). Los marcos muertos de Emlyn (8, 13, 18) son de 8c.
- **Revisión (`runs/dm-f8b-b`, `handOverFacts` única dueña):** los 12 juegos con los mismos cuadros, JSW `ok=true`; las 12 clases generadas son idénticas byte a byte a las de `dm-f8b`, así que M1–M5, métodos, tamaños, irreducibles y M3 no se mueven, y M6 (`depth.sh` de Sir Fred, Emlyn y Renegade) da los mismos archivos. Ningún juego tenía el caso de dos regiones sacadas del mismo padre con un retorno descartado en la primera: el arreglo es de corrección, no de métricas.
- **cerco:** `routines` 11 hallazgos, los mismos de la fase 5 (lista comparada); 1 resuelto (`if-chain` de `Routine.addInstructionAt`, que cerco anotó en la autopsia debida de `no-conditional-chain`); bajó el techo de `RoutineManager` a 868 y, en la revisión, a 867. Revisión: las mismas listas en los tres módulos (comparadas archivo y regla). `bytecode` 1, el mismo de 8a (`InstructionsBytecodeGenerator.call(int)`). `translator` 1155, la misma lista que en 8a. Las 8 autopsias debidas son las de antes. No se tocó `.cerco/sealed`.

**Las reglas viejas de corte (decisión de la fase 5):**
- **`splitAtEntriesFromOutside` queda.** Con ella apagada la batería pasa al ejecutar, pero tres esperados empeoran o cambian:
  - `renegade840C…` y `renegade128At8011…`: el principio de la grabación (8457, 8068), después del `LD SP` que reinicia, vuelve a quedar dentro de la rutina que reinicia y se despacha con `isNextPC` (+1 en cada uno). `ownedByEntries` no la toma porque, en la memoria del test, la cola sigue por NOPs hasta la entrada de la rutina (vuelve a la rutina); la vieja solo mira la cola hasta el fin del bloque.
  - `renegade128At7C18…`: la región la corta la nueva en vez de la vieja, y el marco que ataja la llama (antes la retomaba el emulador por `runTranslated`). Mismo programa.
  - Angostarla a "solo vueltas de llamadas de afuera" (sin la rama del POP virtual) da los mismos dos `isNextPC` de más: lo que sigue cortando es la rama del POP virtual.
  - **En juegos** (revisión; `runs/dm-f8b-saefo-off` y `runs/dm-f8b-saefo-nopop`, la instantánea de `dm-f8b-b` con una `RoutineManager` superpuesta y `-Dsaefo`; solo traducción y lockstep): los 12 juegos con los mismos cuadros en las dos variantes, pero M1 sube.
    - Apagada entera: 8 clases cambian; M1 Head over Heels 25 → 41, Dynamite Dan 4 → 11, Turbo Esprit 52 → 56, Skool Daze 96 → 99, Renegade 128 66 → 68 (M3 +11, +6 y +1 en Head over Heels, Turbo Esprit y Skool Daze; Turbo Esprit +147 métodos).
    - Solo sin la rama del POP virtual: 3 clases cambian; M1 Head over Heels 25 → 39, Renegade 128 66 → 68, Renegade igual. Casi todo lo que la regla vieja sigue cortando en juegos es la rama del POP virtual.
    - Conclusión: no se propone borrarla; lo que corta (colas después de un POP que tomó un retorno, que siguen hasta volver a la rutina por NOPs o código compartido) no lo toma `ownedByEntries`.
- **`splitVirtualRoutines` queda.** Apagada, la batería cambia en cinco tests: `callingInnerRoutineOfOther` y `callingSharedCodeInTheMiddleOfExistingRoutine` pierden una rutina (4 → 3: las llamadas al medio de otra rutina), `callingSharedCodeInTheMiddleOfExistingRoutine2` y `droppingReturnAddresses` cambian el texto, y `aPushedContinuationInsideAnotherRoutineIsEnteredThere` pierde la entrada externa 8043. Corre en la exploración, antes de `planEntries`; la regla nueva no la cubre.

**Cambios fuera de la letra del plan:**
- El caso del principio de la pieza en `handOverFacts` no estaba previsto: es lo que la exclusión `caught` evitaba (la fase 5 lo había medido como "3 fallas al ejecutar"). Solo `outline` pasa `calledAt` (el único corte que deja la pieza como llamada del padre); `absorb` y los cortes de la exploración pasan −1, así que ahí el retorno sigue yendo con la rutina que tiene el destino. Cambio de regla: un retorno cuyo destino no tiene ninguna de las dos rutinas ya no se borra, queda donde estaba (la batería no cambia con eso).
- Una región que la fase 5 toma depende de lo que ya se partió: 8014 en `aLoopComesBack…` recién es aterrizaje cuando 8043 sale como rutina (su `RET` deja de ser el de 8030), y 8010 ya se recorrió. No se vuelve a recorrer: no lo pide ningún test ni juego.
- `renegade128At7C46…` sin la condición no distingue `antes` (con `antes` forzado a la entrada pasa); el test de `antes` es otro.
- Las tareas como partes no dejan otro código propio que `whole()`: `Outlined.reports`, `returnsOfCallsInTakenByNonLocalReturns(…, true)`, `inOwnPart` y las hermanas los usan también las partes del reintento (`outlines`), que se deciden en la fase 13 (decisión I).

**Riesgos:**
- Más métodos y llamadas de cola en programas chicos (`popping2ReturnAddressesB` 4 → 8 rutinas): toda cola que termina en un punto de atajo sale. En los juegos los métodos suben en Sir Fred (+80) y Skool Daze (+41).
- `$9F25` de Sir Fred en 28,9 KB y Skool Daze `$7DEA` en 22 KB; el margen a 32 KB es el de la fase 4.
- M3 sube en 5 juegos (ver arriba) hasta la fase 10.
- **`antes` de una región que el padre llama sin empujar** (`tailJump` / `emitUnwound`, sin `pushedAt`): queda `before = entered`. Solo importa si el padre subió su pila por encima de donde entró antes de saltar a la región y un desenrollado vuelve con un SP entre la entrada y el SP del salto, a una dirección que la región no ataja. Ningún test ni juego lo da; guardar el SP en cada llamada sin empuje agrega bytecode en todos los métodos (Emlyn `$BA29` está en 32230). Queda anotado; si aparece, el `before` de esas llamadas es el SP del salto.

**Git Commit Message:**
```
feature: Fold every cycle member and take out landing regions

- Every member of a jump cycle is code of its head: the stack
  finds the frame that catches, so no member stays a part
- Regions headed by a landing, a dropped return or a call's
  return are routines of their own when they never come back
- handOverFacts alone decides where a dropped return goes: one
  at the entry of a region taken out stays with the frame that
  calls the region, and one whose target neither routine holds
  stays where it was instead of being lost
- Make the trampoline case explicit in pushesReturnAddress and
  drop mayUnwind's null clause
- Drop ControlFlowStructuring.whole and dead code in addInstructionAt
```
