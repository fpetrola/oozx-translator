# Experimento: la toma y la disputa de la pelota de Emlyn a objetos

Fecha: 2026-12-19. Sigue a `oop-arquero.md`, `oop-pelota.md` y `oop-jugador.md` con la misma técnica, sobre la misma copia (`translator/src/annotated-oop`). No hay nada commiteado. Lo hizo Opus.

## Resultado

La tarea 1 del bucle principal (`$AE63-$B0E7`: quién toca la pelota, la toma, la disputa con el poseedor, la cabecea o le rebota) quedó reescrita sin registros ni banderas, con `resolveChallenge` (`$B09A`) y `drainBothChallengers` (`$B0AB`) adentro. En `matchMainLoop` desaparecieron los ~1.000 líneas de bloques con etiquetas de la tarea y 7 tajadas `$93CB_n`; quedan dos adaptadores.

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` con los rangos anteriores y `AE63-B0E7` | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 |
| Registros sueltos distintos | 1.016 cuadros (antes 753): ahora sí caen fines de cuadro adentro, porque la tarea corre en el bucle principal |
| Fuzz diferencial (`OopFuzz -Dtask`) | 300.000 corridas, 0 diferencias (ver Verificación); cubre las 292 instrucciones (ya con 20.000) |
| Fuzz de la pelota y de los jugadores | 20.000 cada uno, 0 diferencias (`Ball` cambió: `kickSound`, `match.penalty()`) |
| Mutantes | 3 de 4 detectados; el que no, explicado abajo |
| Vida de los registros sueltos (`live.py`) | ninguno vivo en las salidas nuevas; los que entran a rutinas del juego son exactos |

## Alcance: qué se convirtió y por qué ese bloque

Es la tarea entera, de la entrada del planificador (`$AE63`, por el `JP (HL)` de `$94DE`) a sus tres `JP $94AA`. Es cerrada: la única llamada de afuera hacia adentro es `CALL $B0AB` desde `$C08B` (la disputa en un choque, tarea 7), y se resolvió con un adaptador. Busqué en la imagen del cuadro 18614 todo `CALL`/`JP` con destino en el bloque: solo `$C08B` es de afuera; `$913C` es una tabla de datos que parece `CALL Z,$B066` (ver Registros sueltos).

Cortar más chico no servía: la decisión de cada entidad termina en uno de cuatro caminos compartidos (tomar `$AF83`, golpe `$AF4E`, toque `$B040`, anotar el toque `$AFB5`) que se cruzan entre sí, y `$B09A` descarta su dirección de retorno y salta a `$AF81` (la toma con enfriamiento 3). Convertir solo una parte obligaba a dejar ese salto entre Java y código con registros.

Se borraron 49 métodos con nombre (los 45 de `testBallContactAllowed` a `testBallNearEntity`, más `resolveChallenge`, `beginBallContactScan`, `nextEntityInContactScan` y `triggerTouchSound`) y las tajadas `$93CB_7`, `$93CB_29`, `$93CB_30`, `$93CB_39`, `$93CB_49`, `$93CB_56` y `$93CB_57`. `drainBothChallengers` queda como adaptador de dos líneas porque lo llama la tarea 7.

## El bucle principal: cómo se trató

A diferencia de la pelota y los jugadores, este código corre **fuera** de la ISR, con interrupciones habilitadas: en r4 hay fines de cuadro adentro (los registros distintos dentro del código reescrito pasaron de 262 a 360 cuadros). Igual que con el arquero:

- **El reloj en cada acceso.** `code.at` antes de cada lectura y escritura de memoria, y cada relectura en su instrucción: `SCRATCH_VALUE` (`$9276`) se relee en `$AEDE`, `$AEEE`, `$AF23`, `$AF6C` y `$B034`; la acción en `$AEC9` y `$AEE7`; los operandos automodificados `$B066` y `$B0C9` se escriben y se leen de memoria en su instrucción.
- **R.** Los dos `LD A,R` (`$AF15`, el 1 de cada 4 de la barrida; `$B0C5`, el azar de la disputa) leen `game.R()` justo después de cobrar la instrucción.
- **IX e IY exactos.** El lockstep los exige en cada fin de cuadro. IX recorre las entidades (`LD IX,$9361`, `DEC IX`) en `Match.contestBall`; IY queda en la pelota (`$B054`, para `copyEntityIYPosition`) o en el poseedor (`$B09D`, `entityIndexToIY`); el `PUSH IY; POP IX` de `$AF79` (gana el poseedor) se reproduce.
- **SP.** Los `PUSH IX; POP HL` de `$AF8D` y `$AFCE` (índice de la entidad), el `PUSH AF; POP AF` de `$B0C7` y el `POP HL` de `$B0A7` (que descarta el retorno de `$B09A`) se reproducen con `game.push`/`game.pop`, para que la ISR guarde el mismo SP. Los `CALL` internos (`$B04B`, `$B04F`, `$B051`, `$B09A`) usan `code.call(dirección, cuerpo)`, que empuja el retorno.
- **B.** No se mantiene: `LD B,A` en `$AE7E` y `LD B,00` en `$B00F` quedan sueltos. `live.py` muestra que B está muerto en las tres salidas.

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Player` | 523 | 999 | `contestBall()` y sus pasos (`reachBall`, `inTheAir`, `volley`, `atFeet`, `deflect`, `strike`, `bodyRebound`, `possess`, `recordTouch`, `nearBall`, `challengeOwner`) y `challenge(owner)` (`$B0AB`); 153 de las líneas nuevas son del reloj |
| `Match` | 121 | 159 | `contestBall()` (`$AE63`: la puerta de la tarea y el recorrido de 6 a 0 con IX y `SCRATCH_ENTITY`), `penalty()` |
| `Ball` | 904 | 906 | `kickSound(volumen)` (reemplaza 6 `wMem(KICK_SOUND, ...)`); usa `match.penalty()` en vez de su constante `PENALTY` |
| `Z80Code` | 88 | 89 | la tabla de costos de `$AE63-$B0E7` |
| `Emlyn` | 43.181 | 41.698 | `$93CB_47` → `match.contestBall(); return 2;`, `drainBothChallengers` → adaptador; tajadas y métodos borrados |

