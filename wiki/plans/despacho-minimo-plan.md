# Plan: despacho mínimo (que en el bytecode solo quede el despacho por dirección inevitable)

Fecha: 2026-12-06. Rama `sirfred-1118`, sobre `2e7b9cb`, en el checkout principal. Continúa
`entradas-sin-despacho-plan.md` (fases 0 a 3 hechas) y absorbe sus fases 4 y 5. La entrada es
`wiki/workshop/despacho-minimo.idea.md` (el brief); las mediciones están en `wiki/plans/fase3/resumen-3b.md`.

Marcas: **[V]** verificado en el código, en un reporte o en un log de corrida; **[I]** inferencia o estimación sin medir.

## 0. Objetivo y alcance

- **Objetivo (Fernando):** minimizar los despachos a los que no se pueden evitar, para que el código generado tenga en
  su mayoría la forma de un programa de Java. En este plan solo cuenta el **bytecode**.
- **Fuera de alcance:** la fuente. Ni Fernflower ni el lockstep por fuente son condición de ninguna fase. `irr.sh` se
  corre y se anota como dato para el plan siguiente. P8 del brief queda afuera, y también regenerar el catálogo.
- **Despacho inevitable** (las cuatro formas del brief, sección 1): salto calculado con destinos conocidos en el
  lugar; `if` de truco de pila después de la llamada; entrada al medio de un bucle; tabla de entradas desde el
  emulador (`runTranslated`).

## 1. Decisiones

### Tomadas (Fernando, 2026-12-06)

1. Base: `sirfred-1118` en `2e7b9cb`, checkout principal.
2. La forma del experimento **reemplaza** a la de hoy: ciclos enteros en un método, tramos rectos de 3 bytes o más
   como partes de una salida, saltos derecho a la etiqueta (sin regiones ni copias) y entradas fuera de bucle como
   rutinas propias. Nada detrás de propiedades ni conviviendo: regla por regla, con TDD, y se borra lo que queda sin
   uso. El neto de líneas del plan es negativo. Se acepta bytecode irreducible donde se entra al medio de un bucle.
3. La fuente queda para el plan siguiente.

### Abiertas (se deciden al aprobar el plan o en la parada indicada)

| # | decisión | recomendación | cuándo |
|---|---|---|---|
| A | Regla de pila: P1b dentro de este plan o quedarse con la condición prudente (`keepLandingTasks`) | **Adentro**, con fase de investigación y diseño (7) y parada antes de implementar (8). Sin P1b no se llega al piso (sección 2) | al aprobar; el diseño, en la parada 3 |
| B | Orden: forma nueva → P1a → P1b, o P1b primero | **Forma nueva primero**, con la condición prudente de paso; la investigación de P1b corre en paralelo desde la fase 1 (sección 2) | al aprobar |
| C | Variante C | **Descartada**: con saltos directos es código muerto (sección 2) | al aprobar |
| D | Juegos por fase | Los tres (Sir Fred, Turbo Esprit, Emlyn) más JSW y Dynamite Dan en cada fase; los 32 de `games.txt` al cerrar cada etapa; la fase 0 puede sumar a los de cada fase un juego que resulte roto o pese mucho | parada 1 |
| E | Ruta de Dynamite Dan | Arreglarla en la fase 0: `nightly/games.txt` (fuera del repo) y **una línea** en `testTranslateDynamite` y en `translated-games.json`, commiteadas con `git add -p` sin tocar el resto de los cambios locales de esos archivos. Necesita su visto bueno porque son archivos con cambios suyos | al aprobar |
| F | Fase 5 vieja | La limpieza del runtime va acá (fase 13). La regeneración del catálogo depende de la fuente: va al plan siguiente. Acá el cierre es la noche entera por bytecode | al aprobar |
| G | Valores por defecto | `translation.methodBytes` pasa de 4000 a **1500** (lo medido; es el tamaño desde el que una rutina saca sus tramos). El mínimo de tramo (3) y su máximo (400) quedan como constantes, no como propiedades. Se borran `translation.copyBytes` y `translation.headBytes` | al aprobar; se revisa en la parada 2 con los 32 juegos |
| H | `$DIR_body` y su envoltorio | Borrarlos en la fase 6: existen para Fernflower (`landsBackInItself`) y, con el aterrizaje resuelto en el lugar, el envoltorio queda sin trabajo. Saca un marco de Java por rutina con aterrizajes (M6). El plan de la fuente decidirá sobre la forma que haya entonces | parada 2 |
| I | Partes de varias salidas (las que informan por dónde salieron) | Quedan vivas mientras exista la condición prudente (las tareas que quedan aparte son eso). Se borran en la fase 13 solo si ningún juego de los 32 las necesita por tamaño | parada 5 |

## 2. Lo que se verificó para ordenar el plan

**P1b tiene que estar en este plan (decisión A).**

- [V] `SpectrumApplication.ownAddress` (l.100) decide quién ataja un desenrollado solo por la dirección: el primer
  marco que la tiene en su lista. No mira la pila del Z80. `afterInvoke` / `stopUnwindingHere` / `emitUnwound` de
  `RoutineBytecodeGenerator` no le pasan otra cosa.
- [V] Con todo un ciclo en un método, el marco de adentro y el de afuera son dueños de las mismas direcciones:
  `renegade128At7C46PagesBankZeroAndDropsTheDataAndTheCallBelow` pierde tres marcos por vuelta. La condición prudente
  lo evita dejando aparte las tareas con aterrizaje: 21 de las 121 de 9F25. Cuesta 45 direcciones en Sir Fred (145
  contra 100, antes de separar entradas).
- [V] La misma regla de pila impide separar 8 regiones de Sir Fred y 6 de Emlyn, y es la que no ve el `LD SP,nn` de
  Emlyn (6 marcos muertos por partida: M6).
- [V] Es viable: el `CALL` traducido empuja la dirección de retorno real (`visitingCall`: `push(returnAddress)`) y el
  SP del programa es el del Z80; la batería ya compara marcos de Java con palabras en la pila.
- Conclusión: el piso (Sir Fred 20 a 30, JSW 0) supone P1b. Sin él el plan termina en unas 75 a 110 en Sir Fred [I].

