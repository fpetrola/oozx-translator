# Fase 10: de dónde sale cada caso de `runTranslated` y cuáles se usan

Medición, 2026-12-10, rama `sirfred-1118` en `a2be3fb`. Sin código commiteado: la sonda vive fuera del repo
(`nightly/patches/dm-f10-measure/src`, copias de `SpectrumApplication`, `MiniZX`, `RealCodeBytecodeCreationBase`,
`RoutineManager` y `StateBytecodeGenerator` compiladas delante del classpath). Corrida `nightly/runs/dm-f10-measure`:
los 5 juegos pasan el lockstep entero con la sonda, y la batería da 390/0 con la sonda.
Scripts: `analyze2.py` (origen y uso por caso), `rules3.py` (qué saca cada regla, juegos y batería).
[V] = medido; [I] = inferido.

M3 hoy (no 138/128/124): **Sir Fred 132, Turbo Esprit 127, Emlyn 111, Renegade 77, Manic Miner 33** [V].

## 1. Estática: de qué conjunto sale cada caso

Cada caso se cuenta una sola vez, por el primer origen que tiene (primero el tipo de entrada externa, `EE:`, después
los conjuntos de `RT … from=`). `externalEntries` se abrió por dónde se agrega
(`RealCodeBytecodeCreationBase` y `RoutineManager.planEntries`); `landingsOf` por sus tres partes.

| origen | Sir Fred | Turbo Esprit | Emlyn | Renegade | Manic Miner |
|---|---|---|---|---|---|
| `EE:start` | 1 | 1 | 1 | 1 | 1 |
| `EE:footprint` (pila al empezar, vector de interrupción) | 2 | 6 | 3 | 2 | 1 |
| `EE:rom` (entradas a la ROM, `0038` incluido) | 12 | 1 | 4 | — | — |
| `EE:ldSpReset` (después de un `LD SP` que tira marcos) | — | — | 1 | 2 | — |
| `EE:codeSuccessor` (destinos fijos de las versiones de código reescrito) | 41 | 48 | — | 37 | — |
| `EE:rewrittenCopy` (entradas a las copias de regiones reescritas) | 6 | — | 48 | — | — |
| `EE:unexplored` (corrió en la grabación, la exploración no llegó) | 2 | 5 | 16 | — | — |
| `EE:calledThrough` | — | — | 19 | — | — |
| `EE:shiftedReturn` | 2 | 9 | — | — | — |
| `EE:dataConsumedBy` / `EE:callContinuation` | 4 / 1 | — / 1 | 1 / 1 | — | — |
| `emulatedTargets` (destinos de código que corre en el emulador) | 5 | 2 | — | 3 | — |
| `virtualPop` | 11 | 7 | 1 | 2 | — |
| `landingsOf`: vuelta de llamada tomada por un `RET` no local | 31 | 32 | 12 | 10 | 30 |
| `landingsOf`: salto a un ancestro | 14 | 6 | — | 6 | 1 |
| `landingsOf`: llamada que quedó sin marco (`callsLeftWithoutFrame`) | — | 9 | — | — | — |
| `dynamicInvocation` solo | — | — | 4 | 14 | — |
| **total (M3)** | **132** | **127** | **111** | **77** | **33** |

`returnPointsDropped` aparece solo junto con otros (Renegade 2, con `ldSpReset`). De los `codeSuccessor`
+ `emulatedTargets`, son destino de un `CALL`/`RST` reescrito o emulado: Sir Fred 24, Turbo Esprit 32, Renegade 12
(el resto, de `JP`/`JR`).

## 2. Dinámica: qué casos usa la grabación y por qué camino

Caminos: **a** interrupción (`MiniZX.interrupt` → `jump(handler)`); **b** `goOnFrom` desde código mutante; **b'**
`CALL` mutante (`executeMutantCode` → `jump(destino)`); **c** respaldo `jump(var)` de un salto calculado; **d**
desenrollado que nadie ataja (`run` después de `unwound()`), **d-int** el mismo nacido en una interrupción (sale por
`StackException` sin pasar por ningún marco); **e** el método de más afuera retorna y `run` hace `pop()`; **start**.

