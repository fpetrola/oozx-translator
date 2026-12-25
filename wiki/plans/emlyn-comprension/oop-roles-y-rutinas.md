# Emlyn en objetos: el corte de roles y el reparto de las rutinas sin convertir

Fecha: 2026-12-23. Solo análisis: no se tocó código ni se corrió la JVM. Todo se leyó de la versión commiteada
(`git show HEAD`, 9c3a5f7) de `translator/src/annotated-oop/.../emulation/`, porque otro agente está editando esos
archivos. Los números de línea son de esa versión: al implementar hay que buscar por el texto, no por el número.

Sigue a `oop-modelo-destino.md` (pasos 1 a 4 y 10). **Comprobado** quiere decir leído en el código o contado con
una consulta. **Supongo** quiere decir que sale de razonar y no se probó. Los bytes de la tabla `$C778` se leyeron
de `~/detodo/spectrum/emlyn.sna`; supongo que es la misma versión del juego que la grabación (el `JP (HL)` de
`$C777` y las 13 direcciones coinciden con el código convertido).

## Resumen

- **El técnico es `Ai`**: decide si a un jugador le toca (`$C6F2`, sellos y nivel), reparte los roles (`$C614`) y
  pasa el mando. **La conducta de un rol** es un método que recibe al `Player` y termina el turno. **Lo que el
  jugador sabe hacer** (conducir, plantarse, devolver el mando) va a `Player`.
- **El arquero no es un rol ni una clase de jugador: es una identidad** (número 0). `Keeper` queda como un objeto
  sin estado con tres entradas: la atajada (la llama el partido, por identidad), el turno sin rol (rol 0: solo
  hace algo si el jugador es arquero) y el turno con la pelota (rol 10).
- **La tabla de roles** es un arreglo de 13 conductas en `Ai`, en el orden de `$C778`. `Role` elige la suya con
  `conductIn`. La marca no está en la tabla (lleva un dato: a quién marca), igual que en el Z80.
- Propongo **cambiar el orden de los commits**: primero las instancias persistentes (paso 2), después disolver
  `Driver` en `Player`, y recién ahí las salidas por llamada directa. Así cada sitio se toca una sola vez.
- **Rutinas sin convertir**: las clases del partido llaman a 50; 7 son dibujo o texto y no se convierten. Quedan
  **43 rutinas, 58 métodos con sus tramos, 2.982 líneas y 861 instrucciones**, en 8 tandas. 20 de las 43 tienen
  además llamadores sin convertir: esas necesitan un adaptador en `Emlyn.java` hasta que el llamador se convierta.
- **Las celdas de trabajo no dejan de existir con el paso 10.** Lo que desaparece de las clases son los
  registros (`A`, `IX`, `IY`, `HL`, los flags). Las lecturas de `POSITION_A/B`, `DISTANCE` y demás que hacen las
  conductas son instrucciones del propio rol y se quedan (113 accesos medidos).

---

# Parte A. Roles

## A.1 Método por método

Categorías: **técnico** (reparto, sellos de decisión, nivel, mando), **conducta** de un rol, **jugador** (algo que
sabe hacer cualquiera), **partido** (reglas), **reloj** (pegamento del reloj, sin lógica), **atajada**.

### `Ai` (31 métodos; comprobado)

| método | dirección | qué es | destino |
|---|---|---|---|
| `decides` | `$C6F2` | técnico: ¿le toca decidir? | `Ai.takeTurn(Player)`: devuelve si jugó el turno |
| `chaserDecides` | `$C70A` | técnico: nivel (copia `SKILL_TABLE` a los operandos y al período) | `Ai`, privado |
| `periodElapsed` | `$C744` | técnico: sellos (`DECISION_STAMPS`, `DECISION_PERIODS`) | `Ai`, privado, devuelve `boolean` |
| `dispatch` | `$C760` | despacho por rol | `Ai.dispatch(Player)` con la tabla |
| `conclude` | no tiene | intérprete de salidas | desaparece |
| `assignRoles` | `$C614` | técnico: reparto | `Ai` |
| `rival`, `markOrSupport`, `supportSlot` | `$C6C1` | técnico: reparto | `Ai`, privados |
| `chooseChaser`, `ownerChases`, `keepLeader`, `reelect`, `nearestFree`, `tryNearest` | `$D46B` | técnico: elegir al que va a la pelota | `Ai`, privados |
| `handOverControl` | `$D54C` | técnico: pasar el mando del equipo | `Ai`, privado |
| `mostAdvancedFreeTeammate`, `tryAhead` | `$D5AD` | técnico: elegir apoyos | `Ai`, privados |
| `formation` | `$C83B` | técnico: mandarlo a su puesto de la formación | `Ai.formation(Player)` |
| `mark`, `markInRestart`, `markTarget` | `$C794`, `$C7CE`, `$C7EE` | conducta del que marca | `Ai`, reciben `Player marker` |
| `support`, `supportInRestart`, `place`, `escape` | `$C843`, `$C861`, `$C885`, `$C893` | conducta de los apoyos (roles 2, 3 y 4) | `Ai`, reciben `Player supporter` |
| `square` | `$C9C5` | conducta del rol 3 | `Ai.supportSide(Player)` |
| `standStill` | `$C7B4` | jugador: destino = él mismo, y conduce | `Player.standStill()` |
| `targetSelf` | `$C7B4`, `$C885`, `$CC10` | jugador: `POSITION_B` = su posición | `Player.targetSelf(int at)` |
| `unfreeze` | `$C90A` | jugador: recupera el mando y conduce | `Player.unfreeze()` |
| `firePressed` | varias | jugador: joystick o disparo retenido | `Player.firePressed(int at)` |

### `Chaser` (37 métodos; comprobado)

| método | dirección | qué es | destino |
|---|---|---|---|
| `play` | `$CCC1` | conducta del rol 1 | `Chaser.play(Player)`: entrada 1 de la tabla |
| `restart`, `offer`, `freeSlotInEndZone`, `slotForThrowIn`, `nearAttackedGoal`, `slotOffset` | `$CCE4`-`$CDA0` | conducta del rol 1 en una reanudación | `Chaser`, privados |
| `chase`, `intercept`, `leadBySpeed`, `volley`, `slide`, `pressFire`, `jumpToHighBall` | `$CE1B`-`$CF18` | conducta sin la pelota | `Chaser`, privados |
| `holdHeading` | `$CE28` | jugador: joystick = su rumbo | se queda en `Chaser` (único que lo usa) |
| `steer(jumpAt, through)` | `$CEE1`, `$CEE4` | reloj | queda como pegamento; termina en `Player.steerMeasured` |
| `carry`, `decide`, `runAtGoal` (2), `attack`, `passTo`, `kickWhenFacing`, `forwardPass`, `choosePass` (2), `findRole`, `rivalInFront`, `headOn`, `pushAhead` (2), `sidestepOrPass`, `tryPasses` | `$CF39`-`$D132` | conducta con la pelota | `Chaser`, privados |
| `luck` | `$D164` | técnico: nivel (`SKILL_LUCK_LIMIT`) | `Ai.luck(Player)` (commit C8) |
| `kick`, `kickType`, `storeKickPower` | `$D29D`, `$D2A0`, `$D2E5` | jugador: patear (carga del disparo según el nivel) | se quedan en `Chaser`: nadie más los usa. Pasan a `Player` el día que otro rol patee así |

### `Keeper` (37 métodos; comprobado)

| método | dirección | qué es | destino |
|---|---|---|---|
| `tryToSave`, `tableRow`, `saveWithHands`, `holdOrDeflect`, `deflect`, `blockWithBody`, `rebound`, `slowBall`, `touchedBall`, `ballWithinReach`, `outOfReach` | `$BBD0`-`$BCAE` | atajada: reacción por cuadro, no es un turno | `Keeper.tryToSave(Player)`; la llama `Match.keeperTriesToSave` |
| `guardGoal` | `$D6E3` | conducta del rol 0 (sin rol) | `Keeper.guardGoal(Player)`: entrada 0 de la tabla |
| `landedFromJump`, `finishAction`, `stretchDive`, `ballInDispute`, `watchBall`, `ballComesToGoal`, `stance` (2), `keepPosition`, `reactOnFire`, `reactToBall`, `collectLowBall`, `dive`, `lowBall`, `shiftForDive`, `takePosition`, `ballCrosses`, `shrinkOffsetByDistance`, `atTarget` | `$D6E8`-`$D960` | conducta del arquero sin rol | `Keeper`, privados |
| `computerControlled` | `$D786` | técnico: nivel (`testSkillLimitedEntity`) | envoltorio; se va en la tanda 1 de la parte B |
| `endTurn` (2), `no` | no tienen | reloj | `endTurn(jumpAt)` pasa a `Match.endTurn(int from)`; los otros dos quedan privados |
| `holdBall`, `busyOrInTheAir` | `$D244` | conducta del rol 10 | `Keeper.holdBall(Player)`: entrada 10 de la tabla |

### `Restart` (25 métodos; comprobado)

