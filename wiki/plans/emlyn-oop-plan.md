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

## Entidades por referencia y no por índice (fase 8b)
Pedido por Fernando el 2026-12-24, con el dueño de la pelota como ejemplo y para todos los casos
iguales. Va después de cerrar las celdas (toca los mismos archivos) y antes de la fase 9.

**Regla.** La celda sigue siendo la única fuente: no hay campo con la referencia. El dueño de la
celda la traduce a un objeto en un solo lugar (`null` = ninguna), y los demás reciben, comparan
(`==`) y pasan objetos. Cada lectura del Z80 sigue siendo una lectura: no se guarda la referencia
para usarla después, porque la física corre en la interrupción (`matchInterruptHandler`) y puede
soltar la pelota entre dos lecturas.

**Por qué `==` alcanza.** `Emlyn.players` crea los siete `Player` una sola vez y `Emlyn.player(base)`
devuelve siempre esos para los lugares 0 a 6. Fuera de la tabla crea una vista nueva, que nunca sería
`==`: por eso ninguna puede llegar a una comparación. El lugar 7 es la pelota y hoy `player(ENTITIES + 7)`
devuelve una de esas vistas (`Ball.java`, el bucle del que patea): la traducción general tiene que devolver `game.ball`.

1. **El dueño de la pelota.** `Ball.holder()` traduce `BALL_OWNER`; `isHeldBy`, `isLoose` y los usos
   internos (`possession`, `spin`, `carriedBy(Player)`) salen de la misma traducción. `isHeldBy` lee con
   `value` (en `$D355` y `$D390` el acceso es por puntero) y `holder()` con `get`. `null` junta las tres
   marcas (`0xFF` suelta, `0xC0` recién pateada, `0x81` falta); quien las escribe sigue usando la marca.
   | uso de `ball.owner()` | qué hacer |
   |---|---|
   | `Chaser.play` | `holder() == ` el de turno, leyendo primero el dueño, como el Z80 |
   | `Player.contestBall` | comparar con el jugador de `SCRATCH_ENTITY`, sin sacar esa lectura |
   | `Ai.chooseChaser` | `holder()`, y seguir con esa referencia en vez de `game.iy()` |
   | `Ai.ownerChases` | con el paso 3: relee la celda y, si la interrupción soltó la pelota, copia `0xFF`; `holder().index()` ahí sería un `NullPointerException` |
   | `Player.challengeOwner` | con el paso 2: calcula IY con el valor crudo (suelta da `0xFF & 7` = 7) antes de preguntar si está suelta |
2. **De número a entidad, una sola vez.** Las 18 llamadas a `entityIndexToIX`/`entityIndexToIY` de las
   clases convertidas (`Ai` 7, `Restart` 4, `Keeper` 3, `Ball`, `Chaser`, `Match`, `Player`) repiten
   `code.at`, `game.A(i)`, `code.call`. Un método que cobra la llamada, deja IX o IY y devuelve la
   entidad, con el 7 = `game.ball`. Es lo que más líneas saca.
3. **Las otras celdas con un índice.**
   | celda | significado | queda |
   |---|---|---|
   | `CHOSEN_ENTITY` | elegida por la última búsqueda; `0xFF` ninguna, y 7 ninguna en `mostAdvancedFreeTeammate` | las búsquedas devuelven la entidad o `null`; `(chosen + 1) == b` pasa a `==` |
   | `POSSESSION_LEADER` | el que lleva el juego del equipo | `ai.leader()` |
   | `PASS_TARGET` | destinatario del pase, bit 7 = hay | `passTarget()`, `null` si no hay |
   | `ROUND_ROBIN_ENTITY` | el de turno | `match.inTurn(at)`, que ya existe, en vez de `entityInTurn()` (`Keeper`, `Restart`, `Chaser`) |
   | `MARKED_ENTITY_OPERAND` | el marcado | `marked()` |
   | `SCRATCH_ENTITY` | contador de recorridos y resultado de `findRole` | `findRole` devuelve el jugador; como contador queda número |
4. **No se tocan.** `LAST_TOUCH_IDENTITY` y `LAST_KICKER_IDENTITY` guardan la identidad del jugador del
   plantel, no su lugar en la tabla (ya son `Identity`); `DRAW_ORDER` es del dibujo; `RECEIVER_SLOT` es un
   puesto en la cancha. Los usos que quedan en `Emlyn.java` pasan con cada rutina en la fase 9. IX e IY
   se siguen escribiendo: el lockstep los compara.

**Hecho (2026-12-24).** Pasos 1 y 2: +8 y -19 líneas.
- `Ball.holder()` (02911ce) en `isHeldBy`, `isLoose`, `possession`, `spin`, `Chaser.play`, `Player.contestBall` y
  `Ai.chooseChaser`. `owner()` queda para los dos que copian el valor crudo (`ownerChases`, `challengeOwner`).
- `Emlyn.asIX` / `asIY` (28ebbc6): las 18 llamadas; el lugar 7 devuelve `game.ball`. Donde el Z80 sigue con IX o
  IY después de convertir (`spin`, `chooseChaser`) se usa la entidad que devuelve la conversión y no `holder()`:
  con un dueño de 8 o más (inventado) el `AND 7` da otra entidad.
- La aleatoria corta ya no da igual a `roles/short.base`: en `-Dtask`, 4 de 1.000 difieren. Las 4 son el lugar -1
  de arriba: el cambio de estado deja `SCRATCH_ENTITY` en `0xFF` (como queda al terminar un recorrido) con la
  pelota suelta; el Z80 los ve iguales y saltea, `contestBall` no. La base nueva es `referencias/b.short`.
  En la aleatoria completa (`referencias/full.log`) son 106 y 121 de 20.000 en `-Dtask` (semillas 13 y 31) y
  los otros 24 modos dan igual que `v-g4.log`; una copia que corta en ese estado (`referencias/tag`) marca
  exactamente esas 106 y 121 corridas.
