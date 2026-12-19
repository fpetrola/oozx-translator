# Experimento: la física de la pelota de Emlyn a objetos

Fecha: 2026-12-18. Sigue a `oop-arquero.md` con la misma técnica, sobre la misma copia (`translator/src/annotated-oop`). No hay nada commiteado. Lo hizo Opus, para comparar con la corrida de Fable que hizo el arquero.

## Resultado

La física de la pelota (`$A174-$A593`, la parte de la pelota en la mitad de física de la interrupción) quedó reescrita sin registros ni banderas en `Ball.physics()`. En la interrupción, 781 líneas de bloques con etiquetas y 104 métodos-tajada se reemplazaron por una sola línea: `ball.physics();`.

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` con los rangos del arquero más `A174-A593` | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 |
| Registros sueltos distintos | 753 cuadros, los mismos que con el arquero solo: ningún fin de cuadro cae en la pelota, porque corre dentro de la ISR |
| Fuzz diferencial (`OopFuzz -Dball`) | 300.000 corridas, 0 diferencias; cubre las 495 instrucciones |
| Mutantes | 3 de 3 detectados en el fuzz; uno más detectado por el lockstep (ver abajo) |
| Vida de los registros sueltos (`live.py`) | ninguno vivo; F aparece vivo en `$A594` y es un falso positivo de la herramienta, demostrado a mano abajo |
| Arquero | sigue pasando: es la misma corrida |

## Alcance: qué se convirtió y por qué ese subconjunto

De los 190 elementos con `@abstraccion Pelota` (160 métodos y 30 constantes) se convirtió la física: **104 métodos**, todos los que forman `$A174-$A593`. Es un bloque cerrado: entra por un solo punto (la ISR, después de los enfriamientos del cambio de jugador) y sale por uno (`$A594`, la cámara). Adentro están la llevada, la carga y la patada, el saque largo, el desvío, el taco, el penal, la salida de la cancha, el travesaño, los palos, la red, el pique y el giro.

Además se borraron tres tajadas de otras etiquetas que solo existían dentro de ese bloque: `testEntityIsHumanOnly` (Jugador), `selectHumanControlsCell` y `testFireOnSelectedControls` (Control).

Quedan 56 métodos con la etiqueta, en grupos que son otra entrada y otra verificación:

| Grupo | Métodos | Por qué no |
|---|---|---|
| Toma y disputa (tarea 1 del bucle, `$AE63-$B099`) | `testBallContactAllowed` … `testBallNearEntity`, `resolveChallenge` (45) | corre en el bucle principal, donde sí corta la interrupción: es la mitad difícil (orden de lecturas frente a la ISR, R en la disputa). Es el próximo paso natural, con las mismas herramientas |
| Dibujo de la llevada | `carryBall` `$A802` (327 líneas), `advanceBallRollFrame` `$A962` | rutinas llamadas con `CALL`; la física las sigue llamando con `code.call` |
| Movimiento compartido | `moveEntity`, `ballStepBank`, `mirrorBallStepIndex`, `applyBallFriction`, `storeBallSpeed` | son del movimiento de toda entidad, no solo de la pelota |
| Saque del medio | `resetBallToCentre` `$BA49` | parte de `Arbitro`/`Reanudacion` |
| Azar del rebote | `randomReboundDirection` `$BBA8` | ya la usa el arquero como rutina del juego |

## La ISR: cómo se trató

Toda la física de la pelota corre **dentro** de la ISR `$963E`, que no tiene ningún `EI`. Consecuencias que se usaron:

- Ningún fin de cuadro cae en el código reescrito (la grabación corta en una interrupción y no puede haber otra adentro). Por eso los registros sueltos distintos son los mismos 753 cuadros que con el arquero solo, todos en el código del arquero o afuera.
- Al final de la ISR los `POP` restauran AF, BC, DE, HL, IX e IY: cualquier registro que la pelota deje distinto muere ahí si no se lee antes.
- El reloj (`code.at`) **igual se mantiene**: R y los T-states se comparan al fin de cada cuadro, y el camino de instrucciones de la pelota tiene que ser el mismo. No hace falta por la interrupción, pero mantener el orden exacto de lecturas y escrituras deja que el fuzz lo controle con su interrupción simulada, que es más estricto que lo necesario.
- IX se deja exacto (`holder.asIX()`, el bucle del penal, `entityIndexToIX`), igual que el original: es barato y no dependo de los `POP`.

`OopFuzz` no tenía cómo llamar a la pelota: no es un método sino un tramo de `matchInterruptHandler`, y la fuente anotada no se toca. Con `-Dball=<imagen>` llama a la ISR entera de las dos clases sobre la imagen del cuadro 18614 (`Lockstep -DmemDump`), con `$9281 = 0` para que haga la mitad de física, y con las celdas de la pelota al azar. La interrupción simulada cambia el estado de la pelota una cantidad al azar de instrucciones después de que el PC entra en `$A174-$A593`.

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Ball` | 45 | 888 | `physics()` y sus pasos privados; 260 líneas son del reloj (`code.at`, `jump`, `enter`) |
| `Entity` | 121 | 149 | `state()`, `joystick()`, `control()`, `frozen()`, `height(int)`, `xHigh()`, `xHigh(int)` |
| `Z80Code` | 79 | 87 | la tabla de costos de `$A174-$A22A` y `$A234-$A591`; `call(int, BooleanSupplier)` pasó a `<T> T call(int, Supplier<T>)` para que la subrutina reescrita `$A20B` devuelva su celda; `callTaken` para `CALL cc` tomado (+7 T) |
| `Emlyn` | 47.419 | 45.094 | el bloque de la ISR → `ball.physics();`; 104 + 3 tajadas borradas |

