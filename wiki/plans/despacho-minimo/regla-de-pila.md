# Regla de pila: qué marco de Java ataja un desenrollado (fase 7, P1b)

Fecha: 2026-12-08. Sobre `9eebdcf` (`sirfred-1118`). Investigación y diseño: **no hay código commiteado**. La sonda es un parche
sobre una foto de clases (`nightly/patches/despacho-minimo-f7/`, corridas `nightly/runs/dm-f7-probe2*`).

Marcas: **[V]** verificado en el código o en una corrida; **[I]** inferencia sin medir.

## Resumen

- **La regla propuesta, en tres líneas:**
  1. Todo `CALL` o `RST` a una rutina que puede desenrollar empuja su retorno real: en las cadenas por donde pasa un
     desenrollado, el SP de Java es el del Z80.
  2. Un marco está **vivo** si su retorno sigue en la pila: `SP ≤ max(SP con el que entró, SP antes de la llamada que acaba
     de volver)`. El marco que origina el desenrollado con un `LD SP` se mide solo contra su SP de entrada.
  3. Ataja el primer marco **vivo** que tiene la dirección entre las suyas. Un marco muerto retorna aunque la tenga.
- **Es un cambio chico sobre lo que hay:** las listas por dirección quedan (dicen *dónde* sigue); la pila decide *quién*.
  `returnedFrom` ya es esta regla para un caso (el `RET` del llamado se llevó nuestro retorno).
- **Qué cambia, medido** (sección 4): en los cinco juegos, 2 atajos de 618.000; en la batería, 3 tests. Con los ciclos
  enteros sin la condición prudente, además `renegade128At7C46` (los tres marcos por vuelta) y 21 atajos de Renegade 128.
- **Lo que la regla arregla y hoy nadie ve:** marcos muertos después de un `LD SP` sin desenrollado. Emlyn 6 o 7 por
  partida (6E0E), **Renegade 48K 7 marcos de Java por partida** (F28C; no estaba anotado).
- **Costo:** empujar en 96 llamadas de Sir Fred, 9 de Renegade, 5 de Turbo Esprit, 3 de Manic Miner y 0 de Emlyn; un
  local por método que ataja. A cambio, pasar la comprobación de `returnedFrom` al runtime achica cada llamada que ya
  empuja de 60 a unos 16 bytes (Sir Fred: unos −30 KB) [I].
- **La condición prudente cuesta menos de lo estimado:** Sir Fred 30 direcciones (120 → 90), Turbo Esprit 3, Emlyn 1,
  Renegade 48K 0, Renegade 128 16. Sin ella los cinco pasan el lockstep entero; lo único que rompe es Renegade 128, y
  solo en el anidamiento (3 marcos de Java por vuelta, hasta 95).
- **Fase 5:** opción **A** (sección 8).

## 1. Cómo nace y cómo se ataja hoy un desenrollado [V]

**Nace** (`SpectrumApplication.unwind`, l.86 y l.90):

| quién | cuándo | código |
|---|---|---|
| POP virtual | un `POP` toma un retorno (`planPoppedReturns` desde `poppedCallSites`, y `RoutineFinder`). El `POP` no se ejecuta: queda debido (`unwind(L, registro)`) | `throwAtVirtualPop` (`RoutineBytecodeGenerator` l.837) |
| `LD SP` que descarta retornos | es un POP virtual cuya instrucción es `Ld`: ejecuta el `LD SP` y desenrolla a la siguiente | ídem; su aterrizaje es entrada del emulador (`planEntries`, última línea) |
| `RET` no local | `exitOf(...) == NON_LOCAL`: `unwind(pop())` | `visitingRet` (l.371); los sitios, en `planNonLocalReturns` |
| `JP (reg)` a una continuación no local | `nonLocalReturns.get(pc)` | `visitingJP` (l.589) |
| salto a un ancestro | la rutina tomó el retorno de una llamada de la familia de destino y `ancestorJumps.goesBack` | `tailJump` (l.488) |
| `POP` fuera de toda rutina en un punto de atajo | encadena otro desenrollado | `stopUnwindingHere` (l.657) |
| interrupción | el manejador tocó la dirección interrumpida | `MiniZX.interrupt` (l.157) |