| método | dirección | qué es | destino |
|---|---|---|---|
| `play(int)` | no tiene | despacho por dirección | desaparece (tabla) |
| `throwIn` | `$C9F9` | conducta del rol 5 | `Restart.throwIn(Player)`: entrada 5 |
| `toCorner`, `aimCorner` | `$CA80`, `$CAA6` | conductas de los roles 6 y 7 | entradas 6 y 7 |
| `placeBall`, `goalKick` | `$CBF3`, `$CC6C` | conductas de los roles 8 y 9 | entradas 8 y 9 |
| `freeKick`, `aimFreeKick` | `$CB58`, `$CBB2` | conducta del rol 11 | entrada 11 |
| `penalty`, `toPenaltySpot`, `chooseShot`, `nextPenaltyPhase` | `$D2EB`-`$D34F` | conducta del rol 12 | entrada 12 |
| `runToBall`, `atSpot`, `wait`, `aim`, `kick` | `$CA03`-`$CA57` | partes comunes del que saca | `Restart`, privados |
| `resumePlay` | `$CA60` | partido: la reanudación se ejecutó | `Restart.resumePlay(Player)` |
| `leaveArea`, `stepOut`, `walkOut`, `keepDistance`, `giveBack` | `$C911`-`$C9B8` | partido: lo que hace cualquiera que no saca | `Restart`, reciben `Player` |
| `human` | `$C93C` | jugador: lo maneja un humano | `Player.isHuman(int at)` |
| `takeOver` | `$C944` | jugador: la IA le saca el mando | `Player.freeze(int at)` |

### `Driver` (8 métodos; comprobado)

| método | dirección | qué es | destino |
|---|---|---|---|
| `drive(int entry)` | `$B4AF`, `$B4B2`, `$B4BB`, `$B521` | jugador: conducir al destino | cuatro métodos de `Player`: `steer()`, `steerFromA()`, `steerMeasured()`, `arrived()` |
| `onArrival`, `arrived`, `facing`, `stick`, `turn`, `gradualHeading` | `$B4E4`-`$B5D1` | jugador | `Player`, privados salvo `arrived` |
| `gradualChaser` | `$B5B3` | técnico: nivel (gira en arco desde el nivel 7) | `Ai.turnsInArc(Player, Role)` (commit C8) |

Dos observaciones comprobadas:

- `Ai` queda con dos conceptos: el técnico (unas 430 líneas) y las conductas sin pelota, marca y apoyos (unas
  300). Es lo que dice el plan aprobado. El corte limpio sería un archivo para marca y apoyos; no lo propongo
  ahora porque ninguna clase existente es su dueña y la regla pide una razón fuerte para un archivo nuevo.
- El nivel se lee en cuatro lugares: `Ai.chaserDecides`, `Chaser.luck`, `Chaser.kickType` (`$D2B5`) y
  `Driver.gradualChaser`. Los dos que son un método entero pasan a `Ai` (C8). El de `kickType` son cinco líneas
  en el medio de la patada y se queda.

## A.2 Qué es el arquero

Comprobado en el código:

| caso | quién lo elige | dónde | por qué cosa |
|---|---|---|---|
| **atajada** | `Match.keeperTriesToSave` (`$BBBC`) recorre de la 6 a la 0 y toma la primera entidad con número 0 | parte común de la tarea, en cada pasada, no en el turno | **identidad**. No mira rol ni mando |
| **rol libre (0)** | la tabla: la entrada 0 es `$D6E3` | `Keeper.guardGoal`; lo primero que hace es leer la identidad: si no es el arquero termina el turno | **rol y después identidad** |
| **rol 10** | lo pone la atajada al agarrar la pelota (`holdOrDeflect`, `$BC2E`), junto con `MATCH_STATE` | `Keeper.holdBall` | **rol**. No mira la identidad; mientras la acción dura salta a `$D6E3`, que sí la mira |
| **arquero manual** | `watchBall` (`$D786`): si el nivel no se le aplica (`testSkillLimitedEntity`) y `OPTION_AUTO_GOALIE` está apagada, va a `reactOnFire` | dentro del rol libre | identidad, más la opción y el equipo |
| saque de arco | el árbitro le da los roles 8 y 9 | `Restart.placeBall`, `goalKick` | rol. `placeBall` mira la identidad una vez: el arquero con una acción en curso salta a `$D6E3` |

Otros dos lugares miran al arquero sin pasar por `Keeper` (comprobado): `Driver.turn` no le aplica el giro de
golpe fuera de cámara (`$B60A`) y, para el rol 0, gira en arco si `KEEPER_STANCE` no es 0 (`$B5AB`).

**Conclusión.** El arquero es una identidad que cambia con la cámara, así que no puede ser subclase ni un campo
fijo del lugar. `Keeper` es un solo objeto sin estado propio (`game.keeper`) con tres entradas:

- `tryToSave(Player)`: no es una conducta de rol. La llama el partido.
- `guardGoal(Player)`: la conducta del rol 0. El filtro por identidad se queda adentro, donde el Z80 lo cobra.
- `holdBall(Player)`: la conducta del rol 10.

El arquero manual no necesita nada aparte: es una rama de `guardGoal`. `KEEPER_STANCE` (`$92A5`) es una sola
celda para los dos arqueros y la lee también la conducción; su dueño natural es `Keeper` (paso 8).

Una rareza para conservar (comprobado): antes del saque todos van a la formación con el rol que tengan; un
jugador de campo con rol 0 pasa por `Driver.turn`, que lee `KEEPER_STANCE` sin mirar la identidad.

## A.3 La interfaz de la conducta

### Decisiones

- **Firma**: `void play(Player player)`. Recibe al jugador del turno. No devuelve nada: toda conducta termina el
  turno por alguna de sus salidas (conducir, volver el juego, o nada).
- **Dónde vive**: interfaz `Conduct` anidada en `Entity`, al lado de `Role`. No es un archivo nuevo.
- **Quién la implementa**: nadie con `implements`. Las conductas son referencias a métodos de objetos que ya
  existen (`chaser::play`, `keeper::holdBall`, `restart::throwIn`, `this::supportAhead`).
- **Las conductas son objetos del juego, uno por juego, sin estado propio**: `game.chaser`, `game.keeper`,
  `game.restart`, `game.ai`. Guardan `game`, `code` y `geometry` para no escribir `player.game.code` en cada
  línea. Por eso la tabla no puede ser una constante estática de `Role`, que es un valor de un byte: la arma
  `Ai` y `Role` solo sabe elegir su entrada. Es el único desvío respecto del `state.conduct()` del plan.
- **La marca** (bit 7) no está en la tabla: lleva un dato (a quién marca) y el Z80 no lee la tabla para ella.
- **Estados fuera de la tabla** (13 a 127): el Z80 lee dos bytes de código después de la tabla y salta ahí. La
  propuesta cobra esas dos lecturas y el `JP (HL)` igual que hoy y falla con `game.untranslated(dirección)`,
  como hoy.
- **Las lecturas que el reloj cobra** (`$C773`, `$C775`) y el salto (`$C777`) se quedan en `dispatch`, con sus
  marcas. La tabla de Java no reemplaza la lectura de memoria: la acompaña.

Equivalencia con el `switch` por dirección de hoy (comprobado sobre `emlyn.sna`): las 13 palabras de `$C778`
son, en orden, `D6E3 CCC1 C841 C9C5 C9C0 C9F9 CA80 CAA6 CBF3 CC6C D244 CB58 D2EB`, y ninguna de las entradas 13
a 127 cae en una de esas 13 direcciones. Supongo que el fuzz no escribe `$C778-$C791`; si lo hiciera, la tabla
por estado y el `switch` por dirección darían distinto, y lo mostraría el propio fuzz.

### La tabla y el tipo (`Entity`)

```java
/** Lo que hace en su turno un jugador de la computadora segun su rol. Toda conducta termina el turno ($B42A). */
interface Conduct {
   void play(Player player);
}

record Role(int code) implements Cell {
   ...
   /** Su conducta en una tabla por estado como $C778; outside para un estado que no esta en la tabla. */
   Conduct conductIn(Conduct[] table, Conduct outside) {
      return code < table.length ? table[code] : outside;
   }
}
```

### La tabla y el despacho (`Ai`)

```java
private final Entity.Conduct[] conducts;

Ai(Emlyn game) {
   this.game = game;
   code = game.code;
   Keeper keeper = game.keeper;
   Restart restart = game.restart;
   conducts = new Entity.Conduct[] {keeper::guardGoal, game.chaser::play, this::supportAhead, this::supportSide, this::supportBehind, restart::throwIn,
         restart::toCorner, restart::aimCorner, restart::placeBall, restart::goalKick, keeper::holdBall, restart::freeKick, restart::penalty};
}

/** $C760: el jugador hace lo que manda su ENTITY_STATE: con el bit 7 marca a la entidad de los otros 7 bits; si no, la conducta de la tabla $C778. Un estado fuera de la tabla salta a cualquier lado: falla como el JP (HL) del juego. */
void dispatch(Player player) {
   code.enter(0xC760);
   code.at(0xC760);
   game.ball.asIX();
   Entity.Role state = player.role(0xC764);
   if (state.isMarker()) {
      code.at(0xC792);
      mark(player, state.marked());
      return;
   }
   int entry = state.entryIn(STATE_ROUTINES);
   code.at(0xC773);
   int low = game.mem(entry);
   code.at(0xC775);
   int routine = game.mem(entry + 1) << 8 | low;
   code.jump(0xC777, routine);
   state.conductIn(conducts, lost -> game.untranslated(routine)).play(player);
}

private void supportAhead(Player supporter) {
   code.at(0xC841);
   support(supporter, 0x23);
}

private void supportBehind(Player supporter) {
   code.jump(0xC9C2, 0xC843);
   support(supporter, 0xDD);
}
```

