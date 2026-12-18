# Abstracciones candidatas de Emlyn

Documento consolidado (fase 5, 2026-12-18) para pasar el juego a objetos con `lift`. Describe; no transforma: no hay clases ni campos nuevos en la fuente.

## Cómo leerlo

- **Fuente anotada:** `translator/src/annotated/java/com/fpetrola/z80/minizx/emulation/Emlyn.java`. Cada método lleva en la primera línea de su comentario la dirección original (`// $A04B: ...`) y una etiqueta `@abstraccion <Nombre>`; cada constante, lo mismo en su comentario. El mapa dirección → nombre sale con `grep`.
- **Tablas completas:** `abstracciones-tablas.md`, generado por `emlyn-tools/tablas.py` desde esas etiquetas (no se edita a mano). Por abstracción: todos los métodos (dirección, nombre, certeza, qué hace) y toda la memoria (dirección o desplazamiento, constante, clase, certeza, contenido), con columnas fijas. Lo que sigue acá es la lectura: qué es cada abstracción, su estado principal, su comportamiento principal, con quién se relaciona y qué tan segura es.
- **Certeza:** sin marca = lo muestra el código y corrió en la grabación r4; **I** = incierto (en la fuente dice `INCIERTO` y qué falta). En las reglas de la IA, **C** = leída y su rama corrió; **I** = leída sin corrida o con un detalle sin entender.
- **Unidades:** X en el mundo de 16 bits, 1 unidad = 2 píxeles (0 a 604); Y en líneas de pantalla; direcciones 0x00 arriba, 0x20 derecha, 0x40 abajo, 0x60 izquierda, de a 0x10 (la pelota de a 0x08); 50 ticks = 1 segundo del reloj.

## Mapa

| Clase candidata | Etiquetas en la fuente | Métodos (inciertos) | Constantes | Qué es |
|---|---|---|---|---|
| `Jugador` | `Jugador` | 86 (12) | 29 | una de las 7 entidades en pantalla: posición, rumbo, velocidad, acción, rol |
| `Pelota` | `Pelota` | 159 (41) | 30 | la entidad 7: poseedor, patada, pique, arco, toma y disputa |
| `Equipo` / `Plantel` | `Plantel`, `Equipos` | 62 (5), 50 (17) | 19, 7 | los 22 jugadores del partido y su ventana de 7 entidades; los 8 equipos del menú |
| `Partido` | `Partido`, `Planificador` | 84 (15), 6 (0) | 12, 4 | la interrupción, el bucle de 8 tareas, la máquina de `MATCH_STATE`, el reloj |
| `Arbitro` | `Arbitro`, `Reanudacion` | 77 (11), 42 (7) | 1, 7 | por dónde salió la pelota, quién saca y cómo |
| `Rol` (IA) | `IA`, `IA.Turno`, `IA.Roles`, `IA.Perseguidor`, `IA.Poseedor`, `IA.Apoyo`, `IA.Marca`, `IA.Arquero`, `IA.Conduccion`, `IA.Nivel` | 294 (29) | 36 | qué hace cada jugador que no maneja un humano |
| `Control` | `Control`, `Control.Seleccion`, `Teclado` | 26 (6), 43 (1), 15 (0) | 8, 1, 1 | los 5 bits que pide un humano y a qué jugador se los da |
| `Choque` | `Choque` | 52 (11) | 0 | dos jugadores que se tocan: esquive, empujón, disputa, falta |
| `Camara` | `Camara` | 18 (0) | 5 | la X de la ventana y su objetivo |
| `Cancha` | `Cancha` | 64 (6) | 3 | el dibujo de las líneas; los límites están repartidos (ver ahí) |
| `Sprite` | `Sprite` | 46 (3) | 14 | pre-render, orden de profundidad y volcado de jugadores, pelota e indicador |
| `Sonido` | `Sonido` | 11 (2) | 5 | 6 canales con prioridad por el parlante |
| `Marcador` | `Marcador`, `Cartel`, `Pantalla` | 21 (4), 26 (1), 9 (1) | 10, 5, 1 | goles, reloj, nombres, la línea de mensajes de abajo |
| `Menu` | `Menu`, `MenuTexto`, `Opciones`, `Competencia` | 39 (4), 52 (4), 13 (1), 34 (14) | 8, 7, 11, 6 | el programa de menús, su texto, las opciones y la liga o copa |
| `Geometria` | `Geometria` | 24 (0) | 9 | distancia, dirección y posiciones de trabajo |

Total: 1.353 métodos públicos con nombre (1.158 confirmados, 195 inciertos) y 239 constantes.

## Relaciones

```
Menu ──llama──> Partido ──vuelve con resultado──> Menu (Competencia)
Opciones ──copiadas al empezar──> Partido, IA.Nivel, Pelota (taco, desvío), Plantel (habilidades)
Equipos (8, del menú) ──copySquadsToMatch──> Plantel (2 × 11 fichas)
Plantel ──asigna identidad a──> Jugador (7 entidades = ventana sobre 22) <──según── Camara
Partido.interrupción ──mitad de física──> Jugador.mover, Pelota.mover, Camara.seguir
                     ──mitad de dibujo──> Cancha, Sprite, Sonido, Control.leer
Partido.bucle (8 tareas) ──> orden de dibujo, toma de la pelota, Control.Seleccion, Cartel, Marcador, Plantel, turno de IA + Arbitro, Choque
Control (humano) ──joystick──> Jugador <──joystick── Rol (IA)        (mismo byte, misma física)
Pelota ──poseedor──> Jugador;  Pelota ──último toque / pateador──> Arbitro, Cartel (goleador)
Arbitro ──MATCH_STATE y ENTITY_STATE del que saca──> Partido, Reanudacion, Rol
RepartoDeRoles (cada 8 ticks) ──ENTITY_STATE──> Rol por jugador ──destino──> Conduccion ──joystick──> Jugador
Todos ──disparan──> Sonido (un byte por canal);  todos ──usan──> Geometria
```

Tres cosas atraviesan todo y `lift` las tiene que resolver antes que las clases:

1. **Estructura de arreglos.** Jugador y pelota no son registros: cada campo es un arreglo de 8 bytes y `IX` o `IY` = $935B + número de entidad. Un campo es un desplazamiento fijo (`ENTITY_*`); la pelota es el índice 7 de los mismos arreglos (`BALL_Y` = `ENTITY_Y` + 7).
2. **Dos hilos.** La interrupción (física y dibujo) y el bucle principal (decisiones) comparten esa memoria. El bucle se protege releyendo `TICKS` (`copyEntityIYPosition`, `snapshotEntityYs`) y con dobles buffers (`DRAW_ORDER_NEXT` / `DRAW_ORDER_READY`).
3. **Los registros son los parámetros**, y varias celdas de trabajo se comparten entre abstracciones: `POSITION_A`, `POSITION_B`, `DISTANCE`, `DIRECTION_TO_TARGET` (que la tarea del orden de dibujo usa de contador), `SCRATCH_ENTITY`, `SCRATCH_VALUE`.

## Jugador

**Qué es.** Una de las 7 entidades (0 a 6) que se ven. No es un jugador fijo: el plantel le cambia la identidad cuando sale de cámara.

**Estado** (campos de entidad; los 29 están en las tablas):

