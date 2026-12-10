## Phase 10b Complete: el código mutante sigue en el sitio

Cuando el emulador corre una instrucción mutante (`executeMutantCode`) y no termina en la instrucción siguiente, el sitio compara la dirección a la que llegó con todas las continuaciones conocidas de la instrucción. Esas continuaciones son el destino fijo de la instrucción explorada y los de todas sus versiones grabadas, sin los `CALL`. Si coincide con alguna, sigue ahí mismo, con la etiqueta, la parte o la rutina que corresponda. Si no coincide, usa `goOnFrom` como respaldo. Esas direcciones ya no hacen falta en `runTranslated`: ahí quedan solo los destinos de `CALL` mutante, que el tiempo de ejecución sigue alcanzando por dirección adentro de `executeMutantCode`.

**M3 esperado y medido** (base dm-f10a-c; el esperado sale de cruzar los casos de dm-f10a-c con las marcas `S-jump`/`E-jump` de la medición):

| juego | dm-f10a-c | esperado | dm-f10b |
|---|---|---|---|
| Sir Fred | 106 | 84 | **84** |
| Turbo Esprit | 95 | 77 | **77** (FFF4 en el sitio) |
| Emlyn | 27 | 27 | **27** |
| Renegade | 54 | 27 | **26** |
| Manic Miner | 18 | 18 | **18** |
| Skool Daze | 116 | 116 | **116** |
| Head over Heels | 53 | – | **33** |
| Renegade 128 | 114 | – | **79** |
| Zynaps | 22 | – | **20** |

**Files created/changed:**
- `bytecode/.../generators/RoutineBytecodeGenerator.java` (894 → 888, −6; techo 894).
  - `executeMutantCode`: el `leave` pasa de "comparar con el destino de la instrucción explorada si tiene etiqueta, si no `goOnFrom`" a una sola línea, `goOnAt(executedUpTo, goesOnAt(address, routine, stackAnalyzer(), false) − next, -1, true, "goOnFrom")`.
  - `goOnAt(Variable, targets, site, alone)` recibe el respaldo como parámetro (`"jump"` o `"goOnFrom"`). No es un tercer despacho.
  - Sale el `instanceof Call` del método. cerco lo cuenta como resuelto.
- `bytecode/.../helpers/BytecodeGenerationContext.java` (0).
  - `emulatedSites()` sale de `emulatedTargets()`, que queda en 3 líneas.
  - `enteredByAddress()` deja de sumar `emulatedTargets()` y `codeVersions.successors()`. En su lugar suma, por sitio emulado, `goesOnAt(…, true) \ goesOnAt(…, false)`: lo que se alcanza solo llamando.
- `translator/src/test/.../RecordedProgramTests.java` (+10): un test nuevo.
- **Neto de código:** +14 −20 = **−6**. `RoutineManager` 867 sin cambios.
- **Reuso:**
  - `RoutineManager.goesOnAt(address, routine, stackAnalyzer, withCalls)` es el dueño de "a dónde sigue una instrucción, también en sus versiones grabadas". Ya lee `CodeVersions.instructionVersions` y ya separa los `CALL` con `withCalls`. No se agregó nada a `CodeVersions`.
  - `goOnAt` / `tailJump` deciden cómo seguir en un destino: etiqueta, parte, salida de la parte, desenrollar, miembro de salto o `jumpInto`.

**Tests created/changed:**
- Nuevo `aJumpWhoseRecordedVersionsGoToTwoTargetsReachesBothOnSiteAndNeitherIsDispatchedByAddress`.
  - Programa: `JP C,nn` cuyo operando se reescribe dos veces (8020 y 8023), forma de Equinox CEC1.
  - **Rojo en b5a7376**: `RT 8020`, `RT 8023` en el `switch`. Verde con 10b. BC = 0x0102.
- `aPatchedJumpToTheNextAddressGoesOnInTheRoutineThere` (8003) deja de ser caso, como preveía la medición.
- Sin cambios de esperados. Una primera versión sin filtrar `next` cambiaba tres esperados con una comparación muerta (`if (var != 2)` dentro de `if (var != 2)`); con el filtro el código queda igual.
- **Batería:** OK, 395 tests.

**Verificación** (`runs/dm-f10b` contra `runs/dm-f10a-c`, mismos scripts y `games.txt`):

