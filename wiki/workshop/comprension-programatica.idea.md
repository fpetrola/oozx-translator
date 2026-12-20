# Comprensión programática: qué hace un programa solo, qué agrega una etiqueta y qué queda para la IA

> **Status**: Idea, para decidir si se arma un plan
> **Created**: 2026-12-19 · **Last Updated**: 2026-12-19 (rehecho: la versión de `ffb719d` contaba como programa cosas que había escrito la IA)
> **Origen**: pregunta de Fernando mientras avanzan las tandas de objetos de Emlyn
> **Base**: binario, grabación, traductor y `zx-lift` (`~/detodo/spectrum/zx-lift`). El trabajo de comprensión de Emlyn (`wiki/plans/emlyn-comprension/`) se usa **sólo como vara**

La pregunta: de lo que se está haciendo en Emlyn para llegar a objetos, ¿qué puede hacer un programa sin ayuda, qué
hace mejor si Fernando le da una etiqueta, y qué necesita IA sí o sí? El fin es armar la parte programática, correrla
sobre cualquier juego para tener una primera aproximación a los objetos, y después mejorarla sumando conocimiento.

**Regla de procedencia.** "Programa" quiere decir: sale sólo del binario, la grabación RZX, el traductor y lift. No
vale nada que haya salido del trabajo de comprensión de Emlyn: nombres, etiquetas `@abstraccion`, `abstracciones*.md`,
comentarios de la fuente anotada, conclusiones de `fase*.md`, clases a mano, estudio de octubre. Todo eso lo escribió
una IA leyendo; acá se abre **después** de correr el programa, para poner puntaje.

Marcas: **[M]** medido en esta sesión por un programa que cumple la regla · **[E]** estimación, sin medir ·
**[A]** tomado de la versión anterior sin volver a medir.

Palabras: **a mano** = lo que hizo la IA leyendo (Fable, Opus). **Etiqueta** = lo que da Fernando mirando el juego.
**Tramo** = método `$XXXX` del traductor. **Rutina** = entrada más cuerpo, como la encuentra el programa de §2.
**Vara** = resultado conocido contra el que se mide. **Estrato** = ronda del punto fijo según qué conocimiento entra.

## Resumen

1. La versión anterior no corrió ningún programa: clasificó a ojo sobre nombres y etiquetas que ya eran de la IA.
   Esta vez corrió uno: 259 líneas de Python y un perfilador de 66, sobre la fuente **sin nombres** del traductor.
2. **Programa solo, medido en Emlyn**: la tabla de entidades sale exacta (base `$935B`, 8 filas, 29 de 29 campos, y
   la pelota aparece sola como la fila "única"); 192 de 207 celdas (93 %); los accesores de la vista, 25 de 25
   lecturas y 20 de 20 escrituras; la tabla de costos del reloj, 4.807 de 4.810; las entradas de los métodos, 62 de
   62; las salidas de los bloques, 80 de 80; y el hilo de cada instrucción.
3. **Programa solo, lo que no da: las clases de a mano.** La mejor partición sin nombres junta bien el 52 % de los
   pares y encuentra el 33 %. A mano, las 14 clases están repartidas en 63 corridas del binario: el corte es por
   concepto, no por vecindad, ni por hilo, ni por datos.
4. Tampoco da nombres (0), ni decide qué es un tipo (ve 13 de los 15 valores de `Action`, sin saber que son un
   enum), ni cuerpos en Java llano (sin medir en Emlyn; en JSW lift5 lo hace, sin reloj).
5. Hay **dos clases de etiqueta**. La de nombre rebautiza lo que el programa ya encontró ("la fila 7 es la pelota").
   La estructural agrega un hecho que una técnica puede leer: identidad, misma clase, frontera en el tiempo o en la
   pantalla.
6. **Una etiqueta estructural, medida**: dos momentos ("cuadro 18614: partido", "cuadro 30000: menú") suben la
   precisión del agrupamiento por hilo de 15 a 26 % y dejan un grupo puro con la lógica del partido (38 rutinas de 6
   clases a mano, ninguna de menú).
7. **Diseño: punto fijo por estratos.** Cada hecho lleva procedencia (programa, etiqueta o modelo), cada técnica
   declara qué lee, y el resultado hereda la peor. Estrato 0: programa. Estrato 1: más etiquetas estructurales.
   Estrato 2: nombres y modelo.
8. lift ya tiene hechos con prueba, punto fijo y retractación. Le faltan procedencia, lecturas declaradas y estratos.
   De sus 115 técnicas, 54 no pueden cambiar con etiquetas y 61 sí.
9. **Otros juegos, sin tocar nada**: en Manic Miner salen las tablas de ítems y guardianes (registros de 5 y 7
   bytes); en Saboteur, 3 registros de 7 bytes y una interrupción propia.
10. **Primer experimento**: el estrato 0 de punta a punta sobre el hilo de interrupción de Emlyn (2.445
    instrucciones), con cero entrada de la IA, verificado con lockstep y puntuado después; luego lo mismo con una
    etiqueta.

## 1. Auditoría de la versión anterior

`abstracciones-tablas.md` lo genera `emlyn-tools/tablas.py`, pero ese script sólo da formato a los nombres y a las
etiquetas `@abstraccion` que la IA escribió en la fuente anotada. Todo lo que se apoyaba ahí heredaba esa procedencia.

