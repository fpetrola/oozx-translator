# Fase 2: el perfil de la grabacion (r4)

Herramientas en `/home/fernando/detodo/spectrum/investigacion/tools/traduccion/nightly`: `EmlynProfiled.java` (subclase de Emlyn que agrega por direccion de instruccion y por direccion de memoria), `emlyn-inventory.py`, `emlyn-profile.py`. Corrida: Lockstep contra la traza de referencia con `-Dprofile=`, llega al cuadro 71451 con EMULATED 0 en 21 s. Salidas en `runs/emlyn-comp/`: `profile.txt` (crudo), `methods.tsv`, `addresses.tsv`, `summary.json`.

Como se atribuye: un metodo es dueno de las direcciones `pc(...)` escritas en su cuerpo y en sus piezas `$XXXX_n`; "corrio" = su direccion de entrada tuvo `pc` ejecutado (o cualquiera de las suyas si no tiene). Los eventos se atribuyen por la direccion de la instruccion en curso. 15 metodos comparten direcciones con otro (codigo inlineado): columna `sharedPcs`. Los llamadores son estaticos (`inventory.json`), no medidos.

## Metodos (1353)

| | |
|---|---|
| corrieron | **1191** |
| nunca corrieron en r4 | **162** (sin evidencia de corrida: quedan con numero salvo evidencia estatica) |
| solo codigo plano (sin pantalla, teclado ni sonido) | 1144 |
| escriben pixeles | 31 ($5DA3 $5E60 $93CC $963E $9698 $973E $975C $9767 $978B $97D2 $98C2 $98CB $98D1 $999A $9AF7 $9CD1 $9CFD $9DDC $C165 $C1CD $DDA3 $FD37 $E44, las 8 versiones $cN_9AF7) |
| escriben atributos | 5 ($5CDD $5F4E $DD52 $DDAC $E44) |
| leen teclado | 8 ($28E $99EB $A674 $A939 $B8D8 $BF0D $C32E $FEA8) |
| hacen sonido (bit 4 del puerto 0xFE cambia) | 3 ($962A 11743 cambios, $961F 8271, $9A2C 620) |
| cambian el borde | 4 ($5CC0 3, $961F 1, $9A2C 2) |

Teclado: $A939 es el centro (162143 corridas, 499899 lecturas: semifilas 0xBF, 0xDF, 0xFD y el puerto 0x1F de joystick en A93F), $28E es KEY-SCAN de la ROM (26715 corridas, las 8 semifilas), $99EB/$A674 leen una vez por cuadro de partido (4467), $B8D8/$C32E/$FEA8 casi nunca (4, 15, 10). Alcance en el grafo desde las raices: teclado 15 metodos; atributos 10; sonido 9; borde 16; pantalla 1183 (las raices incluyen el bucle principal, el alcance no discrimina: hay que usar el grafo inverso en el piloto, no este reparto).

## Direcciones de memoria

17353 direcciones leidas, 10219 escritas, **1956 con un solo escritor** (columna `writers` en `addresses.tsv`, hasta 6 instrucciones por direccion y por lectores; `distinctValues` = valores distintos escritos). Las columnas de valores de `P` en `profile.txt` (mascara de teclas) no sirven: usar solo puerto y cuenta.

## Cruce con deducido.json

134 de sus 152 rutinas existen como metodo y 133 corrieron; sus entradas de sonido (0x961F, 0x962A) y dos de teclado (0xA939, 0xFEA8) coinciden con el perfil; 0x28E y 0x7FF4 son teclado por la ROM o por llamada.

## Repro

`python3 -I emlyn-inventory.py <Emlyn.java> runs/emlyn-comp/inventory.json`, Lockstep con `EmlynProfiled` (ver el comando en `runs/emlyn-comp/prof-lockstep.log` arriba: -DtraceIn=traces/emlyn-fe65.gz -Dprofile=...), `python3 -I emlyn-profile.py inventory.json profile.txt <dir>`.