**Se ataja** siempre por dirección (`ownAddress`, l.100): el primer marco, de adentro hacia afuera, que la tiene en la
lista que pasa. Las listas:

| lista | de dónde sale | qué hace el que ataja |
|---|---|---|
| `catchPoints` de la llamada | `catchPointsOfCallsIn`: retornos que un POP virtual tomó (`returnPoints`) y `nonLocalReturnPoints` | en el lugar: `goTo`, o `tailJump` si no es etiqueta suya (`stopUnwindingHere`) |
| `resumeAddress` | la vuelta de la llamada, si es aterrizaje | salta a después de la llamada |
| `leaving()` | aterrizajes (`landingsOf`) sin etiqueta en el método | `tailJump` desde el bloque `unwound` |
| `entriesBackFromUnwinding` | `returnPointsDropped` y aterrizajes con etiqueta | `isOwnAddress` y vuelta al principio (o al envoltorio de `_body`): lo que saca la fase 6 |
| nadie | — | `unwound()` en el emulador y `runTranslated(L)` |

`landingsOf` (l.621) junta tres cosas: destinos de saltos a un ancestro (`AncestorJumps.landings`), vueltas de llamadas que
toma un `RET` no local, y vueltas de llamadas pendientes cuando se tiraron todos los marcos (`callsLeftWithoutFrame`).

**Tres hechos que el plan no tenía:**

1. **El SP de Java no es el del Z80.** `visitingCall` (l.402) empuja el retorno solo si `pushesReturnAddress` (l.799): un
   POP lo toma fuera de sus puntos de retorno, o un plan lo necesita. Si no, el `CALL` es una llamada de Java sin `push`
   y el `RET` un `return` sin `pop`: adentro del llamado el SP de Java queda 2 por encima por cada nivel. El lockstep
   compara SP solo con `-DexactSP`. Sitios que **no** empujan: Sir Fred 218 de 948, Emlyn 54 de 727, Turbo Esprit 27 de
   635, Renegade 80 de 208, Manic Miner 7 de 69. `RST` nunca empuja.
2. **Ya hay una regla de pila en el código:** `returnedFrom` (l.433). Después de una llamada que empujó, si el SP quedó
   dos por encima de donde se empujó, el `RET` del llamado se llevó nuestro retorno y el método retorna. Es "mi marco
   murió" decidido por la pila, sin desenrollado.
3. **Un marco puede correr por encima de su SP de entrada.** La cabeza del bucle principal entra una vez y después
   baja la pila ella misma (`POP`, `LD SP`): BA29 en Emlyn, A368 en Turbo Esprit, 691A en el test de Great Escape. Con
   la regla "SP ≤ SP de entrada" a secas, esos marcos darían muertos en cada atajo (493 en Emlyn, 6137 en Turbo
   Esprit). Por eso la regla usa también el SP de antes de la llamada.

## 2. La regla propuesta

**R1. Pila real donde puede pasar un desenrollado.** `pushesReturnAddress` pasa a ser cierto también cuando el destino
puede desenrollar (`context.mayUnwind`, el mismo conjunto que hoy decide el `if (unwinding())`), y para `RST`. Todo
marco que un desenrollado cruza llega a una rutina que desenrolla, así que entró por una llamada que empujó: su SP es el
del Z80.

**R2. Vivo o muerto.** Un marco está vivo mientras su retorno esté en la pila:

- al volver de una llamada (o de una parte, o de un salto de cola) con un desenrollado pendiente:
  `SP ≤ max(entrada, antes)`, con `entrada` = SP al entrar al método y `antes` = SP antes de esa llamada;
- en el sitio que lo origina con `LD SP`: `SP ≤ entrada`;
- un POP debido cuenta como hecho (SP + 2); el que lo ataja lo ejecuta (`popInto`), como hace hoy `unwound()`.
- **Decisión (8a):** `antes` es el SP antes de la llamada solo en las llamadas que empujaron su retorno; en partes,
  saltos de cola y despachos es la entrada del método, hasta 8b/8c. Con `antes` forzado a la entrada en todos los sitios
  la batería entera pasa (382, solo cambia el texto esperado): ningún test ni juego distingue hoy `antes` de la entrada,
  y no se pudo escribir uno (el marco que subió su pila, Emlyn BA29 reducido, ataja igual porque el desenrollado que
  se le escapa termina en el emulador y vuelve por `runTranslated`). `antes` queda por R2 y su caso está sin prueba.
