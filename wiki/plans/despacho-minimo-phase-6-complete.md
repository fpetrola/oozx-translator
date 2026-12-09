## Phase 6 Complete: los aterrizajes se resuelven después de la llamada (P1a, con la decisión H, diseño b)

`$DIR_body` y su envoltorio desaparecen: cada rutina vuelve a ser un solo método. Un desenrollado que llega al marco que lo ataja salta ahí mismo a la etiqueta del aterrizaje desde el bloque `unwound`, en vez de volver al envoltorio y entrar otra vez por el despacho del principio. Con el diseño (b) (Fernando, 2026-12-09) **los aterrizajes siguen despachados al principio**: el emulador puede entrar en ellos por dirección (después de un `LD SP` + `RET`, o de una interrupción que tira los marcos) y hoy no se sabe cuáles. Sacar ese despacho pasa a después de las fases 8 y 10. Los 10 juegos y JSW pasan con los mismos cuadros; M6 baja un marco por rutina con aterrizajes (Sir Fred: mínimo por tramo 10 → 5).

**Files created/changed:**
- `bytecode/.../generators/RoutineBytecodeGenerator.java` (944 → 908, −36; techo de cerco 908):
  - Borrados: `landsBackInItself`, `callBodyAgainWhileItLandsBack`, el campo `reentries`, `reentriesFromUnwinding`, `comeBackAt`, el label `start`, `leaving`, `elsewhere`, `entriesBackFromUnwinding` y la tercera fuente de `dispatched`.
  - `generate()`: un método por rutina.
  - `emitUnwound` + `goOnAtLanding`: un `ownAddress` sobre lo que ataja el marco; por cada dirección `goTo` si tiene etiqueta, `tailJump` si no (las de una parte van por `partContaining`, con la dirección llevada). Un solo bucle para los propios y los de afuera.
  - `caught()`: retornos descartados, aterrizajes con etiqueta o en una rutina y los retornos de las llamadas por las que salieron sus partes.
  - `returnsOfOwnCalls()` + campo `entered`: el arreglo de Skool Daze (9d9252f) pasa al bloque. Los retornos de las llamadas propias **y de sus partes** (`ofItsParts` false y true, la nota de la revisión) se toman solo bajo `ifStackAtOrUnder(entered, SP)`; `entered` es el SP al entrar al método, leído solo si hay tales retornos.
  - `stopUnwindingHere`: si los `catchPoints` de la llamada, más su `resumeAddress` cuando es un aterrizaje, ya cubren todo `caught()`, vuelve directo; si no, va a `unwound`. Sin esto el bloque repetía una comparación que ya había fallado (`ownAddress{2}` dos veces en `popping2ReturnAddresses`, `ownAddress{0x8108}` en `aCalleeThatPops…`) y agregaba una segunda entrada al bucle. El chequeo de pila del bloque sigue sirviendo cuando el desenrollado llega por otra llamada (`popping2ReturnAddressesB`, la llamada a `$22`), que es el caso de Skool Daze.
  - `caught()` y `returnsOfOwnCalls()` se calculan una vez, como `landings()`.
  - Queda un `SP()` sin uso al principio cuando ninguna llamada llega al bloque con un retorno propio (`popping2ReturnAddresses`). Es una lectura por activación, como hacía el envoltorio; decidirlo antes de generar las llamadas costaría más código.
  - `reportEntries`: pierde la condición sobre `reentries`.
- `bytecode/.../Decompiler.java` (0): `FAILED_METHOD` pierde `(?:_body)?`; el comentario de Sir Fred nombra `$9F25`.
- `translator/.../bytecode/BytecodeGeneration.java` (+1): constante `NOT_DECOMPILED`, el texto con el que se reemplaza un método que Fernflower no pudo; la usa el test.
- `translator/src/test/.../RecordedProgramTests.java` (−66) y `RoutinesTests.java` (−46): esperados, tests y helper `callsIn` (abajo).
- **Neto de código:** −35 (−36 + 1). `RoutineManager` y `StateBytecodeGenerator` sin cambios (la variante del plan los tocaba; con (b) volvieron a HEAD). El plan estimaba −30 con H.
- **Reuso:** `tailJump`/`goTo`/`partContaining` para ir al aterrizaje, `ifStackAtOrUnder` (dueño único del chequeo de pila), `landingsOf`, `returnsOfCallsInTakenByNonLocalReturns`, `catchPointsOfCallsIn`.

