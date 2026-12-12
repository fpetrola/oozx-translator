## Phase 12d Complete: el arranque, la interrupción y lo que sigue a un `LD SP` que tira la pila salen de `runTranslated`

Tres entradas que la grabación usa y cuyo destino el traductor conoce de antemano dejan de buscarse por dirección en `runTranslated`. Versión final: dm-f12d4 (cuarta revisión; dm-f12d tenía `runEntry` como segundo `switch`, dm-f12d2 un método por modo de interrupción, dm-f12d3 respaldos sin test).

- **Después de un `LD SP` que tira la pila** (regla 8a/8c, `planEntries`): `BytecodeGenerationContext.unwindTo` emite `unwind(0x6E11, this::$6E11)`. La referencia es el método de entrada `$X` que ya existía para `runTranslated` (`addEntryMethod`, el bucle de métodos de entrada movido al contexto, porque `methodHandle` necesita el método declarado). Si `$X` no entra como entraba el caso (comienzo de una parte o de un miembro de un ciclo de saltos), la traducción falla con `IllegalStateException` y la dirección en el mensaje; no pasa en ningún juego ni en la batería. `SpectrumApplication` guarda la referencia con su dirección y `resumption(address)` la usa una sola vez (`resumedAt = -1`).
- **El arranque y la interrupción**, con un solo ayudante del generador, `addEntries(nombre, direcciones, fallback)`: si ninguna dirección tiene rutina no genera nada (queda el método de `MiniZX`); si no, compara `pagedCopy(parámetro)` con cada dirección, como `runTranslated`, entra con `enter` (el mismo camino que el caso de `runTranslated`) y si no coincide llama a `fallback`.
  - `start(int)`: los arranques de `RoutineManager.starts`, si no `goOnFrom(entry)` (lo de antes de 12d). Respeta su parámetro; dos arranques no dan métodos duplicados.
  - `interruptTo(int)`: los manejadores de `RoutineManager.interruptHandlers`, si no `jump(handler)` (lo de antes: un manejador sin traducir tira `no translated routine`). `MiniZX.interrupt` vuelve a `handler = IM 2 ? vector : 0x38` y llama a `interruptTo(handler)`.
  - Las corrutinas (`switchStack`) arrancan con `goOn(resumption(pop()))`, no con `start`.

**Regla exacta, sin restas.** El arranque y los manejadores nunca entran en `runTimeEntries`:
- `interruptedTo` anota todo vector en `Footprint.interruptHandlers` y los de la ROM además en `romEntries`; ya no van a `externalEntries`. `exploreRecording` los pasa a `RoutineManager.interruptHandlers` y `externalEntries`.
- `translateRomRoutines` manda una entrada de ROM a `interruptHandlers` si es manejador (`interruptHandlers.contains`), si no a `runTimeEntries`: `0038` es manejador por el hecho grabado, no por su valor.
- El arranque va a `starts` y `externalEntries` y se explora con `explore` (no `stepUntilComplete`, que lo anotaba en `runTimeEntries`).
- `planEntries` anota lo que sigue a un reset en `resumptions`; `virtualPop`/`returnPointsDropped` no agregan esas direcciones.
- `outermost` cuenta `starts`, `interruptHandlers` y `resumptions`.

**A0AA de Turbo Esprit: lo causaba 12d, y quedó corregido.** En dm-f12d2 Turbo salía con `{A0A2:A0AF}`/`{E65C:FFFF}` en vez de `{A0A2:A0A9}`/`{FFF4:FFFF}`, y `A0AA` dejaba de ser caso. Comprobado:
- con el código de dm-f12d2 y la huella guardada, dos traducciones seguidas dan `A0AF` las dos (determinista);
- con el código de dm-f12d y su huella, `A0A9`;
- con el código final, la huella recién calculada y luego guardada, `A0A9` las dos veces;
- el código final con solo la exploración de dm-f12d2 (los manejadores en un `Stream` aparte, después de `externalEntries`) vuelve a dar `A0AF`.

La causa es el orden de exploración. Antes el manejador `FFFF` venía dentro del `HashSet` de `externalEntries` de la huella; dm-f12d2 lo exploraba después del conjunto. El código final explora la unión en un solo `HashSet`, como antes, y la partición vuelve a la de 12c (dm-f12d3: `{A0A2:A0A9}`, `RT A0AA` presente). La partición depende del orden de exploración: queda como pendiente.

**Fernflower.** La 2.3 lee una versión de clase posterior a Java 8 como 1.4 y no reconstruye lambdas. `Decompiler.addClass` baja la versión a 52 solo si es mayor.

