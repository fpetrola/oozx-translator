# Experimento: el arquero de Emlyn a objetos

Fecha: 2026-12-18. Parte de la fuente anotada del commit d033fdf. No hay nada commiteado.

## Resultado

Toda la IA del arquero (etiqueta `IA.Arquero`, 63 métodos más las dos rutinas por estado `$93CB_2` y `$93CB_20`) quedó reescrita sin registros ni banderas, sobre clases que son vistas de la memoria del juego. El resto del juego no cambió: sigue llamando a las mismas tres entradas, que ahora son adaptadores de una a siete líneas.

| Comprobación | Resultado |
|---|---|
| Lockstep contra la traza de referencia de r4 | llega al cuadro 71451, `EMULATED 0` |
| PC, R, IX, IY y registros alternativos en cada fin de cuadro | iguales en los 71.450 |
| Memoria desde `$4000` en cada fin de cuadro (sin las dos pilas) | igual en los 71.450 |
| T-states en cada fin de cuadro | iguales en los 71.450 |
| A, F, B, C, D, E, H, L en cada fin de cuadro | distintos en 753 cuadros (ver "Registros muertos") |
| Fuzz diferencial contra la fuente anotada, con interrupción simulada | 1.500.000 corridas, 0 diferencias; cubre 483 de las 485 instrucciones |

El lockstep que se usó **no es** `emlyn-vtanda.sh`: ese exige todos los registros iguales y una reescritura sin registros no puede cumplirlo. Es `emlyn-tools/oop-vtanda.sh`, que se explica abajo.

## Dónde está

- `translator/src/annotated-oop/java/com/fpetrola/z80/minizx/emulation/`: copia de `Emlyn.java` más `Keeper`, `Entity`, `Ball`, `Match`, `Geometry` y `Z80Code`. Fuera de Maven, igual que la copia anotada.
- `investigacion/tools/traduccion/nightly/emlyn-tools/oop-vtanda.sh`: la V-tanda de este experimento.
- `emlyn-tools/OopFuzz.java`: el fuzz diferencial.
- `emlyn-tools/oop-costs.py`: genera la tabla de costos de `Z80Code` desde los `pc()` de la fuente anotada.
- `investigacion/tools/traduccion/check/Lockstep.java`: tres propiedades nuevas, todas apagadas por defecto (`looseRegs`, `frameLog`, `memDump`). El `Lockstep.class` compartido de `runs/emc/check` no se tocó: el script compila el suyo en un directorio temporal.

Para repetirlo:

```
bash investigacion/tools/traduccion/nightly/emlyn-tools/oop-vtanda.sh \
  translator/src/annotated-oop/java/com/fpetrola/z80/minizx/emulation BBBC-BD13,D244-D29C,D6E3-D95C
```

## Las clases

Ninguna guarda estado: cada getter lee la memoria del juego y cada setter la escribe. La única fuente de verdad sigue siendo `mem`.

| Clase | Líneas | Qué es |
|---|---|---|
| `Entity` | 121 | una columna de las tablas paralelas (`base = ENTITIES + índice`): `action()`, `height()`, `direction()`, `actionTimer()`... Incluye el enum `Action` con las 15 acciones conocidas |
| `Ball` | 45 | la entidad 7 más sus celdas sueltas: `isLoose()`, `heldBy(n)`, `lastTouch()`, `touchCooldown(n)` |
| `Match` | 72 | estado del partido, turno, temporizador, opciones, y la búsqueda del arquero en pantalla (`$BBBC`) |
| `Geometry` | 113 | las celdas de trabajo `POSITION_A/B`, `DELTA_X/Y`, `DISTANCE`, `DIRECTION_TO_TARGET` y las rutinas del juego que las llenan |
| `Keeper` | 760 | el comportamiento: `tryToSave()`, `guardGoal()`, `holdBall()` y sus pasos privados |
| `Z80Code` | 79 | por dónde iría el Z80 original (ver "El reloj") |

`Ball` hereda de `Entity` porque en el juego la pelota **es** la entidad 7: `BALL_HEIGHT`, `BALL_DIRECTION`, `BALL_SPEED` y `BALL_BOUNCE_PHASE` son sus campos de entidad, con otro nombre. Eso responde la pregunta de si existe algo que pueda tomarse como `Ball` o `Match`: no como objetos, sí como direcciones fijas con sentido propio, y alcanza para envolverlas.

