## Phase 8a Complete: el marco que ataja se identifica por la pila (R1, R2, R3)

Un desenrollado lo ataja el primer marco **vivo** que tiene la dirección en su lista. El runtime decide si está vivo con la pila: `ownAddress(entrada, antes, lista)` devuelve −1 si el SP (contando el POP debido) quedó por encima del SP con el que entró el método y del SP de antes de la llamada que acaba de volver. El POP debido lo ejecuta el runtime al atajar. Toda llamada (y todo `RST`) a una rutina que puede desenrollar empuja su retorno real, así que en esas cadenas el SP de Java es el del Z80. El chequeo de pila de la fase 6 (`ifStackAtOrUnder` sobre los retornos de las llamadas propias) queda absorbido por la regla, que ahora vale para toda la lista. Los 12 juegos pasan con los mismos cuadros, JSW traduce, ningún contador de despacho cambia por esta fase y la profundidad (M6) es la misma ventana por ventana.

**Files created/changed:**
- `translator/.../minizx/SpectrumApplication.java` (1014 → 1014: +6 líneas reales, en el techo porque se borraron 5 líneas en blanco; techo 1014):
  - `ownAddress(int entered, int before, int[] addresses)`: vivo si `SP (+2 con POP debido) ≤ entered` o `≤ before` (resta módulo 16 bits, la misma comparación que hacía `ifStackAtOrUnder`); si ataja, `unwound()` ejecuta el POP debido y limpia el desenrollado. Cinco líneas.
  - `executeMutantCode`: el `CALL` emulado ataja su retorno con la misma firma (`pushedAt + 2` como entrada y como antes).
  - `ownAddress(int...)` e `isOwnAddress(int...)` quedan: las usan las fuentes guardadas de `minizx/emulation` (1355 y 380 sitios). El nuevo recibe `int[]` y no varargs, para no ser ambiguo con el viejo.
  - Se borraron cinco líneas en blanco sobrantes (después de `dec16` e `inc16`) para no pasar el techo.
- `bytecode/.../generators/RoutineBytecodeGenerator.java` (908 → 894, −14; techo 908):
  - `entered` y `before` son locales que se insertan al principio del método (`Label.insert` sobre `begins`) la primera vez que un sitio necesita atajar. `stopUnwindingHere` pone `before` = `pushedAt + 2` si viene de una llamada que empujó, y el SP de entrada en otro caso (partes, saltos de cola, despachos, el sitio que origina). El bloque `unwound` usa el `before` que dejó el sitio que saltó a él.
  - `ownAddress(Collection)`: un solo lugar arma el arreglo y llama al runtime con los dos SP. Lo usan los `catchPoints`, la vuelta de la llamada (`resumeAddress`) y el bloque `unwound`.
  - `emitUnwound`: un `ownAddress` sobre todo `caught()`; se borran `goOnAtLanding`, la partición en guardados y no guardados, `returnsOfOwnCalls()` y `ifStackAtOrUnder`.
  - Borrado `loadPoppedReturnAddress`: el registro del POP debido lo carga el runtime (`popInto`) con el retorno que ahora siempre está empujado.
  - Un `POP` fuera de toda rutina en un punto de atajo pasa por `throwAtVirtualPop`: desenrolla con el registro debido y vuelve a preguntar en el mismo manejador, donde la pila dice si este marco sigue vivo. Antes retornaba siempre y no pasaba el registro.
  - `pushesReturnAddress(callSite, callee, trampoline)` (R1): único dueño de "esta llamada puede desenrollar": empuja si lo que se alcanza, una rutina (su familia) o un trampolín (rutina desconocida), puede desenrollar, o por la regla de antes de `RoutineManager`.
  - Campo `pushedAt` (de paquete) junto a `resumeAddress`.
