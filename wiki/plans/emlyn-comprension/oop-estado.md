# Paso 5, piloto: la cámara es dueña de su X y de su objetivo

Fecha: 2026-12-21. Sigue a `oop-reloj.md`. `Camera` guarda `CAMERA_X` ($924D) y `CAMERA_TARGET_X` ($924F) en campos Java
y escribe la memoria en la misma instrucción (write-through), porque todavía hay código sin convertir que lee esas celdas
(la IA, `$B7F4`, el dibujo).

## Cómo se eligió: escritores de cada celda

Por memoria: `acc.txt` de `AccessProfile` (`zonas4/em`, toda la grabación r4, `EMULATED 0`), escrituras por PC. Por código:
`grep` de la constante en todo annotated-oop.

| objeto | celda | escritores (PC: veces) | fuera de la clase |
|---|---|---|---|
| cámara | `CAMERA_X` $924D-E | `$A643`: 4.454 (`Camera.step`), `$947A`: 3 | `$947A` `resetMatchVariables` (Emlyn.java, inicio de partido) |
| cámara | `CAMERA_TARGET_X` $924F-50 | `$A5F8`, `$A606`, `$A609`, `$A615` (`Camera`), `$BA6B`: 7 | `$BA6B` `resetBallToCentre` (Emlyn.java) |
| cámara | `CAMERA_LEAD` $92A1 | `$A5C7`, `$A5DB` (`Camera`), `$9469`: 3, `$BA65`: 7, `$D267`: 2 | el `LDIR` que borra $925C-$93AB, `resetBallToCentre`, `Match.cameraLead` (Restart) |

La pelota (fila 7 de la tabla de entidades, 29 celdas) tiene 92 PCs escritores en la grabación, solo 16 en su física
(`$A174-$A593`); el resto son escrituras con `(IX+d)`/`(IY+d)` compartidas con los jugadores (`moveEntity`, los roles,
los reinicios) y el `LDIR` de `$9469`. Un jugador es lo mismo con otra fila. El reloj (`HALF_MINUTES`, $9282) está dentro de la zona
del `LDIR`; los goles (`PLAYER_GOALS`, $7F9E) no se midieron. La cámara es el que menos escritores externos tiene: X y objetivo, uno cada uno y con dirección fija. `CAMERA_LEAD`
queda afuera del piloto por el `LDIR`, que escribe una zona entera con un puntero.

Decisión: los dos escritores externos pasan por el objeto (`camera.x(246)` en `$947A`, `camera.target(246)` en `$BA6B`).
Así toda escritura de estas celdas en el juego actualiza el campo.

## Qué cambió

- Los campos `x` y `target` son privados. `x(int)` y `target(int)` escriben el campo y la memoria. `targetByte(i, v)` hace
  lo mismo para las escrituras de a un byte de `$A5F8`, `$A606` y `$A609`.
- Lecturas: las 6 lecturas de memoria del objeto ahora salen del campo (`x` en `$A5A8`, `$A612`, `$A61B`, `$A63E` y
  `$9A4D`; `target` en `$A618`). El `code.at` de cada una queda donde está y el valor se toma en el mismo punto que
  antes. **Esto importa.** Al principio pasé `int target = this.target` a después del `code.at(0xA61B)` siguiente
  (total, "no toca memoria") y el fuzz `-Dfrom=A594` dio diferencias: el cambio de estado del fuzz cae entre las dos
  marcas, y la lectura quedó una instrucción tarde. El campo se lee donde el Z80 leía la memoria.
- Escrituras: las 9 escrituras (7 de `Camera`, 2 de Emlyn.java) siguen escribiendo memoria en la misma instrucción.

### Carga del campo

Toda escritura de estas celdas dentro del juego pasa por `Camera`, así que el campo solo puede quedar viejo si alguien
de **afuera** del juego carga memoria:

- **Lockstep / snapshot**: `Emlyn.loadState` (override de `SpectrumApplication.loadState`) llama a `memoryLoaded()`,
  que llama a `camera.reload()`. Alcanza porque Lockstep carga el estado una vez, con `loadState`, antes de `run`.
