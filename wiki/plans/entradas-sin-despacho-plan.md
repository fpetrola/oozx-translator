# Plan: entradas por el medio y `runTranslated` sin despacho por dirección

Fecha: 2026-12-01. Rama `sirfred-1118`, sobre `0f60b5f`. Continúa la Fase 4b abierta de
`PLAN-metodos-java-sin-trampolin.md` con otro enfoque.

## 0. Objetivo y criterio de éxito

El Java generado tiene que entrar a cada rutina por su principio. Los saltos tienen que ser `goto` dentro de un
mismo método, para que Fernflower los convierta en `if`/`while`. Hay que sacar estos dos mecanismos:

- **A.** `setNextAddress(X); $rutina();` en el llamador, y `isNextPC(X)` / `switch (nextAddress)` en el llamado.
- **B.** El `switch` global de `runTranslated`, al que llegan `jump(var)` y `goOnFrom`.

`unwinding()` (C) queda fuera de alcance. Donde una entrada de A existe solo por un aterrizaje de un retorno no
local, queda y se documenta.

Línea de base, medida el 2026-12-01 sobre los fuentes del catálogo:

| Juego | `setNextAddress` | `isNextPC` | destinos distintos | casos `runTranslated` | `jump(` | `goOnFrom(` |
|---|---|---|---|---|---|---|
| Sir Fred | 795 | 775 | 204 | 138 | 6 | 45 |
| Turbo Esprit | 468 | 299 | ? (Fase 0) | ? | 3 | 57 |
| Emlyn | 389 | 260 | ? | ? | 26 | 3 |
| JSW, DD (control) | 0 | 0 | 0 | — | 0 | 0 |

Cada fase está hecha cuando se cumplen todas estas condiciones:

- Sir Fred, Turbo Esprit y Emlyn hacen lockstep entero por bytecode y por fuente.
- JSW y DD quedan con una traducción idéntica.
- Fernflower descompila todo (`notDecomp=0`), sin regiones irreducibles nuevas.
- Batería verde (hoy 346/0).
- Los contadores de la tabla bajan. Una fase que no baja ningún contador no se commitea.

## 1. Por qué existen hoy (causas, con su dueño)

Todas las entradas de A salen de `RoutineManager.entriesFromOutside` y de `ControlFlowStructuring`. Tienen cinco
causas:

1. **Salto o llamada desde otra rutina al interior.** El corte en entradas externas (`splitAtEntriesFromOutside`,
   eb9d5c1) solo vale fuera de ciclos. Dentro de un ciclo subía `jump(` de 257 a 347.
2. **Aterrizajes de retornos no locales**: `landingsOf`, `reentries`, `_body`, `landsBackInItself`. Dependen de
   C y quedan fuera.
3. **Regiones con varias entradas dentro de un método**: `ControlFlowStructuring` ("No More Gotos"). Una región
   queda con una sola cabecera y las demás entradas van a la cabecera con `nextAddress` puesto.
4. **Partes por tamaño**: `callPart`, `goTo(carry)` y `translation.methodBytes=4000`.
5. **Entradas desde el emulador**: `externalEntries`, `emulatedTargets`, `goOnFrom`.

B tiene un caso por cada dirección de `enteredFromOutside` (`StateBytecodeGenerator` l.155-175). Ese conjunto
es la unión de:

- `externalEntries`
- `emulatedTargets`
- `dynamicInvocation`
- `landingsOf`
- `returnPointsDropped`
- los puntos que siguen a un pop virtual

`dispatch` e `invokeDynamicCall` ya prueban los destinos conocidos en cada sitio. `jump()` es solo el respaldo.

**Lo que ya se probó y no hay que repetir.** Fusionar ciclos enteros en un método no entra en 64 KB ni lo
estructura Fernflower. Eso cambiaba `jump` por despacho de entrada sin eliminarlo, y el plegado actual
(`foldJumpCyclesIntoTheirHeads`) es lo que quedó de esa idea. Las escaleras largas de `isNextPC` trababan
Fernflower (b89acfa). cojen escribe frames inválidos con saltos hacia adelante de más de 32K.

