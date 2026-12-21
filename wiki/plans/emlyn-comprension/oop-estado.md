# Paso 5, piloto: la cámara es dueña de su X y de su objetivo

Fecha: 2026-12-21. Sigue a `oop-reloj.md`. `Camera` guarda `CAMERA_X` ($924D) y `CAMERA_TARGET_X` ($924F) en campos Java
y escribe la memoria en la misma instrucción (write-through), porque todavía hay código sin convertir que lee esas celdas
(la IA, `$B7F4`, el dibujo).

## Cómo se eligió: escritores de cada celda

Por memoria: `acc.txt` de `AccessProfile` (`zonas4/em`, toda la grabación r4, `EMULATED 0`), escrituras por PC. Por código:
`grep` de la constante en todo annotated-oop.

| objeto | celda | escritores (PC: veces) | fuera de la clase |
|---|---|---|---|
| cámara | `CAMERA_X` $924D-E | `$A643`: 4.454 (`Camera.step`), `$947A`: 3 | `$947A` `resetMatchVariables` (Emlyn.java, inicio de partido) |
| cámara | `CAMERA_TARGET_X` $924F-50 | `$A5F8`, `$A606`, `$A609`, `$A615` (`Camera`), `$BA6B`: 7 | `$BA6B` `resetBallToCentre` (Emlyn.java) |
| cámara | `CAMERA_LEAD` $92A1 | `$A5C7`, `$A5DB` (`Camera`), `$9469`: 3, `$BA65`: 7, `$D267`: 2 | el `LDIR` que borra $925C-$93AB, `resetBallToCentre`, `Match.cameraLead` (Restart) |

La pelota (fila 7 de la tabla de entidades, 29 celdas) tiene 92 PCs escritores en la grabación, solo 16 en su física
(`$A174-$A593`); el resto son escrituras con `(IX+d)`/`(IY+d)` compartidas con los jugadores (`moveEntity`, los roles,
los reinicios) y el `LDIR` de `$9469`. Un jugador es lo mismo con otra fila. El reloj (`HALF_MINUTES`, $9282) está dentro de la zona
del `LDIR`; los goles (`PLAYER_GOALS`, $7F9E) no se midieron. La cámara es el que menos escritores externos tiene: X y objetivo, uno cada uno y con dirección fija. `CAMERA_LEAD`
queda afuera del piloto por el `LDIR`, que escribe una zona entera con un puntero.

Decisión: los dos escritores externos pasan por el objeto (`camera.x(246)` en `$947A`, `camera.target(246)` en `$BA6B`).
Así toda escritura de estas celdas en el juego actualiza el campo.

## Qué cambió

- Los campos `x` y `target` son privados. `x(int)` y `target(int)` escriben el campo y la memoria. `targetByte(i, v)` hace
  lo mismo para las escrituras de a un byte de `$A5F8`, `$A606` y `$A609`.
- Lecturas: las 6 lecturas de memoria del objeto ahora salen del campo (`x` en `$A5A8`, `$A612`, `$A61B`, `$A63E` y
  `$9A4D`; `target` en `$A618`). El `code.at` de cada una queda donde está y el valor se toma en el mismo punto que
  antes. **Esto importa.** Al principio pasé `int target = this.target` a después del `code.at(0xA61B)` siguiente
  (total, "no toca memoria") y el fuzz `-Dfrom=A594` dio diferencias: el cambio de estado del fuzz cae entre las dos
  marcas, y la lectura quedó una instrucción tarde. El campo se lee donde el Z80 leía la memoria.
- Escrituras: las 9 escrituras (7 de `Camera`, 2 de Emlyn.java) siguen escribiendo memoria en la misma instrucción.

### Carga del campo

Toda escritura de estas celdas dentro del juego pasa por `Camera`, así que el campo solo puede quedar viejo si alguien
de **afuera** del juego carga memoria:

- **Lockstep / snapshot**: `Emlyn.loadState` (override de `SpectrumApplication.loadState`) llama a `memoryLoaded()`,
  que llama a `camera.reload()`. Alcanza porque Lockstep carga el estado una vez, con `loadState`, antes de `run`.
