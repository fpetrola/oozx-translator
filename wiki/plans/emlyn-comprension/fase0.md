# Fase 0: linea de base y reconocimiento (2026-12-18)

Todo medido en esta sesion. Artefactos en `/home/fernando/detodo/spectrum/investigacion/tools/traduccion/nightly/runs/emlyn-comp/` (corrida preparada en `runs/emc`, commit 191699b; clases de la fuente del catalogo b0158fc en `base/`).

| Medida | Resultado |
|---|---|
| Lockstep de la fuente del catalogo contra el Z80 (`lock.sh`, `emlyn_r4.rzx`, inicio fe65) | cuadro 71451, `EMULATED 0 of 381971951`, **167 s** (`base-z80.log`) |
| Lockstep contra la traza de referencia `traces/emlyn-fe65.gz` (solo Java, el primer modo de `check-all.sh`) | cuadro 71451, EMULATED 0, **25 s** (`base-trace.log`) |
| `javac` de Emlyn (45.554 lineas, -Xmx1500m) | 2 a 3 s |
| Cerco 0.40.0 `check` sobre una copia de prueba del arbol (en el scratchpad, el repo no se toco) | arbol sin la copia: 2211 hallazgos nuevos (ya esta rojo: el baseline sellado tiene cambios sin commitear); con D1 `EmlynAnnotated.java` en `src/main/java`: **2499 (+288)**, entre ellos el techo de archivo (45554 lineas vs 400); con D2 `src/annotated/java/...`: **2211 (+0)** |
| `deducido.json` vs la fuente | de 152 `routines` (direcciones decimales), **134 existen como metodo** (88 %), 133 corrieron en r4; ports.input: 0xA939 y 0xFEA8 tienen el `in(` directo, 0x28E es la ROM KEY-SCAN (usa `inC`, no `in`) y 0x7FF4 solo llama a $A939; ports.sound 0x961F y 0x962A coinciden con los `out` del perfil |
| Evidencia extra del estudio Z80 de octubre | `emlyn.ctl`: 140 entradas `c`, **136 existen como metodo (97 %)**; $93C3, $9534, $963E existen; el informe `emlyn-hughes-ingenieria-inversa.md` cita 507 tokens de 4 hex, 127 son metodos (el resto son datos: no es una tasa) |
| Captura de pantalla | no hay herramienta lista. `ZXScreenComponent` pinta desde un `int[]` de memoria con un `BufferedImage`, y Lockstep tiene `-DmemoryAt=cuadro:pc:archivo.gz` que vuelca los 64 K; falta un renderer de ~20 lineas que una los dos (no se escribio) |

## Inventario estatico (`emlyn-inventory.py` -> `inventory.json`)

- 1411 metodos: 1353 publicos (1345 `$XXXX` + 8 `$cN_XXXX`) y 58 piezas privadas `$XXXX_n` (los metodos gigantes partidos). 13 metodos llevan banderas `entry`/arreglo `shared`.
- 764 de los 1353 son tramos chicos (3 pc o menos); 589 no tienen llamada estatica (entradas del despacho o tramos de salto).
- Direcciones de instruccion: 10414; 35 aparecen en mas de un metodo (codigo inlineado).
- Puertos: `in(` en 7 metodos mas `inC(` en $28E (9 sitios con el de A939 doble); `out(` en $5CC0, $961F, $962A, $9A2C. Los 8 `in(` y 4 `out(` aparecen en el perfil.

## Lo que cambia el piloto

1. **Decision D pasa a D2**: D1 sumaria 288 hallazgos de cerco que solo se limpian sellando (no se toca `.cerco/sealed`). La copia vive en `translator/src/annotated/java/com/fpetrola/z80/minizx/emulation/Emlyn.java` (misma clase y paquete que el catalogo, fuera de Maven). Como el nombre de clase es el mismo, el guion de V-tanda pone su directorio primero en el classpath (la clase del catalogo en `runs/emc/classes` la taparia); la prueba de fallo de la fase 1 lo confirma.
2. Cerco ya esta rojo en el arbol por el baseline modificado: no es consecuencia de la copia.
3. Teclado: el piloto parte de 9 sitios de lectura en 8 metodos ($28E, $99EB, $A674, $A939, $B8D8, $BF0D, $C32E, $FEA8) y de la tabla de semifilas del perfil.
