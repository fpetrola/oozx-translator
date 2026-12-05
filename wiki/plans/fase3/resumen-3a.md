# Fase 3a: por qué las entradas del plegado de ciclos se despachan por nextAddress

Medido con `-Dtranslation.reportRoutines=true` (sirfred.report, turboesprit.report; agregado con `agrega.py <report> <cabeza>`). [V] = verificado en código o en el reporte; [I] = inferencia.

## 1. Forma del bytecode de una tarea plegada

- [V] `foldJumpCyclesIntoTheirHeads` (StateBytecodeGenerator ~228) anota cada miembro que no es cabeza como `Outlined(cabeza, whole.exits(), whole.leaves())`. La tarea es **un método propio** (`createMethod`: `int` si `part.reports()`, `void` si no) que devuelve el **índice de su salida** (`mm.return_(exit)` en `tailJump`), o -1 al hacer RET.
- [V] La cabeza la llama con `callPart` (una sola vez por tarea, emitido en la primera referencia; las demás hacen `goto` a ese bloque): `outcome = $tarea(); switchOn(outcome, i -> goOn(part, exits[i]))`. `goOn` -> `goTo(part, hermana|destino, carry=exit.to())`.
- [V] `goTo(from,target,carry)`: si `target` cae en una región con varias entradas, `at = header`; si `carry != at` emite `setNextAddress(carry)` y salta a la cabecera (o `callPart`); la cabecera despacha otra vez por `nextAddress` (`dispatchRegion` -> `dispatchEntries`). Si carry == at no hay setNextAddress.
- [V] `dispatchEntries(-1, ...)` al empezar la cabeza: un `switch(nextAddress)` con todas las `entriesOf(parte)` (entrada de la parte, si algo distinto del flujo del padre entra ahí, más `entriesFromOutside`). Cada caso es `isNextPC(X); goTo(-1, parte, X)`. Esas entradas son además raíces de `ControlFlowStructuring` (así las ve como entradas de la región del bucle: causa 3).
- [V] `enter(address)` (llamada o salto de otra rutina al medio de una tarea): `setNextAddress(address); $cabezaTop()`.
- [V] `_body`/`landsBackInItself` no interviene en el plegado: es el envoltorio `while(true){ body(); if(unwinding() && isOwnAddress(aterrizajes)) continue; return; }` cuando un desenrollado puede volver a la cabeza (9F25 lo tiene: 24 aterrizajes).
- [V, de PLAN-metodos-java-sin-trampolin.md "Fase 4"] Por qué tareas = métodos y no etiquetas: Fernflower vacía en silencio métodos con bucles de varias entradas, y el despacho tenía que entrar por la cabecera; las partes de varias salidas ya existían (`reports()`), así que el plegado no necesitó código de protocolo nuevo. Límites: 64 KB por método, cojen (saltos anchos > 32K, VerifyError), Fernflower (`$9F25_body` ~22K tarda minutos y `Decompiler` lo trata como no cortable).
- [V] El presupuesto de plegado (`PART_BYTES=4`, `EXIT_BYTES=2` contra `translation.methodBytes`=4000) cuenta solo los bloques de llamada, no el cuerpo de las tareas: en 9F25 = size(cabeza) + 4*121 + 2*311 (~1400 [I]), pasa de lejos; el cuerpo plegado en etiquetas sería ~4,8 KB Z80 (ver abajo), por encima de 4000.

## 2. Sir Fred, familia de 9F25

| dato | valor |
|---|---|
| tareas (partes de 9F25) / salidas totales | 121 / 311 |
| bytes Z80 de cabeza + tareas (`tail` de 8206) | 4825 [V]; tareas ~4,5 KB por extensión entrada..última salida [I, cota baja]; cabeza ~300 [I] |
| tareas <=64 bytes / <=256 bytes (extensión) | 102 / 119 [I] |
| tareas con 1 salida / 1 destino distinto | 59 / 67 |
| tareas con 2, 3, 4+ destinos | 25, 12, 17 |
| salidas hacia 8206 (cola del bucle) | 82 desde 52 tareas; 25 tareas salen solo a 8206 |
| grado de entrada (desde otras tareas): 0 / 1 / 2 / 3 / 4+ | 2 / 75 / 32 / 4 / 8 |
| tareas de grado 1 y un solo destino | 37 |