- `bytecode/.../generators/InstructionsBytecodeGenerator.java` (640 → 640, 0; techo 640; `Routine` importado en vez de calificado, la línea se compensa juntando `callSite` y `returnAddress` en una declaración):
  - `visitingCall` y `visitingRst` comparten `call(int)`: `RST` empuja con la misma regla, pasa por `returnedFrom` y por el trampolín como un `CALL`.
  - El `push` pasa adentro de `inPagedBank`, por banco, porque la regla mira el llamado de cada banco; `returnedFrom` ya estaba por banco. Una llamada a un trampolín empuja siempre (lo decide `pushesReturnAddress`, ya no `call`); una a código sin traducir, no.
  - `returnedFrom` lleva la comparación que antes delegaba en `ifStackAtOrUnder` (mismo bytecode; la decisión de la parada 3 lo deja como está).
- `RoutineManager` sin cambios (873).
- **Neto de código:** −14 (RBG −14, IBG 0, `SpectrumApplication` 0 con −5 líneas en blanco). El documento estimaba +10 a +20.
- **Reuso:** `unwound()` para ejecutar el POP debido y terminar el desenrollado, `throwAtVirtualPop` para el `POP` de un punto de atajo, `context.mayUnwind` (el mismo conjunto que decide el `if (unwinding())`) para R1, `addresses`, `returnedFrom`, `inPagedBank`, el camino de `visitingCall` para `RST`.

**Tests created/changed** (`SpectrumApplicationTest`, del runtime):
- `aFrameCatchesWhileItsReturnOrTheOneOfItsCallIsStillOnTheStack`: vivo por `entered`, vivo solo por `before`; al atajar se limpia el desenrollado.
- `aFrameWhoseReturnAndTheOneOfItsCallWereTakenLetsTheUnwindingGoOn`: muerto, devuelve −1 y el desenrollado sigue.
- `theOwedPopCountsAsDoneAndTheFrameThatCatchesDoesIt`: el +2 del POP debido justo en el borde (−1 con `entered` = SP, ataja con SP + 2); al atajar hace `popInto` (HL = 1234, SP + 2).
- `theStackComparisonWrapsAtTheTopOfMemory`: SP = FFFE con POP debido se compara contra 0000 (vivo) y no contra FFFE.
- Los cuatro son rojos en HEAD (no compila: `ownAddress(int, int, int[])` no existe).

