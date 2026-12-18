# Abstracciones candidatas de Emlyn

Del piloto de teclado y control (fase 3), de la tanda de pantalla y sonido (fase 4a/4b) de la de pelota, jugadores y equipos (fase 4c/4d) de la de estado del partido y menús (fase 4e/4f) y de la de la IA (fase 4h), 2026-12-18. Cada abstracción lista sus métodos (nombre nuevo y dirección original), sus zonas de memoria y la evidencia. En la fuente anotada están marcadas con `@abstraccion <Nombre>`: `grep -n "@abstraccion" translator/src/annotated/java/com/fpetrola/z80/minizx/emulation/Emlyn.java`.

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
| −60 ($931F) | `ENTITY_CONTROL` | bit 7 = tiene el mando (indicador), bit 0 = cuál jugador. Bit 6 = ese mando lo ejerce la computadora (fase 4h): 0x80 / 0x81 humano, 0xC1 el jugador activo del rival |
| 0 ($935B) | `ENTITY_ORDER` | orden para el jugador, bit 7 = pendiente. Solo nombrado en 3 accesos (**I** el resto de los bits) |
| −122 ($92E1) | `ENTITY_Y` | Y en pantalla de la línea de arriba del sprite (pies 24 líneas más abajo). 23 accesos |
| −114 / −106 ($92E9 / $92F1) | `ENTITY_X_LOW`, `ENTITY_X_HIGH` | X en el mundo, 16 bits, 1 unidad = 2 píxeles. 21 + 17 accesos |
| −67 ($9318) | `ENTITY_IDENTITY` | bit 7 = equipo, bits 0–6 = número (0 = vacío). 87 accesos; **I** fuera del pre-render |
| +28 ($9377) | `ENTITY_HEIGHT` | altura del salto en píxeles |
| +51 ($938E) | `ENTITY_FROZEN` | distinto de 0 = el indicador parpadea: la IA le sacó el mando al humano para apartarlo en una reanudación (fase 4h, `takeOverHumanEntity`) |
| +65, +73, +82, +90 | `ENTITY_SPRITE_FRAME`, `ENTITY_SPRITE_ROWS`, `ENTITY_SPRITE_BUFFER_LOW/HIGH` | cuadro (bit 7 = espejo), alto y buffer pre-renderizado: ver Sprite |
| −98 / −90 | `ENTITY_Y_FRACTION`, `ENTITY_X_FRACTION` | fracciones de la posición (punto fijo) |
| −82 ($9309) | `ENTITY_DIRECTION` | dirección: 0x00 arriba, 0x20 derecha, 0x40 abajo, 0x60 izquierda, de a 0x10. El informe de octubre la tenía invertida (decía 0x00 = sur). 55 accesos |
| −53 ($9326) | `ENTITY_SPEED` | velocidad 0–127 (tope 80 con la pelota). 54 accesos |
| −45 ($932E) | `ENTITY_SPEED_BANK` | banco de las tablas de paso: 0, 0x20, 0x40 según cansancio y habilidad |
| −37 ($9336) | `ENTITY_STATE` | el rol del jugador, 13 valores más las marcas (tabla en la sección de la IA, fase 4h) |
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

`matchInterruptHandler` $963E y `finishMatchInterrupt` $9A2C: la ISR del partido (8.937 corridas en 4.467 cuadros). Guarda registros y SP ($9251), cuenta ticks ($9280) si no hay pausa, alterna dos fases ($9281), y al final de cada cuadro lee pausa, controles y la tecla T. Zonas: `PAUSE_STATE`, `QUIT_REQUESTED`; el estado del partido está en la sección de la fase 4e, más abajo.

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

## Estado del partido (fase 4e): Planificador, Partido, Árbitro, Reanudación, Cartel

El partido es una subrutina del menú (`callMatchFromMenu` $93C3 por los vectores `newMatchVector` $7FF7 y `resumeMatchVector` $7FFA) y vuelve por `leaveMatch` con E = cómo terminó (0xFF se apretó T, 0 terminó, 1 pausa más B con la pelota parada) y BC = goles. Las cinco abstracciones de abajo salen de leer el Z80 desensamblado y de la línea de tiempo de `MATCH_STATE` en r4.

### Planificador

`matchMainLoop` $93CB es el método gigante: las 8 tareas terminan con `JP $94AA`, así que el decompilador las dejó todas dentro de un cuerpo (y sus piezas `$93CB_n`). Cada entrada de tarea tiene un comentario dentro del cuerpo.

| Tarea | Dirección | Período (ticks) | Qué hace |
|---|---|---|---|
| 0 | $AB5A | 12 | orden de dibujo por profundidad |
| 1 | $AE63 | 3 | toma y disputa de la pelota |
| 2 | $B0E8 | 3 | a quién se manda a la pelota (IA) |
| 3 | $C25E | 12 | cartel de abajo |
| 4 | $DE30 | 9 | marcador, reloj y teclas de pausa |
| 5 | $ABBC | 3 | plantel: entrada y reciclado de entidades |
| 6 | $B3C4 | 0 (siempre) | jugador en turno: árbitro de la pelota afuera, roles y estado de cada jugador |
| 7 | $BF2B | 6 | choques; al final, el paso del árbitro |