- **OopFuzz**: escribe `game.mem` directo al empezar cada corrida (estado al azar) y cuando cambia el estado a mitad de la
  corrida (simula una interrupción que pisa todo $9240-$939D). Sin recarga, el campo tendría el valor de la corrida
  anterior y saldrían diferencias falsas. El fuzz ahora llama a `memoryLoaded()` por reflexión (si existe; la clase
  anotada no lo tiene) después de cada una de esas copias. Es correcto también para el cambio a mitad de corrida: en el
  juego, la única interrupción que escribe X y el objetivo es la propia cámara, que actualiza el campo.
  El cambio está en la copia `scratchpad/fz5src/OopFuzz.java`; falta pasarlo a `nightly/emlyn-tools/OopFuzz.java`
  (4 líneas: `loaded(game)` tras las tres copias y el método).
- **Juego desde el principio** (sin snapshot): el campo arranca en 0 y la cámara no corre hasta que `$947A` y `$BA6B` lo
  escriben al empezar el partido.

## Verificación

- `oop-vtanda.sh`: PASS, cuadro 71451, `EMULATED 0`, memoria y T-states iguales en los 71.450 cuadros, 8.513 cuadros
  sueltos (los mismos).
- `OopFuzz` (copia con `memoryLoaded`), semillas 13 y 31, todo con `-DemulateTurn=true`: 0 diferencias y 0 "over 3M" en
  `-Dball=m18614.bin` solo y con `-Dfrom` A594, A65F y 9E36 (20.000), `-Ddraw=true` (5.000), `-Dslot=6` solo y con
  `-Drestart=true` (20.000). Antes de dejar la lectura en su punto, `-Dfrom=A594` daba diferencias (ver arriba).
- Mutantes (`-Dball=m18614.bin -Dfrom=A594`, semilla 13, 5.000 corridas):

  | mutante | fuzz | vtanda |
  |---|---|---|
  | `x(int)` no actualiza el campo (solo la memoria) | 3.709 difieren | FAIL en el cuadro 8000 (memoria y T-states) |
  | `memoryLoaded()` no recarga la cámara | 4.998 difieren | PASS |

  El segundo pasa el vtanda porque el snapshot `fe65` es anterior al primer partido: `$947A` y `$BA6B` cargan el campo
  antes de que la cámara corra. Solo el fuzz prueba la recarga.

## Números

- Accesos a memoria del objeto que pasaron a campo: 6 lecturas (de 6). Escrituras: 9, siguen yendo también a memoria.
- Neto de líneas: +26 en annotated-oop (`Camera` +27 −13 (los campos, `reload`, `target`, `targetByte`), `Emlyn` +14 −2 (`loadState`, `memoryLoaded`); doc aparte). Se reusó `wMem16`/`mem16` y `SpectrumApplication.loadState` como punto de carga.

## Extensión: `CAMERA_LEAD`, escritor único de la tabla de entidades, campos de posición

### 1. El `LDIR` de `$9469` (527328e)

- `resetMatchVariables` llama a `memoryLoaded()` justo después del segundo `LDIR` (`$9475`): todos los dueños recargan
  las celdas que se borraron. No cobra nada: reloj y orden de accesos iguales.
- `CAMERA_LEAD` pasó a campo de `Camera` (`lead(int)` con write-through). Escritores externos: `$BA65`
  (`resetBallToCentre`) y `Match.cameraLead` (Keeper `$D267`, Restart `$CB65`, `$CC46`), que se borró: llaman a
  `camera.lead(...)`.
- Mutantes: `lead(int)` sin actualizar el campo: fuzz `-Dfrom=A594` 0 diferencias (dentro de una corrida nadie
  escribe y lee), vtanda FAIL en el cuadro 8795. Sin la recarga tras el `LDIR`: vtanda PASS, porque `$BA65` escribe
  `CAMERA_LEAD` antes de que la cámara lo lea; en esta grabación la recarga no es observable para la cámara, sí para
  los campos de la parte 3.

### 2. Toda escritura de la tabla pasa por `Entity.set` (ecafb03)

- Medición: copia instrumentada (override de `wMem(int,int)` en Emlyn que cuenta por PC las escrituras a
  $92E1-$93C3 que no vienen de `Entity.set`), con la grabación del vtanda. Antes: **105 PCs**. Después: **5**.
