# Emlyn en objetos: revisión del modelo y diseño de las tareas que faltan

Fecha: 2026-12-25. Análisis de Fable, revisado contra el código y con la cobertura de las pruebas. No se tocó código. Leído en el commit `ea95f7f`
(`translator/src/annotated-oop/.../emulation/`, todas las clases); mientras leía entró `8221ea8` (`Match.begin`),
que no cambia nada de lo que sigue salvo el tamaño de `Match` (721 líneas en vez de 656). Se citan clases, métodos
y direcciones del Z80, no números de línea.

**(C)** = comprobado leyendo el código o con una consulta. **(S)** = supuesto, sale de razonar.
Supone terminados el esqueleto del bucle (`Match.play`, `begin`, `interrupt`) y las tandas 5 a 8.

## Resumen

- El modelo de valores está bien (roles, identidad, mando, joystick, estado del partido, `Ball.holder()`, la tabla
  de conductas). Lo que falla es **dónde vive cada concepto**: `Match` tiene el menú adentro, el turno tiene dos
  dueños, las celdas de la pelota se leen y escriben desde cuatro clases, y el mando está en tres lugares.
- No hay polimorfismo posible por clase de jugador (arquero, humano, computadora): un lugar de la cancha cambia de
  jugador y de mando en medio del partido. Lo que sí hay ya es una tabla de conductas por rol; se propone lo mismo
  para las fases del partido, sin clases nuevas.
- Las tareas en registros son **unas 6.040 líneas y 1.374 instrucciones** (medido; el documento anterior decía
  5.300). Convertidas quedan en unas 1.510: neto estimado **-4.500**, en 20 commits.
- Dueños: el turno y el árbitro de roles en `Ai`; cobrar la reanudación en `Restart`; órdenes y mando en `Player`;
  el paso del partido y el reloj en `Match`; el plantel en `Roster`, que además se lleva la formación, la zona y el
  recorrido de los siete lugares.
- Antes de la parte 2 conviene hacer cuatro commits chicos de la parte 1 (A a D): sin ellos la parte 2 repartiría
  más números crudos y más recorridos con `IX`.

---

# Parte 1. Revisión del modelo

## 1.1 Hallazgos, por valor

### 1. `Match` tiene el menú adentro (alto)

- **Evidencia (C).** De las 721 líneas de `Match`, 343 son del menú: `prepare` (`$6E5C`), `result` (`$6E11`),
  `abandon`, `currentScreen`, `friendly`, `humanManaged`, `storeGameMode`, `teamRecord`, `doubleMinutes`,
  `showLineups`, `lineupColumn`, `printLineupName`, y 18 constantes privadas del menú (`FRIENDLY_ARRANGED`,
  `MATCH_STARTED`, `CURRENT_SCREEN`...). `ENERGIES`, `SECOND_ENERGIES` y `FULL_ENERGY` están declaradas también en
  `Squad`. Nada de eso lo usa el partido: los únicos llamadores son cuatro adaptadores de `Emlyn`.
- **Cambio.** `prepare`, `result` y sus privados a `Competition`, que ya es dueña del fixture y de
  `storeResult` (es su ciclo: fixture, partido, resultado). `showLineups`, `lineupColumn` y `printLineupName` a
  `Squad`, dueña de los planteles y de las energías.
- **Neto:** -8 (las constantes repetidas). **Riesgo:** bajo, es mudanza. **Prueba:** sí. r4 arma tres partidos y
  anota uno; r1 a r3 y penal2 arman uno; la aleatoria tiene el modo de `prepareMatch`.

### 2. El turno tiene dos dueños y su cuerpo ninguno (alto)

- **Evidencia (C).** `Match` tiene `ROUND_ROBIN_ENTITY`, `entityInTurn`, `inTurn` y `endTurn`. `Ai` tiene
  `ROUND_ROBIN_LAPS`, `takeTurn`, `periodElapsed` y `dispatch`. El avance del turno (`$B42A`) y la búsqueda del que
  decide (`$C673`) escriben las dos celdas y están en `Emlyn` (`advanceRoundRobin`, `wrapTurnEntity`).
  `Match.endTurn(from)` es solo `code.jump(from, 0xB42A)`: 31 usos en `Keeper`, `Chaser`, `Restart` y `Ai`.
- **Cambio.** El turno entero es de `Ai`: la celda, `inTurn`, `entityInTurn`, `endTurn` y la tarea 6
  (`Ai.turn()`, sección 2.3). `Match` solo la tiene en su tabla de tareas.
- **Neto:** 0 (40 sitios cambian `match.` por `ai.`). **Riesgo:** bajo. **Prueba:** sí, todo pasa por ahí.

### 3. La pelota no encapsula su salida ni su patada (alto)

- **Evidencia (C).** Contando accesos directos a celdas que son de `Ball.CELLS` desde otra clase: `Restart` 19,
  `Player` 7, `Chaser` 5, `Ai` 1, `Match` 1. Ejemplos: `Restart.resumePlay` y `Restart.placeBall` hacen
  `BALL_OUT >> 1` a mano (dos veces el mismo par de líneas); `Restart.placeBall` copia `BALL_OUT_X/Y` a la posición
  de la pelota campo por campo; `Player.foul` escribe `BALL_OUT_X`, `BALL_OUT_Y`, `BALL_OUT = 0x81` y el dueño
  `0x81`; `Player.possess` y `Match.contestBall` leen `BALL_TOUCH_COOLDOWN`; `Player.contestBall` y
  `Ai.tryNearest` leen `KICKER_LOCKOUT`. `BALL_OUT` es una máquina de estados escrita con números: 0 adentro,
  `0xFF` recién salió, `0x81` falta, `0x7F` atendida, bit 6 "ya anotada", 3 rebote en el palo.
  Además `Chaser` y `Ai` leen `Emlyn.BALL_SPEED`, `BALL_DIRECTION` y `BALL_HEIGHT` por `cells` (6 sitios) cuando
  son la misma dirección que `ball.speed()`, `direction()` y `height()` (`ENTITIES + 7 + ENTITY_SPEED` = 37677 =
  `BALL_SPEED`).
- **Cambio.** Un record `Ball.Out` como `Match.State` (`isIn`, `justLeft`, `isFoul`, `attended`) y que la pelota
  haga lo suyo: `ball.out(at)`, `ball.attend()` (el `>> 1`), `ball.dieAt(at, culprit)` (la falta),
  `ball.placeWhereOut()`, `ball.outSpot(x, y)`, `ball.justKicked()` (`KICKER_LOCKOUT`), `ball.touchable()`.
  Los seis `Emlyn.BALL_*` pasan a `game.ball.speed()` etc.
