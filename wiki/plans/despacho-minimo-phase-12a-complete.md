## Phase 12a Complete: el despacho de la cabeza tiene solo lo que se entra por dirección

Un método despacha al principio (`isNextPC`) una dirección solo si alguien la pone por dirección: el tiempo de ejecución (`enteredByAddress`) o código de otro método. Lo que el propio método alcanza por etiqueta deja de estar en la cabeza. La regla no mira el código generado: cada hecho que alimenta `RoutineBytecodeGenerator.entriesOf` se pregunta con su sitio, cuando se genera el método.

- **Aterrizajes.** El marco de la rutina los ataja en el sitio desde la fase 6. La cabeza de una rutina (no de una parte) los toma solo si están en `enteredByAddress`. `entriesFromOutside` recibe los aterrizajes como parámetro: la estructura (`StateBytecodeGenerator`) le pasa todos, la cabeza solo los que entra el tiempo de ejecución. En una parte quedan todos, porque el marco del padre los lleva con `setNextAddress` a la parte.
- **Código reescrito.** `jumpedToFromOutside` toma, por sitio emulado fuera de la familia de la rutina (`owns`), a dónde sigue con `goesOnAt` (con llamadas). Reemplaza a `emulatedTargets()` (el destino explorado, sin sitio), que se borra. Las entradas de una parte en la cabeza del padre salen del mismo conjunto. Un salto por registro o un RET cuenta solo si su sitio es código traducido.
- **Saltos que no están en el flujo, con su sitio.** Los sucesores de versiones grabadas (`CodeVersions.successors()`, ahora por sitio), las entradas de las copias de regiones reescritas (el sitio es la entrada de la plantilla que despacha por contenido a la copia) y los destinos de los RET que abandonan marcos de Java (`abandoningRets`) dejan de ir a `externalEntries`, que no sabe de dónde vienen. Van a `jumpsAfterStackReset`, renombrado `jumpsOutsideTheFlow`: el multimapa destino → sitio que `isEnteredFromOutside` ya pregunta con `!owns(owner, sitio)` cuando lo necesita. Así se decide con las rutinas de ese momento: en la estructura, con las de entonces; en la generación, con las finales (Sir Fred `68EE`, `8C8A`, `ECD9`, `F122` estaban en otra rutina al planear y en `$9F25` al generar).

**M1 esperado y medido** (base dm-f10b-b; Bomb Jack contra dm-f11-measure, sin lockstep):

| juego | dm-f10b-b | esperado (medición fase 11) | dm-f12a |
|---|---|---|---|
| Sir Fred | 51 | 42 | **42** |
| Emlyn | 57 | 26 | **25** |
| Turbo Esprit | 52 | 30 | **30** |
| Skool Daze | 96 | 88 | **88** |
| Head over Heels | 25 | 14 | **14** |
| Renegade 128 | 66 | 31 | **30** |
| Zynaps | 15 | 9 | **8** |
| Bomb Jack | 34 | 19 | **19** |
| Renegade | 41 | 13 | **12** |
| Manic Miner | 20 | 17 | **17** |
| JSW | 5 | 4 | **4** |
| Dynamite Dan | 4 | – | **1** |

- Los "sin entrada posible" de `dead.py` (dm-f11-measure) quedan en 0 en los 10 juegos medidos antes de la corrida (y en dm-f12a), y ningún `setNextAddress` constante lleva una dirección a un método que no la despacha (chequeo sobre el `javap`, el mismo que `assertEveryAddressCarriedIntoAMethodIsDispatchedThere`).
- Los que bajan uno más que lo esperado (Emlyn, Renegade 128, Zynaps, Renegade) no son casos vivos perdidos: la estructura cambia y la dirección pasa a ser rutina propia o etiqueta del método que la alcanzaba. Renegade 128 `9515` es ahora el método `$9515`, y `$94AA` lo llama directo; `7121` queda solo en `$70E2`.

**Files created/changed:**
- `bytecode/.../generators/RoutineBytecodeGenerator.java` (888 → 888, 0).
  - `entriesOf`: los aterrizajes se calculan una vez; a `entriesFromOutside` van todos en una parte y solo los de `enteredByAddress` en una rutina. La última línea queda en `context.jumpedToFromOutside(routine)` para la cabeza y para las partes.
  - `reportEntries`: la causa 5 mira `jumpsOutsideTheFlow` en lugar de `emulatedTargets()`.
- `bytecode/.../helpers/BytecodeGenerationContext.java` (−3).
  - Sale `emulatedTargets()` con su campo.
  - `emulatedSites()` guarda la lista: `jumpedToFromOutside` la recorre por rutina.
  - `jumpedToFromOutside`: sitios emulados fuera de la familia con `goesOnAt(…, true)`; los saltos por registro y RET de código traducido.
