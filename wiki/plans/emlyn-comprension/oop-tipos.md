# Tipos de valor sobre los bytes de Emlyn

Fecha: 2026-12-20. Sobre la copia `translator/src/annotated-oop/.../emulation/`.

## Qué tipos

Tres `record` anidados en el dueño de su celda. No tocan memoria ni llevan reloj; el `code.at` pasa adentro del accesor, que recibe el PC de la instrucción original.

| Tipo | Celda | Accesor | Qué dice |
|---|---|---|---|
| `Entity.Joystick` | `ENTITY_JOYSTICK` (y `ENTITY_FIRE_HELD`, el mismo formato) | `joystick(at)`, `Player.fireHeld(at)` | `isIdle`, `isFire` (`CP $10`), `hasFireBit` (`BIT 4`), `directions` (índice de `JOYSTICK_TO_DIRECTION`) |
| `Entity.Role` | `ENTITY_STATE` | `role(at)`, `role(at, Role)` | constantes `FREE`, `CHASER`, `SUPPORT_AHEAD/SIDE/BEHIND`, `THROW_IN`, `CORNER`, `CORNER_AIM`, `PLACE_BALL`, `GOAL_KICK`, `KEEPER_WITH_BALL`, `FREE_KICK`, `PENALTY`; `marking(n)`, `isMarker`, `marked`, `isCorner`, `before` |
| `Match.State` | `MATCH_STATE` | `state(at)`, `state(at, State)` | `KICKOFF`, `BACK_TO_CENTRE`, `GOAL_PAUSE`, `GOAL_CELEBRATION`, `PLAY` y las reanudaciones `restart(Role)` (`CORNER` = `0xC0 | Role.CORNER`...); `contested` (bit 7), `cameraFollowsBall` (bit 6), `taker` (nibble bajo, un `Role`), `before` |

Son `record` sobre el entero y no `enum` porque los bytes pueden valer cualquier cosa (las marcas `0x80 + n`, los valores al azar del fuzz) y el juego los compara por orden (`CP $C8`, `CP 5`): `before` conserva esas comparaciones tal cual. `isFire` y `hasFireBit` son distintas a propósito: el juego usa `CP $10` en unos lugares y `BIT 4` en otros, y solo coinciden si el byte es menor que `0x20`.

Se fueron `Entity.becomeKeeperWithBall`, `Match.keeperHoldsBall` y `Match.penalty`: ahora son `role(at, Role.KEEPER_WITH_BALL)`, `state(at, State.KEEPER_HOLDS_BALL)` y `state(at).equals(State.PENALTY)`.

## Antes y después

`Player.keepFireHeld`:

```java
// antes
code.at(0x9ED0);
int joystick = joystick();
if (joystick == 0) { ... }
if (joystick >= 0x10) { ... holdFire(joystick); }
// después
Joystick joystick = joystick(0x9ED0);
if (joystick.isIdle()) { ... }
if (joystick.isFire()) { ... holdFire(joystick.bits()); }
```

`Driver.arrived`:

```java
// antes
code.at(0xB521);
int restart = game.match.state() & 0x0F;
if (restart == 0) ...
code.at(0xB528);
if (restart != state()) ...
// después
Role restart = game.match.state(0xB521).taker();
if (restart.equals(Role.FREE)) ...
if (!restart.equals(role(0xB528))) ...
```