- **Neto:** -10. **Riesgo:** bajo a medio (el orden de las escrituras de `foul` se compara). **Prueba:** sí:
  laterales y córners en las cinco, tiro libre en r2 y r4, penal en penal2, modos `restart` y `taker`.
- **Por qué ahora.** El árbitro (`$C46F-$C613`) y el gol (`$B9B9`) son los que más leen `BALL_OUT`. Convertidos sin
  este tipo sumarían unos 25 accesos crudos más.

### 4. El recorrido de los siete lugares está escrito 11 veces (medio)

- **Evidencia (C).** `Ai` (5: `supportSlot`, `chooseChaser`, `nearestFree`, `handOverControl`,
  `mostAdvancedFreeTeammate`), `Chaser` (2: `findRole`, `rivalInFront`), `Match` (4: `takeFireOrder`,
  `keeperTriesToSave`, `contestBall`, `collisions`). La forma se repite: `game.IY(ENTITIES + 6)`, `game.B(7)`,
  `for (b = 7...)`, cuerpo, `code.at(dec); game.IY(base - 1); code.djnz(b, dec + 2, loop)`. En los siete que usan
  `DJNZ` el salto está siempre en `dec + 2`. Las tareas que faltan traen unos 22 recorridos más (C: contados por
  los nombres `begin...Scan`, `find...`, `next...` de sus trozos).
- **Cambio.** `Roster.first(...)` (sección 2.2): recorre con el registro y `B` como el original y corta cuando el
  cuerpo lo pide. Los comportamientos dejan de nombrar `IX`, `IY` y `B`.
- **Neto:** -15 en lo existente; ahorra unas 65 líneas en la parte 2 (S: 3 por recorrido). **Riesgo:** medio: cada
  recorrido tiene su cabecera (a veces `B` antes que `IY`) y dos no usan `DJNZ`; esos quedan a mano.
  **Prueba:** sí; son los bucles más ejecutados. Medir el tiempo de `oop-vtanda.sh` antes y después (lambdas).

### 5. El mando está en tres lugares (medio; se resuelve en la parte 2)

- **Evidencia (C).** `Ai.handOverControl` (`$D54C`) copia y borra `ENTITY_CONTROL` entre dos entidades;
  `Emlyn.transferHumanControl` (`$B287`) hace lo mismo y además limpia joysticks y orden; la tarea 2 tiene otras
  tres reglas de traspaso (`$B11E`, `$B1D7`, `$B29E`); el saque reparte el mando por modo de juego (`$B847`).
  Quién puede recibirlo (`testSwitchCandidate`, `$B24A`) lo pregunta solo el código de registros.
- **Cambio.** La operación y la pregunta son del jugador: `Player.takeCommandFrom(Player)` y
  `Player.canTakeCommand(Player)`. Las reglas quedan donde se deciden (sección 2.3). `handOverControl` usa la
  misma operación.
- **Neto, riesgo, prueba:** en los commits 8a a 8c.

### 6. Números que son un concepto (medio a bajo)

| número | evidencia (C) | cambio | neto |
|---|---|---|---|
| modo de juego 1 y 3 | `OPTION_GAME_MODE` comparado con 1 o 3 en `Ai.chaserDecides`, `Ai.levelApplies`, `Ai.handOverControl`, `Chaser.kickType`, `Player.gradualChaser`; falta la tabla del saque `$B8BB` | record `Match.Mode` (`isDemo()`, `isHeadToHead()`) leído con `match.mode(at)` | +5 |
| "en una reanudación" | `!role.before(Role.THROW_IN)` y su marca en `Player.stayOnPitch`, `Player.onArrival`, `Ai.takeTurn`; vienen tres más (`$ABD0`, `$B24A`, `$AC26`) | `Role.takesRestart()` | 0 |
| la orden | `ENTITY_ORDER` crudo en `Match.takeFireOrder` (`order < 0x80`, `& 0x0F`); `Joystick.asOrder()` devuelve un `Joystick` con el bit 7 | record privado `Player.Order` (`isPending`, `hasDirection`, `aged`), con el commit 8b | +8 |
| pasos del penal | `restart.stepAtLeast(2)`, `(3)`, `(4)` en `Player.contestBall`, `Player.onArrival`, `Ball.penaltyCharge`, `Ball.kick` | constantes con nombre en `Restart` (`AT_SPOT`, `WAITING`, `CHOSEN`, `KICKING`) | +2 |
| barrida = 11 | `actionCode() == 11` cinco veces en `Player.collide`, `tackle` y `dodge`, con `Action.SLIDE` existiendo | `isSliding()`. (S) se usa el número porque `action()` revienta con un valor de 15 o más que invente la aleatoria: confirmar antes | 0 |
| joystick escrito de afuera | `chaser.set(Emlyn.ENTITY_JOYSTICK, 0x11)` y `0x10` en `Chaser.slide` y `kickType`; 16 `set`/`get` de campo desde `Chaser`, `Restart` y `Match` | `player.press(Joystick)` y constantes `Joystick.FIRE`, `FIRE_UP`; `Entity.get/set` pasan a `protected` cuando no queden usos | -3 |

### 7. Preguntar y decidir afuera (bajo, baratos)

- `Match.keeperTriesToSave` (`$BBBC`) recorre preguntando `isKeeper()` y le avisa a `Keeper` (C). El arquero se
  busca solo: `Keeper.tryToSave()`. `Match` pierde 20 líneas, neto 0.
- `Match.takeFireOrder` (`$D6B8`) lee y borra la orden de cada jugador (C). Va a `Restart` (su único uso real; el
  arquero lo toma prestado) con `Player.takeFireOrder()` adentro. Neto 0.
- Releer `TICKS` hasta que la interrupción no corra en el medio está tres veces: `Geometry.copy`, `Match.gap` y
  `Match.betweenTicks` (C). `gap` puede usar `betweenTicks` si el reloj infiere el salto de `$BF65` (S): probar,
  y si no, dejarlo.

### 8. Reanudaciones: quién se aparta está decidido en cuatro lugares (bajo, solo nombres)

`Chaser.restart`, `Ai.markInRestart`, `Ai.supportInRestart` y `Keeper.ballInDispute` separan córner y tiro libre
(alejarse de la pelota), saque de arco (salir del área) y penal (área y medialuna) comparando rangos de
`Match.State` (C). El Z80 compara distinto en cada sitio, así que el código no se puede unir; sí se le puede
poner nombre a la pregunta (`state.keepsRivalsAway()`, `state.emptiesArea()`). No rinde líneas: hacerlo solo al
pasar por ahí.

## 1.2 Lo que está bien y no se toca

