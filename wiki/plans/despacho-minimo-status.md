# Estado: despacho mínimo

- **Current Phase**: terminado; parada 5, espera decisiones del usuario (2026-12-15)
- **Plan Phases**: 14 de 14 (0 a 13)
- **Last Action**: corrida final `runs/dm-final2` sobre `5ea2509` y tabla de cierre (`despacho-minimo/cierre-final.md`).
- **Next Action**: decidir los puntos de "Parada 5".
- **Verificación del arreglo de la fase 1** (`runs/dm-f1-fix`): pasan los 8 juegos; clases idénticas byte a byte a la base.

## Fase 9: lista, espera una decisión (2026-12-08)

- `runTranslated` llama al método de entrada que ya tiene una dirección del medio. Los 8 juegos + JSW con los mismos cuadros (`runs/dm-f9-a`); M2 Sir Fred 231 → 167, Emlyn 159 → 93, Turbo Esprit 189 → 130; M1 igual. Neto 0. Queen of Hearts: APPROVED.
- **Excepción a la regla 5 que tiene que aceptar Fernando:** +1 marco de Java por cada entrada del emulador al medio de una rutina (el método de entrada), acotado y liberado al volver. Emlyn: mínimo de la primera ventana 1 → 2 (arranca en FE65, dentro de FE61). Las demás ventanas no cambian.
- Decisión abierta M2 contra M6: unos 70 lugares en Sir Fred, adentro de las rutinas, siguen con `setNextAddress(X); $R()` aunque `$X` exista. Pasarlos por `$X` sumaría un marco por llamada y perdería el encadenamiento de `runJumps`. La revisión recomienda no hacerlo.

## Fase 5: bloqueada en la condición "una sola regla" (2026-12-08)

- La regla nueva **no cubre** `RoutineManager.splitAtEntriesFromOutside`: la vieja parte justo donde la nueva se niega (después de un POP virtual o de un retorno descartado, cuando la cola solo corre hasta el fin de su bloque). Medido: batería 32 cortes (16 vuelta de llamada, 11 retorno descartado, 5 otros); Sir Fred 14, Turbo Esprit 5, Emlyn 1. Sin la regla vieja la batería da 7 fallas, 6 de ellas en cabezas que la nueva rechaza a propósito.
- `RoutineFinder` es otro concepto (un destino de `CALL` empieza una rutina); no se superpone.
- Además, la vieja corre antes de `planEntries` y del plegado; la nueva después.
- Opciones para Fernando:
  - **A (recomendada):** quedan las dos, dicho explícitamente: la vieja es la de los trucos de pila y se va en la fase 8 junto con las exclusiones de la nueva.
  - **B:** meter la condición vieja como excepción en la nueva y borrar la vieja (−45 líneas), con riesgo por el cambio de momento.
  - **C:** sacar ya las exclusiones de pila de la nueva (es trabajo de la fase 8).
- Diagnóstico en `runs/dm-f5-diag`; batería sin la regla vieja en el scratchpad (`battery-nooldsplit.log`).

## Fase 4a (resultado, 2026-12-08)

- cojen-maker **2.9.1** (Maven Central, 2026-11-08) corrige el error: commit 5c3c0b8 limpia `varUsage` antes del segundo `Flow.run` en `TheMethodMaker.doFinish` (es nuestro diagnóstico). 14e02db, en la misma versión, arregla otro error de verificación en métodos grandes.
- La reproducción sigue fallando con 2.5.4 (12000 incs). Con 2.9.1 no se probó: **bajar el jar necesita el visto bueno de Fernando (parada 2)**.
- La versión no está en este repo: viene del padre `../oozx/pom.xml:177`. Dos caminos: cambiar el padre e instalarlo, o un `dependencyManagement` en el `pom.xml` de este repo (+6 líneas).
- Riesgos de subir: 2.6–2.8 eliminan más variables locales, así que cambian los textos de los tests y los digests; 2.5.7 tira `IllegalStateException` donde 2.5.4 daba `VerifyError`, y el reintento solo corta con "Code limit reached".
- Rodeo de nuestro lado si no se sube (probado en la reproducción): una guarda al principio de cada método en `RoutineBytecodeGenerator.createMethod` (3–4 líneas). Cambia el texto de todos los métodos. Solo como pregunta.
- Test sintético de la fase 4 (método > 32 KB con salto hacia adelante, que el reintento no pueda cortar): borrador listo; hay que confirmar que da rojo con 2.5.4.