| Afirmación anterior | De dónde salía | Veredicto | Qué la reemplaza |
|---|---|---|---|
| "Vistas sobre la memoria: sí, sale de la tabla de celdas" (§1.4) | `abstracciones-tablas.md` | **Contaminada** | Las vistas salen de los accesos `IX±d`: §3.2 [M] |
| "Qué pide cada nombre": 55 / 20 / 15 / 10 % (§1.2) | 70 tramos y 48 constantes clasificados a ojo, mirando los nombres a mano | **Contaminada**: vara y juicio son de la IA | Nombres por programa: 0. No se volvió a estimar |
| Abstracciones: contigüidad 83 %, celdas escritas 47 %, leídas 31 %, llamadas 29 % (§1.3) | Predictores medidos contra `@abstraccion` usando las celdas con nombre a mano | **Contaminada** | Particiones con rutinas y celdas del programa: §3.3 [M] |
| "474 tramos de motor, 879 de dominio" (§1.3) | Etiquetas a mano | **Contaminada** | Sin reemplazo: es un corte por concepto |
| Reloj: "sí" (§1.4) | `oop-costs.py` lee los `pc()` de la fuente anotada | Cierta, mal fundada | Rehecha desde la fuente sin nombres: §3.4 [M] |
| Bloque cerrado: "en parte" (§1.4) | La IA eligió los candidatos | Mal planteada | Un programa no elige: convierte todas las rutinas. Entradas y salidas: §3.5 [M] |
| Vida de registros: "en parte" (§1.4) | `live.py` con `jp=`, `cut=` e `isr=` que le pasó la IA | El análisis es programa; sus argumentos no | Los argumentos salen del estrato 0 [E] |
| Lockstep y bitácora de cuadros: "sí" | `Lockstep` no sabe del juego | **Limpia** | Corrió sobre 3 juegos [M] |
| Fuzz: "motor sí, estados no" | Generadores de estado escritos a mano en `OopFuzz.java` | **Limpia** | Igual |
| Columna "Programa solo" de la tabla de cobertura (§9) | Suma de las de arriba | **Contaminada** | §3, medida |
| Etiquetas necesarias, contadas por tipo (§4) | Vocabulario de los nombres a mano (`vocab.py`) | **Contaminada** | Sin número: lo mide el experimento |
| Primer experimento "la pelota, con tres celdas regaladas" (§11) | `BALL_X_LOW`, `BALL_Y`, `BALL_IMAGES` son nombres a mano | **Contaminado** | §8: cero entrada |
| "1.293 de 10.414 instrucciones nunca corrieron" (§6) | Perfil de la grabación | **Limpia** | Confirmada [M] |
| "105 de 195 inciertos sólo por eso" (§6) | Lista de inciertos de la IA | **Contaminada** | Se quita |
| lift: "43 técnicas; disparan 41 en JSW, 29 en Emlyn, 16 en Abu Simbel" (§2, §8) | No figura en la fuente ni en las hojas | **No se reproduce** | §9 [M] |
| lift aísla "147 de 207 celdas y 14 de 29 campos" (§2) | `cross.py`: salida de lift contra constantes a mano | Vale como puntaje de lift, no como techo | Con la matriz de accesos: 192 de 207 y 29 de 29 [M] |
| Otros juegos (§8) | Fuente generada de 29 juegos | **Limpia** | Se conserva en §6.3 [A] |

Los scripts de esa versión siguen en `emlyn-tools/comprension/` (`batches.py`, `consts.py`, `cross.py`, `extract*.py`,
`pcmap.py`, `sample.py`, `vocab.py`, `wtag.py`). Todos leen la fuente anotada: miden el trabajo a mano, no un programa.

## 2. Cómo se midió esta vez

| Entrada | Qué es | Por qué es limpia |
|---|---|---|
| `raw.java` | `git show 9532ffb:translator/src/annotated/java/…/Emlyn.java`: 45.566 líneas, 1.411 métodos `$XXXX`, ningún comentario salvo el encabezado | Es la salida del traductor antes de anotarla |
| `acc.txt` | Por instrucción: qué direcciones leyó y escribió, si fue una operación de pila, si corrió dentro o fuera de una interrupción y en qué tajadas de 256 cuadros; por dirección, qué valores se escribieron | La escribe `AccessProfile.java`, una subclase del juego traducido que `Lockstep` corre contra la traza de referencia. Sólo sabe el nombre de la clase |
| `m.bin` (opcional) | Memoria a mitad de la grabación (`Lockstep -DmemDump`) | Emlyn copia código después de cargar: 127 instrucciones no están en la imagen de carga. El traductor conoce esos bytes; lo correcto es que los emita él |

| Script (en `nightly/emlyn-tools/comprension/`) | Qué hace | Lee |
|---|---|---|
| `acc.sh` + `AccessProfile.java` (66 líneas) | Corre el perfil por `slot.sh`: 35 a 135 s por juego, 0 instrucciones emuladas | Clases del traductor y RZX |
| `s0.py` (259 líneas) | El estrato 0: `evidencia`, `registros`, `celdas`, `reloj`, `rutinas`, `hilos`, `despachos`, `accesos`, `vistas`, `grupos`. 3,5 s. Cada técnica declara en `LEE` qué consume | Sólo `raw.java`, `acc.txt` y `m.bin` |
| `s0.py momentos` | El único paso de estrato 1: lee `etiquetas.txt` | Lo anterior más la etiqueta |
| `vara.py` (142 líneas) | Puntaje. **Es el único que abre el trabajo a mano** (constantes de la fuente anotada y clases de `annotated-oop`); nada de lo que lee vuelve a `s0.py` | Salidas de `s0.py` y la vara |
| `lift_lee.py` (57 líneas) | Qué lee y qué emite cada técnica de lift, sacado de su fuente | `zx-lift/pipeline` |

Para repetirlo: `raw.java` en un directorio vacío, `bash acc.sh <dir>`, `python3 -I s0.py todo <dir>`,
`python3 -I vara.py todo <dir>`. Otro juego: `acc.sh <dir> <corrida> <corrida>/work <Clase> <rzx> <arranque> <traza>`.

**Lo que esto no garantiza.** Quien escribió `s0.py` ya había leído las bitácoras de Emlyn: sabía que había una tabla
con `IX±d`. Las entradas están limpias; la elección de qué buscar, no del todo. Por eso las mismas técnicas se
corrieron, sin cambiar nada, sobre Manic Miner y Saboteur, que nadie estudió acá (§6.2).

`s0.py` es una vara para medir la idea, no su lugar definitivo. Las técnicas van a la cadena de lift (§5.3): escribir
otra cadena al lado sería una segunda implementación.

## 3. Paso por paso

**(a)** lo hace un programa · **(b)** lo hace mejor con una etiqueta estructural · **(c)** necesita IA.

