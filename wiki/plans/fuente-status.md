# Estado: plan de la fuente

- **Current Phase**: parada 2, espera la elección de Fernando (2026-12-17)
- **Plan Phases**: 4 de 8 (0 a 3 commiteadas, 4 medida)
- **Last Action**: fase 4 medida, en `fuente/parada-2.md`. Opción A (partir el método gigante solo en la clase que ve el decompilador): Sir Fred, Emlyn y Saboteur 2 enteros dos veces; Skool Daze al límite. Opción 2 descartada; trampolín solo estimado.
- **Next Action**: Fernando elige; recomendación: A en la fase 4b.
- La fuente de Emlyn del prototipo A está en el catálogo (`emulation/Emlyn.java`), sin commitear, a pedido de Fernando.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base de la fuente en los 30 juegos | ✅ Commiteada |
| 1 | Un bucle, una entrada (bandera y `switch`) | ✅ Commiteada: 25 de 30 juegos con la fuente entera |
| 2 | Copiar cuando es chico (→ parada 1) | ✅ Commiteada; parada 1 |
| 3 | El retorno de una llamada, en el runtime | ✅ Commiteada: 26 de 30, fuentes −8% |
| 4 | Métodos gigantes: medir y elegir (→ parada 2) | ✅ Medida; parada 2 |
| 4b | Métodos gigantes: lo elegido | ⬜ |
| 5 | Legibilidad | ⬜ |
| 6 | Catálogo y limpieza (→ parada 3) | ⬜ |

## Decisiones tomadas

- 2026-12-16: la clase reducida la ve solo el decompilador; las regiones cruzadas usan la variable local, no el trampolín; clase nueva `SingleEntryLoops`.
- Las de antes que este plan respeta: saltos directos, ciclos enteros en un método, tramos rectos como
  métodos y entradas separadas (2026-12-06); bytecode primero y la fuente en un plan aparte.

## Pendientes anotados

- El prototipo y los scripts de medición están en `nightly/patches/fuente`.
