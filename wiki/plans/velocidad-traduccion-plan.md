# Plan: velocidad de las corridas del traductor

Fecha: 2026-12-12. Rama `sirfred-1118`. Números de línea en `cc849f4` (el árbol tiene cambios sin commitear de la
sub-fase 12e; ver sección 2). La evidencia es el perfilado de
`investigacion/tools/traduccion/nightly/runs/speed-prof/` (JFR, `agg.py`, `incl.py`, `*.agg.txt`, logs de GC).

Marcas: **[V]** verificado en el código, en un reporte o en un log; **[I]** inferencia o estimación sin medir.

## 0. Objetivo y alcance

- **Objetivo:** que una corrida de juegos (`game.sh`, `check-all.sh`, la batería) tarde lo que tarda la JVM y no lo
  que tarda la cola, y que la JVM tarde menos.
- **Decisiones tomadas (Fernando, 2026-12-12):** las cuatro.
  1. Correr varias JVM pesadas a la vez (scripts de `nightly`, no código del repo).
  2. Achicar la clave del caché de huellas.
  3. Indexar las consultas de `RoutineManager`.
  4. Abaratar los ganchos por instrucción de la grabación.
- **Fuera de alcance:** el núcleo generado de oozx para la reproducción (quedó último en el ranking). Queda anotado
  como trabajo futuro (sección 7): correr sobre él solo la segunda pasada, `recordBlockContents`.
- **Condición de las fases 2 a 4: son de rendimiento puro.** Las clases generadas tienen que ser idénticas byte a byte
  a las de la corrida de referencia en los 14 juegos de verificación (Emlyn, Sir Fred, Turbo Esprit, Dynamite Dan, Lords
  of Midnight, Renegade, Manic Miner, Bruce Lee, Head over Heels, Renegade 128, Zynaps, Skool Daze, JSW y Bomb Jack).
  Además: el lockstep tiene que dar los mismos últimos cuadros, la batería tiene que pasar en verde y cerco no puede
  dar hallazgos nuevos (sección 4).

## 1. Lo que dice el perfilado (resumen verificado)

| corrida | pared | réplica RZX | ganchos (fetch + StackAnalyzer) | planificación + generación |
|---|---|---|---|---|
| Target Renegade, huella fría | 99 s | 83 % | 61 % | 12 % |
| Target Renegade, huella tibia | 14 s | 2 % | — | 73 % |
| Sir Fred (fría) | 82 s | 44 % | 23 % (+15 % SA) | 49 % (15 % planificación, 31 % generación) |
| Rainbow Islands (fría) | 266 s | 88 % | 49 %; 2.ª pasada `recordBlockContents` 15 % | 8 % |

[V] Datos de `*.agg.txt` y de la última línea de cada `*.gc.log`.

- **La cola pesa más que todo lo demás.** Las corridas de 12 a 15 minutos por juego se van casi enteras esperando
  `flock /tmp/claude-1000/jvm-pesado.lock`, que comparte la otra sesión de Wonderland con sus `mvn test`. Sin esa
  espera, un juego tarda entre 14 s y 266 s [V].
- **Memoria [V]:** el heap vivo después del GC es de 334 a 353 MB, y G1 comprometió como máximo 808 MB con `-Xmx3g`. El
  GC se lleva menos del 1 %. La máquina tiene 6,8 GB en total y unos 3,2 GB disponibles (`free -m`), con 12 núcleos.
- **Réplica en frío [V]:** los ganchos son el 50 a 62 % del total, y el núcleo pelado alrededor del 20 %. Lo caliente:
  - `RemoteZ80Translator$1.instructionFetchedAt`:
    - l.304 (`codeBytes.get(pendingAddress[0]).length`, 6,5 % propio en Rainbow);
    - l.287-289 (un `int[]` nuevo por instrucción);
    - l.311 → `recordVersion` l.354 (`putIfAbsent`, 2,9 %).
  - `StackAnalyzer`:
    - `beforeExecution` l.272 (`entries` es un `HashMap`);
    - l.281-285 (la cadena de `instanceof` y `dataOnTopAt.put`);
    - un visitante anónimo nuevo por instrucción en `before` (l.285) y otro en `after` (l.499);
    - `visitingPop` l.296-298 (vuelve a meter `returnSlots` en `layoutCallSites` en cada POP: 3,5 % en l.298);
    - el listener de escritura l.111-114 y el de lectura l.124-126 (con `depthDependentSlots` como `HashMap`).
- **Huella tibia y Sir Fred [V]:** el costo es cuadrático en `RoutineManager`. Sir Fred, propio con línea:
  - `findRoutineAt` l.82: 9,8 %;
  - `isJumpedIntoFromOtherRoutine` l.709: 7,9 %;
  - `isEnteredFromOutside` l.648: 4,2 %;
  - `addressAfter` l.751 (llamado desde l.648): 4,1 %;
  - `callSitesByTarget` l.421: 3,4 % + 1,2 %;
  - `entriesFromOutside` l.607-611: 5,3 %;
  - `Routine.contains`: 3,2 %.

  Son unos 40 puntos de 82 s. En la parte de generación cuentan poco cojen (2 %) y la verificación de clases (0 %).