| juego | casos | usados | sin usar | usados: dirección, camino, entradas |
|---|---|---|---|---|
| Sir Fred | 132 | 6 | 126 | `0038` a 19.557 · `940C` start · `5D01`, `E799` e 1 (pila al empezar) · `E781` e 1 (`shiftedReturn`) · `7325` b' 12 (`CALL` mutante en `$702B`) |
| Turbo Esprit | 127 | 11 | 116 | `FFFF` a 486 + start · `FFF4` b 487 (sucesor del `JR` de `FFFF`) · `740A` d-int 192, `F9F5` 63, `FA15` 26, `F92E` 1 · `F96E` e 13, `F8ED`, `F94B`, `FAFE`, `FAC7` e 1 (todos llamadas sin marco o pila al empezar) |
| Emlyn | 111 | 6 | 105 | `0038` a 26.716 · `FCFC` a 8.937 · `FE65` start · `FD37`, `FE5B` e 1 · `6E11` d 3 (`LD SP` de 6E0E) |
| Renegade | 77 | 4 | 73 | `FFFF` a 13.029 · `F280` start · `840F` d 5, `F28F` d 6 (`LD SP`) |
| Manic Miner | 33 | 2 | 31 | `92FB` start · `8636` e 1 |

- **c no se usa nunca** [V]: ni en los 5 juegos ni en la batería. Todo destino de `JP (HL)` / `RET` usado como salto ya
  está en el `if` del sitio; el respaldo `jump(var)` no encuentra nada nuevo. La regla de la fase 10 para
  `RoutineBytecodeGenerator.dispatch` ya está cumplida.
- En la batería (322 tests con casos, 735 casos): start 319, e 21, a 18, d 16, d-int 6, b 2, b' 2 [V]. Los d y d-int
  caen en aterrizajes de la rutina de entrada (Dizzy F877, `resettingTheStackReturnsTwoLevels`, el test de trucos al
  azar), en un `virtualPop` que toma un retorno empujado antes de la grabación (Skool Daze FA69) y en código no
  explorado al que salta una interrupción (`anInterruptHandlerThatRedirectsItsReturnResumesElsewhere`).

## 3. Qué sale con cada regla

Se aplican en orden; un caso sale solo si todo lo que lo trae lo cubre una regla aplicada, y ningún dato de los que
lo hacen entrada del emulador. **Quedan siempre:** start, pila al empezar y vectores, ROM, `ldSpReset`, llamadas sin
marco, destinos de `CALL` mutante, `shiftedReturn`, `unexplored`, `virtualPop`, `returnPointsDropped`.

| M3 | Sir Fred | Turbo Esprit | Emlyn | Renegade | Manic Miner | batería |
|---|---|---|---|---|---|---|
| hoy | 132 | 127 | 111 | 77 | 33 | 735 |
| R1 en el sitio | 124 | 126 | 38 | 63 | 33 | 618 |
| + R2 aterrizajes que ataja un marco | 78 | 91 | 26 | 54 | 18 | 547 |
| + R3 continuación del código mutante | **55** | **73** | **26** | **26** | **18** | 541 |

Con las tres, ningún caso usado sale, salvo los que R3 resuelve en el sitio (Turbo `FFF4`, batería
`aPatchedJumpToTheNextAddressGoesOnInTheRoutineThere` 8003) [V].

- **R1, en el sitio.** Sale lo que solo traen `dynamicInvocation`, `calledThrough`, `dataConsumedBy`,
  `callContinuation`, `abandoningRet` y las entradas a copias de regiones reescritas o de bancos (las alcanza
  `codeHash` → `jumpInto`). Ninguno se usa en juegos ni batería.
- **R2, aterrizaje que ataja un marco.** Salen los aterrizajes de `RET` no local y de salto a un ancestro, **salvo
  los de una rutina que también tiene una entrada del runtime** (start, pila al empezar, `ldSpReset`, llamada sin
  marco): ese marco es el de más afuera, y si muere nadie más ataja. Sin esa excepción la batería entra por el
  runtime a 4 casos que saldrían, en 2 tests (`resettingTheStackReturnsTwoLevels`, la forma de Dizzy F877, y los
  trucos al azar). La excepción es [I] (medida, no demostrada); con 8d dejaría de hacer falta y
  saldrían también esos 27 (Manic Miner 16, Renegade 7, Turbo 3, Sir Fred 1).
