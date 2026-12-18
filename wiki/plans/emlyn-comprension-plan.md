# Plan de comprensión de Emlyn: que la fuente Java se pueda leer

Fecha: 2026-12-18. Rama `sirfred-1118`, sobre `5204623`. Sigue a `fuente-plan.md` (parada 3: 30 de 30 fuentes
enteras). Estado en `emlyn-comprension-status.md`.

Marcas: **[V]** medido o leído en el código para este plan; **[I]** inferido, sin medir.

## 0. Objetivo y alcance

- **Objetivo:** que `translator/src/main/java/com/fpetrola/z80/minizx/emulation/Emlyn.java` se entienda: métodos con
  nombre, zonas de memoria con nombre, un comentario por método y por zona que diga qué hace, después tablas con
  forma (registros y campos) y, al final, medir hasta dónde llega una expresión con objetos.
- **Cómo:** los nombres y comentarios son DATOS (un archivo de símbolos por juego) que se aplican solos después de
  descompilar. La fuente generada no se edita a mano nunca; una retraducción los conserva.
- **Regla de evidencia:** un nombre entra solo si tiene evidencia anotada (de una corrida de la grabación o de la
  fuente). Lo que no la tiene se queda con su número. No se inventa.
- **Regla de verificación:** cada paso que cambia la fuente termina con la fuente compilada llegando por lockstep al
  mismo cuadro (71451) con las mismas emuladas (0).
- **No se toca:** el bytecode que corre, el generador, la forma de los métodos (saltos directos, piezas, banderas
  `entry`). Este plan solo cambia lo que ve quien lee la fuente.
- **Fuera de alcance:** los otros 29 juegos (el mecanismo les queda disponible, sus fuentes no cambian), comentarios
  dentro del cuerpo de un método (ver 3.4) y mover datos fuera de `mem` (ver fase 6).

## 1. Lo que se encontró para este plan

### 1.1 La fuente de Emlyn [V]

| Dato | Valor |
|---|---|
| Líneas | 45.554, `class Emlyn extends MiniZX`, sin campos propios |
| Métodos `public void $…` | 1.353 (incluye tramos rectos y entradas separadas: no son 1.353 rutinas del juego) |
| Versiones de código automodificado (`$c<n>_…`) | 8 |
| Accesos a memoria | `mem(` 1.447, `wMem(` 923, `mem16(` 122, `wMem16(` 79 |
| Puertos | `in(` 8, `out(` 4 |

### 1.2 No hay formato de símbolos en el repo [V]

No existe ningún `.sym`, `.ctl`, `.skool`, `symbols*.json` ni clase `Symbol`/`Label`/`Names`. Lo que hay y se
reusa:

- **Dónde nacen los nombres de método:** `RoutineBytecodeGenerator.createLabelName` (`bytecode/…/generators/RoutineBytecodeGenerator.java:107`):
  `"$" + spaceOf(label) + formatAddress(originalAddress(label))`. El prefijo `c0_` es el "espacio" de la versión de código.
- **Dónde se nombran `entry` y `shared`:** `SingleEntryLoops.named` (`bytecode/…/SingleEntryLoops.java:201`), sobre la
  clase que ve el decompilador (`Decompiler.addClass`, `bytecode/…/Decompiler.java:76`).
- **El único paso de texto sobre la fuente:** `RemoteZ80Translator.improveSource`, llamado desde
  `GameBytecodeCreationTests.writeTranslation` (`:308`). Fernflower no emite comentarios, así que un comentario solo
  puede entrar por un paso de texto: este es el lugar que ya existe.
- **`nightly/Listing.java`:** imprime desensamblado por rango (`ADDR<TAB>BYTES<TAB>INSTRUCCION`). No guarda nombres;
  sirve para mirar el Z80 de una rutina dudosa y es el candidato a mostrar el listado con nombres.

### 1.3 Ya hay un análisis previo de Emlyn, fuera del repo [V]

`/home/fernando/detodo/spectrum/oozx/analysis/emlyn/deducido.json` (8,9 MB, 2026-09-10, de `zx-scenario`/`zx-method`,
captura `r1`). Trae evidencia del tipo que este plan necesita:

