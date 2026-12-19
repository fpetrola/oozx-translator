# Experimento: la cámara de Emlyn a objetos (y por qué el sonido no)

Fecha: 2026-12-19. Sigue a `oop-arquero.md`, `oop-pelota.md`, `oop-jugador.md`, `oop-disputa.md`, `oop-ia.md` y `oop-choque.md` con la misma técnica, sobre la misma copia (`translator/src/annotated-oop`). No hay nada commiteado. Lo hizo Opus.

## Resultado

La cámara (`$A594-$A65E`, justo después de la física de la pelota en la mitad de física de la interrupción) quedó reescrita sin registros ni banderas en la clase nueva `Camera`. En la ISR, 167 líneas de bloques con etiquetas y 18 métodos-tajada se reemplazaron por `camera.follow(ball);`. El sonido **no** se convirtió (ver al final).

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` con los rangos anteriores y `A594-A65E` | PASS en la primera corrida: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 |
| Registros sueltos distintos | 2.755 cuadros, los mismos que antes (adentro 1.056, afuera igual registro por registro): la cámara corre dentro de la ISR, ningún fin de cuadro cae ahí |
| Fuzz diferencial (`OopFuzz -Dball -Dfrom=A594`, nuevo) | 300.000 corridas (semilla 4), 0 diferencias; cubre las 92 instrucciones alcanzables de 95 |
| Fuzz de la pelota (regresión, 20.000) | 0 diferencias |
| Mutantes | 5 de 5 detectados |
| Vida de los registros sueltos (`live.py`) | las tres salidas nuevas, todo muerto |

## Alcance

De `$A594` (lo primero después de `ball.physics()`, por el `JP $A594` de la pelota) hasta `$A65E`; sale siempre a `$A65F` (`testDrawOrderReady`, `Sprite`), por `$A651 JR`, `$A659 JR C` o cayendo desde `$A65B`. Es cerrado: nadie de afuera salta adentro (busqué en la imagen del cuadro 18614 todo `JP`/`JR`/`CALL` con destino en el rango).

`$A5E5-$A5EA` (`LD A,(92F0); SUB 23; JR A5F8`) es **código muerto**: ninguna instrucción salta ahí y la anterior es un `JR` incondicional. La fuente anotada tampoco tiene `pc()` ahí. Por eso la tabla de costos tiene dos regiones (`$A594-$A5E3` y `$A5EC-$A65B`).

## La clase

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Camera` | — | 173 | nueva: `follow(ball)`, `aim`, `leadsLeft`, `leadsRight`, `target`, `hold`, `step` |
| `Z80Code` | 93 | 95 | las dos regiones de costos (`oop-costs.py`) |
| `Emlyn` | 39.574 | 39.158 | el bloque de la ISR → `camera.follow(ball);`; 18 métodos borrados (`delm.py`) |

Por qué una clase nueva y no `Ball`: la cámara tiene su propio estado (`CAMERA_X`, `CAMERA_TARGET_X`, `CAMERA_LEAD`) y la leen `Cancha`, `Sprite`, `Plantel` y la IA; de la pelota solo lee la X. `Camara.seguir(pelota)` de `abstracciones.md` es `camera.follow(ball)`.

## Lo que el código deja ver

```java
void follow(Ball ball) {
   if (MATCH_STATE tiene el bit 6) aim(ball);   // en juego y en los saques
   step();                                       // si no, solo termina de llegar
}
```

- **El objetivo** (`aim`): con la pelota a la izquierda de la ventana o a más de 255 unidades, el objetivo es la X de la pelota − 62 o − 49. Adentro, según `CAMERA_LEAD`: con 0 la pelota se mantiene entre 35 y 48; con 0x80 entre 63 y 76; con 0xC0 (recién reiniciada) entre 35 y 76. Si se escapa por el lado de atrás, `CAMERA_LEAD` se da vuelta (0x80 con − 35, 0 con − 77). El objetivo negativo queda en 0.
- **El paso** (`step`): `CAMERA_X` se mueve hacia el objetivo de −3 a 3 por ciclo y se limita a 0..492. Las tres ramas del original (positivo grande, chico, negativo) quedan en `Math.max(-3, Math.min(3, distance))`.
- El 0xC0 de `CAMERA_LEAD` se maneja con un truco: `SLA C` pone el bit 6 en el signo y el bit 7 en el acarreo, y el `RL C` de `$A60E` vuelve a mirar el bit 6. En Java son `lead & 0x40` y `lead & 0x80`.