| Campo | Constante | Contenido |
|---|---|---|
| −122, −98 | `ENTITY_Y`, `ENTITY_Y_FRACTION` | Y de la línea de arriba del sprite (los pies, 24 más abajo), punto fijo 8.8 |
| −114, −106, −90 | `ENTITY_X_LOW`, `ENTITY_X_HIGH`, `ENTITY_X_FRACTION` | X en el mundo |
| −82 | `ENTITY_DIRECTION` | rumbo, 8 valores |
| −53, −45 | `ENTITY_SPEED`, `ENTITY_SPEED_BANK` | velocidad 0 a 127 (tope 80 con la pelota); banco de tablas por cansancio y habilidad |
| −74 | `ENTITY_JOYSTICK` | lo que se le pide este ciclo: bits de `Control`. Es la única entrada de la física |
| −60 | `ENTITY_CONTROL` | bit 7 tiene el mando, bit 0 cuál jugador, bit 6 el mando lo ejerce la computadora (0x80 / 0x81 humano, 0xC1 jugador activo del rival) |
| −67 | `ENTITY_IDENTITY` | bit 7 = lado de la cancha de su equipo, bits 0 a 6 = número (0 arquero … 10) |
| −37 | `ENTITY_STATE` | rol (tabla en IA); bit 7 = marca a la entidad n |
| −29, +44 | `ENTITY_ACTION`, `ENTITY_ACTION_TIMER` | acción: 0 correr, 1 pelota en las manos, 2 a 7 y 10 arquero, 8 salto, 9 saque largo, 11 barrida, 12 media altura (**I**), 13 festejo, 14 caído |
| +28, +36 | `ENTITY_HEIGHT`, `ENTITY_JUMP_PHASE` | salto: altura y fase de la curva `HEIGHT_STEPS` |
| 0 | `ENTITY_ORDER` | orden pendiente del disparo sin pelota (bit 7, dirección, espera) |
| +7, +14, −14 | `ENTITY_FIRE_HELD`, `ENTITY_QUICK_TURN`, `ENTITY_TURN_COOLDOWN` | disparo retenido; paso al costado; espera entre giros |
| +21, +58 | `ENTITY_TACKLE`, `ENTITY_ACCELERATION` | cualidades que salen de la energía de la ficha |
| +51 | `ENTITY_FROZEN` | la IA le sacó el mando al humano en una reanudación; el indicador parpadea |
| −7 | `ENTITY_SIDESTEP` | gambeta en curso de un jugador de la computadora |
| +65, +73, +82, +90 | `ENTITY_SPRITE_*` | de `Sprite` |

**Comportamiento** (mitad de física de la interrupción, una vuelta por entidad de la 6 a la 0: `beginEntityPhysicsLoop` $9E36 … `nextEntityInPhysicsLoop` $A15A):

| Paso | Métodos | Regla |
|---|---|---|
| Entrada | `testEntityIsHuman` $9E59, `copyHumanControlsToEntity` $9E6C, `setPendingOrderFromJoystick` $9E92 | al humano se le copia `PLAYERn_CONTROLS`; soltar el disparo sin pelota deja una orden |
| Temporizadores | `testTurnCooldown` $9E97, `testActionTimer` $9EA6, `testTimedAction` $9EAF | las acciones 8 y 10 a 14 bloquean el joystick hasta que vencen |
| Disparo | `testFireHeld` $9ECA, `testFirePressed` $9F00 | con el disparo apretado no gira: las direcciones eligen el tipo de patada |
| Giro | `joystickAngleFromFacing` $9F69, `turnTowardDirection` $A012, `applyTurnStep` $A034, `startTurnCooldown` $9FF8 | ángulo entre lo pedido y el rumbo: 0 acelera; 45° gira un paso; 135° y 180° frenan y, parado, giran. Cada paso cuesta 16 de velocidad y una espera que crece con el cansancio; la media vuelta elige lado con R |
| Paso al costado | `countQuickTurnTap` $9FD7, `startQuickTurn` $9FE1, `activateQuickTurn` $9F4C, `restoreDirectionAfterQuickTurn` $9F26 | un toque de 1 o 2 ciclos a 90° con velocidad 32 o más: al soltar gira un paso hacia ese lado y vuelve al rumbo anterior cuando la animación llega a un cuadro dado (**I**: no se vio en pantalla; 9 corridas) |
| Velocidad | `accelerateEntity` $9F84, `brakeEntity` $9FB4, `testCoastingSpeed` $9F5F | tablas por cansancio; sin joystick y a 16 o más **sigue corriendo** |
| Movimiento | `moveEntity` $A04B, `moveEntityY` $A07B, `moveEntityX` $A0BF | paso por tabla (`Y_STEP_TABLE`, `X_STEP_TABLE`); la pelota usa la misma rutina. Es el único código que cambia posiciones |
| Límites | `testTopLimit` $A09C, `testEntityInLeftHalf` $A106, `testRightGoalLine` $A10C, `testLeftGoalLine` $A12B | Y entre `PITCH_TOP_LIMIT` y 168; fondos inclinados X = (187 − Y)/2 y X = 518 + Y/2; del estado 5 en adelante se cruzan |
| Salto y cuadro | `updateEntityJump` $A13F, `selectEntitySpriteFrame` $A682 | curva `HEIGHT_STEPS`; cuadro por rumbo y animación o por acción |

**Relaciones.** Recibe el joystick de `Control` o de un `Rol`; su identidad es una ficha del `Plantel`; `Pelota` lo referencia como poseedor; `Sprite` lo dibuja.

**Para objetos.** `Jugador.avanzar(orden)`; con `Pelota` comparte `mover()` (una superclase `Movil`). La identidad sería una referencia a `FichaJugador`, no un byte.

**Abierto.** Qué muestra en pantalla cada acción y el paso al costado (no hay captura).

## Pelota

**Qué es.** La entidad 7. Se mueve con `moveEntity`; todo lo demás es propio. La física está en la interrupción; la toma, en la tarea 1 del bucle.

**Estado:**

| Dirección | Constante | Contenido |
|---|---|---|
| $9296 | `BALL_OWNER` | 0 a 6 = entidad que la lleva; 0xFF suelta; 0xC0 recién pateada |
| $92E8, $92F0, $92F8 | `BALL_Y`, `BALL_X_LOW`, `BALL_X_HIGH` | posición |
| $9310, $932D | `BALL_DIRECTION`, `BALL_SPEED` | 16 rumbos; 0 a 255 |
| $937E, $9386 | `BALL_HEIGHT`, `BALL_BOUNCE_PHASE` | altura 0 a 50; fase 0 a 39 del pique (20 = arriba o reposo) |
| $9299, $929A | `KICK_POWER`, `KICK_TYPE` | carga de la patada (tope 28) y bits adelante, atrás, izquierda, derecha |
| $92CE, $92CF | `COMPUTER_KICK_DIRECTION`, `COMPUTER_KICK_POWER` | lo que decidió la IA para la patada |
| $929E | `BALL_TOUCH_COOLDOWN` | ciclos sin toma después de una patada (5) o un toque (3) |
| $92A8 a $92AC | `BALL_OUT`, `BALL_OUT_X`, `BALL_OUT_Y`, `BALL_OUT_HEIGHT` | 0 adentro, 0xFF salió, 0x7F atendida, 3 palo, 0x81 falta |
| $92C8, $92AD, $92CD | `LAST_TOUCH_IDENTITY`, `LAST_KICKER_IDENTITY`, `KICKER_LOCKOUT` | último toque (para el árbitro), pateador (el goleador), y veda del que acaba de patear |
| $B0C9, $B066 | `CHALLENGE_RANDOM_MASK_OPERAND`, `REACH_VARIANT_OPERAND` | operandos automodificados de la disputa y del alcance |

**Comportamiento:**

