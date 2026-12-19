# Experimento: la pantalla del partido de Emlyn a objetos (primer tramo)

Fecha: 2026-12-19. Sigue a `oop-camara-sonido.md` con la misma técnica, sobre la misma copia (`translator/src/annotated-oop`). No hay nada commiteado. Lo hizo Opus.

## Resultado

Lo que sigue a la cámara en la mitad de física de la interrupción (`$A65F-$A681` y `$9A42-$9AE2`: orden de dibujo, pre-render, tecla T, derivados de la cámara, franja de marcas curvas y **el generador del código de las diagonales**) y los dos primeros pasos de la mitad de dibujo (`$9689-$971E` borrado de la ventana, `$971F-$9766` línea de mitad de cancha) quedaron sin registros ni banderas en la clase nueva `Screen`. En la ISR, 91 líneas de la mitad de física pasaron a `screen.prepare(camera, match);`, y 43 de la de dibujo a `screen.clear();` y `screen.halfwayLine();`; se borraron 20 métodos-tajada.

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` con `ranges7` + `A65F-A681,9A42-9AE2,9689-9766` | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros (incluye la pantalla), T-states distintos en 0 |
| Registros sueltos distintos | 6.634 cuadros contra 6.124 (+510; ver abajo) |
| Fuzz de `prepare` (`-Dball -Dfrom=A65F`, nuevo) | 6 × 20.000 (semillas 3-6, 8, 9; tres con `-DswapAt` en las 101 instrucciones), 0 diferencias; cubre 101 de 101 |
| Fuzz de la mitad de dibujo (`-Ddraw -Dfrom=9689`, nuevo) | 3 × 20.000 (semillas 2, 3; 4 con `-DswapAt` en las 52 instrucciones de la mitad de cancha), 0 diferencias; cubre 136 de 136 y 52 de 52 |
| Regresión (`-Dball`, `from=9E36`, `from=A594`, 20.000 c/u) | 0 diferencias |
| Mutantes | 11 de 11 detectados (7 de `prepare`, 4 de la mitad de dibujo) |
| `live.py` | todas las salidas nuevas muertas; D en `$9ADC` es un falso positivo (a mano, abajo); A y E hacia `$9B1C` los pone Java |

## Alcance

| Tramo | Qué es | Estado |
|---|---|---|
| `$A65F-$A673` | `DRAW_ORDER_READY` → copia `DRAW_ORDER_NEXT` a `DRAW_ORDER` (LDIR de 8) y lo baja | `Screen.publishDrawOrder` |
| `$A674-$A681` | pre-render de las entidades 6 a 3 (`CALL $9B1C` con IY = `$9361`, A = 4, E = 0) y `JP $9A42` | `prepare`: el pre-render sigue en el juego, vía `code.call` |
| `$9A42-$9A4C` | tecla T → `QUIT_REQUESTED` | `Match.readQuitKey` |
| `$9A4D-$9A62` | `CAMERA_X_PHASE` y `CAMERA_X_BYTE` | `Camera.split` (lo que `oop-camara-sonido.md` dejaba para `Camera`) |
| `$9A63-$9A8E` | puntero de la franja de marcas curvas: tabla `$8000`, saltea columnas | `Screen.strip`, `skipColumns` |
| `$9A8F-$9AE2` | el generador: operando de `$989B`, sentido, máscaras, cuerpo en `$9AFB` | `Screen.generateDiagonal`, `rotate`, `emit` |
| `$9689-$971E` | borrado de la ventana (PUSH DE con SP en la pantalla) | `Screen.clear` |
| `$971F-$9766` | línea de mitad de cancha | `Screen.halfwayLine` |

Es cerrado: `xref.py` no encuentra saltos de afuera a `$A65F-$A681` ni a `$9A42-$9AE2` salvo `$9E33 JP NZ,A65F` (la ISR cuando no hay física de entidades) y los de la cámara; `$9164 JP NZ,A660` y `$9AF0 DJNZ 9A72` son datos mal decodificados (tablas `$9100` y `$9AE3`). Entradas de la mitad de dibujo: `$9689` (por `JP C` de `$967C` o cayendo de `$9686`).

## La clase

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Screen` | — | 219 | nueva: `prepare`, `clear`, `halfwayLine`, `publishDrawOrder`, `strip`, `skipColumns`, `generateDiagonal`, `rotate`, `emit` |
| `Camera` | 173 | 184 | `split()` ($9A4D) |
| `Match` | 243 | 251 | `readQuitKey()` ($9A42) |
| `Z80Code` | 119 | 123 | las regiones `A65F`, `9A42`, `9689`, `971F` |
| `Emlyn` | 32.553 | 31.602 | los dos bloques de la ISR → tres llamadas; 20 métodos borrados (`delm.py`); campo `screen` |

