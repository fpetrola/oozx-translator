# El reloj por accesos (paso 6) y el lockstep de escrituras (paso 7)

Fecha: 2026-12-23. Sigue a `oop-modelo-destino.md` (secciones 3 y 4, pasos 6, 7 y 9) y a `oop-reloj.md`.
Todo se hizo sobre copias de `HEAD` (63e6a49); el repo no cambió. Cada afirmación dice si es **medida** o **supuesta**.
Lo que sirve quedó en `nightly/emlyn-tools/reloj/` (fuera del repo, ver el final).

## Veredicto

1. **El paso 9 se puede hacer, con otra regla y sacando menos de lo estimado.** La regla del plan (tabla de entidades
   y "con `(HL)`, cualquiera") da 22 marcas equivocadas y 36 ambiguas. Con la regla **exacta** de abajo queda 1 equivocada.
2. **Cuánto saca, medido** (grabación más 14 modos del fuzz): **801 de las 1.828 marcas `code.at`** (747 de 1.246 en las
   12 clases del partido, 60 %) y la dirección de hasta **218 accesores con dirección** (`role(0xB4BB)`). El plan
   estimaba 1.050.
3. **Mezcla, no reemplazo.** Las celdas con nombre (por `Cells`) mueven el reloj. Siguen con `at`: lo que no toca
   memoria (654 marcas: registros, llamadas, saltos), los accesos con puntero (129), las bifurcaciones ambiguas (24) y
   lo no ejecutado (201, casi todo menús).
4. **El mecanismo está escrito y probado**: `reloj-accesos.diff` (+102 −9 líneas sobre `HEAD`). Con todas las marcas
   puestas y con 375 marcas sacadas de 10 clases da memoria, T-states, estado y escrituras iguales en los 71.450 cuadros.
   El fuzz de 14 modos con dos semillas da 0 diferencias.
5. **El lockstep de escrituras funciona y no cuesta tiempo**: 29.560.122 escrituras iguales en los 71.450 cuadros entre
   la fuente anotada y la de objetos; un mutante que `oop-vtanda.sh` deja pasar da 4.404 cuadros distintos. Ya ubicó un
   error real del prototipo.
6. **`branch` sin dirección**: 392 de los 440 usos podrían ir sin dirección (medido). No lo recomiendo en este paso.

## A. Medición del reloj por accesos

### 1. Reglas

**Quién avisa.** Solo `Cells.get/set` (una celda con nombre). `game.mem`/`game.wMem` directos no mueven el reloj: son
tablas, punteros y pantalla, y siguen como hoy.

**Cuándo una instrucción "hace" el acceso a la dirección `a`** (regla exacta):

| forma | condición | por qué |
|---|---|---|
| absoluta (`LD A,(nn)`, `LD (nn),HL`, `ED 4B`...) | `nn == a` | |
| `(IX+d)` / `(IY+d)` | `IX + d == a` con el registro **vivo** | el lockstep ya compara `IX` e `IY` en cada cuadro |
| operando propio, solo lectura | `a` cae dentro de los bytes de la instrucción | operandos automodificados (`$C743`, `$CF19`...) |
| `(HL)`, `(BC)`, `(DE)`, bloque, pila | nunca | no se sabe a dónde apuntan sin emular registros |

**Qué hace el reloj con un aviso.**
1. Si la instrucción del cursor (recién marcada o recién alcanzada) todavía debe ese acceso, es el suyo.
2. Si no, recorre todos los caminos quietos desde el cursor. En un salto condicional sin `branch` sigue los dos lados.
   Cada camino termina en la primera instrucción que hace el acceso, o muere en una que no es quieta.
3. Si queda exactamente una instrucción, hace `at` de esa. Si quedan dos o ninguna, excepción. Nunca adivina.
4. Regla 2 del plan: si `at` pasa por una instrucción que lee una celda registrada y no es la de destino, excepción.
5. Si quien accede es código sin convertir (que ya cobró su `pc()`), el aviso no hace nada.