| Paso | Métodos | Regla |
|---|---|---|
| Llevada | `carryBallWithOwner` $A1C0, `ballHeightAboveOwner` $A23A, `placeBallAtOwner` $A250 | copia rumbo y velocidad del poseedor (tope 80) y se ubica delante; a 40 o más de altura sobre él, la pierde |
| Carga | `testOwnerFire` $A261, `kickClassFromJoystick` $A20B, `accumulateKickPower` $A28C | +3 de potencia por ciclo y se acumulan los bits de dirección relativos al rumbo |
| Patada | `releaseKick` $A2B9, `kickSpeedFromPower` $A2C5, `selectKickHeight` $A2E2, `setKickLoft` $A347, `releaseBallAsKicked` $A351 | velocidad = potencia × 4 + 48 + la del jugador; adelante rasante, atrás globo, nada media altura; la altura es la fase inicial del pique |
| Desvío | `testKickSideBits` $A35D, `testSwerveOption` $A368, `swerveFullStep` $A378, `swerveSmallStep` $A38D, `swerveWideStep` $A396 | humano con un costado apretado, según la opción $7FE0 (KICK DIRECTIONS): 16 fijo, o 24 si sigue apretando ese costado y 8 si no (**I**: 2 corridas hasta la opción, que valía 0) |
| Taco | `testBackHeelOption` $A2F6, `backHeelSpeed` $A2FC | adelante y atrás juntos con la opción $7FE8 (**I**: no corrió) |
| Saque largo | `testOwnerLongThrowAction` $A1E6, `releaseBallAtFullSpeed` $A1F4 | el arquero en la acción 9 la suelta a 255 cuando su temporizador llega a 3 |
| Fuera | `testBallInsidePitch` $A3CA, `recordBallOut` $A40D | Y fuera de 65 a 165 o X más allá de un fondo inclinado; anota dónde salió |
| Arco | `testCrossbarHeight` $A438, `testBallRisingAtCrossbarTop` $A44B, `testBallFallingAtCrossbarBottom` $A475, `testGoalposts` $A47E, `markPostRebound` $A4B4 | palos en Y 92 a 96 y 127 a 131, travesaño en altura 24 a 29; el canto de arriba rebota una pelota que baja y el de abajo una que sube |
| Red | `testBallInNet` $A4BF, `clampBallYInsideNet` $A4CA, `testNetRoof` $A511 | después del gol queda encerrada |
| Pique y giro | `advanceBallBounce` $A527, `reboundFromGround` $A552, `advanceBallSpin` $A57D | cada pique vuela la mitad; no gira en manos del arquero |
| Toma (tarea 1, $AE63) | `testEntityMayTouchBall` $AE88, `testEntityIsRestartTaker` $AE9D, `testBallAtFeet` $B04F, `giveBallToEntity` $AF89, `recordLastTouch` $AFB5 | la primera entidad con la pelota al pie la toma; en una reanudación solo el que saca; el arquero no pasa por acá |
| Disputa | `resolveChallenge` $B09A, `drainBothChallengers` $B0AB | contra un poseedor: azar (R) más cansancio y cualidad; cuesta energía a los dos |
| Barrida | `slideTackleChallenge` $AEFA, `randomSlideOutcome` $AF15, `knockBallLoose` $AF1B | disputa con menos azar; si gana, 1 de cada 4 se la queda y el resto la golpea (**I**: 3 corridas, ninguna ganada) |
| Media altura | `testMidHeightWindow` $AF23, `strikeBallSpeed` $AF4E | acción 12 con la pelota entre 13 y 22 de altura: golpe en su rumbo (**I**) |
| Rebote | `testBallComingAtPlayer` $AFF9, `reboundDirectionFromJoystick` $B009, `loftReboundFromHead` $B03B, `deflectBallOffPlayer` $AF3D | pelota alta de frente: sale hacia donde pide el joystick, o al azar (**I**: 1 corrida) |
| Pateador | `testToucherSideAgainstCameraHalf` $AFC2, `storeLastKicker` $AFE3 | un toque pasivo del que está de un lado no lo anota como pateador (**I** cuál lado) |

**Relaciones.** Poseedor = `Jugador`; `Arbitro` lee `BALL_OUT` y el último toque; `Cartel` lee el pateador; `Camara` la sigue; la IA patea escribiendo las mismas celdas que el humano.

**Para objetos.** `Pelota` con `patear(potencia, tipo, direccion)`, `picar()`, `salio()`; las reglas del arco y de la red son de `Cancha`; la disputa, de un `Duelo` entre dos jugadores.

**Abierto.** El penal dentro de la física (`testPenaltyState` $A17B y siguientes: no corrió); la diferencia fina entre último toque y pateador.

## Equipo y Plantel

**Qué es.** `Plantel` (del partido): 2 equipos de 11 fichas, y la regla que decide cuál de los 22 ocupa cada una de las 7 entidades. `Equipos` (del menú): los 8 equipos con 16 jugadores cada uno, de donde se arma el plantel.

**Estado:**

| Dirección | Constante | Contenido |
|---|---|---|
| $7E80 | `PLAYER_RECORDS` | 22 fichas de 13 bytes: nombre de 12 y habilidad (2 bits de velocidad, defensa y ataque) |
| $7FB4, $FFB4 | `PLAYER_ENERGY_HIGH`, `PLAYER_ENERGY_LOW` | energía de 16 bits por jugador, 99 al empezar |
| $92AE | `PLAYERS_ENTERED` | 22 bytes (número × 2 + equipo): 0 afuera, 0xFF en la cancha |
| $FCC0, $FCCB | `FORMATION_Y`, `FORMATION_X` | posición de formación por número |
| $AE4F, $AE59 | `ZONE_NUMBER_RANGES`, `CAMERA_ZONE_LIMITS` | qué números corresponden a cada una de las 5 zonas de cámara |
| $9283 | `FIRST_TEAM_SIDE` | qué lado tiene el primer equipo; se invierte en el entretiempo |
| $9272, $9273, $92D6 | `ATTACKING_SIDE`, `CAMERA_ZONE`, `TEAM_COUNTS` | trabajo del reciclado |
| $7602, $7682, $76CA | `TEAM_LIST`, `PLAYED_BY_NAMES`, `SQUADS` | menú: 8 × 16 bytes (nombre y tabla de la liga), quién maneja cada equipo, 8 × 0xD0 bytes de plantel (nombres, habilidades, FIT, MAT, GLS, formación) |

**Comportamiento:**

| Paso | Métodos | Regla |
|---|---|---|
| Reciclado (tarea 5, $ABBC) | `beginRosterScan` $ABC3, `testEntityRecyclable` $ABC9, `testEntityBelongsToZone` $ACE7, `pickPlayerNumberForZone` $AD27, `assignPlayerToEntity` $AD6C | una entidad sin mando, en estado libre y fuera de cámara pasa a ser otro jugador de la zona que se ve, elegido al azar entre los que no están en pantalla. 123 veces en r4 |
| Dónde aparece | `testFormationInLeftHalfOfWindow` $AD87, `placeAtLeftCameraEdge` $ADA1, `placeAtRightCameraEdge` $ADBD, `placeEntityAtFormationPosition` $ADC7 | en su posición de formación; si esa cae dentro de la ventana, en el borde más cercano que esté dentro de la cancha |
| El 7 en el medio | `testEntityIsForward` $ACF2 … `nextEntityInNumber7Search` $AD15 | en la zona del medio, la entidad de un delantero fuera de cámara pasa a ser el número 7 si no está en pantalla (510 búsquedas) |
| Cerca de un fondo | `testCameraNearGoalEnd` $ABE5, `countTeamsOnScreen` $AC03, `chooseTeamToReinforce` $AC47 | cuenta entidades por equipo y pasa una del que sobra al que falta (**I**: 1 corrida; no es fuera de juego) |
| Entrada | `testTeamsEntering` $AC9C, `sendPlayerOntoPitch` $ACC6 | antes del saque entra un jugador cada 30 ticks |
| Energía | `refreshEntityFitness` $BAEA, `drainPlayerEnergy` $BB79, `drainAllPlayersEveryHalfMinute` $BF11 | baja en cada disputa y cada 30 segundos; umbrales 75, 50, 30, 15 más la habilidad dan aceleración, disputa y velocidad máxima |
| Del menú al partido | `copySquadsToMatch` $6DBC, `copyLineupToMatch` $6D1C | arma las 22 fichas en el orden de la formación |
| Edición | `showEditTeamScreen` $67B6, `editTeamLoop` $6859, `inputName` $693C | EDIT TEAM (**I** en habilidad y formación) |