- Se convirtieron 79 sitios de Emlyn.java (`wMem(IX/IY + d)`, el par `int varN = IX() + d; wMem(varN, ...)` y las
  constantes `BALL_*` de la fila 7) a `ix()/iy()/ball.set(d, v)`, más `Ball` `$A58E`. El resto de las clases ya usaba
  `Entity`, pero `set(field, Cell)` escribía con `Cell.store`, sin pasar por `set(int, int)`: ahora delega.
- Quedan solo `$9469`, `$946E`, `$9475` (el borrado de inicio de partido: `LDIR` y `HL`; cubierto por la recarga de
  la parte 1). Los bucles `$C45E` y `$C46B` (`HL` decreciente sobre `ENTITY_STATE` y `ENTITY_FROZEN`) escriben con
  `new Entity(this, HL()).set(0, v)`: como `Entity` resuelve la celda por dirección, cuando el mismo PC escribe
  `$6CA3-4`, fuera de la tabla, va solo a memoria.

### 3. Posición, altura y velocidad en campos

- `Entity.Body` (anidada en `Entity`: la vista es efímera, se crea por llamada, y los campos tienen que durar): una por
  fila (8, en `Emlyn.bodies`), con `ENTITY_Y`, `X_LOW`, `X_HIGH`, `HEIGHT` y `SPEED`. `Entity.get`/`set` resuelven la
  celda **por dirección** (fila + columna), no por fila de la vista: con el fuzz `-Dslot=7` (semillas 13 y 31) `IX`
  llega a `ENTITIES - 1` en `$BF47` y la versión por índice daba `ArrayIndexOutOfBounds`.
- Lecturas por `Entity` (`y()`, `xLow()`, ..., en el mismo `code.at` de antes) salen del campo; las lecturas de
  Emlyn.java siguen en memoria (write-through). La ISR escribe estas celdas solo por `Entity.move` y la física de la
  pelota, que pasan por `set`.
- `memoryLoaded()` recarga las 8 filas (snapshot, fuzz, `LDIR` de `$9469`).
- Mutantes (`-Dball -Dfrom=A594`, semilla 13, 5.000): `set` sin actualizar el campo: 4.074 difieren y vtanda FAIL en
  el cuadro 8003; `memoryLoaded` sin recargar las filas: 5.000 difieren.

### 4. Todas las columnas en campos

- `Body.FIELDS` tiene las 29 columnas `ENTITY_*`: con el escritor único (solo quedan los 3 PCs del borrado, cubiertos por
  la recarga), ninguna tiene un escritor de afuera. Las columnas de 7 filas (sin la pelota) comparten su fila 7 con la
  fila 0 de la siguiente; como la celda se resuelve por dirección y gana la primera, lectura y escritura caen siempre
  en el mismo campo.
- La primera tanda dio diferencias de reloj en `-Dslot=6` con `restart` y `keeper`: la instrumentación corrida bajo el
  fuzz encontró escritores que la grabación r4 no ejercita (`$C4E1` `placeGoalKick`, `$D6DF`), que la conversión por
  lista de PCs se había salteado. Se convirtieron todas las escrituras `IX/IY + ENTITY_*` de Emlyn.java (10 más). Las
  `IX/IY + n` numéricas que quedan son del menú o de `TEAM_COUNTS`, no de la tabla.
- Mutantes (semilla 13, 5.000): sin actualizar el campo de DIRECTION, ACTION, fracciones, STATE y FROZEN: `-Dball
  -Dfrom=A594` 870 difieren, `-Dslot=6` 3.589, vtanda FAIL en el cuadro 8050; sin actualizar las otras 18 columnas:
  4.215 y 119, vtanda FAIL en el cuadro 8000.
- Columnas sin campo: ninguna. `CAMERA_*` está en `Camera`; `BALL_OUT_*` y el resto de las variables del partido no son
  de la tabla.

### 5. Marcador y reloj (`Match`)

- `Cells` (archivo nuevo: estaba como `Entity.Body`, pero ahora la usan `Entity` y `Match`): celdas por dirección,
  leídas del campo y escritas en el campo y en memoria. `Entity` la usa para las 29 columnas (reemplaza `Body`).
