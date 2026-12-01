# Estado: entradas sin despacho

- **Current Phase**: Planning (re-plan de Fase 3)
- **Plan Phases**: 3 of 6
- **Last Action**: fases 1+2 combinadas en sirfred-1118: batería 349/0; Sir Fred 21576 y Turbo Esprit 36888 cuadros lockstep, notDecompiled 0; Sir Fred setNextAddress 795→758, isNextPC 775→731; Turbo Esprit 468→424, 299→258 (runs/entradas-combinado)
- **Next Action**: usuario decide re-apuntar Fase 3 al plegado de ciclos (foldJumpCyclesIntoTheirHeads, 9F25)

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Medir entradas y casos de runTranslated por causa | ✅ Aprobada y commiteada (237dbf0) |
| 1 | Copias dentro del método para regiones con varias entradas (512 bytes) | ✅ Aprobada y commiteada (87e2671) |
| 2 | Partes de una sola salida | ✅ Aprobada y commiteada (cdbb2b4) |
| 3 | Entradas del plegado de ciclos (9F25) — a re-planear | ⬜ Pendiente |
| 4 | Achicar runTranslated a entradas del emulador | ⬜ Pendiente |
| 5 | Limpieza del runtime y regeneración del catálogo | ⬜ Pendiente |

## Pendientes

- Achicar RoutineBytecodeGenerator bajo el techo de cerco (956; hoy 992 en HEAD, 1023 con Fase 1) y RoutineManager bajo 873.
