# Plan de la fuente: que todos los juegos se descompilen a Java válido y correcto

Fecha: 2026-12-15. Rama `sirfred-1118`, sobre `a91561d`. Sigue a `despacho-minimo-plan.md` y se apoya en
`wiki/workshop/fuente-regiones-irreducibles.idea.md` (la idea, escrita con Fernando el 2026-12-09) y en
`despacho-minimo/reescrito-y-bucles.md` sección 4 (la tabla por región).

Marcas: **[V]** medido o leído en el código; **[I]** inferido, sin medir.

## 0. Objetivo y alcance

- **Objetivo:** por cada juego que se traduce, una fuente Java sin métodos sin descompilar, que `javac` compila y que
  recompilada llega al mismo cuadro que el bytecode.
- **No se toca lo ya decidido:** saltos directos, ciclos enteros en un método, tramos rectos como métodos y entradas
  separadas. El bytecode que corre sigue igual; no vuelven ni el despacho global ni la emulación.
- **Fuera de alcance:** que Batman y Avalon se traduzcan, y que Saboteur 2, Rebelstar y Ant Attack pasen su grabación
  por bytecode. Para estos tres la meta es que la fuente llegue al mismo cuadro que su bytecode.

## 1. Lo que se midió para este plan

Dos juegos de clases: las **descompilaciones** de la primera tabla son sobre `nightly/runs/rt-min5/work` (`a91561d`)
y los **conteos** de regiones, bloques y cabezas son sobre `nightly/runs/rt-entry3/work` (el paso 2 de despacho, en
revisión sin commitear), salvo donde se dice otra cosa. El Fernflower del proyecto con `lit=1 asc=1`,
`-Xmx1500m`, por `slot.sh`. Prototipo suelto con ASM, sin tocar el repo.

**El prototipo:** recibe la clase terminada y deja cada bucle con una sola entrada. Si la primera vuelta parcial es
chica (hasta 60 instrucciones de la JVM), la copia. Si no, pone un `int` local que se mira solo en la cabeza del bucle.

| Juego | Clase de hoy | Clase reducida | `javac` | Lockstep de la fuente recompilada |
|---|---|---|---|---|
| Bruce Lee | 2 métodos fallan (`parsing failure`), 24 s | **0 fallan**, 11 s | 0 errores | **31264, completo, 0 emulado** [V] |
| Quazatron | 1 falla, 26 s | **0 fallan**, 32 s | 0 errores | **completo, 0 emulado** [V] |
| Manic Miner | sin medir | **0 fallan**, 35 s | 0 errores | **completo, 0 emulado** [V] |
| Turbo Esprit (`rt-entry3`) | sin medir | **0 fallan**, 20 s (38 regiones, el que más tiene) | 0 errores | **completo; 487 emuladas, las mismas que el bytecode** [V] |
| Skool Daze (`rt-entry3`) | sin medir | sin memoria: no entrega la clase, 90 s | — | — |
| Emlyn | sin medir | fallan `$BA29` (memoria) y `$BA2B` (arrastrado por la memoria), 130 s | 0 errores | corre hasta el cuadro 7994, donde entra al método que falta [V]. Con `rt-entry3` la memoria se lleva la clase entera |
| Sir Fred | sin medir | falla solo `$9F25` (límite de 300 s) | 0 errores | corre hasta el método que falta [V] |
| Wally | 0 fallan, 10 s (tiene 4 regiones chicas) | sin medir | — | — |
| Rebelstar | 0 fallan, 10 s (no tiene regiones) | — | — | — |

- [V] **La clase reducida es el mismo programa:** lockstep por bytecode completo en Bruce Lee, Emlyn y Sir Fred, con 0
  instrucciones emuladas. Emlyn, también sobre las clases de `rt-entry3`.
- [V] **Las 30 clases quedan con 0 regiones irreducibles.** En total hicieron falta 125 copias (3578 instrucciones de
  la JVM) y 312 cabezas con variable. El tamaño crece poco en casi todos (Emlyn `$93CB`: de 32.082 a 32.732 bytes). El
  peor es Skool Daze `$7DEA`, de 21,8 a 28,5 KB, por una región con 59 entradas.