## Verificación

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` | PASS: cuadro 71451, `EMULATED 0`, memoria y T-states iguales en los 71.450 cuadros, solo A-L sueltos, 8.513 cuadros sueltos (los mismos de antes) |
| `OopFuzz`, JVM nuevas de 20.000 (semilla 7, `-DemulateTurn=true`) | 0 diferencias en `-Dslot=6` con `-Dchaser=true`, `-Dsupport=true`, `-Dkeeper=true`, `-Dtaker=true` y solo, `-Dtask=m18614.bin`, `-Dtask=m18614.bin -Dslot=7`, `-Droles=m18614.bin`, `-Dball=m18614.bin` con `-Dfrom` A174, 9E36 y A594. `-Drestart=true`: 1 diferencia (corrida 8264, un estado que salta fuera de la tabla `$C778`), idéntica con la copia de HEAD |
| Mutantes (20.000 cada uno) | `isFire` con `>= 0x08`: 16.792; `hasFireBit` con `& 0x08`: 1.110; `isMarker` con `> 0x80`: 498; `Role.before` con `<=`: 921; `isCorner` sin `CORNER_AIM`: 339; `contested` con `& 0x40`: 121; `taker` con `& 0x07`: 2.656. `isMarker` con `>= 0x40` no se ve: el fuzz no pone estados `0x40-0x7F` |
| `live.py` | no hizo falta: ninguna salida cambió (los `code.jump`, `code.exit` y escrituras de registros son los mismos; solo cambian las condiciones que los eligen) |

`-Dstrict=true` no sirve en estos modos: con la copia de HEAD da las mismas diferencias (470 de 1.000 en `-Dball=m18614.bin`, 11.736 de 20.000 en `-Drestart=true`), porque compara registros que la reescritura deja sueltos.

Neto: **−4 líneas** (254 agregadas, 258 borradas). Se fueron 75 `code.at` sueltos, que ahora están en los accesores.

## Segunda pasada

| Tipo | Celda | Accesor | Qué dice |
|---|---|---|---|
| `Entity.Identity` | `ENTITY_IDENTITY`; con el mismo formato `LAST_TOUCH_IDENTITY`, `ATTACKING_SIDE`, `FIRST_TEAM_SIDE` | `identity(at)`, `Ball.lastTouch(at)`, `Ball.lastTouch(at, Identity)`, `Match.team(at, celda)` | `isLeft` (bit 7), `number` (7 bits bajos), `isKeeper`, `sameTeam` (el `(a ^ b) & 0x80` que estaba en 14 lugares) |
| `Entity.Control` | `ENTITY_CONTROL` | `control(at)`, `control(at, Control)` | `NONE`, `hasControl` (bit 7), `byComputer` (bit 6), `isHuman` (`& 0xC0 == 0x80`), `isUncontrolled`, `player` |
| `Player.QuickTurn` | `ENTITY_QUICK_TURN` | `quickTurn(at)`, `quickTurn(at, QuickTurn)` | `NONE`, `active(rumbo y cuadro)`, `isActive` (bit 7), `heading` (`& 0x70`), `count` (`& 0x0F`) |

`ENTITY_ORDER` quedó en `Player.orderPending(at)` (bit 7). `Ball.kickClass` recibe un `Joystick`, también con los bits del humano.

Los comentarios de `Ai` y `Chaser` que llamaban lateral a `0xCB` dicen ahora tiro libre: `awardFreeKick` escribe 203 (`0xCB`) en `MATCH_STATE` en la fuente anotada.

`OopFuzz` (`ballState`): el estado de cada jugador puede ser también `0x40-0x7F`, para que se vea un `isMarker` con `>= 0x40`.

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` | PASS, igual que la primera pasada (8.513 cuadros sueltos) |
| `OopFuzz`, 20.000 por JVM, semilla 11 | 0 diferencias en los mismos 12 modos; `-Drestart=true` 1 (corrida 10506, salto fuera de la tabla), igual con HEAD |
| Mutantes | `isMarker >= 0x40`: 17.386 (antes no se veía); `QuickTurn.isActive >= 0x40`: 3.731; `isLeft > 0x80`: 1.360; `isHuman` sin el bit 6: 574; `sameTeam` con `0x40`: 11.835; `isUncontrolled` sin el bit 6: 835 |

Neto de la pasada: **−2 líneas** (197 agregadas, 199 borradas); 80 `code.at` sueltos menos, 8 nuevos dentro de los accesores.

## Tercera pasada: rumbos

