# Cierre del plan de la fuente (fase 6)

Fecha 2026-12-18, HEAD 35c7b21. Datos de hoy: `nightly/runs/src-f5a/f5a.txt` (descompilación con el código de `35c7b21`, `javac` y lockstep de la fuente recompilada). Fase 0: `wiki/plans/fuente/base.md`.

**Resultado:** juegos con la fuente entera: 2 de 30 en la fase 0, 30 de 30 hoy. Errores de `javac`: 0 en los 30. Todos los que
su bytecode lleva hasta el final de la grabación la llegan también por fuente con las mismas emuladas
(RainbowIslands 372429, TurboEsprit 487, Skooldaze 1016, el resto 0). Saboteur2 (cuadro 95535), Rebelstar (175) y AntAttack (0) cortan donde corta su bytecode.

| Juego | F0 entera | F0 métodos que fallan | F0 líneas | F0 último cuadro | F0 emuladas | Hoy entera | Hoy líneas | Hoy errores javac | Hoy último cuadro | Hoy emuladas | Catálogo |
|---|---|---|---|---|---|---|---|---|---|---|---|
| AntAttack | no | tiempo: $1C82 $2D28; parsing: $1FDF | 22875 | 0 | 0/- | sí | 26099 | 0 | 0 (se corta) | 0/- | no entra |
| BombJack | no | parsing: $E937 | 22428 | 0 | 0/0 | sí | 22930 | 0 | 127371 (fin) | 0/0 | regenerado |
| BruceLee | no | parsing: $962E $C121 | 12337 | 0 | 0/0 | sí | 12986 | 0 | 31264 (fin) | 0/0 | regenerado |
| Dizzy | no | parsing: $D563 $E8F3 $F7AE $F877 | 11615 | 0 | 0/0 | sí | 15044 | 0 | 129800 (fin) | 0/0 | regenerado |
| DynamiteDan | no | parsing: $51200 | 15580 | 41 | 0/0 | sí | 14610 | 0 | 52879 (fin) | 0/0 | regenerado |
| DynamiteDan2 | no | parsing: $6C93 | 18120 | 160 | 0/0 | sí | 16663 | 0 | 90625 (fin) | 0/0 | regenerado |
| Emlyn | no | parsing: $93CB | 48182 | 7994 | 0/0 | sí | 45553 | 0 | 71451 (fin) | 0/0 | regenerado |
| Equinox | no | parsing: $BA46 $CFEC | 20283 | 81 | 0/0 | sí | 18764 | 0 | 69365 (fin) | 0/0 | regenerado |
| Exolon | no | parsing: $6DD1 | 23173 | 58 | 0/0 | sí | 21219 | 0 | 112474 (fin) | 0/0 | regenerado |
| Fairlight | no | parsing: $E5E8 $F1E0 $FD20 | 10631 | 53 | 0/0 | sí | 14654 | 0 | 32586 (fin) | 0/0 | regenerado |
| GreatEscape | no | parsing: $F271 | 29840 | 1 | 0/0 | sí | 27738 | 0 | 115438 (fin) | 0/0 | regenerado |
| HeadOverHeels | no | parsing: $8E32 $B225 | 38471 | 56 | 0/0 | sí | 35508 | 0 | 174364 (fin) | 0/0 | regenerado |
| LordsOfMidnight | no | parsing: $61DD $E348 | 23133 | 0 | 0/0 | sí | 23143 | 0 | 42451 (fin) | 0/0 | regenerado |
| ManicMiner | no | parsing: $8636 | 4553 | 332 | 0/0 | sí | 6841 | 0 | 67812 (fin) | 0/0 | regenerado |
| MontyOnTheRun | no | parsing: $9932 | 20440 | 1725 | 0/0 | sí | 20503 | 0 | 61198 (fin) | 0/0 | regenerado |
| Movie | no | parsing: $EB47 $F29B | 24884 | 1 | 0/0 | sí | 22640 | 0 | 55354 (fin) | 0/0 | regenerado |
| Quazatron | no | parsing: $B720 | 26735 | 0 | 0/0 | sí | 24983 | 0 | 198070 (fin) | 0/0 | regenerado |
| RType | no | parsing: $7796 $8634 $BE5E | 24916 | 1 | 0/0 | sí | 22339 | 0 | 29994 (fin) | 0/0 | regenerado |
| RainbowIslands | no | parsing: $b1_D744 $605C $E870 $ECDD | 37519 | 41 | 0/372429 | sí | 37823 | 0 | 136288 (fin) | 372429/372429 | regenerado |
| Rebelstar | sí | 0 | 21753 | 175 (igual que su bytecode) | 189/- | sí | 18827 | 0 | 175 (se corta) | 189/- | no entra |
| Renegade | no | parsing: $840F $883E $8860 $F28C $F4E7 | 13107 | 16 | 0/0 | sí | 16989 | 0 | 29994 (fin) | 0/0 | regenerado |
| Renegade128 | no | tiempo: $6CF1 $844F; parsing: $7132 $7C46 $8011 | 25998 | 32 | 0/0 | sí | 33817 | 0 | 111690 (fin) | 0/0 | regenerado |
| Saboteur | no | tiempo: $F913 | 16374 | 10 | 0/0 | sí | 21732 | 0 | 44396 (fin) | 0/0 | regenerado |
| Saboteur2 | no | tiempo: $88A8; memoria: $9BD3 | 14688 | 0 | 0/- | sí | 26585 | 0 | 95535 (se corta) | 564514620/- | no entra |
| SirFred | no | parsing: $5D01 $ED08; tiempo: $9F25 | 41880 | 1 | 0/0 | sí | 45187 | 0 | 21576 (fin) | 0/0 | regenerado |
| Skooldaze | no | parsing: $61B0 $6AD9; tiempo: $7DEA | 23885 | 29 | 0/1016 | sí | 33274 | 0 | 133033 (fin) | 1016/1016 | regenerado |
| TargetRenegade | no | memoria: clase | - | - | - | sí | 22882 | 0 | 56599 (fin) | 0/0 | regenerado |
| TurboEsprit | no | parsing: $7392 $9B08 $9E0F $9F1C $A368 $E0F0 $EF87 $F893 $F9F0 $FAC7 | 45718 | 34 | 35/487 | sí | 47962 | 0 | 36888 (fin) | 487/487 | regenerado |
| Wally | sí | 0 | 16293 | 71968 (final) | 0/0 | sí | 14322 | 0 | 71968 (fin) | 0/0 | regenerado |
| Zynaps | no | parsing: $85E7 $AF90 | 22542 | 713 | 0/0 | sí | 22376 | 0 | 75680 (fin) | 0/0 | regenerado |

