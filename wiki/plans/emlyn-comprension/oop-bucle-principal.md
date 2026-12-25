# Emlyn en objetos: el bucle principal y la interrupción en `Match`

Fecha: 2026-12-24. Paso 11 de `oop-modelo-destino.md`. Es una especificación: no cambia código.
Las direcciones son del Z80; los números de línea de `Emlyn.java` no sirven porque las tandas 1 a 3 lo
están cambiando. **(C)** = comprobado leyendo el código, el desensamblado o los conteos de
`nightly/runs/emlyn-comp/pcs/`. **(S)** = supuesto. No se corrió ninguna JVM.

## Resumen

- El esqueleto son tres métodos en `Match`: `play()` (el planificador de 8 tareas), `begin()` (la entrada)
  e `interrupt()` (la rutina de interrupción). `Emlyn.matchMainLoop()` y `matchInterruptHandler()` quedan
  como entradas de una línea, porque `OopFuzz` y `other-recordings.sh` las llaman por nombre (C).
- Cada tarea pasa a ser un método que vuelve cuando el Z80 hace `JP $94AA`. Las que ya son objetos
  (`contestBall`, `collisions`) se usan como están; las otras seis se sacan del cuerpo de `matchMainLoop`
  a un método de `Emlyn` cada una, sin reescribirlas.
- Parte 1 (este paso, 5 commits): neto estimado **-390 líneas**. Parte 2 (los cuerpos de las tareas que
  son lógica del juego): unas 5.300 líneas de registros, después de las tandas de rutinas.
- No hay clase nueva en la parte 1. La parte 2 trae una pregunta: dónde va el plantel del partido.

## 1. Qué hacen

### El bucle (`$93CB-$94DE`)

| dirección | qué hace | tipo | queda en |
|---|---|---|---|
| `$93BD`, `$93C1`, `$93C3` | el menú entra con A = 0 (nuevo) o 1 (seguir); saca su retorno a `$9249` y guarda su SP en `$924B` | máquina | `Emlyn` (`newMatchVector`, `resumeMatchVector`, `callMatchFromMenu`) |
| `$93CB-$9428` | `DI`, SP = 0, `PUSH AF`, guarda I e IY, vectores IM 2, borra la pantalla, atributos, marcador, escudos | máquina y dibujo | `Emlyn.enterMatch`, sin convertir |
| `$9429-$945E` | `QUIT_REQUESTED` = 0, las copias en pantalla en 0xFF, elige `ENERGY_DRAIN` por la duración del tiempo | juego | `Match.begin` |
| `$945F-$949B` | solo si A = 0: variables en 0 (`LDIR` de `$925C`), los 7 en el suelo, cámara 246, pelota suelta y al medio, duración, goles y marcador en 0 | juego | `Match.reset` |
| `$949C-$94A9` | nombres de los equipos, `ISR_PHASE` = 0, espera del árbitro = 10, `EI` | dibujo y juego | `Match.begin` (los nombres por `code.call`) |
| `$94AA-$94B2` | con `QUIT_REQUESTED` sale con E = 0xFF | juego | `Match.play` |
| `$94B3-$94DE` | tarea siguiente (`CURRENT_TASK` + 1, módulo 8); sin pausa corre solo si pasó su período (`$94DF`: último tick y período); `JP (HL)` por la tabla `$94EF` | juego | `Match.play`, `Match.due` |
| `$9534-$954E` | salida: `DI`, escudos, SP, I, IM 1 e IY del menú, `EI`, `JP (HL)` | máquina y dibujo | `Emlyn.leaveMatch`, sin convertir |

Las ocho tareas (C: tabla `$94EF` y períodos `$94DF` leídos de la imagen):

| # | entrada | período | qué es | tipo | dueño | hoy |
|---|---|---|---|---|---|---|
| 0 | `$AB5A` | 12 | orden de dibujo por profundidad | sprites | `Emlyn.drawOrderTask`, no se convierte | `$93CB_14` |
| 1 | `$AE63` | 3 | toma y disputa de la pelota | juego | `Match.contestBall` | hecho |
| 2 | `$B0E8` | 3 | órdenes del disparo sin pelota y cambio de jugador | juego | parte 2 | caso 6 y 4 trozos |
| 3 | `$C25E` | 12 | cartel de abajo | texto | `Emlyn.bannerTask`, no se convierte | `$93CB_8` |
| 4 | `$DE30` | 9 | marcador, reloj, teclas de la pausa | texto, teclado y reloj | `Emlyn.scoreboardTask`; el reloj, pregunta 3 | caso 3 y 2 trozos |
| 5 | `$ABBC` | 3 | qué jugador ocupa cada lugar de pantalla | juego | parte 2 | caso 9 y `$93CB_4` |
| 6 | `$B3C4` | siempre | el jugador en turno: fuera de juego le da un destino; en juego, arquero, árbitro, roles y su conducta | juego | parte 2; `Ai.takeTurn` y `Ai.dispatch` hechos | caso 5 y 6 trozos |
| 7 | `$BF2B` | 6 | choques y el paso del partido (`$B710`): público, saque del medio, fin del tiempo, gol | juego | `Match.collisions` hecho; el paso, parte 2 | `$93CB_1` |