No se creó ninguna clase: la física de la pelota va en `Ball`, que ya era la vista de la pelota.

## Líneas

| | Antes | Después |
|---|---|---|
| Código de la física en `Emlyn.java` | 2.327 (bloque de 781 + 107 métodos) | 2 (`ball.physics();` y una línea en blanco) |
| `Ball.java` | 45 | 888 |
| `Entity.java` | 121 | 149 |
| `Z80Code.java` | 79 | 87 |
| Total de la copia | 48.609 | 47.163 |

Neto: **−1.446 líneas**. Se reusó: `Entity`/`Ball` como vistas (la pelota es la entidad 7: `direction`, `speed`, `height`, `jumpPhase` como fase del pique, `y`, `xLow`), el reloj `Z80Code` entero (`enter`, `at`, `jump`, `call`) y su generador `oop-costs.py`, `Action` para las acciones del poseedor, y las rutinas del juego `carryBall`, `advanceBallRollFrame` y `entityIndexToIX` vía `code.call`. Las herramientas (`oop-vtanda.sh`, `OopFuzz`, `live.py`) se extendieron, no se copiaron.

## Antes y después: el pique

Antes, en la ISR (el flujo) más seis tajadas (`advanceBallBounce`, `applyBounceHeightStep`, `storeBallHeight`, `testBallLanded`, `reboundFromGround`, `triggerBounceSound`). El flujo:

```java
storeBallHeight();
pc(42313, 1, 7);
if(flag(64, true)) {
   tstates(5);
} else {
   testBallLanded();
   pc(42320, 1, 7);
   if(flag(1, false)) {
      tstates(5);
   } else {
      reboundFromGround();
      pc(42332, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         triggerBounceSound();
      }
   }
}
```

y una de las tajadas:

```java
public void reboundFromGround() {
   pc(42322, 2, 8);
   int var1 = A();
   A(alu("sra", var1));
   pc(42324, 1, 4);
   int var2 = A();
   A(alu("cpl", var2));
   pc(42325, 1, 7);
   int var3 = A();
   A(alu("add", var3, 21));
   pc(42327, 1, 13);
   int var4 = A();
   wMem(BALL_BOUNCE_PHASE, var4, 42327);
   pc(42330, 1, 7);
   int var5 = A();
   alu("cp", var5, 20);
}
```

Después (el método entero, que reemplaza las seis tajadas y su flujo):

```java
private void bounce() {
   code.at(0xA527);
   int phase = jumpPhase() + 1 & 0xFF;
   if (phase < 0x28)
      code.jump(0xA52D, 0xA531);
   else
      phase = 0x27;
   code.at(0xA531);
   jumpPhase(phase);
   code.at(0xA53B);
   int ballHeight = height();
   code.at(0xA53E);
   ballHeight = ballHeight + game.mem(Emlyn.HEIGHT_STEPS + phase) & 0xFF;
   if (ballHeight < 0x80)
      code.jump(0xA540, 0xA545);
   else
      ballHeight = 0;
   code.at(0xA545);
   height(ballHeight);
   if (ballHeight != 0) {
      code.jump(0xA549, 0xA561);
      return;
   }
   code.at(0xA54B);
   int falling = jumpPhase() - TOP;
   if (falling < 0) {
      code.jump(0xA550, 0xA561);
      return;
   }
   int rebound = ~((byte) falling >> 1) + 0x15 & 0xFF;
   code.at(0xA557);
   jumpPhase(rebound);
   if (rebound == TOP) {
      code.jump(0xA55C, 0xA561);
      return;
   }
   code.at(0xA55E);
   game.wMem(KICK_SOUND, rebound);
}
```

