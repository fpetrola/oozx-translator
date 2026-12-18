# Abstracciones candidatas de Emlyn

Del piloto de teclado y control (fase 3), de la tanda de pantalla y sonido (fase 4a/4b) y de la de pelota, jugadores y equipos (fase 4c/4d), 2026-12-18. Cada abstracción lista sus métodos (nombre nuevo y dirección original), sus zonas de memoria y la evidencia. En la fuente anotada están marcadas con `@abstraccion <Nombre>`: `grep -n "@abstraccion" translator/src/annotated/java/com/fpetrola/z80/minizx/emulation/Emlyn.java`.

Certeza: sin marca = lo muestra el código o el perfil de r4; **I** = incierto (en la fuente dice `INCIERTO` y qué falta); **pista** = viene del informe de octubre (`investigacion/reports/emlyn-hughes-ingenieria-inversa.md`) y este piloto no lo verificó.

## Teclado

El hardware: el puerto `0xFE` con la semifila en el byte alto, y las rutinas de la ROM que el menú usa para leer letras.

| Método | Dirección | Qué hace |
|---|---|---|
| `testKeyRow` | $BF0D | lee la semifila A y la enmascara con E; Z = apretada |
| `waitKeyUppercase` | $FE61 | espera una tecla nueva de la ROM (`LAST_K` $5C08) y la pasa a mayúscula |
| `romKeyScan`, `romKeyboard`, `romMaskableInterrupt` | $28E, $2BF, $38 | KEY-SCAN, KEYBOARD y la interrupción de la ROM (corren mientras está el menú) |

Constantes: `PORT_KEYBOARD` (0xFE).

## Control

Lo que un jugador humano pide en un cuadro: un byte de 5 bits (bit0 arriba, bit1 abajo, bit2 izquierda, bit3 derecha, bit4 disparo), venga de teclas redefinibles o de un joystick Kempston. Es la abstracción más clara del piloto: una tabla por jugador dice de dónde leer, y un solo método la interpreta.

| Método | Dirección | Qué hace |
|---|---|---|
| `readControls` | $A939 | HL = tabla del jugador → A = los 5 bits. Primer byte 0 = Kempston (puerto 0x1F); si no, 5 pares (semifila, máscara) |
| `readControlsVector` | $7FF4 | `JP $A939` de la tabla de saltos; por acá lee el menú |
| `readBothPlayersControls` | $9A13 | en la ISR del partido, una vez por cuadro: jugador 1 → $9297, jugador 2 → $9298 |
| `copyHumanControlsToEntity` | $9E6C | copia $9297 + número de jugador al joystick de la entidad que ese humano maneja |
| `selectHumanControlsCell`, `testFireOnSelectedControls` | $A19F, $A1B2 | la física de la pelota mira directo el disparo del humano para cargar o soltar la patada |
| `transferHumanControl` | $B287 | pasa el control humano de una entidad a otra |
| `testPauseKey`, `nextPauseStateOnKeyRelease`, `storePauseState` | $99EB, $99FD, $9A05 | Caps Shift: biestable de pausa con antirrebote |
| `prerenderEntities6To3AndReadQuitKey` | $A674 | pre-renderiza 4 sprites y lee la tecla T → pedido de salir del partido (nombre corregido en la fase 4: antes `renderLastEntityAndReadQuitKey`) |
| `testSpaceKey` (**I**), `testBKey` (**I**), `testVKey` (**I**) | $B7CD, $DE37, $7DA4 | teclas fijas del partido; se sabe qué tecla leen, no del todo para qué |
| `testSpaceKeyBeforeSideSwap` (**I**), `resetBannerAndTestSpaceKey` (**I**) | $B8D8, $C32E | Space en el entretiempo y en la pausa (con Space en pausa aparece "WRITTEN BY GRAHAM BLIGHE BSC") |
| `defineControlsMenu` (**I**), `redefineOneKey`, `selectControlTableEntry`, `pollMenuControls` (**I**) | $FD37, $FEA8, $FE8A, $5ECD | el menú: elegir teclado o joystick, redefinir las 5 teclas (rechaza B, V y T), moverse por el menú con el mismo control |

| Zona | Constante | Contenido |
|---|---|---|
| $7FCA–$7FD3 | `P1_CONTROL_TABLE` | 5 pares (semifila, máscara): disparo, derecha, izquierda, abajo, arriba |
| $7FD4–$7FDD | `P2_CONTROL_TABLE` | igual para el jugador 2 (en r4 es Kempston) |
| $9297, $9298 | `PLAYER1_CONTROLS`, `PLAYER2_CONTROLS` | los 5 bits leídos en el cuadro |
| $92C7 | `PAUSE_STATE` | 0 jugando, 0x80 / 0x40 pausado, 0xC0 saliendo |
| $925C | `QUIT_REQUESTED` | 0x10 con T apretada |
| $A90D | `JOYSTICK_TO_DIRECTION` | 16 bytes: bits de joystick → dirección (0x00–0x70) |
| puerto 0x1F | `PORT_KEMPSTON` | |

