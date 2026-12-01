## Phase 0 Complete: medir entradas y runTranslated por causa

Con `-Dtranslation.reportRoutines=true` el generador informa cada entrada despachada con su causa y los bytes Z80 que costaría duplicarla (`ENTRY`), cada sitio que hace `setNextAddress` (`CALLER`) y el origen de cada caso de `runTranslated` (`RT`). Con la propiedad apagada la traducción es idéntica (batería 346/0). Medido Sir Fred, Turbo Esprit y Emlyn: la duplicación acotada cubre buena parte de Turbo Esprit pero solo ~15-30% de Sir Fred, y un tercio de los casos de `runTranslated` son aterrizajes de retornos no locales (C).

**Files created/changed:**
- bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/ControlFlowStructuring.java (+32/-0)
- bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/RoutineBytecodeGenerator.java (+34/-5)
- bytecode/src/main/java/com/fpetrola/z80/bytecode/generators/StateBytecodeGenerator.java (+15/-1)
- wiki/plans/fase0/{sirfred,turboesprit,emlyn}.report, wiki/plans/fase0/resumen.md

**Functions created/changed:**
- ControlFlowStructuring.tail, reachable, bytesToCopy
- RoutineBytecodeGenerator.reportEntries, setNextAddress(int) (reemplaza 5 invocaciones directas)
- StateBytecodeGenerator.reportRunTranslated; size(Routine) pasa a visibilidad de paquete

**Tests created/changed:**
- Ninguno (medición; batería 346/0 sin cambios)

**Review Status:** APPROVED (tras una revisión: agregación por última generación, procedencia de RT solo bajo la propiedad)

**Git Commit Message:**
```
chore: Report mid-routine entries by cause

- reportRoutines prints ENTRY (cause, bytes to copy), CALLER and RT origin lines
- Measured Sir Fred, Turbo Esprit and Emlyn into wiki/plans/fase0
- Translation unchanged with the property off; battery 346/0
```