- **Los tipos de valor de `Entity`** (`Role`, `Identity`, `Control`, `Joystick` con `direction` y `toward`,
  `Action`) y `Match.State`: nadie de afuera interpreta el byte, salvo las tres llamadas a `camera.lead(x.code())`.
- **`Ball.holder()`** y `isHeldBy` como `holder() == entity`; los siete `Player` persistentes.
- **La tabla de conductas por rol** (`Ai.conducts`, `Role.conductIn`): es polimorfismo donde el Z80 tiene una
  tabla, y cuesta lo mismo en el reloj.
- **`Keeper` sin estado, que recibe al `Player`**: es una estrategia, no una clase de jugador (ver 1.3).
- **`Camera`** con sus campos, **`Cells`** con la escritura a memoria, **`Z80Code`**. El reloj no se toca.
- **`Player.QuickTurn`** privado: es el molde para `Order`.
- **`Geometry`** como dueña de `POSITION_A/B`, deltas, distancia y dirección. Los nombres `copyA`/`copyB` son del
  Z80, pero son celdas que el lockstep compara: es lo que hay.

## 1.3 Ideas atractivas que no se pueden o no rinden

| idea | por qué no |
|---|---|
| Subclases `KeeperPlayer`, `HumanPlayer`, `ComputerPlayer` | Un `Player` es un lugar, no un jugador: `$AD6C` le cambia la identidad cuando el plantel lo recicla y `$B287` mueve el mando de un lugar a otro. El tipo sería un dato que cambia entre dos lecturas del Z80. Los `if` que hay son pocos: `isKeeper()` en 6 sitios, `isHuman`/`byComputer` en 10 (C) |
| `Position` o vector como valor; distancia y dirección como resultado | `POSITION_A/B`, `DISTANCE`, `DIRECTION_TO_TARGET` son celdas que el lockstep compara y que la aleatoria pisa en el medio; cada lectura es una instrucción (113, ya contadas en `oop-roles-y-rutinas.md`) |
| Celdas de trabajo como variables locales (`SCRATCH_ENTITY`, `SCRATCH_VALUE`, `CHOSEN_ENTITY`, `MIN_DISTANCE`, `BEST_ANGLE`) | lo mismo. Hoy cruzan métodos (`Player.reachBall` escribe `SCRATCH_VALUE`, `ballAbove()` la lee) y así quedan |
| Guardar `holder()` o `state()` en un local y reusarlo | la interrupción cambia la celda entre dos lecturas |
| Patrón State con una clase por fase del partido | los dos sitios que despachan por fase (`$B72D` y `$B45B`) comparan en otro orden y con otro costo; lo más que se gana es una tabla de métodos en cada sitio, que es lo que se propone |
| Sacar `IX`, `IY` y `B` de los recorridos | el código sin convertir los lee y el lockstep los compara; se esconden en `Roster.first`, no se sacan |
| Un solo método para las dos faltas (`$BFE7`, `$DE01`) o las dos pruebas de boca de arco (`$C4A8`, `$B9B9`) | son instrucciones distintas; solo comparten si el método recibe las direcciones. Lo que sí comparten es `Ball.dieAt` |
| Clase `Team` | el bit 7 es el lado, no el equipo (se invierte en el entretiempo), y el Z80 calcula el índice del equipo de tres maneras (`$D61F`, `SCRATCH_VALUE` en `$D54C`, el bit de la identidad). `Identity.sameTeam` ya cubre casi todos los usos. Sumaría líneas |
| Eventos (gol → cartel, sonido) | el orden de las escrituras se compara |

---

# Parte 2. Las tareas que quedan en registros

## 2.1 Cuánto es

Medido en `ea95f7f` con un script: líneas de cada método de `Emlyn.java` (con sus comentarios) cuya primera
instrucción cae en el rango, más el cuerpo de su `case` en `matchMainLoop`; instrucciones = llamadas a `pc()`.

| pieza | Z80 | líneas | instrucciones |
|---|---|---|---|
| turno: compuerta, destinos fuera de juego, avance | `$B3C4-$B3DC`, `$B42A-$B4AE` | 380 | 75 |
| turno en juego y búsqueda del que decide | `$C41C-$C445`, `$C673-$C6BF` | 235 | 50 |
| árbitro: pelota afuera, reanudación, quién saca | `$C446-$C613` | 879 | 200 |
| festejo | `$D178-$D222` | 339 | 71 |
| paso del partido | `$B710-$BA48`, sin `$B75E-$B7B6` | 1.348 | 306 |
| pelota al medio y soltar a todos | `$BA49-$BACD` | 178 | 57 |
| cualidades por cansancio | `$BAEA-$BB29` | 106 | 31 |
| órdenes y mando | `$B0E8-$B2DD` | 1.035 | 220 |
| plantel (sin `classifyCameraZone`, que es de la tanda 5) | `$ABBC-$ADEF`, `$B3DF-$B428`, `$B75E-$B7B6` | 1.341 | 320 |
| reloj y energía | `$7DD6-$7E12`, `$BF11-$BF2A` | 200 | 44 |
| **total** | | **6.041** | **1.374** |

No entran: tarea 0 (orden de dibujo, 190 líneas), tarea 3 (cartel, 742), el resto de la tarea 4 (marcador y
teclas, unas 190). La falta por pausa más B (`$DDFA-$DE2D`, 55 líneas) está aparte, en la decisión 7.

**Cómo se estimó el neto.** 1,1 líneas de objeto por instrucción, comentario incluido (el mismo número de
`oop-bucle-principal.md`; las tandas 1 a 3 dieron menos, 0,7, pero ahí también se fueron envoltorios). 1.374 × 1,1
= 1.510 líneas nuevas: neto -4.530. Cada commit de 2.5 lleva su cuenta.

**Comprobado contra lo hecho (C).** En los seis commits que ya convirtieron rutinas (`571cee2`, `987411f`, `347331d`,
`eab9690`, `ea95f7f`, `8221ea8`: 543 instrucciones) la misma fórmula da -1.225 y el neto real fue -1.293.

## 2.2 `Roster`

Qué es: qué jugador de los 22 ocupa cada uno de los siete lugares, y dónde va cada uno en la cancha.

**Celdas** (`Roster.CELLS`): `PLAYERS_ENTERED` (22 bytes), `TEAM_COUNTS` (4), `ROSTER_FROZEN` y `ENTRY_LAST_TICK`
(hoy en `Match.CELLS`), `CAMERA_ZONE`. Tablas: `ZONE_NUMBER_RANGES`, `FORMATION_X`, `FORMATION_Y`, las dos listas
del saque (`$B7B9`, `$B7C0`). `ATTACKING_SIDE` no: es una celda de trabajo que usa sobre todo `Ai`.

Los siete `Player` y `Emlyn.player(base)` quedan en `Emlyn`: traducen un registro a un objeto, que es de la máquina.