- [V] **El paso 2 ayudó a Emlyn:** la región que ocupaba todo el método principal ya no está. El método (ahora `$93CB`)
  sigue teniendo 2355 bloques, y Fernflower se queda sin memoria igual, con 1500 MB.
- **Lo que queda es tamaño** [V], **y parece que pesan más los bloques que los bytes** [I, por esta tabla]:

| Método (reducido) | Bytes | Bloques | Resultado |
|---|---|---|---|
| Quazatron `$C700` | 16.559 | 471 | pasa |
| Manic Miner `$8636` | 20.328 | 489 | pasa |
| Emlyn `$9B23` | 19.004 | 152 | pasa |
| Sir Fred `$9F25` | 30.040 | 2184 | 300 s en `DomHelper.findGeneralStatement` (armar la estructura) |
| Emlyn `$BA29` | 32.903 | 2372 | pasa la estructura; se queda sin memoria en `SSAUConstructorSparseEx` (variables) |
| Saboteur 2 `$88A8` | 45.628 | 3269 | sin medir; se espera que falle [I] |

- [V] **Una parte de esos bloques la ponemos nosotros.** `InstructionsBytecodeGenerator.returnedFrom` escribe, después
  de cada `CALL` que empuja su retorno, dos lecturas de `SP`, una resta, dos `if` y un `pop`: unas 8 líneas de fuente
  por llamada. Hay 263 lecturas de `SP()` en `$9F25`, 49 en `$BA29` y 337 en `$88A8`.
- [V] **El reintento de hoy no sirve para esto.** En `runs/dm-emlyn-ff` partir los métodos que fallaban llevó de 2
  fallas a 4 en el segundo intento. Además `Decompiler.FAILED_METHOD` solo reconoce nombres `$XXXX`: las fallas de las
  copias (`$c0_9BBF`) no se cuentan.