Evidencia principal: los 8 `in(` de la fuente; en r4 `readControls` corre 162.143 veces y hace 499.899 lecturas (semifilas 0xBF, 0xDF, 0xFD para el jugador 1 y puerto 0x1F para el 2); $9297 tiene un solo lector ($9E74, 3.652 lecturas) y $9298 ninguno (un solo humano en la grabación); la tabla del jugador 1 solo la escribe `redefineOneKey`. El orden de los bits sale del cableado Kempston y del rótulo del menú "Fire Right Left Down Up". El informe de octubre tenía arriba y abajo invertidos.

Para pasar a objetos: `Control` sería una interfaz con `leer(): byte` y dos implementaciones (teclas, Kempston) que hoy son las dos ramas de `readControls`. Una tercera implementación natural es la de la computadora (ver IA): escribe el mismo byte.

## Jugador (entidad en pantalla)

Siete entidades (0–6) y la pelota (7), como estructura de arreglos: IX o IY = $935B + número de entidad y cada campo es un desplazamiento fijo. El piloto solo tocó los campos del camino de la entrada.

| Campo | Constante | Contenido |
|---|---|---|
| −74 ($9311) | `ENTITY_JOYSTICK` | byte de joystick de la entidad, con los bits de Control. 42 accesos en la fuente pasaron a tener nombre |
| −60 ($931F) | `ENTITY_CONTROL` | bit 7 = la maneja un humano, bit 0 = cuál. Bit 6: **I** |
| 0 ($935B) | `ENTITY_ORDER` | orden para el jugador, bit 7 = pendiente. Solo nombrado en 3 accesos (**I** el resto de los bits) |
| −122 ($92E1) | `ENTITY_Y` | Y en pantalla de la línea de arriba del sprite (pies 24 líneas más abajo). 23 accesos |
| −114 / −106 ($92E9 / $92F1) | `ENTITY_X_LOW`, `ENTITY_X_HIGH` | X en el mundo, 16 bits, 1 unidad = 2 píxeles. 21 + 17 accesos |
| −67 ($9318) | `ENTITY_IDENTITY` | bit 7 = equipo, bits 0–6 = número (0 = vacío). 87 accesos; **I** fuera del pre-render |
| +28 ($9377) | `ENTITY_HEIGHT` | altura del salto en píxeles |
| +51 ($938E) | `ENTITY_FROZEN` | distinto de 0 = el indicador parpadea (**I**: "congelado") |
| +65, +73, +82, +90 | `ENTITY_SPRITE_FRAME`, `ENTITY_SPRITE_ROWS`, `ENTITY_SPRITE_BUFFER_LOW/HIGH` | cuadro (bit 7 = espejo), alto y buffer pre-renderizado: ver Sprite |
| −98 / −90 | `ENTITY_Y_FRACTION`, `ENTITY_X_FRACTION` | fracciones de la posición (punto fijo) |
| −82 ($9309) | `ENTITY_DIRECTION` | dirección: 0x00 arriba, 0x20 derecha, 0x40 abajo, 0x60 izquierda, de a 0x10. El informe de octubre la tenía invertida (decía 0x00 = sur). 55 accesos |
| −53 ($9326) | `ENTITY_SPEED` | velocidad 0–127 (tope 80 con la pelota). 54 accesos |
| −45 ($932E) | `ENTITY_SPEED_BANK` | banco de las tablas de paso: 0, 0x20, 0x40 según cansancio y habilidad |
| −37 ($9336) | `ENTITY_STATE` | estado, 13 valores (**I** salvo 9, 10 y 12; fase 4h). 42 accesos |
| −29 ($933E) | `ENTITY_ACTION` | acción: 0 correr, 1 pelota en las manos, 8 y 10–14 temporizadas (**I** el nombre de cada una). 59 accesos |
| −22, −14 | `ENTITY_ANIMATION`, `ENTITY_TURN_COOLDOWN` | acumulador de la animación; espera entre dos pasos de giro |
| +7 ($9362) | `ENTITY_FIRE_HELD` | joystick con disparo retenido: mientras no es 0 el jugador no gira |
| +14 ($9369) | `ENTITY_QUICK_TURN` | giro rápido (**I**) |
| +21, +58 | `ENTITY_TACKLE`, `ENTITY_ACCELERATION` | cualidades que salen de la energía (ver Plantel) |
| +36, +44 | `ENTITY_JUMP_PHASE`, `ENTITY_ACTION_TIMER` | fase del salto (20 = en el suelo); temporizador de la acción |

Métodos de la entrada (piloto, tramos de la ISR `matchInterruptHandler` $963E, que recorre las entidades de la 6 a la 0): `testEntityIsHuman` $9E59, `controlToPlayerIndexTimes2` $9E60 (**I**), `testEntityFrozen` $9E66 (**I**), `copyHumanControlsToEntity` $9E6C, `testFireHeldCounter` $9E78 (**I**), `testEntityOwnsBall` $9E7F (**I**), `testOrderPending` $9E85, `testEntityFireButton` $9E8B, `setPendingOrderFromJoystick` $9E92 (**I**), `testEntityIsHumanOnly` $A196.

### Física del jugador (fase 4d): la misma para humano, computadora y pelota

