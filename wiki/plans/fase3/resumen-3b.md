# Fase 3b: lo que se midió al implementar 3b-1 y 3b-2

Medido el 2026-12-05 sobre `sirfred-1118-fase3`. Artefactos en `nightly/runs/`:

| corrida | qué es |
|---|---|
| `entradas-combinado` | fases 1 + 2 (los números de antes de la fase 3, Sir Fred y Turbo Esprit) |
| `fase3-head` | el generador de edf37bf sobre las clases de 3b-1 (Emlyn antes de la fase) |
| `fase3-3b1f` | 3b-1 (2467c4e); `dd-base` y `dd` son Dynamite Dan con el generador de edf37bf y con 3b-1 |
| `fase3-3b2f` | 3b-1 + 3b-2 (b2ba005) |
| `fase3-diag-stretch` | 3b-2 con una línea `STRETCH` por tarea: qué condición la deja afuera |
| `fase3-diag-emlyn`, `-nocopy`, `-uncle` | Emlyn sin Fernflower: normal, sin copias, y con el parche de prueba del punto 5 |
| `fase3-exp-emlynfix` | Emlyn entero (con Fernflower) con los dos parches de prueba del punto 5 |
| `fase3-exp-emlyn-uncle-nocopy` | Emlyn entero (con Fernflower) con el parche de la recursión y sin copias (`-Dtranslation.copyBytes=0`) |
| `fase3-exp-emlyn-z` | Emlyn entero con `variant-emlyn-z.patch` (recursión, copias que ceden y reintento), y después Sir Fred, Turbo Esprit y la batería con las mismas clases |
| `fase3-exp-nested`, `-a`, `-b` | experimentos C, A y B del punto 4, sin commitear |

[V] = verificado en el código, en el reporte o en la fuente generada; [I] = inferencia.

## 1. Presupuesto de 3b-2: bytes de bytecode por byte Z80

Método: tamaño de cada método generado (último bci de `javap -c -p`) contra los bytes Z80 de su rutina (líneas `{inicio:fin} -> [bloques]` del reporte), sobre la corrida de 3b-1.

| dato | Sir Fred | Turbo Esprit |
|---|---|---|
| bytecode por byte Z80, todas las rutinas | 15,3 (p50 14,1; p90 21,8; p99 37,7) | 17,0 (p50 17,1; p90 27,5; p99 58,6) |
| cabeza más grande: estimación del plegado → bytecode | 9F25: 1168 → 17.858 (15,3) | 9586: 636 → 9.987 (15,7) |
| peor cabeza (bytecode / estimación) | — | 9B08: 61 → 1.574 (25,8) |
| peor conjunto de tareas de un plegado (bytecode / bytes Z80) | 9CFD: 42 → 953 (22,7) | A368: 154 → 6.947 (45,1) |

- [V] La estimación del plegado (`foldedBytes`: bytes propios de la cabeza + 4 por tarea + 2 por salida) predice el bytecode de la cabeza con una razón de 10 a 26.
- [V] El límite duro es el de cojen: un salto hacia adelante de más de 32K escribe frames inválidos, y una cabeza no se puede cortar. Con la peor razón medida (45) entran 32768 / 45 = 728 bytes Z80. De ahí `translation.headBytes` = 700: la cabeza, con sus bloques de llamada y lo que absorbe, no pasa de 700 bytes estimados.
- [V] La única razón más alta es la de una tarea de 1 byte (0C55 de Sir Fred: 60 de bytecode), que es el costo fijo de un método y no escala con el tamaño.
- [I] Es una cota empírica de dos juegos. Si un juego la pasa, cojen falla al generar (no traduce mal en silencio) y se baja la propiedad.
- [V] Con ese tope 9F25 (1168) no absorbe nada. No cuesta nada hoy: ninguna tarea de 9F25 cumple la condición de 3b-2 (punto 2).

## 2. Qué tareas puede absorber la cabeza (3b-2)

