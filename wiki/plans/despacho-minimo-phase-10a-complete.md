## Phase 10a Complete: `runTranslated` solo con lo que el tiempo de ejecución entra por dirección

`runTranslated` deja de juntar `externalEntries`, `dynamicInvocation` y todos los aterrizajes. Queda con: las entradas del tiempo de ejecución (`RoutineManager.runTimeEntries`), donde va el código que corre el emulador, los sucesores de código reescrito, lo que sigue a POP virtuales y retornos descartados, y los aterrizajes solo de las familias en las que el tiempo de ejecución entra o deja llamadas sin marco. Para que esto alcance hicieron falta tres hechos que antes tapaba la mezcla (A y B de la segunda vuelta):

- un RET que toma datos que empujó otra rutina (`dataConsumedBy`) es una entrada del tiempo de ejecución (Skool Daze 67BC, 6AD7);
- el arranque de toda traducción es una entrada del tiempo de ejecución, también en el camino de JSW;
- la grabación anota el destino de un RET hecho justo después de un `LD SP,registro` (Zynaps, regla Wally).

Los 12 juegos llegan a los mismos cuadros que `dm-f8c2`. M1 no sube en ningún juego y M3 baja en todos.

**Files created/changed:**
- `routines/.../routines/RoutineManager.java` (867 → 867, 0; techo 867).
  - `runTimeEntries` en la línea de `externalEntries`.
  - `caughtBy` se reemplaza por `enteredByTheRunTime(Collection)`, que anota en los dos conjuntos.
  - `planEntries`: van al tiempo de ejecución `shiftedReturns`, los reinicios con `LD` y los destinos de `dataConsumedBy` entre rutinas.
  - Los destinos de `stackSwitches` (arranques de corrutinas, `MiniZX.switchStack` → `run(pop())`) van solo a `runTimeEntries`. Ahí `runTimeEntries ⊄ externalEntries` a propósito: en `externalEntries` cambiarían los cortes de rutinas, que hasta 10a no las tenían; como casos hacen falta (sin ellos fallaba la batería en la primera corrida de 10a) porque el hilo nuevo entra por dirección. Un camino único de escritura costaría un parámetro o un segundo método, así que no se unificó.
- `routines/.../transformations/StackAnalyzer.java` (745 → 746, +1).
  - `stackLoadedTo`: el SP que dejó un `LD SP` desde un registro (`place == -1`). Los `LD SP,(nn)`, que reponen un SP guardado en memoria, quedan fuera porque `place != -1`.
  - En `visitingRet`, si `collecting()`, se conoce toda la pila (`knowsWholeStack`, como la rama hermana tras reinicio) y el RET lee justo ahí sin entrada conocida, se anota el destino real (`jumpingUsingRet`). Antes solo se anotaba tras un salto de más de 2000 bytes.
  - `knowsWholeStack` es falso solo en los forks (`exploreUntakenBranch`), cuyos `dynamicInvocation` se aprenden para sitios que la grabación no vio (`learnFromForks`). Sin la condición, un fork con pila inventada podía agregar destinos especulativos. La grabación la tiene siempre en verdadero, así que Zynaps conserva sus 6 destinos.
  - No se pide `!saved`. `saved` solo es verdadero justo después de `LD (nn),SP`, y entonces el `LD SP,registro` es "guardar el SP y apuntarlo a una tabla": el camino de `leaving` / `confirmSwitch`, que ya anota el mismo destino en `dynamicInvocation`. No se pudo armar un test que falle sin `!saved`: la batería da 394/0 con y sin él, y el destino anotado es el mismo. Por eso se sacó.
- `bytecode/.../helpers/BytecodeGenerationContext.java` (−2).
  - `enteredByAddress()` es el único dueño del conjunto de casos.
  - Sale `jumpedToByAddress()` con su campo.
- `bytecode/.../generators/StateBytecodeGenerator.java` (0): los métodos de entrada se filtran por `enteredByAddress()`, así que no quedan métodos muertos `$X() { setNextAddress(X); $padre(); }`.
- `bytecode/.../generators/RoutineBytecodeGenerator.java` (894 → 894, 0; techo 894): `entriesOf` de una parte toma `emulatedTargets` ∪ `dynamicInvocation` en lugar del conjunto viejo.
  - Esa unión queda en línea. Llevarla a `BytecodeGenerationContext`, junto a `jumpedToFromOutside`, costaba +3 líneas sin sacar ninguna.
  - Usar `jumpedToFromOutside(piece)` también para las partes cambia el significado (deja afuera los saltos desde la propia parte y agrega continuaciones de llamadas simuladas). Queda para cuando se mida.
