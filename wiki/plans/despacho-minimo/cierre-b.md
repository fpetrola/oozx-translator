# Despacho mínimo: cierre de la etapa B contra la línea de base (fase 0)

- Base: `runs/dm-f0-base` (commit `2e7b9cb`). Cierre: `runs/dm-b-close` (commit `347fcd9`). Solo bytecode, 32 juegos. Skool Daze y Saboteur 2 se toman de `runs/dm-fix-land-a` (después de `9d9252f`).
- "Pasa" = la parada es `rzx finished`. Avalon se cortó a mano en las dos corridas; Batman no se traduce (`Code limit reached`): ninguno tiene métricas.
- Notas del cierre: sesión interrumpida a las 18:11 (se reanudó 18:13); las métricas se volvieron a medir porque faltaba `javap` en el PATH de systemd.

## 1. Lockstep por juego

| juego | último cuadro base | último cuadro cierre | estado base | estado cierre | cambio |
|---|---|---|---|---|---|
| antattack | 0 | 0 | no pasa | no pasa | sigue sin pasar |
| avalon | - | - | sin resultado | sin resultado | sigue sin pasar |
| batman | - | - | sin resultado | sin resultado | sigue sin pasar |
| bombjack | 127371 | 127371 | pasa | pasa | igual |
| brucelee | 31264 | 31264 | pasa | pasa | igual |
| dizzy | 129800 | 129800 | pasa | pasa | igual |
| dynamitedan | 52879 | 52879 | pasa | pasa | igual |
| dynamitedan2 | 90625 | 90625 | pasa | pasa | igual |
| emlyn | 71451 | 71451 | pasa | pasa | igual |
| equinox | 69365 | 69365 | pasa | pasa | igual |
| exolon | 112474 | 112474 | pasa | pasa | igual |
| fairlight | 32586 | 32586 | pasa | pasa | igual |
| greatescape | 115438 | 115438 | pasa | pasa | igual |
| headoverheels | 174364 | 174364 | pasa | pasa | igual |
| lordsofmidnight | 42451 | 42451 | pasa | pasa | igual |
| manicminer | 67812 | 67812 | pasa | pasa | igual |
| monty | 61198 | 61198 | pasa | pasa | igual |
| movie | 55354 | 55354 | pasa | pasa | igual |
| quazatron | 198070 | 198070 | pasa | pasa | igual |
| rainbowislands | 136288 | 136288 | pasa | pasa | igual |
| rebelstar | 175 | 175 | no pasa | no pasa | sigue sin pasar |
| renegade | 29994 | 29994 | pasa | pasa | igual |
| renegade128 | 111690 | 111690 | pasa | pasa | igual |
| rtype | 29994 | 29994 | pasa | pasa | igual |
| saboteur | 44396 | 44396 | pasa | pasa | igual |
| saboteur2 | 8097 | 4677 (tras 9d9252f) | no pasa | no pasa | sigue sin pasar (cuadro 8097 → 4677) |
| sirfred | 21576 | 21576 | pasa | pasa | igual |
| skooldaze | 133033 | 133033 (tras 9d9252f) | pasa | pasa | igual |
| targetrenegade | 56599 | 56599 | pasa | pasa | igual |
| turboesprit | 36888 | 36888 | pasa | pasa | igual |
| wally | 71968 | 71968 | pasa | pasa | igual |
| zynaps | 75680 | 75680 | pasa | pasa | igual |

Pasan 27 de 32 en el cierre (base: 27). Regresiones: ninguna. Mejoras: ninguna.

M1 = `isNextPC`, M2 = `setNextAddress`, M3 = casos de `runTranslated`, M4 = `ownAddress` / `unwind` / comprobaciones de desenrollado, M5 = `jump`. "Mayor" = bytes del método más grande. Los totales cuentan solo los juegos que pasan en ambas corridas.

