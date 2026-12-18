# Fase 4c/4d: pelota, jugadores y equipos (2026-12-18)

Tercera tanda del plan. Sin commit. Ediciones reproducibles: `python3 -I emlyn-tools/apply4c.py <copia del commit f0422ff>` (en `investigacion/tools/traduccion/nightly`).

## Resultado

| Medida | Pelota (4c) | Jugadores y equipos (4d) |
|---|---|---|
| Métodos nombrados | 115 (pelota 101, cámara 13, 1 suelto) | 101 (física del jugador 64, plantel 24, geometría 6, control 4, partido 3) |
| confirmados / inciertos | 102 / 13 | 91 / 10 |
| Constantes de dirección | 58 en total (pelota 26, plantel 15, geometría 7, jugador 4, cámara 2, otras 4) | |
| Campos de entidad | | 15 |
| Accesos que pasaron de número a nombre | 976 en total | |
| Comentarios dentro de cuerpos | 9 | |
| Nombres anteriores corregidos | 0; un comentario (`playSoundEffects`: el canal 5 queda confirmado) | |

Quedan con número 991 de los 1353 métodos públicos (eran 1207 antes de esta tanda).

V-tanda: `PASS | bytecode methods 1418 renamed 362 constants 136 differing 0 | lockstep trace frame 71451 emulated 0` (javac 5 s, lockstep 36 s).

## Cómo se leyó

- **Desensamblado en vez de la fuente Java para seguir el flujo.** La mitad de física de la ISR son unos 200 tramos metidos en `if` anidados con etiquetas; en Z80 se lee de corrido. `emlyn-tools/dz.py` desensambla la imagen de memoria (varias instrucciones por línea, corte en cada destino de salto). Los nombres se pusieron por dirección, que es lo que comparten las dos vistas.
- **Valores, no solo escritores.** El perfil de la fase 2 dice quién escribe cada celda pero no qué valores. `emlyn-tools/EmlynWatch.java` + `watch.sh` corren el lockstep contra la traza (67 s) y registran cada cambio de valor de las celdas pedidas con cuadro y dirección de instrucción; `q.py` saca la línea de tiempo o el histograma. Con eso salieron los valores reales de `MATCH_STATE`, `BALL_OUT` y `BALL_OWNER`.

## Lo que se entendió

- **Una sola rutina mueve todo**: `moveEntity` ($A04B) mueve jugadores y pelota con tablas de paso por dirección y velocidad. Humano y computadora llegan ahí por el mismo byte de joystick.
- **Las direcciones estaban invertidas en el informe de octubre**: 0x00 es arriba (Y baja), 0x20 derecha, 0x40 abajo, 0x60 izquierda. Sale de `JOYSTICK_TO_DIRECTION` y de los signos de `moveEntityY` / `moveEntityX`.
- **Física del jugador**: el ángulo entre lo que pide el joystick y hacia dónde mira decide acelerar, girar un paso de 45° o frenar; girar cuesta velocidad y tiene una espera que crece con el cansancio; sin joystick el jugador sigue corriendo; con el disparo apretado no gira.
- **Patada**: la potencia sube 3 por ciclo (tope 28) mientras se aprieta el disparo y las direcciones apretadas, relativas a donde mira el jugador, eligen el tipo (adelante rasante, atrás globo, costado desvío). Al soltar, la altura se da eligiendo en qué fase de la curva de pique arranca la pelota.
- **Pique, palos y red**: una tabla de 40 pasos de altura sirve para el pique y para el salto de los jugadores; cada pique vuela la mitad. El arco es Y 97–126 con altura menor que 24; palos y travesaño rebotan; después del gol la pelota queda encerrada en la red.
- **Posesión**: una tarea del bucle principal le da la pelota a la primera entidad que la tiene al pie; contra un poseedor hay una disputa de azar más cansancio que le cuesta energía a los dos.
- **Los 22 jugadores no se simulan**: las 7 entidades se reasignan al jugador que corresponde a la zona de la cámara (formación por número: 0–3 atrás, 4–7 medio, 7–10 adelante). En r4 hubo 123 reasignaciones.
- **Energía**: 16 bits por jugador, 99 al empezar; baja en cada disputa y a todos cada 30 segundos de reloj; con los umbrales 75, 50, 30 y 15 y tres pares de bits del byte de habilidad da aceleración, disputa y velocidad máxima.
- **El bit 7 de la identidad es el lado de la cancha**, no el equipo: `FIRST_TEAM_SIDE` ($9283) se invierte en el entretiempo junto con los dos bytes de `SCORE`.
- **`MATCH_STATE` real** (corrige el informe): 0xC0 en juego, 3 y 4 gol, 2 vuelta al centro, 0xC5 lateral, 0xC6/0xC7 córner, 0xCA arquero con la pelota, 1 fin del tiempo, 0 antes del saque.
- **Cámara**: mantiene la pelota en el tercio de atrás de la ventana y cambia de lado cuando el juego se da vuelta; 3 unidades por ciclo como máximo.

## Lo que quedó incierto o sin leer

- Qué muestra cada número de `ENTITY_ACTION` y de `ENTITY_STATE` (no hay captura de pantalla); el giro rápido (`ENTITY_QUICK_TURN`).
- El penal (`MATCH_STATE` 0xCC), el taco (opción $7FE8) y el desvío por la opción $7FE0: no corrieron en r4.
- El balance de equipos cerca de los fondos (`testCameraNearGoalEnd`), que el informe leyó como fuera de juego; cuál número es el arquero (0 o 7) y el papel de $92A6.
- El rebote de la pelota en el cuerpo de un jugador ($AFF9–$B03B, 1 corrida) y el camino del cabezazo ($AED7–$AF33).
- Los datos de equipos del menú (`TEAM_LIST` $7602, `copySquadsToMatch`): fase 4f.
- Unos 60 tramos chicos de la mitad de física quedaron con número: son saltos y guardados sueltos de flujos que sí tienen nombre.

## Pistas para la IA (fase 4h)

Están en `abstracciones.md`, puntos 9 a 16. Las tres más útiles: la computadora patea escribiendo `KICK_TYPE`, `KICK_POWER` y `COMPUTER_KICK_DIRECTION` ($92CE); tomar la pelota no es una decisión suya; y `classifyCameraZone` con `FORMATION_X` / `FORMATION_Y` es la formación a la que vuelve cada jugador.

## Gasto

| | |
|---|---|
| Llamadas a herramientas | 40 |
| Tiempo de reloj | unos 27 minutos (13:12 a 13:39), de ellos unos 2 en las 2 V-tandas y 1 en la corrida de valores |
| Tokens del agente Fable (estimado, no medido) | contexto final de unos 200 mil; salida de unos 50 mil; la entrada acumulada entre llamadas (casi toda de caché) ronda los 4 millones |
| Por método nombrado (216) | unos 900 de contexto y 230 de salida |

Salió más barato por método que pantalla y sonido, al revés de lo previsto: leer el Z80 desensamblado ocupa unas cuatro veces menos que la fuente Java anidada.