Por qué en `Player` y no una clase nueva: todo lo que decide la tarea es de la entidad que está en IX (su altura, acción, temporizador, rumbo, joystick, identidad, quite) contra la pelota, y `Player` ya es la entidad 0 a 6. La disputa es `Player.challenge(Player owner)`: un jugador contra otro. El recorrido de entidades va en `Match`, al lado de `keeperTriesToSave` y `moveEntities`, los otros dos recorridos con registros de índice exactos. Lo que se escribe en la pelota usa los métodos de `Ball` que ya estaban (`heldBy`, `setLoose`, `lastTouch`, `touchCooldown`, `clearKickPower`, `randomReboundDirection`, `owner`, `isLoose`) y `Entity.jumpPhase` para `BALL_BOUNCE_PHASE` (es su campo de entidad).

## Cómo se sacó la tarea de `matchMainLoop`

La tarea no era un método: `$93CB_47` devolvía 0 después de `beginBallContactScan` y el resto estaba repartido en el cuerpo gigante del planificador, entrelazado con la tarea 7 y los roles. Lo que se hizo:

1. `$93CB_47` corre la tarea entera y devuelve 2, que en el planificador es `continue` (vuelta a `$94AA`).
2. El único lugar al que llegaba el código 0 era el `default:` de `switch(var214)`. Ahí quedó un `throw new IllegalStateException("la tarea 1 corre en Match.contestBall")`: si algún camino llegara con `entry` y `var214` en 0 se ve en la primera corrida.
3. Desde ahí, javac borró el resto: cada "unreachable statement" se borró con el resto de su bloque (hasta la llave que lo cierra o el próximo `case`), y se recompiló hasta que no quedó ninguno (un script de una vuelta, `dce.py`, en el scratchpad).
4. Quedaban vivos para javac 6 fragmentos: eran destinos de `$93CB_53`, la tajada que resuelve a dónde vuelve un desenrollado. Sus direcciones `$AF02` y `$AF77` son los retornos de `CALL $B09A`, que ya no desenrolla. Se sacaron de su lista y de su `switch`, y javac borró el resto.
5. Las 7 tajadas y los 49 métodos que quedaron sin llamador se borraron (se verificó que ninguno tuviera otro llamador).

## Antes y después: la disputa

El original (`$B0AB-$B0E7`):

```
B0AB: LD A,(IY-67); CALL BB79; LD A,(IX-67); CALL BB79; LD A,(IY-53); CP 10; JR C,B0E6
B0BE: LD A,(IX-53); CP 10; JR C,B0E4
B0C5: LD A,R; PUSH AF; AND 0F; SLA A; SLA A; SLA A; ADD A,(IY+58); LD E,A; LD A,0F; LD (B0C9),A; POP AF; AND F0; SRL A; ADD A,(IX+21); CP E; JR C,B0E6
B0E4: AND A; RET
B0E6: SCF; RET
```