**Batería: solo bytecode** (decisión de Fernando, 2026-12-09): `generated()` corre la fuente decompilada solo si no tiene `NOT_DECOMPILED`. El método no decompilado ya se imprime (`NOT DECOMPILED (attempt n)`) y el reintento de Fernflower queda como estaba. El lockstep del bytecode sigue siendo obligatorio en todos los tests. Hoy no decompilan `aCallSiteWhoseContinuationDependsOnARegisterIsAJumpTable` (`$8000`) y `targetRenegadeE0D6…` (`$D6E4`): "parsing failure", porque `unwound` salta a una etiqueta dentro de un bucle que ya tenía otra entrada. Es el caso para el que existía `landsBackInItself`.

**Tests created/changed:**
- Nuevo: `aLandingTwoCallsReachIsTakenAfterThemInOneBlockWithoutABody`. Dos `CALL 8100` que hacen `LD SP` + `JP 8010`. Afirma que no hay `$8000_body`, un solo caso `isNextPC(0x8103)` al principio (es entrada del emulador después del `LD SP`), un `ownAddress` (un bloque) y dos `unwinding` (las dos llamadas). Rojo sobre HEAD: `$8000_body` existe y el despacho está en el cuerpo.
- Reemplaza a `aRoutineAnUnwindingLandsBackInCallsItsBodyAgainInsteadOfJumpingBackToItsStart`, que afirmaba el cuerpo.
- Reescrito: `theReturnOfACallAPartWentOutThroughIsDispatchedOnceAtTheStartOfItsLoop` → `…IsTakenAfterThePartAndNotDispatched`. 814B ya no se despacha en 8100; se toma en `unwound` bajo el chequeo de pila. Afirma `isNextPC` sin 0x814B y un solo setter de C en `$8100`. Rojo sobre HEAD: `$8100` era el envoltorio, sin setters de C.
- `aRetOfARoutineEnteredAgainFromItsOwnCallUnwindsThroughTheFramesBetween` (Skool Daze) sigue verde.
- `assertEveryAddressCarriedIntoAMethodIsDispatchedThere` y `membersOfALoopWhereAJumpBackLands…` dejan de buscar `_body`.
- **Esperados que cambian, con el salto nuevo contra el caso que desaparece** (todos revisados a mano; la dirección a la que va el `ownAddress` del bloque es la misma que despachaba el cuerpo):
  - `wallyEE9C…`: EE9F → cabeza del bucle (`$EB55`), lo mismo que `isNextPC(EE9F)` del cuerpo.
  - `greatEscape691A…`: 691A → `SP(FFFF)` y el bucle; 691D → el bucle sin `SP`. Igual que el cuerpo.
  - `headOverHeels70E6…`: 70E9 → cabeza del bucle (XOR A).
  - `renegadeF28C…`: `$F36E` F28F → `A=71; $9E49`; `$F460` F280 → `$F280()`. Iguales a los casos del cuerpo.
  - `renegade128At7C46…`: `$7C77` 7C49 → `$9FDD`; `$7C87` 7C3E → `$7C3E()`.
  - `aCalleeThatPopsItsReturnAndJumpsBackToTheLoop…`: 8108 → `INC C`. Lo toma la comprobación de la vuelta de su propia llamada, en el sitio de la llamada; no queda bloque.
  - `batman61BA…` (61BD), `headOverHeels7049…` (704C), `targetRenegade5B34…` (5B37): el aterrizaje sigue donde termina el `if(!isNextPC)`, el mismo código que el cuerpo despachaba.
  - `popping2ReturnAddresses`: 2 → `C=3`, en el sitio de la llamada (era el envoltorio con el chequeo de pila). `popping2ReturnAddressesB`: 2 → `C=2`, en el sitio de la primera llamada y, desde la segunda (`$22`), bajo el chequeo de pila. El cuerpo despachaba el mismo 2 a ese `C=2`. `droppingReturnAddresses`: 1 → `SP(FC00)` y el bucle; 2 → el bucle. `resetStackInSharedCodeFromDifferentRoutines`: `$0` 18 → `C=20`; `$2` 7 → `A=1`; `$16` 16 → su principio.
  - Aterrizaje en la entrada sin llamada que desenrolle (el envoltorio no hacía nada útil; ahora no hay bloque): `renegade840C…` (840F), `renegade128At8011…` (8014), `renegade128At7C18…` (7C1B), `skoolDaze6921…` (6924), `zynaps8D60…` (8004, 9000/9004).
  - Ningún esperado fuera de la lista cambia. Siete cambiaban en la primera versión (`targetRenegadeC3A4/C461/D8AE/C7A8…`, `aSiteWithRecordedVersions…`, `aPushedCodeAddress…`, `aMutantOpcode…`): el bloque repetía la comprobación de la vuelta de la llamada. Con la vuelta contada como resuelta (revisión) quedan como en HEAD.
  - Solo comentarios: `aLoopWhoseMethodNeedsAWideForwardJump…`, `aMethodTheJvmRejects…`.