**Tests created/changed** (`RecordedProgramTests`):
- Nuevo `anRstWhoseHandlerReadsTheByteAfterItThroughItsReturnPushesTheReturn` (ROM `RST 08`: `POP HL; LD A,(HL); INC HL; PUSH HL; RET` lee el byte que sigue al `RST` y vuelve después de él): **rojo en HEAD** (`IllegalStateException: after $0008`: el `RST` no empujaba su retorno y el manejador sacaba basura), verde con 8a.
- Afirmación de marcos: campo `framesOverStack` (8 por defecto). Con un valor menor se mira en cada paso, no cada 50.
- `aCalleeJumpingBackIntoItsCallersCodeReturnsThroughTheCallersRet` y `aReturnPoppedDeepInsideACallIsAnAbandonmentOfThatCallsFrameWhateverTheStackDidSince`: `framesOverStack = 4` (lo que da la regla; el `$8012` de adentro anida legítimamente por el `JP` de `$8041`).
- `aRoutineReenteredThroughATailJumpAfterTakingAndPushingBackItsReturnRecurses`: sin cambio. Su anidamiento legítimo (los `JP 8010` de la recursión son llamadas de Java) llega al mismo exceso, 3, que el atajo del marco muerto: una cota por paso no lo distingue.
- Nuevo `anUnwindingToAnAddressOfARoutineActiveTwiceStopsAtTheActivationWhoseReturnIsStillOnTheStack`: 8030 tira dos retornos y salta al código de 8010, que corre en una segunda activación del método de 8000; su `RET` toma el retorno que las dos activaciones atajan en 8005. Ataja la de afuera.
- Nuevo `aFrameThatRaisedItsStackAboveWhereItEnteredStillCatchesTheUnwindingOfItsCalls` (Emlyn BA29 reducido): el bucle entra con la pila en 9000, la pone en FF00 y sus llamadas descartan su marco; ataja con `SP > entrada` gracias a `antes`.
- **Evidencia de rojo:** rojos en HEAD los cuatro del runtime y el del `RST` (verificado sobre una foto de `e293cca` con los archivos de tests nuevos). Los cinco de esta lista están verdes en HEAD (verificado sobre una foto de HEAD con el archivo de tests nuevo). La guarda de la fase 6 ya evitaba los atajos de marco muerto de los tres tests de la tercera fila (la sonda de la fase 7 corrió sobre `9eebdcf`, antes de esa guarda), y en el test nuevo HEAD no le da 8005 a la activación de adentro porque la llamada no empujaba. Para ver que las afirmaciones prueban la regla se corrió el código nuevo con el chequeo de pila apagado (todo marco vivo): fallan `aCalleeJumpingBack…` y `aReturnPoppedDeep…` ("6 translated routines nested in Java for 1 words") y el nuevo de la rutina activa dos veces ("3 … for 0 words"). Con solo el SP de entrada (sin `antes`) el test del marco que subió su pila sigue verde: el desenrollado termina en el emulador y vuelve al bucle por `runTranslated`, sin diferencia visible en el lockstep ni en la cota.
- **Esperados que cambian** (22; todos con el lockstep del bytecode pasando antes de comparar el texto; revisados por clase de línea: solo aparecen `int vN = this.SP()` al principio, `push` + `returnedFrom` en llamadas a rutinas que desenrollan, `before = pushedAt + 2`, `ownAddress` con tres argumentos, y desaparecen las cargas constantes de `loadPoppedReturnAddress`):
  - Llamadas que pasan a empujar (R1) y `ownAddress` de tres argumentos: `greatEscape691A…`, `wallyEE9C…`, `renegade840C…`, `renegade128At8011…`, `renegade128At7C46…`, `renegadeF28C…`, `headOverHeels70E6…`, `headOverHeels7049…`, `batman61BA…`, `skoolDaze6921…`, `targetRenegade5B34…`, `targetRenegadeC3A4…`, `aCalleeThatPopsItsReturnAndJumpsBackToTheLoop…`, `aPushedCodeAddressIsAPlantedContinuation`, `resetStackInSharedCodeFromDifferentRoutines`, `droppingReturnAddresses`.
  - El POP debido lo hace el runtime en vez de una constante: `poppingReturnAddress` (`HL(2)`), `poppingReturnAddressWithPendingBranches` (`HL(3)`), `popping2ReturnAddresses` (`HL(8)`), `popping2ReturnAddressesB` (`HL(4)`, `HL(10)`), `targetRenegadeDA70…` (`DE(0x8012)`). En todos el valor que el runtime saca es el retorno empujado, el mismo de la constante.
  - `popping2ReturnAddresses`: el `POP` de 16 desenrolla a 17 con `"HL"` y vuelve al manejador, que no tiene 17 y retorna (antes retornaba directo).
  - Los bloques `unwound` pierden la comparación `(entered - SP & 0xFFFF)` de la fase 6: ahora la hace el runtime (`popping2ReturnAddressesB`).
  - `headOverHeelsC219IsDataAForkRunsAsCode` cambió en la primera versión (empujaba antes de llamadas a código sin traducir) y volvió al texto de HEAD con el arreglo.

**Verificación** (`runs/dm-f8a-b` contra `runs/dm-f6-b` para Sir Fred y Skool Daze, `runs/dm-f6-a` para el resto, `runs/dm-f8a0-b` para Head over Heels y Renegade 128):
- Batería: OK (382 tests: 375 + 2 nuevos + 1 del `RST` + 4 del runtime).
- Lockstep por bytecode, iguales: Emlyn 71451, Sir Fred 21576, Turbo Esprit 36888, Dynamite Dan 52879, Lords of Midnight 42451, Renegade 29994, Manic Miner 67812, Bruce Lee 31264, Head over Heels 174364, Renegade 128 111690, Zynaps 75680, Skool Daze 133033. JSW traduce y corre (`ok=true`).