- **Huella [V]:** `RemoteZ80Translator.footprintKey` (l.219-228) digiere, junto con `RemoteZ80Translator`, todas las
  clases del módulo `translator` cuyo nombre contiene `/minizx/`. Eso incluye las 34 clases del catálogo
  `minizx/emulation/<Juego>`, `MiniZX` y `SpectrumApplication`, que la huella no corre. Unos 10 de los últimos 100
  commits tiraron todas las huellas sin necesidad. El directorio compartido `nightly/footprints` ya ocupa 1,9 GB en
  994 archivos.

## 2. Estado del repo y desde dónde arranca cada fase

- En el checkout principal está sin commitear el trabajo de la 12e: `StackAnalyzer` (+6:
  `startingStack`/`startingStackReturns`, en `init` l.246 y en `visitingRet` l.530), `RoutineManager.startingStackReturns`,
  `RealCodeBytecodeCreationBase`, `StateBytecodeGenerator`, `BytecodeGenerationContext`, `MiniZX` y tests. El arreglo
  de Rainbow Islands está en el worktree `.claude/worktrees/agent-aea93826867fe0a0b`
  (`RealCodeBytecodeCreationBase.carryRecordedTargets`). Los dos se verifican y se commitean primero (esta noche).
- **Fase 1:** no toca el repo y puede ir ya. Conviene que la verificación de 12e + RI de esta noche ya la use.
- **Fases 2 a 4, recomendación: esperar a los commits de 12e + RI** y hacer la corrida de referencia sobre ese commit
  (lo llamamos **B**). Motivos:
  - La condición byte a byte se mide contra la referencia del commit sobre el que cae la fase. Arrancar desde `cc849f4`
    obliga a hacer una referencia ahí, después rebasar sobre 12e + RI y verificar todo de nuevo (dos noches en lugar de
    una).
  - Los choques son chicos pero caen justo en lo que tocan las fases 3 y 4: `StackAnalyzer.init` (`entries.put`, que
    la fase 4 pasa a arreglo), `visitingRet` y `reset` de `RoutineManager`.
  - La espera es de una noche.
- **Excepción posible:** la fase 2 solo toca `footprintKey`/`footprint` de `RemoteZ80Translator`, sin choques. Se puede
  escribir en un worktree desde `cc849f4` y aplicarla con cherry-pick sobre B. Su verificación byte a byte es trivial,
  porque no cambia nada de lo que se genera.

## 3. Tabla de fases

| Fase | Qué | Ganancia esperada | Costo | Depende de | Paralelo con |
|---|---|---|---|---|---|
| 1 | Turnos de JVM pesada (N candados + guardia de memoria), `check-all` con 2 obreros, `-Xmx1500m`, banco de medición | De 12-15 min a 0,25-4,5 min por juego cuando la otra sesión está quieta; una noche entera, a la mitad de la suma [I] | bajo, sin repo | — | todo |
| 2 | Clave de huella: solo las clases que corre la réplica; escritura atómica | Se evita una noche fría en ~1 de cada 10 commits (Rainbow 266 s → tibio) [V/I] | muy bajo (±3 líneas) | 1 (para medir) | 3, 4 |
| 3a | `findRoutineAt` con memo por dirección y sello de versión | Sir Fred −10 a −15 % [I] | bajo | B | 4 |
| 3b | Índices inversos de `instructions` (saltos, caídas, llamadas por destino) y memo de `callSitesByTarget` | Sir Fred −20 a −25 %; Target Renegade tibio de 14 s a ~8 s [I] | medio | 3a | 4 |
| 3c | (condicional) memo de `flow`/`ancestorJumps`/`routinesThatMayUnwind` | lo que quede en el perfil después de 3b | medio-alto | 3b | 4 |
| 4 | Ganchos baratos: fetch sin `int[]` ni `HashMap` repetido; `StackAnalyzer` con arreglos y visitantes fijos | Réplica en frío −25 a −35 %: Rainbow de 266 s a ~190 s, Target Renegade frío de 99 s a ~70 s [I] | medio | B | 3 |

**Orden recomendado:** 1 → 2 → (3 ∥ 4) → 3c si hace falta.

- 3 y 4 tocan archivos distintos: 3 toca `RoutineManager`, `Routine` y los dos generadores; 4 toca el gancho de
  `RemoteZ80Translator` y `StackAnalyzer`. Pueden ir en dos worktrees desde B.
- 2 y 4 tocan métodos distintos de `RemoteZ80Translator`.
- **Invalidaciones de huellas:** la fase 2 cambia la composición de la clave, y la fase 4 cambia bytes de
  `StackAnalyzer` y de `RemoteZ80Translator`, que están en la clave. Cada una tira todas las huellas **una vez**,
  sola, sin cambiar el formato serializado (sección 5, fase 4). Conviene mergear 2 y 4 el mismo día, antes de la
  siguiente noche completa, así se paga una sola noche fría.

## 4. Reglas comunes a las fases 2 a 4