Ninguna tarea lee un registro que deje el planificador: las ocho empiezan cargando lo suyo (C: primeras
instrucciones de cada entrada).

### La interrupción (`$963E-$9A41`, entra por `$FCFC`)

| dirección | qué hace | tipo | queda en |
|---|---|---|---|
| `$963E-$9649` | 6 `PUSH` y SP a `$9251` | máquina | `Emlyn.saveRegisters` |
| `$964A-$965B` | sin pausa, `TICKS` += 1 + bit 7 de `ISR_PHASE` | juego | `Match.interrupt`, `advanceTicks` |
| `$965C-$9666` | invierte `ISR_PHASE`; con el bit 7 nuevo toca la mitad que mueve | juego | `Match.physicsHalf` |
| `$9E2F-$9E35` | con pausa no se mueve nada | juego | `Match.interrupt` |
| `$9E36-$A65E` | pelota suelta, los 7 jugadores, esperas del cambio, pelota, cámara | juego | hecho: `moveEntities`, `Ball.physics`, `Camera.follow` |
| `$A65F-$A681`, `$9A42-$9AE2` | orden de dibujo, pre-render de 4 sprites, tecla T, marcas del cuadro siguiente | dibujo y teclado | hecho: `Screen.prepare`, `Match.readQuitKey` |
| `$9667-$99D5` | mitad que dibuja: pre-render, cancha, líneas, 8 sprites | dibujo | `Emlyn.drawHalf`, sin convertir (`Screen.clear` y `halfwayLine` ya están) |
| `$99D6-$99EA` | pasa los disparadores de sonido a los canales | sonido | `Emlyn.drawHalf` |
| `$99EB-$9A07` | Caps Shift: `PAUSE_STATE` 0 → 0x80 → 0x40 (pausa) → 0xC0 → 0 | teclado | `Emlyn.drawHalf` |
| `$9A08-$9A2B` | parpadeo del indicador y lectura de los dos mandos | dibujo y teclado | `Emlyn.drawHalf` |
| `$9A2C-$9A41` | sin pausa el sonido (`$954F`); puerto 0xFE en 0; 6 `POP`, `EI`, `RETI` | sonido y máquina | `Emlyn.finishMatchInterrupt` |

## 2. El código destino

### `Match`