- `Match.scoreboard`: `SCORE` (2), `SCORE_SHOWN` (2), `CLOCK_LAST_SECOND_TICK`, `HALF_MINUTES`, `CLOCK_MINUTES`,
  `CLOCK_SECONDS`. Escritores (grabación con un hook de `wMem` por celda y PC, y los 13 modos del fuzz, 3.000 corridas;
  más `grep` de cada constante): `$9496/$9499`, `$B8F3` (16 bits), `$B9DC` (`INC (HL)`), `$7E58` (`LD (HL)`),
  `$942F/$9432/$9435`, `$7DEC`, `$B832`, `$7DAD`, `$7E09/$7E0D`, `$B96A`, `$9488`, `$B91D` y el `LDIR` de `$9469`.
  Todo en Emlyn.java; 27 accesos (escrituras y lecturas, también las de `(HL)` de `$7E4A` y `$B9DC`) pasaron al objeto.
  El fuzz solo agregó `$B9DC` sobre `$9253`, que ya estaba en la lista estática.
- Sin campo: `SCORE_TEXT` y `CLOCK_TEXT` (buffers de texto que lee la rutina de impresión con un puntero; son salida,
  no estado) y `PLAYER_GOALS` (tabla del plantel que borra el bucle `$9492` con `HL` y suma `$C418` con un índice
  calculado; la leen los menús, que no tienen objeto dueño).
- Mutantes: escrituras sin actualizar el campo: vtanda FAIL en el cuadro 7998; sin recargar en `memoryLoaded`: vtanda
  FAIL en el cuadro 45025 (el partido nuevo del `LDIR`, cuadro 45024). El fuzz no corre el reloj ni el marcador
  (0 diferencias en los dos mutantes con `-Dball` y `-Ddraw`): para esta zona la prueba es el vtanda.

### 6. Estado del partido y celdas sueltas de la pelota

- Un solo `Cells` para todo el juego (`Emlyn.cells`); cada dueño declara sus direcciones (`Entity.CELLS`, `Match.CELLS`,
  `Ball.CELLS`). Hacía falta: el fuzz mostró escrituras de un dueño que caen en celdas de otro (`$9BAE`, el dibujo con
  `IY` al azar, escribe `BALL_OUT*` y `TIMER_START` por `Entity`). Con un registro único toda escritura por `cells.set`
  actualiza el campo que corresponda, sea de quien sea. `Cell.store` también pasa por `cells.set`.
- `Match`: `MATCH_STATE` y `TIMER_START`. `Ball`: `BALL_OWNER`, `BALL_OUT`, `BALL_OUT_X` (2), `BALL_OUT_Y`,
  `BALL_OUT_HEIGHT`. 124 líneas de lectura y escritura convertidas (86 en Emlyn.java, 38 en Ai, Ball, Chaser, Driver,
  Match, Player y Restart).
- Escritores: grabación con 12 PCs para `BALL_OWNER`, 11 para `MATCH_STATE`, 8 para `BALL_OUT`, 4 para `TIMER_START`; el
  fuzz agregó 4 para `BALL_OWNER`, 4 para `MATCH_STATE` y varios para `BALL_OUT_*` (`$C000-$C60E`, `$CC4E-$D309`, el
  referí y el foul). Después de convertir, la copia instrumentada (cuenta toda escritura a una celda con campo que no
  viene de `Cells.set`) da en la grabación y en los 13 modos del fuzz (3.000 corridas) solo los 3 PCs del `LDIR`, más
  `$ABA8` (`emitFarthestRemaining`, `LD (HL),A` sobre `DRAW_ORDER` con `C` al azar, cae en `ENTITY_TACKLE`): ahora
  `cells.set(HL(), A())`.
- `MATCH_STATE` es estado compartido (lo escriben el referí, las reanudaciones, el arquero, el gol), pero todos sus
  escritores van por `cells.set` o `Match.state(...)`; el campo queda en `Match`.
- Las del árbitro y el saque (`KICKER_LOCKOUT`, `OUT_RECHECK_COUNTDOWN`, `POSITION_B`) se midieron después: sección 7.
- Mutantes (semilla 13, 5.000): escrituras de `BALL_OWNER/BALL_OUT*` sin el campo: `-Dfrom=A594` 807, `-Dslot=6
  -Drestart=true` 135, vtanda FAIL en el cuadro 8000. `MATCH_STATE/TIMER_START` sin el campo: 0 y 330, vtanda FAIL en el
  cuadro 8713.

### 7. Las celdas sueltas que faltaban: patada, saque, árbitro, IA y partido