**Orden: forma nueva, después P1a, después P1b (decisión B).**

- El problema que P1b arregla en la batería (Renegade) recién existe con los ciclos enteros; diseñarlo antes es
  diseñar contra una forma que se va a borrar.
- La condición prudente es una condición en el bucle de absorción (una línea) y deja vivo código que ya existe (las
  tareas como partes); no agrega mecanismo. Se borra en la fase 8.
- Lo que más baja (583 → unas 145 y 318 → unas 90, medido) no queda detrás de lo más incierto.
- La investigación de P1b (fase 7) no necesita la forma nueva para empezar y corre en paralelo.

**Dentro de la forma nueva: saltos directos → tramos → ciclos enteros → entradas.**

- [V] Cementerio: ciclos enteros sin tramos no entran en 64 KB. [V] El experimento necesitó los saltos directos
  porque los despachos de cabecera llenaban el método. Las dos primeras reglas achican los métodos; la tercera los
  agranda. En ese orden cada fase intermedia debería entrar en tamaño [I].
- [I] **Ninguna de las reglas se midió sola** (salvo `splitEntries`): solo el conjunto. Si una intermedia no pasa el
  lockstep de los tres juegos por una razón que la regla siguiente resuelve, las fases 1 a 3 se implementan en orden,
  cada una con sus tests, y se commitean juntas en el primer punto que pasa. Se avisa a Dodo; no se parcha la
  intermedia.

**Variante C (decisión C).** [V] La regla C toca `dispatchEntries` cuando `from != -1`, que solo llama
`dispatchRegion`, que solo corre si `ControlFlowStructuring.regions()` tiene algo; sin `structure()` está vacío. Con
saltos directos no hay nada que mejorar: su test (`aPartOfALoopNeverCallsItsSiblings…`) cambia igual en la fase 1.

**Tamaño (P7).** [V] `$BA29_body` de Emlyn ya mide 33.563 bytes con lo commiteado (por bytecode) y 33.085 con el
experimento: pasa porque ningún salto ancho hacia adelante cruza los 32 KB. [V] En la noche de referencia seis juegos
tuvieron `CODE LIMIT` (Emlyn, Lords of Midnight, Skool Daze, Target Renegade, Turbo Esprit, Zynaps). [I] Con la forma
nueva el reintento que corta la rutina que nombra el error ya no tiene de dónde cortar (una cabeza con todos sus
tramos afuera). Por eso el tamaño es una fase propia (4), pegada a los ciclos enteros, y su investigación empieza en
paralelo desde la fase 1.

## 3. Tabla de fases

| # | título | baja | cuánto (Sir Fred / Emlyn / JSW) | depende de | paralelo |
|---|---|---|---|---|---|
| 0 | Línea de base de los 32 juegos | — (medición) | — | — | — |
| | **Parada 1** | | | | |
| 1 | Saltos directos: fuera regiones y copias | M1, M2 | M1 583 → ≤ 218 [I] / baja [I] / = | 0 | con 7 y 4a |
| 2 | Tramos rectos como regla de corte | M1 | = / baja (cortes de BA29) [I] / = | 1 | con 7 y 4a |
| 3 | Ciclos enteros en la cabeza (condición prudente) | M1, M2 | 264 / 145 y 199 / 90 [V, medidos con las tres reglas] | 2 | con 7 |
| 4 | Tamaño: 4a investigar cojen; 4b lo que haga falta | — (prerrequisito) | método más grande < 32 KB o frames válidos | 3 (4a: 0) | 4a con 1 a 3 |
| 5 | Entradas fuera de bucle como rutinas propias | M1, M2 | hacia 132 / 67 y 169 / 74 (medido sin la condición prudente) | 3 | con 6 |
| | **Cierre de etapa B: los 32 juegos. Parada 2** | | | | |
| 6 | Aterrizajes: se resuelven después de la llamada (P1a) | M1 (pasan a M4), M6 | −37 [I] / −12 [I] / 6 → 0 [I] | 3 | con 5 |
| 7 | Regla de pila: investigación y diseño (P1b) | — (medición) | — | 0 | con 1 a 6 |
| | **Parada 3** | | | | |
| 8 | Regla de pila: implementación y fuera la condición prudente | M1, M6 | hacia unas 30 / unas 56 [I]; marcos muertos de Emlyn 6 → 0 | 6, 7 | — |
| 9 | `runTranslated`: un solo lugar por dirección | M2 | −49 / −81 [I] | 0 | con 1 a 8 |
| 10 | `runTranslated`: solo entradas del emulador | M3, M5 | 138 / 124 casos → se estima al medir | 6, 9 | con 11 |
| | **Cierre de etapa C y D: los 32 juegos** | | | | |
| 11 | Medir código reescrito (P5) y entradas a bucles (P6) | — (medición) | — | 8 | con 10 |
| | **Parada 4** | | | | |
| 12 | Lo que salga de la parada 4 | M1, M5 | Emlyn 46 → según P5 | 11 | — |
| 13 | Limpieza del runtime y cierre | líneas | — | todo | — |
| | **Parada 5** | | | | |

"Paralelo" es de implementación: la verificación siempre es en serie (una sola JVM pesada).

## 4. Reglas comunes a todas las fases

**Contadores** (del brief, sección 3; siempre sobre el bytecode, `javap -c -p`):
M1 direcciones despachadas al principio de un método · M2 sitios `setNextAddress` · M3 casos de `runTranslated` ·
M4 comparaciones de aterrizaje después de una llamada (se informa) · M5 `jump`, `codeHash`, `goOnFrom` (se informa) ·
M6 marcos de Java contra palabras en la pila del Z80 (`depth.sh`).

**Una fase se commitea cuando:**

1. Los tests nuevos estuvieron en rojo antes del cambio y quedan en verde.
2. Batería entera en verde (`dev.sh battery`; hoy 356/0). Los esperados que cambian son los que la fase lista; cada
   uno se reescribe mirándolo, nunca regenerando en bloque. Si cambia uno que la fase no lista, se para y se mira.
3. Lockstep entero por bytecode: Sir Fred 21576, Turbo Esprit 36888, Emlyn 71451. JSW y Dynamite Dan (52879) como
   control: no cambia nada más que lo que la fase saca.