- `bytecode/.../generators/StateBytecodeGenerator.java` (0): los métodos de entrada salen de `externalEntries ∪ dispatchedEntries` (sin `emulatedTargets()`); el reporte `RT … from=` nombra `jumpsOutsideTheFlow` en su lugar.
- `routines/.../RoutineManager.java` (867 → 866, −1).
  - `entriesFromOutside(routine, landings)`.
  - `jumpsAfterStackReset` → `jumpsOutsideTheFlow` (`final`); `planEntries` pone ahí los sucesores y los destinos de `abandoningRets`, cada uno con su sitio.
- `routines/.../CodeVersions.java` (0): `successors()` devuelve sitio → destino.
- `routines/.../RoutineFinder.java` (0): el nombre nuevo.
- `translator/.../RealCodeBytecodeCreationBase.java` (0).
  - Los sucesores se exploran con `successors().values().stream().distinct().sorted()`: el mismo orden por dirección que el `TreeSet` de antes. Sin el `sorted()` el orden era el del multimapa y la exploración cambiaba (ver "Corrida A/B").
  - Las entradas de las copias van a `jumpsOutsideTheFlow` con la entrada de la plantilla como sitio. La marca de "ya explorada" de `exploreEntriesOf` pasa de `externalEntries.contains` a `jumpsOutsideTheFlow.containsKey`: es un cambio de exploración. La A/B muestra que no cambia lo explorado (mismas direcciones traducidas en Sir Fred, Emlyn, Turbo Esprit y Renegade 128 que fa336da), así que se queda.
- Tests: `RecordedProgramTests.java` (+5), `CodeVersionsTest.java` (0).
- **Neto:** +57 −58 = **−1** (código −4, tests +3). `RoutineBytecodeGenerator` 888 y `RoutineManager` 866 no crecen.
- **Reuso:**
  - `jumpsAfterStackReset` ya era "destino → sitios, entrada desde afuera si el sitio no es de la familia"; se le cambia el nombre y recibe los otros saltos que no están en el flujo. No hay conjunto ni chequeo nuevo.
  - `RoutineManager.goesOnAt` (dueño de "a dónde sigue una instrucción con sus versiones y copias") para los sitios emulados.
  - `owns` para "el sitio es de la familia": lo que una parte alcanza vuelve al padre por sus salidas.
  - `entriesFromOutside` sigue siendo la misma regla para la estructura y para la cabeza; solo cambia qué aterrizajes recibe.

**Tests created/changed:**
- Rojos en fa336da, verdes con 12a:
  - `aLandingItsCallersFrameCatchesIsNotDispatchedByAddress`: se agrega `callsIn("$8100", "isNextPC") == []` (daba `[0x8108]`).
  - Nuevo `aRewrittenJumpToItsOwnRoutineGoesOnAtTheLabelsThatNothingDispatches`: `JP C,nn` reescrito dos veces (8020, 8023) dentro de un bucle de su rutina. Daba `isNextPC` 8020 y 8023 en `$8018`. BC = 0x0204.
- Guardas que siguen verdes: `assertEveryAddressCarriedIntoAMethodIsDispatchedThere` (en cada `translate`), `aJumpWhoseRecordedVersionsGoToTwoTargetsReachesBothOnSiteAndNeitherIsDispatchedByAddress`, `aMutantJumpRunByTheEmulatorGoesOnAtAnotherRoutineOnSite`, `anEntryIntoACopyOfRewrittenCodeIsNotDispatchedByAddress`, `aLandingTwoCallsReachIsTakenAfterThemInOneBlockWithoutABody` (aterrizaje que entra el tiempo de ejecución: sigue despachado), los de POP virtual y los de `runTranslated`.
- Esperados:
  - `aCalleeThatPopsItsReturnAndJumpsBackToTheLoopKeepsTheLoopInOneJavaFrame`: sale el `if (isNextPC(0x8108))` muerto de `$8100`; el resto solo renumera variables.
  - `aConditionalJumpWhoseTargetIsRewrittenSwitchesOverTheTargets`: rutinas `8000 8018 8020 8023` → `8000 8018 8023`. 8020 es solo destino de una versión del `JP C` de 8018; ya no es entrada desde afuera y queda en `$8018`. `aCallWhoseTargetIsRewritten…` (el mismo programa con `CALL`) no cambia.
  - `CodeVersionsTest`: `successors().values()`.
- **Batería:** OK, 397 tests.