Por qué son clases nuevas y no métodos de `Emlyn`: `Emlyn` es la fuente generada de 47.000 líneas que la copia tiene que poder comparar con el catálogo; el objetivo del experimento es justamente sacar un concepto de ahí.

## Líneas

| | Antes | Después |
|---|---|---|
| Código del arquero en `Emlyn.java` | 1.985 (65 métodos) | 16 (3 adaptadores) |
| `Keeper.java` | | 760, de las cuales 241 son llamadas al reloj |
| Vistas (`Entity`, `Ball`, `Match`, `Geometry`) | | 351 |
| `Z80Code` | | 79 |
| Total | 1.985 | 1.206 |

Neto: −779 líneas. Las vistas y el reloj se pagan una vez; el segundo concepto que se convierta los reusa. Lo que se reusó del juego: las 15 rutinas de geometría, temporizador y azar que el arquero llama (`copyEntityIYPosition`, `fineDirectionToTarget`, `randomReboundDirection`...) siguen siendo las originales, sin copia.

Son 485 instrucciones Z80 (1.067 bytes) en tres rangos: `$BBBC-$BD13`, `$D244-$D29C`, `$D6E3-$D95C`.

## Antes y después: `keeperTryToSave`

Antes (primeras 40 de 381 líneas; así sigue hasta el final):

```java
pc(48090, 2, 19);
A(mem(IY() + ENTITY_ACTION, 48090));
pc(48093, 1, 7);
int var5 = A();
alu("cp", var5, 2);
pc(48095, 1, 5);
if(flag(1, false)) {
   tstates(6);
   return;
} else {
   pc(48096, 1, 7);
   int var6 = A();
   A(alu("sub", var6, 2));
   pc(48098, 1, 4);
   int var7 = A();
   A(alu("rlca", var7));
   pc(48099, 1, 4);
   E(A());
   pc(48100, 1, 7);
   D(0);
   pc(48102, 1, 10);
   HL(KEEPER_REACH_HEIGHTS);
   pc(48105, 1, 11);
   int var8 = DE();
   int var9 = HL();
   HL(alu("add16", var9, var8));
   pc(48106, 1, 13);
   A(mem(BALL_HEIGHT, 48106));
   pc(48109, 2, 19);
   int var10 = mem(IY() + ENTITY_HEIGHT, 48109);
   int var11 = A();
   A(alu("sub", var11, var10));
   pc(48112, 1, 7);
   if(flag(1, true)) {
      tstates(5);
   } else {
      pc(48114, 1, 7);
      A(0);
   }
   pc(48116, 1, 7);
   ...
```

Después (el método entero):

```java
void tryToSave() {
   code.at(0xBBD0);
   game.wMem(Emlyn.SCRATCH_ENTITY, index());
   code.at(0xBBD3);
   ball.asIX();
   code.at(0xBBD7);
   geometry.copyB();
   code.at(0xBBDA);
   Action action = action();
   if (!action.atLeast(Action.READY)) {
      code.exit(0xBBDF);
      return;
   }
   code.at(0xBBEA);
   int ballHeight = ball.height();
   code.at(0xBBED);
   int above = ballHeight - height();
   if (above >= 0)
      code.jump(0xBBF0, 0xBBF4);
   else
      above = 0;
   int reach = Emlyn.KEEPER_REACH_HEIGHTS + tableRow(action, Action.READY);
   if (above >= game.mem(reach)) {
      code.exit(0xBBF5);
      return;
   }
   if (above < game.mem(reach + 1)) {
      code.jump(0xBBF8, 0xBC63);
      blockWithBody();
   } else
      saveWithHands();
}
```

Y la atajada en sí:

```java
code.at(0xBC28);
releaseJoystick();
code.at(0xBC2B);
ball.clearKickPower();
code.at(0xBC2E);
becomeKeeperWithBall();
code.at(0xBC32);
int me = game.mem(Emlyn.SCRATCH_ENTITY);
code.at(0xBC35);
ball.heldBy(me);
code.at(0xBC3A);
match.keeperHoldsBall();
```

## Antes y después: el lado de la volada

Es el caso donde más se gana. El original decide el lado combinando dos acarreos con rotaciones:

```
D847: LD A,(9310); LD E,A; LD A,(9271); SUB E; PUSH AF; JR NC,D854
D852: CPL; INC A
D854: CP 40; RL E; POP AF; RLA; XOR E; RRCA; LD A,04; JR C,D862
D860: LD A,05
```