## Pendientes anotados (fuera de las fases)
- 2026-12-10 (10b): 31 direcciones de `enteredByAddress` dentro de código traducido no son casos (la mezcla de `StateBytecodeGenerator` l.143 decide los métodos). Ninguna corrida entró en ellas. Antes de hacer de `enteredByAddress` el único dueño, medir cuáles se usan y achicar sus productores (`virtualPop`, `landingsOf`) en vez de sumar casos muertos. También: `emulatedTargets()` sigue alimentando `jumpedToFromOutside`/`entriesOf` con destinos que ya se resuelven en el sitio; posible despacho muerto para achicar.
- 2026-12-10 (fase 10): R2 se aplica con la excepción conservadora (se quedan los aterrizajes de una rutina que además tiene una entrada del runtime), elegida sin consultar porque solo conserva casos. Es inferida, no demostrada; 8d la reemplazaría y sacaría 27 casos más. Para revisar con el usuario.
- 2026-12-10 (fase 10): los casos de la ROM salvo 0038 (Sir Fred 11, Emlyn 3) quedan; sacarlos obliga a separar el vector en la huella.
- 2026-12-10 (8c-2): `recordedResets` también se llena con los forks (`learnFromForks`), no solo con la grabación. Sin daño observado; excluirlos es +1 línea (`forked.recordedResets.clear()`). Decisión del usuario pendiente.
- 2026-12-10 (8c-2): `recordedPops` no se limpiaba en `forgetLearned`; arreglado en el chore siguiente (batería 390/0, ningún test dependía del dato filtrado).
- 2026-12-10 (8c-2): la regla C marca también Head over Heels FF77 (`LD SP,FFFF; JP 7030`), que la grabación sí corre (M3 +1). Más adelante la regla C podría reemplazar el marcado por exploración para `LD SP,nn` inmediatos.

- (8c, revisión) Posible carrera en `MiniZX.switchStack()` (MiniZX.java:102-126): `stacks` es un `HashMap` compartido entre hilos virtuales y `runningStack = mine` se escribe antes de leer `stacks`/`unpark`. Sería la causa del fallo intermitente de `aStackRebuiltFromScratchStartsANewCoroutineInsteadOfResumingTheParkedOne` (PC 8080 vs 808B, una vez en una batería completa). No es de este plan.
- (8c, investigación) Hay texto ASCII decodificado como código en las clases: Skool Daze E2F0–E4E8 (24 `LD SP`), Sir Fred DABF–DB61, Turbo Esprit F7D0–F820, Renegade 128 F354/F366, Head over Heels B803. Nunca corre; falta ver por qué la exploración lo toma como código.
- (8b, revisión) Al absorber una rutina que ya tuvo una región sacada, un retorno descartado guardado a propósito se pierde (`other.handOverFacts(this, -1)` no lo mueve y `merge` borra `other`). Hoy ningún paso lo hace; si una fase futura lo hace: al absorber, todo retorno descartado pasa a la rutina que absorbe.
- (8b) `before` en regiones llamadas sin `push` es el SP de entrada del método; anotado en Riesgos de la fase 8b.
- (8b) Emlyn `$BA29` 32.230 bytes y Sir Fred `$9F25` 28,9 KB, cerca de 32 KB.
- **Saboteur 2** (ya fallaba en la fase 0): `StackOverflowError` en el intérprete por tabla 7743–7757 (`$7757`/`$9891`/`$98FF`); el cuadro donde corta se mueve con la forma del código (8097 base, 4677 hoy).
- **Vueltas de llamadas de partes sacadas** (`ofItsParts=true`): el método de entrada las ataja sin el chequeo de pila que ahora tienen las de sus propias llamadas (arreglo de Skool Daze, `9d9252f`); argumentado en la revisión, no reproducido.
- **`afterInvoke`** emite un chequeo de desenrollado antes de un `return` aunque las dos ramas vuelvan igual (+23 en Emlyn, +8 en Turbo Esprit con la fase 5): limpieza aparte.