Métodos: `testQuitRequested` $94AD, `selectNextTask` $94B3, `testTaskPeriodElapsed` $94C6, `stampTaskRun` $94D2, `loadTaskAddress` $94D6. Constantes: `CURRENT_TASK` $9295, `TASK_TIMING` $94DF, `TASK_ADDRESSES` $94EF. Con `PAUSE_STATE` distinto de 0 no se miran los períodos.

### Partido: la máquina de `MATCH_STATE`

`refereeStep` $B710 despacha por estado (tablas $B74C / $B752). Valores y transiciones, con el cuadro de r4 donde se vio cada una:

| Valor | Qué es | Quién lo pone | Sale a |
|---|---|---|---|
| 0 | antes del saque del medio; los equipos entran | `resetMatchVariables`, `resetStateForNewHalf` (19675) | 0xC0 por `startPlay` |
| 0xC0 | en juego | `startPlay` $B837 (8792, 12677, 15278, 17513, 35650, 45153), `resumePlay` $CA60 | 1, 3, 4, 0xC5, 0xC6, 0xC8, 0xCA, 0xCB, 0xCC |
| 1 | fin del tiempo: salen y se cambia de lado | `endHalf` $B996 (19625, reloj en 2:00) | 0 por `swapSides` → `resetStateForNewHalf`, o fin del partido (`endMatch`, **I**) |
| 4 | gol con el goleador en pantalla: festeja | `startGoalCelebration` $BA17 (14289, 16474) | 3 por `endGoalCelebration` $D18E |
| 3 | gol: espera de 125 ticks | `startGoalPause` $BA10 (11777, 55103) | 2 por `returnToCentreAfterGoal` $BA33 |
| 2 | vuelta al medio (igual que 0, con el reloj andando) | `returnToCentreAfterGoal` (12062, 14801, 17029) | 0xC0 |
| 0xC5 | lateral | `storeRestartState` $C532 (50397) | 0xC0 (51084) |
| 0xC6 → 0xC7 | córner; 0xC7 = el que saca ya apunta | $C532 (52440), `startCornerAim` $CA9D (54338) | 0xC0 (54571) |
| 0xC8 → 0xC9 | saque de arco; 0xC9 = el arquero ya corre a patear | `placeGoalKick` $C4E1, `startGoalKick` $CC62 (**I**: no corrió) | 0xC0 |
| 0xCA | el arquero tiene la pelota | $BC3A (18614, 36542) | 0xC0 (18954, 36919) |
| 0xCB | tiro libre | `awardFreeKick` $C5E5 (**I**: no corrió) | 0xC0 |
| 0xCC | penal | `awardPenalty` $C5CA (**I**: no corrió) | 0xC0 |

Bit 7 = se puede disputar la pelota; bit 6 = la cámara sigue a la pelota; el nibble bajo es el `ENTITY_STATE` que recibe quien ejecuta la reanudación. El informe de octubre daba 0xC9 como tiro libre y 0xCB/0xCC como "penal, gol": no es así.

- **Saque del medio** (`testTeamsReadyForKickoff` $B7D6 … `aimKickoffPass` $B898): espera a que las 7 entidades estén quietas, dentro de la cancha y sin joystick y a que la cámara llegue; 50 ticks después (silbato a los 23) pone 0xC0, reparte el control humano según `OPTION_GAME_MODE` (`assignKickoffControl`) y le da la pelota al número 7 del equipo de `KICKOFF_SIDE`. Space saltea la entrada de los equipos (`skipTeamsEntry` $B75E, 53 corridas).
- **Fin del tiempo** (`endHalf`, `waitTeamsLeftPitch`, `swapSides` $B8ED): cuando los 22 salieron (o con Space) se intercambian los dos bytes de `SCORE` y se invierte `FIRST_TEAM_SIDE`. Al terminar el segundo tiempo: alargue de (duración + 2) / 3 si hay empate y la opción lo pide (`computeExtraTimeLength`, **I**), o `returnFinalScore` $B934 (**I**: en r4 los tres partidos se abandonaron con T).
- **Gol** (`scoreGoal` $B9D2): la pelota salió entre los palos (Y 94 a 128) con altura menor que 30. Suma a `SCORE`, silbato, y busca al goleador (`LAST_KICKER_IDENTITY`) en pantalla. Saca del medio el equipo que lo recibió.
- **Reloj**: corre con `MATCH_STATE` 2 o más y se detiene solo al llegar a `HALF_MINUTES`:00. Pausa más V lo adelanta al final del tiempo (`skipClockToEndOfHalf` $7DAD, **I**: no corrió).
- **Pausa más B**: con la pelota parada sale al menú con E = 1 (`testDeadBallForMenuExit` $DE47, **I**); con la opción $7FEA, que el menú no escribe, marca una falta contra el que lleva la pelota (`markFoulAtBall` $DE01, **I**): es el único camino que se encontró hacia el tiro libre y el penal.