| juego | M1 `isNextPC` | `setNextAddress` | M3 | métodos | `ownAddress` | bytes de clase | método más grande |
|---|---|---|---|---|---|---|---|
| Sir Fred | = | = | = | = | 101 → 97 | 515664 → 527336 (+2,3 %) | `$9F25` 17162 → 18998 |
| Emlyn | = | = | = | = | 31 → 30 | 548215 → 547998 | `$BA29` 32090 → 32230 |
| Turbo Esprit | = | = | = | = | 381 → 377 | 596969 → 601382 | `$8937` 13445 → 13476 |
| Skool Daze | = | = | = | = | 148 → 141 | 347315 → 352725 | `$7DEA` 15776 → 16775 |
| Dynamite Dan | = | = | = | = | 32 → 28 | 219618 → 220902 | `$53209` 8201 → 8403 |
| Lords of Midnight | = | = | = | = | = | 325335 → 326223 | `$61DD` 13112 → 13633 |
| Renegade | = | = | = | = | 44 → 43 | 248094 → 249944 | `$883E` 7103 → 7652 |
| Manic Miner | = | = | = | = | = | 120461 → 120049 | `$8636` 20049 → 20283 |
| Bruce Lee | = | = | = | = | = | 196521 → 196690 | = |
| Zynaps | = | 18 → 17 | = | 386 → 385 | 23 → 20 | 294518 → 295928 | = |
| Head over Heels | = | = | = | = | 134 → 130 | 422954 → 432205 | = |
| Renegade 128 | = | = | = | = | 105 → 102 | 384759 → 387130 | `$6CF1` 16944 → 18111 |
| JSW | = | = | = | = | 22 → 21 | 124975 → 125730 | `$34463` 15671 → 15907 |

- **Contadores de despacho:** iguales en todos. Lo de Zynaps (`$85B2` desaparece, la rutina 85AD–85C9 queda entera) no es de esta fase: `dm-f6-a` es anterior a `dfb1451`/`e293cca`, y Zynaps traducido sobre HEAD (`runs/dm-f8a-headz`, foto de `e293cca`) ya da `setNextAddress` 17, 385 métodos y la rutina entera, con el mismo cuadro 75680.
- **M4** (`ownAddress`) baja en casi todos: el bloque `unwound` tiene un solo `ownAddress` en vez de dos (guardados y no guardados).
- **M6:** `depth.sh` igual ventana por ventana. Sir Fred mínimos 5, 2, 2, 2, 5 (máximo 28); Emlyn 2, 1, 8, 8, 13, 18 (máximo 31); Renegade 3, 1, 1, 1, 1, 1 (máximo 33), igual que `dm-f6-a` corrido con el mismo `depth.sh`. Nada sube.
- Regiones irreducibles iguales salvo Manic Miner 8 → 7. Sin `goto_w`. `$BA29` de Emlyn sigue debajo de 32 KB.
- **Primera versión** (`runs/dm-f8a`): mismos cuadros, contadores y profundidad, pero Renegade 128 pasaba de 384759 a 616107 bytes (`$6828` 14511 → 28073): con `mayUnwind(null)` verdadero, las llamadas a código sin traducir empujaban y comprobaban la vuelta para nada (123 en `$FE03`). Ahora solo empujan las llamadas a una rutina que puede desenrollar o a un trampolín.
- **cerco** `translator`: 1155 hallazgos, los mismos que antes (comparada la lista). `bytecode` (después de la revisión, igual): 1 hallazgo nuevo, `no-conditional-chain` en `InstructionsBytecodeGenerator.call(int)`: es la escalera de tres ramas (rutina, trampolín, sin traducir) que estaba congelada en `visitingCall(Call)` y se movió al método que comparten `CALL` y `RST`. cerco reescribió su base (133 → 130 congelados: se fueron el cast de `loadPoppedReturnAddress`, la escalera de `visitingCall` y la de `visitingRst`). Las 8 autopsias pendientes son de antes.
- **Sonda de la sección 3:** no se corrió. El parche es sobre `9eebdcf` (tiene `callBodyAgainWhileItLandsBack`, que la fase 6 borró) y con la regla en el runtime un atajo de `ownAddress` en un marco muerto no puede pasar por construcción: el único camino que ataja sin mirar la pila es `unwound()` del emulador, que es la raíz.