- `RoutineManager.spanOf` busca con la dirección reubicada: un `CALL` con datos en una copia de región deja un hueco en la rutina. Hoy no se ve; si se toca, solo para copias de región, y con un ayudante común a `ranInTheRecording` e `isCode`.
- En copias de banco todo byte es código: un `CALL` con datos en otro banco decodificaría los datos. Se podría derivar de `BankedCode.instructions`.
- La regla de entradas a la ROM marca como entrada el destino de un `JP (HL)` interno de la ROM (por ejemplo el despacho de la calculadora). Inocuo, ya existía.
- La calculadora de la ROM traducida (`RST 28`) diverge en `3363` en un test sintético en otro banco. Sin investigar.

## Decisiones tomadas
- 2026-12-10 (parada 4): fase 12 = 12a (casos de M1 inalcanzables), 12b (CALL de código reescrito con versiones fuera de runTranslated) y 12c (sitio mutante con un solo contenido grabado lo toma como versión). 12d (IX+d como operando) no. Se aceptan por ahora como despacho: la excepción prudente de R2 (8d), las entradas a la ROM salvo 0038 y los destinos de RET con datos ajenos de Skool Daze; además las entradas reales del emulador, P6 en bucles principales, las variantes de Emlyn y los saltos de Bomb Jack a $DAE6.
- 2026-12-10 (10a): Zynaps y Skool Daze dejaron de pasar con R1. Decisión del usuario: A + B. Los destinos de RET que toman datos ajenos (`dataConsumedBy`) quedan como entradas del emulador; `entriesOf` no depende del conjunto reducido; se arregla el arranque de JSW; y antes de commitear se hace la regla de Wally (cada `jump(var)` recibe todos los destinos grabados para ese código).
- 2026-12-10 (10a, al aprobar): el usuario aceptó commitear 10a como quedó: `entriesOf` sigue con el conjunto reducido (el despacho de Skool Daze lo ataja su marco en el lugar; M1 volvió a 96 con A) y la regla de Wally es de la grabación (un `RET` justo después de `LD SP,registro` anota su destino), no una unión de destinos por sitio.

- **2026-12-09, 8c-2 (regla C):** se agrega después de commitear 8c-A. Se marca desde la grabación todo `LD SP,nn` con operando inmediato que sube el SP menos de 200 bytes y no forma parte de un guardar/restaurar; en los juegos de verificación solo agrega Emlyn 6E0E. Detalle en `despacho-minimo/ld-sp-sin-marca.md`.
- **2026-12-09, 8c:** opción A: la regla R4 se aplica a los `LD SP` marcados también cuando se llega desde otra rutina (arregla Renegade F28C). Emlyn 6E0E no está marcado; se investiga una regla de marcado acotada (opción C) que no toque el dibujo con la pila de Skool Daze, y se decide con el resultado.
- **2026-12-09 (Fernando), fase 6:** la fase 6 queda en H solamente: se borran `$DIR_body` y su envoltorio y los aterrizajes se resuelven después de la llamada, pero siguen despachados al principio (el runtime todavía entra a algunos por dirección: `LD SP` + `RET`, desenrollados que pasan por encima de todo marco vivo). Sacar ese despacho pasa a después de las fases 8 y 10. La batería exige solo el bytecode (lockstep); la fuente se descompila y compila cuando Fernflower puede, y un método no descompilado se informa sin hacer fallar el test.

- **2026-12-09 (Fernando), parada 2:** (1) se borra la rama del reintento por `VerifyError` en `BytecodeGeneration`; queda solo "Code limit reached" como último recurso. (2) G confirmada: `methodBytes` 1500, tramo mínimo 3 y máximo 400 como constantes, se borran `translation.copyBytes` y `translation.headBytes`. (3) H aprobada: la fase 6 borra `$DIR_body` y su envoltorio; el chequeo de pila del arreglo de Skool Daze pasa al bloque de aterrizajes. Skool Daze se suma a los juegos de verificación.

- **2026-12-08 (Fernando), fase 5:** `Routine.splitVirtualRoutines` (tercera regla que parte rutinas en entradas desde otra rutina, sin condición de flujo) se deja como está; en la fase 8, cuando la regla nueva pierda las exclusiones de pila, se mide si alguna de las viejas se puede borrar.

