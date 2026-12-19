# Comprensión programática: nombres, abstracciones y objetos a partir de etiquetas

> **Status**: Idea, para decidir si se arma un plan
> **Created**: 2026-12-19 · **Last Updated**: 2026-12-19
> **Origen**: pregunta de Fernando mientras avanzan las tandas de objetos de Emlyn
> **Base**: lo hecho a mano en Emlyn (`wiki/plans/emlyn-comprension/`), el traductor y `zx-lift` (`~/detodo/spectrum/zx-lift`)

La pregunta: si Fernando le etiqueta al programa lo que un programa no puede saber (qué es cada sprite, cómo suena
cada sonido), ¿todo lo demás —entender el código, nombrarlo, separarlo en abstracciones y pasarlo a objetos
verificados— se puede hacer con un programa, en Emlyn y en otros juegos?

Marcas: **[V]** medido en esta sesión o tomado de una bitácora con su número; **[I]** inferencia sin medir.

Palabras: **etiqueta** = lo que da el humano (en `zx-lift`, "semilla" ya nombra otra cosa: `lift4/SEMILLA.md`).
**Tramo** = cada método `$XXXX` del traductor. **Ancla** = evidencia que no depende de leer: un puerto, la pantalla,
un texto del juego, la ROM. **Vara** = resultado conocido contra el que se mide (SkoolKit para JSW).

## Resumen

- **La estructura y la verificación, sí. Los nombres, cerca de la mitad. "Todo lo demás", no.**
- Lo que Fernando da por difícil lo es, y las etiquetas lo resuelven. Falta en su lista una segunda cosa que un
  programa no saca: **las reglas del juego**. Que el que choca de atrás copia la velocidad del de adelante, que la
  energía baja cuando el reloj marca 0 o 30, que la computadora también mueve a los compañeros del humano. Ninguna
  etiqueta da eso: salió de leer el código.
- Medido sobre lo hecho a mano [V]: de los 1.353 nombres de tramo, ~55 % sale de la forma del código más los nombres
  de lo que toca; ~20 % necesita un sustantivo que llega por una etiqueta o por un texto; ~15 % pide entender una
  cuenta chica; ~10 % pide una regla. De las 239 celdas con nombre: ~29 % sale de anclas, ~48 % es alcanzable desde
  etiquetas, ~21 % pide una regla.
- Estimación para un juego como Emlyn [I]: programa + etiquetas dan 40–50 % de los nombres de tramo tan buenos como
  los de mano, y 50–65 % de los de memoria. Si el programa llama a un modelo para lo que queda, y lo controla, se
  llega a lo de hoy (86 % confirmado) sin herramientas a medida.
- Leer con un modelo ya es barato: 2 h 10 min para 1.312 tramos [V]. Lo caro y frágil fue otra cosa: herramientas
  escritas para un solo juego, nombres inciertos por no tener imagen ni sonido, y la verificación de los objetos.
  Ahí rinde el programa.
- `zx-lift` ya tiene el molde: hechos con certeza, técnicas, nombres por vocabulario cerrado, marcado de objetos en
  el visor, transformaciones con gate. Lo nuevo es chico en ese molde: la etiqueta como hecho, las técnicas que la
  atan a la memoria y la propagan, y el fuzz diferencial, que lift no tiene.
- Lo hecho a mano en Emlyn pasa a ser **la segunda vara**: 1.353 nombres, 239 celdas y 34 marcas contra las que
  medir cada técnica.
- En otros juegos (§8): la forma de los datos es más común que en Emlyn en 20 de los 29 traducidos, y un tercio de
  Emlyn es motor que aparece en cualquier juego. Pero las técnicas de lift rinden menos fuera de JSW (41, 29 y 16 de
  43), y la única cadena de propagación medida entre juegos, KeyFlow, quedó limpia en 9 de 24.
- Primer experimento (§11): rehacer la pelota de Emlyn regalando tres celdas, y contar cuánto de lo de mano sale
  solo.

## 1. Lo que se hizo a mano y sobre qué se apoyó

Resultado [V, `cierre.md`]: 1.353 tramos con nombre (1.158 confirmados, 195 inciertos), 239 constantes (23
inciertas), 34 marcas `@abstraccion` que dan 15 clases candidatas. En el árbol de trabajo de hoy, 16 clases ya
reemplazan 674 de esos tramos.

### 1.1 Evidencia por tanda

Las tres columnas del medio salen de buscar palabras en el comentario final de cada tramo, con prioridad ancla > r4 >
código. Dicen qué **cita** el comentario, que no es siempre todo lo que se usó. La última columna es una muestra de
10 tramos por tanda clasificada a mano (clases en §1.2).

