# Estado: entradas sin despacho

- **Current Phase**: Fase 3 terminada y Emlyn arreglado; la Fase 4 espera una decisión
- **Plan Phases**: 4 of 6
- **Last Action**: Emlyn arreglado en `sirfred-1118-fase3`: la recursión por bytecode (4674cff) y la reentrada que no pasaba por la cabecera del bucle (252aefd). Batería 356/0; Emlyn 71451 cuadros por bytecode y por fuente, notDecompiled 0, 456/333; Sir Fred y Turbo Esprit con clases idénticas a las de 3b-2 (runs/fase3-reentry). Antes, la Fase 3: 3b-1 (2467c4e) y 3b-2 (b2ba005). Batería 354/0; Sir Fred 21576 y Turbo Esprit 36888 cuadros de lockstep por bytecode y por fuente, notDecompiled 0; Sir Fred setNextAddress 758→610, isNextPC 731→583; Turbo Esprit 424→373, 258→206 (runs/fase3-3b1f, runs/fase3-3b2f).
- **Next Action**: el usuario decide sobre lo que queda de la propuesta de `entradas-sin-despacho-phase-3-complete.md`: llevar la regla de 3b-1 a todas las cabeceras de región (medido: Sir Fred 245/218, Turbo Esprit 279/112) y después la Fase 4 del plan (`runTranslated`)

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Medir entradas y casos de runTranslated por causa | ✅ Aprobada y commiteada (237dbf0) |
| 1 | Copias dentro del método para regiones con varias entradas (512 bytes) | ✅ Aprobada y commiteada (87e2671) |
| 2 | Partes de una sola salida | ✅ Aprobada y commiteada (cdbb2b4) |
| 3 | Entradas del plegado de ciclos (9F25) | ✅ Aprobada y commiteada (2467c4e, b2ba005) en `sirfred-1118-fase3`; Emlyn arreglado después (4674cff, 252aefd) |
| 4 | Achicar runTranslated a entradas del emulador | ⬜ Pendiente (antes: decidir la propuesta de la Fase 3) |
| 5 | Limpieza del runtime y regeneración del catálogo | ⬜ Pendiente |

## Pendientes

- Emlyn saca su fuente en el quinto de seis intentos: dos se van en `Code limit reached` (las copias no cuentan para el tope de tamaño de una rutina), uno en los frames de cojen y uno en que Fernflower se queda sin memoria en `$BA29_body`. Evidencia en `fase3/resumen-3b.md`, punto 5.
- Llevar `sirfred-1118-fase3` a `sirfred-1118`. El checkout principal todavía tiene sin commitear el borrador viejo de 3b-1, que la rama reemplaza.
- `testTranslateDynamite`, `translated-games.json` y `nightly/games.txt` apuntan a `dynamitedan/dynamitedan.rzx`; la grabación está en `rzx/dynamitedan.rzx`.
- Achicar RoutineBytecodeGenerator bajo el techo de cerco (956; hoy 1025) y RoutineManager bajo 873.
