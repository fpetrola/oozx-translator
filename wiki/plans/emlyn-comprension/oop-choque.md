# Experimento: los choques de Emlyn a objetos

Fecha: 2026-12-19. Sigue a `oop-arquero.md`, `oop-pelota.md`, `oop-jugador.md`, `oop-disputa.md` y `oop-ia.md` con la misma técnica, sobre la misma copia (`translator/src/annotated-oop`). No hay nada commiteado. Lo hizo Opus.

## Resultado

La tarea 7 del bucle principal (`Choque`, `$BF2B-$C131`: el recorrido de pares, la falta por barrida, el esquive, el empujón y la disputa del choque) quedó reescrita sin registros ni banderas en `Match` (el recorrido) y `Player` (el choque de dos jugadores). En `matchMainLoop` la tarea es `match.collisions(); var214 = 2; continue label1323;`, y se borraron 52 métodos con nombre, 6 tajadas `$93CB_n` y el adaptador `drainBothChallengers`, que ya no tiene llamador.

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` con los rangos anteriores y `BF2B-C131` | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 (primera corrida) |
| Registros sueltos distintos | 2.755 cuadros (antes 2.428); explicados abajo |
| Fuzz diferencial (`OopFuzz -Dtask -Dslot=7`, nuevo) | 300.000 corridas, 0 diferencias; cubre 224 de 226 instrucciones (las 2 que faltan no pueden correr, ver abajo) |
| Fuzz de la tarea 1 y de los roles (regresión, 20.000 cada uno) | 0 diferencias |
| Mutantes | 4 de 5 detectados; el que no, explicado abajo |
| Vida de los registros sueltos (`live.py`) | ninguno vivo en las salidas nuevas; A exacto donde entra a rutinas del juego; E exacto donde vuelve al Java |

## Alcance: qué se convirtió y por qué ese bloque

La tarea entera, de la entrada del planificador (`$BF2B`, por el `JP (HL)` de `$94DE`) a sus cuatro `JP $B710` (`$BF2F`, `$BF7F`, `$C017`, `$C11D`), con sus tres subrutinas internas: `$C0E6` (intercambia IX e IY), `$C120` y `$C124` (¿es IX / IY el dueño de la pelota?). Es cerrada: busqué en la imagen del cuadro 18614 todo `CALL`/`JP`/`JR` de afuera con destino en el rango y no hay ninguno real (ver Registros sueltos: los `CALL NZ,$C0E6` que aparecen son el desplazamiento `C4` de `LD A,(IX-60)` seguido de `AND C0`). Lo de afuera que llama: `$BADC`, `$B2E0`, `$B2FE`, `$B35B`, `$BE29` y la disputa `$B0AB`, ya convertida.

No convertí el paso del árbitro (`$B710`, `Arbitro`): la tarea termina siempre saltando ahí, pero es otro concepto (las reanudaciones), está repartido en el planificador como la tarea, y al dejarlo afuera las cuatro salidas quedan iguales: el `var214 = 2` es el mismo camino que ya tomaba el `JP NC,$B710` de `$BF2F`. Cortar más chico no servía: el empujón (`$C109`) es el final común de casi todos los caminos y `$C0E6` cambia de lado a los dos jugadores en el medio.

Instrucciones que no corrieron en r4 (perfil de la fase 2): `$BFAA-$C017` (la barrida que llega a 1 unidad: la falta y el resto de sus pruebas; `$BFA2` corrió 4 veces, siempre fuera de alcance) y `$C0B6-$C0B7`. La falta (`$BFE7`) es la que `abstracciones.md` marca como **I**.

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Match` | 614 | 698 | `collisions()` (`$BF2B`: el recorrido de pares con IY, IX y B exactos) y `gap()` (`$BF43`: a 1 línea y 3 unidades, con la relectura de TICKS); `nextB` ahora sirve para cualquier B (con B = 0 el `DJNZ` da 256 vueltas) |
| `Player` | 999 | 1.364 | `collide(other, gap)` (`$BF82`), `tackle` (`$BFB4`), `foul` (`$BFE7`), `faster` (`$C01A`), `bump` (`$C025`), `sideBySide` (`$C074`), `dodge` (`$C098`), `shove` (`$C0F2`), `push` (`$C109`), `swapWith` (`$C0E6`), `ownsBall` (`$C120`/`$C124`) |
| `Ball` | 906 | 910 | `outOfPlay()` (el bit 7 de `BALL_OUT`), que también usa `possession` |
| `Geometry` | 113 | 114 | `measureDirection()` devuelve la dirección (A de `$B35B`) |
| `Z80Code` | 92 | 93 | la tabla de costos de `$BF2B-$C131` (`oop-costs.py`) |
| `Emlyn` | 40.848 | 39.574 | la entrada de la tarea, 52 métodos, 6 tajadas y `drainBothChallengers` borrados |