Constantes: `MENU_RETURN_ADDRESS` $9249, `MENU_SAVED_SP` $924B, `KICKOFF_SIDE` $92A6, `TIMER_START` $92C4, `EXTRA_TIME` $92C5, `ROSTER_FROZEN` $92C6, `LAST_KICKER_IDENTITY` $92AD (**I**), `PLAYER_GOALS` $7F9E, `ENERGY_DRAIN_TABLE` $9510.

### Árbitro: la pelota afuera

`decideRestart` $C48B (dentro de la tarea del jugador en turno, 1 de cada 8 ticks o apenas sale la pelota):

| Por dónde salió | Último toque | Reanudación |
|---|---|---|
| Y menor que 65 o desde 166 | cualquiera | lateral 0xC5 para el otro equipo (`storeRestartState`) |
| fondo, fuera de los palos o alta | el que defiende ese arco | córner 0xC6 (`awardCorner` $C501, 1 corrida) |
| fondo | el que ataca | saque de arco 0xC8 (`awardGoalKick` $C4CA, **I**) |
| entre los palos y baja | — | gol (lo cobra `refereeStep`) |
| `BALL_OUT` = 0x81 | — | falta: penal 0xCC dentro del área del infractor, si no tiro libre 0xCB (`awardFoul` $C59A, **I**) |

`findRestartTaker` $C546 elige a la primera entidad del equipo que saca que no sea el arquero ni la maneje un humano; `handBallToOtherTeam` $C576 invierte `LAST_TOUCH_IDENTITY`, toca el silbato y suelta la pelota. **Sí hay faltas en el juego normal** (fase 4h): `callFoulForTackle` $BFE7, en la tarea de choques, pone `BALL_OUT` = 0x81 cuando una barrida llega al cuerpo del poseedor rival; no corrió en r4. **No hay fuera de juego**: lo que el informe de octubre leyó así ($AC03–$AC96) es `countTeamsOnScreen` / `chooseTeamToReinforce`, que decide de qué equipo es la próxima entidad que entra a pantalla. **El arquero es el número 0** de cada equipo (`findKeeperEntity` $C4D3) y el que saca del medio es el 7.

Geometría del área: `testInsidePenaltyArea` $D67E, `testInsideAreaOrArc` $D67A (**I**; antes `testInsideSixYardBox`), `testBeyondSlantedLine` $CC8E (la línea de fondo es inclinada: la X depende de la Y). Constantes: `OUT_RECHECK_COUNTDOWN` $92DA, `TEAM_COUNTS` $92D6.

### Reanudación: quién saca y cómo

Las rutinas por `ENTITY_STATE` (tabla $C778) que ejecutan la reanudación: 5 lateral (`aimThrowIn` $CA19: gira hacia adentro y levanta la pelota), 6 y 7 córner (`startCornerAim`, `kickCorner` $CABE, de globo), 8 colocar la pelota tras 100 ticks (`placeBallAtRestartSpot` $CC1A, **I**), 9 saque de arco, 11 tiro libre. El que saca suelta la pelota cuando `RESTART_KICK_READY` $92D0 pasa a 1: un humano de su equipo aprieta el disparo solo (`testHumanFiresRestart` $D6B8) o pasa una espera al azar de 75 a 229 ticks (`testRandomDelayElapsed` $D3AE). `resumePlay` $CA60 vuelve a 0xC0 (4 veces en r4). Constantes: `CORNER_AIM_DIRECTION` $929D, `BALL_PLACED` $92D1 (**I**), `COMPUTER_KICK_POWER` $92CF.

### Cartel

La línea de abajo de la pantalla (tarea $C25E): el nombre del jugador que maneja cada humano (`showControlledPlayerName` $C283), el mensaje de la reanudación con una flecha hacia el lado que saca (`buildRestartBanner` $C2C3; textos THROW-IN, CORNER, FREE-KICK, PENALTY, GOAL-KICK en `BANNER_MESSAGES` $C212), "NOMBRE SCORES!" o "AN OWN GOAL" (`buildGoalBanner` $C3B1, que además suma el gol en `PLAYER_GOALS`: `creditGoalToPlayer` $C403), "GAME PAUSED" / "EXTRA TIME", y con pausa más Space el crédito del autor (`drawAuthorCredit` $C375). Constantes: `BANNER_STATE` $92D4, `BANNER_TEXT` $FF01, `BANNER_STATES` $C211, `SHOWN_PLAYER_IDENTITIES` $9258.

## Menú (fase 4f): Menu, Opciones, Equipos, Competencia

El menú es un programa aparte (IM 1, teclado de la ROM) manejado por datos. Lo que se entendió, de más a menos seguro:

### Menu: páginas y cursor

Un cursor que se mueve con los mismos controles del partido (`pollMenuCursor` $5F89, `testFireJustPressed` $5F79) sobre una barra de 4 pestañas (`runCurrentScreen` $5FEE) y, debajo, la página elegida (`enterMenuPage` $6031, `drawMenuPage` $608A, `menuPageLoop` $603C). Cada página es un descriptor (`MENU_PAGE_DESCRIPTORS` $5C96: cantidad de renglones, columnas y rótulos empaquetados) y una tabla de rutinas por renglón (`MENU_PAGE_HANDLERS` $5C9E). Los rótulos se leyeron desempaquetando los descriptores:

| Página | Renglones → rutina |
|---|---|
| 0 OPTIONS | DURATION, 1 OR 2 VS C, EXTRA TIME, VIEW C VS C, HOME & AWAY, PRACTISE, SKILL LEVEL, EQUAL SKILL, BACKHEELS, KICK DIRECTIONS, AUTO GOALIE, AUTO RESELECT, PTS FOR WIN, SUBSTITUTES → `changeOption` $62A3 |
| 1 COLOURS | PITCH COLOUR $62D7, PLAYER COLOUR $62DC |
| 2 GAME | PLAY MATCH `playMatch` $6DDA · ARRANGE FRIENDLY `arrangeFriendly` $70EC · PICK TEAM $6844 · POSTPONE MATCH $711A · START CUP / LEAGUE / SEASON $6B33 · EDIT TEAM `editTeam` $683D · TEAM $62E1 · LOAD TEAM / SAVE TEAM / LOAD ALL / SAVE ALL $6A89 |
| 3 DISPLAYS | SHOW TEAMS $6485 · SHOW PLAYERS $6407 (`showPlayersScreen`) · TEAM · SHOW FIXTURES $65A0 · SHOW RESULTS $65B3 · SHOW TABLE $652E · BY TEAM / BY WEEK $6134 · WEEK $629C |

Las rutinas con solo dirección no están en la fuente (la traducción no las alcanzó) o no corrieron. Trucos de llamada que se repiten: parámetros en línea después del `CALL` (`inlineTableByte` $5D78, `printInlineText` $7218), `CALL $162C` = `JP (HL)` de la ROM y `CALL $03F4` = `JP (IX)` de la ROM (`drawListColumn` $645D, `forEachLineupPlayer` $6D62; el informe de octubre lo tomó por un tono). `setCurrentScreen` $63FE deja a su llamador como pantalla actual (`CURRENT_SCREEN` $5C2C).

### MenuTexto: texto empaquetado

Nombres y rótulos están guardados de a 3 letras en 2 bytes, con un alfabeto de 32 símbolos (espacio, apóstrofe, A–Z, 1, 2, &, y "!" como fin): `unpackText` $634E, `packTextFromBuffer` $638F, `alphabetChar` $631C, `charToAlphabetCode` $637C, `printPackedText` $63BC, `printPackedLabel` $63E2 (pone mayúscula inicial). `TEXT_BUFFER` $DB88.

### Opciones

`OPTION_VALUES` $7D4A guarda lo que se elige en OPTIONS y COLOURS; `prepareMatch` $6E5C copia 11 bytes a $7FDF–$7FE9 y los ajusta. Con nombre: `OPTION_GAME_MODE` $7FDE (0 un humano contra la computadora, 1 dos enfrentados, 2 dos en el mismo equipo, 3 demostración; **I** para 2 y 3), `OPTION_HALF_LENGTH` $7FE1, `OPTION_SKILL_LEVEL` $7FE4, `OPTION_PITCH_PAPER` / `OPTION_PITCH_INK` $7FE5 / $7FE6, `OPTION_EXTRA_TIME` $7FE7, `OPTION_INDIVIDUAL_SKILLS` $7FE9 (0 con EQUAL SKILL o en un amistoso: todos iguales y sin cansancio). Sin nombre: $7FE0 (KICK DIRECTIONS, 0 / 0x40 / 0x80), $7FE8 (BACKHEELS), $7FDF, $7FE2, $7FE3 (**I**). Métodos: `changeOption`, `adjustValueWithControls` $6115, `adjustValueWhileHeld` $62E7, `loadOptionDescriptor` $6246, `drawMenuItemValue` $616E, `durationIndexToDoubleMinutes` $6215.

### Equipos

| Zona | Formato |
|---|---|
| `TEAM_LIST` $7602 | 8 equipos × 16 bytes: nombre de 12 letras en 8 bytes + 8 bytes de la tabla de la liga (puntos, diferencia + 0x80, goles a favor, en contra, jugados × 16 + perdidos, empatados × 16 + ganados; **I**: no hubo liga en r4) |
| `PLAYED_BY_NAMES` $7682 | 8 × 8 bytes: quién maneja cada equipo; "COMPUTER" = la computadora |
| `SQUADS` $76CA | 8 × 0xD0 bytes: 16 nombres de 8 bytes y 5 columnas de 16 bytes: habilidades (`SQUAD_SKILLS`, 2 bits SPD, DEF, ATT), FIT, MAT, GLS (`SQUAD_FITNESS` y siguientes) y número en la formación (`SQUAD_LINEUP`: 1 a 11 juegan) |
| `PLAYER_RECORDS` $7E80 | lo que el partido usa: 11 por equipo × 13 bytes, armado por `copyLineupToMatch` $6D1C en el orden de la formación |

Corrige la fase 4d, que daba registros de 15 bytes para `TEAM_LIST`. EDIT TEAM: `showEditTeamScreen` $67B6, `editTeamLoop` $6859 (**I** en las ramas de habilidad y formación), `inputName` $693C (1 corrida), con copia para deshacer en `TEAM_LIST_BACKUP` $D962.