| Tanda | Tramos | Lo que más pesó (bitácora) | Cita un ancla | Cita r4 | Sólo el código | Inciertos | Muestra A/B/C/D |
|---|---:|---|---:|---:|---:|---:|---|
| Piloto: teclado y control | 41 | puertos, texto del menú, ROM | 48 % | 14 % | 29 % | 13 | 8/1/1/0 |
| 4a/4b pantalla y sonido | 105 | escrituras de pantalla del perfil, puerto 0xFE | 53 % | 15 % | 29 % | 16 | 7/2/1/0 |
| 4c/4d pelota y jugadores | 216 | desensamblado + valores de las celdas en el tiempo | 1 % | 15 % | 82 % | 19 | 4/0/5/1 |
| 4e partido y árbitro | 199 | lectura + valores de `MATCH_STATE` + carteles | 8 % | 10 % | 80 % | 25 | 7/3/0/0 |
| 4f menús | 180 | texto desempaquetado, cuentas de corridas | 33 % | 28 % | 37 % | 36 | 7/2/1/0 |
| 4h IA | 444 | quién escribe `ENTITY_JOYSTICK`, cuentas por rama, 60 celdas vigiladas | 1 % | 24 % | 74 % | 49 | 5/2/1/2 |
| 4g resto | 168 | mezcla | 15 % | 20 % | 63 % | 37 | 4/4/1/1 |
| **Total** | **1.353** | | **13 %** | **20 %** | **65 %** | **195** | **42/14/10/4** |

- Dos tercios de los nombres no citan nada fuera del código. Las anclas pesan donde hay pantalla, sonido, teclado o
  texto, y casi nada en la lógica (1 % en pelota, jugadores e IA).
- El estudio de octubre se cita en 16 tramos (en 7 como único apoyo), y tenía 9 errores serios [V, `cierre.md`]. Lo
  que valió fue la grabación, no la lectura anterior.
- Las bitácoras repiten las mismas tres preguntas: quién escribe esta celda, con qué valores, cuántas veces corre
  cada rama. Contestarlas es de programa. Decidir qué quieren decir, no.

### 1.2 Qué pide cada nombre

Muestra al azar de 70 tramos (10 por tanda), clasificada a mano en una pasada y generosa con la plantilla: acepté
`testBallSpeedAtLeast80` como equivalente a `testBallFastForSlide`. "Estimado" pondera por el tamaño de cada tanda.
Error: ±12 puntos.

| Clase | Qué hace falta | Ejemplos de la muestra | Muestra | Estimado |
|---|---|---|---:|---:|
| A plantilla | la forma del tramo + el nombre de lo que toca o llama | `testBallOwned`, `setMenuPrintPosition`, `entityIndexToIX`, `toggleSpeaker`, `romKeyDecode` | 42 | 55 % |
| B sustantivo que viene de lejos | qué objeto es o qué quiere decir un valor; llega por etiqueta o por texto | `testKeeperBusy`, `testThrowInTakerOwnsBall` (estado 5), `diveSideFromAngle` (acción 4 o 5), `defineControlsMenu` | 14 | 20 % |
| C lectura local | entender una cuenta chica | `kickSpeedFromPower` (potencia × 4 + 48 + velocidad), `spriteTopScreenY`, `testTimerElapsed` | 10 | 15 % |
| D regla del juego | para qué sirve dentro del juego | `matchSpeedOfRivalAhead`, `fallBackToSecondTeamSpare`, `testLeftGoalLine` | 4 | 10 % |

Controles independientes [V]: 51 % de los 1.353 nombres comparte una palabra con una constante que el tramo toca o con
un método que llama (36 % con una constante). 25 verbos cubren el arranque del 65 % de los nombres; `test` solo, el
30 %. 764 tramos tienen 3 instrucciones o menos.

La clase A depende de que las celdas ya tengan nombre. Muestra de 48 de las 239:

| De dónde sale el nombre de la celda | Ejemplos | Muestra |
|---|---|---:|
| Ancla o estructura (puerto, ROM, operando reescrito, tabla de punteros, contador, bandera entre hilos) | `PORT_KEMPSTON`, `MENU_PAGE_HANDLERS`, `TICKS`, `DRAW_ORDER_READY` | 11 (23 %) |
| Texto del propio juego | `PLAYED_BY_NAMES`, `OPTION_PRACTISE` | 3 (6 %) |
| Etiqueta + propagación | `BALL_X_HIGH`, `BALL_SPEED`, `ENTITY_SPRITE_FRAME`, `BALL_CARRY_X_OFFSETS`, `DELTA_X` | 23 (48 %) |
| Regla del juego | `ROLES_STALE`, `SIDESTEP_RANGE`, `KICKOFF_SIDE`, `TEAM_COUNTS` | 10 (21 %) |
| Vago aun a mano | `KICK_DIRECTION_REPLACEMENT` | 1 (2 %) |

"Alcanzable" es juicio mío, no una medición: varias de las 23 piden reglas de propagación que hoy no existen (§5).

### 1.3 Las abstracciones

| Señal | Tramos que la tienen | Acierta la marca puesta a mano [V] |
|---|---:|---:|
| La misma marca que el tramo anterior en dirección | 1.345 | 83 % |
| La marca más común entre las celdas que escribe | 305 | 47 % |
| La marca más común entre las celdas que lee | 661 | 31 % |
| La marca más común entre los que llama y los que lo llaman | 899 | 29 % |

