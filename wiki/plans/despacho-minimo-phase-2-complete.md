## Phase 2 Complete: Tramos rectos como regla de corte

Una rutina de más de `translation.methodBytes` bytes (ahora 1500, decisión G) saca cada tramo recto de 3 bytes o más a un método de una sola salida. La madre lo llama y sigue, sin despacho. Los tramos de más de 400 bytes se parten en pedazos. El dueño es `ControlFlowStructuring.straightRuns`. La elección por dominadores (`outlines`) queda solo para el reintento cuando la JVM rechaza un método. Un tramo no se vuelve a cortar, y una rutina ya no cae a "por bloques" porque le queden más de `keep` bytes. El primer hueco quedó cerrado donde se origina: la arista de una llamada hecha dentro de una parte cuenta para la parte. Los 8 juegos y JSW pasan con los mismos cuadros, Sir Fred da una clase idéntica byte a byte, y Emlyn y Turbo Esprit traducen en un solo intento.

**Files created/changed:**
- `bytecode/.../generators/ControlFlowStructuring.java` (+31: `straightRuns`, `onlyNext`; las raíces incluyen los destinos de saltos por registro)
- `bytecode/.../generators/StateBytecodeGenerator.java` (−4: `cut` recibe la elección, `split` devuelve boolean, `methodBytes` 1500)
- `routines/.../RoutineManager.java` (0; sigue en 876)
- `routines/.../transformations/StackAnalyzer.java` (+2: `forgetLearned` borra `simulatedCallsPcs` y `simulatedRets`)
- `translator/src/test/.../RecordedProgramTests.java` (+176)
- **Neto de código:** +29 líneas.

**Functions created/changed:**
- `ControlFlowStructuring.straightRuns`. Un nodo es recto cuando se cumple todo esto:
  - sigue en un solo lugar, que no es un registro;
  - no es raíz, parte ni entrada desde afuera;
  - no sale de la rutina (RET o salto afuera);
  - no comparte bytes con otro nodo ni con el destino de un salto.

  Las cadenas siguen mientras el siguiente tiene un solo predecesor. Se parten en pedazos de 400 bytes como máximo. Un salto que cierra el pedazo no cuenta para el mínimo de 3 bytes (no hay partes que solo reenvían), y un pedazo cuya salida es su propio comienzo se deja en la rutina.
- `ControlFlowStructuring` (constructor): las raíces son las entradas más los destinos de `dynamicInvocation`. Antes eso estaba en `cut`.
- `StateBytecodeGenerator.cut(routine, choice)`, `splitIfTooLargeForOneMethod` (un solo corte, sin recursión), `splitRoutineAt` (dominadores con `size/2`), `split`.
- `RoutineManager.edges`: con llamadas, cada parte conserva sus aristas (el primer hueco, sin un segundo recorrido). `entriesFromOutside`: un salto desde una parte propia no es entrada de la madre (`owns`).
- `StackAnalyzer.forgetLearned`: borra `simulatedCallsPcs` y `simulatedRets`, que pasaban de una traducción a la siguiente en la misma JVM.

**Tests created/changed:**
- Nuevos, en rojo primero salvo el de cobertura:
  - `theStraightRunsOfARoutineTooLargeForOneMethodAreMethodsItCallsInPlace`
  - `aStraightRunOfTwoBytesStaysInTheRoutineAndOneOverFourHundredIsTakenOutInPieces`
  - `anInstructionJumpedIntoInTheMiddleOfItsOperandAndTheOneItSteppedOnStayInTheRoutine`
  - `aRoutineChecksForAnUnwindingAfterCallingAStraightRunWithACallThatMayUnwind`
  - `aStraightRunThatOnlyJumpsOrGoesBackToItsStartStaysInTheRoutine`
  - `whatRemainsOfARoutineAfterItsStraightRunsIsCutByDominatorsWhenTheJvmRejectsIt` (cobertura; hizo ver la fuga de `simulatedCallsPcs`)
- Nuevo helper `translateRejecting`: genera, rechaza la rutina con `splitRoutineAt` y vuelve a generar. Los tests que dependían de los dominadores con un `methodBytes` chico pasan ahora por ese camino:
  - `aPartWithOneExitIsTakenOutBeforeABiggerOneWithTwo`
  - `aPartOfALoopBodyThatBreaksOrContinues…`
  - `aPartOfAPartThatGoesOnAtASibling…`
  - `aJumpNeverTakenIntoTheMiddle…`
  - `theReturnOfACallAPartWentOut…` y `aRetRightAfterThePop…`, con relleno y comentario de por qué
- Renombrado: `aRoutineTooLargeForOneJavaMethodCallsItsStraightRunsOneAfterTheOther`, que ahora espera 11 partes.
- Reemplazado: `aPartEntryOnlyItsParentJumpsToThroughARegister…` → `whereAJumpThroughARegisterGoesStaysInTheRoutine…`.
- Esperados cambiados:
  - `aTaskOfALoopCutIntoPartsStaysAPart` (812C → 810F).
  - En `renegadeF28C…` y `renegade128At7C46…` aparece `if(this.unwinding()) return;` antes del `switch`. Viene de la arista de la parte, y es redundante porque una parte que informa ya devuelve −1.

