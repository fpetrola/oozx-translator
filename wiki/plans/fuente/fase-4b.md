# Fase 4b: los métodos gigantes en piezas, solo para el decompilador (2026-12-17)

`MethodPieces`, después de `SingleEntryLoops`, desde `Decompiler.addClass`. Parte los métodos de más de 10.000 instrucciones de
la JVM en piezas de hasta 2000 (hasta 32 salidas por pieza) y vuelve a pasar `SingleEntryLoops` por los bucles que dejan las
salidas. Una clase sin métodos así queda con los mismos bytes. Una pasada, 600 s por método, `-Xmx1500m`.

**Resultado: los 30 juegos se descompilan enteros**, `javac` sin errores, y la fuente recompilada llega al cuadro de su bytecode
con las mismas emuladas. Rebelstar (175) y AntAttack (0) paran donde para su bytecode; Saboteur 2 llega al cuadro 95535.

| Juego | Entera | Último cuadro | Emuladas fuente/bytecode | s | Líneas | Etiquetas | Segunda corrida |
|---|---|---|---|---|---|---|---|
| SirFred | sí | 21576 final | 0/0 | 344 | 45968 | 160 | entera, 388 s |
| Emlyn | sí | 71451 final | 0/0 | 158 | 45520 | 281 | entera, 166 s |
| Skooldaze | sí | 133033 final | 1016/1016 | 310 | 33248 | 226 | entera, 256 s |
| Saboteur2 | sí | 95535 (como su bytecode) | 564514620/- | 445 | 27212 | 177 | entera, 477 s |
| Saboteur | sí | 44396 final | 0/0 | 152 | 21879 | 186 | — |
| BruceLee | sí | 31264 final | 0/0 | 5 | 12990 | 45 | — |
| Wally | sí | 71968 final | 0/0 | 4 | 14321 | 30 | — |
| TurboEsprit | sí | 36888 final | 487/487 | 16 | 47968 | 210 | — |
| Quazatron | sí | 198070 final | 0/0 | 11 | 24978 | 116 | — |
| ManicMiner | sí | 67812 final | 0/0 | 9 | 6832 | 53 | — |
| Rebelstar | sí | 175 (como su bytecode) | 189/- | 4 | 18827 | 18 | — |
| Dizzy | sí | 129800 final | 0/0 | 9 | 15044 | 69 | — |
| Movie | sí | 55354 final | 0/0 | 6 | 22647 | 86 | — |
| BombJack | sí | 127371 final | 0/0 | 6 | 22956 | 66 | — |
| RainbowIslands | sí | 136288 final | 372429/372429 | 15 | 37821 | 127 | — |
| HeadOverHeels | sí | 174364 final | 0/0 | 6 | 35492 | 79 | — |
| TargetRenegade | sí | 56599 final | 0/0 | 13 | 22882 | 120 | — |
| Equinox | sí | 69365 final | 0/0 | 6 | 18764 | 29 | — |
| Exolon | sí | 112474 final | 0/0 | 5 | 21219 | 29 | — |
| Renegade | sí | 29994 final | 0/0 | 6 | 16994 | 72 | — |
| RType | sí | 29994 final | 0/0 | 7 | 22325 | 101 | — |
| MontyOnTheRun | sí | 61198 final | 0/0 | 6 | 20505 | 55 | — |
| GreatEscape | sí | 115438 final | 0/0 | 7 | 27738 | 67 | — |
| Zynaps | sí | 75680 final | 0/0 | 7 | 22389 | 48 | — |
| DynamiteDan2 | sí | 90625 final | 0/0 | 7 | 16664 | 86 | — |
| Fairlight | sí | 32586 final | 0/0 | 6 | 14656 | 69 | — |
| DynamiteDan | sí | 52879 final | 0/0 | 3 | 14608 | 40 | — |
| LordsOfMidnight | sí | 42451 final | 0/0 | 7 | 23144 | 91 | — |
| AntAttack | sí | 0 (como su bytecode) | 0/- | 224 | 26097 | 113 | — |
| Renegade128 | sí | 111690 final | 0/0 | 282 | 33817 | 162 | — |

- Bloques del método más grande de cada gigante: Sir Fred `$9F25` 480, Emlyn `$93CB` 503, Skool Daze `$7DEA` 901,
  Saboteur 2 `$88A8` 627 (antes 1706, 2284, 1997 y 2668).
- Clase que corre: idéntica en Movie, Wally, Zynaps, Dizzy y Bruce Lee.
- Marcos de Java (`depth.sh`) de la fuente recompilada: Sir Fred máximo 24 (bytecode 22), Emlyn 19 (bytecode 18).
- Datos: `nightly/runs/src-f4d/f4d.txt`, `f4d-2.txt`, `identity.txt`, `depth-*.txt`.
