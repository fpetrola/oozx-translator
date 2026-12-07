# Despacho mínimo: que en el Java generado solo quede el despacho por dirección inevitable

> **Status**: En planificación — el plan va en `wiki/plans/despacho-minimo-plan.md`; de la sección 9 están decididas la 1, la 2 y la 4
> **Created**: 2026-12-06 · **Last Updated**: 2026-12-06
> **Base**: `sirfred-1118` en `2e7b9cb`: la rama `sirfred-1118-fase3` se llevó por fast-forward el 2026-12-06, y el borrador viejo de 3b-1 del checkout principal quedó en un stash («old 3b-1 draft…»).
> **Continúa**: `wiki/plans/entradas-sin-despacho-plan.md` (fases 0 a 3 hechas). Las mediciones completas, con su evidencia, están en `wiki/plans/fase3/resumen-3b.md`.
> **Ojo**: en el worktree `.claude/worktrees/fase3-fable` el experimento de la sección 6 está aplicado sin commitear (cuatro archivos de `bytecode/` y `routines/`, el mismo contenido que `variant-blocks.patch`), junto con cambios locales de `GameBytecodeCreationTests.java`. No se commitean.

Documento de entrada para Dodo y White Knight. Resume qué es el despacho por dirección, qué se hizo para bajarlo, qué se midió, qué queda y por dónde seguir. No es un plan por fases: eso lo escribe White Knight. Sugerencia: un plan nuevo, `wiki/plans/despacho-minimo-plan.md`, que absorba las fases 4 y 5 pendientes del plan anterior.

Marcas: **[V]** verificado en el código, en un reporte o en una clase generada; **[I]** inferencia o estimación sin medir.

## Resumen

- **Dónde estamos:** con lo commiteado Sir Fred tiene 583 direcciones despachadas, Emlyn 318 y Jet Set Willy 14. Casi todas las pone el generador al cortar por tamaño, no el juego.
- **Qué se probó:** un experimento de bytecode (ciclos enteros en un método, tramos rectos como métodos, entradas fuera de bucle como rutinas propias) las deja en 67, 74 y 6, con el lockstep entero. No está commiteado.
- **Qué queda:** aterrizajes de trucos de pila, entradas al medio de un bucle desde otra rutina, y entradas desde el emulador o por código que el juego reescribe.
- **Qué propongo:** medir todos los juegos (P0); adoptar la forma del experimento con tests (P2, P3); sacar los aterrizajes del despacho de entrada cambiando cómo se ataja un desenrollado (P1); dejar `runTranslated` solo con las entradas del emulador (P4); medir el código reescrito y las entradas a bucles antes de diseñar (P5, P6).
- **Piso estimado:** entre 20 y 30 direcciones en Sir Fred, entre 20 y 60 en Emlyn y 0 en Jet Set Willy.
- **Qué falta para empezar:** las decisiones de la sección 9, sobre todo si la forma del experimento reemplaza a la de hoy y qué pasa con la fuente.

## 1. Objetivo

- **Del proyecto (Fernando):** convertir cualquier juego de Spectrum a Java. Cada caso raro que aparece queda como mecanismo general con su test; con una masa crítica de juegos se llega a todos.
- **De esta etapa:** que el Java generado entre a cada método por su principio y salte adentro con saltos comunes. El despacho por dirección que quede tiene que ser el inevitable, con la forma que Fernando definió el 2026-12-06:
  1. **Salto calculado** (`JP (HL)`, tablas): los destinos se precalculan de toda la grabación y quedan como llamadas estáticas detrás de `if` sobre el registro, en el lugar del salto. Ya se hizo para Wally.
  2. **Truco de pila** (una rutina descarta su retorno y sigue en otro lado): un `if` después de cada llamada de la cadena que puede llegar hasta ahí.
  3. **Entrar en el medio de un bucle:** unos `if` que lleven la ejecución hasta ese punto, o una etiqueta a la que se salta desde el principio del método.
  4. **Entradas desde el emulador** (arranque de la grabación, interrupción, vuelta de código no traducido): una tabla en la frontera (`runTranslated`). [I] Esta la agrego yo; no se puede sacar mientras haya código que corre en el emulador.
- **Orden:** primero el bytecode ("dejemos por un momento de lado la descompilación"). La fuente descompilada es la segunda pista (P8).

## 2. Reglas del trabajo

- **`CLAUDE.md` del repo manda.** Achicar el código, reusar o abstraer antes de agregar, un solo dueño por concepto, el código nuevo va donde pertenece el concepto, nunca una segunda implementación en paralelo, sin comentarios salvo que el nombre no alcance, y al terminar cada cambio decir el neto de líneas y qué se reusó.
- **TDD.** Test chico en rojo antes (`RecordedProgramTests`: un fragmento de Z80 y el Java esperado o su resultado).
- **cerco.** No silenciarlo y no tocar `.cerco/sealed/**`. `RoutineBytecodeGenerator` mide 1025 líneas contra un techo de 956 y `RoutineManager` 876 contra 873: no pueden crecer. La lógica nueva va en el tipo que corresponda (`ControlFlowStructuring`, `StateBytecodeGenerator`). Correr el chequeo reescribe solo archivos de `.cerco/`: no se commitean ni se revierten.
- **Commits** en inglés, con el formato de los anteriores (`fix/feature/chore: ...` y viñetas), sin nombrar plan ni fase. No se commitean los cambios locales de `GameBytecodeCreationTests.java` ni `translated-games.json`.
- **Una sola JVM pesada a la vez** (la máquina tiene 6,8 GB): todo lo pesado va con `flock /tmp/claude-1000/jvm-pesado.lock`. Los scripts de `nightly/` ya lo hacen.
- **Lo que no hay que repetir** está en el cementerio (sección 13).
- **Una fase que no baja ningún contador no se commitea** (regla del plan anterior, sigue valiendo).

