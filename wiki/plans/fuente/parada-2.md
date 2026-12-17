# Parada 2: métodos gigantes, medir y elegir (2026-12-17)

Sobre `db3d01b` (fases 1 a 3). Fernflower del proyecto, `-Xmx1500m`, 600 s por método, una clase por JVM. Bloques:
los de `split.py` sobre la clase que ve el decompilador (`SingleEntryLoops`).

## Opción 1: nada más (fase 3 sola), dos corridas

| Método | Bloques | Bytes | Corrida 1 | Corrida 2 |
|---|---|---|---|---|
| Emlyn `$93CB` | 2284 | 32.154 | sin memoria: clase entera | sin memoria: clase entera |
| Sir Fred `$9F25` | 1706 | 24.408 | sin memoria en `$9F25` (fuente hasta el cuadro 103) | sin memoria: clase entera |
| Skool Daze `$7DEA` | 1997 | 26.407 | sin memoria: clase entera | sin memoria en `$7DEA` (fuente hasta el cuadro 501) |
| Saboteur 2 `$88A8` | 2668 | 38.681 | 600 s en `$88A8`, sin memoria en `$9BD3` | 600 s en `$88A8`; sin memoria: clase entera |
| Saboteur 2 `$9BD3` | 990 | 26.102 | (arriba) | (arriba) |
| Renegade 128 `$844F` | 1561 | 18.783 | pasa, 320 s | pasa, 491 s |
| AntAttack `$2D28` | 1171 | 17.459 | pasa, 202 s | — |

- La fase 3 bajó los bloques (Sir Fred `$9F25`: 2210 → 1706) y sumó Saboteur, pero no alcanza: los cuatro siguen sin fuente, y
  el resultado cambia entre corridas. Con más de unos 1500 bloques el resultado es incierto; `$9BD3` (990 bloques, 26 KB) también falla:
  pesan los bytes, no solo los bloques.

## Opción 2: regiones de una salida como métodos antes de generar

Prototipo: `ControlFlowStructuring.outlines(keep)` sobre la rutina, antes de generar (parche `nightly/patches/fuente/option2-outline.patch`, 6 líneas).

| Sir Fred `$9F25` | Bloques | Bytes | `isNextPC` / `setNextAddress` en la clase | Bytecode |
|---|---|---|---|---|
| fase 3 | 1706 | 24.408 | 19 / 16 | completo, 0 emuladas |
| partes de ≤ 800 bytes del Z80 | **2333** | 29.778 | **333 / 173** | completo, 0 emuladas, 39 s |
| partes de ≤ 400 bytes del Z80 | **2561** | 31.726 | **403 / 208** | completo, 0 emuladas, 20 s |

- **Empeora:** el bucle principal es la región, y no se puede sacar; las partes que salen devuelven a dónde sigue, y el método
  que queda despacha cada salida. Más bloques y 20 veces más despacho. No se descompiló.

## Opción 3: trampolín de referencias a métodos en el bucle principal

**No se prototipó.** Estimado [I]: cada bloque básico del bucle (o tramo de una salida) pasa a un método que devuelve el siguiente
(`Juego::$9F31`); el bucle queda `for (s = ...; s != null; ) s = s.run(this);`. Métodos chicos, sin despacho por número; la pila
de Java no crece. Costo: un generador nuevo para los bucles de más de N bloques en `RoutineBytecodeGenerator`, unas 150-250
líneas; el desenrollado (`unwinding()`) se mira después de cada `run`. Riesgo: tiempo de lockstep (llamadas indirectas) y
lo que queda de `Outlined.reports`.

## Opción A: partir el método gigante solo en lo que ve el decompilador

Prototipo `nightly/patches/fuente/Split.java` (unas 200 líneas, fuera del repo). Sobre la clase que ya pasó por
`SingleEntryLoops`: cada vez saca a un método privado el tramo más largo de hasta 2000 instrucciones de la JVM que se entra
solo por su primera instrucción y deja la pila vacía al entrar y al salir. Puede salir a hasta 8 lugares; el método
devuelve un número (0 sigue, 1 `return`, 2 o más, cada salida) y el que llama hace un `switch`. Las variables locales que el
tramo comparte con el resto van a un `int[]` y un `Object[]` locales que se pasan como argumentos (con campos falla: el
método principal corre de nuevo adentro de sí mismo). La clase que corre no cambia (decisión 1).