```java
/** Los lugares del 6 al 0, con IY (o IX) y B como el original: el DEC del registro esta en next y el DJNZ en next + 2, hacia loop. Devuelve el primero con el que visit da true; null si ninguno. La cabecera (cargar el registro y B) la cobra quien llama. */
Player first(Register register, int next, int loop, Predicate<Player> visit)

/** $ABBC: tarea 5. Con un lugar reciclable: cerca de un fondo equilibra los equipos; antes del saque hace entrar al siguiente; en juego cambia al que no es de la zona a la vista, y al delantero por el 7 en el medio. */
void rotate()
private Player spare()                    // $ABC3-$ABDB: sin mando, sin reanudacion, fuera de la camara
private void balance(Player spare)        // $ABE5-$AC99: TEAM_COUNTS y a que equipo le falta uno
private void enter(Player spare)          // $AC9C-$ACE5: uno de los 22 cada 30 ticks
private void replace(Player spare)        // $ACE7-$AD69: numero libre de la zona; el 7 al medio
/** $AD6C-$ADED: el lugar pasa a ser ese jugador, en su puesto de formacion o en el borde de la camara si el puesto esta a la vista; quieto, con su cansancio. */
void assign(Player place, Entity.Identity identity)
/** $B3DF-$B428: fin del tiempo: el que salio se anota y su lugar lo toma otro que falte salir. */
void leave(Player place)
/** $B75E-$B7B6: Space antes del saque: los siete aparecen en su puesto. */
void appear()
boolean allLeft()                         // $B8E0
void clearEntered()                       // $B93D
void freeze(int value)                    // ROSTER_FROZEN: 0, 0x80, 0xFF
boolean inZone(Player player)             // $ADF0, de la tanda 5 (hoy destinado a Ai)
void formationPlace(Player player)        // loadFormationPosition, de la tanda 5 (hoy destinado a Ai)
```

`Register` es un enum de dos valores (`IX`, `IY`) dentro de `Roster`, con `get` y `set` sobre `game`.
`inZone` y `formationPlace` las usan `Ai.takeTurn`, `Ai.formation`, el plantel, el saque y el turno: el dato es
del plantel. Si la tanda 5 ya las dejó en `Ai`, se mudan en el commit 9a.

## 2.3 Dueño de cada pieza

### Tarea 6, el turno: `Ai`

```java
/** $B3C4: tarea 6. El jugador en turno: fuera de la cancha se detiene (y en el fin del tiempo deja su lugar); fuera de juego va a donde manda la fase; en juego decide el primero al que le toque. */
void turn()
private boolean busy(Player player)            // $B43A-$B454: entrando, con el disparo, o en una accion
private void offPlay(Player player, Match.State state)   // $B467-$B4AC: 4 festeja el goleador, 1 al tunel, 3 y 4 quieto, 0 y 2 a la formacion
private void live()                            // $C41C-$C445: atajada, lado que ataca, y cada 8 ticks (o con ROLES_STALE o la pelota recien salida) el arbitro
private boolean referee()                      // $C446-$C468 y lo que sigue: roles viejos a 0, mando devuelto a todos, restart.judge(), assignRoles(); false corta la tarea
private void staleRoles()                      // $C446
private void decider()                         // $C673-$C6BF: del que esta en turno hacia atras, hasta uno que juegue
private boolean humanMoved(Player human)       // $C689-$C6AA: en corner y tiro libre al del equipo que no saca; en saque de arco y penal a cualquiera
private void advance()                         // $B42A-$B436
```

- `$C466` (`clearRunTargets`) tiene un nombre que miente (C): borra `$938E-$9394`, que es `ENTITY_FROZEN` de los
  siete (`ENTITIES + 51`). Devuelve el mando a todos; en el objeto es un recorrido con `player.thaw()`.
- `Player.walkOff()` (`$B47B-$B49F`, al túnel) y `Player.celebrate()` (`$D178-$D222`) van en `Player`: escriben su
  joystick, su acción y sus temporizadores. El festejo guarda su fase en `BALL_PLACED`, que es de `Restart`: se
  lee con `restart.step()` y los tres valores (0, 1, `0xFF`) llevan nombre en `Player`.

### El árbitro cobra: `Restart`

`Restart` pasa a ser la reanudación entera: se cobra, se coloca, se ejecuta y vuelve el juego. Cobrar escribe sus
celdas (`BALL_PLACED`, `RESTART_KICK_READY`, `CORNER_AIM_DIRECTION`).

```java
/** $C46F: mira BALL_OUT. Adentro repone la espera; recien salida la cobra; atendida la vuelve a mirar cada 10 pasadas. false: el que tiene que sacar no esta en pantalla y se prueba en la pasada siguiente. */
boolean judge()
private boolean award(Ball.Out out)       // $C48B: falta, lateral, boca del arco, fondo
private void awardTouchline(Match.State kind)   // $C532-$C543: 0xC5 o 0xC6 y la Y de la linea
private void awardCorner()                // $C501-$C52E
private boolean awardGoalKick()           // $C4CA-$C4FF: false sin el arquero en pantalla
private boolean awardFoul()               // $C59A-$C5B0: penal en el area del que la hizo (false: ya tiene quien patea); si no, tiro libre
private boolean awardPenalty()            // $C5B4-$C5E3 y appoint(): el que patea se busca hacia atras SIN tope (JR Z a $C5B8, sin B)
private void awardFreeKick()              // $C5E5-$C60E
private boolean appointTaker()            // $C546-$C563: el primero del otro equipo que no sea arquero ni humano, y appoint()
private void appoint(Player taker)        // $C566-$C573: su rol = fase & 15; BALL_PLACED y RESTART_KICK_READY en 0. Tambien lo usa el penal
private void handOver()                   // $C576-$C594: el ultimo toque pasa al equipo que saca; pelota suelta y quieta
```

`OUT_RECHECK_COUNTDOWN` pasa de `Match.CELLS` a `Restart.CELLS`.

### Tarea 2, órdenes y mando: `Match` recorre, `Player` hace

```java
// Match
/** $B0E8: tarea 2. Cada jugador atiende su orden pendiente; despues el que tiene la pelota toma el mando de su equipo. */
void orders()

// Player
/** $B0F1-$B1D6: su orden pendiente (solto el disparo sin la pelota). Cerca de la pelota es una jugada segun su altura: salto, barrida o media altura; lejos, pide cambiar de jugador. Sin orden, con el mando y fuera de la camara, lo pasa. */
void obey()
private void challengeBall()              // $B18E-$B1D1
/** $B24A: puede recibir el mando de from: sin reanudacion, sin mando, no acaba de patear, no es arquero, mismo equipo. */
boolean canTakeCommand(Player from)
/** $B287: el mando pasa de holder a este; joysticks y orden en 0. */
void takeCommandFrom(Player holder)
/** $B11E-$B155: con la pelota y sin el mando, se lo saca al companero que lo tiene. */
void claimCommand()
private void passCommand()                // $B1D7-$B298: al companero en la direccion pedida; a igual angulo, el mas cercano
private void passCommandIfHidden()        // $B29E-$B2DD: al companero a la vista mas cercano a la pelota
```