**Verificación** (`runs/dm-f6-a` contra `runs/dm-fix-land-a`):
- Batería: OK (372 tests).
- Lockstep por bytecode, iguales: Emlyn 71451, Sir Fred 21576, Turbo Esprit 36888, Dynamite Dan 52879, Lords of Midnight 42451, Renegade 29994, Manic Miner 67812, Bruce Lee 31264, Zynaps 75680, Skool Daze 133033. JSW traduce y corre (`ok=true`).

| juego | M1 | M2 | métodos | `isOwnAddress` | `ownAddress` | chequeos `unwinding` | irr |
|---|---|---|---|---|---|---|---|
| Sir Fred | = | 105 → 123 | 940 → 900 | 27 → 0 | 84 → 111 | 715 → 675 | 13 → 24 |
| Emlyn | = | 73 → 74 | 1425 → 1420 | 5 → 0 | 27 → 31 | 209 → 204 | 18 → 19 |
| Turbo Esprit | = | = | 751 → 721 | 29 → 0 | 358 → 381 | 651 → 621 | 27 → 33 |
| Skool Daze | = | 176 → 182 | 584 → 523 | 25 → 0 | 133 → 153 | 442 → 381 | 8 → 18 |
| Dynamite Dan | = | = | 157 → 149 | 8 → 0 | 24 → 32 | 117 → 109 | 2 → 5 |
| Renegade | = | = | 292 → 284 | 5 → 0 | 41 → 44 | 201 → 193 | 10 → 11 |
| Manic Miner | = | = | 70 → 63 | 7 → 0 | 44 → 51 | 48 → 41 | 4 → 8 |
| Zynaps | = | = | 392 → 386 | 7 → 0 | 19 → 23 | 194 → 188 | 7 → 8 |
| Bruce Lee | = | 6 → 7 | 124 → 122 | 2 → 0 | 0 → 2 | 25 → 23 | 3 → 4 |
| Lords of Midnight | = | = | 263 → 262 | 1 → 0 | 2 → 3 | 26 → 25 | = |
| JSW | = | = | 42 → 38 | 3 → 0 | 19 → 22 | 24 → 20 | = |

- **M1 igual en todos**, como manda (b): los aterrizajes siguen despachados. El plan estimaba Sir Fred −37, Emlyn −12 y JSW 6 → 0; eso queda para después de las fases 8 y 10.
- **M4** (comparaciones después de la llamada) sube: `ownAddress` +27 en Sir Fred, +23 en Turbo Esprit.
- **M2 sube** en Sir Fred (+18), Skool Daze (+6), Emlyn y Bruce Lee (+1). Diff de los sitios en Sir Fred: son 18 direcciones de aterrizaje dentro de una tarea aparte (`$9F25` 17, `$5D01` 1). Ahora tienen dos sitios: el caso del despacho al principio (lo de siempre) y el bloque `unwound`, que entra a la tarea llevando la dirección, como dice el plan hasta la fase 8. Antes el envoltorio volvía a pasar por el despacho. Se va cuando el despacho de aterrizajes se saque.
- **M6:** 61 métodos menos en Skool Daze, 40 en Sir Fred, 30 en Turbo Esprit (los `_body`). `depth.sh` Sir Fred: mínimos por tramo 7, 3, 4, 4, 10 → 5, 2, 2, 2, 5 (máximo 39 → 28); las pilas muestran que faltan justo los `_body`. Emlyn igual (2 … 18). Ningún mínimo sube.
- Regiones irreducibles suben: los saltos de `unwound` a una etiqueta dentro de un bucle. El plan lo acepta; no es condición.
- Método más grande: Sir Fred 16685 → 17162, Emlyn 31971 → 32090 (`$BA29`, sigue debajo de 32 KB); sin `goto_w`; mismos intentos.
- **cerco** `bytecode`: 0 hallazgos nuevos. Desaparece el `absence-as-state` de `RoutineBytecodeGenerator.reentries` y cerco pide su autopsia (`.cerco/autopsies/pending/2026-12-09-absence-as-state.md`, sin llenar). `routines` no se tocó.