- `routines` (152): `{addr, role, times, frames, silhouette}`.
- `ports`: qué rutinas leen el teclado (por ejemplo 32756 con 195.525 lecturas, 43321) y con qué bits.
- `screen`: grafo de quién llega a la pantalla y rangos de datos gráficos.
- `tables` (59 tablas, con `lo`, `hi`, `stride`, `readers`) y `structures` (por ejemplo `37508..37525`: 4 registros de 5 bytes).
- `memory` (360 zonas con tipo) y `names` (265, pero SIN dirección y con sufijos que no son direcciones: no sirven como símbolos).

Es de otra captura (`r1`, no `emlyn_r4.rzx`) y de otra herramienta: se toma como evidencia candidata, a confirmar
contra la corrida de `r4` en la fase 2. **[I]** que las direcciones coinciden (mismo juego); la fase 0 lo comprueba.

### 1.4 Herramientas de corrida [V]

- `nightly/prepare.sh <run>`, `nightly/game.sh <run> emlyn` (línea de `games.txt:5`: `emlyn_r4.rzx Emlyn fe65`),
  resumen `nombre | bytecode | last frame N | STOP … | EMULATED …`.
- Lockstep de la FUENTE: `nightly/check-all.sh:37-38` (`javac` de `work/target/Emlyn.java` y `lock … source`).
- `tools/traduccion/check/Lockstep.java`: propiedades `watchWrite`, `watchJava`, `memoryAt`, `traceOut`/`traceIn`.
- Regenerar: `GameBytecodeCreationTests.testTranslateEmlynToJava` (`:263`), unos 2 minutos.
- Escuchas de memoria ya existentes: `MemorySpy` (`blocks/…/spy/MemorySpy.java`), `EmulatedMiniZX.listening`,
  `StackAnalyzer`. Ninguna escribe un perfil por rutina a un archivo: eso falta (fase 2).
- `nightly/Facts.java` existe y no se leyó: la fase 0 mira si ya saca hechos de una corrida.

## 2. Decisiones de diseño

### 2.1 Tomadas en este plan (se pueden revertir en la parada 0)

1. **Un solo mecanismo, de texto, después de descompilar.** Renombrar en el bytecode alcanzaría para los métodos
   pero no para los comentarios; dos mecanismos serían dos dueños de "aplicar símbolos". El texto alcanza para todo:
   los nombres `$93CB` son tokens únicos (reemplazo exacto de token, sin análisis), el comentario va sobre la línea
   `public void <nombre>()`, y una dirección se nombra solo cuando es el literal entero de un argumento de
   `mem`/`wMem`/`mem16`/`wMem16`.
2. **El bytecode que corre no cambia.** Los nombres viven solo en la fuente. Consecuencia: la clase de bytecode y la
   fuente dejan de tener los mismos nombres de método. La fase 0 comprueba que nada dependa de eso (riesgo R1).
3. **El archivo de símbolos es el dueño único de los nombres.** Formato JSON (el repo ya trabaja con JSON y `jq`),
   un archivo por juego. Campos por entrada:

   | Campo | Contenido |
   |---|---|
   | `address` | dirección (y `space` cuando es una versión de código: `c0`…) |
   | `kind` | `routine`, `cell`, `zone`, `table`, `port` |
   | `size` | bytes, para `zone` y `table` (y `stride`, `fields` desde la fase 6) |
   | `name` | identificador Java válido; vacío = se queda con el número |
   | `comment` | una o dos frases: qué hace o qué guarda |
   | `evidence` | lista de hechos comprobables: corrida, cuadros, conteos, quién lee y escribe |
   | `certainty` | `confirmado` (hecho de corrida que lo prueba), `probable` (encaja, sin prueba directa) |

   Solo `confirmado` y `probable` se aplican; `probable` se marca en el comentario. Sin evidencia no hay entrada.
4. **La dirección no se pierde:** el comentario de cada método empieza con su dirección original (`$93CB`), así el
   listado Z80, los logs del lockstep y la fuente se siguen cruzando.
5. **Reversibilidad como prueba:** aplicar un archivo vacío deja la fuente byte a byte igual, y deshacer nombres y
   comentarios de la fuente nombrada devuelve la línea de base. Esa comparación prueba que un renombre no tocó nada
   más, y cuesta segundos; el lockstep queda como segunda prueba.
