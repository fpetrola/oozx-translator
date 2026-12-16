# Parada 1: la fuente de los 30 juegos con las fases 1 y 2 (2026-12-16)

Una pasada sin reintento, el `Decompiler` del árbol de trabajo (`baab5e5` y la fase 2), clases de `rt-entry3` (6 de ellas
retraducidas: idénticas byte a byte). Tope de 300 s por método; los 6 más grandes, con los 600 s reales.
Tope de copia: 60 instrucciones de la JVM.

**Resultado:** 25 de 30 completos en una pasada (fase 0: 2). Con el reintento de producción se suman Saboteur y Emlyn,
pero el reintento cambia la clase que corre en esos dos.

| Juego | Entera | Métodos que fallan | Último cuadro | Emuladas fuente/bytecode | s | Líneas | Variables | Etiquetas | Fase 0: fallan |
|---|---|---|---|---|---|---|---|---|---|
| AntAttack | sí | 0 | 0 (igual que su bytecode) | 0/- | 207 | 29229 | 15 | 111 | tiempo: $1C82 $2D28; parsing: $1FDF |
| BombJack | sí | 0 | 127371 final | 0/0 | 12 | 24012 | 9 | 63 | parsing: $E937 |
| BruceLee | sí | 0 | 31264 final | 0/0 | 9 | 14305 | 5 | 46 | parsing: $962E $C121 |
| Dizzy | sí | 0 | 129800 final | 0/0 | 15 | 16540 | 22 | 68 | parsing: $D563 $E8F3 $F7AE $F877 |
| DynamiteDan | sí | 0 | 52879 final | 0/0 | 6 | 16225 | 3 | 40 | parsing: $51200 |
| DynamiteDan2 | sí | 0 | 90625 final | 0/0 | 11 | 18485 | 3 | 85 | parsing: $6C93 |
| Emlyn | no | memoria: $93CB | 7994 | 0/0 | 116 | 41838 | 23 | 122 | parsing: $93CB |
| Equinox | sí | 0 | 69365 final | 0/0 | 9 | 21502 | 3 | 31 | parsing: $BA46 $CFEC |
| Exolon | sí | 0 | 112474 final | 0/0 | 5 | 23942 | 3 | 27 | parsing: $6DD1 |
| Fairlight | sí | 0 | 32586 final | 0/0 | 9 | 15011 | 7 | 70 | parsing: $E5E8 $F1E0 $FD20 |
| GreatEscape | sí | 0 | 115438 final | 0/0 | 8 | 29505 | 10 | 67 | parsing: $F271 |
| HeadOverHeels | sí | 0 | 174364 final | 0/0 | 13 | 39089 | 11 | 78 | parsing: $8E32 $B225 |
| LordsOfMidnight | sí | 0 | 42451 final | 0/0 | 13 | 25588 | 8 | 91 | parsing: $61DD $E348 |
| ManicMiner | sí | 0 | 67812 final | 0/0 | 18 | 7215 | 8 | 50 | parsing: $8636 |
| MontyOnTheRun | sí | 0 | 61198 final | 0/0 | 7 | 22111 | 5 | 55 | parsing: $9932 |
| Movie | sí | 0 | 55354 final | 0/0 | 12 | 24045 | 9 | 85 | parsing: $EB47 $F29B |
| Quazatron | sí | 0 | 198070 final | 0/0 | 19 | 26894 | 1 | 110 | parsing: $B720 |
| RainbowIslands | sí | 0 | 136288 final | 372429/372429 | 27 | 41198 | 12 | 135 | parsing: $b1_D744 $605C $E870 $ECDD |
| Rebelstar | sí | 0 | 175 (igual que su bytecode) | 189/- | 11 | 21753 | 0 | 18 | 0 |
| Renegade | sí | 0 | 29994 final | 0/0 | 8 | 17812 | 12 | 71 | parsing: $840F $883E $8860 $F28C $F4E7 |
| Renegade128 | sí | 0 | 111690 final | 0/0 | 245 | 35969 | 21 | 161 | tiempo: $6CF1 $844F; parsing: $7132 $7C46 $8011 |
| RType | sí | 0 | 29994 final | 0/0 | 10 | 24527 | 13 | 102 | parsing: $7796 $8634 $BE5E |
| Saboteur | no | memoria: clase | - | - | 28 | - | 5 | 0 | tiempo: $F913 |
| Saboteur2 | no | tiempo: $88A8; memoria: $9BD3 | 0 | 0/- | 663 | 14688 | 8 | 11 | tiempo: $88A8; memoria: $9BD3 |
| SirFred | no | memoria: clase | - | - | 531 | - | 10 | 0 | parsing: $5D01 $ED08; tiempo: $9F25 |
| Skooldaze | no | memoria: clase | - | - | 278 | - | 28 | 0 | parsing: $61B0 $6AD9; tiempo: $7DEA |
| TargetRenegade | sí | 0 | 56599 final | 0/0 | 18 | 24031 | 18 | 119 | memoria: clase |
| TurboEsprit | sí | 0 | 36888 final | 487/487 | 22 | 51571 | 29 | 210 | parsing: $7392 $9B08 $9E0F $9F1C $A368 $E0F0 $EF87 $F893 $F9F0 $FAC7 |
| Wally | sí | 0 | 71968 final | 0/0 | 8 | 16125 | 2 | 28 | 0 |
| Zynaps | sí | 0 | 75680 final | 0/0 | 10 | 24117 | 8 | 49 | parsing: $85E7 $AF90 |