Una vuelta por entidad en la mitad de física de la ISR (`beginPhysicsHalf` $9E2F, `beginEntityPhysicsLoop` $9E36 … `nextEntityInPhysicsLoop` $A15A). Lo único que entra es `ENTITY_JOYSTICK`.

| Paso | Métodos | Regla |
|---|---|---|
| Temporizadores | `testTurnCooldown` $9E97, `testActionTimer` $9EA6, `testTimedAction` $9EAF | las acciones 8 y 10–14 bloquean el joystick hasta que su temporizador llega a 0 |
| Disparo | `testFireHeld` $9ECA, `testFirePressed` $9F00, `storeFireHeld` $9EDE | con el disparo apretado el jugador no gira: las direcciones eligen el tipo de patada |
| Giro | `joystickAngleFromFacing` $9F69, `turnTowardDirection` $A012, `applyTurnStep` $A034, `startTurnCooldown` $9FF8 | ángulo entre lo pedido y lo actual: 0 acelera; 45° gira un paso; 90° giro rápido (**I**, `testQuickTurn` $9F07) o un paso; 135° y 180° frenan y, parado, giran. Cada paso es de 45°, cuesta 16 de velocidad y tiene una espera que crece con el cansancio. La media vuelta exacta elige el lado con el registro R |
| Velocidad | `accelerateEntity` $9F84, `brakeEntity` $9FB4, `testCoastingSpeed` $9F5F | tablas `ACCELERATION_BY_FITNESS` $A91D y `BRAKING_BY_FITNESS` $A923. Sin joystick y con velocidad 16 o más el jugador **sigue corriendo**: no frena solo |
| Cuadro | `selectEntitySpriteFrame` $A682 | cuadro = dirección + paso de animación, o tablas por acción (**I** qué muestra cada acción) |
| Movimiento | `moveEntity` $A04B, `moveEntityY` $A07B, `moveEntityX` $A0BF | paso por tabla (`Y_STEP_TABLE` $AA52, `X_STEP_TABLE` $A972), índice = banco + velocidad/16; la pelota usa la misma rutina con 16 direcciones. Es el único código que cambia posiciones |
| Límites | `testTopLimit` $A09C, `testRightGoalLine` $A10C, `testLeftGoalLine` $A12B | Y entre `PITCH_TOP_LIMIT` y 168; líneas de fondo inclinadas X = (187 − Y)/2 y X = 518 + Y/2; del estado 5 en adelante se pueden cruzar |
| Salto | `updateEntityJump` $A13F | `ENTITY_HEIGHT` sigue la curva `HEIGHT_STEPS` $AB31, la misma del pique de la pelota |

Utilidades: `entityIndexToIY` $BACE, `entityIndexToIX` $BADC, `resetEntitiesForRestart` $BA95.

Para pasar a objetos: `Jugador.avanzar(orden)` con campos posición, dirección, velocidad, acción; la pelota comparte `mover()` (una superclase `Movil`).

## Pelota (fase 4c)

La pelota es la entidad 7: comparte los arreglos de posición con los jugadores y se mueve con `moveEntity`. Todo lo demás vive en la mitad de física de la ISR, salvo la toma, que es una tarea del bucle principal.

| Método | Dirección | Qué hace |
|---|---|---|
| `applyBallFriction` | $9E43 | suelta pierde 1 o 2 de velocidad por ciclo |
| `carryBallWithOwner`, `placeBallAtOwner`, `carryBall` | $A1C0, $A250, $A802 | con poseedor: copia su dirección y velocidad (tope 80) y se ubica delante de él por tablas; en las manos según la acción |
| `kickClassFromJoystick`, `accumulateKickPower`, `storeKickPower` | $A20B, $A28C, $A29E | disparo apretado: +3 de potencia por ciclo (tope 28) y se acumulan los bits adelante / atrás / izquierda / derecha, relativos a donde mira el jugador |
| `releaseKick`, `kickSpeedFromPower`, `selectKickHeight`, `setKickLoft`, `releaseBallAsKicked` | $A2B9, $A2C5, $A2E2, $A347, $A351 | al soltar: velocidad = potencia × 4 + 48 + velocidad del jugador; adelante = rasante, atrás = globo, nada = media altura; la altura es la fase inicial del pique (`KICK_LOFT_BY_POWER` $A929) |
| `testKickSideBits`, `kickDirectionFromFacing`, `loadComputerKickDirection` | $A35D, $A39F, $A3A6 | dirección de salida: la del jugador más un desvío por el costado apretado (humano) o `COMPUTER_KICK_DIRECTION` (computadora) |
| `testBackHeelOption`, `backHeelSpeed` (**I**) | $A2F6, $A2FC | adelante y atrás juntos: taco, si la opción $7FE8 está activa. No corrió |
| `releaseBallAtFullSpeed` (**I**) | $A1F4 | suelta a velocidad 255 con el arco más alto: saque largo del arquero |
| `testBallInsidePitch`, `recordBallOut` | $A3CA, $A40D | fuera si Y sale de 65–165 o X pasa una línea de fondo inclinada; anota dónde salió para el árbitro |
| `testCrossbarHeight`, `testGoalposts`, `reflectBallDirection`, `reflectBouncePhase`, `markPostRebound` | $A438, $A47E, $A45C, $A452, $A4B4 | arco: Y 97–126 y altura menor que 24 es adentro; palos en 92–96 y 127–131, travesaño en altura 24–29: rebotan |
| `testBallInNet`, `clampBallYInsideNet`, `testNetRoof` | $A4BF, $A4CA, $A511 | después del gol la pelota queda encerrada en la red |
| `advanceBallBounce`, `reboundFromGround`, `triggerBounceSound` | $A527, $A552, $A55E | pique: curva `HEIGHT_STEPS`; cada pique vuela la mitad que el anterior |
| `advanceBallSpin`, `advanceBallRollFrame` | $A57D, $A962 | animación de rodar |
| `testBallContactAllowed` … `giveBallToEntity`, `recordLastTouch` | $AE6C … $AF89, $AFB5 | tarea del bucle principal ($AE63): la primera entidad con la pelota al pie (`testBallAtFeet` $B04F, `testBallNearEntity` $B051) la toma; guarda quién la tocó último |
| `resolveChallenge`, `drainBothChallengers` | $B09A, $B0AB | disputa con el poseedor: azar (registro R) más cansancio de cada uno; les cuesta energía a los dos |
| `deflectBallOffPlayer` (**I**), `randomReboundDirection` | $AF3D, $BBA8 | rebote en un jugador |
| `resetBallToCentre` | $BA49 | saque del medio |