`supportSide` es el `square` de hoy con otro nombre. Con esto se van el `switch` de `dispatch`, `Restart.play` y
`Ai.conclude`.

### Una conducta completa: `Keeper.holdBall`

Parte del código real de hoy (`Keeper.java`, líneas 625 a 669). Las marcas no cambian de lugar ni de orden.

```java
/** $D244: arquero con la pelota: mientras dura la accion sigue como sin rol; en el suelo mira al campo rival, la retiene 100 ticks y saca largo (accion PUNT, 24 ciclos); al terminar se reanuda el juego. */
void holdBall(Player keeper) {
   code.enter(0xD244);
   code.at(0xD244);
   if (!code.branch(0xD249, keeper.action() == Action.PUNT)) {
      if (busyOrInTheAir(keeper)) {
         code.jump(0xD258, 0xD6E3);
         guardGoal(keeper);
         return;
      }
      code.at(0xD25B);
      if (!code.branch(0xD25F, match.timerStarted())) {
         code.at(0xD261);
         keeper.action(Action.RUN);
         Identity lastTouch = ball.lastTouch(0xD264);
         code.at(0xD267);
         game.camera.lead(lastTouch.code());
         code.at(0xD26A);
         match.startTimer();
      }
      code.at(0xD26D);
      int upfield = Entity.LEFT;
      if (code.branch(0xD273, !keeper.attacksLeft()))
         upfield = Entity.RIGHT;
      code.at(0xD277);
      geometry.direction(upfield);
      code.at(0xD27A);
      if (keeper.direction() != upfield) {
         keeper.arrived(0xD27D);
         return;
      }
      code.at(0xD282);
      if (!match.timerElapsed(100)) {
         keeper.arrived(0xD285);
         return;
      }
      code.at(0xD288);
      keeper.actionTimer(24);
      code.at(0xD28C);
      keeper.action(Action.PUNT);
   }
   code.at(0xD290);
   if (keeper.actionTimer() == 0) {
      game.restart.resumePlay(keeper, 0xD294);
      return;
   }
   code.at(0xD297);
   geometry.attackedGoalAsB();
   keeper.steer(0xD29A);
}
```

Qué cambió respecto de hoy: el método es `void`; las cuatro salidas (`$D6E3`, `$B521`, `$CA60`, `$B4AF`) son
llamadas y la dirección de destino ya no aparece; los accesos al jugador llevan `keeper.` delante.

Lo que **no** cambia todavía (comprobado): `geometry.attackedGoalAsB()` y el resto de las rutinas sin convertir
leen el registro `IY`, no el objeto. El parámetro `keeper` y el registro tienen que nombrar al mismo jugador; lo
garantiza el bucle principal (`loadTurnEntity`). Recién con la parte B el parámetro pasa a ser el único camino.

## A.4 Especificación para implementar los pasos 1 a 4

Ocho commits. Cada uno se verifica como siempre (`oop-vtanda.sh` PASS con cuadro 71451 y `EMULATED 0`; `OopFuzz`
en los 13 modos con semillas 13 y 31, 0 diferencias; un mutante) y se commitea solo. Ninguno mueve una marca
del reloj.

Orden distinto del plan, a propósito: paso 2, después la parte de `Driver` del paso 3, después el paso 1, el
resto del paso 3 y el paso 4. Motivo: las salidas por llamada directa necesitan un objeto sobre el que llamar
(`game.iy().steer(...)`), y ese objeto es el `Player` del paso 2 con la conducción del paso 3.

### C1. Instancias persistentes (paso 2)

`Emlyn`:

```java
private final Player[] players = java.util.stream.IntStream.range(0, 7).mapToObj(index -> new Player(this, ENTITIES + index)).toArray(Player[]::new);

/** El jugador de ese lugar de la tabla. Con la base fuera de los 7 lugares (la pelota, o un registro que el juego dejo en otro lado) es una vista por direccion. */
Player player(int base) {
   int index = base - ENTITIES;
   return index >= 0 && index < players.length ? players[index] : new Player(this, base);
}

Player ix() {
   return player(IX());
}

Player iy() {
   return player(IY());
}
```

- `players` se declara después de `code`, `ball` y `cells` (el constructor de `Player` lee `game.ball` y el de
  `Entity` lee `game.code`).
- Reemplazos (comprobado, 14 sitios): `Match` 131 `new Player(game, Emlyn.ENTITIES + index)` por
  `game.player(Emlyn.ENTITIES + index)`; `Match` 165 y 205 por `game.ix()` y `game.iy()`; `Player` 550, 628 y 801
  por `game.iy()`; `Ball` 133, 136 y 167 por `game.player(...)` con la misma base; `Emlyn` 25041 y 25060
  `new Entity(this, HL())` por `player(HL())`.
- Quedan para después los 7 `new` de `Chaser`, `Keeper` y `Driver`.
- El comentario de `Entity` deja de decir "No guarda estado".

Por qué no cambia nada (comprobado): `Entity` y `Player` no tienen campos fuera de `game`, `base`, `code` y
`ball`; todo el estado está en `Emlyn.cells` por dirección. Una instancia persistente y una vista con la misma
base hacen lo mismo. Medido: hoy hay 21 `new` de estas clases, no 22.

### C2. `Driver` se disuelve en `Player` (parte del paso 3)

- Los 8 métodos de `Driver` pasan a `Player` sin tocar el cuerpo (ya usan los accesores de `Entity` sin
  prefijo). `Player` gana el campo `private final Geometry geometry` (y `geometry` se declara en `Emlyn` antes
  de `players`). Se borra `Driver.java`.
- `drive(int entry)` se parte en cuatro, encadenados. Cada uno empieza con `code.enter` de su dirección; es
  inocuo cuando se llega desde el anterior porque el cursor ya está ahí (comprobado: `$B4AF` y `$B4B8` son
  `CALL` de 3 bytes y la vuelta deja el cursor en `$B4B2` y `$B4BB`).

```java
/** $B4AF: conduce hacia POSITION_B desde su posicion. */
void steer() {
   code.enter(0xB4AF);
   code.at(0xB4AF);
   geometry.copyA();
   steerFromA();
}

/** $B4B2: POSITION_A ya es su posicion. */
void steerFromA() {
   code.enter(0xB4B2);
   code.at(0xB4B2);
   int heading = direction();
   code.at(0xB4B5);
   geometry.workDirection(heading);
   code.at(0xB4B8);
   geometry.measureDirection();
   steerMeasured();
}

/** $B4BB: la direccion al destino ya esta medida. */
void steerMeasured() {
   code.enter(0xB4BB);
   ... el resto de drive, desde "if (code.branch(0xB4C0, ..." ...
}

/** $B521 */
void arrived() {
   code.enter(0xB521);
   ... el cuerpo de arrived de hoy ...
}
```

- `Emlyn.drive(int exit)` queda en este commit como el único traductor de dirección a método (se borra en C3):
  `0xB4AF` a `iy().steer()`, `0xB4B2` a `iy().steerFromA()`, `0xB4BB` a `iy().steerMeasured()`, `0xB521` a
  `iy().arrived()`; devuelve `0xB42A`, o la misma dirección si no es ninguna de las cuatro.
- `Emlyn` 6839: `new Driver(this).drive(0xB521)` pasa a `iy().arrived()`.

### C3. Salidas por llamada directa (paso 1)

Métodos nuevos, todos de una línea más la llamada:

| dónde | firma | cuerpo |
|---|---|---|
| `Match` | `void endTurn(int from)` | `code.jump(from, 0xB42A);` |
| `Player` | `void steer(int from)` | `code.jump(from, 0xB4AF); steer();` |
| `Player` | `void steerFromA(int from)` | `code.jump(from, 0xB4B2); steerFromA();` |
| `Player` | `void steerMeasured(int from)` | `code.jump(from, 0xB4BB); steerMeasured();` |
| `Player` | `void arrived(int from)` | `code.jump(from, 0xB521); arrived();` |
| `Restart` | `void resumePlay(int from)` | `code.jump(from, 0xCA60); resumePlay();` |

Reglas de reescritura en `Ai`, `Chaser`, `Keeper` y `Restart`:

| hoy | después |
|---|---|
| `int metodo(...)` que devuelve una salida | `void metodo(...)` |
| `return code.jump(X, 0xB42A);` | `game.match.endTurn(X); return;` |
| `return code.jump(X, 0xB4AF);` | `game.iy().steer(X); return;` |
| `return code.jump(X, 0xB4B2);` | `game.iy().steerFromA(X); return;` |
| `return code.jump(X, 0xB4BB);` | `game.iy().steerMeasured(X); return;` |
| `return code.jump(X, 0xB521);` | `game.iy().arrived(X); return;` |
| `return code.jump(X, 0xCA60);` | `game.restart.resumePlay(X); return;` |
| `return code.jump(X, 0xD6E3);` | `code.jump(X, 0xD6E3); guardGoal(); return;` en `Keeper`; en `Restart.placeBall`, `new Keeper(game, game.IY()).guardGoal()` |
| `return otro(...);` | `otro(...); return;` (sin `return` si es la última sentencia) |
| `Restart.kick`: `return 0xCA60;` | `resumePlay();` |
| `int exit = game.restart.keepDistance(at); if (exit != 0) return exit;` | `if (game.restart.keepDistance(at)) return;` |

`game.iy()` es el jugador que está en `IY` en el momento de la salida: es exactamente lo que hace hoy
`new Driver(game)`.

Cambios puntuales:

- `Restart.keepDistance` y `giveBack` devuelven `boolean`: `true` si terminó el turno o condujo, `false` si
  volvió al llamador (el `return 0` de hoy).
- `Restart.play(int)` devuelve `boolean` (si la dirección era suya) hasta C7. En `Ai.dispatch` el `switch`
  queda de sentencias, con `default -> { if (!game.restart.play(role)) game.untranslated(role); }` y
  `case 0xD6E3 -> new Keeper(game, game.IY()).guardGoal();`.
- `Ai.decides()` pasa a `boolean takeTurn()`: `true` si jugó el turno, `false` si todavía no le toca (`$C6AC`).
  `return code.jump(X, 0xC760);` pasa a `code.jump(X, 0xC760); dispatch(); return true;` (un privado
  `decide(int from)` para las 4 veces); la salida por `formation()` devuelve `true`. `periodElapsed` devuelve
  `boolean` y sus dos llamadores hacen `if (!periodElapsed(i)) return false; dispatch(); return true;`.
- Se borran `Ai.conclude` y `Emlyn.drive`.
- `Chaser.steer(jumpAt, through)` termina en `game.iy().steerMeasured(0xCEE4)`.
- `Keeper.endTurn(int jumpAt)` se borra (usa `match.endTurn`); `endTurn(jumpAt, through)` queda privado y
  `void`.

`Emlyn.java`, 9 sitios (comprobado; buscar por el texto):

| línea en HEAD | hoy | después |
|---|---|---|
| 6524-6530 | `int decision = ai.decides(); if (decision == 0xC760) break label1673; if (drive(decision) == 0xB42A) break label1853;` | `if (ai.takeTurn()) break label1853;` |
| 6604 | `ai.conclude(new Keeper(this, IY()).holdBall());` | `new Keeper(this, IY()).holdBall();` |
| 6748 | `drive(ai.support(A()));` | `ai.support(A());` |
| 6787 | `drive(ai.mark(A()));` | `ai.mark(A());` |
| 6815-6816 | `ai.markTarget(); break label1206;` | `ai.markTarget(); break label1853;` |
| 6819 | `drive(ai.place());` | `ai.place();` |
| 6826 | `drive(0xB4AF);` | `iy().steer();` |
| 6833 | `drive(0xB4B2);` | `iy().steerFromA();` |
| 6839 | `iy().arrived();` (de C2) | igual |

Sobre la línea 6524 (comprobado en la estructura del bucle): después de `break label1673` lo único que corre es
`ai.dispatch(); break label1853;`, así que llamar a `dispatch` desde adentro de `takeTurn` es lo mismo. El
`ai.dispatch()` de la línea 6584 se queda: llega también desde el camino del humano en una reanudación.

Sobre la línea 6815: hoy `markTarget` devuelve la salida `$B4AF`, el llamador la descarta y `label1206` hace
`drive(0xB4AF)`. Si `markTarget` pasa a conducir, hay que saltar a `label1853` para no conducir dos veces.

Costo esperado (supongo): este commit **agrega** entre 40 y 80 líneas, porque una salida en el medio de un
método pasa de `return code.jump(a, b);` a dos sentencias con llaves. Se van unas 25 (`conclude`, `drive`,
`play`, los `if (entry == ...)`). Hay 58 `return code.jump(` en las cuatro clases (medido).

### C4. `Chaser` recibe al `Player` (paso 3)

- `class Chaser` sin `extends Entity`; campos `game`, `code`, `geometry`; constructor `Chaser(Emlyn game)`.
  `Emlyn` gana `final Chaser chaser = new Chaser(this);`, declarado después de `geometry`.
- `play()` pasa a `void play(Player chaser)`. Todo método privado que use al jugador recibe `Player chaser`
  como primer parámetro. Todo miembro heredado de `Entity` que hoy se usa sin prefijo lleva `chaser.` delante
  (`get`, `set`, `index`, `identity`, `isKeeper`, `attacksLeft`, `action`, `actionTimer`, `height`, `role`,
  `joystick`, `fireHeld`, `control`, `frozen`, `direction`, `speed`, `y`, `xLow`, `xHigh`, `releaseJoystick`).
- Tipos y constantes anidados: `import com.fpetrola.z80.minizx.emulation.Entity.*;` para `Role`, `Action` e
  `Identity`; `LEFT`, `RIGHT` y `HALF_TURN` pasan a `Entity.LEFT`, etc.
- `game.iy().steer(X)` y las otras tres pasan a `chaser.steer(X)`.
- `Ai.dispatch`: `new Chaser(game).play()` pasa a `game.chaser.play(game.iy())`.

### C5. `Keeper` recibe al `Player` (paso 3)

- Lo mismo que C4 con `Player keeper`; campos `game`, `code`, `ball`, `match`, `geometry`. `Emlyn` gana
  `final Keeper keeper = new Keeper(this);`.
- Firmas públicas: `void tryToSave(Player keeper)`, `void guardGoal(Player keeper)`,
  `void holdBall(Player keeper)`.
- Llamadores: `Match.keeperTriesToSave` (`Player candidate = game.iy();` y `game.keeper.tryToSave(candidate)`),
  `Ai.dispatch`, `Restart.placeBall` y `Emlyn` 6604 (`keeper.holdBall(iy())`).
- **Excepción**: en `takePosition`, después de `$D8C8` (`entityIndexToIY` con la entidad en turno), las salidas
  siguen siendo `game.iy().steer(X)` y no `keeper.steer(X)`. Ver "El registro y el objeto" más abajo.

### C6. Las conductas de `Ai` y `Restart` reciben al `Player` (paso 3)

- `Ai`: `takeTurn(Player player)`, `dispatch(Player player)`, `mark(Player marker, int marked)`,
  `markTarget(Player marker)`, `support(Player supporter, int offset)`, `place(Player supporter)`,
  `formation(Player player)`, y sus privados. En ellos `game.iy()` pasa a ser el parámetro. **No se toca** de
  `assignRoles` para abajo: ahí `IY` e `IX` recorren la tabla y `game.iy()` es la entidad del momento.
- `Restart`: las siete conductas, `resumePlay`, `leaveArea`, `stepOut`, `walkOut`, `keepDistance` y `giveBack`
  reciben `Player`. Los `Entity taker = game.iy();` del principio de cada método se van (es el parámetro).
- Pasan a `Player`, con el cuerpo igual y `this` en lugar de `game.iy()`: `standStill()`, `targetSelf(int at)`,
  `unfreeze()`, `firePressed(int at)` (de `Ai`), `isHuman(int at)` (`Restart.human`) y `freeze(int at)`
  (`Restart.takeOver`).
- `Emlyn`: los sitios de C3 pasan `iy()`: `ai.takeTurn(iy())`, `ai.dispatch(iy())`, `ai.support(iy(), A())`,
  `ai.mark(iy(), A())`, `ai.markTarget(iy())`, `ai.place(iy())`.
- **Excepción**: en `Restart.freeKick`, después de `$CB79` (`entityIndexToIY` con la entidad en turno), las
  salidas y las llamadas a otros métodos reciben `game.iy()`; las lecturas siguen por la variable `taker`.

### C7. La tabla de roles (paso 4)

- `Entity`: la interfaz `Conduct` y `Role.conductIn`, como en A.3.
- `Ai`: el campo `conducts`, `dispatch` como en A.3, `supportAhead`, `supportBehind`, y `square` renombrado a
  `supportSide`. Se borra `Restart.play`; las siete conductas de `Restart` dejan de ser privadas.
- `Emlyn`: `ai` se declara después de `chaser`, `keeper` y `restart`.

### C8. El nivel con el técnico (puede esperar al paso 8)

- `Chaser.luck()` pasa a `Ai.luck(Player)`; `Player.gradualChaser(Role)` (el de `Driver`) pasa a
  `Ai.turnsInArc(Player, Role)`. Los cuerpos y las marcas no cambian.

### El registro y el objeto

Comprobado: en las conductas hay dos lugares donde `IY` cambia y no vuelve al jugador con el que se entró:
`Keeper.takePosition` (`$D8BF` pone la pelota y `$D8C8` la entidad en turno) y `Restart.freeKick` (`$CB6A` y
`$CB79`, igual). En `Ai.markTarget` cambia y se restaura (`$C7F0`-`$C7FA`).

En el juego la entidad en turno es el jugador de la conducta y no hay diferencia. Con el fuzz puede no serlo.
La regla para no cambiar nada: después de esos dos puntos, lo que hoy toma el jugador de `game.iy()` o de
`new Driver(game)` lo sigue tomando de `game.iy()`. Si el fuzz de `-Dslot=6` con `keeper` o `taker` da
diferencias en C5 o C6, el primer lugar para mirar es este.

Supongo, sin probarlo, que el fuzz mantiene `ROUND_ROBIN_ENTITY` igual al lugar de `IY`: si no, el código de hoy
ya leería de dos jugadores distintos en `takePosition`.

---

# Parte B. Las rutinas sin convertir que las clases llaman

## B.1 Conteo

Medido con un script sobre `Emlyn.java` de HEAD (definiciones de método con sus `pc(...)`, y las referencias
`game::nombre` y `game.nombre(` desde las otras clases):

