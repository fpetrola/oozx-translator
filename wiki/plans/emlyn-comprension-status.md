# Estado: plan de comprensión de Emlyn

- **Current Phase**: Plan escrito, sin empezar
- **Plan Phases**: 0 de 8
- **Last Action**: plan escrito (2026-12-18) en `emlyn-comprension-plan.md`
- **Next Action**: Fernando revisa el plan; después, fase 0 (línea de base y reconocimiento, sin código)
- Línea de base declarada: la fuente del catálogo llega por lockstep al cuadro 71451 con 0 emuladas (la fase 0 la vuelve a medir).

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base y reconocimiento, sin código (→ parada 0: decisiones A–F) | ⏳ Pendiente |
| 1 | Archivo de símbolos y su aplicación después de descompilar | ⏳ Pendiente |
| 2 | Perfil de la grabación: la evidencia por método y por dirección | ⏳ Pendiente |
| 3 | Piloto en un subsistema, con medición de cobertura y costo (→ parada 1) | ⏳ Pendiente |
| 4 | Escalar por subsistema, 4a a 4g (→ parada 2) | ⏳ Pendiente |
| 5 | Estructuras: medir qué tablas se pueden expresar (→ parada 3) | ⏳ Pendiente |
| 6 | Estructuras: nombres de tabla, paso y campo | ⏳ Pendiente |
| 7 | Objetos: estudio con números, sin implementar (→ parada 4) | ⏳ Pendiente |

## Decisiones tomadas

- 2026-12-18 (acordadas antes del plan): nombres y comentarios como datos, aplicados solos después de descompilar;
  nombres solo con evidencia; cada paso verificado por lockstep; por subsistema, con piloto y parada; estructuras y
  objetos después, diciendo qué es factible.

## Decisiones abiertas (parada 0)

| # | Decisión | Recomendación del plan |
|---|---|---|
| A | Idioma de los nombres | inglés |
| B | Forma del nombre de método | sin sufijo de dirección; la dirección va en el comentario |
| C | Subsistema del piloto | teclado, siguiendo un paso hacia lo que lo consume |
| D | Dónde vive el archivo de símbolos | lo propone la fase 0 |
| E | Aplicar los nombres `probable` | sí, marcados |
| F | Usar `oozx/analysis/emlyn/deducido.json` como evidencia candidata | sí, si sus direcciones coinciden con `r4` |

## Pendientes anotados

- `nightly/Facts.java` no se leyó para el plan: la fase 0 mira si ya saca hechos de una corrida.
- No se comprobó si el lockstep de fuente o el runtime dependen del nombre `$XXXX` de los métodos (riesgo R1).
