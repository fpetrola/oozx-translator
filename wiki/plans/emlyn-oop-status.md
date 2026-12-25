# Estado: Emlyn en objetos

- **Current Phase**: Implementación, retomado el 2026-12-23
- **Plan Phases**: 8 de 11 (la 10 y la 11 son una propuesta, esperan el OK de Fernando)
- **Last Action**: revisión del modelo y diseño de las tareas que faltan (Fable, revisado): `emlyn-comprension/oop-modelo-y-tareas.md`. Tanda 4 de rutinas (ea95f7f) y dos de los cinco commits del bucle principal (4ca66ae, 8221ea8): -477 líneas
- **Next Action**: fase 9, dos agentes en paralelo: commits 3 a 5 del bucle principal (`oop-bucle-principal.md`, parte 1) y tandas 5 a 8. Después, con el OK de Fernando, las fases 10 y 11. Por decidir: el mando en `Player` o en una clase `Command` (hace falta recién en el commit 8a de la fase 11) y `Ball` (+46)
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
| 8 | Cerrar las celdas detrás de sus dueños y sacar marcas del reloj (pasos 8 y 9) | 🔄 Pasa las cinco grabaciones. La pantalla de resultados ya está en `Competition`. Falta decidir `Ball` (+46) |
| 8b | Entidades por referencia y no por índice: el dueño de la pelota, el elegido, el líder, el destinatario del pase | ✅ Hecho: `Ball.holder()` y una sola conversión de número a entidad; las celdas de elegido, líder y pase quedan como números |
| 9 | Convertir las rutinas que las clases llaman y el esqueleto del bucle principal (pasos 10 y 11) | 🔄 En curso: 4 de 8 tandas de rutinas y 2 de 5 commits del bucle principal |
| 10 | Ordenar el modelo: el menú sale de `Match`, la pelota maneja su salida, `Roster`, el modo de juego con nombre (4 commits) | ⬜ Espera el OK de Fernando |
| 11 | Convertir lo que hace cada tarea del partido por dentro: turno, árbitro, saque, goles, mando, plantel, reloj (unas 6.000 líneas de registros, 20 commits) | ⬜ Espera el OK de Fernando |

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

## Las cuatro grabaciones (2026-12-24)
- `nightly/emlyn-tools/other-recordings.sh <dir>`: `emlyn_r1` y `r2` desde el comienzo del partido (`$93CB`) y `r3` entera, contra el Z80 emulado al lado (PC de cada instrucción, R y memoria en cada cuadro). Correrla en cada commit junto con `oop-vtanda.sh` (`r4`). Las cuatro pasan.
- El `Emlyn` traducido del catálogo se corta en `emlyn_r2`, cuadro 2946: el tiro libre (`$CB58`, rol 11) no está traducido, porque `r3` y `r4`, las que usa el traductor, no lo ejecutan. El penal (`$D2EB`) tampoco. La copia en objetos tiene los dos; el tiro libre está probado con `r2`.
- `emlyn/emlyn1` a `emlyn3` (Spectaculator) no pasan por `$FE65`, `$5F84` ni `$94AA`: no se pudieron comparar.

## La reproducción de los RZX no era fiel (2026-12-24)
- Las grabaciones de Emlyn (SPIN 0.6) se salían de sincronía: r1 desde el cuadro 1774, r2 1666, r3 7000, r4 9138. Desde ahí el partido que se reproduce no es el que se grabó. Las comparaciones Java contra Z80 siguen valiendo como igualdad (los dos reciben lo mismo), pero no como prueba de lo que pasó en la grabación: los abandonos con T de r4 pueden no ser reales, y las evidencias de `emlyn-comprension/` que citan r4 salen de ese partido.
- Causa 1: un cuadro de 0 instrucciones corre igual una; el conteo tiene que seguir desde el fin grabado (`lastCount + frameBudget`) y no desde donde quedó.
- Causa 2: SPIN corta un cuadro al aceptar la interrupción y otro al terminar la imagen, 0 a 3 instrucciones después. Hay interrupción solo si el cuadro siguiente es corto; la reproducción la tomaba siempre que IFF1 estuviera en 1.
- Con las dos: r1, r3 y r4 enteras con 0 desincronías. Prueba y parches en `nightly/patches/rzx-spin/`. El código es de `oozx-plugins` (`RzxPlayback`, `RZXPlayerIO`); `Lockstep` y el juego usan el mismo `RZXPlayerIO` con su propia aceptación.
- r2 (desde el cuadro 2290) y `rzx/emlyn-penal.rzx` (toda) tienen tramos con la CPU acelerada unas 8 veces: el conteo de 16 bits da la vuelta y no se pueden seguir así.

### Arreglada (2026-12-24)
- `RZXPlayerIO.interruptRecorded()` decide si el cuadro terminó en una interrupción. Vale para grabaciones de SPIN con más de un tercio de cuadros de menos de 5 fetches (195 de las 514 de SPIN); el resto se reproduce como antes. Comparadas unas 90 grabaciones, viejo contra nuevo: ninguna que andaba dejó de andar.
- `rzx/emlyn-penal2.rzx` (12.451 cuadros) tiene un penal y se reproduce entera; `emlyn-penal.rzx` no sirve.
- `other-recordings.sh` corre r1, r2, r3 y penal2 (con `WITH_R4=1` también r4); `oop-vtanda.sh` usa la referencia nueva `runs/emlyn-comp/emlyn-fe65-r4.gz`. Las herramientas anteriores están en `nightly/patches/rzx-spin/before/`.
- El `emlyn` nuevo gana `$D2EB-$D393` y cinco entradas de menú, y no pierde nada: `$66AE-$66B1` es un texto en línea que la traducción vieja leía como código.
- Fernflower pierde la salida del bucle de `$9680` y quedó puesta a mano: `runs/emlyn-5rzx/lostexit.py` encuentra esos bucles.
- Pendiente: revisar en `emlyn-comprension/` y en los comentarios lo que cita cuadros de r4; r4 real tiene tiros libres.
- La versión en objetos creció 606 líneas: la pantalla de fixtures y resultados (`$65B6`, `$65BD`, `$6627`, `$6CAA`, `$6CCC`, unas 490) nunca se había ejecutado y entró en estilo de registros. Las rutinas nuevas de menú solo las prueba r4.
- Esa pantalla pasó a `Competition` (`fixturesOrResults`, `competitionAndRound`): neto -268 líneas. r4 la abre dos veces; lo demás (rondas de copa, semana que no existe, visitante, lista de fixtures) lo prueba `nightly/runs/emlyn-oop/resultados/menufuzz.sh`, con una copia de `OopFuzz` que agrega `-Dfixtures=true`: 5.000 corridas por entrada, 0 diferencias, las 122 instrucciones cubiertas. La entrada de SHOW FIXTURES (`$65A0`) sigue sin traducir.