1. **Corrida de referencia** sobre B (una sola vez):
   - `prepare.sh runs/vel-ref` y luego `DECOMPILE=0 GAMES=<los 14> check-all.sh runs/vel-ref`.
   - Se guardan `work/*.class`, `translate-*.log` y `summary.txt`.
2. **Byte a byte** al cerrar cada fase:
   - el mismo comando en `runs/vel-fN`;
   - `cmp` de cada `work/<Clase>.class` contra la referencia: cero diferencias;
   - `diff` de las líneas `ENTRY|CUT|LOOP|RT|JUMP CYCLE` de los `translate-*.log`: vacío;
   - lockstep con el mismo último cuadro y el mismo `STOP` en `summary.txt`.
   - Una diferencia no se discute: es un error de la fase. Se busca el primer `CUT`/`ENTRY` distinto y se arregla.
3. **Batería:** `mvn -o -q test -pl translator -am -Dtest=RecordedProgramTests,RoutinesTests,SpectrumApplicationTest,CodeVersionsTest`
   en verde (o `dev.sh battery`).
4. **cerco:** sin hallazgos nuevos. Cuidado con `file-length.ceilings`: `RoutineManager` tiene 866 líneas (ver
   pregunta abierta P2).
5. **Medición** con `bench.sh` (fase 1) antes y después: Target Renegade, Sir Fred y Rainbow Islands, en frío y en
   tibio. Son 6 números de pared y RSS máximo, y se anotan en el status. El banco toma **todos** los turnos (corre solo).
6. **TDD:** para cada índice o memo, primero un test que compare la consulta nueva contra la definición vieja sobre un
   estado que cambia (sección 5). La red principal sigue siendo el byte a byte.
7. **CLAUDE.md:** ningún índice convive con la consulta vieja. La consulta se reescribe sobre el índice y la versión
   lineal se borra (la definición vieja solo vive en el test, como oráculo). Cada fase informa el neto de líneas y qué
   se reusó.

## 5. Fases

### Fase 1: turnos de JVM pesada y corridas en paralelo (scripts de `nightly`)

**Dónde va:** en `nightly/`, fuera del repo. Un archivo nuevo, `slot.sh`, porque los cuatro scripts
(`game.sh`, `check-all.sh`, `dev.sh`, `prof.sh`) repiten hoy el mismo `flock`, y esa lógica no es de ninguno de ellos.

**Esquema de turnos.** `slot.sh <comando...>`:

- Los turnos son `N = ${SLOTS:-2}` candados. El **turno 0 es el mismo `/tmp/claude-1000/jvm-pesado.lock`** que usa la
  otra sesión con `flock` exclusivo bloqueante. Los turnos 1 a N−1 son `jvm-pesado.lock.1`, …
- Para tomar turno, `slot.sh` prueba en orden 1, …, N−1 y **al final** 0, siempre con `flock -n` (no bloqueante). Si
  no consigue ninguno, duerme 2 s y vuelve a probar.
- **Por qué la otra sesión no se queda sin turno:** ella espera bloqueada en el kernel sobre el turno 0. Cuando lo
  soltamos, el kernel la despierta en el momento, mientras nosotros estamos durmiendo entre intentos, así que el turno
  0 es suyo. Además solo usamos el 0 si el 1 está ocupado. Esa sesión no cambia nada y nunca espera más que un juego
  nuestro (14 s a 4,5 min).
- **Guardia de memoria:** con el turno tomado, si `MemAvailable` (de `/proc/meminfo`) está por debajo de
  `${MIN_FREE_MB:-1300}`, suelta el turno y espera. Así se evita la swap aunque la otra sesión levante más de una JVM.
- **Por qué esos números:**
  - Una traducción con `-Xmx1500m` deja un RSS de alrededor de 1,1 GB [I: 808 MB de heap comprometido medido + metaspace
    y código]. Un lockstep (`-Xmx1g`) deja unos 0,7 GB [I]. Un `mvn test` de la otra sesión, 1 a 1,5 GB [I].
  - Con 3,2 GB disponibles caben dos pesadas y un lockstep: N = 2 cuenta también a la otra sesión.
  - Con N = 3 y la otra sesión activa nos quedaríamos sin RAM. Por eso N = 2 es el valor por defecto, y `SLOTS=3` solo
    con la guardia y la otra sesión quieta.
  - Los 12 núcleos no son el límite.
  - 1300 MB es una traducción más su margen.

**Cambios:**

- `game.sh`, `check-all.sh` y `prof.sh`: `flock …jvm-pesado.lock` pasa a `slot.sh`. `-Xmx3g` pasa a `-Xmx${HEAP:-1500m}`.
- Validación del heap: el heap vivo es de 353 MB como máximo (4× de margen). En la primera corrida se mira en el log
  de GC de Rainbow en frío que las pausas no pasen del 2 % de la pared. Si pasan, se sube a 2 GB.
- `check-all.sh`: `JOBS=${JOBS:-2}` obreros. Cada obrero toma juegos de una cola común y, por juego, hace traducción
  (con turno) y después lockstep (sin turno, pero con la guardia de memoria). Así cada obrero tiene una sola JVM viva a
  la vez. Un obrero también puede encadenar el lockstep anterior con la traducción siguiente, como hoy: se decide
  midiendo RSS.