4. Diff de los **datos** de M1 a M6 contra la corrida de la fase anterior (`blocks-report.sh`, `dispatch-breakdown.py`,
   `cause-loop.py`, líneas `ENTRY`/`RT`/`LOOP`/`CUT`): baja el contador que la fase anuncia y ninguno sube sin
   explicación. Una fase que no baja ninguno no se commitea, salvo las de medición (0, 7, 11) y el prerrequisito (4).
5. `depth.sh` en Sir Fred y Emlyn: los mínimos por tramo no suben.
6. `irr.sh` sobre las tres clases: se anota la cantidad de métodos con regiones irreducibles. No es condición.
7. Método más grande de cada clase y si hay `goto_w` (dato para la fase 4).
8. Neto de líneas y qué se reusó, en el reporte de la fase. `RoutineBytecodeGenerator` (1025, techo 956) y
   `RoutineManager` (876, techo 873) no crecen en ninguna fase: lo nuevo va en `ControlFlowStructuring` o
   `StateBytecodeGenerator` según el concepto. Si un arreglo solo puede ir en uno de los dos, se compensa en el mismo
   archivo en la misma fase; si no se puede, se para y se pregunta.
9. cerco: los hooks siguen apagados (no se toca `.claude/settings.json*`). Se corre a mano, un módulo por vez:
   `mvn -o com.github.fpetrola:cerco:0.34.1:check -pl bytecode` y lo mismo con `-pl routines`. Ya está en rojo desde
   antes (12 hallazgos en `routines`, 5 en `bytecode` el 2026-12-05): la fase 0 guarda la lista y cada fase compara
   contra la anterior. Ningún hallazgo nuevo. El chequeo reescribe archivos de `.cerco/`: no se commitean ni se
   revierten. `.cerco/sealed/**` no se edita a mano.

**Al cerrar cada etapa:** los 32 juegos de `nightly/games.txt` (`check-all.sh`), comparados con la tabla de la fase 0.

**Cómo se corre:** scripts de `~/detodo/spectrum/investigacion/tools/traduccion/nightly` (brief, sección 11). Todo lo
pesado con `flock /tmp/claude-1000/jvm-pesado.lock`. `prepare.sh` siempre sobre un directorio de corrida nuevo
(`runs/dm-f<N>-<nota>`). Una variante se mide como parche sobre una foto de clases, sin tocar el árbol.

**Commits:** en inglés, `fix/feature/chore: …` con viñetas, sin nombrar plan ni fase. No se commitean los cambios
locales de `GameBytecodeCreationTests.java`, `translated-games.json` ni `.claude/` (salvo la línea de la decisión E).
`AGENTS.md` va con el commit del plan.

**No se toca** el worktree `.claude/worktrees/fase3-fable`. `variant-blocks.patch` es referencia de qué hizo falta,
no código para copiar: no tiene tests, y trae propiedades y reportes que acá no entran.

**Huecos del código commiteado** (brief, sección 10): cada uno entra con su test en la fase que lo vuelve alcanzable
(2 y 3). Si el test se puede poner en rojo sobre el código de hoy, sin la regla nueva, el arreglo se commitea aparte
y antes, como `fix`.

## 5. Fases

### Fase 0: línea de base de los 32 juegos (P0)

- **Objetivo:** saber qué anda hoy y qué clase de entrada pesa más, antes de tocar el generador.
- **Qué se hace:**
  - Ruta de Dynamite Dan según la decisión E.
  - `check-all.sh` por bytecode sobre `2e7b9cb` con `-Dtranslation.reportRoutines=true`. Por juego: lockstep
    (cuadros), M1 a M5, entradas por causa y dentro o fuera de bucle (`cause-loop.py`), método más grande, `goto_w`,
    intentos de generación, tiempo de traducción.
  - `depth.sh` (M6) en los 32: es el barrido que quedó propuesto y sin correr.
  - `irr.sh` por juego, como dato.
  - Lista de hallazgos de cerco de `routines` y `bytecode`.
- **Salida:** `wiki/plans/despacho-minimo/base.md` (tabla) y los datos en `runs/dm-f0-base`.
- **Sin cambios de código** fuera de la ruta. Neto: 0.
- **Parada 1 (Fernando):** juegos rotos de antes (se anotan y no frenan las fases, salvo que él diga); juegos que se
  suman a la verificación de cada fase (D); confirmar el orden si otra clase de entrada pesa más que en los tres.

### Fase 1: saltos directos (fuera regiones y copias)

- **Objetivo:** un salto dentro de un método va a la etiqueta de su destino. Cada dirección a la que se entra desde
  afuera se despacha una sola vez, al principio.
- **Regla y dueño:**
  - `ControlFlowStructuring`: se borran las regiones y las copias: `structure`, `preorder`, `components`,
    `chooseCopies`, `stretch`, `tail`, `copy`, `bytesToCopy`, `regions`, `headerFor`, `Region`, `regionsOfEntry`,
    `copies` y las constantes de copia. Quedan el grafo, los dominadores, `outlines`, `whole`, `reachable`.
  - `RoutineBytecodeGenerator`: `goTo` queda en "parte → `callPart`; si no, etiqueta". Se borran `emitCopy`,
    `dispatchRegion`, `copyStarts`, `copyLabels` y el mapa de cabeceras de `dispatchEntries`. `entriesOf(part)`: la
    entrada de una parte se despacha solo si se entra ahí desde afuera de su familia o por un `CALL` (también uno de
    adentro: es el segundo hueco; la condición es de `RoutineManager.isEnteredAt`, sin crecer el archivo).
  - `reportEntries` pierde la causa 3 y `tail=`.
  - Se borra `translation.copyBytes`.
- **Tests en rojo primero** (`RecordedProgramTests`):
  - Un bucle con un `JP` desde antes del bucle a su medio: el método no tiene `isNextPC` ni `switch (nextAddress)`,
    el salto es un `goto` a la etiqueta, y da el mismo resultado. Reemplaza a
    `aLoopEnteredInTheMiddleGetsACopyOfTheStretchInsteadOfADispatchByAddress` y a
    `aLoopEnteredInTheMiddleBeyondTheCopyBudgetIsStructuredThroughItsHeader`: quedan en uno.
  - Lo mismo con dos bucles anidados: reemplaza a los dos `nestedLoopsEachEnteredInTheMiddle…`.
  - Un bucle al que se entra por el medio desde otra rutina: un solo caso al principio, ninguno en la cabecera.