| juego | último cuadro | M1 | M2 | M3 | M5 | métodos | bytes |
|---|---|---|---|---|---|---|---|
| Emlyn | 71451 = | 57 = | 0 = | 27 = | 26/2/50 = | 1380 = | 544892 = |
| Sir Fred | 21576 = | 52 → 51 | 1 → 0 | 106 → 84 | 6/45/36 = | 968 → 963 | 555397 → 556119 |
| Turbo Esprit | 36888 = | 52 = | 0 = | 95 → 77 | 3/57/51 = | 698 → 692 | 598071 → 597662 |
| Dynamite Dan | 52879 = | 4 = | 0 = | 4 = | 4/4/2 = | 155 = | 218688 → 218705 |
| Lords of Midnight | 42451 = | 3 = | 0 = | 6 = | 2/6/0 = | 261 = | 326112 = |
| Renegade | 29994 = | 41 = | 0 = | 54 → 26 | 9/22/10 = | 166 → 141 | 254115 → 252480 |
| Manic Miner | 67812 = | 20 = | 0 = | 18 = | 0/0/0 = | 62 = | 118904 = |
| Bruce Lee | 31264 = | 4 = | 0 = | 6 = | 3/1/1 = | 121 = | 197106 = |
| Head over Heels | 174364 = | 25 = | 0 = | 53 → 33 | 45/64/8 = | 491 → 485 | 428419 → 427992 |
| Renegade 128 | 111690 = | 66 = | 5 = | 114 → 79 | 15/158/8 = | 494 → 463 | 388920 → 386925 |
| Zynaps | 75680 = | 15 = | 0 = | 22 → 20 | 18/16/16 = | 380 = | 295014 → 295095 |
| Skool Daze | 133033 = | 96 = | 1 = | 116 = | 59/7/7 = | 552 = | 364080 = |
| JSW | traduce (`ok=true`) | 5 = | 0 = | 6 = | 0/0/0 = | 38 = | 125704 = |

- M1 de Sir Fred baja en 1: `ENTRY 9F25 6017` era el despacho del caso 6017 (destino de un salto mutante, `RT 6017 from=emulatedTargets`). Ahora el sitio lo alcanza adentro de `$9F25`.
- **M6 (`depth.sh`):** las líneas `DEPTH` son idénticas a dm-f8c2 / dm-f10a-c en Sir Fred (máx. 27, media 10), Emlyn (18, 10) y Renegade (16, 3), con las mismas pilas finales.
- **Degradación silenciosa** (sonda `checkb`, solo medición; entradas por `goOnFrom` y pasos emulados adentro de `goOnFrom`, que son los `MISS` de `runTranslated` en ese bucle):

| juego | dm-f10a-c | dm-f10b |
|---|---|---|
| Sir Fred | `goOnFrom` 0, pasos emulados 0, `jump(var)` 12 | igual |
| Turbo Esprit | `goOnFrom` 487 (`FFF4` desde `$FFFF`, 0 pasos emulados) | **0**: FFF4 en el sitio |

  Fuera de eso, los archivos de la sonda son idénticos antes y después.
- **cerco:** `routines` 11, `bytecode` 1 (1 resuelto: el `instanceof Call` de `executeMutantCode`), `translator` 1155. No se tocó `.cerco/sealed`.

**`enteredByAddress \ casos`** (casos = métodos ∩ `enteredByAddress`; reporte temporal `RTMISSING` en la clase de la corrida, no está en el código):

| juego | sin caso | con rutina | de dónde |
|---|---|---|---|
| Sir Fred | 21 | 11 | `virtualPop` 11, `landingsOf` 10 |
| JSW | 11 | 5 | `landingsOf` 6, `virtualPop` 6 |
| Head over Heels | 7 | 1 | `emulatedTargets` 5 (`CALL`), `landingsOf` 1, sin fuente 1 |
| Renegade 128 | 7 | 3 | `virtualPop` 3, `emulatedTargets` 2, `landingsOf` 1, sin fuente 1 |
| Manic Miner | 5 | 2 | `landingsOf` 3, `virtualPop` 3 |
| Emlyn | 4 | 4 | `virtualPop` 4 |
| Skool Daze | 4 | 2 | `landingsOf` 2, `virtualPop` 2 |
| Dynamite Dan | 3 | 2 | `virtualPop` 3 |
| Lords of Midnight | 2 | 1 | `landingsOf` 1, `virtualPop` 1 |
| Turbo Esprit | 2 | 0 | `emulatedTargets` 1, sin fuente 1 |
| Renegade | 1 | 0 | `emulatedTargets` 1 |
| Bruce Lee, Zynaps | 0 | 0 | |