| Zona | Constante | Contenido |
|---|---|---|
| $9296 | `BALL_OWNER` | 0–6 entidad que la lleva; bit 7 suelta (0xFF nadie, 0xC0 recién pateada). En r4: 107 tomas, 74 patadas |
| $9299, $929A | `KICK_POWER`, `KICK_TYPE` | carga de la patada |
| $929E | `BALL_TOUCH_COOLDOWN` | ciclos sin toma después de una patada (5) o un toque (3) |
| $92E8, $92F0, $92F8 | `BALL_Y`, `BALL_X_LOW`, `BALL_X_HIGH` | posición |
| $9310, $932D | `BALL_DIRECTION`, `BALL_SPEED` | 16 direcciones; 0–255 |
| $937E, $9386 | `BALL_HEIGHT`, `BALL_BOUNCE_PHASE` | altura 0–50; fase 0–39 (20 = arriba o reposo) |
| $92A8–$92AC | `BALL_OUT`, `BALL_OUT_X`, `BALL_OUT_Y`, `BALL_OUT_HEIGHT` | 0 adentro, 0xFF salió, 0x7F atendida, 3 rebotó en un palo |
| $92C8 | `LAST_TOUCH_IDENTITY` | último que la tocó |
| $92D5, $925D, $934C | `POST_REBOUND_COOLDOWN`, `BALL_ROLL_FRAME`, `BALL_SPIN_ACCUMULATOR` | |

Evidencia: escritores de cada celda en `addresses.tsv` y una corrida que registró cada cambio de valor con su cuadro (subclase `EmlynWatch`, ver fase4-pelota-jugadores.md): `BALL_OUT` pasó a 0xFF 10 veces, cada una seguida por gol, lateral o córner; un solo rebote en un palo (cuadro 47455). El canal 5 de sonido queda confirmado como el golpe de la pelota (patada, pique, palo, toque).

Para pasar a objetos: `Pelota` con `patear(potencia, tipo, direccion)`, `picar()`, `salio()`; el poseedor es una referencia a `Jugador` o nada; las reglas del arco son de `Cancha`.

## Plantel: 22 jugadores, 7 entidades (fase 4d)

Las 7 entidades son una **ventana sobre los 22 jugadores**. Los que no se ven no existen: cuando una entidad queda fuera de la cámara se la reasigna a otro jugador que corresponda a la zona que se está viendo, ubicado en su posición de formación.

| Método | Dirección | Qué hace |
|---|---|---|
| `beginRosterScan`, `testEntityRecyclable` | $ABC3, $ABC9 | tarea del bucle principal ($ABBC): busca una entidad sin humano, en estado libre y fuera de la cámara |
| `testTeamsEntering`, `testEntryInterval`, `findPlayerNotEntered`, `sendPlayerOntoPitch` | $AC9C, $ACA2, $ACAE, $ACC6 | antes del saque inicial entra un jugador cada 30 ticks, caminando desde arriba |
| `classifyCameraZone`, `testEntityBelongsToZone` | $ADF0, $ACE7 | 5 zonas por X de cámara; cada zona admite un rango de números (0–3, 4–7, 7–10, 8–10, 8–10): es la formación |
| `pickPlayerNumberForZone`, `switchZoneToOtherTeam`, `testNumberAlreadyOnScreen` | $AD27, $AD40, $AD54 | elige al azar un número del rango que no esté en pantalla |
| `assignPlayerToEntity`, `loadFormationPosition`, `placeEntityAtFormationPosition` | $AD6C, $B641, $ADC7 | identidad nueva, posición de `FORMATION_Y` / `FORMATION_X` corrida al borde de la ventana. 123 reasignaciones en r4 |
| `testCameraNearGoalEnd` (**I**) | $ABE5 | cerca de un fondo balancea los equipos y trae al número 0; el informe lo leyó como fuera de juego |
| `markAllPlayersEntered`, `clearPlayersEntered` | $B7A9, $B93D | entretiempo: los 22 salen, se invierten `SCORE` y `FIRST_TEAM_SIDE`, y vuelven a entrar |
| `locatePlayerRecord` | $BB2A | registro del jugador: `PLAYER_RECORDS` + 13 × índice |
| `refreshEntityFitness`, `nextFitnessStep` | $BAEA, $BB45 | energía → escalón de cansancio (umbrales 75, 50, 30, 15) más 2 bits de habilidad → `ENTITY_ACCELERATION`, `ENTITY_TACKLE`, `ENTITY_SPEED_BANK` |
| `drainPlayerEnergy`, `drainAllPlayersEveryHalfMinute` | $BB79, $BF11 | la energía baja `ENERGY_DRAIN` por disputa y a todos cada 30 segundos de reloj |
| `copySquadsToMatch` (**I**), `locateTeamListEntry` (**I**) | $6DBC, $6256 | el menú arma el plantel del partido (fase 4f) |