- Las clases siguen el orden en que el programador escribió el código, mucho más que la memoria o las llamadas. Son
  229 corridas contiguas; las 64 de 5 tramos o más cubren 1.049 tramos.
- Ojo: la marca la puso un agente que leía por rangos de dirección. Parte del 83 % es esa costumbre.
- De 34 marcas a 15 clases hubo criterio: qué es rol, qué es estado, qué va junto.
- Un tercio de los tramos (474) es **motor** y aparece en casi cualquier juego: teclado y control, sprites, pantalla,
  sonido, texto y menús, marcador, cámara, choques, planificador, geometría, física de entidades. Los otros dos tercios
  (879) son **dominio**: pelota, árbitro, reanudaciones, IA, planteles, competencia.

### 1.4 La conversión a objetos

| Paso | Cómo se hizo | ¿De programa? |
|---|---|---|
| Vistas sobre la memoria (`Entity`, `Ball`…; unos 80 accesores) | a mano, desde `abstracciones-tablas.md` | Sí: sale de la tabla de celdas |
| Reloj (`Z80Code`): 2.984 de 8.278 líneas efectivas, 36 % | direcciones del desensamblado + `oop-costs.py` | Sí. Contado a mano dio errores |
| Elegir el bloque cerrado (una entrada, una salida, sin cruzar ISR y bucle) | criterio | En parte: grafo + hilos |
| Escribir el cuerpo claro (trucos de banderas → lógica) | Fable; la pelota, Opus | No: modelo, o transformaciones de lift5 donde existan |
| Qué registros salen exactos | `live.py` + pruebas a mano de falsos positivos | En parte |
| V-tanda y lockstep con memoria por cuadro y T-states | `oop-vtanda.sh`, `Lockstep.java` | Sí |
| Fuzz diferencial y mutantes | `OopFuzz.java`: unas 490 de sus 737 líneas son estados de partida escritos a mano por tanda | El motor sí; los estados, hoy no |
| Borrar lo que quedó muerto | `javac` + `dce-round.sh` | Sí |

**En 5 de 10 tandas el fuzz encontró un error real que el lockstep con r4 dejaba pasar** (arquero, jugador, choque,
IA, menús) [V]. Sin fuzz la conversión no está verificada, y lift no tiene fuzz.

## 2. Lo que ya está construido

| Dónde | Qué da | Qué le falta para esto |
|---|---|---|
| Traductor (`routines/`, `se/`, `translator/`) | Tramos y entradas (`RoutineFinder`, `RoutineManager`), llamadas y saltos indirectos vistos en la grabación (`StackAnalyzer`), versiones del código reescrito (`CodeVersions`, métodos `$cN_`), manejadores de interrupción, trucos de pila, ramas que la grabación no tomó. La fuente conserva cada dirección (`pc(dir…)`, `mem(dir, pc)`): todo hecho se une por dirección | No tiene nombres (y no los va a tener: van en lift). No clasifica E/S ni pantalla. El flujo de datos es andamio sin uso (`GameData`, `StructureFinder`, `InputOutputDetector`). Los hechos viven en un `Footprint` serializado de Java: sólo los lee una JVM (`Facts.java`) |
| Herramientas de la noche (`investigacion/tools/traduccion/nightly/` y `emlyn-tools/`) | Perfil por tramo y por celda (`EmlynProfiled`, 81 líneas), valores en el tiempo (`EmlynWatch`, `watch.sh`, `q.py`), cuentas por instrucción (`pcr.py`), desensamblado (`dz.py`, `Listing`), renombrado reproducible (`apply*.py`), V-tanda, lockstep, fuzz, vida de registros (`live.py`), costos (`oop-costs.py`) | Atadas a Emlyn por nombre de clase y por estados a mano. Las chicas se generalizan casi sin cambio: sólo dependen de `pc()`, `mem()`, `wMem()`, `in()`, `out()`. El perfil corta la lista de escritores en 6 |
| `zx-lift`, la cadena (`pipeline/zx-method`) | 43 técnicas sobre una captura (`semantic.db`: `draw_pieces` por cuadro con gráfico y rutina, `port_io`, `mem_profile`, `mem_values`, planos de valor, dirección y condición); hechos `PROBADO/AMBIGUO/REFUTADO`; punto fijo; `deducido.json`. Nombres: `Names` (41 claves con escalera de rango), 12 arquetipos (`enemy_`, `lives_`…), `MethodNames` y `CodeNames` (verbo por patrón de acceso + palabra votada por las celdas tocadas), segmentación de rutinas largas | En Emlyn (captura r1): 29 de 43 técnicas; 147 de las 207 celdas nombradas a mano (71 %) quedan aisladas por algún hecho, pero **104 de las 118 rutinas con nombre son `event_N`** [V]. Ve 152 rutinas, no 1.353 tramos. De los 29 campos de entidad aísla 14. Los arquetipos (`enemy_`, `lives_`, `collectible_`) no aplican al fútbol |
| `zx-lift`, el visor | Marcar objetos sobre la pantalla (`objetos-<juego>.json` + hoja PNG `ObjectSheet`) y hoja automática (`world.json`, `objects[].nombre = "auto1"`) | El nombre del objeto no se usa para nombrar código ni memoria. En Emlyn hay 138 gráficos pero sólo 3 objetos (sprites pre-dibujados) |
| `zx-lift`, lift5 | Transformaciones T0–T9 sobre el Java del traductor, con gate sobre la grabación. T6 muda el código a su dueño, T7 pone estructura y nombres del json, T8 jerarquías. Regla: ninguna transformación sabe una dirección | Cerrado para JSW (21 etapas); Dynamite Dan abierto en T3. Sin fuzz. Sin reloj: JSW no lee R ni tiene interrupción propia |
| `oozx-plugins`, KeyFlow | Sigue la tecla hasta la X del jugador | 11 variables limpias en 9 de 24 juegos [V]: es la mejor medida que hay de cuánto aguanta una cadena de propagación entre juegos |

