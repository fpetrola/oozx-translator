# Cierre del plan de comprensión de Emlyn (2026-12-18)

Fases 4g y 5, sexta y última tanda. Sin commit. Ediciones reproducibles: `python3 -I emlyn-tools/apply4h.py <copia del commit bcc2fb9> apply4g_rest` (en `investigacion/tools/traduccion/nightly`; las listas están en `apply4g_rest.py`, y `apply4h.py` ahora recibe el módulo de listas como segundo argumento). Las tablas por abstracción se regeneran con `python3 -I emlyn-tools/tablas.py wiki/plans/emlyn-comprension/abstracciones-tablas.md`.

V-tanda final: `PASS | bytecode methods 1418 renamed 1353 constants 239 differing 0 | lockstep trace frame 71451 emulated 0` (javac 4 s, lockstep 38 s; corrida dos veces).

## Conteo final

| Medida | Valor |
|---|---|
| Métodos públicos del juego | 1.353 |
| con nombre | **1.353** (1.158 confirmados, 195 `INCIERTO`) |
| con número | **0** |
| Piezas privadas con número | 58, todas `$93CB_n`: los trozos en que el decompilador partió `matchMainLoop`; no son rutinas, y las entradas de las tareas están comentadas adentro |
| De los 195 inciertos | 105 solo porque su entrada no corrió en r4; 90 por un detalle sin entender |
| Métodos que no corrieron en r4 | 160 de las 1.345 direcciones base (todos nombrados por lectura) |
| Constantes | 239: 208 celdas y tablas, 29 campos de entidad, 2 puertos; 23 inciertas |
| Con etiqueta `@abstraccion` | los 1.353 métodos y las 239 constantes, en 34 etiquetas (15 clases candidatas) |
| Líneas de comentario en la fuente | 3.621 (220 con `INCIERTO`) |
| Accesos que pasaron de número a constante | unos 1.770 en las fases 4 (379 + 976 + 222 + 153 + 40), más los del piloto |
| Variables locales con nombre | 17, solo en tramos de esta tanda (decisión H: la prueba dice que aportan poco; el significado está en los registros) |

## Esta tanda (4g)

| Medida | Valor |
|---|---|
| Métodos nombrados | 168: los 167 que faltaban y `$0` |
| Por abstracción (nombrados, inciertos) | Pelota 56, 28 · Cancha 33, 1 · Plantel 29, 3 · Sprite 24, 1 · Jugador 13, 1 · Cámara 5, 0 · Partido 4, 0 · Sonido 2, 0 · Menu 2, 2 |
| Constantes | 5: `SCRATCH_VALUE` $9276 y 4 operandos automodificados (40 accesos) |
| Correcciones | 1 comentario (`selectSpriteInDrawOrder`) y 4 etiquetas que faltaban (`romMaskableInterrupt`, `loadTableWord`, `addAToHL`, `findEntityInState12`) |

Lo nuevo que salió de leer los tramos:

- **El orden de dibujo quedó confirmado.** La tarea 0 ordena por selección una copia de las 8 Y (relee `TICKS` para no copiar a medias) y deja la Y más chica al final de la lista; el dibujo recorre la lista del final al principio: primero el más lejano. Era un `INCIERTO` de la fase 4a.
- **El "giro rápido" es un paso al costado.** Un toque de 1 o 2 ciclos a 90° con velocidad 32 o más: al soltar, el jugador gira un paso hacia ese lado y vuelve a su rumbo anterior cuando la animación de correr llega a un cuadro dado. Leído; 9 corridas en r4, sin captura que lo muestre.
- **La barrida y la jugada a media altura están en la tarea de la pelota** ($AED7–$AF5E): la barrida es una disputa con menos azar (máscara 7 en vez de 15); si la gana, 1 de cada 4 veces se queda con la pelota y el resto la golpea. La acción 12 golpea una pelota entre 13 y 22 de altura.
- **El rebote en el cuerpo** ($AFF9–$B03B): una pelota alta que viene de frente sale hacia donde pide el joystick del jugador, y hacia arriba si le da en la cabeza.
- **KICK DIRECTIONS** (opción $7FE0): el desvío de la patada del humano es de 16 fijo, o de 24 si se sigue apretando el mismo costado y 8 si no.
- **El pateador no siempre es el último que tocó:** un toque pasivo de un jugador de un lado de la cancha no lo anota en `LAST_KICKER_IDENTITY` (sirve para el "AN OWN GOAL" del cartel). Incierto cuál lado.
- **El número 7 vuelve al medio:** en la zona central el plantel cambia la entidad de un delantero fuera de cámara por el 7 de ese lado (510 búsquedas).
- **`ENTITY_SPRITE_ROWS` no parece ser el alto del sprite** sino las filas vacías de arriba del buffer (el volcado saltea por lo menos esa cantidad). Quedó marcado; no se cambió el nombre.
- `$5C9E` no es código (son los bytes de `MENU_PAGE_HANDLERS`) y `$0` es un método vacío sin llamadas.