`Ai.handOverControl` conserva su regla (espera, modo, opción) y cambia su final por
`chosen.takeCommandFrom(holder)` solo si las escrituras son las mismas que `$B287`. No lo son (C: `$D54C` no
limpia joysticks ni orden), así que queda como está; lo que comparte es `canTakeCommand` si `$D54C` hace la misma
pregunta (S: verificar al implementar).

### Tarea 7, el paso del partido: `Match`

```java
/** $B710: publico al azar y lo que toca por fase (tabla $B74C): 0 y 2 espera del saque, 1 fin del tiempo, 3 pausa del gol, 4 nada, en juego el reloj y el gol. */
void step()
private void awaitKickOff()               // $B7C7-$B835: Space (roster.appear), todos listos, camara, 50 ticks, silbato
private void kickOff()                    // $B837-$B8B5: en juego; cansancio, mando por modo, pelota al 7 del que saca, direccion del saque
private void halfEnd()                    // $B8C7-$B8E5: camara al medio, plantel congelado, Space o todos afuera
private void swapSides()                  // $B8ED-$B8FE
private void fullTime()                   // $B901-$B93A: alargue, o termina: leave() con E = 0 y BC = SCORE, o begin()
private void newHalf()                    // $B93D-$B970
private void inPlay()                     // $B973-$B993: reanudacion esperando no mira; tiempo cumplido; gol
private void endHalf()                    // $B996-$B9A8
private void goal()                       // $B9B9-$BA26: suma, silbato, salida atendida, goleador a la vista: fase 4; si no, 3
private void afterGoal()                  // $BA29-$BA48: 125 ticks, pelota al medio, fase 2, quien saca
private void releasePlayers()             // $BA95-$BACD
/** $7DD6-$7E12: un segundo cada 50 ticks desde la fase 2; se detiene al cumplirse el tiempo; cada 30 segundos baja la energia de los 22. */
void clock()
```

- La tabla `$B74C` es un arreglo de seis `Runnable` en `Match`, como `Ai.conducts`; la búsqueda del valor es un
  bucle con sus marcas.
- `Ball.toCentre()` (`$BA49-$BA94`) en `Ball`. `Player.refreshFitness()` (`$BAEA`) y `Player.settled()`
  (`$B7DC-$B7ED`) en `Player`. `Camera.arrived()` (`$B7F4`, `$B8CA`) en `Camera`. `Squad.drainAll()` (`$BF11`)
  junto a `Squad.drain` de la tanda 8.
- `Match.Mode.kickoffControl(...)` da el byte de mando de la tabla `$B8BB`.
- Quedan como llamadas a `Emlyn` (texto, teclado, dibujo): `clearBanner`, `testSpaceKey`, `drawTeamNames`,
  `swapTeamBadges`.

### Tabla de tareas al final

`{game::drawOrderTask, this::contestBall, this::orders, game::bannerTask, game::scoreboardTask,
game.roster::rotate, game.ai::turn, this::collisionsAndStep}`. `scoreboardTask` llama a `match.clock()`.

## 2.4 Antes y después de las tres piezas más difíciles

Los "después" son la forma, no el texto final: las marcas (`code.branch`, `code.at`) se ponen con el
desensamblado y `oop-costs.py`, y las direcciones que aparecen son las del comienzo del trozo de hoy.

### El árbitro (`$C46F-$C613`)

Antes (`$93CB_5` y 40 trozos; así son las 879 líneas):

```java
decideRestart();
pc(50320, 1, 10);
if(flag(64, false)) {
   awardFoul();
   pc(50596, 1, 7);
   if(flag(1, true)) { tstates(5); } else {
      testFoulByDefendingSide();
      pc(50609, 1, 10);
      if(!flag(128, true)) { findPenaltyTaker(); while(true) { ...
```

Después:

```java
private boolean award(Ball.Out out) {
   boolean needsTaker = true;
   if (out.isFoul())
      needsTaker = awardFoul();              // false: es penal y ya eligio quien patea
   else if (game.ball.outOverTouchline())
      awardTouchline(Match.State.THROW_IN);
   else if (game.ball.outThroughGoalMouth() && recheckPending())
      return true;                           // es gol: lo cobra Match.goal
   else if (lastTouchAttacksThatEnd()) {
      if (!awardGoalKick())
         return false;                       // sin arquero en pantalla
      needsTaker = false;
   } else {
      awardCorner();
      awardTouchline(Match.State.CORNER);
   }
   if (needsTaker && !appointTaker())
      return false;
   handOver();
   return true;
}
```

Cuidados (C, leyendo `$93CB_5`): el saque de arco y el penal no pasan por la búsqueda del que saca pero sí por
`handOver` (etiquetas `label214` y `label268`). El penal además pasa por `$C566`, que le da el rol al que patea
(`label268` cae en `assignRestartRole`; el saque de arco no, `placeGoalKick` pone el rol 8): `awardPenalty` tiene
que llamar a `appoint(taker)`. La búsqueda del que patea (`$C5B8-$C5C8`) no cuenta con `B`: `Roster.first` no le sirve
y va con su propio bucle. Y cuando falta el arquero o el que saca, la tarea termina sin
repartir roles ni avanzar el turno (`return 4` → `continue planner`). `recheckPending` (`$C4AF`) es
`OUT_RECHECK_COUNTDOWN != 0` (C): el gol es de `Match.goal`; en 0 sigue como salida por el fondo.

### El plantel (`$ABBC-$AD7C`)

Antes: `$93CB_4` (367 líneas) y 48 trozos (`beginRosterScan`, `testEntityRecyclable`, `testRecyclableState`,
`testRecyclableOffCamera`, `testCameraNearGoalEnd`...), cada uno una comparación y un salto.

Después:

```java
void rotate() {
   code.enter(0xABBC);
   if (frozen())
      return;
   Player spare = spare();
   if (spare == null)
      return;
   if (nearAnEnd())
      balance(spare);
   else if (game.match.state(0xAC9C).equals(Match.State.KICKOFF))
      enter(spare);
   else if (!inZone(spare))
      replace(spare);
   else
      sevenToMidfield(spare);
}

private Player spare() {
   return first(Register.IX, next, loop, place -> place.spare() && game.camera.hides(place));   // next y loop: del desensamblado
}
```