- **Esperados que cambian** [I, atribuidos por nombre y por los logs del experimento; el que implementa lo confirma]:
  `anEntryTheHeaderOfItsLoopDispatchesIsNotConsumedAndSetAgainAtTheStart`,
  `aCycleTheHeadOfItsLoopGoesIntoInTwoPlacesIsEnteredThroughOneHeader`,
  `theReturnOfACallAPartWentOutThroughIsEnteredThroughTheHeaderOfItsLoop`,
  `aPartOfALoopNeverCallsItsSiblingsEvenWhenTheyLoopAmongThemselves`. Pierden el despacho de cabecera. Los que afirman
  una regla que ya no existe se renombran por lo que ahora afirman o se funden con el que afirma lo mismo.
- **Contador:** M1 y M2. Sir Fred M1 583 → 218 o menos [I: es el nivel de la variante C, que sacaba solo el par entre
  cabeceras]; Turbo Esprit 206 → 112 o menos [I]; `switch` de Sir Fred 87 → unos 10 [I].
- **Neto:** unas −150 líneas de código [I] (`ControlFlowStructuring` −130, `RoutineBytecodeGenerator` −40) y dos tests
  menos.
- **Riesgo:** no se midió sola (sección 2).

### Fase 2: tramos rectos como regla de corte

- **Objetivo:** una rutina que pasa `translation.methodBytes` saca cada tramo recto de 3 bytes o más a un método de
  una sola salida. La madre llama y sigue: no hay despacho.
- **Regla y dueño:**
  - `ControlFlowStructuring.outlines`: primero los tramos (instrucciones que solo siguen en la siguiente y a las que
    nada más entra). No entra en un tramo: una raíz, un `RET`, una instrucción que sale de la rutina, una pisada por
    otra (salto al medio de un operando). Un tramo de más de 400 bytes se parte. La elección por dominadores que hay
    hoy (una salida antes que varias) queda **solo** como segundo paso para el reintento por tamaño (fase 4).
  - `StateBytecodeGenerator.cut` / `splitIfTooLargeForOneMethod`: un tramo no se vuelve a cortar; la rutina no cae a
    "por bloques" porque le queden más de `keep` bytes después de sacar tramos.
  - Primer hueco: una parte de una salida que llama a algo que desenrolla. La arista tiene que contarle a la parte y
    no solo a la madre. Se arregla donde nace (`RoutineManager`, lo que arma `routinesThatMayUnwind`), no con un
    segundo recorrido; el archivo no crece.
  - `translation.methodBytes` por defecto 1500 (decisión G).
- **Tests en rojo primero:**
  - Una rutina larga con dos saltos condicionales y tramos entre ellos: los tramos son `$DIR()` sin valor de retorno,
    llamados en su lugar; la rutina no tiene `switch` sobre lo que devuelve una parte.
  - Un tramo de 2 bytes se queda adentro; uno de más de 400 sale en pedazos.
  - Un salto al medio del operando de una instrucción: ni esa instrucción ni la pisada salen, y ninguna parte queda
    sin direcciones.
  - Un tramo que llama a una rutina que descarta su retorno y aterriza en otro lado: después de la llamada a la parte
    la madre **no** sigue en la salida con el desenrollado pendiente (es el primer hueco).
- **Esperados que cambian** [I]: `aRoutineTooLargeForOneJavaMethodIsCutIntoPartsOfAtMostThatSizeCalledOneAfterTheOther`,
  `aPartWithOneExitIsTakenOutBeforeABiggerOneWithTwo`, `aPartOfALoopBodyThatBreaksOrContinuesReportsWhichToTheLoop`,
  `aPartOfAPartThatGoesOnAtASiblingOfItsParentReturnsThere` (falla en su propia afirmación: pregunta por una parte que
  ya no existe), `aTaskOfALoopCutIntoPartsStaysAPart`. Con `methodBytes=24` también
  `exchangesBlockInstructionsPortReadsAndSixteenBitDecrementsRunLikeTheEmulator` y
  `targetRenegadeDA70DrawsWithTheStackAndIX`. Los que afirman la elección por dominadores pasan a forzarla por el
  camino del reintento, o se borran si ese camino se borra en la fase 13.
- **Contador:** M1 en los juegos que hoy cortan por tamaño: Emlyn (BA29, 963E) y Turbo Esprit (AB52) [I, sin número:
  se mide]. Sir Fred no corta ninguna rutina: no cambia.
- **Neto:** unas +25 [I] (el tramo son unas 30 líneas en `ControlFlowStructuring`; salen el tope de "por bloques" y
  parte de la elección). Es la única fase de la etapa con neto positivo; la etapa entera da negativo.

### Fase 3: ciclos enteros en la cabeza (con la condición prudente)

- **Objetivo:** las rutinas que se saltan entre sí en ciclo son código de un solo método, con saltos a etiquetas. No
  hay tareas como partes, salvo las que contienen un aterrizaje o descartan un retorno (hasta la fase 8).
- **Regla y dueño:**
  - `StateBytecodeGenerator.foldJumpCyclesIntoTheirHeads`: va **antes** del corte por tamaño; absorbe toda tarea sin
    partes y sin aterrizajes propios (`routineManager.merge`). Se borran `maxHeadBytes`, `isStretchOf`, el corte
    "too big for one method" y `translation.headBytes`. `foldedBytes` y sus constantes se borran si nadie más las usa.
  - `merge` se lleva también los `virtualPop` y los `returnPointsDropped` de la tarea: es parte de fusionar, va en
    `merge` (o en `Routine`), no en quien llama.
  - `RoutineBytecodeGenerator.tailJump`: un destino con etiqueta en la rutina es un `goTo` (hoy el despacho de
    variantes de código llamaría a la propia rutina).
  - Tercer hueco: `exitOf` / `pushedForReal` con el `PUSH` y el `RET` en la misma rutina: el `RET` que también vuelve a
    quien llamó no es solo una continuación plantada.
  - Segundo hueco, si no entró en la fase 1: el `CALL` de una rutina a su propio interior es una entrada.