- [V] Una tarea sigue despachada mientras algo que no sea ella misma salte a su entrada: `RoutineBytecodeGenerator.entriesOf` usa `isEnteredAt(parte, ...)`, que cuenta cualquier `callers` fuera de la parte, también los de la cabeza y los de las hermanas.
- [V] Por eso "tarea como etiquetas en la cabeza" solo saca despacho cuando el único predecesor es código propio de la cabeza. Si el predecesor es otra tarea, la entrada pasa a ser una dirección de la cabeza a la que salta una parte, y `entriesFromOutside(cabeza)` la sigue despachando (y le agrega un método de entrada con su `setNextAddress`).
- [V] 9F25 (121 tareas): 59 con una salida, 67 con un destino, 75 con un solo predecesor, 33 con un predecesor y una salida, 37 con un predecesor y un destino. En todas el predecesor es otra tarea. Solo dos tareas no tienen tarea predecesora: 400C (entra el emulador: causa 5) y 8F2A (una hermana sale a su interior, 8F2B).

Qué pasó con cada tarea que llegó a evaluarse (las de un plegado cuya cabeza tiene lugar; `fase3-diag-stretch`):

| resultado | Turbo Esprit (24 tareas) | Sir Fred (4 tareas) |
|---|---|---|
| absorbida | 1: E4CC (186 bytes) en la cabeza E48C | 0 |
| le entra algo que no es el código de la cabeza (otra tarea, otra rutina, un aterrizaje) | 21 (11 de ellas con un solo destino) | 2 (E81E, B7DB) |
| la llama un `CALL` | 1: 97C7 | 1: 9D3A |
| sigue en más de un lugar, sin otra traba | 1: 80E4 | 1: 0C6B |

- [V] Las 121 tareas de 9F25 no llegan a evaluarse: la cabeza ya pasa el tope (1168 > 700).
- [V] Efecto medido de 3b-2: Turbo Esprit `isNextPC` 207 → 206 y 10 `case` menos (416 → 406); `setNextAddress` igual (373). Sir Fred igual (610/583). Emlyn igual (474/341 en el bytecode): sus líneas `LOOP` y `CUT` son las mismas que con 3b-1, no absorbe ninguna tarea.
- [V] La condición que deja afuera a casi todas es la de 3b-2 misma (un solo predecesor, que sea código de la cabeza): 21 de 24 en Turbo Esprit. No es el presupuesto.

## 3. Dónde queda el despacho después de 3b-1

Conteo sobre la fuente generada de `fase3-3b1f`. En Emlyn la fuente no tiene `$BA29_body` (Fernflower no lo descompiló, punto 5); el total entre paréntesis es el del bytecode, que sí lo tiene (`javap`, sitios de llamada; en Sir Fred y Turbo Esprit da igual a la fuente).

| dónde | Sir Fred `setNextAddress` / `isNextPC` | Turbo Esprit | Emlyn |
|---|---|---|---|
| total | 610 / 583 | 373 / 207 | 362 / 254 (474 / 341) |
| `runTranslated` (entradas por el medio desde el despacho global) | 78 / 0 | 65 / 0 | 83 / 0 |
| métodos de entrada (`setNextAddress(X); $rutina()`) | 75 / 0 | 104 / 0 | 78 / 0 |
| `$9F25_body` | 404 / 496 | — | — |
| `$E0F0_body` (no es plegado: bucle con entradas desde otras rutinas) | — | 78 / 78 | — |
| `$A368_body` | — | 21 / 29 | — |
| `$c0_9BBF` | — | — | 152 / 158 |
| `$BA29_body` (solo en el bytecode) | — | — | 112 / 87 |
| resto | 53 / 87 | 105 / 100 | 49 / 96 |

- [V] `$9F25_body` tiene seis despachos de cabecera anidados: 139, 136, 132, 31, 30 y 27 casos. Dentro de ellos están 383 de sus 404 `setNextAddress` y 495 de sus 496 `isNextPC`. Antes de 3b-1 eran siete (el del principio del método, 139 casos, es el que sacó 3b-1).
- [V] Cada cabecera consume la entrada con `isNextPC(X)` y la vuelve a poner con `setNextAddress(X)` para pasársela a la cabecera de la región de adentro: es el mismo par sin efecto que saca 3b-1, pero entre cabeceras. La línea de 3a que decía que esos despachos no tenían `setNextAddress` estaba mal.
- [V] `$E0F0_body` tiene 13 despachos anidados con el mismo patrón (77 / 77 adentro).

## 4. Experimentos (no commiteados)

Parches en `nightly/patches/fase3/`. Cada uno se compiló aparte y se superpuso a las clases de una corrida; ninguno está en la rama. C se midió sobre 3b-2 tal como quedó; A y B sobre una versión de 3b-2 anterior a su último arreglo (la tarea cortada en partes).