- **R3, continuación del código mutante.** En cada sitio que corre en el emulador, `executedUpTo` se compara con los
  destinos fijos de todas las versiones grabadas del sitio (`JP`/`JR`; los de `CALL` no, ver abajo) y se entra en el
  lugar; `goOnFrom` queda de respaldo. Sale `codeSuccessor`/`emulatedTargets` de `JP`/`JR`: Sir Fred 23, Turbo 18,
  Renegade 28.
- **Lo que queda** (con R1–R3): Sir Fred 55 = ROM 12, `CALL` mutante 24, `virtualPop` 11, otros 8; Turbo 73 =
  `CALL` mutante 32, llamadas sin marco 9, `shiftedReturn` 9, `virtualPop` 7, pila 6, no explorado 5, otros 5; Emlyn
  26 = no explorado 16, ROM 4, pila 3, otros 3; Renegade 26 = `CALL` mutante 12, aterrizajes de la rutina de entrada 7,
  otros 7; Manic Miner 18 = aterrizajes del bucle principal 16, start, pila.
- **Extra posible, aparte:** de las entradas a la ROM solo se usa `0038`; las demás las alcanza código traducido con
  llamadas directas (Sir Fred −11, Emlyn −3). Necesita separar el vector de interrupción en la huella
  (`RemoteZ80Translator.footprint`, `interruptedTo`) y rehacer las huellas guardadas. No lo cuento en la meta.

**¿R3 es independiente de la fase 12?** Sí. Usa solo datos que ya existen (`CodeVersions.instructionVersions` del
sitio) y el sitio que ya existe (`executeMutantCode`); no decide cómo se traduce el código reescrito. Si la fase 12
saca un sitio del emulador, su continuación pasa a ser un salto común y R3 deja de aplicar ahí, sin choque. Los
destinos de `CALL` mutante (Sir Fred 24, Turbo 32, Renegade 12; `7325` usado) **no** son de R3: el `CALL` lo ejecuta el
runtime adentro de `executeMutantCode`, y sacarlo del emulador es justamente la candidata "destino de `JP`/`CALL`
reescrito como salto calculado" de la fase 12.

## 4. Propuesta

**Meta M3: Sir Fred 55, Turbo Esprit 73, Emlyn 26** (Renegade 26, Manic Miner 18). M2 sigue en 1 / 0 / 0.

- **10a (R1 + R2). Dueño: `BytecodeGenerationContext.enteredByAddress()`**, que ya es "dónde entra el runtime por
  dirección" y el único que alimenta el `switch`. Hoy es `externalEntries` ∪ `jumpedToByAddress` ∪ `caughtBy`. Pasa a
  ser: las entradas del runtime ∪ destinos de `CALL` mutante ∪ los aterrizajes de las rutinas que tienen una entrada
  del runtime.
  - Las entradas del runtime necesitan un dato que hoy no existe separado: `externalEntries` mezcla "el runtime entra
    acá" con "otra rutina entra acá", y lo segundo lo usan los cortes (`isEnteredFromOutside`, `splitAtEntriesFromOutside`).
    Dueño del dato: `RoutineManager` (un conjunto `runTimeEntries`, contenido en `externalEntries`), lleno donde hoy se
    agregan start, pila, ROM y no explorado (`RealCodeBytecodeCreationBase`) y `shiftedReturn`, `LD SP` y llamadas sin
    marco (`planEntries`). Los cortes no cambian.
  - Se borran `RoutineManager.caughtBy` (solo lo usa `enteredByAddress`) y la mezcla de tres conjuntos de
    `StateBytecodeGenerator` l.143 (los métodos de entrada se crean para los casos de `runTranslated`, nada más).
  - Riesgo: `RoutineBytecodeGenerator.entriesOf` usa `enteredByAddress()` para decidir si la entrada de una parte se
    despacha. Hay que confirmar que M1 no pierde una entrada que alcanza `jumpInto` (el lockstep lo dice).
- **10b (R3). Dueño: `RoutineBytecodeGenerator.executeMutantCode`** (el `leave` de hoy compara con un solo destino y
  si no `goOnFrom`). Se reusa `goOnAt(Variable, destinos, …)` con el respaldo como parámetro (`jump` o `goOnFrom`), no
  un tercer despacho. Los destinos los da `CodeVersions` (dueño de las versiones), con un filtro de `CALL` sobre
  `successors()`; `BytecodeGenerationContext.emulatedTargets()` se queda con los destinos de `CALL`.