`rebound` es `20 - (fase - 20) / 2` con el `SRA` del original (con signo, para fases que el juego no alcanza pero el fuzz sí).

La estructura de `physics()` deja a la vista el orden que en la ISR eran etiquetas anidadas:

```java
void physics() {
   code.enter(0xA174);
   if (possession() && netRulesApply())
      stayInsideNet();
   bounce();
   spin();
}
```

## Lo que no se convirtió adentro del rango y por qué

- **La pila.** `PUSH AF` / `POP AF` alrededor de `CALL $A802`, `PUSH DE` / `POP DE` alrededor de `CALL $A20B` y `PUSH HL` / `POP HL` en la red se reproducen con `game.push`/`game.pop` para que SP y las direcciones de retorno de las llamadas queden exactos. El valor empujado no es el AF ni el DE original (sí el HL); lo que queda debajo de SP está muerto (supuesto 6 de `oop-arquero.md`) y el lockstep excluye las pilas.
- **`$A20B`/`$A20E`** (clase de patada según el joystick) es una subrutina adentro del rango con tres llamadores; quedó como `kickClass(...)` llamada con `code.call(0xA20B, ...)`, que cobra el `CALL` y el `RET`. Devuelve la celda de la tabla, que el original dejaba en HL para el `OR (HL)` de `$A28F`.
- **A antes de las rutinas del juego.** `entityIndexToIX` (`$BADC`) recibe el poseedor en A y `advanceBallRollFrame` (`$A962`) copia A en D y lo devuelve: los dos reciben `game.A(...)` exacto.
- **El dominio de la acción.** Igual que en el arquero, `Entity.action()` es el enum `Action`; un byte de acción fuera de 0 a 14 tira excepción. No pasó en r4 ni en el fuzz.

## Ramas sin probar en r4

De las 495 instrucciones del rango, 145 no corrieron nunca en r4 (de `runs/emlyn-comp/profile.txt`):

| Rango | Qué es |
|---|---|
| `$A182-$A1BA` | todo el penal (marcado INCIERTO en la fuente) |
| `$A246-$A24B` | perder la pelota por estar a 40 o más de altura sobre el poseedor |
| `$A279-$A27B` | acción 8 a 12 con el disparo apretado |
| `$A2B2-$A2B7`, `$A2C3`, `$A2CF` | penal al patear; potencia por encima de 28; velocidad por encima de 255 |
| `$A2F6-$A325` | el taco |
| `$A36F-$A3A4` | el desvío por un costado (la opción valía 0) |
| `$A443-$A47C`, `$A48F-$A4B1` | travesaño y palos |
| `$A4F7-$A50E` | encerrar en la red del arco derecho |
| `$A518-$A524` | el techo de la red |

El fuzz grande pasó por las 495. La última en aparecer fue `$A46E` (`LD A,00` cuando la velocidad no llega a 16 al frenar contra el palo; la corrida de humo de 2.000 no la tocó): los tres caminos a `$A467` pasan antes por `$A428`, que ya descartó velocidades menores que 16, así que en el juego solo se llega si algo cambia `BALL_SPEED` en el medio, y dentro de la ISR nada puede hacerlo. El fuzz llega porque su interrupción simulada cambia el estado en el medio. La rama está probada contra el original, pero en una partida no corre.

## Registros sueltos: prueba de vida

`live.py` con los rangos del arquero más `A174-A22A,A234-A593` (la tabla `$A22B-$A233` queda afuera porque no es código):

