# Estado: plan de la fuente

- **Current Phase**: fase 4, midiendo (Fernando se fue: sigo solo hasta la parada 2)
- **Plan Phases**: 4 de 8 (0 a 3 commiteadas)
- **Last Action**: fase 3 commiteada (2026-12-16). Los 30 juegos igual por bytecode; Saboteur 2 llega al cuadro 4260 (antes 2801). Fuente entera en una pasada: 26 de 30 (Saboteur nuevo); fuentes −8%. Siguen sin fuente: Emlyn, Sir Fred, Skool Daze, Saboteur 2.
- **Next Action**: medir las opciones de la fase 4 y parar en la parada 2.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base de la fuente en los 30 juegos | ✅ Commiteada |
| 1 | Un bucle, una entrada (bandera y `switch`) | ✅ Commiteada: 25 de 30 juegos con la fuente entera |
| 2 | Copiar cuando es chico (→ parada 1) | ✅ Commiteada; parada 1 |
| 3 | El retorno de una llamada, en el runtime | ✅ Commiteada: 26 de 30, fuentes −8% |
| 4 | Métodos gigantes: medir y elegir (→ parada 2) | 🔄 Midiendo |
| 4b | Métodos gigantes: lo elegido | ⬜ |
| 5 | Legibilidad | ⬜ |
| 6 | Catálogo y limpieza (→ parada 3) | ⬜ |

## Decisiones tomadas

- 2026-12-16: la clase reducida la ve solo el decompilador; las regiones cruzadas usan la variable local, no el trampolín; clase nueva `SingleEntryLoops`.
- Las de antes que este plan respeta: saltos directos, ciclos enteros en un método, tramos rectos como
  métodos y entradas separadas (2026-12-06); bytecode primero y la fuente en un plan aparte.

## Pendientes anotados

- El prototipo y los scripts de medición están en `nightly/patches/fuente`.
