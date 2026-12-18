# Estado: plan de comprensión de Emlyn

- **Current Phase**: Fases 0 a 5 hechas; parada 2 (Fernando lee la fuente anotada y el documento de abstracciones)
- **Plan Phases**: 6 de 6
- **Last Action**: fase 4g (los 167 tramos que faltaban y `$0`) y fase 5 (documento de abstracciones consolidado, tablas generadas y cierre), 2026-12-18, sin commit
- **Next Action**: Fernando decide qué sigue (traslado con `lift`, otro juego, cierre)
- V-tanda final: `PASS | bytecode methods 1418 renamed 1353 constants 239 differing 0 | lockstep trace frame 71451 emulated 0`.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Línea de base y reconocimiento | ✅ Hecha (`emlyn-comprension/fase0.md`): la copia va en `translator/src/annotated/java` (decisión D2) |
| 1 | La copia anotable y la verificación de tanda | ✅ Hecha (commit 9532ffb; `emlyn-vtanda.sh`) |
| 2 | Perfil de la grabación | ✅ Hecha (`fase2.md`): 1.191 de 1.353 métodos corrieron en r4 |
| 3 | Piloto: teclado y control | ✅ Hecho (commit 1255961): 41 métodos |
| 4a/4b | Pantalla y sonido | ✅ Hecha (f0422ff, `fase4-pantalla-sonido.md`): 105 |
| 4c/4d | Pelota, jugadores y plantel | ✅ Hecha (44e029e, `fase4-pelota-jugadores.md`): 216 |
| 4e/4f | Estado del partido y menús | ✅ Hecha (601fd8f, `fase4-partido-menus.md`): 379 |
| 4h | IA del equipo de la computadora | ✅ Hecha (bcc2fb9, `fase4-ia.md`): 444, reglas con certeza |
| 4g | El resto | ✅ Hecha, sin commit (`cierre.md`): 168; quedan 0 métodos públicos con número |
| 5 | Abstracciones consolidadas y conteo final | ✅ Hecha, sin commit: `abstracciones.md`, `abstracciones-tablas.md`, `cierre.md` |

Resultado: 1.353 métodos públicos con nombre (1.158 confirmados, 195 inciertos), 239 constantes, todo etiquetado con `@abstraccion`.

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