6. **El análisis nunca lee `Emlyn.java` entero.** Cada subsistema se analiza sobre un legajo: los métodos de ese
   subsistema recortados de la fuente, sus filas del perfil de la corrida y el Z80 de `Listing` donde haga falta.
7. **Modelos:** el análisis del juego lo hacen agentes Fable (pedido de Fernando), uno por subsistema, para que la
   lectura quede fuera del contexto principal. Ubicar, contar y recortar legajos: haiku. Aplicar una especificación
   mecánica: sonnet. Se anota el gasto de cada agente (tokens, tiempo) de su reporte de uso.

### 2.2 Decisiones que toma Fernando (antes de la fase 1)

| # | Decisión | Opciones | Recomendación |
|---|---|---|---|
| A | Idioma de los nombres | inglés / castellano | inglés: el código del repo y `deducido.json` están en inglés; comentarios en el idioma que elija |
| B | Forma del nombre de método | `readKeyboard` / `readKeyboard_93CB` | sin sufijo, con la dirección en el comentario; con sufijo solo si la fase 0 encuentra que algo necesita la dirección en el nombre |
| C | Subsistema del piloto | teclado / pelota | teclado (ver fase 3) |
| D | Dónde vive el archivo | junto al catálogo / en recursos del traductor | lo propone la fase 0 al ver quién lo lee; un solo lugar |
| E | Se aplican los `probable` | sí, marcados / solo `confirmado` | sí, marcados: un nombre probable ayuda más que un número, y la marca avisa |
| F | Uso de `deducido.json` | como evidencia candidata / ignorarlo | usarlo si la fase 0 confirma que sus direcciones coinciden con `r4` |

## 3. Límites que se declaran de entrada

1. **Lo que la grabación no ejecuta no tiene evidencia de corrida.** Esas rutinas se quedan con número, salvo
   evidencia estática clara (quién las llama). La fase 2 dice cuántas son.
2. **Los 1.353 métodos no son rutinas del juego:** muchos son tramos y entradas separadas. Un tramo se nombra por
   lo que hace solo si se sabe; si no, queda con número aunque su rutina madre tenga nombre.
3. **Las 8 versiones automodificadas** se nombran por la rutina base y la versión; el comentario dice qué bytes
   cambian. No se unifican.
4. **Comentarios dentro de un método: no.** La fuente no conserva de qué dirección viene cada línea (las piezas
   pierden los números de línea), así que un comentario interno no tiene ancla estable entre retraducciones. Solo
   método y zona. Si hiciera falta, es trabajo del generador y otro plan.
5. **Los registros siguen siendo registros.** `A()`, `HL()` y las variables `var3` no se nombran en este plan.

## 4. Fases

Cada fase la ejecuta Dodo con el ciclo de siempre (implementar con prueba primero, revisar, commitear), y al
terminar dice el neto de líneas y qué reusó. Antes de crear cualquier clase o archivo: una línea diciendo en qué
clase existente iría y por qué no va ahí.

**Verificación común (V-común)**, la misma en toda fase que cambie la fuente:

1. Regenerar con `testTranslateEmlynToJava`; `javac` de la fuente sin errores.
2. Lockstep de la fuente (`check-all.sh:37-38`): último cuadro 71451, `EMULATED 0`.
3. Ida y vuelta: deshacer símbolos = línea de base, byte a byte.
4. Las otras fuentes del catálogo: `git diff --stat` vacío fuera de `Emlyn.java`.
5. `dev.sh battery` en verde.

Si un número se mueve, se compara el artefacto con el anterior (no el resumen).

### Fase 0 — Línea de base y reconocimiento (sin código en el repo)