- **2026-12-08 (Fernando):** fase 5 con la opción A (quedan las dos reglas; `splitAtEntriesFromOutside` se borra en la fase 8 si la nueva, sin exclusiones, cubre sus cortes). Subir cojen-maker a 2.9.1 (`dependencyManagement` en el `pom.xml` de este repo). Excepción a la regla 5 por la fase 9: +1 marco de Java por entrada del emulador en el medio de una rutina (Emlyn, primera ventana 1 → 2). Parada 3: regla de pila aprobada con las recomendaciones de `regla-de-pila.md` (push del retorno en toda llamada que puede desenrollar; `returnedFrom` queda como está; 8c solo en los `LD SP` marcados; 8d con la fase 10; la fuga de Renegade 48K en F28C se anota hasta 8c; `$E622` de Turbo Esprit se mira aparte).

- 2026-12-06 — Base: fast-forward de `sirfred-1118` a `sirfred-1118-fase3` (`2e7b9cb`).
- 2026-12-06 — La forma del experimento reemplaza a la de hoy, con saltos directos (sin regiones ni copias).
- 2026-12-06 — Solo bytecode: ni Fernflower ni el lockstep por fuente son condición de las fases. La fuente va en un plan posterior.
- 2026-12-06 — Plan aprobado con A (P1b adentro), B (forma nueva → P1a → P1b), C (variante C descartada), E (ruta de Dynamite Dan en la fase 0), F (catálogo al plan de la fuente) y G (`methodBytes` 1500; se borran `copyBytes` y `headBytes`).
- 2026-12-06 — Parada 1: los juegos rotos (Ant Attack, Rebelstar, Saboteur 2, Batman, Avalon) se anotan y no frenan las fases. Batman sirve de prueba de traducción en la fase 4.
- 2026-12-06 — D: en cada fase se verifican Sir Fred, Turbo Esprit y Emlyn, con JSW y Dynamite Dan de control, más Lords of Midnight, Renegade, Manic Miner y Bruce Lee. Los 32, al cerrar cada etapa. El orden no cambia.
- Modelos: Mad Hatter en Opus; Queen of Hearts en Fable para las fases 1, 3, 6 y 8 y en Opus para el resto; la fase 7 se diseña en Fable; las mediciones se corren y tabulan con Sonnet.

### 12a (2026-12-11)
- Commiteada. La corrida A/B contra `fa336da` mostró que el cambio de orden de exploración de `successors()` causaba D3A4 en Turbo Esprit y el `goOnFrom` 158→44 de Renegade 128; se restauró el orden por dirección y se volvió a verificar (`runs/dm-f12a2`): los 12 juegos pasan, el conjunto de casos de `runTranslated` es el mismo en todos, M3 igual. Herramienta nueva `rt-diff.sh` para comparar el conjunto de casos.
- Para 12b (de la revisión): usar `owns` en las cláusulas de `dynamicInvocation` y llamadas simuladas de `jumpedToFromOutside`, y no reenviar los aterrizajes de una parte en la cabeza de su rutina.

### 12b (2026-12-11)
- La primera versión rompió Renegade 128 (cuadro 585): el CALL grabado de 8482 llama a 8C08 y 92BD, partes del mismo `$844F`, que dejaron de despacharse. El usuario eligió la opción A: `callSitesByTarget` cuenta también los CALL de las versiones grabadas (una sola regla para CALL estáticos y grabados). Se repite la verificación completa en `runs/dm-f12b2`.
- (b) de la revisión de 12a se descartó: no cambia nada en la batería ni en 8 juegos.
- Pendiente fuera de la fase (ya roto en `7196a76`): una llamada simulada cuyo retorno empujado está en su propia rutina vuelve a entrar con `setNextAddress(0x810B)` sin `isNextPC`.

### 12d nueva (2026-12-11, pedida por el usuario)
- Después de 12c: retomar después de un `LD SP` que tira la pila con una referencia a método en vez de una dirección (como la excepción de Wally o `nextAddress` con el método guardado), y llamar directo al arranque y a la interrupción (`0038` en IM 1, el vector grabado en IM 2). Así esos casos usados salen de `runTranslated`, que queda para lo dinámico (retornos de la pila previa a la grabación, desenrollados nacidos en la interrupción de Turbo Esprit, casos preventivos). Reemplaza a la 12d vieja (IX+d), que no se hace.

