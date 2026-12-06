## Phase 3 Complete: entradas del plegado de ciclos (3b-1 y 3b-2)

Un método consumía cada entrada al principio (`isNextPC(X)`) y la volvía a poner (`setNextAddress(X)`) para la cabecera de su región, que la despachaba de nuevo; ahora la entrada queda pendiente para esa cabecera, y si la cabecera es la entrada de la rutina ni siquiera lleva `case` (3b-1). Sir Fred 758/731 → 610/583; Turbo Esprit 424/258 → 373/207; Emlyn 560/427 → 474/341. Además una tarea de un plegado a la que solo llega el código propio de la cabeza y que sigue en un solo lugar pasa a ser código de la cabeza, con tope `translation.headBytes` = 700 (3b-2): absorbe una sola tarea, en Turbo Esprit (`isNextPC` 207 → 206); la ganancia es marginal. Hallazgos: el despacho que queda en 9F25 está en seis cabeceras anidadas con el mismo par sin efecto; y Emlyn no hacía lockstep desde las fases 1 y 2, por dos causas ajenas a esta fase, arregladas después del cierre (4674cff, 252aefd).

**Files created/changed:**
- bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/RoutineBytecodeGenerator.java (+15/-15, 3b-1)
- bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/StateBytecodeGenerator.java (+34/-3, 3b-2)
- routines/src/main/java/com/fpetrola/z80/routines/RoutineManager.java (+1/-1, 3b-2: `merge` público)
- translator/src/test/java/com/fpetrola/z80/instructions/tests/RecordedProgramTests.java (+32/-131 en 3b-1, +67 en 3b-2)
- wiki/plans/fase3/resumen-3b.md (lo medido)

**Functions created/changed:**
- RoutineBytecodeGenerator.dispatchEntries (3b-1: la cabecera de cada entrada se calcula una vez; sin `case` para la que despacha la entrada de la rutina; un solo lambda para `goTo`)
- StateBytecodeGenerator.foldJumpCyclesIntoTheirHeads (3b-2: absorbe las tareas que son tramo de la cabeza)
- StateBytecodeGenerator.isStretchOf, foldedBytes, maxHeadBytes, hasParts (nuevas; `hasParts` la comparte `cut`)
- RoutineManager.merge (pasa a público)

**Tests created/changed:**
- anEntryTheHeaderOfItsLoopDispatchesIsNotConsumedAndSetAgainAtTheStart (3b-1; falla con el generador viejo)
- 8 esperados regenerados por 3b-1 (pierden los pares `isNextPC(X); setNextAddress(X);` del principio del método)
- aTaskOfALoopThatOnlyItsHeadGoesToAndGoesOnAtOnePlaceIsCodeOfTheHead (3b-2)
- aTaskOfALoopStaysAPartWhenItsHeadWouldGrowOverItsBytes (3b-2, tope)
- aTaskOfALoopThatAnotherTaskGoesToStaysAPart (3b-2, predecesor que no es la cabeza)
- aTaskOfALoopCutIntoPartsStaysAPart (3b-2; error encontrado en la revisión: absorber una tarea ya cortada dejaba sus partes huérfanas)
- batería 350/0 con 3b-1 y 354/0 con 3b-2

**Review Status:** APPROVED (revisión independiente de las dos partes). De sus dudas salió un error real de 3b-2 (la tarea cortada en partes), cubierto con un test que fallaba y arreglado. cerco: ningún hallazgo nuevo; siguen los 5 de `bytecode` y los 12 de `routines` que ya estaban (RoutineBytecodeGenerator queda en 1025 líneas, igual que antes).

### Contadores (`setNextAddress` / `isNextPC`)

