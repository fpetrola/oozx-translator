# Estado: Emlyn en objetos

- **Current Phase**: Pausado por Fernando (2026-12-21); se retoma otro día
- **Plan Phases**: 2 de 5 hechas en parte
- **Last Action**: marcador y reloj en Match (3563dbd); estado del partido y pelota afuera en campos, con un solo registro de celdas (c11946e); pasan las tres pruebas
- **Next Action**: al retomar, Fernando elige: (1) sacar el write-through de lo que ya tiene campo (el lockstep compara la memoria armada desde los campos); (2) las celdas sueltas del árbitro y el saque (KICKER_LOCKOUT, OUT_RECHECK_COUNTDOWN, POSITION_B); (3) cerrar el paso 5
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
| 5 | Objetos dueños de su estado (se decide al llegar) | 🔄 Cámara, tabla de entidades, marcador, reloj y estado del partido en campos |

## Para retomar (2026-12-21)
- Último código: c11946e; catálogo emlyn-oop-keeper: 7eeaf70. Detalle del paso 5 en `wiki/plans/emlyn-comprension/oop-estado.md` (secciones 1 a 6).
- Con campo: cámara (X, destino, anticipación); las 29 columnas de la tabla de entidades (`Cells`, un solo registro `Emlyn.cells`); marcador y reloj en `Match`; `MATCH_STATE`, `TIMER_START`, `BALL_OWNER`, `BALL_OUT*`. Sin campo a propósito: textos del marcador y del reloj, `PLAYER_GOALS`.
- Escritores de afuera: solo el LDIR de `$9469`, cubierto por `memoryLoaded()`. Se midieron con la grabación, el fuzz y grep; un escritor que no corre en ninguno de los dos podría faltar.
- El fuzz no ejercita el marcador ni el reloj: para esas celdas la prueba es solo el lockstep.
- Herramientas (fuera del repo): `nightly/emlyn-tools/OopFuzz.java` (con la recarga `memoryLoaded`), `oop-vtanda.sh`; en el scratchpad de la sesión `fuzz6.sh`, `batch6.sh`, `instr.sh`, `instr2.sh`, `instr3.sh` (pueden perderse; están descriptos en oop-estado.md).
- Estados imposibles conocidos del fuzz: `$D735` con `-Dslot=6` semilla 41; prepareMatch con el puntero del alfabeto (`$6320` en `-Drandom`).
- Investigación de zonas pausada: `wiki/workshop/comprension-programatica.idea.md` (conclusión: lift + no cortar el rango de una instrucción, y resolver los accesos indexados a su entidad).
