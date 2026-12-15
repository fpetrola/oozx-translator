## Plan Complete: despacho mínimo

El despacho al principio de los métodos (M1) bajó de 5480 a 513 sitios y `setNextAddress` (M2) de 7128 a 676, sumando 31 clases. Ningún juego que pasaba en la fase 0 dejó de pasar. Tabla completa: `despacho-minimo/cierre-final.md`.

**Phases Completed:** 14 de 14 (0 a 13). Detalle por fase en `despacho-minimo-status.md`.

**Líneas (2e7b9cb..5ea2509):** producción +1037 −1948 (neto −911); tests +3811 −2607 (neto +1204). Incluye las fases del plan de velocidad, que van en los mismos commits.

**Test Coverage:** batería de 417 tests, todos pasan. 27 juegos llegan al final de su grabación en `runs/dm-final2`.

**Lo que no mejoró:**
- `goOnFrom` sube de 728 a 744.
- Las regiones irreducibles suben de 9 a 204: es el costo de los saltos directos, y lo tiene que resolver el plan de la fuente.

**Siguen sin pasar, igual que en la fase 0:** Saboteur 2, Rebelstar, Ant Attack, Batman y Avalon.

**Decisiones de la parada 5:** ver `despacho-minimo-status.md`, "Parada 5".
