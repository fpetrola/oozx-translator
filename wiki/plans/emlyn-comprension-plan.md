# Plan de comprensión de Emlyn: que la fuente Java se pueda leer

Fecha: 2026-12-18 (segunda versión, el mismo día). Rama `sirfred-1118`, sobre `eedff40`. Sigue a `fuente-plan.md`
(parada 3: 30 de 30 fuentes enteras). Estado en `emlyn-comprension-status.md`.

Marcas: **[V]** medido o leído en el código para este plan; **[I]** inferido, sin medir.

**Qué cambió respecto de la primera versión.** Fernando descartó el sistema de archivo de símbolos: esa clase de
transformación de fuente ya la tiene en su proyecto `lift`, y más adelante la generaliza a cualquier juego, como
hizo con Jet Set Willy. Para Emlyn, ahora, se usa la capacidad de Fable de entender el código y esa comprensión se
escribe directamente en la fuente. Salen del plan: el archivo de símbolos, el paso que lo aplicaba, las
estructuras como símbolos y el estudio de objetos. Entra: una copia anotada de la fuente, editada a mano por
agentes Fable, y un documento de abstracciones candidatas para que Fernando haga la transformación a objetos con
`lift`, de forma determinista.

## 0. Objetivo y alcance

- **Objetivo:** una fuente de Emlyn que se entienda: métodos con nombre, direcciones de memoria con nombre
  (constantes), un comentario por método que diga qué hace y comentarios en las partes que lo necesiten.
- **Cómo:** agentes Fable leen la fuente subsistema por subsistema, con evidencia de la grabación y con el
  análisis previo (`deducido.json`) como pistas a confirmar, y editan la fuente directamente.
- **Solo nombres, comentarios y constantes con nombre.** Ningún cambio de lógica. Lo que no se sabe con evidencia
  se queda con su número; lo que se sabe a medias se nombra y se marca como incierto en el comentario.
- **Cada tanda se verifica:** `javac` compila y el lockstep de la fuente editada llega al cuadro 71451 con 0
  emuladas, igual que hoy.
- **Sin transformación a objetos.** Fable anota las abstracciones candidatas del juego (jugador, equipo, pelota,
  cancha, marcador, reloj, menús…) con sus métodos, sus zonas de memoria y la evidencia, en un documento del wiki.
- **Piloto primero** (teclado, siguiendo un paso hacia lo que lo consume), midiendo cuánto se nombra con
  confianza y cuánto cuesta en Fable; después se para para Fernando.
- **No se toca:** el traductor, el generador, el runtime, la fuente del catálogo `Emlyn.java`, las otras 29 fuentes.
- **Fuera de alcance:** mantener la anotación al día cuando el traductor cambie (eso es el trabajo futuro con
  `lift`; ver 2.2), sacar datos de `mem`, parámetros en lugar de registros, clases por abstracción.

## 1. Lo que se encontró para este plan

### 1.1 La fuente de Emlyn [V]

| Dato | Valor |
|---|---|
| Archivo | `translator/src/main/java/com/fpetrola/z80/minizx/emulation/Emlyn.java`, del commit `b0158fc` |
| Líneas | 45.554, `class Emlyn extends MiniZX`, sin campos propios |
| Métodos `public void $…` | 1.353 (incluye tramos rectos y entradas separadas: no son 1.353 rutinas del juego) |
| Versiones de código automodificado (`$c<n>_…`) | 8 |
| Accesos a memoria | `mem(` 1.447, `wMem(` 923, `mem16(` 122, `wMem16(` 79 |
| Puertos | `in(` 8, `out(` 4 |

Cada instrucción traducida queda en la fuente con su dirección: `pc(56, 1, 11)` antes de la instrucción y la
dirección como último argumento de cada acceso (`mem16(23672, 58)`). Eso da dos cosas: un comentario dentro de un
método se puede cruzar con el Z80 por la dirección del `pc(...)` vecino, y una dirección de memoria literal se
distingue de la dirección de la instrucción por la posición del argumento.

### 1.2 Nada depende del nombre `$XXXX` para correr [V]

Era el riesgo R1 de la primera versión. Se leyó para este plan:

