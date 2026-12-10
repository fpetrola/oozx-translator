## Phase 8c-2 Complete: un `LD SP,nn` que la grabación vio subir el SP poco es un reinicio

La grabación marca como reinicio de pila todo `LD SP,nn` con operando inmediato que sube el SP menos de 200 bytes y no es parte de un guardar/reponer (regla C de `despacho-minimo/ld-sp-sin-marca.md`), sin pedir que las palabras que deja atrás sean retornos. Esos sitios entran por el mismo camino de 8c-A: POP virtual clave = valor en la rutina que los tiene y su aterrizaje como entrada del emulador. Emlyn 6E0E (`LD SP,DC61` + `JP 5F84`, vuelta al menú sobre retornos que el juego pisó con datos) queda marcado: los 5 marcos muertos por partida (`$6DDA $603C $6031 $5FEE $5F84`) dejan de acumularse y la pila de Java al llegar a 6E0E tiene 6 marcos en las tres partidas (antes 6, 11, 16). Los 12 juegos pasan con los mismos cuadros y JSW traduce. Cambian las clases de Emlyn (6E0E, lo esperado) y de Head over Heels (FF77, init que la investigación creía que no corría); Zynaps cambia por volver a grabar la huella, no por la regla.

**Files created/changed:**
- `routines/.../transformations/StackAnalyzer.java` (746 → 751, +5; techo 695, ya pasado antes: mismo hallazgo de cerco):
  - `recordedResets`, un `Set` nuevo en la línea de declaración de los otros conjuntos de hechos.
  - `visitingLd`, rama `distance < 200 && !repointing` (la de `droppingReturnAddresses`): si `collecting()`, el SP sube y el SP se carga del operando de la propia instrucción (`place == Space.next(pcValue, 1)`, lo que `placeOf` ya devuelve para `LD SP,nn`), anota el `pcValue`. +3 (llaves de la rama y el `if`). Se usó `place` en lugar de `source instanceof Memory16BitReference` porque el `instanceof` era un hallazgo nuevo de cerco (12 en vez de 11).
  - `learnFrom`: copia los reinicios grabados salvo los que tienen versiones de código (`codeVersions.isVersioned`): un `LD SP,nn` cuyo operando escribe el programa repone un SP guardado (+1).
  - `forgetLearned`: `recordedResets.clear()` (+1). Sin esto el conjunto pasaba de un test a otro en la batería (40 fallas en la primera corrida, ver abajo).
  - `beforeExecution` 170 → 174 (techo 158, ya pasado antes: mismo hallazgo).
- `routines/.../routines/RoutineManager.java` (867 → 867, 0; techo 867): `planEntries` concatena `stackAnalyzer.recordedResets` a los POP virtuales de `LD` que ya recorría 8c-A, en la misma línea. Javadoc: "a stack reset that drops frames" en vez de "drops returns", misma línea.
- `translator/src/test/.../RecordedProgramTests.java` (9605 → 9636): tres tests nuevos y un esperado.
- **Neto de código:** +5 (StackAnalyzer +5, RoutineManager 0). Estimado: +3 a +5. Nada en el generador.
- **Por qué un `Set` propio y no `recordedPops`:** `recordedPops` dice "este POP tomó datos, no un retorno" (su lectura en `visitingPop` lo usa para **no** tratarlo como retorno); un reinicio dice lo contrario (desenrollar); mezclar los dos haría que el mismo conjunto signifique dos cosas según el tipo de instrucción.
- **Reuso:** la rama `distance < 200 && !repointing` de `visitingLd` (la misma condición de `droppingReturnAddresses`, sin pedir retornos); `placeOf` para saber que el operando es inmediato; `codeVersions.isVersioned` para el operando escrito por el programa; todo el camino de 8c-A en `planEntries` (`externalEntries.add(addressAfter)` + `putIfAbsent(reset, reset)`), `throwAtVirtualPop` y la regla de 8a sin cambios.