| Paso de la conversión | Clase | Entrada real | Medido en Emlyn, con cero trabajo previo |
|---|---|---|---|
| Aislar celdas | **a** | Operandos directos del desensamblado; bases que carga un registro de 16 bits y que la grabación toca | 192 de 207 (93 %) [M] §3.1 |
| Encontrar tablas de registros o columnas paralelas | **a** | Accesos `(IX±d)` y `(IY±d)` con las direcciones que tocaron | Base, 8 filas y 29 de 29 campos [M] §3.2 |
| Saber qué es cada fila (arquero, jugador controlado) | **b** | Lo anterior más "este sprite es un arquero" | Sin medir [E] |
| Accesores de la vista | **a** (el nombre no) | Tabla de registros: un método por campo leído o escrito | 25 de 25 lecturas, 20 de 20 escrituras [M]. Generada, no compilada |
| Agrupar rutinas en clases | **a** da *una* partición; **b** la mejora; la de a mano es **c** | Hilo, vecindad, actividad en el tiempo, celdas propias | 52 % de precisión con 33 % de cobertura [M] §3.3 |
| Reloj: tabla de costos | **a** | `pc(dir, fetches, estados)` que ya emite el traductor, y el largo de la instrucción | 4.807 de 4.810 iguales [M] §3.4 |
| Reloj: dónde cobrar | **a** | El traductor cobra en cada instrucción: exacto. Una regla puede cobrar menos veces | La regla contiene el 88 % de los puntos de a mano [M] §3.4 |
| Hilo de cada rutina | **a** | Si corrió dentro o fuera de una interrupción | 2.445 instrucciones sólo dentro, 6.641 sólo fuera, 35 en los dos [M] |
| Bloques: entradas y salidas | **a** | Saltos, llamadas y saltos indirectos vistos | Entradas 62 de 62, salidas 80 de 80 [M] §3.5 |
| "El método devuelve su salida" | **a** | Salidas que no son un retorno | 152 de 359 rutinas las tienen; 133 no tienen `RET` [M] |
| Sacar código muerto | **a** | `javac` y su "unreachable statement" | Ya se hacía con scripts sobre los errores de `javac` (`oop-disputa.md`); no quedaron en `emlyn-tools/` |
| Registros que hay que conservar | **a** | `live.py` sobre los bytes; sus `jp=` e `isr=` salen de despachos e hilos | Sin medir con argumentos derivados [E] |
| Enums y records: candidatos | **a** | Valores escritos en cada campo, por fila; destinos de cada salto indirecto | `Action` 13 de 15, ninguno de más; `Menu.Routine` 5 de 5, con 5 de más [M] §3.6 |
| Enums y records: decidir que es un tipo y nombrarlo | **c** (**b** con etiqueta) | — | — |
| Cuerpos en Java llano | **c** hoy; **a** en parte | lift5 (T2 a T8) sobre el Java del traductor | En JSW cerrado, sin reloj [A]. En Emlyn sin medir [E] |
| Verificar: lockstep y bitácora de cuadros | **a** | `Lockstep` y la traza de referencia | Corrió sobre 3 juegos [M] |
| Verificar: fuzz | motor **a**; estados **c** hoy | `OopFuzz.java`: la mayor parte son generadores por tanda [E] | Con estados sacados de la grabación sería **a** [E] |
| Nombres | **c**, o etiqueta | — | 0 |

Lo que Fernando sospechaba se confirma para los **datos**: tabla, campos, celdas, vistas y reloj salen sin etiquetas,
y ahí una etiqueta sólo cambiaría el nombre. Donde falta estructura es en el **agrupamiento**: qué rutinas forman
una clase. Ahí está la diferencia entre lo que da el programa y lo que hizo la IA.

### 3.1 Celdas

- A mano: 239 constantes = 207 direcciones + 29 campos de entidad + 3 de otro tipo.
- El programa encuentra 192 de las 207: 92 sólo por operando directo, 62 sólo por base cargada en un registro, 23 por
  las dos cosas, 13 que además son bytes de código que el programa se escribe y 2 que además son columna de la tabla.
- Las 15 que faltan: 12 la grabación nunca las toca en esa dirección (`MENU_FONT`, `BALL_IMAGES`, `HEIGHT_STEPS`: son
  tablas a las que se entra por una cuenta) y 3 se tocan sólo así.
- El programa propone además 583 direcciones sin constante a mano: 375 son bytes de código escritos (copiados o
  reescritos), 111 bases, 58 operandos directos, 39 columnas de tablas. No se sabe cuántas son ruido: la vara no las
  tiene.

### 3.2 Tablas de registros

Cada instrucción `(IX±d)` da, por las direcciones que tocó, las bases que usó (dirección − d). Dos bases que usa una
misma instrucción son filas de una misma tabla; cada `d` es un campo. La regla sirve para columnas paralelas (paso 1,
Emlyn) y para registros seguidos (paso = largo del registro, Manic Miner).

| | A mano | Programa |
|---|---|---|
| Base | `ENTITIES = $935B` | `$935B` |
| Filas | 7 jugadores + pelota | 8, de paso 1 |
| Campos | 29 | 31: los 29, más `+83` y `+91` (byte alto de dos campos de 16 bits) |
| Objeto único | La pelota es la entidad 7 | La fila 7 es la única con campos (8) que además se acceden por dirección directa |
| Campos con 16 valores o menos en las filas 0 a 6 | — | 14 de 31: candidatos a estado o tipo |
| La fila 7 usa los campos de otra manera | Sabido | En el campo −60 las filas 0 a 6 toman 2 o 3 valores y la fila 7, 115; en el −29, hasta 9 contra 32 |

Lo que **no** sale: quién es cada fila. Las 126 instrucciones que tocan sólo la fila 7 están repartidas a mano entre
`Ball` (51), `Keeper` (19), `Player` (13), `Chaser` (6), `Restart` (5), `Camera` (5), `Ai` (1) y código sin convertir
(26). Tocar la pelota no es ser la pelota: el arquero la mira.

### 3.3 Agrupar rutinas en clases

Unidad: las 359 rutinas del programa. 150 tienen instrucciones convertidas a mano, en 14 clases. Puntaje por pares:
**precisión** = de los pares que el programa junta, cuántos están juntos a mano; **cobertura** = al revés.

| Partición, sin leer un nombre | Grupos | Precisión | Cobertura |
|---|---:|---:|---:|
| Todo en un grupo (piso) | 1 | 13 % | 100 % |
| Por hilo | 3 | 15 % | 85 % |
| Vecinas en el binario, corta donde cambia el hilo | 5 | 23 % | 97 % |
| Vecinas, corta por hilo o hueco de datos de más de 16 bytes | 38 | **52 %** | **33 %** |
| Vecinas, corta por hilo, hueco o actividad | 77 | 62 % | 12 % |
| Hilo + corren en las mismas tajadas de tiempo | 77 | 42 % | 15 % |
| Lo anterior + mismas filas de la tabla | 82 | 54 % | 10 % |
| Ayudantes privados (un solo llamador) | 84 | 25 % | 9 % |
| Celdas propias (una celda con 3 rutinas o menos las junta) | 108 | 11 % | 7 % |

