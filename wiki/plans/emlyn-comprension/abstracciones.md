# Abstracciones candidatas de Emlyn

Del piloto de teclado y control (fase 3) y de la tanda de pantalla y sonido (fase 4a/4b), 2026-12-18. Cada abstracción lista sus métodos (nombre nuevo y dirección original), sus zonas de memoria y la evidencia. En la fuente anotada están marcadas con `@abstraccion <Nombre>`: `grep -n "@abstraccion" translator/src/annotated/java/com/fpetrola/z80/minizx/emulation/Emlyn.java`.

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
| +7, −82, −53, −37 | sin nombre todavía | **pista**: disparo retenido, dirección, velocidad, estado |

Métodos (todos tramos de la ISR del partido, `matchInterruptHandler` $963E, que recorre las entidades de la 6 a la 0): `testEntityIsHuman` $9E59, `controlToPlayerIndexTimes2` $9E60 (**I**), `testEntityFrozen` $9E66 (**I**), `copyHumanControlsToEntity` $9E6C, `testFireHeldCounter` $9E78 (**I**), `testEntityOwnsBall` $9E7F (**I**), `testOrderPending` $9E85, `testEntityFireButton` $9E8B, `setPendingOrderFromJoystick` $9E92 (**I**), `testEntityIsHumanOnly` $A196.

Lo que sigue a esos tramos en la ISR (leído, sin nombrar): el joystick de la entidad se convierte en dirección con `JOYSTICK_TO_DIRECTION`, se compara con la dirección actual (−82) y la entidad gira de a 0x10 por paso; acelera con la tabla $A91D o frena con $A923 según (IX+58); el disparo retenido (+7) y la orden (0) disparan las acciones. Es el trabajo del subsistema "física del jugador".

## Pelota

Solo lo que toca la entrada: `accumulateKickPower` $A28C (**I**): con el disparo apretado suma 3 por ciclo a la potencia ($9299, tope 28) y acumula los bits del control en el tipo de patada ($929A); al soltar, $A20E patea. $9296 sería el poseedor (**pista**).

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

`CAMERA_X` $924D (16 bits, 0–492, 1 unidad = 2 píxeles) la mueve la mitad de física; de ahí salen `CAMERA_X_BYTE` $927E (X/4, columna de bytes) y `CAMERA_X_PHASE` $927F (X mod 4). Todo el dibujo de la cancha y de los sprites se calcula contra esos dos valores. No se nombró quién decide el movimiento (queda para pelota/partido).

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