## Catálogo

- Regeneradas 27 fuentes de `translator/src/main/java/com/fpetrola/z80/minizx/emulation/` desde `src-f5a/f5a/<Juego>/<Juego>.java` (se antepone el `package`). Salen: Saboteur2, Rebelstar, AntAttack (el bytecode no llega al final); Batman (excluido) y DD, JetSetWilly, Game (viejos, fuera de los 30) no se tocaron.
- Cada una compila en el módulo `translator` y, por lockstep desde las clases del catálogo (`target/classes`), llega al último cuadro de la tabla con las mismas emuladas.
- Emlyn: reemplaza el prototipo sin commitear.

## Runtime

- Borrados `isOwnAddress(int...)` y `ownAddress(int...)` (la versión sin pila): ninguna fuente regenerada ni del catálogo restante las usa.
- Siguen `StackException`, `isOwnAddress(StackException, int...)` y `ownAddress(StackException, int...)`: `MiniZX` y `PlayTranslatedGame` usan `StackException` (la interrupción que deja un desenrollado la lanza) y `Game.java`, `DD.java`, `JetSetWilly.java` y `Batman.java` del catálogo viejo la atrapan. Para borrarla hay que decidir qué pasa con esas cuatro fuentes y reescribir la interrupción de `MiniZX`.

## Batería

`dev.sh battery` (RecordedProgramTests, RoutinesTests, CodeVersionsTest, SpectrumApplicationTest): OK, 440 tests.