- **Tests en rojo primero:**
  - Tres rutinas que se saltan en ciclo, más grandes que el tope viejo de la cabeza: un método, etiquetas, ninguna
    parte que informe salida, ningún `runJumps`.
  - Un ciclo que pasa `methodBytes`: un método con sus tramos afuera.
  - Una rutina que hace `CALL` a su propio interior después de fusionar (el caso E81E en 5D01 de Sir Fred, reducido).
  - `PUSH` de una continuación en una tarea y `RET` en otra del mismo ciclo, que además vuelve a quien llamó.
  - Una región que el juego reescribe con su copia en la misma rutina: salto, no llamada recursiva.
  - Una tarea con un aterrizaje queda aparte: el test de Renegade sigue pasando al ejecutar.
- **Esperados que cambian** [I]: los `aTaskOfALoop…` (`…StaysAPartWhenItsHeadWouldGrowOverItsBytes`,
  `…ThatAnotherTaskGoesToStaysAPart`, `…ThatOnlyItsHeadGoesToAndGoesOnAtOnePlaceIsCodeOfTheHead`: afirman el tope y la
  condición de 3b-2, se funden en uno que afirma la regla nueva), `aLoopTooBigForOneJavaMethodStaysAStateMachine`
  (afirma el corte que se borra: pasa a afirmar lo contrario), `routinesJumpingToEachOtherAroundAHeadAreALoop…`,
  `twoCalledRoutinesThatJumpToEachOther…`, `aLoopWhoseMembersEachLeaveDataForTheNextOnesRet…`,
  `aMemberThatLeavesAContinuationForAnotherMembersRet…`, `aDispatchingRetOfALoop…`,
  `aRetOfTheLoopThatAlsoReturnsToCallers…`, `aRetRightAfterThePopOfItsReturn…`,
  `aCalleeThatPopsItsReturnAndJumpsBackToTheLoop…`, `aLoopComesBackAtTheReturnOfACallInOneOfItsTasks…`,
  `aCallIntoTheMiddleOfALoopRoutineEntersItThere`, `aRoutineEnteredInItsMiddleWhoseTailLoopsBackToItsHead…`,
  `droppingReturnAddresses`, `greatEscape691A…`, `renegadeF28C…` y `renegade128At7C46…` (este último cambia de texto
  pero tiene que seguir pasando al ejecutar). En cada uno se mira que el esperado nuevo sea el mismo programa con las
  tareas adentro, y que la afirmación de marcos de Java no se relaje.
- **Contador:** M1 y M2. Con las tres reglas, medido: Sir Fred 264 / 145 (21 tareas de 9F25 y una de 5D01 aparte) y
  Emlyn 199 / 90. JSW 12 / 6. Turbo Esprit no se midió.
- **Neto:** unas −15 [I].
- **Se mira además:** método más grande de cada juego. Emlyn va a estar en 33 KB: si aparece `Inconsistent stackmap
  frames` en cualquiera de los cinco juegos, la fase 4b entra **antes** de commitear esta.

### Fase 4: tamaño (P7)

- **Objetivo:** que ningún juego dependa de que un salto ancho no cruce los 32 KB.
- **4a, investigación (liviana, en paralelo desde la fase 1):** correr la reproducción de
  `nightly/patches/cojen-wide-branch` contra la última versión de cojen-maker (hoy 2.5.4); leer
  `TheMethodMaker.doFinish` / `Flow.run`. Bajar un jar nuevo necesita el visto bueno de Fernando. Resultado: se
  arregla subiendo la versión, hay un rodeo del lado nuestro, o no.
- **4b, lo que haga falta**, en este orden y solo hasta que alcance:
  1. Versión de cojen (0 líneas). El límite pasa a 64 KB.
  2. Además de los tramos, sacar las regiones de una entrada y una salida: es la elección de una salida que ya existe
     en `outlines` (fase 2 del plan anterior). No agrega despacho.
  3. Último recurso: partes de varias salidas en el reintento (lo que hay hoy). Agrega despacho de causa 4; se informa
     por juego.
- **Cuándo:** 4b es obligatoria antes del cierre de la etapa B si algún juego de los 32 falla por tamaño o frames. Si
  ninguno falla y 4a no da arreglo, queda anotado como riesgo y la fase se cierra sin código.
- **Test:** una rutina sintética cuyo método pasa los 32 KB con un salto hacia adelante que los cruza: la clase carga
  y corre.
- **Contador:** ninguno (prerrequisito). **Neto:** 0 a +10 [I].

### Fase 5: entradas fuera de un bucle como rutinas propias (P3)

- **Objetivo:** una entrada que no está en un bucle deja de ser una dirección despachada: su código pasa a ser una
  rutina y quien entraba por despacho la llama (llamada de cola).
- **Regla y dueño:**
  - `ControlFlowStructuring`: las regiones que domina cada entrada cuando todas cuelgan de una raíz (reusa
    `immediateDominators`, `dominated`, `reachable`). Sale la que solo sigue en regiones que también salen; no sale la
    encabezada por un aterrizaje, por la vuelta de una llamada o por un retorno descartado (regla de pila de hoy,
    hasta la fase 8), ni la que comparte bytes con instrucciones de afuera.
  - `StateBytecodeGenerator`: después de plegar los ciclos y antes de cortar por tamaño; reusa
    `RoutineManager.outline`. `ancestorJumps` y `routinesThatMayUnwind` se calculan una vez por pasada.
  - **Una sola regla:** `RoutineManager.splitAtEntriesFromOutside` (eb9d5c1) y `RoutineFinder` ya parten rutinas en
    entradas desde afuera, con otra condición. Antes de escribir, decir si la regla nueva las cubre. Si las cubre, se
    borran (y `RoutineManager` baja de su techo). Si no, se anota por qué y se le pregunta a Fernando: no quedan dos
    reglas para lo mismo sin que él lo sepa.