| Lugar | Qué hace con los nombres | Consecuencia |
|---|---|---|
| Entrada al código traducido (`runTranslated`, `start`, `interruptTo`, `returnTo`, generados al final de `Emlyn.java`, línea 40168 en adelante) | compara la dirección como entero y llama al método directo (`if (pagedCopy(var1) == 65125) $FE65();`) | un renombre coherente en todo el archivo no cambia nada |
| `MiniZX`, `SpectrumApplication` | ninguna reflexión por nombre de método | nada |
| `PlayTranslatedGame` | `Class.forName(paquete + "." + type)`: nombre de CLASE, tomado de `translated-games.json` | la clase anotada se puede jugar agregando una entrada |
| `Lockstep.java` (`investigacion/tools/traduccion/check`) | carga la clase por nombre (`a[2]`) y la corre con `game.run(inicio)`; los nombres de método aparecen solo en diagnósticos: `-DstacksAt` filtra los cuadros de pila con `startsWith("$")` (línea 138), `watchJava` y el volcado listan nombres | el veredicto (cuadro, `STOP`, emuladas) no depende de nombres; el diagnóstico `JAVASTACK` deja de ver los métodos renombrados |
| `RecordedProgramTests:351` | cuenta cuadros Java anidados con `startsWith("$")` | corre sobre clases recién traducidas, no sobre la copia anotada |
| `GameBytecodeCreationTests.assertRunsHeadless` | `getMethod("$34463")` | solo Jet Set Willy |

Conclusión: renombrar es seguro. Los diagnósticos que filtran por `$` se usan para depurar la TRADUCCIÓN y se
corren sobre la fuente generada, que no cambia. Queda una decisión de forma del nombre (decisión B).

### 1.3 Cómo se verifica hoy la fuente [V]

- `nightly/check-all.sh:37-38`: `javac -nowarn -J-Xmx1500m -cp "$O/classes:$JARS" -d $O/src-<Clase> <Clase>.java` y
  después `lock … source` sobre ese directorio. `nightly/lock.sh <run> <dir de clases> <Clase> <rzx> <inicio hex>`
  hace un lockstep suelto. Línea de `games.txt:5`: `emlyn_r4.rzx Emlyn fe65`.
- El lockstep recibe directorio y nombre de clase: sirve tal cual para una clase con otro nombre.
- `mem`, `wMem`, `mem16`, `wMem16`, `in`, `out` y `pc` son públicos y no finales en `SpectrumApplication`: una
  subclase hecha fuera del repo los puede escuchar (`Lockstep.counting` ya hace una subclase así con cojen).
- Herramientas que ya están: `tool.sh <run> Listing` (desensamblado por rango), `tool.sh <run> Facts` (hechos de
  `StackAnalyzer` por dirección), y en Lockstep `watchWrite`, `watchJava`, `memoryAt`, `traceOut`/`traceIn`.

### 1.4 El análisis previo, como pista [V]

`/home/fernando/detodo/spectrum/oozx/analysis/emlyn/deducido.json` (de `zx-scenario`/`zx-method`, captura `r1`):
`routines` 152 (`addr`, `role`, `times`, `frames`), `ports` (quién lee el teclado y con qué bits), `screen` (quién
llega a la pantalla), `tables` y `structures` (por ejemplo `37508..37525`: 4 registros de 5 bytes), `memory` 360
zonas con tipo, `sites` 1.830, `flow` 890. Sus `names` (265) no traen dirección: no sirven como nombres.

Es de otra captura y de otra herramienta: cada dato suyo es una pista que el agente confirma en la fuente o en el
perfil de `r4` antes de usarla. **[I]** que las direcciones coinciden (mismo juego); la fase 0 lo cuenta.

### 1.5 Cerco mira las fuentes del catálogo [V]

`.cerco/sealed/baseline/file-length.ceilings` y `method-length.ceilings` tienen entradas de `Emlyn.java` (techo de
archivo 54.853; techos por método, con el nombre del método en la clave). Un archivo nuevo de 45 mil líneas dentro
de `src/main/java`, con métodos renombrados, no tiene línea de base: **[I]** `mvn verify` lo marcaría. Pesa en la
decisión de dónde vive la copia (2.2).

## 2. Decisiones de diseño

### 2.1 La edición es directa y el bytecode queda idéntico

Las tres clases de cambio permitidas no cambian el bytecode de los cuerpos:

| Cambio | Por qué no cambia el programa |
|---|---|
| Renombrar un método (declaración y todas sus llamadas) | solo cambia el nombre en la declaración y en los `invoke` |
| Comentarios | no llegan al bytecode |
| `static final int NOMBRE = 23672;` y usar `NOMBRE` donde estaba el literal | `javac` lo pliega: `mem16(FRAMES, 58)` y `mem(PLAYERS + var2, pc)` compilan igual que con el número |

