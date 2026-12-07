# Despacho mínimo: línea de base de los 32 juegos (fase 0)

- Fecha: 2026-12-06. Commit: `2e7b9cb`. Solo bytecode (sin Fernflower).
- Corrida: `runs/dm-f0-base` (bajo `investigacion/tools/traduccion/nightly/`), de las 14:23 a las 19:05.
- Comando: `DECOMPILE=0 TRANSLATE="-Dtranslation.reportRoutines=true" check-all.sh`.
- Noche de referencia: `runs/1118-night` (2026-11-18, commit `f5dbec9`, anterior a la fase 3). Es otro commit: las diferencias se señalan, no se explican acá.
- Todo se contó con scripts sobre `metrics/*.txt`, `summary.txt`, `translate-*.log` y `depth/*.txt`.

## 1. Lockstep por juego

Modo (`lock()` de `check-all.sh`): `trace` = había traza de referencia guardada (de un lockstep anterior contra el Z80) y corrió solo Java contra ella hasta el final; `z80` = no hay traza, lockstep contra el Z80 en vivo; `z80-after-trace` = había traza pero Java no terminó, y se repitió contra el Z80 para ver el detalle. "Pasa" = la parada es `rzx finished` (corrió toda la grabación).

| juego | modo | último cuadro | parada | pasa | 1118-night | cambio |
|---|---|---|---|---|---|---|
| antattack | z80 | 0 | divergencia ($3364) | no | no estuvo | - |
| avalon | z80 | - | traducción cortada a mano | no | no terminó (tope 90 min) | igual (no terminó) |
| batman | z80-after-trace | - | no se tradujo: Code limit reached | no | no estuvo | - |
| bombjack | trace | 127371 | rzx finished | sí | pasa | igual |
| brucelee | trace | 31264 | rzx finished | sí | pasa | igual |
| dizzy | trace | 129800 | rzx finished | sí | pasa | igual |
| dynamitedan | trace | 52879 | rzx finished | sí | pasa | igual |
| dynamitedan2 | trace | 90625 | rzx finished | sí | sin rutina en 8540, cuadro 42778 | mejor |
| emlyn | trace | 71451 | rzx finished | sí | sin rutina en 94AA, cuadro 14299 | mejor |
| equinox | trace | 69365 | rzx finished | sí | pasa | igual |
| exolon | trace | 112474 | rzx finished | sí | pasa | igual |
| fairlight | trace | 32586 | rzx finished | sí | pasa | igual |
| greatescape | trace | 115438 | rzx finished | sí | pasa | igual |
| headoverheels | trace | 174364 | rzx finished | sí | diverge, cuadro 1351 | mejor |
| lordsofmidnight | trace | 42451 | rzx finished | sí | pasa | igual |
| manicminer | trace | 67812 | rzx finished | sí | pasa | igual |
| monty | trace | 61198 | rzx finished | sí | diverge, cuadro 49793 | mejor |
| movie | trace | 55354 | rzx finished | sí | pasa | igual |
| quazatron | trace | 198070 | rzx finished | sí | pasa | igual |
| rainbowislands | trace | 136288 | rzx finished | sí | sin rutina en CE4D, cuadro 104906 | mejor |
| rebelstar | z80 | 175 | sin rutina traducida en 2AB6 | no | sin rutina en 2AB6, cuadro 175 | igual |
| renegade | trace | 29994 | rzx finished | sí | pasa | igual |
| renegade128 | trace | 111690 | rzx finished | sí | pasa | igual |
| rtype | trace | 29994 | rzx finished | sí | pasa | igual |
| saboteur | trace | 44396 | rzx finished | sí | pasa | igual |
| saboteur2 | z80 | 8097 | StackOverflowError | no | sin parada, cuadro 5 | igual (no pasa; antes cuadro 5) |
| sirfred | trace | 21576 | rzx finished | sí | pasa | igual |
| skooldaze | trace | 133033 | rzx finished | sí | sin parada, sin cuadro | mejor |
| targetrenegade | trace | 56599 | rzx finished | sí | pasa | igual |
| turboesprit | trace | 36888 | rzx finished | sí | sin parada, sin cuadro | mejor |
| wally | trace | 71968 | rzx finished | sí | pasa | igual |
| zynaps | trace | 75680 | rzx finished | sí | sin parada, sin cuadro | mejor |