**La palanca nueva** es la duplicación controlada de nodos (*node splitting*). Una entrada interior ya no se
despacha: recibe su propia copia del tramo que va desde ella hasta que se reúne con el resto, o hasta la cabecera
del bucle. Con eso el grafo queda reducible y con una sola entrada, y Fernflower lo estructura. Tiene un
presupuesto de bytes por entrada. Lo que no entra en el presupuesto sigue como hoy, así que el cambio es
monótono: nunca empeora.

## 2. Fases

### Fase 0: medir por causa (sin cambiar la traducción)

- `-Dtranslation.reportRoutines` agrega, por cada entrada despachada, su causa (1-5) y el tamaño en bytes Z80 del
  tramo que habría que duplicar. Por cada caso de `runTranslated` agrega el conjunto del que vino. Va en los
  reportes que ya existen en `StateBytecodeGenerator` l.220-270; no lleva clase nueva.
- Se corre sobre los tres juegos y se guardan los artefactos, para diffearlos en cada fase siguiente.
- Al terminar: una tabla de causas × juego con conteos y percentiles del tamaño del tramo. **Pausa:** el orden y
  el presupuesto de las fases 1-3 se deciden con estos números.

### Revisión tras la Fase 0 (2026-12-01)

Con 256 bytes solo entra ~15-20% de las entradas de Sir Fred (p50 ~600 bytes, dominado por el bucle 9F25 y sus partes); Turbo Esprit entra casi todo. Decisión del usuario: duplicación con presupuesto 512 (Fase 1) y, a la par, cortar las partes para que no dejen entradas despachadas (Fase 2). La rotación entre métodos pasa a Fase 3.

### Fase 1: copias dentro del método para regiones con varias entradas (causa 3)

- Hoy `goTo(from, target)` con `target` entrada secundaria de una región va a la cabecera con `setNextAddress(target)` y la cabecera despacha (`dispatchRegion` → `dispatchEntries`).
- Nuevo: si `structuring.tail(target, …)` ≤ presupuesto (`-Dtranslation.copyBytes`, 512), `goTo` salta a una **copia** del tramo `target` → cabecera emitida en el mismo método con etiquetas propias; la copia termina con `goto` a la cabecera (sin `nextAddress`). Si todas las entradas secundarias de una región se copian, la región deja de despachar.
- Dueños: `ControlFlowStructuring` decide qué entradas se copian y con qué nodos (ya tiene `tail`); `RoutineBytecodeGenerator` emite la copia reusando los mismos generadores de instrucción con un mapa de etiquetas de la copia. Nada de un segundo emisor de instrucciones.
- Test chico rojo antes: bucle con dos entradas (un `JP` desde antes del bucle a su medio) → sin `isNextPC`, mismo resultado; uno que excede el presupuesto queda como hoy.

### Fase 2: partes de una sola salida (causa 4)

- Hoy `ControlFlowStructuring.outlines` elige la región dominada más grande ≤ `keep`; sus salidas vuelven al padre, que las despacha por `nextAddress` (`goTo(carry)`).
- Nuevo: entre las candidatas, preferir las de **una sola salida** (región de una entrada y una salida: el padre llama y sigue, sin despacho); una de varias salidas solo si ninguna de una salida alcanza. Medir con el reporte cuántas entradas de causa 4 desaparecen en Sir Fred (9F25).
- Riesgo: más partes o partes más chicas; el reintento por "Code limit reached" y el de cojen siguen.

### Fase 3: entradas del plegado de ciclos (re-apuntada tras la Fase 2)