**Corrida A/B** (`runs/dm-f12a-ab`: fa336da limpio en un worktree aparte, solo traducción, mismas banderas y footprints que dm-f12a):
- fa336da da exactamente lo de dm-f10b-b en Renegade 128 y Turbo Esprit (mismos bytes, M1, `setNextAddress`, `goOnFrom`, métodos, M3). La línea base dm-f10b-b estaba bien; lo que cambiaba en dm-f12a venía de 12a.
- La causa: `CodeVersions.successors()` pasó de `TreeSet` a multimapa y la exploración de los sucesores dejó de ir por dirección. La exploración simbólica depende del orden, así que cambiaba:
  - Turbo Esprit: se exploraba `D3A4–D3B2`, destino estático de un `CALL` de un sitio emulado que la grabación nunca corre. Salía la rutina `{D3A4:D3B2}` y el caso `D3A4` de `runTranslated` (M3 77 → 78). También se partía `B496`.
  - Renegade 128: `7002–70A2` en `$6CF1` se decodificaba distinto: en fa336da son 93 sitios emulados de a un byte (`goOnFrom`), en dm-f12a no. De ahí `goOnFrom` 158 → 44.
  - Sir Fred: cambiaba `$9339`.
- Con `.distinct().sorted()` (corrida `runs/dm-f12a-c`, mismos 4 juegos): las direcciones traducidas son las de fa336da en los 4. Turbo vuelve a M3 77 y no hay `D3A4`. `$9339` es igual a fa336da y Emlyn es byte a byte igual a dm-f12a. El conjunto de casos de `runTranslated` es el de fa336da en los 4 (`nightly/patches/fase3/tools/rt-diff.sh <corrida A> <corrida B> [juegos]`, nuevo: compara las direcciones de las líneas `RT`, no la cantidad).
- Renegade 128 queda en `goOnFrom` 158 → 150. Los 8 que salen son `70BC–70C3` de `$6CF1`. En fa336da esa zona solo se alcanzaba por el caso muerto `isNextPC(0x70BC)` de la cabeza (aterrizaje). Sin el caso no hay camino a ese código y no se genera. Es el efecto buscado; el lockstep llega al mismo cuadro.
- Renegade 128 M2 de `runTranslated` 5 → 7: `8C08` y `92BD` son ahora partes de `$844F` (`{8C08:8C0A}`, `{92BD:92C3}`). Las lleva `enterThrough` con `setNextAddress` y se despachan ahí. Los stubs de entrada bajan 23 → 21 y el total de `setNextAddress` queda 53 → 52.
- Como el código final cambió, se repitió toda la verificación en `runs/dm-f12a2`.

**Verificación** (`runs/dm-f12a2` contra `runs/dm-f10b-b`, mismos scripts y `games.txt`; Bomb Jack solo traducción):

| juego | último cuadro | M1 | M2 (`runTranslated` / todos los `setNextAddress`) | M3 | M5 jump/goOnFrom/codeHash | métodos | bytes |
|---|---|---|---|---|---|---|---|
| Emlyn | 71451 = | 57 → 25 | 0 / 26 → 25 | 27 = | 26/2/50 = | 1380 → 1371 | 544892 → 544697 |
| Sir Fred | 21576 = | 51 → 42 | 0 / 48 = | 84 = | 6/45/36 = | 963 = | 556119 → 554810 |
| Turbo Esprit | 36888 = | 52 → 30 | 0 / 55 = | 77 = | 3/57/51 = | 692 → 689 | 597662 → 596916 |
| Dynamite Dan | 52879 = | 4 → 1 | 0 / 2 = | 4 = | 4/4/2 = | 155 = | 218705 → 218612 |
| Lords of Midnight | 42451 = | 3 = | 0 / 3 = | 6 = | 2/6/0 = | 261 = | 326112 = |
| Renegade | 29994 = | 41 → 12 | 0 / 17 → 16 | 26 = | 9/22/10 = | 141 → 139 | 252480 → 250324 |
| Manic Miner | 67812 = | 20 → 17 | 0 / 17 = | 18 = | 0/0/0 = | 62 = | 118904 → 118811 |
| Bruce Lee | 31264 = | 4 = | 0 / 4 = | 6 = | 3/1/1 = | 121 = | 197106 = |
| Head over Heels | 174364 = | 25 → 14 | 0 / 24 = | 33 = | 45/64/8 = | 485 → 484 | 428070 → 427537 |
| Renegade 128 | 111690 = | 66 → 30 | 5 → 7 / 53 → 52 | 79 = | 15/158 → 150/8 | 463 → 461 | 386925 → 384444 |
| Zynaps | 75680 = | 15 → 8 | 0 / 10 → 9 | 20 = | 18/16/16 = | 380 = | 295095 → 295412 |
| Skool Daze | 133033 = | 96 → 88 | 1 / 112 = | 116 = | 59/7/7 = | 552 = | 364080 → 363954 |
| JSW | traduce (`ok=true`) | 5 → 4 | 0 / 4 = | 6 = | 0/0/0 = | 38 = | 125704 → 125680 |
| Bomb Jack (dm-f11-measure, sin lockstep) | traduce (`ok=true`) | 34 → 19 | – / 34 → 30 | 22 = | 11/16/16 = | 181 | 307850 |