## Gasto por tanda

| Tanda | Métodos | Tiempo de reloj | Llamadas | Tokens del agente (estimado, no medido) |
|---|---|---|---|---|
| Fases 0 a 2 (línea de base, copia, perfil) | — | no anotado | no anotado | no anotado |
| 3 Piloto: teclado y control | 41 | unos 13 min (según los commits; no anotado) | no anotado | no anotado |
| 4a/4b Pantalla y sonido | 105 | 17 min | 30 | contexto 170 mil, salida 40 mil |
| 4c/4d Pelota, jugadores, plantel | 216 | 27 min | 40 | contexto 200 mil, salida 50 mil |
| 4e/4f Partido y menús | 379 | 30 min | 46 | contexto 190 mil, salida 60 mil |
| 4h IA | 444 | 30 min | 45 | contexto 200 mil, salida 75 mil |
| 4g Resto, y fase 5 | 168 | unos 25 min, 2 en V-tandas | unos 35 | contexto de unos 190 mil, salida de unos 45 mil |
| **Total de las tandas medidas** | **1.312** | **unas 2 h 10 min** | **unas 196** | salida de unos 270 mil; el contexto no se suma (cada agente empezó de cero) |

El costo por método bajó de 1,6 mil de contexto (pantalla) a unos 450 (IA), por leer el Z80 desensamblado en vez de la fuente Java anidada y aplicar los nombres por lista con un guion.

## Lo que sigue sin saberse

- **Sin corrida en r4** (160 métodos, leídos): fin del partido y alargue, saque de arco, tiro libre, penal, falta, taco, desvío de la patada, arquero manual, gambeta de la IA, PRACTISE, los modos de juego 1 a 3, y todo lo que el menú hace después de un partido terminado (resultados, tabla, copa).
- **Sin código en la fuente Java** (la traducción no los alcanzó): las rutinas de tiro libre y penal ($CB58, $D2EB), y del menú PICK TEAM, POSTPONE MATCH, START CUP / LEAGUE / SEASON, cargar y guardar, y las pantallas de DISPLAYS salvo SHOW PLAYERS.
- **Sin imagen:** qué muestra cada `ENTITY_ACTION` (sobre todo la 12), el paso al costado, `drawScoreboardBars` y el intercambio de escudos. Falta el renderer de unas 20 líneas que la fase 0 dejó anotado.
- **Datos no decodificados:** el formato de las imágenes de sprite y de su máscara, las tablas de marcas de la cancha ($8000, $911F, $91A3, $FF2C), las del alcance de las manos del arquero.
- **Nombres del menú sin confirmar:** cuál renglón es cada una de `OPTION_PRACTISE`, `OPTION_AUTO_GOALIE`, `OPTION_AUTO_RESELECT`; $7FE0, $7FE8 y $7FEA quedaron sin constante.
- **Detalles:** la diferencia fina entre `LAST_TOUCH_IDENTITY` y `LAST_KICKER_IDENTITY`; el probable error del juego en `testOwnerIsRival`; el evento de cada canal de sonido salvo el 5; el caso C = 1 de `chooseTeamToReinforce`; por qué una diagonal derecha con columna negativa se dibuja.

## Revisión con la reproducción fiel (2026-12-24)