| | qué cambia | Sir Fred | Turbo Esprit | lockstep | sin descompilar | batería |
|---|---|---|---|---|---|---|
| 3b-2 (lo commiteado) | — | 610 / 583 | 373 / 206 | entero, bytecode y fuente | 0 | 354/0 |
| C, `variant-nested.patch` | la regla de 3b-1 en todas las cabeceras de región: una cabecera no consume ni vuelve a poner la entrada que va a despachar la cabecera de adentro | 245 / 218 | 279 / 112 | entero, bytecode y fuente, en los dos | 0 | cambia el esperado de un test, que pierde un par; el resto pasa |
| A, `variant-a-full.patch` | `isEnteredAt` deja de contar como entrada el salto de otra parte de la misma familia que sigue en esa dirección | 410 / 300 | 355 / 178 (bytecode) | entero por bytecode en los dos; por fuente no se corrió | Turbo Esprit 1: `$A368_body` | 354/0 |
| B, `variant-b.patch` | una tarea también se absorbe en la tarea que la precede, no solo en la cabeza | 534 / 478 | 373 / 206 | entero por bytecode en los dos; por fuente no se corrió | 0 | 353/0 (sus 353) |

- [V] C son 2 líneas de `RoutineBytecodeGenerator.dispatchEntries` (neto 0): la cabecera de la entrada se calcula también cuando el despacho es el de una cabecera (`from != -1`), y en ese caso el `case` se queda. Destinos distintos de `setNextAddress`: Sir Fred 199 → 107, Turbo Esprit 129 → 124. Regiones irreducibles: 0 en los dos.
- [V] Con C `$9F25_body` pasa de 404 / 496 a 47 / 139 y `$E0F0_body` de 78 / 78 a 12 / 12. Lo que queda son sobre todo las entradas por el medio: en Sir Fred `runTranslated` 78 y métodos de entrada 75 (153 de 245); en Turbo Esprit 65 y 104 (169 de 279).
- [V] El test que cambia con C es `aPartOfALoopNeverCallsItsSiblingsEvenWhenTheyLoopAmongThemselves`: su esperado pierde `isNextPC(0x8300); setNextAddress(0x8300);` y nada más.
- [V] A baja menos que C y rompe un criterio: en Turbo Esprit Fernflower deja de descompilar `$A368_body`. A368 es la cabeza de un plegado (las mismas 10 tareas que sin A) y una cabeza no se puede cortar, así que el reintento no lo arregla (`CUT {A368:A388} stays`). En Sir Fred `$9F25_body` pasa a 204 / 213.
- [V] B absorbe 40 tareas de Sir Fred en su tarea predecesora (ninguna en la cabeza) y la única de Turbo Esprit que ya absorbe 3b-2. En Sir Fred `$9F25_body` pasa a 333 / 391, los casos de `runTranslated` de 138 a 132 y las entradas por el medio de 78 a 72; destinos distintos 199 → 160.
- No se midió: C con Emlyn y con los controles JSW y Dynamite Dan; B y C juntos; A y C juntos.

## 5. Emlyn: dos fallas de las fases 1 y 2, arregladas después de la fase

- [V] Con el generador de edf37bf (`fase3-head`) Emlyn traduce (6 intentos) pero no pasa: por bytecode `StackOverflowError` en el cuadro 19509; por fuente se detiene en el cuadro 7994 con `not decompiled` (`$BA29_body`). Con 3b-1 (`fase3-3b1f`) pasa lo mismo, igual hasta en la cantidad de instrucciones (96.826.584): mismos reintentos, mismos cortes, mismas dos regiones irreducibles (`$9AF7`, `$BA29_body`). 3b-1 no lo causa ni lo cambia.
- [V] En la noche de referencia (a888f54, `1118-final3`) Emlyn hizo 71451 cuadros por bytecode y su fuente salió entera al cuarto intento. Hoy gasta los seis y no sale (tabla del punto b).
- [V] Con los dos arreglos (4674cff y 252aefd, `fase3-reentry`) Emlyn hace los 71451 cuadros por bytecode y por fuente, y su fuente sale entera en el quinto intento.

Son dos fallas con dos causas:

**a. Recursión (bytecode).** `$C673 → $CCC1 → $BA29 → $BA29_body → … → $C673`, una vuelta por cada vuelta del bucle del juego.

- [V] La Fase 2 saca primero las partes de una sola salida. En el primer corte de BA29 saca D2A0 (`D2A0->[B42A]`). En la noche de referencia D2A0 no era una parte: la clase de entonces no tiene `$D2A0`, y sí tiene `$C673` y `$CCC1`.
- [V] Después del error de frames de cojen se corta C673, que ya es una parte de BA29, en CCC1 y C764. En la estructura de una parte sus hermanas son nodos sin sucesores; D2A0 solo se alcanza desde CCC1, así que queda dentro de su región dominada y el salto de CFFE a D2A0 no figura entre las salidas de CCC1.
- [V] Al generar CCC1, `tailJump` no encuentra ni una salida ni una parte de su familia (`partEntries` tiene a las hijas y a las hermanas, no a las hermanas de la madre) y cae en `jumpInto` → `enter`: `setNextAddress(D2A0); $BA29()`. Es la cabeza de la familia llamada desde adentro de sí misma.
- [V] No depende de Fernflower ni de las copias. Sin Fernflower (sin los cortes de "sin descompilar") la misma recursión revienta en el cuadro 15795 (`fase3-diag-emlyn`), y además con `-Dtranslation.copyBytes=0` en el 15466 (`fase3-diag-emlyn-nocopy`); las dos veces en pc D2A0.

- [V] Prueba (`fase3-diag-emlyn-uncle`, parche `nightly/patches/fase3/variant-uncle.patch`, sin commitear): si al cortar una parte el salto a una hermana de esa parte cuenta como salida de la parte hija, y la madre pasa esa salida para arriba en vez de llamar a su hermana, Emlyn hace los 71451 cuadros por bytecode. En el reporte CCC1 pasa a tener la salida D2A0 (dos veces) y C764 la salida B3C4, que antes no figuraban. Son 5 líneas en `ControlFlowStructuring` (constructor y `exitsOf`) y una en `RoutineBytecodeGenerator.goOn`.
- [V] Batería con el parche: 350/0 sobre las clases de 3b-1 y 354/0 sobre las de 3b-2; ningún test cambia.
- [V] En Sir Fred y Turbo Esprit no cambia nada: el parche solo actúa cuando se corta una parte, y ahí no pasa (Sir Fred no corta ninguna rutina; Turbo Esprit corta una sola, AB52, que es una rutina entera). Con `variant-emlyn-z.patch`, que lo incluye, las dos clases salen idénticas byte a byte a las de 3b-2.
- [V] No agrega despacho: con los mismos cortes Emlyn pasa de 439/317 a 437/317 en el bytecode sin Fernflower, y de 474/341 a 472/341 con Fernflower (`fase3-exp-emlynfix`).
- [V] **Commiteado en 4674cff**, de otra forma que el parche y con el mismo corte: `outlines` deja a las hermanas de la rutina fuera de las regiones (una línea, sin tocar el constructor ni `exitsOf`; con el parche el constructor pasaba las 40 líneas que admite cerco), y `goOn` solo sigue en código propio o en una parte propia: lo demás va por `tailJump`, que devuelve la salida declarada. Test `aPartOfAPartThatGoesOnAtASiblingOfItsParentReturnsThere`, rojo con `11 translated routines nested in Java for 0 words on the Z80 stack`. Con ese arreglo solo: batería 355/0, clases de Sir Fred y Turbo Esprit idénticas a las de 3b-2 y Emlyn con 71451 cuadros por bytecode (`fase3-uncle`; con la forma commiteada, `fase3-uncle2`, la clase de Emlyn sale idéntica byte a byte).

**b. Fuente sin descompilar.** El método que no sale es siempre `$BA29_body`, de la rutina más grande del juego (7D9E:DE53, 3842 bytes Z80). Motivo de cada intento, por corrida:

| corrida | 0 | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|---|
| noche de referencia (`1118-final3`) | frames | memoria `$94AA` `$963E`; tiempo | tiempo | bien | | |
| edf37bf, 3b-1 y 3b-2 | 64 KB | 64 KB | frames | tiempo | tiempo | irreducible |
| `fase3-exp-emlynfix` | 64 KB | 64 KB | frames | tiempo | tiempo | irreducible; memoria `$963E` `$9667` |
| `fase3-exp-emlyn-uncle-nocopy` | frames | memoria `$963E` `$9AF7` `$BA29_body`; se rinde | | | | |
| `fase3-exp-emlyn-z` | frames | sin fuente | memoria `$963E`; tiempo | tiempo | irreducible; ya no se puede cortar | |
| `fase3-reentry` (4674cff + 252aefd) | 64 KB | 64 KB | frames | sin fuente | bien | |