```java
private static final int TASK_TIMING = 0x94DF;
private final Runnable[] tasks;
private boolean over;

Match(Emlyn game) {
   this.game = game;
   code = game.code;
   tasks = new Runnable[] {game::drawOrderTask, this::contestBall, game::ordersTask, game::bannerTask, game::scoreboardTask, game::rosterTask, game::turnTask,
         this::collisionsAndReferee};
}

/** $93CB: el partido, desde que el menu lo llama hasta que vuelve: una tarea por vuelta, en el orden de la tabla $94EF. La interrupcion mueve y dibuja mientras tanto. */
void play() {
   begin();
   while (!over) {
      code.enter(0x94AA);
      if (code.branch(0x94B0, game.cells.get(Emlyn.QUIT_REQUESTED) != 0)) {
         game.E(0xFF);
         leave();
      } else {
         int task = game.cells.get(Emlyn.CURRENT_TASK) + 1 & 7;
         game.cells.set(Emlyn.CURRENT_TASK, task);
         if (code.branch(0x94C4, paused()) || due(task)) {
            code.exit(0x94DE);
            tasks[task].run();
         }
      }
   }
}

/** $94C6: pasaron los ticks del periodo de la tarea desde su ultima corrida (TASK_TIMING: ultimo tick y periodo); si pasaron la anota. En pausa no se pregunta: corren todas. */
private boolean due(int task) {
   int last = TASK_TIMING + 2 * task, period = game.mem(last + 1);
   if (code.branch(0x94D0, (game.cells.get(Emlyn.TICKS) - game.mem(last) & 0xFF) < period))
      return false;
   code.at(0x94D5);
   game.wMem(last, game.mem(last) + period & 0xFF);
   return true;
}

/** $9534: vuelve al menu, que lee en E como termino: 0xFF con la tecla T, 1 dejado en pausa, 0 terminado, con los goles en BC. */
void leave() {
   game.leaveMatch();
   over = true;
}

boolean paused() {
   return game.cells.get(Emlyn.PAUSE_STATE) != 0;
}

private void collisionsAndReferee() {
   collisions();
   game.refereeTask();
}

/** $93CB: entra al partido. Con A = 0 es nuevo y todo vuelve a cero; si no, sigue el que se dejo en pausa. Desde el EI corre la interrupcion. */
void begin() {
   over = false;
   game.enterMatch();
   code.enter(0x9429);
   game.cells.set(Emlyn.QUIT_REQUESTED, 0);
   for (int shown = Emlyn.SCORE_SHOWN; shown <= Emlyn.SHOWN_PLAYER_IDENTITIES + 1; shown++)
      game.cells.set(shown, 0xFF);
   game.cells.set16(Emlyn.ENERGY_DRAIN, energyDrain());
   code.at(0x945B);
   boolean resumed = game.pop() >> 8 != 0;
   if (!code.branch(0x945D, resumed))
      reset();
   code.at(0x949C);
   code.call(game::drawTeamNames);
   game.cells.set(Emlyn.ISR_PHASE, 0);
   game.cells.set(Emlyn.OUT_RECHECK_COUNTDOWN, 10);
   code.at(0x94A9);
   game.ei();
}

/** $943E: lo que baja la energia: con las habilidades de cada uno, la palabra de ENERGY_DRAIN_TABLE que toca a la duracion del tiempo (tabla $94FF); si no, 0. */
private int energyDrain() {
   int entry = Emlyn.ENERGY_DRAIN_TABLE + 34;
   if (!code.branch(0x9445, game.cells.get(Emlyn.OPTION_INDIVIDUAL_SKILLS) == 0)) {
      int length = game.cells.get(Emlyn.OPTION_HALF_LENGTH), duration = Emlyn.ENERGY_DRAIN_TABLE;
      do
         entry -= 2;
      while (code.branch(0x9451, length < game.mem(--duration)));
   }
   return game.mem(entry) | game.mem(entry + 1) << 8;
}

/** $945F: partido nuevo: las variables ($925C-$93AB) en 0, los 7 en el suelo, la camara y la pelota al medio, sin goles. */
private void reset() {
   int phases = Emlyn.ENTITIES + Emlyn.ENTITY_JUMP_PHASE;
   code.at(0x9465);
   game.wMem(Emlyn.QUIT_REQUESTED, 0);
   spread(Emlyn.QUIT_REQUESTED, 0x14F, 0x9469);
   code.at(0x946E);
   game.wMem(phases, 20);
   spread(phases, 6, 0x9475);
   game.memoryLoaded();
   code.at(0x947A);
   game.camera.x(246);
   game.ball.setLoose(0x947F);
   code.at(0x9482);
   code.call(game::resetBallToCentre);
   game.cells.set(Emlyn.HALF_MINUTES, game.cells.get(Emlyn.OPTION_HALF_LENGTH));
   for (int player = 0; player < 22; player++) {
      code.at(0x9492);
      game.wMem(Emlyn.PLAYER_GOALS + player, 0);
      code.djnz(22 - player, 0x9494, 0x9492);
   }
   game.cells.set(Emlyn.SCORE, 0);
   game.cells.set(Emlyn.SCORE + 1, 0);
}

/** El LDIR de ldir: copia el byte de from en los length siguientes. */
private void spread(int from, int length, int ldir) {
   game.HL(from);
   game.DE(from + 1);
   game.BC(length);
   code.at(ldir);
   game.ldir(ldir);
}

/** $963E: la interrupcion del partido. Sin pausa avanzan los ticks; una vez mueve a los jugadores, la pelota y la camara y prepara el dibujo, la siguiente dibuja. */
void interrupt() {
   game.saveRegisters();
   code.enter(0x964A);
   if (!code.branch(0x964E, paused()))
      advanceTicks();
   if (physicsHalf()) {
      if (!code.branch(0x9E33, paused())) {
         code.at(0x9E33);
         moveEntities();
         game.ball.physics();
         game.camera.follow(game.ball);
      }
      game.screen.prepare(game.camera, this);
   } else
      game.drawHalf();
   game.finishMatchInterrupt();
}

/** $9650: TICKS sube 1 en la interrupcion que mueve y 2 en la que dibuja. */
private void advanceTicks() {
   int extra = game.cells.get(Emlyn.ISR_PHASE) >> 7;
   game.cells.set(Emlyn.TICKS, game.cells.get(Emlyn.TICKS) + 1 + extra & 0xFF);
}

/** $965C: invierte ISR_PHASE; con el bit 7 toca mover. */
private boolean physicsHalf() {
   int phase = ~game.cells.get(Emlyn.ISR_PHASE) & 0xFF;
   game.cells.set(Emlyn.ISR_PHASE, phase);
   boolean physics = code.branch(0x9664, phase >= 0x80);
   if (!physics)
      code.at(0x9664);
   return physics;
}
```

`for (Player p : players) p.physics()` ya existe: es el `for` de `Match.moveEntities` (C). No se toca.