De ahí sale una comprobación que cuesta segundos y cubre TODO el código, también el que la grabación no ejecuta
(el lockstep solo prueba lo que corre): compilar la copia anotada y la línea de base, sacar `javap -c -p` de las
dos, devolver cada método renombrado a su `$XXXX` (la primera línea de su comentario lo dice), tapar los índices
del pool de constantes y el nombre de la clase, y comparar. Diferencia vacía = no se tocó la lógica. El lockstep
sigue siendo obligatorio en cada tanda, como pidió Fernando; esta comparación es la red que avisa antes.

No se introducen métodos auxiliares (cambiarían el bytecode) ni se reordena, reformatea o borra nada.

### 2.2 Dónde vive la fuente anotada (decisión D)

La fuente del catálogo `Emlyn.java` la pisa cada regeneración, así que la anotación va en otro archivo.

| Opción | A favor | En contra |
|---|---|---|
| **D1 (recomendada):** `EmlynAnnotated.java` en el mismo paquete `…minizx.emulation` | se navega en el IDE junto a las demás; se juega con `PlayTranslatedGame` agregando una entrada en `translated-games.json`; ninguna regeneración escribe ese nombre | Maven la compila (más tiempo de build); cerco probablemente la marque (1.5) |
| D2: misma clase `Emlyn` en una raíz de fuentes aparte, fuera de Maven (`translator/src/annotated/java/…/Emlyn.java`) | sin costo de build ni cerco; `diff` directo contra el catálogo | no está en el classpath: para jugarla o abrirla como fuente hay que agregar la raíz a mano |

Regla de clase nueva (`CLAUDE.md`): el código iría en `Emlyn.java`; no va ahí porque ese archivo se regenera y la
anotación se perdería. La fase 0 mide cerco sobre D1; si queda en rojo, se pasa a D2 sin tocar `.cerco/sealed`.

**La copia queda atada a una versión.** Se anota sobre el `Emlyn.java` de `b0158fc` y la cabecera del archivo lo
dice. Si el traductor cambia y el catálogo se regenera, la copia anotada no se entera: sigue compilando y pasando
su lockstep, pero ya no es la misma fuente. Llevar la comprensión a una fuente nueva es el trabajo de `lift`.
Para que ese trabajo sea mecánico, cada nombre queda atado a su dirección original en la primera línea del
comentario del método y en la declaración de cada constante: el mapa dirección → nombre se saca con un `grep`.

### 2.3 Qué escribe un agente en la fuente

1. **Método:** nombre en inglés (decisión A) que diga qué hace. El renombre es un reemplazo del token exacto en
   todo el archivo (`$93CB` seguido de `(`); el nombre nuevo no puede chocar con otro ni con un miembro heredado
   de `MiniZX`/`SpectrumApplication`.
2. **Comentario del método**, encima de la declaración:
   - primera línea: dirección original (`$93CB`, o `$c0_93CB` en una versión automodificada);
   - qué hace, en una o dos frases; qué espera en registros y qué deja, cuando se sabe;
   - certeza: nada si está confirmado; `INCIERTO: <qué falta para estar seguro>` si es probable;
   - evidencia en una línea (por ejemplo "lee el puerto 0xFE, semifila 0xDF; 195.525 lecturas en `r4`");
   - `@abstraccion <Nombre>` si pertenece a una abstracción candidata (decisión G).
3. **Comentarios dentro del cuerpo:** una línea donde empieza una parte que se entiende (un bucle, una
   comparación de límites, un cálculo de dirección de pantalla). No se comenta línea por línea.
4. **Constantes de dirección:** un bloque al principio de la clase, agrupado por zona, cada una con su comentario
   (qué guarda, tamaño, quién la escribe, certeza, `@abstraccion`). El literal se reemplaza cuando es la dirección
   de un acceso (primer argumento de `mem`/`wMem`/`mem16`/`wMem16`) o cuando se carga como puntero a esa zona
   (`HL(37508)`). Base de tabla, tamaño de registro y desplazamiento de campo también pueden ser constantes
   (`mem(IX() + PLAYER_X, pc)`), marcadas como inciertas salvo que la corrida muestre que ese acceso tocó siempre
   la misma tabla. Nunca se toca el último argumento (la dirección de la instrucción) ni un `pc(...)`.
