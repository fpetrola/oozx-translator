# Estado: entradas sin despacho

- **Current Phase**: Fase 3 terminada; la Fase 4 espera una decisión
- **Plan Phases**: 4 of 6
- **Last Action**: Fase 3 commiteada en la rama `sirfred-1118-fase3`: 3b-1 (2467c4e) y 3b-2 (b2ba005). Batería 354/0; Sir Fred 21576 y Turbo Esprit 36888 cuadros de lockstep por bytecode y por fuente, notDecompiled 0; Sir Fred setNextAddress 758→610, isNextPC 731→583; Turbo Esprit 424→373, 258→206 (runs/fase3-3b1f, runs/fase3-3b2f). Emlyn no hace lockstep, y ya no lo hacía antes de la fase: viene de las fases 1 y 2
- **Next Action**: el usuario decide sobre la propuesta de `entradas-sin-despacho-phase-3-complete.md`: arreglar Emlyn (la recursión por bytecode tiene parche de prueba medido; la fuente todavía no tiene arreglo), llevar la regla de 3b-1 a todas las cabeceras de región (medido: Sir Fred 245/218, Turbo Esprit 279/112) y recién después la Fase 4 del plan (`runTranslated`)

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Medir entradas y casos de runTranslated por causa | ✅ Aprobada y commiteada (237dbf0) |
| 1 | Copias dentro del método para regiones con varias entradas (512 bytes) | ✅ Aprobada y commiteada (87e2671) |
| 2 | Partes de una sola salida | ✅ Aprobada y commiteada (cdbb2b4) |
| 3 | Entradas del plegado de ciclos (9F25) | ✅ Aprobada y commiteada (2467c4e, b2ba005) en `sirfred-1118-fase3` |
| 4 | Achicar runTranslated a entradas del emulador | ⬜ Pendiente (antes: decidir la propuesta de la Fase 3) |
| 5 | Limpieza del runtime y regeneración del catálogo | ⬜ Pendiente |

## Pendientes

- Emlyn no hace lockstep desde las fases 1 y 2. Por bytecode: recursión cuando se vuelve a cortar una parte (Fase 2), con parche de prueba medido. Por fuente: `$BA29_body` no se descompila; las copias gastan dos reintentos (Fase 1) y, aun sin gastarlos, el corte de esa rutina deja una región irreducible. Evidencia en `fase3/resumen-3b.md`, punto 5; parches de prueba en `nightly/patches/fase3/`.
- Llevar `sirfred-1118-fase3` a `sirfred-1118`. El checkout principal todavía tiene sin commitear el borrador viejo de 3b-1, que la rama reemplaza.
- `testTranslateDynamite`, `translated-games.json` y `nightly/games.txt` apuntan a `dynamitedan/dynamitedan.rzx`; la grabación está en `rzx/dynamitedan.rzx`.
- Achicar RoutineBytecodeGenerator bajo el techo de cerco (956; hoy 1025) y RoutineManager bajo 873.
