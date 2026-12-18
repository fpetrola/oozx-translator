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