Cuenta: **27 de 32 pasan toda la grabación**. Las 5 que no:

| motivo | juegos |
|---|---|
| divergencia Java/Z80 en el cuadro 0 (antes de `$3364`, registros H y L) | antattack |
| `IllegalStateException: no translated routine at 2AB6` (cuadro 175) | rebelstar |
| `StackOverflowError` (cuadro 8097) | saboteur2 |
| no se tradujo: `Code limit reached` en todos los intentos | batman |
| traducción cortada a mano a los 79 min (sección 7) | avalon |

Contra 1118-night: 19 igual (pasan), 8 mejor (dynamitedan2, emlyn, headoverheels, monty, rainbowislands, skooldaze, turboesprit, zynaps), 0 peor, 3 siguen sin pasar como antes (rebelstar, avalon, saboteur2, que ahora llega al cuadro 8097 en vez de 5) y 2 no estuvieron esa noche (antattack, batman).

## 2. Despacho por juego (M1 a M5)

Totales sobre 30 juegos (batman y avalon no tienen clase). M2 = sitios `setNextAddress`, entre paréntesis los que están en `runTranslated`. M4 = `ownAddress` / `isOwnAddress` / `unwind` / comprobaciones de desenrollado. M3 y los M2 de `runTranslated` miden cosas distintas (2446 contra 1527): M3 son todos los casos, y M2 solo los que entran en medio de un método, que fijan la dirección antes de llamarlo. Los que entran al principio llaman al método directo. En Sir Fred, de 138 casos, 78 fijan la dirección y 60 llaman directo.

| juego | M1 isNextPC | M2 setNextAddress (en runTranslated) | M3 casos runTranslated | M4 own / isOwn / unwind / chk |
|---|---|---|---|---|
| antattack | 495 | 622 (131) | 180 | 53 / 14 / 7 / 541 |
| bombjack | 149 | 178 (72) | 102 | 37 / 6 / 9 / 235 |
| brucelee | 27 | 52 (24) | 28 | 0 / 2 / 1 / 27 |
| dizzy | 149 | 190 (39) | 49 | 70 / 11 / 18 / 224 |
| dynamitedan | 25 | 44 (16) | 25 | 31 / 8 / 31 / 126 |
| dynamitedan2 | 22 | 40 (16) | 21 | 17 / 4 / 11 / 44 |
| emlyn | 318 | 438 (82) | 126 | 37 / 4 / 12 / 221 |
| equinox | 14 | 35 (11) | 37 | 120 / 4 / 18 / 340 |
| exolon | 21 | 32 (16) | 28 | 17 / 6 / 5 / 239 |
| fairlight | 66 | 92 (28) | 37 | 15 / 3 / 9 / 114 |
| greatescape | 49 | 93 (31) | 62 | 14 / 4 / 3 / 357 |
| headoverheels | 91 | 171 (59) | 186 | 122 / 16 / 32 / 750 |
| lordsofmidnight | 8 | 12 (3) | 9 | 2 / 1 / 2 / 25 |
| manicminer | 203 | 238 (31) | 32 | 60 / 7 / 47 / 59 |
| monty | 36 | 67 (22) | 33 | 29 / 5 / 12 / 141 |
| movie | 172 | 201 (31) | 69 | 19 / 2 / 7 / 299 |
| quazatron | 56 | 92 (31) | 37 | 0 / 1 / 0 / 140 |
| rainbowislands | 156 | 322 (88) | 189 | 151 / 9 / 12 / 487 |
| rebelstar | 4 | 6 (1) | 6 | 0 / 0 / 0 / 0 |
| renegade | 95 | 164 (47) | 76 | 42 / 5 / 9 / 210 |
| renegade128 | 308 | 421 (81) | 154 | 98 / 10 / 16 / 672 |
| rtype | 198 | 254 (41) | 62 | 36 / 8 / 24 / 409 |
| saboteur | 270 | 301 (115) | 121 | 37 / 3 / 11 / 276 |
| saboteur2 | 713 | 820 (157) | 163 | 66 / 14 / 18 / 472 |
| sirfred | 583 | 610 (78) | 138 | 88 / 26 / 64 / 809 |
| skooldaze | 721 | 781 (90) | 143 | 102 / 16 / 28 / 539 |
| targetrenegade | 274 | 398 (89) | 133 | 24 / 7 / 11 / 368 |
| turboesprit | 206 | 373 (65) | 128 | 382 / 27 / 60 / 683 |
| wally | 6 | 13 (4) | 18 | 5 / 2 / 1 / 177 |
| zynaps | 31 | 48 (28) | 54 | 23 / 5 / 2 / 188 |
| **total (30)** | 5466 | 7108 (1527) | 2446 | 1697 / 230 / 480 / 9172 |