**Verificación** (`runs/dm-f2-e` contra `runs/dm-f1-e`; Sir Fred y Emlyn otra vez en `runs/dm-f2-f`):
- **Lockstep:** pasan los 8 juegos con los mismos cuadros, y JSW traduce bien sin ningún contador cambiado. Profundidad de Emlyn y Sir Fred sin cambios. Sir Fred da una clase idéntica byte a byte.
- **Contadores:**

  | Juego | M1 | M2 | M3 | Método más grande | goto_w | Métodos | Chequeos de unwinding | Intentos |
  |---|---|---|---|---|---|---|---|---|
  | Emlyn | 131 → 93 | 210 → 162 | 125 → 111 | 60365 `$963E` → 33588 `$BA29_body` | 1 → 2 | 466 → 1439 | 207 → 225 | 3 → 1 |
  | Turbo Esprit | 96 → 87 | 193 → 184 | = | 19862 → 16352 `$8937` | 0 | 502 → 760 | 623 → 642 | 2 → 1 |
  | Lords of Midnight | = | = | = | 39037 → 14313 | 0 | 201 → 263 | 25 → 26 | 2 → 1 |
  | Renegade | = | 120 → 118 | = | 23976 → 7620 | 0 | 184 → 300 | 205 → 214 | = |
  | Sir Fred | = | = | = | = | 0 | = | = | = |

  Bruce Lee suma un chequeo de unwinding. Dynamite Dan, Manic Miner y JSW no cambian.
- **Direcciones que se llevan a un método que no las despacha (chk.py):** Emlyn 8 → 4. Turbo Esprit, Renegade, Sir Fred y Bruce Lee quedan igual.
- **Batería:** 370/0.
- **cerco:**
  - `bytecode` queda igual que la base.
  - `routines` también, salvo la longitud de `StackAnalyzer`: el hallazgo ya existía y pasa de 744 a 746 líneas (techo 695).
  - Se deben 6 autopsias. La nueva es la de `no-cast` en `BytecodeGeneration.translatedProgram`, de `translator`, y no viene de esta fase.

**Cambios fuera de la letra del plan:**
- **`owns` en `entriesFromOutside`.** Sin esto, la vuelta de una parte a la madre se despachaba como entrada.
- **Los destinos de saltos por registro como raíces.** Sin esto, Renegade subía 18 en M1, y Emlyn y Renegade sumaban casos M3.
- **La regla del salto final.** Se probó dejar el JP en la madre (`dm-f2-c`) y la madre de `$BA29` creció. Cojen la rechazó ("Inconsistent stackmap frames"), el reintento cortó el bucle principal por dominadores y Emlyn subió de 131 a 718 en M1. Por eso el salto queda en el tramo pero no cuenta para el mínimo.
- **La fuga de `simulatedCallsPcs` y `simulatedRets`** entre traducciones de la misma JVM.

**Riesgos:**
- `$BA29_body` (Emlyn) tiene 33588 bytes y 2 `goto_w`. Es la zona del bug de cojen con saltos anchos. Hoy verifica, pero un cambio chico de disposición puede traer de vuelta el rechazo, el corte por dominadores del bucle principal y la explosión de despacho. Lo que hay que mover es el tamaño de la madre, no la regla de los tramos.
- `splitRoutineAt` se rinde cuando la rutina está en una familia y ninguna región dominada llega a 64 bytes. "Por bloques" sigue prohibido en una familia, y ahora hay más rutinas en familias. En estas corridas nunca pasó.
- Suben los métodos por juego (Emlyn ×3,1, Turbo Esprit ×1,5), y con ellos el tiempo de Fernflower.
- Suben los chequeos de unwinding en las partes que informan (Emlyn +18, Turbo Esprit +19).
- `methodBytes` en 1500 también baja el umbral de `foldJumpCyclesIntoTheirHeads`: un ciclo de saltos que plegado pasa de 1500 bytes queda como `runJumps` ("LOOP kept as runJumps … too big for one method"), cuando antes el límite era 4000.
- Se permite una parte que es solo un CALL seguido de un JP.

**Review Status:** APPROVED, después de una vuelta de revisión: salto final, salida a sí mismo, raíces en `ControlFlowStructuring`, cobertura del reintento y `simulatedRets`.

**Git Commit Message:**
```
feature: Take straight runs out of large routines

- Routines over 1500 bytes call their straight runs as methods
- Runs of 3 to 400 bytes, one exit, no dispatch added
- A run's ending jump does not count toward the minimum
- Dominator cut only kept for routines the JVM rejects
- Calls inside a part count for the part when unwinding
- Jumps back from own parts are not entries of the mother
- Forget simulated calls when the analyzer is reset
```
