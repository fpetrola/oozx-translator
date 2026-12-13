## Phase 12e Complete: los retornos de la pila con la que empieza la grabación salen de `runTranslated`

**TL;DR.** Cuando el método de más afuera vuelve, el bucle de `run` saca la dirección siguiente de la pila. Si la grabación sacó esa palabra con un `RET` de la pila con la que empezó, ahora se entra por `returnTo(int)`, que compara `pagedCopy` y llama directo al método de entrada (el ayudante `addEntries` de 12d); si no, `goOnFrom`, como antes. Esas direcciones dejan de ser caso de `runTranslated` cuando la pila inicial es su única fuente. Para saber qué sacó la grabación de esa pila se arregló `StackAnalyzer.init()`, que ahora mira la pila del momento en que empieza la grabación y también por encima del SP. 9 de 14 juegos bajan M3 (−20 casos); los 12 llegan a los mismos cuadros, M1/M2/M6 iguales, rt-diff solo con quitados. Versión final: `runs/dm-f12e2` (segunda revisión; `runs/dm-f12e` usaba un mapa paralelo de la pila inicial).

**El arreglo de `init()` solo** (`runs/dm-f12e-init`, sobre `cc849f4`):
- `init()` anotaba como retornos de antes de la grabación (`Entry(valor, -1, true)`) las 10 palabras desde el SP **hacia abajo**: solo la de arriba era de la pila. Las de abajo sirven (The Great Escape AB30: un `DEC SP; DEC SP; RET` vuelve a tomar una palabra vieja de debajo del SP; lo prueba `aDispatchingRetThatOnceConsumedAStaleStackValueStillDispatches`, que falló con un primer arreglo que solo miraba hacia arriba). Ahora recorre de SP−18 a SP+18, acotado a `0..FFFE` (SP = 0 o cerca de FFFF no salen de la memoria).
- Corría en la primera instrucción del analizador (el principio de la reproducción del RZX), mientras que `RemoteZ80Translator` lee las palabras de `externalEntries` en el SP de `from`: podían ser pilas distintas. `learning(Source)` vuelve a pedir `init()`, así que se toma en la primera instrucción de la grabación (`from`), la misma que usa `externalEntries`. No se unificó la lectura de `externalEntries` con la del analizador (filtran distinto: `> 5B00` contra cualquier valor que corrió; y `RemoteZ80Translator` está en su techo de cerco).
- Resultado: batería 407 / 0 fallas / 3 salteados; los 12 juegos con los mismos cuadros; **las 13 clases (12 juegos y JSW) y Bomb Jack idénticas byte a byte a dm-f13**; rt-diff vacío. El arreglo solo no cambia ninguna traducción.

**Regla exacta de 12e.**
- `StackAnalyzer.tookReturn`: un `RET` de la grabación (`source == RECORDING`, no los forks, que tienen su propia pila inicial; no un fin de interrupción ni un cambio de pila) que saca una entrada de `init()` (`pc() == -1`) cuyo valor es el destino anota el destino en `startingStackReturns`. Un `CALL` o `PUSH` sobre el lugar reemplaza la entrada, así que una palabra pisada no cuenta. Viaja en la huella dentro de `learned`; `Footprint` no cambia.
- `exploreRecording` reparte `footprint.externalEntries()`: las que están en `startingStackReturns` van a `RoutineManager.startingStackReturns`, las demás a `runTimeEntries`, como antes. Todas siguen en `externalEntries`.
- `enteredByAddress` (único dueño de los casos) no las incluye; `outermost` sí, así que los aterrizajes de esas rutinas siguen despachados.
- `addRunTimeEntries` les crea método de entrada (`addEntryMethod`) y genera `returnTo` con `addEntries(…, "returnTo", startingStackReturns, "goOnFrom", …)`.
- `MiniZX.run`: `next.run(); while (!unwinding()) returnTo(pop()); next = resumption(unwound());`. Solo cambia el camino del `pop`; los desenrollados y `StackException` siguen por `resumption`. `MiniZX.returnTo` por defecto es `goOnFrom`.