- **Estado o temporal, medido**: `instr4.sh` cuenta, por celda y PC, las lecturas que ven un valor escrito en otra pasada del
  planificador o en otra interrupción. Si hay alguna fuera del `LDIR` de `$9469`, la celda guarda estado; si no, es un temporal.
- Con campo (declaradas en el `CELLS` de su dueño; los nombres son las constantes de Emlyn.java):

  | dueño | celdas |
  |---|---|
  | `Ball` (+8) | `KICK_POWER`, `KICK_TYPE`, `BALL_TOUCH_COOLDOWN`, `POST_REBOUND_COOLDOWN`, `LAST_TOUCH_IDENTITY`, `LAST_KICKER_IDENTITY`, `KICKER_LOCKOUT`, `BALL_ROLL_FRAME` |
  | `Restart` (5) | `CORNER_AIM_DIRECTION`, `RESTART_KICK_READY`, `BALL_PLACED`, `RANDOM_DELAY`, `RECEIVER_SLOT` |
  | `Ai` (8) | `ROUND_ROBIN_ENTITY`, `ROUND_ROBIN_LAPS`, `POSSESSION_LEADER`, `ROLES_STALE`, `PASS_TARGET`, `COMPUTER_KICK_DIRECTION`, `SWITCH_COOLDOWNS` (2) |
  | `Keeper` (1) | `KEEPER_STANCE` |
  | `Match` (+19) | `KICKOFF_SIDE`, `OUT_RECHECK_COUNTDOWN`, `FIRST_TEAM_SIDE`, `EXTRA_TIME`, `PITCH_TOP_LIMIT`, `ROSTER_FROZEN`, `ENTRY_LAST_TICK`, `ENERGY_DRAIN` (2), `BANNER_STATE`, `SHOWN_PLAYER_IDENTITIES` (2), `PAUSE_STATE`, `QUIT_REQUESTED`, `TICKS`, `ISR_PHASE`, `CURRENT_TASK`, `PLAYER1_CONTROLS`, `PLAYER2_CONTROLS` |

- Temporales, sin campo; candidatas a parámetro o variable local: `DISTANCE`, `POSITION_A`, `POSITION_B`, `CHOSEN_ENTITY`,
  `BEST_ANGLE`, `MIN_DISTANCE`, `DELTA_X`, `DELTA_Y`, `DIRECTION_TO_TARGET`, `ATTACKING_SIDE`, `CAMERA_ZONE`, `SCRATCH_ENTITY`,
  `WORK_DIRECTION`, `SCRATCH_VALUE` ($9276-$927D), `COMPUTER_KICK_POWER`, `TEAM_COUNTS`; del dibujo, `SPRITE_LOOP_COUNTER`,
  `ISR_SAVED_SP` y $925E. Tres se leen a veces viejas y al convertirlas hay que conservarlo: `DISTANCE` en `$B52D` (84 de
  154), `WORK_DIRECTION` en `$B367` (2.437 de 32.027) y `MIN_DISTANCE` en `$B6DE` (la búsqueda solo inicia el byte alto).
- Estado sin campo: `PLAYERS_ENTERED` (22 bytes: los llena el `LDIR` de `$B7B4` y se recorren con un puntero); el dibujo y el
  sonido, que no son del partido ni tienen dueño (`SPEAKER_STATE`, `PRERENDER_ROWS`, `CAMERA_X_BYTE`, `CAMERA_X_PHASE`,
  `DRAW_ORDER*`, `BLINK_PHASE`, `SOUND_TRIGGERS`); `MENU_RETURN_ADDRESS` y `MENU_SAVED_SP` (la vuelta al menú).
- Escritores: grabación, 13 modos del fuzz (semilla 13, 2.857 corridas; 714 en `-Ddraw`) y búsqueda estática de la constante y
  de la dirección en hexadecimal y decimal. Por puntero escribían `$B42D`, `$B431`, `$B436`, `$D21B`, `$C2AC`, `$C304` y
  `$9465`: pasaron a `cells.set`. Después, la copia instrumentada solo ve los 3 PCs del borrado (`$9469`, `$946E`, `$9475`).