## 3. Qué es el despacho y cómo se cuenta

Forma en el Java generado:

```java
void $E81E() { setNextAddress(0xE81E); $5D01(); }   // método de entrada a una dirección del medio

void $5D01_body() {
  switch (nextAddress) {          // despacho de entrada: un caso por dirección
    case 0xE81E: goto E81E;       // en el bytecode: isNextPC(0xE81E) y salto a la etiqueta
    ...
```

Vocabulario (los nombres son los del código):

| término | qué es | dónde |
|---|---|---|
| rutina | unidad que encuentra el análisis de la grabación; un método `$DIR()`, con `$DIR_body()` cuando tiene despacho de entrada | `RoutineManager`, `RoutineFinder` |
| parte | pedazo de una rutina sacado a un método propio por tamaño. De una sola salida: la madre llama y sigue. De varias: devuelve por dónde salió y la madre despacha | `RoutineManager.outline`, `ControlFlowStructuring.outlines`, `StateBytecodeGenerator.cut` |
| ciclo de saltos, tarea | rutinas que se saltan entre sí en ciclo sin llamarse: se pliegan en la cabeza y cada una queda como parte (tarea). Un ciclo sin plegar es un trampolín (`runJumps`) | `foldJumpCyclesIntoTheirHeads` |
| región, cabecera | bucle con varias entradas, al estilo No More Gotos: una sola cabecera, y las otras entradas van a ella con `nextAddress` puesto | `ControlFlowStructuring`, `dispatchRegion` |
| copia | una entrada secundaria recibe su propia copia del tramo hasta la cabecera (tope `translation.copyBytes`, 512) | fase 1 |
| aterrizaje, desenrollado | dónde sigue un retorno no local; los marcos de Java vuelven hasta el que lo ataja | `unwind`, `unwinding`, `ownAddress`, `landingsOf` |
| variante de código | copia de una región que el juego reescribe: métodos `$cN_DIR`, elegidos por `codeHash` | `RoutineManager.CodeVariant` |
| código mutante | código reescrito sin método propio: corre en el emulador y vuelve | `executeMutantCode`, `goOnFrom` |
| `runTranslated` | `switch` global de la clase generada: un caso por dirección de `enteredFromOutside` | `StateBytecodeGenerator` |

El runtime está en `translator/src/main/java/com/fpetrola/z80/minizx/SpectrumApplication.java`.

**Cómo se cuenta.** Sitios de llamada en el bytecode (`javap -c -p`), nunca en la fuente: un método sin descompilar esconde los suyos. Scripts en `nightly/patches/fase3/tools/` (sección 14). Métricas propuestas para el plan:

| métrica | qué mide | meta |
|---|---|---|
| M1 | direcciones despachadas al principio de un método (casos, `isNextPC`) | solo las inevitables |
| M2 | sitios `setNextAddress` | cerca de M1: hoy cada dirección se repite en su método de entrada y en `runTranslated` |
| M3 | casos de `runTranslated` | solo entradas desde el emulador |
| M4 | comparaciones de aterrizaje después de una llamada | se informa; es la forma aceptada |
| M5 | saltos calculados y variantes (`jump`, `codeHash`, `goOnFrom`) | se informa; baja con P4 y P5 |
| M6 | métodos traducidos anidados en Java contra palabras en la pila del Z80 | no crece; los marcos muertos de Emlyn van a 0 |

## 4. Qué se hizo hasta acá

| etapa | commit | qué |
|---|---|---|
| fase 0 | 237dbf0 | reporte por causa: `-Dtranslation.reportRoutines` imprime líneas `ENTRY`, `RT`, `LOOP` y `CUT` |
| fase 1 | 87e2671 | copias dentro del método para regiones con varias entradas |
| fase 2 | cdbb2b4 | al cortar, primero las partes de una sola salida |
| fase 3b-1 | 2467c4e | el principio del método no consume y vuelve a poner la entrada que despacha la cabecera |
| fase 3b-2 | b2ba005 | la tarea a la que solo llega su cabeza se absorbe en la cabeza (tope 700 bytes) |
| Emlyn | 4674cff | una parte de una parte sale por su salida hacia una hermana de su madre (había recursión) |
| Emlyn | 252aefd | una reentrada dentro de un bucle entra por la cabecera (el bucle quedaba irreducible) |
| velocidad | 85d687d | `codeVariantsAt` mira primero la condición barata: Emlyn traduce por bytecode en 2 minutos en vez de 41 |
| notas | d1b356b, 4cd5b67, effa527, e093be7 | |

`setNextAddress` / `isNextPC` por etapa:

| juego | línea de base (2026-12-01) | fases 1 y 2 | hoy (fase 3) |
|---|---|---|---|
| Sir Fred | 795 / 775 | 758 / 731 | 610 / 583 |
| Turbo Esprit | 468 / 299 | 424 / 258 | 373 / 206 |
| Emlyn | 389 / 260 | no pasaba el lockstep | 438 / 318 por bytecode (456 / 333 con los cortes de Fernflower) |
| Jet Set Willy | 0 / 0 | 24 / 18 | 20 / 14 |
| Dynamite Dan | 0 / 0 | 53 / 34 | 44 / 25 |