5. **Variables locales (`var3`):** opcional, solo donde vuelve claro un método; no es objetivo ni se mide.
6. **Lo que queda con número:** todo lo que no tenga evidencia. Un tramo o una entrada separada se nombra por lo
   que hace solo si se sabe, aunque su rutina madre tenga nombre. Las 8 versiones automodificadas llevan el nombre
   de la rutina base más la versión, y el comentario dice qué bytes cambian.

`CLAUDE.md` pide evitar comentarios en el código: acá los comentarios son el producto, sobre una fuente generada,
por pedido expreso de Fernando. La regla sigue valiendo para todo el resto del repo.

### 2.4 Evidencia

Un nombre entra con un hecho que se pueda señalar. Fuentes, de más dura a más blanda:

1. **La fuente misma:** qué puerto lee, qué direcciones literales toca, quién lo llama, qué hace con los valores.
2. **El perfil de la corrida de `r4`** (fase 2): veces que corrió y en qué cuadros, si escribió píxeles o
   atributos, si leyó teclado, si movió el parlante, qué direcciones leyó y escribió por puntero.
3. **Experimentos puntuales** con lo que ya hay: `watchWrite` (quién escribe una celda), `memoryAt`, `Listing`
   (el Z80 de una rutina dudosa), `Facts`.
4. **Estudio previo desde el Z80** (pistas a confirmar con la grabación r4):
   `investigacion/reports/emlyn-hughes-ingenieria-inversa.md` (2026-10-05, captura r3; mapa de memoria, control,
   pelota, IA en §8, tabla de variables del partido en §13), y en `zx-lift` el `emlyn.skool`/`emlyn.ctl`
   (140 rutinas con función), `doc/emlyn-modelo.json` y `doc/resultados/juegos/emlyn-hallazgos.md`.
5. **`deducido.json`:** pista. Sirve para saber dónde mirar; no alcanza sola para marcar algo como confirmado.
5. **Conocimiento del juego** ("hay dos equipos, una pelota, un marcador"): hipótesis para buscar. El nombre
   entra cuando la fuente o el perfil lo muestran (una celda que sube de a uno cuando hay gol en la grabación).

### 2.5 Modelos y forma de trabajo

- **Lectura y edición del juego: agentes Fable**, uno por subsistema. Es una excepción a la escalera de
  `CLAUDE.md` (no delegar al nivel del modelo activo), pedida por Fernando: la lectura de miles de líneas queda
  fuera del contexto principal. Ubicar, contar, armar índices y legajos: haiku. Tareas mecánicas con
  especificación exacta: sonnet.
- **Ningún agente lee el archivo entero.** Trabaja con un legajo: la lista de métodos del subsistema con su rango
  de líneas, sus filas del perfil y las pistas de `deducido.json` de esas direcciones. Lee cada método por rango.
  El índice de líneas se rehace después de cada tanda (los comentarios corren las líneas).
- **Un solo agente edita a la vez.** Todos escriben el mismo archivo y un renombre toca llamadas de otros
  subsistemas. Paralelizar la lectura (agentes que proponen, uno que aplica) se decide en la parada 1 con el
  tiempo medido.
- **Gasto:** de cada agente se anota tokens y tiempo, de su reporte de uso.

## 3. Límites que se declaran de entrada

1. **Lo que la grabación no ejecuta no tiene evidencia de corrida.** Queda con número salvo evidencia estática
   clara. La fase 2 dice cuántos métodos son.
2. **Los 1.353 métodos no son rutinas del juego:** muchos son tramos y entradas separadas, y los métodos grandes
   están partidos en piezas con banderas `entry` y arreglos `shared`. Eso se comenta, no se arregla.
3. **Los registros siguen siendo registros.** `A()`, `HL()` no se convierten en parámetros.
4. **La copia anotada envejece** cuando cambia el traductor (2.2).
5. **Un nombre es una lectura, no una prueba.** El lockstep y la comparación de bytecode prueban que el programa
   no cambió; no prueban que el nombre sea cierto. Por eso la evidencia citada, la marca `INCIERTO` y la revisión
   por muestra.

## 4. Fases

Las ejecuta Dodo. Cada tanda termina con un commit propio y dice el neto de líneas (va a ser positivo: son
comentarios) y qué reusó. Las herramientas de verificación y de perfil viven en
`~/detodo/spectrum/investigacion/tools/traduccion/nightly`, como las demás: no entran al repo.