- **Después de la revisión** (`runs/dm-f6-b` contra `runs/dm-f6-a`, Sir Fred y Skool Daze): mismos cuadros (21576 y 133033) y JSW corre. `ownAddress` (M4) baja 111 → 101 en Sir Fred y 153 → 148 en Skool Daze: eran las comprobaciones repetidas. Irreducibles 24 → 23 y 18 → 16. M1, M2, métodos y chequeos de `unwinding` iguales. Profundidad de Sir Fred igual (mínimos 5, 2, 2, 2, 5). Los demás juegos no se corrieron de nuevo; el cambio solo saca una comparación que ya había fallado.

**Cambios fuera de la letra del plan:**
- Diseño (b): los aterrizajes siguen despachados al principio. La variante del plan (sin despacho) rompía `resettingTheStackReturnsTwoLevels` y la semilla 2 de los programas al azar: el emulador volvía al aterrizaje por dirección, después de un `LD SP` + `RET`, y ya no tenía caso. Con la regla que pedía, las interrupciones fallaban también.
- La batería pasa a exigir solo bytecode (decisión de Fernando).
- El chequeo de pila de Skool Daze también cubre los retornos de las llamadas de las partes (nota de la revisión de 9d9252f).

**Diferido y pendiente para el plan de la fuente:**
- El test en rojo 4 del plan (JSW 34463 sin despacho al principio) queda para después de las fases 8 y 10, con el despacho de los aterrizajes (diseño b). JSW sigue con M1 igual.
- Fuente: dos casos de la batería no decompilan (`aCallSiteWhoseContinuationDependsOnARegisterIsAJumpTable`, `$8000`; `targetRenegadeE0D6GoesBackIntoTheMainLoopThatCaughtItInsteadOfCallingItAgain`, `$D6E4`). Las regiones irreducibles suben en todos los juegos que cambian: Sir Fred 13 → 24, Skool Daze 8 → 18, Turbo Esprit 27 → 33, Manic Miner 4 → 8.

**Riesgos:**
- Lo que antes era despacho de `reentries` y no de `entries` (retornos descartados, aterrizajes en partes, retornos de llamadas de partes) ya no tiene caso al principio. M1 no cambió en ningún juego, así que hoy no había ninguno solo por esa causa.
- `SpectrumApplication.isOwnAddress(int...)` ya no lo genera nadie, pero lo usan las fuentes guardadas en `translator/src/main/java/.../minizx/emulation`. Queda para la fase 13.
- Con la fuente afuera de la batería, una regresión de Fernflower ya no rompe ningún test. Se ve en el log (`NOT DECOMPILED`).

**Review Status:** APPROVED con puntos menores, aplicados: vuelta de la llamada contada como resuelta, `caught()` y `returnsOfOwnCalls()` cacheados, filtro de nulos en `assertEveryAddressCarried…`, diferidos anotados.

**Git Commit Message:**
```
feature: Resolve landings after the call

- Drop the _body method and the wrapper that called it again:
  one method per routine, one Java frame less per landing routine
- The unwound block takes each landing at its label, or enters
  the part or routine it is in, in one loop
- Returns of own and parts' calls only while SP is at or under
  where the activation entered
- Return at once when the call's catch points cover the frame
- Landings stay dispatched at the start for the run time
- Tests check the decompiled source only when Fernflower can
```