**Relaciones.** Da identidad a `Jugador` según `Camara`; `Competencia` actualiza `SQUADS` y `TEAM_LIST` después de un partido.

**Para objetos.** `Equipo` (nombre, 11 `FichaJugador`: nombre, habilidad, energía, goles) y `Plantel.entidadPara(zona)`. La ventana de 7 es una optimización del Z80: un `lift` podría simular los 22, pero cambiaría el juego (hoy un jugador que no se ve no existe y reaparece en su puesto).

**Abierto.** La tabla de la liga dentro de `TEAM_LIST` (no hubo liga en r4).

## Partido

**Qué es.** El partido es una subrutina del menú (`callMatchFromMenu` $93C3 → `enterMatch` $93CC; vuelve por `leaveMatch` $9534 con E = cómo terminó y BC = goles). Tiene dos motores y una máquina de estados.

**Estado:**

| Dirección | Constante | Contenido |
|---|---|---|
| $92A0 | `MATCH_STATE` | tabla abajo |
| $9280, $9281 | `TICKS`, `ISR_PHASE` | reloj del partido (1,5 por interrupción); mitad de dibujo o de física |
| $92C7, $925C | `PAUSE_STATE`, `QUIT_REQUESTED` | pausa (Caps Shift); salir (T) |
| $9295, $94DF, $94EF | `CURRENT_TASK`, `TASK_TIMING`, `TASK_ADDRESSES` | planificador |
| $92A3, $92A4, $9282 | `CLOCK_MINUTES`, `CLOCK_SECONDS`, `HALF_MINUTES` | reloj y duración |
| $9253 | `SCORE` | 2 bytes; se intercambian en el entretiempo |
| $92A6, $92C4, $92C5, $92C6 | `KICKOFF_SIDE`, `TIMER_START`, `EXTRA_TIME`, `ROSTER_FROZEN` | |
| $9251, $9249, $924B | `ISR_SAVED_SP`, `MENU_RETURN_ADDRESS`, `MENU_SAVED_SP` | pilas |

**Interrupción** (`interruptVectorJump` $FCFC → `matchInterruptHandler` $963E, 8.937 corridas): `saveRegistersAndTestPause` $9640, `advanceTicks` $9650, `toggleIsrPhase` $965C. Mitad de dibujo: pre-render de 3 sprites, cancha, 8 sprites, sonido, pausa y controles (`finishMatchInterrupt` $9A2C). Mitad de física (`beginPhysicsHalf` $9E2F): jugadores, pelota, cámara, y la preparación del dibujo siguiente.

**Planificador** (`matchMainLoop` $93CB: las 8 tareas terminan en `JP $94AA`, así que quedaron en un solo método de 2.300 líneas y 58 piezas privadas `$93CB_n`):

| Tarea | Dirección | Período (ticks) | Qué hace | Abstracción |
|---|---|---|---|---|
| 0 | $AB5A | 12 | orden de dibujo por profundidad | `Sprite` |
| 1 | $AE63 | 3 | toma y disputa de la pelota | `Pelota` |
| 2 | $B0E8 | 3 | órdenes del disparo sin pelota y cambio de jugador | `Control.Seleccion` |
| 3 | $C25E | 12 | cartel de abajo | `Cartel` |
| 4 | $DE30 | 9 | marcador, reloj y teclas de pausa | `Marcador` |
| 5 | $ABBC | 3 | entrada y reciclado de entidades | `Plantel` |
| 6 | $B3C4 | siempre | jugador en turno: árbitro, roles y la rutina de su rol | `IA`, `Arbitro` |
| 7 | $BF2B | 6 | choques y el paso del árbitro (`refereeStep` $B710) | `Choque`, `Partido` |

**`MATCH_STATE`** (bit 7 = se puede disputar la pelota; bit 6 = la cámara la sigue; nibble bajo = `ENTITY_STATE` del que ejecuta la reanudación):

| Valor | Qué es | Quién lo pone | Sale a |
|---|---|---|---|
| 0 | antes del saque del medio; los equipos entran | `resetMatchVariables`, `resetStateForNewHalf` | 0xC0 |
| 0xC0 | en juego | `startPlay` $B837, `resumePlay` $CA60 | los demás |
| 1 | fin del tiempo: salen y se cambia de lado | `endHalf` $B996 | 0, o fin del partido (**I**) |
| 4 → 3 → 2 | gol: festejo, espera de 125 ticks, vuelta al medio | `startGoalCelebration` $BA17, `startGoalPause` $BA10, `returnToCentreAfterGoal` $BA33 | 0xC0 |
| 0xC5 | lateral | `storeRestartState` $C532 | 0xC0 |
| 0xC6 → 0xC7 | córner; el que saca ya apunta | $C532, `startCornerAim` $CA9D | 0xC0 |
| 0xC8 → 0xC9 | saque de arco (**I**: no corrió) | `placeGoalKick` $C4E1, `startGoalKick` $CC62 | 0xC0 |
| 0xCA | el arquero tiene la pelota | $BC3A | 0xC0 |
| 0xCB, 0xCC | tiro libre, penal (**I**: no corrieron) | `awardFreeKick` $C5E5, `awardPenalty` $C5CA | 0xC0 |

- **Saque del medio:** espera a que las 7 entidades estén quietas y la cámara llegue; 50 ticks después pone 0xC0, reparte el mando según `OPTION_GAME_MODE` y da la pelota al número 7 de `KICKOFF_SIDE`. Space saltea la entrada.
- **Fin del tiempo:** cuando salieron los 22 se intercambia `SCORE` y se invierte `FIRST_TEAM_SIDE`. Fin del partido y alargue: **I** (en r4 los 3 partidos se abandonaron con T).
- **Gol** (`scoreGoal` $B9D2): la pelota salió entre los palos (Y 94 a 128) con altura menor que 30.

**Para objetos.** `Partido` con un `Estado` por valor; el planificador es una lista de tareas con período; la interrupción partida en `fisica()` y `dibujo()`. Los dos hilos pasan a ser un paso de simulación y uno de decisión.

**Abierto.** Fin del partido, alargue, modos de juego 1 a 3.

## Arbitro y Reanudacion

**Qué es.** El árbitro decide qué pasó cuando la pelota sale o hay falta; la reanudación es lo que hace el que saca.

**Comportamiento del árbitro** (`decideRestart` $C48B, 1 de cada 8 ticks o apenas sale la pelota):

| Por dónde salió | Último toque | Reanudación |
|---|---|---|
| Y menor que 65 o desde 166 | cualquiera | lateral 0xC5 para el otro equipo |
| fondo, fuera de los palos o alta | el que defiende ese arco | córner 0xC6 (`awardCorner` $C501) |
| fondo | el que ataca | saque de arco 0xC8 (`awardGoalKick` $C4CA, **I**) |
| entre los palos y baja | — | gol |
| `BALL_OUT` = 0x81 | — | falta: penal dentro del área del infractor, si no tiro libre (`awardFoul` $C59A, **I**) |