- **Objetivo:** fijar los números de partida y cerrar las incógnitas que condicionan el diseño.
- **Tareas:**
  1. Corrida de lockstep de la fuente del catálogo tal como está: anotar cuadro, emuladas y tiempo. Guardar el
     `Emlyn.java` y el log como línea de base.
  2. **R1:** leer `Lockstep.java` (modo `source`, `watchJava`, `emulated`) y el runtime (`MiniZX`) buscando cualquier
     uso del NOMBRE de un método (reflexión, tablas por nombre, logs que se comparan). Resultado: sí/no y dónde.
  3. Leer `RemoteZ80Translator.improveSource`: qué hace hoy y si el paso de símbolos entra ahí.
  4. Leer `nightly/Facts.java` y las propiedades de traza de Lockstep: qué falta para un perfil por rutina.
  5. `deducido.json` contra la fuente: de sus 152 `routines`, cuántas direcciones existen como método en
     `Emlyn.java`; de sus lectoras de teclado, si coinciden con los 8 `in(`. Contar, tres ejemplos.
  6. Inventario estático de la fuente (haiku): grafo de llamadas entre métodos, direcciones literales por método,
     métodos que tocan `in(`/`out(`, cuántos métodos son pieza o tramo.
  7. Proponer dónde vive el archivo de símbolos (decisión D).
- **Archivos:** solo `wiki/plans/emlyn-comprension/fase0.md` y artefactos en `nightly/runs/`.
- **Verificación:** los números de 1 coinciden con lo declarado (71451, 0).
- **Parada 0 (corta):** Fernando responde A–F con el informe de la fase 0 delante.
- **Riesgos:** R1 positivo obliga a la opción B con sufijo o a renombrar también en la clase; se decide en la parada.

### Fase 1 — El archivo de símbolos y su aplicación

- **Objetivo:** el mecanismo completo con un archivo casi vacío (tres entradas de prueba: un método, una celda,
  una versión `c0_`).
- **Archivos:** el paso de texto junto a `improveSource` (su dueño actual); el archivo de símbolos de Emlyn; la
  prueba. Clase nueva solo para leer y validar el archivo, si Dodo justifica en una línea por qué no entra en una
  existente. `Listing` (nightly) acepta el mismo archivo para imprimir nombres, si sale en pocas líneas.
- **Pruebas (primero):** archivo vacío o ausente = fuente idéntica; un método renombrado cambia declaración y todas
  las llamadas; el comentario queda sobre la declaración; una celda se nombra solo como argumento literal de un
  acceso a memoria; la carga falla con mensaje claro ante nombre repetido, identificador inválido, palabra
  reservada, choque con un método heredado de `MiniZX`, o dirección que no existe en la fuente.
- **Verificación:** V-común con las tres entradas, y otra vez con el archivo vacío.
- **Riesgos:** una dirección de memoria que aparece calculada (`mem(HL())`, `mem(37508 + var2)`) no se nombra en
  esta fase: se cuenta cuántos accesos quedan sin nombrar por eso, es el dato de entrada de la fase 6.

### Fase 2 — El perfil de la grabación (la evidencia)

- **Objetivo:** un artefacto por corrida que diga, por método de la fuente: veces que corrió, primer y último
  cuadro, direcciones que leyó y escribió (por rangos), puertos, quién lo llamó. Y por dirección: quién la lee, quién
  la escribe, cuántos valores distintos tomó.
- **Archivos:** herramienta en `nightly` sobre lo que ya hay (trazas de `Lockstep`, `MemorySpy`, `Facts` según la
  fase 0). El perfil es un artefacto de corrida, no se commitea. Nada en el repo salvo que falte un punto de escucha.
- **Clasificación automática, sin modelo:** escribe píxeles (`0x4000–0x57FF`), escribe atributos (`0x5800–0x5AFF`),
  lee teclado (puerto `0xFE` y qué semifilas), hace sonido (`out` a `0xFE` moviendo el bit 4), cambia el borde,
  nunca corrió en la grabación.
- **Verificación:** la corrida perfilada llega al mismo cuadro con las mismas emuladas; los 8 `in(` y 4 `out(` de la
  fuente aparecen en el perfil; cruce con `deducido.json` (decisión F): cuántas de sus rutinas y tablas coinciden.
- **Entregable:** `wiki/plans/emlyn-comprension/fase2.md` con los conteos: métodos que corrieron y que no, métodos
  por clase automática, direcciones con un solo escritor.
- **Riesgos:** el perfil por método puede ser pesado (71.451 cuadros): agregar en la corrida, no guardar la traza
  cruda. Si el tiempo de corrida se multiplica, perfilar por tramos de cuadros.

### Fase 3 — PILOTO: un subsistema (→ parada 1)