**Verificación de tanda (V-tanda)**, la misma en toda tanda que cambie la copia anotada:

1. `javac` de la copia anotada, sin errores (misma línea que `check-all.sh:37`).
2. Comparación de bytecode contra la línea de base (2.1): diferencia vacía.
3. Lockstep de la copia compilada (`lock.sh`, `emlyn_r4.rzx`, inicio `fe65`): último cuadro 71451, `EMULATED 0`.
4. `git diff --stat`: solo la copia anotada y los documentos del wiki. `Emlyn.java` del catálogo, sin cambios.

Si un número se mueve, se compara el artefacto con el anterior (el `javap` o el log), no el resumen. Una tanda
que no pasa V-tanda no se commitea: se deshace la edición que la rompió, no se "arregla" la lógica.

### Fase 0 — Línea de base y reconocimiento (sin cambios en el repo)

- **Objetivo:** fijar los números de partida y confirmar lo que este plan infiere.
- **Tareas:**
  1. Lockstep de la fuente del catálogo tal como está: cuadro, emuladas, tiempo de `javac` y de lockstep. Guardar
     log y clases como línea de base.
  2. Cerco sobre D1: copiar `Emlyn.java` a `EmlynAnnotated.java` en un árbol de prueba y correr el chequeo del
     módulo `translator`; contar hallazgos nuevos. (El chequeo escribe solo bajo `.cerco/sealed`: esos archivos no
     se commitean ni se revierten, y se avisa.)
  3. `deducido.json` contra la fuente: de sus 152 `routines`, cuántas direcciones existen como método; de sus
     lectoras de teclado, si coinciden con los 8 `in(`. Conteo y tres ejemplos.
  4. Inventario estático (haiku): índice método → rango de líneas, grafo de llamadas, direcciones literales por
     método, métodos con `in(`/`out(`, cuántos métodos son pieza o tramo.
  5. Mirar si ya hay con qué sacar una imagen de la pantalla en un cuadro dado (`ZXScreenComponent`, Lockstep):
     una captura del menú o del partido le sirve al agente para saber qué dibuja una rutina.
- **Archivos:** `wiki/plans/emlyn-comprension/fase0.md` y artefactos en `nightly/runs/`.
- **Verificación:** los números de 1 coinciden con lo declarado (71451, 0).
- **Sigue sin parar** a la fase 1, salvo que algo contradiga una decisión ya tomada (cerco en rojo con D1 elegida,
  direcciones de `deducido.json` que no coinciden): en ese caso, consulta corta a Fernando.

### Fase 1 — La copia anotable y su verificación

- **Objetivo:** la copia en su lugar, sin anotar, y V-tanda funcionando.
- **Tareas:**
  1. Crear la copia (D1 o D2): idéntica al catálogo salvo el nombre de clase y una cabecera que dice de qué commit
     sale y cuáles son las convenciones de 2.3. Primer commit = copia pura, para que todo `diff` posterior muestre
     solo anotación.
  2. El guion de V-tanda en `nightly` (compilar, comparar bytecode, lockstep, resumen en una línea).
  3. Con D1: entrada en `translator/translated-games.json` para jugar la copia anotada (opcional).
- **Pruebas del guion (primero):**
  - copia sin cambios: pasa;
  - tres ediciones de prueba (un método renombrado, una constante, un comentario dentro de un cuerpo): pasa;
  - una edición de lógica a propósito (cambiar un literal de un acceso): la comparación de bytecode FALLA y nombra
    el método. Se deshace.
- **Verificación:** V-tanda sobre la copia pura; `mvn -o -q test-compile` en verde con D1.
- **Riesgos:** nombre de método que choca con uno heredado (lo detecta `javac` o cambia un `invoke`: lo detecta la
  comparación); tiempo de `javac` de 45 mil líneas dentro del build (se mide; si molesta, D2).

### Fase 2 — El perfil de la grabación

- **Objetivo:** un artefacto de la corrida de `r4` que diga, por método: veces que corrió, primer y último
  cuadro, direcciones leídas y escritas (por rangos), puertos, quién lo llamó. Y por dirección: quién la lee,
  quién la escribe, cuántos valores distintos tomó.
- **Cómo:** herramienta en `nightly`, una subclase que escucha `pc`/`mem`/`wMem`/`in`/`out` (1.3) y agrega
  durante la corrida; el método en curso sale de la dirección del `pc(...)` con el índice de la fase 0. Antes de
  escribirla, mirar si `Facts` o las trazas de Lockstep ya dan una parte. Nada en el repo.