`Player.spare()` es "sin mando y sin reanudación" (`Control.isUncontrolled()` y `!role.takesRestart()`), la misma
pregunta de `$AC26` y media pregunta de `$B24A`. El orden real de las ramas hay que tomarlo de `$93CB_4`: lo de
arriba es el reparto de responsabilidades, no el camino.

### El turno (`$B3C4-$B4AE`, `$C41C`, `$C673`)

Antes: el `case 5` de `matchMainLoop` (unas 125 líneas con `turn:`, `ballJustOut:`, `search:`, `skip:`), seis
trozos `$93CB_n` y 30 métodos de una comparación.

Después:

```java
void turn() {
   code.enter(0xB3C4);
   Player player = inTurn(0xB3C4);
   if (player.y() < 22) {
      player.halt();
      if (game.match.state(at).equals(Match.State.HALF_END))
         game.roster.leave(player);
   } else if (!busy(player)) {
      Match.State state = game.match.state(0xB45B);
      if (state.contested())
         live();
      else
         offPlay(player, state);
   }
   advance();
}
```

Cuidados: `live()` puede cortar la tarea sin `advance()` (cuando `referee()` devuelve `false`); una acción en
curso (`busy` por la acción) va a `live()` y no al final; `Match.State.HALF_END` (valor 1) no existe hoy como
constante.

## 2.5 Commits

Cada uno con `oop-vtanda.sh` (r4), `other-recordings.sh` (r1, r2, r3, penal2), los modos cortos de la aleatoria
que se indican y un mutante detectado. "Líneas" es lo que hay hoy; "neto" = 1,1 × instrucciones − líneas.

### Preparación (parte 1)

| # | commit | neto | depende de | qué lo prueba |
|---|---|---|---|---|
| A | el menú sale de `Match` a `Competition` y `Squad` (hallazgo 1) | -8 | nada | las cinco grabaciones; modo `prepareMatch` |
| B | `Ball.Out` y las operaciones de la pelota; `Chaser` y `Ai` usan `ball.speed()` (hallazgo 3) | -10 | nada | las cinco; modos `restart`, `taker`, `chaser` |
| C | `Roster` con `first(...)` y los siete recorridos con `DJNZ` de `Ai`, `Chaser` y `Match` (hallazgo 4) | -15 | nada | las cinco; los 13 modos. Medir tiempo |
| D | `Match.Mode`, `Role.takesRestart()`, `Keeper.tryToSave()` sin argumento, `takeFireOrder` a `Restart` y `Player` (hallazgos 6 y 7) | +5 | nada | las cinco (r2 y penal2 son modo 3); el modo 1 solo la aleatoria |

### Las tareas

| # | commit | Z80 | líneas, instr. | neto | depende de | grabaciones y aleatoria |
|---|---|---|---|---|---|---|
| 1 | `Ball.toCentre()`, `Match.releasePlayers()` | `$BA49-$BACD` | 178, 57 | -115 | B | las cinco; `-Dslot=7`. Sin correr: `$BA80-$BA84`, `$BAB8` |
| 2 | `Player.refreshFitness()` | `$BAEA-$BB29` | 106, 31 | -72 | — | las cinco |
| 3 | `Ai.turn()`: compuerta, `offPlay`, `advance`, `Player.walkOff`; el turno pasa de `Match` a `Ai` | `$B3C4-$B3DC`, `$B42A-$B4AE` | 380, 75 | -295 | C | las cinco; `-Dslot=6`. El túnel (`$B47B-$B49F`) solo en r4 |
| 4 | `live`, `decider`, `humanMoved` | `$C41C-$C445`, `$C673-$C6BF` | 235, 50 | -180 | 3 | las cinco; `-Dslot=6`. `$C694-$C6AA` solo en r4 |
| 5a | `Restart.judge()`: salida por la línea y por el fondo, quién saca, `staleRoles` | `$C446-$C594` | 650, 150 | -485 | B, C, 4 | las cinco; `-Dslot=6`. Sin correr: `$C478-$C481` (muerto), `$C4DE`, `$C508-$C513`, `$C51E`, `$C563` |
| 5b | falta: penal y tiro libre | `$C59A-$C613` | 229, 50 | -175 | 5a | tiro libre en r4, penal solo en penal2 (25 instrucciones); `-Dslot=6`. Sin correr: `$C5DD`, `$C5F6`, `$C5FE`, `$C60E` |
| 6 | `Player.celebrate()` | `$D178-$D222` | 339, 71 | -261 | 3 | r4 (dos festejos), penal2; `-Dslot=6`. Sin correr: `$D1A2-$D1A4` |
| 7a | `Match.step()`, público, tabla de fases, `afterGoal` | `$B710-$B75D`, `$BA29-$BA48` | 188, 40 | -144 | 1 | las cinco; `-Dslot=7` |
| 7b | `inPlay`, `endHalf`, `goal` | `$B973-$BA28` | 351, 78 | -265 | 7a, B | goles en r4; fin del tiempo solo en r4; `-Dslot=7`. Sin correr: `$B980` |
| 7c | `awaitKickOff`, `kickOff`, `Player.settled`, `Camera.arrived` | `$B7C7-$B8B5` | 442, 99 | -333 | 7a, 2, D | las cinco (saque inicial); `-Dslot=7` |
| 7d | `halfEnd`, `swapSides`, `fullTime`, `newHalf` | `$B8C7-$B972` | 345, 80 | -257 | 7a | **solo r4** (72 instrucciones del paso corren solo ahí); `-Dslot=7`. Sin correr: `$B90D-$B924` (alargue), `$B92D-$B931` |
| 8a | `Player.canTakeCommand`, `takeCommandFrom`, con adaptadores | `$B24A-$B298` | 110, 32 | -75 | D | r1, r3, r4 (hay humano); r2 y penal2 por `$B11E`. `-Dslot=2 -DtaskRange=B0E8-B2DD` |
| 8b | `Match.orders()`, `Player.obey`, `challengeBall`, `claimCommand`, `Player.Order` | `$B0E8-$B1D6` | 533, 103 | -420 | 8a, C | las cinco. `-Dslot=2 -DtaskRange=B0E8-B2DD` |
| 8c | `passCommand`, `passCommandIfHidden` | `$B1D7-$B2DD` | 394, 85 | -300 | 8b | las cinco. `-Dslot=2 -DtaskRange=B0E8-B2DD` |
| 9a | `Roster.assign` y dónde aparece; `inZone` y `formationPlace` de `Ai` a `Roster` | `$AD6C-$ADED` | 206, 54 | -130 | C, 2, tanda 5 | las cinco. `-Dslot=5 -DtaskRange=ABBC-ADEF` |
| 9b | `Roster.rotate()`, `spare`, `enter` | `$ABBC-$ABE4`, `$AC9C-$ACE5` | 217, 51 | -160 | 9a | las cinco. Sin correr: `$ACC4`. `-Dslot=5 -DtaskRange=ABBC-ADEF` |
| 9c | `balance` | `$ABE5-$AC99` | 341, 71 | -263 | 9b | las cinco. Sin correr: `$AC56-$AC5A`. `-Dslot=5 -DtaskRange=ABBC-ADEF` |
| 9d | `replace`, el 7 al medio | `$ACE7-$AD69` | 335, 76 | -250 | 9b | las cinco. `-Dslot=5 -DtaskRange=ABBC-ADEF` |
| 9e | `leave`, `appear` | `$B3DF-$B428`, `$B75E-$B7B6` | 242, 68 | -167 | 9a, 3, 7c | `leave` solo en r4; `-Dslot=6` y `-Dslot=7` |
| 10 | `Match.clock()`, `Squad.drainAll()` | `$7DD6-$7E12`, `$BF11-$BF2A` | 200, 44 | -150 | tanda 8 | las cinco. `-Dslot=4 -DtaskRange=7DD6-7E12` |
| 11 | limpieza: adaptadores sin uso, trozos `$93CB_n` que queden, `Dead.java` | | | (S) -60 | todos | las cinco |