- Mutantes, uno por celda (las de 2 bytes juntas; `mutants.sh`: `Cells.set` no actualiza el campo): el vtanda detecta 34 de 38, entre los cuadros 7998
  y 54344. **Pasan 4**: `KICKOFF_SIDE`, `EXTRA_TIME`, `ENERGY_DRAIN` y `PLAYER2_CONTROLS`. Los
  cuatro juntos tampoco dan diferencias en los 4 modos `-Dball` del fuzz (semilla 13, 2.857 corridas; los otros 9 no se
  corrieron). Para ellas el campo está probado solo porque no hay escrituras afuera de `cells.set`.
- `Cells` recibe las listas de los dueños y las junta (antes las concatenaba Emlyn.java).
- Herramientas, en `nightly/emlyn-tools`: `heavy.sh` (candado por corrida), `fuzz6.sh`, `batch6.sh`, `measure.sh`, `instr4.sh`,
  `cellreport.py`, `directreads.py`, `mutants.sh`, `cellconv.py`, `ptrconv.py`.

### 8. Cerrar las celdas (2026-12-24): hechos `Keeper`, `Restart`, `Match` y `Ai` para las otras clases; falta `Ball`

- Hecho (648b148): `Keeper.onGuard()`; `Player` ya no lee `KEEPER_STANCE`. Es el único dueño que entra en el tope de líneas.
- Medido sobre d21ff51: pares (celda, leer o escribir) que se usan **fuera** del dueño y sitios.

  | dueño | celdas | pares usados afuera | sitios afuera | de ellos en Emlyn.java | pares usados por otras clases |
  |---|---|---|---|---|---|
  | `Match` | 25 | 47 | 162 | 153 | 5 |
  | `Ball` | 13 | 22 | 114 | 82 | 13 |
  | `Ai` | 7 | 13 | 28 | 14 | 8 |
  | `Restart` | 5 | 9 | 18 | 12 | 2 |
  | `Keeper` | 1 | 0 | 0 | 0 | 0 (hecho) |

  Un método con nombre del juego por par son unas 4 líneas: `Match` +190, `Ball` +60 (ya tiene 8), `Ai` +50, `Restart` +36. Los
  sitios se reemplazan uno a uno y no bajan líneas. No se commiteó ninguno.
- Los sitios de Emlyn.java son todos `A(cells.get(X))` o `cells.set(X, A())` de código sin convertir: cuando la rutina se
  convierta (paso 10) el acceso queda adentro del dueño y el método no hace falta.
- `ROUND_ROBIN_ENTITY` está declarada en `Ai` y la lee `Match.entityInTurn()`; `ROLES_STALE` está en `Ai` y solo la usa
  Emlyn.java; `SWITCH_COOLDOWNS` la baja `Match` en la interrupción. Hay que decidir el dueño antes de cerrarlas.
- `DECISION_STAMPS` y `DECISION_PERIODS` solo las nombra `Ai`; no tienen campo (se recorren con `IX` y `HL`).
- El barrido de marcas sumó 147 accesos a celdas sin dueño por `game.cells` en las clases (temporales, opciones, operandos):
  también van a necesitar dueño.
- Las celdas con campo leídas con un puntero usan `Cells.value`/`Cells.store` (ver `oop-reloj-accesos.md`, parte C).

**Opción (c), hecha el mismo día**: se cierran solo los pares que usan otras clases convertidas; los de Emlyn.java esperan a que
se convierta cada rutina. Un commit por dueño, con tope de 30 líneas netas.

| dueño | commit | neto | métodos nuevos | quién dejó de tocar sus celdas |
|---|---|---|---|---|
| `Restart` | 43503f5 | +1 | `stepAtLeast` (`BALL_PLACED`), `receiverSlotBelow`, `receiverSlotOffset` (venía de `Chaser`) | `Ball`, `Player`, `Chaser` |
| `Match` | 33094a7 | +28 | `everyTicks`, `betweenTicks`, `firstTeam`, `controls`, `pitchTop`, `stopTimer` | `Ai`, `Ball`, `Player`, `Entity`, `Restart` |
| `Ai` | a53ce45 | +28 | `leader`, `kickAim`, `aimKick`, `passTarget` (leer y escribir), `coolSwitches` (venía de `Match`) | `Chaser`, `Ball`, `Player`, `Restart`, `Match` |
| `Ball` | sin commit | +46 | 12 métodos, en `nightly/runs/emlyn-oop/caminos/ball.patch` (pasa las mismas pruebas) | pasa el tope de líneas |