- **Prueba de `antes` (8b):** `aFrameThatMovedItsStackAboveWhereItEnteredCatchesTheUnwindingOfItsCallAndReturns`. 8010
  pone la pila en FF00 (`LD SP,HL`, por encima de donde entró), llama a 8030, cuyo `RET` vuelve a 801B pasando por
  encima del marco de 803A; 8010 vuelve a poner su pila y retorna a 8003, que llama a 8100. Con `antes` el marco de
  8010 ataja (SP = FF00 ≤ `antes`) y el `CALL 8100` corre en Java. Con `antes` forzado a la entrada el marco da muerto,
  el desenrollado llega al emulador, vuelve a 801B por `runTranslated`, y el `RET` de 8010 deja al emulador en 8003:
  su `CALL 8100` va a una rutina que no es entrada por dirección y falla ("no translated routine at 8100"). Pasa igual
  en `a0462ac` (es de 8a); la condición prudente no tenía que ver. `renegade128At7C46…` sin la condición no distingue
  `antes`: con `antes` forzado pasa.

**R3. Quién ataja.** `ownAddress(entrada, antes, lista)` devuelve −1 si el marco está muerto, aunque la dirección esté en
la lista. Lo demás no cambia: mismas listas, mismo `goTo` / `tailJump`.

**R4. `LD SP` sin retorno grabado** (8c). Todo `LD SP,nn` que no sea "SP como puntero de datos" compara: si el SP nuevo
queda por encima de `entrada`, el marco murió y desenrolla a la dirección siguiente, que ya es entrada del emulador para
los `LD SP` que hoy son POP virtual. No depende de que la exploración haya grabado un retorno descartado.

**Por qué no "ataja el primer marco vivo" a secas** (la formulación del brief): un salto entre rutinas es una llamada de
Java, y los dos marcos comparten retorno. El de adentro está vivo y no tiene la etiqueta; el de afuera la tiene. Hoy
ataja el de afuera con un `goto`; con "el primero vivo" el de adentro tendría que entrar otra vez por despacho. La sonda
lo ve en 3 tests de la batería (`SAME-CHAIN`). Por eso la dirección sigue eligiendo dentro del mismo marco del Z80.

**Por qué no sin R1** (comparar con el SP de Java tal cual): la sonda lo mide (columna J). Con llamadas que no empujan,
un `LD SP,nn` absoluto no se puede comparar con un SP de entrada corrido: en `renegade128At7C46` el marco de adentro
entra con BDFF, el `LD SP,BDFF` lo deja "vivo", y es justo el que hay que matar. Y un POP debido sobre una llamada que
no empujó da muerto al que tiene que atajar (19 claves en la batería).

**Lo que la regla no intenta:** que un marco vivo sin la etiqueta siga "como llamada" desde quien lo llamó (sacaría los
aterrizajes de `runTranslated`). Es la fase 10; la sonda da los casos (`ROOT-PASSED-ALIVE`: 18 atajos en 4 tests).

## 3. La sonda

`sp-probe.patch` sobre `9eebdcf` (179 líneas, no se commitea):

- cada método traducido llama a `probeEnter(dirección, clase)` al entrar y a `probeExit()` en un `finally`; las partes y
  los `_body` heredan el marco de su madre;
- cada `ownAddress` que ataja y cada `unwound()` anotan si el marco que ataja está vivo y si se pasó por encima de
  alguno vivo, con tres medidas: **Z** (SP del Z80 estimado, contando las llamadas que no empujaron), **J** (SP de Java
  tal cual) y **R2** (la regla R2 de arriba);
- `ENTERDEAD`: al entrar a un método sin desenrollado pendiente, cuántos marcos de abajo quedaron muertos;
- `LDSP`: cada `LD SP`, con la profundidad de Java.

Tres variantes, cada una con la batería y los juegos: lo commiteado (`dm-f7-probe2`), sin la condición prudente
(`-nokeep`) y con todos los `CALL` empujando (`-allpush`, que mide R1: ahí Z y J coinciden).