| juego | M5 jump / codeHash / goOnFrom / executeMutantCode | métodos | método más grande (bytes) | goto_w | regiones irr | intentos | bytes de clase | traducción (min) |
|---|---|---|---|---|---|---|---|---|
| antattack | 61 / 0 / 2 / 2 | 458 | 33429 $3365_body(); | 0 | 1 | 1 | 435943 | 6 |
| bombjack | 11 / 16 / 16 / 16 | 193 | 13914 $FFFF(); | 0 | 1 | 1 | 377322 | 0 |
| brucelee | 3 / 2 / 2 / 2 | 121 | 17816 $CA37(); | 0 | 0 | 1 | 261610 | 1 |
| dizzy | 1 / 7 / 7 / 7 | 179 | 15633 $D563_body(); | 0 | 0 | 2 | 272790 | 0 |
| dynamitedan | 4 / 2 / 4 / 4 | 158 | 9647 $53209_body(); | 0 | 0 | 1 | 259360 | 1* |
| dynamitedan2 | 6 / 0 / 0 / 0 | 126 | 20706 $78ED_body(); | 0 | 0 | 1 | 345226 | 35 |
| emlyn | 26 / 50 / 2 / 2 | 472 | 33563 $BA29_body(); | 0 | 1 | 4 | 840569 | 4† |
| equinox | 1 / 8 / 8 / 8 | 198 | 20595 $BA46_body(); | 0 | 0 | 1 | 322959 | 9 |
| exolon | 3 / 4 / 15 / 15 | 232 | 6571 $795C(); | 0 | 0 | 1 | 325425 | 8 |
| fairlight | 1 / 5 / 5 / 5 | 133 | 15703 $F1E0(); | 0 | 0 | 1 | 294151 | 1 |
| greatescape | 5 / 25 / 72 / 72 | 238 | 8862 $B916(); | 0 | 0 | 1 | 433770 | 3 |
| headoverheels | 24 / 8 / 64 / 64 | 593 | 14991 $A12F(); | 0 | 0 | 1 | 491353 | 7† |
| lordsofmidnight | 2 / 0 / 6 / 6 | 201 | 39037 $88E8(); | 2 | 0 | 2 | 488803 | 1 |
| manicminer | 0 / 0 / 0 / 0 | 71 | 30676 $8636_body(); | 0 | 0 | 1 | 184224 | 4 |
| monty | 3 / 7 / 5 / 5 | 210 | 12973 $9932_body(); | 0 | 0 | 1 | 330330 | 4 |
| movie | 11 / 24 / 23 / 23 | 261 | 21877 $F29B(); | 0 | 1 | 1 | 375641 | 2 |
| quazatron | 0 / 25 / 25 / 25 | 146 | 32420 $DEB8(); | 0 | 0 | 1 | 536459 | 3 |
| rainbowislands | 16 / 9 / 13 / 13 | 517 | 20921 $E870_body(); | 0 | 0 | 2 | 532075 | 5† |
| rebelstar | 0 / 0 / 0 / 0 | 157 | 13846 $9653(); | 0 | 0 | 1 | 312521 | 2 |
| renegade | 9 / 10 / 24 / 24 | 183 | 24496 $883E_body(); | 0 | 2 | 1 | 340725 | 2 |
| renegade128 | 15 / 8 / 160 / 160 | 335 | 35878 $844F_body(); | 0 | 3 | 1 | 555279 | 14 |
| rtype | 19 / 20 / 46 / 46 | 270 | 13865 $8842(); | 0 | 0 | 1 | 347269 | 3 |
| saboteur | 7 / 17 / 21 / 21 | 230 | 29865 $F913_body(); | 0 | 0 | 1 | 405298 | 1 |
| saboteur2 | 3 / 12 / 16 / 16 | 336 | 23712 $7757_body(); | 0 | 0 | 2 | 388595 | 3 |
| sirfred | 8 / 37 / 46 / 46 | 752 | 17858 $9F25_body(); | 0 | 0 | 1 | 599189 | 0 |
| skooldaze | 61 / 7 / 7 / 7 | 395 | 22228 $F5DA_body(); | 0 | 0 | 2 | 449059 | 4 |
| targetrenegade | 30 / 15 / 60 / 60 | 284 | 14044 $F427(); | 0 | 0 | 2 | 367395 | 3† |
| turboesprit | 3 / 53 / 59 / 59 | 528 | 20007 $AB52_body(); | 0 | 0 | 2 | 796128 | 1 |
| wally | 9 / 3 / 3 / 3 | 128 | 17482 $EEC1_body(); | 0 | 0 | 1 | 283634 | 1 |
| zynaps | 18 / 17 / 17 / 17 | 194 | 22477 $91E2(); | 0 | 0 | 2 | 364956 | 18 |
| **total (30)** | 360 / 391 / 728 / 728 | 8299 | | 2 | 9 | | 12318058 | |