El `AND 0F` de `$B0C8` es automodificado: la barrida pone 7 en `$B0C9` antes de llamar y la disputa lo vuelve a 15. En la fuente anotada eran 150 líneas con `unwind(pop())` en cada `RET`. Ahora:

```java
boolean challenge(Player owner) {
   ... drainPlayerEnergy a los dos ...
   if (owner.speed() < 0x10)
      return won(0xB0BC, true);
   code.at(0xB0BE);
   if (speed() < 0x10)
      return won(0xB0C3, false);
   code.at(0xB0C5);
   int random = game.R() & 0xFF;
   ...
   int holding = (random & game.mem(Emlyn.CHALLENGE_RANDOM_MASK_OPERAND)) << 3 & 0xFF;
   holding = holding + owner.get(Emlyn.ENTITY_ACCELERATION) & 0xFF;
   ...
   int tackle = ((random & 0xF0) >> 1) + get(Emlyn.ENTITY_TACKLE) & 0xFF;
   if (tackle < holding)
      return won(0xB0E2, true);
   ...
}
```

Lo que el código deja ver y antes no: gana el que entra si el poseedor está casi parado, pierde si el que entra lo está, y si no el poseedor suma el nibble bajo de R por 8 más su aceleración y el que entra el nibble alto de R por 8 más su quite; **gana el que entra cuando su número es menor**. En la barrida la máscara 7 achica el azar del poseedor a la mitad.

Y la tarea, que en el planificador eran unas 1.000 líneas con etiquetas:

```java
void contestBall() {
   ... la puerta: BALL_TOUCH_COOLDOWN en 0 y el bit 7 de MATCH_STATE ...
   game.wMem(Emlyn.SCRATCH_ENTITY, 6);
   game.IX(Emlyn.ENTITIES + 6);
   while (new Player(game, game.IX()).contestBall()) {
      ... DEC IX, SCRATCH_ENTITY - 1, JP P,$AE7B ...
   }
}
```

## Lo que no se convirtió adentro del rango y por qué

- **Las rutinas llamadas**: `copyEntityIYPosition` (`$B2E0`), `copyEntityIXPosition` (`$B2FE`), `entityIndexToIY` (`$BACE`), `drainPlayerEnergy` (`$BB79`) y `randomReboundDirection` (`$BBA8`) siguen siendo del juego, con `code.call` (las dos primeras vía `Geometry`).
- **El salto de `$B09A` a `$AF81`**: el `POP HL; JP AF81` (sin poseedor) se reproduce: `challengeOwner` devuelve `null`, `code.call` hace el `POP` y el reloj sigue en `$AF81`.
- **El dominio de la acción**: `action()` sigue tirando excepción con un byte fuera de 0 a 14. No pasó ni en r4 ni en el fuzz.
- **`SCRATCH_VALUE` y los operandos automodificados**: podrían ser parámetros Java, pero se escriben y se releen de memoria en su instrucción, como en el arquero.

## Ramas sin probar en r4

De las 292 instrucciones, 37 no corrieron en r4 (`runs/emlyn-comp/profile.txt`):

| Rango | Qué es |
|---|---|
| `$AEAE-$AEB3` | penal: la pelota todavía no está apoyada |
| `$AEE5` | terminando la barrida o la media altura, la pelota pasa alta |
| `$AF04-$AF20` | la barrida le gana al poseedor: compañero, de atrás, 1 de cada 4 se la queda, si no la suelta golpeada |
| `$AF4E-$AF64` | el golpe (barrida ganada o media altura al alcance) |
| `$B003-$B004` | rebote en el cuerpo con ángulo negativo |
| `$B01A-$B022` | rebote en el cuerpo sin dirección de joystick: mitad de velocidad y al azar |
| `$B02F-$B031`, `$B03B-$B03D` | velocidad mínima 32 del rebote; rebote en la cabeza (sube) |

Además corrieron poco: la disputa de la barrida (`$AEFA-$AF02`, 2 o 3 veces), la media altura (`$AF23-$AF31`, 1 a 8), el rebote en el cuerpo (`$AFF9-$B048`, 1). El fuzz las cubre todas (ver Verificación).

## Registros sueltos: prueba de vida

`live.py` con todos los rangos convertidos, sobre la imagen del cuadro 18614 (`m18614.bin`):

```
python3 live.py BBBC-BD13,D244-D29C,D6E3-D95C,A174-A22A,A234-A593,9E36-A173,AE63-B0E7 \
  jp=C777:C778:13 jp=9571:9572:6 jp=94DE:94EF:8 jp=954E=6E0E jp=162C=5CC0 cut=6E18 isr=963E
```

