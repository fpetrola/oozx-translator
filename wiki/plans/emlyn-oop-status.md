# Estado: Emlyn en objetos

- **Current Phase**: Implementación, retomado el 2026-12-23
- **Plan Phases**: 8 de 9
- **Last Action**: el poseedor de la pelota como referencia y la X entera (ef2a4cb, 15dd6b8, 714882c), neto −28; `Position` espera a que el acceso mueva el reloj. Las tres pruebas y el fuzz completo iguales a la base
- **Next Action**: borrar las líneas muertas de `matchMainLoop` y recortar `Restart` (Opus); cerrar las celdas y mover el reloj con los accesos (Fable)
- Plan: `emlyn-oop-plan.md`. Detalle de cada conversión en `emlyn-comprension/oop-*.md`.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Arquero, pelota, jugadores, disputa, IA, choques y cámara | ✅ Commiteado |
| 1 | Dibujo de la cancha después de la cámara | ✅ Commiteado en parte (preparación, generador de diagonales, borrado y línea media); lo que usa EXX queda en el juego |
| 2 | Menús y equipos | ✅ Commiteado (d04c850); quedan en el juego inputName, barras de habilidad, lectura de teclado y texto en línea |
| 3 | Records y enums sobre los mismos bytes | ✅ Commiteado (89cd1ad, 55abf02, 3375b57); quedan bits de menús/torneo sin tipo |
| 4 | Sacar `code.jump` de la lógica | ✅ Commiteado (f469dca) |
| 4b | Comportamiento en los tipos (Joystick, Role, Identity, Match.State) | ✅ Commiteado (a21a9cf) |
| 5 | Objetos dueños de su estado | ✅ Commiteado: cámara, tabla de entidades y todo el estado del partido en campos; la escritura a memoria se mantiene |
| 6 | Objetos de verdad: salidas por llamada directa, jugadores persistentes, una clase por entidad, tabla de roles, tipos que faltan (pasos 1 a 5 del modelo destino) | ✅ Commiteado (41b8b2c a 714882c); `Position` queda para la fase 8 o 9 |
| 7 | Reloj: medir si el acceso lo mueve solo, y lockstep de escrituras (pasos 6 y 7) | ✅ Medido: 801 de 1.828 marcas se pueden sacar; el lockstep de escrituras funciona |
| 8 | Cerrar las celdas detrás de sus dueños y sacar marcas del reloj (pasos 8 y 9) | 🔄 Cerrando celdas; mecanismo del reloj ya escrito y probado (`nightly/emlyn-tools/reloj`) |
| 9 | Convertir las rutinas que las clases llaman y el bucle principal (pasos 10 y 11) | ⬜ Pendiente; Fable reparte las rutinas |

## Para retomar (2026-12-21)
- Último código: c11946e; catálogo emlyn-oop-keeper: 7eeaf70. Detalle del paso 5 en `wiki/plans/emlyn-comprension/oop-estado.md` (secciones 1 a 6).
- Con campo: cámara (X, destino, anticipación); las 29 columnas de la tabla de entidades (`Cells`, un solo registro `Emlyn.cells`); marcador y reloj en `Match`; `MATCH_STATE`, `TIMER_START`, `BALL_OWNER`, `BALL_OUT*`. Sin campo a propósito: textos del marcador y del reloj, `PLAYER_GOALS`.
- Escritores de afuera: solo el LDIR de `$9469`, cubierto por `memoryLoaded()`. Se midieron con la grabación, el fuzz y grep; un escritor que no corre en ninguno de los dos podría faltar.
- El fuzz no ejercita el marcador ni el reloj: para esas celdas la prueba es solo el lockstep.
- Herramientas (fuera del repo): `nightly/emlyn-tools/OopFuzz.java` (con la recarga `memoryLoaded`), `oop-vtanda.sh`; en el scratchpad de la sesión `fuzz6.sh`, `batch6.sh`, `instr.sh`, `instr2.sh`, `instr3.sh` (pueden perderse; están descriptos en oop-estado.md).
- Estados imposibles conocidos del fuzz: `$D735` con `-Dslot=6` semilla 41; prepareMatch con el puntero del alfabeto (`$6320` en `-Drandom`).
- Investigación de zonas pausada: `wiki/workshop/comprension-programatica.idea.md` (conclusión: lift + no cortar el rango de una instrucción, y resolver los accesos indexados a su entidad).

## Pendientes de la fase 6 (2026-12-24)
- Los cinco sitios de `Emlyn.java` sin probar son inalcanzables: se borran. `keeper.holdBall` y `ai.support` no tienen camino de entrada; `ai.mark`, `ai.markTarget` y `ai.place` solo se alcanzaban con el `RET` de `keepDistance` a sus tres llamadores (`$C7EE`, `$C86F`, `$CD15`), y `keepDistance` ya saca siempre su propia dirección. `nightly/emlyn-tools/Dead.java` (sigue todos los caminos de `matchMainLoop`) da 83 de sus 458 líneas con código muertas; lista en `nightly/runs/emlyn-oop/dead.txt`. Borrarlas cuando terminen los tipos, que tocan el mismo archivo.
- Las salidas por llamada directa sumaron 119 líneas (aceptadas 40 a 80): recortar `Restart` (10 a 20 estimadas) y los métodos de una línea con `int from` si el reloj deja de necesitarlos.
- C8, y la excepción de `game.iy()` en `takePosition` y `freeKick`, que ya no hace falta.
- Semillas nuevas del fuzz sobre 35a4f0e: 101, 102 y 103 completas, 0 diferencias. La 104 da una, en `-Dsupport=true`, corrida 9397, interrupción en 262: el original se descontrola (borra la pantalla y no termina en 3 M de instrucciones) y la copia corta en el despacho por rol (`$C777`, destino `$7FE6`, fuera de la tabla). No es un error: repetida con traza, los dos recorren las mismas instrucciones hasta `$C777` con el rol 13, que la tabla (0 a 12) no tiene, y saltan al mismo `$7FE6`; ahí el original ejecuta basura. Detalle en `nightly/runs/emlyn-oop/seeds/104.log`.