- Dueños corregidos: `ROUND_ROBIN_ENTITY` pasó a `Match`, que es quien la lee. `SWITCH_COOLDOWNS` se queda en `Ai`: la cuenta
  regresiva de la interrupción (`$A160`) pasó de `Match.moveEntities` a `Ai.coolSwitches`. `ROLES_STALE` se queda en `Ai`: solo
  la usa el reparto de roles, que está sin convertir.
- `Ball` suma +46 aunque reusa `kickType`, `kickPower`, `touchCooldown` y `outOfPlay`: las celdas de dónde salió la pelota
  (`BALL_OUT`, `BALL_OUT_X`, `BALL_OUT_Y`) se leen y escriben sueltas desde `Restart`, `Chaser` y `Player`, con marcas en el medio.
- `COMPUTER_KICK_DIRECTION` y `PASS_TARGET` están declaradas en `Ai` pero `Ai.java` no las usa: las usan `Chaser`, `Restart`,
  `Ball` y `Player`. Sus cuatro métodos en `Ai` son pasamanos; si el dueño fuera `Chaser` quedarían dos.
- `Match.pitchTop`, `Ai.leader`, `Ai.kickAim` y `Ai.passTarget` devuelven el valor tal cual: no se encontró un nombre del juego
  que dijera más.
- Verificación de cada commit, sobre copias en `nightly/runs/emlyn-oop/caminos/` (`v.sh`): `oop-vtanda.sh` PASS (cuadro 71451,
  `EMULATED 0`, 8.513 sueltos, 0 en escrituras), `other-recordings.sh` (`r1`, `r2`, `r3`) PASS y los 13 modos del fuzz a 1/20 iguales a
  `roles/short.base`. Al final, sobre a53ce45, el lote completo (dos semillas, 20.000 corridas) dio igual a `v-g4.log`
  (`caminos/o3.full.result`). El lote que había quedado corriendo sobre d21ff51 (`celdas/r11.full.result`) también dio igual.

### Verificación de cada commit

vtanda PASS (cuadro 71451, `EMULATED 0`, memoria y T-states iguales, 8.513 sueltos) y fuzz semillas 13 y 31 con
`-DemulateTurn=true`: `-Dball` solo y con `-Dfrom` A594/A65F/9E36, `-Ddraw=true` (5.000), `-Dtask` tareas 1 y 7,
`-Dslot=6` solo y con chaser/support/restart/keeper/taker (20.000): 0 diferencias, "over 3M" iguales a antes.

## Qué falta para extenderlo

Hecho: el aviso a los dueños después del `LDIR` de `$9469` (sección 1 de la extensión) y los escritores con puntero (secciones
2 a 7).

1. **Lecturas directas de celdas con campo** (medido con `measure.sh` y `directreads.py`, sin contar el `LDIR`): 2.053.999 en la
   grabación, desde 164 PCs de 104 rutinas, 93 de ellas en Emlyn.java. El fuzz agrega 14 PCs y 8 rutinas.
   - Tabla de entidades: 1.675.961 lecturas, 143 PCs, 88 rutinas. Casi todas son `mem(IX()/IY() + ENTITY_*)`. Las que más leen:
     `copyEntityIYPosition`, `copyEntityIXPosition`, `prerenderSpritesLoop`, `selectEntitySpriteFrame`, `classifyCameraZone`.
   - `CAMERA_X`: 377.850 lecturas, 19 PCs, 18 rutinas (el dibujo, `classifyCameraZone`, `testEntityOutsideCamera`, los bordes
     de entrada, `Ai.escape`, `Restart.walkOut`, `Keeper.ballInDispute`, `Player.recordTouch`).
   - `CAMERA_TARGET_X`: 188 lecturas en `testCameraArrived` y `testCameraArrivedAtHalfEnd`.
   - Las celdas sueltas de las secciones 5 a 7: **ninguna** en la grabación. En el fuzz solo las tocan punteros fuera de rango.
2. **La comparación**: el lockstep y el fuzz comparan la memoria. Al dejar de escribir una celda hay que excluirla o compararla
   a través del objeto.
3. **Los temporales** de la sección 7, que son parámetros y variables locales, no campos.
4. El fuzz: todo objeto con campos se registra en `memoryLoaded()`; ningún otro cambio.