| Juego | antes (fases 1 + 2) | 3b-1 (2467c4e) | 3b-2 (b2ba005) |
|---|---|---|---|
| Sir Fred | 758 / 731 | 610 / 583 | 610 / 583 |
| Turbo Esprit | 424 / 258 | 373 / 207 | 373 / 206 |
| Emlyn (en el bytecode) | 560 / 427 | 474 / 341 | 474 / 341 |
| JSW (control) | 24 / 18 | 20 / 14 | 20 / 14 |
| Dynamite Dan (control) | 53 / 34 | 44 / 25 | 44 / 25 |

- Destinos distintos de `setNextAddress`: Sir Fred 200 → 199, Turbo Esprit 134 → 129. Casos de `runTranslated` (138 y 128), `jump(` (8 y 3) y `goOnFrom(` (46 y 59) no cambian.
- Emlyn se cuenta en el bytecode porque su fuente no tiene `$BA29_body` (ver abajo). En la fuente: 413/305 → 362/254 con 3b-1, igual con 3b-2.

### Criterios de hecho

| criterio | 3b-1 | 3b-2 |
|---|---|---|
| batería | 350/0 | 354/0 |
| Sir Fred, bytecode y fuente | 21576 y 21576 cuadros | 21576 y 21576 cuadros |
| Turbo Esprit, bytecode y fuente | 36888 y 36888 cuadros | 36888 y 36888 cuadros |
| Emlyn, bytecode y fuente | no pasa, igual que antes de la fase (cuadros 19509 y 7994) | no pasa, igual (19509 y 7994) |
| `notDecompiled` | 0 en Sir Fred y Turbo Esprit; 1 en Emlyn, como antes | igual |
| regiones irreducibles | 0 en Sir Fred y Turbo Esprit; Emlyn 2, las mismas 2 de antes | igual |
| JSW y Dynamite Dan | solo salen los pares que saca el cambio (4 y 9); DD 52879 cuadros | JSW idéntica a la de 3b-1; DD idéntica salvo números de etiqueta, 52879 cuadros |
| baja algún contador | sí | uno solo: `isNextPC` de Turbo Esprit, 207 → 206 |

Dos criterios no se cumplen al pie de la letra, y los dos por algo anterior o buscado:

- **Emlyn** no hace lockstep, pero tampoco lo hacía antes de la fase (sección siguiente). Ninguno de los dos commits lo cambia: mismos reintentos, mismos cortes, mismo cuadro, mismos contadores. Quedó arreglado después del cierre de la fase (4674cff y 252aefd): 71451 cuadros por bytecode y por fuente, `notDecompiled` 0 y `$BA29_body` sin región irreducible.
- **JSW y Dynamite Dan** no quedan con una traducción idéntica con 3b-1: pierden los mismos pares del principio del método que pierden los demás juegos. Es el efecto buscado; no hay ninguna otra diferencia.

### Emlyn: dos fallas anteriores a la fase, arregladas después

Emlyn no hacía lockstep con el generador de edf37bf, antes de cualquier cambio de esta fase: por bytecode terminaba en `StackOverflowError` (cuadro 19509) y por fuente en `not decompiled` (cuadro 7994, `$BA29_body`). Las fases 1 y 2 se verificaron con Sir Fred y Turbo Esprit, no con Emlyn. En la noche de referencia (a888f54) hacía los 71451 cuadros por bytecode y su fuente salía entera; el lockstep por fuente no se corrió esa noche. El detalle y la evidencia están en `wiki/plans/fase3/resumen-3b.md`, punto 5.