- **8d** queda afuera: la excepción de R2 la reemplaza por ahora.

**Tests en rojo primero** (`RecordedProgramTests`, con el patrón de `theDispatchByAddressHasOnlyWhatArrivesByAddress`):

1. `aComputedJumpWithTwoRecordedTargetsReachesBothOnSiteAndNeitherIsDispatchedByAddress`: `JP (HL)` con dos destinos
   grabados → dos llamadas detrás de `if`; ninguno es caso.
2. `aLandingItsCallersFrameCatchesIsNotDispatchedByAddress`: `RET` no local a la vuelta de una llamada de una rutina
   que no es de entrada; no es caso y el lockstep pasa.
3. `anEntryIntoACopyOfRewrittenCodeIsNotDispatchedByAddress` (Emlyn: 48 casos).
4. `aRewrittenJumpGoesOnAtEveryRecordedTargetWithoutTheRunTime` (10b; Turbo `FFFF` → `FFF4`): los dos destinos se
   alcanzan en el sitio y ninguno es caso.
5. Guardas que tienen que seguir pasando sin tocarlas: `resettingTheStackReturnsTwoLevels`,
   `programsCombiningTheKnownTricksAtRandomRunLikeTheEmulator`,
   `aPopOfAReturnAddressPushedBeforeTheRecordingStartedPopsItFromTheStack`,
   `anInterruptHandlerThatRedirectsItsReturnResumesElsewhere`, `aMutantCallRunByTheEmulatorFindsItsTargetByAddress`,
   `theDispatchByAddressHasOnlyWhatArrivesByAddress`. Muchos esperados de texto cambian (el `switch` de
   `runTranslated` y los métodos de entrada que dejan de existir).

**Neto esperado [I]:** 10a: +1 campo, +1 `clear`, unas 3 líneas que llenan `runTimeEntries`; −7 de `caughtBy`, −2 en
`enteredByAddress`, −2 en `StateBytecodeGenerator` (l.143 y el reporte) → unas −6. 10b: `executeMutantCode` −2 (los dos
`ifEq`/`ifNe` pasan a una llamada a `goOnAt`), +1 parámetro, +1 filtro en `CodeVersions` → 0. Total ≤ 0.
`RoutineBytecodeGenerator` y `RoutineManager` están en su techo: ninguno de los dos crece.

## 5. Datos

- `nightly/runs/dm-f10-measure`: `lock-bytecode-<juego>.log` (líneas `RTPROBE dirección camino [método] N`),
  `translate4-<juego>.log` (`RT dirección owner= from=…`, `EE dirección tipo`), `battery4.log` (lo mismo por test),
  `metrics/<juego>.txt` (M3, M2).
- Sonda y scripts: `nightly/patches/dm-f10-measure/` (`src/`, `analyze2.py`, `rules3.py`).

## Segunda medición: qué casos se usan después de 12e (2026-12-15)

Clases de `runs/dm-final2` (`5ea2509`), contador en `runTranslated` por fuera del repo (`nightly/runs/rt-usage`). Los tres juegos llegan al final de su grabación.

| juego | casos | usados | entradas |
|---|---|---|---|
| Emlyn | 21 | 0 | — |
| Sir Fred | 59 | 1 | `E781` 1 (`returnTo`) |
| Skool Daze | 114 | 3 | `67BC` 1512, `6AD7` 1016, `FA6A` 1 |

- En Skool Daze, `6779` llega 1016 veces por `returnTo` sin caso: se emula hasta `67BC`.
- Límite: solo prueba que la grabación no usa los demás. Sin caso, `goOnFrom` emula hasta encontrar uno o un RET, pero `jump` tira `no translated routine`.

## Sacar los casos que el tiempo de ejecución no necesita (2026-12-15, sin commitear)

### Uso medido en los 30 juegos

La misma sonda sobre `runs/dm-final2` (todos menos Batman y Avalon; `nightly/runs/rt-usage/one.sh`). Origen de cada caso por la línea que lo agrega (`osrc/`, `org.sh`, `analyze.py`). Casos usados:

| origen | usados |
|---|---|
| vuelta de una llamada que quedó sin marco (`callsLeftWithoutFrame`) | Turbo Esprit 740A F8ED F92E F94B F96E F9F5 FA15 FAFE, Bomb Jack E78A |
| `RET` que desenrolla con datos de otra rutina | Skool Daze 67BC 6AD7 |
| `RET` corrido (`shiftedReturns`) que vuelve al bucle de ejecución | Sir Fred E781, Ant Attack 2D39 2759 2B5D |
| `RET` sobre una pila desconocida / cambio de pila | Dizzy D252 / Zynaps 8D72 |
| `POP` de un retorno anterior a la grabación | Skool Daze FA6A |
| pila al empezar | Ant Attack 1C52 1C5D 2D2B 3365 |
| código de otro banco | Target Renegade C468 C667 C867 (por `pagedCopy`) |

Nunca usados: los demás aterrizajes, los demás `virtualPop`, `returnPointsDropped`, las entradas a la ROM, lo no explorado, los demás `dataConsumedBy` (igual se quedan, ver la regla) y los `shiftedReturns` de un `JP`. Los 13 casos con puerta de Emlyn eran todos "no explorado": 10 son instrucciones de otro contenido de una región reescrita, 2 (9C8F, 9C97) solo los alcanzan las copias, y 6078 es la vuelta de un `CALL`.

### Regla

Una dirección es caso solo si **ningún marco traducido queda para seguir ahí** (`BytecodeGenerationContext.enteredByAddress`, `RoutineManager.planEntries`):

1. vuelta de una llamada que quedó sin marco, o que toma un `RET` de la rutina en la que sigue un reset de pila;
2. lo que sigue a un `POP` que en la grabación sacó un retorno de la pila inicial (dato nuevo: `StackAnalyzer.startingStackPops`);
3. destinos de un `RET` corrido, sobre una pila desconocida o que cambia de pila;
4. destinos de un `RET` que toma datos que metió otra rutina (`dataConsumedBy`). El `RET`, o la rutina que los metió, compara solo los valores grabados en ese sitio y con cualquier otro termina en `jump`. Skool Daze: el `RET` de 630B compara solo 633C; 6390 y 638C, grabados en el de 6426, pueden llegar ahí en otra partida;
5. `CALL` que corre el emulador, entradas al código de otro banco y palabras de la pila al empezar: igual que antes;
6. lo no explorado, solo si no está en una región reescrita y ningún otro código cae, salta o llama ahí (un manejador de interrupción que cambia su retorno).

Salen de `runTimeEntries` pero siguen en `externalEntries` (cortes y entradas desde otro código): las entradas a la ROM y los destinos de un `JP` corrido.

La 4 es la regla que ya existía y vuelve igual: son 97 casos, 72 en Skool Daze y uno en Emlyn (660D, principio de rutina, sin despacho). La sonda nunca los vio usados por `jump`; están por las partidas sin grabar.

### Por qué la 4 no abarca todo salto calculado

Medido con los sitios y destinos grabados de los 30 juegos (`runs/rt-facts`, `rt-usage/jumpable.py`), contando como caso el destino de todo sitio que puede terminar en `jump`:

| regla | casos nuevos que nunca lo fueron | de ellos dentro de un método (puerta y `isNextPC`) |
|---|---|---|
| datos de otra rutina (elegida) | 0 | 0 |
| todo `RET` que puede terminar en `jump` | 177 | 152 |
| lo mismo más `JP (reg)` | 1086 | 777 |

- Los 9 destinos del `JP` corrido de Turbo Esprit (A4B6) no entran: su salida es `DROP`, que compara y vuelve, sin `jump` en el sitio.
- De las entradas a la ROM vuelven las 10 que también son datos de un `RET` (0A75 y 0A7A en Sir Fred, por ejemplo). Las 24 que son solo destino grabado de un `JP (HL)` no: la regla que las incluye es la última de la tabla.
- 5 de los 97 no tienen respaldo en su propio sitio (Target Renegade D783, Head over Heels FF6A, Fairlight 6E2B, Lords of Midnight 0023, Movie F62F): la regla mira de quién es el dato antes de plegar los bucles. Se aceptan para no agregar otra condición.

### Resultado

Cada columna: `runs/dm-final2` → `runs/rt-min4` (sin la regla 4) → `runs/rt-min5` (ahora). Las emuladas de antes salen de `runs/lockstep-emu/dm-final2/all.txt`. Último cuadro y emuladas son iguales a los de antes en todos.