Límites: Z es una estimación cuando el programa recarga un SP guardado como operando inmediato (Turbo Esprit A7C2: da
muertos falsos en 2 tests, que con `-allpush` desaparecen). R2 se calcula con el SP de entrada del último llamado + 2:
para un llamado que entró por salto sobra una palabra.

## 4. Diferencias de la sonda: dónde la regla elige otro marco

### Juegos, traducción commiteada (todos pasan el lockstep entero con la sonda puesta)

| juego | atajos | otro marco con R2 | marcos muertos sin desenrollado |
|---|---|---|---|
| Sir Fred | 188.765 | **2**: `$9F25` se ataja a sí mismo en 8E37 y en EB1F, con el SP por encima de todo lo suyo (son los retornos viejos que el juego deja en su pila) | 241.745 entradas con 1 o 2 marcos muertos; no crecen (profundidad 3 a 35) |
| Emlyn | 805 | 0 (493 de `$BA29` solo con el SP de entrada: hecho 3) | **6E0E: 7, 6 y 6 marcos muertos** al entrar a DD52, las tres partidas; profundidad de Java 6, 11, 16 en 6E0E |
| Turbo Esprit | 127.581 + 282 hasta el emulador | 0 (6137 de `$A368` solo con el SP de entrada) | 2.642 entradas; `$E622` llega a 422 marcos de Java anidados y los suelta de a 3 |
| Renegade 48K | 10.122 + 1 | 0 | **F28C: la profundidad de Java en ese `LD SP` va 3, 15, 22, 29, 36** (7 marcos por partida; 2 o 4 son rutinas muertas, el resto partes y envoltorios) |
| Manic Miner | 291.015 | 0 | 0 |

`dm-f7-probe2/probe-<juego>.out`. Con la sonda, R2 y el SP de entrada coinciden en Sir Fred, Renegade y Manic Miner.

### Batería, traducción commiteada (368 tests; 77 con algún desenrollado)

| qué pasa | atajos | tests |
|---|---|---|
| el mismo marco | 1.552 | — |
| el mismo marco, pero solo con R2 (marco que subió su pila) | 340 | `greatEscape691A…` y los de `LD SP` del bucle principal |
| **el que origina se ataja a sí mismo estando muerto** | 6 | `aCalleeJumpingBackIntoItsCallersCodeReturnsThroughTheCallersRet`, `aReturnPoppedDeepInsideACallIsAnAbandonmentOfThatCallsFrameWhateverTheStackDidSince`, `aRoutineReenteredThroughATailJumpAfterTakingAndPushingBackItsReturnRecurses` |
| muerto solo para la estimación Z (desaparece con `-allpush`) | 24 | `aLoopComesBackAtTheReturnsOfItsCalls…`, `membersOfALoopWhereAJumpBackLands…`, `theReturnOfACallAPartWentOutThrough…` |
| llega al emulador | 50 | interrupciones (16), `LD SP` (6), y los que pasan por encima de un marco vivo (18, fase 10) |

En los tres tests de la tercera fila, hoy el código del que llamó corre anidado dentro del llamado (el caso de Rainbow
Islands D44C que nombra `leavesJavaFrames`). Con la regla el llamado retorna y sigue quien llamó: un marco de Java
menos. Son los esperados que cambian en 8a.

### Sin la condición prudente (`-nokeep`)

- **`renegade128At7C46…`:** el marco que ejecuta `LD SP,BDFF` se ataja a sí mismo 6 veces, muerto las 6 por el SP de
  entrada; la profundidad en 7C46 va 4, 7, 10, 13, 16, 19 y el test falla con "22 translated routines nested in Java
  for 1 words". Con R2 en el sitio que origina (solo SP de entrada) retorna, y ataja el de afuera, que está vivo.
  `renegadeF28C…` hace lo mismo (4 atajos).
- **Renegade 128 entero** (111.690 cuadros): el lockstep pasa igual, porque no mira el anidamiento, pero el marco que
  ejecuta el `LD SP` se ataja a sí mismo, muerto también con R2, **21 veces**, y la profundidad de Java en 8011 pasa de 3–9
  (con la condición) a 6–90, y en 7C46 de 4–14 a 4–95. Es la lista exacta de lo que 8a tiene que cambiar para 8b. Con la
  condición, sus 96.319 atajos dan el mismo marco.