### Competencia

`playMatch` $6DDA → `prepareMatch` → `showLineupsScreen` $6F24 → `swapControlsScreen` $7174 → el partido → `handleMatchResult` $6E11. Un partido es un byte con los dos equipos (un nibble cada uno): `FRIENDLY_FIXTURE` $5C33 o el que apunta `CURRENT_FIXTURE` $7523 en la lista de la competencia, seguido de los dos goles. En r4 solo hubo amistosos abandonados, así que todo lo que pasa después de un partido terminado se leyó del código y quedó **I**: `storeResultInFixture` $6FB1, `updateLeagueTable` $7021, `addGoalsToSquads` $7006, `countMatchPlayed` $6FE5, `recoverSquadsFitness` $709C (FIT = FIT / 2 + 50). Cuando juegan dos equipos de la computadora y no se pidió verlo, el resultado sale de una simulación con azar ($6F69, sin método en la fuente).

## IA: pistas de las tandas anteriores

Lo que sigue son las pistas que dejaron el piloto y las fases 4a a 4f. La fase 4h las siguió todas: las reglas están en la sección siguiente, y donde una pista quedó corregida se dice ahí.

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

De la tanda de estado del partido y menús (fase 4e/4f):

17. **El bit 6 de `ENTITY_CONTROL` parece ser "jugador activo de la computadora"** (**I**): la tabla $B8BB de `assignKickoffControl` da 0xC1 al número 9 del equipo rival en el modo de un humano, 0x40 en el de dos humanos juntos y 0xC0 / 0xC1 a los dos números 9 en la demostración. `loadTurnEntity` $C67A separa "humano justo" (`AND 0xC0; CP 0x80`) del resto.
18. **La raíz de las decisiones por jugador es la tarea 6** ($B3C4, sin período): `ROUND_ROBIN_ENTITY` $92A7 recorre las entidades de 6 a 0 y salta por la tabla $C778 según `ENTITY_STATE` (13 rutinas: $D6E3, $CCC1, $C841, $C9C5, $C9C0, $C9F9, $CA80, $CAA6, $CBF3, $CC6C, $D244, $CB58, $D2EB). `ROUND_ROBIN_LAPS` $92D2 es su reloj: la tabla $FB1E da un período en vueltas por rol ($C744–$C75A).
19. **Los roles alrededor de la pelota los reparte `assignSupportRoles` $C614** después de cada pasada del árbitro: estados 2, 3 y 4 para los más cercanos de cada equipo, con $929B = el elegido. El código modifica tres operandos propios ($C65F, $C667, $C66F).
20. **El nivel entra por la tabla $FAFD** (3 bytes por nivel, `OPTION_SKILL_LEVEL`; el modo demostración usa el 10): $C71D copia dos de ellos a operandos de la IA ($D16D en la prueba de azar del remate, $D0C3) y el tercero a $FB2A.
21. **El pase de las reanudaciones usa la misma decisión que el juego**: `chooseRestartKick` $CAF0 → $CB05 / $CB08 dejan `COMPUTER_KICK_DIRECTION` y `COMPUTER_KICK_POWER` (potencia por distancia con la tabla $CB50).
22. **Azar con espera**: `testRandomDelayElapsed` $D3AE (75 a 229 ticks) decide cuándo saca la computadora.
23. **El arquero** ($BBBC, sin nombre) corre desde `testKeeperWhileInPlay` $C422 solo con `MATCH_STATE` 0xC0 y sin enfriamiento de toque; es quien pone 0xCA.
24. **`chooseTeamToReinforce` $AC47** (**I**) decide de qué equipo es la entidad que entra cerca de un arco: es lo más parecido a "marcar" que hay en el plantel.

## IA (fase 4h): las reglas de decisión

Cómo decide la computadora qué hace cada jugador. Sale de leer el Z80 desensamblado de $B0E8–$B6C0, $BBBC–$C130 y $C41C–$D960, de las corridas por instrucción del perfil de r4 (cada regla dice cuántas veces corrió su rama) y de un registro de valores de 60 celdas de la IA (`w4h`, 90.601 cambios). En la fuente: `grep -n "@abstraccion IA" Emlyn.java` (subetiquetas `IA.Turno`, `IA.Roles`, `IA.Marca`, `IA.Apoyo`, `IA.Perseguidor`, `IA.Poseedor`, `IA.Arquero`, `IA.Conduccion`, `IA.Nivel`), más `Control.Seleccion` y `Choque`.

Certeza de cada regla: **C** = leída en el código y su rama corrió en r4; **I** = leída en el código, la rama no corrió en r4 o hay un detalle sin entender.

### La idea general