Por qué en `Player` y no una clase `Choque`: todo lo que decide es de los dos jugadores (esquive en `ENTITY_QUICK_TURN`, acción, velocidad, rumbo, equipo, cuadro del sprite) y lo que escribe también, y `Player` ya tiene esos campos (`quickTurn`, `animationFrame` eran privados de ahí). `Choque.resolver(a, b)` de `abstracciones.md` es `a.collide(b)`. El recorrido va en `Match`, con los otros recorridos de registros de índice. Lo que se escribe en la pelota usa los métodos de `Ball` que ya estaban (`touchCooldown`, `heldBy`, `kickSound`, `lastTouch`, `setLoose`, `asIX`).

Cómo se resolvió el intercambio de IX e IY: en el original los dos jugadores cambian de registro y el código sigue igual; en Java, `swapWith(call, other)` hace los `PUSH`/`POP` de `$C0E6` (SP y los dos registros exactos) y devuelve el otro, y se sigue con los papeles cambiados: `swapWith(0xC022, other).bump(this)`.

## Lo que el código deja ver

```java
boolean collide(Player other, int gap) {
   if (uno solo esquiva) return (el que esquiva).bump(el otro);
   if (ninguno se barre) return faster(other);          // el mas rapido es IY
   if (no estan a 1 unidad en X) return false;           // sigue el recorrido
   return (el que se barre).tackle(el otro);
}
```

- **Falta**: la barrida es falta solo si el que se barre no tiene la pelota, el otro no se barre, son de distinto equipo, el otro es el dueño, la pelota está adentro y `MATCH_STATE` es `0xC0`. La víctima cae (acción 14, 20 ciclos), `BALL_OUT = BALL_OWNER = 0x81` en la posición de la pelota, y el último toque es del infractor. Si no es falta, empujón.
- **Choque común** (`bump`): si IY corre justo hacia IX y van para el mismo lado, IY toma la velocidad de IX (lo alcanzó de atrás); si vienen de frente, IX queda parado y IY toma como velocidad **el valor del rumbo** (`LD (IY-53),A` con A = rumbo `XOR 40`: es así en el original). Si IY ya esquivaba y uno de los dos tiene la pelota, en juego y corriendo a menos de 45 grados, hay disputa (`other.challenge(this)`: el de IX entra contra el dueño en IY); si la pierde el que entra... la pelota queda suelta (el `JR C` de `$C08E` suelta la pelota cuando la disputa **no** la ganó el que entra, como dice el comentario anotado de `$C090`). Si no, esquiva o frena.
- **Esquive** (`dodge`): con velocidad 32 o más, sin esquivar ya y con acción 0, gira 45 grados y anota en `ENTITY_QUICK_TURN` el bit 7, su rumbo original y una cuenta (cuadro del sprite − 3, o + 2 si no pasa de 3). El lado sale de `(ángulo < 0x40) XOR (rumbo < dirección)`. El `CPL; INC A` de `$C0B6` (negar el ángulo) **nunca corre**: lo decide el `JR NC` después de `RL E`, que mira el bit 7 del E que traía el registro, y E es siempre 6 (`LD DE,0006` de `$BF6B`) o `0x5B` (`LD DE,935B` de `$C127`). Probablemente el autor quiso el acarreo de la resta y puso el `RL E` en el medio.
- **Empujón** (`push`): IX queda un paso más allá de IY en `DIRECTION_TO_TARGET`; antes (`shove`), la mitad de las veces (bit 0 de R) esa dirección se corre 45 grados a un lado, al otro o nada.

## El bucle principal: cómo se trató

Igual que la tarea 1 y los roles: corre fuera de la ISR y hay fines de cuadro adentro (129 cuadros nuevos con registros distintos dentro del rango).