- La salida a `summary.txt` se escribe por línea (`>>`, con una línea por `echo`), así no se mezcla.
- `games.txt`: los juegos largos primero (Rainbow, Sir Fred, Head over Heels), para que los dos obreros terminen juntos.
- `dev.sh battery` usa `slot.sh`. `dev.sh build` (`mvn test-compile` del árbol) queda en el turno 0, como hoy, porque es
  lo mismo que hace la otra sesión.
- `bench.sh <run> <juego> cold|warm`: hace `prepare` (o reusa uno) y corre la traducción con
  `/usr/bin/time -f '%e s %M KB'`.
  - `cold` usa un directorio de huellas vacío propio (en lugar del symlink a `nightly/footprints`).
  - Toma todos los turnos y corre solo, así los números no tienen ruido.
- Limpieza: `find nightly/footprints -name '*.ser' -mtime +30 -delete`, al empezar `check-all`.
- **Carreras:** dos obreros nunca traducen el mismo juego. Las huellas son por clave y las clases por nombre, en el
  mismo `work/`, sin choque. La escritura atómica de la huella (fase 2) cubre el caso de un `game.sh` suelto del mismo
  juego en paralelo.

**Verificación:**

- Una noche: los 14 juegos con `JOBS=2` dan los mismos últimos cuadros que la secuencial.
- Mientras corre, `free -m` y `vmstat 5` no muestran swap.
- Una prueba manual: con un `flock /tmp/claude-1000/jvm-pesado.lock sleep 60` en otra terminal, `slot.sh` nunca toma
  el turno 0, y el `sleep` lo consigue a lo sumo un juego después.
- Medir la línea de base (6 números) con `bench.sh` sobre B.

**Neto en el repo:** 0. En `nightly`: `slot.sh` (~25 líneas), `bench.sh` (~10) y los cambios a los cuatro scripts.

### Fase 2: clave de huella solo con lo que corre la réplica

**Dueño:** `RemoteZ80Translator.footprintKey`/`digestCode` (l.219-246). No hay clase nueva.

1. **Medir qué carga la réplica.** Una traducción de Target Renegade y una de Rainbow con
   `-Xlog:class+load=info:file=…`, cortando en el fin de `footprint(...)` (la línea de fase `a-replay` del log
   marca el tiempo).
   - Se listan las clases que vienen de `translator/target/classes` (o de `$O/classes` en un snapshot) y de los
     módulos `routines`/`se`.
   - Esperado [I]: `RemoteZ80Translator*`, `minizx/emulation/EmulatedMiniZX*`, `minizx/DefaultMiniZXIO*` y quizás
     `MiniZX`/`SpectrumApplication`, si `EmulatedMiniZX` los toca al cargar. **Nunca** las clases del catálogo
     `minizx/emulation/<Juego>`.
2. **La regla nueva:** el predicado de `RemoteZ80Translator.class` pasa de `contains("/minizx/")` a la lista medida,
   escrita como el predicado de `StackAnalyzer` (por nombre). Si la medición encuentra clases de `routines` que corren y
   no están en la clave (por ejemplo `Space`, que `CodeVersions` usa), se agregan al predicado de `StackAnalyzer`. La
   clave queda exacta en las dos direcciones.
3. **Escritura atómica:** `out` escribe a `<clave>.ser.<pid>.tmp` y después hace `Files.move(..., ATOMIC_MOVE)`. Con
   obreros en paralelo, un lector nunca ve una huella a medio escribir.
4. **Test primero:** no hace falta uno nuevo, porque el comportamiento de la traducción no cambia. La verificación es un
   experimento:
   - calcular la clave de Target Renegade antes y después de tocar un `minizx/emulation/SirFred.class`
     (recompilando con un cambio de una línea en un worktree descartable): **la clave queda igual**;
   - tocar `EmulatedMiniZX`: **la clave cambia**.
   - Los dos resultados se anotan en el status.
5. Byte a byte (regla 2). Es trivial porque nada de lo generado cambia. Se corre de todos modos con los 14 juegos de la
   noche.

- **Neto:** alrededor de +2 líneas (la escritura atómica) y ±0 en el predicado. Se reusa el `digestCode` que existe.
- **Riesgo:** dejar fuera de la clave una clase que sí corre, con lo que queda una huella vieja servida. Lo cubre la
  medición del paso 1 con dos juegos, uno de ellos de 128K. Si se agrega una clase al camino de la réplica, hay que
  agregarla a la lista: queda escrito en el javadoc de `footprintKey`, que ya existe, sin comentario nuevo.

### Fase 3: índices de `RoutineManager`

**Dónde va:** en `RoutineManager`, que es el dueño de `routines` y de `instructions`. No hay clase nueva (ver P2 por el
techo de largo de archivo).

#### 3a. `findRoutineAt` con memo por dirección y sello de versión

- **Hoy (l.81-88):** devuelve la primera rutina de `routines`, en el orden de la lista, que contiene la dirección.
  `Routine.findRoutineAt` (Routine.java:346) devuelve `this`, así que no baja a rutinas internas [V].