| Zona | Constante | Contenido |
|---|---|---|
| $92AE–$92C3 | `PLAYERS_ENTERED` | 22 bytes (número × 2 + equipo): 0 fuera, 0xFF en la cancha |
| $7E80 | `PLAYER_RECORDS` | 22 registros de 13 bytes: nombre de 12 y habilidad; el primero de cada equipo es el nombre del equipo |
| $7FB4, $FFB4 | `PLAYER_ENERGY_HIGH`, `PLAYER_ENERGY_LOW` | energía de 16 bits por jugador (99 al empezar) |
| $7D80, $7602 | `MATCH_TEAM_NAMES`, `TEAM_LIST` (**I**) | nombres del partido (15 caracteres) y lista de equipos del menú |
| $FCC0, $FCCB | `FORMATION_Y`, `FORMATION_X` | posición de formación por número |
| $AE4F, $AE59 | `ZONE_NUMBER_RANGES`, `CAMERA_ZONE_LIMITS` | formación por zona |
| $9283 | `FIRST_TEAM_SIDE` (**I** el nombre) | qué bit de identidad tiene el primer equipo: el bit 7 de `ENTITY_IDENTITY` es el lado de la cancha y cambia en el entretiempo |
| $9272, $9273 | `ATTACKING_SIDE` (**I**), `CAMERA_ZONE` | |

Para pasar a objetos: `Equipo` (nombre, 11 `FichaJugador` con nombre, habilidad y energía) y `Plantel.entidadPara(zona)`; la ventana de 7 entidades es una optimización que un `lift` podría quitar simulando los 22.

## Geometría (fase 4d)

Primitivas que usan el plantel, la toma de la pelota y la IA, sobre dos posiciones de trabajo: `copyEntityIYPosition` $B2E0 → `POSITION_A`, `copyEntityIXPosition` $B2FE → `POSITION_B` (releen `TICKS` porque la ISR mueve las entidades mientras tanto), `positionDeltaAndQuadrant` $B31C (`DELTA_X`, `DELTA_Y`), `directionToTarget` $B35B (`DIRECTION_TO_TARGET`, una de 8), `approximateDistance` $B6C0 (`DISTANCE` = max(2·dx, 3·dy), `MIN_DISTANCE`), `testEntityOutsideCamera` $B69F, `testBallNearEntity` $B051. Temporizador general: `startTimer` $B6EF, `testTimerElapsed` $B6FA.

## Partido

`matchInterruptHandler` $963E y `finishMatchInterrupt` $9A2C: la ISR del partido (8.937 corridas en 4.467 cuadros). Guarda registros y SP ($9251), cuenta ticks ($9280) si no hay pausa, alterna dos fases ($9281), y al final de cada cuadro lee pausa, controles y la tecla T. Zonas: `PAUSE_STATE`, `QUIT_REQUESTED`; el reloj ($92A3/$92A4), la duración ($9282) y el estado del partido ($92A0) aparecen en el camino pero no se nombraron (**pista**).

## Sonido (fase 4b)

Todo el sonido del partido sale dentro de la ISR, con bucles de espera, por el bit 4 del puerto 0xFE. Es un sistema de 6 canales con prioridad fija.

| Método | Dirección | Qué hace |
|---|---|---|
| `playSoundEffects` | $954F | una pasada por interrupción: descuenta los canales activos y hace sonar solo el primero activo |
| `beginSoundTriggerScan` | $99C0 | mitad de dibujo: pasa los disparadores a los canales |
| `toggleSpeaker`, `delayLoop` | $961F, $9638 | medio período de un tono y su retardo |
| `stepNoiseGenerator`, `outputNoiseBit` | $9603, $962A | ruido: registro de 32 bits y su bit al parlante |
| `soundRhythmGate` (**I**) | $95DA | corta los canales 3 y 4 con un patrón de 8 bits (0xDE / 0xEA) |
| `loadTableWord`, `addAToHL` | $95F4, $95FD | utilidades de tabla |

