# Fase 4a/4b: pantalla y sonido (2026-12-18)

Segunda tanda del plan, con el procedimiento del piloto. Sin commit. Ediciones reproducibles: `python3 -I emlyn-tools/apply4.py <copia anterior a la fase 4>` (en `investigacion/tools/traduccion/nightly`); la copia anterior es la del commit 1255961.

## Resultado

| Medida | Sonido (4b) | Pantalla (4a) |
|---|---|---|
| Métodos nombrados | 9 | 96 (88 + las 8 versiones de `drawPitchDiagonalBody`) |
| confirmados / inciertos | 7 / 2 | 82 / 14 |
| de ellos, texto del menú y ROM | | 22 (3 inciertos) |
| Nombres del piloto corregidos | 0 | 1 (`renderLastEntityAndReadQuitKey` → `prerenderEntities6To3AndReadQuitKey`) y 3 comentarios (ISR, fin de la ISR, ese tramo) |
| Constantes de dirección | 5 | 35 |
| Campos de entidad | | 10 |
| Accesos que pasaron de número a nombre | | 379 en total |
| Comentarios dentro de cuerpos | 8 | 4 |

Del perfil: de los 39 métodos que escriben píxeles, atributos, parlante o borde, 36 tienen nombre (3 del piloto); quedan con número $98C2, $98CB y $98D1, que son los tres escritores del bucle de marcas curvas y están descritos en `drawPitchCurveRun`.

V-tanda: `PASS | bytecode methods 1418 renamed 146 constants 63 differing 0 | lockstep trace frame 71451 emulated 0` (javac 3 s, lockstep 23 s).

## Lo que se entendió

- **Toda la pantalla del partido se dibuja dentro de la interrupción**, en la mitad de dibujo, en un orden fijo: pre-render de 3 sprites e igualador de tiempo, borrado de la ventana, línea de mitad de cancha, líneas de banda y áreas, diagonales del extremo, marcas curvas, 8 sprites, y al final sonido, pausa y controles. El bucle principal solo escribe textos del marcador con `drawText`.
- **La mitad de física prepara el dibujo siguiente:** publica el orden de profundidad, pre-renderiza 4 sprites, parte la cámara en byte y fase, elige la franja de marcas curvas y genera el código de las diagonales.
- **Dos piezas de código que escribe código**, las dos por la fase de scroll: las diagonales (`generateDiagonalCode`, 8 versiones) y el bucle interno del pre-render (`prerenderSpritesLoop`, 8 versiones por `LDIR`).
- **Sonido:** 6 canales con prioridad fija y disparadores de un byte; ver la tabla en `abstracciones.md`. La forma de cada canal está confirmada; el evento del juego de cada uno es incierto.
- **`ENTITY_Y` es la línea de arriba del sprite**, no la de los pies (el informe de octubre no lo decía).

## Lo que quedó incierto o sin leer

- El bucle interno del pre-render (formato de la imagen fuente, cómo sale la máscara) y los datos de las marcas ($8000, $911F, $91A3, $FF2C): se leyó el código que los recorre, no los datos.
- El sentido del orden de dibujo (cuál de los 8 se dibuja primero).
- Qué dibuja `drawScoreboardBars` y por qué los escudos se intercambian: no hay captura de pantalla (falta el renderer de la fase 0).
- La mitad de física de la ISR fuera de la preparación del dibujo.

## Gasto

| | |
|---|---|
| Llamadas a herramientas | 30 |
| Tiempo de reloj | unos 17 minutos (12:54 a 13:11), de ellos unos 2 en las 4 V-tandas |
| Tokens del agente Fable (estimado, no medido) | contexto final de unos 170 mil; salida de unos 40 mil; la entrada acumulada entre llamadas (casi toda de caché) ronda los 2,5 millones |
| Por método nombrado (105) | unos 1,6 mil de contexto y 400 de salida |

La pantalla es el caso de evidencia dura (el perfil dice quién escribe píxeles) y el informe de octubre la tenía bien descrita: jugadores, pelota e IA van a costar más por método.