## La ISR

Igual que la pelota: no hay fin de cuadro adentro, así que los registros sueltos no cambian (2.755, el mismo desglose por registro). El reloj (`code.at` antes de cada acceso) se mantiene igual para que R y los T-states sigan exactos y el fuzz pueda controlar el orden de lecturas con su interrupción simulada.

## Registros sueltos: prueba de vida

```
python3 live.py BBBC-BD13,D244-D29C,D6E3-D95C,A174-A22A,A234-A65E,9E36-A173,AE63-B0E7,C614-C672,C6C1-C6F1,D46B-D609,BF2B-C131 \
  jp=C777:C778:13 jp=9571:9572:6 jp=94DE:94EF:8 jp=954E=6E0E jp=162C=5CC0 jp=B74B:B752:6 cut=6E18 isr=963E
```

El rango de la pelota (`A234-A593`) se juntó con el de la cámara (`A234-A65E`).

| Salida | Vivos | Veredicto |
|---|---|---|
| `$A651 JR A65F`, `$A659 JR C,A65F`, `$A65B` cae a `$A65F` | ninguno | muertos: `$A65F` carga A de memoria y lo demás lo pisan el `LDIR` y la ISR |
| `$A594` (antes salida de la pelota, con F vivo como falso positivo) | — | ya no es salida: es interna |
| Salidas anteriores | iguales que antes | |

## Verificación