- Ninguna se acerca a las 14 clases: o quedan 3 grupos gruesos, o 40 a 100 pedazos.
- No es sobre todo un problema de unidades: el 75 % de las instrucciones convertidas (2.550 de 3.383) cae en una
  rutina de una sola clase a mano. El resto está en 31 rutinas que a mano quedaron repartidas entre clases. La mayor
  rutina tiene 1.850 instrucciones; la mediana, 11.
- A mano, las clases no son contiguas: en orden de dirección forman 63 corridas para 14 clases, y sólo 87 de 149
  pares de vecinas comparten clase. `Driver`, `Chaser` y `Ai` se entrelazan.
- El hilo sí separa limpio: `Ball`, `Camera`, `Screen` y `Entity` corren sólo en la interrupción; `Ai`, `Keeper`,
  `Chaser`, `Driver`, `Restart`, `Menu`, `MenuText`, `Squad` y `Competition`, sólo fuera. `Player` y `Match` están en
  los dos.

Conclusión: el programa entrega **una** partición defendible (módulos por hilo y por lugar en el binario). La de a
mano responde a conceptos del fútbol. Llegar a ella pide etiquetas estructurales (§4) o IA.

### 3.4 Reloj

- **Tabla de costos.** A mano hay 80 regiones con 4.948 instrucciones. 4.810 están traducidas y el costo del programa
  (largo × 1000 + fetches × 100 + estados T) es igual en 4.807. Las 3 distintas: `$9ACE` y `$9AD8` (un `RLCA`/`RRCA`
  que el juego se escribe; en la fuente del traductor figuran con costo 0) y `$5D20` (largo mal leído). Las 138 restantes son código que la grabación
  nunca corrió (`$6FEA`, `$CB58`, `$D2EB`): el traductor no lo emite, y a mano se resolvió con el emulador.
- **Dónde cobrar.** El traductor cobra en cada instrucción (4.810 puntos): exacto por construcción. A mano se cobra en
  2.088. Una regla mecánica —cobrar donde se toca memoria, pila o puertos, se lee R, se salta, se llega por salto o
  llamada, o el programa se escribe— da 3.329 puntos y contiene 1.829 de los de a mano (88 %). Cobrar de más no rompe
  nada; es legibilidad.
- El reloj es un tercio de las clases a mano: 3.114 de 9.488 líneas.

### 3.5 Bloques, entradas y salidas

- Entradas de método a mano (`code.enter`): 62. Todas son entradas que ve el programa: 44 destino de llamada, 18
  destino de salto.
- Salidas: en las 80 regiones, las salidas a mano están dentro de las que calcula el programa.
- Regiones a mano que son la unión exacta de rutinas del programa: 45 de 80; que empiezan en una entrada de rutina: 53.
  El resto son pedazos del planificador que la IA cortó por tandas. Un programa no necesita elegir bloques: convierte
  todas las rutinas.
- Entradas externas por región: 1 en 38 regiones, 2 en 20, 3 o más en 19, 0 en 3.

### 3.6 Enums

- **Punteros a código.** `Menu.Routine` (5 rutinas a mano) sale entera de un solo sitio de salto indirecto, el
  `JP (HL)` de la ROM en `$162C`, que tiene 10 destinos: 5 de más, de otros llamadores. Hay que separar por quién
  llama.
- **Valores.** `Entity.Action` tiene 15 constantes. En el campo −29, las filas 0 a 6 tomaron 13 valores: justo 13 de
  los 15 (el 3 y el 14 no aparecen en la grabación) y ninguno de más. La fila 7 escribió ahí 32 valores distintos:
  usa ese byte para otra cosa. Mezclando las 8 filas el dominio no se ve; separando la fila única, sí.
- Lo que falta: las 2 constantes que la grabación no ejercita salen sólo de las comparaciones del código, y decidir
  que ese campo es un tipo —entre los 14 candidatos— y nombrar sus valores es **c**.

## 4. Dos clases de etiqueta

| | De nombre | Estructural |
|---|---|---|
| Qué dice | "Este sprite es una pelota" | "Estos N sprites son enemigos de una misma clase"; "en el cuadro N hay un penal" |
| Qué cambia | El nombre de algo que el programa ya encontró (`Fila7` pasa a `Ball`) | Los hechos: aparecen tablas, grupos, estados que antes no estaban |
| Quién la lee | Sólo las técnicas de nombres | Las técnicas del estrato 0, que vuelven a correr |
| Cómo se reconoce | Se saca, y lo único que cambia son nombres | Se saca, y cambian hechos de otro tipo |

La etiqueta nunca nombra una dirección: nombra algo que se ve o se oye (un sprite en un cuadro, un rectángulo de
pantalla, un momento, un sonido) y el programa lo resuelve contra sus propios hechos.

| Etiqueta estructural | Hecho que agrega | Qué puede deducir el programa con eso |
|---|---|---|
| **Principal**: este sprite es el personaje | Qué celdas son *su* posición | Separar sus coordenadas de las de los demás; anclar la cadena tecla → movimiento |
| **Misma clase**: estos N sprites son enemigos de un tipo | N instancias con la misma forma | La tabla, su tamaño y su paso aunque no se acceda con `IX+d`; el bucle que la recorre; un campo de tipo si los gráficos difieren; despacho polimórfico si el código difiere |
| **Momento**: en el cuadro N pasa tal cosa | Una frontera en el tiempo | La fase que contiene a N (medido abajo); las rutinas exclusivas de la fase; la celda que cambió en la frontera y su valor: un estado y su constante |
| **Región**: esta parte de la pantalla es el marcador | Una frontera en el espacio | Las rutinas que dibujan ahí y las celdas que leen: el marcador aparte del mundo |
| **Sonido**: este tramo de audio es el silbato | Un intervalo de escrituras al puerto | La rutina que lo produjo y quién la dispara: un evento |
| **Papel de un valor**: esta celda cuenta vidas | Dominio y sentido | Las transiciones y los umbrales: perder, terminar |

**Medido: la etiqueta de momento.** `etiquetas.txt` con dos líneas, `momento 18614 partido` y `momento 30000 menu`
(los dos cuadros que el trabajo a mano usó para sus estados de fuzz; como etiqueta es conocimiento humano legítimo).
`s0.py momentos` extiende cada una a su fase: las tajadas donde corre casi el mismo conjunto de rutinas (67 y 117 de
280).

| Partición | Grupos | Precisión | Cobertura |
|---|---:|---:|---:|
| Por hilo (estrato 0) | 3 | 15 % | 85 % |
| Por hilo y momentos (estrato 1) | 5 | 26 % | 76 % |

