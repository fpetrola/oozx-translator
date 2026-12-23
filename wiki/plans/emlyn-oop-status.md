# Estado: Emlyn en objetos

- **Current Phase**: Implementación, retomado el 2026-12-23
- **Plan Phases**: 5 de 9
- **Last Action**: marcador y reloj en Match (3563dbd); estado del partido y pelota afuera en campos, con un solo registro de celdas (c11946e); pasan las tres pruebas
- **Next Action**: terminar las celdas sueltas (Opus) y los dos diseños de Fable; después, los pasos 1 a 5 de `emlyn-comprension/oop-modelo-destino.md`, aprobado por Fernando el 2026-12-23 (la escritura a memoria se mantiene; dibujo, sprites, sonido y texto y teclado de menús no se convierten)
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
| 6 | Objetos de verdad: salidas por llamada directa, jugadores persistentes, una clase por entidad, tabla de roles, tipos que faltan (pasos 1 a 5 del modelo destino) | ⬜ Pendiente; Fable diseña el corte de roles |
| 7 | Reloj: medir si el acceso lo mueve solo, y lockstep de escrituras (pasos 6 y 7) | 🔄 Fable mide y diseña |
| 8 | Cerrar las celdas detrás de sus dueños y sacar marcas del reloj (pasos 8 y 9) | ⬜ Pendiente |
| 9 | Convertir las rutinas que las clases llaman y el bucle principal (pasos 10 y 11) | ⬜ Pendiente; Fable reparte las rutinas |

## Para retomar (2026-12-21)
- Último código: c11946e; catálogo emlyn-oop-keeper: 7eeaf70. Detalle del paso 5 en `wiki/plans/emlyn-comprension/oop-estado.md` (secciones 1 a 6).
- Con campo: cámara (X, destino, anticipación); las 29 columnas de la tabla de entidades (`Cells`, un solo registro `Emlyn.cells`); marcador y reloj en `Match`; `MATCH_STATE`, `TIMER_START`, `BALL_OWNER`, `BALL_OUT*`. Sin campo a propósito: textos del marcador y del reloj, `PLAYER_GOALS`.
- Escritores de afuera: solo el LDIR de `$9469`, cubierto por `memoryLoaded()`. Se midieron con la grabación, el fuzz y grep; un escritor que no corre en ninguno de los dos podría faltar.
- El fuzz no ejercita el marcador ni el reloj: para esas celdas la prueba es solo el lockstep.
- Herramientas (fuera del repo): `nightly/emlyn-tools/OopFuzz.java` (con la recarga `memoryLoaded`), `oop-vtanda.sh`; en el scratchpad de la sesión `fuzz6.sh`, `batch6.sh`, `instr.sh`, `instr2.sh`, `instr3.sh` (pueden perderse; están descriptos en oop-estado.md).
- Estados imposibles conocidos del fuzz: `$D735` con `-Dslot=6` semilla 41; prepareMatch con el puntero del alfabeto (`$6320` en `-Drandom`).
- Investigación de zonas pausada: `wiki/workshop/comprension-programatica.idea.md` (conclusión: lift + no cortar el rango de una instrucción, y resolver los accesos indexados a su entidad).