- **Clasificación automática, sin modelo:** escribe píxeles (`0x4000–0x57FF`), escribe atributos
  (`0x5800–0x5AFF`), lee teclado (puerto `0xFE` y qué semifilas), hace sonido (`out` a `0xFE` moviendo el bit 4),
  cambia el borde, nunca corrió.
- **Verificación:** la corrida perfilada llega al mismo cuadro con las mismas emuladas; los 8 `in(` y 4 `out(`
  aparecen en el perfil; cruce con `deducido.json`: cuántas de sus rutinas y tablas coinciden.
- **Entregable:** `wiki/plans/emlyn-comprension/fase2.md`: métodos que corrieron y que no, métodos por clase
  automática, direcciones con un solo escritor. Y un primer reparto de métodos por subsistema, por alcance en el
  grafo de llamadas desde las raíces de cada clase automática.
- **Riesgos:** 71.451 cuadros: agregar en la corrida, no guardar traza cruda; si el tiempo se multiplica,
  perfilar por tramos de cuadros.

### Fase 3 — PILOTO: teclado y un paso más (→ parada 1)

- **Por qué teclado:** tiene la evidencia más dura (lecturas del puerto `0xFE`; la grabación dice qué tecla hubo
  en cada cuadro), es chico (8 `in(`) y es la raíz de la cadena hacia jugador y pelota. Para no medir solo el
  caso fácil se sigue UN paso: las celdas que el teclado escribe y las rutinas que las leen.
- **Procedimiento:**
  1. Legajo (haiku): métodos del subsistema desde el perfil y el grafo de llamadas, con rangos de línea, filas
     del perfil y pistas de `deducido.json`.
  2. Un agente Fable lee, decide y edita la copia según 2.3, y corre la comparación de bytecode después de cada
     grupo de ediciones. Devuelve: lista de métodos y constantes nombrados con certeza y evidencia, lo que dejó
     sin nombre y por qué, las abstracciones que vio, su gasto.
  3. Revisión en la sesión principal: de una muestra (todos los confirmados si son pocos), el hecho citado existe
     en el perfil o en la fuente. Lo que no se sostiene pasa a `INCIERTO` o vuelve a su número.
  4. V-tanda y commit.
  5. Primera versión del documento de abstracciones (fase 5) con lo que el piloto vio: entrada del jugador
     (teclas, dirección, disparo) y lo que la consume.
- **Lo que se mide (tabla en `wiki/plans/emlyn-comprension/piloto.md`):**

  | Medida | |
  |---|---|
  | Métodos del subsistema: confirmados / inciertos / sin nombre | |
  | Constantes de dirección: confirmadas / inciertas; accesos que pasaron de número a nombre | |
  | Nombres bajados o quitados en la revisión | |
  | Tokens y tiempo: legajo, agente Fable, revisión, V-tanda | |
  | Tokens por método nombrado y proyección a los métodos que corrieron en la grabación | |

- **Parada 1 (obligatoria):** Fernando lee los métodos del piloto antes y después, la tabla y la proyección de
  costo, y decide si se escala, en qué orden, con qué tope de gasto, y si el formato de comentario y de etiqueta
  le sirve para `lift`.
- **Riesgos:** el teclado es el caso favorable y la proyección puede salir optimista (por eso el paso extra y los
  nombres bajados en revisión); nombres verosímiles sin prueba (los frena la revisión del hecho citado).

### Fase 4 — Escalar por subsistema (→ parada 2)

- **Objetivo:** repetir el procedimiento del piloto, un subsistema por tanda, cada una con V-tanda y commit.
- **Orden propuesto** (de evidencia más dura a más blanda; se ajusta en la parada 1):
  4a pantalla y dibujo de sprites · 4b sonido · 4c pelota · 4d jugadores y equipos · 4e estado del partido
  (marcador, reloj, tiempos) · 4f menús y opciones · 4g el resto (interrupción, arranque, utilidades) ·
  4h la inteligencia del equipo de la computadora (sección propia abajo; va última a propósito).
- **Rutinas compartidas:** se nombran una vez, en la primera tanda que las prueba; una tanda posterior puede
  corregir un nombre anterior si trae mejor evidencia, y lo dice en su reporte.