- "sin fuente" (Turbo 0020, Head over Heels 7EC9, Renegade 128 1DFE, todas sin rutina) son destinos que no figuran en ninguna de las listas de `from=`: los trae el destino de `CALL` (o de llamada simulada) que agrega 10b, o `stackSwitches`, que va solo a `runTimeEntries`. No se separó cuál.
- Las que no tienen rutina son direcciones sin código traducido (ROM o código no explorado): ahí `goOnFrom` / `untranslated` es lo correcto.
- Las que tienen rutina (31 en total) son direcciones adentro de una rutina sin método propio. Si el tiempo de ejecución entrara, `runTranslated` devolvería falso y se emularía. En la sonda no pasa en Sir Fred ni en Turbo (0 `MISS`), y los 12 juegos llegan al final. La causa es la mezcla de `StateBytecodeGenerator` l.143 (`externalEntries ∪ dispatchedEntries ∪ emulatedTargets`, filtrada por `enteredByAddress`), que decide qué direcciones tienen método. No incluye los POP virtuales ni los aterrizajes.
- **Propuesta (no implementada):** el dueño único es `enteredByAddress()`. En l.143, recorrer `enteredByAddress()` en lugar de la mezcla, y crear el método de entrada para toda dirección con rutina. Es una línea más corta y deja casos = `enteredByAddress` ∩ código traducido. Riesgo: +31 casos que hoy están muertos (M3 sube); a medir antes.

**Cambios fuera de la letra del plan:**
- Los datos no salen de un método nuevo de `CodeVersions`. Salen de `RoutineManager.goesOnAt`, que ya es el dueño de "a dónde sigue una instrucción con sus versiones" y ya excluye los `CALL`. Agregar `CodeVersions.successorsOf` habría duplicado ese recorrido.
- También quedan en el sitio los destinos de la instrucción explorada sin etiqueta: antes iban siempre a `goOnFrom`. Así salen Sir Fred 6017 y Renegade 97B2…

**Riesgos:**
- `goOnAt` con `alone = true` sigue en un destino de otra rutina con `tailJump` (como un `JP` común: `jumpInto` y volver). Antes ese camino pasaba por `goOnFrom` → `runTranslated`, que entraba por el método del dueño con la misma dirección. Si un destino necesitara desenrollar distinto, se vería en el lockstep; en los 12 juegos no pasó.
- En un sitio emulado, `goesOnAt(…, false)` trae también los destinos grabados de un `RET` o de un `JP (rr)` (`getInvocationsSet`) y las copias de una región reescrita (`codeVariantsAt`). Todos siguen ahora con `tailJump` en el sitio, no por `goOnFrom` → `runTranslated`.
- Movimientos en las clases que no son M3 (dm-f10b contra dm-f10a-c): en Zynaps el método irreducible pasa de `$85AD` a `$85BA` (talones 8/2 → 7/3). Los chequeos de desenrollado suben: Zynaps 190 → 192, Turbo Esprit 655 → 660, Renegade 227 → 228. Son las salidas nuevas por `tailJump` en sitios emulados.
- Un destino de versión no grabada sigue yendo por `goOnFrom`. Si fuera código traducido que ya no es caso, `goOnFrom` lo emularía en silencio (más lento, no incorrecto). En Sir Fred y Turbo: 0 pasos emulados.

**Ajuste posterior (revisión):**
- El sitio emulado pasa su dirección a `goOnAt`, y `goOnAt(int, site, alone)` la pasa a `tailJump`. La salida se comporta como un `JP` traducido en esa dirección: `mine.exit(address, site)`, `takesTheReturnOfACallIn` y `leaveWithOwnData(site)`. `leaveWithOwnData` pasa -1, como hacía de hecho antes (`goOnAt(int)` no usaba `site`), para no volver a sí mismo.
- `enteredByAddress()` toma, por sitio, los destinos de `CALL` de la instrucción explorada y de sus versiones (un visitante con `visitingCall`), en lugar de `goesOnAt(true) \ goesOnAt(false)`. Un destino de `CALL` que es también destino de un `JP` en otra versión ya no se pierde.
- Test nuevo `aMutantJumpRunByTheEmulatorGoesOnAtAnotherRoutineOnSite`: contenido explorado `JP 8030` en un sitio mutante. El código generado pasa por `executeMutantCode` → `if (var == 0x8030) { $8030(); return; }` → `goOnFrom`. Es una guarda: verde también en 671adc7.
- `runs/dm-f10b-b`: los 12 juegos llegan a los mismos cuadros, y M1/M2/M3/M5 son iguales a dm-f10b. Solo cambia la clase de Head over Heels: `$7321` (+59 bytes de método, +78 de clase), porque su sitio emulado ahora toma los datos que la rutina dejó para otros (`peek`/`pop` contra 72D5…72F2) como lo haría el `JP`. Las otras 11 clases y JSW son idénticas.

**Git Commit Message:**
```
feature: Go on at the recorded continuations of mutant code on site

- When the emulator runs a rewritten instruction and leaves it, the
  site compares where it got with the fixed targets of the explored
  instruction and of every recorded version, and goes on there itself
  as a jump would; goOnFrom stays as the fallback
- runTranslated keeps only what mutant calls reach, since the jumps
  are taken on site
- goOnAt takes its fallback as a parameter
```
