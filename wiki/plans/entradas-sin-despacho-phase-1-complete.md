## Phase 1 Complete: copias dentro del método para regiones con varias entradas

Una entrada secundaria de una región con varias entradas cuyo tramo hasta la cabecera entra en `translation.copyBytes` (512) recibe una copia de ese tramo en el mismo método, con etiquetas propias y un `goto` final a la cabecera; la cabecera ya no la despacha por `nextAddress`. Tope: las copias de una rutina suman a lo sumo un cuarto de ella (sin eso Turbo Esprit llegaba al límite de código). Sir Fred `setNextAddress`/`isNextPC` 795/775 → 778/758; Turbo Esprit 468/299 → 425/261.

**Files created/changed:**
- bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/ControlFlowStructuring.java (+36/-5)
- bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/RoutineBytecodeGenerator.java (+42/-11)
- translator/src/test/java/com/fpetrola/z80/instructions/tests/RecordedProgramTests.java (expectativas regeneradas)
- translator/src/test/java/com/fpetrola/z80/routines/RoutinesTests.java (expectativas)

**Functions created/changed:**
- ControlFlowStructuring.chooseCopies, stretch, copy; tail pasa a usar stretch; COPY_ROOM_DIVISOR, LEAST_COPY_ROOM_BYTES
- RoutineBytecodeGenerator.goTo (salta a la copia), emitCopy, dispatchRegion (sin entradas copiadas), getLabel/hereLabel (copyLabels); generators pasa a mapa por dirección

**Tests created/changed:**
- aLoopEnteredInTheMiddleGetsACopyOfTheStretchInsteadOfADispatchByAddress
- nestedLoopsEachEnteredInTheMiddleGetACopyOfTheirStretches
- variantes con translation.copyBytes=0 que conservan el despacho
- batería 348/0; Sir Fred 21576 y Turbo Esprit 36888 cuadros, lockstep completo, notDecompiled=0

**Review Status:** APPROVED (dos rondas). RoutineBytecodeGenerator queda en 1023 líneas contra el techo de cerco 956 (ya 992 antes): aceptado por el usuario, achicar queda pendiente.

**Git Commit Message:**
```
feature: Copy short stretches of multi-entry loops

- A secondary loop entry within translation.copyBytes (512) jumps to
  a copy of its stretch instead of the header dispatch by nextAddress
- Copies reuse the instruction generators with their own labels; a
  routine's copies take at most a quarter of it
- Sir Fred setNextAddress 795 -> 778, Turbo Esprit 468 -> 425
