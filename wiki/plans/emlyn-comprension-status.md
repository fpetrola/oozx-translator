# Estado: plan de comprensión de Emlyn

- **Current Phase**: Plan aprobado para el piloto, sin empezar
- **Plan Phases**: 0 de 6
- **Last Action**: plan reescrito (2026-12-18, segunda versión) en `emlyn-comprension-plan.md`: sale el archivo de
  símbolos, entra la edición directa de una copia anotada por agentes Fable y el documento de abstracciones
- **Next Action**: fases 0 a 3 seguidas hasta la parada 1 (piloto de teclado, aprobado por Fernando)
- Línea de base declarada: la fuente del catálogo llega por lockstep al cuadro 71451 con 0 emuladas (la fase 0 la vuelve a medir).

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base y reconocimiento, sin cambios en el repo (cerco sobre la copia, `deducido.json` contra la fuente, inventario estático) | ⏳ Pendiente |
| 1 | La copia anotable en su lugar y la verificación de tanda (javac, comparación de bytecode, lockstep) | ⏳ Pendiente |
| 2 | Perfil de la grabación: la evidencia por método y por dirección | ⏳ Pendiente |
| 3 | Piloto: teclado y un paso hacia lo que lo consume, con medición de cobertura y costo (→ parada 1) | ⏳ Pendiente |
| 4 | Escalar por subsistema, 4a a 4g, y al final 4h: la IA del equipo de la computadora (riesgo principal, evidencia extra) | ⏳ Pendiente |
| 5 | Documento de abstracciones candidatas consolidado y conteo final (→ parada 2) | ⏳ Pendiente |

## Decisiones tomadas

- 2026-12-18 (primera versión): nombres solo con evidencia; cada paso verificado por lockstep; por subsistema, con
  piloto y parada.
- 2026-12-18 (Fernando, sobre la primera versión): NO se construye un sistema de archivo de símbolos; esa
  transformación de fuente ya existe en `lift` y se generaliza después. Para Emlyn, agentes Fable editan la fuente
  directamente (nombres, comentarios, constantes con nombre; sin cambio de lógica; lo incierto, marcado). Sin
  transformación a objetos: se documentan las abstracciones candidatas para hacerla después con `lift`.
- 2026-12-18 (plan): la anotación va en un archivo aparte del catálogo, para que una regeneración no la pise; un
  solo agente edita a la vez; además del lockstep, cada tanda compara el bytecode contra la línea de base.
- 2026-12-18 (Fernando): aprobado avanzar con el piloto de teclado. La parte más difícil esperada es la IA del
  equipo de la computadora: subsistema propio, tarde en la escala (4h), con evidencia extra; riesgo principal (R0).

## Decisiones abiertas (al revisar el plan)

| # | Decisión | Recomendación del plan |
|---|---|---|
| A | Idioma de nombres y de comentarios | nombres en inglés; comentarios en el idioma que elija Fernando |
| B | Forma del nombre de método | `readKeyboard`, con la dirección en la primera línea del comentario |
| C | Subsistema del piloto | teclado, siguiendo un paso hacia lo que lo consume |
| D | Dónde vive la copia anotada | `EmlynAnnotated.java` en el mismo paquete si cerco no la marca; si la marca, raíz aparte fuera de Maven |
| E | Nombrar lo incierto | sí, marcado `INCIERTO` en el comentario |
| F | Usar `oozx/analysis/emlyn/deducido.json` | como pista a confirmar, si sus direcciones coinciden con la fuente |
| G | Etiqueta `@abstraccion` en la fuente | sí |
| H | Renombrar variables locales | solo donde aclare; el piloto dice si vale la pena |

## Comprobado al escribir el plan

- Nada depende del nombre `$XXXX` para correr: la entrada al código traducido compara direcciones y llama directo;
  `MiniZX`, `SpectrumApplication` y `PlayTranslatedGame` no usan reflexión por nombre de método; el veredicto del
  lockstep tampoco. Solo diagnósticos (`-DstacksAt` de Lockstep, `RecordedProgramTests:351`) filtran por `$`.
- Cerco tiene techos para `Emlyn.java` (archivo y por método): una copia nueva dentro de `src/main/java` puede
  quedar marcada. Se mide en la fase 0.

## Pendientes anotados

- No se midió cuánto tarda el `javac` y el lockstep de la fuente de Emlyn: lo mide la fase 0 (el lockstep va en
  cada tanda).
- No se comprobó que las direcciones de `deducido.json` (captura `r1`) coincidan con la fuente (`r4`): fase 0.
- No se miró si ya hay con qué sacar una imagen de la pantalla en un cuadro dado: fase 0.