- La Fase 2 mostró que 169 de las 221 entradas de Sir Fred vienen de `foldJumpCyclesIntoTheirHeads`: las tareas del bucle 9F25 son partes de la cabeza, entradas por `nextAddress`; 9F25 nunca se corta por tamaño.
- 3a (medir): por cada tarea plegada, por qué su entrada o sus salidas se despachan (salida a hermana, llamada entre hermanas vía `enter`, aterrizaje, entrada desde afuera) y su tamaño.
- 3b (diseño, con el usuario): que el plegado emita `goto` dentro del método de la cabeza donde la tarea cabe, en vez de parte + `setNextAddress`; acotado por el límite de 64 KB, el de cojen y Fernflower.
- Diseño aprobado (3a en wiki/plans/fase3/resumen-3a.md): **3b-1** el despacho de entrada del método no consume ni re-pone `nextAddress` para entradas que la cabecera de su región ya despacha (doble despacho de 9F25: 138 `setNextAddress`); **3b-2** tareas chicas de un predecesor y una salida como etiquetas en la cabeza, con presupuesto de bytecode (cojen 32K).
- La rotación entre métodos (antes Fase 3) queda descartada por ahora: la causa 1 pura es chica (11 entradas en Sir Fred, todas ≤64 bytes).
- Resultado (2026-12-05, `entradas-sin-despacho-phase-3-complete.md` y `fase3/resumen-3b.md`): 3b-1 baja Sir Fred 758/731 → 610/583 y Turbo Esprit 424/258 → 373/207. 3b-2 absorbe una sola tarea (Turbo Esprit `isNextPC` 207 → 206): casi todas las tareas tienen otra tarea como predecesora, y ahí absorber no saca despacho.
- Quedó a la vista lo que sigue: 383 de los 610 `setNextAddress` de Sir Fred están en seis cabeceras de región anidadas de `$9F25_body`, con el mismo par sin efecto de 3b-1 pero entre cabeceras. Se midió como experimento y está en la propuesta para la Fase 4 de la nota de fase; no está commiteado.

### Fase 4: achicar `runTranslated` (B)

- Pendiente de decisión antes de empezar: la propuesta de la nota de la Fase 3 (arreglar Emlyn; llevar la regla de 3b-1 a todas las cabeceras de región).
- Se sacan de `enteredFromOutside` las direcciones que ya resuelve el despacho por sitio. Para cada `jump(var)`,
  se completa la lista de destinos del sitio con lo que la ejecución simbólica ya conoce.
- `goOnFrom` / `executeMutantCode`: cada sitio mutante recibe las continuaciones conocidas de su variante, con el
  mismo despacho por sitio, en lugar de volver al global.
- Meta: que `runTranslated` quede solo con `externalEntries` (la entrada desde el emulador o el RZX) y con los
  aterrizajes de C. Lo que quede se documenta por causa.

### Fase 5: limpieza del runtime

- Si `nextAddress` ya no lo usa nadie más que C, se achican `setNextAddress` e `isNextPC` en
  `SpectrumApplication` / `MiniZX`. Si quedan sin uso, se borran.
- Se regenera el catálogo de los tres juegos y se hace la corrida nocturna de los 27.

## 3. Riesgos y preguntas abiertas

- **Emlyn no hace lockstep desde las fases 1 y 2** (se vio en la Fase 3; esas fases se verificaron solo con Sir Fred y Turbo Esprit). Por bytecode, una parte que se vuelve a cortar llama a la cabeza de su familia (recursión). Por fuente, `$BA29_body` no se descompila: las copias de la Fase 1 no cuentan para el tope de tamaño de una rutina y gastan dos reintentos, y aun sin gastarlos el corte de esa rutina deja una región irreducible. Evidencia y parches de prueba en `fase3/resumen-3b.md`, punto 5. Hasta arreglarlo, el criterio "Emlyn hace lockstep" no se puede cumplir en ninguna fase.
- **JSW y DD "con traducción idéntica"** ya no vale al pie de la letra: sus traducciones de hoy tienen despacho (JSW 24/18, DD 53/34 antes de la Fase 3) y una fase que saca despacho también se lo saca a ellos. El control pasa a ser "no cambia nada más que lo que la fase saca".
- **Presupuesto de duplicación.** Propuesta inicial: 256 bytes Z80 por entrada. Se ajusta con la Fase 0.
- **Duplicar código cambia la fidelidad del fuente**: el mismo Z80 aparece en dos métodos. Los `pc(...)` siguen
  informando la dirección original, así que el lockstep no cambia.
- **Interacción con C.** Si la Fase 0 muestra que la mayoría de las entradas de Sir Fred son aterrizajes
  (causa 2), este plan baja poco en Sir Fred, y conviene reabrir C (retornos no locales como excepción o retorno
  del marco).
- **cojen y los saltos de más de 32K.** Duplicar puede hacer crecer una cabeza de bucle por encima del límite. El
  corte por "Code limit reached" ya existe. Una cabeza no se puede cortar, así que ahí el presupuesto tiene que
  ser 0.