Suma de las tareas: **-4.500** (más la limpieza). Preparación: -28.

Orden recomendado: A, B, C, D; 1, 2; 3, 4, 5a, 5b, 6; 7a a 7d; 8a a 8c; 9a a 9e; 10; 11. Los bloques 7, 8 y 9 no
dependen entre sí (salvo 9e) y se pueden repartir entre agentes si no tocan el mismo trozo de `matchMainLoop`.

Cada commit que convierte una rutina con llamadores de registros deja en `Emlyn` el adaptador de dos o tres líneas
de siempre; el commit 11 saca los que queden.

## 2.6 Lo que ninguna prueba alcanza

Medido con `nightly/runs/emlyn-comp/pcs/` (las cinco grabaciones, reproducción fiel) contra las direcciones de
`pc()` de cada rango (C):

| qué | direcciones | instr. | commit |
|---|---|---|---|
| contar la espera para volver a mirar la salida | `$C478-$C481`, código muerto | 5 | 5a |
| saque de arco sin arquero en pantalla; sin quien saque | `$C4DE`, `$C563` | 2 | 5a |
| córner de arriba, y de abajo a la derecha | `$C508-$C513`, `$C51E` | 7 | 5a |
| penal a la izquierda; recortes del tiro libre | `$C5DD`, `$C5F6`, `$C5FE`, `$C60E` | 4 | 5b |
| festejo hacia el otro lado | `$D1A2-$D1A4` | 2 | 6 |
| alargue | `$B90D-$B924` | 13 | 7d |
| otro partido sin menú | `$B92D-$B931` | 3 | 7d |
| una rama del examen de juego | `$B980` | 1 | 7b |
| pelota al medio con Y = 0; una rama de soltar | `$BA80-$BA84`, `$BAB8` | 4 | 1 |
| equilibrio con el segundo equipo sobrado; último de los 22 | `$AC56-$AC5A`, `$ACC4` | 4 | 9c, 9b |
| falta por pausa más B | `$DDFA-$DE2D` | 20 | 5b (decisión 7) |

Son 45 instrucciones de 1.374 dentro de lo que se convierte, más las 20 de la falta.

**Qué alcanza cada prueba (C).** Medido el 2026-12-25 con `-Dcoverage` sobre `cd5bb00` (20.000 corridas por modo nuevo, semillas 13 y 31; los 13
modos de antes, con una copia instrumentada). Las instrucciones son las direcciones de `pc()`; la última fila ya está convertida.

| tarea | instr. | 13 modos | con los nuevos | grabaciones | ninguna |
|---|---|---|---|---|---|
| turno: compuerta, fuera de juego, avance | 69 | 53 | 69 | 69 | 0 |
| turno en juego y quién decide | 50 | 50 | 50 | 50 | 0 |
| árbitro | 200 | 195 | 195 | 182 | 5: `$C478-$C481` |
| festejo | 71 | 68 | 71 | 69 | 0 |
| paso del partido | 302 | 204 | 302 | 285 | 0 |
| pelota al medio y soltar | 57 | 46 | 57 | 53 | 0 |
| cualidades por cansancio | 31 | 31 | 31 | 31 | 0 |
| órdenes y mando | 220 | 194 | 220 | 220 | 0 |
| plantel: rotar | 252 | 240 | 252 | 248 | 0 |
| plantel: el que sale (`$B3DF-$B428`) | 40 | 0 | 40 | 40 | 0 |
| plantel: aparecer con Space (`$B75E-$B7B6`) | 37 | 0 | 37 | 37 | 0 |
| reloj y energía | 44 | 0 | 44 | 44 | 0 |
| falta por pausa más B | 20 | 0 | 20 | 0 | 0 |
| `Squad.drain` (`$BB79-$BBA7`) | 30 | 29 | 30 | 29 | 0 |
| **total** | **1.423** | **1.110** | **1.418** | **1.357** | **5** |

**`$C478-$C481` es código muerto (C).** El `JP P` de `$C475` mira el signo, y `RLCA` no lo toca: queda el del `AND A` de `$C462`, que es 0 porque
ahí A = 0. Nadie más salta a ese trozo. No se convierte; `OUT_RECHECK_COUNTDOWN` vale siempre 10, y `recheckPending` es siempre verdadero.

**Modos** (`batch6.sh <copia> 13 20 14-20`, contra `roles/short-tasks.base`; los 13 de antes siguen contra `short.base`). La corrida corta, 1.000 por modo, ya pasa por las 1.418:

| modo | qué cubre |
|---|---|
| `-Dslot=2 -DtaskRange=B0E8-B2DD` | órdenes, muchas pendientes |
| `-Dslot=5 -DtaskRange=ABBC-AE62` | plantel, con jugadores que faltan entrar |
| `-Dslot=6 -DhalfEnd` | turno con la pelota detenida: fin de tiempo, túnel, festejo |
| `-Dslot=7 -DmatchStep -Dkeys` | saque inicial, Space, reloj al final del tiempo, gol |
| `-Dslot=7 -DhalfEnd -Dkeys` | alargue, menú, otro partido |
| `-Dslot=4 -Dkeys` | pausa más B, falta |
| `-Dslot=4 -Dclock` | reloj sin pausa y energías distintas por jugador: ve un índice equivocado |