- **Nuevo:**
  - `private int membership` (versión);
  - `private final int[] seenAt = new int[0x10000]` (la versión con que se llenó cada casilla, 0 = nunca);
  - `private final Routine[] ownerAt = new Routine[0x10000]`.
  - `findRoutineAt(a)`: si `a` está en rango y `seenAt[a] == membership`, devuelve `ownerAt[a]` (que puede ser
    `null`). Si no, hace el barrido de siempre, guarda y devuelve.
  - Invalidar es `membership++`, O(1). En la exploración (RoutineFinder cambia rutinas a cada paso) el costo es el de
    hoy más una comparación: nunca peor. En planificación y generación, casi todo es acierto.
  - El barrido sigue siendo la única definición, así que se mantiene exacta la semántica de primera coincidencia,
    aunque haya solapamientos.
  - Las direcciones de copias reubicadas fuera de `0..0xFFFF` (`CodeVariant.relocatedAt`) van al barrido. El que
    implementa mira el rango real de `relocatedAt`; si lo pasan, el arreglo se dimensiona al máximo.
- **Dónde se invalida.** Un único `void membershipChanged()` en `RoutineManager`, llamado desde:
  - `RoutineManager`: `addRoutine` (l.103), `removeRoutine` (l.775), `createVirtualRoutines` (el `removeIf` de l.126),
    `reset` (l.757), `createRoutine` (por el `split` de bloques de l.132-133, antes de `addRoutine`) y `forgetCode`
    (l.97, por `removeBlocks`);
  - `Routine` (vía `routineManager`): `addBlock` (l.132), `removeBlocks` (l.87), `removeBlock` (l.91) y `optimize`
    (l.183, por el `join`).
  - **Los `split` de bloques** (`DefaultBlock.split`, que achica un bloque que ya está en una rutina) pasan siempre por
    esos métodos, o justo antes de ellos: `Routine.split` l.255/259, `splitBlocksIfRequired` l.144/146,
    `addInstructionAt` l.273-274 y `createRoutine`.
  - **Excepción: `ExecutionTracker` l.68/70 parte bloques sin pasar por `Routine`** [V, reporte]. El que implementa
    confirma si esos bloques ya están en una rutina. Si lo están, `ExecutionTracker` llama a `membershipChanged()` (es
    exploración, así que no cuesta).
  - `merge`/`outline` quedan cubiertos por `absorb`→`addBlock`, `split`→`removeBlock`/`addBlock` y `removeRoutine`.
  - El `Routine(List<Block>, …)` del constructor no cambia nada que ya esté en la lista.
- **Guardia contra mutaciones por afuera:** `Routine.getBlocks()` entrega la lista viva. Hoy nadie la muta desde
  afuera [V, reporte]. Se cambia a `Collections.unmodifiableList(blocks)`. Si algo la mutaba, salta enseguida en la
  batería y no queda un índice viejo en silencio. Dentro de `Routine`, los usos pasan a `blocks`.
- **Test primero** (`RoutinesTests`):
  `findRoutineAtFollowsSplitsMergesAndRemovals`. Arma un `RoutineManager` con 3 rutinas y hace, en orden: consulta,
  `Routine.split`, consulta, `merge`, consulta, `splitAt`, consulta, `removeRoutine`, consulta. En cada paso compara
  `findRoutineAt(a)` en todas las direcciones del rango contra el oráculo del test (un barrido lineal escrito en el
  test, que es la definición vieja). Falla con un memo sin invalidación, y pasa con la invalidación completa.
- **Esperado [I]:** desaparecen el 9,8 % de l.82 y el 3,2 % de `Routine.contains` en Sir Fred (Rainbow: 1 % + 1,6 %).

#### 3b. Índices inversos de `instructions`

`instructions` solo cambia en `recordInstruction` (RoutineFinder:112), `forgetCode` (RealCodeBytecodeCreationBase:160)
y `reset`, todo durante la exploración [V]. `CodeVersions` no cambia en planificación ni en generación [V]. Se usa un
segundo sello, `private int recorded`, que suben esos tres métodos.

Hay tres índices, construidos juntos y perezosos cuando `recorded` cambió:

- `jumpsInto: Map<Integer, List<Integer>>`: destino → sitios con `fixedJumpTarget != -1` que no son `Call` (el
  `jumpsTo` de hoy);
- `fallsInto: Map<Integer, List<Integer>>`: `addressAfter(a)` → `a`, para cada `a` que `fallsThrough`;
- `callsTo: Map<Integer, List<Integer>>`: `Call.getJumpAddress()` → sitio.

Se reescriben sobre ellos, borrando el barrido:

- `isEnteredFromOutside` (l.647-650): el `instructions.entrySet().stream().anyMatch(fallsThrough && addressAfter == address …)`
  pasa a `fallsInto.get(address)`. Es lo que se lleva el `addressAfter` de l.751.
- `isReturnPointOfCallFromOutside` (l.652-656): el barrido de `Call` con `getJumpAddress() == point.getKey()` pasa a
  `callsTo.get(point.getKey())`.