- Intentos = 1 + líneas `CODE LIMIT (attempt N)` del `translate-<juego>.log`. Cada reintento fue por `Code limit reached` o por `Inconsistent stackmap frames`. Batman: attempt 0 a 4 fallidos y no hay clase (el log repite la serie dos veces).
- Tiempo: minutos desde el último sello de tiempo del juego anterior (o 14:23 el primero) hasta `translated HH:MM`. `*` = se solapa con el lockstep del anterior; se tomó desde su `translated`. `†` = los primeros juegos esperaron el lock de JVM de otra sesión: incluye espera (no se sabe hasta cuál). Resolución de un minuto.

## 3. Entradas por causa (`cause-loop`)

Entradas despachadas, por causa. **Advertencia:** la columna "en bucle" da 0 en los 30 juegos y con la forma de hoy no dice nada. `entry-loops.py` mira los bucles del bytecode del método, no los del Z80. Hoy un bucle con varias entradas pasa por el despacho del principio del método (regiones), y esas etiquetas se cuentan como "A, in the dispatch prefix", o sea fuera de bucle. Esa clasificación es el arreglo de hoy al `KeyError`. La división que importa para la fase 5 es la de la forma nueva: en el brief, sección 6, con `splitEntries` Sir Fred tiene 56 dentro y 11 fuera, y Emlyn 57 y 17. Se vuelve a medir en las fases 3 y 5.