- Sir Fred, Emlyn, Turbo Esprit y Renegade 48K pasan el lockstep entero y la sonda da **los mismos atajos** que con la
  condición, sin más anidamiento: en esos juegos la condición prudente no evita nada.
- Batería: una sola falla al ejecutar (Renegade 128) y una de texto (`membersOfALoopWhereAJumpBackLands…`, que afirma
  la condición).

### Con todos los `CALL` empujando (`-allpush`, mide R1)

- Batería: **2 fallas nuevas al ejecutar**, las dos por lo mismo: `aCallWithInlineDataInARewrittenRegionsCopySpansItsData`
  y `aReturnAddressPoppedInAnotherBanksCopyIsTheOriginalAddress`. Un `CALL` en una copia (región reescrita, banco)
  empuja la dirección de la copia (HL=4003 por 8044; IX=4003 por C003). `loadPoppedReturnAddress` ya usa
  `originalAddress`; el `push` de `visitingCall` no. Es un hueco de hoy para toda llamada en una copia que empuje.
- Z y J coinciden en los 1.964 atajos. No queda ningún muerto de estimación.
- Juegos: Sir Fred, Emlyn, Renegade 48K y Manic Miner pasan el lockstep entero empujando en **todas** las llamadas, con los
  mismos atajos y los mismos veredictos que la traducción commiteada (Turbo Esprit no se corrió en esta variante).

## 5. Matriz de casos

Tests de `RecordedProgramTests` (y `RoutinesTests`); sonda sobre la traducción commiteada (`probe-battery-v1b.out`).
"Igual" = la regla elige el marco de hoy.

| caso | tests (con desenrollado) | ejemplo | sonda | qué pide a la regla |
|---|---|---|---|---|
| datos después de un `CALL` | 14 (3) | `aRoutineThatSkipsTheDataAfterItsCallReturnsPastIt` | 16 atajos, igual | nada: la vuelta corrida no desenrolla; en una copia, el hueco de `originalAddress` |
| `PUSH` + `RET` | 11 (0) | `aRetAfterPushingAnAddressJumpsThere` | sin desenrollado; 1 test entra con un marco muerto | nada: el `RET` toma un dato propio, el marco sigue vivo |
| `EX (SP),HL` | 4 (1) | `anExchangeWithTheTopThatPutsBackTheReturnAnotherExchangeTookIsThatReturn` | 2 igual, 24 al emulador | nada: cambia el valor del retorno, no el SP |
| interrupciones | 14 (10) | `anInterruptHandlerThatPopsTheInterruptedAddressGoesBackToTheMainLoop` | 24 igual; 16 al emulador con marcos | `interrupt()` empuja de verdad solo si `pushesInterruptReturns()`: tiene que empujar siempre que el manejador pueda desenrollar. Sigue saliendo por `StackException` |
| `LD SP,nn` | 22 (14) | `resettingTheStackReturnsTwoLevels`, `greatEscape691A…` | 392 igual, 68 solo con R2, 6 al emulador | R2 con `max`; R4 para los que no tienen retorno grabado |
| SP como puntero de datos | 18 (4) | `renegade128At9792DrawsASpriteWithTheStackAsItsPointer` | 2 igual; 12 entradas con marcos "muertos" que no lo están | **no comparar mientras el SP apunta a datos**: R4 no se aplica a `LD SP,HL` / `LD SP,(nn)` ni a los `stackSwitches`. En los juegos son los `LD SP` más corridos: Emlyn 75.939 veces por sitio (9698 a 9701), Turbo Esprit 419.904 (86E1, 8749) |
| dos pilas, corrutinas | (en el anterior) | `zynaps8D60SwitchesBetweenTwoStacksThatSaveEachOther`, `targetRenegadeC461…` | entradas con marcos "muertos" | comparar solo dentro de una pila: `switchStack` / `leavingStack` guardan y reponen el SP de entrada [I] |
| truco de pila por código mutante | 8 (3) | `aRewrittenCallWhoseTargetPopsItsReturnAddressReturnsToTheCallerOfTheCall` | 10 igual | `executeMutantCode` ya empuja y ataja con `ownAddress(retorno)`: pasa a la misma firma |
| bancos paginados | 9 (3) | `renegade128At7C46…`, `aReturnAddressPoppedInAnotherBanksCopyIsTheOriginalAddress` | 286 igual con la condición; sin ella, el caso de la sección 4 | la regla; y empujar la dirección original |
| el llamado descarta su retorno y salta | 19 (14) | `twoPopsOfReturnAddressesUnwindTwoLevels` | 564 igual, 4 "se ataja muerto", 20 muertos solo de estimación | el que origina no se ataja si está muerto (los 3 tests de la sección 4) |