Dos épicas de lift ya apuntan acá: `epicas/nombres/NOMBRES-POR-CONFIANZA.md` (0 de 6) y
`arquitectura/cadena/SEGMENTACION-CODIGO.md` (4 de 7). Su regla: todo nombre es trabajo de técnicas, viaja en el json
con su confianza, y la vara sólo mide.

## 3. El diseño

`grabación → evidencia → estructura → etiquetas → propagación → nombres → abstracciones → objetos → verificación`

Cuatro reglas:

1. **Un solo dueño de los hechos**: el `deducido.json` de lift. El traductor exporta lo que sabe; no guarda nombres.
2. **La etiqueta nombra algo que se ve, se oye o pasa en la grabación. Nunca una dirección.** Así no es un nombre
   curado: las direcciones las siguen encontrando las técnicas, y la etiqueta sirve con otra grabación.
3. **Todo nombre lleva de dónde salió y su certeza.** Lo que no se pudo comprobar queda marcado, como el `INCIERTO`
   de hoy.
4. **El programa pregunta y el humano contesta.** La cantidad de preguntas depende de lo que el programa encontró,
   no del tamaño del código.

| Etapa | Necesita | Qué sale | Ya hay | Falta | Quién |
|---|---|---|---|---|---|
| Evidencia | La grabación; el Java traducido para el perfil | Por dirección: qué corrió y cuántas veces, quién lee y escribe cada celda y con qué valores, qué se dibujó en cada cuadro, puertos | Captura de lift; perfil y vigilancia de celdas de Emlyn; hechos del traductor | Una sola puerta: perfil genérico y hechos del traductor exportados a texto. Sonido por ráfaga. Imagen de un cuadro del lado del traductor | Programa |
| Estructura | Evidencia | Tramos, hilos (ISR, bucle, tareas), celdas, tablas, registros, operandos reescritos, valores posibles de cada celda | Traductor (código); lift (zonas, tablas, registros por stride) | Arreglos paralelos (Emlyn: 14 de 29), hilo y tarea por tramo, tramos en lift | Programa |
| Etiquetas | Imagen y sonido de la grabación; el humano | Qué es cada cosa que se ve, se oye o pasa | Puertos, roles de pantalla, texto; editor de objetos del visor | Nombre y rol en el objeto; sonidos, momentos, valores y poses; tabla de la ROM | Humano; el programa las que son ancla |
| Propagación | Estructura, etiquetas y flujo de valores | El sustantivo llega a celdas, campos, tablas y tramos | `Flow`, plano de dirección, KeyFlow; composición por dueño, hijas y padre (planeada) | Las reglas de §5 | Programa |
| Nombres | Sustantivos y la forma de cada tramo | Verbo + sustantivo con certeza, puestos en la fuente por dirección | `Names`, `MethodNames`, arquetipos; `apply*.py` + V-tanda (bytecode igual) | La etiqueta en lo alto de la escalera; verbos de tramo; frase por plantilla; el modelo como técnica | Programa; modelo para C y D |
| Abstracciones | Nombres, direcciones, hilos | Grupos de tramos = clases candidatas | Segmentación por datos; T6 de lift5 | Corte por contigüidad + hilo + celdas escritas; nombre por sustantivo dominante | Programa propone, humano aprueba |
| Objetos | Grupos, tabla de celdas, costo de cada instrucción | Vistas, reloj, cuerpos | lift5 (JSW); la técnica de Emlyn | Generar vistas y reloj desde hechos; buscar bloques cerrados | Programa el marco; modelo o lift5 los cuerpos |
| Verificación | Traza de referencia de la fuente anotada; volcados de memoria | Igual a la grabación, e igual al original fuera de ella | V-tanda, lockstep, fuzz, `live.py`; gate de lift5 | Fuzz y vida de registros genéricos; predicados de nombres | Programa |

## 4. Las etiquetas