En la fuente anotada eran dos métodos (`chooseDiveSide`, `diveSideFromAngle`) y 37 líneas de `alu("rl", ...)`, `alu("rla", ...)`, `alu("rrca", ...)`. Ahora:

```java
int angle = geometry.direction() - heading;
...
boolean firstSide = angle < 0 != Math.abs(angle) < 0x40;
...
action(firstSide ? Action.DIVE : Action.DIVE_OTHER_SIDE);
```

Qué hace quedó a la vista: el lado sale del signo del ángulo entre el rumbo de la pelota y la dirección hacia ella, invertido cuando el ángulo es menor que 90 grados.

## El reloj: lo que no se pudo sacar

Las líneas `code.at(0x....)` son el precio de mantener el comportamiento exacto. No se pueden quitar por dos razones que se midieron:

1. **El azar es el registro R**, que cuenta instrucciones ejecutadas. Si el arquero ejecuta una instrucción de más o de menos, la próxima tirada de dado de todo el juego cambia. Además el corte de cuadro de la grabación está contado en instrucciones.
2. **La interrupción cae en el medio.** En r4, 272 fines de cuadro caen dentro del código del arquero, y la ISR hace la física: mueve la pelota y los jugadores. `copyEntityIYPosition` relee `TICKS` y repite la copia si la ISR corrió en el medio, lo que muestra que el original lo sabe. Entonces cada lectura y cada escritura de memoria tiene que ocurrir en la misma instrucción que en el original.

`Z80Code` resuelve las dos: `code.at(dirección)` cobra las instrucciones originales desde donde estaba hasta esa dirección inclusive (llamando al mismo `pc()` de siempre, así la interrupción entra en el mismo punto y con el mismo PC), y lo que sigue en Java es el efecto de esa instrucción. `code.jump(dirección, destino)` es un salto tomado. Si una dirección no está en el camino recto desde la anterior, `at` tira una excepción: un error de camino se ve en la primera corrida, no como una divergencia 20.000 cuadros después.

La consecuencia es que el Java sigue el flujo de control del original rama por rama. Donde la lógica sería `Math.max(above, 0)`, hay un `if` porque las dos ramas cuestan distinto.

## Lo que no se convirtió y por qué

- **Parámetros por celdas de trabajo.** `ballWithinReach` recibe la caja en `SCRATCH_VALUE` y la fila en `DIRECTION_TO_TARGET`. Podrían ser parámetros Java, pero la celda `$9276` la usan también otras tareas y no demostré que la ISR no la toque, así que se escribe y se relee de memoria en el momento original.
- **La entidad viaja en IY e IX.** Las rutinas de geometría que quedaron en el juego reciben la entidad en un registro. `Entity.asIY()` y `asIX()` son esa costura.
- **B e IY en la búsqueda del arquero.** Se mantienen exactos porque el resto del juego los sigue viendo mucho después (en la primera corrida B quedaba distinto durante cientos de cuadros).
- **SP.** Dos `PUSH` del original se reproducen (`game.push`) porque la ISR guarda SP en memoria: sin eso la memoria difería en 7 cuadros. El valor empujado en la volada no es el AF original; solo SP es exacto ahí.
- **El dominio de la acción.** `Action` es un enum de 15 valores: un byte de acción fuera de 0 a 14 tira excepción, donde el original indexaría basura. No pasó en r4.
- **La entidad en turno.** `Keeper` toma la entidad de IY una vez. Si `ROUND_ROBIN_ENTITY` cambiara en el medio de la rutina, el original seguiría a la nueva y la reescritura no. El fuzz lo mostró cuando la interrupción simulada tocaba esa celda; se la excluyó porque es una variable del bucle principal.
- **La salida por `unwinding` de `$93CB_2`** (códigos 1 y 3) se reemplazó por una excepción: `fineDirectionToTarget` resuelve su escalera de pila adentro y no puede salir desenrollando.

## Registros muertos y por qué hay otro lockstep

El lockstep por traza compara, en cada fin de cuadro, PC y todos los registros. Una rutina reescrita sin registros deja A, F, BC, DE y HL con lo que había antes. El código que sigue los pisa antes de leerlos, pero si el cuadro termina en esa ventana la comparación falla.

`oop-vtanda.sh` corre el mismo `Lockstep` con `-DlooseRegs=A,B,C,D,E,H,L,F`: esos registros se cuentan en vez de detener. Todo lo demás sigue siendo obligatorio: cuadro, PC, R, IX, IY, BC', DE', HL'. Y agrega lo que la traza no tenía: un registro por cuadro con el hash de la memoria desde `$4000` y los T-states, comparado contra el de la fuente anotada.