- `isJumpedIntoFromOtherRoutine` (l.707-710): `staticJumps` pasa a `jumpsInto.get(entry)`.
- `entriesFromOutside` (l.605-611): el `forEach` sobre `instructions` arma los candidatos con
  `jumpsInto.keySet() ∪ callsTo.keySet()` (todos los `fixedJumpTarget`, incluidos los de `Call`, como hoy) y con
  `fallsInto` cuando algún predecesor no es de la rutina. Los candidatos son un `TreeSet`, así que el orden de salida
  no cambia. Además, `routine.contains` queda primero en el `removeIf`, como ya está.
- `splitAtEntriesFromOutside` (l.662-666): los mismos candidatos, salen de los índices.
- `callSitesByTarget(versions)` (l.419-430): memo por (`recorded`, identidad de `versions`).
  - Lo llaman `entriesFromOutside:597` (una vez por rutina), `RoutineBytecodeGenerator` l.713 y l.722 (una vez por
    pieza), `jumpCycleComponents` l.312 y `StateBytecodeGenerator` l.225.
  - Devuelve `MultiMapUtils.unmodifiableMultiValuedMap`. Hoy todos los que lo llaman solo leen; si alguno escribe,
    revienta en la batería.
- **Test primero** (`RoutinesTests`): `inverseIndexesAnswerAsTheScansDid`. Sobre un programa chico con saltos, caídas,
  `CALL`, un `RST` y una versión registrada:
  - compara `isEnteredFromOutside`, `isJumpedIntoFromOtherRoutine`, `entriesFromOutside` y `callSitesByTarget` contra
    oráculos escritos en el test (los barridos de hoy), en todas las direcciones;
  - después hace `forgetCode` de un tramo y `recordInstruction` de otro, y compara otra vez. Falla si el sello
    `recorded` no se sube.
- **Esperado [I]:** Sir Fred pierde lo de l.709, l.648, l.751, l.421 y l.607-611, unos 25 puntos. Sumado a 3a, Sir Fred
  pasa de 82 s a unos 50 s en frío y de ~47 s a ~15 s en tibio. Target Renegade tibio, de 14 s a ~8 s.

#### 3c. (condicional) memo de `flow`, `ancestorJumps` y `routinesThatMayUnwind`

- **Solo si** después de 3b el perfil de Sir Fred o de Target Renegade tibio todavía muestra
  `flow`/`edges`/`ancestorJumps` arriba del 10 %. Se llaman en StateBytecodeGenerator 224, 265 y 297, y en
  RoutineManager 307, 390, 401 y 473.
- **Clave del memo:** `membership` más un tercer sello, `planned`. Lo suben:
  - `addReturnPoint` (l.143), `outline` (l.360) y `merge` (l.377);
  - el `outlined.remove` de `StateBytecodeGenerator` l.301. Se cambia a un método de `RoutineManager`, para que el
    sello no dependa de quien escribe un campo público;
  - las escrituras de `virtualPop` (l.165, l.205);
  - el final de `planEntries`, `planNonLocalReturns` y `planPoppedReturns` (que escriben `jumpsOutsideTheFlow`,
    `nonLocalReturns`, `nonLocalReturnPoints`, `pushedReturnSites` y `externalEntries`).
- Los hechos de `StackAnalyzer` no cambian en planificación ni en generación [V].
- **Riesgo alto:** tiene muchos escritores públicos. Sin 3c ya se gana lo grueso. Si se hace, el test compara el
  resultado memorizado con uno recalculado después de cada `outline` en
  `takeOutTheRegionsOfTheirEntries`/`cut` de un juego chico de la batería.

- **Neto de la fase 3 [I]:** 3a +12 (sellos, arreglos y llamadas a `membershipChanged`); 3b +25 / −20; 3c +15 / −3, si
  se hace. Total entre +15 y +30 en el código, y dos tests. Es el precio de la velocidad: ninguna consulta queda
  duplicada, cada barrido se reemplaza.

### Fase 4: ganchos de grabación baratos

**Dueños:** el gancho de fetch es de `RemoteZ80Translator.footprint` (l.272-318). La pila es de `StackAnalyzer`. No hay
clase nueva.

#### 4a. Gancho de fetch

1. **Sin `int[]` por instrucción.**
   - Antes de copiar, `seen = codeBytes.get(address)`. Se copia a `bytes` solo si `seen == null`, o si difiere de la
     memoria.
   - La comparación es el mismo bucle que ya usa la rama de bancos (l.290-292). Se saca un
     `differs(int[] seen, int[] memory, int address)` con el `& 0xffff` de siempre, y lo usan las dos ramas. Así la
     rama de bancos tampoco aloca cuando ya vio la instrucción.
   - `recordVersion` (l.353) queda como está para `combine`. El gancho lo llama solo cuando hay bytes nuevos.