- [V] La línea de base se contó sobre las fuentes del catálogo. Las de JSW y Dynamite Dan son de conversiones viejas, sin despacho; el generador de hoy sí se lo pone.
- [V] Emlyn no bajó. Las fases 1 y 2 se verificaron solo con Sir Fred y Turbo Esprit y lo rompieron sin que nadie lo viera; volvió a andar con 4674cff y 252aefd.
- [V] Batería hoy: 356/0. Lockstep entero por bytecode y por fuente en Sir Fred (21576 cuadros), Turbo Esprit (36888) y Emlyn (71451).
- [V] Además se hizo un experimento de bytecode (sección 6). No está commiteado.

## 5. Por qué existe el despacho

El plan anterior lista cinco causas: (1) salto o llamada desde otra rutina al interior, (2) aterrizajes de retornos no locales, (3) regiones con varias entradas, (4) partes por tamaño, (5) entradas desde el emulador.

- [V] **Casi todo el despacho de hoy lo pone el propio generador al cortar.** En Sir Fred, 693 de las 731 entradas despachadas tienen causa 3 o 4, y 635 están en una sola rutina, 9F25, la cabeza del ciclo principal.
- [V] **El flujo del Z80 es casi todo reducible.** El ciclo de 9F25 (la cabeza y 121 tareas, 4099 bytes) tiene 11 bucles, todos con una sola entrada. La rutina principal de Emlyn (8024 bytes) tiene 52, y solo 4 chicos (89, 82, 38 y 12 bytes) tienen más de una.
- [V] **Se corta por tamaño.** El bytecode ocupa 15,3 bytes por byte de Z80 (17,0 en Turbo Esprit). Los límites son tres:
  - la JVM: 64 KB por método;
  - cojen: un salto hacia adelante de más de 32 KB escribe frames inválidos (`Inconsistent stackmap frames`; repro en `nightly/patches/cojen-wide-branch`);
  - Fernflower: el método más grande que descompila mide 24 KB, tiene 600 s por método y se queda sin memoria con 3 GB.
- [V] **Los bloques rectos son cortos.** En la rutina de Emlyn hay 1011, con mediana de 6 bytes. Sacar solo los largos no alcanza (los de 16 bytes o más son el 29% de los bytes); hay que sacarlos desde 3 bytes.
- [V] **Las fallas de estructura de Fernflower que se miraron eran bucles irreducibles que emitía el generador** (Emlyn, Bomb Jack, Dizzy), no bucles reducibles que Fernflower no supiera armar. El `switch` en la cabecera de un bucle de varias entradas es el recurso de No More Gotos: no lo saca cambiar el descompilador, lo saca el generador cuando deja de necesitarlo.

## 6. El experimento de bytecode (sin commitear)

Diseño de Fernando, aprobado como medición el 2026-12-06: todo lo unido por saltos va en un método con saltos de bytecode a etiquetas, y los tramos rectos salen a métodos para que el método entre en tamaño.

| propiedad | qué hace |
|---|---|
| `translation.wholeLoops` | todas las tareas de un ciclo de saltos pasan a ser código de su cabeza (`RoutineManager.merge`), sin tope |
| `translation.blockBytes=3` | cada tramo recto de 3 bytes o más es una parte de una sola salida (`translation.stretchBytes`, 400, es el largo máximo) |
| `translation.directJumps` | sin regiones ni copias: los saltos van derecho a su etiqueta |
| `translation.splitEntries` | las partes de una rutina a las que se entra por un solo lugar y que no vuelven a ella pasan a ser rutinas propias (árbol de dominadores con todas las entradas bajo una raíz) |
| `translation.keepLandingTasks` | variante prudente: no se absorbe la tarea que contiene un aterrizaje |

Todas apagadas por defecto; los juegos se corrieron con `-Dtranslation.methodBytes=1500`.

| | Sir Fred hoy | experimento | + `splitEntries` | Emlyn hoy | experimento | + `splitEntries` |
|---|---|---|---|---|---|---|
| lockstep por bytecode | 21576 | 21576 | 21576 | 71451 | 71451 | 71451 |
| `setNextAddress` / `isNextPC` | 610 / 583 | 215 / 100 | 132 / 67 | 438 / 318 | 197 / 88 | 169 / 74 |
| `switch` | 87 | 10 | 5 | 48 | 7 | 7 |
| métodos | 752 | 1065 | 1067 | 472 | 1541 | 1543 |
| método más grande (bytes) | 17.858 | 27.846 | 27.570 | 33.563 | 33.085 | 33.085 |
| intentos de generación | 1 | 1 | 1 | 3 | 1 | 1 |

- [V] Con el experimento no queda ninguna entrada por corte ni por bucle de varias entradas (causas 3 y 4).
- [V] Jet Set Willy queda en 12 / 6 (20 / 14 hoy). Turbo Esprit no se corrió.
- [V] El anidamiento en Java no crece: los mínimos por tramo son iguales o menores que hoy.
- [V] Solo `splitEntries` sobre el diseño de hoy: Sir Fred 555 / 578 y Emlyn 416 / 304, los dos con lockstep entero.
- [V] Variante `keepLandingTasks`: Sir Fred 264 / 145 (21 de las 121 tareas quedan aparte) y Emlyn 199 / 90. No se midió junto con `splitEntries`.

Costos y límites:

- [V] **Batería con el experimento prendido:** 36 fallos de 356. 34 comparan la forma de hoy (texto del Java, lista de rutinas), uno falla en su propia afirmación y uno falla al ejecutar: `renegade128At7C46PagesBankZeroAndDropsTheDataAndTheCallBelow`. Con todo apagado, 356/0.
- [V] **El test de Renegade es un límite real.** Con todo en un método, el código que descarta el retorno y el punto donde se sigue quedan en el mismo método, anidado consigo mismo. `ownAddress` frena el desenrollado en el marco más cercano dueño de la dirección, que es el de adentro, y la pila de Java crece tres marcos por vuelta. Con `keepLandingTasks` el test pasa.
- [V] **Tamaño.** El método principal de Emlyn quedó en 33 KB y verificó. [I] Está en la zona donde cojen falla; pasó porque ningún salto ancho hacia adelante cruza los 32 KB.
- [V] **Fernflower sobre ese bytecode** (Sir Fred): no descompila `$9F25_body` (600 s) ni `$5D01_body` (`parsing failure`), y el reintento no los puede cortar. Con `directJumps` las entradas saltan desde el principio al medio de los bucles, y eso es irreducible.
- [V] **Lo que hubo que arreglar para que anduviera** está en `resumen-3b.md`, punto 9 (siete cosas). Tres son huecos del código commiteado que hoy no se alcanzan (sección 10).
- [V] **Código:** +142/−17 en cuatro archivos (`ControlFlowStructuring` +76, `StateBytecodeGenerator` +39, `RoutineManager` +6, `RoutineBytecodeGenerator` +4), guardado en `nightly/patches/fase3/variant-blocks.patch` sobre `85d687d`. Es código de medición: no tiene tests propios.

## 7. Lo que queda despachado

Con el experimento y `splitEntries` (corrida `fase3-exp-regions3`):

| direcciones despachadas (M1) | Sir Fred: 67 | Emlyn: 74 | JSW: 6 |
|---|---|---|---|
| aterrizajes de un truco de pila | 37 (30 en un bucle, 7 fuera) | 12 (8 y 4) | 6 |
| desde otra rutina (salto o `CALL`) | 20 (17 y 3, uno es un `CALL` al propio interior) | 16 (13 y 3) | 0 |
| desde el emulador o copias de código reescrito | 10 (9 y 1) | 46 (36 y 10) | 0 |

- [V] **Dónde están:** en Sir Fred 47 de las 67 en `$9F25_body`, todas dentro de bucles. En Emlyn 30 en `$c0_9BBF` (una variante de código), 14 en `$BA29_body`, 7 en `$9AF7`.
- [V] **Cada dirección se cuenta hasta tres veces:** su caso, su método de entrada y su caso de `runTranslated`. Sir Fred: 132 `setNextAddress` = 49 en `runTranslated` + 68 en métodos de entrada + 15 en otros sitios. Emlyn: 169 = 81 + 75 + 13.
- [V] **El resto del runtime en esas clases** (Sir Fred / Emlyn): chequeos `unwinding()` después de llamadas 732 / 380, `ownAddress` 86 / 27, `unwind` 63 / 12, `jump` 6 / 26, `goOnFrom` 45 / 2, `executeMutantCode` 45 / 2, `codeHash` 36 / 50.
- [V] **Por qué no salieron las que están fuera de un bucle:** 7 y 4 son aterrizajes, que la regla de pila de hoy obliga a dejar en la rutina. En Emlyn otras 7 están en un bucle desenrollado que el juego reescribe (9AFC a 9B0C): las versiones grabadas decodifican distinto los mismos bytes y no se pueden separar por rangos de direcciones.

## 8. Cómo bajarlo: lo que se me ocurre

> **En corto:** el despacho que pone el corte desaparece con la forma del experimento (P2, P3). De lo que queda, la mitad de Sir Fred y todo JSW son aterrizajes, que salen del despacho de entrada cambiando cómo se ataja un desenrollado (P1). Lo demás son entradas desde el emulador y código reescrito (P4, P5) y entradas al medio de un bucle desde otra rutina (P6), que hay que medir antes de diseñar.

### P0. Medir todos los juegos antes de tocar nada

**Qué:** correr por bytecode los juegos de `nightly/games.txt` (32) con el generador de la rama, y guardar por juego el lockstep, M1 a M6 y las entradas por clase (`cause-loop.py`).

- [V] Con el generador actual solo se corrieron 6: Sir Fred, Turbo Esprit, Emlyn, Dynamite Dan, Bomb Jack y Dizzy. Los otros no se corren desde antes de la fase 1 y puede haber alguno roto como lo estaba Emlyn.
- [V] Desde 85d687d es barato: Emlyn traduce en 2 minutos y Sir Fred en menos de uno.
- Sin esta tabla no se sabe la cobertura real ni qué clase de entrada pesa más en el conjunto. Es la "masa crítica" del objetivo.

### P1. Aterrizajes: que no sean entradas del método

Cómo es hoy [V] (`RoutineBytecodeGenerator.afterInvoke`, `stopUnwindingHere`, `emitUnwound`, `comeBackAt`):

- La rutina que descarta su retorno llama a `unwind(L)`. Después de cada llamada que puede desenrollar hay un `if (unwinding())`.
- Los aterrizajes atados a esa llamada (`catchPoints`) ya se resuelven ahí con `ownAddress(...)` y un salto a la etiqueta: es el `if` que pide Fernando.
- Los demás van a un bloque único del método (`unwound`), que hace `isOwnAddress(...)` y **vuelve al principio**, donde el despacho de entrada los lleva a la etiqueta. Esos son los 37, 12 y 6 que se cuentan.
- El marco que ataja es el más cercano cuya rutina es dueña de la dirección.

**P1a. El bloque `unwound` despacha él mismo a las etiquetas.** El principio del método queda solo con las entradas reales.