| Salida | Vivos | Veredicto |
|---|---|---|
| `$AE69`, `$AFE7`, `$AFF6` (`JP $94AA`) | ninguno | muertos |
| `RET` de `drainBothChallengers` a `$C08E` | F (acarreo) | exacto: el adaptador pone `F` con el acarreo de `challenge` |
| `$B09D CALL $BACE` | A | exacto: `game.A(ball.owner())` = `LD A,(BALL_OWNER)` |
| `$B0AE`, `$B0B4 CALL $BB79` | A | exacto: `game.A(owner.identity())`, `game.A(identity())` |
| `$B058`, `$B05B`, `$AF3D`, `$B022` | ninguno; pasan de vuelta al código reescrito | el Java no los lee |
| ISR | vuelve cada registro intacto | igual que antes |
| Salidas anteriores (arquero, pelota, jugadores) | iguales que antes | F en `$A594` sigue siendo el falso positivo de `oop-pelota.md` |

**Falso positivo nuevo: "RET to caller `$913C`"**. Al agregar el rango, `live.py` encuentra en `$913C` los bytes `CC 66 B0` (`CALL Z,$B066`) y trata un `RET` del rango como si volviera ahí. Es una tabla: `$9139-$9148` es `67 B1 9A CC 66 B0 99 CB 65 AF 98 CA 64 AE 97 C9`, pares que bajan de a uno; y `$B066` ni siquiera es el comienzo de una instrucción (es el operando de `ADD A,n` en `$B065`). Es el mismo caso que `$DD13` y `$FD3B` en `oop-arquero.md`.

No apareció ningún registro vivo que hubiera que arreglar. Los 263 cuadros sueltos de más (1.016 contra 753) son 98 dentro del código reescrito (la ISR devuelve los registros intactos) y 165 afuera: lo que la tarea deja distinto (B, C, E, H, L sin escribir) llega a `$94AA` y muere ahí.

## Verificación