Donde no se nombra un método es `$BA29_body`. *64 KB*: `Code limit reached`, un método pasó los 65535 bytes. *frames*: `Inconsistent stackmap frames`, el salto largo de cojen en un método de más de 32K. *memoria*: `OutOfMemoryError` de Fernflower con 3 GB de heap. *tiempo*: `Processing time limit exceeded`, los 600 s por método de `Decompiler`; aparece como `UnsupportedOperationException` porque Fernflower corta el hilo con `Thread.stop`, que el JDK ya no tiene. *irreducible*: `parsing failure!`. *sin fuente*: Fernflower no devolvió la clase ni señaló un método, y el bucle corta la rutina más grande sin imprimir el motivo.

- [V] En la noche de referencia (a888f54) `$BA29_body` se quedó sin tiempo dos veces y después del segundo corte salió: fuente con 0 métodos sin descompilar. Esa noche Emlyn se verificó solo por bytecode; el lockstep por fuente no se corrió.
- [V] Desde las fases 1 y 2 también se queda sin tiempo dos veces, y la versión siguiente ya no sale: tiene una región irreducible (`parsing failure!`). Pasa en las cinco corridas que llegan hasta ahí.

*Las copias hacen pasar el límite de 64 KB y gastan dos intentos.*

- [V] Los dos `Code limit reached` salen de las copias: con `-Dtranslation.copyBytes=0` no aparecen y el primer intento falla por los frames de cojen, como en la noche de referencia.
- [V] Sin copias los dos métodos más grandes ya están cerca del límite de 65535 bytes: `$963E` tiene 60385 de bytecode (rutina 963E:A681, 3478 bytes Z80: 17,4 por byte) y `$BA29_body` 59412 (7D9E:DE53, 3842 bytes: 15,5 por byte). El presupuesto de copias es un cuarto de la rutina (869 y 960 bytes Z80, unos 15 KB de bytecode) y el tope de tamaño de una rutina (`translation.methodBytes`, 4000) no lo cuenta.
- [V] Cuando falla por `Code limit reached` se corta la rutina más grande en bytes Z80 (`splitBiggestRoutine`), no la que pasó el límite: cojen no dice cuál fue. Los dos cortes son 7D9E:DE53 (intento 0) y 963E:A681 (intento 1), las dos únicas rutinas de Emlyn de más de 3200 bytes. Sir Fred no tiene ninguna de más de 2000 y Turbo Esprit una sola (AB52:E97A, 2536), por eso no lo vieron.

*El cupo no es todo: sin gastar esos intentos tampoco sale.*

- [V] `fase3-exp-emlyn-z` (`variant-emlyn-z.patch`: el parche de la recursión; las copias de una rutina acotadas a lo que le falta para llegar a 4/5 de `methodBytes`, así que las dos rutinas de más de 3200 bytes no copian nada; y el reintento sigue si se pudo cortar al menos uno de los métodos que fallaron): 71451 cuadros por bytecode y ningún `Code limit reached`. La fuente queda igual: `$BA29_body` sin descompilar, cuadro 7994. Después del intento sin fuente pasó por tres versiones, cada una con un corte más (tiempo, tiempo, irreducible), y la última ya no se puede cortar (`CUT {93CB:CD1A} ... stays`). `$963E` falló una vez por memoria y con un corte salió.
- [V] La clase final de esa corrida tiene las mismas dos regiones irreducibles que la de 3b-2 (`$9AF7` y `$BA29_body`); el método más grande mide 24091 bytes. Una región irreducible no alcanza para que Fernflower falle: la clase final de la noche de referencia tiene dos (`$94AA` y `$9AF7`) y las descompiló; la de `$9AF7` está en todas las corridas, con el mismo bytecode.
- [V] Sin copias y sin cortar, `$BA29_body` no tiene ninguna región irreducible (intento 1 de `fase3-exp-emlyn-uncle-nocopy`).
- [V] Separar copias de partes de una sola salida no hizo falta: la región la arma otra cosa (bloque siguiente).
- [V] Sir Fred y Turbo Esprit con `variant-emlyn-z.patch`: sus clases salen idénticas byte a byte a las de 3b-2 (599189 y 796128 bytes), con lockstep entero por bytecode (21576 y 36888 cuadros) y batería 354/0. Las fuentes difieren en 66 líneas de 58215 y en 18 de 60403 (números de etiqueta y el orden de dos bloques): es lo que Fernflower cambia de una corrida a otra sobre la misma clase.