- [I] Saca de M1 los 37 aterrizajes de Sir Fred, los 12 de Emlyn y los 6 de JSW; pasan a M4, que es la forma aceptada. JSW quedaría en 0 entradas.
- [I] Hay que ver qué pasa con los aterrizajes que además son entradas desde afuera, y con las reentradas de las partes (`reentriesFromUnwinding`), que hoy comparten el despacho del principio.

**P1b. Identificar el marco por la pila del Z80, no por quién es dueño de la dirección.**

- Regla propuesta [I]: cada método traducido guarda el SP con el que entró, que es donde está su dirección de retorno. En un desenrollado, un marco muere si su retorno ya no está en la pila (el SP quedó por encima) y lo ataja el primero cuyo retorno sigue ahí. Ese marco sigue en la dirección de aterrizaje: con un salto si es suya, con una llamada de cola si es de otra rutina.
- Así cada marco de Java corresponde a una dirección de retorno viva del Z80, que es lo que ya afirma el chequeo de los tests ("N translated routines nested in Java for M words on the Z80 stack").
- [I] Qué arreglaría (los tres problemas están medidos; que esta regla los arregle, no):
  - el test de Renegade, que es lo que impide adoptar `wholeLoops` sin `keepLandingTasks`;
  - los marcos muertos de Emlyn: `LD SP,DC61` en 6E0E y `JP 5F84` dejan 6 marcos de Java por partida nueva (ya pasa en lo commiteado; el lockstep no lo ve);
  - 8 partes más de Sir Fred y 6 de Emlyn que `splitEntries` no puede sacar hoy porque las tiene que atajar el marco de su rutina.
- [I] Es reabrir lo que el plan anterior dejó afuera (C) y es el cambio más profundo de la lista: merece plan propio, con su investigación. Casos que tiene que cubrir, todos con tests en la batería: datos después de un `CALL` (vuelta desplazada), `PUSH` + `RET`, `EX (SP),HL`, interrupciones, `LD SP,nn`, el SP usado como puntero de datos (ahí no hay desenrollado) y trucos de pila que pasan por código mutante.

### P2. Adoptar la forma del experimento en el bytecode

**Qué:** ciclos enteros en un método y tramos rectos como partes de una sola salida, regla por regla y con tests, reemplazando a las reglas de hoy (no al lado).

- [V] Es lo que más baja: Sir Fred 583 → 100 direcciones y Emlyn 318 → 88, sin ninguna entrada por corte.
- [V] `wholeLoops` generaliza 3b-2 sin tope (el tope de 700 bytes era por tamaño, y el tamaño lo resuelven los tramos). Los tramos rectos generalizan las partes de una sola salida de la fase 2.
- [I] **La medición que decide si hay un solo diseño:** el experimento necesitó `directJumps` porque los despachos de cabecera anidados llenaban el método. Con pocas entradas y la regla de la variante C (`variant-nested.patch`: una cabecera no vuelve a poner la entrada que despacha la de adentro; baja `$9F25_body` de 404 / 496 a 47 / 139) puede entrar con las regiones puestas. Hay que medir ciclos enteros + tramos rectos + `splitEntries` **sin** `directJumps` y con la regla C: si entra en tamaño y si Fernflower lo descompila.
  - Si da bien, las regiones quedan solo para las entradas que de verdad están en el medio de un bucle (en fuente Java no hay otra forma de escribirlas) y hay un solo diseño para bytecode y fuente.
  - Si no, hay que elegir (decisión 2).
- [I] Si la forma nueva reemplaza a la de hoy, sobra código (copias de la fase 1, tope de la cabeza, parte de las regiones): el neto debería ser negativo.
- Riesgo: 34 tests comparan la forma de hoy. Se reescriben en la fase que cambia la regla que cada uno afirma, mirando cada esperado, no regenerándolos en bloque.

### P3. Entradas fuera de un bucle como rutinas propias

**Qué:** `splitEntries` (regiones por dominadores). Ya medido: 100 → 67 y 88 → 74, y sobre el diseño de hoy 583 → 578 y 318 → 304.

- [V] Reusa `immediateDominators` y `dominated` de `ControlFlowStructuring`, `RoutineManager.outline` y la llamada de cola que ya existe.
- [V] Una región no sale si vuelve a la rutina (quedarían dos rutinas saltándose entre sí, que es un trampolín `runJumps`), si la encabeza un aterrizaje o si sus instrucciones comparten bytes con otras de afuera.
- [I] Rinde más después de P1b (8 y 6 partes más). `RoutineFinder` ya parte la rutina cuando otra salta a su medio (`aRoutineEnteredInTheMiddleFromAnotherRoutineIsSplitThere`): conviene que sea la misma regla y no dos.

### P4. `runTranslated` solo con entradas del emulador

Es la fase 4 del plan anterior, más un paso barato:

- [I] **Un solo lugar por dirección:** que `runTranslated` llame al método de entrada en vez de repetir `setNextAddress(X); $R()`. Saca 49 sitios en Sir Fred y 81 en Emlyn (M2 queda cerca de M1).
- Sacar de `enteredFromOutside` las direcciones que ya resuelve el despacho por sitio (`dispatch`, `invokeDynamicCall`) y completar los destinos de cada `jump(var)` con lo que la grabación conoce: es el mecanismo de Wally.
- Que cada sitio de código mutante reciba las continuaciones conocidas de su variante en vez de volver al global (`goOnFrom`).
- [V] Hoy `runTranslated` tiene 138 casos en Sir Fred, 128 en Turbo Esprit y 124 en Emlyn.

