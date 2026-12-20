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
| `OopFuzz`, JVM nuevas de 20.000 (semilla 7, `-DemulateTurn`) | 0 diferencias en `-Dslot=6` con `-Dchaser`, `-Dsupport`, `-Dkeeper`, `-Dtaker` y solo, `-Dtask`, `-Dtask -Dslot=7`, `-Droles`, `-Dball` con `-Dfrom` A174, 9E36 y A594. `-Drestart`: 1 diferencia (corrida 8264, un estado que salta fuera de la tabla `$C778`), idéntica con la copia de HEAD |
| Mutantes (20.000 cada uno) | `isFire` con `>= 0x08`: 16.792; `hasFireBit` con `& 0x08`: 1.110; `isMarker` con `> 0x80`: 498; `Role.before` con `<=`: 921; `isCorner` sin `CORNER_AIM`: 339; `contested` con `& 0x40`: 121; `taker` con `& 0x07`: 2.656. `isMarker` con `>= 0x40` no se ve: el fuzz no pone estados `0x40-0x7F` |
| `live.py` | no hizo falta: ninguna salida cambió (los `code.jump`, `code.exit` y escrituras de registros son los mismos; solo cambian las condiciones que los eligen) |

`-Dstrict` no sirve en estos modos: con la copia de HEAD da las mismas diferencias (470 de 1.000 en `-Dball`, 11.736 de 20.000 en `-Drestart`), porque compara registros que la reescritura deja sueltos.

Neto: **−4 líneas** (254 agregadas, 258 borradas). Se fueron 75 `code.at` sueltos, que ahora están en los accesores.

## Lo que falta

- `Action` ya existía; `Direction` (rumbos `0x00-0x70` y la tabla `JOYSTICK_TO_DIRECTION`), la identidad (bit 7 = lado, `& 0x7F` = arquero), `ENTITY_CONTROL` (`0x80`/`0xC0`), `ENTITY_ORDER` y el paso al costado (`quickTurn`, bits `0x80`/`0x70`/`0x0F`) siguen como enteros.
- `Ball` (`kickClass(kicker, int controls)`, que también recibe los bits del humano), `Keeper` (fuera de `ballInDispute`), `Squad`, `Competition`, `Menu`, `Restart` (salvo las escrituras de estado) no se miraron.
- Comentarios de `Ai.supportInRestart` y `Chaser.restart` nombran `0xCB` como lateral; `abstracciones.md` dice tiro libre (y `0xC5` lateral). Los nombres de `Role` siguen a `abstracciones.md`.
