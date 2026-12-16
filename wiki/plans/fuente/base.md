# Fase 0: línea de base de la fuente (2026-12-16)

Una descompilación por clase, sin reintento, con el `Decompiler` de `1ea5269` (Fernflower de hoy, `-Xmx1500m`). Clases de
`nightly/runs/rt-entry3/work`; Movie retraducido con `1ea5269` da la misma clase byte a byte. Topes: 600 s por juego y
300 s por método (el código usa 600); Renegade128 y AntAttack no terminaron así y se repitieron con 100 s por método.

**Resultado:** 2 de 30 juegos se descompilan enteros (Wally y Rebelstar); solo Wally llega al final de su grabación.
Los 29 que entregan fuente compilan sin errores de `javac`. Los que fallan corren hasta el primer método que falta.

| Juego | Regiones | Métodos que fallan | Último cuadro de la fuente | Emuladas fuente / bytecode | Líneas | Etiquetas | Saltos a etiqueta | `isNextPC` | Sangría | s | MB |
|---|---|---|---|---|---|---|---|---|---|---|---|
| AntAttack | 15 | tiempo: $1C82 $2D28; parsing: $1FDF | 0 | 0/- | 22875 | 37 | 57 | 5 | 16 | 209 | 781 |
| BombJack | 11 | parsing: $E937 | 0 | 0/0 | 22428 | 27 | 34 | 15 | 44 | 136 | 804 |
| BruceLee | 3 | parsing: $962E $C121 | 0 | 0/0 | 12337 | 36 | 77 | 1 | 19 | 17 | 729 |
| Dizzy | 12 | parsing: $D563 $E8F3 $F7AE $F877 | 0 | 0/0 | 11615 | 16 | 21 | 0 | 12 | 92 | 635 |
| DynamiteDan | 4 | parsing: $51200 | 41 | 0/0 | 15580 | 33 | 64 | 1 | 19 | 10 | 561 |
| DynamiteDan2 | 6 | parsing: $6C93 | 160 | 0/0 | 18120 | 77 | 166 | 4 | 36 | 15 | 1573 |
| Emlyn | 26 | parsing: $93CB | 7994 | 0/0 | 48182 | 129 | 250 | 10 | 29 | 134 | 1667 |
| Equinox | 5 | parsing: $BA46 $CFEC | 81 | 0/0 | 20283 | 22 | 88 | 1 | 23 | 15 | 1252 |
| Exolon | 6 | parsing: $6DD1 | 58 | 0/0 | 23173 | 20 | 36 | 2 | 20 | 7 | 926 |
| Fairlight | 8 | parsing: $E5E8 $F1E0 $FD20 | 53 | 0/0 | 10631 | 28 | 39 | 4 | 28 | 103 | 670 |
| GreatEscape | 7 | parsing: $F271 | 1 | 0/0 | 29840 | 64 | 108 | 5 | 20 | 9 | 732 |
| HeadOverHeels | 14 | parsing: $8E32 $B225 | 56 | 0/0 | 38471 | 55 | 101 | 5 | 49 | 14 | 680 |
| LordsOfMidnight | 5 | parsing: $61DD $E348 | 0 | 0/0 | 23133 | 78 | 90 | 0 | 36 | 65 | 664 |
| ManicMiner | 7 | parsing: $8636 | 332 | 0/0 | 4553 | 16 | 25 | 1 | 14 | 109 | 477 |
| MontyOnTheRun | 3 | parsing: $9932 | 1725 | 0/0 | 20440 | 42 | 63 | 1 | 21 | 8 | 551 |
| Movie | 11 | parsing: $EB47 $F29B | 1 | 0/0 | 24884 | 50 | 168 | 5 | 29 | 45 | 1120 |
| Quazatron | 1 | parsing: $B720 | 0 | 0/0 | 26735 | 110 | 196 | 0 | 47 | 22 | 1723 |
| RainbowIslands | 18 | parsing: $b1_D744 $605C $E870 $ECDD | 41 | 0/372429 | 37519 | 79 | 228 | 9 | 25 | 79 | 1078 |
| Rebelstar | 0 | 0 | 175 (igual que su bytecode) | 189/- | 21753 | 18 | 37 | 0 | 15 | 13 | 902 |
| Renegade | 14 | parsing: $840F $883E $8860 $F28C $F4E7 | 16 | 0/0 | 13107 | 38 | 62 | 1 | 23 | 11 | 695 |
| Renegade128 | 11 | tiempo: $6CF1 $844F; parsing: $7132 $7C46 $8011 | 32 | 0/0 | 25998 | 65 | 91 | 1 | 23 | 223 | 977 |
| RType | 11 | parsing: $7796 $8634 $BE5E | 1 | 0/0 | 24916 | 52 | 103 | 2 | 36 | 22 | 1292 |
| Saboteur | 4 | tiempo: $F913 | 10 | 0/0 | 16374 | 29 | 37 | 4 | 19 | 310 | 686 |
| Saboteur2 | 7 | tiempo: $88A8; memoria: $9BD3 | 0 | 0/- | 14688 | 11 | 12 | 1 | 12 | 317 | 1722 |
| SirFred | 18 | parsing: $5D01 $ED08; tiempo: $9F25 | 1 | 0/0 | 41880 | 39 | 69 | 8 | 17 | 319 | 675 |
| Skooldaze | 21 | parsing: $61B0 $6AD9; tiempo: $7DEA | 29 | 0/1016 | 23885 | 57 | 112 | 3 | 22 | 501 | 630 |
| TargetRenegade | 10 | memoria: clase | - | - | - | - | - | - | - | 25 | 1717 |
| TurboEsprit | 38 | parsing: $7392 $9B08 $9E0F $9F1C $A368 $E0F0 $EF87 $F893 $F9F0 $FAC7 | 34 | 35/487 | 45718 | 124 | 252 | 8 | 25 | 323 | 1286 |
| Wally | 4 | 0 | 71968 (final) | 0/0 | 16293 | 27 | 49 | 2 | 21 | 12 | 977 |
| Zynaps | 12 | parsing: $85E7 $AF90 | 713 | 0/0 | 22542 | 35 | 63 | 3 | 21 | 6 | 604 |

- **parsing**: `parsing failure!`. **tiempo**: pasó el tope por método. **memoria: clase**: no entregó la clase.
- Los tiempos son con otra sesión usando la máquina. Emuladas: en una corrida que se corta no son comparables con las del bytecode.
- Regiones: `regions.py`, sin cambios contra la sección 1 del plan (312). Instrucciones copiadas por nosotros: 0.
- **Sin medir:** qué entradas de cada región usa la grabación.
- Herramientas: `nightly/patches/fuente/source.sh`, `Source.java`, `metrics.py`. Datos: `nightly/runs/src-base/base.txt` y `base-mpm100.txt`.
