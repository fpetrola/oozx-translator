# Experimento: la física de los jugadores de Emlyn a objetos

Fecha: 2026-12-19. Sigue a `oop-arquero.md` y `oop-pelota.md` con la misma técnica, sobre la misma copia (`translator/src/annotated-oop`). No hay nada commiteado. Lo hizo Opus.

## Resultado

El bucle de física de las entidades (`$9E36-$A173`, la primera parte de la mitad de física de la interrupción) quedó reescrito sin registros ni banderas: joystick, temporizadores, disparo retenido, giro, paso al costado, aceleración y frenada, movimiento (`moveEntity`, compartido con la pelota), límites de la cancha y salto. En la interrupción, 607 líneas de bloques con etiquetas y 89 métodos-tajada se reemplazaron por una línea: `match.moveEntities();`.

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` con los rangos del arquero, la pelota y `9E36-A173` | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 |
| Registros sueltos distintos | 753 cuadros, los mismos que con el arquero solo: ningún fin de cuadro cae en el bucle, porque corre dentro de la ISR |
| Fuzz diferencial (`OopFuzz -Dball -Dfrom=9E36`) | 300.000 corridas, 0 diferencias; cubre las 401 instrucciones (ya las cubría la corrida de 20.000) |
| Fuzz de la pelota con el estado extendido (`-Dball`, desde `$A174`) | 100.000 corridas, 0 diferencias |
| Mutantes | 3 de 3 detectados en el fuzz; uno además detectado por el lockstep |
| Vida de los registros sueltos (`live.py`) | ninguno vivo en las salidas nuevas; la única salida del bloque cae dentro de la pelota |
| Arquero y pelota | siguen pasando: es la misma corrida |

## Alcance: qué se convirtió y por qué ese bloque

El bloque es el bucle entero `beginEntityPhysicsLoop` `$9E36` … `nextEntityInPhysicsLoop` `$A15A`, más el rozamiento de la pelota suelta antes del bucle y las dos esperas del cambio de jugador después. Es cerrado: entra por un solo punto (`$9E36`, desde `$9E33`) y sale por uno (cae en `$A174`, la física de la pelota ya reescrita). Cortar más chico no tenía sentido: `moveEntity` es el corazón del bucle y lo usan pelota y jugadores en la misma vuelta.

Son 89 métodos borrados: 81 con `@abstraccion Jugador`, y además `applyBallFriction`, `storeBallSpeed`, `moveEntity`, `ballStepBank`, `mirrorBallStepIndex` (Pelota), `copyHumanControlsToEntity` y las cuatro tajadas de las esperas del cambio de jugador (Control), `testRightGoalLine` y `testLeftGoalLine` (Cancha). Eran los que la conversión de la pelota había dejado por ser de toda entidad.

La etiqueta `Jugador` tenía 118 elementos, no 119 métodos: 89 métodos y 29 constantes. Quedan 8 métodos:

| Método | Por qué no |
|---|---|
| `selectEntitySpriteFrame` `$A682` | es de `Sprite` (cuadro por rumbo, animación y acción); el bucle la sigue llamando con `code.call` |
| `resolveChallenge` `$B09A`, `drainBothChallengers` `$B0AB` | la disputa de la pelota, tarea 1 del bucle principal: va con la toma (`oop-pelota.md`, grupo "Toma y disputa") |
| `transferHumanControl` `$B287` | `Control.Seleccion`, bucle principal |
| `resetEntitiesForRestart` `$BA95` | `Reanudacion` |
| `entityIndexToIY` `$BACE`, `entityIndexToIX` `$BADC` | rutinas del juego que reciben el índice en A; las usan arquero y pelota vía `code.call` |
| `refreshEntityFitness` `$BAEA` | `Plantel`: escribe `ENTITY_ACCELERATION` y `ENTITY_TACKLE` desde la energía de la ficha, en el bucle principal |

## La ISR: cómo se trató

Todo el bloque corre **dentro** de la ISR `$963E` (sin `EI`), antes de la pelota. Igual que con la pelota:

- Ningún fin de cuadro cae en el código reescrito; los registros sueltos distintos son los mismos 753 cuadros del arquero.
- El reloj (`code.at`) se mantiene en cada instrucción: R y los T-states se comparan al fin de cada cuadro, el `LD A,R` de la media vuelta (`$A01F`) lee R, y con el orden exacto el fuzz puede usar su interrupción simulada.
- IX y B se mantienen exactos (`game.IX`, `game.B` en `Match.moveEntities`): `selectEntitySpriteFrame` lee IX, y B es el índice que compara `$9E82` y que el original deja en `0xFF` al salir.
- `PUSH AF`/`POP AF` del giro y `PUSH HL`/`POP HL` del fondo derecho se reproducen con `game.push`/`game.pop` (HL exacto, AF no; supuesto 6 de `oop-arquero.md`).

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Player` | | 523 | nueva: `physics()` y sus pasos privados; ~200 líneas son del reloj |
| `Entity` | 149 | 274 | `move()` (`$A04B`, con `moveY`/`moveX`), `speedBank()`; `get`/`set` pasan a ser del paquete; el campo `code` sube de `Ball` y `Keeper` |
| `Match` | 72 | 121 | `moveEntities()` (el bucle, el rozamiento y las esperas del cambio de jugador); campo `code` |
| `Ball` | 888 | 904 | `owner()` (reusado en dos lugares que leían `BALL_OWNER` a mano) y `roll()` (`$9E43`, el rozamiento); sin campo `code` |
| `Keeper` | 760 | 758 | sin campo `code` (lo hereda) |
| `Z80Code` | 87 | 88 | la tabla de costos de `$9E36-$A173` |
| `Emlyn` | 45.094 | 43.181 | el bucle de la ISR → `match.moveEntities();`; 89 tajadas borradas |