- **Recursión (bytecode), de la Fase 2.** Al sacar primero las partes de una sola salida, D2A0 pasa a ser una parte de BA29. Cuando después se corta la parte C673 (por los frames de cojen), su hija CCC1 salta a D2A0, que es hermana de su madre; ese salto no figuraba entre las salidas de CCC1 y el generador lo resolvía llamando otra vez a la cabeza (`setNextAddress(D2A0); $BA29()`), una vez por vuelta del bucle del juego. **Arreglada en 4674cff**: al cortar una parte sus hermanas quedan fuera de las regiones (`ControlFlowStructuring.outlines`), así que el salto es una salida de la parte hija, y la madre la devuelve para arriba (`goOn`). Test `aPartOfAPartThatGoesOnAtASiblingOfItsParentReturnsThere`.
- **Fuente sin descompilar.** El método que no salía era siempre `$BA29_body`, y la causa no eran las copias ni las partes de una sola salida. El principio del cuerpo despachaba C08E (la vuelta de una llamada por la que salió una de sus partes) derecho adentro del bucle principal, sin pasar por la cabecera: esas reentradas, que vienen de 3de43cc, no estaban entre las entradas que conoce `ControlFlowStructuring`. Los cortes de la Fase 2 dejaron a C08E dentro del bucle, que quedó con una tercera entrada, irreducible; Fernflower se quedaba dos veces sin sus 600 s en ese método y a la tercera daba `parsing failure`. **Arreglada en 252aefd**: todo lo que el principio del método despacha es entrada de la estructura, y la cabecera de una región despacha lo mismo que el principio. Test `theReturnOfACallAPartWentOutThroughIsEnteredThroughTheHeaderOfItsLoop`.
- **Resultado** (`runs/fase3-reentry`): batería 356/0. Emlyn hace 71451 cuadros por bytecode y por fuente, con la fuente entera y 456/333; `$BA29_body` queda sin región irreducible. Sir Fred, Turbo Esprit, JSW y Dynamite Dan salen con clases idénticas byte a byte a las de 3b-2. cerco: los mismos 5 hallazgos de `bytecode`; `RoutineBytecodeGenerator` y `ControlFlowStructuring` no crecen.
- **Lo que queda.** Emlyn sale en el quinto de seis intentos: dos se van en `Code limit reached` (las copias de la Fase 1 no cuentan para el tope de 4000 bytes de una rutina), uno en los frames de cojen y uno en que Fernflower se queda sin memoria en el análisis de variables de `$BA29_body` (a veces sin nombrar el método, y entonces el reintento no imprime nada). Los parches de prueba de `nightly/patches/fase3/` quedan como registro; a `variant-uncle.patch` lo reemplaza el commit.

### Decisiones

- **3b-1 va en `dispatchEntries`**, que es donde se arma el despacho de entrada, y reusa `headerFor`, `copy` y el `goTo` con dirección pendiente. RoutineBytecodeGenerator no crece (+15/-15).
- **3b-2 va en el plegado** (`StateBytecodeGenerator.foldJumpCyclesIntoTheirHeads`), no en el generador de rutinas: absorber una tarea es fusionar sus bloques en la cabeza antes de generar (`RoutineManager.merge`, que ya existía), así las etiquetas las emite el generador de siempre y no hay un segundo emisor.
- **Tope de 3b-2: 700 bytes Z80 estimados** para la cabeza con lo que absorbe (`translation.headBytes`). Sale de lo medido: la peor razón es 45 bytes de bytecode por byte Z80 (tareas de A368, Turbo Esprit) y cojen no puede saltar más de 32K: 32768 / 45 = 728.
- **Condición de 3b-2** (`isStretchOf`): un solo destino, sin partes, sin pop virtual ni retornos descartados, sin `CALL` que la llame, sin entradas desde afuera, y que solo el código propio de la cabeza llegue a su entrada. Se midió que una entrada sigue despachada mientras algo que no sea la cabeza salte a ella; absorber en ese caso no saca despacho y agrega un método de entrada.
- **3b-2 se commiteó con una ganancia marginal.** Cumple el criterio (baja un contador, no empeora ninguno, todo lo demás igual), pero son 31 líneas de generador para una tarea de un juego. La condición que deja afuera a casi todas es la de 3b-2 misma, no el tope (21 de 24 tareas evaluadas en Turbo Esprit; las 121 de 9F25 tienen otra tarea como predecesora). Si no vale lo que ocupa, `git revert b2ba005` lo saca sin tocar 3b-1.
- **Emlyn se arregló después de cerrar la fase**, en dos commits `fix:` aparte (4674cff y 252aefd), con el visto bueno del usuario. Los experimentos no se commitearon.

