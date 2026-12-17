# Estado: plan de la fuente

- **Current Phase**: fase 4b, en implementación (Fernando se fue: sigo solo)
- **Plan Phases**: 5 de 8 (0 a 4 hechas)
- **Last Action**: parada 2 (2026-12-17). Fernando adopta la opción A: partir el método gigante solo en la clase que ve el decompilador. Trampolín de reserva; opción 2 descartada.
- **Next Action**: 4b en producción con Skool Daze bajo 1000 bloques; después la fase 5 (legibilidad).
- La fuente de Emlyn del prototipo A está en el catálogo (`emulation/Emlyn.java`), sin commitear.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base de la fuente en los 30 juegos | ✅ Commiteada |
| 1 | Un bucle, una entrada (bandera y `switch`) | ✅ Commiteada: 25 de 30 juegos con la fuente entera |
| 2 | Copiar cuando es chico (→ parada 1) | ✅ Commiteada; parada 1 |
| 3 | El retorno de una llamada, en el runtime | ✅ Commiteada: 26 de 30, fuentes −8% |
| 4 | Métodos gigantes: medir y elegir (→ parada 2) | ✅ Medida; parada 2 |
| 4b | Métodos gigantes: lo elegido | 🔄 En implementación: opción A |
| 5 | Legibilidad | ⬜ |
| 6 | Catálogo y limpieza (→ parada 3) | ⬜ |

## Decisiones tomadas

- 2026-12-16: la clase reducida la ve solo el decompilador; las regiones cruzadas usan la variable local, no el trampolín; clase nueva `SingleEntryLoops`.
- Las de antes que este plan respeta: saltos directos, ciclos enteros en un método, tramos rectos como
  métodos y entradas separadas (2026-12-06); bytecode primero y la fuente en un plan aparte.

## Pendientes anotados

- El prototipo y los scripts de medición están en `nightly/patches/fuente`.