Las cuentas y los cuadros de este documento y de los demás de `emlyn-comprension/` (`abstracciones*.md`, `fase*.md`, `oop-*.md`) salieron de una reproducción de `emlyn_r4.rzx` que se desfasaba desde el cuadro 9138: una partida válida, pero no la grabada. Valen como "replay viejo"; no se reescribieron. En la fuente anotada, 148 líneas de evidencia se recalcularon con la reproducción fiel (veces que se ejecutó la dirección de entrada, con la grabación y un cuadro) y 151 que no se podían recalcular quedaron marcadas `Evidencia (replay viejo)`, sin sus números de cuadro. Datos: `nightly/runs/emlyn-comp/pcs/`; herramientas y registros: `nightly/runs/emlyn-comp/notas/` (`Log.java`, `apply.py`, `verify.sh`).

| Medida | Antes | Ahora |
|---|---|---|
| Líneas con `INCIERTO` en la fuente | 220 | 147 |
| "No corrió" (113 notas) | 113 | 73 confirmadas, 6 corregidas, 5 siguen inciertas, 29 no corrieron en ninguna de las cinco grabaciones |
| Métodos que no corrieron | 160 en el r4 viejo | 130 en r4, 72 en ninguna de las cinco |

**Qué es r4 de verdad.** Tres partidos con liga en curso (`COMPETITION_TYPE` $7D5F = 2), tiempos de 2 minutos: el primero, con nivel 10, se juega entero y termina 0 a 0 (saque en el cuadro 8792, entretiempo 18875, tiro libre 24944, final 31480; el resultado se anota y entra a la tabla en el 33221); el segundo, con nivel 1, se abandona en el 37105; el tercero se juega entero y termina 3 a 0 (goles en 48423, 52468 y 65376; final 67668) y no se anota. No hubo "3 partidos abandonados con T" ni "4 goles". r2 y `rzx/emlyn-penal2` son demostraciones (`OPTION_GAME_MODE` = 3): ahí todo lo maneja la computadora.

**Corregido** (lo demás que decían los documentos sobre estas rutinas se confirmó):

| Se creía | Lo que hace |
|---|---|
| `testBKey` $DE37 corre solo con el partido sin pausa | corre solo en pausa (`PAUSE_STATE` distinto de 0 en $DE30); con B apretada sigue sin correr |
| en el penal los marcadores y el perseguidor salen del área | salen del área y de la medialuna: los tres roles llaman a `testInsideAreaOrArc` $D67A |
| `startGoalKickRunUp` $CC43 da `BALL_OUT` por atendida | la corre un bit a la derecha en cada pasada (0xFF llega a 0 en 8) y `CAMERA_LEAD` toma `LAST_TOUCH_IDENTITY` |
| `findOrReplaceLineupNumber` $70B3 pone el número en el primer lugar libre | en el último (busca el 0 desde el final); esa rama no corrió |
| `handleMatchResult` $6E11: las tres vueltas de r4 por abandono, sin competencia | una anota un partido de liga terminado; $6E53 también es el camino de un partido terminado que no se anota |
| $D2FD / $D306 son el punto del penal (509 / 103) | es donde se para el que patea, 19 detrás de la pelota (528 / 84); `penaltySpotRight/Left` pasaron a `penaltyTakerSpotRight/Left` |
| `freezePenaltyTaker` $D2F0 tenía evidencia en penal2 | no corrió: el que patea era de la computadora |
| el fin del partido y el alargue no corrieron | el fin corrió dos veces en r4 (`testExtraTimePlayed` $B901 termina con `EXTRA_TIME` y la opción $7FE7 en 0); el alargue sigue sin correr |

**Faltas.** `callFoulForTackle` $BFE7 corrió en r4 (cuadro 24944: el jugador activo de la computadora barre al humano que lleva la pelota), en penal2 (10592) y en r2. La cadena de pruebas es la descrita: el que barre no lleva la pelota, el otro no se barre, son de distinto lado, el otro es el poseedor, la pelota está adentro y `MATCH_STATE` es 0xC0. Una barrida al arquero con la pelota en las manos (0xCA) no es falta. `awardFoul` $C59A: fuera del área, tiro libre (r4: X 259; se coloca la pelota en el 25114 y la saca en el 25909 un compañero del humano manejado por la computadora); dentro del área del lado del infractor, penal. La barrida que llega a la pelota y no al cuerpo ($AF04, r3 cuadro 12908) no es falta: 3 de cada 4 veces la pelota sale golpeada a la velocidad del que barre más 32, en su dirección.