Resultado: 753 cuadros con algún registro suelto distinto, 262 dentro del código reescrito y 491 afuera (B en 316, F en 241, A en 217, C en 161, E en 118, H y L en 82, D en 46).

Que estén muertos se demuestra en la sección «Registros sueltos: prueba de vida», con análisis de vida sobre el código Z80 de cada continuación. Además, en 71.450 cuadros el flujo (PC y R) y la memoria nunca se apartaron.

El lockstep contra el Z80 (`LOCKSTEP=z80`) no se puede correr: compara registros en cada instrucción.

## Ramas sin probar en r4

De las 485 instrucciones, 53 no corrieron nunca en r4:

| Rango | Qué es |
|---|---|
| `$BC1D-$BC24` | el sorteo con R entre agarrar y desviar (las 2 atajadas fueron agachado o estirado) |
| `$BC3F-$BC61` | todo el desvío con las manos |
| `$BC93` | el piso de 32 en la velocidad del rebote |
| `$BCE4` | corrimiento negativo de las manos en X |
| `$D275`, `$D921` | arquero del equipo que ataca a la izquierda |
| `$D76E-$D770` | pelota hacia el arco derecho |
| `$D6FF` | volver a en guardia después del salto |
| `$D792-$D7B1` | arquero manual (sin `OPTION_AUTO_GOALIE`) |
| `$D7FD-$D805`, `$D80B-$D817` | pelota de frente a media altura o alta: esperar y saltar |
| `$D82F-$D830` | arquero por debajo de la pelota al agacharse |

O sea que en r4 solo actuó el arquero del arco izquierdo, con arquero automático.

Para esas ramas está `OopFuzz`: llama a las tres entradas de las dos clases (anotada y reescrita) sobre el mismo estado al azar y compara memoria, cantidad de instrucciones, T-states, R, IX, IY, SP, PC y código de salida. En la mitad de las corridas, al llegar a una cantidad de instrucciones al azar reemplaza todas las variables del juego por otro estado, como haría una ISR que tocara todo: una lectura o escritura corrida una instrucción aparece como diferencia. En 1.500.000 corridas (semilla 4) no hubo ninguna diferencia, y pasaron por 483 de las 485 instrucciones.

Quedan dos instrucciones que no corrieron ni en r4 ni en el fuzz: `$D82F-$D830`, el cambio de signo cuando el arquero está por debajo de la pelota al agacharse (`collectLowBall`, el `Math.abs`). Esa rama está convertida solo por lectura. El bloque que la contiene (`$D825-$D833`) corrió una sola vez en el fuzz, así que también está poco probado; lo mismo `$D80B-$D80D` (6 veces).

El fuzz corre sin la ISR real y con estados que el juego quizá no alcanza; prueba que las dos versiones hacen lo mismo, no que esas ramas se comporten bien en una partida.

El fuzz encontró un error real que r4 no podía mostrar: el índice de tabla `(acción - 2) * 2` no coincidía con el `RLCA` original cuando la acción era menor que la base. Está corregido (`tableRow`).

Tres mutantes hechos a propósito confirmaron que el fuzz ve lo que tiene que ver: una lectura adelantada (21 diferencias en 90.000), una constante cambiada (7) y una escritura adelantada (5).

## Qué fue difícil

- Entender qué compara el lockstep y que 272 cuadros terminan dentro del arquero. Eso decidió todo el diseño.
- Que las rutinas del arquero no son métodos: `$93CB_2` y `$93CB_20` son tajadas de la rutina gigante del turno y devuelven un código que el llamador traduce a un `break` con etiqueta. Hubo que deducir a qué dirección corresponde cada código.
- Los trucos de banderas (la volada, el acarreo que pasa entre dos `SBC` en el alcance de las manos, el `DJNZ` que divide una vez menos de lo que parece).
- Las dos pilas: los registros muertos que la ISR empuja hacían diferir la memoria hasta excluirlas.

## Cómo generalizaría con `lift`