- Los 12 juegos llegan al final de la grabación (`rzx finished`) en los mismos cuadros que dm-f10b-b.
- El conjunto de direcciones de los casos de `runTranslated` es el mismo que en dm-f10b-b en los 12 (`rt-diff.sh`), no solo la cantidad.
- Chequeo de `setNextAddress` constante sin `isNextPC` en el método destino: 0 en todos salvo Renegade 128 `$70E2 → $6CF1:7085`, que ya estaba en dm-f10b-b.
- Zynaps crece 317 bytes con 7 casos menos: la estructura cambia (dos partes), no se miró más.

- **M3:** igual en todos (Turbo Esprit vuelve a 77; el `D3A4` de dm-f12a era el orden de exploración).
- **M6 (`depth.sh`):** iguales a dm-f12a. Sir Fred y Emlyn idénticas a dm-f10b-b. En Renegade cambia una ventana (hasta el cuadro 5000: máximo 16 → 15), el resto igual, con las mismas pilas finales. `renegade-f28c.txt` y `emlyn-6e0e.txt` son idénticos a los de dm-f10b-b.
- **cerco:** `routines` 11, `bytecode` 1, `translator` 1155, los números de la línea base (también con el orden corregido). Batería: OK, 397 tests. El campo renombrado necesitó `final` (si no, `no-public-mutable-field` lo contaba como nuevo). cerco reescribió `.cerco/sealed` solo; no se tocó.

**Cambios fuera de la letra del plan:**
- No alcanzaba con achicar productores en el generador: tres de ellos (sucesores, copias, `abandoningRets`) entraban por `externalEntries`, que no guarda el sitio, y el sitio se mueve de rutina entre el plan y la generación. Por eso pasan a un multimapa con sitio que ya existía, preguntado en el momento.
- Se probaron y se descartaron:
  - filtrar los sucesores al planear (`findRoutineAt(sitio) != findRoutineAt(destino)`): quedaban los que se juntan después en una rutina (Sir Fred 4, Bomb Jack 14, Renegade 128 20);
  - sacar los sucesores de las entradas: Sir Fred M1 51 → 56, porque las tablas de saltos de `808D`/`80D1` dejaban de ser rutinas propias y pasaban a despacharse.
- La estructura cambia donde un sucesor, una copia o un RET que abandona marcos tenía el sitio en la misma familia: deja de ser una entrada desde afuera. Lo cubre el lockstep.

**Riesgos:**
- Un `CALL` de una versión grabada a la mitad de su propia rutina ya no es entrada desde afuera. Si además el tiempo de ejecución lo entra, se quedaría sin caso. En los 10 juegos medidos no pasa: M3 no baja en ninguno.
- Copias: el sitio que se anota es la entrada de la plantilla. Si una copia la alcanza otra cosa por dirección, sin pasar por la plantilla, lo tendría que ver el chequeo de `setNextAddress`; en los juegos medidos da 0.
- El pendiente de la 10b sobre `D3A4` y las otras direcciones de `enteredByAddress` sin caso sigue abierto; 12a no lo toca.
- El orden de exploración cambia el código traducido (Turbo, Renegade 128, Sir Fred). No hay un test que lo fije; lo cuida `rt-diff.sh` más la comparación de direcciones traducidas.
- Para 12b: `owns` en las cláusulas de `dynamicInvocation` y de llamadas simuladas de `jumpedToFromOutside`, y no reenviar los aterrizajes de una parte a la cabeza del padre.

**Git Commit Message:**
```
feature: Dispatch at a method's start only what is entered by address

- A routine's own landings are dispatched only where the run time
  enters them; its frame catches the rest on site
- Where code the emulator runs goes on counts as an entry only from a
  site outside the routine's family, so its own rewritten jumps reach
  their labels
- Rewritten jumps, entries into copies of rewritten code and RETs that
  abandon Java frames are kept with their sites, as jumps outside the
  flow, and are entries only from a site outside the routine
```