El grupo "fuera de interrupción, corre en el partido" queda puro: 38 rutinas de `Player`, `Ai`, `Keeper`, `Driver`,
`Restart` y `Chaser`, ninguna de menú. Las 17 de `Match` quedan afuera, y dentro del grupo las 6 clases siguen sin
separarse: para eso haría falta "este sprite es un arquero" o "en el cuadro N hay un tiro libre".

## 5. El diseño: punto fijo por estratos

### 5.1 Reglas

1. **Todo hecho lleva procedencia**: `programa`, `etiqueta` o `modelo`. La peor es `modelo`.
2. **Toda técnica declara qué tipos de hecho lee.** Sin eso no se sabe qué puede cambiar cuando entra una etiqueta.
3. **El resultado hereda la peor procedencia de lo que leyó.** Una tabla que salió de una etiqueta es `etiqueta`,
   aunque la haya calculado un programa.
4. **Sacar una etiqueta retracta lo que heredó de ella.** Así se mide lo que aporta (§7).

### 5.2 Estratos

| Estrato | Qué entra | Qué corre | Hasta |
|---|---|---|---|
| 0 | Binario, grabación, traductor | Todas las técnicas, viendo sólo hechos `programa` | Punto fijo |
| 1 | Etiquetas estructurales | Las técnicas que las resuelven (momento → fase, sprite → fila) y **otra vez todas las del estrato 0** sobre los hechos nuevos | Punto fijo |
| 2 | Etiquetas de nombre y un modelo de lenguaje | Sólo nombres. Un nombre vuelve a estratos anteriores sólo si implica estructura y esa estructura se comprueba contra la grabación | Punto fijo |

Ejemplo del estrato 2: el modelo dice "esta celda son las vidas". Eso implica que baja de a uno, que al llegar a
cero cambia la fase y que se dibuja como dígito. Si la grabación lo confirma, entra como hecho `modelo` probado y las
técnicas de estados lo pueden leer. Si no, queda como nombre ambiguo y nadie lo lee.

Lo que sale del estrato 0 es lo que se corre sobre cualquier juego sin preguntarle nada a nadie.

### 5.3 Qué hay y qué falta en lift

El motor (`zx-method`) ya tiene: hechos tipados con prueba (`PROBADO`, `AMBIGUO`, `REFUTADO`) y evidencia, pizarra
inmutable, fases corridas a punto fijo y retractación por restricción cruzada.

| Falta | Hoy |
|---|---|
| Procedencia en `Fact` | No existe. `harness.json` ya trae conocimiento humano sin marca: filas del campo de juego, un `poke` de inmunidad en Abu Simbel |
| Lecturas declaradas en `Decl` | Sólo se ven buscando `board.ofType("…")` en la fuente |
| Estratos en el motor | Una sola pasada de fases 1 a 8 |
| Columnas paralelas `IX±d` | `ParallelColumns` es un modismo de JSW (dos columnas a un bit), no esto |
| Hilo por instrucción | No figura entre los accesores de `Capture` |

**Las técnicas de lift según lo que leen** [M], con `lift_lee.py`. Son 130 clases que implementan `Technique`; 115
están en el escenario (`GameAnalysis`). Tipos que una etiqueta podría aportar: `name`, `entity_record`, `graphic`,
`graphic_shape`, `mode_cell`, `room`, `collision`, `string`. La lista es una elección: con otra, los números cambian.

| Fase | Sólo captura | Sólo hechos de programa | Leen un tipo etiquetable | Aguas abajo de ésas |
|---:|---:|---:|---:|---:|
| 1 | 3 | | | |
| 2 | 3 | | 2 | |
| 3 | 8 | | 4 | 1 |
| 4 | 5 | 3 | | 1 |
| 5 | 4 | 2 | 5 | 1 |
| 6 | | | | 1 |
| 7 (nombres) | 10 | 3 | 8 | 8 |
| 8 (objetos) | 5 | 8 | 11 | 19 |
| **Total** | **38** | **16** | **30** | **31** |

- **54 no pueden cambiar con etiquetas**: son estrato 0 puro y corren una sola vez.
- **61 sí**: vuelven a correr en el estrato 1. Casi toda la fase 8 (30 de 43) está ahí.
- 18 técnicas leen hechos `name`, entre ellas `OopBlueprint`, `CodeSegments`, `TableExtent` y `ReferenceTyping`: en
  lift un nombre de vocabulario cerrado ya funciona como hecho estructural. Es la misma distinción de §4, sin marcar.
- De la captura leen sobre todo la traza (76 técnicas), los perfiles (10), los eventos (9) y los cuadros (7).

## 6. Qué entrega el programa solo

### 6.1 Emlyn

| Sale del estrato 0 [M] | A mano |
|---|---|
| `Registro935B`: 8 filas, 31 campos, `fm122()` … `f91()`, 31 lecturas y 27 escrituras | `Entity`, con `y()`, `xLow()`, `action()` … |
| La fila 7 como objeto único | `Ball extends Entity` |
| 211 celdas por operando directo y 205 bases, sin nombre | 207 constantes con nombre |
| 359 rutinas como métodos `r_A174()` …; 152 devuelven su salida | Métodos con nombre en 15 clases |
| Hilo de cada rutina: 37 en interrupción, 293 fuera, 2 en los dos, 27 que no corrieron | Sabido, sin escribir |
| 38 grupos por hilo y vecindad (`Grupo01` …), que aciertan el 52 % de los pares | 15 clases de dominio |
| 32 sitios de salto indirecto con sus destinos; 14 tablas de punteros a rutina | 3 enums y 1 record |
| El reloj del traductor, exacto, en cada instrucción | El reloj comprimido a mano |
| Cuerpos: el Java del traductor con registros, y accesores en lugar de `mem()` | Java llano |

De las 2.082 instrucciones que tocan memoria, el 51 % va a una celda directa y el 28 % a un campo de la tabla: ésas
pasan a ser un accesor. El 18 % va por un puntero (tablas, sprites, pantalla) y pide el análisis de tablas que lift ya
tiene. Contado por accesos en la grabación, el puntero es el 56 %.

Es decir: una estructura de datos correcta, métodos y verificación, en clases que son módulos y no conceptos, sin
nombres y con cuerpos todavía de máquina.

### 6.2 Otros juegos, con los mismos scripts y sin tocar nada [M]