| Tipo | Cómo la da el humano | Qué prepara el programa | En Emlyn |
|---|---|---|---|
| Objeto | Nombra un objeto de la hoja, o marca un rectángulo en el cuadro N | La hoja automática de lift | "pelota", "arquero", "arco" |
| Sonido | Escucha cada sonido distinto y lo nombra | Las ráfagas del parlante (bit 4 del puerto 0xFE), agrupadas por canal y por celda de disparo | 6 canales |
| Región | Rectángulo + nombre | Zonas que se escriben con dígitos o texto | "marcador", "reloj" |
| Momento | Marca un intervalo mientras mira la repetición | — | "gol", "córner", "falta" |
| Valor | Ve un cuadro por cada valor de una celda de pocos valores y lo nombra | Celdas con pocos valores y un despacho | `MATCH_STATE`: 10 valores en r4 |
| Pose | Ve un cuadro de sprite por valor y lo nombra | Lo mismo, sobre la celda que elige el gráfico | `ENTITY_ACTION` 4 y 5: el arquero vuela |
| Sin humano | — | Puertos, ROM (rutinas y variables de sistema), pantalla, texto, lecturas de R (azar) | teclado, Kempston, `LAST_K` |

- Cada etiqueta lleva un **rol de una lista cerrada** (jugador, pelota, enemigo, objeto, decorado, marcador…) y un
  nombre libre. El rol dice qué reglas de propagación corren; por eso las mismas reglas sirven en otro juego.
- El texto no pide humano y tampoco reescribir el desempaquetador, como se hizo a mano en Python para los menús:
  se corre la rutina de impresión del propio juego sobre cada tabla y se lee lo que dibuja.
- Para Emlyn serían 50 a 60 respuestas [I]: unos 8 objetos, 6 sonidos, 8 regiones, 10 momentos, 10 valores, 15 poses.
- Tres de las cosas que quedaron inciertas a mano eran por falta de esto: el evento de cada canal de sonido, los
  valores de `ENTITY_ACTION` y los nombres de las opciones del menú.

Un caso que se puede ver con los datos de hoy [V]: los escritores de las 6 celdas de disparo de sonido
(`SOUND_TRIGGERS`, `$92DB`–`$92E0`) en el perfil de r4, con los nombres de mano.

| Canal | Tramos que lo disparan | Lo que dice el comentario de mano |
|---|---|---|
| 0 | `blowKickoffWhistle`, `incrementScore`, `handBallToOtherTeam` | "sería" el silbato |
| 1 | `endHalf` | "sería" el silbato largo del final |
| 2 | `waitAfterGoal`, `gotoGoalCelebration` | "sería" la tribuna |
| 3 y 4 | `triggerCrowdSound3`, `triggerCrowdSound4` | "serían" canto y palmas |
| 5 | `lowKick`, `triggerKickSound`, `triggerBounceSound`, `triggerTouchSound` | golpe a la pelota (confirmado) |

A mano se sacó de la forma de la onda y de quién dispara cada canal, sin oírlo, y quedó `INCIERTO`. Con el camino
ancla → celda de disparo → escritores hecho por programa, seis respuestas del humano lo cierran y nombran al menos
12 puntos de disparo en 4 abstracciones.

## 5. Cómo se propaga el significado

Cada regla es una técnica: toma hechos, deja hechos con su porqué, y baja la confianza en cada salto.

| Regla | De dónde a dónde | En Emlyn | Estado |
|---|---|---|---|
| Dibujo → celdas | Del objeto marcado a las celdas que deciden dónde se dibuja | pelota → `BALL_X_LOW/HIGH`, `BALL_Y`, `BALL_HEIGHT` | lift lo hace por el plano de dirección. En Emlyn falló (notas de r2): tomó las celdas de trabajo de la geometría (`$9266`–`$9274`: `POSITION_B`, `DELTA_X`…) por el registro del jugador [V]. Alternativa nueva: seguir el objeto en pantalla y buscar las celdas que se mueven igual, con la cámara como sumando |
| Celda → registro | De una celda al mismo lugar en los arreglos hermanos | `BALL_X` es el lugar 7 de `ENTITY_X_LOW`: de ahí los 29 campos y "pelota = entidad 7" | Nuevo |
| Campo → rol | Por cómo se usa | se suma a la posición = velocidad; lo descuenta la ISR = temporizador; elige gráfico = cuadro | `Names` en parte |
| Tabla → `SALIDA_POR_ENTRADA` | Por el índice y el destino, ya con nombre | `KICK_POWER_BY_DISTANCE`, `BALL_CARRY_X_OFFSETS`, `CAMERA_ZONE_LIMITS` | Nuevo |
| Copia y cuenta | Celda que recibe una copia o una cuenta de otras | `POSITION_B`, `DELTA_X` = \|X de B − X de A\|, `TEAM_LIST_BACKUP` | Nuevo, simple |
| Escritor y lector | Del nombre de la celda al tramo que la escribe o la prueba | `storeEntityX`, `testBallOwned` | `MethodNames` |
| Consecuencia | La rama que lleva a un hecho con nombre toma ese nombre | `testOutOverTouchline` lleva al estado cuyo cartel dice "THROW-IN" | lift: "camino a consecuencia" |
| Eliminación | Los escritores que no vienen del ancla | `ENTITY_JOYSTICK` tiene 22 escritores: los que no vienen del teclado son la IA. Así empezó la tanda 4h | Nuevo, simple |
| Coincidencia | Celdas que cambian y tramos que corren sólo en el momento marcado | "gol" → `SCORE`, `incrementScore` | Nuevo (`pcr.py` lo hizo por rama) |
| Valor ↔ texto o pose | El valor de una celda de estado con su cartel o su cuadro | `BANNER_STATES` + `BANNER_MESSAGES` dieron a mano los valores 0xCB (tiro libre) y 0xCC (penal) de `MATCH_STATE`, que no corrieron en r4 | Nuevo |