### P5. Código que el juego reescribe

- [V] Es la clase más grande de Emlyn: 46 de 74. Una sola variante, `$c0_9BBF` (24,8 KB), tiene 30 de los 74 casos. En Sir Fred hay 45 sitios de código mutante.
- [I] No sé qué se reescribe en cada región. **Medir antes de diseñar:** por región, cuántas variantes hay, por cuántas direcciones se entra y qué cambia entre variantes (un operando, el destino de un salto, un opcode, el largo de una instrucción).
- [I] Ideas, según lo que dé:
  - si cambia un operando, leerlo de memoria (ya existe: `varying` en `CodeVariant`) y la región deja de ser variante;
  - si cambia el destino de un `JP` o `CALL`, es un salto calculado con destinos conocidos (P4);
  - si cambia un opcode entre pocos valores, un `if` sobre ese byte en el lugar;
  - si la región es grande y las entradas muchas, achicar la región a lo que de verdad cambia.
- Bomb Jack `$D9B5` (bucle de 86 bloques con cinco entradas, un `JP` que el juego modifica) es candidato a caso de prueba; falta diagnosticarlo.

### P6. Entradas al medio de un bucle desde otra rutina

- [V] Son 17 en Sir Fred y 13 en Emlyn.
- [V] Separar "el resto de la vuelta" (de la entrada a la cabeza del bucle) sirve sin despacho solo cuando tiene una salida. Antes de `splitEntries` lo cumplían 10 de 57 entradas en bucle en Sir Fred y 22 de 65 en Emlyn; con tres salidas o más había 42 y 29. No se volvió a medir después.
- [I] Para un bucle chico, la entrada puede tener su propia copia del bucle; con los tramos rectos afuera la copia es solo el esqueleto de saltos.
- [I] Para el bucle principal de un juego (9F25: entradas dentro de dos y tres bucles anidados) no veo salida mejor que la etiqueta al principio del método, que es la forma aceptada.
- No planificar sin medir primero cuántas quedan después de P1 y P2 y cuántas tienen una sola salida.

### P7. Tamaño

Hace falta en cuanto entre P2: el método principal de Emlyn queda en 33 KB.

- Arreglar o esquivar los frames de cojen pasados los 32 KB: el límite práctico pasa a 64 KB.
- Medir de qué está hecho el esqueleto (27,8 KB con 251 saltos condicionales en Sir Fred, 33 KB con 621 en Emlyn). [V] En el bytecode de hoy, las llamadas a `pc(...)`, una por instrucción y de 7 bytes, son el 21%.
- Sacar a métodos las regiones de una entrada y una salida, además de los tramos rectos: no agregan despacho y achican el método también para Fernflower.

### P8. La fuente

- [I] Si las entradas que quedan son pocas y el flujo del Z80 es reducible, el bytecode debería quedar reducible y a Fernflower le quedaría solo el problema del tamaño. Se mide con `irr.sh` después de P1 y P2.
- Opciones que Fernando todavía no eligió: (1) seguir arreglando el generador e informar las regiones irreducibles por juego; (2) probar un descompilador actual en lugar del Fernflower de 2015 (`org.jboss.windup.decompiler:decompiler-fernflower:2.3.0.Final`; su API se toca en tres archivos); (3) No More Gotos dentro de Fernflower; (4) un emisor de fuente propio sobre `ControlFlowStructuring`. Recomendé la 1 y la 2 como experimento barato.

### Mejora suelta sobre el diseño de hoy

- [V] La variante C (2 líneas netas 0 en `dispatchEntries`) baja Sir Fred de 610 / 583 a 245 / 218 y Turbo Esprit de 373 / 206 a 279 / 112, con lockstep entero por bytecode y por fuente y un solo test que cambia. No se midió con Emlyn.
- Sirve si la forma de hoy va a vivir un tiempo más, y es parte de la medición de P2.

### Piso estimado [I]

| | hoy | con P2 y P3 (medido) | con P1 | piso |
|---|---|---|---|---|
| Sir Fred | 583 | 67 | unas 30 | entre 20 y 30: entradas al bucle principal desde otra rutina y desde el emulador |
| Emlyn | 318 | 74 | unas 62 | entre 20 y 60, según lo que dé P5 |
| Jet Set Willy | 14 | 6 | 0 | 0 |

Lo que no baja de ahí son las cuatro formas de la sección 1.

### Orden sugerido

1. **P0**: la tabla de todos los juegos.
2. **La medición de P2** (ciclos enteros + tramos + `splitEntries` con regiones y regla C, con Fernflower). Decide si hay un diseño o dos.
3. **P2 y P3** con la variante prudente de pila (`keepLandingTasks`), que no rompe nada al ejecutar.
4. **P1a**, y **P1b** como plan propio. Al terminar P1b se saca `keepLandingTasks`.
5. **P4** (el paso barato puede ir antes).
6. **P5 y P6**: medir, y diseñar con Fernando según los números.
7. **P7** apenas un juego pase los 32 KB; **P8** cuando Fernando decida.

Alternativa: P1b antes de P2. Evita tener `keepLandingTasks` de paso, pero deja lo que más baja para después de lo más incierto.

## 9. Decisiones que son de Fernando