| juego | otra rutina | emulador | aterrizaje | propio CALL | ? | fuera de bucle | en bucle |
|---|---|---|---|---|---|---|---|
| antattack | 73 | 69 | 33 | 0 | 0 | 175 | 0 |
| bombjack | 40 | 30 | 9 | 0 | 0 | 79 | 0 |
| brucelee | 2 | 22 | 1 | 0 | 0 | 25 | 0 |
| dizzy | 4 | 1 | 9 | 0 | 0 | 14 | 0 |
| dynamitedan | 0 | 0 | 0 | 0 | 12 | 12 | 0 |
| dynamitedan2 | 2 | 2 | 11 | 0 | 0 | 15 | 0 |
| emlyn | 26 | 38 | 7 | 1 | 0 | 72 | 0 |
| equinox | 1 | 2 | 8 | 0 | 0 | 11 | 0 |
| exolon | 4 | 5 | 5 | 0 | 0 | 14 | 0 |
| fairlight | 8 | 7 | 1 | 0 | 0 | 16 | 0 |
| greatescape | 11 | 6 | 2 | 2 | 0 | 21 | 0 |
| headoverheels | 6 | 17 | 26 | 9 | 0 | 58 | 0 |
| lordsofmidnight | 2 | 1 | 0 | 0 | 0 | 3 | 0 |
| manicminer | 0 | 1 | 11 | 0 | 0 | 12 | 0 |
| monty | 5 | 6 | 6 | 0 | 0 | 17 | 0 |
| movie | 15 | 9 | 2 | 1 | 0 | 27 | 0 |
| quazatron | 1 | 11 | 1 | 0 | 0 | 13 | 0 |
| rainbowislands | 27 | 41 | 25 | 6 | 0 | 99 | 0 |
| rebelstar | 3 | 0 | 0 | 0 | 0 | 3 | 0 |
| renegade | 13 | 17 | 7 | 4 | 0 | 41 | 0 |
| renegade128 | 29 | 11 | 17 | 4 | 0 | 61 | 0 |
| rtype | 11 | 13 | 11 | 1 | 0 | 36 | 0 |
| saboteur | 59 | 81 | 6 | 0 | 0 | 146 | 0 |
| saboteur2 | 168 | 13 | 35 | 0 | 0 | 216 | 0 |
| sirfred | 110 | 29 | 38 | 6 | 0 | 183 | 0 |
| skooldaze | 45 | 63 | 19 | 8 | 0 | 135 | 0 |
| targetrenegade | 12 | 40 | 8 | 2 | 0 | 62 | 0 |
| turboesprit | 36 | 8 | 31 | 2 | 0 | 77 | 0 |
| wally | 2 | 2 | 2 | 0 | 0 | 6 | 0 |
| zynaps | 2 | 8 | 6 | 10 | 0 | 26 | 0 |
| **total** | 717 | 553 | 337 | 56 | 12 | 1675 | 0 |
| **%** | 43 | 33 | 20 | 3 | 1 | 100 | |

- Pesa más **otra rutina** (717 de 1675), después **emulador** (553) y **aterrizaje** (337). `own CALL` (56) y `?` (12) son marginales.
- Los tres de la verificación (sirfred, turboesprit, emlyn; 332 entradas): otra rutina 172 (52 %), emulador 75 (23 %), aterrizaje 76 (23 %), own CALL 9 (3 %). Los otros 27 con clase (1343): otra rutina 545 (41 %), emulador 478 (36 %), aterrizaje 261 (19 %), own CALL 47 (3 %), `?` 12 (1 %).
- Causas que pesan más en otros juegos que en los tres:
  - **emulador**: brucelee 22 de 25 (88 %), quazatron 11 de 13 (85 %), targetrenegade 40 de 62 (65 %), saboteur 81 de 146 (55 %), skooldaze 63 de 135 (47 %), rainbowislands 41 de 99 (41 %), antattack 69 de 175 (39 %). De los tres, solo emlyn llega a 53 %.
  - **aterrizaje**: manicminer 11 de 12 (92 %), dynamitedan2 11 de 15 y equinox 8 de 11 (73 %), dizzy 9 de 14 (64 %), headoverheels 26 de 58 (45 %). Turboesprit tiene 40 %.
  - **own CALL**: zynaps 10 de 26 (38 %), headoverheels 9 de 58 (16 %); en los tres es 3 %.
  - **`?`** (sin clasificar): dynamitedan (12 de 12) y jsw (2 de 2); en los tres es 0.
  - **otra rutina**: saboteur2 168 de 216 (78 %), contra 60 % de sirfred.

## 4. Regiones irreducibles y `goto_w`

- irr: 9 regiones en 6 juegos: renegade128 3, renegade 2, emlyn 1, bombjack 1, antattack 1, movie 1.
- `goto_w`: 2, ambos en lordsofmidnight.

## 5. M6 (`depth.sh`)

`depth.sh` sobre la clase de cada juego, contra el Z80 en vivo. Por cada tramo de 5000 cuadros (12000 en Emlyn) da el mínimo, la media y el máximo de métodos traducidos anidados en Java. Se corrió de las 19:25 a las 22:04, con los juegos de verificación primero (`depth-order.sh`). Batman y Avalon no tienen clase. Ant Attack diverge en el cuadro 0.