- **Tests en rojo primero:**
  - Una rutina a la que el emulador entra por el medio, fuera de bucle: dos métodos, ningún `setNextAddress`.
  - Dos entradas cuyos caminos se juntan: la región compartida es una tercera rutina.
  - No sale: una región que vuelve a la rutina; una encabezada por un aterrizaje; una con bytes compartidos.
  - Una rutina cuya entrada no tiene instrucción grabada no rompe el grafo.
- **Esperados que cambian** [V, son los 6 de la batería solo con `splitEntries`]:
  `aCallToAJumpThroughHlInTheGameCallsTheTarget`, `aConditionalJumpWhoseTargetIsRewrittenSwitchesOverTheTargets`,
  `aJumpThroughARegisterIntoTheMiddleOfItsOwnRoutineGoesToThatLabel`,
  `aRomRoutineReachedThroughARegisterJumpIsTranslated`,
  `aRoutineEnteredInItsMiddleWhoseHeadJumpsPastTheEntryRunsFromBothEntries`,
  `skoolDaze6921GoesBackToTheMainLoopOnlyWhereTheExplorationGoes`. Cambia la lista de rutinas o el texto: una entrada
  pasa a ser rutina.
- **Contador:** M1 y M2. Medido sin la condición prudente: 215 / 100 → 132 / 67 y 197 / 88 → 169 / 74 (35 y 16
  regiones). Con la condición prudente no se midió: se espera la misma baja absoluta [I].
- **Neto:** +40 a −10 [I], según lo que se pueda borrar de `splitAtEntriesFromOutside`.

### Cierre de la etapa B y parada 2

- Los 32 juegos; tabla contra la fase 0; lista de juegos que cambiaron de estado.
- **Parada 2 (Fernando):** valores por defecto (G) con los 32; `_body` (H); si algún juego necesitó el último recurso
  de la fase 4; visto bueno para seguir con los aterrizajes.

### Fase 6: los aterrizajes se resuelven después de la llamada (P1a)

- **Objetivo:** un desenrollado que llega al marco que lo ataja salta a la etiqueta del aterrizaje ahí mismo. El
  principio del método queda solo con entradas reales.
- **Cómo es hoy** [V]: `stopUnwindingHere` ya resuelve en el lugar los `catchPoints` de la llamada. Los demás van al
  bloque `unwound`, que hace `isOwnAddress(...)` y vuelve al principio (`comeBackAt`), o, si la rutina aterriza en sí
  misma, vuelven al envoltorio, que llama otra vez a `$DIR_body` (`callBodyAgainWhileItLandsBack`).
- **Regla y dueño** (`RoutineBytecodeGenerator`, que tiene que **achicarse**):
  - `emitUnwound` hace con los aterrizajes propios lo que ya hace con los de afuera (`leaving`): un `ownAddress` sobre
    todos, y por cada uno `goTo` si tiene etiqueta o `tailJump` si no. Es un solo bucle para los dos casos.
  - Con la decisión H: se borran `landsBackInItself`, `callBodyAgainWhileItLandsBack`, `reentries`,
    `reentriesFromUnwinding` y el uso de `comeBackAt` que queda sin llamadores; `generate()` vuelve a un método por
    rutina. En el runtime, `isOwnAddress(int...)` queda sin uso si nadie más lo llama.
  - Un aterrizaje que además es entrada desde afuera sigue despachado al principio, por esa causa.
  - Un aterrizaje dentro de una tarea que quedó aparte sigue entrando por el principio de la tarea hasta la fase 8.
- **Tests en rojo primero:**
  - Una rutina que llama a otra que descarta su retorno y salta a una etiqueta de la primera que no es la vuelta de
    esa llamada: después de la llamada hay `if (unwinding())` con la comparación y el salto; el método no tiene
    `isNextPC` de esa dirección ni `_body`.
  - El mismo aterrizaje alcanzado desde dos llamadas: un solo bloque, dos saltos a él.
  - Un aterrizaje que también es entrada del emulador: queda un caso al principio y es el único.
  - Los tests de JSW de la batería con truco de pila (rutina 34463): sin despacho al principio.
- **Esperados que cambian:** todo test cuyo texto tenga `_body` o un `isNextPC` de un aterrizaje. Son muchos y el
  cambio es mecánico solo en apariencia: en cada uno se verifica que el salto nuevo va a la misma dirección que el caso
  que desaparece. La lista se saca antes de tocar código (`grep` de `_body` en los esperados) y va en el reporte.
- **Contador:** M1 baja y M4 sube lo mismo: Sir Fred −37 [I] (menos los de tareas aparte), Emlyn −12 [I], JSW 6 → 0
  [I]. M2 baja por los métodos de entrada que ya no hacen falta. M6: un marco menos por rutina con aterrizajes.
- **Neto:** −30 [I] con H; 0 sin H.

### Fase 7: regla de pila, investigación y diseño (P1b)

- **Objetivo:** decidir, con datos, la regla que dice qué marco de Java ataja un desenrollado mirando la pila del
  Z80, y qué reemplaza.
- **No cambia la traducción commiteada.** Lo que se mida con código va como parche sobre una foto de clases.
- **Qué se hace:**
  1. Leer cómo nace y cómo se ataja cada desenrollado: `planPoppedReturns`, `planNonLocalReturns`, `landingsOf`,
     `AncestorJumps`, `catchPointsOfCallsIn`, `returnPointsDropped`, `virtualPop`, `unwind`/`ownAddress`/`unwound`.
  2. **Sonda:** cada método traducido guarda el SP con el que entró; cada vez que un marco ataja por dirección, se
     anota si la regla "ataja el primer marco cuyo retorno sigue en la pila" habría elegido ese mismo marco. Se corre
     en la batería y en los cinco juegos. Las diferencias son la lista exacta de casos donde la regla cambia algo;
     tiene que incluir a Renegade con ciclos enteros y a Emlyn en 6E0E/6E59.
  3. Matriz de casos, cada uno con su test de la batería y qué da la sonda: datos después de un `CALL`; `PUSH` + `RET`;
     `EX (SP),HL`; interrupciones; `LD SP,nn`; SP como puntero de datos; truco de pila que pasa por código mutante;
     bancos paginados.
  4. Costo: bytes de bytecode por método y por llamada (la fase 4 manda), y qué se borra a cambio: la condición
     prudente, la regla de pila de la fase 5, lo que quede de `ownAddress` por dirección y las tareas como partes.