**Por qué una clase nueva y no `Camera`:** la cámara es la posición de la ventana (`CAMERA_X`, objetivo, ventaja) y ya tiene ahora sus derivados; lo de acá es el estado del dibujo (orden de los sprites, puntero de marcas, código generado, la pantalla misma) que la lee, y la mitad de dibujo entera va a ir acá. `abstracciones.md` lo reparte en `Sprite`, `Cancha` y `Pantalla`; con una sola entrada en la ISR por mitad, `Screen` es el dueño de "lo que se dibuja en la interrupción" y los conceptos quedan como métodos.

## El código que se reescribe solo

`$9A8F-$9AE2` escribe código que después corre `drawPitchDiagonal` (`$9AF3`, ocho variantes `drawPitchDiagonalBodyV0..V7` en la fuente anotada: 4 fases finas × 2 sentidos). Hay dos niveles:

1. **El generador se modifica a sí mismo**: escribe en `$9ACE` y `$9AD8` el opcode de rotación (RLCA `07` o RRCA `0F`) y en `$9AE0` el operando de su `LD (HL),n` (DEC L `2D` o INC L `2C`), y enseguida los ejecuta. Se convirtió así: Java escribe esos tres bytes como el original y, **en la instrucción original**, los lee de la memoria (`rotate` lee `$9ACE`/`$9AD8` y elige RLCA o RRCA; el `LD (HL),n` de `$9ADF` copia lo que hay en `$9AE0`). Un opcode distinto de `07`/`0F` tira excepción. Así el Java hace lo que diga la memoria y no lo que "debería" decir.
2. **El código generado** (`$9AF4` el operando de `LD DE,nn`, el cuerpo desde `$9AFB`: 6 × `[INC L|DEC L] LD (HL),máscara INC H`) se escribe byte por byte como el original y **se queda en el juego**: lo llama el bucle de diagonales de la mitad de dibujo (`$9844`, `$9891`), que no se convirtió. Convertir el cuerpo sería tener otra vez las ocho variantes en Java; mientras el bucle que lo llama siga en el juego, no hace falta.

El costo de `$9ACE`/`$9AD8` en la fuente anotada es `pc(…, 0, 0)` seguido de `tstates(4); fetched(1)` (la traducción mira el opcode antes de cobrarlo); `oop-costs.py` ahora lo toma como 1 lectura y 4 T cuando el byte en `mem.bin` es `07`/`0F`.

## Lo que el código deja ver

```java
void prepare(Camera camera, Match match) {
   if (DRAW_ORDER_READY != 0) publishDrawOrder();
   code.call(game::prerenderSprites);              // entidades 6 a 3
   match.readQuitKey();
   int x = camera.split();
   CURVES_POINTER = skipColumns(strip(x), (x >> 2 & 7) ^ 7);
   generateDiagonal();
}
```

- **La franja de marcas curvas**: en `$8000` hay 4 filas de 32 bytes (una por fase fina) con una palabra cada 8 bytes de cámara; cada palabra apunta a una lista por columna de `(marca ≠ 0, largo, largo + 1 bytes)` que termina en 0. Se saltean las `7 − (CAMERA_X_BYTE & 7)` columnas de la izquierda.
- **El sentido de las diagonales** cambia en `CAMERA_X_BYTE = 0x46` (70): de ahí a la derecha RRCA / INC L, a la izquierda RLCA / DEC L. La máscara inicial sale de `DIAGONAL_MASKS` con índice `(fase + 4·derecha)·2`.
- **El borrado** son 17 filas de caracteres (la 7 del primer tercio y las 16 de abajo), columnas 3 a 28: 13 `PUSH DE` por línea de pixeles. Las escrituras van una instrucción por vez después de su `code.at`, porque un fin de cuadro puede caer adentro (ver La ISR).
- **La línea de mitad de cancha**: columna `~CAMERA_X_BYTE + 0x4D + (fase < 3)`, solo si es menor que 0x1D; 5 filas en el primer tercio, 7 en el segundo y 4 líneas más.