| juego | isNextPC | setNextAddress | casos | bytes de clase | último cuadro | emuladas |
|---|---|---|---|---|---|---|
| sirfred | 42 → 19 → 19 | 48 → 15 → 16 | 59 → 6 → 10 | 554870 → 551726 → 551842 | 21576 | 0 |
| emlyn | 25 → 11 → 11 | 25 → 11 → 11 | 21 → 0 → 1 | 545261 → 544924 → 544944 | 71451 | 0 |
| skooldaze | 88 → 16 → 73 | 112 → 33 → 90 | 114 → 5 → 77 | 364616 → 357660 → 362754 | 133033 | 1016 |
| bombjack | 19 → 16 → 16 | 30 → 27 → 27 | 8 → 2 → 2 | 307793 → 307438 → 307438 | 127371 | 0 |
| zynaps | 15 → 11 → 11 | 16 → 11 → 11 | 21 → 13 → 14 | 295682 → 295322 → 295337 | 75680 | 0 |
| turboesprit | 30 → 22 → 22 | 55 → 40 → 40 | 43 → 15 → 15 | 596618 → 595412 → 595412 | 36888 | 487 |
| dizzy | 6 → 4 → 4 | 6 → 4 → 4 | 11 → 2 → 2 | 219535 → 219226 → 219226 | 129800 | 0 |
| targetrenegade | 7 → 5 → 6 | 10 → 6 → 7 | 30 → 24 → 25 | 290637 → 290283 → 290374 | 56599 | 0 |
| rainbowislands | 23 → 19 → 19 | 43 → 39 → 39 | 50 → 16 → 16 | 461663 → 461802 → 461802 | 136288 | 372429 |
| headoverheels | 14 → 14 → 14 | 24 → 17 → 18 | 20 → 5 → 9 | 428381 → 427762 → 427880 | 174364 | 0 |
| renegade128 | 30 → 14 → 14 | 50 → 27 → 27 | 57 → 26 → 28 | 384963 → 383320 → 383350 | 111690 | 0 |
| equinox | 3 → 3 → 3 | 3 → 2 → 2 | 10 → 0 → 0 | 263922 → 263665 → 263665 | 69365 | 0 |
| exolon | 10 → 4 → 4 | 12 → 4 → 4 | 17 → 0 → 0 | 283450 → 282307 → 282307 | 112474 | 0 |
| renegade | 12 → 7 → 7 | 16 → 10 → 10 | 11 → 1 → 1 | 250797 → 250389 → 250389 | 29994 | 0 |
| rtype | 11 → 9 → 9 | 10 → 2 → 2 | 17 → 5 → 5 | 293593 → 292727 → 292727 | 29994 | 0 |
| monty | 1 → 1 → 1 | 1 → 1 → 1 | 7 → 1 → 2 | 279026 → 278919 → 278949 | 61198 | 0 |
| greatescape | 7 → 7 → 7 | 9 → 7 → 7 | 6 → 0 → 0 | 355536 → 355313 → 355313 | 115438 | 0 |
| dynamitedan2 | 7 → 5 → 5 | 7 → 2 → 2 | 8 → 0 → 0 | 242872 → 242387 → 242387 | 90625 | 0 |
| manicminer | 17 → 1 → 1 | 17 → 1 → 1 | 16 → 0 → 0 | 118935 → 117447 → 117447 | 67812 | 0 |
| fairlight | 7 → 7 → 7 | 8 → 5 → 6 | 5 → 0 → 1 | 217884 → 217665 → 217698 | 32586 | 0 |
| dynamitedan | 1 → 1 → 1 | 2 → 2 → 2 | 2 → 0 → 0 | 218715 → 218666 → 218666 | 52879 | 0 |
| wally | 2 → 2 → 2 | 2 → 2 → 2 | 4 → 2 → 2 | 232599 → 232569 → 232569 | 71968 | 0 |
| quazatron | 1 → 1 → 1 | 2 → 1 → 1 | 3 → 2 → 2 | 361212 → 361141 → 361141 | 198070 | 0 |
| lordsofmidnight | 3 → 2 → 2 | 3 → 2 → 2 | 4 → 1 → 2 | 326215 → 325146 → 325185 | 42451 | 0 |
| antattack | 72 → 64 → 65 | 96 → 72 → 76 | 103 → 57 → 63 | 304014 → 301826 → 302157 | 0 | 0 |
| movie | 11 → 8 → 9 | 12 → 8 → 9 | 18 → 0 → 3 | 292670 → 292090 → 292230 | 55354 | 0 |
| saboteur | 10 → 9 → 9 | 13 → 7 → 7 | 14 → 1 → 1 | 272404 → 271839 → 271839 | 44396 | 0 |
| brucelee | 4 → 4 → 4 | 4 → 4 → 4 | 2 → 0 → 0 | 197690 → 197641 → 197641 | 31264 | 0 |
| saboteur2 | 31 → 9 → 9 | 36 → 7 → 7 | 30 → 0 → 0 | 352243 → 359741 → 359741 | 2801 | 0 |
| rebelstar | 0 → 0 → 0 | 0 → 0 → 0 | 3 → 0 → 0 | 262409 → 262629 → 262629 | 175 | 189 |
| **total** | **509 → 295 → 355** | **672 → 369 → 435** | **714 → 184 → 281** | **9576205 → 9558982 → 9565039** | | |