**Casos donde no puede, con lo medido** (marcas o direcciones, grabación más fuzz):

| caso | medido | qué pasa |
|---|---|---|
| tablas y punteros | 129 marcas (80 en las 12 clases) | siguen con `at`; el acceso es `game.mem` y no avisa |
| celda con nombre leída con puntero | 3: `$D355` y `$D390` (`CP (HL)`, `HL=$9296`), `$C047` | accesor con dirección: `at` y el valor sin aviso |
| operandos automodificados | unas 15 direcciones | deducibles con la fila "operando propio" |
| valor en un campo Java, sin acceso visible | 12 marcas (7 de `Camera`) | siguen con `at`, o `Camera` pasa a `Cells` |
| marca en una instrucción que no toca memoria | 654 marcas (341) | siguen: registros 220, llamadas 115, otras 319 (clasificación estática de la línea siguiente) |
| `PUSH` usado para borrar pantalla (`Screen.clear`) | 104 direcciones calculadas | siguen: escritura por pila con `game.wMem` |
| lectura de tabla marcada una instrucción antes o después | 3 (`Keeper`: `$BC73`, `$D8A9`, `$D8B1`) | tablas constantes, inofensivo; siguen |
| dos accesos iguales, el Z80 uno solo | 0 por `Cells` | el segundo no encuentra candidata y lanza (mutante, abajo) |
| el Z80 lee dos veces, la lógica una | 0 (las 11 instrucciones saltadas son todas de puntero) | la regla 2 lanza |
| dos lados de un salto llegan a accesos de la misma celda | 24 marcas (`$A5C7`/`$A5DB`, `$A10F`/`$A12D`, `$D6F8`/`$D706`...) | siguen con `at` |
| un registro se prepara entre la marca y el acceso | 9 (4), p. ej. `$BBC2` `game.B(index)` | se deja la marca, o el registro va después del acceso |
| el código sin convertir llama a un accesor | 194 sitios, 2.459.874 veces | regla 5 |

**Los `branch`.** Un `branch(cond)` sin dirección es deducible si su salto es el primer condicional sin decidir del
camino desde el cursor. Medido sobre los 440 usos:

| | usos | en las 12 clases |
|---|---|---|
| siempre es el primero: podría ir sin dirección | 392 | 361 |
| nunca lo es: antes hay un salto que hoy se infiere por a dónde llega | 27 | 27 |
| a veces | 5 | 5 |
| no ejecutado | 16 | 5 |

No lo recomiendo ahora. Con dirección, un `branch` olvidado o de más lanza una excepción; sin dirección corre la cuenta
un salto y el error aparece más lejos, o no aparece. No lo prototipé.

### 2. Instrumentación y tabla

Copia con sonda (`sonda/instrument.py`, `sonda/Probe.javafrag`): `Z80Code.at` guarda el estado de antes de la marca; el
primer acceso que sigue calcula la deducción desde ese estado con tres reglas y la compara con la marca. Cuenta también
las marcas sin acceso, los accesos de más o sin marca, las lecturas que `at` saltó y el orden de cada `branch`.

Corridas: la grabación completa como `oop-vtanda.sh` (71.450 cuadros, `EMULATED 0`, 19,1 M de marcas, 13,3 M de primeros
accesos) y los 13 modos de partido del fuzz más `-Droles`, 5.000 corridas cada uno (1.250 en `-Ddraw`), semilla 13: 0
diferencias. Total 44,8 M de marcas y 28,0 M de primeros accesos.

Marcas `code.at` de la fuente (1.825 líneas solas más 3 en línea), por veredicto con la regla exacta:

| veredicto | grabación | grabación + fuzz | 12 clases (g + f) |
|---|---|---|---|
| **deducible** | 712 | **801** | **747** |
| ambiguo | 16 | 24 | 24 |
| equivocado (`$C047`) | 1 | 1 | 1 |
| sin candidato: la marca es de puntero | 121 | 129 | 80 |
| sin candidato: otros | 5 | 6 | 6 |
| sin acceso: la instrucción no toca memoria | 595 | 654 | 341 |
| sin acceso: lee o escribe pero el valor sale de un campo | 12 | 12 | 9 |
| no ejecutado | 366 | 201 | 38 |
| total | 1.828 | 1.828 | 1.246 |

Las tres reglas, grabación más fuzz: del plan 864 deducibles, 22 equivocadas, 36 ambiguas; con `IX`/`IY` vivos y puntero
cualquiera 907, 10 y 32; exacta 801, 1 y 24. La exacta pierde deducibles porque deja afuera los punteros.

| clase | deducible | ambiguo | puntero | no toca memoria | campo | no ejecutado | accesores con dirección deducibles |
|---|---|---|---|---|---|---|---|
| Entity | 20 | 0 | 0 | 0 | 0 | 0 | 0 de 2 |
| Camera | 11 | 3 | 0 | 0 | 7 | 0 | 7 de 7 |
| Screen | 12 | 0 | 13 | 5 | 1 | 0 | 2 de 7 |
| Match | 33 | 0 | 16 | 50 | 1 | 16 | 6 de 49 |
| Driver | 34 | 0 | 1 | 10 | 0 | 0 | 15 de 35 |
| Ai | 79 | 0 | 11 | 76 | 0 | 0 | 55 de 69 |
| Restart | 89 | 2 | 7 | 41 | 0 | 9 | 18 de 32 |
| Chaser | 103 | 3 | 6 | 56 | 0 | 5 | 20 de 79 |
| Keeper | 104 | 4 | 6 | 36 | 0 | 7 | 24 de 74 |
| Ball | 112 | 4 | 4 | 17 | 0 | 0 | 17 de 30 |
| Player | 150 | 8 | 16 | 50 | 0 | 1 | 47 de 101 |
| Menu, MenuText, Squad, Competition | 54 | 0 | 49 | 313 | 3 | 163 | 7 de 208 |
La última columna cuenta todo literal pasado como parámetro, no solo marcas: el denominador es un techo.

Por dónde pasa hoy el acceso de las 969 direcciones deducibles: 524 solo por `Cells`, 445 solo por `game.mem`. Las
segundas se deducen igual, pero para sacar su marca el acceso tiene que pasar por `Cells` (lo hace el paso 8).

**La sonda detecta un caso puesto a propósito** (`Ball.carriedBy`, 24.000 cuadros):

| mutante | lo que dijo la sonda |
|---|---|
| marca `$A1D0` (`LD A,(IX-53)`) corrida a `$A1D3` (`CP $50`) | equivocado 602 de 602 veces (deduce `$A1D0`), y 602 lecturas saltadas en `$A1D0` |
| una segunda lectura `holder.direction()` después de la marca `$A1CA` | acceso de más sin candidata, 602 de 602 |

### 3. El mecanismo

`reloj-accesos.diff` se aplica sobre `HEAD` con `patch -p1` y deja todas las marcas puestas. Neto +102 −9 líneas:
`Z80Code` +66 −2, `Cells` +21 −3, `Emlyn` +7, `Ball` +6, `Restart` +2 −4. Lo que agrega:

- **`Z80Code.touch(address, write)`**: los pasos 1 a 3 de arriba. `owed` guarda qué accesos debe todavía la
  instrucción del cursor (dos bits, lectura y escritura); `at` lo deja en 3.
- **`Z80Code.cell(pc, write)`**: la celda de dirección fija que la instrucción lee o escribe, o -1. Es todo el
  decodificador (10 líneas). `accesses` suma el caso del operando propio.
- **Regla 2**, una línea en el bucle de `at`: `if (game.cells.owns(cell(pc, false))) throw ...`.
- **`driving`**: `Emlyn` redefine `pc(address, rdelta)`; pregunta a `code.charging()` si ese `pc` lo cobró el reloj, llama
  a `super.pc` y después anota `code.driving(own)`. Va después porque la interrupción puede correr adentro.