| juego | tramos | mínimo primero → último | máx. de los mínimos | máximo | media del último | lockstep |
|---|---|---|---|---|---|---|
| antattack | 0 | - | - | - | - | Lockstep$Stop after 119 instructions, at |
| bombjack | 26 | 4 → 4 | 4 | 12 | 6 | pasa |
| brucelee | 7 | 1 → 4 | 4 | 17 | 5 | pasa |
| dizzy | 26 | 1 → 5 | 5 | 20 | 8 | pasa |
| dynamitedan | 11 | 1 → 3 | 3 | 14 | 6 | pasa |
| dynamitedan2 | 19 | 4 → 4 | 4 | 17 | 6 | pasa |
| emlyn | 6 | 2 → 22 | 22 | 35 | 26 | pasa |
| equinox | 14 | 2 → 10 | 10 | 26 | 14 | pasa |
| exolon | 23 | 1 → 4 | 4 | 13 | 7 | pasa |
| fairlight | 7 | 2 → 4 | 4 | 27 | 9 | pasa |
| greatescape | 24 | 1 → 4 | 4 | 22 | 7 | pasa |
| headoverheels | 35 | 3 → 4 | 4 | 45 | 18 | pasa |
| lordsofmidnight | 9 | 2 → 2 | 2 | 12 | 5 | pasa |
| manicminer | 14 | 2 → 2 | 2 | 5 | 2 | pasa |
| monty | 13 | 1 → 3 | 3 | 13 | 7 | pasa |
| movie | 12 | 1 → 2 | 2 | 16 | 4 | pasa |
| quazatron | 40 | 2 → 1 | 2 | 14 | 6 | pasa |
| rainbowislands | 28 | 2 → 4 | 4 | 253 | 12 | pasa |
| rebelstar | 1 | 3 → 3 | 3 | 3 | 3 | IllegalStateException no translated rout |
| renegade | 6 | 4 → 2 | 4 | 46 | 24 | pasa |
| renegade128 | 23 | 3 → 4 | 4 | 27 | 7 | pasa |
| rtype | 6 | 3 → 3 | 3 | 12 | 6 | pasa |
| saboteur | 9 | 5 → 4 | 5 | 9 | 6 | pasa |
| saboteur2 | 2 | 7 → 3 | 7 | 1019 | 627 | StackOverflowError |
| sirfred | 5 | 7 → 11 | 11 | 39 | 19 | pasa |
| skooldaze | 27 | 5 → 3 | 5 | 23 | 5 | pasa |
| targetrenegade | 12 | 1 → 114 | 114 | 142 | 116 | pasa |
| turboesprit | 8 | 8 → 3 | 8 | 313 | 9 | pasa |
| wally | 15 | 1 → 5 | 5 | 13 | 7 | pasa |
| zynaps | 16 | 1 → 2 | 2 | 76 | 10 | pasa |

- **Frames que nunca se desarman**, porque el mínimo por tramo crece: Target Renegade 1 → 114, Emlyn 2 → 22 (el caso de los frames muertos ya conocido), Equinox 2 → 10 y Sir Fred 7 → 11.
- **Saboteur 2** llega a 1019 de anidamiento, con media 627 en su último tramo. Es su `StackOverflowError` del cuadro 8097: los frames de Java no se desarman nunca.
- **Picos altos que vuelven a bajar:** Turbo Esprit 313, Rainbow Islands 253 y Zynaps 76.
- Regla 5 del plan: en cada fase, los mínimos por tramo de Sir Fred y Emlyn no suben. Para la regla de pila (fases 7 y 8) sirven todos estos datos.

## 6. Control JSW (`testTranslateWillyFromSnapshot`, sin lockstep)

Traducción desde snapshot: `ok=true`. `JetSetWilly.class`: 162237 bytes.

| M1 | M2 (runTranslated) | M3 | M4 own / isOwn / unwind / chk | M5 jump / hash / goOnFrom / mutante | métodos | más grande | irr | goto_w |
|---|---|---|---|---|---|---|---|---|
| 14 | 20 (6) | 7 | 27 / 3 / 21 / 28 | 0 / 0 / 0 / 0 | 42 | 18556 `$34463_body()` | 0 | 0 |