1. `oop-vtanda.sh ... BBBC-BD13,D244-D29C,D6E3-D95C,A174-A593,9E36-A173,AE63-B0E7`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 1016 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 360 frames and outside in: {A: 306, B: 455, C: 259, D: 114, E: 176, F: 351, H: 141, L: 141}`. El arquero, la pelota y los jugadores siguen pasando: es la misma corrida.
2. Fuzz: `OopFuzz -Dtask=m18614.bin`, nuevo. La tarea no es un método, así que corre `matchMainLoop` entero sobre la imagen; cuando el PC llega por primera vez a `$94AA` pone el estado al azar en `$9240-$939D` y fuerza la tarea 1 (`$9295 = 0`, `$92C7 = 1`, `$925C = 0`); termina cuando el PC vuelve a `$94AA`. La interrupción simulada cambia todo el estado hasta 500 instrucciones después de entrar a la tarea. En las corridas impares llama a `drainBothChallengers` con IX e IY al azar y un retorno empujado, y compara además el acarreo. El estado al azar pone a la mayoría de los jugadores pegados a la pelota (para que `nearBall` dé sí y no), acciones 11 y 12 frecuentes, reanudaciones, penal, poseedor o no, la máscara de `$B0C9` en 7, 15 o al azar.
   - 20.000 corridas (semilla 1): 0 diferencias, 288 de 292 instrucciones. Faltaban `$B02F-$B031` y `$B03B-$B03D`: se agregó altura de la pelota 23 a 26 y velocidad baja. Con eso, 20.000 (semilla 2): 0 diferencias, 292 de 292.
   - 300.000 corridas (semilla 4): `FUZZ 300000 runs, 0 differ`, unos 6 minutos.
   - Pelota (`-Dball`, desde `$A174`, semilla 5) y jugadores (`-Dfrom=9E36`, semilla 6), 20.000 cada uno: 0 diferencias.
3. Mutantes, 20.000 corridas (semilla 7):
   - lectura de `BALL_SPEED` en el golpe adelantada a `$AF4E` (era `$AF54`): **0 diferencias, y 0 en 100.000** (semilla 8). No lo ve: el golpe es de los caminos más fríos (no corrió en r4) y la interrupción simulada tiene que caer justo en una de las 3 instrucciones del medio.
   - tope de velocidad del poseedor `0x10` → `0x11`: 42 diferencias.
   - escritura de `BALL_OWNER` adelantada a antes de `$AF9B`: 2 diferencias.
   - (reemplazo del primero) lectura de `MATCH_STATE` adelantada antes de `$AE96`: 43 diferencias.
4. `live.py`: ver la sección anterior.

## Bitácora para la comparación

- **Corridas completas de verificación**: 3 lockstep (1 falló, 2 pasaron: antes y después de borrar el código muerto) + 1 final. Fuzz: 1 de humo (200), 2 de 20.000, 1 grande, 2 de regresión, 5 de mutantes.
- **Arreglos después de una corrida que falló**: uno. La primera V-tanda paró en el cuadro 9263: `el codigo original no llega a B0DD: quedo en B0DE`. Causa: direcciones mal contadas a mano; `SRL A` es de 2 bytes. Antes de volver a correr comparé cada dirección de `code.at`/`jump` con el desensamblado instrucción por instrucción y aparecieron 7 más: `$AF55`→`$AF54`, `$AF59`→`$AF58`, `$B014`→`$B015` (la lectura es `LD A,(HL)`, no `ADD HL,BC`), `$B016`→`$B017` (el `JP P`), `$B0E1`→`$B0E2`, `$B089`→`$B08A` (la lectura es `LD DE,(nn)`, no el `AND A`), y la tabla de costos terminaba en `$B0E6` y le faltaba el `RET` de `$B0E7`. Tres de esas (`$B015`, `$B08A`, la tabla) no las hubiera detectado `Z80Code.at` porque son comienzos de instrucción válidos: habrían sido una lectura corrida una instrucción.
- **Lo que salió mal y no era del código**: la primera corrida de `live.py` la hice en un directorio con un `mem.bin` que no era el de `m18614.bin` (distinto desde `$4001`) y dio B, C y D vivos en todas las salidas a `$94AA`, también en las del arquero. Con la imagen correcta, todo muerto. Y un bucle de compilación con `javac` directo (sin `slot.sh`) lo bloqueó el clasificador; lo pasé a un script de una vuelta con `slot.sh`.
- **Lo que hice distinto de lo previsto**: el pedido contaba ~45 métodos más `resolveChallenge` y `drainBothChallengers`; fueron 49 con nombre más 7 tajadas. `drainBothChallengers` no se borró: lo llama la tarea 7 (`$C08B`) y quedó como adaptador. El grueso del trabajo no fue reescribir la tarea sino sacarla del planificador: lo hizo javac (ver "Cómo se sacó la tarea").
- **Herramientas tocadas**: `OopFuzz.java` (`-Dtask`, `taskState`, +65 líneas). `live.py`, `oop-vtanda.sh`, `oop-costs.py` y `Lockstep.java`, sin cambios.

## Líneas

| | Antes | Después |
|---|---|---|
| `Emlyn.java` | 43.181 | 41.698 |
| `Player.java` | 523 | 999 |
| `Match.java` | 121 | 159 |
| `Ball.java` | 904 | 906 |
| `Z80Code.java` | 88 | 89 |
| Total de la copia | 45.962 | 44.996 |

Neto: **−966 líneas** en la copia. `OopFuzz.java` creció 65.

Se reusó: `Player` y `Entity` como vistas (`identity`, `isKeeper`, `attacksLeft`, `action`, `actionTimer`, `height`, `direction`, `speed`, `joystick`, `releaseJoystick`, `jumpPhase`, `joystickDirection`), los métodos de `Ball` de la posesión, `Geometry` (`copyA`, `copyB`, `aX`, `aY`, `bX`, `bY`), `Match.state` y `rightEndInView`, el reloj `Z80Code` entero (`call(dirección, cuerpo)` para las cuatro subrutinas internas) y su generador `oop-costs.py`, y las herramientas `oop-vtanda.sh`, `OopFuzz` (extendido) y `live.py`.

## Lo que queda de la etiqueta Pelota/Jugador

- `selectEntitySpriteFrame` (`$A682`, `Sprite`), `transferHumanControl` (`$B287`, `Control.Seleccion`), `resetEntitiesForRestart` (`$BA95`), `entityIndexToIY`/`IX`, `refreshEntityFitness` (`$BAEA`), `carryBall` (`$A802`), `randomReboundDirection` (`$BBA8`), `resetBallToCentre` (`$BA49`): los mismos que listan `oop-pelota.md` y `oop-jugador.md`, ninguno es de esta tarea.
- `drainPlayerEnergy` (`$BB79`, `Plantel`): la disputa la sigue llamando.
- La tarea 7 (`$BF2B`, `Choque`) es el próximo bloque natural: llama a `drainBothChallengers` y está entrelazada en el mismo planificador; la técnica de borrar con javac sirve igual.