| juego | M1 | M2 | M3 | M4 own/unwind/chk | M5 jump | mayor método (bytes) | goto_w | bytes de clase |
|---|---|---|---|---|---|---|---|---|
| antattack | 495→209 | 622→258 | 180→172 | 53/7/541 → 54/7/455 | 61→60 | 33429→26952 | 0→0 | 435943→314569 |
| avalon | sin métricas en base y cierre | | | | | | | |
| batman | sin métricas en base y cierre | | | | | | | |
| bombjack | 149→44 | 178→66 | 102→70 | 37/9/235 → 36/9/175 | 11→11 | 13914→11843 | 0→0 | 377322→310427 |
| brucelee | 27→5 | 52→6 | 28→28 | 0/1/27 → 0/1/25 | 3→3 | 17816→15778 | 0→0 | 261610→196513 |
| dizzy | 149→26 | 190→28 | 49→35 | 70/18/224 → 65/18/216 | 1→1 | 15633→8794 | 0→0 | 272790→221725 |
| dynamitedan | 25→17 | 44→19 | 25→25 | 31/31/126 → 24/29/117 | 4→4 | 9647→8126 | 0→0 | 259360→220000 |
| dynamitedan2 | 22→18 | 40→18 | 21→21 | 17/11/44 → 17/11/40 | 6→4 | 20706→18076 | 0→0 | 345226→249865 |
| emlyn | 318→62 | 438→73 | 126→110 | 37/12/221 → 27/12/209 | 26→26 | 33563→31971 | 0→0 | 840569→547532 |
| equinox | 14→10 | 35→12 | 37→37 | 120/18/340 → 118/18/336 | 1→1 | 20595→17312 | 0→0 | 322959→265610 |
| exolon | 21→15 | 32→18 | 28→27 | 17/5/239 → 17/5/243 | 3→3 | 6571→5782 | 0→0 | 325425→281946 |
| fairlight | 66→30 | 92→35 | 37→37 | 15/9/114 → 12/10/103 | 1→1 | 15703→11082 | 0→0 | 294151→218108 |
| greatescape | 49→41 | 93→52 | 62→60 | 14/3/357 → 12/3/345 | 5→5 | 8862→7281 | 0→0 | 433770→358167 |
| headoverheels | 91→51 | 171→68 | 186→193 | 122/32/750 → 126/32/807 | 24→44 | 14991→11526 | 0→0 | 491353→427345 |
| lordsofmidnight | 8→3 | 12→4 | 9→9 | 2/2/25 → 2/2/26 | 2→2 | 39037→13060 | 2→0 | 488803→325248 |
| manicminer | 203→31 | 238→31 | 32→32 | 60/47/59 → 44/38/48 | 0→0 | 30676→19713 | 0→0 | 184224→119646 |
| monty | 36→18 | 67→19 | 33→33 | 29/12/141 → 23/11/139 | 3→3 | 12973→10890 | 0→0 | 330330→279200 |
| movie | 172→33 | 201→39 | 69→68 | 19/7/299 → 17/7/304 | 11→11 | 21877→7852 | 0→0 | 375641→291837 |
| quazatron | 56→30 | 92→31 | 37→37 | 0/0/140 → 0/0/144 | 0→0 | 32420→16657 | 0→0 | 536459→361451 |
| rainbowislands | 156→34 | 322→72 | 189→176 | 151/12/487 → 150/11/433 | 16→16 | 20921→20421 | 0→0 | 532075→454308 |
| rebelstar | 4→1 | 6→1 | 6→6 | 0/0/0 → 0/0/0 | 0→0 | 13846→12196 | 0→0 | 312521→262710 |
| renegade | 95→44 | 164→59 | 76→73 | 42/9/210 → 41/9/201 | 9→9 | 24496→7048 | 0→0 | 340725→248097 |
| renegade128 | 308→87 | 421→105 | 154→149 | 98/16/672 → 97/16/659 | 15→15 | 35878→17116 | 0→0 | 555279→377260 |
| rtype | 198→36 | 254→38 | 62→63 | 36/24/409 → 34/24/416 | 19→16 | 13865→8766 | 0→0 | 347269→284977 |
| saboteur | 270→98 | 301→102 | 121→100 | 37/11/276 → 29/11/160 | 7→5 | 29865→23283 | 0→0 | 405298→270401 |
| saboteur2 | 713→94 | 820→113 | 163→64 | 66/18/472 → 54/18/315 | 3→3 | 23712→29129 | 0→0 | 388595→326135 |
| sirfred | 583→87 | 610→105 | 138→134 | 88/64/809 → 84/64/715 | 8→6 | 17858→16685 | 0→0 | 599189→517577 |
| skooldaze | 721→132 | 781→176 | 143→157 | 102/28/539 → 133/30/442 | 61→59 | 22228→15492 | 0→0 | 449059→350694 |
| targetrenegade | 274→81 | 398→87 | 133→125 | 24/11/368 → 23/11/323 | 30→30 | 14044→10020 | 0→0 | 367395→290641 |
| turboesprit | 206→68 | 373→100 | 128→127 | 382/60/683 → 358/59/651 | 3→3 | 20007→13445 | 0→0 | 796128→596810 |
| wally | 6→3 | 13→4 | 18→18 | 5/1/177 → 6/1/177 | 9→9 | 17482→15488 | 0→0 | 283634→232056 |
| zynaps | 31→16 | 48→17 | 54→44 | 23/2/188 → 19/2/194 | 18→18 | 22477→12157 | 0→0 | 364956→295529 |
| **total (27 que pasan en ambas)** | 4254→1120 | 5660→1384 | 2097→1988 | 1578/455/8159 → 1514/444/7648 | 296→305 | - | 2→0 | 11180999→8592970 |
| **% cambio** | -74% | -76% | -5% | -4% / -2% / -6% | +3% | - | -100% | -23% |

