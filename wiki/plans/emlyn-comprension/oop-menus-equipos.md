# Experimento: menús y equipos de Emlyn a objetos (paso 2 del plan)

Fecha: 2026-12-19. Sigue a `oop-pantalla.md` con la misma técnica (clases vista sobre la memoria, reloj `Z80Code`, devolver la salida), sobre la misma copia (`translator/src/annotated-oop`). No hay nada commiteado. Lo hizo Opus.

## Resultado

Quedaron sin registros el texto empaquetado del menú (desempaquetar y empaquetar), toda la impresión del menú (la letra de 6 píxeles, textos, números, nombres y rótulos), el camino jugar → preparar partido → resultado (`prepareMatch`, `handleMatchResult`), los planteles de los 8 equipos (copia al partido, vuelta de energía, goles, partidos, suplentes, recuperación de forma) y la tabla de la liga (`updateLeagueTable`). El motor de páginas del menú, las pantallas de equipo y de formación y los controles siguen en el juego (ver Lo que queda).

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` con `ranges14` (`ranges9` + los rangos de abajo) | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 |
| Registros sueltos distintos | 8.511 cuadros contra 6.634 (+1.877; ver abajo) |
| Fuzz de menú (`OopFuzz -Dmenu`, nuevo) | 24 entradas, JVM nuevas, 0 diferencias (ver Verificación); cubre todo lo alcanzable salvo `$7072-$709B`, que no está convertido |
| Regresión (`-Dball`, `from=9E36`, `A594`, `A65F`, `-Ddraw`, `-Dtask`, `-Dslot=7`, `-Droles`) | 0 diferencias |
| Mutantes | 31 de 31 detectados |
| `live.py` | todas las salidas nuevas exactas o muertas |

## Alcance

| Tramo | Qué es | Estado |
|---|---|---|
| `$631C-$638E` | desempaquetar: 3 letras en 2 bytes, alfabeto en `$62FC` vía `$6320`, corta en `!` | `MenuText.unpack`, `unpackToBuffer`, `unpackLengthC` |
| `$638F-$63B8` | empaquetar `TEXT_BUFFER` | `MenuText.pack` |
| `$63B9-$63FD` | nombre de jugador, texto empaquetado, recortado, rótulo (minúsculas salvo la inicial) | `MenuText.printPackedName/Text/TextTrimmed/LabelAt/Label` |
| `$5CDD-$5D75`, `$5DAD-$5E1B` | imprimir: letra en la posición del menú (`$5C1E`), 13 y 8, la máscara, el atributo, cifras decimales | `MenuText.print`, `drawGlyph`, `printText`, `digits`… |
| `$7204-$7216` | texto hasta `!` (con posición) | `MenuText.printTextAt`, `printTextUntilBang` |
| `$6D09-$6DD7` | planteles: copia de la formación al partido, recorrer los 11, energía ↔ forma | `Squad` |
| `$6E5C-$6EEF` | `prepareMatch` | `Match.prepare` |
| `$6E11-$6E59`, `$6FE5-$7020`, `$709C-$70CE`, `$7143-$7155` | `handleMatchResult`, los pasos para los dos equipos, suplentes, recuperación de forma | `Match.result`, `Squad.forBothTeams`, `ensureNumber`, `recoverFitness` |
| `$7021-$7080` | `updateLeagueTable`: puntos, diferencia de gol + 0x80, goles, cuentas de a nibble | `Competition.updateTable` |
| `$7081-$709B` | `storeResultInFixture` | sigue en el juego (`code.call`) |

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `MenuText` | — | 724 | nueva: el texto empaquetado y toda la impresión del menú |
| `Squad` | — | 412 | nueva: los 8 planteles (`$76CA`/`$774A` + 0xD0 por equipo, punteros `$6A19-$6A23`) |
| `Competition` | — | 132 | nueva: el renglón de cada equipo en `TEAM_LIST` y la tabla |
| `Match` | 251 | 565 | `prepare()`, `result()` y sus ayudantes |
| `Z80Code` | 123 | 167 | `tail()`, el +7 de `CALL cc` tomado en `exit`, las regiones nuevas |
| `Emlyn` | 31.602 | 29.177 | 24 adaptadores de una línea; 722 → 685 métodos; campos `text`, `squad`, `competition` |

- **`MenuText` y no `Screen`:** `Screen` es el dibujo del partido desde la ISR (orden de sprites, código generado, cancha); el menú tiene su propia letra, su posición de impresión y su alfabeto empaquetado, y no comparte nada con eso.
- **`Squad` y no `Match`:** `Match` es el partido en curso; los planteles son las tablas permanentes de los 8 equipos que el menú edita y que el partido solo copia al empezar y devuelve al terminar.
- **`Competition` y no `Squad`:** la tabla de la liga es un renglón por equipo en `TEAM_LIST` (`$7602`, 16 bytes con el nombre), no los jugadores.
- `prepare` y `result` fueron a `Match` (existente): son el principio y el fin del partido.
- Valores puros como enum: `Squad.Each` (qué hace con cada jugador: `FITNESS_OR_FULL`, `COPY_BACK`, `ADD_AND_CLEAR`, `COUNT`) y `Squad.Step` (qué paso corre sobre los dos equipos: `FITNESS_BACK`, `GOALS`, `MATCHES`, `SUBSTITUTES`). Cada constante lleva su PC: la dirección a la que salta el `JP (IX)` / `PUSH DE; RET` original, así el reloj queda igual. Es el patrón del paso 3 del plan.

## Lo que el código deja ver

```java
void updateTable() {
   if (league == 0) return;
   ...
   if (home == away) { draw(second, …); draw(first, …); return; }   // un punto
   tally(winner, 0x0011, conceded, scored);                         // jugados+1, ganados+1
   points += mem(POINTS_FOR_WIN);
   tally(loser, 0x0110, scored, conceded);                          // jugados+1, perdidos+1
}
```

El texto empaquetado: `palabra = c0 | c1 << 5 | c2 << 10`, la tercera con 6 bits; la letra 30 es `!` y corta. `CALL $162C` es un trampolín `JP (HL)` de la ROM y `$03F4` un `JP (IX)`: en Java son el `switch` del enum.

## Registros sueltos: prueba de vida

8.511 cuadros contra 6.634. Comparando los frame logs con el de HEAD: 0 cuadros dejaron de ser sueltos; los nuevos caen en la ISR de la ROM (`$0030-$003F`, 925), adentro del dibujo de la letra (`$5D90` 456, `$5E00` 106, `$5DF0`, `$5E10`, `$5DA0`…), y en `$22B0`/`$22C0` (la dirección de píxel de la ROM que llama `drawGlyph`). Es la interrupción cayendo en medio del código reescrito, que no lleva A-L: lo que el lockstep compara (PC, R, IX, IY, alternativos) sigue exacto.

`live.py` sobre todas las salidas nuevas (`jp=162C=631C/637C jp=03F4=6D85/6D7C/6D7F/6FF4`):

- `printChar` (`$5D55`) devuelve BC, DE, HL, IX como los encontró; A y F, los del original (fuzz con `-Dregs=A,F,…`).
- `digits` (`$5D0B`): A, D, E exactos. `digitsBlankZero`: A, F, E. `printText` (`$5CF9`): BC, DE, A, F. `untilEnd` (`$7210`/`$7215`): HL, C, A, F.
- `unpack` (`$6378`/`$637B`): A, F, B, C, D, E, H, L. `pack` (`$63B8`): B, D, E, H, L; A, C, F muertos.
- `prepare` (`$6EEF`): A, B, C, D, E, H, L y los alternativos (los `EXX` del original con el juego principal exacto antes de cada uno).
- `result` (`$6E59`), `recoverFitness` (`$70CE`), `updateTable` (`$7071`/`$7080`): los vivos según `live.py` los pone Java; el resto, muerto.
- `CALL $5D7F`, `$5D9E`, `$633F`, `$6259`, `$5DAD` aparecen como salidas pero son internas: el código Java las cobra él mismo.

## Verificación

1. `oop-vtanda.sh` en cada tramo (`ranges10` a `ranges14`): PASS en todos; el último, 8.511 sueltos.
2. Fuzz: `OopFuzz -Dmenu=<memDump del cuadro 30000> -Dentry=<método>`, nuevo. Llama al método sobre la imagen con el estado al azar: `-Drandom` (rangos), `-Dpointer` (HL, DE), `-Dregs` (los registros que compara además de lo estricto), `-Dteams` (formaciones barajadas, “COMPUTER” como dueño, fixture, modos), `-Dstrict` (hash en cada lectura de opcode de PC, IX, IY y alternativos), `-Dwindow`, `-Dstop`, `-DeValues`, `-DaValues`, `-DbcMax`, `-DpositionAtHL`, `-DemulateTurn` (emula `$6FEA`, que la fuente anotada nunca tradujo porque solo se llega con `PUSH DE; RET`). Los alternativos se sortean en cada corrida.
   - Tanda final en JVM nuevas: `unpackTextToBuffer`, `unpackTextOfLengthC` (también con `-DswapAt` en las 75 instrucciones), `packTextFromBuffer` 20.000 c/u y `prepareMatch` 5.000, semilla 14, con el arreglo del alfabeto; `handleMatchResult` 5.000 (semillas 11 y 13); `recoverSquadsFitness`, `updateLeagueTable` 20.000; las 17 entradas de impresión 2.000 c/u (las largas imprimen cientos de letras por corrida): 0 diferencias. Cobertura: 195 de 195 en la impresión, 66 de 66 en la liga, el resto completo salvo `$7072-$709B` (no convertido).
   - Regresión, 20.000 semilla 12: `-Dball`, `-Dfrom=9E36`, `-Dfrom=A594`, `-Dfrom=A65F`, `-Dtask`, `-Dtask -Dslot=7`, `-Droles`; `-Ddraw -Dfrom=9689` 2.000: 0 diferencias.
3. Mutantes (2.000 a 20.000 corridas): 31 de 31 detectados. Texto: 6 (el más débil, 4 de 20.000). Preparar: 9 (dos débiles, 1 de 5.000, se agarraron con `-Dwindow=20000`). Letra: 6. Liga: 4 (empate al revés: 19 de 2.000, porque los empates son raros). Impresión: 6.
4. Lo que r4 nunca corre (contado con una copia de `Z80Code.at` que marca cada instrucción cobrada, en el lockstep entero): 169 de 651 instrucciones convertidas. `$6E18-$6E51` y `$6FE5-$7147` enteros (los tres partidos de r4 son amistosos: no hay planteles, liga, suplentes ni recuperación de forma), `$6D4C-$6D59` y `$6D7C-$6D84` (pasos de goles y vuelta de energía), `$5D5B` (retroceso en la columna 0), `$63DB` (texto recortado que es todo espacios). Todo eso lo cubre el fuzz.

## Bitácora

- **Arreglos del fuzz, no del código**: (1) el fixture al azar en `$7400-$7524` pisaba el opcode de `$7416` que lee `exit()`; ahora desde `$7526`. (2) Filas de impresión cuya línea de píxel (fila × 8, de 8 bits) pasa de 191: la letra cae sobre el código del menú (`$5800-$5FFF`) y el costo leído de memoria cambia; se sacan. (3) Alfabeto (`$6320`) sobre una pila: la traducción empuja ahí y la reescritura no; se vuelve a `$62FC` (la primera versión del arreglo dejaba pasar `$FFA1`, que llega a `$FFC0`: 1 de 20.000 en dos entradas; corregido y repetido). Los tres son estados que el juego no alcanza.
- **Un error real que encontró el fuzz**: la columna 255 + 1 quedaba en 256 en `MenuText.print` (faltaba `& 0xFF`). También `A` mal puesto al salir del texto recortado.
- **`$6FEA` sin traducir** en la fuente anotada: el oráculo no podía correr `handleMatchResult`; `EmulatedTurn.jump` en `OopFuzz` emula desde ahí hasta el `RET` con la pila de vuelta.
- **Me equivoqué al lanzar** una tanda con 3M lecturas de tope y filas al azar (792 de 1.000 al tope); la corté (era mía).
- **Tiempo**: de 08:59 a ~10:40.
- **Herramientas tocadas**: `OopFuzz.java` (modo menú y opciones de arriba), `oop-costs.py`, `live.py`, `oop-vtanda.sh`, `Lockstep.java` sin cambios.

## Líneas

| | Antes | Después |
|---|---|---|
| `Emlyn.java` | 31.602 | 29.177 |
| `MenuText.java` | — | 724 |
| `Squad.java` | — | 412 |
| `Competition.java` | — | 132 |
| `Match.java` | 251 | 565 |
| `Z80Code.java` | 123 | 167 |
| Total de la copia | 38.719 | 37.920 |

Neto: **−799 líneas** en la copia.

Se reusó: el reloj `Z80Code` entero (`enter`, `at`, `jump`, `djnz`, `call`, `exit`; nuevo solo `tail` y el +7 de `CALL cc`), `game.alu` para las banderas, `romPixelAddress` del juego vía `code.tail`, `Match` como dueño de preparar y cerrar el partido, `delm.py`/`body.py` para borrar y adaptar, y una sola rutina por concepto: `unpack` la usan `Match.prepare` (nombres de equipo) y `Squad` (nombres de jugador); `print` la usan todas las impresiones; `Competition.row` la usa `Match.teamRecord`.

## Lo que queda

| Tramo | Qué es | Por qué no en esta pasada |
|---|---|---|
| `$603C-$60FF` | motor de páginas: `menuPageLoop`, `drawMenuPage` (`$608A`), `pollMenuCursor`, `runCurrentScreen` | las 4 páginas son tablas con punteros a rutinas (`JP (HL)` en `$721C/$7221`): es el próximo natural, ya con `MenuText` debajo |
| `$64xx-$69xx` | pantallas de equipo y jugadores (`showPlayersScreen`, `editTeam`, quién maneja cada equipo) | dependen del motor de páginas |
| `$6F24-$6F68` | pantalla de formación | ídem |
| `$7174-$71A0` | controles (teclas, joystick) | ídem; además lee puertos |
| `$7081-$709B` | `storeResultInFixture` | chico, queda en `code.call`; va con el fixture |
| `$5DA8` | `setMenuPrintPosition` como entrada | dos instrucciones; adentro se cobra como `MenuText.setPosition` |

# Segunda pasada

## Resultado

| Control | Resultado |
|---|---|
| `oop-vtanda.sh` con los rangos nuevos | PASS: cuadro 71451, emulado 0, memoria 0 cuadros, T-states 0 |
| Registros sueltos | 8.513 (antes 8.511): +2, los dos cuadros 2922-2923, `E` a mitad de `$5D9E` (`loadWordFromHL`) |
| Fuzz en JVM nuevas | 0 diferencias en todas las entradas nuevas; cobertura completa (202/202 menú, 81/81 resultado y semana, 36/36 controles, 31/31 formación) |
| Mutantes | 17 de 19 detectados; los 2 que no, explicados abajo |
| Regresión (`-Dball`, `from`, `-Dtask`, `-Droles`, `-Ddraw`, texto, liga) | 0 diferencias |
| `live.py` | sin vivos nuevos que Java no ponga |

## Alcance

Convertido:

- El motor de páginas `$5F79-$6006` y `$6027-$6114`: `menuStart`, la barra de pestañas, `pollMenuCursor`, `testFireJustPressed`, `setTabBarCursorLimits`, el bucle de página (`$603C`), `drawMenuPage` (`$608A`), el pintado de renglón (`$6101`) y el salto por `$162C` a la rutina del renglón o a `CURRENT_SCREEN`.
- Atributos del menú `$5CCC-$5CDC` y `setMenuPrintPosition` (`$5DA8`) como entrada propia; `wordAtHLPlus2A` (`$5D99`) y `loadWordFromHL` (`$5D9E`).
- `storeResultInFixture` (en `$6FB1`, no en `$7081`) con la semana siguiente (`$6BAE-$6BF7`) y los ganadores de la copa (`$7081-$709B`).
- La pantalla de formación `$6F24-$6F68` y la de controles `$7156-$7161`, `$7174-$71B5`.

No convertido: `showPlayersScreen` y `editTeam`/`editTeamLoop` (`$6407-$64AD`, `$67B3-$6865`), quién maneja cada equipo (`changeOption`, `$62A3`), `drawMenuItemValue` y las rutinas de lectura de teclado/joystick (`$5E2F`, `$5ECD`, `$72AC`). Los trampolines de texto en línea `$7218/$721D` se convirtieron y se volvieron atrás (ver Bitácora).

## Las clases

- **`Menu`** (nueva). No va en `MenuText` porque `MenuText` es imprimir y empaquetar texto; `Menu` es páginas, cursor y despacho. `record Cursor(row, previous, column)`, `enum Routine` (las rutinas que `$162C` alcanza y la traducción tiene como método, con su dirección; las demás van por `game.jump`).
- **`MenuText`**: `labelAt`, `textFromHL`, `padTo` (`$6027`), `word` (`$5D99`), `loadWordFromHL`, `setPosition` como entrada, los atributos `normal`/`highlight`/`setAttribute`/`clearInverse`; `readWord` lo comparten `loadWord` y `loadWordFromHL`.
- **`Competition`**: `storeResult`, `nextWeek`, `winners`, `winner`.
- **`Match`**: `showLineups`, `lineupColumn`, `printLineupName`.
- **`Z80Code`**: `callTaken` y `callOrDrop` (una rutina llamada que no vuelve o desenrolla la pila); `call(Runnable)` usa `callOrDrop`.

## Lo que el código deja ver

- El menú es un intérprete de tablas: cada página es un descriptor (`MENU_PAGE_DESCRIPTORS`) con la geometría de los renglones (`$6103`) y una tabla de rutinas (`MENU_PAGE_HANDLERS`); elegir un renglón es `JP (HL)` por la ROM (`$162C`). La pantalla en curso (`CURRENT_SCREEN`) es una dirección de retorno guardada (`$63FE`: `POP HL`, la guarda y salta), no un número de pantalla.
- Algunas rutinas de renglón no vuelven (entran a otra pantalla, o `LD SP` en `editTeam`): de ahí `callOrDrop` y el chequeo de `unwinding()` después de cada despacho.
- `drawMenuItemValue` puede volver con los registros alternativos: el bucle de dibujo relee `B`, `C`, `D` y `E` después de llamarla.
- Los controles son dos tablas de 10 bytes (teclas en `$7FCA` y nombres en `$7D6C`); Espacio intercambia las mitades.
- Al terminar una semana de copa (`$0D`, `$10`) se arman los cruces con los ganadores (nibble alto/bajo del partido, gana el de más goles).

## Registros sueltos: prueba de vida

`live.py` sobre todos los rangos, con `jp=162C=631C/637C`:

- Los despachos por `$162C`: vivos `H`/`L` y lo que use la rutina destino; Java pone `HL`, `A`, `B` y `DE` justo ahí, con los mismos valores.
- `CALL $5F4E`: vivos `B`, `C`, `D`, `E`; Java los pone exactos.
- `$5F8C CALL $5E2F`: `B` vivo; ni el original ni Java lo tocan desde `pollMenuControls`.
- `$5F89 CALL $5ECD`: `E` vivo (por el `CALL $7FF4`, código fuera del análisis); tampoco lo toca ninguno de los dos antes de la llamada.
- Las demás salidas de los rangos nuevos: muertas o `->rw`.
- Los 2 cuadros sueltos nuevos (2922-2923) son `E` en un cuadro que corta dentro de `$5D9E`; en el cuadro siguiente vuelve a coincidir.

## Verificación

1. `oop-vtanda.sh` con los rangos de `Z80Code` (`ranges.py`): PASS en cada tramo y al final, 8.513 sueltos.
2. Fuzz (`OopFuzz`, cada tanda en JVM nueva por `slot.sh`, `-Dstrict`, `-Dcode=@starts.txt`). Modos nuevos: `-Dkeys` (teclas al azar por media fila, `IM 1` y `EI`, un `HALT` cierra el cuadro, estado inicial del menú al azar incluyendo el disparo `$5C7F`), `-DmaxFetches`, `-Dweeks` (semana y copa), `-Dcode` (saca las corridas donde el juego pisó código).
   - `menuStart`: 5.000 × 1M lecturas (semillas 21 y 23) y 1.000 × 5M: 0 diferencias, 202/202.
   - `handleMatchResult -Dteams -Dweeks -DemulateTurn -Dstop=5F84`: 20.000, 0 diferencias, 81/81.
   - `swapControlsScreen` 5.000 (36/36), `showLineupsScreen` 5.000 (31/31): 0 diferencias.
   - Entradas sueltas: `testFireJustPressed`, `wordAtHLPlus2A`, `loadWordFromHL` 20.000; `pollMenuCursor` 5.000; `setTabBarCursorLimits`, `setMenuPrintPosition`, los cuatro de atributo, `printLineupName` 2.000: 0 diferencias.
   - Regresión, semilla 12, imagen del cuadro 18614: `-Dball`, `from=9E36`, `A594`, `A65F`, `-Dtask`, `-Dtask -Dslot=7`, `-Droles` 20.000 y `-Ddraw -Dfrom=9689` 2.000; menú: `unpackTextToBuffer`, `packTextFromBuffer` (con los rangos de la primera pasada), `prepareMatch`, `recoverSquadsFitness`, `updateLeagueTable`: 0 diferencias.
3. Mutantes (300 a 3.000 corridas): 17 de 19 detectados: cursor anterior, redibujo `FF` (3 de 300 con 5M lecturas), último renglón, atributo de resaltado, letras de los controles (11 de 1.000), columna de relleno, índice de palabra, `ATTR_P`, límites de la barra, orden del disparo, empate de copa (126 de 3.000), goles (1 de 3.000), semana de copa (3 de 3.000), orden del fixture, columna de formación, Espacio, orden de `LAST_KEY`. No detectados: el orden de la escritura de la fila en `$6070` (solo se ve si la interrupción cae entre las dos y la ISR no lee esa dirección) y `HL` = `$5C09` en el bucle de teclas de controles (`HL` muere en `$71A2` o en `$72AC`; solo se ve cortando dentro del bucle: el error real de esa clase lo encontró la tanda con 3M lecturas, no el mutante con 1.000).
4. Lo que r4 nunca corre (copia de `Z80Code.at` que marca cada instrucción cobrada, lockstep entero): 98 de 350 instrucciones convertidas: `$6BAE-$6BF6`, `$6FB1-$6FE2`, `$7081-$709B` (r4 juega solo amistosos), `$7156-$7161` y `$71A2-$71B4` (nunca se aprieta Espacio en controles). Todo lo cubre el fuzz.

## Bitácora

- **Errores encontrados por el fuzz**: el disparo (`$5F7A`, era `mem*2|mem` sin `& 0xFF`); los registros del bucle de dibujo después de `drawMenuItemValue`; en controles, `HL` y `DE`/`BC` se ponían después del `at()` de la instrucción siguiente (visible solo al cortar por lecturas en el bucle de espera).
- **Arreglos del fuzz**: `-Dkeys` necesita `=true`; el `HALT` no recibía interrupción; con la página o la fila al azar el juego escribe sobre su código (`-Dcode`); el disparo `$5C7F` quedaba fijo. Una corrida de `packTextFromBuffer` sin los rangos de la primera pasada daba 170 diferencias también con la copia de `HEAD`: eran las opciones, no el código.
- **`$7218/$721D`** (texto en línea): pasaban `oop-vtanda` pero el fuzz con la pila al azar daba 3-4 diferencias de pantalla; no era pedido, se volvió atrás.
- **Tiempo**: de ~19:04 a ~21:10.
- **Herramientas tocadas**: `OopFuzz.java` (modos de arriba; el original en el scratch). `live.py`, `oop-costs.py`, `oop-vtanda.sh` sin cambios.

## Líneas

| | Antes | Después |
|---|---|---|
| `Emlyn.java` | 29.177 | 27.786 |
| `Menu.java` | — | 554 |
| `MenuText.java` | 724 | 826 |
| `Competition.java` | 132 | 325 |
| `Match.java` | 565 | 628 |
| `Z80Code.java` | 167 | 190 |
| Total de la copia | 37.920 | 37.464 |

Neto: **−456 líneas**. Se reusó: el reloj de `Z80Code`, `MenuText` (posición, etiquetas, texto, palabras) desde `Menu` y `Match`, `Competition.loadWord`/`fixtureOfWeek`, `game.alu` para las banderas y las rutinas de dibujo de listas del juego (`drawListColumn`, `drawFixtureLineAtPosition`) por cola.

## Lo que queda

| Tramo | Qué es | Por qué no |
|---|---|---|
| `$6407-$64AD`, `$67B3-$6865` | `showPlayersScreen`, `editTeam`/`editTeamLoop` | grandes (800 líneas) y con `LD SP`; el próximo, ya con `Menu` debajo |
| `$62A3` | `changeOption`: quién maneja cada equipo (enum de tipo de control) | depende de `drawMenuItemValue` |
| `drawMenuItemValue`, `$5E2F`, `$5ECD`, `$72AC` | valores de los renglones y lectura de teclado/joystick | leen puertos; con los alternativos |
| `$7218/$721D` | texto en línea | las diferencias del fuzz sin explicar |

# Tercera pasada

## Resultado

| Control | Resultado |
|---|---|
| `oop-vtanda.sh` con los rangos nuevos | PASS: cuadro 71451, emulado 0, memoria 0 cuadros, T-states 0 |
| Registros sueltos | 8.513, los mismos que antes: ningún cuadro nuevo |
| Fuzz en JVM nuevas | 0 diferencias de memoria, estricto, lecturas, T-states, SP ni salida; cobertura 261 de 266 (las 5 que faltan las corre r4) |
| Mutantes | 18 de 18 detectados (uno equivalente reemplazado, ver abajo) |
| Regresión (`prepareMatch` con y sin equipos, `handleMatchResult`, `menuStart`, controles, texto, liga, `-Dball`, `-Dtask`, `-Droles`) | 0 diferencias |
| `live.py` | todos los vivos de las salidas nuevas los pone exactos el original o Java |

## Alcance

Convertido:

- `changeOption` (`$62A3-$62D6`), el si / no (`$6137-$613F`) y `adjustValueWhileHeld` (`$62E7-$62FB`): `Menu.changeOption`, `toggle`, `adjustWhileHeld`.
- `showPlayersScreen` (`$640A-$642F`, `$648E`, `$64A2-$64AB`): `Squad.showPlayers`.
- La pantalla del plantel como pantalla en curso (`$67B3`, con `$63FE`) y su dibujo (`$67B6-$67F4`): `Squad.editScreenAsCurrent`, `editScreen`.
- `editTeam` y todo su bucle (`$683D-$6843`, `$6849-$690F`, `$67F7-$6835`, `$6836-$683C`, `$698A-$69F8`): `Squad.editTeam`, `edit`, `skill`, `playerName`, `teamName`, `editName`, `lineup`, `place`, `leave`, `teamBackup`, `squadBackup`, `onPlayerRows`.
- Quién maneja cada equipo: `$6431-$6437` como `Squad.managerName`, que usan `showPlayers`, la edición del nombre (`$68EE`) y `Match.humanManaged` (antes tenía su copia).

No convertido (sigue como `code.call` al juego): `inputName` (`$693C`, lee el teclado de la ROM), el dibujo de las barras y columnas (`$6743`, `$6761`, `$6767`), `drawListColumn` (`$645D`, el `CALL (IX)`), `confirmChoice`, `drawMenuItemValue`, `adjustValueWithControls`, los números de la formación (`$6975`, `$6982`) y la lectura de controles (`$5ECD`, `$5F62`, `$5F65`, `$72AC`).

## Las clases

- **`Squad`** (existente): las pantallas del plantel editan los planteles, que son suyos; `blockOf` (`$6262`/`$6265`) y la fila 2 ya estaban ahí.
- **`Menu`**: `changeOption` es la rutina de los renglones de OPTIONS, que el motor de páginas despacha; `poll`, `fire` y `limits` (`$5FFF`, generalizado de `tabLimits`) pasan a ser de paquete para el bucle de edición.
- **`Z80Code.inline`**: `CALL $7218`/`$721D` (texto en línea): la rutina del juego saca su retorno y vuelve con `JP (HL)` después del texto; el cursor sigue en HL.

## Lo que el código deja ver

- El bucle de edición devuelve por dónde sigue (`LIMITS` `$6859`, `CURSOR` `$6862`, `POLL` `$6865` o `DONE`): un `switch` en `editTeam` reemplaza los 800 renglones de etiquetas de la traducción.
- `$6836` sale de dos niveles: si el cursor no está en las filas de jugadores, `POP HL; JR $6865` descarta el retorno de su llamador. En Java es `onPlayerRows` devolviendo `false`.
- Las habilidades son 2 bits por campo en un byte (SPD `0x40`, DEF `0x10`, ATT `0x04`): cada disparo resta un paso y saltea el valor 3 (`$68BF`).
- La formación es un intercambio con un número "en la mano" (`$5C2B`): con cambios limitados (`$5C31` bit 0, la entrada de cambios en el partido, `SUBSTITUTIONS_ONLY` `$6A27` = 1) solo se saca un titular y solo se pone uno del banco, descontando `$5C32`; deshacer lo repone de la opción `$7D59`.
- `CURRENT_SCREEN` vuelve a `$5CC0` al salir por un `JP (HL)` a la misma dirección que guarda.

## Verificación

1. `oop-vtanda.sh` con los rangos de `ranges.py`: PASS, 8.513 sueltos.
2. Fuzz (`OopFuzz`, cada tanda en JVM nueva por `slot.sh`, `-Dstrict`, `-Dcode=@starts.txt`). Cambios en la herramienta: `-DbelowSP=n` (no compara los n bytes debajo del SP final: con `-Dkeys` la interrupción empuja ahí a otra profundidad, porque la traducción empuja los retornos de las llamadas que la reescritura salta) y `-DsingleKeys` (la mitad de las teclas, una sola y por hasta 64 lecturas).
   - `showPlayersScreen` 20.000 con `-Dregs` (semilla 51) y 20.000 con los nombres al azar (`-Drandom=7602-76C1`, semilla 57); `showEditTeamScreen` 20.000 con `-Dregs`: 0 diferencias.
   - `changeOption` 5.000 `-Dkeys -Dregs` (semilla 52): 5 diferencias, todas cortes a 3M lecturas dentro de la letra del menú (`$5DC2`, `$5E13`) o de `$22B0` de la ROM, con memoria, estricto, lecturas y T-states iguales: son A-L sueltos de la primera pasada; 5.000 `-DsingleKeys` (53): 0.
   - `adjustValueWhileHeld` 5.000 (54): 0. `editTeam` 2.000 (43), 5.000 (55) con `-Drandom=5C2B-5C2B,5C31-5C32,6A27-6A27`, 300 × 15M lecturas con `-DsingleKeys` (56): 0.
   - Cobertura (unión): 261 de 266. Faltan `$6908-$690E`, lo que sigue a `inputName`: la ROM traducida no registra teclas nuevas al azar (`$5D0C` espera el bit 5 de `FLAGS`), así que el fuzz nunca termina un nombre. r4 sí lo corre (edita un nombre).
3. Mutantes (300 a 1.000 corridas): 18 de 18. Descriptor si / no (40 de 1.000), complemento (197), 12 cuadros (977), paso de DEF (22), saltear el 3 (109), banco 12 (8), dar 0 al sacar del banco (2, el más débil), deshacer los cambios (11), columna de las barras (300 de 300), límite del cursor (178), nombre de quien maneja (300), filas de jugadores (25), columna del nombre (7), posición del nombre del que maneja (3), fila de impresión (300), poner en la celda lo de la mano (191), bit de cambios limitados (124), redibujo `FF` (259). Uno equivalente: `index << 3 & 0x7F` en `managerName` no cambia nada con 8 equipos; se reemplazó por el equipo de al lado, que solo se ve con nombres distintos (`-Drandom=7682-76C1`).
   - Regresión en JVM nuevas: `prepareMatch` 5.000 con los rangos de la primera pasada y 5.000 con `-Dteams` (cubre `humanManaged`, 14 de 14), `handleMatchResult` 20.000, `menuStart` 2.000 × 1M, `swapControlsScreen` 5.000, `unpackTextToBuffer`, `packTextFromBuffer`, `updateLeagueTable`, `-Dball`, `-Dtask`, `-Droles` 20.000: 0 diferencias.
4. Lo que r4 no corre (copia de `Z80Code.at` que marca cada instrucción): 73 de 266, deshacer (`$67FF-$6816`), el paso de ATT (`$689C`), el nombre de jugador (`$68D2-$68DE`), el nombre del equipo (`$68E5-$68EC`) y toda la formación (`$698A-$69F8`). Todo lo cubre el fuzz.

## Líneas

| | Antes | Después |
|---|---|---|
| `Emlyn.java` | 27.786 | 26.509 |
| `Squad.java` | 412 | 1.009 |
| `Menu.java` | 554 | 656 |
| `Match.java` | 628 | 625 |
| `Z80Code.java` | 190 | 210 |
| Total de la copia | 37.464 | 36.903 |

Neto: **−561 líneas**. Se reusó: `Squad.blockOf` (planteles y habilidades), `Menu.poll`/`fire`/`limits`, `MenuText.setPosition`/`labelAt`/`word`/`normal`, el patrón de `$6515` de `Competition`, `game.ldir`, y `managerName` reemplaza la copia de `Match.humanManaged`.

## Lo que queda en el juego

| Tramo | Qué es |
|---|---|
| `$693C-$6981` | `inputName` y sus ayudantes (teclado de la ROM) |
| `$6743-$6790` | barras de habilidad y columnas del plantel |
| `$645D` | `drawListColumn` (`CALL (IX)` a 6 rutinas) |
| `drawMenuItemValue`, `$6115`, `$6246` | valores de los renglones, ajuste con los controles, descriptores |
| `$5E2F`, `$5ECD`, `$72AC` | lectura de teclado / joystick |
| `$6C27`, `$71B6` | `confirmChoice`, temporada empezada |
| `$7218/$721D` | texto en línea (se llama, no se convirtió) |
| `$6407`, `$6474`, `$62D7-$62E4` | entradas que la traducción no tiene (r4 no las corre) |