- **12d commiteada (2026-12-12):** arranque, interrupciones grabadas y continuación de un `LD SP` que tira la pila se llaman directo (`start`/`interruptTo` comparan `pagedCopy`, con respaldo `goOnFrom`/`jump`). M3 baja en 12 de 14 juegos (Emlyn 27→23, Renegade 128 62→57, Bomb Jack 11→8). Tres revisiones; se sacaron dos caminos sin test (el respaldo de `unwindTo` vuelve a dar error, y la protección de un `LD SP` emulado queda pendiente). La partición de Turbo depende del orden de exploración (HashSet): pendiente ordenarlo.


### 13, 12e y Rainbow Islands (2026-12-12 y 13)

- **13, limpieza commiteada (2026-12-12):** −298 líneas de runtime que nada llama (accesos viejos a registros, `getMem`, `getR`/`setR`, constructores de `MiniZX`, `SyncSpectrumApplication`, `SyncChecker`). Clases idénticas, 12 juegos iguales. Quedan vivos: `isOwnAddress`/`ownAddress`/`StackException` (los llama el catálogo, se van con el plan de la fuente) y `runJumps` más las partes de varias salidas (decisión I: ningún juego de los 32 las produce, pero el último recurso de "Code limit" sí puede; se decide en la parada 5). El overlay `nightly/patches/dm-f10-measure` copia versiones viejas de `MiniZX`/`SpectrumApplication`: queda obsoleto.

- **12e nueva (2026-12-12, pedida por el usuario):** encadenar la pila inicial en el arranque. Las direcciones de retorno de la pila con la que empieza la grabación (Emlyn `FE5B`, `FD37`; Sir Fred `5D01`, `E799`; Manic Miner `8636`) dejan de ser casos de `runTranslated`: el runtime las entra por un método generado, como 12d con arranque e interrupciones. La corrida final de los 32 (`dm-close`) sigue sobre `cc849f4`; 12e se verifica aparte en los 12 juegos.

- **Pausa (2026-12-12 17:30, pedida por el usuario):** se frenan hasta la noche la corrida final `dm-close` (6 de 32 hechas; se retoma con los juegos que faltan), 12e (árbol sin commitear) y la investigación de Rainbow Islands (regresión: se corta en el cuadro 373, `no translated routine at EB75`; pasaba hasta 8a). Mientras tanto se mide dónde se va el tiempo de traducción para acelerarla.

- **12e, revisión 1 (2026-12-12): NEEDS_REVISION.** Los análisis de las bifurcaciones también anotaban retornos (se filtra por `RECORDING`), y `startingStack` era un tercer lector de la pila inicial. **Decisión del usuario:** arreglar `StackAnalyzer.init()` (recorría hacia abajo del SP) y reusar sus entradas; ese arreglo se mide solo primero (`dm-f12e-init`) y 12e encima (`dm-f12e2`).

- **12e commiteada** (2026-12-13): `init()` lee SP±18 y corre en `from`; 12e usa sus entradas `-1` (sin mapa paralelo), solo en la grabación. dm-f12e-init: clases idénticas a dm-f13. dm-f12e2: 12 juegos con los cuadros de siempre; salen 18 casos en 9 juegos (Sir Fred `5D01` incluido; Turbo `E615` y Skool `6791` siguen). Neto código +2, tests +71. Siguiente: arreglo de Rainbow Islands.

- **Rainbow Islands arreglado** (2026-12-13): las copias de regiones reescritas se llevan los destinos grabados de sus `JP (HL)`/`RET` (`carryRecordedTargets`, un solo dueño con las copias por banco). dm-ri: Rainbow Islands llega a 136288 (M3 50); los otros 12 + JSW + Bomb Jack idénticos byte a byte a dm-f12e2. Neto código +5, test +11. Fase 2 de velocidad commiteada antes. Siguiente: fases 3 y 4 de velocidad, después los 32 y la parada 5.