**Files changed:**
- `routines/.../transformations/StackAnalyzer.java`: `init()` hacia los dos lados y en `from`; `tookReturn`; `startingStackReturns`. `forgetLearned` borra los conjuntos y mapas en dos líneas, lo que deja el archivo en 740 líneas (746 en HEAD) y `afterExecution` igual.
- `routines/.../routines/RoutineManager.java`: conjunto `startingStackReturns` (misma línea que `starts`/`interruptHandlers`/`resumptions`).
- `translator/.../RealCodeBytecodeCreationBase.java`: el reparto de la pila inicial.
- `bytecode/.../StateBytecodeGenerator.java`: `returnTo` con `addEntries`; métodos de entrada.
- `bytecode/.../helpers/BytecodeGenerationContext.java`: `outermost` cuenta `startingStackReturns`.
- `translator/.../minizx/MiniZX.java`: gancho `returnTo` y el bucle de `run`.
- **Neto:** código +2 (StackAnalyzer −6, MiniZX +7, el resto +1), tests +71. Sin clases nuevas. `SpectrumApplication` y `RemoteZ80Translator` (en su techo) no se tocaron.
- **Reuso:** las entradas `-1` de `init()` (ya existían para los retornos de antes de la grabación), `addEntries`/`enter`/`addEntryMethod` de 12d, el reparto por conjuntos de 12d, la huella (`learned`) y el arnés "the recorded path falls back to the emulator".
- **No hecho (revisión, punto 4):** pasar el reparto a un método de `RoutineManager`. El archivo está en su techo exacto (866) y el método suma entre 4 y 6 líneas; la otra forma (un segundo parámetro en `enteredByTheRunTime`) obliga a cambiar sus cuatro llamadas. Queda el ternario en `exploreRecording`, con la misma forma que `translateRomRoutines` de 12d.

**Functions:** `StackAnalyzer.init`, `learning`, `tookReturn`, `forgetLearned`, `learnFrom`; `RealCodeBytecodeCreationBase.exploreRecording`; `StateBytecodeGenerator.addRunTimeEntries`; `BytecodeGenerationContext.enteredByAddress`; `MiniZX.returnTo`, `MiniZX.goOn`.

**Tests** (RecordedProgramTests):
- `theReturnsOnTheStackTheRecordingStartsWithAreEnteredThroughTheirMethodsNotByAddress` (Emlyn FE5B y FD37): las dos palabras de la pila inicial fuera de `runTranslated` y en `returnTo`, con respaldo `goOnFrom`. Rojo con el `init()` viejo (hacia abajo: la segunda palabra no se anota).
- `aWordOfTheStartingStackACallPushesOverAnotherIsNotOneOfItsReturns`: un `CALL` pisa un lugar de la pila inicial con otro valor; el `RET` va a una dirección que también está en la pila inicial pero nunca se sacó de ahí: no hay `returnTo`. Rojo sin la guarda `pc() == -1`.
- `aReturnAForkTakesIsNotOneOfTheRecordingsReturns`: el fork del `CALL Z` no tomado empieza con la vuelta encima de su propia pila y su `RET` la saca; no hay `returnTo`. Rojo con `collecting()` en vez de `source == RECORDING`.
- `aReturnOffTheStartingStackIntoUntranslatedCodeGoesOnInTheEmulator`: la pila inicial vuelve a la ROM (sin traducir) y de ahí a 8030; llega al respaldo `goOnFrom`. Rojo con un respaldo que no hace nada.
- Con el bucle viejo de `run` (sin `returnTo`) falla el primero ("falls back to the emulator").
- `ManualBytecodeGenerationTest.withoutDispatch` quita también `returnTo`.
- Sin test: que `init()` se tome en `from` y no al principio de la reproducción (en la batería la grabación empieza en la primera instrucción). Se ve en Sir Fred `5D01` (abajo).
- Batería (`RecordedProgramTests,RoutinesTests,SpectrumApplicationTest,CodeVersionsTest`, reactor): 411 corridos, 0 fallas, 3 salteados.
- cerco (sobre una copia, sin tocar `.cerco/sealed`): `routines` 11, `bytecode` 1, `translator` 1154, los mismos hallazgos que HEAD; `StackAnalyzer` baja de 746 a 740 líneas y `afterExecution` queda en 68.

**Verificación** (`runs/dm-f12e2` contra `runs/dm-f13`, lockstep en los 12, JSW y Bomb Jack solo traducción). M3c = comparaciones de `returnTo`.