- Batería: `OK (420 tests)`.
- `rt-min5` tradujo los 30. Las 18 clases idénticas byte a byte a las de `rt-min4` conservan su comparación de ahí; las otras 12 se compararon de nuevo.
- Ant Attack (1750 instrucciones), Rebelstar (1385584) y Saboteur 2 (18951755) fallan en la misma instrucción que antes.
- Costo de la regla 4: 97 casos, 60 `isNextPC` (57 en Skool Daze, 1 en Target Renegade, Ant Attack y Movie), 66 `setNextAddress` y 6.057 bytes.
- Puertas (dirección que solo pone un método que solo llama `runTranslated`, `doors.py`): 287 → 54 → 115.
- Un caso nuevo: Turbo Esprit E623 (regla 2); es el principio de una rutina, sin puerta.
- Saboteur 2 crece 7.498 bytes: es `StackMapTable` de `$88A8`; el código y las constantes se achican. Causa inferida: con menos entradas hay más variables locales asignadas con seguridad en cada marco. Rebelstar crece 220: la cabeza del bucle pasa de 6157 a 6144.

### Qué puede llegar por `jump` y fallar

`jump` es el respaldo de los saltos por registro y de los `RET` que despachan, después de comparar con los destinos grabados. Tira `no translated routine` si el valor no es un caso.

- En las 30 grabaciones `jump` solo entró a casos de Target Renegade (C468, C667, C867), que se quedan. Ant Attack, Rebelstar y Saboteur 2 solo cuentan hasta donde paran.
- Antes eran casos, salieron, y son destino grabado de un sitio con respaldo en `jump`: 24 entradas a la ROM y Target Renegade EF2C por `JP (reg)`; Skool Daze 6751, Turbo Esprit A7C5 y Ant Attack 1C7A, 1C82 y 3297 por un `RET` que toma datos de su propia rutina.
- Salieron también los 9 de A4B6: solo llegarían por `jump` desde otro sitio.
- Nunca fueron casos y siguen igual: los 1086 de la tabla de arriba.
- Aterrizajes, `virtualPop` y no explorado son vueltas de llamadas o código interno: llegan por desenrollado o por el bucle de ejecución, que usan `goOnFrom` y emulan. Por `jump` solo si un `RET` que despacha saca justo esa vuelta [I].

### Queda

43 `isNextPC` siguen sin nadie que ponga su dirección (aterrizajes con `virtualPop`, `externalEntries` de la ROM y de bancos). Sacar las entradas a la ROM de `externalEntries` rompe 3 tests de la batería.

## Paso 2: un método con una sola entrada empieza ahí (2026-12-15, sin commitear)

### Regla

Si el código de afuera entra a una rutina por una sola dirección, y nadie entra por su principio (ni llamada, ni salto, ni tiempo de ejecución), esa dirección es su principio. Está en `StateBytecodeGenerator.startRoutinesWhereTheyAreEntered`. "Entrar" es lo que ya decide el despacho: `RoutineBytecodeGenerator.entriesOf` y `BytecodeGenerationContext.enteredByAddress`.

Corre dos veces: después de plegar los ciclos (antes de sacar las regiones de las entradas) y después de los cortes por tamaño, que crean rutinas nuevas. Las partes (`outlined`) quedan afuera: su principio lo fija el corte.