Por qué `Player` es una clase nueva: no va en `Entity` porque `Ball` hereda de ahí y nada del joystick, el giro, los fondos ni el salto se aplica a la pelota; no va en `Keeper` porque es de las 7 entidades (el arquero es un jugador más en este bucle). `move()` sí va en `Entity`: es el `mover()` compartido que `abstracciones.md` pedía como superclase `Movil`, y `Entity` ya es esa superclase. El bucle va en `Match`, al lado de `keeperTriesToSave`, que es el otro recorrido de entidades con IY/IX y B exactos.

## Líneas

| | Antes | Después |
|---|---|---|
| Código del bucle en `Emlyn.java` | 1.913 (bloque de 607 + 89 métodos) | 1 |
| `Player.java` | | 523 |
| `Entity.java` | 149 | 274 |
| `Match.java` | 72 | 121 |
| `Ball.java` | 888 | 904 |
| `Keeper.java` | 760 | 758 |
| `Z80Code.java` | 87 | 88 |
| Total de la copia | 47.163 | 45.962 |

Neto: **−1.201 líneas** en la copia. `OopFuzz.java` creció 22 (`-Dfrom` y las celdas de los jugadores al azar).

Se reusó: `Entity` como vista (y como lugar de `move()`), `Ball.isLoose`, `Action` (las acciones con tiempo son `HEADER` y de `CROUCH` en adelante salvo `CELEBRATE`), el reloj `Z80Code` entero y su generador `oop-costs.py`, `code.call` para `selectEntitySpriteFrame`, y las herramientas `oop-vtanda.sh`, `OopFuzz` (`-Dball` ya corría la ISR entera, así que pasaba por el bucle; se extendió, no se copió) y `live.py` sin cambios.

## Antes y después: el giro

El original (`$A012-$A045`) decide el lado del paso con el mismo truco de acarreos que la volada del arquero:

```
A012: SUB (IX-82); PUSH AF; JR NC,A01A
A018: CPL; INC A
A01A: CP 40; JR NZ,A026
A01E: POP AF; LD A,R; RRA; JR C,A032
A024: JR A02E
A026: RLA; LD E,A; POP AF; RLA; XOR E; RRA; JR NC,A032
A02E: LD A,10; JR A034
A032: LD A,F0
A034: ADD A,(IX-82); AND 70; LD (IX-82),A; LD A,(IX-53); SUB 10; JR NC,A045
A043: LD A,00
A045: LD (IX-53),A
```

En la fuente anotada eran ocho tajadas (`turnTowardDirection`, `chooseTurnSide`, `chooseRandomTurnSide`, `applyTurnStep`, `storeSpeedAfterTurn`...) y un flujo con dos etiquetas anidadas. Ahora:

```java
private void turn(int toward) {
   code.at(0xA012);
   int difference = toward - direction();
   code.at(0xA015);
   game.push((difference & 0xFF) << 8);
   if (difference >= 0)
      code.jump(0xA016, 0xA01A);
   int angle = Math.abs(difference);
   boolean increase;
   if (angle == 0x40) {
      code.at(0xA01E);
      game.pop();
      code.at(0xA01F);
      increase = (game.R() & 1) == 0;
      ...
   } else {
      ...
      increase = difference < 0 != angle < 0x40;
      ...
   }
   ...
   int heading = (increase ? 0x10 : 0xF0) + direction() & 0x70;
   code.at(0xA039);
   direction(heading);
   ...
}
```

El lado sale del signo de la diferencia, invertido cuando el ángulo es menor que 90 grados; en la media vuelta exacta lo decide el bit 0 de R.

Y el bucle, que en la ISR era un `while(true)` con una bandera `entry` y 600 líneas de etiquetas:

```java
void moveEntities() {
   ...
   if (ball.isLoose()) {
      ball.roll();
      code.jump(0x9E53, 0xA04B);
      ball.move();
      ...
   }
   for (int index = 6; index >= 0; index--) {
      new Player(game, Emlyn.ENTITIES + index).physics();
      ...
   }
   ... esperas del cambio de jugador ...
}

void physics() {
   takeHumanControls();
   keepOrder();
   countDown();
   steer();
   code.at(0xA048);
   code.call(game::selectEntitySpriteFrame);
   move();
   code.at(0xA0F9);
   stayOnPitch();
   jump();
}
```

## Lo que no se convirtió adentro del rango y por qué

- **`selectEntitySpriteFrame` (`$A682`)**: `CALL` a una rutina de `Sprite`; queda con `code.call` y con IX exacto.
- **IX y B**: se escriben en cada vuelta como el original (ver la ISR).
- **El dominio de la acción**: igual que antes, un byte de acción fuera de 0 a 14 tira excepción. No pasó en r4 ni en el fuzz.
- **Las relecturas**: el original lee el joystick hasta tres veces en `keepFireHeld` y el rumbo tres veces en `move()`; cada lectura quedó en su instrucción, no se juntaron en una variable, para que el fuzz con interrupción simulada las pueda comparar (ver el error de `INC (IX+36)` en la bitácora).

## Ramas sin probar en r4

Ninguna: las 401 instrucciones de `$9E36-$A173` corrieron en r4 (`runs/emlyn-comp/profile.txt`). Las menos frecuentes: el fondo derecho (`$A123-$A129`, 2), el borde de abajo (`$A0B3-$A0B7`, 4), el arranque del paso al costado (`$9F41-$A055`, 9; `$9F4A`, 3), el fin de una acción con tiempo (`$9EC4-$9EC7`, 19), el techo (`$A0A4-$A0AB`, 23) y X por debajo de 0 (`$A0E4-$A0E8`, 28). O sea que el lockstep ya compara cada camino del bloque contra el original al menos una vez; el fuzz agrega estados que r4 no tiene (acciones, direcciones y bancos al azar, interrupción en el medio).

## Registros sueltos: prueba de vida

`live.py` con los rangos del arquero, la pelota y `9E36-A173`:

```
python3 live.py BBBC-BD13,D244-D29C,D6E3-D95C,A174-A22A,A234-A593,9E36-A173 \
  jp=C777:C778:13 jp=9571:9572:6 jp=94DE:94EF:8 jp=954E=6E0E jp=162C=5CC0 cut=6E18 isr=963E
```

| Salida | Vivos | Veredicto |
|---|---|---|
| `$A048 CALL $A682` | ninguno; B, C, E, H, L vuelven sin leerse | B es exacto de todos modos; los demás pasan al código reescrito y terminan en las salidas de la pelota |
| `$A15D`, caída a `$A174` | — | no es una salida: `$A174` está dentro de los rangos (la pelota). Lo que el bucle deje en un registro pasa por el Java de la pelota, que no lee registros, y llega a las salidas de la pelota, analizadas con los 8 registros marcados |
| Salidas de la pelota (`$A594`) y del arquero | iguales que antes | F en `$A594` sigue siendo el falso positivo demostrado a mano en `oop-pelota.md` |