### `Emlyn`

| método | qué queda |
|---|---|
| `matchMainLoop()` | `match.play();` y su comentario corregido (dice "3 partidos abandonados con T"; `cierre.md` lo corrigió) |
| `matchInterruptHandler()` | `match.interrupt();` |
| `enterMatch()` | `$93CB-$9428`: gana el `DI` de `$93CB` (hoy en `$93CB_33`) y pierde lo que sigue a `swapTeamBadges` |
| `saveRegisters()` | el `PUSH IX` del manejador más `saveRegistersAndTestPause` sin sus tres últimas instrucciones (`$964A`, `$964D`) |
| `drawHalf()` | la rama `else` de `matchInterruptHandler`, de `prerenderEntities2To0()` a `readBothPlayersControls()`, tal cual, con sus etiquetas |
| `finishMatchInterrupt()` | igual, más el `pc(39488, 2, 14)` del `RETI` al final |
| `drawOrderTask()`, `bannerTask()` | `$93CB_14` y `$93CB_8` con otro nombre; `drawOrderTask` pasa a `void` |
| `scoreboardTask()`, `ordersTask()`, `turnTask()`, `rosterTask()` | el cuerpo de su `case` en `matchMainLoop`: `continue` y `continue planner` pasan a `return`; el `default: leaveMatch(); return;` de la tarea 4 pasa a `match.leave(); return;` |
| `refereeTask()` | `refereeStep(); switch ($93CB_1()) { case 5 -> match.leave(); case 6 -> match.begin(); }` |
| se van | `$93CB_33`, `$93CB_37`, `testQuitRequested`, `selectNextTask`, `testTaskPeriodElapsed`, `stampTaskRun`, `loadTaskAddress`, `selectEnergyDrain`, `scanHalfLengthTable`, `storeEnergyDrain`, `resetMatchVariables`, `clearScore`, `startMatchInterrupts`, `saveRegistersAndTestPause`, `advanceTicks`, `toggleIsrPhase`, `beginPhysicsHalf`, las constantes `TASK_TIMING` y `TASK_ADDRESSES` |

Los trozos `$93CB_n` que quedan (1, 4, 5, 11, 12, 16, 18, 21, 24, 25, 32, 35, 42, 52) conservan el nombre
hasta que su tarea se convierta.

### Por qué un campo `over` y no otra cosa

La salida es un salto desde adentro de una tarea (`JP $9534` en `$DE51` y `$B93A`). Hoy `matchMainLoop`
hace `leaveMatch(); return;` y vuelve aunque `leaveMatch` no desenrolle: solo llama a `unwind` si el
retorno guardado es `$6E0E` (C). `OopFuzz` puede dejar otro valor en `$9249` (C: el modo `-Dkeeper` sortea
todo `$9240-$92E0`); si una de esas corridas llega a una salida (S), mirar `game.unwinding()` seguiría en el
bucle donde el original vuelve. Que las tareas devuelvan un `boolean` ensucia las ocho. El campo se escribe
en `leave` y en `begin` y se lee en `play`: tres sitios.

## 3. Entradas y salidas

| caso | Z80 | Java |
|---|---|---|
| empieza un partido | el menú hace `CALL $162C` en `$6E0B` con HL = `$7FF7`; A = 0 | `playMatch` → `newMatchVector` → `callMatchFromMenu` → `matchMainLoop` → `match.play()`. Los marcos del menú quedan debajo, igual que su pila en `$924B` (C) |
| sigue uno dejado | lo mismo con `$7FFA`; A = 1 saltea `reset` | `begin` con `resumed`. No corrió en ninguna grabación (C: `$93C1` sin cuenta) |
| pausa | Caps Shift en la mitad que dibuja; con `PAUSE_STATE` ≠ 0 no avanzan los ticks, no hay física ni sonido, y el planificador corre las 8 tareas en cada vuelta | dos lecturas de `paused()` en `interrupt`, la de `finishMatchInterrupt` y una por vuelta en `play`. Corrió en r1, r2 y r3 (C: `$9650` tiene menos cuentas que `$963E`) |
| entretiempo | `MATCH_STATE` 1 dentro de la tarea 7: salen, cambian de lado, `MATCH_STATE` 0 | no es una salida del bucle: queda en `refereeTask` |
| salir con T | la interrupción deja `QUIT_REQUESTED` (`$9A42`); `$94B0` sale con E = 0xFF | `play`: `game.E(0xFF); leave();`. Corrió en r3 y r4 (C) |
| penal y tiro libre | `MATCH_STATE` 0xCC y 0xCB, que pone el árbitro en la tarea 6 y ejecutan las conductas de `Restart` | no son salidas; el planificador no cambia |
| dejar en pausa | pausa, tecla B y pelota parada (`MATCH_STATE` ≥ 0xC1): `$DE4F` sale con E = 1 | `scoreboardTask` → `match.leave()`. No corrió nunca (C) |
| fin del partido | `$B926`: con el byte alto de `$9249` menor que 0x78, `$B934` sale con E = 0 y BC = `SCORE` | `refereeTask` → `match.leave()`. Corrió 2 veces en r4 (C) |
| otro partido sin menú | `$B92D`: `DI`, escudos, `JP $93CB` | `refereeTask` → `match.begin()`; al volver, `play` sigue en `$94AA`, que es donde cae el Z80. Desde el menú no se alcanza (sección 6); el fuzz puede |
| `LD SP` y vuelta al menú | `$6E0E`: `LD SP,$DC61`, anota el resultado, `JP $5F84` | `returnFromMatch` hace `unwind(28177, this::handleMatchResult)`: todos los marcos vuelven y `MiniZX.goOn` sigue desde un marco limpio. No quedan marcos muertos en esta copia (C por lectura; no medido: la nota de memoria es del `Emlyn` traducido, no de este) |
| la interrupción dentro del bucle | se acepta en cualquier instrucción con `EI` | corre dentro de `MiniZX.pc()`, es decir dentro de `code.at` o de un acceso a `Cells`. `Z80Code` ya lo soporta: `at` y `touch` reponen el cursor al volver y `Emlyn.pc` repone `driving` (C). Es lo que hoy pasa con `contestBall` |

