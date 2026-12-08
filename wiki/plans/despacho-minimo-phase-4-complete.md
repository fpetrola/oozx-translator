## Phase 4 Complete: cojen-maker 2.9.1 (4b.1)

cojen-maker pasa de 2.5.4 a 2.9.1 con un `dependencyManagement` en el `pom.xml` de este repo (el padre `../oozx` no se tocó). 2.9.1 trae el arreglo de los marcos de un método con un salto hacia adelante de más de 32K (5c3c0b8) y el límite práctico de un método pasa a ser el de la JVM, 64K. No hizo falta 4b.2 ni 4b.3. Los 8 juegos y JSW pasan con los mismos cuadros, las mismas entradas despachadas y la misma profundidad. Ningún juego reintenta. Las clases bajan entre 11 y 21 % porque cojen 2.9.1 guarda menos variables locales.

La subida no fue de 0 líneas: 2.9.1 cambió la API que nuestro código implementa a mano.
- `Variable` tiene 8 métodos abstractos nuevos: `type`, `boxedType`, `unboxedType`, `arrayAccess`, `cmp`, `cmpg`, `cmpl` y `dec`.
- `Type.NO_ARGS` ya no es público.

**Files created/changed:**
- `pom.xml` (+10: `dependencyManagement` con `org.cojen:cojen-maker:2.9.1`)
- `bytecode/.../org/cojen/maker/ClassMaker2.java` (−339): era una copia entera de la interfaz `ClassMaker` de 2.5.4 y no compilaba con 2.9.1 (`Type.NO_ARGS`). De ella solo se usaba `beginExternal(String, ClassLoader)`, que llama a `TheClassMaker.begin` (privada del paquete). Queda solo ese método.
- `bytecode/.../helpers/VariableDelegator.java` (−75):
  - +8 delegaciones nuevas.
  - Salen 21 sobrecargas que 2.9.1 ya trae como `default` en `Variable`: `ifXx(…, Runnable…)`, `invoke(String)`, `invoke(Object, String, Object[])`, `methodHandle(Object, String)`, `indy(String)` y `condy(String)`.
  - Salen el `default methodMaker()` y el `classType()`, que las tres implementaciones sobrescriben. Queda la delegación de `addAnnotation`: el `default` de 2.9.1 tira una excepción.
- `Composed16BitRegisterVariable`, `Single8BitRegisterVariable` y `SmartComposed16BitRegisterVariable` (+5 cada una): cada una devuelve su propio `methodMaker` (con `@Override`).
  - Sin esto, los `default` de cojen (`ifNe(v, then, else)`) llamaban a `methodMaker()` sobre el delegador, y `getDelegate()` emitía una lectura de registro suelta: `this.B();` en 7 tests de Renegade.
  - Con el arreglo, las clases quedan idénticas byte a byte a las de la variante que conservaba las sobrecargas (Sir Fred, Turbo Esprit, Emlyn y Renegade, `runs/dm-f4-stub` contra `runs/dm-f4-a`).
- `bytecode/.../helpers/WriteArrayVariable.java` (−10):
  - Los 8 métodos nuevos: `type`, `boxedType` y `unboxedType` dan el tipo `int`; `arrayAccess`, `cmp*` y `dec` (nadie los llama) tiran `UnsupportedOperationException`. Sale `classType()`: el `default` de 2.9.1 (`type().classType()`) da `int`.
  - Se compensó: `ifXx`, `add`, `sub`, `and`, `or` y `xor` usan `get()`. Salen el bloque `instanceof Integer` de `set`, que no hacía nada, y los comentarios muertos.
- `translator/src/test/.../RecordedProgramTests.java` (−534: +17 del test nuevo, el resto son esperados)
- `translator/src/test/.../RoutinesTests.java` (−20, esperados)
- **Neto de código (sin tests):** −399 líneas (−409 sin el pom).

**Reproducción** (`nightly/patches/cojen-wide-branch`, `CojenWide2` y `CojenWide3`):

| Versión | 5000 | 12000 | 20000 |
|---|---|---|---|
| 2.5.4 | ok | `VerifyError: Inconsistent stackmap frames at branch target 32` | igual |
| 2.9.1 | ok | ok | ok |

`CojenWide2` hay que compilarlo contra cada versión: `MethodMaker.param(int)` devuelve `Parameter` en 2.9.1 y `Variable` en 2.5.4, así que no son compatibles a nivel binario.