`findRestartTaker` $C546 elige al primero del equipo que saca que no sea el arquero ni lo maneje un humano; `handBallToOtherTeam` $C576 invierte `LAST_TOUCH_IDENTITY` y toca el silbato. **Hay faltas** (`callFoulForTackle` $BFE7, una barrida al cuerpo del poseedor rival; no corrió) y **no hay fuera de juego**. Geometría: `testInsidePenaltyArea` $D67E, `testInsideAreaOrArc` $D67A (**I**), `testBeyondSlantedLine` $CC8E.

**Reanudación** (rutinas por `ENTITY_STATE`): 5 lateral (`aimThrowIn` $CA19), 6 y 7 córner (`kickCorner` $CABE), 8 colocar la pelota a los 100 ticks (`placeBallAtRestartSpot` $CC1A, **I**), 9 saque de arco, 11 tiro libre, 12 penal. Suelta la pelota cuando `RESTART_KICK_READY` $92D0 pasa a 1: un humano de su equipo aprieta el disparo (`testHumanFiresRestart` $D6B8) o pasa una espera al azar de 75 a 229 ticks (`testRandomDelayElapsed` $D3AE). Estado: `CORNER_AIM_DIRECTION` $929D, `BALL_PLACED` $92D1, `OUT_RECHECK_COUNTDOWN` $92DA.

**Relaciones.** Lee `Pelota` (`BALL_OUT`, último toque); escribe `MATCH_STATE` y el `ENTITY_STATE` del que saca; el mensaje lo muestra `Cartel`.

**Para objetos.** `Arbitro.juzgar(pelota): Reanudacion` y una clase por reanudación con `colocar()`, `ejecutor()`, `listo()`.

**Abierto.** Tiro libre y penal: sin corrida y sin código en la fuente Java (la traducción no los alcanzó); descritos por el desensamblado en `emlyn-tools/apply4h_ai.py`.

## IA: los roles

**Qué es.** Cómo decide la computadora qué hace cada jugador que un humano no maneja. Leído del Z80 de $B0E8–$B6C0, $BBBC–$C130 y $C41C–$D960, con las corridas por instrucción de r4 y un registro de valores de 60 celdas.

**La idea.**

- **No hay un cerebro por equipo.** Hay un reparto de roles cada 8 ticks y una rutina por rol, que corre para una entidad por pasada del bucle. Cada rutina solo elige un **destino** (`POSITION_B`) o el **disparo**; la conducción es común y la física no sabe de quién vino el joystick. **C**
- **Juega para los dos equipos:** también para los compañeros del humano. El nivel solo frena al equipo contrario al del humano (`testSkillLimitedEntity`). **C**
- **Solo existen los 7 que se ven;** uno fuera de cámara gira y acelera de golpe (`snapOffCameraHeading`). **C**
- **El azar es el registro R**, sin semilla. **C**

**Estado:** `ROUND_ROBIN_ENTITY` $92A7 y `ROUND_ROBIN_LAPS` $92D2 (turno y reloj de decisiones), `POSSESSION_LEADER` $929B, `PASS_TARGET` $929C, `RECEIVER_SLOT` $92CC, `KEEPER_STANCE` $92A5, `ROLES_STALE` $929F, `SKILL_TABLE` $FAFD, `DECISION_PERIODS`, y los operandos automodificados `SKILL_LUCK_LIMIT` $D16D, `PUSH_AHEAD_CHANCE` $D0C3, `PERIOD_INDEX_OPERAND`, `MARKED_ATTACKER_OPERANDS`, `MARKED_ENTITY_OPERAND`, `DIRECTION_TO_BALL_OPERAND`, `LANE_DIRECTION_OPERAND`.

### Turno y nivel (`IA.Turno`, `IA.Nivel`)

| Regla | Certeza |
|---|---|
| La tarea 6 atiende a `ROUND_ROBIN_ENTITY`, de la 6 a la 0; cada vuelta suma 1 a `ROUND_ROBIN_LAPS` | **C** |
| Fuera del juego el destino es fijo: 0 y 2 la formación; 1 la salida de arriba; 3 y 4 quieto, salvo el goleador, que festeja | **C** |
| En juego corre primero lo común ($C41C): la atajada del arquero y, 1 de cada 8 ticks, el árbitro y el reparto de roles | **C** (14.054 turnos, 1.769 repartos) |
| A una entidad con mando humano no la toca, salvo para apartarla en una reanudación del rival (`ENTITY_FROZEN` = 0x80) | **C** (111 veces) |
| Cada rol decide cada tantas vueltas: apoyo 5, 6 y 7; marcas 6; el que va a la pelota según el nivel; arquero y reanudaciones siempre | **C** (36.208 pruebas, 7.690 decisiones) |
| Un apoyo o una marca cuyo número no corresponde a la zona de cámara vuelve a su formación | **C** (2.087) |
| **Nivel** (3 bytes por nivel, 10 en demostración): el que va a la pelota del rival decide cada 20 vueltas en el nivel 1 y en cada una en el 10; el sorteo de pase y gambeta acepta hasta 0x90 o 0xD0; empujar la pelota, de 10 a 64 sobre 256. Desde el nivel 7 gira en arco y carga la patada más rápido | **C**: r4 tiene los dos extremos (primer partido en nivel 10, los otros dos en nivel 1) |

### Roles: `ENTITY_STATE` (`IA.Roles`)

`assignSupportRoles` $C614 borra cada 8 ticks los roles que no sean 1 ni el de la reanudación y los reparte:

| Estado | Rol | Quién lo recibe | Rutina |
|---|---|---|---|
| 1 | va a la pelota, o la lleva | `chooseChaser` $D46B, uno por equipo: el poseedor, o el más cercano a donde va a estar la pelota, sin el arquero ni el que acaba de patear | $CCC1 |
| 2, 3, 4 | apoyo adelantado, al costado, retrasado | del equipo que tocó último, los libres más adelantados en ese orden | $C841, $C9C5, $C9C0 |
| 0x80 + n | marca a la entidad n | del que defiende: el más cercano a su arco marca al 2, el siguiente al 3, el siguiente al 4 | `markEntity` $C794 |
| 0 | sin rol; solo el arquero (número 0) tiene rutina | los demás | $D6E3 |
| 5 a 9, 11, 12 | reanudaciones (ver `Arbitro`) | `findRestartTaker` | $C9F9, $CA80, $CAA6, $CBF3, $CC6C, $CB58, $D2EB |
| 10 | arquero con la pelota | al agarrarla | $D244 |

**C** para 0 a 8 y 10; **I** para 9, 11 y 12. `POSSESSION_LEADER` es el estado 1 del equipo con la pelota; el elegido recibe además el mando de su equipo (76 traspasos, los 76 a un estado 1).

### El que va a la pelota (`IA.Perseguidor`)

| Regla | Certeza |
|---|---|
| Corre a donde va a estar la pelota: la adelanta por su rumbo según la distancia, tope 15 pasos (`planInterception`) | **C** (4.067) |
| No frena al llegar; tomar la pelota no es decisión suya | **C** |
| Aprieta el disparo sin pelota y la tarea 2 lo convierte en jugada: pelota baja y cerca → barrida; media altura → acción 12; alta y de frente → salto | **C** (38 disparos); **I** la acción 12 |
| No se le tira a un compañero | **I**: el código lee la identidad de la "entidad 7", que cae en otro arreglo; parece un error del juego (`testOwnerIsRival`) |
| En una reanudación del rival se aleja y marca al que saca; en una propia va a uno de 8 puestos al azar | **C** (123 y 12) |

### El que lleva la pelota (`IA.Poseedor`)

Decide por la zona de cámara vista desde su equipo (0 = su fondo, 4 = el rival). 508 turnos.