| | Manic Miner | Saboteur |
|---|---|---|
| Instrucciones traducidas / que corrieron | 1.716 / 1.411 | 4.731 / 4.168 |
| Tablas de registros | `$8075`: 6 filas de 5 bytes; `$80BE`: 5 de 7; `$80DD`: 4 de 7; `$847D`: 32 de 3; `$8308`: 116 de 2 | `$A39F`: 3 filas de 7 bytes, la fila 0 con 6 campos por dirección directa; `$751B`: 24 de 2; `$E4AE`: 52 de 4 |
| Celdas directas / bases | 53 / 69 | 154 / 290 |
| Rutinas (cerradas) | 55 (36) | 190 (68) |
| Hilos | Uno solo | Interrupción propia en `$DF9B`; 5 rutinas corren en los dos |
| Saltos indirectos | 6 sitios | 38 sitios |
| Instrucciones con memoria: celda / campo / puntero | 44 / 20 / 33 % | 47 / 4 / 44 % |

En Manic Miner las tres primeras tablas son, por lo que recuerdo del desensamblado público, los ítems (5 bytes) y los
guardianes horizontales y verticales (7 bytes) de la caverna; no se contrastó contra un archivo. En Saboteur no hay
vara.

**JSW** [A]: lift5 ya produce una aproximación a objetos con sólo programa: T0 a T8 cerradas con el gate de la
grabación, 49 unidades y 2.516 líneas, filas como `Entity` con accesores `f<n>()` y `EntityVariant0..4`. Es la prueba
de que el camino existe en un juego sin interrupción propia ni lectura de R. Sus técnicas se afinaron contra SkoolKit.

### 6.3 Los 29 juegos traducidos [A]

Medido en la fuente generada; es estático: dice la forma, no cuánto pesa.

| Rasgo | Cuántos | Ejemplos | Qué implica |
|---|---:|---|---|
| Registros con base y campo chico (`IX+0..N`) | 20 | Bomb Jack, R-Type, Bruce Lee, Dizzy, Sir Fred, Zynaps | La regla de §3.2 con paso = largo del registro |
| Desplazamientos negativos o anchos | 4 | Emlyn, Saboteur, Wally, Movie | Columnas paralelas. En Saboteur la grabación mostró además registros de 7 bytes |
| Sin registros indexados | 5 | JSW, Batman, Quazatron, Skool Daze, Lords of Midnight | Estado en celdas fijas o por `HL`: acá pesa la etiqueta "misma clase" |
| Leen el registro R | 19 | Emlyn, Turbo Esprit, Wally, Sir Fred, Batman | El reloj hace falta en la mayoría |
| Interrupción propia | 14 | Emlyn, Bomb Jack, Head Over Heels, R-Type, Zynaps | Hay que saber el hilo: §3 lo mide |
| Código que se reescribe | 6 | Emlyn, Sir Fred, Monty, Movie, R-Type | El traductor ya lo resuelve |

## 7. Cómo se mide lo que aporta una etiqueta

1. Correr el estrato 0 y puntuar.
2. Agregar **una** línea a `etiquetas.txt`, correr el estrato 1 y puntuar.
3. Mirar la diferencia de datos, no el resumen: qué hechos aparecieron, cuáles cambiaron de grupo, cuáles se
   retractaron.

Si sólo cambiaron nombres, la etiqueta era de nombre. Si cambiaron hechos de otro tipo, era estructural, y la
diferencia de puntaje es lo que aporta. Sacar la línea tiene que devolver exactamente el resultado anterior.

Hoy esto existe para una técnica: `s0.py grupos` con y sin `momentos.json`. La diferencia son las dos filas de la
tabla de §4. En un juego sin vara se cuentan los hechos por procedencia: cuántos son `programa` y cuántos pasaron a
depender de cada etiqueta.

## 8. Primer experimento (redefinido)

**Qué se mide**: si el estrato 0 produce, sin nada de la IA, código de objetos que pasa el lockstep, y a qué distancia
queda del de a mano.

**Subsistema**: el hilo de interrupción de Emlyn. Lo define el programa (2.445 instrucciones en 37 rutinas [M]); a
mano corresponde a `Ball`, `Camera`, `Screen`, `Entity` y la mitad de `Player`. La grabación lo ejercita casi entero.

| Paso | Entrada | Sale |
|---|---|---|
| 1. Evidencia y hechos | `raw.java`, `acc.txt` | Lo de §6.1 (ya está) |
| 2. Generar | Hechos del estrato 0 | La vista `Registro935B`, la fila única, una clase por grupo del programa, un método por rutina. Cuerpos: el Java del traductor con accesores; las salidas devueltas; el reloj del traductor |
| 3. Verificar | Las clases generadas en lugar de esos métodos | `Lockstep` contra la traza: cuadro 71451, 0 emuladas, misma bitácora de cuadros |
| 4. Puntuar, **después** | `vara.py` | Campos y accesores; instrucción → clase por pares dentro del hilo; accesos que pasaron a accesor (el techo es el 79 % de §6.1); líneas por instrucción (a mano 1,9; traductor 4,4) |

- **Pasa** si el paso 3 da PASS con cero entrada de la IA. Lo demás son puntajes, no condiciones.
- El generador no se escribe de cero: lift5 ya tiene T2/T5 (accesos → celdas y dueños) y T7 (filas → `Entity` con
  `f<n>()`). Le faltan dos cosas: conservar el reloj y entender columnas paralelas.
- Por etapas: primero sólo la vista, después una rutina cerrada, después el hilo entero.

**Después, con una etiqueta estructural**: "este gráfico es la pelota; estos otros son jugadores" (misma clase y
única). Lo esperado [E]: se ata el código que dibuja y la tabla de imágenes (`BALL_IMAGES` es una de las 15 celdas que
el estrato 0 no vio) a la fila 7, y las filas 0 a 6 quedan como una clase aparte de la pelota. Puede pasar que para la
tabla sea sólo un nombre, porque el estrato 0 ya aísla la fila 7: eso es justo lo que mide el paso 3 de §7. Necesita
los eventos de dibujo, que hoy están en la captura de lift y no en `acc.txt`.

Si la etiqueta de sprite no rinde, la segunda candidata es de momento: "en el cuadro N se cobra un tiro libre", contra
la clase `Restart`. Advertencia: 95 de sus 181 puntos nunca corren en r4.

## 9. Lo que ya está construido