- **Salida:** `wiki/plans/despacho-minimo/regla-de-pila.md`: la regla propuesta, la matriz, las diferencias de la
  sonda, las subfases de la fase 8 con sus tests, y la alternativa (quedarse con la condición prudente) con lo que
  cuesta en contadores.
- **Parada 3 (Fernando):** aprueba la regla, la cambia, o deja la condición prudente (en ese caso la fase 8 no se
  hace y el piso queda donde lo deje la fase 6).

### Fase 8: regla de pila, implementación

Las subfases las fija la parada 3. Forma esperada [I], cada una commiteable sola:

- **8a.** El marco que ataja se identifica por la pila. Runtime (`SpectrumApplication`): el desenrollado compara
  contra el SP de entrada del marco. Generador: `afterInvoke` pasa ese SP. Los tests de la matriz en rojo primero. Sin
  cambio de contadores salvo M6 (prerrequisito de 8b y 8c).
- **8b.** Fuera la condición prudente: toda tarea se absorbe; la fase 5 separa también las regiones encabezadas por un
  aterrizaje. Se borra lo que quede de tareas como partes si ya nada lo usa (decisión I). M1: Sir Fred hacia unas 30,
  Emlyn 6 regiones menos [I]. El test de Renegade pasa al ejecutar sin la condición.
- **8c.** `LD SP,nn` seguido de un salto: los marcos muertos se van. Emlyn: 2, 8, 14, 20 marcos al llegar a 5F84 pasan
  a ser constantes. Test chico con la misma forma. M6.
- **Plazo de `before` (decidido en la revisión de 8a):** 8b u 8c traen un test que falla con `before` forzado al SP de
  entrada (candidato: `renegade128At7C46` sin la condición prudente). Si 8c cierra sin ese test, `before` se borra.
- **Neto:** negativo [I]; si 8a suma más de lo que 8b borra, se informa en la parada.

### Fase 9: `runTranslated` con un solo lugar por dirección

- **Objetivo:** una dirección del medio tiene un único sitio que hace `setNextAddress(X); $R()`: su método de entrada.
- **Regla y dueño** (`StateBytecodeGenerator.translate`): [V] todo caso de `runTranslated` es una dirección que ya
  tiene método (`translated` sale de `context.methods`). El caso llama a ese método en vez de repetir `enterThrough`.
- **Test en rojo primero:** una clase con una entrada del emulador en el medio de una rutina: `setNextAddress` de esa
  dirección aparece una vez en toda la clase.
- **Esperados que cambian:** los que muestran `runTranslated` con `setNextAddress`.
- **Contador:** M2: Sir Fred −49, Emlyn −81 [I, los sitios que hoy están en `runTranslated`]. M1 no cambia.
- **Neto:** 0 a −2. Independiente de todo lo demás: puede ir en cualquier momento después de la fase 0.

### Fase 10: `runTranslated` solo con entradas del emulador (fase 4 del plan anterior)

- **Objetivo:** que en la tabla queden las direcciones a las que de verdad se llega desde el emulador.
- **Primero se mide:** de las líneas `RT … from=` de la base, cuántos casos vienen de cada conjunto
  (`externalEntries`, `emulatedTargets`, `dynamicInvocation`, `landingsOf`, `returnPointsDropped`, `virtualPop`); y,
  con una sonda en el lockstep, qué casos se usan en las grabaciones y por qué camino llegan (`jump`, `goOnFrom`,
  `unwound`, el bucle del emulador).
- **Regla y dueño:**
  - `StateBytecodeGenerator`: salen de `enteredFromOutside` las direcciones que ya resuelve el despacho en el sitio
    (`dispatch`, `invokeDynamicCall`) y, después de las fases 6 y 8, los aterrizajes que siempre ataja un marco.
  - `RoutineBytecodeGenerator.dispatch`: cada `jump(var)` recibe todos los destinos que la grabación conoce (el
    mecanismo de Wally); `jump` queda de respaldo.
  - Código mutante (`goOnFrom`): cada sitio recibe las continuaciones conocidas de su variante. Se hace acá si la
    medición muestra que es independiente de la fase 12; si no, pasa a la 12.
- **Tests en rojo primero:** un `JP (HL)` con dos destinos grabados: dos llamadas detrás de `if`, y ninguno de los dos
  es caso de `runTranslated`; un aterrizaje que ataja un marco no es caso.
- **Contador:** M3 (hoy 138 / 128 / 124) y M5. La meta se pone con la medición.
- **Neto:** ≤ 0.

### Fase 11: medir el código reescrito (P5) y las entradas a bucles desde otra rutina (P6)

- **No se diseña antes de tener los números.** Se corre sobre las clases que deja la fase 8.
- **Para el plan de la fuente:** por región irreducible y por juego, tamaño en bytes y porcentaje de su método, cantidad
  de entradas (y cuáles usa la grabación), cuánto habría que copiar para sacarla y si es el bucle principal. Ver
  `wiki/workshop/fuente-regiones-irreducibles.idea.md` (sección 6).
- **P5:** por región reescrita y por juego: cuántas variantes, por cuántas direcciones se entra, qué cambia entre
  variantes (operando, destino de salto, opcode, largo). Casos a mirar: `$c0_9BBF` de Emlyn (30 de sus 74 casos),
  9AFC a 9B0C de Emlyn, los 45 sitios mutantes de Sir Fred, `$D9B5` de Bomb Jack (falta diagnosticarlo). Sale de los
  reportes que hay y de `tool.sh Listing`; si hace falta una línea de reporte nueva, va en el dueño de las variantes
  y no en un archivo con techo.
- **P6:** `cause-loop.py` y `entry-loops.py`: cuántas entradas desde otra rutina quedan en bucle (17 y 13 antes de
  P1), en cuántos bucles anidados, y cuántas tienen un resto de vuelta de una sola salida.
- **Salida:** `wiki/plans/despacho-minimo/reescrito-y-bucles.md` con las opciones del brief (P5, P6) puestas contra
  los números.
