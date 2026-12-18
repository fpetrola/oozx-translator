# Abstracciones candidatas de Emlyn

Primera versión, del piloto de teclado y control (fase 3, 2026-12-18). Cada abstracción lista sus métodos (nombre nuevo y dirección original), sus zonas de memoria y la evidencia. En la fuente anotada están marcadas con `@abstraccion <Nombre>`: `grep -n "@abstraccion" translator/src/annotated/java/com/fpetrola/z80/minizx/emulation/Emlyn.java`.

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
| `renderLastEntityAndReadQuitKey` (**I**) | $A674 | lee la tecla T → pedido de salir del partido |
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
| +7, +51, −82, −53, −37, −67 | sin nombre todavía | **pista**: disparo retenido, congelado, dirección, velocidad, estado, identidad |

Métodos (todos tramos de la ISR del partido, `matchInterruptHandler` $963E, que recorre las entidades de la 6 a la 0): `testEntityIsHuman` $9E59, `controlToPlayerIndexTimes2` $9E60 (**I**), `testEntityFrozen` $9E66 (**I**), `copyHumanControlsToEntity` $9E6C, `testFireHeldCounter` $9E78 (**I**), `testEntityOwnsBall` $9E7F (**I**), `testOrderPending` $9E85, `testEntityFireButton` $9E8B, `setPendingOrderFromJoystick` $9E92 (**I**), `testEntityIsHumanOnly` $A196.

Lo que sigue a esos tramos en la ISR (leído, sin nombrar): el joystick de la entidad se convierte en dirección con `JOYSTICK_TO_DIRECTION`, se compara con la dirección actual (−82) y la entidad gira de a 0x10 por paso; acelera con la tabla $A91D o frena con $A923 según (IX+58); el disparo retenido (+7) y la orden (0) disparan las acciones. Es el trabajo del subsistema "física del jugador".

## Pelota

Solo lo que toca la entrada: `accumulateKickPower` $A28C (**I**): con el disparo apretado suma 3 por ciclo a la potencia ($9299, tope 28) y acumula los bits del control en el tipo de patada ($929A); al soltar, $A20E patea. $9296 sería el poseedor (**pista**).

## Partido

`matchInterruptHandler` $963E y `finishMatchInterrupt` $9A2C: la ISR del partido (8.937 corridas en 4.467 cuadros). Guarda registros y SP ($9251), cuenta ticks ($9280) si no hay pausa, alterna dos fases ($9281), y al final de cada cuadro lee pausa, controles y la tecla T. Zonas: `PAUSE_STATE`, `QUIT_REQUESTED`; el reloj ($92A3/$92A4), la duración ($9282) y el estado del partido ($92A0) aparecen en el camino pero no se nombraron (**pista**).

## IA: cómo juega la computadora

Lo que el piloto confirmó:

1. **La computadora no mueve jugadores: les escribe el joystick.** Escribe en `ENTITY_JOYSTICK` el mismo byte que `copyHumanControlsToEntity` copia para un humano, y la física de la ISR lo consume sin saber de quién vino. Después de la entrada, humano y computadora son el mismo camino.
2. **El paso de dirección a joystick es un solo método:** `directionToJoystickBits` $D11B con la tabla `DIRECTION_TO_JOYSTICK` $B639 (inversa de la del humano). Tiene 4 llamadores y todos escriben el joystick de una entidad.
3. **Los escritores más usados** (corridas en r4): `setEntityJoystickFromDirection` $B604 (12.474), `setEntityJoystick` $B59F (9.227) y $BBBC (9.066, el arquero según el informe). Escriben `(IY + ENTITY_JOYSTICK)` o `(IX + ENTITY_JOYSTICK)` 22 métodos: $ACC6, $ADC7, $AFAC, $B287, $B3D1, $B59F, $B604, $B780, $BA95, $BBBC, $C7A1, $C850, $CC1A, $CE28, $CF11, $CF56, $D10C (no corrió), $D1B8, $D1D9, $D2D4, $D2DE, $D7D4. Esa lista es el punto de entrada para la fase 4h: cada uno es una decisión distinta (ir a la pelota, marcar, patear, arquero, saques).
4. **Cómo se elige la dirección** (leído por encima en las piezas `$93CB_9` y `$93CB_13`, sin nombrar: **I**): la geometría deja en $9271 la dirección hacia el destino y en $9275 la deseada; se compara la diferencia, si es chica va directo, si es de media vuelta decide el lado con `LD A,R` (el azar del juego, en $B5E7) y gira de a 0x10; el resultado pasa por `directionToJoystickBits`. Si el jugador ya está en el destino ($9261/$9262 = 0) y va lento, se lo frena poniendo la velocidad (−53) en 0. `oppositeDirectionToJoystickBits` $B549 sirve para retroceder.
5. **Las órdenes** (`ENTITY_ORDER`, $935B + entidad) las escriben tres sitios: $B115 y $B298 (la IA y el traspaso de control) y $9E94 (el humano al soltar el disparo). Los lectores son $B109, $B162, $B169 y $D6CD: ahí está la decisión por jugador que el informe ubica en $B0E8.

Lo que falta para entenderla (fase 4h): quién elige el destino de cada jugador ($9263–$9268), cómo se reparte el trabajo entre las tareas del bucle principal (`$93CB` y sus 58 piezas), la máquina de estados por jugador (campo −37, tabla $C778 según el informe) y el pase y el remate. El informe de octubre (§8) da un mapa de todo eso a confirmar.

Para pasar a objetos: la IA sería otra implementación de `Control` por entidad, y `ENTITY_CONTROL` bit 7 es hoy el `if` que elige entre las dos.