**Cambios fuera de la letra del plan:**
- `returnedFrom` sigue en el bytecode (parada 3): `ifStackAtOrUnder` se borra y su comparación queda escrita en `returnedFrom`, su único otro usuario. El chequeo del bloque `unwound` sí pasó al runtime.
- `antes` es el SP antes de la llamada solo en las llamadas que empujaron; en partes, saltos de cola y despachos es la entrada del método, hasta 8b/8c (decisión anotada en R2 de `regla-de-pila.md`). Capturar el SP antes de cada una costaría código en cada sitio; ningún juego ni test lo pide.
- **Prueba de `antes`:** no hay. La batería entera con `stackBefore` forzado a la entrada (arreglo temporal, revertido) da 382 tests y 16 fallas, las 16 `ComparisonFailure` del texto esperado (el lockstep de esos tests pasa antes de comparar el texto): ningún test prueba `antes`. Tampoco se pudo escribir un test que lo distinga: el marco que subió su pila (Emlyn BA29 reducido) ataja igual con solo la entrada, porque el desenrollado que se le escapa termina en el emulador y vuelve al bucle por `runTranslated`, sin diferencia en el lockstep ni en la cota de marcos. Queda dicho en R2.
- **Un dueño para "esta llamada puede desenrollar":** el término del trampolín pasó a `pushesReturnAddress`. Derivar de ahí también el `afterInvoke` de `invokeTransformedMethod` se probó (`runs/dm-f8a-c`: `mayUnwind(topParent(target))` en los dos): Sir Fred y Emlyn salen byte a byte iguales a `dm-f8a-b` y la batería pasa, pero no se dejó: `afterInvoke` pregunta por el método que se invoca, que puede ser una parte entrada por el medio, y `routinesThatMayUnwind` tiene partes (lo usa así `stopUnwindingHere` para las partes), así que cambiar la pregunta a la familia es otra regla, no la misma; y el helper costaba 5 líneas sobre el techo de `RoutineBytecodeGenerator`, que cerco había bajado a 894. La escalera de `call(int)` (rutina, trampolín, sin traducir) no se va con esto: es la elección de qué invocar, no la de empujar.
- Una llamada a un trampolín empuja siempre (no se sabe a qué rutina va).

**Riesgos:**
- Las partes tienen su propia entrada: un marco del Z80 repartido en una parte se mide con el SP con el que se llamó a la parte, no con el de la rutina. Si una parte subiera la pila por encima de eso y atajara por un salto de cola, se daría por muerta y el desenrollado seguiría hacia arriba. No aparece en los 12 juegos.
- Saltos de cola y despachos en un marco que subió su pila se miden solo contra la entrada (ver arriba).
- `ownAddress(int...)` e `isOwnAddress(int...)` sin pila siguen en el runtime por las fuentes guardadas; se van en la fase 13.
- El atajo vuelve al manejador después de un `POP` fuera de rutina: con la regla, ataja ahí si el marco sigue vivo y tiene la dirección siguiente. Antes retornaba siempre.

**Git Commit Message:**
```
feature: Find the frame that catches by the stack

- ownAddress(entered, before, addresses): a frame catches only
  while its return or its call's is still on the stack, counting
  the owed POP, which the runtime does when it catches
- Calls and RSTs to a routine that may unwind push their return
- The unwound block checks all it catches in one ownAddress
- Drop loadPoppedReturnAddress, returnsOfOwnCalls and
  ifStackAtOrUnder
- RST shares the CALL path
```
