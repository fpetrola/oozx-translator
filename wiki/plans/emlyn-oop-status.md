# Estado: Emlyn en objetos

- **Current Phase**: Implementación (Dodo sigue solo con Opus)
- **Plan Phases**: 2 de 5 hechas en parte
- **Last Action**: tipos Identity, Control y QuickTurn (pasa las tres pruebas)
- **Next Action**: tercera pasada del paso 3: Direction, Squad, Competition, Menu, MenuText, resto de Keeper/Restart
- Plan: `emlyn-oop-plan.md`. Detalle de cada conversión en `emlyn-comprension/oop-*.md`.

## Tabla de estado

| Fase | Objetivo | Estado |
|---|---|---|
| 0 | Arquero, pelota, jugadores, disputa, IA, choques y cámara | ✅ Commiteado |
| 1 | Dibujo de la cancha después de la cámara | ✅ Commiteado en parte (preparación, generador de diagonales, borrado y línea media); lo que usa EXX queda en el juego |
| 2 | Menús y equipos | ✅ Commiteado (d04c850); quedan en el juego inputName, barras de habilidad, lectura de teclado y texto en línea |
| 3 | Records y enums sobre los mismos bytes | 🔄 Dos pasadas commiteadas (89cd1ad, 55abf02); sigue Direction y menús/equipos |
| 4 | Sacar `code.jump` de la lógica | ⬜ Pendiente |
| 5 | Objetos dueños de su estado (se decide al llegar) | ⬜ Pendiente |