**Verificación final** (`runs/dm-f12d4`, conjunto reducido contra `runs/dm-f12d3`: Emlyn, Sir Fred, Head over Heels, Renegade 128, Zynaps, Skool Daze con lockstep, JSW solo traducción):
- Mismos cuadros finales (71451, 21576, 174364, 111690, 75680, 133033); M1/M2/M3/M3b/M5 y rt-diff iguales a dm-f12d3.
- Las clases difieren de dm-f12d3 solo en `start` e `interruptTo` (ahora comparan `pagedCopy(var1)`); JSW ya no tiene esos dos métodos (38 métodos, M5 0/0/0 como dm-f12c).
- Batería 407 / 0 fallas / 3 salteados; cerco `routines` 11, `bytecode` 1, `translator` 1154.

**Verificación completa** (`runs/dm-f12d3` contra `runs/dm-f12c` y `runs/dm-f12d2`, lockstep en los 12, JSW y Bomb Jack solo traducción). M3b son las comparaciones de `start` + `interruptTo` (el arranque cuenta una).

| juego | último cuadro | M1 | M2 | M3 12c → 12d3 | M3b | quitados de `runTranslated` (vs 12c) | M5 12c → 12d3 |
|---|---|---|---|---|---|---|---|
| Emlyn | 71451 = | 25 = | 0/25 = | 27 → **23** | 3 | `0038`, `FCFC`, `FE65` arranque, `6E11` `LD SP` | 26/2/50 → 27/3/50 |
| Sir Fred | 21576 = | 42 = | 0/48 = | 63 → **61** | 2 | `0038`, `940C` arranque | 6/45/38 → 7/46/38 |
| Turbo Esprit | 36888 = | 30 = | 0/55 = | 45 → **44** | 2 | `FFFF` arranque e IM 2 | 3/57/51 → 4/58/51 |
| Dynamite Dan | 52879 = | 1 = | 0/2 = | 4 → **3** | 1 | `FFD5` arranque | 4/4/2 → 5/5/2 |
| Lords of Midnight | 42451 = | 3 = | 0/3 = | 6 → **4** | 2 | `0038`, `61DD` arranque | 2/6/0 → 3/7/0 |
| Renegade | 29994 = | 12 = | 0/16 = | 14 → **11** | 2 | `F280` arranque, `FFFF` IM 2, `F28F` `LD SP` | 9/22/10 → 10/23/10 |
| Manic Miner | 67812 = | 17 = | 0/17 = | 18 → **17** | 1 | `92FB` arranque | 0/0/0 → 1/1/0 |
| Bruce Lee | 31264 = | 4 = | 0/4 = | 6 → **4** | 2 | `962E` arranque, `FEFE` IM 2 | 3/1/1 → 4/2/1 |
| Head over Heels | 174364 = | 14 = | 0/24 = | 26 → **23** | 2 | `FFFF` arranque e IM 2, `70E9`, `FF7A` `LD SP` | 45/64/13 → 46/65/13 |
| Renegade 128 | 111690 = | 30 = | 5/50 = | 62 → **57** | 2 | `6004` arranque, `FFFF` IM 2, `7C1B`, `7C49`, `8014` `LD SP` | 15/150/8 → 16/151/8 |
| Zynaps | 75680 = | 8 = | 0/9 = | 20 → **18** | 2 | `A9E4` arranque, `FDFD` IM 2 | 18/16/16 → 19/17/16 |
| Skool Daze | 133033 = | 88 = | 1/112 = | 116 → **115** | 2 | `0038` | 59/7/7 → 60/8/7 |
| JSW | traduce | 4 = | 0/4 = | 6 = | 0 | ninguno | 0/0/0 → 1/1/0 |
| Bomb Jack (sin lockstep) | traduce | 19 = | 0/30 = | 11 → **8** | 3 | `0038`, `FFFF` IM 2, `E937` arranque | 11/16/16 → 12/17/16 |

- Los 12 llegan a los mismos cuadros finales que dm-f12c y dm-f12d2. M1 y M2 iguales a dm-f12c. M5 `jump`/`goOnFrom` +1: son los respaldos de `interruptTo` y `start`.
- **rt-diff** dm-f12c → dm-f12d3: solo quitados, todos arranques, manejadores o lo que sigue a un `LD SP` marcado. dm-f12d2 → dm-f12d3: solo Turbo `A0AA`, que vuelve.
- Siguen siendo caso por otra fuente: Renegade `840F`, Skool Daze `673F`, Dynamite Dan `FFAC`.
- **M6:** idéntico a dm-f12d2 y dm-f12c (Sir Fred, Renegade, `emlyn-6e0e.txt`, `renegade-f28c.txt`). En Emlyn, la línea de pila de la interrupción es `STACK interruptTo`.
- **cerco:** `routines` 11, `bytecode` 1, `translator` 1154. No se tocó `.cerco/sealed`.
- **Batería** (`RecordedProgramTests,RoutinesTests,CodeVersionsTest,SpectrumApplicationTest` con el reactor): 407 corridos, 0 fallas, 3 salteados.

