## Phase 12b Complete: los CALL grabados de código reescrito salen de runTranslated

Un `CALL` de una versión grabada de código reescrito corre traducido en el sitio (`codeHash` == versión → la versión traducida), así que su destino no lo entra el tiempo de ejecución por dirección. `enteredByAddress` toma ahora los `CALL` solo de los sitios que el emulador corre sin ningún contenido grabado. Para que una llamada grabada siga entrando por su método como una estática, `callSitesByTarget` (el dueño de "sitios de llamada") toma también los `CALL` de las versiones grabadas.

- **Regla (12b).** En `enteredByAddress`, un sitio emulado aporta su `CALL` solo si no tiene versiones de instrucción. El respaldo del emulador nunca corre un contenido grabado (el hash cubre la instrucción entera) y la instrucción estática es la primera versión. Queda el `CALL` de los sitios sin versiones (Sir Fred `7325`, usado).
- **Sitios de llamada (opción A, decisión del usuario).** Con solo la regla de arriba, Renegade 128 se cortaba en el cuadro 585: el `CALL` reescrito de `8482`, dentro de `$844F`, va en sus versiones a `8C08` y `92BD`, que eran partes de `$844F`. El `CALL` traducido entra con `setNextAddress` a `$844F` (en Java una llamada vuelve a entrar al método) y la cabeza ya no las reenviaba: antes las sostenía `enteredByAddress`. `isEnteredAt` cuenta los `CALL` estáticos (`callSitesByTarget`) y no veía los grabados. Ahora `callSitesByTarget(versions)` recorre la instrucción y sus versiones grabadas, con un visitante en lugar de `instanceof`. Con eso `8C08` y `92BD` vuelven a ser entradas de `$844F` (causa 1) en lugar de partes, como antes de la 12a.
- **(a) de la revisión de 12a.** En `jumpedToFromOutside`, un salto por registro o un RET de una parte que va a su padre deja de despacharse en la cabeza del padre: sale por las salidas de la parte (`goesOnAt(…, false)`, `tailJump` → `exit`). Queda como antes (`contains`) cuando el sitio es una llamada simulada (`exitOfJump == SIMULATED_CALL`): `goesOnAt(…, false)` no pone sus destinos entre las salidas, e `invokeDynamicCall` llega con `jumpInto` → `setNextAddress(c); $padre()`, así que la cabeza del padre tiene que despacharlo (observación de la revisión). Es el mismo predicado que usan `goesOnAt` e `invokeDynamicCall`; la línea no crece. La cláusula de continuaciones de llamadas simuladas sigue con `contains`.
  - Sin test en rojo para la excepción: en los programas probados el destino de una llamada simulada pasa a ser rutina propia (como el de un `CALL`), así que nunca cae adentro del padre, y una llamada simulada en una parte (corte por dominadores) dispara antes el error ya existente de la continuación (ver Pendientes). Se aplica por conservadora: solo devuelve casos que la versión anterior de (a) sacaba. Los 12 juegos dan las mismas clases (ver Verificación).
- **(b) de la revisión de 12a: no se hace.** Con una línea de depuración se comparó lo que la cabeza del padre reenvía de los aterrizajes de una parte contra lo que reenviaría filtrando por `enteredByAddress`: no hay ninguna diferencia en la batería ni en 8 juegos (Sir Fred, Turbo Esprit, Emlyn, Renegade 128, Skool Daze, Head over Heels, Zynaps, Renegade; `runs/dm-f12b-probe`). Sin test en rojo posible y sin contador que baje.

**Verificación** (`runs/dm-f12b2` contra `runs/dm-f12a2`, mismos scripts y `games.txt`; Bomb Jack solo traducción):

| juego | último cuadro | M1 | M2 (`runTranslated` / todos los `setNextAddress`) | M3 | M5 jump/goOnFrom/codeHash | métodos | bytes |
|---|---|---|---|---|---|---|---|
| Emlyn | 71451 = | 25 = | 0 / 25 = | 27 = | 26/2/50 = | 1371 = | 544697 = |
| Sir Fred | 21576 = | 42 = | 0 / 48 = | 84 → **64** | 6/45/36 = | 963 = | 554810 → 554510 |
| Turbo Esprit | 36888 = | 30 = | 0 / 55 = | 77 → **45** | 3/57/51 = | 689 = | 596916 → 596426 |
| Dynamite Dan | 52879 = | 1 = | 0 / 2 = | 4 = | 4/4/2 = | 155 = | 218612 = |
| Lords of Midnight | 42451 = | 3 = | 0 / 3 = | 6 = | 2/6/0 = | 261 = | 326112 = |
| Renegade | 29994 = | 12 = | 0 / 16 = | 26 → **14** | 9/22/10 = | 139 = | 250324 → 250134 |
| Manic Miner | 67812 = | 17 = | 0 / 17 = | 18 = | 0/0/0 = | 62 = | 118811 = |
| Bruce Lee | 31264 = | 4 = | 0 / 4 = | 6 = | 3/1/1 = | 121 = | 197106 = |
| Head over Heels | 174364 = | 14 = | 0 / 24 = | 33 → **26** | 45/64/8 = | 484 = | 427537 → 427422 |
| Renegade 128 | 111690 = | 30 = | 7 → 5 / 52 → 50 | 79 → **62** | 15/150/8 = | 461 → 460 | 384444 → 384335 |
| Zynaps | 75680 = | 8 = | 0 / 9 = | 20 = | 18/16/16 = | 380 = | 295412 = |
| Skool Daze | 133033 = | 88 = | 1 / 112 = | 116 = | 59/7/7 = | 552 = | 363954 = |
| JSW | traduce (`ok=true`) | 4 = | 0 / 4 = | 6 = | 0/0/0 = | 38 = | 125680 = |
| Bomb Jack (sin lockstep) | traduce (`ok=true`) | 19 = | 0 / 30 = | 22 → **11** | 11/16/16 = | 181 = | 307850 → 307685 |