**Tests created/changed:**
- Nuevo: `aLoopWhoseMethodNeedsAWideForwardJumpLoadsWithoutBeingCut`.
  - El programa: un bucle en 8100 (`DEC B; JP Z,F000`), 1400 `LD (C000),A` y `JP 8100`. El destino F000 está después del relleno.
  - Con `methodBytes` 100000 no se corta por tamaño: `$8100` mide 43893 bytes y tiene 2 `goto_w`.
  - Afirma `routines() == "8000 8100"` (nadie lo cortó) y, por `translate`, que corre como el emulador.
  - **Rojo con 2.5.4** (worktree en HEAD + el test, classpath de 2.5.4): `CODE LIMIT (attempt 0): Inconsistent stackmap frames at branch target 4`, `expected:<8000 8100[]> but was:<8000 8100[ 8104 8938]>`. **Verde con 2.9.1.**
  - El primer borrador, con `JP Z` de vuelta a la cabeza cada 20 instrucciones, daba rojo con 2.5.4. Con 2.9.1 lo cortaba igual otro camino: a Fernflower se le acababa el heap (`OutOfMemoryError`), `source == null` y `splitBiggestRoutine`. Por eso el relleno es recto: el corte por tramos no actúa porque el método no pasa `methodBytes`.
- **Esperados cambiados: 60 tests** (32 de `RecordedProgramTests` y 28 de `RoutinesTests`). Solo cambia el contenido de los bloques de texto: comparando los archivos sin los bloques, la única diferencia es el test nuevo. Hay dos tipos de cambio:
  - Menos locales, porque cojen deja el valor en la pila. `int var3 = this.alu("xor", var2, var1); this.A(var3);` → `this.A(this.alu("xor", var2, var1));`.
  - Los campos heredados se nombran con la clase propia: `super.A = 10` → `this.A = 10`, `SpectrumApplication.pc` → `pc`.
  - Fernflower acomoda el mismo flujo de control de otra forma, siempre equivalente. Por ejemplo, `if((var7 - var8 & 0xFFFF) < 0x8000) { pop } else {…}` queda con las ramas al revés y `>=`, y `if(this.unwinding()) { return; } return;` queda `if(this.unwinding()) { ; } return;`.
  - Ningún test cambió de comportamiento: después de actualizar los textos, todas las afirmaciones que siguen a la comparación pasan.
- **Batería:** 369/0 (368 + 1).

**Verificación** (`runs/dm-f4-a` contra `runs/dm-f9-a`; snapshot con `055-cojen-maker-2.9.1.jar`):
- **Lockstep:** los 8 juegos dan los mismos cuadros (Emlyn 71451, Sir Fred 21576, Turbo Esprit 36888, Dynamite Dan 52879, Lords of Midnight 42451, Renegade 29994, Manic Miner 67812, Bruce Lee 31264). JSW traduce bien.
- **Contadores:** M1, M2, M3, unwind, switches, métodos e intentos (1 en todos) sin cambios.
  - Las causas por bucle dan lo mismo en Sir Fred, Emlyn, Turbo Esprit y Renegade: 96/12, 23/53, 54/28 y 16/32.
  - `cause-loop.py` da 0 con 2.9.1 porque busca `.pc:(III)V` con el nombre de la clase delante, y ahora la referencia es `pc:(III)V`. Se midió con una copia corregida en el scratchpad. La herramienta de `patches/fase3/tools/entry-loops.py` no se tocó.
- **Profundidad:** igual (Emlyn 6 ventanas, mínimos 2/18; Sir Fred 5, 7/10).
- **Tamaño:**

  | Juego | Método más grande | goto_w | Bytes de la clase |
  |---|---|---|---|
  | Emlyn | 33588 → 31971 `$BA29_body` | 2 → 0 | 628828 → 547320 |
  | Sir Fred | 17368 → 16846 `$9F25_body` | 0 | 586220 → 518831 |
  | Turbo Esprit | 16352 → 13445 `$8937` | 0 | 748662 → 597268 |
  | Manic Miner | 22537 → 19713 `$8636_body` | 0 | 151031 → 119646 |
  | Bruce Lee | 17816 → 15778 `$CA37` | 0 | 260049 → 205104 |
  | Lords of Midnight | 14313 → 13060 `$61DD_body` | 0 | 378718 → 325280 |
  | Dynamite Dan | 8717 → 8126 `$53209_body` | 0 | 253898 → 220018 |
  | Renegade | 7620 `$A2EA` → 7048 `$883E_body` | 0 | 284123 → 248350 |
  | JSW | 17611 → 15553 `$34463_body` | 0 | 156899 → 124917 |