| qué | cantidad |
|---|---|
| métodos de `Emlyn.java` | 696 |
| rutinas con `pc()` que llama alguna clase (menús incluidos) | 81, con 4.798 líneas propias |
| de esas, las que llaman las 12 clases del partido | 50, en 97 sitios |
| que no se convierten (dibujo, sprites, texto) | 7: `drawListColumn`, `clearMenuScreen`, `currentFixturePointer`, `drawFixtureLineAtPosition`, `printMatchTitle`, `prerenderSprites`, `selectEntitySpriteFrame` |
| **a convertir** | **43 rutinas en 90 sitios; con sus tramos, 58 métodos, 2.982 líneas, 861 instrucciones** |
| usos de los 8 envoltorios de `Geometry` (cada uno es un sitio de los 90) | 76: `copyA` 22, `copyB` 18, `measureDirection` 13, `measureDistance` 8, `measureDeltas` 6, `attackedGoalAsB` 6, `ownGoalAsB` 2, `fineDirection` 1 |
| rutinas de las 43 con llamadores sin convertir fuera del grupo | 20 |
| rutinas de las 43 que escriben código | 1: `testPassLaneBlocked` (`LANE_DIRECTION_OPERAND`, el operando de `$D662`) |
| que juegan con la pila | 1: `fineDirectionToTarget` (el tramo `stepSlopeClass` corta la escalera de `CALL` con un `POP`) |
| que usan `R` | 3: `pickRandomReceiverSlot`, `testRandomDelayElapsed`, `randomReboundDirection` |

La diferencia con las 5.097 líneas de `oop-modelo-destino.md` es de cómo se cuenta (ahí entran comentarios); el
número de rutinas, 81, coincide.

Aproximado (lo cuenta un script mirando la sentencia anterior y la siguiente a cada llamada): en 36 de los 90
sitios la clase carga un registro antes de llamar y en 33 lee un registro o un flag después.

## B.2 Inventario

"Otros" son los métodos sin convertir de `Emlyn.java`, fuera de las 43 y sus tramos, que también la llaman.
Líneas: propias y, entre paréntesis, con todo lo que llama. Todo comprobado leyendo el cuerpo, salvo lo marcado.

### Geometría y entidades

| rutina | líneas | quién la llama | entra | sale | otros |
|---|---|---|---|---|---|
| `$B2E0 copyEntityIYPosition` | 44 | `copyA` (22) | `IY` | `POSITION_A`; `A` = `TICKS` leído; conserva `HL`, `DE` | 4 |
| `$B2FE copyEntityIXPosition` | 44 | `copyB` (18) | `IX` | `POSITION_B`; igual | 4 |
| `$B31C positionDeltaAndQuadrant` | 94 | `measureDeltas` (6) | `POSITION_A`, `POSITION_B` | `DELTA_X`, `DELTA_Y`; `DIRECTION_TO_TARGET` = cuadrante 0 a 3 | 2 |
| `$B35B directionToTarget` | 158 (252) | `measureDirection` (13) | lo anterior y **el bit 4 de `WORK_DIRECTION`** | `DIRECTION_TO_TARGET` y `A` = una de 8 direcciones | 1 |
| `$B6C0 approximateDistance` | 67 | `measureDistance` (8) | `DELTA_X`, `DELTA_Y`, `MIN_DISTANCE` | `DISTANCE`; `MIN_DISTANCE` si mejora; carry = no mejora; rompe `HL`, `DE` | 3 |
| `$BDD3 fineDirectionToTarget` | 78 (405) | `fineDirection` (1) | `POSITION_A`, `POSITION_B` | `A` = una de 16 direcciones; `DELTA_*`, cuadrante | 0 |
| `$BE29 projectFromPositionA` | 18 (161) | `Player` 1 | `A` = pasos, `POSITION_A`, `DIRECTION_TO_TARGET` | `POSITION_B` | 0 |
| `$BE3B projectPositionBAlongHeading` | 7 (150) | `Ai` 1, `Chaser` 1, `Restart` 1 | `A` = pasos, `IX` (su rumbo), `POSITION_B` | `POSITION_B` adelantada | 0 |
| `$D403 loadOwnGoalPosition` | 15 (37) | `ownGoalAsB` (2) | `IY` (su lado) | `POSITION_B` = (39 o 573, 111) | 0 |
| `$D40B loadAttackedGoalPosition` | 14 (36) | `attackedGoalAsB` (6) | `IY` | igual, el otro arco | 1 |
| `$CCA2 compareWithPositionBX` | 20 | `Restart` 1 | `HL` = una X, `POSITION_B` | carry = `HL` es mayor o igual que la X de B; conserva `HL` | 1 |
| `$CC8E testBeyondSlantedLine` | 68 (88) | `Ai` 1, `Restart` 1 | `A` = margen, `POSITION_B` | carry; **`HL` = la X de la línea** (la lee `Restart.walkOut`) | 1 |
| `$BACE entityIndexToIY` | 27 | 7 sitios | `A` = índice | `IY` = `ENTITIES + (A & 7)`; rompe `A`, `HL` | 3 |
| `$BADC entityIndexToIX` | 27 | 11 sitios | `A` | `IX`; igual | 3 |

### Pruebas y cuentas de la IA

| rutina | líneas | quién la llama | entra | sale | otros |
|---|---|---|---|---|---|
| `$ADF0 classifyCameraZone` | 165 | `Ai` 2, `Chaser` 2, `Restart` 1 | `IY`; `CAMERA_X`, `MATCH_STATE`, `KICKOFF_SIDE` | `CAMERA_ZONE` (espejada por equipo), **`ATTACKING_SIDE` = el equipo de `IY`**, `SCRATCH_ENTITY` = su número; Z = su número es de esa zona | 1 |
| `$B641 loadFormationPosition` | 141 | `Ai` 1 | `IY`; `MATCH_STATE`, `KICKOFF_SIDE` | `POSITION_B` = su puesto | 3 |
| `$B69F testEntityOutsideCamera` | 65 (109) | `Driver` 1 | `IY`; `CAMERA_X`, `TICKS` | carry = fuera de cámara; **pisa `POSITION_A`** | 6 |
| `$BD9E classifyBallHeight` | 81 | `Chaser` 1 | `BALL_BOUNCE_PHASE`, `BALL_HEIGHT` | `A` = 0xFF baja, 1 media, 0 alta | 1 |
| `$D3EC testStoppedAtPositionB` | 44 (182) | `Chaser` 1, `Restart` 1 | `IY`, `POSITION_B` | Z = casi quieto y justo ahí; **deja `POSITION_A` = él** (los llamadores siguen en `$B4B2`) | 0 |
| `$D3E0 testAtRestartSpot` | 13 (195) | `Restart` 1 | `BALL_OUT_X/Y`, `IY` | `POSITION_B` = el punto; lo de arriba | 0 |
| `$D60A testSkillLimitedEntity` | 40 | `Ai` 1, `Keeper` 1 | `IY`; `OPTION_GAME_MODE`, `FIRST_TEAM_SIDE` | signo: negativo = se le aplica el nivel | 0 |
| `$D61F teamIndexFromFirstTeam` | 22 | `Ai` 2, `Chaser` 1 | `IY`; `FIRST_TEAM_SIDE`; `HL` | `A` = 0 o 1; Z = es del primer equipo; **`HL` + 1 si no** | 0 |
| `$D639 testPassLaneBlocked` | 107 (470) | `Chaser` 2 | `IX` = destinatario, `POSITION_A`, `LAST_TOUCH_IDENTITY` | Z = línea libre; **pisa `POSITION_B`** (queda el último rival medido), `MIN_DISTANCE`, `DISTANCE`; escribe el operando de `$D662` | 0 |
| `$D635 testReceiverSpotMarked` | 8 (478) | `Chaser` 1 | `POSITION_A` | lo mismo con `IX` = la pelota | 0 |
| `$D67A testInsideAreaOrArc` | 6 (239) | `Ai` 2, `Chaser` 1 | `IY` | carry = adentro; **`IX` = `IY`, `POSITION_B` = él**, `SCRATCH_VALUE` = 0xFF, `HL` = X de la línea | 0 |
| `$D67E testInsidePenaltyArea` | 5 (238) | `Restart` 1 | `IY` | igual con `SCRATCH_VALUE` = 0 | 1 |
| `$D11B directionToJoystickBits` | 30 | `Chaser` 2, `Driver` 2 | `A` = rumbo | `A` = bits de joystick | 0 |

### Patada y reanudación