**Penal** (penal2, cuadros 10592 a 11150). Patea el primero del equipo favorecido que tenga el mando, humano o de la computadora (en la grabación, el mismo que recibió la falta). `BALL_PLACED` cuenta los pasos: 0 espera 100 ticks y coloca la pelota en X 528 (10726); 1 va a X 509 y gira hasta mirar al arco (10902); 2 espera otros 100 ticks, con silbato desde el 75 (11036); 3 toma la pelota y patea (11094). Mientras tanto los demás roles salen del área y de la medialuna de a 3 puntos por turno. La computadora sortea dirección, tipo y potencia solo si `KICK_POWER` está en 0: en la grabación venía en 9 de la jugada anterior y pateó con eso, flojo. El arquero lo rebotó con el cuerpo (11146). La carga de la patada por un humano ($A19F) y `drawPenaltyKick` $D365 no corrieron.

**Manos del arquero** (`keeperTryToSave` $BBBC). En las cinco grabaciones hubo una sola atajada con las manos fiel ($BC26, r4 cuadro 46285: saltó en el 46265 con la pelota a 22 de altura y la agarró en el aire por el bit 0 de R) y otra en r2; el desvío con las manos ($BC3F) no corrió nunca. Lo demás son rebotes en el cuerpo ($BC80): 9 en r4, 10 en r3, 1 en r1 y el del penal. El arquero manual ($D792) no corrió.

**IA.** La gambeta (`sidestep` $D10C) corre: 1 vez en r4 (cuadro 26748, el activo de la computadora), 25 en penal2, 2 en r1. Los puestos del receptor en las reanudaciones ($CD31 a $CD9B, `testReceiverSpotMarked` $D635) y el festejo del goleador ($D1F4, $D21F) se confirmaron.

**Sigue incierto:** `nextFixtureOfSelectedTeams` $6579 y `fixtureOfWeek` $6595 (corrieron; falta saber qué eligen los bits de $7D5E), para qué `ensureLineupSubstitutes` $70C2 asegura los números 12 y 14, y lo que no corrió en ninguna grabación: alargue y copa, taco, desvío fijo de la patada, penal y arquero de un humano, PRACTISE, la falta por pausa más B, el rebote en el travesaño y en el techo de la red.

## Correcciones al informe de octubre

`investigacion/reports/emlyn-hughes-ingenieria-inversa.md` (captura r3) sirvió de pista en todas las tandas. Lo que la fuente y r4 corrigen:

| El informe decía | Lo que es |
|---|---|
| dirección 0x00 = sur; arriba y abajo del control al revés | 0x00 arriba, 0x20 derecha, 0x40 abajo, 0x60 izquierda; bit 0 arriba, bit 1 abajo |
| `MATCH_STATE` 2 o 5 en juego; 0xC9 tiro libre; 0xCB / 0xCC "penal, gol" | 0xC0 en juego; 3 y 4 gol, 2 vuelta al centro, 1 fin del tiempo; 0xC9 saque de arco en carrera, 0xCB tiro libre, 0xCC penal |
| $AC03–$AC96 es el fuera de juego | es el balance de entidades por equipo cerca de un fondo; no hay fuera de juego |
| $AE63 es "presión y entradas" | es la toma y disputa de la pelota; las entradas las decide el que va a la pelota y las ejecuta la tarea 2 |
| $CBF3 es el arquero con la pelota; $D244 recuperarse de una entrada | $CBF3 coloca la pelota para la reanudación; $D244 es el arquero con la pelota |
| `CALL $03F4` toca un tono | es `JP (IX)` de la ROM usado como llamada indirecta |
| el bit 7 de la identidad es el equipo | es el lado de la cancha; se invierte en el entretiempo con `FIRST_TEAM_SIDE` |
| la Y de un jugador es la de sus pies | es la línea de arriba del sprite |
| (no lo decía) | hay faltas en el juego normal; la IA juega también para los compañeros del humano; el nivel son tres números escritos sobre el código |

## Qué queda para `lift`

`abstracciones.md` (qué es cada clase candidata, estado, comportamiento, relaciones, certeza) y `abstracciones-tablas.md` (todos los métodos y toda la memoria por etiqueta, columnas fijas). Los tres problemas previos a las clases están al principio de `abstracciones.md`: la estructura de arreglos de las entidades, los dos hilos (interrupción y bucle) y los registros y celdas de trabajo como parámetros.