## La ISR

**Los fines de cuadro sí caen adentro de la ISR.** `oop-camara-sonido.md` decía que ninguno cae en la cámara; en estos tramos sí: de los 510 cuadros de más, 208 terminan con el PC adentro de los rangos nuevos y 290 en `playSoundEffects` (`$954F-$963D`), entre la salida `JP $9A2C` y los `POP` de `$9A37`, donde el sonido todavía no pisó los registros que el original dejaba del generador (D = `$24`, E = `$36`, HL, B = 0). Por eso las escrituras de la pantalla y el estado van en orden exacto con el reloj: la memoria al fin de cuadro coincide (0 cuadros distintos). Los registros sueltos se restauran en los `POP` del final.

`IY` se pone exacto antes del pre-render (`$9361`), igual que A y E. SP queda como en el original después del borrado (`game.SP(sp)`): `live.py` no lo sigue, y aunque el original lo recarga en `$976A` antes de usarlo, ponerlo cuesta una línea.

## Registros sueltos: prueba de vida

```
python3 live.py <ranges9 con A174-A593 partido en A174-A22A,A234-A593> \
  jp=C777:C778:13 jp=9571:9572:6 jp=94DE:94EF:8 jp=954E=6E0E jp=162C=5CC0 jp=B74B:B752:6 cut=6E18 isr=963E
```

| Salida | Vivos | Veredicto |
|---|---|---|
| `$A67C CALL $9B1C` | A (`$9B20 LD (925F),A`), E (`$9C0D`) | exactos: `game.A(4)`, `game.E(0)` |
| `$9ADC JP $9A2C` | D en `$95A6 RET NZ` | falso positivo, a mano (abajo) |
| `$9734 JR NC,$9767`, `$9766` cae a `$9767` | ninguno | muertos |
| `$971C` (antes de juntar `9689-971E` con `971F-9766`) | ninguno | muertos |
| Salidas anteriores | iguales (solo cambia el orden de las líneas) | |

**D en `$9ADC`, a mano.** `$9A2C` llama a `playSoundEffects` (`$954F`) si no hay pausa. Ahí: `LD B,06; LD C,00`; el bucle `$9556` recorre los 6 canales y el único lugar donde C deja de ser 0 es `$955F LD D,A; LD C,B`. Si C sigue en 0, `$9565 RET Z`. Entonces todo camino que llega a `$9568` (y a `$95A3 LD A,D`) pasó por `$955F`, que carga D. `live.py` no ve la correlación entre C y D.

## Verificación

