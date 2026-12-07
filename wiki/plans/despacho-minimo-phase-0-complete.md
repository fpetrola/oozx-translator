## Phase 0 Complete: Línea de base de los 32 juegos

Se midió `2e7b9cb` por bytecode en los 32 juegos sin tocar el generador. Pasan toda la grabación 27, y ninguno quedó peor que en la noche del 18. M1 a M6 y las entradas por causa están en `despacho-minimo/base.md`. M6 muestra frames de Java que nunca se desarman en Target Renegade, Emlyn, Equinox y Sir Fred, y el desborde de Saboteur 2.

**Files created/changed:**
- `translator/src/test/java/com/fpetrola/z80/instructions/tests/GameBytecodeCreationTests.java` (ruta de Dynamite Dan)
- `translator/translated-games.json` (ruta de Dynamite Dan)
- `wiki/plans/despacho-minimo/base.md` (nuevo)
- `wiki/plans/despacho-minimo-phase-0-complete.md` (nuevo)
- `wiki/plans/despacho-minimo-status.md`
- Fuera del repo, en `investigacion/tools/traduccion/nightly/`:
  - `games.txt` (ruta de Dynamite Dan)
  - `check-all.sh` (candado de JVM, `TRANSLATE` y `DECOMPILE`)
  - `patches/fase3/tools/blocks-report.sh` (cuenta M4 y M5)
  - `patches/fase3/tools/entry-loops.py` (`KeyError` con entradas en el prólogo)
  - `runs/dm-f0-base/`: datos, `run.sh`, `depth-order.sh`, `notes.txt` y `dynamite-path.patch`

**Functions created/changed:**
- Ninguna.

**Tests created/changed:**
- `testTranslateDynamite`: ruta nueva de la grabación (`rzx/dynamitedan.rzx`).

**Review Status:** APPROVED sin Queen of Hearts, porque la fase no cambia código: solo las dos líneas de la ruta. Los números de `base.md` los verifiqué a mano: M1 a M4 de los 30 juegos contra `metrics/`, cuántos pasan y los totales. Corregí tres notas: los modos de lockstep, M3 contra M2 en `runTranslated` y la columna "en bucle".

**Git Commit Message:**
```
chore: Record the dispatch baseline of 32 games

- Point Dynamite Dan's test and catalogue entry to rzx/
- Tabulate lockstep, M1 to M6 and entry causes per game
```