Qué exige la interrupción del código nuevo: `QUIT_REQUESTED`, `PAUSE_STATE` y `TICKS` se leen una vez
por instrucción original, con `cells.get`, y no se guardan de una vuelta a otra.

**Las etiquetas `entry`.** En estos métodos hay una sola: `boolean entry = false;` al principio de
`matchInterruptHandler`, que nadie lee (C). Se borra. Las `labelNNNN:` de la interrupción quedan en
`drawHalf`, que no se convierte. `planner:` desaparece con el `switch`. Las de las tareas (`label757`,
`label758`, `clock:`, `order:`, `turn:`, `search:`) viajan con su método hasta la parte 2.

## 4. El reloj

`Z80Code` no cambia; solo se agregan costos, generados con `oop-costs.py 9429 94DE 964A 9664 9E2F 9E33`
(el último tramo se antepone a la región `0x9E36`).

| tramo | lo mueven los accesos | queda marcado |
|---|---|---|
| planificador | `QUIT_REQUESTED` `$94AA`, `CURRENT_TASK` `$94B3` y `$94B9`, `PAUSE_STATE` `$94C0`, `TICKS` `$94CA` | `branch` en `$94B0`, `$94C4`, `$94D0`; `at(0x94D5)` (escribe con `HL`); `exit(0x94DE)` |
| entrada | las 6 celdas de `$942B-$943B`, las dos opciones (`$9441`, `$9447`), `ENERGY_DRAIN` `$9457`, `HALF_MINUTES` `$9488`, `SCORE` `$9496` y `$9499`, `ISR_PHASE` `$94A1`, la espera `$94A6` | `branch` en `$9445`, `$9451`, `$945D`; `at` en `$945B` (`POP AF`), `$9465`, `$9469`, `$946E`, `$9475`, `$947A`, `$947F` (dentro de `setLoose`), `$9482`, `$9492`, `$949C`, `$94A9`; `djnz` en `$9494` |
| interrupción | `PAUSE_STATE` `$964A` y `$9E2F`, `ISR_PHASE` `$9650`, `$965C`, `$9660`, `TICKS` `$9654`, `$9659` | `branch` en `$964E`, `$9664`, `$9E33`; `at` en los dos saltos no tomados antes de pasar a otro método |

Tres cosas que el reloj no hace solo (C, leyendo `Z80Code`):

- Un `branch` no tomado no cobra nada: lo cobra el `at` siguiente. Si después viene código de registros o
  un `code.enter`, hace falta el `at` del salto (`$9664`, `$9E33`). Es el mismo giro de `moveEntities`.
- Después de `game.ldir` el reloj no conduce hasta el próximo `code.at`. Los dos `LDIR` van seguidos de uno.
- Las lecturas con `(HL)` de las tablas `$94DF`, `$94FF` y `$9510` no llevan marca: nadie más las escribe y
  el `at` siguiente cobra el camino. La escritura de `$94D5` sí, porque el lockstep de escrituras compara su PC.

## 5. Commits

Cada uno: `oop-vtanda.sh` (r4: cuadro 71451, `EMULATED 0`, escrituras iguales), `other-recordings.sh`
(r1, r2, r3, penal2), los modos de `batch6.sh` que se indican en corto (1.000 corridas, semilla 13) y un
mutante que las pruebas tienen que ver. Los netos son estimados.