La causa no era la elección de la cabeza en `foldJumpCyclesIntoTheirHeads`. La exploración llegaba antes al medio del bucle que a su comienzo (Movie `EED8`, Emlyn `BA29`) y la rutina se quedaba con esa dirección. `BA29` ni siquiera es un ciclo plegado.

### Resultado

`runs/rt-min5` → `runs/rt-entry2`. Los 23 juegos que no están en la tabla dan la misma clase byte a byte.

| juego | isNextPC | setNextAddress | casos | bytes de clase | regiones irreducibles | último cuadro | emuladas |
|---|---|---|---|---|---|---|---|
| sirfred | 19 | 16 | 10 | 551842 → 552115 | 12 | 21576 | 0 |
| emlyn | 11 → 10 | 11 → 10 | 1 | 544944 → 544933 | 23 → 25 | 71451 | 0 |
| turboesprit | 22 | 40 | 15 | 595412 → 595340 | 25 | 36888 | 487 |
| targetrenegade | 6 | 7 | 25 | 290374 → 290302 | 5 | 56599 | 0 |
| rainbowislands | 19 | 39 | 16 | 461802 → 461766 | 15 | 136288 | 372429 |
| renegade128 | 14 | 27 | 28 | 383350 → 379282 | 6 | 111690 | 0 |
| movie | 9 → 8 | 9 → 8 | 3 | 292230 → 292213 | 8 → 7 | 55354 | 0 |
| **total, 30 juegos** | **355 → 353** | **435 → 433** | **281** | **9565039 → 9561036** | **203 → 204** | | |

- Emlyn: `$93CB` (32.081 bytes) reemplaza a `$BA29`; `$93C3` lo llama directo. Movie: `$EED0` reemplaza a `$EED8`.
- Regiones irreducibles de Emlyn: sube la cuenta pero baja el tamaño. La región de 981 bloques que abarcaba el bucle entero (dos entradas: el principio y `93CB`) desaparece y quedan a la vista las de adentro, la mayor de 202.
- Renegade 128 pierde 4.068 bytes: `$79F1` y `$8A2B` eran código que nadie llamaba.
- Sir Fred crece 273 bytes. `93CE` salta a `9415`, donde no hay instrucción (nunca se ejecutó). Como la rutina ahora empieza en `9416` y no en un método vacío, el análisis cree que ese salto puede desenrollar [I], y tres llamadas (`8F43`, `9002`, `909F`) pasan de su parte a la cabeza `$9F25` (28.239 → 28.545).
- El método más grande de los 30 sigue siendo `$88A8` de Saboteur 2 (42.067). Ninguno llega a 64 KB.
- Batería: `OK (422 tests)`.
- Anidamiento en Java de Emlyn, Sir Fred y Movie: igual que antes en todas las ventanas (máximos 21, 22 y 14).
- Costo: dos pasadas sobre todas las rutinas al planear; Emlyn, medido antes de ahorrar parte de los cálculos, 21 s de CPU con la máquina cargada. No se midió la versión final.
- `runs/rt-entry3`: los 30 traducidos con el código final, idénticos byte a byte a `rt-entry2`.
- Neto de producción: −2 líneas (+18 −20; 19 de las que salen son limpieza: comentarios muertos, dos métodos sin uso y un `println` de depuración).

### Candidatos que quedan

| método ← entrada | por qué |
|---|---|
| Head over Heels `76C3` ← 76BA, Rainbow Islands `5B14` ← 5B13, Renegade `8802` ← 87FC | dos entradas: el principio es una palabra de la pila al empezar la grabación (regla 5) y es caso de `runTranslated` |
| Fairlight `6E2B` ← C880 | dos entradas: el principio es un dato que toma el `RET` de C8AC (regla 4) |
| Zynaps `8E9D` ← 8DDB | dos entradas: al principio llega el `RET` de 8D68 (es caso) |
| Zynaps `85E7` ← 86CE | falso del script: tiene 7 entradas, y el principio es destino de `RET` grabados (es caso) |
| Saboteur `C056` ← BEB3 | falso del script: es una parte; la cabeza también salta a la misma llamada sin dirección |
| Renegade 128 `70E2` ← 7121 | el salto está en código sin grabar: al planear, el `JR` de 70AF va a 704C, y al generar, a 7121. Es una diferencia anterior a este cambio, sin arreglar |

Los cinco primeros se resuelven solo si esas direcciones dejan de ser casos.