- **`Cells`**: `get` y `set` avisan **antes** de leer o escribir el campo. `get16`/`set16` avisan una vez. `value(address)`
  lee sin avisar, para el accesor que ya marcó su instrucción con `at`. `owns(address)` para la regla 2.
- **`Ball.owner(int at)`** y sus dos usos en `Restart` (`$D355`, `$D390`): la celda con nombre leída con puntero.

Cinco cosas que el prototipo enseñó, las cinco medidas:

1. **El aviso va antes de tocar el campo.** Con `values[i] = value` antes del aviso, la interrupción que corre dentro
   del `at` ve el valor nuevo una instrucción antes. Daba el cuadro 9512 distinto; lo ubicó el lockstep de escrituras.
2. **La instrucción del cursor solo se lleva el acceso con la regla exacta.** Con una regla laxa, `at(0x9F92)`
   (`LD A,(HL)`, tabla por `game.mem`) se llevaba el `speed()` de `$9F93`. La regla 2 lo detectó con una excepción.
3. **Una marca de puntero seguida de un acceso por `Cells` lanza** (`acceso a 9296 desde D390: candidatas []`). La
   grabación no pasa por ahí; el fuzz sí, en los 6 modos de `-Dslot=6` (206 de 5.000 corridas). Se arregla con el
   accesor con dirección. El paso 8 va a crear más casos de estos: fallan fuerte, no en silencio.
4. **`driving` hace falta**: 194 sitios donde el código sin convertir llama a un accesor de `Cells`.
5. **Un registro entre la marca y el acceso**: sacar la marca de `$BBC2` deja `game.B(index)` una instrucción antes.
   La grabación lo muestra en 54 cuadros, solo en `B`, que es un registro suelto. Con `IX`/`IY` sería una falla.

Riesgo que queda, supuesto: `$C047` hoy lee con `game.mem`; si pasa a `Cells` con su `at` delante, el reloj no lanza,
avanza a `$C0AB`, que lee la misma celda con dirección absoluta. Ahí tiene que ir el accesor con dirección.

**Orden** (cada clase un commit; primero el diff solo, que no cambia nada observable):
`Entity` (20 de 20), `Driver`, `Restart`, `Ball`, `Keeper`, `Chaser`, `Ai`, `Player`, `Match`, `Screen`. `Camera` después de
decidir si sus campos pasan a `Cells`. Los menús al final: su fuzz no se corrió con la sonda.
`sacar.py <fuente> datos/grabacion.sites2 datos/fuzz/*.sites2` borra las marcas deducibles siempre, con acceso por `Cells`
y sin accesos de más (376 hoy; `DEJAR=BBC2` deja esa). Las otras 425 necesitan antes que su acceso pase por `Cells`.

## B. Lockstep de escrituras

### 4. Diseño

**Los dos lados.** `oop-vtanda.sh` corre con `-DtraceIn`: solo el Java, contra una traza de estados. No hay Z80 al lado
(con registros sueltos la comparación por instrucción no sirve). Los dos lados son entonces **dos corridas Java**: la
fuente anotada, que es la referencia exacta que ya hace `oop-ref.framelog.gz`, y la copia de objetos.

**Qué se compara.** Por cuadro, la secuencia de escrituras a memoria. De cada instrucción que escribe: su `PC`, el
conjunto de sus (dirección, valor) y, en un segundo hash, los T-states y la cuenta de instrucciones en ese momento.

**Cómo se alinean.** Por cuadro (el corte ya coincide si el lockstep de estados pasa) y, dentro del cuadro, por orden.
No hace falta alinear por instrucción: la cuenta de instrucciones va dentro del hash. Las escrituras de una misma
instrucción se suman sin orden: la fuente anotada guarda el byte bajo primero en un `PUSH` y `Screen.clear` el alto.
Sin eso daban distinto 4.472 cuadros, todos por ese orden (medido en el cuadro 8002: 1.768 instrucciones, mismas
escrituras).