| Dónde | Qué da | Qué le falta para esto |
|---|---|---|
| Traductor | Tramos, llamadas y saltos indirectos vistos, versiones del código reescrito, manejadores de interrupción. La fuente conserva cada dirección (`pc(dir…)`, `mem(dir, pc)`) y el costo de cada instrucción | Emitir los bytes de cada instrucción (hoy se leen de una imagen) |
| `nightly/` | `Lockstep` (genérico: rzx, clases, clase, arranque), `slot.sh`, trazas de referencia de los juegos, `dz.py` | — |
| `emlyn-tools/` | V-tanda, `OopFuzz`, `live.py`, `oop-costs.py`. Los motores no saben de fútbol | Los argumentos y los estados por tanda los puso la IA |
| `emlyn-tools/comprension/` | `AccessProfile`, `s0.py`, `vara.py`, `lift_lee.py` | Es medición: las técnicas van a lift. `AccessProfile` se pisa con `EmlynProfiled` (que no da la matriz ni el hilo): tiene que quedar uno solo |
| lift, la cadena | Hechos con prueba, punto fijo, retractación, 115 técnicas en el escenario. Hojas [M]: Emlyn (captura r1) 34 técnicas con datos y 17 sin, 5.509 hechos en 5 rondas; JSW 107 y 8, 15.225 hechos; Dynamite Dan 82 y 33; Abu Simbel 36 y 15 | §5.3 |
| lift, el visor | Marcar objetos sobre la pantalla (`objetos-<juego>.json`) | Es la entrada natural de las etiquetas de sprite. Hoy ese nombre no llega a ninguna técnica [A] |
| lift, lift5 | T0 a T9 sobre el Java del traductor con gate en la grabación; cerrado para JSW hasta T8 | Reloj y columnas paralelas |
| `oozx-plugins`, KeyFlow | Sigue la tecla hasta la X del jugador | Limpio en 9 de 24 juegos [A]: mide cuánto aguanta una cadena de propagación |

## 10. Riesgos

1. **El agrupamiento es el punto flojo**, y está medido: la primera aproximación va a tener módulos, no conceptos. Si
   las etiquetas estructurales no lo levantan, esa parte queda para la IA.
2. **La grabación no corre todo**: 1.293 de 10.414 instrucciones nunca corrieron; 12 de las 15 celdas que faltan
   nunca se tocan; media clase `Restart` tampoco. Hace falta lo estático (operandos, tablas, constantes de comparación).
3. **Punteros**: el 18 % de las instrucciones con memoria en Emlyn, el 44 % en Saboteur. Es donde más puede fallar
   otro juego.
4. **Sobreajuste a Emlyn**: tablas, celdas y rutinas se probaron en dos juegos más, pero sin vara.
5. **Quien escribe las técnicas ya leyó el trabajo a mano** (§2). Toda técnica nueva se mide también en un juego que
   nadie estudió.
6. **Dos capturas** (la de lift y el perfil del Java traducido) que no coincidan donde hay bancos o código reescrito.
7. **Estados del fuzz**: partir de cuadros reales y variar sólo entre valores vistos (`acc.txt` ya los tiene por
   dirección) da menos garantía que los generadores a mano.
8. **El reloj queda**: es un tercio de las líneas. Sacarlo es otro proyecto.
9. **Etiquetar cuesta más de lo supuesto** si el programa pregunta mal: la primera hoja automática de lift dio 225
   entradas para un juego [A].

## 11. Lo que tiene que decidir Fernando

Las cinco de la versión anterior siguen abiertas; cambia lo que se sabe de cada una.

1. **¿La etiqueta entra al escenario de lift?** `NOMBRES-POR-CONFIANZA` dice "no hay nivel curado". Con procedencia
   por hecho se puede respetar al pie de la letra: el estrato 0 nunca ve una etiqueta, y todo lo que dependa de una
   queda marcado. La regla es suya.
2. **¿Vale un modelo como técnica?** Sería el estrato 2: sus hechos son `modelo` y sólo vuelven atrás si un predicado
   los comprueba contra la grabación. Si no vale, el techo es el estrato 1.
3. **¿Quién es dueño de la evidencia?** Lo medido acá salió del Java traducido (un minuto por juego, sin captura de
   lift). Las etiquetas de sprite necesitan los eventos de dibujo, que están en la captura de lift. Hoy hay dos.
4. **¿El resultado conserva el reloj?** El estrato 0 lo conserva gratis, porque es el del traductor. Comprimirlo o
   sacarlo es aparte.
5. **¿Qué juego va segundo?** Manic Miner y Saboteur ya corren el estrato 0. Uno con vara (JSW, Dynamite Dan) mide
   mejor; uno sin vara prueba lo que importa.

## Medido y no medido

| Medido [M] | No medido |
|---|---|
| Tabla, campos, fila única, celdas, vistas (texto generado), tabla de costos, puntos del reloj, entradas, salidas, hilos, despachos, particiones, valores por campo | Compilar y correr código generado: ninguna clase generada pasó por `javac` ni por el lockstep |
| Dos etiquetas de momento sobre el agrupamiento | Etiquetas de sprite, región, sonido y valor |
| El estrato 0 en Manic Miner y Saboteur | Su puntaje: no hay vara |
| Qué lee cada técnica de lift, por su fuente | Correr la cadena de lift sobre r4, o con procedencia |
| | Cuerpos en Java llano en Emlyn, `live.py` con argumentos derivados, fuzz con estados de la grabación |

Umbrales elegidos a ojo y no barridos: base con menos del 5 % de los usos no cuenta como fila; hueco de 16 bytes;
parecido de 0,9 entre rutinas y de 0,7 entre tajadas; tajadas de 256 cuadros; celda propia con 3 rutinas o menos.

## Zonas de memoria: lo que se midió (2026-12-20)

Scripts y trazas en `nightly/emlyn-tools/comprension/zonas2`, `zonas3`, `zonas4`. Varas: zonas de datos de Emlyn (por columna de la tabla de entidades, desde las constantes de la fuente anotada) y de Manic Miner (desde `mm.skool`). F = pureza/completitud combinadas; el ruido de Louvain es ±1.

| Método | Emlyn general / sueltas | MM fina / gruesa |
|---|---|---|
| lift reproducido (`MemorySegments`: firma de escritores + contigüidad) | 61 / 17 | 85 / 54 |
| Misma instrucción (direcciones de un PC, ≤64 celdas) | 71 / 13 | 40 / 2 |
| lift + no cortar el rango de una instrucción ≤64 | 72 / 17 | 85 / 54 |
| Dominador común / subárbol (versión fiel) | 33–61 | 58–82 |
| Grafo combinado (CFG, dataflow tosco, tiempo, contexto) | 50 | 77 |
| Tramo que escribe de corrido (solo escrituras directas, N≥10) | 32 / 40 | sin efecto |
| Relaciones de valor por versión (derivados, persecución, pantalla, def-use) | 73–74 / 27–32 | 74 / 35 |