| Zona | Regla | Certeza |
|---|---|---|
| 0 | **Despeja** si mira adelante y va a 48 o más; si no corre al arco rival | **C** (1) |
| 4 | **Remata**: apunta al centro del arco, potencia por distancia más 10, cuando mira a menos de 45° | **C** (21) |
| 1 a 3 | **Pase adelante** al estado 2 si está más adelante, pasa el sorteo del nivel y no hay un rival en la línea (`testPassLaneBlocked`); el pase se adelanta al destinatario | **C** (38 destinatarios, todos de su equipo) |
| 1 a 3, sin pase, rival de frente | con suerte y velocidad 64 **gambetea**; si no, pase al primero de 2, 3, 4 con línea libre | pase **C** (9); gambeta **I** |
| 1 a 3, sin pase ni rival | mirando adelante, a 32 o más y según el nivel, **empuja la pelota**; si no corre al arco | **C** (42 y 182) |

El tipo de patada sale de R; la IA mantiene el disparo los ciclos necesarios para la potencia pedida, como un humano (`computeWindUp`). **C**

### Apoyo, marca, arquero, conducción

| Regla | Certeza |
|---|---|
| Estado 2: 35 unidades delante del líder, en su propia Y; estado 4: 35 detrás; estado 3: a su altura y 50 líneas arriba o abajo | **C** |
| El que marca se para a unas 6 unidades del marcado, del lado de la pelota (en su fondo, del lado del arco) | **C** (2.124) |
| Con `OPTION_PRACTISE` el rival no marca ni persigue | **I** |
| Arquero: frente al arco siguiendo la Y de la pelota, hasta 15 líneas del centro | **C**; **I** la X exacta |
| Arquero en guardia (acción 2) si la pelota viaja a su arco; con la pelota a menos de 24 salta, espera, se agacha o vuela según altura y cruce | **C** (9 reacciones) |
| El arquero del humano se tira solo con `OPTION_AUTO_GOALIE`; si no, con el disparo | automático **C**; manual **I** |
| La atajada (`keeperTryToSave`): por arriba pasa; a las manos la agarra o la desvía; al cuerpo rebota | **C** agarrar y rebote; **I** desvío |
| Con la pelota (estado 10) la retiene 100 ticks y saca largo | **C** (2) |
| Conducción (`steerTowardPositionB` $B4B2): rumbo al destino, frena a la distancia de frenado de su velocidad, parado mira la pelota; gira en arco o directo (`chooseTurnStyle`) | **C** (12.474) |

**Relaciones.** Lee `Pelota`, `Jugador`, `Camara` (zona), `Plantel` (formación), `Opciones` (nivel); escribe `ENTITY_JOYSTICK`, `KICK_TYPE`, `COMPUTER_KICK_*` y, para el jugador activo, `ENTITY_CONTROL`.

**Para objetos.** `Rol` con una implementación por estado (`destino(jugador, partido)` o `boton()`), `RepartoDeRoles`, `Conduccion` común, `Nivel` como tres parámetros (hoy escritos sobre el propio código) y un `Azar` (hoy R). La IA es otra implementación de `Control` por entidad. Los operandos automodificados son campos del rol.

**Abierto.** Tiro libre y penal; la acción 12; la doble medición de `testDistanceUnchanged`; el lado al volver de un fondo; las tablas del alcance de las manos del arquero; los modos 1 y 2.

## Control

**Qué es.** Lo que un humano pide en un cuadro: 5 bits (bit 0 arriba, 1 abajo, 2 izquierda, 3 derecha, 4 disparo), de teclas redefinibles o de Kempston; y la regla que dice a cuál jugador van.

**Estado:** `P1_CONTROL_TABLE` $7FCA, `P2_CONTROL_TABLE` $7FD4 (5 pares semifila y máscara; primer byte 0 = Kempston), `PLAYER1_CONTROLS` $9297, `PLAYER2_CONTROLS` $9298, `JOYSTICK_TO_DIRECTION` $A90D, `DIRECTION_TO_JOYSTICK` $B639, `SWITCH_COOLDOWNS` $92C9, `CHOSEN_ENTITY` $9269, `BEST_ANGLE` $926A, puertos `PORT_KEYBOARD` 0xFE y `PORT_KEMPSTON` 0x1F.

**Comportamiento:**

| Métodos | Regla |
|---|---|
| `readControls` $A939, `readBothPlayersControls` $9A13 | una tabla por jugador dice de dónde leer; una vez por cuadro de dibujo |
| `copyHumanControlsToEntity` $9E6C | al joystick de la entidad que ese humano maneja |
| `testPauseKey` $99EB, `prerenderEntities6To3AndReadQuitKey` $A674, `testSpaceKey` $B7CD, `testBKey` $DE37, `testVKey` $7DA4 | teclas fijas: pausa, salir, y las de la pausa (**I** para qué sirven B y V del todo) |
| `testBallOwnerForControl` $B121, `transferHumanControl` $B287 | el mando pasa siempre al que tiene la pelota (74) |
| `testControlledEntityOffCamera` $B2A4 | si el jugador del humano sale de cámara, al candidato más cercano a la pelota (96) |
| `scanSwitchCandidates` $B1E6, `testSwitchCandidate` $B24A | disparo más dirección lejos de la pelota: al compañero en esa dirección (8), salvo con `OPTION_AUTO_RESELECT` |
| `chooseChallengeByBallHeight` $B19B, `startJump` $B1AC, `startTimedChallenge` $B1CE | cerca de la pelota el disparo sin pelota es barrida, acción 12 o salto según su altura |
| `defineControlsMenu` $FD37, `redefineOneKey` $FEA8, `pollMenuControls` $5ECD | redefinir teclas; el menú se maneja con el mismo control |
| `testKeyRow` $BF0D, `romKeyScan` $28E, `romKeyboard` $2BF, `romMaskableInterrupt` $38 | `Teclado`: el puerto y las rutinas de la ROM |

**Para objetos.** `Control` es una interfaz con `leer(): byte` y tres implementaciones: teclas, Kempston (hoy las dos ramas de `readControls`) y la IA. `ENTITY_CONTROL` bit 7 es hoy el `if` que elige. `SeleccionDeJugador` es de cada humano.

## Choque

Tarea 7 ($BF2B): dos jugadores a 1 línea y 3 unidades. Barrida sobre el poseedor rival = falta (`callFoulForTackle` $BFE7, **I**: no corrió); si uno ya esquivaba y uno lleva la pelota, disputa (13 veces, 4 perdidas por el poseedor); si no, el más rápido esquiva a 45° (91, `storeDodgeState`) y el otro es empujado un paso (152). Sin estado propio: usa los campos de `Jugador`. Para objetos: `Choque.resolver(a, b)`.

## Camara

**Estado:** `CAMERA_X` $924D (16 bits, 0 a 492), `CAMERA_TARGET_X` $924F, `CAMERA_LEAD` $92A1, y derivados `CAMERA_X_BYTE` $927E (X / 4) y `CAMERA_X_PHASE` $927F (X mod 4).

**Comportamiento** (mitad de física): `testCameraFollowsBall` $A594 (solo con el bit 6 de `MATCH_STATE`), `cameraBallOffset` $A59C, `classifyBallInCameraWindow` $A5B5 (mantiene la pelota en el tercio de atrás de la ventana, franjas 35 / 49 o 63 / 77 según `CAMERA_LEAD`, y cambia de lado cuando el juego se da vuelta), `storeCameraTarget` $A5F8, `cameraStepTowardTarget` $A618 (3 unidades por ciclo como máximo), `moveCamera` $A63E.

**Relaciones.** Sigue a `Pelota`; la leen `Cancha`, `Sprite`, `Plantel` (zona) y la IA (zona, fuera de cámara). Para objetos: `Camara.seguir(pelota)` y `zona()`.

## Cancha