| juego | último cuadro | M1 | M2 | M3 | M3c | quitados de `runTranslated` | M5 goOnFrom |
|---|---|---|---|---|---|---|---|
| Emlyn | 71451 = | 25 = | 0 = | 23 → **21** | 2 | `FD37`, `FE5B` | 3 → 4 |
| Sir Fred | 21576 = | 42 = | 0 = | 61 → **59** | 2 | `5D01`, `E799` | 46 → 47 |
| Turbo Esprit | 36888 = | 30 = | 0 = | 44 → **43** | 2 | `FAC7` | 58 → 59 |
| Dynamite Dan | 52879 = | 1 = | 0 = | 3 → **2** | 1 | `FFAC` | 5 → 6 |
| Lords of Midnight | 42451 = | 3 = | 0 = | 4 = | 0 | ninguno | = |
| Renegade | 29994 = | 12 = | 0 = | 11 = | 0 | ninguno | = |
| Manic Miner | 67812 = | 17 = | 0 = | 17 → **16** | 1 | `8636` | 1 → 2 |
| Bruce Lee | 31264 = | 4 = | 0 = | 4 → **2** | 2 | `9602`, `C530` | 2 → 3 |
| Head over Heels | 174364 = | 14 = | 0 = | 23 → **20** | 5 | `7596`, `75D4`, `7CAF` | 65 → 66 |
| Renegade 128 | 111690 = | 30 = | 5 = | 57 = | 0 | ninguno | = |
| Zynaps | 75680 = | 8 = | 0 = | 18 → **14** | 4 | `858E`, `85BA`, `AFB6`, `B203` | 17 → 18 |
| Skool Daze | 133033 = | 88 = | 1 = | 115 → **114** | 2 | `FA5C` | 8 → 9 |
| JSW | traduce | 4 = | 0 = | 6 = | 0 | ninguno | = |
| Bomb Jack | traduce | 19 = | 0 = | 8 = | 0 | ninguno | = |

- **rt-diff** dm-f13 → dm-f12e2: solo quitados, y cada quitado está en el `returnTo` de su juego. Siguen siendo caso por otra fuente (`landingsOf`) aunque estén en `returnTo`: Turbo `F9F5`, Head over Heels `704F`, `7E14`, Skool Daze `691D`.
- **Contra la primera versión** (`runs/dm-f12e`, mapa paralelo leído al principio de la reproducción): Sir Fred `5D01` ahora sale; Turbo `E615` y Skool Daze `6791` vuelven a ser caso.
  - `5D01`: con `init()` en `from` está en la pila inicial y la grabación la saca con un `RET` (`startingStackReturns: 5D01`; el `PUSH` de `733C` que también la empuja es otra vez). Es el caso "e, pila al empezar" de la medición de la fase 10.
  - `E615`, `6791`: ningún hecho de la grabación los nombra; la versión vieja los contaba por la pila del principio de la reproducción, que no es la de `from`. Quedan como antes de 12e (prudente).
- **M6** (`depth/*.txt`, `emlyn-6e0e.txt`, `renegade-f28c.txt`): idéntico a dm-f13.
- **Emlyn FD37:** sale (en `returnTo` junto con `FE5B`).
- Turbo `F96E`, `F8ED`, `F94B`, `FAFE` siguen siendo caso (`landingsOf`, llamadas sin marco) y Sir Fred `E781` (`shiftedReturn`): fuera de alcance.

**Riesgos:**
- **`resumedAt` no se limpia en el camino del `pop`** (no se parcha): antes, `resumption(pop())` borraba en cada vuelta la referencia que había dejado un `LD SP` que tira la pila. Ahora el `pop` va a `returnTo` sin pasar por `resumption`, así que si un llamador traducido atajó ese desenrollado, la referencia queda guardada hasta el próximo desenrollado. Si ese desenrollado va a la misma dirección se usa `$X`, que entra justamente ahí. No se vio en ningún juego.
- Si el `RET` que saca una palabra de la pila inicial corre justo antes de una interrupción, o el juego escribe sobre ese lugar sin `PUSH`/`CALL` (la entrada se olvida), el destino no se anota y sigue siendo caso (prudente).

**Pendientes:**
- Generalizar `RoutineManager.enteredByTheRunTime` para que reciba el conjunto de métodos: borraría las dos copias del ternario "entrada externa → conjunto propio o `runTimeEntries`" en `RealCodeBytecodeCreationBase` (12d y 12e).
- `learning()` vuelve a correr `init()` en `from`: pisa con `-1` las entradas de SP±18 que llamadas anteriores a `from` tenían con su pc. Es lo correcto para "la pila en `from`"; `dm-f12e-init` muestra que hoy no cambia ninguna traducción.
- Una sola lectura de la pila inicial para `externalEntries` (`RemoteZ80Translator`) y para el analizador: hoy leen el mismo SP pero con filtros distintos.

**Review:** APPROVED con recomendaciones menores (segunda revisión). Primera: NEEDS_REVISION; aplicados 1, 2, 3 y 5; 4 no, por el techo de `RoutineManager`, aceptado como pendiente.

**Git Commit Message:**
```
feature: Enter the returns off the starting stack through returnTo

- The stack analyzer takes the stack the recording starts with when the
  recording starts, above the stack pointer as well as below it, so the
  words a RET pops from it are known as returns from before the recording
- A RET of the recording that pops one of them, not overwritten since,
  records where it went; forks keep their own starting stack out of it
- Those addresses are entered through returnTo(), which compares the
  paged address against them and calls their entry methods directly,
  falling back to goOnFrom; the run loop pops into returnTo instead of
  looking the address up
- They no longer go into the run-time entries, so they stay cases of
  runTranslated only with another source
```