- `translator/.../bytecode/RealCodeBytecodeCreationBase.java` (+1).
  - `stepUntilComplete(int)` público pasa a significar "el tiempo de ejecución entra acá": anota la entrada y explora.
  - La exploración interna (`dynamicInvocation`, copias, bancos) usa `explore(int)`, privado.
  - Así el arranque de JSW (`GameBytecodeCreationTests.translateWilly`) y el de `RemoteZ80Translator` quedan como entradas sin tocar esos llamadores.
  - El bucle de sitios no explorados queda en `.forEach(this::stepUntilComplete)`.
- `translator/src/test/.../RecordedProgramTests.java` (9605 → 9639) y `RoutinesTests.java` (−5): los tests nuevos y los esperados de abajo.
- **Neto de código:** +42 −42 = **0**. `RoutineManager` y `RoutineBytecodeGenerator` no crecen. La regla Wally cuesta +1 (un `if` de una línea más el campo en una declaración existente).
- **Reuso:**
  - Wally usa `jumpingUsingRet`, la rama que ya anota destinos de RET tras reinicio, y `placeOf` de `visitingLd` para distinguir "apuntar el SP desde un registro" de "reponerlo desde memoria".
  - El dueño existente de `dataConsumedBy` en `planEntries` (misma línea, otro destino).
  - `landingsOf` y `topParent` para las familias que entra el tiempo de ejecución.
  - `stepUntilComplete` como único punto de arranque.

**Tests created/changed:**
- Rojo en f1aef95, verde con 10a:
  - `aComputedJumpWithTwoRecordedTargetsReachesBothOnSiteAndNeitherIsDispatchedByAddress`
  - `aLandingItsCallersFrameCatchesIsNotDispatchedByAddress`
  - `anEntryIntoACopyOfRewrittenCodeIsNotDispatchedByAddress`
- Nuevo `aRetThatPopsATableTheStackWasPointedAtTakesTheTargetsItWasSeenTaking` (forma de Zynaps 8796).
  - Programa: `LD SP,IY; RET` entra en una tabla. Cada segmento termina en `POP HL; LD SP,HL; RET`, y el RET de 8023 corre dos veces, a 8020 y a 8030.
  - **Rojo con 10a antes de B**: `dynamicInvocation.get(8023)` daba `[]`, y 8020/8030 llegaban solo como casos de `runTranslated` (`RT 8020/8030 from=externalEntries`). Verde con la regla. El test también afirma, con `dispatchByAddress`, que `$8020()` y `$8030()` no están en `runTranslated`.
- Esperados:
  - Desaparecen los métodos de entrada muertos (8108, 8200, 8310, 8400, 8130, 7 en `RoutinesTests`).
  - Vuelven 8300 / 8310 / 8130 en los cuatro tests de bucles con datos entre miembros (`aLoopWhoseMembers…`, `aMemberThatLeaves…`, `aRetOfTheLoop…`, `aDispatchingRetOfALoop…`), porque A pone los destinos de `dataConsumedBy` como entradas del tiempo de ejecución.
  - `renegade128At9701…` no cambia: el `LD SP,(97AB)` repone un SP guardado en memoria y `place != -1` lo excluye. Con la primera versión, sin condición sobre `place`, cambiaba a despacho con `jump(var)`.
- **Batería:** OK, 394 tests.

**M1 de Skool Daze (96 → 95 en dm-f10a):**
- La entrada que faltaba era `ENTRY 7DEA 721A cause=2,4`: el retorno de `CALL 61B0` en 7217, aterrizaje de un retorno no local dentro de la familia 7DEA, que además empieza la parte `721A`.
- En dm-f10a el marco de `$7DEA` lo sigue atrapando en el sitio (`ownAddress == 721A → $721A()`, bytecode 10020–10030). El `isNextPC(721A)` de la cabeza solo servía al caso 721A de `runTranslated`, que la sonda nunca vio entrar.
- La baja era correcta: no se escribió test rojo, porque no había entrada perdida que reponer. Se dejó `entriesOf` como estaba.
- Con A, 67BC/6AD7 hacen que el tiempo de ejecución entre en esa familia. Sus aterrizajes vuelven a ser casos y M1 vuelve a 96.