- [V] **Vineflower 1.11.1** (ya está en `~/.m2`) falla en los mismos 2 métodos de Bruce Lee ("Irreducible statement too
  complex"), y en Quazatron falla en 3 donde Fernflower falla en 1. Con la clase ya reducida y un solo hilo, se
  queda sin memoria (1500 MB) en Bruce Lee y Emlyn y no entrega la clase. En Sir Fred tampoco saca `$9F25`: la
  fuente se corta en el cuadro 104, casi en la misma instrucción que la de Fernflower, donde entra a ese método.

**Regiones de hoy por forma** [V], contando también las que aparecen adentro de otra al sacar su cabeza. Por eso son
312 y no las 204 de `irr.sh`, que no mira adentro:

| | Regiones | Copiar (2 entradas, ≤ 200 bytes) | Bandera (2 entradas) | `switch` (3 o más, en orden) | Cruzadas | Ocupan ≥ 50% del método | Solo por el despacho de entrada |
|---|---|---|---|---|---|---|---|
| 30 juegos | 312 | 116 | 78 | 43 | 75 | 157 | 105 |

## 2. Técnicas comparadas

| # | Técnica | Se adopta | Para qué regiones | Por qué |
|---|---|---|---|---|
| 1 | **Copiar** las llamadas de la entrada lateral (idea 4.1) | **Sí**, fase 2 | Copia de hasta 60 instrucciones de la JVM; unas 125 | Deja un `while` normal, sin variable. Copiar todo sale caro en los bucles grandes: unos 242 KB más en Sir Fred, 235 de ellos en `$9F25` [V] |
| 2 | **Bandera** local (4.2) | **Sí**, fase 1 | 2 entradas | No copia código. Fernflower la muestra como un `boolean` y un `if` al principio del bucle [V] |
| 3 | **`switch`** local (4.3) | **Sí**, fase 1 | 3 o más entradas, en orden o cruzadas | Es la misma regla que la bandera, con más casos. Los bucles cruzados se resuelven de afuera hacia adentro y quedan todos con una entrada [V] |
| 4 | **Trampolín** con referencias a métodos (4.4) | **Candidato**, fase 4 | Los bucles principales gigantes (`$9F25`, `$93CB`, `$7DEA`, `$88A8`) | No hace falta para las cruzadas. Su ventaja es otra: parte el método, que es lo que falta resolver ahí. Compite con las regiones de una salida |
| 5 | **Continuaciones** como lambdas en la pila (sección 7) | **Más adelante** | — | Rehace el runtime y choca con los juegos que leen el retorno como dato (`RST 08`). No hace falta para tener fuente válida |
| 6 | **Entrada más usada como cabeza** (sección 5) | **Sí**, fase 5 | Bandera y `switch` | No cambia si descompila, cambia cómo se lee. La variable decide solo en la primera vuelta |
| 7a | **Estructurador propio** que escribe Java (sección 3a) | **Reserva**, parada 2 | — | Es mucho código nuevo (expresiones, tipos, estructura). Con 4 de 7 juegos completos por el camino corto, se justifica solo si la fase 4 fracasa |
| 7b | **Bytecode con forma de `javac`** (sección 3b) | **Sí**: es el plan | Todas | Es lo que hace el prototipo |
| 8 | *No More Gotos* con condiciones | **No** | — | Para un bucle con varias entradas usa la misma variable de estado. Sus condiciones sacan `break` con etiqueta a cambio de repetir predicados, y acá los predicados leen flags que cambian |
| 9 | Otro decompilador | **No por ahora** | — | Tiene los mismos límites con las regiones y con los métodos gigantes, y gasta más memoria [V]. Queda último en la fase 4 |
| 10 | Opciones o parches de Fernflower | **No** | — | Más tiempo o memoria no arregla `parsing failure`. Un parche es mantener un Fernflower propio |

**Cambio sobre la tabla 4.5 de la idea:** las regiones cruzadas pasan de trampolín a variable local. El trampolín se
guarda para los métodos que no entran por tamaño. Es la decisión 2.

**Si se usa el trampolín**, la forma sería `interface Salto<J> { Salto<J> run(J juego); }` con `Emlyn::$B100`:

- **Objetos:** registros y memoria son campos de instancia, así que los bloques no pueden ser `static`. `this::$B100`
  crea un objeto por salto. `Emlyn::$B100`, con el juego como parámetro, no captura nada y la JVM reusa el mismo [I].
- **JIT:** `s.run(this)` apunta a muchos métodos y no se puede incluir en el lugar [I]. Se mide el tiempo del lockstep.
- **Marcos de Java:** cada bloque vuelve antes del siguiente, así que la pila no crece.
- **Desenrollado:** el marco que ataja es el del método con el bucle, que es el que tiene `entered` y `before`. Un bloque
  que vuelve con `unwinding()` corta el bucle, y el chequeo va una sola vez, después de `s.run(this)`.
- **Lo que ya existe:** `BytecodeGenerationContext.unwindTo` ya emite una referencia a método, y `Decompiler.addClass` ya
  baja la versión de la clase para que Fernflower reconstruya lambdas. Reemplazaría a las partes que devuelven un `int`
  con la salida (`Outlined.reports`), no quedaría al lado.

## 3. Dónde vive el arreglo

- **En qué clase existente iría:** en `Decompiler.addClass`, que ya adapta la clase para Fernflower. **Por qué no va
  ahí entero:** es un algoritmo de grafos de unas 90 líneas. Va en una clase nueva de `bytecode`,
  `SingleEntryLoops`, y `addClass` la llama en una línea.
- **Por qué no en `ControlFlowStructuring`:** trabaja con direcciones del Z80 y no ve los saltos que agrega el
  generador: despacho de entrada, aterrizajes después de una llamada, versiones de código. 105 de las 312 regiones
  existen solo por el despacho de entrada.
- **Dependencias:** ninguna nueva. `asm` y `asm-tree` 9.7 ya están en el classpath; en `bytecode` llegan por Soot [I].
- **Solo la ve el decompilador.** La clase que corre queda idéntica byte a byte, así que el bytecode no se puede romper
  ni emular más. Es la decisión 1.

## 4. Fases

| # | Título | Juegos que suma | Commit |
|---|---|---|---|
| 0 | Línea de base de la fuente en los 30 juegos | — | solo datos |
| 1 | Un bucle, una entrada (bandera y `switch`) | Bruce Lee, Quazatron, Manic Miner y Turbo Esprit [V, con la copia de la fase 2]; la mayoría de los 30 [I] | sí |
| 2 | Copiar cuando es chico | los mismos, más legibles | sí |
| | **Parada 1** | | |
| 3 | El retorno de una llamada, en el runtime | achica los gigantes | sí |
| 4 | Métodos gigantes: medir y elegir | — | solo datos |
| | **Parada 2** | | |
| 4b | Métodos gigantes: lo elegido | Emlyn, Sir Fred, Skool Daze, Saboteur 2 y los que aparezcan en la fase 1 | sí |
| 5 | Legibilidad | — | sí |
| 6 | Catálogo y limpieza | — | sí |
| | **Parada 3** | | |

**Condiciones de toda fase con código:**

1. Los tests nuevos se vieron en rojo antes. Batería entera en verde (`dev.sh battery`).
2. **Bytecode:** si la fase no lo cambia (1, 2), las clases son idénticas byte a byte (`cmp`; Zynaps ya dio una vez otro
   orden de partes: en ese caso se retraduce). Si lo cambia, `check-all.sh` da los mismos cuadros y `emulated.sh` no
   dice `EMULATED MORE`.
3. **Fuente:** se descompila sin marcas, `javac` sin errores y lockstep de la recompilada hasta el último cuadro, con 0
   `EMULATED MORE`.
4. **Métricas** contra la fase anterior: líneas, etiquetas, `break`/`continue` a etiqueta, `isNextPC`, instrucciones
   copiadas, sangría máxima, segundos y memoria.
5. Neto de líneas y qué se reusó. Nada de `.cerco/` ni `.claude/` en los commits.

**Juegos de cada fase:** Bruce Lee, Quazatron, Manic Miner, Emlyn, Sir Fred y Turbo Esprit (38 regiones, el que más
tiene). Los 30 en las paradas 1 y 3.

### Fase 0: línea de base

- **Espera** a que se commitee el paso 2 del plan anterior (cambia por dónde empieza cada método).
- **Se mide** en los 30 juegos, una vez por clase y sin reintento:
  - métodos que fallan y por qué: `parsing failure`, límite de tiempo, memoria, más de 64 KB, error de `javac`, lockstep
    distinto;
  - las métricas de la condición 4;
  - por región (sección 6 de la idea): bytes y % del método, entradas y cuáles usa la grabación, costo de copiar y si es
    el bucle principal; por método, los bloques.
- **Cómo:** un script nuevo en `nightly` que descompila una clase ya traducida, aplica `ImproveSource.java` y cuenta.
  Para `javac` y lockstep se usa el `SOURCES` de `check-all.sh`. Las regiones salen de `irreducible.py`, que hay que
  extender con el costo de copia.
- **Salida:** `wiki/plans/fuente/base.md`.

### Fase 1: un bucle, una entrada

- **Regla:** si a un bucle se entra por más de un lugar, una variable local dice por cuál y se mira solo en su cabeza.
  Con 2 entradas es un `if`; con más, un `switch`. Se repite hacia adentro hasta que no queda ninguno.
- **Algoritmo** (el del prototipo): componentes fuertemente conexas del método; si una tiene más de una entrada, se elige
  la cabeza `h` que deja menos código alcanzable desde las otras sin pasar por `h`. Toda entrada de afuera, y toda vuelta
  a `h`, guarda su número y salta a la cabeza nueva. Después se saca `h` y se mira adentro. Los saltos internos a las
  otras entradas no cambian.
- **Se borra:**
  - `Decompiler.optimize`, que nadie llama, con sus imports de Soot y JarManager, y las opciones comentadas;
  - en `BytecodeGeneration.getDecompiledSource`, el reintento que parte los métodos sin descompilar. Queda solo el de
    `Code limit reached`. **Antes** se confirma en los 30 que ningún juego lo necesita; si alguno lo necesita, se va en
    la 4b.
- **Tests en rojo primero** (`RecordedProgramTests`):
  - `generated()` exige que la fuente se descompile entera. Hoy 4 programas de la batería no lo cumplen [V,
    `nightly/runs/rg-fix6b/battery.log`]; el reintento rescata a 3 y queda 1 sin descompilar [V,
    `nightly/runs/src-red/battery.log`].
  - Un bucle con 2 entradas, otro con 3, y dos anidados con entradas cruzadas: la clase reducida no tiene ningún bucle
    con más de una entrada, y la fuente recompilada corre como el emulador.
  - Un método sin regiones sale igual.
- **Neto:** +90 −80 [I].
- **Riesgo:** un salto con valores en la pila de la JVM al entrar a la región. En los 30 juegos no impidió reducir
  ninguna, pero solo 3 clases reducidas corrieron enteras por bytecode y 4 por fuente. La reducción tiene que fallar con un error, no seguir.

### Fase 2: copiar cuando es chico

- **Regla:** si lo que hay que copiar no pasa de 60 instrucciones de la JVM, se copia en lugar de usar la variable.
- **Dueño:** el mismo `SingleEntryLoops`. La cabeza ya la elige la fase 1 con ese costo.
- **Test en rojo primero:** un bucle entrado una instrucción después de su cabeza: la fuente no tiene variable y el
  tramo aparece dos veces.
- **Se mide** con topes 0, 30, 60 y 120: etiquetas contra líneas duplicadas. Neto: +20 [I].
- **Parada 1 (Fernando):** los 30 juegos contra la fase 0; mirar un método de cada forma; confirmar el tope y qué
  métodos quedan para la fase 4.

### Fase 3: el retorno de una llamada, en el runtime

- **Regla:** lo que `returnedFrom` escribe en cada llamada pasa a un método de `SpectrumApplication`:
  `if (returned(sp)) return;`. Es el mismo cálculo, escrito una vez. El caso con retorno corrido no sale del método.
- **Esperado** [I]: unas 8 líneas menos por llamada. Hoy la fuente tiene 1291 lecturas de `SP()` en Emlyn, 1410 en Sir
  Fred y 649 en Quazatron [V], dos por llamada en la mayoría. En `$9F25`, cientos de bloques menos.
- **Cambia el bytecode**, así que se verifica con `check-all.sh` en los 30 y con el tiempo de lockstep.
- **Tests:** en rojo, que una llamada que empuja su retorno no lea `SP` después de volver. Cambian muchos esperados de la
  batería: se miran uno por uno.
- **Neto:** 0 [I], y miles de líneas menos en las fuentes.

### Fase 4: métodos gigantes, medir y elegir

Sobre Sir Fred `$9F25`, Emlyn `$93CB`, Skool Daze `$7DEA` y Saboteur 2 `$88A8` ya con las fases 1 a 3, más los que deje la parada 1.
Otros candidatos por cantidad de bloques: Saboteur `$F913` (1913), Renegade 128 `$844F` (1696) y
Ant Attack `$2D28` (1299).

Se prueban en este orden, como parches sobre una copia de las clases, y se para en el primero que alcance:

1. **Nada más.** Puede que la fase 3 sola los baje lo suficiente.
2. **Regiones de una entrada y una salida como métodos.** Reusa `ControlFlowStructuring.outlines`, que ya las prefiere,
   pero antes de generar y no después de fallar. No agrega despacho.
3. **Trampolín** en el bucle principal, en lugar de las partes que devuelven un `int`.
4. **Vineflower** solo para esos métodos (necesita permiso: dependencia nueva).

- **Se anota por opción:** bloques del método más grande, si se descompila con `-Xmx1500m` y en cuánto tiempo, lockstep,
  tiempo de lockstep, marcos de Java (`depth.sh`) y cómo se lee un pedazo de `$9F25`.
- **Meta:** menos de 1000 bloques por método [I: 489 pasa y 2184 no; en el medio no hay datos].
- **Parada 2 (Fernando):** elegir. Si ninguna alcanza, se decide el estructurador propio, que sería otro plan.

### Fase 4b: lo elegido

- Se escribe como fases chicas después de la parada 2, cada una con su test en rojo.
- Se cumple si Emlyn (71451), Sir Fred (21576) y Skool Daze (133033) completan por fuente, y Saboteur 2 llega al cuadro de su bytecode.
- **Se borra** el camino que no se eligió: si gana el trampolín, `Outlined.reports` y su `switch`; si ganan las regiones
  de una salida, las partes de varias salidas (decisión I del plan anterior).

### Fase 5: legibilidad

Cada punto es un commit y se hace solo si baja una métrica:

- **Cabeza:** la entrada más usada en la grabación. Como primera aproximación, nunca una que viene solo del despacho.
- **La variable con nombre** (por ejemplo `entrada`) en lugar de `var17`, por la tabla de variables de la clase. Hay que
  ver si este Fernflower la respeta.
- **La bandera sin la doble negación** que escribe hoy (`if (!isNextPC(x)) var17 = true; else var17 = false;`).

### Fase 6: catálogo y limpieza

- Regenerar las fuentes del catálogo que pasan el lockstep completo. Saboteur 2, Rebelstar y Ant Attack no entran
  mientras su bytecode no llegue al final.
- Borrar del runtime lo que solo usaba el catálogo viejo: `isOwnAddress`, el `ownAddress(int...)` sin pila y
  `StackException`, con sus tests.
- Batería, 30 juegos, tabla final contra la fase 0 y `fuente-complete.md`.
- **Parada 3 (Fernando):** cierre, y si se abre un plan para las continuaciones en la pila.

## 5. Qué se espera por juego

"Cabezas / copias" es lo que insertó el prototipo [V]. El resultado es [V] en los medidos y [I] en el resto.

| Juego | Regiones | Cabezas / copias | Método con más bloques (reducido) | Fuente completa en la fase |
|---|---|---|---|---|
| AntAttack | 15 | 15 / 8 | `$2D28`: 1299 bloques, 18.6 KB | 1 o 4b; hasta el cuadro de su bytecode |
| BombJack | 11 | 10 / 3 | `$E937`: 444 bloques, 10.2 KB | 1 |
| BruceLee | 3 | 5 / 2 | `$CA37`: 474 bloques, 15.6 KB | **1–2** [V] |
| Dizzy | 12 | 22 / 4 | `$D563`: 805 bloques, 10.4 KB | 1 |
| DynamiteDan | 4 | 3 / 1 | `$51200`: 214 bloques, 4.0 KB | 1 |
| DynamiteDan2 | 6 | 3 / 3 | `$7368`: 493 bloques, 16.3 KB | 1 |
| Emlyn | 26 | 23 / 6 | `$93CB`: 2355 bloques, 32.7 KB | 4b (`$93CB`) |
| Equinox | 5 | 3 / 2 | `$BA94`: 462 bloques, 12.4 KB | 1 |
| Exolon | 6 | 3 / 3 | `$75BE`: 361 bloques, 4.9 KB | 1 |
| Fairlight | 8 | 7 / 4 | `$F1E0`: 694 bloques, 9.5 KB | 1 |
| GreatEscape | 7 | 10 / 3 | `$FF11`: 340 bloques, 5.7 KB | 1 |
| HeadOverHeels | 14 | 11 / 8 | `$B22C`: 453 bloques, 6.5 KB | 1 |
| LordsOfMidnight | 5 | 8 / 0 | `$61DD`: 560 bloques, 13.6 KB | 1 |
| ManicMiner | 7 | 8 / 2 | `$8636`: 489 bloques, 20.3 KB | **1–2** [V] |
| MontyOnTheRun | 3 | 5 / 2 | `$9932`: 462 bloques, 10.6 KB | 1 |
| Movie | 11 | 9 / 8 | `$F29B`: 478 bloques, 6.6 KB | 1 |
| Quazatron | 1 | 1 / 0 | `$C700`: 471 bloques, 16.6 KB | **1–2** [V] |
| RType | 11 | 13 / 4 | `$BE5E`: 532 bloques, 9.8 KB | 1 |
| RainbowIslands | 18 | 12 / 10 | `$605C`: 449 bloques, 9.3 KB | 1 |
| Rebelstar | 0 | 0 / 0 | `$9653`: 467 bloques, 11.9 KB | 0; hasta el cuadro de su bytecode |
| Renegade | 14 | 12 / 6 | `$883E`: 424 bloques, 15.4 KB | 1 |
| Renegade128 | 11 | 21 / 4 | `$844F`: 1696 bloques, 20.1 KB | 1 o 4b |
| Saboteur | 4 | 5 / 1 | `$F913`: 1913 bloques, 23.7 KB | 1 o 4b |
| Saboteur2 | 7 | 8 / 1 | `$88A8`: 3269 bloques, 45.6 KB | 4b; hasta el cuadro de su bytecode |
| SirFred | 18 | 10 / 9 | `$9F25`: 2210 bloques, 30.4 KB | 4b (`$9F25`) |
| Skooldaze | 21 | 28 / 9 | `$7DEA`: 2044 bloques, 28.5 KB | 4b (`$7DEA`) |
| TargetRenegade | 10 | 18 / 1 | `$F408`: 745 bloques, 9.8 KB | 1 |
| TurboEsprit | 38 | 29 / 14 | `$AB52`: 874 bloques, 12.1 KB | **1–2** [V] |
| Wally | 4 | 2 / 2 | `$EEC1`: 608 bloques, 15.3 KB | 0 (sin marcas hoy [V]; falta el lockstep) |
| Zynaps | 12 | 8 / 5 | `$91E2`: 693 bloques, 9.4 KB | 1 |

Batman y Avalon no están: no se traducen.

## 6. Riesgos

1. **Aparecen más métodos gigantes.** Solo se descompilaron 7 clases reducidas, y 3 tienen un método que no sale. La fase 1 corre los 30 antes de la
   parada 1.
2. **Emlyn y Sir Fred pueden no salir con la fase 3.** Para eso está la escalera de la fase 4, con parada.
3. **La fuente compila pero hace otra cosa.** Solo lo dice el lockstep de la recompilada, que es condición de cada fase.
4. **Código duplicado.** El tope de la fase 2 lo limita; se informa por juego. Fernflower además duplica por su cuenta
   en los métodos chicos con regiones, y eso debería bajar.
5. **64 KB.** La reducción suma hasta 6,7 KB (Skool Daze `$7DEA`), y su clase no es la que corre. El límite importa para lo que
   genera `javac`: se mira el método más grande de la recompilada.
6. **Tiempo y memoria.** Los que salen tardan de 11 a 35 s. Un método gigante puede llevarse la clase entera por
   memoria (Emlyn, Saboteur; Skool Daze en el prototipo): mientras no esté la fase 4b, esos juegos no tienen fuente en una sola pasada.
   Con el reintento de hoy, que parte la rutina más grande, Emlyn y Saboteur sí la tienen completa [V, `nightly/runs/src-f1d/rescued.txt`]. Un método que pasa el límite deja su hilo
   corriendo y se come la memoria de los demás: las fallas se miden de a una clase por JVM.
7. **La fuente de Fernflower cambia entre corridas** de la misma clase. Se comparan métricas y lockstep, no textos.

## 7. Decisiones para Fernando

| # | Decisión | Recomendación | Cuándo |
|---|---|---|---|
| 1 | ¿La clase reducida la ve solo el decompilador, o es también la que corre? | **Solo el decompilador:** mantiene los saltos directos y el bytecode idéntico | al aprobar |
| 2 | Regiones cruzadas: ¿variable local o trampolín? | **Variable local:** ya da 0 regiones en los 30. El trampolín queda para los gigantes | al aprobar |
| 3 | ¿Clase nueva `SingleEntryLoops`? | **Sí**, por lo dicho en la sección 3 | al aprobar |
| 4 | ¿Se borra el reintento que parte métodos sin descompilar? | **Sí**, si los 30 pasan sin él | parada 1 |
| 5 | Tope de copia | **60 instrucciones de la JVM**, a confirmar con la medición | parada 1 |
| 6 | Camino para los métodos gigantes | **Regiones de una salida**, y trampolín si no alcanza | parada 2 |
| 7 | Vineflower como dependencia | **No por ahora** | parada 2 |
| 8 | Continuaciones como lambdas en la pila | **Plan aparte**, después de este | parada 3 |

## 8. Referencias

- Código: `bytecode/.../bytecode/Decompiler.java`, `translator/.../bytecode/BytecodeGeneration.java`,
  `bytecode/.../generators/ControlFlowStructuring.java`, `InstructionsBytecodeGenerator.returnedFrom`,
  `BytecodeGenerationContext.unwindTo`, `translator/.../minizx/SpectrumApplication.java`.
- Herramientas: `nightly/check-all.sh` (`SOURCES`, `DECOMPILE`), `emulated.sh`, `irreducible.py`,
  `patches/fase3/tools/irr.sh`, `ImproveSource.java`, `slot.sh`.
- Prototipo y mediciones: `/tmp/claude-1000/s/131919477303/scratchpad/` (`proto/Reduce.java`, `split.py`, `regions.py`,
  `results.txt`, `red.txt`). Está en un disco temporal: se pierde al reiniciar. Copiarlo a `nightly` si se quiere
  guardar. Es referencia, no código para pegar: no tiene tests.