- **Cada tanda actualiza el documento de abstracciones** con lo que encontró.
- **Control de gasto:** después de 4b se compara el gasto real con la proyección del piloto; si se desvía más de
  lo acordado en la parada 1, se para.
- **Riesgos:** el final de la lista tendrá poca evidencia y muchos números: es el resultado honesto, no un fallo.

#### 4h — La inteligencia del equipo de la computadora

Fernando espera que sea la parte más difícil de entender: cómo juega el equipo que maneja la computadora
(decisiones, persecución de la pelota, pases y tiros). Es el riesgo principal del plan (R0).

- **Por qué va última:** necesita que ya tengan nombre la entrada del jugador (piloto), la pelota (4c), los
  jugadores y equipos (4d) y el estado del partido (4e). Con eso nombrado, lo que queda sin explicar entre "estado
  del partido" y "movimiento de un jugador" es la IA.
- **Por qué es difícil:** no tiene una señal dura como un puerto o la pantalla; es lógica de comparaciones sobre
  posiciones, con tablas y probablemente azar; y lo que se ve en la grabación es una sola partida.
- **Evidencia extra, antes de que el agente lea:**
  1. **Quién mueve a los jugadores de la computadora.** Con las celdas de posición de 4d: escritores de los
     registros del equipo rival contra escritores del equipo del usuario. Las rutinas que escriben solo al rival, o
     que llegan al mismo código de movimiento sin pasar por la lectura de teclado, son la raíz. Se sigue el grafo
     de llamadas hacia arriba desde ahí.
  2. **El punto de bifurcación humano/computadora:** la rutina de movimiento recibe una "orden" (dirección,
     disparo) que para el usuario sale del teclado (piloto). Encontrar quién produce esa misma orden para los
     otros jugadores.
  3. **Comparar cuadros.** Elegir en la grabación tramos donde el equipo de la computadora actúa de formas
     distintas (persigue la pelota, tiene la pelota, pasa, tira al arco, saca, la pelota está lejos) y tramos
     donde no actúa (menú, pelota parada). Del perfil por tramos: qué métodos corren en unos y no en otros, y qué
     ramas. Con capturas de pantalla de esos cuadros si la fase 0 encontró cómo sacarlas.
  4. **Valores de decisión:** para las celdas que esas rutinas leen antes de decidir, la serie de valores por
     cuadro en esos tramos (posición de la pelota, del jugador, quién la tiene), con `memoryAt`/`watchWrite`.
  5. **Azar:** ubicar el generador de números al azar (lectura de `R`, de `FRAMES` en 23672, o una semilla propia)
     y quién lo consulta.
- **Qué se escribe:** además de nombres y comentarios, una descripción en prosa de las reglas de decisión en el
  documento de abstracciones (qué mira, qué compara, qué elige), cada regla con su certeza. Las ramas que la
  grabación no ejecutó se describen solo por lectura de la fuente y quedan `INCIERTO`.
- **Revisión más fuerte:** en la sesión principal se revisan todas las reglas confirmadas, no una muestra.
- **Tope propio de gasto**, acordado en la parada 1; si se alcanza sin una raíz clara, se para y se le muestra a
  Fernando lo que hay.
- **Resultado honesto posible:** rutinas ubicadas y nombradas ("decide la orden del jugador de la computadora")
  con reglas internas solo en parte entendidas.

### Fase 5 — Abstracciones candidatas y cierre (→ parada 2)

- **Objetivo:** el documento que Fernando usa después con `lift`, consolidado, y el conteo final.
- **Archivo:** `wiki/emlyn-abstracciones.md` (nace en el piloto, crece en cada tanda, se consolida acá).
- **Por cada abstracción candidata** (jugador, equipo, pelota, cancha, marcador, reloj, menú, entrada, sonido, y
  las que aparezcan):

  | Sección | Contenido |
  |---|---|
  | Qué es | una frase, y certeza |
  | Métodos | dirección original, nombre en la copia anotada, papel (crea, mueve, dibuja, consulta), certeza |
  | Memoria | rango, tamaño de registro, cantidad de registros, campos con desplazamiento y significado, certeza |
  | Evidencia | hechos de la fuente y del perfil que la sostienen |
  | Relaciones | con qué otras abstracciones se toca (un equipo tiene N jugadores; el jugador más cercano a la pelota) |
  | Lo que no encaja | métodos que tocan varias abstracciones, memoria compartida por puntero, código automodificado |
  | Preguntas abiertas | lo que haría falta para confirmar |

  Las tablas de métodos y de memoria llevan columnas fijas, para que se puedan leer con una herramienta.
