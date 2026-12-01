## Phase 2 Complete: partes de una sola salida

El padre despachaba siempre la entrada de cada parte propia aunque nadie de afuera entrara ahí, lo que creaba entradas de región y `if (isNextPC(X)) setNextAddress(X)` de más; ahora solo se despacha si la entrada se alcanza desde afuera (predicado compartido con entriesFromOutside). Además outlines prefiere partes de una sola salida. Sir Fred 795/775 → 775/748; Turbo Esprit 468/299 → 467/296. Hallazgo: 9F25 no se corta por tamaño; sus partes son tareas del plegado de ciclos.

**Files created/changed:**
- bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/ControlFlowStructuring.java (+3/-3)
- bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/RoutineBytecodeGenerator.java (+6/-4)
- routines/src/main/java/com/fpetrola/z80/routines/RoutineManager.java (+6/-7)
- translator/src/test/java/com/fpetrola/z80/instructions/tests/RecordedProgramTests.java (+25/-1)

**Functions created/changed:**
- RoutineManager.isEnteredAt (predicado único, usado por entriesFromOutside y entriesOf)
- RoutineBytecodeGenerator.entriesOf, dispatchRegion
- ControlFlowStructuring.outlines (una salida primero)

**Tests created/changed:**
- aPartWithOneExitIsTakenOutBeforeABiggerOneWithTwo
- aPartOfALoopBodyThatBreaksOrContinuesReportsWhichToTheLoop (datos para seguir teniendo una parte de varias salidas)
- batería 347/0; Sir Fred y Turbo Esprit lockstep completo, notDecompiled=0

**Review Status:** APPROVED with minor recommendations (isEnteredAt con dos parámetros del mismo tipo; isFallenIntoFromOutside inlineado en una línea larga; entrada repetida en dispatchRegion tolerada).

**Git Commit Message:**
```
fix: Dispatch a part's entry only when entered

- A routine dispatched the entry of each own part even when nothing
  outside entered there, adding needless isNextPC/setNextAddress
- One predicate in RoutineManager decides it for entriesFromOutside
  and the parts; outlines prefers single-exit parts
- Sir Fred setNextAddress 795 -> 775
