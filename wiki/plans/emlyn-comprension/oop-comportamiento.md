# Comportamiento en los tipos de valor

Nadie fuera de `Joystick`, `Role`, `Identity`, `Control`, `Match.State` y `QuickTurn` usa su byte. Lo que se hacía afuera
pasó al tipo:

| antes (afuera) | ahora |
|---|---|
| `joystickDirection(joystick.bits())` (Entity) con `code.at` antes | `joystick.direction(game, at)`: hace el `at` y lee `JOYSTICK_TO_DIRECTION` |
| `joystick.bits() \| 0x80` en `ENTITY_ORDER` | `joystick.asOrder()` |
| `held != joystick(...).bits()`, `directions() == 0` | `fireHeld(at).directionsOnly().equals(joystick(at))`, `directionsOnly().isIdle()` |
| `new Joystick(j.bits() \| entity.get(FIRE_HELD))` (Ai) | `joystick(at).or(fireHeld(at + 3))`; `fireHeld` pasó de `Player` a `Entity` |
| `holdFire(int)` | `holdFire(Joystick)` |
| `STATE_ROUTINES + 2 * role.code()` | `role.entryIn(STATE_ROUTINES)` |
| `State.restart(role)` con `PLAY.code \| role.code()` | `role.restart()`; `PLAY` es `Role.FREE.restart()` |
| `lastTouch.code() & 0x80` | `identity.teamBit()` |
| `game.wMem(addr, x.code())`, `set(field, x.code())`, `game.A(x.code())` | interfaz `Entity.Cell`: `x.store(game, addr)`, `set(field, x)`, `x.toA(game)`; `match.cameraLead(Identity)` |

El índice de período de `Ai.decides` pasó a ser un `Role` (el del marcador sale de `entityInTurn() + 5`). Las lecturas de
memoria conservan su `at` y su orden.

## Conteo

`grep -o "\.\(bits\|code\)()" *.java | wc -l` en `annotated-oop/.../emulation`: **25 antes, 0 después**. El único acceso
al byte que queda es el campo dentro de cada record y el `code()` de `Cell` (memoria y registro A).

## Pruebas

- `oop-vtanda.sh`: PASS. Cuadro 71451, `EMULATED 0`, memoria y T-states iguales en los 71.450 cuadros, 8.513 cuadros
  sueltos (los mismos).
- `OopFuzz`, 20.000 corridas por JVM, semilla 13, `-DemulateTurn=true`: 0 diferencias en los 12 modos: `-Droles`, `-Dball` solo y
  con `-Dfrom` 9E36 y A594, `-Dtask`, `-Dtask -Dslot=7`, `-Dslot=6` solo y con chaser, support, restart, keeper y taker
  (69, 89, 5, 114, 55 y 6 corridas "over 3M fetches"). Menús no se tocaron.
- Mutantes: 2.000 corridas cada uno.

  | mutante | modo | corridas que difieren |
  |---|---|---|
  | `asOrder` sin el `\| 0x80` | `-Dball -Dfrom=9E36` | 848 |
  | `or` devuelve `this` (ignora el disparo retenido) | `-Dslot=6 -Dsupport=true` | 3 |
- `live.py` no hizo falta: no cambió ninguna salida ni escritura.

Nota: los flags de `OopFuzz` que se leen con `Boolean.getBoolean` (`emulateTurn`, `chaser`, `support`, `restart`,
`keeper`, `taker`) necesitan `=true`; con `-Dchaser` solo corren como `-Dslot=6` sin rol.