**Rebelstar (175) y AntAttack (0)** paran donde para su bytecode, como en las fases 0 y 1; las emuladas son las de su bytecode (Rebelstar 189, AntAttack 0).

**Sir Fred y Skool Daze** pierden la clase entera por memoria de Fernflower, pero no por la copia: Skool Daze la pierde también sin copiar (tope 0), y la misma clase de Sir Fred, descompilada dos veces con 300 s por método, una vez deja la fuente sin `$9F25` (llega al cuadro 103) y otra vez pierde la clase. Están en el borde de los 1500 MB; el resultado depende de la corrida (`nightly/runs/src-f2b`, `src-f2c`). En la fase 1 una corrida dejó la fuente sin un método.

**Variables:** las que quedan en la clase reducida; con todo por variable (fase 1) eran 439 en los 30, con la copia 311.

## Una pasada contra el reintento de producción

| Juego | Una pasada | Con el reintento |
|---|---|---|
| Saboteur | memoria: clase | sí, cuadro 44396 final, 0 emuladas; la clase que corre cambia |
| Emlyn | memoria: $93CB | sí, cuadro 71451 final, 0 emuladas; la clase que corre cambia |
| SirFred | memoria: clase | no: faltan `$9F25` y `$9F28`; la fuente para en el cuadro 103 |
| Skooldaze | memoria: clase | no: sin clase (`Fernflower produced no source`) |
| Saboteur2 | tiempo: $88A8; memoria: $9BD3 | no: falta `$88A8`; la clase que corre cambia |

Saboteur 2 tardó 1922 s con el reintento.

## Tope de copia (23 juegos, sin los de métodos gigantes)

| Tope | Variables (30 juegos) | Instrucciones agregadas | Líneas | Etiquetas | Saltos a etiqueta | Sangría (suma) | s |
|---|---|---|---|---|---|---|---|
| sin copia | 439 | 15722 | 545288 | 1662 | 3480 | 690 | 351 |
| 30 | 362 | 16134 | 545195 | 1673 | 3497 | 675 | 310 |
| **60** | **311** | 18176 | 545605 | 1699 | 3560 | 672 | 306 |
| 100 | 267 | 22144 | 546249 | 1730 | 3617 | 678 | 317 |

Con 60 quedan un 29% menos de variables que sin copia, con un 0,06% más de líneas. Desde 100 crecen líneas, etiquetas y la sangría.
Los 23 se descompilan enteros con todos los topes.

## Para decidir
- **Métodos para la fase 4:** Saboteur `$F913` (sin memoria se lleva la clase), Saboteur 2 `$88A8` y `$9BD3`,
  Skool Daze `$7DEA`, Sir Fred `$9F25`, Emlyn `$93CB`. Renegade 128 `$844F` pasa, pero tarda 245 s.
- **El reintento** rescata a Saboteur y Emlyn cambiando su bytecode (choca con la decisión 1). Sin él, esos dos no tienen fuente.

Datos: `nightly/runs/src-f2/f2.txt`, `rescued.txt`, `identity.txt`; topes en `nightly/runs/src-f2m/lim*.txt`.