Entradas de la familia (direcciones distintas despachadas por 9F25): **139**.

| clase | direcciones | causas (reporte) | sitios CALLER (distintos) |
|---|---|---|---|
| entrada de tarea, y destino de salida de otra tarea | 113 | casi todas 1,3,4 (103): salto "desde afuera" de la cabeza + entrada de región + parte | 112 hacia entradas de tarea tras el despacho inicial |
| entrada de tarea que no es destino de hermana | 2 (400C, 8F2A) | 3,4,5 / 4 | incluidas arriba |
| interior: aterrizaje (causa 2: RET no local / retorno de CALL tomado) | 15 | 2,4 | 24 hacia interiores (todas las clases) |
| interior: destino de salida a medio de hermana | 3 (8F2B, CC91, 951F) | 4 / 1,4 | |
| interior: solo causa 4 sin salida entrante | 6 | 4 | |

- [V] El `switch` inicial de la cabeza tiene 139 casos y 138 hacen `setNextAddress(X)` (CALLER) y pasan por la cabecera de región, que vuelve a despachar (en la fuente del 18/11: `case X: isNextPC(X); setNextAddress(X); break;`). Después hay 3 despachos de cabecera más (139, 136, 132 casos) sin setNextAddress, y 418 líneas CALLER (151 sitios distintos) del resto del código: 112 a entradas de tarea y 24 a interiores desde dentro del bucle, 15 a código fuera de la familia o externo.
- [V] Ningún par (sitio, destino) de CALLER coincide con (from,to) de una salida: los setNextAddress de salida a hermana los emite `goTo`/`callPart` con el pc de la instrucción que primero referenció la parte, no el `exit.from`. No se puede atribuir por sitio, solo por destino.
- [I] No hay entradas "llamada entre hermanas vía enter" propias: `enter` solo sirve a rutinas de afuera (13+2 sitios en la familia).

## 3. Turbo Esprit (9 ciclos, 25 tareas)

LOOP: 9586 (1 tarea), 7392 (2), F837 (1), EF87 (2, 9 salidas), E48C (1, 10 salidas todas a la cabeza), A368 (10 tareas, 28 salidas), 9B08 (3), 80CE (3), F9F0 (1). Tareas <=154 bytes salvo F02A (650 por `tail`). Direcciones de familia despachadas: 1+5+2+2+1+12+3+3+2 = 31, con 17 sitios CALLER a interior/entrada de tarea; todas con causas 1,3,4. El caso grande es A368 (10 tareas, 458 bytes de tail sumados). 128 entradas totales en TE, así que el plegado explica ~25%.

## 4. Palancas

1. **Tareas como etiquetas en la cabeza (3b)**: las 113 tareas que son destino de otra tarea y tienen grado de entrada 1-2 (107) con cuerpos pequeños (<=64 bytes la mayoría): salto `goto` directo, sin método ni switch de salida; quita sus entradas y los 138 setNextAddress del switch inicial, salvo las que sigan siendo entradas de afuera. Límite: 4,8 KB Z80 en un método (> methodBytes 4000, y el cuerpo de 9F25 ya ronda 22K de bytecode [V comentario en Decompiler]; riesgo cojen >32K y Fernflower [I]). Parcial: plegar solo tareas de grado 1 con destino único (37) o las 25 que solo salen a 8206.
2. **Que el despacho inicial no pase dos veces**: hoy 138 de 139 casos setNextAddress + cabecera + nuevo switch; si `goTo(-1, ...)` saltara directo al `callPart`/etiqueta de la tarea (el "header" solo importa cuando se entra desde afuera del bucle), desaparecen 138 setNextAddress sin tocar el plegado [I, falta comprobar que Fernflower acepte esa entrada: la nota de Fase 4 dice que sin pasar por la cabecera lo rechazaba].
3. **Devolver el índice de salida y despachar sobre local**: ya es así (`switchOn(outcome)`), no hay mejora ahí; el `setNextAddress` viene de `carry != at` (destinos interiores y cabeceras de región). Los 15 aterrizajes (causa 2) y 6 interiores no se quitan con esto: necesitan C (retornos no locales).

Pendiente [I]: tamaño Z80 exacto por tarea (los reportes no lo dan; haría falta un volcado de `Routine.size` en el pliegue) y un volcado de `from` en `CALLER` para atribuir cada setNextAddress a su camino.