| Canal | Disparador | Forma | Duración (ticks) | Quién lo dispara en r4 | Evento (**I**) |
|---|---|---|---|---|---|
| 0 | $92DB | tono corto (21 semiperíodos) | 14 | $B82C ×28, $B9DF ×4 (con el gol), $C585 ×2 | silbato |
| 1 | $92DC | el mismo tono con trino | 50 | $B99F ×1 (cuadro 19625) | silbato largo del final |
| 2 | $92DD | ráfaga de ruido que se apaga | 75 | $BA2B ×44, $D17E ×294 | tribuna |
| 3 | $92DE | tono con ritmo | 119 | $B72A | canto |
| 4 | $92DF | ruido con ritmo | 119 | $B725 ×6 (la primera al arrancar el partido) | palmas |
| 5 | $92E0 | un golpe grave | 3 | $A2ED, $A333, $A55E, $B042 (física de la pelota) | pique o patada |

Constantes: `SPEAKER_STATE` $9247, `SOUND_TRIGGERS` $92DB, `SOUND_CHANNELS` $957E, `SOUND_HANDLERS` $9572, `NOISE_LFSR` $961B. El generador de ruido no es el azar del juego (ese es el registro R).

Para pasar a objetos: `Sonido.disparar(canal)` es lo único que ve el resto del juego (una escritura en `SOUND_TRIGGERS + n`); cada canal sería un objeto con duración y generador.

## Cámara (fase 4a)

`CAMERA_X` $924D (16 bits, 0–492, 1 unidad = 2 píxeles) la mueve la mitad de física (fase 4c: `cameraBallOffset` $A59C decide el objetivo `CAMERA_TARGET_X` $924F y `moveCamera` $A63E se acerca de a 3 por ciclo; `CAMERA_LEAD` $92A1 mantiene la pelota en el tercio de atrás de la ventana, para ver hacia dónde va el juego, y cambia de sentido cuando la pelota se escapa por el otro lado; solo sigue a la pelota con el bit 6 de `MATCH_STATE`); de ahí salen `CAMERA_X_BYTE` $927E (X/4, columna de bytes) y `CAMERA_X_PHASE` $927F (X mod 4). Todo el dibujo de la cancha y de los sprites se calcula contra esos dos valores. 

## Cancha (fase 4a)

La ventana del campo (columnas 3–28, líneas 56–191) se redibuja entera en cada interrupción de dibujo, en este orden:

| Método | Dirección | Qué hace |
|---|---|---|
| `beginClearPitchWindow`, `clearPitchCharacterRow` | $9689, $9698 | borrado por pila: 13 `PUSH` por línea, 17 filas (15,8 millones de escrituras en r4) |
| `locateHalfwayLine`, `drawHalfwayLineCell`, `drawHalfwayLineEnd` | $971F, $973E, $975C | línea de mitad de cancha (byte 77 del mundo) |
| `drawBottomTouchline`, `drawTopTouchlineLeftView` (**I**), `drawTopTouchlineRightView` (**I**), `drawTopTouchlineRightEnd` | $9767, $978B, $97B2, $97D2 | líneas de banda (y = 188 y y = 87) |
| `beginPenaltyAreaLines` (**I**) | $97E4 | las 4 líneas horizontales del área a la vista |
| `selectPitchEndDiagonals`, `drawPitchDiagonal`, `drawPitchDiagonalBody` + `V0`..`V7` | $9815, $9AF3, $9AF7 | línea de fondo y costados de las áreas, inclinados: código generado |
| `generateDiagonalCode`, `emitDiagonalStep`, `emitDiagonalLastStep`, `emitDiagonalColumnChange`, `storePitchCurvePointer` | $9AA3, $9ACE, $9AD8, $9ADF, $9A8F | la mitad de física escribe el código de las diagonales del cuadro siguiente |
| `beginPitchCurves` (**I**), `drawPitchCurveRun`, `followPitchStripPointer` | $989B, $98AE, $9A7A | círculo central y arcos desde descriptores por franja ($8000) |

Para pasar a objetos: `Cancha.dibujar(camara)`; las 8 versiones de `drawPitchDiagonalBody` son un solo método con dos parámetros (fase 0–3 y sentido), y `generateDiagonalCode` desaparece.

## Sprite (fase 4a)

Dos etapas: pre-render a un buffer por entidad (repartido 3 + 4 entre las dos mitades de la ISR) y volcado con máscara en orden de profundidad.

