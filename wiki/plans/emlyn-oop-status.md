# Estado: Emlyn en objetos

- **Current Phase**: Implementación (Dodo sigue solo con Opus)
- **Plan Phases**: 2 de 5 hechas en parte
- **Last Action**: paso 5 extendido: recarga tras el LDIR y CAMERA_LEAD en campo (527328e); la tabla de entidades se escribe solo por Entity, de 105 a 5 PCs (ecafb03); posición, altura y velocidad de jugadores y pelota en campos (2e2bcb1); neto −90; pasan las tres pruebas
- **Next Action**: decidir con Fernando: más columnas en campos (dirección, acción; STATE y FROZEN piden pasar los bucles $C45E y $C46B por Entity) o sacar el write-through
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
| 5 | Objetos dueños de su estado (se decide al llegar) | 🔄 Cámara, pelota y jugadores en campos (posición, altura, velocidad) |
