# Fase 4 completa: ganchos de grabación baratos

## Qué cambió

**4a. Gancho de fetch (`RemoteZ80Translator.footprint`).**
- Ya no hay un `int[]` por instrucción. `recordVersion` recibe la memoria, la dirección y el largo, y copia los bytes
  solo cuando la dirección es nueva o sus bytes difieren de la primera versión. La comparación es
  `Arrays.equals` por rangos; cuando la instrucción cruza FFFF compara contra la copia, como antes.
- `recordVersion` devuelve el largo de la primera versión. Con eso, el gancho guarda `pendingNext` (la dirección
  siguiente al sitio) y ya no hace `codeBytes.get(pendingAddress).length` en cada instrucción. `pendingSite` sigue
  siendo el sitio que recibe `exploreUntakenBranch`.
- `combine` usa el mismo `recordVersion` (fuente = los bytes de la otra huella, desde 0).
- Rama de bancos: compara contra la memoria en lugar de contra la copia. Sigue alocando una copia por instrucción,
  igual que antes: sin esa copia el archivo pasaba su techo de cerco (572), y `computeIfAbsent` cambiaba el orden
  de inserción del mapa (pone el nodo nuevo al frente del balde) y con eso los bytes de la huella de Renegade 128.
- `fixedStoreTargets` (4a.3) no se tocó: el plan lo condiciona a un perfil posterior.
- Se borró `emulateRecording`, que no lo llamaba nadie (ni el repo ni las herramientas del nightly).

**4b. `StackAnalyzer`.**
- `entries` y `depthDependentSlots` pasan de `HashMap` a arreglos de 0x10000. `copyEntries`/`restoreEntries` usan
  `Arrays.copyOfRange`/`System.arraycopy`. El único recorrido entero (`visitingRet`, cuando una interrupción tiró la
  dirección interrumpida) recorre el arreglo desde SP.
- Los dos visitantes anónimos de `beforeExecution` y `afterExecution` son campos `private final transient`
  (`before`, `after`). `afterExecution` desaparece: el `ExecutionListener` llama `instruction.accept(after)`.
  Un `StackAnalyzer` deserializado no ejecuta (sus otros campos `final transient`, como `entries` y los listeners,
  ya quedaban en `null`).
- 4.4: `slotsAdded[s]` guarda cuántos `returnSlots` de la casilla `s` ya se agregaron a `layoutCallSites`; el POP
  sobre una casilla de interrupción solo hace `addAll` cuando ese número cambió. Se limpia en `forgetLearned`, junto
  con `returnSlots` y `layoutCallSites`. No hay otro `remove` sobre `returnSlots`.
- 4.5: `lastTopAt[pc]` guarda el último push encontrado arriba en esa instrucción; se saltea el `put` repetido en
  `dataOnTopAt`. Arranca en −1 y se limpia en `forgetLearned`.
- La cadena de `instanceof` de `readingStack` (4b.6) no se tocó.
- Todo lo nuevo o cambiado es `transient`: lo serializado conserva campos, tipos y contenido.

**Endurecimiento pedido en la revisión de la fase 3** (`membershipChanged()` cuando `growBlockTo` agranda un
bloque): no se agregó. `ExecutionTracker` no se instancia en ningún lado, y las otras rutas de `growBlockTo`
(`RangeHandler.retrieveAppropriatedBlock`, por `getAppropriatedBlockFor`) tampoco tienen llamadores. En la rama
no-Unknown de `Routine.addInstructionAt` ningún bloque crece: solo se fusionan rutinas, por `addBlock` y
`removeBlocks`, que ya invalidan. Llamarlo ahí en cada instrucción tiraría la memo de `findRoutineAt` sin motivo.

## Tests (`RecordedProgramTests`)
- `aPopWhereInterruptsWerePushedKeepsTheReturnOfEveryCallUnderIt`: dos `CALL` desde sitios distintos a la misma
  profundidad, con interrupciones cada 6 instrucciones y un `PUSH BC; POP BC` en la casilla de la interrupción.
  `layoutCallSites` tiene que tener `INTERRUPT`, 8007 y 800A. Mutación verificada: con `slotsAdded[s] == 0` como
  condición, falla (falta 800A).
- `anInstructionRunWithDifferentPushesOnTopKnowsThemAll`: la misma instrucción corre con dos pushes distintos
  arriba. Mutación verificada: con `lastTopAt[pc] == -1` como condición, falla.
- Los dos pasan con el código viejo (son guardas de un cambio de representación).
- Batería (`runs/vel-f4/battery.out`): `OK (414 tests)` (412 + los 2 nuevos).