1. **Las vistas son mecánicas.** `abstracciones-tablas.md` ya tiene, por etiqueta, cada celda con su nombre: `Entity`, `Ball`, `Match` y `Geometry` se generan de ahí. Lo que hay que decidir a mano es el nombre de cada operación (`heldBy`, `keeperHoldsBall`).
2. **El reloj lo puede emitir el traductor.** Ya conoce el costo de cada instrucción (es quien escribe los `pc()`). Un `lift` que reemplace un bloque por una expresión puede dejar el `code.at` del bloque. Lo que no puede hacer solo es fusionar ramas de costo distinto.
3. **La salida de registros necesita análisis de vida.** Con eso `lift` sabría qué registros dejar exactos (acá: IX, IY, B en una rutina) y el lockstep sabría cuáles no comparar, en vez de una lista fija.
4. **El oráculo cambia.** Para código reescrito la prueba es memoria por cuadro más fuzz diferencial con interrupción, no registros. Las dos herramientas quedan hechas y no dependen del arquero: sirven para la próxima abstracción cambiando los rangos y las entradas.
5. **El paso siguiente a esto**, que el experimento no dio: sacar el reloj. Requiere que el azar deje de ser R (un `Azar` propio) y que la ISR deje de compartir memoria sin orden con el bucle principal. Ahí el comportamiento ya no sería idéntico al Z80 cuadro por cuadro, y la verificación tendría que ser otra.

## Registros sueltos: prueba de vida

Resultado: **ningún registro suelto está vivo** donde el código reescrito vuelve al código sin convertir. No hubo que cambiar nada en `Keeper`. La prueba la hace `nightly/emlyn-tools/live.py` y depende de los supuestos que se listan abajo.

**Cómo prueba.** Para cada salida de los rangos `BBBC-BD13,D244-D29C,D6E3-D95C`, sigue el código Z80 de la continuación con un solo registro marcado (A, F, B, C, D, E, H o L; F se parte en S/Z/P/H/N y acarreo, porque INC, DEC y las rotaciones conservan una de las dos partes). El registro queda **vivo** si su valor llega a una escritura en memoria, a una dirección de memoria, a una condición de salto, a un puerto o a `JP (HL)`. Queda **muerto** si se lo pisa con un valor que no depende de él. Las llamadas se siguen con pila de retorno. `PUSH`, `POP`, `EX` y `EX (SP),HL` mueven la marca. `LD (nn),SP` y `LD SP,(nn)` guardan y recuperan la pila. Cuando SP apunta a datos (la ISR usa SP como puntero), un `PUSH` marcado cuenta como escritura en memoria. Si el análisis no puede seguir (un RET a un llamador desconocido, un `JP (HL)` sin tabla), el resultado es **desconocido**, no muerto.

Se corrió sobre la imagen de memoria del cuadro 18614 (`Lockstep -DmemDump`), no sobre la de carga: el juego modifica su propio código. Respecto de la imagen de carga cambian 14 bytes del bucle principal y de la salida del partido (`$94DF-$94ED`, `$9544-$954C`) y 51 de la ISR, y con la imagen de carga el análisis de la salida del partido salía distinto. Los tres rangos reescritos son iguales en las dos imágenes.

```
cd <dir con mem.bin del memDump>; python3 nightly/emlyn-tools/live.py BBBC-BD13,D244-D29C,D6E3-D95C \
  jp=C777:C778:13 jp=9571:9572:6 jp=94DE:94EF:8 jp=954E=6E0E jp=162C=5CC0 cut=6E18 isr=963E
```

