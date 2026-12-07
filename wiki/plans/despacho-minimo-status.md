# Estado: despacho mínimo

- **Current Phase**: Implementation — Fase 1 en curso
- **Plan Phases**: 2 de 14 (fase 1)
- **Last Action**: arreglo del segundo hueco terminado y aprobado (Queen of Hearts). Lo menor de la revisión ya está aplicado: aserción de forma, test del `RST`, causa 1 del reporte por `isEnteredAt`. Batería 358/0, cerco igual, neto de código 0 y tests +44.
- **Next Action**: Fernando hace el commit `fix`; después, el resto de la fase 1.
- **Verificación del arreglo** (`runs/dm-f1-fix`, 22:45): pasan los 8 juegos. Las 9 clases, JSW incluido, son idénticas byte a byte a las de la base, y las líneas `ENTRY`/`CUT`/`LOOP`/`RT` también. El arreglo no cambia nada en estos juegos: el caso solo aparece con las partes más angostas de la fase 1.

## Decisiones tomadas

- 2026-12-06 — Base: fast-forward de `sirfred-1118` a `sirfred-1118-fase3` (`2e7b9cb`).
- 2026-12-06 — La forma del experimento reemplaza a la de hoy, con saltos directos (sin regiones ni copias).
- 2026-12-06 — Solo bytecode: ni Fernflower ni el lockstep por fuente son condición de las fases. La fuente va en un plan posterior.
- 2026-12-06 — Plan aprobado con A (P1b adentro), B (forma nueva → P1a → P1b), C (variante C descartada), E (ruta de Dynamite Dan en la fase 0), F (catálogo al plan de la fuente) y G (`methodBytes` 1500; se borran `copyBytes` y `headBytes`).
- 2026-12-06 — Parada 1: los juegos rotos (Ant Attack, Rebelstar, Saboteur 2, Batman, Avalon) se anotan y no frenan las fases. Batman sirve de prueba de traducción en la fase 4.
- 2026-12-06 — D: en cada fase se verifican Sir Fred, Turbo Esprit y Emlyn, con JSW y Dynamite Dan de control, más Lords of Midnight, Renegade, Manic Miner y Bruce Lee. Los 32, al cerrar cada etapa. El orden no cambia.
- Modelos: Mad Hatter en Opus; Queen of Hearts en Fable para las fases 1, 3, 6 y 8 y en Opus para el resto; la fase 7 se diseña en Fable; las mediciones se corren y tabulan con Sonnet.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base de los 32 juegos (→ parada 1) | ✅ Lista; falta commitear |
| 1 | Saltos directos: fuera regiones y copias | 🔄 En curso: arreglo previo listo para commit |
| 2 | Tramos rectos como regla de corte | ⬜ Pendiente |
| 3 | Ciclos enteros en la cabeza, con la condición prudente | ⬜ Pendiente |
| 4 | Tamaño: frames de cojen y lo que haga falta (P7) | ⬜ Pendiente |
| 5 | Entradas fuera de bucle como rutinas propias (→ cierre de la etapa B, parada 2) | ⬜ Pendiente |
| 6 | Aterrizajes resueltos después de la llamada (P1a) | ⬜ Pendiente |
| 7 | Regla de pila: investigación y diseño (→ parada 3) | ⬜ Pendiente |
| 8 | Regla de pila: implementación | ⬜ Pendiente |
| 9 | `runTranslated`: un solo lugar por dirección | ⬜ Pendiente |
| 10 | `runTranslated`: solo entradas del emulador | ⬜ Pendiente |
| 11 | Medir el código reescrito (P5) y las entradas a bucles (P6) (→ parada 4) | ⬜ Pendiente |
| 12 | Lo que salga de la parada 4 | ⬜ Pendiente |
| 13 | Limpieza del runtime y cierre (→ parada 5) | ⬜ Pendiente |
