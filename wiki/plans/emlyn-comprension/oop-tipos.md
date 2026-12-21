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

## Lo que falta

- Los rumbos siguen como enteros (ver la tercera pasada); otros giros con nombre posible (`0x20`/`0xE0` de `Keeper.deflect`, el ángulo `0x20` de `Player`) quedaron como están.
- `Squad`, `Competition`, `Menu` y `MenuText`: no se tocaron. Sus enteros son sobre todo contadores de bucle, caracteres y posiciones de pantalla; los candidatos a tipo (reglas del torneo, `cup & 4`, `OPTION_INDIVIDUAL_SKILLS & 1`, números de equipo `0x0D`/`0x10`) piden leer antes qué significa cada bit.