2. **Sin `codeBytes.get(pendingAddress)` (l.304).**
   - Se reemplaza `pendingAddress[0]` por `pendingNext[0]` = `address + largo & 0xffff`.
   - El largo es el de la **primera** versión vista: `seen != null ? seen.length : bytes.length`. Eso es exactamente lo
     que hoy lee `codeBytes.get(pendingAddress[0]).length`, porque `codeBytes` guarda la primera versión.
   - La rama de bancos lo deja en −1, como hoy.
   - `forks.exploreUntakenBranch` sigue recibiendo la dirección del sitio (`pendingSite`).
3. `patched.addAll(versions.fixedStoreTargets(...))` (l.312, CodeVersions l.259) queda **solo si** el perfil
   posterior lo muestra arriba del 1 %. En ese caso, primero se filtra por `instruction instanceof Ld`, que ya devuelve
   `List.of()` compartida.

#### 4b. `StackAnalyzer`

1. **`entries`:** pasa de `HashMap<Integer, Entry>` a `transient Entry[] entries = new Entry[0x10000]`.
   - Se toca en `entryAtSp` (l.272), `remember`, `takeReturn`, `visitingRet`, `forgetOverwritten` (l.111-112),
     `saveEntries`/`restoreEntries` (l.255-268), `init` (y la línea nueva de 12e) y el `reset`.
   - Si algún uso recorre el mapa entero, el que implementa lo convierte en un recorrido del arreglo y mide: tiene que
     ser raro.
2. **`depthDependentSlots`:** pasa de `HashMap<Integer, Frame>` a `transient Frame[0x10000]`. Es el listener de
   escritura (l.113-114) y el de lectura (l.124-126), en **cada** lectura de memoria.
3. **Visitantes fijos.** Los dos `new InstructionVisitor<>() {…}` de `beforeExecution` (l.285) y `afterExecution`
   (l.499) pasan a dos campos `private final transient`.
   - Leen solo campos, y los locales que usan (como `entry` en el lambda de `lastEvent`) quedan dentro de los métodos
     del visitante.
   - Siguen el patrón de `forgetOverwritten`/`readByAddress`, que también son `final transient`. El que implementa
     confirma, igual que para esos dos, que un `StackAnalyzer` deserializado nunca ejecuta.
4. **`visitingPop` l.296-298.** Hoy `layoutCallSites.addAll(returnSlots.get(sp + 2))` se repite en cada POP sobre una
   casilla de interrupción.
   - Se agrega `transient int[] slotsAdded = new int[0x10000]`, con el tamaño de `returnSlots.get(s)` la última vez que
     se agregó. Se agrega solo si el tamaño cambió.
   - Es exacto porque `returnSlots` solo crece entre dos `forgetLearned` (l.~680, que limpia `returnSlots` y
     `layoutCallSites` juntos). Ahí se limpia también `slotsAdded`.
   - El que implementa verifica que no haya otro `removeMapping` sobre `returnSlots`.
5. **`dataOnTopAt.put(pcValue, top.pc())` (l.284).**
   - Se agrega `transient int[] lastTopAt` (lleno de −1). Si `lastTopAt[pcValue] == top.pc()`, se saltea el `put`, que
     ya está en el conjunto. Si no, hace el `put` y guarda.
   - Es exacto porque `dataOnTopAt` es un conjunto por clave. Se limpia donde se limpia `dataOnTopAt`.
6. La cadena de `instanceof` de l.281 no se toca: es barata, y moverla al visitante cambia el momento en que se fija
   `readingStack`.

- **Lo que se serializa no cambia:** todos los campos nuevos o cambiados son `transient`. Los hechos públicos (`dataOnTopAt`,
  `returnSlots`, etc.) conservan tipo y contenido.
- **Invalidación de huellas:** la clave digiere los bytes de `StackAnalyzer` y de `RemoteZ80Translator`, así que la
  fase **invalida todas las huellas una vez**. Es automático y sin migración. Se paga una noche en frío; conviene
  juntarla con la fase 2 (sección 3).
- **Verificación extra, propia de esta fase:** las huellas nuevas tienen que ser **iguales byte a byte** a las viejas
  (`.ser` con clave distinta, mismo contenido).
  - Para los 3 juegos del banco, `cmp` del `.ser` de la referencia contra el nuevo. Se ubican por clave: se imprime la
    clave en el log, o se busca por fecha de modificación.
  - Si difieren solo por el orden de serialización de un `HashMap`, se compara con un deserializador chico en
    `nightly/` (igualdad de cada colección de hechos).
  - Esto atrapa un cambio de hechos antes de llegar a la generación.
- **Test primero** (`RecordedProgramTests`/`RoutinesTests`, lo que ya ejercita `StackAnalyzer`): no hace falta uno
  nuevo para 1 a 3, que son cambios de representación cubiertos por la batería y por las huellas idénticas.
  - Para 4.4 y 4.5 (los atajos con memoria), un test chico: un programa con un handler de interrupción que hace POP
    varias veces sobre la misma casilla, después un `CALL` nuevo que agrega un `returnSlot`, y otro POP.
    `layoutCallSites` tiene que incluir el sitio nuevo. Falla si el atajo compara mal el tamaño.
