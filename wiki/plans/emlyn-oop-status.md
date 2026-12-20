# Estado: Emlyn en objetos

- **Current Phase**: Implementación (Dodo sigue solo con Opus)
- **Plan Phases**: 2 de 5 hechas en parte
- **Last Action**: tipos de valor Joystick, Role y Match.State (pasa las tres pruebas)
- **Next Action**: segunda pasada del paso 3: Direction, identidad, ENTITY_CONTROL, ENTITY_ORDER, menús
- Plan: `emlyn-oop-plan.md`. Detalle de cada conversión en `emlyn-comprension/oop-*.md`.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Arquero, pelota, jugadores, disputa, IA, choques y cámara | ✅ Commiteado |
| 1 | Dibujo de la cancha después de la cámara | ✅ Commiteado en parte (preparación, generador de diagonales, borrado y línea media); lo que usa EXX queda en el juego |
| 2 | Menús y equipos | ✅ Commiteado (d04c850); quedan en el juego inputName, barras de habilidad, lectura de teclado y texto en línea |
| 3 | Records y enums sobre los mismos bytes | 🔄 Primera pasada commiteada (89cd1ad: Joystick, Role, Match.State); sigue Direction, identidad, control |
| 4 | Sacar `code.jump` de la lógica | ⬜ Pendiente |
| 5 | Objetos dueños de su estado (se decide al llegar) | ⬜ Pendiente |