| rutina | líneas | quién la llama | entra | sale | otros |
|---|---|---|---|---|---|
| `$CB08 aimKickAtPositionB` | 126 (598) | `Chaser` 1, `Restart` 1 | `POSITION_A`, `POSITION_B`, `IY` (su velocidad) | `COMPUTER_KICK_DIRECTION`, `COMPUTER_KICK_POWER` (1 a 28); `A` = potencia; pisa `DISTANCE`, `DELTA_*`, `MIN_DISTANCE` | 0 |
| `$CB05 aimKickAtLedTarget` | 12 (760) | `Chaser` 1 | `A` = pasos, `IX` = destinatario | lo mismo, con `POSITION_B` adelantada | 0 |
| `$CAF0 chooseRestartKick` | 34 (810) | `Restart` 2 | **`IX` = destinatario (lo dejó `$CDF9`)**, `POSITION_A`, `POSITION_B` | lo mismo, con 10 más de potencia | 0 |
| `$CFB3 addTenToKickPower` | 16 | `Chaser` 1, `Restart` 1 | `A` | `A` = `A` + 10, tope 28 | 0 |
| `$CDF9 aimAtHumanTeammateOrLeader` | 45 (116) | `Restart` 3 | `IY` (su equipo), `POSSESSION_LEADER` | `POSITION_B` = ese compañero; **`IX` = él** | 0 |
| `$CDCA pickRandomReceiverSlot` | 27 | `Chaser` 3 | `RECEIVER_SLOT`, `R` | `RECEIVER_SLOT` distinto del anterior | 1 |
| `$D3CD restartQuadrant` | 30 | `Restart` 2 | `LAST_TOUCH_IDENTITY`, `BALL_OUT_Y` | `A` y `DE` = 0 a 3 | 1 |
| `$D422 clampRestartKickDirection` | 21 (77) | `Restart` 1 | `A` = fila, `COMPUTER_KICK_DIRECTION` | la reemplaza si cae en el rango prohibido; carry | 0 |
| `$CAD5 testRestartKickReady` | 54 (239) | `Restart` 3 | `RESTART_KICK_READY` y lo de las dos de abajo | `RESTART_KICK_READY` = 1 cuando se decide; rompe `IX`, `B` | 0 |
| `$D6B8 testHumanFiresRestart` | 66 | `Keeper` 1 | `LAST_TOUCH_IDENTITY`, la tabla | Z = hay uno; **le borra `ENTITY_ORDER`**; `IX` = él | 0 |
| `$B6EF startTimer` | 21 | `Match` 1, `Restart` 1 | `TICKS` | `TIMER_START` = `TICKS` (0xFF si es 0) | 6 |
| `$B6FA testTimerElapsed` | 41 | `Match` 1, `Restart` 2 | `A` = ticks; `TIMER_START`, `TICKS` | carry y Z = pasaron (y borra `TIMER_START`); si no, `A` = los transcurridos (lo lee `Restart.penalty`) | 2 |

### Pelota y plantel

| rutina | líneas | quién la llama | entra | sale | otros |
|---|---|---|---|---|---|
| `$A802 carryBall` | 327 | `Ball` 1 | `IX` = el poseedor | X, Y, altura y fase de la pelota; usa una tabla sin nombre en `$A8BB` | 0 |
| `$A962 advanceBallRollFrame` | 26 | `Ball` 1 | `A` (lo conserva) | `BALL_ROLL_FRAME` | 0 |
| `$BBA8 randomReboundDirection` | 36 | `Ball` 1 | `BALL_DIRECTION`, `R` | `A` = dirección | 0 |
| `$BB79 drainPlayerEnergy` | 80 | `Player` 2 | `A` = identidad; `FIRST_TEAM_SIDE`, `ENERGY_DRAIN` | la energía de 16 bits de esa ficha, piso 0; escribe por puntero; conserva `A` | 1 |

## B.3 Nombres que no dicen lo que hace el código

| rutina | qué pasa | propuesta |
|---|---|---|
| `chooseRestartKick` | **miente**. No elige nada: apunta al destinatario adelantado según su velocidad (`IX`) y suma 10 de potencia. El INCIERTO de su comentario se resuelve leyendo | `aimPass` |
| `aimAtHumanTeammateOrLeader` | **miente en parte**. No prueba "humano": prueba el bit 7 de `ENTITY_CONTROL`, que también tiene el jugador activo de la computadora (0xC1). Y no "apunta": elige un destinatario y lo deja en `IX`. No excluye al que saca. INCIERTO si en el juego puede elegirse a sí mismo | `receiver` |
| `testHumanFiresRestart` | **miente**. No prueba humano (bit 7 de `ENTITY_CONTROL`), no mira el joystick sino la orden pendiente (`ENTITY_ORDER` con el bit 7 y sin dirección), la **consume**, y el arquero la usa fuera de una reanudación prestando `LAST_TOUCH_IDENTITY`. Su comentario dice que borra el joystick: borra la orden | `takeFireOrder` |
| `classifyCameraZone` | **incompleto**. Además fija `ATTACKING_SIDE` (lo lee después el reparto de roles) y contesta si el número del jugador pertenece a la zona | `inZone`, y la zona se lee aparte |
| `approximateDistance` | **incompleto**. Además lleva el mínimo (`MIN_DISTANCE`) y contesta si lo mejoró | `measureDistance` devuelve si mejora |
| `testReceiverSpotMarked` | **dudoso**. Prueba si hay un rival en la línea entre él (`POSITION_A`, que dejó `$D3EC`) y la pelota. INCIERTO: no corrió en la grabación | `laneBlocked(pelota)` |
| `testPassLaneBlocked` | bien, con una salvedad: "rival" es el equipo contrario al último que tocó, no al que pasa | `laneBlocked(destinatario)` |
| `testInsideAreaOrArc` | INCIERTO: su comentario dice que no corrió en la grabación. Los tres llamadores usan el carry como "está adentro" | se mantiene |
| `testBeyondSlantedLine` | INCIERTO el sentido del carry en cada fondo (lo dice su comentario). Salida oculta: `HL` | se mantiene |
| `testSkillLimitedEntity` | bien. `Keeper` la usa con otro sentido ("lo maneja la computadora"), que es el mismo dato | `levelApplies` |
| `directionToTarget` | bien, con una entrada oculta: el bit 4 de `WORK_DIRECTION` cambia los umbrales | parámetro explícito |
| `positionDeltaAndQuadrant` | bien, pero deja en `DIRECTION_TO_TARGET` un cuadrante, no una dirección | se mantiene |
| `loadFormationPosition` | bien. Su INCIERTO (`$92A6`) ya tiene nombre: `KICKOFF_SIDE`. Sigue sin entenderse el caso de los números 7 y 9 antes del saque | se mantiene |

Las otras 30 dicen lo que hacen.

## B.4 A qué objeto va cada una

| rutina | objeto | firma |
|---|---|---|
| `copyEntityIYPosition`, `copyEntityIXPosition` | `Geometry` | `void a(Entity entity)`, `void b(Entity entity)` (reemplazan a `copyA`, `copyB`) |
| `positionDeltaAndQuadrant` | `Geometry` | `void measureDeltas()` |
| `approximateDistance` | `Geometry` | `boolean measureDistance()`: si mejora el mínimo |
| `directionToTarget` | `Geometry` | `int measureDirection()` |
| `fineDirectionToTarget` y sus 8 tramos | `Geometry` | `int fineDirection()` |
| `projectFromPositionA`, `projectPositionBAlongHeading` | `Geometry` | `void projectFromA(int steps)`, `void lead(Entity mover, int steps)` |
| `loadOwnGoalPosition`, `loadAttackedGoalPosition` y sus 3 tramos | `Geometry` | `void ownGoalAsB(Player player)`, `void attackedGoalAsB(Player player)` |
| `compareWithPositionBX`, `testBeyondSlantedLine` | `Geometry` | privado, e `int goalLineX(int margin)` más `boolean beyondGoalLine(int margin)` |
| `entityIndexToIX`, `entityIndexToIY` | `Emlyn`, al lado de `player(base)` | `Player intoIX(int index)`, `Player intoIY(int index)` |
| `classifyCameraZone` | `Ai` | `boolean inZone(Player player)` |
| `loadFormationPosition` | `Ai` | `void formationPlace(Player player)` |
| `testSkillLimitedEntity` | `Ai` | `boolean levelApplies(Player player)` |
| `teamIndexFromFirstTeam` | `Player` | `boolean inFirstTeam()` |
| `testStoppedAtPositionB` | `Player` | `boolean stoppedAtTarget()` |
| `aimKickAtPositionB`, `aimKickAtLedTarget`, `addTenToKickPower` | `Player` | `int aimKick()`, `int aimKick(Entity target, int steps)`, `int harder(int power)` |
| `directionToJoystickBits` | `Entity.Joystick` | `static Joystick toward(Emlyn game, int direction)`, la inversa de `direction(game, at)` |
| `testEntityOutsideCamera` | `Camera` | `boolean hides(Entity entity)` |
| `classifyBallHeight` | `Ball` | `int heightClass()` |
| `carryBall`, `advanceBallRollFrame`, `randomReboundDirection` | `Ball` | `void follow(Player holder)`, `void rollFrame()`, `int reboundDirection()` |
| `drainPlayerEnergy` | `Squad` | `void drain(Entity.Identity identity)` |
| `startTimer`, `testTimerElapsed` | `Match` | `void startTimer()`, `int timerLeft(int ticks)`: 0 o menos si ya pasaron |
| `testHumanFiresRestart` | `Match` | `boolean takeFireOrder()` |
| `testRestartKickReady` y `testRandomDelayElapsed` | `Restart` | `boolean kickReady()` |
| `chooseRestartKick`, `aimAtHumanTeammateOrLeader` | `Restart` | `void aimPass(Player taker, Entity receiver)`, `Entity receiver(Player taker)` |
| `restartQuadrant`, `clampRestartKickDirection` y su tramo | `Restart` | `int quadrant()`, `void keepKickInside(int row)` |
| `testAtRestartSpot` | `Restart` | `boolean atSpot(Player taker)` (ya existe el envoltorio) |
| `testInsideAreaOrArc`, `testInsidePenaltyArea`, `testInsideBox` | `Restart` | `boolean insideArea(Player player, boolean withArc)` |
| `testPassLaneBlocked`, `testReceiverSpotMarked` | `Chaser` | `boolean laneBlocked(Entity target)` |
| `pickRandomReceiverSlot` | `Chaser` | `void nextSlot()` |

Dos cosas del código de hoy que hay que saber antes de mover (comprobado):

