# Estado: plan de la fuente

- **Current Phase**: fase 3, en implementación
- **Plan Phases**: 3 de 8 (0, 1 y 2 commiteadas)
- **Last Action**: parada 1 (2026-12-16). Fernando: sin el reintento que parte métodos (el bytecode que corre queda fijo); seguir con las fases 3 y 4 hasta la parada 2.
- **Next Action**: fase 3, después medir la fase 4 y parada 2.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base de la fuente en los 30 juegos | ✅ Commiteada |
| 1 | Un bucle, una entrada (bandera y `switch`) | ✅ Commiteada: 25 de 30 juegos con la fuente entera |
| 2 | Copiar cuando es chico (→ parada 1) | ✅ Commiteada; parada 1 |
| 3 | El retorno de una llamada, en el runtime | 🔄 En implementación |
| 4 | Métodos gigantes: medir y elegir (→ parada 2) | ⬜ |
| 4b | Métodos gigantes: lo elegido | ⬜ |
| 5 | Legibilidad | ⬜ |
| 6 | Catálogo y limpieza (→ parada 3) | ⬜ |

## Decisiones tomadas

- 2026-12-16: la clase reducida la ve solo el decompilador; las regiones cruzadas usan la variable local, no el trampolín; clase nueva `SingleEntryLoops`.
- Las de antes que este plan respeta: saltos directos, ciclos enteros en un método, tramos rectos como
  métodos y entradas separadas (2026-12-06); bytecode primero y la fuente en un plan aparte.

## Pendientes anotados

- El prototipo y los scripts de medición están en `nightly/patches/fuente`.