**JSW:**
- Su camino (`stepUntilComplete(34463)` + `generateAndDecompile`) no pasa por `exploreRecording`, que era el único que anotaba el arranque. Arreglado en el dueño (`RealCodeBytecodeCreationBase.stepUntilComplete`).
- `runTranslated` de JSW: 34463 (arranque), 34687 (POP virtual) y los 4 aterrizajes de la familia que entra. M3 8 → 6.
- El vector de interrupción de JSW es 0038 (ROM, IM 1). Este camino no traduce ROM, así que no es caso.

**Regla Wally (B), de los datos:**
- La grabación anota destinos por PC del RET (`dynamicInvocation`), pero solo cuando el RET lee una entrada de pila que conoce, o tras un `LD SP` que mueve el SP más de 2000 bytes.
- En Zynaps, los segmentos de sprite (`POP HL; LD SP,HL; RET` en 8796, 87DF, 8818, 8841) mueven el SP pocos bytes dentro de una tabla de datos, y no hay `PUSH` que la llene (`pushedValues` no tiene 8797 en ningún sitio).
- La grabación veía el salto y no lo anotaba (`returningToUnknownAddress`). Quedaban solo los 85E7 de la vez que la tabla terminaba lejos.
- Por eso "los retornos empujados en la ranura" no aplica: no hay empuje. Tampoco hace falta una unión por código.
- La regla es: durante la grabación, un RET que lee justo donde un `LD SP,registro` dejó el SP anota el destino que tomó. Un solo dueño: `StackAnalyzer.visitingRet`.
- Resultado en la traducción: 8796, 87DF, 8818 y 8841 tienen los 6 destinos (8845 solo 85E7, que es lo que hace).
- Sonda de entradas (`checkb`) sobre Zynaps:

| | entradas por `jump(var)` (camino c) | otras entradas |
|---|---|---|
| dm-f8c2 | 571959 (873E 359274, 8797 52771, 87E0 59818, 8819 88253, 8842 11843), todas desde `$86CE` | FDFD a 39190, 8D72 start 13, A9E4 start 1, 858E/85BA/AFB6/B203 e 1 |
| dm-f10a-b | **0** | iguales |

**Verificación** (`runs/dm-f10a-b` contra `runs/dm-f8c2`, mismos scripts y `games.txt`):

| juego | último cuadro | M1 | M2 | M3 | M5 jump/goOnFrom/codeHash | métodos | bytes |
|---|---|---|---|---|---|---|---|
| Emlyn | 71451 = | 57 = | 0 = | 111 → 27 | 26/2/50 = | 1422 → 1380 | 548567 → 544892 |
| Sir Fred | 21576 = | 52 = | 1 = | 132 → 106 | 6/45/36 = | 980 → 968 | 556379 → 555397 |
| Turbo Esprit | 36888 = | 52 = | 0 = | 127 → 95 | 3/57/51 = | 719 → 698 | 599677 → 598071 |
| Dynamite Dan | 52879 = | 4 = | 0 = | 27 → 4 | 4/4/2 = | 159 → 155 | 219253 → 218688 |
| Lords of Midnight | 42451 = | 3 = | 0 = | 9 → 6 | 2/6/0 = | 262 → 261 | 326223 → 326112 |
| Renegade | 29994 = | 41 = | 0 = | 77 → 54 | 9/22/10 = | 175 → 166 | 254944 → 254115 |
| Manic Miner | 67812 = | 20 = | 0 = | 33 → 18 | 0/0/0 = | 65 → 62 | 119297 → 118904 |
| Bruce Lee | 31264 = | 4 = | 0 = | 28 → 6 | 3/1/1 = | 122 → 121 | 197482 → 197106 |
| Head over Heels | 174364 = | 25 = | 0 = | 200 → 53 | 45/64/8 = | 500 → 491 | 431098 → 428419 |
| Renegade 128 | 111690 = | 66 = | 5 = | 141 → 114 | 15/158/8 = | 501 → 494 | 389727 → 388920 |
| Zynaps | 75680 = | 15 = | 0 = | 43 → 22 | 18/16/16 = | 385 → 380 | 295827 → 295014 |
| Skool Daze | 133033 = | 96 = | 1 = | 153 → 116 | 59/7/7 = | 564 → 552 | 365287 → 364080 |
| JSW | traduce (`ok=true`) | 5 = | 0 = | 8 → 6 | 0/0/0 = | 39 → 38 | 125791 → 125704 |