### Propuesta para la Fase 4

Después de esta fase el despacho de Sir Fred está en tres lugares: las cabeceras anidadas de `$9F25_body` (383 de los 610 `setNextAddress`), `runTranslated` (78) y los métodos de entrada (75). Los números de cada experimento están en `fase3/resumen-3b.md`, punto 4. Tres pasos, en este orden:

1. **Arreglar Emlyn: hecho** (4674cff y 252aefd, sección de arriba). Del reintento quedan dos cosas para decidir, que hoy no impiden nada: que ante `Code limit reached` se corte la rutina que pasó el límite y no la más grande (o que las copias cuenten para el tope), y que el intento en que Fernflower no devuelve fuente imprima sus avisos (hoy solo los imprime si nombra un método).
2. **Llevar la regla de 3b-1 a todas las cabeceras de región.** Una cabecera consume la entrada y la vuelve a poner para la cabecera de la región de adentro: es el mismo par sin efecto, entre cabeceras. Medido (experimento C, 2 líneas en `dispatchEntries`, neto 0): Sir Fred 610/583 → 245/218 y Turbo Esprit 373/206 → 279/112, con lockstep entero por bytecode y por fuente en los dos, nada sin descompilar y ninguna región irreducible; en la batería cambia el esperado de un solo test. Falta para commitearlo: su test rojo, Emlyn y los controles.
3. **La Fase 4 del plan (`runTranslated`)**, que es lo que queda después del paso 2: `runTranslated` y los métodos de entrada suman 153 de los 245 `setNextAddress` de Sir Fred y 169 de los 279 de Turbo Esprit.

Los otros dos experimentos:

- **B** (absorber una tarea también en la tarea que la precede, no solo en la cabeza): Sir Fred 610/583 → 534/478 con 40 tareas absorbidas, Turbo Esprit igual, lockstep entero por bytecode. Sirve y se puede sumar después del paso 2; falta medirlos juntos.
- **A** (que el salto de otra parte de la familia no cuente como entrada): no conviene. Baja menos que el paso 2 (Sir Fred 410/300) y deja `$A368_body` de Turbo Esprit sin descompilar.

**Git Commit Message:**
```
feature: Skip the double dispatch at a method start

- A method consumed each entry at its start and set it again for the
  header of its region, which dispatched it a second time
- The entry now stays pending for that header; one whose header is
  the routine's own entry needs no case at all
- Sir Fred setNextAddress 758 -> 610, Turbo Esprit 424 -> 373
```
```
feature: Fold a task only its head reaches into the head

- A task of a folded loop was always a part of the head, called and
  dispatched, even when only the head's own code went to it
- One that goes on at a single place is now merged into the head, up
  to translation.headBytes (700): cojen cannot jump over 32K
- Turbo Esprit isNextPC 207 -> 206 (one task); Sir Fred and Emlyn
  unchanged
```

Arreglos de Emlyn, después del cierre:
```
fix: Leave a part to a sibling of its parent through an exit

- A part cut again took a sibling of itself as code of its own piece:
  the piece got there by calling the head from inside itself, once
  more every turn of the game loop (Emlyn BA29, StackOverflowError)
- outlines leaves the siblings out of the regions, so the jump is an
  exit of the piece; goOn goes on only at own code or an own part
- Emlyn makes its 71451 frames by bytecode again; Sir Fred and Turbo
  Esprit classes unchanged
```
```
fix: Enter a re-entry inside a loop through the loop's header

- A body's start dispatches the returns of the calls its parts went
  out through, but the structuring did not know them as entries: one
  inside a loop was a second way into it, and Fernflower gave up on
  Emlyn's $BA29_body (time limit twice, then "parsing failure")
- Every address the start dispatches is an entry of the structuring,
  and a region's header dispatches the same ones into a part
- Emlyn's source comes out whole and makes its 71451 frames; Sir Fred
  and Turbo Esprit classes unchanged
```