Lo que la propagación da y lo que no, visto en los escritores de `BALL_X_LOW` [V]: `resetBallToCentre`, `carryBall`,
`storeEntityX`, `storeBallXAtLeftNet`, `placeBallAtRestartSpot`. El sustantivo "pelota" llega a los cinco. "Centro",
"red izquierda" y "punto de reanudación" no llegan: piden otra etiqueta o leer.

## 6. Lo que la grabación no corre

En r4 [V]: 162 de 1.353 tramos y 1.293 de 10.414 instrucciones nunca corrieron. De los 195 nombres inciertos, 105 lo
son sólo por eso. El tiro libre y el penal ni siquiera tienen Java.

| Caso | Qué se hace | Quién |
|---|---|---|
| Código traducido que no corrió | Se nombra por plantilla y propagación, con certeza baja y la marca "no corrió" | Programa |
| La conversión de ese código a objetos | El fuzz lo cubre sin la grabación: arquero 483 de 485 instrucciones (53 no corrieron en r4), pelota 495 de 495 (145 no corrieron) [V] | Programa |
| Saber qué falta grabar | Lista de lo que no corrió, por abstracción: "falta un penal, una copa, un alargue" | Programa pide, humano graba |
| Estados raros sin jugarlos | Partir de un volcado de memoria, forzar una celda (`MATCH_STATE` = penal) y mirar qué se dibuja | Programa. Riesgo: estados que el juego no alcanza |
| Código sin Java | Otra grabación. No hay otra salida | Humano |

## 7. Lo que queda para leer, y cómo se controla

Queda para un modelo o para el humano:

- Las clases C y D: una cuarta parte de los nombres de tramo y una quinta parte de los de memoria.
- La frase de las rutinas grandes (48 tramos de más de 30 instrucciones) y los errores del propio juego.
- El para qué: la plantilla da `testBallSpeedAtLeast80`; "para barrerse" es lectura.
- Decidir las clases, elegir los bloques cerrados y escribir los cuerpos.

Por qué hay que controlarlo: el estudio de octubre era una lectura sin control y tenía 9 errores serios (los sentidos
invertidos, los valores de `MATCH_STATE`, el fuera de juego). Y un nombre es una lectura, no una prueba.

Cómo: el modelo entra como **una técnica más**. Recibe el tramo, los nombres ya puestos, las cuentas y los valores.
Devuelve nombre, frase y, cuando se puede, **un predicado sobre la grabación**: "corre sólo cuando `CLOCK_SECONDS`
vale 0 o 30", "los 38 pases van a un compañero". El hecho entra `AMBIGUO` y pasa a `PROBADO` si el predicado se
cumple. Es lo que la tanda 4h hizo a mano con `watch.sh`, regla por regla. Las formas de predicado son las cinco que
lift ya tiene (cadencia que coincide, cuentas enganchadas, dominancia, camino a consecuencia, progresión).

Cada lectura que se repita en otro juego se vuelve técnica. Así la parte del modelo se achica con los juegos.

## 8. Otros juegos

Medido en la fuente generada de los 29 juegos traducidos [V]. Es estático: dice la forma, no cuánto pesa.

| Rasgo | Cuántos | Ejemplos | Qué implica |
|---|---:|---|---|
| Registros con base y campo chico (`IX+0..N`) | 20 | Bomb Jack `0..7`, R-Type `0..8`, Bruce Lee `0..17`, Dizzy `0..19`, Sir Fred `0..33`, Zynaps `0..43` | La forma que lift ya busca por stride. Más fácil que Emlyn [I] |
| Arreglos paralelos o punteros anchos (desplazamientos negativos) | 4 | Emlyn (373 de 486 accesos, `−122..91`), Saboteur (`−128..127`), Wally, Movie | Piden la técnica nueva. Emlyn fue el caso difícil |
| Sin registros indexados | 5 | JSW, Batman, Quazatron, Skool Daze, Lords of Midnight | Estado en celdas fijas o por `HL`. JSW ya está resuelto en lift |
| Leen el registro R | 19 | Emlyn 16, Turbo Esprit 9, Wally 9, Sir Fred 8, Batman 6 | Reescribir cambia R. El reloj, u otra línea de tiempo, hace falta en la mayoría |
| Interrupción propia | 14 | Emlyn, Bomb Jack, Head Over Heels, R-Type, Zynaps, Renegade | Hay que saber qué corre en cada hilo |
| Código que se reescribe | 6 | Emlyn 8 versiones, Sir Fred 5, Monty 2, Movie 2, R-Type 2 | El traductor ya lo resuelve |
| Tamaño en tramos | — | de 33 (JSW) a 1.353 (Emlyn); mediana 255 | Emlyn es el más grande |

