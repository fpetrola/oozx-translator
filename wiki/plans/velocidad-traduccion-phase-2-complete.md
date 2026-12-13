# Fase 2 completa: clave de huella solo con lo que carga la réplica

## TL;DR

- La clave de una huella guardada (`RemoteZ80Translator.footprintKey`) ahora digiere solo las clases de `routines` y
  `translator` que la réplica carga, medidas con `-Xlog:class+load`. Quedan afuera el catálogo
  `minizx/emulation/<Juego>`, `MiniZX`, `SpectrumApplication` y `minizx/sync`. Entra `routines/Space`, que la réplica
  carga y la clave vieja no tenía.
- Entra también el jar `spectrum` completo (cargador de snapshots, `MachineTypes`, `MiniZXWithEmulationBase`): la
  réplica carga 16 de sus 19 clases y la clave vieja no lo miraba.
- La huella se escribe a un `Files.createTempFile` en la misma carpeta y se renombra con `ATOMIC_MOVE`, así con obreros
  en paralelo nadie lee una huella a medio escribir; si algo falla, el temporal se borra.
- Las clases traducidas son idénticas byte a byte a `runs/dm-close/work` para Emlyn y Head over Heels, en frío y en tibio.
  La corrida tibia reusó las huellas y no escribió ninguna nueva.

## Medición (snapshot de dm-close, cc849f4, solo `footprint(...)` desde un main)

Emlyn (r3 + r4, desde FE65, 48K) y Renegade 128 (desde 6004, 128K):

| origen | clases cargadas | qué |
|---|---|---|
| `classes` (translator + routines) | 30 (Renegade 29: sin `RemoteZ80Translator$2`) | `RemoteZ80Translator*` (7), `EmulatedMiniZX*` (3), `DefaultMiniZXIO`, `ZXScreenComponent`, `StackAnalyzer*` (11), `StackAsRepositoryState`, `CodeVersions*` (4), `Space`, `StackListener` |
| `zx-rzx-0.1.0` | 13 | `ide/rzx/*`, `minizx/{MiniZXIO, MiniZXKeyboard, RZXPlayerIO, RzxPlayback, SimpleQueue}` |
| `spectrum` | 16 de 19 | `emulation/helpers/snapshots/*`, `emulation/helpers/machine/*`, `minizx/emulation/MiniZXWithEmulationBase` |
| `emulator` | 229 / 230 | el núcleo Z80 (se sigue digiriendo entero) |
| terceros | commons-collections4 (34), commons-lang3 (1) | versiones fijas, fuera de la clave |

Nunca se cargan `MiniZX`, `SpectrumApplication`, `minizx/sync` ni ninguna clase del catálogo.

## Archivos

- `translator/src/main/java/com/fpetrola/z80/bytecode/examples/RemoteZ80Translator.java`: el predicado `REPLAYED`
  (una sola regla por nombre para `routines` y `translator`, que reemplaza las dos de antes), el jar `spectrum` en la
  clave, escritura atómica con borrado del temporal si falla. El javadoc de `digestCode` pasó a `REPLAYED` con la regla de mantenimiento.
- `translator/src/test/java/com/fpetrola/z80/instructions/tests/RecordedProgramTests.java`:
  `aSavedFootprintIsKeyedByEveryRoutinesAndTranslatorClassTheReplayLoads`. Corre `footprint(...)` sobre un programa chico
  en un `URLClassLoader` nuevo (padre: el de plataforma) y exige que toda clase que ese cargador definió desde las carpetas
  de `routines` y `translator` cumpla `REPLAYED`. Los métodos se buscan con `MethodHandles.findStatic`, no con
  `getMethod`: la reflexión carga los tipos de todas las firmas públicas (traía `se/Z80InstructionDriver`, que la réplica
  no carga).

- `sha256()` se borró: `footprintKey` llama a `MessageDigest.getInstance` y `footprint` atrapa
  `GeneralSecurityException` junto con las otras.

Neto: ±0 en código (+16 −16; el archivo vuelve a 571 líneas, bajo el techo de 578) y +35 en el test. Se reusó
`digestCode`; no hay clase nueva.

## Tests

- `aSavedFootprintIsKeyedByEveryRoutinesAndTranslatorClassTheReplayLoads`: verde (8 s solo). Rojo al sacar `Space` o
  `StackListener` de la regla. Límite: corre por `ofProgram`, no por un RZX (no hay uno chico), así que no ve
  `DefaultMiniZXIO` ni `ZXScreenComponent`, que solo carga `ofRecording`; esas dos quedan cubiertas por la medición.
- Batería `RecordedProgramTests,RoutinesTests,SpectrumApplicationTest,CodeVersionsTest`: 408 tests, 0 fallas (3 omitidos).
- cerco `translator`: 1154, igual que la línea base; ningún hallazgo nombra los dos archivos tocados. `routines` y
  `bytecode` no se tocaron. cerco reescribió `.cerco/sealed` por su cuenta: eso no va en el commit.
- Experimento sobre una copia de las clases de dm-close (se cambió un byte del atributo `SourceFile` de cada clase), clave
  de Renegade 128:

| cambio | clave vieja | clave nueva |
|---|---|---|
| `minizx/emulation/SirFred.class` | cambia | igual |
| `minizx/emulation/EmulatedMiniZX.class` | cambia | cambia |
| `routines/Space.class` | igual (le faltaba) | cambia |

## Tiempos (snapshot `runs/vel-f2-wt`, sin Fernflower; la máquina tenía otras traducciones en paralelo)

| juego | frío | tibio | RSS máx |
|---|---|---|---|
| Emlyn | 181 s | 109 s | 0,9 GB |
| Head over Heels | 377 s | 30 s | 0,8 GB |

Réplica sola medida con el main: Emlyn r3 19,5 s y r4 53,4 s; Renegade 128 157,7 s.

Las líneas `ENTRY|CUT|LOOP|RT|JUMP CYCLE` son el mismo conjunto que en dm-close; dos líneas `LOOP` salen en otro orden.

## Mensaje de commit

```
feature: Key saved footprints only by the classes the replay loads

The footprint key digested every minizx class of the translator, so editing
a catalogue game or SpectrumApplication threw away every saved footprint,
and it missed Space and the spectrum jar, which the replay does load.
Measured with -Xlog:class+load on Emlyn and Renegade 128, one name rule now
picks the routines and translator classes the replay loads, and the
spectrum jar goes in whole like the emulator. A footprint is written to a
temporary file and renamed atomically so parallel translations never read
half of one.
```