**Regla.** No se convierte una instrucción que ninguna prueba ejecuta: primero se la alcanza con la aleatoria. El
corte de r1 era justo eso, una rama convertida que ninguna grabación había recorrido.

**Frágil aunque corra:** `7d` (fin del tiempo, cambio de lado, fin del partido) y el túnel dependen de una sola
grabación, r4. Un mutante por cada rama de `7d`.

---

# Decisiones de Fernando

**Aprobado el 2026-12-25**, con las recomendaciones de abajo y la clase `Command` para el mando (punto 3): los commits 8a a 8c
ponen ahí lo que 2.3 reparte entre `Player`, `Ai.handOverControl` y el saque.

1. **El turno, en `Ai` o en `Match`.** Recomiendo `Ai`: ya tiene la mitad (vueltas, períodos, despacho) y `Match`
   queda con el partido. Cuesta cambiar `match.` por `ai.` en 40 sitios.
2. **Sacar el menú de `Match`** a `Competition` (`prepare`, `result`) y `Squad` (`showLineups`). Recomiendo sí,
   y primero: es mudanza y deja a `Match` en unas 380 líneas antes de recibir el paso del partido (terminaría
   cerca de 900).
3. **El mando: en `Player` o en una clase `Command`.** Es la única clase nueva en discusión y hace falta decidirla
   recién en el commit 8a.
   - *En `Player`* (propuesta de este análisis): no suma clases, pero `Player` llega a unas 1.650 líneas y las reglas
     siguen en tres lugares: `Player` (al que lleva la pelota, a mano, al que se ve), `Ai.handOverControl` con las
     esperas por equipo (`SWITCH_COOLDOWNS`) y el reparto del saque en `Match`.
   - *`Command`* (recomendación al revisar): qué jugador maneja cada equipo, con todas las reglas de traspaso, las
     esperas y el reparto; unas 250 líneas. No va en `Player` porque la regla compara a los siete lugares y la espera es
     del equipo: ningún jugador puede ser el dueño. Es la misma razón de `Roster`.
4. **Cobrar la reanudación en `Restart`** y no en una clase `Referee`. Recomiendo `Restart` (llegaría a unas 820
   líneas): cobrar escribe sus celdas y es el comienzo de lo que ya ejecuta.
5. **`Roster` se lleva la formación y la zona** (`formationPlace`, `inZone`), que la tanda 5 destina a `Ai`.
   Recomiendo sí: son datos del plantel y los usan cinco lugares.
6. **El código que ninguna prueba alcanza.** Ya no es una decisión: quedan 10 instrucciones (2.6) y se agregan a la
   aleatoria antes de convertirlas.
7. **La falta por pausa más B** (`$DDFA-$DE2D`). Se había dejado afuera porque no corría nunca; ahora la aleatoria la
   ejecuta entera. Recomiendo convertirla con 5b: usa `Ball.dieAt` y desaparece el segundo escritor de `0x81`.
8. **`Entity.get`/`set` protegidos** cuando no queden los 16 usos de afuera. Recomiendo sí, al final (commit 11):
   es lo que impide que vuelva a pasar lo del joystick.

## Lo que no pude determinar

- Si `Player.collide` usa `actionCode() == 11` a propósito (un valor de acción inventado por la aleatoria rompería
  `Action.values()[...]`).
- Si `Roster.first` con lambdas cambia el tiempo de las pruebas.
- Los netos: son estimados a 1,1 líneas por instrucción; el error por commit puede ser de ±30 %.

## Neto y qué se reusa

Este documento no cambia código. Lo propuesto: unas -4.530 líneas, una clase nueva (`Roster`, ya aceptada) y
`Command` (aceptada). Se reusan la tabla por índice de `Ai.conducts` (para las fases), el molde de `Match.State` (para
`Ball.Out` y `Match.Mode`), el de `Player.QuickTurn` (para `Order`), `Match.contestBall` como forma de las tareas
que recorren, `Match.betweenTicks`, `Match.startTimer`/`timerLeft`, `Camera.hides`, `Squad.drain` y los
adaptadores de `Emlyn`.

---

# Hecho: la preparación (A a D)

Fecha: 2026-12-25.

| commit | qué | neto | mutantes detectados |
|---|---|---|---|
| `00a095e` | A: armar el partido y anotar el resultado, en `Competition`; las formaciones, en `Squad` | -2 | qué lado es humano: r4, cuadro 7.793 |
| `35bbd4f` | B: `Ball.Out`, `dieAt`, `attendOut`, `placeWhereOut`, `kickerLocked`, `touchCooldown`; nadie de afuera lee sus celdas | +40 | atender la salida, falta, bloqueo del que pateó: r4, cuadros 12.105, 24.945 y 12.125 |
| `fcccd8c` | C: `Roster.first` y los nueve recorridos con `DJNZ` | -49 | un lugar de menos, registro sin mover: r4, cuadro 8.825 |
| `2a2b2b2` | D: `Match.Mode`, `Match.skillLevel`, `Role.takesRestart`, `Keeper.tryToSave()`, `takeFireOrder` en `Restart` y `Player` | +17 | demostración: r1, cuadro 1.859 y r4, 35.862; enfrentados, 8.839; quién reanuda, 11.314; orden sin gastar, 50.803 (r4); máscara de la orden de disparo: solo el modo del arquero, 4 de 4.000 |

Neto **+6** (estimado: -28): lo que ahorran los recorridos lo gastan los accesos con nombre de la pelota (B: +40, estimado -10).

**Diferencias con el diseño**

- `Roster.first` recibe `game::IX` o `game::IY`: no hizo falta el enum `Register`. Eran nueve recorridos con `DJNZ` y no siete
  (faltaban `Chaser.laneBlocked` y `Restart.receiver`).
- La cabecera del recorrido la cobra quien llama, como decía 2.2, y el registro se carga justo después de su marca. Cargarlo antes hace
  fallar r4 en el cuadro 9.802: la interrupción cae en `$D5BC` y ve `IY` adelantado.
- `Ball.Out` tiene solo lo que hoy se usa (`isPending` y los valores con nombre); `isFoul` y los demás entran con la tarea que los pregunte.
- `Match.skillLevel` no estaba en el diseño: junta el "10 en demostración, si no la opción" que `Ai` y `Chaser` tenían repetido.

**Comprobado:** cada commit con r1, r2, r3, penal2, r4 (71.451 cuadros, 0 emulados) y la aleatoria corta igual a la base; D, además, con los
modos 14 a 20. Al final, los 20 modos con las semillas 13 y 31 sobre `2a2b2b2`: 40 corridas de 20.000, 0 difieren. Las lambdas de
`Roster.first` no cambian el tiempo: r4 tarda 82 a 83 s en los cuatro pasos.