*La región irreducible la arma una reentrada que no pasa por la cabecera.*

- [V] En las clases finales de 3b-2 y de `fase3-exp-emlyn-z`, la región irreducible de `$BA29_body` (106 bloques) tiene tres entradas: las dos cabeceras de región del bucle principal (dos `switch` sobre `nextAddress`) y C08E, adonde el despacho del principio del método salta derecho (`case 49294`: `isNextPC(C08E)` y `goto` a su etiqueta).
- [V] C08E es la vuelta de la llamada de C08B. Con los cortes, C08B queda en una parte de BA29 que sale por esa llamada y C08E en el código propio de la cabeza: es una de las reentradas que el cuerpo despacha al principio desde 3de43cc (`returnsOfCallsInTakenByNonLocalReturns(…, ofItsParts)`), pero no estaba entre las entradas que se le pasan a `ControlFlowStructuring`. Para la estructura no era una entrada del bucle, así que el principio no la mandaba a la cabecera. En el reporte figura como `ENTRY BA29 C08E cause=2,3` en los primeros intentos y como `cause=2` desde que la rutina se corta.
- [V] Simulado sobre el bytecode de las dos clases: con ese único salto desviado a la cabecera, `irreducible.py` da 0 regiones irreducibles en `$BA29_body`.
- [V] La falla es anterior a las fases 1 y 2: 3de43cc está en el generador de la noche de referencia, cuya clase tiene el mismo `case 49294` al principio de `$BA29_body` y ninguna región irreducible en ese método. La destapó el cambio en qué se corta.
- [V] **Commiteado en 252aefd.** Todo lo que el principio del método despacha (entradas desde afuera, entradas de sus partes y reentradas) es entrada de la estructura, y la cabecera de una región despacha hacia una parte las mismas direcciones que el principio: es una sola lista (`dispatched`). Test `theReturnOfACallAPartWentOutThroughIsEnteredThroughTheHeaderOfItsLoop`: con el generador viejo Fernflower resuelve el bucle irreducible duplicando el tramo de la vuelta, que aparece dos veces en el cuerpo.
- [V] Resultado (`fase3-reentry`, batería 356/0): Emlyn hace 71451 cuadros por bytecode y por fuente, con 0 métodos sin descompilar y 456/333 en la fuente y en el bytecode. `$BA29_body` queda sin región irreducible; la única de la clase es la de `$9AF7`, la de siempre. Sir Fred, Turbo Esprit, JSW y Dynamite Dan salen con clases idénticas byte a byte a las de 3b-2 (Sir Fred 21576 y Turbo Esprit 36888 cuadros por bytecode y por fuente, Dynamite Dan 52879 por bytecode).
- [V] Los dos `tiempo` eran la misma región: con el bucle reducible Fernflower ya no se queda sin los 600 s en `$BA29_body`. Muestreando su hilo cada 20 s en esa corrida, estuvo dentro de `codeToJava` en 9 muestras entre las dos descompilaciones (unos 3 minutos), 7 de ellas en `DomHelper.parseGraph`.
- [V] El intento `sin fuente` que queda es memoria de Fernflower, no estructura. Repitiendo la corrida con el reintento imprimiendo los avisos también cuando no hay fuente (`fase3-exp-nosource`, sin commitear; la clase final sale idéntica), ese intento da `OutOfMemoryError` en `SSAUConstructorSparseEx.ssaStatements` (el análisis de variables, desde `StackVarsProcessor.simplifyStackVars`) sobre `$BA29_body`; en la corrida verificada el mismo intento no nombró ningún método. El reintento corta la rutina y el siguiente sale: en la clase final `$BA29_body` mide 18033 bytes y el método más grande, `$963E`, 24091.

*Sin copias en ninguna rutina, Fernflower se queda sin memoria y el reintento se rinde.*