1. **Base del trabajo.** Llevar `sirfred-1118-fase3` a `sirfred-1118` o seguir en la rama. El checkout principal tiene sin commitear un borrador viejo de 3b-1 que la rama reemplaza. **Decidido (2026-12-06):** fast-forward de `sirfred-1118` a `2e7b9cb`; el borrador quedó en un stash.
2. **¿La forma del experimento pasa a ser el diseño del bytecode?** Y si la medición de P2 dice que Fernflower no la descompila: ¿reemplaza igual a la de hoy (se pierde la fuente de los métodos fusionados hasta resolver P8) o conviven un tiempo detrás de propiedades (choca con "nunca una segunda implementación en paralelo")? **Decidido (2026-12-06):** la reemplaza, con saltos directos (sin regiones ni copias), aunque Fernflower no descompile los métodos fusionados.
3. **Regla de pila.** P1b como plan propio, o quedarse con `keepLandingTasks`.
4. **Pista de la fuente.** Cuál de las cuatro opciones de P8, y si "Fernflower descompila todo" sigue siendo condición de cada fase. **Decidido (2026-12-06):** la fuente queda para un plan posterior; ni Fernflower ni el lockstep por fuente son condición de las fases de este plan.
5. **Variante C ahora**, o esperar a P2.
6. **Con qué juegos se verifica cada fase** (propuesta en la sección 11).
7. **Pendientes de limpieza:** la ruta de Dynamite Dan (`testTranslateDynamite`, `translated-games.json` y `nightly/games.txt` apuntan a `dynamitedan/dynamitedan.rzx`; la grabación está en `rzx/dynamitedan.rzx`) y los archivos que cerco reescribió solo en `.cerco/`.

## 10. Huecos conocidos

- [V] **Tres huecos del código commiteado que hoy no se alcanzan** y el experimento destapó: una parte de una sola salida que llama a algo que desenrolla sigue en su salida con el desenrollado pendiente; un `CALL` de una rutina a su propio interior no cuenta como entrada (`isEnteredAt`); `exitOf` trata un `RET` como continuación aunque también vuelve a quien llamó. Los tres están arreglados solo dentro del parche del experimento.
- [V] **El lockstep no mira el anidamiento en Java.** Emlyn deja 6 marcos muertos por partida nueva. Se mide con `depth.sh`.
- [V] **Bomb Jack `$D9B5`** sigue con una región irreducible sin diagnosticar; el reintento la esconde cortando.
- [V] **Emlyn saca su fuente en el quinto de seis intentos**: dos se van en `Code limit reached` (las copias no cuentan para el tope de tamaño), uno en los frames de cojen y uno en memoria de Fernflower.
- [V] **Instrucciones que se pisan** (un salto al medio de un operando, código reescrito): `outline` parte por rangos de direcciones y deja partes sin direcciones si no se las excluye.
- [V] **`ancestorJumps` y `routinesThatMayUnwind` recorren todo el programa**: pedidos por rutina, la traducción no termina. Se calculan una vez por pasada.
- [V] **Solo 6 juegos corridos con el generador actual** (P0).

## 11. Cómo se verifica

Condiciones propuestas para cada fase:

- Batería 356/0 (`RecordedProgramTests`, `RoutinesTests`, `CodeVersionsTest`, `SpectrumApplicationTest`). Si una fase cambia esperados, se lista cuáles y por qué.
- Lockstep entero por bytecode de Sir Fred (21576), Turbo Esprit (36888) y **Emlyn** (71451), más Jet Set Willy y Dynamite Dan (52879) como control: en los controles no cambia nada más que lo que la fase saca.
- Los contadores M1 a M6 por juego, comparados con la corrida anterior (diff de los datos, no del resumen).
- Regiones irreducibles por método (`irr.sh`): no aparecen nuevas.
- Al cerrar cada etapa, todos los juegos de `games.txt`.
- La fuente (Fernflower y lockstep por fuente) según la decisión 4.

Cómo se corre (todo en `~/detodo/spectrum/investigacion/tools/traduccion/nightly`):

| script | para qué |
|---|---|
| `dev.sh build` / `one <test>` / `battery` | compilar, un test, la batería sobre el árbol de trabajo (`TRANSLATOR=<worktree>`) |
| `prepare.sh <dir>` | foto de las clases en un directorio de corrida nuevo. Nunca sobre uno que ya existe |
| `game.sh <dir> <juego>` | traduce un juego sin Fernflower y hace el lockstep por bytecode (`DECOMPILE=1` deja Fernflower; `TRANSLATE="-D..."` pasa propiedades) |
| `check-all.sh <dir> [juegos]` | todos los juegos, cada uno en su JVM |
| `tool.sh <dir> Listing\|Facts ...` | listado grabado de una rutina; hechos del análisis de pila sobre unas direcciones |
| `patches/fase3/tools/blocks-report.sh <clase>` | contadores del bytecode y los cinco métodos más grandes |
| `patches/fase3/tools/dispatch-breakdown.py <javap>` | dónde están los `setNextAddress` (`runTranslated`, métodos de entrada, resto) |
| `patches/fase3/tools/cause-loop.py <javap> <log>` | entradas que quedan, por causa y dentro o fuera de un bucle |
| `patches/fase3/tools/irr.sh <clase>` | métodos con regiones irreducibles en su bytecode |
| `patches/fase3/tools/depth.sh <dir> <juego>` | anidamiento en Java contra la pila del Z80 |
| `patches/fase3/tools/z80loops.py <listado>` | bucles del flujo del Z80 de una rutina y sus entradas |
| `patches/fase3/tools/round.sh <dir nuevo> <nota>` | ronda completa del experimento: los dos juegos, todo apagado, tres baterías y JSW |
| `patches/fase3/tools/experiment.sh <dir> [juegos]` | medir una variante compilada aparte y superpuesta a una foto de clases |

