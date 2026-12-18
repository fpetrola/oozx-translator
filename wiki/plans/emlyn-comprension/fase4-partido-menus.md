# Fase 4e/4f: estado del partido y menús (2026-12-18)

Cuarta tanda del plan. Sin commit. Ediciones reproducibles: `python3 -I emlyn-tools/apply4e.py <copia del commit 44e029e>` (en `investigacion/tools/traduccion/nightly`); las listas están en `apply4e_match.py` y `apply4f_menu.py`.

## Resultado

| Medida | Estado del partido (4e) | Menús (4f) |
|---|---|---|
| Métodos nombrados | 199 (árbitro 77, partido 45, reanudación 26, cartel 26, plantel 9, planificador 6, marcador 5, IA 3, cancha 2) | 180 (equipos 50, menú 37, competencia 34, texto 32, opciones 13, teclado 10, control 2, ROM de pantalla 2) |
| confirmados / inciertos | 174 / 25 | 144 / 36 (28 de ellos porque no corrieron en r4) |
| Constantes de dirección | 32 | 24 |
| Accesos que pasaron de número a nombre | 147 | 75 |
| Comentarios dentro de cuerpos | 20 (las 8 tareas y las rutinas de estado dentro de `matchMainLoop`) | 0 |
| Nombres anteriores corregidos | ninguno; 7 comentarios (`testBKey`, `testVKey`, `testSpaceKey`, `testSpaceKeyBeforeSideSwap`, `testCameraNearGoalEnd`, `resetBallToCentre`, `MATCH_STATE`) | ninguno; 3 comentarios (`TEAM_LIST`, `locateTeamListEntry`, `copySquadsToMatch`) |

Quedan con número 612 de los 1353 métodos públicos (eran 991 antes de esta tanda).

V-tanda: `PASS | bytecode methods 1418 renamed 741 constants 192 differing 0 | lockstep trace frame 71451 emulated 0` (javac 3 s, lockstep 38 s). Se corrió después de 4e (renamed 561) y al final; una intermedia falló en `javac` por una referencia `this::$6E11` que el renombre no cubría (corregido en `apply4e.py`).

## Cómo se leyó

- Desensamblado con `dz.py` otra vez. Para el menú hubo que armar una imagen aparte: el núcleo $5B00–$5DFF se copia en el arranque desde $D980, así que en la memoria inicial esas direcciones tienen otra cosa. Solo se desensamblaron los tramos que la fuente Java tiene (41 tramos); los huecos son datos o código que la traducción no alcanzó.
- La línea de tiempo de `MATCH_STATE` salió del registro de valores que dejó la tanda anterior (`w1.txt`). Las herramientas movidas a `emlyn-tools` andan desde ahí: `watch.sh` se corrió una vez (23 s) sobre 80 celdas del estado del partido y del menú, y `dz.py`, `mem.py`, `c.py`, `m.py` y `q.py` se usaron todo el tiempo. Esa corrida confirmó las 3 salidas con T (`QUIT_REQUESTED` = 0x10 en los cuadros 19684, 37102 y 55110), los 3 goles anotados en `PLAYER_GOALS`, las páginas del menú visitadas (0, 1 y 2), los dos amistosos arreglados y que el modo de juego fue siempre 0.
- Los rótulos del menú y los nombres de equipos se obtuvieron escribiendo el desempaquetador de `unpackText` en Python y pasándolo por los descriptores de página: es la evidencia de la tabla de páginas.
- El perfil de la fase 2 dijo qué caminos no corrieron: fin del partido, saque de arco, tiro libre, penal, alargue, pausa más B, y todo lo que el menú hace después de un partido terminado.

## Lo que se entendió

- **El bucle principal es un planificador de 8 tareas** que terminan saltando a $94AA; por eso `matchMainLoop` ($93CB) es un método de 2.300 líneas con todo adentro. Quedó con nombre, la tabla de tareas en su comentario y una línea en la entrada de cada tarea.
- **`MATCH_STATE` completo**, con quién pone cada valor y en qué cuadro de r4 (tabla en `abstracciones.md`). 0xC9 no es tiro libre sino el saque de arco ya en carrera; 0xCB es tiro libre y 0xCC penal.
- **El árbitro** decide por dónde salió la pelota y quién la tocó último; **no hay fuera de juego**. El arquero es el número 0 y el que saca del medio el 7.
- **Tiro libre y penal solo se alcanzan por un camino raro**: pausa, tecla B y una opción ($7FEA) que el menú nunca escribe. No se encontró ninguna falta cobrada durante el juego normal. Queda incierto si falta leer otro escritor de `BALL_OUT` = 0x81 por puntero.
- **En r4 hay 3 partidos y los tres se abandonaron con T**: nunca se llegó al fin del partido.
- **El menú**: 4 páginas manejadas por tablas, texto empaquetado de 3 letras en 2 bytes, y un juego con liga, copa, amistosos, edición de planteles y carga y guardado. Formato de `TEAM_LIST`, de los planteles y de las opciones en `abstracciones.md`.
- **Dos correcciones al informe de octubre**: `CALL $03F4` no toca un tono, es `JP (IX)` de la ROM usado como llamada indirecta; y $AC03–$AC96 no es fuera de juego.

## Lo que quedó incierto o sin leer

- Todo lo que no corrió (61 métodos marcados): fin del partido y alargue, saque de arco, tiro libre, penal, y el registro de resultados, tabla y copa del menú.
- Del menú quedaron sin nombre unos 25 tramos chicos, y sin método en la fuente las rutinas PICK TEAM, POSTPONE MATCH, START CUP / LEAGUE / SEASON, cargar y guardar, y las pantallas de DISPLAYS salvo SHOW PLAYERS.
- $7FDF, $7FE2 y $7FE3 (opciones copiadas sin nombre); cuál opción del menú es cada una de PRACTISE, AUTO GOALIE, AUTO RESELECT, HOME & AWAY y SUBSTITUTES.
- El bit 6 de `ENTITY_CONTROL` y los modos 2 y 3 de `OPTION_GAME_MODE`: salen de leer una tabla, en r4 el modo fue siempre 0.
- La pantalla de teclas ($FD00): solo se nombraron los 4 tramos que faltaban.

## Pistas para la IA (fase 4h)

Puntos 17 a 24 de `abstracciones.md`. Las tres más útiles: la raíz de las decisiones es la tarea 6 con la tabla $C778 por `ENTITY_STATE`; `assignSupportRoles` $C614 reparte los roles 2, 3 y 4 alrededor de la pelota; y el nivel entra por la tabla $FAFD, que modifica operandos del código de la IA.

## Gasto

| | |
|---|---|
| Llamadas a herramientas | 46 |
| Tiempo de reloj | unos 30 minutos (13:41 a 14:11), de ellos unos 2 en las 4 V-tandas y medio en la corrida de valores |
| Tokens del agente Fable (estimado, no medido) | contexto final de unos 190 mil; salida de unos 60 mil; la entrada acumulada entre llamadas (casi toda de caché) ronda los 4,5 millones |
| Por método nombrado (379) | unos 500 de contexto y 160 de salida |
