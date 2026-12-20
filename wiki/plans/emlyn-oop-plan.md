# Emlyn en objetos: orden de trabajo

Cada paso se verifica con las tres pruebas de siempre: `oop-vtanda.sh` (frame 71451, emuladas 0,
memoria y ciclos iguales), `OopFuzz` con mutantes y `live.py`. Se hace con Opus, de a una
abstracción, y se commitea solo lo que pasa.

## Hecho
Arquero, pelota, jugadores, disputa, roles e IA completa (turno, perseguidor, apoyo, conducción,
reanudaciones y los que sacan), choques y cámara. Detalle en los `emlyn-comprension/oop-*.md`.

## En curso
1. Dibujo de la cancha después de la cámara (`oop-pantalla.md`).

## Siguiente
2. Menús y equipos (plantel, competencia, texto de los menús). Corren fuera del partido: la
   grabación los ejecuta poco, así que pesa más la prueba aleatoria.

## Después: código más objetoso con el lockstep igual
Pedido por Fernando el 2026-12-19. El reloj solo importa en los accesos a memoria y en R; lo que
pasa entre medio es Java puro y el lockstep no lo ve.

3. **Tipos de valor.** `record`/`enum` sobre los mismos bytes (`Joystick`, `Action`, `MatchState`,
   `Direction`, roles). El `code.at` pasa a los accesores, que reciben el PC de la instrucción
   original (`entity.joystick(0x9ED0)`); los records no tocan memoria y no llevan reloj.
4. **Sacar `code.jump` de la lógica.** `Z80Code` infiere el camino cuando hay uno solo del cursor
   al siguiente `code.at`; donde dos caminos llegan con distinto costo, una sola marca
   `code.branch(addr, cond)` que cobra según el resultado y devuelve la condición.
4b. **Comportamiento en los tipos.** Pedido por Fernando el 2026-12-20: los records de valor son datos
   con nombre, pero el comportamiento sigue afuera (`.bits()` en 7 lugares, `| 0x80`, búsquedas en
   tablas). Mover a cada tipo lo que se hace con él (`joystick.direction(at)`, `joystick.asOrder()`,
   `role`, `identity`, `Match.State`), hasta que nadie fuera del tipo use su byte. Las cuentas puras se
   mueven libres; lo que lee memoria recibe el PC de la instrucción; las decisiones que leen memoria
   conservan el orden del Z80. Va después del paso 4.
5. **Objetos dueños de su estado.** Campos en Java con escritura a memoria en la misma instrucción
   mientras quede código del juego que lea esas celdas. Con todo convertido, campos anotados con su
   dirección (`@At(0x9361)`) y un lockstep que compara la proyección de los objetos sobre esas
   direcciones en vez de la memoria real. Es el paso más grande; va al final.

Pasos 3, 4 y 4b se aplican sobre todo lo ya convertido; el 5 se decide al llegar.
