# Cierre: 32 juegos contra la fase 0

Fase 0 `runs/dm-f0-base`, final `runs/dm-final2` (`5ea2509`, 2026-12-15). Cada celda es fase 0 → final. ✅ llega al final de la grabación.

Son 30 de los 32 juegos más el control de Jet Set Willy (solo traducción). Faltan Batman (la traducción falla) y Avalon (la traducción no termina); los dos están igual que en la fase 0.

| Juego | Último frame | M1 `isNextPC` | M2 `setNextAddress` | M3 casos de `runTranslated` | `goOnFrom` (parte de M5) | Bytes de clase | Regiones irreducibles |
|---|---|---|---|---|---|---|---|
| antattack | 0 ❌ | 495 → 72 | 622 → 96 | 180 → 103 | 2 → 3 | 435943 → 304014 | 1 → 9 |
| bombjack | 127371 ✅ | 149 → 19 | 178 → 30 | 102 → 8 | 16 → 17 | 377322 → 307793 | 1 → 6 |
| brucelee | 31264 ✅ | 27 → 4 | 52 → 4 | 28 → 2 | 2 → 3 | 261610 → 197690 | 0 → 3 |
| dizzy | 129800 ✅ | 149 → 6 | 190 → 6 | 49 → 11 | 7 → 9 | 272790 → 219535 | 0 → 4 |
| dynamitedan | 52879 ✅ | 25 → 1 | 44 → 2 | 25 → 2 | 4 → 6 | 259360 → 218715 | 0 → 2 |
| dynamitedan2 | 90625 ✅ | 22 → 7 | 40 → 7 | 21 → 8 | 0 → 2 | 345226 → 242872 | 0 → 3 |
| emlyn | 71451 ✅ | 318 → 25 | 438 → 25 | 126 → 21 | 2 → 4 | 840569 → 545261 | 1 → 19 |
| equinox | 69365 ✅ | 14 → 3 | 35 → 3 | 37 → 10 | 8 → 8 | 322959 → 263922 | 0 → 3 |
| exolon | 112474 ✅ | 21 → 10 | 32 → 12 | 28 → 17 | 15 → 17 | 325425 → 283450 | 0 → 6 |
| fairlight | 32586 ✅ | 66 → 7 | 92 → 8 | 37 → 5 | 5 → 7 | 294151 → 217884 | 0 → 7 |
| greatescape | 115438 ✅ | 49 → 7 | 93 → 9 | 62 → 6 | 72 → 71 | 433770 → 355536 | 0 → 7 |
| headoverheels | 174364 ✅ | 91 → 14 | 171 → 24 | 186 → 20 | 64 → 66 | 491353 → 428381 | 0 → 13 |
| jsw | — | 14 → 4 | 20 → 4 | 7 → 6 | 0 → 0 | 162237 → 125680 | 0 → 1 |
| lordsofmidnight | 42451 ✅ | 8 → 3 | 12 → 3 | 9 → 4 | 6 → 7 | 488803 → 326215 | 0 → 4 |
| manicminer | 67812 ✅ | 203 → 17 | 238 → 17 | 32 → 16 | 0 → 2 | 184224 → 118935 | 0 → 4 |
| monty | 61198 ✅ | 36 → 1 | 67 → 1 | 33 → 7 | 5 → 7 | 330330 → 279026 | 0 → 2 |
| movie | 55354 ✅ | 172 → 11 | 201 → 12 | 69 → 18 | 23 → 23 | 375641 → 292670 | 1 → 8 |
| quazatron | 198070 ✅ | 56 → 1 | 92 → 2 | 37 → 3 | 25 → 17 | 536459 → 361212 | 0 → 1 |
| rainbowislands | 136288 ✅ | 156 → 23 | 322 → 43 | 189 → 50 | 13 → 14 | 532075 → 461663 | 0 → 15 |
| rebelstar | 175 ❌ | 4 → 0 | 6 → 0 | 6 → 3 | 0 → 1 | 312521 → 262409 | 0 → 0 |
| renegade | 29994 ✅ | 95 → 12 | 164 → 16 | 76 → 11 | 24 → 23 | 340725 → 250797 | 2 → 8 |
| renegade128 | 111690 ✅ | 308 → 30 | 421 → 50 | 154 → 57 | 160 → 151 | 555279 → 384963 | 3 → 6 |
| rtype | 29994 ✅ | 198 → 11 | 254 → 10 | 62 → 17 | 46 → 45 | 347269 → 293593 | 0 → 7 |
| saboteur | 44396 ✅ | 270 → 10 | 301 → 13 | 121 → 14 | 21 → 23 | 405298 → 272404 | 0 → 2 |
| saboteur2 | 8097 ❌ → 2801 ❌ | 713 → 31 | 820 → 36 | 163 → 30 | 16 → 20 | 388595 → 352243 | 0 → 1 |
| sirfred | 21576 ✅ | 583 → 42 | 610 → 48 | 138 → 59 | 46 → 47 | 599189 → 554870 | 0 → 12 |
| skooldaze | 133033 ✅ | 721 → 88 | 781 → 112 | 143 → 114 | 7 → 9 | 449059 → 364616 | 0 → 11 |
| targetrenegade | 56599 ✅ | 274 → 7 | 398 → 10 | 133 → 30 | 60 → 61 | 367395 → 290637 | 0 → 5 |
| turboesprit | 36888 ✅ | 206 → 30 | 373 → 55 | 128 → 43 | 59 → 59 | 796128 → 596618 | 0 → 25 |
| wally | 71968 ✅ | 6 → 2 | 13 → 2 | 18 → 4 | 3 → 4 | 283634 → 232599 | 0 → 3 |
| zynaps | 75680 ✅ | 31 → 15 | 48 → 16 | 54 → 21 | 17 → 18 | 364956 → 295682 | 0 → 7 |
| **Total** | | **5480 → 513** | **7128 → 676** | **2453 → 720** | **728 → 744** | **12480295 → 9701885** | **9 → 204** |

## Marcos de Java anidados (M6, media / máximo de la última ventana medida)

| Juego | Fase 0 | Final |
|---|---|---|
| sirfred | 19 / 39 | 10 / 27 |
| emlyn | 26 / 35 | 10 / 18 |
| renegade | 24 / 46 | 3 / 16 |

## Siguen sin pasar
- **Saboteur 2**: `StackOverflowError`, ya fallaba en la fase 0; el frame donde corta cambia con la forma del código (8097, 4685, 2801).
- **Rebelstar** (frame 175) y **Ant Attack** (frame 0): igual que en la fase 0.
- **Batman** y **Avalon**: no se traducen.