### 12b commiteada (2026-12-11)
- Arreglo de la revisión: la cláusula de saltos por registro mantiene `contains` para los sitios SIMULATED_CALL. Sin test en rojo: ningún programa chico llega al caso; queda como protección. Pendiente aparte (misma familia que el bug de HEAD): `$8100` reenvía la continuación 814B a la parte `$8101`, que no la despacha.
- Clases idénticas byte a byte a dm-f12b2 (runs/dm-f12b3-check). Neto: código 0, tests +57.

### 12c commiteada (2026-12-12)
- Un sitio mutante que corrió con un solo contenido lo toma como versión (`CodeVersions.patched` sobre `mutant()`), salvo si toca una región de bloque. HoH deja de entrar 503.458 veces al emulador, Sir Fred 24; M3 Sir Fred 64→63 (`7325`).
- Revisión: aprobada; agregados: tests del respaldo (sitio reescrito después de la grabación), guarda de regiones de bloque, y la rama CALL de `executeMutantCode` sigue con `goOnFrom` en vez de tirar en `untranslated`.
- Batman The Movie no traduce ni con ni sin 12c (`Code limit reached` en `$D207`; antes NPE en `addressAfter`): pendiente aparte. Zynaps dio una clase distinta una vez (orden de partes en 85AD–85C9) y al retraducir salió idéntica: no determinismo conocido.
- Neto: código +3, tests +28.

## Pausa (2026-12-14)

**Corrida final `runs/dm-final`** (sobre `ac0a255`) contra la fase 0: 23 juegos con el mismo último frame, entre ellos los 12 de verificación y Rainbow Islands. Ant Attack llega más lejos. Regresiones:
- **Movie** 55354 → 1442. Primer commit malo: `4c8099b` (8c2). `F4EF LD SP,842C` sube SP sobre una tabla que se lee con POP; se registraba como reset y emitía `unwind`. Arreglo sin commitear en `StackAnalyzer.droppingReturnAddresses`: los sitios donde el frame vivo más cercano está a más de 2000 bytes van al conjunto `raisesAnotherStack`. Test `aStackPointerRaisedOverDataReadThroughPopUnwindsNothing`. Falta un test para la parte de `learnFrom`.
- **Dizzy** 129800 → 236. Primer commit malo: `b5a7376` (10a). El RET en F886, después de `F877 LD SP,5BFD`, vuelve a D252, que dejó de ser un caso de `runTranslated`, así que todo se emula. Arreglo parcial sin commitear en `SpectrumApplication.executeMutantCode`: un CALL cuyo destino saca su propio retorno devuelve -1. Test `aCallWhoseTargetPopsItsReturnReturnsOneLevelUp`. Con eso llega a 129800, pero emulado. **Decisión pendiente**: (1) agregar a `runTimeEntries` los destinos de RET en rutinas con `ldSpReset`; (2) que el reset le pase su método al run loop; (3) dejarlo emulado.
  **Hecho (2026-12-15): opción 1**, por el abandono `UNKNOWN_STACK` del `RET` (F877 salta más de 2000 bytes, no es `recordedReset`); Dizzy 129800 traducido (pila Java no vacía en D571), M3 7 → 11; el arreglo de `executeMutantCode` sobró y se sacó. Test de `learnFrom` agregado. Verificación `runs/rg-fix6b`, batería 417. Detalle en `despacho-minimo/regresiones-dizzy-movie.md`.
- **Saboteur 2** 4685 → 2801. Es un `StackOverflowError` y no tiene que ver con las otras dos; ya era inestable.
- **Verificación** de los arreglos sin commitear (`runs/rg-fix5`): batería OK (416 tests). Movie llega a 55354 y Dizzy a 129800. Los 12 juegos y Rainbow Islands dan los mismos frames. No se corrió cerco.

**Para retomar:**
1. Decidir la opción para Dizzy y agregar el test de `learnFrom`.
2. Revisión (queen-of-hearts) de los arreglos y commit.
3. Volver a correr los 32 juegos y armar la tabla de cierre contra la fase 0.
4. Parada 5 con los pendientes anotados.
5. `despacho-minimo-complete.md`.

## Parada 5 (2026-12-15)