- **No hay un "cerebro" por equipo.** Hay un reparto de roles cada 8 ticks y una rutina por rol, que corre para una sola entidad por pasada del bucle principal. Cada rutina solo elige un **destino** (`POSITION_B`) o un **botón** (el disparo); la conducción hacia el destino es común a todas, y la física no sabe si el joystick vino de un humano o de la IA. **C**
- **La IA juega para los dos equipos.** Todo jugador que el humano no maneja en ese momento, sea compañero o rival, pasa por las mismas rutinas. El nivel de dificultad solo frena al equipo contrario al del humano (`testSkillLimitedEntity`). **C**
- **Solo existen los 7 jugadores que se ven** (ventana del plantel, fase 4d). La IA no simula a los otros 15: un jugador fuera de cámara gira y acelera de golpe (`snapOffCameraHeading`, 1.657 corridas). **C**
- **El azar es el registro R**, sin semilla: lado de la media vuelta ($B5E7), pasar o no ($D02A, `testSkillLuck` $D164), empujar la pelota ($D0BF), lado de la gambeta ($D103), tipo de patada ($D2A8), atajar o desviar ($BC21), puesto para recibir ($CDCA), penal ($D365), espera del saque ($D3B4), empujón del choque ($C0F5). **C**

### Turno: quién decide y cada cuánto (`IA.Turno`, `IA.Nivel`)

La tarea 6 ($B3C4, sin período) atiende a la entidad `ROUND_ROBIN_ENTITY`, de la 6 a la 0; cada vuelta completa suma 1 a `ROUND_ROBIN_LAPS`, que es el reloj de las decisiones.

| Regla | Certeza |
|---|---|
| Fuera del juego (`MATCH_STATE` sin bit 7) el destino es fijo: 0 y 2 la posición de formación mirando al campo rival; 1 la salida de arriba al medio de la cancha; 3 y 4 quedarse donde está, salvo el goleador, que festeja ($D178) | **C** (6.116, 166 y 2.814 corridas) |
| En juego, primero corre lo común ($C41C): la atajada del arquero, y 1 de cada 8 ticks (o apenas sale la pelota, o al entrar una entidad nueva) el árbitro y el reparto de roles | **C** (14.054 turnos, 1.769 repartos) |
| A una entidad con mando humano la IA no la toca, salvo para apartarla en una reanudación del rival (córner, tiro libre) o sacarla del área (saque de arco, penal); mientras tanto el humano no la maneja (`ENTITY_FROZEN` = 0x80) | **C** (7.028 turnos de humano, 111 con la IA al mando) |
| Cada rol decide cada tantas vueltas (`DECISION_PERIODS`): apoyo 5, 6 y 7; marcas 6; el que va a la pelota según el nivel; el arquero y los roles de reanudación en cada turno. Si a la entidad en turno no le toca, la tarea pasa a la siguiente sin salir | **C** (36.208 pruebas, 7.690 decisiones) |
| Un rol de apoyo o de marca cuyo número de jugador no corresponde a la zona de la cámara vuelve a su posición de formación | **C** (2.087) |
| **Nivel** (`SKILL_TABLE`, 3 bytes por nivel, 10 en demostración). El que va a la pelota del equipo rival decide cada 20 vueltas en el nivel 1 y en cada vuelta en el 10; el sorteo de pase y gambeta acepta hasta 0x90 o hasta 0xD0; la probabilidad de empujar la pelota va de 10 a 64 sobre 256. Además: gira en arco desde el nivel 7 y carga la patada más rápido (arranca la potencia en nivel − 1) | **C**: r4 tiene los dos extremos. El primer partido se jugó en nivel 10 y los otros dos en nivel 1. Con nivel 10: 35 pases elegidos y 18 remates apuntados en 10.900 cuadros; con nivel 1: 3 y 3 en 11.400 |

### Roles: `ENTITY_STATE` (`IA.Roles`)

`assignSupportRoles` $C614 borra cada 8 ticks los roles que no sean 1 ni el de la reanudación y los reparte de nuevo:

| Estado | Rol | Quién lo recibe | Rutina |
|---|---|---|---|
| 1 | va a la pelota, o la lleva | `chooseChaser` $D46B, uno por equipo: el poseedor si es de ese equipo; si no, el más cercano a donde va a estar la pelota, sin contar al arquero ni al que acaba de patear | $CCC1 |
| 2 | apoyo adelantado | del equipo que tocó último la pelota, el jugador libre más adelantado | $C841 |
| 3 | apoyo al costado | el siguiente más adelantado | $C9C5 |
| 4 | apoyo retrasado | el siguiente | $C9C0 |
| 0x80 + n | marca a la entidad n | del equipo que defiende: el más cercano a su arco marca al estado 2, el siguiente al 3, el siguiente al 4. Si ese atacante no existe, el defensor toma el rol 3 (o 4) | `markEntity` $C794 |
| 0 | sin rol | los demás. Solo el arquero (número 0) tiene rutina; un jugador de campo en estado 0 sigue como venía | $D6E3 |
| 5 | saca el lateral | `findRestartTaker` (fase 4e) | $C9F9 |
| 6, 7 | va al córner; apunta y patea | | $CA80, $CAA6 |
| 8 | coloca la pelota a los 100 ticks | | $CBF3 |
| 9 | saque de arco | | $CC6C |
| 10 | arquero con la pelota | `keeperTryToSave` al agarrarla | $D244 |
| 11 | tiro libre | | $CB58 |
| 12 | penal | | $D2EB |