**Qué se filtra.** Las direcciones bajo `$4000` y los rangos de `-DmemIgnore` (las dos pilas, `DB00-DC61` y `FFC0-FFFF`).
Nada más: con ese filtro los dos lados dan igual en toda la grabación, así que hoy no hay ninguna celda que difiera a
propósito. Los registros sueltos no llegan a la memoria fuera de la pila (medido).

**Qué ve que hoy no se ve.**
- Una escritura en la instrucción equivocada, o dos en orden cruzado, cuando ningún corte de cuadro cae en el medio.
- Un valor intermedio que después se corrige, o una escritura repetida o faltante del mismo valor.
- T-states o instrucciones mal cobrados **antes** de una escritura aunque el total del cuadro cierre.
- No ve lecturas. Para eso están la regla 2 y el fuzz con cambio de estado.

**Costo, medido.** 53 s sin el registro y 50 s con él (ruido). Cuatro enteros de memoria. 16 bytes por cuadro en el
archivo (1,1 MB sin comprimir). La referencia anotada tarda 39 s y se guarda una vez.

**Cambios en `Lockstep.java`** (`Lockstep-writeLog.diff`, 42 líneas más, apagadas sin `-DwriteLog`):

- `-DwriteLog=archivo`: por cuadro escribe cuadro, cantidad de escrituras, hash de (PC, dirección, valor) y hash con
  T-states y cuenta de instrucciones.
- `-DwriteDump=desde-hasta` (cuadros): imprime cada escritura, `W cuadro pc dir=valor t T-states n instrucciones`.
- La clase que ya arma `counting()` con cojen redefine además `wMem(int, int)` y llama a `Lockstep.wrote`. Todas las
  escrituras pasan por ahí (`wMem16`, `push`, `ldi`, `rld`); en la fuente anotada no hay ningún `mem[x] =` directo.
- `frameWrites(cuadro)` se llama en el mismo punto donde se escribe el `frameLog`.
- `wcmp.py referencia otro` da los cuadros que difieren; con el primero se corren los dos lados con `-DwriteDump` y un
  `diff` nombra la instrucción.

Para `oop-vtanda.sh` (supuesto, 4 líneas): guardar `oop-ref.writelog.gz` junto al framelog, pasar `-DwriteLog` a las dos
corridas y sumar la línea de `wcmp.py` al resumen.

### 5. Resultados

| corrida del lockstep de escrituras | resultado |
|---|---|
| anotada contra objetos (`HEAD`) | 71.450 cuadros, 29.560.122 escrituras, 0 cuadros distintos |
| mutante: `xLow` y `xHigh` cruzadas en `$A0F0`/`$A0F3` (`Entity.moveX`) | framelog de `oop-vtanda.sh` **igual**; 4.404 cuadros distintos, el primero el 8205 |
| prototipo con el aviso después del campo | primer cuadro distinto 9512; el `diff` del volcado da la primera escritura distinta, `$9FCA` `$9326=5E` contra `37`, 10 instrucciones antes |

| corrida del mecanismo | resultado |
|---|---|
| `cell`/`accesses` contra el decodificador de la sonda | 117,7 M de comparaciones, 0 diferencias |
| prototipo con 376 marcas sacadas, grabación | memoria y T-states iguales en los 71.450 cuadros; 1.445.427 avances; `B` distinto en 54 cuadros (punto 5) |
| prototipo con 376 marcas sacadas, fuzz de 14 modos, semilla 31, 5.000 corridas (1.250 en `-Ddraw`) | 0 diferencias en los 14, con `Ball.owner(at)`; sin él, los 6 de `-Dslot=6` lanzan (punto 3) |
| **`reloj-accesos.diff`**, marcas puestas, grabación | cuadro 71451, `EMULATED 0`; memoria, T-states y estado iguales en los 71.450 cuadros |
| **`reloj-accesos.diff`** con 375 marcas sacadas (`DEJAR=BBC2`), grabación | lo mismo, y 0 cuadros distintos en el lockstep de escrituras |
| **`reloj-accesos.diff`** con 375 marcas sacadas, fuzz de 14 modos, semillas 31 y 13 | 0 diferencias en las 28 corridas (5.000 cada una, 1.250 en `-Ddraw`) |