| Método | Dirección | Qué hace |
|---|---|---|
| `prerenderSprites`, `prerenderSpritesLoop` (**I** el bucle interno) | $9B1C, $9B23 | arma la imagen desplazada (4 fases), espejada y con máscara; el bucle interno se arma con `LDIR` (8 versiones) |
| `prerenderEntities2To0`, `prerenderEntities6To3AndReadQuitKey`, `burnEqualizerCycle` | $9667, $A674, $9680 | los dos llamadores y el igualador de tiempo |
| `testDrawOrderReady`, `publishDrawOrder` | $A65F, $A665 | doble buffer del orden de dibujo |
| `beginSpriteLoop`, `selectSpriteInDrawOrder` (**I** el sentido del orden), `spriteScreenColumn`, `spriteTopScreenY`, `locateSpriteRows`, `blitSpriteRow`, `nextSpriteInLoop` | $98AB, $990D, $9939, $995C, $997C, $999A, $99B9 | volcado: 24 filas de 3 bytes con máscara, recorte arriba |
| `locateBallImage`, `drawBallShadow`, `ballScreenY`, `drawBallRow` | $9C9F, $9CD1, $9CE3, $9CFD | la pelota (entidad 7): sombra y 12 imágenes |
| `testEntityIsHumanForMarker`, `testMarkerHidden`, `locateControlMarker`, `drawControlMarkerRow`, `advanceBlinkPhase` | $9951, $9DA2, $9DAF, $9DDC, $9A08 | indicador sobre el jugador que maneja un humano |

Constantes: `SPRITE_IMAGE_POINTERS` $DE56, `BALL_IMAGES` $9D26, `DRAW_ORDER` $928C, `DRAW_ORDER_NEXT` $9284, `DRAW_ORDER_READY` $9294, `SPRITE_LOOP_COUNTER` $925F, `PRERENDER_ROWS` $9248, `BLINK_PHASE` $92D3.

Para pasar a objetos: `Sprite.dibujar(pantalla, camara)` por entidad; el pre-render y el igualador son optimizaciones del Z80 que un `lift` puede quitar.

## Marcador (fase 4a)

| Método | Dirección | Qué hace |
|---|---|---|
| `enterMatch`, `leaveMatch` | $93CC, $9534 | arman y desarman la pantalla del partido (IM 2 / IM 1) |
| `fillAttributeRects`, `drawScoreboardBars` (**I**), `swapTeamBadges` (**I**), `swapBadgeBlock`, `drawTeamNames` (**I**) | $DD52, $DD72, $C156, $C165, $C186 | colores, piezas fijas, escudos y nombres |
| `updateScoreDigits`, `refreshScoreText`, `drawScore` | $7E4A, $7DB8, $7DCB | goles → texto "00-00" → pantalla, solo si cambió |
| `testSecondElapsed`, `loadClock`, `advanceClockSecond`, `advanceClockMinute`, `storeClock`, `formatClockMinutes`, `formatClockSeconds`, `drawClock` | $7DDD–$7E3C | el reloj: un segundo cada 50 ticks, texto "mm:ss" |
| `drawText`, `nextPixelRow`, `byteToTwoDigits` | $C1CD, $C1F2, $7D60 | texto con la fuente de la ROM |

Constantes: `SCORE` $9253, `SCORE_SHOWN` $9255, `SCORE_TEXT` $C201, `CLOCK_MINUTES` $92A3, `CLOCK_SECONDS` $92A4, `CLOCK_LAST_SECOND_TICK` $9257, `CLOCK_TEXT` $C206, `HALF_MINUTES` $9282, `TICKS` $9280.

## MenuTexto (fase 4a)

El menú tiene su propio sistema de texto de 42 columnas (fuente de 6 píxeles): `printMenuChar` $5D24, `printMenuText` $5CF6, `drawMenuGlyph` $5DAD, `paintGlyphAttribute` $5CDD, `writeGlyphRow` $5DA3, `shiftGlyphBufferRight` $5D8D (y ×2, ×4), `xorMenuCursor` $5E60, `moveMenuCursor` $5E2F (**I**), `paintMenuAttributeRun` $5F4E, `clearMenuScreen` $5CC0, `setMenuAttribute` $5CD2, más las rutinas de la ROM `romClearLines` $0E44 y `romPixelAddress` $22B0. Constantes: `MENU_PRINT_POS` $5C1E, `MENU_ATTR` $5C20, `MENU_CURSOR_POS` $5C76, `MENU_FONT` $70C4, `MENU_CURSOR_IMAGE` $7494, `GLYPH_BUFFER` $DB56.

## IA: cómo juega la computadora

Lo que el piloto confirmó:

1. **La computadora no mueve jugadores: les escribe el joystick.** Escribe en `ENTITY_JOYSTICK` el mismo byte que `copyHumanControlsToEntity` copia para un humano, y la física de la ISR lo consume sin saber de quién vino. Después de la entrada, humano y computadora son el mismo camino.
2. **El paso de dirección a joystick es un solo método:** `directionToJoystickBits` $D11B con la tabla `DIRECTION_TO_JOYSTICK` $B639 (inversa de la del humano). Tiene 4 llamadores y todos escriben el joystick de una entidad.
3. **Los escritores más usados** (corridas en r4): `setEntityJoystickFromDirection` $B604 (12.474), `setEntityJoystick` $B59F (9.227) y $BBBC (9.066, el arquero según el informe). Escriben `(IY + ENTITY_JOYSTICK)` o `(IX + ENTITY_JOYSTICK)` 22 métodos: $ACC6, $ADC7, $AFAC, $B287, $B3D1, $B59F, $B604, $B780, $BA95, $BBBC, $C7A1, $C850, $CC1A, $CE28, $CF11, $CF56, $D10C (no corrió), $D1B8, $D1D9, $D2D4, $D2DE, $D7D4. Esa lista es el punto de entrada para la fase 4h: cada uno es una decisión distinta (ir a la pelota, marcar, patear, arquero, saques).
4. **Cómo se elige la dirección** (leído por encima en las piezas `$93CB_9` y `$93CB_13`, sin nombrar: **I**): la geometría deja en $9271 la dirección hacia el destino y en $9275 la deseada; se compara la diferencia, si es chica va directo, si es de media vuelta decide el lado con `LD A,R` (el azar del juego, en $B5E7) y gira de a 0x10; el resultado pasa por `directionToJoystickBits`. Si el jugador ya está en el destino ($9261/$9262 = 0) y va lento, se lo frena poniendo la velocidad (−53) en 0. `oppositeDirectionToJoystickBits` $B549 sirve para retroceder.
5. **Las órdenes** (`ENTITY_ORDER`, $935B + entidad) las escriben tres sitios: $B115 y $B298 (la IA y el traspaso de control) y $9E94 (el humano al soltar el disparo). Los lectores son $B109, $B162, $B169 y $D6CD: ahí está la decisión por jugador que el informe ubica en $B0E8.