- **El reloj en cada acceso.** `code.at` antes de cada lectura y escritura. Relecturas en su instrucción: `SCRATCH_ENTITY` en `$BF3B` y en el `DEC (HL)` de `$BF7B`; `TICKS` en `$BF4E`/`$BF61` y `$C025`/`$C03B` (los dos bucles que repiten si la ISR corrió en el medio); `ENTITY_QUICK_TURN` de IY en `$BF82` y otra vez en `$BF8B`; la acción de IY en `$BF97` y `$BFAA`; `WORK_DIRECTION` en `$C047`, `$C074`, `$C0AB`, `$C0C6` y `$C0D9`; `BEST_ANGLE` en `$C04D`, `$C053`, `$C07A`, `$C081` y `$C088`; `DIRECTION_TO_TARGET` en `$C0B1` y `$C105`.
- **El recorrido sigue a la memoria.** B sale de `SCRATCH_ENTITY + 1` releído en cada vuelta, no de un índice Java: si la ISR lo cambia, el recorrido hace las vueltas del original (con 0xFF, 256).
- **R.** Un `LD A,R` (`$C0F5`), leído justo después de cobrar la instrucción.
- **IX, IY, B y SP exactos.** IY e IX recorren como en el original (`DEC IX`, `DEC IY`, IX de `$BADC`); la falta deja IX en la pelota (`LD IX,9362`); `$C0E6`, `$C120` y `$C124` usan `code.call(dirección, cuerpo)` con sus `PUSH`/`POP`.
- **A y E pasados, no releídos.** A entra a `$BADC` con el `SCRATCH_ENTITY` leído en `$BF3B` y a `$BE29` con 1. E es nuevo en estas conversiones: el Java **lee** un registro que dejan las rutinas del juego (el `RL E` de `$C0B2`), así que se mantiene exacto: `DE = 6` en `$BF6B` y `DE = ENTITIES` en `$C127`.

## Registros sueltos: prueba de vida

```
python3 live.py BBBC-BD13,D244-D29C,D6E3-D95C,A174-A22A,A234-A593,9E36-A173,AE63-B0E7,C614-C672,C6C1-C6F1,D46B-D609,BF2B-C131 \
  jp=C777:C778:13 jp=9571:9572:6 jp=94DE:94EF:8 jp=954E=6E0E jp=162C=5CC0 jp=B74B:B752:6 cut=6E18 isr=963E
```

`jp=B74B:B752:6` es nuevo: el paso del árbitro despacha con `JP (HL)` por la tabla `$B752`; sin eso las salidas a `$B710` daban D y E "UNKNOWN".

| Salida nueva | Vivos | Veredicto |
|---|---|---|
| `$BF2F`, `$BF7F`, `$C017`, `$C11D` (`JP $B710`) | ninguno | muertos |
| `$BF40 CALL $BADC` | A | exacto: el `SCRATCH_ENTITY` de `$BF3B` |
| `$C10B CALL $BE29` | A | exacto: 1 |
| `$BFB4`/`$C032 CALL $B2E0`, `$BFB7`/`$C029`/`$BFF7 CALL $B2FE`, `$BFBA`/`$C041 CALL $B35B` | ninguno; B, C, D, E, H, L vuelven al Java | el Java solo lee E (`$C0B2`), que es exacto |
| Salidas anteriores | iguales que antes | |

**Falsos llamadores nuevos.** `RET to caller 543F` (bytes `FC AC BF`, `CALL M,$BFAC`: es memoria de pantalla y `$BFAC` cae en medio de `LD A,(IY-29)`), `6464` (`CALL P,$C103`: `$C103` es el operando de `LD HL,9271`), `B257` y `C93E` (`CALL NZ,$C0E6`: el `C4` es el desplazamiento de `LD A,(IX-60)` / `LD A,(IY-60)` y `E6 C0` es el `AND C0` siguiente; hay 14 de esos en la imagen). Son de la clase de `$913C`, `$CA33` y `$DD13`.

**Las 327 diferencias de más (2.755 contra 2.428).**
- **129 dentro del código reescrito** (1.056 contra 927): la ISR devuelve cada registro intacto.
- **199 afuera**: 80 en `$FCFC` y 73 en `$9640` (la ISR que cae en la tarea ve los A, C, D, E, H y L que la tarea deja distintos y los guarda), el resto en `$B710-$B737` y `$94AA-$94CE`: lo que la tarea deja distinto llega al árbitro y al planificador, donde `live.py` lo da muerto.
- **B: +2**, en la primera corrida, por un fin de cuadro entre `LD B,A` (`$BF3E`) e `INC B` (`$BF3F`) y el cuadro siguiente: el Java ponía B recién después del `INC`. Se agregó el `LD B,A` (`game.B(scratch)` en `$BF3E`) y B quedó como antes (455). Los 2 cuadros siguen entre los 2.755 por los otros registros.