- `ENERGIES` (`$7FB4`), `SECOND_ENERGIES` y `FULL_ENERGY` están declaradas dos veces, en `Squad` y en `Match`.
  El dueño es `Squad`. Conviene arreglarlo cuando se mueva `drainPlayerEnergy`.
- `Restart.stepOut` lee el carry que dejó una prueba de área hecha por **otro método** (`Ai.markInRestart`,
  `Chaser.restart`) y `walkOut` lee el `HL` que dejó esa misma prueba. Con `insideArea` convertida, `stepOut`
  recibe el `boolean` y la X.

## B.5 Tandas

Regla que ordena todo (comprobado en cómo están hechas las conversiones anteriores): una rutina convertida que
todavía tiene llamadores sin convertir deja en `Emlyn.java` un adaptador de dos o tres líneas, que llama al
objeto y repone el registro o el flag con la misma operación del Z80 (`alu`). Es pegamento y no una segunda
implementación; se va cuando el llamador se convierte. Por eso van primero las hojas y las que no tienen
llamadores de afuera.

| tanda | qué | métodos, líneas, instrucciones | sitios en las clases | llamadores de afuera, que piden adaptador |
|---|---|---|---|---|
| 1 | preguntas sueltas: `teamIndexFromFirstTeam`, `testSkillLimitedEntity`, `directionToJoystickBits`, `addTenToKickPower`, `pickRandomReceiverSlot`, `classifyBallHeight`, `restartQuadrant`, `clampRestartKickDirection` | 9, 323, 98 | 18 | 3 |
| 2 | temporizador y disparo de la reanudación: `startTimer`, `testTimerElapsed`, `testRandomDelayElapsed`, `testHumanFiresRestart`, `testRestartKickReady` | 5, 239, 68 | 9 | 8 |
| 3 | posiciones y entidades por índice: las dos copias, los dos arcos, `entityIndexToIX/IY` | 9, 193, 64 | 18 directos y 48 por `Geometry` | 15 |
| 4 | medidas: `positionDeltaAndQuadrant`, `approximateDistance`, `directionToTarget`, `compareWithPositionBX`, `testBeyondSlantedLine` | 5, 407, 133 | 3 directos y 27 por `Geometry` | 8 |
| 5 | pruebas de lugar: `testStoppedAtPositionB`, `testAtRestartSpot`, las dos de área, `testEntityOutsideCamera`, `classifyCameraZone`, `loadFormationPosition` | 8, 540, 166 | 14 | 11 |
| 6 | puntería y pase: `aimKickAtPositionB`, `aimKickAtLedTarget`, `chooseRestartKick`, `aimAtHumanTeammateOrLeader`, `testPassLaneBlocked`, `testReceiverSpotMarked` | 6, 332, 85 | 11 | 0 |
| 7 | proyección y dirección fina: `projectPositionB` y sus dos entradas, `fineDirectionToTarget` y sus tramos | 12, 479, 98 | 4 directos y 1 por `Geometry` | 0 |
| 8 | pelota y plantel: `carryBall`, `advanceBallRollFrame`, `randomReboundDirection`, `drainPlayerEnergy` | 4, 469, 149 | 5 | 1 |

Suma: 58 métodos, 2.982 líneas, 861 instrucciones.

Por qué este orden:

- **1 y 2** son baratas y sacan flags de las conductas sin tocar la geometría.
- **3 y 4** son las que más limpian (son los 8 envoltorios de `Geometry`, que las clases usan 76 veces) y las
  que más adaptadores piden.
  Van antes de 5 y 6 porque esas las usan por dentro.
- **5 y 6** dejan de pasar por registros lo que hoy es más oscuro: el carry y el `HL` del área, el `IX` del
  destinatario, las celdas que una prueba pisa sin decirlo.
- **7** tiene el juego de pila y limpia poco (5 sitios). **8** es independiente del resto y es casi todo
  `carryBall`: puede ir en cualquier momento.

### Qué deja de hacer de parámetro en cada tanda

Las cantidades de registros son las aproximadas de B.1 (sentencia anterior y siguiente a cada llamada).

| tanda | registros que las clases dejan de cargar o leer | celdas |
|---|---|---|
| 1 | `A` de entrada en 6 sitios; `A`, `DE` o un flag de salida en 13; el `HL` + 1 de `chaserDecides` | ninguna |
| 2 | `A` de entrada en 3; flags de salida en 4; el `A` que lee `Restart.penalty` | `RANDOM_DELAY` queda adentro de `Restart` |
| 3 | `A` en los 18 `entityIndexTo...`; `IX` e `IY` como parámetro oculto de 48 usos: pasan a ser el argumento (`geometry.b(ball)`) | ninguna: `POSITION_A/B` se siguen escribiendo |
| 4 | el carry de `measureDistance`; `A` y `HL` de la línea de fondo (3 sitios) | `WORK_DIRECTION` deja de ser entrada oculta de `measureDirection`; `MIN_DISTANCE` queda explicado por lo que devuelve `measureDistance` |
| 5 | flags de salida en 7; el carry y el `HL` que hoy cruzan de un método a otro (`stepOut`, `walkOut`); el `IX` = `IY` oculto del área | `SCRATCH_VALUE` (cuál de las dos áreas) y `SCRATCH_ENTITY` (el número, en la zona) quedan adentro; el `POSITION_A` que dejan `testStoppedAtPositionB` y `testEntityOutsideCamera` queda dicho en el nombre |
| 6 | el `IX` que `$CDF9` le deja a `$CAF0`; `A` de entrada en 1; flags en 3 | `LANE_DIRECTION_OPERAND` queda adentro de `Chaser.laneBlocked`; el `POSITION_B` que pisa queda dicho |
| 7 | `A` de entrada en 4 | ninguna |
| 8 | `A` en 4, `IX` oculto en 1 | ninguna |

**Lo que no se gana con ninguna tanda** (comprobado contando accesos): las clases leen y escriben las celdas de
trabajo por los accesores de `Geometry` 113 veces (`direction` 26, `bY` 15, `bX` 12, `distanceLow` 10, `deltaY`
9, `aY` 8, `distanceHigh` 8, `workDirection` 8, `aX` 7 y otras 10). Cada una es una instrucción del rol
(`LD A,($9266)`), con su marca. No son parámetros de las rutinas: son el estado de trabajo de la conducta, y el
fuzz las pisa en el medio de una corrida. Para que `POSITION_A/B` sean valores de Java hace falta la decisión 5
de `oop-modelo-destino.md` (dejar de compararlas) **y** que el fuzz deje de pisarlas. El paso 10 no alcanza.

---

# Dudas para Fernando

1. **Orden de los commits.** Propongo paso 2, `Driver` a `Player`, paso 1, resto del paso 3, paso 4 (C1 a C7).
   Cambia el orden aprobado pero no el contenido.
2. **El paso 1 agrega líneas** (supongo entre 40 y 80): una salida en el medio de un método pasa de una
   sentencia a dos. Es el precio de sacar las 92 direcciones usadas como valor. ¿Se acepta?
3. **La tabla vive en `Ai`**, no en `Role`, porque las conductas son objetos del juego. `Role` solo elige su
   entrada.
4. **`Ai` queda con dos conceptos** (técnico, y marca y apoyos). Un archivo `Support` lo partiría limpio. No lo
   propongo ahora; ¿preferís el archivo?
5. **`Player` crece a unas 1.430 líneas** con la conducción de `Driver`, y más con la tanda 6 (`aimKick`). Es lo
   que dice el plan. Si molesta, la alternativa es dejar la conducción en su archivo, recibiendo al `Player`.
6. **Adaptadores.** 20 de las 43 rutinas tienen llamadores sin convertir. Propongo el adaptador en `Emlyn.java`
   con `alu`, como ya se hizo en `Menu` y `Match`. La alternativa es esperar a convertir a los llamadores, que
   deja para el final justo la geometría, que es lo que más limpia.
7. **Celdas de trabajo.** Las 113 lecturas quedan aunque se convierta todo. ¿Vale la pena decidir ahora si el
   fuzz deja de pisar `$9261-$9277`?
8. **Nombres.** ¿Se renombran las rutinas que mienten al convertirlas (tabla B.3), o antes en `Emlyn.java`?
9. **`drainPlayerEnergy` a `Squad`**, que es la clase de los menús. Es el dueño de las energías, pero es la
   primera vez que el partido la llama.
10. **Dos cosas que no pude comprobar sin correr nada**: que el fuzz no escribe la tabla `$C778`, y que mantiene
    `ROUND_ROBIN_ENTITY` igual al lugar de `IY`. Las dos las contesta el propio fuzz en C5, C6 y C7.

---

# Hecho: C1 a C7

Fecha: 2026-12-24. Código en `translator/src/annotated-oop`. C8 no se hizo.

| commit | qué | neto | mutante detectado (vtanda; fuzz de 4.000 corridas) |
|---|---|---|---|
| C1 `41b8b2c` | un `Player` por lugar, vista por dirección afuera | +7 | `player()` sin la vista: cuadro 8839; 2.879 difieren |
| C2 `cfaa9dc` | `Driver` se disuelve en `Player` | -1 | `steer()` saltea `$B4B2`: cuadro 8190; 1.880 |
| C3 `b304fec` | salidas por llamada directa | +119 | `intercept()` negado: cuadro 8839; 145 |
| C4 `33bef1d` | `Chaser` recibe al `Player` | +4 | recibe `ix()`: cuadro 8839; 947 |
| C5 `cacd433` | `Keeper` recibe al `Player` | +4 | la atajada recibe `ix()`: cuadro 9937; 13 |
| C6 `ba94aca` | conductas de `Ai` y `Restart` | -10 | `markTarget` conduce a `ix()`: cuadro 8829; 39 |
| C7 `35a4f0e` | la tabla de roles | -9 | roles 2 y 4 cambiados: cuadro 8828; 144 |