## 3. Profundidad de anidamiento Java

Ventanas de 12000 cuadros; se omite la ventana inicial (cuadro 2, una muestra). "Min" = mínimo de la primera y la última ventana (primera → última); "máx" = máximo de todas las ventanas.

| juego | min base | min cierre | máx base | máx cierre |
|---|---|---|---|---|
| bombjack | 4→4 | 3→3 | 12 | 13 |
| brucelee | 1→4 | 1→4 | 17 | 18 |
| dizzy | 1→5 | 2→8 | 20 | 23 |
| dynamitedan | 1→3 | 1→3 | 14 | 14 |
| dynamitedan2 | 1→4 | 2→4 | 17 | 17 |
| emlyn | 1→22 | 1→18 | 35 | 31 |
| equinox | 2→10 | 2→10 | 26 | 28 |
| exolon | 1→4 | 1→4 | 13 | 13 |
| fairlight | 1→4 | 2→4 | 27 | 27 |
| greatescape | 1→4 | 1→5 | 22 | 22 |
| headoverheels | 2→4 | 2→5 | 45 | 47 |
| lordsofmidnight | 2→2 | 2→2 | 12 | 12 |
| manicminer | 2→2 | 2→2 | 5 | 5 |
| monty | 1→3 | 1→3 | 13 | 15 |
| movie | 2→2 | 2→2 | 16 | 15 |
| quazatron | 1→1 | 1→1 | 14 | 15 |
| rainbowislands | 2→4 | 2→4 | 253 | 274 |
| renegade | 4→2 | 4→2 | 46 | 46 |
| renegade128 | 2→4 | 2→4 | 27 | 27 |
| rtype | 1→3 | 2→3 | 12 | 12 |
| saboteur | 5→4 | 6→3 | 9 | 9 |
| sirfred | 3→11 | 3→10 | 39 | 39 |
| targetrenegade | 1→114 | 1→86 | 142 | 113 |
| turboesprit | 4→3 | 4→3 | 313 | 319 |
| wally | 1→5 | 1→5 | 13 | 13 |
| zynaps | 1→2 | 1→2 | 76 | 124 |
Con ventanas de profundidad en el cierre: 26 de 32. Sin ventanas: antattack, avalon, batman, rebelstar (no corren) y saboteur2 y skooldaze (`StackOverflowError` al medir). Base: 28 de 32. La profundidad del cierre sale de `347fcd9`, antes de `9d9252f`, que no cambia la profundidad de Emlyn ni de Sir Fred.

## 4. Observaciones

- Lockstep: sin regresiones. Los 27 que pasaban en la base siguen pasando. Skool Daze (cuadro 1795 en `dm-b-close`) vuelve a pasar con `9d9252f` (133033, `rzx finished`): 28 de 32. Saboteur 2 sigue sin pasar (8097 en la base, 4685 en el cierre, 4677 tras el arreglo).
- Mayor caída de M1 `isNextPC`: skooldaze 721 a 132, sirfred 583 a 87, emlyn 318 a 62. En los juegos que pasan en ambas corridas, M1 baja un 74% y M2 un 76%; los casos de `runTranslated` (M3) solo un 5%, M4 entre 2% y 6%. Bytes de clase -23% y mayor método -32%. `goto_w` pasa de 2 (lordsofmidnight) a 0.
- Subió más de un 10% solo en tres casos: headoverheels M5 `jump` 24 a 44, skooldaze M4 `ownAddress` 102 a 133 (+30%, pero sus comprobaciones bajan de 539 a 442) y saboteur2 mayor método 23712 a 29129 bytes (no pasa).
- Sin cambio: antattack (diverge en `$3364`, cuadro 0), rebelstar (sin rutina en 2AB6, cuadro 175), batman (no se traduce) y avalon (cortado a mano). Saboteur 2 es el caso conocido.
- Profundidad Java: el mínimo de la última ventana sube en dizzy (5 a 8), greatescape (4 a 5) y headoverheels (4 a 5); el máximo sube en zynaps (76 a 124), rainbowislands (253 a 274) y dizzy (20 a 23), y baja en emlyn (35 a 31) y targetrenegade (142 a 113).