## Verificación

1. `oop-vtanda.sh ... BBBC-BD13,D244-D29C,D6E3-D95C,A174-A593,9E36-A173,AE63-B0E7,C614-C672,C6C1-C6F1,D46B-D609,BF2B-C131`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 2755 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 1056 frames and outside in: {A: 930, C: 313, D: 621, E: 812, H: 354, L: 355, F: 1105, B: 455}` (la corrida final, con el arreglo de B; antes daba B: 457). Es la misma corrida para todas las conversiones anteriores.
2. Fuzz: `OopFuzz -Dtask=m18614.bin -Dslot=7`, nuevo (`collisionState`). Igual que la tarea 1: corre `matchMainLoop` sobre la imagen, en `$94AA` pone el estado al azar en `$9240-$939D` y fuerza la tarea 7 (`$9295 = 6`, `$92C7 = 1`, `$925C = 0`), y la interrupción simulada cambia todo el estado (incluido `SCRATCH_ENTITY` y `TICKS`) hasta 500 instrucciones después de entrar a `$BF2B-$C131`. El estado pone a los jugadores en un grupo (casi todos los pares a 1 línea y 3 unidades), esquivando o no, acciones 0 y 11 frecuentes, velocidades cerca de 0x10 y 0x20, dueño entre ellos, `BALL_OUT` con y sin bit 7, `MATCH_STATE` `0xC0` u otro, X cerca de 0 y de `0xFFFF` (el `+3` de 16 bits), la máscara de `$B0C9`.
   - 300 (semilla 1): **12 diferencias** (ver bitácora), arreglado; 1.000: 0.
   - 20.000 (semilla 2): 0 diferencias, 224 de 226 instrucciones.
   - 300.000 (semilla 4): `FUZZ 300000 runs, 0 differ`, 224 de 226.
   - 20.000 (semilla 5) después del arreglo de B: 0 diferencias.
   - Faltan `$C0B6-$C0B7`: no pueden correr (E nunca tiene el bit 7, ver arriba).
   - Regresión: tarea 1 (`-Dtask`, semilla 2) y roles (`-Droles`, semilla 2), 20.000 cada uno: 0 diferencias.
3. Mutantes, 20.000 corridas (semilla 7):
   - relectura de `TICKS` adelantada de `$BF61` a `$BF5E`: 124 diferencias.
   - constante: velocidad mínima del esquive `0x20` → `0x21`: 738.
   - **registro**: sin `DE = 6` en `$BF6B` (el error de la primera corrida): 1.335.
   - lectura de R adelantada a antes de cobrar `$C0F5`: 147.
   - lectura de `WORK_DIRECTION` adelantada de `$C0D9` a `$C0CC`: **0 diferencias**. No lo ve: es el camino del esquive y la interrupción simulada tiene que caer justo en una de las 4 instrucciones del medio. Es el mismo caso que el golpe en `oop-disputa.md` y la espera en `oop-ia.md`.
4. `live.py`: ver la sección anterior.

## Bitácora

- **Antes de la primera corrida** comparé cada dirección de `code.at`/`jump` contra el desensamblado instrucción por instrucción (`dz.py`, 226 instrucciones) en vez de contarlas a mano; la tabla de costos sale de `oop-costs.py`. La primera V-tanda pasó.
- **Lo que pasó el lockstep y encontró el fuzz** (el único arreglo de lógica): la primera corrida de 300 dio 12 diferencias, todas con 3 instrucciones de más y otro rumbo en `ENTITY_DIRECTION`. Causa: en `$C0B2`, `RL E` pone en el acarreo el bit 7 **del E anterior**, y el `JR NC` siguiente decide con eso, no con el acarreo de la resta. Primero lo arreglé leyendo `game.E()`, y empeoró (23 diferencias): el E del Java no era el del original, porque nadie lo ponía. Con una traza de PC y registros por instrucción (`-Dtrace=n`, agregado a `OopFuzz`) se vio que el original llega con E = 6, del `LD DE,0006` de `$BF6B`. Arreglo: `game.DE(6)` en `$BF6B` y `game.DE(ENTITIES)` en `$C127`. En r4 no se notaba porque E siempre es 6 o `0x5B` y la rama no depende del valor mientras el bit 7 sea 0; el fuzz entraba con E al azar.
- **B en `$BF3E`**: ver Registros sueltos. Se vio comparando el registro de cuadros contra el de la conversión anterior (`KEEP=1`).
- **Lo que hice distinto de lo previsto**: `drainBothChallengers` no quedó como adaptador: su único llamador era esta tarea, y en `OopFuzz` la entrada directa (las corridas impares de `-Dtask`) se sacó, porque la disputa ahora la ejercita `-Dslot=7` dentro de su tarea. El paso del árbitro queda afuera (ver Alcance).
- **Cómo se sacó la tarea de `matchMainLoop`**: igual que la tarea 1. El `default:` de la tarea quedó en `match.collisions(); var214 = 2; continue label1323;` y javac borró lo que quedó inalcanzable (`dce-round.sh`, 4 vueltas). Quedaban vivos por despacho: los casos 3, 4 y 5 de `switch (var214)`, el caso 8 de `switch (entry3)` (que daba `entry4 = 7`), el caso 7 de `switch (entry4)` y el destino `49294` (`$C08E`, el retorno de `CALL $B0AB`) de `$93CB_53`: nadie asigna ya esos valores y `$C08E` ya no se desenrolla. Se sacaron a mano y javac borró el resto. Después, `delm.py` borró los 52 métodos y las 6 tajadas sin llamador.
- **Corridas completas**: 3 lockstep de la copia (las tres pasaron; la segunda con `KEEP=1`, la tercera después del arreglo de B) + 1 de la conversión anterior para comparar registros. Fuzz: 300 ×2 (más una de 46 con traza), 1.000, 20.000 ×2, 300.000, 5 mutantes, 2 de regresión.
- **Herramientas tocadas**: `OopFuzz.java` (`-Dslot`, `collisionState`, `-Dtrace`; sin la entrada `drainBothChallengers`; 314 → 334 líneas). `live.py`, `oop-vtanda.sh`, `oop-costs.py` y `Lockstep.java`, sin cambios.

## Líneas

| | Antes | Después |
|---|---|---|
| `Emlyn.java` | 40.848 | 39.574 |
| `Player.java` | 999 | 1.364 |
| `Match.java` | 614 | 698 |
| `Ball.java` | 906 | 910 |
| `Geometry.java` | 113 | 114 |
| `Z80Code.java` | 92 | 93 |
| Total de la copia | 44.612 | 43.793 |

Neto: **−819 líneas** en la copia. `OopFuzz.java` creció 20.

Se reusó: `Player`/`Entity` como vistas (`quickTurn`, `animationFrame`, `identity`, `speed`, `direction`, `action`, `actionTimer`, posiciones), `Player.challenge` para la disputa (`code.call(0xB0AB, ...)` en vez del adaptador), `Ball` (`touchCooldown`, `heldBy`, `kickSound`, `lastTouch`, `setLoose`, `asIX`), `Geometry` (`copyA`, `copyB`, `measureDirection`, `bX`, `bY`, `direction`, `workDirection`), `Match.state` y `nextB`, el reloj `Z80Code` entero y su generador, y las herramientas `oop-vtanda.sh`, `OopFuzz` (extendido), `live.py`, `dce-round.sh` y `delm.py`.

## Lo que queda

- **El paso del árbitro** (`$B710`, `Arbitro`): el final de la tarea 7; despacha por `MATCH_STATE` a la espera del saque, el fin del tiempo, el festejo y el gol. Es el próximo bloque natural de esta tarea, y está entrelazado con las reanudaciones del turno de la IA (ver `oop-ia.md`, "Lo que queda").
- **Las rutinas llamadas**: `entityIndexToIX` (`$BADC`), `copyEntityIYPosition`/`IXPosition` (`$B2E0`/`$B2FE`), `directionToTarget` (`$B35B`) y `projectFromPositionA` (`$BE29`) siguen siendo del juego.
- **`SCRATCH_ENTITY`, `WORK_DIRECTION`, `BEST_ANGLE`**: podrían ser variables Java, pero se escriben y se releen de memoria en su instrucción, como en las conversiones anteriores.
