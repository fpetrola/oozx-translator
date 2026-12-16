# Estado: plan de la fuente

- **Current Phase**: fase 2, en implementación
- **Plan Phases**: 2 de 8 (0 y 1 commiteadas)
- **Last Action**: fases 0 y 1 revisadas y commiteadas (2026-12-16). Batería 431. Fuente entera: 25 de 30 juegos (antes 2); con el reintento de producción también Emlyn y Saboteur, pero el reintento parte rutinas y cambia su bytecode.
- **Next Action**: fase 2, corrida de los 30 juegos y parada 1.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base de la fuente en los 30 juegos | ✅ Commiteada |
| 1 | Un bucle, una entrada (bandera y `switch`) | ✅ Commiteada: 25 de 30 juegos con la fuente entera |
| 2 | Copiar cuando es chico (→ parada 1) | 🔄 En implementación |
| 3 | El retorno de una llamada, en el runtime | ⬜ |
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