- **Etiqueta en la fuente:** `@abstraccion <Nombre>` en el comentario de cada método y constante (decisión G);
  al cierre se comprueba que la lista del documento y las etiquetas de la fuente coinciden (conteo por nombre).
- **Conteo final:** de los 1.353 métodos y de las direcciones literales, cuántos quedaron con nombre confirmado,
  incierto y con número; cuántos pertenecen a alguna abstracción; gasto total.
- **No se hace:** clases, campos, ni mover un solo método. El documento describe; la transformación es de `lift`.
- **Parada 2:** Fernando lee la fuente anotada y el documento, y decide qué sigue.

## 5. Riesgos generales

| # | Riesgo | Qué se hace |
|---|---|---|
| R0 | **Principal:** la IA del equipo de la computadora no se llega a entender (sin señal dura, una sola partida grabada, ramas sin ejecutar) | Subsistema propio y último (4h), evidencia extra por comparación de cuadros y por escritores de los jugadores rivales, revisión completa, tope propio, y se declara lo que quede a medias |
| R1 | Una edición cambia la lógica sin querer (un literal mal reemplazado, una línea borrada) | Comparación de bytecode en cada grupo de ediciones; lockstep en cada tanda; la fase 1 prueba que la comparación falla cuando debe |
| R2 | Nombres verosímiles sin prueba | Evidencia citada en el comentario, marca `INCIERTO`, revisión por muestra, medida de nombres bajados |
| R3 | El costo de Fable no escala | Se mide en el piloto; tope acordado en la parada 1; control después de 4b |
| R4 | La grabación cubre poco del juego | La fase 2 lo cuenta; lo no ejecutado queda con número |
| R5 | El catálogo se regenera y la copia anotada queda atrás | Declarado (2.2); cabecera con el commit de origen; cada nombre atado a su dirección para que `lift` lo traslade |
| R6 | `deducido.json` es de otra captura y otra herramienta | Solo pista; se confirma contra la fuente o el perfil de `r4` |
| R7 | Cerco marca la copia anotada | Se mide en la fase 0; alternativa D2 ya descripta; `.cerco/sealed` no se toca |
| R8 | Dos agentes editan el mismo archivo | Un solo agente edita a la vez |
| R9 | Diagnósticos del lockstep que filtran por `$` no ven métodos renombrados | Son para depurar la traducción y se corren sobre la fuente generada; la forma de nombre de la decisión B los puede conservar |

## 6. Decisiones de Fernando (al revisar el plan)

| # | Decisión | Opciones | Recomendación |
|---|---|---|---|
| A | Idioma | nombres en inglés o castellano; comentarios en inglés o castellano | nombres en inglés (como el resto del código); comentarios en el idioma que elija |
| B | Forma del nombre de método | `readKeyboard` / `readKeyboard_93CB` / `$93CB_readKeyboard` | `readKeyboard`, con la dirección en la primera línea del comentario. Con sufijo si quiere ver la dirección en cada llamada; con prefijo `$` si quiere que los diagnósticos del lockstep sigan viendo los métodos |
| C | Subsistema del piloto | teclado / pelota | teclado, siguiendo un paso hacia lo que lo consume |
| D | Dónde vive la copia | D1 `EmlynAnnotated.java` en el mismo paquete / D2 raíz aparte fuera de Maven | D1 si cerco no la marca; si la marca, D2 |
| E | Se nombran los inciertos | sí, marcados `INCIERTO` / solo confirmados | sí, marcados: un nombre probable ayuda más que un número |
| F | `deducido.json` | pista a confirmar / ignorarlo | pista, si la fase 0 confirma que sus direcciones coinciden |
| G | Etiqueta `@abstraccion` en la fuente | sí / solo en el documento | sí: cuesta una línea y deja el vínculo en el lugar donde `lift` va a mirar |
| H | Variables locales | renombrar donde aclare / no tocar | donde aclare, sin que sea objetivo; el piloto dice si vale la pena |

## 7. Paradas

| Parada | Después de | Qué decide Fernando |
|---|---|---|
| 1 | Fase 3 (piloto) | Escalar o no, orden de subsistemas, tope de gasto (general y el propio de 4h), formato de comentarios y etiquetas |
| 2 | Fases 4 y 5 | Qué sigue (traslado con `lift`, otro juego, cierre) |