**Qué es.** En el código es solo dibujo: la ventana (columnas 3 a 28, líneas 56 a 191) se redibuja entera en cada interrupción de dibujo. Los **límites** de la cancha no están acá: son números sueltos en `Jugador` (fondos inclinados), `Pelota` (afuera, arco, red), `Arbitro` (áreas) y `Plantel` (bordes). Para objetos conviene juntarlos en `Cancha`.

**Estado:** `PITCH_TOP_LIMIT` $9260, `HALFWAY_LINE_PIXELS` $9D9E, las tablas de marcas ($8000 franjas curvas, $911F y $91A3 áreas, $9857 y $9860 diagonales, $FB00 / $FC00 direcciones de línea de pantalla; sin constante, **I** el formato de los datos).

**Comportamiento**, en orden de dibujo:

| Métodos | Qué dibuja |
|---|---|
| `beginClearPitchWindow` $9689, `clearPitchCharacterRow` $9698, `nextPitchScreenThird` $9714 | borrado por pila, 13 `PUSH` por línea |
| `locateHalfwayLine` $971F, `beginHalfwayLine` $9736, `drawHalfwayLineCell` $973E | línea de mitad de cancha |
| `drawBottomTouchline` $9767, `drawTopTouchlineLeftView` $978B, `drawTopTouchlineRightView` $97B2 | líneas de banda (y = 188 y y = 87) |
| `beginPenaltyAreaLines` $97E4, `drawPenaltyAreaLine` $97F9 | las 4 líneas horizontales del área a la vista |
| `selectPitchEndDiagonals` $9815, `testLeftDiagonalVisible` $9827, `testRightDiagonalVisible` $986D, `drawPitchDiagonal` $9AF3 | fondo y costados de las áreas, inclinados: 3 líneas por extremo, con código generado |
| `generateDiagonalCode` $9AA3, `selectLeftViewDiagonalOpcodes` $9A9E | la mitad de física escribe ese código para el cuadro siguiente (8 versiones `drawPitchDiagonalBody`) |
| `beginPitchCurves` $989B, `readPitchCurveRow` $98A2, `drawPitchCurveRun` $98AE, `followPitchStripPointer` $9A7A | círculo central y arcos, desde descriptores por franja |

**Para objetos.** `Cancha.dibujar(camara)`; las 8 versiones de la diagonal son un método con dos parámetros y `generateDiagonalCode` desaparece.

## Sprite

**Qué es.** Dos etapas: pre-render a un buffer por entidad (3 + 4 entre las dos mitades de la interrupción) y volcado con máscara en orden de profundidad.

**Estado:** `SPRITE_IMAGE_POINTERS` $DE56, `BALL_IMAGES` $9D26, `DRAW_ORDER` $928C, `DRAW_ORDER_NEXT` $9284, `DRAW_ORDER_READY` $9294, `DRAW_SORT_MINIMUM_OPERAND` $AB94, `SPRITE_LOOP_COUNTER` $925F, `PRERENDER_ROWS` $9248, `BLINK_PHASE` $92D3, `CONTROL_MARKER_COLUMN_OPERAND` $9DEE, y los campos `ENTITY_SPRITE_FRAME`, `ENTITY_SPRITE_ROWS` (**I**: por su uso en el volcado son las filas vacías de arriba del buffer, no el alto), `ENTITY_SPRITE_BUFFER_LOW/HIGH`.

**Comportamiento:**

| Métodos | Regla |
|---|---|
| `prerenderSprites` $9B1C, `prerenderSpritesLoop` $9B23 | imagen desplazada (4 fases), espejada y con máscara; bucle interno automodificado (**I**) |
| `clearDrawOrderNext` $AB61, `snapshotEntityYs` $AB73, `compareWithMinimum` $AB92, `emitFarthestRemaining` $AB9E, `markDrawOrderReady` $ABB6 | tarea 0: orden por selección sobre una copia de las 8 Y; la Y más chica (el más lejano) queda última en la lista y se dibuja primero |
| `testDrawOrderReady` $A65F, `publishDrawOrder` $A665 | la interrupción copia la lista terminada |
| `selectSpriteInDrawOrder` $990D, `spriteScreenColumn` $9939, `spriteTopScreenY` $995C, `locateSpriteRows` $997C, `blitSpriteRow` $999A | volcado: 24 filas de 3 bytes con máscara, recorte arriba y abajo |
| `locateBallImage` $9C9F, `drawBallShadow` $9CD1, `drawBallRow` $9CFD | la pelota: sombra y 12 imágenes |
| `testEntityIsHumanForMarker` $9951, `testMarkerBlinkPhase` $9DA8, `locateControlMarker` $9DAF | indicador sobre el jugador de un humano; parpadea con `ENTITY_FROZEN` |

**Para objetos.** `Sprite.dibujar(pantalla, camara)` por entidad, ordenados por Y; pre-render, igualador de tiempo y doble buffer son del Z80 y un `lift` los puede quitar.

## Sonido

**Qué es.** 6 canales con prioridad fija por el bit 4 del puerto 0xFE, dentro de la interrupción.

**Estado:** `SOUND_TRIGGERS` $92DB (un byte por canal: escribirlo lo dispara), `SOUND_CHANNELS` $957E, `SOUND_HANDLERS` $9572, `SPEAKER_STATE` $9247, `NOISE_LFSR` $961B.

| Canal | Forma | Duración (ticks) | Evento (**I**) |
|---|---|---|---|
| 0 | tono corto | 14 | silbato |
| 1 | el mismo tono con trino | 50 | silbato largo del final |
| 2 | ráfaga de ruido que se apaga | 75 | tribuna |
| 3 | tono con ritmo | 119 | canto |
| 4 | ruido con ritmo | 119 | palmas |
| 5 | un golpe grave | 3 | patada, pique, palo, toque (confirmado) |

**Comportamiento:** `playSoundEffects` $954F (descuenta los activos y suena solo el primero), `testSoundTrigger` $99DE y `restartSoundChannel` $99E4 (pasan los disparos a los canales), `toggleSpeaker` $961F, `stepNoiseGenerator` $9603, `soundRhythmGate` $95DA (**I**).

**Para objetos.** `Sonido.disparar(canal)` es lo único que ve el resto; cada canal, un objeto con duración y generador.

## Marcador y Cartel

**Estado:** `SCORE_SHOWN` $9255, `SCORE_TEXT` $C201, `CLOCK_TEXT` $C206, `CLOCK_LAST_SECOND_TICK` $9257, `PLAYER_GOALS` $7F9E, `MATCH_TEAM_NAMES` $7D80; del cartel `BANNER_STATE` $92D4, `BANNER_TEXT` $FF01, `BANNER_MESSAGES` $C212, `SHOWN_PLAYER_IDENTITIES` $9258.

**Comportamiento:** `updateScoreDigits` $7E4A y `drawScore` $7DCB (solo si cambió); `testSecondElapsed` $7DDD … `drawClock` (un segundo cada 50 ticks); `drawTeamNames` $C186, `swapTeamBadges` $C156 (**I**), `drawScoreboardBars` $DD72 (**I**). Cartel (tarea 3): `showControlledPlayerName` $C283, `buildRestartBanner` $C2C3 (THROW-IN, CORNER, FREE-KICK, PENALTY, GOAL-KICK con flecha), `buildGoalBanner` $C3B1 ("NOMBRE SCORES!" o "AN OWN GOAL", y suma el gol en `PLAYER_GOALS`), "GAME PAUSED" / "EXTRA TIME", `drawAuthorCredit` $C375. `Pantalla`: `drawText` $C1CD, `fillAttributeRects` $DD52 y las rutinas de la ROM.

**Relaciones.** Lee `Partido` (goles, reloj, estado), `Pelota` (pateador), `Plantel` (nombres). Para objetos: vistas de `Partido`; que el cartel sume el gol al jugador es lógica de `Partido` metida en el dibujo.