Las cuentas de tests por caso las sacó un subagente por nombre y por opcode; son aproximadas.

## 6. Costo

**Bytes** [V salvo donde dice]:

| | Sir Fred | Emlyn | Turbo Esprit | Renegade | Manic Miner |
|---|---|---|---|---|---|
| llamadas que ya empujan / que no | 730 / 218 | 673 / 54 | 608 / 27 | 128 / 80 | 62 / 7 |
| las que **pasan a empujar** (R1) | 96, en 35 métodos | 0 | 5 | 9 | 3 |
| métodos que atajan (un local `entrada`) | 69 | 10 | 126 | 14 | 14 |
| sitios `ownAddress` / `isOwnAddress` | 84 / 26 | 27 / 4 | 358 / 27 | 41 / 5 | 44 / 7 |
| método más grande | 17.368 | 33.588 | 16.352 | 7.620 | 22.537 |

- Una llamada que empuja ocupa hoy **60 bytes** más que una que no (el `push`, dos `SP()`, la resta, las dos
  comparaciones de `returnedFrom`). R1 con la forma de hoy: Sir Fred +5,8 KB (1,7 %), el resto menos de 600 bytes.
- El local `entrada`: 5 bytes por método que ataja; pasarlo y pasar `antes`: 2 a 4 bytes por sitio. Sir Fred: menos de
  1 KB.
- `$BA29_body` de Emlyn (33.588, el que manda en la fase 4) **no cambia**: Emlyn no tiene llamadas que pasen a empujar,
  y tiene 27 sitios de atajo en toda la clase.
- **Se puede salir ganando** [I]: `returnedFrom` como llamada al runtime (`int antes = call(retorno)` y
  `if (returned(antes)) return;`) deja la llamada que empuja en unos 16 bytes. Sir Fred: 730 × 44 = −32 KB (−9 %);
  Emlyn −30 KB. Cambia el texto de todo test con una llamada que empuja: es para decidir en la parada.
- `-allpush` (todas, no solo R1) es la cota de arriba, en bytes de clase: Sir Fred 634.487 → 659.944 (+4,0 %, 117 por
  sitio contando frames y constantes; `$9F25_body` 17.371 → 18.658), Renegade +3,1 %, Manic Miner +1,6 %, Emlyn +0,6 %
  (`$BA29_body` igual, 33.586, con sus 2 `goto_w`).

**Qué se borra a cambio:**

| qué | dónde | cuándo |
|---|---|---|
| la condición prudente y la lista `parts` | `foldJumpCyclesIntoTheirHeads` (l.230 a 234) | 8b |
| tareas como partes: la salida de la parte en `tailJump`, `isJumpMember`, `returnsOfCallsInTakenByNonLocalReturns(…, true)`, `inOwnPart` en `leaving` | `RoutineBytecodeGenerator`, `RoutineManager` | 8b, si la fase 4 no las necesita por tamaño (decisión I) |
| las exclusiones de pila de la regla nueva de entradas | `ControlFlowStructuring` (fase 5) | 8b |
| `splitAtEntriesFromOutside`, `followsAVirtualPop`, `reachesOnlyItsOwnTail` (unas 45 líneas) | `RoutineManager` | 8b, si la regla nueva sin exclusiones las cubre (sección 8) |
| `loadPoppedReturnAddress` y la mitad de `pushesReturnAddress` [I] | `RoutineBytecodeGenerator`, `RoutineManager` | 8a: el POP debido lo ejecuta el runtime |
| `ownAddress(int...)` sin pila, `isOwnAddress(int...)` | `SpectrumApplication` | 8a y fase 6 |