No apareció ningún registro vivo nuevo; no hubo que cambiar código. `live.py` no se tocó.

## Verificación

1. `oop-vtanda.sh translator/src/annotated-oop/java/com/fpetrola/z80/minizx/emulation BBBC-BD13,D244-D29C,D6E3-D95C,A174-A593,9E36-A173`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 753 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 262 frames and outside in: {A: 217, B: 316, F: 241, E: 118, H: 82, L: 82, C: 161, D: 46}`. Son los números del arquero solo.
2. Fuzz: `java -Dball=m18614.bin -Dfrom=9E36 -Dseed=4 -Dcoverage=... OopFuzz <clases anotadas> <clases oop> 300000`: `FUZZ 300000 runs, 0 differ`, las 401 instrucciones (17 minutos). La corrida de 20.000 (semilla 1) ya cubría las 401 instrucciones. Con `-Dfrom=9E36` la interrupción simulada cambia todo el estado una cantidad al azar de instrucciones (hasta 700) después de que el PC entra en el bucle. El estado al azar ahora incluye, por entidad: disparo retenido, orden, espera de giro, paso al costado, cuadro de animación, aceleración, banco de velocidad, Y, X y sus fracciones, fase del salto, la marca del bit 7 del estado, y rumbos fuera de los 8 normales; y además `PITCH_TOP_LIMIT`, `TICKS`, los controles de los dos humanos y las esperas del cambio de jugador.
3. Pelota con el estado extendido: `-Dball -Dseed=5`, 100.000 corridas: `FUZZ 100000 runs, 0 differ`.
4. Mutantes, 20.000 corridas cada uno (semilla 7): lectura de la fracción de Y adelantada una instrucción en `move()` → 70 diferencias; tope de aceleración `0x7F` → `0x7E` → 138; escritura del rumbo adelantada una instrucción en el giro → 2. Además, en el lockstep, el tope cambiado falla en el cuadro 9324 con la memoria distinta desde el cuadro 8055: r4 llega a velocidad máxima.
5. `live.py`: ver la sección anterior.

El tercer mutante sale con solo 2 en 20.000: una escritura adelantada una instrucción solo se ve si la interrupción simulada cae justo entre `$A037` y `$A039`, y el giro es una de muchas ramas del bucle de 7 entidades.

## Bitácora para la comparación

- **Corridas completas de verificación**: 1 lockstep (pasó a la primera) + 1 lockstep de mutante (falla esperada). Fuzz: 1 de humo (2.000, falló), 1 de 20.000, 3 de mutantes, 1 grande, 1 de la pelota.
- **Arreglos después de una corrida que falló**: uno. La corrida de humo dio 1 diferencia en 2.000: `$9383` (fase de salto de la entidad 4) 21 contra 16. Causa: `INC (IX+36)` en `$A144` relee la memoria, y yo escribía `fase + 1` con la fase leída en `$A141`; la interrupción simulada cayó entre las dos. Ahora `jumpPhase(jumpPhase() + 1)` en `$A144`. El lockstep no lo podía ver (dentro de la ISR nada cambia esa celda en el medio).
- **Errores antes de compilar**, encontrados al releer: faltaba el `code.at(0x9EE4)` antes de releer el disparo retenido (la lectura habría caído en la instrucción anterior); en el camino de la pelota suelta faltaba el `JP P,9E59` tomado después de `DEC B`; la tabla de la curva de salto es `HEIGHT_STEPS + 1` (`LD HL,AB32`; la constante vale `$AB31`). Uno de compilación: `Ball` ya tenía un `slowDown()` privado (el frenado contra el palo); el rozamiento pasó a `roll()`.
- **Lo que hice distinto de lo previsto**: el pedido hablaba de 119 métodos `Jugador`; son 89 métodos y 29 constantes, y 81 de esos métodos están en este bloque. Convertí el bucle entero en vez de un subconjunto porque es una sola entrada y una sola salida y `moveEntity` lo atraviesa. Trabajé desde el desensamblado (`dz.py` sobre el memDump).
- **Herramientas tocadas**: `OopFuzz.java` (`-Dfrom`, celdas de los jugadores al azar). `live.py`, `oop-vtanda.sh`, `oop-costs.py` y `Lockstep.java`, sin cambios.