`Direction` no quedó como `record`: de unos 70 usos, casi todos son aritmética (ángulos `wanted - direction & 0x70`, filas de tablas `direction >> 3`, máscaras `0x78`/`0x38`, sumas de giros) y un tipo obligaba a `.code()` en cada uno, más líneas sin más claridad. Lo que sí era un valor con nombre son constantes en `Entity`: `RIGHT` (`0x20`), `LEFT` (`0x60`) y `HALF_TURN` (`0x40`, la vuelta que estaba como `^ 0x40` en 11 lugares), usadas en `Chaser`, `Driver`, `Keeper`, `Ball`, `Player` y `Restart`. La consulta de `JOYSTICK_TO_DIRECTION` pasó de `Player` a `Entity.joystickDirection` y la reusa `Ball.kickClass`.

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` | PASS (8.513 cuadros sueltos) |
| `OopFuzz`, 20.000 por JVM, semilla 13 | 0 diferencias en los 12 modos (con esta semilla tampoco aparece la de `-Drestart=true`) |
| Mutantes | `LEFT = 0x70`: 89 (`-Dchaser=true`); `HALF_TURN = 0x60`: 65 (`-Dball=m18614.bin -Dfrom=9E36`) |

Neto: **+3 líneas** (30 agregadas, 27 borradas: las tres constantes con su comentario).

## Cuarta pasada: el poseedor y la X entera

Fecha: 2026-12-24.

| Dueño | Qué dice ahora | Qué reemplaza |
|---|---|---|
| `Ball` | `isHeldBy(at, entidad)`, `heldBy(at, entidad)`, `isLoose(at)`, `setLoose(at)`; `owner(at, marca)` para las dos marcas sin poseedor que no son `0xFF` (`0xC0` recién pateada, `0x81` muerta por una falta) | `ball.owner() == index`, `owner != turn`, `(BALL_OWNER + 1 & 0xFF) == b`, `heldBy(int)`, y los 6 `game.cells.get(Emlyn.BALL_OWNER)` de `Ai`, `Chaser` y `Player` |
| `Match` | `inTurn(at)`: el `Player` de `ROUND_ROBIN_ENTITY` | `int turn = entityInTurn()` en 5 sitios |
| `Entity` | `x(at, atHigh)` y `x(at, atHigh, x)`: la X entera, cada mitad en su instrucción | 9 pares `xLow()`/`xHigh()` de `Ball`, `Camera`, `Match` y `Player` |
| `Player` | `possess(cooldown)` | `possess(taker, cooldown)`: `taker` era siempre `this` |

Antes y después (`Restart.throwIn`):

```java
// antes
code.at(0xC9F9);
int turn = game.match.entityInTurn();
code.at(0xC9FD);
if (game.ball.owner() != turn) {
// después
if (!game.ball.isHeldBy(0xC9FD, game.match.inTurn(0xC9F9))) {
```

Las lecturas y escrituras quedan en la misma instrucción. `inTurn` sigue leyendo la celda: no se reemplazó por el jugador que recibe la conducta.

| commit | qué | neto | mutante detectado por `oop-vtanda.sh` |
|---|---|---|---|
| `ef2a4cb` | el poseedor | -15 | `isHeldBy` con `index() + 1`: cuadro 8894; `inTurn` con el lugar siguiente: cuadro 10696 |
| `15dd6b8` | la X entera | -13 | `x()` con `xHigh() << 7`: cuadro 8000; la escritura con `x >> 9`: cuadro 9274 |
| `714882c` | `possess` sin `taker` | 0 | `ownerKeeps` llama a `possess` sobre `this`: cuadro 13310 |

Los tres: `oop-vtanda.sh` PASS (cuadro 71451, `EMULATED 0`, 8.513 cuadros sueltos, 29.560.122 escrituras sin diferencias) y los 13 modos cortos (`batch6.sh <dir> 13 20`) iguales a `roles/short.base`. El código final, además: `batch6.sh` completo (13 modos, semillas 13 y 31) igual a `v-g4.log`. El mutante que hizo ver que `taker` sobraba (`heldBy(0xAF9B, this)`) pasaba la grabación: era equivalente.

Lo que quedó como entero, y por qué:

- **`Position` no se hizo.** Cada coordenada es una instrucción con su marca (`LD HL,(POSITION_B)`, después `LD A,(POSITION_B + 2)`), el orden cambia de un sitio a otro y casi todos leen una sola. X e Y juntas se usan en 2 sitios (`Player.foul` y `Player.push`), y ahí el `record` no tendría ningún método: sumaba unas 7 líneas para sacar 6. Vuelve a tener sentido cuando el acceso mueva el reloj y `geometry.b(entidad)` reemplace a `copyB`.
- **Distancia y diferencia de X por mitades** (`distanceHigh`/`distanceLow` en 8 sitios, `deltaXHigh`/`deltaXLow` en 2). La pregunta se repite ("está a menos de N"), pero entre las dos lecturas hay una salida con dirección propia (`$D7CB` y `$D7D2` en `Keeper`), así que un `distance(at) < N` necesita saber qué mitad falló para cobrar el salto. Sale con las marcas.
- **`ball.owner()` como número, 5 usos fuera de `Ball`**: va al registro `A` de `entityIndexToIY` (`Ai`, `Player`), se copia a `CHOSEN_ENTITY` (`Ai`), se compara con `SCRATCH_ENTITY` (`Player.contestBall`) o se lee antes que el turno (`Chaser.play`, el orden inverso al de `isHeldBy`).
- **`Keeper.holdOrDeflect`** arma el jugador desde `SCRATCH_ENTITY` (`game.player(ENTITIES + me)`): la celda se sigue leyendo en `$BC32`.
- **Índices de `Ai`** (`mark(marker, marked)`, `tryNearest(entity, index)`, `tryAhead(index)`, `passTo(chaser, target)`): terminan en una celda (`CHOSEN_ENTITY`, `MARKED_ENTITY_OPERAND`) o en `A` para una rutina sin convertir.
- **Mitades sueltas que quedan** (17 usos fuera de `Entity`): copias intercaladas con una escritura (`Ball.out`, `Camera.target`, `Restart.placeBall`), cuentas de un byte (`Keeper.shiftForDive`, la mitad izquierda de `Player.stayOnPitch`) y `xHigh() != 0` como "mitad derecha" (2).
- No hay `justKicked()`: nadie pregunta por `0xC0`; los lectores solo miran el bit 7.

## Lo que falta

- Los rumbos siguen como enteros (ver la tercera pasada); otros giros con nombre posible (`0x20`/`0xE0` de `Keeper.deflect`, el ángulo `0x20` de `Player`) quedaron como están.
- `Squad`, `Competition`, `Menu` y `MenuText`: no se tocaron. Sus enteros son sobre todo contadores de bucle, caracteres y posiciones de pantalla; los candidatos a tipo (reglas del torneo, `cup & 4`, `OPTION_INDIVIDUAL_SKILLS & 1`, números de equipo `0x0D`/`0x10`) piden leer antes qué significa cada bit.