Lo que **queda** por dirección: las listas (qué etiqueta es cada aterrizaje, M4) y `unwound()` en el emulador.

## 7. Fase 8: subfases y tests

Cada una commiteable sola. Batería, lockstep de los juegos de cada fase y `depth.sh`; además la sonda de esta fase
sobre la foto de clases, que tiene que dar 0 atajos en marcos muertos.

- **8a-0 (fix, antes y aparte).** Un `CALL` en una copia empuja la dirección original.
  - Test en rojo sobre el código de hoy [I]: un `CALL` dentro de una región reescrita, a una rutina que hace `POP HL` /
    `PUSH HL` / `RET` y lee HL. Si no se puede poner en rojo sin R1, va dentro de 8a.
  - Pendiente, fuera de 8a-0: una continuación corrida en una copia (el llamado hace `POP HL; INC HL; JP (HL)`) se
    sigue perdiendo, porque el armado de la copia no ve `callContinuations`, que está por el sitio original.
- **8a. El marco que ataja se identifica por la pila** (R1, R2, R3).
  - Runtime: `ownAddress(entrada, antes, lista)`; el POP debido se ejecuta al atajar. Generador: `afterInvoke` pasa los
    dos SP; `pushesReturnAddress` suma `mayUnwind`; `RST` empuja.
  - Tests en rojo primero: los tres de la tercera fila de la batería, con la afirmación de marcos apretada (el llamado
    ya no queda debajo de quien llamó); uno nuevo con una rutina activa dos veces donde la de adentro pierde su retorno
    y la dirección es de las dos (hoy ataja la de adentro); uno con un marco que subió su pila y ataja (Emlyn BA29
    reducido): tiene que seguir verde.
  - Esperados que cambian: todo texto con `ownAddress(` (gana dos argumentos) y las llamadas que pasan a empujar.
  - Contador: ninguno de despacho. M6: no sube.
- **8b. Fuera la condición prudente.**
  - Test en rojo primero: `renegade128At7C46…` sin la condición (hoy falla al ejecutar) y `renegadeF28C…`.
    `membersOfALoopWhereAJumpBackLands…` pasa a afirmar que las tareas son código de la cabeza.
  - La fase 5 separa también las regiones encabezadas por un aterrizaje; ahí se decide `splitAtEntriesFromOutside`.
  - Contador: M1 Sir Fred 120 → 90, Renegade 128 96 → 80, Turbo Esprit 84 → 81, Emlyn 76 → 75 [V, `-nokeep`]; con la fase 5 sin exclusiones,
    lo que ella mida. `$9F25_body` de Sir Fred pasa de 17,4 KB a 28,2 KB [V]: se mira con la fase 4.
- **8c. `LD SP,nn` mata los marcos que deja atrás** (R4).
  - Tests en rojo primero: `LD SP,nn` + `JP` al menú desde tres llamadas de profundidad, repetido: la cantidad de marcos
    de Java al llegar es constante (Emlyn 6E0E / 6E59; hoy crece de a 6). El mismo con la forma de Renegade F28C.
    Uno con `LD SP,HL` como puntero de datos: no desenrolla.
  - Contador: M6. Emlyn 2, 8, 14, 20 → constante; Renegade 48K 3, 15, 22, 29, 36 → constante. M3: +1 por cada `LD SP,nn`
    que hoy no es POP virtual (la dirección siguiente pasa a ser entrada del emulador) [I].
- **8d (opcional, se decide con la fase 10).** Un marco vivo que no tiene la etiqueta no sale hasta el emulador: quien lo
  llamó ve que el retorno de su llamada sigue en la pila y sigue ahí con una llamada. Saca aterrizajes de
  `runTranslated`.

**Neto** [I]: 8a +10 a +20 (runtime y dos argumentos) menos `loadPoppedReturnAddress`; 8b −15 a −60 según
`splitAtEntriesFromOutside` y las tareas como partes; 8c +5 a +10. Los techos de `RoutineBytecodeGenerator` y
`RoutineManager` no se pasan: lo nuevo de 8a va en `SpectrumApplication` e `InstructionsBytecodeGenerator`.

## 8. La regla de pila y la decisión de la fase 5 (A, B o C)