Marcas sacadas: Player 112, Ball 77, Keeper 65, Restart 40, Chaser 29, Entity 18, Driver 15, Ai 9, Match 7, Camera 3.

## C. El barrido (2026-12-24)

El mecanismo está en el repo (3454600) y las marcas deducibles salieron clase por clase. Cada commit: `oop-vtanda.sh` PASS con
cuadro 71451, `EMULATED 0`, 8.513 cuadros sueltos y 0 diferencias en las escrituras; los 13 modos del fuzz a 1/20 iguales a la
base (c0 a c4 por copia; de `Chaser` en adelante sobre la copia acumulada, con los 5 modos de menú y los 3 de preparar partido y resultado: 0 diferencias); un mutante.

| commit | clase | marcas sacadas | accesos pasados a `Cells` | mutante (vtanda) |
|---|---|---|---|---|
| 3454600 | el mecanismo, marcas puestas | 0 | 7 de puntero a `value`/`store` | una lectura de más en `Ball.carriedBy`: excepción, cuadro 8794 |
| e00a1bc | `Entity` | 20 de 20 | 0 | `xLow`/`xHigh` cruzadas en `moveX`: excepción, cuadro 8204 |
| c27dea0 | `Ball` | 103 de 129 | 4 | `TICKS` leído después de la velocidad en `roll`: excepción, cuadro 7999 |
| 83d2288 | `Geometry` (accesores por `Cells`) | 0 | 18 | una lectura de más de `deltaY`: excepción, cuadro 8835 |
| 61d2556 | `Keeper` | 97 de 158 | 5 | las dos Y cruzadas: excepción, cuadro 36511 |
| d4562f6 | `Chaser` | 97 de 172 | 32 | rumbo antes que `COMPUTER_KICK_DIRECTION`: excepción, cuadro 9125 |
| 39bc67d | `Ai` | 76 de 164 | 42 | `aY` antes que `deltaY`: excepción, cuadro 8835 |
| f3d5b4f | `Player` | 161 de 257 | 14 | una lectura de más de `turnCooldown`: excepción, cuadro 7999 (las dos mitades de `$BFF7` cruzadas pasan: la grabación no llega) |
| ef9a3b2 | `Match` | 27 de 111 | 21 | una lectura de más de `SCRATCH_ENTITY`: excepción, cuadro 8803 |
| 705c751 | `Screen` | 11 de 32 | 11 | `CAMERA_X_BYTE` leído antes que la fase: excepción, cuadro 8001 |
| d21ff51 | `Restart` | 75 de 132 | 7 | una lectura de más de `CORNER_AIM_DIRECTION`: excepción, cuadro 54338 |

Cambios al mecanismo y a la regla que salieron del barrido:

- **Celdas con campo leídas con puntero**: desde 63e6a49 siete accesos pasaron de `game.mem` a `Cells` (`$9E74`, `$A1B2`, `$D556`,
  `$D559`, `$D571`, `$D32C`, `$D349`) y lanzaban con el mecanismo puesto. Usan `Cells.value` y `Cells.store` (sin aviso).
  `Ball.isHeldBy(at, ...)` lee con `value`: cubre `$D355` y `$D390` sin el `owner(at)` del prototipo.
- **Geometría**: sus accesores avisan. Los siete sitios que llegan a esas celdas con `(HL)` (`Keeper` `$BCD8`, `$D8FE`, `$D901`,
  `$D90A`; `Player` `$C0B1`, `$C105`, `$C108`) leen `game.mem` y conservan la marca.