- **Subsistema recomendado: teclado.** Tiene la evidencia más dura (lecturas del puerto `0xFE`, y la grabación RZX
  dice qué tecla hubo en cada cuadro), es chico (8 `in(`) y es la raíz de la cadena hacia jugador y pelota.
  Para que el piloto no mida solo el caso fácil, se sigue UN paso más: las celdas que el teclado escribe y las
  rutinas que las leen. Si Fernando elige pelota (decisión C), el procedimiento es el mismo.
- **Procedimiento:**
  1. Armar el legajo (haiku): métodos del subsistema desde el perfil y el grafo de llamadas, recortados; sus filas
     del perfil; el Z80 de `Listing` de los dudosos.
  2. Un agente Fable propone entradas del archivo de símbolos con su evidencia y certeza. Regla dada al agente: sin
     hecho citado no hay nombre.
  3. Revisión en la sesión principal de una muestra (todas las `confirmado` si son pocas): el hecho citado existe
     en el perfil.
  4. Aplicar y V-común.
- **Lo que se mide (tabla en `emlyn-comprension/piloto.md`):**

  | Medida | |
  |---|---|
  | Métodos del subsistema: `confirmado` / `probable` / sin nombre | |
  | Celdas y zonas: `confirmado` / `probable` / sin nombre | |
  | Entradas rechazadas en la revisión (el hecho no estaba) | |
  | Tokens y tiempo: legajo, agente Fable, revisión | |
  | Tokens por método nombrado y proyección a los métodos que corrieron | |

- **Parada 1 (obligatoria):** Fernando ve la fuente del subsistema antes y después, la tabla y la proyección de
  costo, y decide si se escala, con qué orden y con qué tope de gasto.
- **Riesgos:** el teclado es el caso favorable, la proyección puede ser optimista (por eso el paso extra y el
  rechazo medido); nombres plausibles sin prueba (los frena la revisión del hecho citado).

### Fase 4 — Escalar por subsistema (→ parada 2)

- **Objetivo:** repetir el procedimiento del piloto, un subsistema por subfase, cada una con su commit y V-común.
- **Orden propuesto** (de evidencia más dura a más blanda; se ajusta en la parada 1):
  4a pantalla y dibujo de sprites · 4b sonido · 4c pelota · 4d jugadores y equipos · 4e estado del partido
  (marcador, reloj, tiempos) · 4f menús y opciones · 4g el resto (interrupción, arranque, utilidades).
- **Conocimiento del juego como hipótesis, no como evidencia:** "hay dos equipos, una pelota, un marcador" sirve
  para buscar (una celda que sube de a uno cuando hay gol en la grabación), y el nombre entra recién cuando el
  perfil lo muestra.
- **Control de gasto:** después de 4b se compara el gasto real con la proyección del piloto; si se desvía más de lo
  acordado en la parada 1, se para.
- **Cierre de la fase:** regenerar la fuente del catálogo y un mapa de memoria generado desde el archivo de símbolos
  (no escrito a mano). Conteo final: cuántos de los 1.353 métodos y de las zonas quedaron con nombre, por certeza.
- **Parada 2:** Fernando lee la fuente nombrada y decide si sigue a estructuras.
- **Riesgos:** subsistemas que comparten rutinas (se nombran una vez, en el primero que las prueba); el final de la
  lista tendrá poca evidencia y muchos números: es el resultado honesto, no un fallo.

### Fase 5 — Estructuras: medir antes de hacer (→ parada 3)

- **Objetivo:** saber cuántas tablas se pueden expresar, antes de escribir nada.
- **Tareas:** con el perfil y `deducido.json` (`tables`, `structures`), por cada tabla: base, paso, campos, y en
  cuántos accesos de la fuente se VE la tabla (base literal más índice) contra cuántos llegan por un puntero en
  `HL`/`IX` cargado en otro método. Para los de puntero: en la corrida, ¿ese acceso tocó siempre la misma tabla?
- **Entregable:** `emlyn-comprension/estructuras.md`: tabla por tabla, accesos visibles / por puntero estable /
  por puntero mezclado.
- **Parada 3:** con esos números se decide qué alcance de la fase 6 vale la pena.

### Fase 6 — Estructuras: aplicar