- **Parada 4 (Fernando):** qué se implementa y qué queda como despacho aceptado.

### Fase 12: lo que salga de la parada 4

- Se escribe como fases chicas (una regla, sus tests, su contador) en este mismo plan después de la parada.
- Candidatas [I]: operando que varía leído de memoria (ya existe `varying`); destino de `JP`/`CALL` reescrito como
  salto calculado (fase 10); un `if` sobre el byte cuando cambia un opcode entre pocos valores; achicar la región a lo
  que cambia; copia del esqueleto de un bucle chico para su entrada.
- Lo que no baje ningún contador no se commitea.

### Fase 13: limpieza del runtime y cierre (fase 5 del plan anterior, sin el catálogo)

- **Objetivo:** borrar lo que quedó sin uso y dejar la tabla final.
- **Qué:**
  - `SpectrumApplication` / `MiniZX`: lo que ya no llama el código generado (`isOwnAddress`, las variantes con
    `StackException`, lo que quede de `runJumps` si ningún ciclo queda sin plegar en los 32 juegos).
  - Partes de varias salidas (`Outlined.reports`, el `switch` sobre lo que devuelve la parte, el retorno `int` de las
    partes) según la decisión I.
  - Propiedades de traducción que ya no lee nadie; `reportEntries` con las causas que quedan.
  - Tests que afirman solo cosas borradas.
- **Verificación:** la de siempre, más los 32 juegos y la tabla final M1 a M6 contra la fase 0, con `irr.sh` por juego
  como dato para el plan de la fuente.
- **Neto:** negativo. Se informa el neto de todo el plan.
- **Parada 5 (Fernando):** cierre; lo que queda despachado, por juego y por forma; entrada para el plan de la fuente.

## 6. Qué se puede hacer en paralelo

- Una sola JVM pesada a la vez: las verificaciones van en fila. Lo que se paraleliza es leer, diseñar y escribir.
- **Desde la fase 1:** la fase 7 (investigación de la regla de pila) y la 4a (cojen). Las dos son de lectura y de
  tests chicos (`-Xmx1200m`, fuera del candado); la sonda de la fase 7 en los juegos espera su turno.
- **Fase 9:** en cualquier momento después de la 0; toca solo `translate()`.
- **Fases 5 y 6:** tocan conceptos distintos (`ControlFlowStructuring` + `StateBytecodeGenerator` contra
  `RoutineBytecodeGenerator`); se pueden escribir a la vez en dos worktrees y commitear en orden, cada una con su diff
  de datos contra la anterior.
- **Fases 10 y 11:** la 11 solo mide.
- **En serie, sin excepción:** 1 → 2 → 3 (cada una se apoya en el tamaño que deja la anterior) y 7 → parada 3 → 8.

## 7. Riesgos

1. **Las reglas de la etapa B se midieron juntas, no de a una.** Una fase intermedia puede no pasar el lockstep.
   Salida prevista: commit conjunto de 1 a 3 (sección 2). Lo que no se negocia es que cada regla entre con sus tests.
2. **Tamaño.** Emlyn ya está en 33 KB y seis juegos de la noche de referencia necesitaron el reintento. Con cabezas
   que no se pueden cortar, un juego puede quedar sin traducir hasta que entre la fase 4b. Por eso 4a empieza temprano
   y el cierre de la etapa B corre los 32.
3. **La regla de pila es el cambio más profundo y el piso depende de ella.** Tiene siete clases de casos y toca el
   runtime. Por eso lleva sonda, matriz y parada antes de escribir. Si no sale, el plan igual cierra con la condición
   prudente y un piso más alto (Sir Fred 75 a 110 [I]).
4. **Los techos de cerco.** Tres arreglos del experimento caen en `RoutineManager` (+6 líneas en el parche) y dos en
   `RoutineBytecodeGenerator`. Cada fase que los toca tiene que borrar ahí mismo; las fases 1 y 6 dan el margen en
   `RoutineBytecodeGenerator`, la 5 puede darlo en `RoutineManager`.
5. **Reescribir unos 36 esperados.** El riesgo es aceptar un esperado nuevo que esconde una regresión. Cada fase
   lista los suyos; el que revisa mira cada diff de esperado y que ninguna afirmación de marcos, cuadros o resultado
   se haya aflojado.
6. **Solo 6 juegos corridos con el generador de hoy.** La fase 0 puede mostrar juegos rotos de antes. No se arreglan
   dentro de este plan salvo que Fernando lo pida en la parada 1; se anotan para que no se le atribuyan a una fase.
7. **Más métodos por clase** (Emlyn 472 → 1543): las constantes de la clase van por 13.189 de 65.535. Se mira en el
   cierre de la etapa B para los 32.
8. **El lockstep no mira el anidamiento.** Por eso `depth.sh` es condición de cada fase y no solo del cierre.

## 8. Referencias

- Brief: `wiki/workshop/despacho-minimo.idea.md` (propuestas P0 a P8, huecos, cementerio, scripts).
- Mediciones: `wiki/plans/fase3/resumen-3b.md` (punto 9: el experimento y lo que hubo que arreglar).
- Plan anterior: `wiki/plans/entradas-sin-despacho-plan.md` y sus notas de fase.
- Experimento (solo referencia): `nightly/patches/fase3/variant-blocks.patch`, sobre `85d687d`.
- Logs de batería del experimento, de donde sale qué test cambia con qué regla: `nightly/runs/fase3-exp-regions3/`
  (`battery-exp-split.log`, 36; `battery-split-only.log`, 6) y `nightly/runs/fase3-exp-blocks-keep2/`
  (`battery-full-a.log` y `battery-keep-a.log`, 30 cada uno, los mismos).
- cojen: `nightly/patches/cojen-wide-branch/` (reproducción y nota).
- Código: `bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/` (`RoutineBytecodeGenerator`,
  `StateBytecodeGenerator`, `ControlFlowStructuring`), `routines/src/main/java/com/fpetrola/z80/routines/RoutineManager.java`,
  `translator/src/main/java/com/fpetrola/z80/minizx/SpectrumApplication.java`; tests en
  `translator/src/test/java/com/fpetrola/z80/instructions/tests/RecordedProgramTests.java`.
