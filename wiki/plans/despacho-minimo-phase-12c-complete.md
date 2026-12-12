## Phase 12c Complete: un sitio mutante que corrió con un solo contenido lo toma como versión

Un sitio que la exploración marca mutante (un `LD` que la grabación no corrió escribe en él, o se solapa con otra instrucción grabada con otros bytes) y que la grabación corrió siempre con el mismo contenido pasa a tener ese contenido como versión: corre traducido en el lugar (`codeHash` == versión) y el emulador queda de respaldo, como los sitios que ya tenían versiones.

- **Por qué no tenían versión.** Una versión nace en la grabación de dos maneras: el sitio corrió con dos contenidos (`recordVersion`), o un byte suyo es destino de un `LD (nn)` que la grabación corrió (`CodeVersions.patched`, que guarda el contenido ejecutado como versión). Lo que la exploración descubre después (`SymbolicExecutionAdapter.findMutantCode`: escrituras de caminos que la grabación no corrió y destinos fijos de `LD` no grabados) solo llegaba a `mutant()`, y `runsInTheEmulator` mandaba el sitio entero al emulador.
- **Regla (12c).** Al terminar la exploración de la grabación, `exploreRecording` pasa `mutant()` por la misma regla `patched` (toda instrucción grabada que pisa un byte que puede cambiar toma su contenido como versión) y vuelve a clasificar con `decodeWith`. Va antes de traducir bancos, regiones reescritas y la ROM, así que esas exploraciones ven las regiones ya cerradas. No hay conjunto ni rama nueva: el generador, `enteredByAddress` (12b: el `CALL` de un sitio con versiones no es entrada) y `callSitesByTarget` ya tratan una versión como cualquier otra.
- Una sola versión no necesita caso especial: el `switch` de `codeHash` queda con un caso y el respaldo.
- **Guarda de regiones (revisión).** `decodeWith` agrupa las direcciones con versiones mientras se tocan (`address > end` corta), así que una versión nueva dentro de una región de bloque o pegada a ella (empieza en su fin o termina en su comienzo) la agrandaría, y `blockContents` descartaría todos sus contenidos grabados (ya no abarcan la región). Esas instrucciones quedan fuera del paso `patched` (siguen en el emulador como antes de 12c). En los juegos no pasa (regiones iguales en dm-f12c); el test lo construye.
- **Respaldo de un `CALL` (revisión).** El riesgo de 12b se confirmó con un test: un contenido no grabado con `CALL` a un destino que 12b sacó de `runTranslated` terminaba en `untranslated` (`no translated routine at 8030`). Ahora la rama `CALL` de `SpectrumApplication.executeMutantCode` sigue con `goOnFrom(destino)` en lugar de `jump`: prueba `runTranslated` y, si no hay caso, corre en el emulador hasta código traducido o un `RET` (lo mismo que ya hacía para los saltos).
- **`isVersioned` y el plan de retornos.** Un sitio que ahora tiene versión cuenta como reescrito en `RoutineManager`: `planPoppedReturns` (l. ~203: un `CALL` con versiones cuyo retorno toma un `POP` hace a ese `POP` virtual y le pone punto de retorno), `leavesJavaFrames` (l. ~194: un `RET` que abandona un `CALL` con versiones deja marcos de Java) y la elección de punto de retorno de los `RET` que abandonan (l. ~180). En los 13 juegos no cambió nada de esto (rutinas y clases iguales salvo los siete sitios), pero es un efecto del cambio.
- **JP/JR con el operando mutante.** `kindOf` clasifica una instrucción de salto como `INSTRUCTION` aunque solo cambie el operando, así que un `JP nn`/`JR` cuyo operando escribe el programa (Renegade `BFBF`, test `aPatchedJumpToTheNextAddressGoesOnInTheRoutineThere`) ahora salta en el lugar al destino grabado; otro destino lo corre el emulador y sigue por los destinos explorados o `goOnFrom`. Para las demás instrucciones con solo operandos escritos nada cambia: una versión de operando (`OPERAND`) no entra en `instructionVersions` y el operando ya se leía de memoria.

**Verificación** (`runs/dm-f12c` contra `runs/dm-f12b2`, mismos scripts y `games.txt`; Bomb Jack solo traducción):