## 12. Lecciones del proceso

- **Verificar con Emlyn siempre.** Dos fases verificadas con dos juegos rompieron el tercero.
- **Contar en el bytecode.** La fuente con métodos sin descompilar da de menos.
- **Un límite de tiempo o un `parsing failure` de Fernflower suele ser un bucle irreducible nuestro.** Se busca con `irr.sh` antes de tocar reintentos o cortes. Los 600 s son de reloj: una suspensión de la notebook da un falso límite de tiempo.
- **Fernflower no da la misma fuente dos veces sobre la misma clase** (números de etiqueta, orden de bloques): se comparan las clases.
- **"Traducción idéntica" no sirve como control** de una fase que saca despacho del principio de los métodos: se mira que no cambie nada más.
- **Las variantes se miden como parche** sobre una foto de clases, sin tocar el árbol de trabajo.
- **Si una traducción tarda de más**, mirar primero en qué está (`jstack`): el arreglo de 85d687d salió de ahí.

## 13. Registro de decisiones y cementerio

Decisiones:

- 2026-12-01 — Copias con tope de 512 bytes y, a la par, partes de una sola salida (Fernando, tras la fase 0).
- 2026-12-05 — Fase 3: 3b-1 y 3b-2 según `wiki/plans/fase3/resumen-3a.md`.
- 2026-12-05 — Emlyn se arregla en el generador (4674cff, 252aefd), no con más cortes ni reintentos.
- 2026-12-06 — Fernando define las formas aceptadas del despacho inevitable (sección 1).
- 2026-12-06 — El experimento de bytecode queda como medición, sin commitear, hasta que Fernando decida.
- 2026-12-06 — El orden de `codeVariantsAt` se commitea aparte (85d687d).
- 2026-12-06 — `sirfred-1118-fase3` se lleva a `sirfred-1118` por fast-forward (Fernando).
- 2026-12-06 — Este plan es solo de bytecode: despacho mínimo para que el código tenga en su mayoría la forma de un programa Java. La fuente va en un plan posterior (Fernando).
- 2026-12-06 — La forma del experimento reemplaza a la de hoy, con saltos directos (Fernando).

Cementerio (no repetir):

- Fusionar ciclos enteros **sin** sacar los tramos rectos → no entra en 64 KB ni lo arma Fernflower. Con los tramos afuera sí entra: es el experimento.
- Escaleras largas de `isNextPC` → traban a Fernflower (b89acfa).
- Copias con tope para las entradas de 9F25 → el tramo a duplicar mide 4716 bytes de mediana; 606 de 635 no entran en 512.
- Rotación entre métodos → la causa 1 pura es chica (11 entradas en Sir Fred).
- 3b-2 como estaba pensada → absorbió una sola tarea: casi todas tienen otra tarea como predecesora.
- Variante A (no contar como entrada el salto de otra parte de la familia) → baja menos que C y deja `$A368_body` de Turbo Esprit sin descompilar.
- Variante B (absorber la tarea en la que la precede) → 610 → 534; la superan los ciclos enteros.
- Copias acotadas y reintentos distintos para Emlyn (`variant-emlynfix`, `variant-emlyn-z`) → no sacaban la fuente; la causa era la reentrada de 252aefd.
- Sacar solo los bloques rectos largos → los de 16 bytes o más son el 29% de los bytes.
- Separar solo el código propio de cada entrada → 172 / 81 y 183 / 81; las regiones por dominadores dan 132 / 67 y 169 / 74.
- Separar una región encabezada por un aterrizaje con la regla de pila de hoy → rompe dos tests al ejecutar.
- Dejar aparte toda tarea con algún aterrizaje en su familia → frena Sir Fred en el cuadro 1.
- Cambiar la estructuración de Fernflower para sacar los `switch` de cabecera → ese `switch` es el recurso de No More Gotos.

## 14. Dónde está cada cosa

- **Plan anterior y notas:** `wiki/plans/entradas-sin-despacho-plan.md`, `-status.md`, `-phase-0..3-complete.md`, `wiki/plans/fase3/resumen-3a.md` y `resumen-3b.md` (punto 9: el experimento).
- **Generador:** `bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/` (`RoutineBytecodeGenerator`, `StateBytecodeGenerator`, `ControlFlowStructuring`) y `routines/src/main/java/com/fpetrola/z80/routines/RoutineManager.java`.
- **Tests:** `translator/src/test/java/com/fpetrola/z80/instructions/tests/` (`RecordedProgramTests`, y `GameBytecodeCreationTests` para los juegos).
- **Parches** (`nightly/patches/fase3/`): `variant-blocks.patch` (el experimento, sobre 85d687d), `variant-nested.patch` (variante C), `variant-a-full.patch`, `variant-b.patch`, `variant-uncle.patch`, `variant-emlyn-z.patch`, `variant-emlynfix.patch`.
- **Corridas** (`nightly/runs/`): `fase3-reentry` (lo commiteado, con Fernflower), `fase3-ref-emlyn-bc` (lo commiteado, por bytecode), `fase3-exp-regions3` (experimento con `splitEntries`), `fase3-exp-regions3-off`, `fase3-exp-regions3-splitonly`, `fase3-exp-blocks-keep2` (`keepLandingTasks`), `fase3-exp-blocks-ff` (Fernflower sobre el experimento), `fase3-order-fix` (verificación de 85d687d), `1118-final3` (noche de referencia, 27 juegos).
- **Grabaciones:** `~/detodo/spectrum/rzx` y `~/detodo/spectrum/rzx-top`.
