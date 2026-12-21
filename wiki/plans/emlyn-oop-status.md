# Estado: Emlyn en objetos

- **Current Phase**: Implementación (Dodo sigue solo con Opus)
- **Plan Phases**: 2 de 5 hechas en parte
- **Last Action**: paso 4b (a21a9cf): el byte crudo fuera de los tipos pasó de 25 usos a 0; pasa las tres pruebas
- **Next Action**: arreglar dos diferencias de la prueba aleatoria (semilla 31): falta una marca en el arquero $BC8D (vino del paso 4) y una diferencia de memoria en prepareMatch ($7F04, anterior al paso 3); después, paso 5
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
| 5 | Objetos dueños de su estado (se decide al llegar) | ⬜ Pendiente |
