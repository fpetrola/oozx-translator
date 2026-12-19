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