Causas: 2 fuera de bucle, ambas `?`. Método con más casos: `$34463_body` (12).

## 7. Avalon

Traducción cortada a mano a las 19:04, después de 79 min, por pedido de Fernando. En 1118-night llegó al tope de 90 min sin terminar. No hay clase ni métricas. Mismo estado que antes, no es una falla nueva.

## 8. Hallazgos de cerco

12 en `routines` y 5 en `bytecode`, los mismos que el 2026-12-05.

`routines` (12):

| regla | dónde | valor (tope) |
|---|---|---|
| file-length | `RoutineManager.java` | 876 líneas (873) |
| file-length | `StackAnalyzer.java` | 744 (695) |
| flag-argument | `RoutineManager.java:217`, `returnsOfCallsInTakenByNonLocalReturns` (parámetro booleano) | 1 |
| method-length | `StackAnalyzer.beforeExecution` | 171 (158) |
| method-length | `StackAnalyzer.visitingRet` | 43 (40) |
| method-length | `StackAnalyzer.afterExecution` | 68 (54) |
| no-instanceof | `RoutineManager.java:219` (`Call`), `:803` (`Dec16`); `StackAnalyzer.java:557` (`Register`), `:622` (`RetN`) | 4 |
| no-type-code | `RoutineManager.java:219` (`Exit.NON_LOCAL`), `:856` (`Exit.RETURN`) | 2 |

`bytecode` (5):

| regla | dónde | valor (tope) |
|---|---|---|
| file-length | `RoutineBytecodeGenerator.java` | 1025 líneas (956) |
| method-length | `StateBytecodeGenerator.translate()` | 128 (126) |
| no-conditional-chain | `ControlFlowStructuring.stretch(int, int)` :306 | 3 ramas |
| no-static-method | `Decompiler.routinesNamedIn(String)` :124 | 1 |
| no-static-method | `StateBytecodeGenerator.size(Routine)` :342 | 1 |

En ambos módulos además: 2 autopsias debidas (`2026-12-06-no-instanceof`, `2026-12-06-no-type-code`).

## 9. Para la parada 1

Solo hechos, sin decisiones.

**(a) Juegos que no pasan toda la grabación**

| juego | motivo | ¿ya fallaba en 1118-night? |
|---|---|---|
| antattack | divergencia en el cuadro 0 | no estuvo |
| rebelstar | sin rutina traducida en 2AB6, cuadro 175 | sí, igual |
| saboteur2 | StackOverflowError, cuadro 8097 | sí (cuadro 5, sin parada) |
| batman | `Code limit reached`, sin clase | no estuvo |
| avalon | traducción cortada a los 79 min | sí, tope de 90 min sin terminar |

Ninguno es peor que en 1118-night.

**(b) Candidatos a sumar a la verificación por fase** (pasan toda la grabación, lockstep corto, estresan algo que sirfred, turboesprit y emlyn no)

- brucelee (31264 cuadros): 22 de 25 entradas son del emulador (88 %); M2 52 sobre 27 de M1.
- saboteur (44396): 81 entradas del emulador y 59 de otra rutina; 115 de sus 301 M2 están en `runTranslated`.
- dynamitedan (52879): única con causa `?` (12 de 12, sin clasificar); 31 `ownAddress` y 31 `unwind`.
- lordsofmidnight (42451): única con `goto_w` (2); tiene el método más grande de los 30 (39037 bytes); 2 intentos.
- renegade (29994, el más corto): 2 regiones irr y 10 % de entradas `own CALL` (4 de 41).
- zynaps (75680): `own CALL` 10 de 26 (38 %), la mayor proporción; 2 intentos. Lockstep algo más largo.
- manicminer (67812): 203 M1 en solo 71 métodos, y 92 % de las entradas son aterrizajes.

**(c) Otro tipo de entrada que pesa más que en los tres**

Sí, por juego (sección 3): emulador (brucelee, quazatron, targetrenegade, saboteur, skooldaze), aterrizaje (manicminer, dynamitedan2, equinox, dizzy) y `own CALL` (zynaps). En el total, otra rutina sigue siendo la que más pesa (43 %), como en los tres (52 %). La causa `?` solo aparece en dynamitedan y jsw.