Lo aprendido:
- **Recomendación para lift:** contigüidad con mismo escritor + no cortar el rango de una instrucción de ≤64 celdas. El tope depende del juego.
- **La unidad celda no alcanza.** Una celda puede ser dos variables en dos momentos del frame (`CAMERA_X_PHASE`: fase de la cámara, recalculada desde `CAMERA_X`, y fase de cada sprite en el bucle de dibujo; no se guarda ni restaura). Las versiones (celda, PC escritor) con sus lectores lo separan.
- **Temporales:** versión con ≥95 % de lecturas en el mismo cuadro. 22 celdas temporales, 28 mixtas; coincide con 6 de 10 de Fable. Quitarlas limpia pozos pero no une.
- **Pozos:** los arman la inicialización (tramos de 1–7 ejecuciones), los campos de la tabla escritos con `(IY-d)` y las temporales.
- **Relaciones de valor** reconstruyen la cámara (X_BYTE = X>>2, persecución con pasos ≤3, destino = pelota − {62,49,35,77}) pero no mejoran el agrupamiento general. Sirven para explicar y proponer uniones.
- **La vara y el programa a veces no coinciden:** la pelota es la entidad 7; aire, reloj y puntaje de MM se dibujan juntos.
- **Eventos** (`zonas4/evento.py`): dos celdas van juntas si se escriben en los mismos tramos de 2 cuadros (Jaccard ≥0,3, ≥5 coincidencias), sin inicialización (PCs de ≤10 escrituras, tramos del percentil 99) y sin celdas escritas en >5 % de los tramos (único parámetro, ajustado en Emlyn). Base + evento + derivados + def-use: Emlyn 73 / **45** en sueltas (de 19); Manic Miner sin cambio (83/32), porque su estado se escribe en cada cuadro. Aparecen solos el toque de la pelota (`BALL_OWNER`, `KICK_*`, `LAST_TOUCH_IDENTITY`, `PASS_TARGET`), el tick del reloj y el tiro de la CPU. Gol, saque y `MATCH_STATE` no: son muy pocos.
- **Tramo estático confirmado por la grabación** (`zonas4/tramo.py`): celdas escritas por dirección fija en la misma región de control, si la región corrió ≥2 veces; sin temporales ni celdas frecuentes. Base + evento + derivados + def-use + tramo: Emlyn 74 / **56** en sueltas; Manic Miner sin cambio. Aparecen los eventos raros que la co-ocurrencia no veía: el gol (`SCORE` con `HALF_MINUTES`, `BALL_OWNER`), cada transición de `MATCH_STATE`, el saque y el córner. Pero arma un grupo de 61 celdas con todo el "flujo del partido" (marcador, estado, saques, sonido, `CAMERA_LEAD`). Las indexadas arrastran columnas; el criterio de amplitud corta los eventos. No hay pesos que sirvan igual en los dos juegos (con def-use, Manic Miner baja a 74).
- **Factorización booleana con MDL** (`zonas4/factores.py`, región × celda, factores solapados): parte el grupo de 61 celdas en factores con sentido (marcador, transiciones de `MATCH_STATE`, patada, posesión, pelota afuera, cartel, texto del reloj) y una región como `startPlay` usa dos factores, como un método que colabora. Pero cubre solo 31 celdas en Emlyn y casi nada en Manic Miner, y el gol (una sola ejecución) no sale como composición. Como familia del grafo suma menos que el tramo estático. G² de Dunning sube las sueltas a 54–58 pero junta columnas (47 general). Ver `objetos-emergentes-bibliografia.md`.
- **Factorización con versiones de celda, sin filtro** (`zonas4/factores2.py`): no supera las bases como partición. Con filas = tramos de 2 cuadros, Manic Miner da objetos casi limpios (Willy, un factor por guardián horizontal, guardianes verticales, aire/reloj con música, marcador, ítems). En Emlyn, filas = regiones da un factor por región (son "métodos": cada transición de `MATCH_STATE`, el toque, la patada, la pelota afuera, el rebote) y filas = tramos mezcla todo lo que se escribe cada cuadro. El modelo de objetos de Emlyn que se armó agrupando esos factores por celda compartida se hizo a mano y con los nombres: no es resultado del programa.
- **Métodos juntados en objetos por regla, sin nombres** (`zonas4/objetos.py`: Louvain método–celda cortando puentes; anclas con colaboradores): no supera las bases. En Manic Miner salen guardianes horizontales, verticales, marcador, ítems y Willy en dos piezas. En Emlyn salen objetos por situación (gol = marcador + pelota afuera; entrada al partido; inicio de jugada) mezclados con columnas de la tabla de entidades, porque los métodos escriben todos sus campos. Falta resolver las escrituras indexadas a una entidad concreta (IX en la traza) y probar conceptos formales.
- **Escrituras indexadas resueltas a su entidad** (`zonas4/objetos2.py`; base = dirección − d de `(IX+d)`, la traza ya alcanzaba): en Emlyn sale cada jugador como objeto propio (fila `92E1+i`, paso 8) y la pelota sola, unida a destino de cámara, `MATCH_STATE` y pelota afuera; el bloque partido+IA desaparece. En Manic Miner, cada guardián por separado. La F baja porque las varas son por columna y esto agrupa por fila: hace falta una vara por entidad. `MATCH_STATE` queda como estado compartido sin dueño.
- **Vara por entidad** (`zonas4/vara_ent.py`; fila de la tabla = zona): en Emlyn el agrupamiento por entidad (objetos2, filas b, regla a) da F 57 en todo y 71 en entidades, contra 30/17 de la mejor fila anterior y 20/10 de las bases; solape en entidades 94/85. En Manic Miner los objetos aciertan sobre lo que cubren (80/84) pero cubren solo 26-34 celdas por el filtro del 5 %; lift+nocorte sigue mejor (86/54). Siguen mal: cámara y `MATCH_STATE` pegados a la pelota por los métodos del árbitro; el marcador sin objeto propio; Willy en dos piezas.
- **Sin resolver:** `CAMERA_LEAD` (necesita traza de registros en las lecturas); eventos muy raros (gol, saque), que piden otra medida (PMI con conteo exacto).
- Documento de evidencia: `wiki/plans/emlyn-comprension/camara-relaciones.md`.