## Menu

**Qué es.** Un programa aparte (IM 1, teclado de la ROM) manejado por datos: 4 páginas, texto empaquetado, opciones y una competencia.

**Estado:** `MENU_PAGE_DESCRIPTORS` $5C96, `MENU_PAGE_HANDLERS` $5C9E, `CURRENT_SCREEN` $5C2C, `MENU_PRINT_POS` $5C1E, `MENU_ATTR` $5C20, `MENU_CURSOR_POS` $5C76, `MENU_FONT` $70C4, `TEXT_BUFFER` $DB88, `OPTION_VALUES` $7D4A, las opciones copiadas $7FDE a $7FE9, `FRIENDLY_FIXTURE` $5C33, `CURRENT_FIXTURE` $7523.

| Página | Renglones → rutina |
|---|---|
| 0 OPTIONS | DURATION, 1 OR 2 VS C, EXTRA TIME, VIEW C VS C, HOME & AWAY, PRACTISE, SKILL LEVEL, EQUAL SKILL, BACKHEELS, KICK DIRECTIONS, AUTO GOALIE, AUTO RESELECT, PTS FOR WIN, SUBSTITUTES → `changeOption` $62A3 |
| 1 COLOURS | PITCH COLOUR, PLAYER COLOUR |
| 2 GAME | PLAY MATCH `playMatch` $6DDA · ARRANGE FRIENDLY `arrangeFriendly` $70EC · PICK TEAM · POSTPONE MATCH · START CUP / LEAGUE / SEASON · EDIT TEAM `editTeam` $683D · LOAD / SAVE |
| 3 DISPLAYS | SHOW TEAMS · SHOW PLAYERS `showPlayersScreen` $640A · SHOW FIXTURES · SHOW RESULTS · SHOW TABLE |

**Comportamiento:** cursor y páginas (`pollMenuCursor` $5F89, `runCurrentScreen` $5FEE, `enterMenuPage` $6031, `menuPageLoop` $603C); texto de 42 columnas (`printMenuChar` $5D24, `drawMenuGlyph` $5DAD) y empaquetado de 3 letras en 2 bytes (`unpackText` $634E, `packTextFromBuffer` $638F); opciones (`prepareMatch` $6E5C las copia y ajusta); competencia (`playMatch` → `showLineupsScreen` $6F24 → `swapControlsScreen` $7174 → partido → `handleMatchResult` $6E11; después de un partido terminado, `storeResultInFixture` $6FB1, `updateLeagueTable` $7021, `recoverSquadsFitness` $709C: todo **I**, en r4 solo hubo amistosos abandonados).

**Opciones con nombre:** `OPTION_GAME_MODE` $7FDE (0 un humano contra la computadora, 1 dos enfrentados, 2 dos juntos, 3 demostración), `OPTION_PRACTISE` $7FDF (**I**), `OPTION_HALF_LENGTH` $7FE1, `OPTION_AUTO_GOALIE` $7FE2 (**I**), `OPTION_AUTO_RESELECT` $7FE3 (**I**), `OPTION_SKILL_LEVEL` $7FE4, `OPTION_PITCH_PAPER` / `INK` $7FE5 / $7FE6, `OPTION_EXTRA_TIME` $7FE7, `OPTION_INDIVIDUAL_SKILLS` $7FE9. Sin constante: $7FE0 (KICK DIRECTIONS: 0, 0x40, 0x80), $7FE8 (BACKHEELS), $7FEA (el menú no la escribe).

**No encaja.** Trucos de llamada: parámetros en línea después del `CALL` (`inlineTableByte` $5D78, `printInlineText` $7218), `CALL $162C` = `JP (HL)` y `CALL $03F4` = `JP (IX)` de la ROM. `menuPageHandlersAsCode` $5C9E son datos traducidos como código. Varias rutinas de las páginas no tienen método en la fuente (la traducción no las alcanzó): PICK TEAM, POSTPONE MATCH, START CUP, cargar y guardar, y las pantallas de DISPLAYS salvo SHOW PLAYERS.

**Para objetos.** `Menu` con `Pagina` y `Renglon` (rótulo y acción), `Opciones` como objeto que el partido recibe, `Competencia` (fixture, tabla).

## Geometria

Primitivas sobre dos posiciones de trabajo: `copyEntityIYPosition` $B2E0 → `POSITION_A` $9263, `copyEntityIXPosition` $B2FE → `POSITION_B` $9266 (releen `TICKS`), `positionDeltaAndQuadrant` $B31C (`DELTA_X`, `DELTA_Y`), `directionToTarget` $B35B (`DIRECTION_TO_TARGET`, una de 8), `approximateDistance` $B6C0 (`DISTANCE` = max(2·dx, 3·dy)), `testEntityOutsideCamera` $B69F, `testBallNearEntity` $B051, `startTimer` $B6EF, `testTimerElapsed` $B6FA. Para objetos: un `Punto` con `distanciaA`, `direccionA`; las celdas de trabajo pasan a ser valores de retorno.

## Lo que no encaja en ninguna clase

- **Código automodificado:** 8 versiones de la diagonal y 8 del pre-render (por la fase de scroll), y 11 operandos con constante (9 `*_OPERAND`, `SKILL_LUCK_LIMIT`, `PUSH_AHEAD_CHANCE`). Son parámetros o variables locales.
- **`matchMainLoop`** y sus 58 piezas privadas `$93CB_n` (las únicas que quedan con número): el planificador y las 8 tareas en un solo cuerpo, con las entradas comentadas adentro.
- **Tramos:** de los 1.353 métodos, más de la mitad son tramos de 3 instrucciones o menos de un flujo; su nombre dice el paso (`moveEntityY`, `storeBallHeight`). Las rutinas reales son las que nombra este documento.
- **El azar** (registro R) depende de cuántas instrucciones corrieron: un `Azar` inyectado cambia las partidas pero no las reglas.

## Historia corta: correcciones

Al informe de octubre (`investigacion/reports/emlyn-hughes-ingenieria-inversa.md`):

- Las direcciones estaban invertidas: 0x00 es arriba. Arriba y abajo del control, también.
- `MATCH_STATE`: en juego vale 0xC0; 3 y 4 son gol, 2 la vuelta al centro, 1 el fin del tiempo; 0xC9 es el saque de arco en carrera, 0xCB tiro libre, 0xCC penal.
- $AC03–$AC96 no es fuera de juego: es el balance de entidades por equipo cerca de un fondo. No hay fuera de juego.
- $AE63 no es "presión y entradas" sino la toma de la pelota; $CBF3 coloca la pelota; el arquero con la pelota es $D244.
- `CALL $03F4` no es un tono: es `JP (IX)` de la ROM usado como llamada indirecta.
- `ENTITY_Y` es la línea de arriba del sprite, no la de los pies.
- El bit 7 de la identidad es el lado de la cancha, no el equipo.

Entre tandas: `renderLastEntityAndReadQuitKey` → `prerenderEntities6To3AndReadQuitKey`; `testInsideSixYardBox` → `testInsideAreaOrArc`; `TEAM_LIST` tiene registros de 16 bytes, no 15; hay faltas en el juego normal (la fase 4e solo había visto la de pausa más B); el "giro rápido" es un paso al costado con vuelta al rumbo; el orden de dibujo quedó confirmado (el más lejano primero); `ENTITY_FROZEN` y el bit 6 de `ENTITY_CONTROL` dejaron de ser inciertos.

Las pistas numeradas 1 a 24 que las tandas dejaron para la IA se siguieron todas en la fase 4h y están absorbidas en las reglas de arriba; el detalle de cada tanda está en `fase4-*.md` y el cierre en `cierre.md`.