Certeza: **C** para 0 a 8 y 10 (cambios de `ENTITY_STATE` de la entidad 0 en r4: a 1 97 veces, a 2 476, a 3 271, a 4 67, a una marca 215, a 10 una). **I** para 9, 11 y 12: no corrieron; el 11 y el 12 ni siquiera tienen código en la fuente Java, se leyeron en el desensamblado.

`POSSESSION_LEADER` $929B es el estado 1 del equipo que tiene la pelota: los apoyos se ubican respecto de él y la marca de las reanudaciones va sobre él. El elegido recibe además el mando de su equipo (`ENTITY_CONTROL` 0xC1 para el rival): 76 traspasos en r4, los 76 a una entidad en estado 1. **C**

### El que va a la pelota (`IA.Perseguidor`)

| Regla | Certeza |
|---|---|
| Corre a donde va a estar la pelota: adelanta su posición por su rumbo una cantidad que crece con la distancia (1,5 × distancia / 8) y baja con la pelota lenta, tope 15 pasos (`planInterception`) | **C** (4.067) |
| Nunca frena al llegar: sigue de largo | **C** (1.198) |
| Tomar la pelota no es una decisión: se la da la tarea de la pelota al tenerla al pie | **C** (fase 4c) |
| Aprieta el disparo sin tener la pelota (y la tarea 2 lo convierte en jugada): pelota baja, a menos de 20, que no viene de frente ni se le escapa, él a 64 o más y la pelota a 80 o más → barrida; pelota a media altura → acción 12; pelota alta que viene hacia él, de frente y a menos de 40 → salto | **C** (38 disparos de la IA; en la tarea 2, contando los del humano, 14 barridas o acciones 12 iniciadas y 2 saltos). **I**: qué muestra la acción 12 y el rango de direcciones de la media altura |
| No se le tira a un compañero | **I**: el código lee la identidad de la "entidad 7" (la pelota), que cae en el byte de mando de la entidad 0; parece un error del juego original |
| En una reanudación del rival se aleja de la pelota y marca al que saca; en una propia va a uno de 8 puestos al azar alrededor del punto (lateral, tiro libre) o del arco (córner), y cambia de puesto si queda marcado | **C** (123 y 12 corridas); **I** los puestos limitados cerca de los fondos |

### El que lleva la pelota (`IA.Poseedor`)

Decide por la zona de la cámara vista desde su equipo (`CAMERA_ZONE`: 0 = su fondo, 4 = el fondo rival). 508 turnos en r4.

| Zona | Regla | Certeza |
|---|---|---|
| 0 | **Despeja**: si mira justo hacia adelante y va a 48 o más, patea con potencia 24; si no, corre hacia el arco rival | **C** (1 despeje) |
| 4 | **Remata**: apunta al centro del arco (16 rumbos), potencia por distancia más 10; patea cuando mira a menos de 45° del arco y mientras tanto gira hacia él | **C** (21) |
| 1 a 3 | **Pase adelante** al estado 2 si está más adelante que él, pasa `testSkillLuck`, sale el bit 0 de R y no hay un rival en la línea (`testPassLaneBlocked`: misma dirección de 8 y más cerca). El pase se adelanta según hacia dónde corre el destinatario y su potencia es la justa para la distancia (`aimKickAtPositionB`) | **C** (38 destinatarios: 36 en estado 2 y 2 en estado 3, los 38 de su equipo) |
| 1 a 3, sin pase y con un rival de frente y cerca | con suerte y velocidad 64 o más **gambetea** (joystick a 90°); si no, prueba el pase a los estados 2, 3 y 4, el primero con la línea libre | pase **C** (9); gambeta **I** (llegó 19 veces a la prueba de distancia y no la pasó nunca) |
| 1 a 3, sin pase y sin rival | mirando justo hacia adelante, con velocidad 32 o más y según el nivel, **empuja la pelota** (potencia 1) para correrla; si no, corre al arco | **C** (42 y 182) |

La patada: el tipo sale de R (media altura, rasante o globo: 14, 16 y 28 veces en r4); la IA mantiene el disparo los ciclos que hagan falta para llegar a la potencia pedida, igual que un humano (`computeWindUp`). **C**

### Apoyo y marca (`IA.Apoyo`, `IA.Marca`)

| Regla | Certeza |
|---|---|
| Estado 2: 35 unidades por delante del líder, en su propia Y; estado 4: 35 por detrás | **C** (1.267 y 494 turnos) |
| Estado 3: a la altura del líder y 50 líneas arriba o abajo, del lado donde ya está | **C** (1.048) |
| Cerca de una línea de fondo vuelven hacia adentro | **I** el criterio (43 corridas) |
| El que marca se para a unas 6 unidades del marcado, del lado de la pelota; en su propio fondo (zona 0), del lado del arco | **C** (2.124, 320 del lado del arco) |
| Con `OPTION_PRACTISE` ($7FDF) el rival no marca ni persigue: se queda parado | **I** (la opción valió 0 en r4) |

### Arquero (`IA.Arquero`)