1. Decisión I: borrar o no `runJumps` y las partes de varias salidas.
2. 8d y las entradas de la ROM: sacar los casos conservadores que quedan en `runTranslated`.
3. Los juegos que no pasan: Saboteur 2 (`StackOverflowError`), Batman (límite de código), Avalon (no termina de traducir), Rebelstar (175), Ant Attack (0).
4. Concentraciones de M1: Skool Daze `$7DEA` 69, Ant Attack `$2D28` 46, Sir Fred `$9F25` 31, Saboteur 2 `$88A8` 30.
5. Limpiezas: cadena muerta de `ExecutionTracker`; unificar la lectura de la pila inicial de `init()` y `RemoteZ80Translator`; generalizar `enteredByTheRunTime`; recálculo de destinos de salto (`callSitesByTarget`).
6. Otros: Sir Fred E781, orden de exploración por HashSet, guarda de LD SP emulado, continuación $8100, fase 3c de velocidad.
7. Plan de la fuente: 204 regiones irreducibles como entrada.

### Después de la parada 5 (2026-12-15, pedido por el usuario)

- **Contador de emulación fijo en `Lockstep`** (herramientas de `nightly`, fuera de git): cada corrida dice cuántas instrucciones ejecutó el emulador, y `EMULATED MORE` cuenta como fallo. Los 27 juegos que llegan al final corren traducidos: solo emulan algo Rainbow Islands (0,03 %), Turbo Esprit (487 instrucciones) y Skool Daze (1016 en `6779`, que no emulaba en la fase 0: pendiente).
- **Paso 1, casos de `runTranslated` sin uso: hecho.** Quedan solo las direcciones donde ya no hay un marco traducido que siga. 30 juegos (`dm-final2` → `rt-min5`): casos 714 → 281, `isNextPC` 509 → 355, `setNextAddress` 672 → 435. Emlyn 21 → 1 casos y 25 → 11 `isNextPC`. Mismos frames, nada emulado de más, batería 420, neto de producción −4. El usuario eligió devolver los 97 destinos de datos a los que llega `jump`. Detalle en `despacho-minimo/fase10-medicion.md`.
- **Paso 2, un método empieza por su única entrada: hecho.** Resuelve 2 de los 10 candidatos (Emlyn `$BA29` → `$93CB`, Movie `$EED8` → `$EED0`): `isNextPC` 355 → 353. Cinco tienen dos entradas reales, dos eran falsos positivos del conteo y Renegade 128 `$70E2` queda por una diferencia vieja entre planear y generar (el `JR` de 70AF apunta a 704C o a 7121). La región irreducible más grande de Emlyn se partió (981 → 202 bloques). Batería 422; 23 clases idénticas y los otros 7 juegos con los mismos frames y sin emular de más; neto de producción −2.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base de los 32 juegos (→ parada 1) | ✅ Commiteada (f43413e) |
| 1 | Saltos directos: fuera regiones y copias | ✅ Aprobada y commiteada |
| 2 | Tramos rectos como regla de corte | ✅ Aprobada y commiteada |
| 3 | Ciclos enteros en la cabeza, con la condición prudente | ✅ Aprobada y commiteada |
| 4 | Tamaño: frames de cojen y lo que haga falta (P7) | ✅ Aprobada y commiteada (cojen 2.9.1) |
| 5 | Entradas fuera de bucle como rutinas propias (→ cierre de la etapa B, parada 2) | ✅ Aprobada y commiteada (opción A) |
| 6 | Aterrizajes resueltos después de la llamada (P1a) | ✅ Aprobada y commiteada (solo H; el despacho de aterrizajes queda para después de 8 y 10) |
| 7 | Regla de pila: investigación y diseño (→ parada 3) | ✅ Hecha; parada 3 aprobada |
| 8 | Regla de pila: implementación | ✅ Commiteada: 8a-0, 8a, 8b, 8c-A y 8c-2 (regla C) |
| 9 | `runTranslated`: un solo lugar por dirección | ✅ Aprobada y commiteada (excepción a la regla 5 aceptada) |
| 10 | `runTranslated` solo con entradas del emulador | ✅ Commiteada: 10a, 10b y ajuste |
| 11 | Medir el código reescrito (P5) y las entradas a bucles (P6) (→ parada 4) | ✅ Medida; parada 4 decidida |
| 12 | Lo que salga de la parada 4 | ✅ 12a–12e aprobadas y commiteadas |
| 13 | Limpieza del runtime y cierre (→ parada 5) | ✅ Corrida final y tabla de cierre hechas; parada 5 |