**Tests created/changed** (`RecordedProgramTests`):
- Nuevo `aStackResetOverWordsTheGameOverwroteDropsTheFramesItLeavesBehind` (forma de Emlyn 6E0E): 8000 llama a 8020 (`INC C`, llama a 8040), 8040 llama a 8060, que escribe `0000` sobre los dos retornos (FEFA, FEFC), hace `LD SP,FEFE` y `JP 8020`, en cada vuelta. `framesOverStack = 3`. **Rojo en HEAD** (`07ae1ea`): `after $806C: 5 translated routines nested in Java for 1 words on the Z80 stack`. Verde con 8c-2.
- Nuevo `aStackPointerRaisedBetweenSavingAndRestoringItUnwindsNothing` (guarda): `LD (8050),SP; LD SP,FF00; LD SP,(8050); RET`; no hay `unwind(`. Verde en HEAD y con 8c-2 (`repointing` lo excluye).
- Nuevo `aStackPointerRestoredThroughTheOperandItWasSavedIntoUnwindsNothing` (forma de Emlyn 989B): `LD (8019),SP; PUSH HL; PUSH HL; …; LD SP,0000` con el operando en 8019, llamado dos veces; no hay `unwind(`. Verde en HEAD; **rojo con la regla sin el filtro de versiones** (`no translated routine at 8010`); verde con el filtro.
- Esperado que cambia: `discardingPushedDataByResettingTheStackPointerIsNotAReturn` (`PUSH HL; LD SP,FF00` en la rutina de entrada): rutinas `8000` → `8000 8007`. La regla C marca ese `LD SP` (sube 2 sobre datos empujados) y su aterrizaje pasa a ser entrada del emulador; el lockstep pasa y `nonLocalReturns` sigue vacío. Es el costo que anunciaba la investigación (+1 entrada por sitio sin marcos muertos).
- **Batería:** OK, 390 tests (387 + los tres nuevos).

**Lo que apareció al verificar:**
- **Emlyn 989B** (no estaba en la clasificación de la investigación): `LD (989C),SP` guarda el SP en el operando de un `LD SP,nn` posterior, que lo repone después de dibujar con `LD SP,HL` (998A). Sube poco, `saved` ya es falso (hubo un `LD SP,HL` en el medio) y la regla lo marcaba. La sonda sobre la huella de la grabación no lo lista, así que el hecho llega por `learnFromForks` (un fork que explora una rama no tomada) [I]; el filtro va en `learnFrom`, que comparten los dos caminos. Sin el filtro: Emlyn cortaba en el cuadro 8002 (`no translated routine at B2FE`, el emulador entraba por 989E). Es un guardar/reponer, así que se excluye: un operando escrito por el programa tiene versiones de código. Con el filtro, Turbo Esprit DD44 (reponer, también versionado) tampoco queda.
- **Fuga entre tests:** sin `clear()` en `forgetLearned` la batería dio 40 fallas que pasaban de a una; con el `clear()` queda solo el esperado de arriba.

**Verificación** (`runs/dm-f8c2` contra `runs/dm-f8c`, mismos scripts y `games.txt`; más `depth/emlyn-6e0e.txt`):
- **Lockstep por bytecode, iguales:** Emlyn 71451, Sir Fred 21576, Turbo Esprit 36888, Dynamite Dan 52879, Lords of Midnight 42451, Renegade 29994, Manic Miner 67812, Bruce Lee 31264, Head over Heels 174364, Renegade 128 111690, Zynaps 75680, Skool Daze 133033. JSW traduce (`ok=true`) y su clase es idéntica.
- **Reinicios que graba la regla en la huella** (antes del filtro, sonda `scratchpad/f8c2/probe/Resets.java` sobre la huella): Emlyn 6E0E; Turbo Esprit DD44 (reponer, versionado: el filtro lo saca); Renegade 840C, F28C; Bruce Lee DDA2; Head over Heels 70E6, FF77; Renegade 128 7C46, 8011; Skool Daze 6921; ninguno en Sir Fred, Dynamite Dan, Lords of Midnight, Manic Miner ni Zynaps. Todos salvo 6E0E y FF77 ya estaban marcados por la exploración. Lo que pudieran agregar los forks no se listó; las entradas de `runTranslated` de Emlyn solo suman 6E11 y las clases que no cambian descartan otros en los demás juegos.
- **Clases:** 9 de 12 idénticas byte a byte a `dm-f8c` (Sir Fred, Turbo Esprit, Dynamite Dan, Lords of Midnight, Renegade, Manic Miner, Bruce Lee, Renegade 128, Skool Daze; JSW también). Cambian 3:

| juego | causa | `unwind` | M3 | métodos | bytes de clase | método más grande |
|---|---|---|---|---|---|---|
| Emlyn | 6E0E marcado: entrada 6E11 | 12 → 13 | 110 → 111 | 1421 → 1422 | 548654 → 548567 | `$BA29` = 32230 (igual) |
| Head over Heels | FF77 (`LD SP,FFFF; JP 7030`) marcado: entrada FF7A | 33 → 34 | 199 → 200 | 499 → 500 | 431022 → 431098 | `$A12F` = 11526 |
| Zynaps | huella grabada de nuevo, no la regla | = 2 | = 43 | 386 → 385 | 295885 → 295827 | `$86CE` = 12157 |

  Atribución (`runs/dm-f8c2-headfp`: clases de HEAD con un directorio de huellas vacío): Zynaps con HEAD y huella nueva es idéntico a `dm-f8c2`, así que su cambio (`$85BA` deja de ser rutina aparte) viene de volver a grabar la huella (la clave incluye el código de `StackAnalyzer`), no de 8c-2. Emlyn, Head over Heels y Skool Daze con HEAD y huella nueva son idénticos a `dm-f8c`: sus cambios son de la regla.
- **M1/M2/M5, `switch`, irreducibles:** iguales en Emlyn y Head over Heels salvo lo de la tabla; sin `goto_w` en ningún juego (13 de 13). Sir Fred `$9F25` sigue en 28887.
- **M6, `depth.sh`:** Emlyn, mínimos por ventana **2, 1, 3, 3, 3, 3** (antes 2, 1, 8, 8, 13, 18); medias 2, 9, 10, 6, 11, 10 (antes 2, 9, 12, 11, 20, 22). El fondo de la pila de Java al final de cada ventana pasa de `… $5FEE < $5F84 < $6DDA < $603C < $6031 < $5FEE < $5F84 < $FD37` (crece de a 5) a `$5E2F < $5F89 < $5FEE < $5F84 < $6E11`, siempre igual. Sir Fred y Renegade idénticos a `dm-f8c`; Renegade en F28C idéntico (11 muestras).
- **M6, Emlyn en 6E0E** (`dm-f0-base/depth-check`, `-DstacksAt=28174 -DjavaStackFrom=0`): marcos de Java al llegar, 6, 6, 6 (antes 6, 11, 16): `[$6DDA, $603C, $6031, $5FEE, $5F84, $6E11]`; la primera vez el fondo es `$FD37`, después `$6E11` (la entrada del emulador después del reinicio). SP Java = SP Z80 = DC5D y las pilas iguales en los tres cuadros. Con la comparación de 8a tal como está mueren los 5; no hizo falta tocarla.
- **cerco:** `routines` 11 hallazgos, los mismos (StackAnalyzer 751 sobre 695 y `beforeExecution` 174 sobre 158 eran hallazgos de antes, ahora 5 y 4 líneas más largos). `bytecode` 1, el mismo. `translator` 1155, el mismo número. No se tocó `.cerco/sealed` (cerco reescribió los `digests`; no se commitean ni se revierten).

**Cambios fuera de la letra del plan:**
- El filtro de versiones (Emlyn 989B) y el `clear()` en `forgetLearned`: los dos son la condición "no es parte de un guardar/reponer" y la limpieza que ya tienen los demás hechos; ninguno es una segunda regla.
- Head over Heels FF77 queda marcado: la investigación lo daba como "no corre"; nuestra grabación lo ejecuta. Es un init sin marcos muertos; cuesta +1 entrada del emulador.

**Riesgos:**
- `recordedPops` tampoco se limpia en `forgetLearned`; no se tocó (fuera de alcance), pero tiene la misma fuga entre tests.
- Los forks también aportan reinicios (`learnFromForks` → `learnFrom`); la decisión decía "desde la grabación". Hoy el único que llegó por ahí (989B) es un reponer que el filtro saca. Si se quiere solo la grabación: sacar `recordedResets` de los forks en `learnFromForks` como ya se hace con `dynamicInvocation` (+1).
- Un `LD SP,nn` que repone un SP guardado sin escribir el operando ni con `LD (nn),SP` inmediatamente antes seguiría marcado. No se vio en los 12 juegos.

**Git Commit Message:**
```
feature: Take a recorded stack reset over overwritten words as a reset

- An LD SP,nn the recording saw raise the stack a little, outside a
  save and restore, unwinds the frames it leaves behind like a reset
  the exploration marked, even when the words it drops are no longer
  returns (Emlyn 6E0E goes back to its menu over data it wrote there)
- An LD SP,nn whose operand the program writes puts a saved stack
  back and is not a reset
- Forget those resets with the other learned facts
```