- **Una marca medida con el acceso por `game.mem` solo sale si la línea siguiente es el acceso** y ese acceso avisa (se pasa a
  `Cells` ahí mismo). La primera versión del barrido sacaba la marca aunque el acceso estuviera más abajo: `$D2A0` lanzó por la
  regla 2 (`BALL_HEIGHT` tiene dueño), pero otras 9 (`$CD67`, `$CDA3`, `$CFD0`, `$D2B5`, `$C712`, `$AEEE`, `$AF23`, `$AF6C`, `$B034`)
  leen celdas sin dueño y habrían quedado una instrucción antes **sin lanzar**. Quedaron con su marca.
- **Después de un `game.ldir` el acceso no avisa** (`$A671`, `Screen`): el `LDIR` cobra su propio `pc()` y el reloj deja de
  conducir hasta la marca siguiente. Lanza (`A671 no esta marcada`); la marca queda.
- `$BBC2` (`game.B(index)`), `$C047`, las 24 ambiguas y las de `camera.lead` (campo de `Camera`) quedaron con su marca.

Herramientas, en `nightly/runs/emlyn-oop/celdas/`: `barrer.py` (el `sacar.py` por clase con las reglas de arriba), `ptr.py`
(accesos por `Cells` cuya marca anterior es de puntero), `rev.py` (marcas sacadas con un registro o una llamada en la línea
siguiente), `v2.sh` y `commit.sh`.

Total: 667 marcas `code.at` menos (de 1.776 a 1.109 líneas de marca), 147 accesos pasados a `Cells` y −572 líneas netas en las
13 clases (+271 −843, con las 91 del mecanismo).

Queda: `Camera`, los menús, los accesores con dirección (`role(0xB4BB)`), las 10 marcas de arriba (con `$D2A0`) más `$C916` y `$C977` de
`Restart` (basta pasar su acceso a `Cells`) y las de `kickSound` fuera de `Ball` (`$AF45`, `$B042`, `$C00E`). El lote completo
del fuzz (dos semillas, 20.000 corridas) contra `v-g4.log` quedó corriendo sobre el estado final: `celdas/r11.full.result`.

Para el paso de tipos (no se hizo): sin sus marcas quedan juntas las dos mitades de una posición en `Player` `$BFF7`
(`bX`, `bY` y enseguida `BALL_OUT_X`, `BALL_OUT_Y`), `Keeper.ballWithinReach` (`aX`/`bX`, `aY`/`bY`) y `Keeper.atTarget`
(`deltaXHigh`, `deltaXLow`, `deltaY`): ahí un `Position` y la distancia por mitades se leen naturales.

## Qué quedó sin probar

- Los modos de menú del fuzz, con la sonda y con el mecanismo: 163 de las 201 marcas no ejecutadas son de `Menu`,
  `MenuText`, `Squad` y `Competition`.
- El fuzz a un cuarto de las corridas habituales (5.000 por modo): la sonda con una semilla, el mecanismo con dos.
- `branch` sin dirección: medido, no prototipado.
- Las 425 marcas deducibles cuyo acceso hoy es `game.mem`: la deducción está medida, sacarlas no.
- El lockstep de escrituras dentro de `OopFuzz` (hoy compara el estado final): sería el mismo hash por corrida.
- Las 319 marcas sobre instrucciones que no tocan memoria, no preparan un registro ni llaman: supongo que parte sobra.
- `live.py` y el juego jugado a mano con el mecanismo.

## Dónde quedó

`/home/fernando/detodo/spectrum/investigacion/tools/traduccion/nightly/emlyn-tools/reloj/`: `reloj-accesos.diff`,
`reloj-accesos-375.diff` (con las 375 marcas sacadas), `Lockstep-writeLog.diff`, `sacar.py`, `wcmp.py`, `sonda/` (sonda,
informe `report2.py`, prototipo `proto.py`) y `datos/` (veredicto por dirección en `all3.tsv.sites2`, por `branch` en
`all3.tsv.branch`).