## Verificación byte a byte (`runs/vel-f4` contra `runs/dm-ri`)
Las huellas se recalcularon todas en frío: `work/target/footprints` y `controls/target/footprints` de `vel-f4` son
directorios nuevos, no el enlace a `nightly/footprints` (además, la clave cambia porque cambian los bytes de
`StackAnalyzer` y `RemoteZ80Translator`). El directorio compartido no se tocó.
- 15 clases (14 juegos con Bomb Jack, más `controls/JetSetWilly.class`): las 15 idénticas byte a byte.
- Líneas `ENTRY|CUT|LOOP|RT|JUMP CYCLE`: el mismo conjunto en los 14 logs más JSW. Solo cambia el orden de algunas
  `LOOP`, igual que entre `dm-ri` y `vel-f3b` (por ejemplo, Rainbow Islands 21 líneas allí y 24 aquí, Sir Fred 8 y 4).
- Últimos cuadros y `STOP`: idénticos en los 13 locksteps, todos con `rzx finished`.

## Huellas
Herramienta nueva en el nightly: `FootprintDump.java` (`key <rzx> <inicio>` da la clave que calcula el classpath;
`dump <.ser>` escribe la huella como texto canónico, con mapas y conjuntos ordenados y los objetos por sus campos
serializados). Las huellas viejas son las de `nightly/footprints` con la clave del código de `vel-f3b`.
- 15 grabaciones (las 13 de los juegos de una sola grabación, Bomb Jack, y Target Renegade tomada del banco): el
  volcado canónico es **idéntico** en las 15. Emlyn combina cuatro grabaciones y no entra en la cuenta (su clase es
  idéntica).
- Byte a byte **no** son iguales, pero tampoco lo son dos huellas del código viejo con la misma clave: Rainbow
  Islands de `vel-f3b-bench` contra la de `nightly/footprints` difiere en 189 bytes, con el volcado idéntico.
  - Un motivo: `AbandoningRet` contiene un enum, cuyo `hashCode` es el de identidad; el orden de ese conjunto cambia
    en cada JVM, y con él qué `Integer` se escribe completo y cuál como referencia.
  - Los 8 bytes que difieren en todas son el `serialVersionUID` de `StackAnalyzer`, que cambia porque se borró el
    método público `afterExecution`. No importa: la clave también cambia, así que una huella vieja nunca se lee
    con el código nuevo.

## Líneas
- `StackAnalyzer.java`: +230 / −230 (neto 0; sin contar la reindentación de los visitantes, +44 / −44). 740 líneas.
- `RemoteZ80Translator.java`: +24 / −24 (neto 0). 571 líneas, techo 572.
- Código de producción: neto 0. Tests: +20.
- Lo que se reusó: `recordVersion` para los dos usos (gancho y `combine`), `Arrays.equals` por rangos, y el patrón de
  campos `final transient` de `forgetOverwritten`/`readByAddress` para los visitantes.
- cerco (copia en `runs/vel-f4-cerco`): ningún hallazgo nuevo. En `routines` se resuelven los dos largos de método
  (`beforeExecution` 168 sobre 158 y `afterExecution` 68 sobre 54); en `translator` se resuelve uno. Sigue el largo
  de archivo de `StackAnalyzer` (740 sobre 695), que ya estaba.

## Medición
Pared en s / RSS en MB, con `bench.sh`, intercalado: antes = `runs/vel-f3b-bench` (código de la fase 3, igual a
HEAD), después = `runs/vel-f4-bench`. Cada paso toma todos los turnos; la otra sesión corrió entre pasos, no durante.
Salida en `runs/vel-f4/bench.out`.

| | TR frío | TR tibio | Sir Fred frío | Sir Fred tibio | Rainbow frío | Rainbow tibio |
|---|---|---|---|---|---|---|
| Antes | 81.9 / 737 | 8.7 / 716 | 83.4 / 750 | 26.3 / 696 | 312.2 / 721 | 14.5 / 735 |
| Después | 59.6 / 725 | 9.0 / 728 | 48.1 / 814 | 26.1 / 689 | 201.1 / 740 | 15.7 / 711 |

- En frío, que es lo que la fase ataca: Target Renegade −27 %, Sir Fred −42 %, Rainbow Islands −36 %.
- En tibio no cambia nada (la huella se lee del disco y no corre ningún gancho): las diferencias son ruido.
- El RSS no sube de forma apreciable. Los cuatro arreglos de 0x10000 suman 1 MB por `StackAnalyzer`, y hay uno por
  rama explorada.