| Regla | Certeza |
|---|---|
| Se ubica frente al arco siguiendo la Y de la pelota, hasta 15 líneas del centro, menos cuanto más lejos está la pelota | **C** (794); **I** la forma exacta de la X |
| Si la pelota viaja hacia su arco queda **en guardia** (acción 2); solo en guardia o en una acción de arquero puede atajar | **C** (`KEEPER_STANCE` pasó a 2 16 veces) |
| Con la pelota a menos de 24: de frente y alta salta, a media altura espera, baja se agacha; cruzada se tira hacia ese lado | **C** (9 reacciones: 3 de frente, 6 voladas) |
| El arquero del humano se tira solo si `OPTION_AUTO_GOALIE` ($7FE2) no es 0; si es 0, cuando el humano aprieta el disparo | automático **C** (420); manual **I** (no corrió) |
| La atajada (`keeperTryToSave`, en cada turno) compara la altura de la pelota con el alcance de la acción: por arriba pasa; a las manos la agarra o la desvía (bit 0 de R si está parado o saltando); al cuerpo rebota al azar | agarrar y rebote **C** (2 y 3); desvío **I** |
| Con la pelota (estado 10): la retiene 100 ticks mirando al campo rival y saca largo | **C** (2) |

### Conducción (`IA.Conduccion`)

`steerTowardPositionB` $B4B2 lleva al jugador al destino: calcula la dirección, frena cuando la distancia es menor que la de frenado para su velocidad (`STOPPING_DISTANCE_BY_SPEED`), parado gira a mirar la pelota, y elige entre girar en arco (pide 45° por vez, la física no frena) o directo (`chooseTurnStyle`). En arco giran el arquero en guardia, el que va a la pelota del equipo del humano y, desde el nivel 7, el del rival. **C** (12.474 corridas; en arco 4.767).

### Selección de jugador y choques (no son IA, pero viven en las mismas tareas)

- **`Control.Seleccion`** (tarea 2, $B0E8): el mando pasa siempre al que tiene la pelota (74 veces); si el jugador del humano sale de cámara, al candidato más cercano a la pelota (96); con disparo más dirección lejos de la pelota, al compañero que está en esa dirección (8), salvo con `OPTION_AUTO_RESELECT` ($7FE3, **I** el nombre). Cerca de la pelota el disparo sin pelota es barrida, acción 12 o salto según la altura. **C**
- **`Choque`** (tarea 7, $BF2B): dos jugadores a 1 línea y 3 unidades. Barrida sobre el poseedor rival = **falta** (`callFoulForTackle`, **I**: no corrió); si uno ya esquivaba y uno lleva la pelota, disputa (13, 4 perdidas por el poseedor); si no, el más rápido esquiva a 45° (91) y el otro es empujado un paso (152). **C**

### Correcciones a las tandas anteriores

- Hay faltas en el juego normal (la fase 4e solo había encontrado la de pausa más B).
- `testInsideSixYardBox` pasó a llamarse `testInsideAreaOrArc`: la segunda zona es la medialuna, no el área chica (**I**).
- r4 tiene dos niveles: el primer partido se jugó en nivel 10 (el valor con que arranca el juego) y los otros dos en nivel 1 (`OPTION_SKILL_LEVEL` cambió en el cuadro 35365). El modo fue siempre 0.
- `ENTITY_FROZEN` y el bit 6 de `ENTITY_CONTROL` dejaron de ser inciertos; $7FDF, $7FE2 y $7FE3 tienen nombre (inciertos).
- El informe de octubre: $AE63 no es "presión y entradas" sino la toma de la pelota (fase 4c); las entradas las decide el que va a la pelota ($CEB0–$CF37) y las ejecuta la tarea 2. $CBF3 no es "arquero con la pelota" sino colocar la pelota; el arquero con la pelota es $D244, que el informe daba como "recuperarse de una entrada".

### Lo que no se entendió

- Tiro libre (estado 11) y penal (estado 12): leídos una sola vez en el desensamblado, sin código en la fuente Java y sin corrida.
- Qué muestra la acción 12, la intención del rango de direcciones para la pelota a media altura, y por qué `testDistanceUnchanged` mide dos veces.
- La elección del lado al volver de una línea de fondo y los puestos de recepción limitados por fondo.
- Las tablas del alcance de las manos del arquero (`KEEPER_HAND_OFFSETS`) no se decodificaron fila por fila.
- Si el modo de dos humanos (1) y el de dos contra la computadora (2) cambian algo más que el reparto del mando: en r4 el modo fue siempre 0.

### Para pasar a objetos

`Rol` con una implementación por estado (`destino(jugador, partido)` o `boton()`), `RepartoDeRoles` (lo que hoy hace `assignSupportRoles` cada 8 ticks), `Conduccion` común, `Nivel` como tres parámetros hoy escritos sobre el propio código (`SKILL_LUCK_LIMIT`, `PUSH_AHEAD_CHANCE`, `DECISION_PERIODS`) y un `Azar` que hoy es el registro R. Los operandos automodificados (`*_OPERAND`, `SQUARE_SUPPORT_Y`, `MARKED_ATTACKER_OPERANDS`) son variables locales o campos del rol.