- [V] `fase3-exp-emlyn-uncle-nocopy` (el parche de la recursión, `-Dtranslation.copyBytes=0`): 71451 cuadros por bytecode. En el intento 1 Fernflower da `OutOfMemoryError` en `$963E` y en `$BA29_body`, los dos de 60 KB, y arrastra a `$9AF7`, la cabeza de un plegado, de 22 bytes.
- [V] `$9AF7` no se puede cortar (`CUT {9AF7:9B0C} stays`: una cabeza no se corta) y el reintento solo sigue si se pueden cortar todos los métodos que fallaron (`allMatch` en `BytecodeGeneration.getDecompiledSource`): se rinde ahí, con 3 métodos sin descompilar y `$BA29_body` sin cortar. En la noche de referencia las tres rutinas que fallaron en el intento 1 se podían cortar.

*La otra prueba.*

- [V] `fase3-exp-emlynfix` (`variant-emlynfix.patch`: el parche de la recursión más las copias acotadas a lo que le falta a la rutina para llegar a `methodBytes`): 71451 cuadros por bytecode, pero siguen los dos `Code limit reached` y la fuente queda sin descompilar (cuadro 7994). Batería con ese parche: 354/0, ningún test cambia.
- [I] Por qué no alcanzó: el tope de 4000 supone 16,4 bytes de bytecode por byte Z80 y `$963E` gasta 17,4. Los 522 bytes de copias que le deja ese parche son unos 9 KB más y lo vuelven a pasar.

## 6. Controles JSW y Dynamite Dan

- [V] La fila de control del plan (0 / 0) se midió sobre las fuentes del catálogo. Las traducciones de hoy tienen despacho: con el generador de edf37bf JSW da 24 / 18 y Dynamite Dan 53 / 34.
- [V] Con 3b-1 JSW da 20 / 14: la única diferencia son 4 pares `isNextPC(X); setNextAddress(X);` al principio de `$34463_body`.
- [V] Con 3b-1 Dynamite Dan da 44 / 25: con las etiquetas normalizadas la diferencia son 30 líneas que salen (9 pares y el armazón de sus `case`) y ninguna que entra. Lockstep entero por bytecode con los dos generadores (52879 cuadros).
- [V] Es el efecto buscado de 3b-1, no un cambio colateral: "traducción idéntica" ya no se puede cumplir al pie de la letra en una fase que saca despacho del principio de los métodos.
- [V] La grabación de Dynamite Dan está en `/home/fernando/detodo/spectrum/rzx/dynamitedan.rzx`. `testTranslateDynamite`, `translated-games.json` y `nightly/games.txt` todavía apuntan a `dynamitedan/dynamitedan.rzx`, que ya no existe; el control se corrió con una subclase de prueba fuera del repo.

## 7. Fernflower: qué falla y dónde gasta el tiempo

Medido para decidir si conviene reemplazar la estructuración de Fernflower (idea del usuario: los algoritmos de No More Gotos). No hay código de esto.