1. `oop-vtanda.sh <copia> <ranges7>,A65F-A681,9A42-9AE2,9689-9766`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 6634 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 2332 frames and outside in: {A: 2283, F: 2649, H: 992, L: 996, C: 301, D: 1067, E: 1909, B: 430}`.
   Solo con la mitad de física (antes de `clear`/`halfwayLine`) dio 6.622; la copia de HEAD, 6.124. Comparando los dos frame logs cuadro por cuadro (`vth` contra `vtk`): 498 cuadros nuevos, ninguno desaparece; 208 con PC en los rangos nuevos y 290 en el sonido y la salida de la ISR. Por registro, E 460, D 233, H 211, L 211, F 201, A 172, C 153, B 89. La mitad de dibujo suma 12 más.
2. Fuzz. Cambios en `OopFuzz` (639 → 644 líneas, más una condición en la línea del tope): el contador de la interrupción simulada empieza en `$A174-$A681` (antes `$A65E`), `-Dfrom=A65F` con ventana de 3.000 lecturas (el pre-render queda en el medio), `-Ddraw` pone `$9281 = 0xFF` para que la ISR haga la mitad de dibujo, `-Dfrom=9689` con ventana de 2.500, y `ballState` pone al azar `DRAW_ORDER_READY`, `DRAW_ORDER_NEXT`, `CAMERA_X_BYTE` y `CAMERA_X_PHASE` (este último a veces fuera de 0-3: el índice de `DIAGONAL_MASKS` se calcula con RLCA de 8 bits).
   - `-Dfrom=A65F`: 2.000 (semilla 1) y 2.000 con `-DswapAt` (las 101 instrucciones, semilla 2): 0 diferencias, 101 de 101. 20.000 semillas 3 y 5; con `swapAt`, 4 y 6: 0 diferencias. Con las clases finales (con la mitad de dibujo), semilla 8 y semilla 9 con `swapAt`: 0 diferencias.
   - `-Ddraw -Dfrom=9689`: 500 (semilla 1): 0 diferencias, 136 de 136 en `$9689-$971E` y 52 de 52 en `$971F-$9766`. 20.000 semillas 2 y 3, y 4 con `-DswapAt` en `$971F-$9766`: 0 diferencias, cobertura completa en cada una. La primera corrida con `swapAt` no terminó: a los 40 minutos `jstack` la mostró en `blitSpriteRow` de la fuente anotada (el estado cambiado a mitad del dibujo deja el blit de sprites dando vueltas; la entrada de la ISR no tenía tope). `-Ddraw` ahora corta a los 3M de lecturas, como `-Dtask`; con eso, 2 de 20.000 llegaron al tope, iguales en las dos clases.
   - Regresión, 20.000 semilla 2: `-Dball`, `-Dfrom=9E36`, `-Dfrom=A594`: 0 diferencias.
3. Mutantes, 20.000 corridas (semilla 7):
   - umbral del sentido 0x46 → 0x47: 38 diferencias.
   - columnas a saltear `^ 7` → `^ 6`: 20.000.
   - opcode emitido `LD (HL),n` 0x36 → 0x37: 20.000.
   - lectura de `DRAW_ORDER_READY` antes de cobrar `$A65F` (con `swapAt`): 48.
   - sin los 7 T del `CALL C` tomado: 20.000.
   - acarreo de RRCA del bit 1 en vez del 0: 10.480.
   - lectura de `CAMERA_X_BYTE` antes de cobrar `$9A95` (con `swapAt`): 108.
   - Mitad de dibujo (`-Ddraw -Dfrom=9689`, 2.000 corridas: con 20.000 cada mutante tardaba más de 20 minutos armando las diferencias de pantalla): borrado con 12 `PUSH` en vez de 13: 1.985; mitad de cancha, tope 0x1D → 0x1C: 6; acarreo `fase < 3` → `< 2`: 27; 7 filas → 6: 205.
   - 11 de 11 detectados.
4. `live.py`: arriba.

## Bitácora

- **Antes de la primera corrida** listé cada instrucción de los rangos con `dz.py` y escribí las direcciones de `code.at`/`jump` contra esa lista.
- **Lo que hice mal primero**: (1) en `prepare` llamaba a `code.at(0x9A8F)` y después evaluaba `skipColumns(strip(x))` como argumento de la escritura: el reloj quedaba adelantado y `at(0x9A74)` tiró "el código original no llega a 9A74: quedo en 9A92". Lo mostró el fuzz de humo (2.000 de 2.000 diferentes); se calculó antes y se cobró después. (2) `strip` leía la tabla sin el `code.at(0x9A7A)` (lo vi al releer). (3) `oop-costs.py` daba 1000 (0 lecturas, 0 T) para `$9ACE`/`$9AD8`, por el `pc(…, 0, 0)` del código automodificado.
- **Un `sed` mal escrito** dejó vacío el script de compilación de la segunda tanda y lancé un fuzz sin clases; lo maté (era mío) antes de que tomara un turno.
- **Los mutantes de la mitad de dibujo con 20.000 corridas** tardaban más de 20 minutos cada uno (cada corrida distinta arma la lista de bytes de pantalla distintos); corté esa tanda (era mía) y los corrí con 2.000.
- **Tiempo**: una hora y tres cuartos de reloj (07:15 a 09:00), la mayor parte esperando fuzz (cada 20.000 de la mitad de física, unos 5 minutos; de la de dibujo, unos 10).
- **Corridas completas**: 3 lockstep de la copia (mitad de física, la misma con `KEEP` para el análisis, y final) y 1 de la copia de HEAD para comparar frame logs. Fuzz: ver Verificación.
- **Herramientas tocadas**: `OopFuzz.java` (639 → 644: `-Dfrom=A65F`, `-Ddraw` con tope de 3M lecturas, `-Dfrom=9689`, celdas del dibujo), `oop-costs.py` (una línea: el RLCA/RRCA escrito por el generador). `live.py`, `oop-vtanda.sh`, `dz.py`, `Lockstep.java`, sin cambios. Scratchpad `pan/`: `build.sh`, `build2.sh`, `fuzz.sh`, `fuzz2.sh`, `mut.sh`, `mut2.sh`, `muts.sh`, `big.sh`, `draw.sh`, `draw2.sh`, `cov.py`, `swap.txt`, `swap2.txt`; `ranges8` (física) y `ranges9` (con la mitad de dibujo).

## Líneas

| | Antes | Después |
|---|---|---|
| `Emlyn.java` | 32.553 | 31.602 |
| `Screen.java` | — | 219 |
| `Camera.java` | 173 | 184 |
| `Match.java` | 243 | 251 |
| `Z80Code.java` | 119 | 123 |
| Total de la copia | 39.428 | 38.719 |

Neto: **−709 líneas** en la copia. `OopFuzz.java` creció 5, `oop-costs.py` 1.

Se reusó: `Camera` (`x()` y el estilo de `follow`; `split` es el derivado que su doc anunciaba), `Match` como dueño de la tecla de salida, el reloj `Z80Code` entero (`enter`, `at`, `jump`, `djnz`, `call` a rutina del juego y `call(int, Supplier)` a subrutina reescrita, para `$9ADF`), `game.ldir` para el LDIR de `$A66E`, las constantes de `Emlyn` (`DRAW_ORDER*`, `DIAGONAL_MASKS`, `HALFWAY_LINE_PIXELS`, `CAMERA_X_*`, `QUIT_REQUESTED`), la rutina del juego `prerenderSprites` vía `code.call`, y las herramientas `oop-vtanda.sh`, `OopFuzz` (extendido), `oop-costs.py` (extendido), `live.py`, `delm.py`, `xref.py`.

## Lo que queda

Todo en la mitad de dibujo (`$9667-$9A41`), en orden:

| Tramo | Qué es | Por qué no en esta pasada |
|---|---|---|
| `$9667-$9688` | pre-render de las entidades 2 a 0 y el igualador de tiempo (`RLC (HL); RRC (HL)` `$9248 − 0x38` veces) | chico; el igualador es tiempo puro (cuenta lecturas de opcode, no hace nada visible). Es el próximo natural |
| `$9767-$9814` | líneas de banda y áreas (PUSH DE/HL con SP en la pantalla, tablas `$911F`/`$91A3`, IX = `$FF2C`) | usa `EXX`: el juego de registros alternativos no lo guarda la ISR, cruza al bucle principal y el lockstep compara BC', DE', HL' en cada fin de cuadro (que puede caer adentro). Hay que dejar el juego alternativo exacto instrucción por instrucción |
| `$9815-$989A` | las diagonales: dos bucles con IX en las tablas `$9857`/`$9860` que llaman al código generado `$9AF3` | IX exacto en cada `INC IX` (se compara en el fin de cuadro) y `EX AF,AF'`: el AF' que queda lo usa después el bucle principal y nadie lo compara; habría que dejarlo exacto (A y banderas de la última vuelta) o probar que está muerto. El código generado se llamaría con `code.call(game::drawPitchDiagonal)`, HL y B exactos |
| `$989B-$9907` | marcas curvas (SP en la franja de `$989C`, `POP HL`) | `EXX` y SP como puntero de datos |
| `$9908-$99D5` | los 8 sprites en orden de profundidad (máscara y dato por `POP`) | `EXX`, SP como puntero; el más grande |
| `$99D6-$9A2B` | disparadores de sonido, pausa, controles (`$A939`) | `Sonido` y `Control`, fuera de la pantalla |
| marcador y reloj | `drawScore`, `drawClock`, nombres | corren en el bucle principal, no en la ISR (fase 4: "el bucle principal solo escribe textos del marcador"); es otra entrada y otra verificación |

`$9B1C` (`prerenderSprites`, las dos llamadas) sigue en el juego: se llama con `code.call`.