- Los 12 juegos llegan al final de la grabación (`rzx finished`) en los mismos cuadros que dm-f12a2. M1 no sube en ninguno.
- M3 baja lo que estimó la fase 11: Sir Fred 64, Turbo 46 (da 45), Renegade 128 62, HoH 27 (da 26), Bomb Jack 11; además Renegade 26 → 14.
- **rt-diff** (`nightly/patches/fase3/tools/rt-diff.sh`): solo salen casos, ninguno entra. Sir Fred −20, Turbo Esprit −32, Renegade −12, Head over Heels −7, Renegade 128 −17 (incluye `8C08` y `92BD`, que ahora entra el código traducido y no el tiempo de ejecución), Bomb Jack −11 (los destinos del `CALL` de `CCC2`); los demás iguales. Ninguno de los casos que usan las grabaciones según la fase 10 sale (Sir Fred `0038` `940C` `5D01` `E799` `E781` `7325`; los de Turbo, Emlyn, Renegade y Manic Miner).
- **Direcciones traducidas:** la unión de los tramos de todas las rutinas que imprime la generación es la misma que en dm-f12a2 en los 12 juegos y en Bomb Jack. La opción A no toca la exploración.
- **Estructura:** las clases de dm-f12b2 son idénticas byte a byte a las de dm-f12b (solo 12b + a) en todos los juegos salvo Renegade 128. Ahí `8C08` y `92BD` dejan de ser partes `{8C08:8C0A}` y `{92BD:92C3}` de `$844F` y pasan a ser entradas suyas (aparece la parte `92C0`). Por eso vuelven `runTranslated` M2 7 → 5 y los métodos 461 → 460, los valores de dm-f10b-b.
- Chequeo de `setNextAddress` constante sin `isNextPC` en el método destino (sobre el `javap`): 0 en todos salvo Renegade 128 `$70E2 → $6CF1`, que ya estaba.
- **M6 (`depth.sh`):** Sir Fred, Emlyn y Renegade idénticas a dm-f12a2; `renegade-f28c.txt` y `emlyn-6e0e.txt` idénticos.
- **cerco:** `routines` 11, `bytecode` 1, `translator` 1155, los números de la línea base. `RoutineManager` queda en 866 y `RoutineBytecodeGenerator` en 888. El cambio de firma de `callSitesByTarget` hacía aparecer como nuevos sus dos `instanceof` congelados (el hallazgo se identifica por la firma); con el visitante no hay `instanceof`. cerco reescribió `.cerco/sealed` solo; no se tocó.
- **Batería:** OK, 399 tests.
- **Después de la revisión** (excepción de llamadas simuladas en (a), test 3 sin el código inalcanzable `8210`–`8214`): batería OK, 399; cerco 11 / 1 / 1155. Los 12 juegos se volvieron a traducir (`runs/dm-f12b3-check`, solo traducción) y las 12 clases son idénticas byte a byte a las de dm-f12b2, así que la verificación de dm-f12b2 (cuadros, M1–M6, rt-diff, direcciones traducidas, chequeo de `setNextAddress`) vale tal cual; no hizo falta dm-f12b3.

**Files changed:**
- `bytecode/.../helpers/BytecodeGenerationContext.java` (0): `enteredByAddress` toma los `CALL` solo de sitios emulados sin versiones; `jumpedToFromOutside` usa `owns` en la cláusula de saltos por registro salvo para llamadas simuladas; `callSitesOf` pasa las versiones.
- `routines/.../RoutineManager.java` (866 → 866, 0): `callSitesByTarget(CodeVersions)` con visitante sobre la instrucción y sus versiones; `entriesFromOutside` recibe las versiones; `jumpCycleComponents` las pasa. Para no pasar el techo, `getRoutines` queda en una línea (limpieza de tamaño: el mismo `stream` que estaba en tres).
- `bytecode/.../RoutineBytecodeGenerator.java` (0) y `bytecode/.../StateBytecodeGenerator.java` (0): pasan `codeVersions()` / `stackAnalyzer.codeVersions`.
- Tests: `RecordedProgramTests.java` (+60 −3).
- **Neto:** código +24 −24 = **0**; tests +57.
- **Reuso:** `callSitesByTarget` (único dueño de los sitios de llamada) e `isEnteredAt` deciden igual para un `CALL` estático y uno grabado; `CodeVersions.instructionVersions`/`decode`; el visitante de instrucciones, como ya lo usaba `enteredByAddress`; `owns`; `emulatedSites`. No hay conjunto ni regla nueva.