- [V] El traductor usa `org.jboss.windup.decompiler:decompiler-fernflower:2.3.0.Final`, el reempaquetado de Windup del Fernflower de JetBrains de 2015. Su API se toca en tres archivos: `Decompiler` (137 líneas), `SimpleBytecodeProvider` y `SimpleResultSaverFor`.
- [V] Noche de referencia (a888f54, 27 juegos): 18 salen al primer intento y 26 terminan con todos los métodos descompilados (a Sir Fred le quedaba uno). De los 9 con reintentos, 6 tienen `CODE LIMIT`, que es nuestro (64 KB por método o los frames de cojen): Emlyn, Lords of Midnight, Skool Daze, Target Renegade, Turbo Esprit y Zynaps. Los que tienen una falla de Fernflower son cuatro: `parsing failure` en Bomb Jack (`$D9B5`) y Dizzy (`$D563_body`), límite de tiempo en Sir Fred, y límite de tiempo y memoria en Emlyn.
- [V] Emlyn con el generador de 252aefd (`fase3-reentry`): la traducción tarda 44 minutos (73 antes). El hilo de Fernflower estuvo descompilando un método en 9 de las 132 muestras tomadas cada 20 s: 5 seguidas en `DomHelper.parseGraph` y una en `StackVarsProcessor.simplifyStackVars` en el cuarto intento (21:44:50 a 21:46:31, el que no devuelve fuente), y 3 en el quinto. El resto del tiempo son las cinco generaciones del traductor.
- [V] Dizzy con ese generador (`fase3-exp-nosource`): ninguna región irreducible y ninguna falla de Fernflower; fuente entera y 129800 cuadros por bytecode. El único reintento son los frames de cojen.
- [V] Bomb Jack con ese generador: `$D9B5` (8591 bytes) sigue con una región irreducible, un bucle de 86 bloques con cinco entradas (DA14, DA39, DA8D, E526 y un bloque del generador), y Fernflower sigue dando `parsing failure` en el primer intento. El reintento corta la rutina y la fuente sale entera; 127371 cuadros por bytecode.
- [V] Para esa rutina el generador informa una sola entrada despachada (`ENTRY D9B5 DE93 cause=5`): la estructura no ve ese bucle como una región de varias entradas. La rutina llama a E4D0 y E506, cuyo código sigue en tramos que son de la propia D9B5 (E4ED y E526), y E4ED termina en un `JP` que el juego modifica.
- [I] Bomb Jack es candidato a ser otro caso de lo de Emlyn: una vuelta que el generador emite (acá, por dónde sale la rutina llamada) y que la estructura no conoce. Falta diagnosticarlo.
- [V] En los tres métodos mirados, la falla de estructura de Fernflower va con un bucle irreducible en el bytecode: donde el bucle dejó de serlo (Emlyn) o ya no está (Dizzy), la falla desapareció. Ninguno era un bucle reducible con `break` o `continue` que Fernflower no supiera armar.

## 8. El flujo del Z80 es casi todo reducible: el despacho viene de cortar por tamaño

Medido por la pregunta del usuario: si el problema es el tamaño del método o que el juego tiene saltos cruzados. No hay código de esto.

- [V] Método (`nightly/patches/fase3/tools/z80loops.py`): sobre el listado grabado de la rutina (`Listing`), los saltos internos son aristas, un `CALL` sigue en la instrucción siguiente, y `RET` y los saltos afuera salen. Los bucles se cuentan anidados, por componentes fuertemente conexas.
- [V] Sir Fred, ciclo de 9F25 (la cabeza y sus 121 tareas): 1721 instrucciones, 4099 bytes. 11 bucles, todos con una sola entrada.
- [V] Emlyn, rutina 7D9E:DE53 antes de cortarla: 3524 instrucciones, 8024 bytes. 52 bucles, 48 con una sola entrada; los otros 4 miden 89, 82, 38 y 12 bytes (4, 2, 2 y 2 entradas). Contando las 10 entradas desde afuera se suma uno de 221 bytes.
- [V] Tamaño: a 15,3 bytes de bytecode por byte Z80 (punto 1), la rutina de Emlyn son unos 123 KB. El ciclo de Sir Fred queda entre 46 KB (lo que suman hoy los métodos de sus tareas) y 63 KB (con la razón media). El límite es 64 KB por método, y 32 KB en la práctica por los frames de cojen. El método más grande que Fernflower descompila hoy mide 24 KB (`$963E` de Emlyn).
- [V] Bloques rectos de la rutina de Emlyn (tramos sin salto ni destino de salto adentro; un `CALL` no corta): 1011, mediana 6 bytes, p90 15, máximo 124. De 32 bytes o más hay 15, con el 9% de los bytes; de 16 o más, 92 con el 29%; de 8 o más, 344 con el 61%.
- [I] Extraer a métodos los bloques rectos de 8 bytes o más dejaría esa rutina en unos 49 KB (el resto a 15,3, más 4 bytes por bloque extraído); extraerlos todos, en un esqueleto de unos 14 KB con 1011 métodos. Extraer solo los de 16 o más deja unos 87 KB.
- [V] Las piezas de una sola salida que `outlines` encuentra hoy en esa rutina son 13 y suman 771 bytes. Las que hubo que cortar después tienen entre 11 y 23 salidas.
- [V] De qué está hecho el bytecode de Sir Fred (368.753 bytes): 11.260 llamadas a `pc(...)`, una por instrucción y de 7 bytes cada una, son el 21%.
- [I] En estas dos rutinas el despacho de hoy viene de cortar por tamaño, de las entradas desde afuera y de los aterrizajes; no de bucles con varias entradas del juego.