**Files changed:**
- `translator/.../minizx/MiniZX.java`: ganchos `start(int)` e `interruptTo(int)`; `run` con `goOn(Runnable)` y `resumption(...)`; las corrutinas arrancan con `resumption(pop())`.
- `translator/.../minizx/SpectrumApplication.java`: `unwind(int, Runnable)` y `resumption(int)` con sus campos. Se borraron código comentado muerto, locales sin uso y líneas en blanco dobles para quedar bajo el techo del archivo.
- `bytecode/.../helpers/BytecodeGenerationContext.java`: `unwindTo`, `addEntryMethod` y `enterThrough` (movidos), `outermost`/seed exactos.
- `bytecode/.../StateBytecodeGenerator.java`: `addRunTimeEntries`, `addEntries`, `enter`.
- `bytecode/.../RoutineBytecodeGenerator.java`: un desenrollado que no es `POP` va por `context.unwindTo`.
- `bytecode/.../Decompiler.java`: versión de clase 52 para Fernflower, solo si es mayor.
- `routines/.../RoutineManager.java`: `starts`, `interruptHandlers`, `resumptions`; `planEntries` anota `resumptions`.
- `translator/.../RealCodeBytecodeCreationBase.java`: arranque y manejadores fuera de `runTimeEntries`; manejadores de ROM por hecho; la unión de entradas y manejadores se explora en el orden de antes.
- `translator/.../examples/RemoteZ80Translator.java`: `Footprint.interruptHandlers`; se borró código comentado muerto.
- **Neto:** código **+38** (incluye −23 de código muerto/en blanco borrado para los techos); tests **+67**. Quitados respecto de dm-f12d3: la rama de `unwindTo` que degradaba y `handsMethod` (vuelve el `IllegalStateException` de una línea), y la guarda `visitingLd`/`visitRegister` para resets emulados, porque ninguna de las dos tenía un test que la pusiera en rojo.
- **Reuso:** el desenrollado, los métodos de entrada `$X`, `enterThrough`, `enter` (el caso de `runTranslated`) para `start` e `interruptTo`, la regla de `planEntries`, el gancho `interrupt` y la verificación del arnés `the recorded path falls back to the emulator`. No hay clase nueva.

**Tests:**
- `theStartAndTheInterruptHandlerAreEnteredThroughTheirMethodsNotByAddress` (IM 2, vector `8080`): `start` compara y llama `$8000()` o `goOnFrom`; `interruptTo` compara y llama `$8080()` o `jump`; ninguno en `runTranslated`; `C > 0`. Las versiones anteriores ya se verificaron en rojo con cada camino apagado (arranque → "falls back to the emulator"; interrupción → `no translated routine at 8080`).
- `aStackResetThatDropsEveryFrameHandsTheRunTimeTheMethodThatGoesOn`: `this::$8404` en el sitio, `8404` fuera de `runTranslated`, `BC = 0101`. Sin guardar la referencia, rojo.
- 13 + 2 goldens: `this.unwind(X)` → `Runnable varN = this::$X; this.unwind(X, varN)`, nada más contra HEAD salvo la numeración de locales.
- `ManualBytecodeGenerationTest.withoutDispatch` quita también `start` e `interruptTo`.
- `aStackResetThatDropsEveryFrameHandsTheRunTimeTheMethodThatGoesOn` además pide que sin interrupciones grabadas no haya `interruptTo` (rojo con la versión de dm-f12d3, que lo generaba siempre).

**Riesgos:**
- Un `LD SP` marcado que corre en el emulador (sitio reescrito) no entrega referencia y su continuación ya no es caso: el emulador sigue hasta código traducido. No se encontró en ningún juego.

**Pendientes:**
- Guarda para un `LD SP` marcado dentro de una región reescrita (su continuación tendría que volver a ser caso): se sacó por no tener test; hace falta un programa de la batería que la ponga en rojo.
- La partición de rutinas depende del orden de exploración (Turbo Esprit `A0A2`/`FFF4`): un `HashSet` distinto la mueve.

**Git Commit Message:**
```
feature: Call the start, interrupt handlers and stack resets directly

- A stack reset that drops every frame hands the run loop the method
  that enters where it goes on, called without an address lookup when
  no translated caller takes the unwinding
- The run time enters the start through start() and the recorded
  interrupt handlers through interruptTo(), which compare the paged
  address against the recorded ones and fall back to goOnFrom and jump;
  a class without them keeps the run time's defaults
- The start and the interrupt handlers no longer go into the run-time
  entries, so they stay cases of runTranslated only with another source
- The footprint records every interrupt handler, and a ROM handler is
  told apart by that record instead of by its address
- Fernflower gets classes newer than Java 8 as Java 8, so it rebuilds
  lambdas instead of writing source that does not compile
```