| Salida | Continuación | Vivos | Veredicto |
|---|---|---|---|
| `RET` de `$BBBC` (las 7 salidas: `$BBCD`, `$BBDF`, `$BBF5`, `$BC10`, `$BC13`, `$BC7F`, `$BCAD`) | `$C42A` (después de `CALL Z,$BBBC` en `$C427`) | ninguno | muertos. B y C llegan al despacho por estado (`$C777`) y mueren en cada uno de los 13 destinos |
| `$D6E8`, `$D703`, `$D727`, `$D759`, `$D817`, `$D844`, `$D8B7` (`JP $B42A`) | `$B42A` | ninguno | muertos, incluida la salida del partido al menú (ver supuestos 4 y 5) |
| `$D27D`, `$D285`, `$D953` (`JP $B521`) | `$B521` | ninguno | muertos |
| `$D95A` (`JP $B4BB`) | `$B4BB` | ninguno | muertos |
| `$D29A` (`JP $B4AF`) | `$B4AF` | ninguno | muertos |
| `$D294` (`JP Z,$CA60`) | `$CA60` | ninguno | muertos |
| `$93CB_2`, salida por excepción (códigos 1 y 3) | ninguna | — | no es una salida del Z80: `$BDD3` vuelve siempre a `$D7DB`. Su `POP HL; JP $BE03` (`$BDCF`) descarta el retorno de una llamada interna. La excepción de `Z80Code.call` no puede saltar |
| ISR `$963E`, en cuadros que terminan dentro del código reescrito | vuelve con `RETI` al punto interrumpido | ninguno | cada registro vuelve intacto al mismo registro; la copia en la pila solo se vuelve a leer con los `POP` finales |
| Llamadas a rutinas sin convertir (`$B2E0`, `$B2FE`, `$B31C`, `$B35B`, `$B6EF`, `$BBA8`, `$BDD3`, `$D403`, `$D40B`, `$D60A`, `$D6B8`) | la rutina | ninguno | muertos o pasan sin tocar de vuelta al código reescrito (ver abajo) |
| `$D282 CALL $B6FA` | `$B6FA` | A | exacto: `timerElapsed(100)` pone A = `$64` como `LD A,$64` |
| `$D8BF CALL $BACE` / `$D8C8 CALL $BACE` | `$BACE` | A | exacto: `game.A(7)` y `game.A(match.entityInTurn())` = `LD A,(ROUND_ROBIN_ENTITY)` |
| `$D7A8 CALL $BADC` | `$BADC` | A | exacto: `game.A(7)` |
| `$D7C4 CALL $B6C0` | `$B6C0` | A | exacto: A sale de `$B31C`, llamada justo antes (`$D7C1`) sin nada en el medio, y esa salida no depende de ningún registro de entrada |

**Lo que vuelve al código reescrito.** De las rutinas llamadas, el Java lee solo A después de `$BBA8` y de `$BDD3`, el signo después de `$D60A` y de `$D6B8`, y el acarreo después de `$B6FA`. Ninguno de esos valores depende de un registro de entrada. Lo que sí pasa sin tocar (B, C y a veces F) termina en alguna de las salidas de la tabla, que están analizadas con los 8 registros marcados.

**Supuestos** (no los prueba la herramienta):
1. `$C777`: el estado de entidad (`IY-37`, bit 7 en 0) va de 0 a 12, las 13 entradas de `$C778`.
2. `$9571`: el índice es 6 − C con C de 1 a 6 (`LD B,6` en `$954F`); son 6 entradas.
3. `$94DE`: 8 entradas, porque el índice es `AND 07`.
4. Salida del partido: `$954E JP (HL)` va a `$6E0E`, el retorno del único `CALL $162C` con HL = `$7FF7`/`$7FFA` (`$6E0B`). En el memDump, `$9249` vale `$6E0E`. En ese camino, `$162C` (`JP (HL)` de la ROM) va a `$5CC0`, que `$6E53` acaba de guardar en `$5C2C`; ninguno de los otros que escriben `$5C2C` aparece en el camino. B, C y D mueren en `$5CC0` y en la ROM (`$0E44`).
5. `cut=6E18`: al salir del partido E = `$FF` (`LD E,$FF` en `$94AC`; `$9534-$954E` lo guarda y lo recupera con `PUSH DE`/`POP DE`). Entonces `OR E; ADD A,A` en `$6E11` deja el acarreo prendido y `JR C,$6E53` siempre salta.
6. La pila: lo que queda por debajo de SP está muerto. Los `LD SP,HL` de la ISR apuntan a la pantalla y a las tablas de sprites, no a las celdas donde guardó los registros. Los bytes del código que se modifican entre cuadros son operandos, no instrucciones.
7. Durante el partido la única ISR es `$963E`.

**Las 753 diferencias del lockstep**, explicadas:
- **262 dentro del código reescrito**: la ISR devuelve cada registro intacto, así que no importan.
- **491 afuera**, en dos lugares:
  - dentro de las rutinas llamadas: llevan B y C del Java sin leerlos;
  - en las continuaciones: ahí los registros sueltos mueren antes de leerse.

`live.py` encontró dos llamadores falsos en el memDump (`$DD13`, `$FD3B`): son datos que parecen `CALL`. En la imagen de carga el único llamador es `$C427`.

La herramienta tiene 150 líneas y usa el desensamblador de `dz.py` (se agregó un `if __name__=='__main__'` para poder importarlo). Para otra abstracción basta cambiar los rangos. Hay que agregar los `jp=` que el análisis pida (lo informa como desconocido, con `LIVE_PATH=1` para ver el camino) y justificar cada `cut=`.