- **Lo que es factible [I]:** la memoria sigue siendo una sola (`mem`), y la estructura se expresa como NOMBRES:
  base de tabla, paso y desplazamiento de campo (`mem(PLAYERS + k * PLAYER_SIZE + PLAYER_X)`, `mem(IX() + PLAYER_X)`).
  Renombrar un literal no cambia el programa, así que el lockstep pasa siempre: el riesgo es solo un nombre que
  engaña, y por eso un desplazamiento por puntero se nombra únicamente si en toda la corrida ese acceso tocó la
  misma tabla (y se marca `probable`: es evidencia de una grabación, no una prueba).
- **Lo que no es factible sin cambiar el traductor:** sacar los datos de `mem` a campos o arreglos Java. Los
  punteros en `HL`/`IX`, las copias en bloque (`LDIR`), la aritmética de direcciones y el código automodificado
  pueden tocar la misma memoria por otro camino; un arreglo aparte dejaría de coincidir.
- **Archivos:** el mismo archivo de símbolos (campos `stride` y `fields` de las entradas `table`) y el mismo paso de
  texto. Sin mecanismo nuevo.
- **Verificación:** V-común; conteo de accesos que pasaron de número a nombre de campo.
- **Riesgos:** un literal chico (`+ 3`) es ambiguo: solo se nombra dentro de un acceso a memoria con base conocida.

### Fase 7 — Objetos: estudio, sin promesa (→ parada 4)

- **Objetivo:** decir con números qué parte de una expresión con objetos es posible. No se implementa en este plan.
- **Qué se mide:**
  1. Por rutina, del perfil: qué registros lee antes de escribirlos (entradas) y cuáles deja que el llamador usa
     (salidas). Cuántas rutinas tienen una firma limpia y estable en toda la corrida.
  2. Cuántos métodos tocan una sola estructura (candidatos a método de esa "clase") y cuántos varias.
  3. Qué queda afuera por construcción: las 8 versiones automodificadas, las piezas de métodos gigantes
     (`shared[]`), los bucles con bandera `entry`.
- **Pronóstico honesto [I]:**
  - *Probable:* agrupar los métodos por subsistema (secciones o clases que comparten la misma máquina). Es
    presentación: ordena la lectura, no cambia el modelo.
  - *Posible, con trabajo en el traductor:* parámetros y retorno en lugar de registros para las rutinas de firma
    limpia. Es análisis de flujo de datos de registros; va en el generador, no en un paso de texto, y es otro plan.
  - *Improbable:* objetos con campos propios (`Ball` con `x`, `y`) como estado real. Choca con lo mismo que la
    fase 6: la memoria compartida por punteros.
- **Parada 4:** Fernando decide si se abre un plan aparte para lo "posible".

## 5. Riesgos generales

| # | Riesgo | Qué se hace |
|---|---|---|
| R1 | Algo depende del nombre `$XXXX` de un método (lockstep de fuente, runtime) | Se comprueba en la fase 0, antes de escribir el mecanismo |
| R2 | Nombres verosímiles sin prueba | Evidencia obligatoria por entrada, revisión del hecho citado, certeza a la vista |
| R3 | El costo de Fable no escala | Se mide en el piloto; tope acordado en la parada 1; control después de 4b |
| R4 | La grabación cubre poco del juego | La fase 2 lo cuenta; lo no ejecutado queda con número |
| R5 | Un cambio del traductor mueve direcciones o parte métodos distinto | Los símbolos son por dirección original, no por posición; una entrada cuya dirección ya no existe hace fallar la carga con su nombre |
| R6 | `deducido.json` es de otra captura y otra herramienta | Solo candidato; se confirma contra el perfil de `r4` |
| R7 | El reemplazo de texto toca algo que no debe | Tokens exactos, argumentos literales de acceso a memoria y nada más; la ida y vuelta lo detecta |

## 6. Paradas

| Parada | Después de | Qué decide Fernando |
|---|---|---|
| 0 | Fase 0 | Decisiones A–F |
| 1 | Fase 3 (piloto) | Escalar o no, orden de subsistemas, tope de gasto |
| 2 | Fase 4 | Seguir a estructuras |
| 3 | Fase 5 | Alcance de la fase 6 |
| 4 | Fase 7 | Plan aparte para objetos, o cierre |