- **Paso 3, no se hizo: no rinde.** Esas celdas son números que el Z80 copia crudos entre sí, con estados que
  no son una entidad: `ownerChases` copia `BALL_OWNER` a `CHOSEN_ENTITY` aunque la interrupción la haya soltado
  (`0xFF`), `assignRoles` copia eso a `POSSESSION_LEADER` al volver, y quien lo usa hace `AND 7` y llega a la pelota;
  `PASS_TARGET` es `SCRATCH_ENTITY | 0x80` y se usa como `& 7`; `mostAdvancedFreeTeammate` usa el 7 como
  "ninguna". Un accesor que entregue `Player` tendría que inventar qué es cada uno de esos casos o quedaría
  salteado por la mitad de los usos, y suma líneas. `ROUND_ROBIN_ENTITY` ya sale como jugador por `match.inTurn`;
  `entityInTurn()` queda donde hace falta el número (la cuenta del período y las dos conversiones a IY).

Un commit por celda, con las cuatro grabaciones, un mutante detectado y la aleatoria corta. Si uno
suma líneas netas, se reporta antes de commitear.

**Estado de la comprobación.** Leyendo el código, todo lo que llega a `isHeldBy` es uno de los siete:
`keepOrder` (recorrido 6 a 0 de la física), `possess` y `recordTouch` (IX 6 a 0 de `contestBall`, o el dueño),
`ownsBall` (los pares de los choques), `chooseChaser` (IX 6 a 0), `match.inTurn` y el que saca
(`ROUND_ROBIN_ENTITY`, que de la 0 vuelve a la 6). En ejecución: copia instrumentada que corta si no
se cumple, en `nightly/runs/emlyn-oop/poseedor/`, con las cuatro grabaciones y la aleatoria corta;
las cuatro grabaciones pasan.

**Los 2 casos de la aleatoria corta son imposibles en el juego** (`$AE7B` con `SCRATCH_ENTITY` distinto del
jugador; `$C12D`, lugar -19). La "interrupción" de `OopFuzz` no es la rutina del juego: cambia todo
`$9240-$939D` por otro estado al azar, y `SCRATCH_ENTITY` (`$9274`) está ahí.
- **Quién la escribe:** 11 instrucciones (todas las apariciones de `74 92` en la imagen), todas del bucle
  principal: `$AD54` y `$AE0E` (jugadores que entran a la pantalla), `$AE74`/`$AFF0` (`contestBall`),
  `$B0EE`/`$B11A` (órdenes), `$BBD0` (atajada), `$BF38`/`$BF78` (choques), `$D04B` (`findRole`), `$D17B` (festejo).
- **La interrupción no:** siguiendo todos los caminos desde `$963E` (2.416 instrucciones en `$954F-$A971`, más
  `$BADC` y `$D225`, y los seis destinos del `JP (HL)` de sonido de `$9571`) no hay ninguna referencia a
  `$9274`. Sus escrituras por puntero van a la pantalla o a bases fijas (`$957F`, `$925E`, `$925F`, `$92DB`,
  `$928C`, `$9AFB`, `$9BDA`) y las indexadas por IX o IY no bajan de `$92DB`. Repone los registros: IX no cambia.
- **Dentro del recorrido tampoco:** lo alcanzable desde `$AE63` solo la toca en `$AE74`, `$AE7F`, `$AFEC` y
  `$AFF0`; desde `$BF2B`, en `$BF38`, `$BF3B` y `$BF78`. Mientras se compara vale 6 a 0 (5 a 0 en los choques).
- **Medido** (copia en `poseedor/isr`, las cinco grabaciones): 35.466 interrupciones, 306 dentro de uno de
  los dos recorridos, 0 escriben la celda.
- **Por referencia contra por byte:** solo difieren con una entidad de afuera cuyo lugar tiene el byte bajo
  de una marca: -1 (`0xFF`, suelta), -64 (`0xC0`) y -127 (`0x81`). Ahí el Z80 dice que la tiene y
  `holder() == entity` dice que no. Con otro lugar de afuera (el -19) dan lo mismo, salvo que `BALL_OWNER`
  valga justo ese byte, y los que la escriben ponen uno de los siete lugares o una marca.
- **Qué hace `isHeldBy`:** `holder() == entity` y nada más. No lleva un camino aparte para entidades de
  afuera ni lanza con ellas (una vista de afuera nunca es `==`). Si la aleatoria marca ahí una diferencia con
  un lugar fuera de 0 a 6, es este estado inventado: se anota, no se corrige.

## Fases 10 y 11: ordenar el modelo y convertir las tareas (propuestas, 2026-12-25)

Diseño, orden de los commits, pruebas y decisiones en `emlyn-comprension/oop-modelo-y-tareas.md`. Empiezan cuando
terminan el esqueleto del bucle y las tandas 5 a 8.

- **Fase 10** (commits A a D): el menú sale de `Match`; `Ball.Out`; `Roster` con el recorrido de los siete lugares;
  `Match.Mode` y `Role.takesRestart`. Unas 30 líneas menos: es para que la fase 11 no reparta números crudos.
- **Fase 11** (commits 1 a 11): los cuerpos de las tareas, 1.374 instrucciones en unas 6.040 líneas. Neto estimado -4.500.
