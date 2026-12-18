# Fase 4h: la IA del equipo de la computadora (2026-12-18)

Quinta tanda del plan. Sin commit. Ediciones reproducibles: `python3 -I emlyn-tools/apply4h.py <copia del commit 601fd8f>` (en `investigacion/tools/traduccion/nightly`); las listas están en `apply4h_ai.py`. Las reglas de decisión, en prosa y con su certeza, están en `abstracciones.md`, sección "IA (fase 4h): las reglas de decisión".

## Resultado

| Medida | Valor |
|---|---|
| Métodos nombrados | 444 |
| confirmados / inciertos | 395 / 49 (34 porque su entrada no corrió en r4, 15 por un detalle sin entender) |
| Por abstracción (nombrados, inciertos) | IA.Arquero 63, 7 · IA.Poseedor 57, 2 · IA.Perseguidor 49, 11 · IA.Conduccion 42, 1 · IA.Apoyo 25, 3 · IA.Turno 22, 0 · IA.Marca 15, 3 · IA.Nivel 11, 0 · IA.Roles 3, 0 · Choque 52, 11 · Control.Seleccion 43, 1 · Partido 28, 7 · Geometria 18, 0 · Reanudacion 16, 3 |
| Constantes | 42: 11 celdas de trabajo, 3 opciones, 3 tablas del nivel y de períodos, 7 operandos automodificados, 17 tablas, 1 campo de entidad |
| Accesos que pasaron de número a nombre | 153 |
| Comentarios dentro de cuerpos | 17 (las entradas de las tareas 2, 6 y 7, de la IA de juego y de 11 de las 13 rutinas de estado) |
| Nombres anteriores corregidos | 1 (`testInsideSixYardBox` → `testInsideAreaOrArc`) y 8 comentarios (`ENTITY_CONTROL`, `ENTITY_FROZEN`, `ENTITY_STATE`, `ENTITY_ACTION`, `ENTITY_QUICK_TURN`, `ENTITY_ORDER`, `markFoulAtBall`, las pruebas de área) |

Quedan con número 167 de los 1353 métodos públicos (eran 611), ninguno en los rangos de la IA: 46 tramos de la ISR ($9640–$9A9E), 7 del dibujo de sprites, 44 de la física ($9F12–$A637), 9 del orden de dibujo, 29 del plantel ($ABD0–$ADBD), 30 de la toma de la pelota ($AE8E–$B03B), $5C9E y $FCFC.

V-tanda: `PASS | bytecode methods 1418 renamed 1185 constants 234 differing 0 | lockstep trace frame 71451 emulated 0` (javac 6 s, lockstep 42 s; corrida dos veces, después del primer lote y al final).

## Cómo se leyó (los pasos de evidencia del plan)

1. **Quién mueve a los jugadores de la computadora y el punto de bifurcación.** Ya lo tenían las tandas anteriores (22 escritores de `ENTITY_JOYSTICK`). Acá se siguió hacia arriba: todos cuelgan de las tareas 2, 6 y 7 del planificador, y casi todos terminan en una sola rutina de conducción (`steerTowardPositionB`).
2. **Desensamblado de corrido** de $B0E8–$B6C0, $BBBC–$C130 y $C41C–$D960 con `dz.py` (unas 4.500 instrucciones). La tabla $C778 primero.
3. **Comparar cuadros.** En vez de tramos elegidos a mano se usó el perfil por instrucción de la fase 2 (`emlyn-tools/pcr.py <desde> <hasta>` da las corridas de cada dirección): para cada bifurcación de la IA se sabe cuántas veces corrió cada rama. Y r4 trajo una comparación que no se buscaba: el primer partido se jugó en nivel 10 y los otros dos en nivel 1, así que las decisiones se pudieron contar por nivel.
4. **Valores de decisión.** Una corrida de `watch.sh` (39 s) sobre 60 celdas: estados, mando e identidad de las 7 entidades, las celdas de trabajo de la IA, las opciones y los operandos automodificados. 90.601 cambios. Con eso se comprobó regla por regla: los 38 destinatarios de pase eran del equipo del poseedor, 36 en estado 2 y 2 en estado 3; los 76 traspasos de mando al rival fueron a una entidad en estado 1; el nivel escribió 0xD0 / 0x40 en el cuadro 8838 y 0x90 / 0x0A / 20 en el 35693. Repro: `bash emlyn-tools/watch.sh 9336-933c,929b,929c,92ce,92cf,9299,929a,92cc,92c9,92ca,92d1,92a5,9272,9273,9283,9318-9325,fb2a-fb35,d16d,d0c3,c743,c65f,c667,c66f,c7ef,c901,7fde-7fea,9296,92a0,92c8,92cd,9354-935a,92a6 w4h.txt`.
5. **Azar.** No hay generador: 11 lecturas del registro R dentro de la IA, cada una con su método.

## Lo que se entendió

- **Reparto de roles cada 8 ticks y una rutina por rol.** Cada equipo tiene uno que va a la pelota; el que tiene la pelota recibe tres apoyos (adelante, al costado, atrás) y el otro pone una marca sobre cada uno. El arquero es el estado 0.
- **Cada rutina elige un destino o aprieta el disparo; nada más.** La conducción es común y la física es la del humano.
- **El que lleva la pelota decide por zona:** despeja en su fondo, remata en el fondo rival, y en el medio pasa adelante, gambetea, empuja la pelota o corre al arco.
- **El nivel son tres números por nivel** (cada cuánto decide el que va a la pelota, el límite de un sorteo y una probabilidad), escritos sobre operandos del propio código, más dos umbrales sueltos.
- **La IA juega también para los compañeros del humano**, sin el freno del nivel.
- **Hay faltas**: una barrida que llega al cuerpo del poseedor. La fase 4e no la había encontrado.
- **El bit 6 de `ENTITY_CONTROL` y `ENTITY_FROZEN`** quedaron resueltos; tres opciones del menú ($7FDF, $7FE2, $7FE3) tienen ahora nombre por lo que hacen en el partido (incierto cuál rótulo del menú es cada una).

## Lo que quedó incierto o sin leer

- Tiro libre (estado 11) y penal (estado 12): no corrieron y **no tienen código en la fuente Java** (la traducción no los alcanzó); se describen por el desensamblado en dos comentarios que no se pudieron poner (están en `apply4h_ai.py` y en `abstracciones.md`).
- La gambeta, el desvío del arquero con las manos, el arquero manual, la falta, la opción PRACTISE y la salida de los jugadores uno por uno en el fin del tiempo: leídos, sin corrida.
- Detalles marcados `INCIERTO` en la fuente: la acción 12, la doble medición de `testDistanceUnchanged`, un probable error del juego en `testOwnerIsRival`, la X exacta del arquero, el lado de escape en la línea de fondo.
- Los modos de juego 1 y 2 (en r4 siempre 0).

## Gasto

| | |
|---|---|
| Llamadas a herramientas | unas 45 |
| Tiempo de reloj | unos 30 minutos, de ellos 2 en las V-tandas (una esperó turno 3 minutos) y 40 s en la corrida de valores |
| Tokens del agente Fable (estimado, no medido) | contexto final de unos 200 mil; salida de unos 75 mil |
| Por método nombrado (444) | unos 450 de contexto y 170 de salida |