- **Lo que generaliza bien**: la evidencia, la estructura del código, las anclas, el motor (un tercio de Emlyn) y
  toda la verificación. Nada de eso sabe de fútbol.
- **Lo que no**: el dominio, que cada juego trae, y las técnicas, que nacieron con JSW. En lift disparan 41 de 43 en
  JSW, 29 en Emlyn y 16 en Abu Simbel (ahí por la captura). Contra SkoolKit, JSW acierta exactas 148 de 175 fronteras
  y los nombres de datos por su rol (`room_selector`, `collectible_counter`); los de rutinas, pocos (`unknown_35068`
  es "Start the game").
- **Lo que no se sabe**: cuántas reglas de §5 aguantan otro motor de sprites. Los isométricos (Batman, Head Over
  Heels, Fairlight) componen con máscaras fuera de pantalla [I].

## 9. Cobertura

| Qué | Programa solo | + etiquetas | + lectura controlada | De dónde sale |
|---|---|---|---|---|
| Tramos, llamadas, versiones de código | ~100 % | = | = | El traductor ya lo da [V] |
| Celdas y tablas aisladas | 71 % hoy; 85–90 % con arreglos paralelos [I] | = | ~100 % | Hoja de lift (r1) contra las 207 celdas de mano [V] |
| Nombre de celda específico y correcto | 20–30 % | 50–65 % | ~90 % (a mano: 216 de 239) | Muestra de 48: 29 % anclas + 48 % alcanzable × acierto de 0,5 a 0,85 [I] |
| Nombre de tramo como el de mano | 20–30 % | 40–50 % | ~86 % (a mano: 1.158 de 1.353) | Muestra de 70: A 55 %, B 20 %; A pesa lo que pesen los sustantivos [I] |
| Nombre de tramo verdadero pero genérico | 25–35 % | 15–25 % | — | Lo demás de la clase A. `testFlag_37505Zero`: no miente y no ayuda |
| Marca de abstracción | 65–80 % [I] | + el nombre del grupo | mapa revisado | Contigüidad 83 %, celdas escritas 47 % [V] |
| Objetos: vistas y reloj | ~40 % de las líneas | = | cuerpos por modelo o lift5 | 36 % reloj + accesores [V] |
| Verificación | el motor entero | = | = | Los estados del fuzz hay que derivarlos (§10) |

- "Programa solo" para nombres es lo que podría dar con plantillas de tramo. **Hoy da casi nada**: 104 de 118 rutinas
  son `event_N`.
- Todos los rangos heredan el error de las muestras (±12 a ±14 puntos). El acierto de la propagación (0,5 a 0,85)
  es supuesto: es lo que mide el primer experimento.
- En otro juego, la primera corrida va a dar menos, quizá la mitad [I], hasta sumar las técnicas de sus formas.
- Las etiquetas no arreglan los 105 inciertos por código que no corrió. Eso lo arreglan grabaciones.

## 10. Riesgos

1. **La propagación no llega lejos.** Es el riesgo central. KeyFlow quedó limpio en 9 de 24 juegos, y el alcance a
   secas no separa nada: en la fase 2, desde la pantalla se llegaba a 1.183 de los 1.353 tramos. Por eso las reglas de
   §5 miran qué relación hay (copia, índice, suma) y no sólo si hay camino, y por eso el experimento empieza por ahí.
2. **Nombres genéricos que parecen trabajo hecho.** Se mide siempre contra la vara y se cuenta aparte específico y
   genérico.
3. **La vara es una lectura.** Tiene 195 inciertos; coincidir con ella no es probar. Predicados donde se pueda.
4. **Atar un dibujo a la memoria** falla en motores que componen fuera de pantalla. Emlyn pre-dibuja y vuelca con la
   pila. Salida: seguir la trayectoria en pantalla.
5. **Sobreajuste a Emlyn.** Cada técnica nueva se mide también en JSW y Dynamite Dan, que ya tienen vara en lift.
6. **Dos capturas** (la de lift y el perfil del Java traducido) que no coincidan donde hay bancos o código
   reescrito. Una sola clave: versión + dirección.
7. **Estados del fuzz**: si sobran dan diferencias falsas; si faltan, tranquilidad falsa. Salida: partir de cuadros
   reales de la grabación, variar sólo las celdas que el bloque lee y sólo entre valores vistos, y contar instrucciones
   cubiertas como hoy.
8. **El reloj queda**: es el 36 % de las líneas de las clases. Sacarlo es otro proyecto (azar propio, ISR ordenada) y
   cambia contra qué se verifica.
