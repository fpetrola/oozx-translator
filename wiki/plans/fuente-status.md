# Estado: plan de la fuente

- **Current Phase**: Parada 3
- **Plan Phases**: 6 de 8 (0 a 4b hechas)
- **Last Action**: fase 4b revisada y commiteada (2026-12-17): `MethodPieces` parte los métodos gigantes solo en la clase que ve el decompilador. Fuente entera en una pasada: 30 de 30, cada una al cuadro de su bytecode con las mismas emuladas.
- **Next Action**: plan de comprensión de Emlyn (White Knight), esperar a Fernando
- Después de la parada 3 (pedido de Fernando, 2026-12-17): plan para hacer comprensible la fuente de Emlyn (mapa de memoria y nombres como datos, comentarios, estructuras; piloto en un subsistema), con White Knight.
- La fuente de Emlyn del prototipo A está en el catálogo (`emulation/Emlyn.java`), sin commitear.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base de la fuente en los 30 juegos | ✅ Commiteada |
| 1 | Un bucle, una entrada (bandera y `switch`) | ✅ Commiteada: 25 de 30 juegos con la fuente entera |
| 2 | Copiar cuando es chico (→ parada 1) | ✅ Commiteada; parada 1 |
| 3 | El retorno de una llamada, en el runtime | ✅ Commiteada: 26 de 30, fuentes −8% |
| 4 | Métodos gigantes: medir y elegir (→ parada 2) | ✅ Medida; parada 2: opción A |
| 4b | Métodos gigantes: lo elegido | ✅ Commiteada: 30 de 30 |
| 5 | Legibilidad | ✅ Commiteada (35c7b21): nombres entry/shared; (a) en parche aparte, (c) no aplica |
| 6 | Catálogo y limpieza (→ parada 3) | ✅ Commiteada (7410c85, b0158fc): 27 fuentes del catálogo, 30/30 completas → parada 3 |

## Decisiones tomadas

- 2026-12-16: la clase reducida la ve solo el decompilador; las regiones cruzadas usan la variable local, no el trampolín; clase nueva `SingleEntryLoops`.
- Las de antes que este plan respeta: saltos directos, ciclos enteros en un método, tramos rectos como
  métodos y entradas separadas (2026-12-06); bytecode primero y la fuente en un plan aparte.

## Pendientes anotados

- El prototipo y los scripts de medición están en `nightly/patches/fuente`.