| # | commit | neto | riesgo | qué lo atrapa |
|---|---|---|---|---|
| 1 | borrar el código muerto de la sección 6 | -55 | bajo | las cinco grabaciones; no hay mutante posible |
| 2 | `Match.begin`, `energyDrain`, `reset`, `spread`; `enterMatch` recortado; `$93CB_33` pasa a `match.begin()` en sus dos usos | -150 | medio: el A de la pila, el orden `LDIR` y `memoryLoaded`, el reloj después del `LDIR` | el primer cuadro de cada partido (r4 tiene 3; r1 y r2 arrancan en `$93CB`). La rama de seguir solo la corre el fuzz, modos 6 a 13: entra con A al azar (C). Mutante: `entry -= 2` por `entry -= 1` |
| 3 | `Match.interrupt`, `advanceTicks`, `physicsHalf`, `paused`; `saveRegisters`, `drawHalf` | -36 | medio: los dos saltos no tomados; 35.466 interrupciones pasan por acá | lockstep por instrucción desde la primera interrupción; fuzz modos 1 a 5 (entran por `matchInterruptHandler`). Mutante: `advanceTicks` sin `extra` |
| 4 | una tarea, un método: los seis métodos de `Emlyn`, `Match.leave` y `over`; `matchMainLoop` queda con el planificador de registros y un `switch` de una línea por tarea. Andamiaje de un commit: `boolean over()` en `Match` | +12 | medio: es mover 500 líneas a mano; el `case` que cae en el `default` (trozo 21 de la tarea 6) | las cinco grabaciones corren las 8 tareas; fuzz modos 6 a 13. Mutante: un `return` antes de `placeEntityAtFormationPosition()` |
| 5 | `Match.play`, `due`, la tabla `tasks`; se van los cinco trozos del planificador y el andamiaje | -160 | medio: las marcas; y la velocidad, es el bucle más caliente (2,58 M de vueltas en las cinco grabaciones, C) | lockstep por instrucción; fuzz modos 6 a 13. Mutante: `<=` en `due`. Medir el tiempo de `oop-vtanda.sh` antes y después |

Total de la parte 1: **-390**.

### Ramas que nada ejercita

| rama | dónde | cómo ejercitarla |
|---|---|---|
| `scoreboardTask` → `match.leave()` (`$DE4F`) | commit 4 | modo nuevo del fuzz con `-Dslot=4` y teclas al azar (`-Dkeys`); hoy `TASK_FROM` solo conoce los lugares 1, 6 y 7 |
| `refereeTask` → `match.begin()` (`$B92D`) y `match.leave()` con retorno al azar | commit 4 | `-Dslot=7` corre `$B710` en cada corrida, pero no se sabe si llega a `$B926`: medir con `-Dcoverage`. Si no llega, el mismo modo con `MATCH_STATE` 1 y `PLAYERS_ENTERED` en 0 |
| el alargue (`$B90D-$B924`), la tecla V (`$7DAD`), la falta por pausa más B (`$DDFA`) | no se tocan en la parte 1 | quedan para la parte 2 |

El cambio al fuzz es chico y está fuera del repo: que `TASK_FROM` y `TASK_TO` salgan de una propiedad
(`-DtaskRange=B710-BA48`). Antes de confiar en un modo nuevo, mirar con `-Dcoverage` que entra a las
direcciones de la tabla.

### Parte 2: los cuerpos de las tareas

No es parte de este paso y va después de las tandas 4 y 5 de `oop-roles-y-rutinas.md`, porque las tareas
llaman a las mismas rutinas de geometría (C: `copyEntityIYPosition`, `approximateDistance`,
`testEntityOutsideCamera`, `loadFormationPosition`, `startTimer`). Cada fila se hace con el método de
siempre, un commit por renglón. Líneas de hoy: medidas, con sus tramos. Neto: supuesto, a 1,1 líneas de
objeto por instrucción, como `Match.collisions`.