| juego | último cuadro | M1 | M2 (`runTranslated` / todos los `setNextAddress`) | M3 | M5 jump/goOnFrom/codeHash | métodos | bytes |
|---|---|---|---|---|---|---|---|
| Emlyn | 71451 = | 25 = | 0 / 25 = | 27 = | 26/2/50 = | 1371 = | 544697 = |
| Sir Fred | 21576 = | 42 = | 0 / 48 = | 64 → **63** | 6/45/36 → 6/45/**38** | 963 = | 554510 → 554709 |
| Turbo Esprit | 36888 = | 30 = | 0 / 55 = | 45 = | 3/57/51 = | 689 = | 596426 = |
| Dynamite Dan | 52879 = | 1 = | 0 / 2 = | 4 = | 4/4/2 = | 155 = | 218612 = |
| Lords of Midnight | 42451 = | 3 = | 0 / 3 = | 6 = | 2/6/0 = | 261 = | 326112 = |
| Renegade | 29994 = | 12 = | 0 / 16 = | 14 = | 9/22/10 = | 139 = | 250134 = |
| Manic Miner | 67812 = | 17 = | 0 / 17 = | 18 = | 0/0/0 = | 62 = | 118811 = |
| Bruce Lee | 31264 = | 4 = | 0 / 4 = | 6 = | 3/1/1 = | 121 = | 197106 = |
| Head over Heels | 174364 = | 14 = | 0 / 24 = | 26 = | 45/64/8 → 45/64/**13** | 484 = | 427422 → 427606 |
| Renegade 128 | 111690 = | 30 = | 5 / 50 = | 62 = | 15/150/8 = | 460 = | 384335 = |
| Zynaps | 75680 = | 8 = | 0 / 9 = | 20 = | 18/16/16 = | 380 = | 295412 = |
| Skool Daze | 133033 = | 88 = | 1 / 112 = | 116 = | 59/7/7 = | 552 = | 363954 = |
| JSW | traduce (`ok=true`) | 4 = | 0 / 4 = | 6 = | 0/0/0 = | 38 = | 125680 = |
| Bomb Jack (sin lockstep) | traduce (`ok=true`) | 19 = | 0 / 30 = | 11 = | 11/16/16 = | 181 = | 307685 = |

- Los 12 juegos llegan al final de la grabación en los mismos cuadros que dm-f12b2. M1 no cambia en ninguno.
- **Clases:** idénticas byte a byte a dm-f12b2 en 10 de los 12 juegos, en JSW y en Bomb Jack; cambian solo Sir Fred y Head over Heels. Los tramos de las rutinas (`{inicio:fin}` del reporte) y las regiones reescritas (`REGION`) son los mismos en los 12: `decodeWith` no movió ninguna región.
- **Sitios mutantes sin versión** (`dm-f11-measure/tools/p5sites.py` sobre el `javap`): Sir Fred 15 → 13 (salen `7045` y `706B`), HoH 56 → 51 (salen `FFFF`, `FFF4`, `960F`, `75A3` y `715E`): exactamente los siete de la fase 11. Los que quedan no corren en la grabación.
- **Emulador en la ejecución** (sonda aparte: `SpectrumApplication` con un contador por dirección en `executeMutantCode`, adelante en el classpath del lockstep; no se commitea): HoH en dm-f12b2 entra 503.458 veces (`FFF4` y `FFFF` 174.326 cada una, `75A3` 87.324, `960F` 39.484, `715E` 27.998); en dm-f12c, **0**. Sir Fred 24 (`7045` y `706B`, 12 cada una) → **0**. Mismos cuadros finales e instrucciones (HoH 1.371.649.844, Sir Fred 183.160.174).
- **rt-diff:** solo sale Sir Fred `7325` (64 → 63); ningún caso entra en ningún juego.
- **M6 (`depth.sh`):** Sir Fred, Emlyn y Renegade idénticas a dm-f12b2; `renegade-f28c.txt` y `emlyn-6e0e.txt` idénticos.
- **cerco:** `routines` 11, `bytecode` 1, `translator` 1155, los números de la línea base. cerco reescribió `.cerco/sealed` solo; no se tocó.
- **Batería:** OK, 399 tests.

**Verificación después de la revisión** (guarda de regiones + `goOnFrom` en el respaldo del `CALL`; `runs/dm-f12c2`, solo traducción, contra las clases de `runs/dm-f12c`):
- **Batería** con el reactor entero (`mvn -o test -pl translator -am -Dtest=RecordedProgramTests,RoutinesTests,CodeVersionsTest,SpectrumApplicationTest`): 405 corridos, 0 fallas, 3 salteados.
- **cerco:** `translator` 1155, `routines` 11, `bytecode` 1, la línea base.
- **Clases:** 11 de los 12 juegos dan clases idénticas byte a byte a dm-f12c. Zynaps dio 295400 bytes en vez de 295412: se juntaron `{85AD:85B1}` y `{85B2:85C9}` (`85B1` es un `EI`). No es el cambio: Zynaps no tiene regiones de bloque, y vuelto a traducir con las mismas clases dio la clase idéntica a dm-f12c (y lo mismo sin la guarda). Es un corte no determinista ya existente; la clase rara también pasa el lockstep (cuadro 75680, `rzx finished`). `goOnFrom` es del tiempo de ejecución y no cambia el código generado, así que el lockstep de dm-f12c vale para las otras 11.
- **Batman The Movie:** no traduce, igual que sin 12c. En `dm-b-close` fallaba con un NPE en `RoutineManager.addressAfter`; hoy falla en `Code limit reached (method: "$D207")` con 12c y también con las clases de dm-f12b2 (sin 12c, traducido aparte). No hay clase para el lockstep en ninguna corrida.

**Files changed:**
- `translator/.../RealCodeBytecodeCreationBase.java` (+4 −1): `exploreRecording` pasa `mutant()` por `CodeVersions.patched` (sin las instrucciones que tocan una región de bloque) y reclasifica.
- `translator/.../minizx/SpectrumApplication.java` (+1 −1): la rama `CALL` de `executeMutantCode` usa `goOnFrom` en vez de `jump`.
- Tests: `RecordedProgramTests.java` (+45 −17).
- **Neto:** código **+3**; tests +28.
- **Reuso:** `CodeVersions.patched` (la regla de la grabación para bytes escritos, ahora también para lo que encuentra la exploración), `decodeWith`, y todo el camino de versiones del generador (`codeHash`, `enteredByAddress` de 12b, `callSitesByTarget`). No cambia `CodeVersions` ni la grabación, así que las huellas guardadas siguen valiendo.

**Tests created/changed:**
- `aMutantCallRunByTheEmulatorFindsItsTargetByAddress` → `aMutantCallThatRanWithOneContentRunsItOnSiteAndItsTargetIsNotDispatchedByAddress` (modelo de Sir Fred `7045`): el `LD (8020),A` nunca corre; `8020` tiene una versión, `8030` no es caso de `runTranslated`, la ejecución no cae en el emulador. En rojo antes del cambio (`the recorded path falls back to the emulator expected:<false> but was:<true>`).
- Nuevos `aMutantCallRewrittenAfterTheRecordingRunsInTheEmulatorAndReachesItsTarget` y `aPrefixedMutantInstructionRewrittenAfterTheRecordingRunsInTheEmulatorWithItsTwoFetches` (con `rewriteAfterTheRecording`): la grabación del test corre 1000 pasos y el lockstep 5000; el programa llama a `8020`, da más de 1000 vueltas, escribe otro opcode en `8020` y lo vuelve a llamar. `8020` tiene una versión y el segundo contenido cae en el emulador (`fallsBackToTheEmulator`). El de `CALL` (`CALL 8030` → `CALL Z,8030`) dio rojo con `no translated routine at 8030` hasta la guarda de `goOnFrom`; el de prefijo (`LD IX` → `LD IY`) cubre R y las dos búsquedas del emulador (el lockstep compara R y las búsquedas en cada paso).
- Nuevo `aMutantSiteRightAfterARewrittenBlockTakesNoVersionThatWouldGrowTheBlock`: un `LD (8033),A` que no corre apunta al `RET` que sigue a la región `8031–8033`. Sin la guarda la región pasa a `8031–8034` (rojo: `expected:<[[32817, 32819]]> but was:<[[32817, 32820]]>`, corrido con la clase sin la guarda adelante en el classpath); con ella queda igual y salen las dos copias.
- Cinco tests dejan de esperar el respaldo del emulador porque su sitio corrió con un solo contenido (mismo motivo, mismos valores finales): `aMutantJumpThatRanWithOneContentContinuesAtItsTargetInsideTheRoutine` (antes `aMutantJumpRunByTheEmulator…`, HoH `FFFF`), `aMutantJumpThatRanWithOneContentGoesOnAtAnotherRoutineOnSite` (antes `…RunByTheEmulator…`), `aPrefixedMutantInstructionAdvancesRByItsTwoFetches` (antes `aPrefixedInstructionRunByTheEmulatorFallback…`), `codeRewrittenSoThatAnOperandBecomesAnOpcodeIsModifiedCode` y `aPatchedJumpToTheNextAddressGoesOnInTheRoutineThere`.

**Riesgos:**
- En los cinco programas de arriba el respaldo ya no corre (en un lockstep el contenido es el grabado); lo cubren los dos tests nuevos que reescriben el sitio después de la grabación, además de `anInterruptWhileTheEmulatorRunsRewrittenCodeIsTakenThere` y `theTopLevelGoesOnInAnotherBanksCodeAReturnPushedBeforeTheStartLeadsTo`.
- Con `goOnFrom`, un destino de `CALL` sin caso corre en el emulador hasta encontrar código traducido o un `RET`, más lento pero correcto; antes tiraba una excepción. Un destino cuyo código traducido solo se puede entrar por el medio de un método sigue dependiendo de que esa dirección sea caso.
- `patched` agrega `mutant()` al conjunto `patched` de las versiones. Hoy no lo lee nadie después (`modifiedBytes` solo lo usa la huella al instalarse, antes de la exploración), pero un sitio con versiones de operando que tenga un byte no-operando en `mutant()` pasaría a `INSTRUCTION`. En estos 13 juegos no pasó (clases idénticas salvo los siete sitios).

**Pendientes:**
- Ninguno nuevo. Los de 12b siguen.

**Git Commit Message:**
```
feature: Take the one recorded content of a mutant site as its version

- A site the exploration finds the program may rewrite, and that ran
  with a single content in the recording, takes that content as its
  version: it runs translated on site, with the emulator as fallback
- The rule is the one that already turns a recorded store target into
  a version, applied to what the exploration finds
- Its CALL target leaves runTranslated like any recorded CALL
- An instruction that touches a rewritten block takes no such version,
  so the block keeps the recorded contents it is copied from
- A CALL the emulator runs whose target has no entry goes on in the
  emulator up to translated code instead of failing
```