- **Esperado [I]:**
  - `fetchHook` pasa de 25-31 % a ~12 %;
  - `stackAnalyzer` pasa de 24-31 % a ~15 %;
  - Rainbow en frío, de 266 s a ~190 s; Target Renegade en frío, de 99 s a ~70 s; Sir Fred, de 82 s a ~72 s (sin
    contar la fase 3).
- **Neto [I]:** 4a ≈ −2 (`differs` compartido); 4b ≈ +6 (dos arreglos de memo; los arreglos de `entries` y de
  `depthDependentSlots` quedan a la par con los mapas). Total ≈ +4.

## 6. Qué se puede hacer en paralelo

- **Fase 1:** ya, sin esperar nada. La verificación de 12e + RI de esta noche ya puede usar `slot.sh` y `JOBS=2`.
- **Fase 2:** se puede escribir en un worktree desde `cc849f4` mientras tanto. Se aplica sobre B.
- **Fases 3 y 4:** en dos worktrees desde B, a la vez. Cada una hace su corrida byte a byte contra la misma referencia
  de B. La que entra segunda vuelve a correr los 14 juegos sobre la otra ya mergeada (una corrida más, en paralelo con
  `JOBS=2`).
- **3c:** solo después de medir 3b.

## 7. Riesgos

| Riesgo | Fase | Qué lo cubre |
|---|---|---|
| La otra sesión se queda sin turno, o se acaba la RAM | 1 | Turno 0 tomado al último y con sondeo, que el bloqueante gana siempre; guardia de `MemAvailable`; N = 2; prueba manual con `flock … sleep 60` |
| `-Xmx1500m` corto para algún juego del catálogo | 1 | Log de GC de Rainbow; `HEAP=` para subirlo por juego |
| Una clase que corre queda fuera de la clave: huella vieja | 2 | Medición con `class+load` en 2 juegos (uno de 128K); el experimento de "toco el catálogo, la clave no cambia; toco `EmulatedMiniZX`, cambia" |
| Índice viejo después de un cambio de rutinas no visto | 3a | Un solo `membershipChanged`; `getBlocks()` no modificable; test con oráculo; byte a byte. `ExecutionTracker` revisado |
| Cambia el orden de candidatos o de iteración | 3b | Los candidatos son `TreeSet`; los índices solo reemplazan predicados booleanos; byte a byte y líneas `ENTRY`/`CUT` |
| Memo de `flow` con escritores públicos | 3c | Es condicional; tercer sello; métodos en lugar de escrituras a campos |
| Un atajo con memoria pierde un hecho | 4 | Huellas `.ser` idénticas, antes de generar; test de 4.4 |
| Techo de cerco en `RoutineManager` | 3 | P2 |
| Huellas tiradas dos veces (fases 2 y 4) | 2, 4 | Mergearlas el mismo día |

**Trabajo futuro (fuera de este plan):** la segunda pasada `recordBlockContents` (l.374-384) es el 15 % de Rainbow. Es
una réplica entera solo para leer contenidos de regiones de bloque. Si algún día se hace el núcleo generado de oozx para
la reproducción, el primer candidato es correr solo esta pasada sobre él: no tiene ganchos de pila, así que es la más
fácil de mover.

## 8. Preguntas abiertas para Fernando

| # | Pregunta | Recomendación |
|---|---|---|
| P1 | ¿Las fases 2 a 4 esperan los commits de 12e + RI, o arrancan desde `cc849f4`? | **Esperar** (una noche), salvo la fase 2, que se puede escribir ya y aplicar con cherry-pick |
| P2 | Si cerco marca `RoutineManager` por pasar su techo de largo (866 + ~25), ¿se acepta subir el techo o se sacan los índices de `instructions` a una clase propia? | Primero, compensar dentro del archivo: los barridos que se borran y los `java.util.` completos que se pueden importar. Si no alcanza, preguntar antes de crear la clase (CLAUDE.md) |
| P3 | `SLOTS=2` / `JOBS=2` / `-Xmx1500m` / `MIN_FREE_MB=1300` | Esos valores; se revisan con el RSS medido en la primera noche |
| P4 | ¿Se hace 3c? | Decidirlo con el perfil después de 3b |
| P5 | La medición de la fase 2 puede encontrar clases de `routines` que corren y no están en la clave (no la cubre del todo). ¿Se agregan, aunque eso sume invalidaciones? | **Sí**: la clave tiene que ser exacta en las dos direcciones |

## 9. Referencias

- Perfilado: `investigacion/tools/traduccion/nightly/runs/speed-prof/{rainbowislands,sirfred,targetrenegade-cold,targetrenegade-warm}.agg.txt`,
  `*.gc.log`, `prof.sh`, `agg.py`, `incl.py`.
- Scripts: `nightly/{check-all.sh,game.sh,dev.sh,prepare.sh,prof.sh}`.
- Código en `cc849f4`:
  - `translator/.../bytecode/examples/RemoteZ80Translator.java`;
  - `routines/.../transformations/StackAnalyzer.java`;
  - `routines/.../routines/{RoutineManager,Routine,CodeVersions}.java`;
  - `bytecode/.../generators/{StateBytecodeGenerator,RoutineBytecodeGenerator}.java`.
