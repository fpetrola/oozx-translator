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