- La regla vieja (`splitAtEntriesFromOutside`) parte después de un POP virtual o de un retorno descartado: hace método
  propio de la continuación que el que ataja llama con `tailJump`. **La regla de pila no elimina esa necesidad**: sigue
  habiendo una continuación en código de otra rutina. Lo que elimina es la razón de las exclusiones de la regla nueva:
  con el marco identificado por la pila ya no importa de qué rutina es la cabeza de la región.
- Por eso **A**: quedan las dos hasta 8b, dicho explícitamente. En 8b la nueva pierde las exclusiones; si entonces parte
  todo lo que parte la vieja (los 32 cortes de la batería, 14 de Sir Fred, 5 de Turbo Esprit, 1 de Emlyn), la vieja se
  borra. Si no, queda anotado cuáles y por qué.
- **B** agrega a la nueva una excepción que 8b vuelve a sacar. **C** es 8b sin 8a: el cementerio ya dice que separar una
  región encabezada por un aterrizaje con la regla de hoy rompe dos tests al ejecutar.
- Dato nuevo para esa decisión: la vieja corre antes de `planEntries` y del plegado, la nueva después. Que la nueva la
  cubra depende también del momento, no solo de la regla de pila [I]. No se midió: la fase 5 no está en `9eebdcf`.

## 9. La alternativa: quedarse con la condición prudente

| | con la condición (hoy) | sin ella (`-nokeep`, medido) |
|---|---|---|
| M1 Sir Fred / Turbo Esprit / Emlyn / Renegade / Renegade 128 | 120 / 84 / 76 / 49 / 96 | 90 / 81 / 75 / 49 / 80 |
| M2 | 231 / 189 / 159 / 107 / 186 | 200 / 191 / 158 / 109 / 194 |
| `switch` | 32 / 20 / 7 / 9 / 13 | 10 / 17 / 6 / 9 / 8 |
| método más grande de Sir Fred | 17.371 | 28.222 |
| lockstep entero | los 5 | los 5 |
| marcos de Java que se pierden | Emlyn y Renegade 48K (por `LD SP`, sección 4) | además Renegade 128: 3 por vuelta, hasta 95 |
| batería al ejecutar | 0 fallas | 1 (`renegade128At7C46…`) |

- Quedarse cuesta **30 direcciones en Sir Fred, 16 en Renegade 128** y casi nada en el resto; el plan estimaba 45 en Sir Fred.
- Además quedan: las exclusiones de la fase 5 (8 regiones de Sir Fred y 6 de Emlyn, del brief), las tareas como partes
  (decisión I), y los marcos muertos de Emlyn y de Renegade 48K (M6), que no dependen de la condición sino de R4.
- Camino intermedio [I]: solo 8c (R4, con R1 para esos métodos), sin tocar quién ataja. Arregla M6 y deja la condición.

## 10. Preguntas para la parada 3

1. **¿Empujar el retorno en toda llamada que puede desenrollar (R1)?** Es menos "programa de Java" en 96 sitios de
   Sir Fred; sin eso la regla no se puede decidir con el SP (sección 2).
2. **¿`returnedFrom` al runtime?** Baja el tamaño de todos los juegos y da margen a la fase 4, pero cambia el texto de
   casi todos los tests con llamadas.
3. **8c: ¿todo `LD SP,nn` compara, o solo los que la exploración marcó?** Lo primero arregla Emlyn y Renegade sin
   depender de la grabación; suma una entrada del emulador por sitio.
4. **8d ahora o con la fase 10.**
5. **Renegade 48K pierde 7 marcos de Java por partida** con lo commiteado. ¿Se anota como hueco conocido hasta 8c, como Emlyn?
6. **Turbo Esprit `$E622` anida 422 marcos de Java.** No es de esta fase; falta mirar si es recursión del juego.

## 11. Cómo se reproduce

- Parche y scripts: `nightly/patches/despacho-minimo-f7/` (`LEEME.txt`).
- Corridas: `nightly/runs/dm-f7-probe2` (commiteado + sonda), `dm-f7-probe2-nokeep`, `dm-f7-probe2-allpush`. En cada
  una: `probe-battery-*.out`, `probe-<juego>.out`, `summary.txt`.
- `an.py probe-<juego>.out` resume un juego; `matrix2.py probe-battery-v1b.out` da la matriz.