Neto: +114.

## Con qué se verificó

- **vtanda**, los siete: PASS, cuadro 71451, `EMULATED 0`, memoria y T-states iguales, 8.513 cuadros sueltos. Desde C2
  compara además las 29.560.122 escrituras en orden (0 cuadros distintos); C1 corrió con la versión anterior.
- **Fuzz**, siempre 0 diferencias y los "over 3M" de la base (`49635aa`):
  - C1: los 13 modos completos, semillas 13 y 31.
  - C2: los 13 modos completos, semilla 13. La semilla 31 se cortó.
  - C3 a C7: los 13 modos cortos (1.000 corridas, 250 en `-Ddraw`), semilla 13; ahí los "over 3M" se compararon entre
    las copias, no con la base. Completos con semilla 13: chaser, restart, keeper y taker en C3; chaser en C4;
    keeper en C5; support, restart y taker en C6.
  - Código final: los 13 modos completos, semillas 13 y 31.

## Mutantes que no se detectaron

- **`c5iy` y `c6iy`: equivalentes** (leído en el código). Cambian `game.iy()` por el parámetro después de `$D8C8` (`takePosition`) y de
  `$CB79` (`freeKick`). Ahí `IY` se recarga desde `ROUND_ROBIN_ENTITY`, la misma celda de la que lo cargó el bucle, y
  esa celda solo cambia al terminar el turno. El fuzz la conserva a propósito cuando pisa el estado (`$92A7`). La
  excepción de A.4 se puede sacar.
- **`c3doble`: hueco de las pruebas.** Vuelve a `break label1206` después de `ai.markTarget()` en `Emlyn.java`: si se
  ejecutara conduciría dos veces. Medido con una copia instrumentada de C7: ni la grabación ni los 13 modos (2.857
  corridas, 714 en `-Ddraw`, semilla 13) pasan por ese sitio, ni por los de `keeper.holdBall`, `ai.support`, `ai.mark` y `ai.place`.
  Esos cinco cambios de `Emlyn.java` están verificados solo por lectura. No se probó que sean inalcanzables.

## Qué cambió respecto de la especificación

- **C3 agrega 119 líneas, no 40 a 80.** La cuenta miraba los 58 `return code.jump(`, pero también pasan a dos sentencias con
  llaves los `return otroMetodo(...)`. La conversión literal sumaba unas 220 en las cuatro clases.
- **Métodos privados que devuelven `boolean`** ("terminó el turno", como `keepDistance`): en `Chaser`, `intercept`,
  `forwardPass`, `sidestep`, `tryPasses`, `pushAhead` y otros; en `Keeper`, `watchBall` y los que llama. Con `false` el
  llamador toma la salida común. Las conductas siguen siendo `void`.
- `no(desde, hasta)` pasó de `Keeper` a `Z80Code`, porque ahora también lo usan `Chaser` y `Ai`. `Restart.atSpot` conduce si no llegó.
- En `Player`, dos nombres chocaban: el `steer` de la física es `obeyJoystick` y el `turn` de `Driver` es `turnToTarget`.
- Sin `import ...Entity.*`: `refresh-catalogue.sh` solo cambia la línea `package`, y el import seguiría apuntando al paquete original. Se escribe
  `Entity.Role`, como ya hacían `Ai` y `Restart`.
- La duda 10 queda contestada: el fuzz conserva `ROUND_ROBIN_ENTITY`, y C7 no dio diferencias con la tabla por estado.

## Qué queda

- C8: el nivel con el técnico (`Chaser.luck` y `Player.gradualChaser` a `Ai`).
- Sacar la excepción de `takePosition` y `freeKick`.
- Averiguar si los cinco sitios de `Emlyn.java` son alcanzables: si no, se borran; si lo son, falta un modo del fuzz.

---

# Hecho: tandas 1 a 3 de las rutinas

Fecha: 2026-12-24. Las 19 rutinas de las tandas 1, 2 y 3 son métodos; quedan 11 adaptadores en `Emlyn.java`.

| tanda | commit | neto | qué quedó |
|---|---|---|---|
| 1 | `987411f` | -242 | `Player.inFirstTeam`, `Player.harder`, `Ai.levelApplies`, `Joystick.toward`, `Ball.heightClass`, `Restart.nextSlot`, `Restart.quadrant`, `Restart.keepKickInside` |
| 2 | `347331d` | -158 | `Match.startTimer`, `Match.timerLeft`, `Match.takeFireOrder`, `Restart.checkKickReady`, `Restart.delayElapsed` |
| 3 | `eab9690` | -195 | `Geometry.copyA(call, entidad)`, `copyB`, `ownGoalAsB`, `attackedGoalAsB`; `Emlyn.asIX` y `asIY` con el cuerpo de `$BADC` y `$BACE` |

**Diferencias con la especificación**

- `nextSlot` va en `Restart` y no en `Chaser`: `RECEIVER_SLOT` es una celda de `Restart`.
- `copyA` y `copyB` conservan el nombre. Reciben también la dirección del `CALL`, y así cada llamada es una línea.
- `checkKickReady` no devuelve nada: los tres llamadores releen `RESTART_KICK_READY` más tarde, como el Z80.
- La tanda 1 deja de escribir el `HL` + 1 de `$D61F`: solo lo usaba `chaserDecides`.

**Dos salidas ocultas que B.2 no marca como necesarias**

- Los `PUSH` cuentan: la interrupción guarda `SP` en `$9251`. Sin el `PUSH DE` de `$B6FA`, `penal2` se cortaba en el cuadro 6099; r1 a r4 y la prueba aleatoria no lo veían. Por eso `Z80Code.push` y `pop`.
- `$B69F` compara el `A` que dejan `$B2E0` y `$B2FE` (el tick leído): el adaptador lo repone.

**Verificación.** Por tanda: r1, r2, r3 y penal2 PASS; `oop-vtanda` PASS (71451, 0 escrituras distintas); los 13 modos cortos iguales a `short.base`. Código final: los 13 modos completos con semillas 13 y 31, 0 diferencias.
Con una copia instrumentada, la prueba aleatoria pasa por todas las instrucciones convertidas menos los dos `INC H` de `$BAD7` y `$BAE5`, inalcanzables: la tabla de `$935B` no cruza de página.
Sin correr: la llamada de `$DE01` (`markFoulAtBall`) al adaptador de `entityIndexToIY`.

---

# Hecho: tandas 4 a 8 de las rutinas

Fecha: 2026-12-25. Quedan 10 adaptadores en `Emlyn.java` para lo que sigue con registros.

| tanda | commit | neto | qué quedó |
|---|---|---|---|
| 4 | `ea95f7f` | -286 | `Geometry.measureDeltas`, `measureDistance`, `measureDirection`, `reachesB`, `goalLineBeforeB` |
| 5 | `3aa68ea` | -397 | `Player.stoppedAtTarget`, `Restart.atSpot` e `insideArea`, `Camera.hides` y `zone`, `Ai.inZone` y `formationPlace` |
| 6 | `5973e95` | -244 | `Player.aimKick`, `aimHarder` y `aimAtGoal`, `Restart.receiver` y `aimPass`, `Chaser.laneBlocked` |
| 7 | `05f5db9` | -443 | `Geometry.fineDirection`, `projectFromA` y `lead` |
| 8 | `119e8c9` | -358 | `Ball.follow`, `rollFrame` y `reboundDirection`, `Squad.drain` y `restKeepers` |

**Diferencias con la especificación**

- `goalLineBeforeB` devuelve un `OptionalInt` (la línea, solo si B está más allá) en lugar del par `goalLineX` / `beyondGoalLine`:
  el `HL` que quedaba como salida oculta es ahora el valor. `insideArea` hace lo mismo.
- `laneBlocked(call, blanco)` es un solo método para `$D635` y `$D639`; `aimHarder` absorbe a `harder`; `atSpot` incluye `$D3E0`.
- `project` con rumbo `$60` también mueve Y hacia arriba: es así en el original y se conserva.

**Fallas encontradas y corregidas**

- `Camera.hides` no dejaba `DE` como `$B69F`: la tarea del plantel lee `E` en `$AD1D`. Lo corrigió `e1fc283`. Con `live.py` se revisaron
  después los registros que leen los llamadores de los 21 adaptadores: no falta otro.
- `Camera.zone` no daba la vuelta a los 8 bits en el contador ni a los 64K en la dirección (`d13731f`). Solo pasa con cámaras inventadas.

**Verificación.** Por tanda: r1, r2, r3 y penal2 PASS; `oop-vtanda` PASS (71451, 0 escrituras distintas); los 13 modos cortos iguales a `short.base`.
Los 13 modos completos con semillas 13 y 31: 0 diferencias. Los modos 1 a 9 de la semilla 13 corrieron antes del último arreglo de `Camera.zone`, que solo cambia direcciones
desde `$10000`, donde antes había una excepción. Con una copia instrumentada, entre la prueba aleatoria y las grabaciones se ejecuta todo lo convertido menos `$BB9E`
(la energía de un jugador se agota y queda en 0). El índice de energía del segundo equipo solo lo cuida r4: la prueba aleatoria no ve ese error.