Lo que falta para entenderla (fase 4h): quién elige el destino de cada jugador ($9263–$9268), cómo se reparte el trabajo entre las tareas del bucle principal (`$93CB` y sus 58 piezas), la máquina de estados por jugador (campo −37, tabla $C778 según el informe) y el pase y el remate. El informe de octubre (§8) da un mapa de todo eso a confirmar.

Para pasar a objetos: la IA sería otra implementación de `Control` por entidad, y `ENTITY_CONTROL` bit 7 es hoy el `if` que elige entre las dos.

Pistas nuevas de la fase 4 para la IA:

6. **El sonido marca decisiones.** `$D17E` (dentro del rango de la IA) dispara el canal 2 y guarda la identidad del jugador en $9274; corrió 294 veces solo entre los cuadros 14291 y 16899, y lee $92D1 (banderas del arquero según el informe). `$B725`/`$B72A` eligen con el registro R ($B717) si suena el canal 3 o el 4. Son puntos donde se puede fechar una decisión en la grabación.
7. **`ENTITY_IDENTITY` contra $9283** es cómo el código sabe de qué equipo es una entidad (el pre-render lo usa para el color): la misma comparación debe separar "mi equipo" de "el rival" en la IA.
8. **Las posiciones que mira la IA ya tienen nombre:** `ENTITY_X_LOW/HIGH`, `ENTITY_Y`, `CAMERA_X`; `$92E8` es la Y de la pelota y `$937E` su altura.

Pistas de la fase 4c/4d para la IA:

9. **La computadora patea con las mismas celdas que el humano.** Escribe `KICK_TYPE` ($D2B2: 0, 1 o 2), `KICK_POWER` ($D2E5, $B8B0) y la dirección de salida en `COMPUTER_KICK_DIRECTION` $92CE (escritores $B8A8, $CB0B, $CF7F, $D0D0); `releaseBallAsKicked` usa esa celda en vez de la dirección del jugador cuando el que patea no es humano. $92CF sería la potencia decidida (lectores $D2C3, $D2E2, $CA5A).
10. **Tomar la pelota no es una decisión**: `testBallContactAllowed` da la pelota a cualquier entidad que la tenga al pie, humana o no. La IA solo tiene que llevar al jugador hasta ahí.
11. **Sin joystick el jugador sigue corriendo** (`testCoastingSpeed`): la IA no necesita escribir el joystick en cada ciclo, solo cuando cambia de idea; para frenar tiene que pedir la dirección contraria o poner la velocidad en 0 (lo hace: punto 4).
12. **`MATCH_STATE` no es como decía el informe**: en juego vale 0xC0 (no 2 ni 5); 3 y 4 son gol, 2 la vuelta al centro, 1 el fin del tiempo. En los saques (`MATCH_STATE & 0x0F` distinto de 0) solo puede tocar la pelota la entidad cuyo `ENTITY_STATE` es ese número (`testEntityMayTouchBall` $AE88): así se reserva la pelota para el que saca.
13. **La formación está en `classifyCameraZone`** (rangos de números por zona) y en `FORMATION_Y` / `FORMATION_X`: es a dónde "vuelve" un jugador y qué jugadores hay cerca de la pelota. `testTeammateCandidate` sería $B24A (leído, sin nombrar): no humano, estado libre, con número, de mi equipo y no el que acaba de tocarla.
14. **El que acaba de patear no puede volver a tomarla** mientras el bit 7 de $92CD esté puesto y `LAST_TOUCH_IDENTITY` sea él.
15. **Usos del azar (registro R) vistos acá**: lado de la media vuelta ($A01F), número de jugador que entra a la zona ($AD21), disputa ($B0C5, $AF15), dirección de rebote ($BBA8).
16. **Estados de jugador vistos desde la física**: menos de 5 = juego normal (no puede salir de la cancha y su entidad se puede reciclar); 9 = suelta larga; 10 = arquero con la pelota (la pelota no rueda, altura en las manos); 12 = el que patea con `MATCH_STATE` 0xCC.