| Método | Bloques antes → después | Bytes | Piezas | Bytecode partido | Fuente, corrida 1 | Fuente, corrida 2 |
|---|---|---|---|---|---|---|
| Sir Fred `$9F25` | 1706 → **557** | 9.483 | 69 | final, 0 emuladas | **completa**, 197 s, cuadro 21576 final, 0 emuladas | **completa**, 199 s, igual |
| Emlyn `$93CB` | 2284 → **552** | 7.865 | 65 | final, 0 emuladas | **completa**, 447 s, cuadro 71451 final, 0 emuladas | **completa**, 497 s, igual |
| Skool Daze `$7DEA` | 1997 → 1071 | 14.267 | 67 | final, 1016 emuladas (como su bytecode) | 600 s en `$7DEA` (dos veces); con la misma clase en otras dos corridas: **completa**, 613 y 599 s, cuadro 133033 final, 1016 emuladas | — |
| Saboteur 2 `$88A8` / `$9BD3` | 2668 / 990 → **927** / partido | 15.018 | 80 | sin traza de referencia | **completa**, 560 s; llega al cuadro 95535 (el bytecode no llega al final) | **completa**, 380 s, igual |

- `javac` sin errores en las cuatro. Las fuentes de Sir Fred, Emlyn y Saboteur 2 se descompilaron enteras en las dos corridas.
- **Skool Daze queda en el borde**: `$7DEA` no baja de 1071 bloques (no quedan tramos que cumplan las condiciones) y el
  resultado depende de la carga de la máquina. Habría que permitir más salidas o tramos con algo en la pila.
- **Legibilidad**: mala. Las variables compartidas se leen como `var276[0]`, cada pieza es `private int $9F25_12(int[] var1, Object[] var2)`
  y el que llama hace `switch($9F25_12(var276, var277)) { case 1: return; case 2: ... }`; Sir Fred llega a 100 niveles de sangría.
  Ejemplo real de una pieza de `$9F25`:

```java
private int $9F25_12(int[] var1, Object[] var2) {
   pc(38071, 1, 7);
   if(flag(64, false)) {
      tstates(5);
   } else {
      while(true) {
         pc(38073, 1, 7);
         int var75 = A();
         A(alu("sub", var75, 4));
         ...
```
- **Despacho:** no agrega `isNextPC` ni `setNextAddress`; agrega un `switch` sobre el número que devuelve cada pieza.
- **Marcos de Java:** la clase que corre no cambia; la fuente recompilada agrega un marco por pieza. No se midió con `depth.sh`.
- **Costo estimado:** unas 150-200 líneas de producción, al lado de `SingleEntryLoops` y llamada desde `Decompiler.addClass`, con tests.

## Opción 3 (trampolín), estimada

Como A ya da Sir Fred, Emlyn y Saboteur 2, y Skool Daze queda en el borde, el trampolín se estimó y no se prototipó [I]:
cambia el bytecode que corre (cada bloque del bucle pasa a un método), así que hay que verificar los 30 juegos de nuevo.
Esperado: bloques por método muy bajos y fuente más plana que A (`s = s.run(this)` en lugar de un `switch` por pieza), con un
costo de 150-250 líneas en el generador y riesgo en el tiempo de lockstep. Sin números medidos.

## Vineflower

No se probó (dependencia nueva). En la sección 1 del plan tampoco sacaba `$9F25` y gastaba más memoria.

## Recomendación

- **Adoptar la opción A** (fase 4b): es la única medida que da fuente completa a Sir Fred, Emlyn y Saboteur 2 en dos corridas,
  sin tocar el bytecode que corre. Costo: unas 150-200 líneas y tests en rojo.
- **Skool Daze** queda en el borde: en la fase 4b, permitir más salidas por pieza hasta bajar `$7DEA` de 1000 bloques.
- **La legibilidad** de A es el costo: arreglarla en la fase 5 (variables compartidas con nombre, menos sangría).
- **El trampolín** queda como reserva, si A no alcanza para Skool Daze o la legibilidad es inaceptable.
- **Descartar la opción 2.**

Datos: `nightly/runs/src-f3/f3.txt` y `f3b.txt` (opción 1), `nightly/runs/src-f4/k*.txt` (opción 2), `nightly/runs/src-f4a/a2000*` y `a1000*` (opción A).