1. `oop-vtanda.sh ... BBBC-BD13,D244-D29C,D6E3-D95C,A174-A593,9E36-A173,AE63-B0E7,C614-C672,C6C1-C6F1,D46B-D609,BF2B-C131,A594-A65E`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 2755 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 1056 frames and outside in: {A: 930, C: 313, D: 621, E: 812, H: 354, L: 355, F: 1105, B: 455}`. Idéntico al de `oop-choque.md`. Es la misma corrida para todas las conversiones anteriores.
2. Fuzz: `-Dball` ya corría la ISR entera, y la cámara venía detrás de la pelota, pero la interrupción simulada solo empezaba a contar adentro de la pelota y nadie ponía las celdas de la cámara al azar. Cambios en `OopFuzz`: el contador arranca en `$A174-$A65E` (antes `$A593`: para `-Dfrom=A174` y `9E36` es lo mismo, porque se entra antes a la pelota), `-Dfrom=A594` con 50 instrucciones de ventana, y `ballState` pone `CAMERA_X` (0, 492, 490, 3, al azar, unas unidades a la izquierda de la pelota o 16 bits cualquiera), `CAMERA_TARGET_X` (cerca de la cámara o cualquiera) y `CAMERA_LEAD` (0, 0x80, 0xC0 o cualquiera).
   - 2.000 (semilla 1): 0 diferencias, 92 de 95 instrucciones (las 3 que faltan son el código muerto).
   - 20.000 (semilla 2): 0 diferencias.
   - 300.000 (semilla 4): `FUZZ 300000 runs, 0 differ`, 92 de 95.
   - Regresión de la pelota (`-Dball` sin `-Dfrom`, semilla 2, 20.000): 0 diferencias.
3. Mutantes, 20.000 corridas (semilla 7, `-Dfrom=A594`):
   - constante: paso máximo 3 → 4: 5.178 diferencias.
   - constante: borde derecho 492 → 491: 4.562.
   - lectura de `CAMERA_LEAD` atrasada de `$A59C` a `$A5A0`: 48.
   - lectura de `CAMERA_X` adelantada a antes de cobrar `$A63E`: 288.
   - valor: `CAMERA_LEAD` 0x80 → 0xC0: 380.
4. `live.py`: ver la sección anterior.

## Bitácora

- **Antes de la primera corrida** comparé cada dirección de `code.at`/`jump` de `Camera` contra el desensamblado (`dz.py`): todas son comienzo de instrucción, todo `jump` está en un salto y su destino es el del operando. Los tres `LD A,(92F0); SUB n; JR A5F8` comparten un método (`target(ball, lectura, n)`, el `JR` está en lectura + 5).
- **Lo que hice mal primero** (antes de compilar): (1) usé `code.exit` en los saltos tomados, que cobra el salto pero no mueve el cursor al destino; el siguiente `at` habría tirado "el código original no llega". Se cambió por `code.jump(dirección, destino)`. (2) Había puesto `code.at(salto)` antes de decidir y después `code.jump(salto, …)`, que cobra dos veces la misma instrucción; el patrón de `Ball` es decidir y llamar solo a `jump` (el no tomado lo cobra el `at` siguiente). (3) `oop-costs.py` falló con `KeyError` en `$A5E5`: es el código muerto, sin `pc()`; de ahí las dos regiones. Una primera versión de la región cortaba en `$A5D9` y dejaba afuera `$A5DB-$A5E3`.
- **Corridas completas**: 1 lockstep de la copia (pasó). Fuzz: 2.000, 20.000, 300.000, 20.000 de regresión, 5 mutantes de 20.000.
- **Herramientas tocadas**: `OopFuzz.java` (334 → 340 líneas: el rango del contador, `-Dfrom=A594`, las celdas de la cámara). `live.py`, `oop-vtanda.sh`, `oop-costs.py`, `delm.py` y `Lockstep.java`, sin cambios.

## Líneas

| | Antes | Después |
|---|---|---|
| `Emlyn.java` | 39.574 | 39.158 |
| `Camera.java` | — | 173 |
| `Z80Code.java` | 93 | 95 |
| Total de la copia | 43.793 | 43.552 |

Neto: **−241 líneas** en la copia. `OopFuzz.java` creció 6.

Se reusó: `Ball` como vista (`xLow`, `xHigh`), el reloj `Z80Code` entero (`at`, `jump`) y su generador `oop-costs.py`, y las herramientas `oop-vtanda.sh`, `OopFuzz` (extendido, no copiado), `live.py` y `delm.py`.

## El sonido: por qué no en esta pasada

`playSoundEffects` (`$954F-$963D`, más `testSoundTrigger`/`restartSoundChannel` en `$99DE`) se dejó como estaba. Razones, en orden de peso:

1. **El lockstep no ve su salida.** Lo único observable del sonido es el puerto `$FE` (`OUT (FE),A` en `$9621` y `$9635`) y el T-state de cada `OUT` (el beeper de `MiniZXSound.out` lo ubica por `tstates - frameStart`). `Lockstep.java` no registra ni compara los `OUT`: memoria, registros y T-states al fin de cuadro pueden dar iguales con un `OUT` corrido una instrucción o con otro valor. Para verificarlo haría falta un registro de `OUT` (valor y T-state) en el lockstep o en el frame log, y `Lockstep.java` está prohibido en esta tarea. `OopFuzz` se podría extender, pero sería la única prueba del efecto principal.
2. **Está hecho con acarreos encadenados entre rutinas.** `stepNoiseGenerator` (`$9603`) deja en el acarreo el bit que sale del LFSR (`RL (HL)` cuatro veces) y `outputNoiseBit` (`$962A`) decide con ese acarreo; `soundRhythmGate` (`$95DA`) devuelve en el acarreo (`RET NC`); el despacho es `JP (HL)` por la tabla `$9572` vía `$95F4`/`$95FD`. Se puede reescribir, pero cada uno es un caso de "registro que lee el Java" como el `E` de `oop-choque.md`.
3. **Las esperas.** `$9638` (`DEC BC; LD A,B; OR C; JR NZ`) cuenta hasta 0x150F por semiperíodo; cobrarlas con `code.at` por instrucción es correcto pero hay que cuidar que el `OUT` caiga en el T-state exacto, que es justamente lo que no se puede comprobar (punto 1).

Propuesta para hacerlo: primero agregar al frame log (o a un `-DoutLog`) la lista de `(T-state, valor)` de cada `OUT` al `$FE`, generar la referencia con la fuente anotada, y recién ahí convertir `Sonido` con `Sonido.disparar(canal)` como única entrada visible.

## Lo que queda

- **El sonido** (arriba).
- **El resto de la mitad de física después de la cámara**: `publishDrawOrder` (`$A665`, `Sprite`), el pre-render y la preparación de las diagonales (`Cancha`).
- **Los derivados de la cámara**: `CAMERA_X_BYTE` / `CAMERA_X_PHASE` (`$927E`/`$927F`) y `CAMERA_ZONE` (`$9273`) los calcula otro código (dibujo y `Plantel`), no este bloque; cuando se conviertan, son métodos de `Camera`.