| orden | qué | Z80 | dueño y firma | líneas hoy, instrucciones | neto (S) | sin correr en las cinco |
|---|---|---|---|---|---|---|
| 1 | el turno: fuera de la cancha, espera, destino por estado, búsqueda del que decide, fin del turno | `$B3C4-$B4AE`, `$C41C-$C445`, `$C673-$C6F1`, `$B42A` | `void Match.turn()` | 565, 150 | -390 | — |
| 2 | el árbitro: roles viejos, pelota afuera, lateral, córner, saque de arco, falta, quién saca | `$C446-$C613` | `void Restart.judge()` | 771, 193 | -555 | `$C478-$C481`, `$C508-$C513`, `$C5DD`, `$C5F6-$C60E` y otras 4 sueltas |
| 3 | el festejo del goleador | `$D178-$D222` | `void Player.celebrate()` | 275, 66 | -200 | `$D1A2-$D1A4` |
| 4 | el paso del partido, en 4: público y tabla de estados; saque del medio; fin del tiempo; juego (tiempo cumplido y gol) | `$B710-$BA48` | `void Match.step()` con `kickOff()`, `halfEnd()`, `afterGoal()`, `inPlay()` | 1.345, 361 | -945 | `$B90D-$B931`, `$B980`, `$BAB8` |
| 5 | órdenes y cambio de jugador, en 2 | `$B0E8-$B3C3` | `void Player.obeyFire()`; el cambio en `Ai`, junto a `handOverControl` | 950, 210 | -715 | — |
| 6 | el plantel del partido, en 3: reciclado, refuerzo cerca del fondo, dónde aparece | `$ABBC-$AE62`, `$B3DF-$B428` | pregunta 2 | 1.136, 288 | -820 | `$AC56-$AC5A`, `$ACC4` |
| 7 | el reloj | `$7DD6-$7E12` | `void Match.clock()`, pregunta 3 | 250, 60 | -180 | — |

Con cada renglón desaparecen sus trozos `$93CB_n` y la entrada de `tasks` pasa de `game::` a `this::`.

## 6. Código muerto que se puede borrar antes

| qué | líneas | prueba |
|---|---|---|
| `boolean entry = false;` en `matchInterruptHandler` | 1 | no hay otra aparición de `entry` en el método (C) |
| 8 `if(unwinding()) { return; }` en `matchInterruptHandler` y el `if(!unwinding())` que envuelve al `pc` del `RETI` | 30 | `unwinding()` solo cambia con `unwind(...)`. En `Emlyn.java` hay cuatro: `returnFromMatch` (menú), `leaveMatch` (solo desde el bucle) y dos en `stepSlopeClass`. Ninguno está entre los 105 métodos que alcanza el manejador, y las clases no tienen ningún `unwind(` (C). `stepSlopeClass` solo se alcanza por `Geometry.fineDirection`, que usa nada más `Keeper.reactToBall`, en el turno; y `code.call` corta si el desenrollado se le escapa (C). Que la interrupción no entre con un desenrollado pendiente: (S), lo sostienen las 35.466 interrupciones que hoy pasan |
| 3 `if(unwinding()) { return false; }` en `$93CB_14` | 10 | la tarea 0 alcanza 10 métodos, todos propios, sin `unwind(` (C) |
| `if(!unwinding()) { ; }` en `newMatchVector`, `resumeMatchVector`, `callMatchFromMenu`, `interruptVectorJump` | 12 | el bloque está vacío (C). Hay otros 7 iguales en el archivo, fuera de estos métodos |
| dos comentarios repetidos dentro de los `case` 6 y 5 | 2 | — |

Lo que parece muerto y no se puede borrar:

- **`$B92D`, otro partido sin menú.** Desde el menú no se alcanza: `$9249` solo lo escribe `$93C5`; los
  vectores `$7FF7` y `$7FFA` solo se cargan en `$6E09` y `$6DE6`, los dos para el `CALL` de `$6E0B`, así que
  el retorno es `$6E0E` y `$6E` es menor que `$78` (C: búsqueda de los bytes en la imagen). Pero hay un
  tercer vector, `$7FFD`, que nadie en la imagen nombra (lo usaría un cargador), y el fuzz puede pisar `$9249`. Se
  queda, como `match.begin()`.
- **`default` del `switch` de tareas y `jump(HL())` en `$93CB_37` y `$93CB_1`.** Las tablas `$94EF` y la de
  estados son constantes (C para `$94EF`: una sola referencia, en `$94D7`). El primero se va solo en el commit
  5; el segundo, en la parte 2.
- Los `return` por `unwinding()` de `$93CB_5` y `$93CB_1` se van solos en el commit 4: con `over`, `play` no
  necesita mirar `unwinding()`.

`Dead.java` busca `matchMainLoop` y los `$93CB_n` por nombre: deja de servir después del commit 4. Conviene
correrlo una vez antes, sobre el archivo que dejen las tandas.

## 7. Preguntas para Fernando

1. **Alcance.** ¿El paso 11 es el esqueleto (parte 1, -390) o incluye los cuerpos de las tareas (parte 2,
   unas 5.300 líneas de registros)? Recomiendo la parte 1 ahora y la parte 2 después de las tandas 4 y 5,
   renglón por renglón.
2. **El plantel del partido** (qué jugador de los 22 ocupa cada lugar; `PLAYERS_ENTERED`, zonas, cuentas por
   equipo). Iría en `Match`, que hoy tiene `ROSTER_FROZEN` y `ENTRY_LAST_TICK`; no va ahí porque es otro
   concepto con estado propio y `Match` ya junta estado, reloj, turno, tareas y la preparación del menú.
   `Squad` es el plantel de los 8 equipos del menú, otra cosa. Clase `Roster`, la única nueva: aceptada por Fernando (2026-12-24).