- Contra dm-f10a (10a sin A/B), M3 sube donde A devuelve destinos de `dataConsumedBy`: Sir Fred 79 → 106, Skool Daze 28 → 116, Head over Heels 48 → 53, Renegade 128 112 → 114, Lords of Midnight 5 → 6, Emlyn 26 → 27, Zynaps 21 → 22. JSW 0 → 6. Es el costo de la regla conservadora de A, que da por entradas del tiempo de ejecución todos los destinos de `dataConsumedBy` entre rutinas.
- **M6 (`depth.sh`):** dm-f10a-b y dm-f10a tienen las líneas `DEPTH` idénticas a dm-f8c2 en Sir Fred (máx. 27, media 10), Emlyn (18, 10) y Renegade (16, 3). Las pilas finales también son iguales.
- **`runs/dm-f10a-c`** (la regla Wally con `knowsWholeStack` y sin `!saved`): los 12 juegos llegan a los mismos cuadros. Las 12 clases y la de JSW son idénticas byte a byte a dm-f10a-b, así que M1/M2/M3/M5 y M6 son los de la tabla. Zynaps conserva los 6 destinos en 8796, 87DF, 8818 y 8841.
- **cerco:** `routines` 11, `bytecode` 1, `translator` 1155, los números de la línea base. No se tocó `.cerco/sealed` (cerco reescribe los `digests` solo; no se commitean ni se revierten).

**Cambios fuera de la letra del plan:**
- La regla Wally no es "cada `jump(var)` recibe todos los destinos que la grabación conoce" (unión por código), sino "la grabación anota lo que ve". Los datos de Zynaps no tienen otra fuente: los destinos de 8796 no estaban en ningún hecho.
- `stepUntilComplete(int)` cambia de significado (entrada del tiempo de ejecución + exploración); la exploración interna pasa a `explore(int)`.
- M1 de Skool Daze no se "repuso" con un cambio en `entriesOf`: la baja era correcta y volvió sola por A.

**Notas para 10b:**
- Las entradas de copias en bancos siguen siendo entradas del tiempo de ejecución (`translateBankedCode`): `pagedCopy` llega a ellas por dirección.
- Casos = métodos ∩ `enteredByAddress()`. Qué direcciones tienen método lo sigue decidiendo la mezcla de `StateBytecodeGenerator` l.143 (`externalEntries`, `dispatchedEntries`, `emulatedTargets`). Una dirección que el tiempo de ejecución entra y no tiene método no es caso. En los 12 juegos no pasó (mismos cuadros), pero hay que medirlo en 10b.

**Riesgos:**
- La regla Wally anota destinos de RET tras `LD SP,registro` en todos los juegos. En los 12 no cambió ningún cuadro, pero un juego que repone un SP guardado a través de un registro (`LD HL,(nn); LD SP,HL; RET`) tendría un sitio de despacho de más (código más grande, no incorrecto).
- A es conservadora: todos los destinos de `dataConsumedBy` entre rutinas son casos, aunque un marco los atrape (Sir Fred +27 sobre dm-f10a). Afinarla es trabajo de 10b, con la sonda.
- `GameBytecodeCreationTests.exploreGame` llama `stepUntilComplete` para direcciones que la grabación alcanza, y ahora serían entradas del tiempo de ejecución. Ese camino no tiene llamadores en la batería ni en los juegos.

**Git Commit Message:**
```
feature: Dispatch by address only where the run time enters

- runTranslated keeps the run time's own entries, where emulated code
  goes, rewritten code's successors, what follows virtual pops and
  dropped returns, and the landings of the routines the run time
  enters; on-site dispatch and catching frames take the rest
- The start of every translation is a run-time entry, so are the
  targets of RETs that take data another routine pushed
- The recording keeps where a RET went right after LD SP loaded the
  stack pointer from a register over a stack it knows whole, so each
  sprite segment's RET reaches every segment on site
```