9. **Etiquetar cuesta más de lo supuesto** si el programa pregunta mal. La primera hoja automática de lift dio 225
   entradas para un juego, casi ninguna un objeto solo.

## 11. Plan

### Primer experimento: la pelota, con tres celdas regaladas

Prueba el eslabón que nadie midió, la propagación, sin construir nada alrededor.

- **Entra**: la hoja de lift para Emlyn (hoy sobre r1), el perfil de r4 (`nightly/runs/emlyn-comp/`) y tres datos
  regalados, como si la etiqueta "esto es la pelota" ya estuviera atada: `BALL_X_LOW`, `BALL_Y`, `BALL_IMAGES`.
- **Hace**: las reglas de §5 (registro, rol de campo, tabla, copia, escritor y lector), nombres por plantilla, corte
  por contigüidad. Antes de escribir nada, probar si `MethodNames` de lift acepta tramos; si no, ese es el primer
  hueco a anotar.
- **Se compara** con la fuente anotada: 30 celdas y 159 tramos marcados `Pelota` (41 inciertos). 144 de los 159
  están en dos corridas contiguas, `$A1B7`–`$A57D` y `$AE6C`–`$B09A`. Ningún otro nombre de mano entra al programa:
  sólo corrigen.

| Medida | Barra | Si no llega |
|---|---|---|
| Celdas de la pelota alcanzadas con el rol correcto | 15 de 30 | La etiqueta sólo nombra lo que toca. El resto es lectura, y el plan se achica a evidencia + verificación |
| Nombres de tramo compatibles con el de mano (por palabras, más 30 juzgados a ojo) | 40 % | Los sustantivos están: los nombres los pone un modelo con los sustantivos dados |
| Tramos bien puestos dentro o fuera del grupo | 75 % | El mapa de clases lo arma el humano sobre los cortes por dirección |

No prueba: atar la etiqueta a la memoria (se regala) ni otros juegos. Tamaño: chico. Con la hoja de r1 y el perfil
de r4 que ya existen se mide sin volver a capturar.

### Etapas

| Etapa | Qué | Sale | Tamaño [I] |
|---|---|---|---|
| 0 | El experimento de arriba | Tres números contra lo de mano | Chico |
| 1 | Evidencia genérica: perfil, valores en el tiempo, cuentas por instrucción y hechos del traductor, para cualquier juego traducido. La vara de Emlyn como medición | Lo que para Emlyn se escribió a medida corre en los 29 | Chico a mediano |
| 2 | Etiquetas sin humano + nombres del motor, en Emlyn, JSW y Dynamite Dan | Cuánto se nombra sin preguntar nada | Mediano |
| 3 | Etiquetas del humano: primero sonido (atado fácil, cierra un incierto de hoy), después dibujos | Sonido y pelota de Emlyn rehechos desde etiquetas | Mediano a grande |
| 4 | Arreglos paralelos, hilos y tareas; el agrupador | Mapa de clases candidato contra las 34 marcas | Mediano |
| 5 | Objetos: vistas y reloj generados; fuzz y vida de registros genéricos; cuerpos por modelo con los tres controles | Una clase chica de Emlyn (`Camera`, unas 185 líneas) rehecha sin herramientas a medida | Grande |
| 6 | Un juego sin vara, de punta a punta | La cobertura real fuera de Emlyn | — |

Las etapas 1 y 5 valen aunque el experimento falle: son lo que hoy se rehace por juego.

## 12. Lo que tiene que decidir Fernando

1. **¿La etiqueta entra al escenario de lift?** `NOMBRES-POR-CONFIANZA` dice "no hay nivel curado". La propuesta lo
   respeta si la etiqueta nombra lo que se ve y nunca una dirección, pero la regla es suya.
2. **¿Vale un modelo como técnica**, con su hecho `AMBIGUO` hasta que un predicado lo pruebe? Si sólo vale programa
   determinista, el techo es la columna "+ etiquetas" de §9.
3. **¿Quién es dueño de la evidencia**: la captura de lift (emulador) o el perfil del Java traducido? Hoy hay dos.
4. **¿El resultado conserva el reloj**, o se acepta otra línea de tiempo y otro oráculo?
5. **¿Qué juego va segundo?** Uno con vara (JSW, Dynamite Dan) mide mejor; uno sin vara prueba lo que importa.

## Cómo se midió

Sin correr ninguna JVM. Sobre `translator/src/annotated/java/.../Emlyn.java`, las listas `apply*.py`, el perfil de r4
(`nightly/runs/emlyn-comp/methods.tsv` y `addresses.tsv`), `zx-lift/analysis/emlyn/deducido.json` (captura r1) y las
fuentes generadas de los 29 juegos. Las muestras: 70 tramos (10 por tanda, semilla 20261219) y 48 constantes,
clasificadas a mano por quien escribe. No se hizo: correr la cadena de lift sobre r4, probar un agrupador, ni simular
la propagación. Eso es el experimento.