| Salida | Vivos | Veredicto |
|---|---|---|
| `$A56A JR C,A594`, `$A57B JR Z,A594`, `$A591` sigue de largo a `$A594` | F en `$A599 JP P` | muerto, demostrado a mano (abajo) |
| `$A251 CALL $A802` | B, C vuelven al código reescrito | pasan sin tocar a las salidas de arriba |
| `$A582`, `$A586`, `$A591 CALL C,$A962` | A, D vuelven | exactos: `game.A(...)` antes de la llamada; B, C, E, H, L pasan sin tocar |
| `$A573 CALL $BADC` | A | exacto: `game.A(owner)` = `LD A,(9296)` |

**F en `$A594`, a mano.** El código que sigue es `LD A,(92A0); RLA; AND A; JP P,A618`. El acarreo entra solo al bit 0 de A. `AND A` borra el acarreo y su S es el bit 7, que viene del bit 6 de `MATCH_STATE`, no del acarreo; `JP P` mira solo S. Por `$A59C` A se pisa enseguida (`LD A,(92A1)`) y el próximo uso del acarreo es `SBC HL,DE` en `$A5AC`, con el acarreo en 0 que dejó el `AND A`. Por `$A618`, A (con el bit 0 marcado) solo llega al `AND A` de `$A61F`, cuyas banderas pisa `SBC HL,DE` en `$A620` sin leer más que el acarreo que ese `AND A` dejó en 0, y A se pisa en `$A624` (`LD A,H`). `live.py` marca el acarreo como vivo porque su marca es por registro, no por bit.

**Cambio en `live.py`.** La herramienta no contaba como salida la caída de la última instrucción de un rango a la siguiente fuera de él: la salida normal de la pelota (`$A591` → `$A594`) no aparecía. Ahora la cuenta (dos líneas). Para el arquero no cambia nada: ninguno de sus tres rangos termina cayendo afuera.

## Verificación

1. `oop-vtanda.sh translator/src/annotated-oop/java/com/fpetrola/z80/minizx/emulation BBBC-BD13,D244-D29C,D6E3-D95C,A174-A593`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 753 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 262 frames and outside in: {A: 217, B: 316, F: 241, E: 118, H: 82, L: 82, C: 161, D: 46}`. Son exactamente los números del arquero solo.
2. Fuzz: `java -Dball=m18614.bin -Dseed=4 OopFuzz <clases anotadas> <clases oop> 300000`: `FUZZ 300000 runs, 0 differ`, las 495 instrucciones (23 minutos). Una corrida previa de 2.000 (semilla 1) ya cubría 494 de 495.
3. Mutantes, 20.000 corridas cada uno (semilla 7): lectura de la altura adelantada una instrucción en el pique → 218 diferencias; constante del frenado contra el palo 16 → 15 → 93; escritura del acumulador de giro adelantada una instrucción → 77. Además, en el lockstep, el acumulador de giro con +1 falla en el cuadro 8796 con la memoria distinta desde el cuadro 8000: r4 sí pasa por `Ball.physics`.
4. `live.py`: ver la sección anterior.

## Bitácora para la comparación

- **Corridas completas de verificación**: 1 lockstep (pasó a la primera) + 1 lockstep de mutante (falla esperada). Fuzz: 1 de humo (2.000), 3 de mutantes, 1 grande.
- **Arreglos después de la primera corrida que falló**: ninguno; no falló ninguna corrida de verificación.
- **Errores antes de compilar**, encontrados al releer: una variable capturada por una lambda que no era efectivamente final (`kicker` en el bucle del penal; no compilaba); un `code.at` redundante; y el nombre y los valores de retorno de `leavesPitch()` estaban al revés de lo que hacía (pasó a `netRulesApply()` con los retornos invertidos). Ninguno llegó a una corrida.
- **Una afirmación equivocada**: después de la corrida de humo escribí que `$A46E` era inalcanzable y que había quedado sin probar. El fuzz grande pasó por ahí, por la interrupción simulada. Lo corregí.
- **Lo que hice distinto de lo previsto**: el pedido suponía que los 190 eran un bloque; la mitad de física de la ISR es un bloque cerrado y la toma es otra entrada en el bucle principal, así que corté ahí. Para la ISR no hizo falta exactitud de registros ni de orden, pero la mantuve para que el fuzz pudiera usarse igual. Trabajé desde el desensamblado (`dz.py` sobre el memDump) en vez de desde el Java generado, que en este tramo son bloques con etiquetas anidadas de 781 líneas.
- **Herramientas tocadas**: `OopFuzz.java` (`-Dball`, `-Dcoverage`), `live.py` (salida por caída al final de rango), `Z80Code.call` genérico.