- **cerco:**
  - `bytecode`: 1 hallazgo, `no-static-method` en `Decompiler.routinesNamedIn`, de 536cbdd (no es de este cambio).
  - `virtual`: 0 hallazgos.
  - `translator`: los mismos hallazgos de `src/main` que antes, ninguno en los tests.
  - El chequeo escribió solo bajo `.cerco/sealed`: digests nuevos de los 3 archivos y 2 hallazgos resueltos (el techo de 440 de `VariableDelegator`, que ahora tiene 370 líneas, y el `instanceof Integer` de `WriteArrayVariable.set`).
  - Por esos dos hallazgos resueltos, cerco abrió la autopsia `2026-12-08-file-length` (`.owed`, `pending/…md`) y sumó una línea a la de `no-instanceof`. Ahora hay 7 autopsias pendientes, antes 6. No se editaron.

**Cambios fuera de la letra del plan:**
- El plan decía 0 líneas para 4b.1. Sin embargo, `ClassMaker2`, `VariableDelegator` y `WriteArrayVariable` implementan interfaces de cojen y tuvieron que adaptarse. Se compensó con creces: −399.
- `methodMaker()` por clase en los tres delegadores, para que los `default` de cojen no emitan lecturas.

**Riesgos:**
- `aMethodTheJvmRejectsIsCutAndGeneratedAgain` (536cbdd) sigue verde, pero ya no llega al reintento por `VerifyError`. Con 1600 `INC A` pasa `methodBytes` (1500) y lo cortan los tramos rectos. En la batería y en los 8 juegos ya no aparece ningún `CODE LIMIT`.
  - `Decompiler.routinesNamedIn` no se puede borrar: `Decompiler.undecompiledMethods` la usa para el log de Fernflower (`Decompiler.java:120`). Solo quedaría muerta la alternativa `| @` de `FAILED_METHOD` (`Decompiler.java:43`).
  - **Recomendación de la revisión para Fernando (parada 2):** borrar la rama `VerifyError` del reintento en `BytecodeGeneration.java:45-50`. Con 2.9.1, un `VerifyError` es un error del generador, y es mejor que falle a la vista que esconderlo cortando. La rama "Code limit reached" queda: 2.9.1 la sigue tirando por encima de 64K. Son unas 10–15 líneas, contando `translateRejecting` y `aMethodTheJvmRejectsIsCutAndGeneratedAgain`.
- El `dependencyManagement` local se borra cuando `../oozx` pase a 2.9.1 o más: la versión tiene que tener un solo dueño.
- No apareció el `IllegalStateException "Accessing an unassigned variable"` de 2.5.7 en ningún lado. Si aparece, el reintento no corta (solo mira "Code limit reached") y la traducción falla con ese mensaje.
- `WriteArrayVariable` sigue llena de stubs que devuelven `null` (frozen en cerco). Pasarla a `VariableDelegator` no es seguro: `getRealVariable` la desenvolvería con `get()` y emitiría una lectura de memoria.
- Herramientas de medición que buscan referencias con el nombre de la clase (`.pc:(III)V`): `entry-loops.py`/`cause-loop.py` hay que corregirlas antes de la próxima tabla de causas.
- `nightly/dev-cp.txt` se regeneró con 2.9.1. El de 2.5.4 quedó en el scratchpad.

**Review Status:** APPROVED. Después de la revisión salieron los dos `classType()` y `dec` tira una excepción; los `methodMaker()` llevan `@Override`. Batería 369/0, y las clases de Sir Fred y Emlyn en `runs/dm-f4-b` son idénticas byte a byte a las de `dm-f4-a`.

**Git Commit Message:**
```
chore: Move cojen-maker to 2.9.1

- Pin cojen-maker 2.9.1 in dependencyManagement
- Fixes stack map frames past 32K wide jumps
- Implement the new Variable methods
- ClassMaker2 keeps only beginExternal
- Drop overloads Variable now has as defaults
- Delegators answer their own methodMaker
- Test a loop whose method needs a wide jump
- Update decompiled texts: fewer locals
```