3. **El reloj de la tarea 4.** La tarea es teclado y texto, salvo contar el segundo (`$7DD6-$7E12`).
   Recomiendo convertir solo eso a `Match.clock()` y dejar el resto en `Emlyn`.
4. **El gol al jugador se anota en el código del cartel** (`creditGoalToPlayer`, `incrementPlayerGoals`,
   tarea 3). Con la regla de no convertir texto queda sin convertir. Recomiendo dejarlo y anotarlo.
5. **Borrar los `unwinding()` muertos de `drawHalf`**, que es dibujo y no se convierte. Recomiendo que sí:
   son 30 líneas y la prueba es de lectura.

## Neto y qué se reusa

Parte 1: -390 líneas estimadas, sin clase nueva y sin cambios en `Z80Code` ni en `Cells`. Se reusan
`Match.moveEntities`, `contestBall`, `collisions`, `readQuitKey`; `Ball.physics` y `setLoose`;
`Camera.follow` y `x`; `Screen.prepare`; la tabla por índice de `Ai.dispatch` como forma de `tasks`; el
desenrollado de `returnFromMatch` para la vuelta al menú; y las entradas por nombre que usan las herramientas.

## Hecho: el esqueleto

Fecha: 2026-12-25. Los 5 commits de la parte 1, más un arreglo que hizo falta en el medio.

| commit | qué | neto | mutante, y qué lo detecta |
|---|---|---|---|
| `4ca66ae` | los `unwinding()` muertos | -47 | no hay mutante posible |
| `8221ea8` | `Match.begin`, `energyDrain`, `reset` | -144 | `entry -= 1`: r4 no lo ve; el fuzz del fin de tiempo sí (203 de 2.000) |
| `0b0de95` | `Match.interrupt`; `drawHalf` y `saveRegisters` en `Emlyn` | -34 | `advanceTicks` sin `extra`: r4, cuadro 8.003 |
| `c8cc432` | una tarea, un método; `Match.leave` y `over` | 0 | sin `placeEntityAtFormationPosition`: r4, cuadro 9.074 |
| `e1fc283` | arreglo: `Camera.hides` deja DE como el original | +1 | sin el arreglo, el fuzz del plantel: 258 de 2.000 |
| `4b0c436` | `Match.play`, `due` y la tabla de tareas | -149 | `<=` en `due`: r4, cuadro 7.998 |

Neto -373 (estimado: -390). Cada commit pasó r1, r2, r3, penal2, r4 y el fuzz corto sobre su `HEAD`. Al final, el fuzz completo
(`batch6.sh`, 13 modos con las semillas 13 y 31) sobre `d13731f`: 0 difieren. En una pasada anterior había encontrado
que `Camera.zone` se salía de la memoria con una cámara imposible; lo arregló `d13731f`.

**Diferencias con la especificación**

- "Ninguna tarea lee un registro que deje el planificador" vale para el original, pero no valía para el código: la
  tarea del plantel lee en `$AD1D` el E que deja `$B69F`, y al pasar esa rutina a `Camera` (`3aa68ea`) se había
  perdido. El planificador de registros lo tapaba, porque dejaba siempre E = 0xFA. Con los registros en 0 al entrar a
  cada tarea pasan r1, r2, r3, penal2 y r4: en las grabaciones no queda otra tarea que dependa de eso.
- `ENERGY_DRAIN_TABLE` y `TASK_TIMING` pasaron de `Emlyn` a `Match`, que es quien las usa.
- Los `unwinding()` del manejador eran 7, no 8.
- Al dejar el partido en pausa el menú recibe otro BC (el original deja ahí un resto del planificador). `$6E11` solo
  usa BC como marcador si E = 0, y ahí es igual.

**El fuzz tiene dos modos nuevos**, los dos con `-Dkeys=true`: `-Dslot=4` (tarea 4 en pausa) y `-Dslot=7 -DhalfEnd=true`
(fin de tiempo); además `-DtaskRange=desde-hasta`. Llegan a lo que nada corría: dejar el partido con pausa y B
(`$DE4F`), la falta con pausa y B (`$DE01-$DE2D`), saltear el reloj con V (`$7DAD`), el alargue (`$B90D-$B924`), el fin
del partido (`$B934`) y otro partido sin menú (`$B92D`). 5.000 corridas por modo con las semillas 13 y 31: 0 difieren.

**Marcos de Java.** En los tres partidos de r4 `begin` corre a 24, 23 y 23 marcos: no se acumulan.

**Tiempo.** r4 contra el Z80, dos corridas de cada uno sobre el mismo commit de partida: antes 95 y 81 s, después 107 y 97 s (CPU: 181 y 167 s contra
199 y 183 s, +10%).