**Tests created/changed:**
- `aCallWhoseTargetIsRewrittenSwitchesOverTheRecordedTargets` → `…AndNeitherIsDispatchedByAddress`: 8020 y 8023 no son casos de `runTranslated`; BC = 0x0102. En rojo antes de 12b (los dos eran casos).
- Nuevo `aJumpThroughARegisterFromAPartBackToItsParentIsNotDispatchedAtTheParentsStart`: `JP (HL)` en la parte `8101` que va a `8109` en el padre; sin `isNextPC` en `$8100`. En rojo antes de (a) (`isNextPC(0x8109)`).
- Nuevo `aRecordedCallIntoItsOwnLoopEntersTheLoopsMethodThere` (modelo de Renegade 128 `8482`): un `CALL` reescrito dentro del bucle de `$8100` cuya segunda versión va a `8201`, que con 12b sola era parte de `$8100`. Con 12b sola el lockstep falla (`after $8114`: `setNextAddress(0x8201)` sin `isNextPC`); en `7196a76` pasa. Con la opción A `8201` es entrada de `$8100` y pasa (BC 0x0301, DE 0x0600).
- Guardas que siguen verdes: `aMutantCallRunByTheEmulatorFindsItsTargetByAddress` (sitio sin versiones: su `CALL` sigue siendo caso), `assertEveryAddressCarriedIntoAMethodIsDispatchedThere` en cada `translate`, y los de `runTranslated`.

**Riesgos:**
- El destino de un `CALL` grabado ya no es caso de `runTranslated`. Si en la ejecución aparece un contenido no grabado en ese sitio (por ejemplo, grabado `CALL X` y en la ejecución `CALL NZ,X`), el sitio lo corre `executeMutantCode`, que no cae en el emulador para el `CALL`: llama a `jump(X)`, `runTranslated` no tiene el caso y termina en `untranslated`, que tira una excepción. Antes de 12b ese `X` era caso. Es la regresión posible de esta fase; en los 13 juegos no aparece (mismos cuadros finales, ningún caso usado sale). La instrucción estática de un sitio con versiones es la primera que corrió, así que es una versión más.
- `callSitesByTarget` alimenta también la elección de cabeza de los ciclos de saltos y el plan. En estos 13 juegos solo cambió Renegade 128; otro juego con `CALL` grabados al medio de su propio ciclo podría cambiar de estructura.

**Pendientes:**
- (opcionales de la revisión, no hechos) `goesOnAt(sitio, …, withCalls=true)` sigue decodificando los destinos de `CALL` de las versiones para `jumpedToFromOutside`; con la opción A ya los cubren `callSitesByTarget` + `isEnteredAt`, así que se podría dejar un solo dueño. Y `entriesFromOutside` recalcula `callSitesByTarget(versions)` en cada llamada en lugar de usar el mapa en caché de `callSitesOf`. Se dejan para después: hay que medir que no cambien las clases.
- (encontrado en 12b, ya estaba en `7196a76`, sin arreglar) Una llamada simulada cuya continuación empujada está en su propia rutina no se despacha. Programa con `translation.methodBytes` 5: `8000 CALL 8100; HALT`, `8100 INC B; INC C; LD HL,8200; LD DE,810B; PUSH DE; INC D; JP (HL); 810B LD A,B; CP 3; JR NZ,8100; RET`, `8200 INC E; RET`. `$8100` vuelve a entrar con `setNextAddress(0x810B); $8100()` y no tiene `isNextPC(0x810B)`; falla con `IllegalStateException: after $8201` (Z80 en 810B, Java en 8100). Es la cláusula de llamadas simuladas de `jumpedToFromOutside`, que solo cuenta sitios de otra rutina.
- (encontrado en 12b, misma familia, sin arreglar) Una llamada simulada dentro de una parte cortada por dominadores, con la continuación en la misma parte: la cabeza del padre reenvía la continuación a la parte, y la parte no la despacha (la guarda: "`$8100` carries `0x814B` into `$8101`, which does not dispatch it"). Programa: el de `theReturnOfACallAPartWentOutThroughIsTakenAfterThePartAndNotDispatched` con `translateRejecting(List.of(0x8100))`, cambiando el `CALL 8200` por `8140 LD HL,819A; LD DE,814B; PUSH DE; JP (HL)` y con `8104 JP NC,819A`, `819A INC L; RET`. Pasa igual con `contains` y con `owns` en la cláusula de saltos por registro: no es de esta fase.

**Git Commit Message:**
```
feature: Leave recorded CALLs out of runTranslated

- A CALL in a recorded version of rewritten code runs translated on
  site, so its target is not entered by the run time; only the CALL
  of a site the emulator runs with no recorded content stays an entry
- Call sites include the CALLs of recorded versions, so one that goes
  into its own routine enters it there like a static one
- A jump through a register in a part back to its parent leaves
  through the part's exits and is not dispatched at the parent's start
```