- **OopFuzz**: escribe `game.mem` directo al empezar cada corrida (estado al azar) y cuando cambia el estado a mitad de la
  corrida (simula una interrupción que pisa todo $9240-$939D). Sin recarga, el campo tendría el valor de la corrida
  anterior y saldrían diferencias falsas. El fuzz ahora llama a `memoryLoaded()` por reflexión (si existe; la clase
  anotada no lo tiene) después de cada una de esas copias. Es correcto también para el cambio a mitad de corrida: en el
  juego, la única interrupción que escribe X y el objetivo es la propia cámara, que actualiza el campo.
  El cambio está en la copia `scratchpad/fz5src/OopFuzz.java`; falta pasarlo a `nightly/emlyn-tools/OopFuzz.java`
  (4 líneas: `loaded(game)` tras las tres copias y el método).
- **Juego desde el principio** (sin snapshot): el campo arranca en 0 y la cámara no corre hasta que `$947A` y `$BA6B` lo
  escriben al empezar el partido.

## Verificación

- `oop-vtanda.sh`: PASS, cuadro 71451, `EMULATED 0`, memoria y T-states iguales en los 71.450 cuadros, 8.513 cuadros
  sueltos (los mismos).
- `OopFuzz` (copia con `memoryLoaded`), semillas 13 y 31, todo con `-DemulateTurn=true`: 0 diferencias y 0 "over 3M" en
  `-Dball=m18614.bin` solo y con `-Dfrom` A594, A65F y 9E36 (20.000), `-Ddraw=true` (5.000), `-Dslot=6` solo y con
  `-Drestart=true` (20.000). Antes de dejar la lectura en su punto, `-Dfrom=A594` daba diferencias (ver arriba).
- Mutantes (`-Dball=m18614.bin -Dfrom=A594`, semilla 13, 5.000 corridas):

  | mutante | fuzz | vtanda |
  |---|---|---|
  | `x(int)` no actualiza el campo (solo la memoria) | 3.709 difieren | FAIL en el cuadro 8000 (memoria y T-states) |
  | `memoryLoaded()` no recarga la cámara | 4.998 difieren | PASS |

  El segundo pasa el vtanda porque el snapshot `fe65` es anterior al primer partido: `$947A` y `$BA6B` cargan el campo
  antes de que la cámara corra. Solo el fuzz prueba la recarga.

## Números

- Accesos a memoria del objeto que pasaron a campo: 6 lecturas (de 6). Escrituras: 9, siguen yendo también a memoria.
- Neto de líneas: +26 en annotated-oop (`Camera` +27 −13 (los campos, `reload`, `target`, `targetByte`), `Emlyn` +14 −2 (`loadState`, `memoryLoaded`); doc aparte). Se reusó `wMem16`/`mem16` y `SpectrumApplication.loadState` como punto de carga.

## Qué falta para extenderlo

1. **`CAMERA_LEAD`**: el `LDIR` de `$9469` lo borra junto con $925C-$93AB. Hay que convertir `resetMatchVariables` para que
   después del `LDIR` avise a los objetos dueños de celdas de esa zona (lo mismo que `memoryLoaded`, en un punto del
   juego), o que el borrado lo haga cada dueño.
2. **Lecturas externas**: mientras la IA (`$AD7E-$ADBD`, `$B69F`), `$B7F4` y el dibujo (`$990D`, `$9C1D`) lean la memoria,
   el write-through tiene que quedar. Cuando pasen a `camera.x()`, se puede sacar la escritura (sin cambiar el reloj: el
   `code.at` sigue ahí) y el lockstep deja de comparar esa celda; hará falta excluirla de la comparación o compararla a
   través del objeto.
3. **Otros objetos** (pelota, reloj, jugadores): antes, convertir los escritores con puntero (`LDIR`, `(IX+d)` en
   Emlyn.java) o agregar el aviso del punto 1. La medida es la misma tabla: `acc.txt` agrupado por celda y PC.
4. El fuzz: todo objeto con campos se registra en `memoryLoaded()`; ningún otro cambio.
