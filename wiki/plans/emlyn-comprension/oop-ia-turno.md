# Experimento: el turno de la IA de Emlyn a objetos

Fecha: 2026-12-19. (Desde la tercera pasada, al final, lo que aquí figura como `Match.decides`, `Match.mark`, `Match.markTarget` y el reparto vive en la clase `Ai`.) Sigue a `oop-ia.md`, `oop-choque.md` y `oop-camara-sonido.md` con la misma técnica, sobre la misma copia (`translator/src/annotated-oop`). No hay nada commiteado. Lo hizo Opus, en dos pasadas: la primera solo evaluó (sin código); la segunda hizo los pasos 1 y 2 del plan.

## Resultado

| Pedido | Estado |
|---|---|
| Paso 1: `IA.Nivel` + `IA.Turno` chico (`$C6F2-$C75F`) | Hecho: `Match.decides()` devuelve su salida (`$C760`, `$C6AC`, `$C83B`) |
| Paso 2: `IA.Marca` (`$C794`) | Hecho en dos partes: `Match.mark(marcado)` (`$C794-$C7B3`, `$C7BE-$C7C5`, 4 salidas) y `Match.markTarget()` (`$C7EE-$C82A`, 1 salida). Queda en el juego `$C7B4-$C7BD` y `$C7C6-$C7ED` (abajo por qué) |
| `oop-vtanda.sh` con los rangos anteriores y los nuevos | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 (las tres corridas: paso 1, cola de la marca, marca entera) |
| Registros sueltos distintos | 3.886 cuadros (antes 2.755); explicados abajo |
| Fuzz (`OopFuzz -Dtask -Dslot=6`, nuevo) | 300.000 corridas, 0 diferencias; cubre las 98 instrucciones de los cuatro rangos (ya con 20.000) |
| Mutantes | 10 de 10 detectados (uno con 1 sola diferencia) |
| `live.py` | ninguna salida nueva con un registro vivo que el Java deje distinto; HL vivo en `$C760`/`$C7CE`, y queda exacto |

## La convención "el método devuelve su salida"

`Z80Code.jump(dir, destino)` cobra el salto y deja el cursor en el destino; el método devuelve el destino y el pegamento de `matchMainLoop` lo traduce a la etiqueta que ya existía. No hubo que tocar `Z80Code`. En `Match` se agregó un ayudante de dos líneas, `jump(dir, destino)`, que hace `code.jump` y devuelve el destino.

Paso 1, donde estaban `testComputerEntityRole()` y `switch($93CB_34(...))` con sus cinco casos:

```java
int decision = match.decides();
if(decision == 0xC760) { break label1673; }               // decide: $C760, el despacho por estado
if(decision == 0xC83B) { entry = 8; break label1843; }   // marca o apoyo fuera de su zona: vuelve a la formacion
// $C6AC: sigue de largo a skipToNextTurnEntity()
```

Paso 2, en el `default:` de `switch(entry4)` donde estaba `switch($93CB_50(...))`:

```java
if(shared[2] != 0) { shared[2] = 0; break; }              // la reanudacion que ya tenia $93CB_50
int marking = match.mark(A());                            // A = el marcado: de $C792 (AND 7F) o de $CD15 (POSSESSION_LEADER)
if(marking == 0xC7B4) { break label1205; }                // standStill, que sigue en el juego
if(marking == 0xB42A) { break label1853; }
if(marking == 0xC83B) { break label1202; }                // returnToFormation
chooseMarkerBehaviourByMatchState(); switch($93CB_22(...)) { ... sin cambios ... }   // $C7CE
```

y donde estaba `switch($93CB_48(...))` (la etiqueta `label2091` es `$C7EE`): `match.markTarget(); break label1206;` (`label1206` es `$B4AF`, `steerFromEntityPosition`). `markTarget` tiene una sola salida, así que no devuelve nada.

Para saber qué etiqueta es qué dirección: el código que sigue al cierre de cada bloque etiquetado (`label1194` → `$C911`, `label2092` → `$C7C3`, `label2091` → `$C7EE`, `label1202` → `$C83B`, `label1205` → `$C7B4`, `label1206` → `$B4AF`), y los casos que ya existían (`case 3` de `$93CB_50` cobraba `$C7A6 JP B42A` y hacía `break label1853`).

## Por qué la marca no entró entera

- `$C7B4-$C7BD` (`standStill`): es destino de `JP NZ,$C7B4` desde el perseguidor (`$CCCA`), que sigue en el juego. Se deja como estaba y `mark` devuelve `$C7B4`.
- `$C7C6-$C7ED` (la marca en las reanudaciones): `CALL $C94C` (`keepDistanceFromRestartBall`) no vuelve a su llamador: desenrolla a `$C939`, `$C9AF` o `$C7EE` (por eso `$93CB_22` devuelve 4, 5 o 6). `Z80Code.call` exige que la rutina vuelva. Convertir ese tramo pide primero convertir `$C94C`, que es de las reanudaciones (`Arbitro`/`Reanudacion`).
- El rango se buscó cerrado como antes: en la imagen del cuadro 18614 los únicos saltos de afuera hacia `$C6F2-$C75F` son `$C687 JR NZ` (el que ya lo llamaba); hacia `$C794-$C82A`, `$CD18 JP $C794` (entra por el pegamento) y `$CCCA JP NZ,$C7B4` (queda afuera). `$5BB2 CALL $C808` es memoria de pantalla y `$C808` cae en el medio de `LD A,($9271)`.

## Lo que el código deja ver

```java
int decides() {
   estado 0 o 5 o más           -> $C760 (decide en cada turno)
   marca (bit 7)                -> índice = ROUND_ROBIN_ENTITY + 5
   apoyo 2, 3, 4                -> índice = estado
   perseguidor (1)              -> chaserDecides()
   PERIOD_INDEX_OPERAND = índice; fuera de la zona de la cámara -> $C83B
   return periodElapsed(operando releído en $C742);
}
```

- **El perseguidor** del equipo del humano (o de cualquiera con `OPTION_GAME_MODE` 1) decide siempre; en demostración (modo 3) los dos siguen el nivel. El rival copia los tres bytes de su nivel (`SKILL_TABLE + 3 · nivel`, nivel 10 en demostración o `OPTION_SKILL_LEVEL`) a `SKILL_LUCK_LIMIT` (`$D16D`), `PUSH_AHEAD_CHANCE` (`$D0C3`) y su período, y usa el índice del equipo (0 o 1) que deja `teamIndexFromFirstTeam` en A.
- **El período**: decide si `ROUND_ROBIN_LAPS - DECISION_STAMPS[i] >= DECISION_PERIODS[i]` (resta de 8 bits) y anota la vuelta. El índice de la marca y el apoyo pasa por el operando automodificado `$C743`: se escribe en `$C739` y se relee de memoria en `$C742`, después de `classifyCameraZone`.
- **La marca**: si el marcador tiene el disparo apretado o el joystick con el bit 4 (≥ `0x10`), lo suelta y termina; con práctica, el rival del primer equipo se queda parado; fuera de su zona vuelve a la formación; en reanudaciones (`MATCH_STATE` ≥ `0xC6`) hay reglas aparte; en juego, `markTarget`: se para al costado del marcado, en `MARK_OFFSETS[dirección del marcado hacia la pelota]` (`$C82B`, pares Y, X con la X con signo), o hacia el arco propio si la cámara está en la zona 0.

## El bucle principal: cómo se trató

- **El reloj en cada acceso**: `code.at` antes de cada lectura y escritura. Las relecturas: `ROUND_ROBIN_LAPS` en `$C74E` y otra vez en `$C75A`; el operando `$C743` en `$C742`; el de la marca (`MARKED_ENTITY_OPERAND`, `$C7EF`) se escribe en `$C794` y se lee en `$C7EE`; la tabla del nivel en `$C725`, `$C72A`, `$C72F`.
- **R**: no hay `LD A,R` en estos rangos; el orden de R lo da el reloj.
- **Registros**: IX exacto (`PUSH HL; POP IX` de `$C74B` con `game.push`/`game.pop`); IY exacto (`PUSH IY` / `POP IY` alrededor de `$BACE` en `$C7F0-$C7F8`). Se pasan los que leen las rutinas del juego: HL = `DECISION_PERIODS` a `$D61F`, A = el marcado a `$BACE`. Se leen los que dejan: S de `$D60A`, Z de `$ADF0` y de `$D61F`, A (el equipo) de `$D61F`. DE y HL quedan como en el original en `$C744-$C74A`: `live.py` da HL vivo en `$C760` (ver abajo).

## Registros sueltos: prueba de vida

```
python3 live.py BBBC-BD13,D244-D29C,D6E3-D95C,A174-A22A,A234-A65E,9E36-A173,AE63-B0E7,C614-C672,C6C1-C6F1,D46B-D609,BF2B-C131,C6F2-C75F,C794-C7B3,C7BE-C7C5,C7EE-C82A \
  jp=C777:C778:13 jp=9571:9572:6 jp=94DE:94EF:8 jp=954E=6E0E jp=162C=5CC0 jp=B74B:B752:6 cut=6E18 isr=963E
```

| Salida nueva | Vivos | Veredicto |
|---|---|---|
| `$C757 JP C,$C6AC`, `$C73F JP NZ,$C83B`, `$C7A6 JP $B42A`, `$C7B2` → `$C7B4`, `$C7C3 JP $C83B`, `$C828 JP $B4AF` | ninguno | muertos |
| `$C6F6`, `$C704`, `$C70D`, `$C75D` → `$C760`; `$C7C1 JR Z,$C7CE` | H, L | exactos. Camino: marca en reanudación `$C7DB CALL B2E0; CALL D67A; JP C914` → `$C916 ADD HL,DE; LD ($9266),HL`. En `$C75D` el original deja HL = `DECISION_STAMPS + índice` y el Java lo pone (**sin eso HL era distinto**: en r4 ese camino no corrió y el lockstep pasaba igual); en los otros caminos el Java no toca HL y las rutinas del juego (`$D61F` hace `INC HL`) operan sobre el HL real |
| `$C7F2 CALL $BACE` | A | exacto: el operando leído en `$C7EE` |
| `$C70A CALL $D60A`, `$C733`/`$C7AF CALL $D61F`, `$C73C`/`$C7BE CALL $ADF0`, `$C7F5 CALL $B2E0`, `$C800 CALL $D403`, `$C803 CALL $B35B` | ninguno; vuelven al Java | el Java lee solo las banderas y A que dejan |
| Salidas anteriores | iguales que antes | |

**Las 1.131 diferencias de más (3.886 contra 2.755, ninguna desaparece)**: 391 dentro de los rangos nuevos (la ISR devuelve cada registro intacto); 496 en la ISR (`$FCxx`, `$96xx`: guarda el A y el F que la reescritura deja distintos); 112 en el resto del turno (`$C6AC-$C6C0`, el despacho `$C760`, la marca en reanudaciones: el acarreo del `CP` y A hasta que se pisan); 132 en las rutinas del juego llamadas desde el Java (`$ADF0`, `$D60A`, `$BACE`, `$B35B`) con A, E, H, L que el Java no pone. Por registro: F 850, A 767, E 244, L 144, H 132, D 55. Antes de poner DE y HL en `$C745`/`$C74A` eran 4.527 (D +1.208, E +1.289): el original los deja cargados y nadie los pisa por mucho tiempo.

## Verificación

1. `oop-vtanda.sh ... BBBC-BD13,D244-D29C,D6E3-D95C,A174-A593,9E36-A173,AE63-B0E7,C614-C672,C6C1-C6F1,D46B-D609,BF2B-C131,A594-A65E,C6F2-C75F,C794-C7B3,C7BE-C7C5,C7EE-C82A`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 3886 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 1462 frames and outside in: {A: 1346, C: 302, D: 663, E: 971, H: 433, L: 446, F: 1689, B: 445}`. HEAD con los mismos rangos da 2.755 (igual que `oop-choque.md`). Con solo el paso 1: 3.766; con el paso 1 y `markTarget`: 3.872.
2. Fuzz: `OopFuzz -Dtask=m18614.bin -Dslot=6`, nuevo (`turnState`). Fuerza la tarea 6 (`$B3C4`); la interrupción simulada cambia el estado hasta 400 instrucciones después de que el PC entra en `$C6F2-$C82A`, y además de `$9240-$939D` cambia la tabla del nivel `$FAFD`, los sellos y períodos (`$FB1E-$FB35`) y los operandos `$C743`, `$D16D`, `$D0C3` y `$C7EF`. El estado lleva a la entidad en turno hasta `$C41C` (Y ≥ `0x41`, acción 0 o 13, `MATCH_STATE` con bit 7), con estado 0, 1, 2, 3, 4, 5, 12 o marca, modo y nivel al azar (también niveles > 10, que leen fuera de la tabla), sellos cerca de la vuelta actual, períodos chicos, práctica a veces.
   - 300 (semilla 1): 8 diferencias, **las mismas con las clases de HEAD**. Causa: la regla del fuzz "la interrupción no toca la entidad en turno" estaba hecha con `later[$92A7] = memory[$92A7]` (el valor inicial), y la tarea 6 cambia `$92A7` antes del intercambio (`$C6AC` pasa a la entidad anterior). El arquero (`$D8C5`) relee `$92A7` y el Java lee la dirección de su propia entidad. Arreglo en `OopFuzz`: el intercambio conserva el `$92A7` actual. Con eso, HEAD y la copia: 0 en 2.000.
   - 20.000 (semilla 2): `FUZZ 20000 runs, 0 differ`; cubre las 98 instrucciones de `$C6F2-$C75F` (51), `$C794-$C7B3` (13), `$C7BE-$C7C5` (3) y `$C7EE-$C82A` (31).
   - 300.000: 15 corridas de 20.000 (semillas 10 a 24), las 15 `FUZZ 20000 runs, 0 differ`. Una sola JVM de 300.000 (semilla 4) se fue haciendo lenta (más de 30 minutos, parada en `DefaultMiniZXIO.in` de `testBKey`, la tarea 4 por la que pasa cada corrida) y la corté; con JVM nuevas cada 20.000 tarda 37 s.
   - Regresión con las clases finales, 20.000 cada uno: tarea 1 (`-Dtask`, semilla 2), tarea 7 (`-Dslot=7`, 2), roles (`-Droles`, 2), pelota (`-Dball`, 5), jugadores (`-Dfrom=9E36`, 6), cámara (`-Dfrom=A594`, 6) y arquero (sin imagen, 3): 0 diferencias en todas.
3. Mutantes, 20.000 corridas (semilla 7):
   - **operando del nivel**: la lectura de `SKILL_TABLE + 3·nivel` adelantada una instrucción (`$C724` en vez de `$C725`): 7 diferencias.
   - **operando automodificado**: `periodElapsed` con el índice Java en vez de releer `$C743` en `$C742`: 436.
   - constante: reanudaciones desde 6 en vez de 5: 544.
   - relectura: `ROUND_ROBIN_LAPS` de `$C74E` reusado en `$C75A`: 71.
   - lectura de `CAMERA_ZONE` adelantada a antes de `PUSH IY` (`$C7F0`, era `$C7FA`): 5.
   - constante: la X de `MARK_OFFSETS` + 1: 158.
   - **registro**: sin `POP IY` en `$C7F8` (IY queda en el marcado): 154.
   - constante: el tope del joystick `0x10` → `0x11`: 382.
   - **operando automodificado**: la escritura de `MARKED_ENTITY_OPERAND` una instrucción tarde (`$C797`): **1**. Lo ve apenas: la interrupción tiene que caer justo entre `$C794` y `$C797`.
   - condición invertida: práctica: 445.
4. `live.py`: ver la sección anterior.

## Bitácora

- **Antes de la primera corrida** comparé cada dirección de `code.at`/`jump` contra `dz.py` y saqué las tablas de costos con `oop-costs.py`. Las tres V-tandas pasaron en la primera corrida.
- **Lo que encontró `live.py` y no el lockstep**: HL vivo en `$C760` (ver Registros sueltos). Se arregló antes de seguir.
- **Lo que encontró el fuzz**: nada de la conversión; una regla del propio fuzz que no servía para la tarea 6 (ver Verificación 2). Para verlo: `-Dtrace=51`, primera diferencia de PC en `$B36A` (lee `$9275`, que escribió `$D930` del arquero) y un `SWAP` impreso desde una copia del fuzz en el scratchpad: el intercambio caía en `$D763`.
- **Lo que hice distinto de lo previsto**: el plan decía que `$C794` tenía "una sola salida a la conducción"; tiene seis (`$B42A`, `$B4AF` dos veces, `$C83B`, `$C911`, `$C914`) más la entrada del perseguidor en `$C7B4` y el `CALL $C94C` que no vuelve. Se convirtió lo que es cerrado (ver "Por qué la marca no entró entera"). El rango del paso 1 empieza en `$C6F2` y no en `$C70A`: `$93CB_34` arrancaba en `$C6F6` y `testComputerEntityRole` (`$C6F2`) solo lo llamaba el pegamento.
- **Se borraron**: `testComputerEntityRole`, `markerPeriodIndex`, `testChaserSkillLimited`, `loadSkillLevel`, `loadOptionSkillLevel`, `applySkillLevel`, `testSupportBelongsToZone`, `testDecisionPeriodElapsed`, `stampDecision`, `markEntity`, `markerReleasesFire`, `testPractiseForMarker`, `testMarkerIsOpponent`, `testMarkerBelongsToZone`, `loadMarkedEntityPosition`, `aimMarkAtOwnGoal`, `placeMarkBesideAttacker`, `storeMarkTargetX` y las tajadas `$93CB_34`, `$93CB_48`, `$93CB_50`. Ninguno tenía otro llamador. javac no dejó código inalcanzable: el `default:` de `$93CB_48` (`pc(51265); A(35); continue label1240`) nunca corría (la tajada solo devolvía 2) y su copia viva está en otro lado (`pc(51265)` de la línea ~12359).
- **Corridas completas**: 3 lockstep de la copia + 1 de HEAD con los rangos nuevos (para comparar registros). Fuzz: 300 ×4 (2 con HEAD), 2.000 ×3, 20.000 ×2, 15 × 20.000, 10 mutantes, 7 de regresión.
- **Herramientas tocadas**: `OopFuzz.java` (340 → 377: `-Dslot=6`, `turnState`, el intercambio de las celdas del turno, `$92A7` conservado en el intercambio). `live.py`, `oop-vtanda.sh`, `oop-costs.py`, `dz.py` y `Lockstep.java`, sin cambios. `delm.py` se rehízo en el scratchpad (no estaba en `emlyn-tools`).

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Emlyn` | 39.158 | 38.688 | 18 métodos y 3 tajadas borrados; dos pegamentos |
| `Match` | 698 | 879 | `decides`, `chaserDecides`, `periodElapsed`, `mark`, `markTarget`, `jump` |
| `Geometry` | 114 | 118 | `bX(x)` |
| `Z80Code` | 95 | 99 | las tablas de costos de los cuatro rangos |
| Total de la copia | 40.065 | 39.784 | |

Neto: **−281 líneas** en la copia. `OopFuzz.java` creció 37.

Por qué en `Match` y no en una clase `IA`: el turno y la marca leen el partido (`ROUND_ROBIN_*`, `CAMERA_ZONE`, opciones) y la entidad en IY, como el reparto de roles que ya está en `Match`. `Match` tiene 879 líneas y la IA es la mitad; si entran el perseguidor y el poseedor conviene sacar `IA` de ahí con lo que ya tiene (reparto, turno, marca).

Se reusó: `Entity` (`state`, `joystick`, `releaseJoystick`, `get`), `Match.entityInTurn` e `iy()`, `Geometry` (`copyA`, `ownGoalAsB`, `measureDirection`, `direction`, `aX`, `aY`, `bY`), el reloj `Z80Code` entero (`enter`, `at`, `jump`, `call`) y su generador, las rutinas del juego `$D60A`, `$D61F`, `$ADF0`, `$BACE` vía `code.call`, y las herramientas `oop-vtanda.sh`, `OopFuzz` (extendido), `live.py`.

## Lo que queda

1. **La marca en reanudaciones** (`$C7C6-$C7ED`) y `standStill` (`$C7B4`): dependen de `$C94C` (desenrolla) y del perseguidor (`$CCCA`).
2. ~~**Perseguidor y poseedor**~~: hechos en la tercera pasada (al final), salvo la parte de reanudaciones del perseguidor.
3. **Apoyo** (`$C841`), y la **conducción** (`$B4B2-$B6C0`) al final.
4. **El despacho** `$C760-$C777`: es corto, pero su `JP (HL)` va a 13 rutinas; conviene cuando las rutinas sean Java.

# Tercera pasada: `Ai` fuera de `Match`, el perseguidor y el poseedor

Fecha: 2026-12-19. Lo hizo Opus, sin commitear, sobre la misma copia.

## Resultado

| Pedido | Estado |
|---|---|
| Paso 0: sacar la IA de `Match` | Hecho, movida pura: `Ai` (reparto `$C614`, turno `$C6F2`, marca `$C794`); `Match` queda con lo del partido (atajada, movimiento, disputa, choques). V-tanda igual que antes: PASS, 3.886 cuadros sueltos |
| Paso 1: perseguidor y poseedor | Hecho: `Chaser.play()` (`$CCC1-$CCE3`, `$CE1B-$CF38`, `$CF39-$CFB2`, `$CFBB-$D11A`, `$D132-$D177`, `$D29D-$D2EA`, 414 instrucciones). Queda en el juego la parte de reanudaciones del perseguidor (`$CCE4-$CDC9`) y tres rutinas con llamadores de afuera (abajo) |
| `oop-vtanda.sh` con los rangos extendidos | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 |
| Registros sueltos distintos | 4.329 cuadros (antes 3.886); explicados abajo |
| Fuzz (`OopFuzz -Dtask -Dslot=6 -Dchaser`, nuevo) | 500.000 corridas (25 JVM de 20.000), 0 diferencias; cubren las 414 instrucciones nuevas |
| Mutantes | 9 de 10 detectados |
| `live.py` | todas las salidas nuevas muertas; los registros vivos en las llamadas al juego los pone el Java |

**Por qué `Ai` y no `Match`**: `Match` es el estado del partido y las tareas que lo mueven; el reparto, el turno y la marca son las decisiones de la computadora, leen el partido pero no son el partido, y eran la mitad de `Match` (879 líneas).

**Por qué `Chaser` y no `Ai`**: es el rol de una entidad (la que está en IY, como `Keeper` es el del arquero), con su propio estado (temporizador, joystick, gambeta) y 760 líneas; `Ai` es el reparto y el turno de todas.

## La convención y el pegamento

`Z80Code.jump` ahora devuelve el destino (era `void`); con eso se borró el ayudante `jump` de `Match`/`Ai` y cada salida es `return code.jump(dir, destino)`. Se movieron a su dueño dos ayudantes que `Match` y `Ai` necesitaban los dos: el `DJNZ` (`nextB`) a `Z80Code.djnz`, y `ix()`/`iy()` a `Emlyn` (también lo usa `Ball`).

En `matchMainLoop`, donde estaba `label1454: switch($93CB_10(...))` con el poseedor (`case 3` → `$93CB_3`) y el perseguidor sin pelota (`case 4` → `$93CB_6`):

```java
int chase = new Chaser(this).play();
if(chase == 0xC7B4) { entry = 10; break label1843; }   // standStill
if(chase == 0xB42A) { break label1853; }                 // termina el turno
if(chase == 0xB4AF) { entry = 2; break label1843; }      // steerFromEntityPosition
if(chase == 0xB4B2) { entry = 3; break label1843; }      // steerTowardPositionB
if(chase == 0xB4BB) { entry = 4; break label1843; }      // testAlwaysArrivedState
switch($93CB_10(...)) { ... }                            // $CCE4: la reanudacion, como estaba
```

Qué etiqueta es qué dirección: `entry = N` recorre `switch(entry)` → `entry2` → `entry3` → `entry4` hasta un bloque etiquetado; el código que sigue al cierre de ese bloque dice la dirección (`entry` 2 → `$B4AF`, 3 → `$B4B2`, 4 → `$B4BB`, 10 → `$C7B4`, 11 → `$C911`, 14 → `$C914`, 16 → `$CD15`; `var214 = 7` → `$CD15`; `label1853` → `$B42A`). Se sacó con un script que cuenta llaves (`scratchpad/ch2/lab.py`).

`$93CB_10` quedó con la parte de reanudaciones (empieza en `chaserBehaviourInRestart`, `$CCE4`, con A = `MATCH_STATE & 0x0F` que pone `play`).

Pegamento muerto que se borró: `label1849` (`holdHeading`, `$CE28`: ahora solo se llega desde el Java); `label2080` y el `switch($93CB_31)` (`$D2A6`, el tipo de patada: solo llegaba desde `$93CB_3`; el `case 0`/`default` de `$93CB_20` que también rompía `label2080` nunca corría, porque `Keeper.holdBall` solo devuelve 2 a 5, y pasó a ser el `default` del caso 5).

## Por qué no entró entero

- **`$CCE4-$CDC9`** (el perseguidor en reanudaciones): `CALL $C94C` (`keepDistanceFromRestartBall`, `$CD12`) no vuelve a su llamador (desenrolla a `$C939`, `$C9AF` o `$CD15`), igual que en la marca; y `$CD15 JP $C794` entra a la marca por el pegamento. Pide convertir `$C94C` primero (`Arbitro`/`Reanudacion`).
- **`$CDCA`** (`pickRandomReceiverSlot`) lo llama `$C543`; **`$CDF9-$CE1A`** (`aimAtHumanTeammateOrLeader`) lo llaman `$CA22` y `$CABE`; **`$D11B`** (`directionToJoystickBits`) lo llaman `$B54E`, `$B604` y `$CE2B`; **`$CFB3`** (`addTenToKickPower`) lo llama `$CAFE`. Quedan como rutinas del juego y el Java las llama con `code.call`.
- Se buscaron las entradas de afuera como antes (imagen del cuadro 18614, cada `JP`/`JR`/`CALL`/`DJNZ` de una dirección que es instrucción en la fuente anotada): hacia los rangos nuevos solo `$CF47 JP $CE28` (adentro: el poseedor) y `$CCD5 JP Z,$CF39` (adentro). Automodificado: `$CE40 LD ($CF19),A` (adentro), `$C726 LD ($D16D),A` y `$C72B LD ($D0C3),A` (`Ai`).

## Lo que el código deja ver

```java
int play() {                               // $CCC1, ENTITY_STATE 1
   práctica y rival del primer equipo  -> $C7B4 (parado)
   con la pelota                       -> carry()
   en juego (MATCH_STATE < 0x80 o nibble 0) -> chase()
   si no                               -> $CCE4 (reanudación, en el juego)
}
```

- **Sin la pelota** (`chase`, `$CE1B`): con la patada cargando o el disparo apretado mantiene el rumbo (joystick = `DIRECTION_TO_JOYSTICK[rumbo]`). Si no, `intercept`: anota la dirección hacia la pelota en el operando `$CF19`, proyecta `POSITION_B` (la pelota) adelante según la distancia (`d + d/2`, `/8`, a la mitad con la pelota a menos de `0xC0` y a un cuarto a menos de `0x40`, tope 15; con la distancia ≥ 256 el adelanto es el byte alto, y con `d + d/2` ≥ 256 el byte bajo de la suma: el `LD E,0F` de `$CE46` no se usa) y conduce. Cerca (< `0x14`), mirando justo hacia ahí y acercándose menos de 4: barre (joystick `0x11`) si la pelota viene baja, sin dueño rival, con poco toque, no de frente ni en su misma dirección y él y la pelota rápidos; volea si viene a media altura cruzando hacia su lado; si viene alta, salta cuando `BALL_DIRECTION` es la opuesta a la dirección hacia ella, a menos de `0x2F` de su rumbo y a menos de `0x28`.
- **Con la pelota** (`carry`, `$CF39`): disparo apretado → mantiene; gambeta o giro rápido en curso → los termina. Parado según la zona de la cámara: en la propia (0) despeja (`COMPUTER_KICK_POWER` `0x18`) si mira arriba y va a `0x30` o más, si no corre al arco; en el área rival (4) remata con la fuerza de `aimKickAtPositionB` + 10; en el resto pasa a `PASS_TARGET` (bit 7) o busca: el apoyo adelantado (estado 2) del mismo equipo, adelante, con suerte, 1 de cada 2 (bit 0 de R) y sin rival en el camino; si no, el rival más cercano de frente (cerca en X `0x16` e Y `0x0E`): con él, gambetea a 90° al azar si está dentro de `SIDESTEP_RANGE` o pasa a los apoyos 2, 3, 4 en orden; sin él, mirando al arco rival, con `PUSH_AHEAD_CHANCE` (`$D0C3`) y rápido, la empuja (fuerza 1); si no, corre al arco.
- **La suerte** (`luck`, `$D164`): `R·2` (rotado) tiene que ser al menos la velocidad propia y, por debajo de `0x80`, al menos `SKILL_LUCK_LIMIT` (`$D16D`).
- **La patada** (`kickType`, `$D2A0`): tipo 1 con la pelota en el aire, si no `R & 3` (3 → 2); la fuerza que supera al nivel − 1 (10 en demostración) se carga apretando el disparo `(exceso + 2) / 3` ciclos; si no supera, patea ya con la fuerza pedida.

## El bucle principal: cómo se trató

- **Reloj**: `code.at` antes de cada lectura y escritura; las relecturas en su instrucción: `WORK_DIRECTION` en `$CE98`, `$CECA`, `$CED7`, `$CEEC`; `SCRATCH_VALUE` escrito en `$CE91` y releído en `$CEA2`; `$9277` escrito en `$CE84` y releído en `$CED0`; el operando `$CF19` escrito en `$CE40` y leído en `$CF18`; `SKILL_LUCK_LIMIT` en `$D16C`; `PUSH_AHEAD_CHANCE` en `$D0C2`; `COMPUTER_KICK_POWER` en `$D2C3` y otra vez en `$D2E2`; el lazo de `$D2CF` con un `code.jump` por vuelta.
- **R**: `game.R()` después de `code.at` del `LD A,R` (`$D02A`, `$D0BF`, `$D103`, `$D164`, `$D2A8`).
- **Subrutinas convertidas** con `code.call(dir, cuerpo)` y su `RET` cobrado: `$D03F` (`findRole`, deja IX, B y `SCRATCH_ENTITY` como el original; devuelve el signo) y `$D164` (`luck`, devuelve el acarreo).
- **Registros**: IX exacto en cada instrucción que lo cambia (`$CE74`, `$D041`, `$D057`, `$D068`, `$D0A0`; `$CFC4` vía `entityIndexToIX`); IY no cambia; B se pone en los lazos (`$D03F`, `$D059`, `$D05E`, `code.djnz`). Se pasan A a `$D11B`, `$BE3B`, `$BADC`, `$CB05`; A de `$CB08` pasa intacto a `$CFB3`. Se leen A y Z de `$BD9E`, Z de `$D61F` y `$D639`, el acarreo de `$B6C0`. `PUSH AF`/`POP AF` de `$D016` con `game.push(0)`/`game.pop()` (la pila no se compara).

## Registros sueltos: prueba de vida

`live.py` con los rangos de antes más `CCC1-CCE3,CE1B-CF38,CF39-CFB2,CFBB-D11A,D132-D177,D29D-D2EA` (mismos `jp=`, `cut=`, `isr=`):

| Salida nueva | Vivos | Veredicto |
|---|---|---|
| `$CCCA` → `$C7B4`; `$CE31`, `$CF15`, `$CF44`, `$CF5E`, `$D118`, `$D2E8` → `$B42A`; `$CF91` → `$B4AF`; `$CFF6` → `$B4B2`; `$CE9C`, `$CEE4` → `$B4BB` | ninguno | muertos |
| `$CCE1` → `$CCE4` | A, H, L | A exacto (lo pone `play`); HL exacto: el Java no lo toca y `$D61F` opera sobre el real (camino `$CCF6 CALL D67A; JP C914` → `$C926 LD ($9266),HL`, el mismo de la marca) |
| `CALL $D11B` (`$CE2B`, `$D10F`), `$BE3B` (`$CE78`, por `$CB05` en `$CFE7`), `$BADC` (`$CFC4`) | A | exacto: lo pone el Java |
| `CALL $CFB3` (`$CFAA`) | A | exacto: el que deja `$CB08` |
| `CALL $B6C0` | A (en `$B6E8`, tras `AND A`) | falso positivo: `AND A` deja el acarreo en 0 sea cual sea A; ya figuraba igual para `$D523` y `$D7C4` |
| el resto de las llamadas | `->rw` | vuelven al Java |

Apareció `RET to caller 66E6` (todo `UNKNOWN`): `$66E6` no es instrucción (es el medio de `$66E4 LD ($66D4),DE`; los bytes `D4 66 D1` se leen como `CALL NC,$D166`). Desapareció `RET to caller CF90` por lo mismo.

**Los 443 cuadros de más (4.329 contra 3.886)**: 123 dentro de los rangos nuevos; afuera, por registro, E +222, F +194, A +130, D +76, H +22, L +21 (B y C bajan 2 y 3). E y D son los que el original carga y el Java no (`LD E,A` del dueño en `$CCD0`, `LD E,0F` en `$CE46`, `LD D,A` en `$CE51`, `D`/`E` de la tabla en `$D0EF`, la cuenta en D de `$D2CB`); `live.py` los da muertos en todas las salidas.

## Verificación

1. `oop-vtanda.sh ... <rangos de la pasada anterior>,CCC1-CCE3,CE1B-CF38,CF39-CFB2,CFBB-D11A,D132-D177,D29D-D2EA`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 4329 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 1585 frames and outside in: {A: 1476, C: 299, D: 739, E: 1193, H: 455, L: 467, F: 1883, B: 443}`. Después del paso 0 solo: igual que HEAD (3.886, 1.462 adentro).
2. Fuzz: `OopFuzz -Dtask=m18614.bin -Dslot=6 -Dchaser=true` (nuevo): la entidad en turno es casi siempre el perseguidor, la mitad de las veces dueña de la pelota, con temporizador, joystick, giro, gambeta, acción, velocidad y rumbo al azar, `PASS_TARGET`, `$9275-$9277`, la pelota cerca (y a veces alta), y hasta 4 entidades pegadas a él (para el rival de frente y la gambeta). La interrupción simulada cae hasta 1.500 instrucciones después de que el PC entra en `$CCC1-$D2EA` y cambia también `$CF19`. Nuevo `-DswapAt=dir,dir…` (o `@archivo`): la interrupción cae justo cuando el PC llega a una de esas direcciones; es lo que hace visible una lectura adelantada una instrucción.
   - 15 corridas de 20.000 (semillas 10 a 24): las 15 `0 differ`; juntas cubren 412 de 414 (faltan `$D159`/`$D15C`: el tercer apoyo con el camino del primero y el segundo tapado).
   - Con la versión final del fuzz (`$9275-$9277` al azar): 5 corridas de 20.000 con `-DswapAt=@allpcs.txt` (las 414 direcciones de los rangos; semillas 40 a 44) y 5 con la interrupción por cuenta (50 a 54): las 10 `0 differ`. Con las 15 anteriores cubren las **414 de 414** instrucciones.
   - Regresión con las clases finales, 20.000 cada uno: tarea 1, tarea 7, roles, pelota, jugadores (`-Dfrom=9E36`), cámara (`-Dfrom=A594`), arquero (sin imagen) y la tarea 6 sin `-Dchaser`: 0 diferencias en todas.
3. Mutantes, 20.000 corridas (semilla 7 salvo donde dice):
   - **operando automodificado** `$CF19` leído antes de `$CF18`: 0 con la interrupción por cuenta; **2** con `-DswapAt=CF18`.
   - **operando** `$D16D` leído antes de `$D16C`: 0 / **7** con `-DswapAt=D16C`.
   - **operando** `$D0C3` leído antes de `$D0C2`: 0 / **5** con `-DswapAt=D0C2`.
   - **R** leído antes de `$D164`: 1.
   - **registro**: sin `A = target & 7` antes de `$BADC`: 76.
   - constante: despeje con fuerza `0x19`: 11.
   - constante: `type != 3` → `!= 2`: 12.
   - borde: `closer >= 4` → `> 4`: 0 (semilla 7), 1 con `-DswapAt=CEA2`, 1 con la semilla 12.
   - tabla: la Y de `SIDESTEP_RANGE` leída de la X: 0 con las semillas 7, 12, 14, 15; 1 con la 13 (la única de esas que llega a `$D100`).
   - **relectura** `WORK_DIRECTION` en `$CED7` adelantada: 0, también con `-DswapAt=CED7`. No es visible: la condición es `(rumbo ^ BALL_DIRECTION) == 0x40` y el valor nuevo cambia el resultado solo en 2 de 256 casos.
4. `live.py`: ver la sección anterior.

## Bitácora

- **Paso 0** primero, solo: movida con un script (los métodos de `Match` desde `decides` hasta el final, salvo `ix`/`iy`/`nextB`), V-tanda PASS idéntica a HEAD. Después `Z80Code.jump` con valor de retorno.
- **Antes de escribir** listé cada instrucción de los rangos con su dirección (`dz.py` + las direcciones de `pc()` de la fuente anotada, porque las tablas del medio confunden al desensamblador lineal) y busqué entradas de afuera y escrituras en los operandos. Las tablas de costos con `oop-costs.py`.
- **La V-tanda pasó en la primera corrida** (salvo un `unreachable statement` de javac por el `label1849` que quedó sin `break`). En la relectura antes de correr encontré dos lecturas en la instrucción equivocada (`DEC IX` de `$D057` sin su `code.at`; `deltaXLow` leído en `$D0F9` en vez de `$D0F6`).
- **El fuzz con la interrupción por cuenta no ve las lecturas adelantadas** de esta parte (el camino es largo y la ventana de una instrucción casi nunca toca): de ahí `-DswapAt`. Con todas las direcciones de los rangos (`-DswapAt=@allpcs.txt`) la conversión da 0 diferencias.
- **Se borraron** de `Emlyn` 87 métodos (los del perseguidor y el poseedor, de `testChaserPractiseOpponent` a `storeComputerKickPower`, más `randomPushAhead`, `sidestep`, `testSkillLuck`) y las tajadas `$93CB_3`, `$93CB_6`, `$93CB_31`, con un script que borra hasta el punto fijo los métodos sin referencias cuyo código cae entero en los rangos.
- **Herramientas tocadas**: `OopFuzz.java` (`-Dchaser`, `chaserState`, `-DswapAt`, `$CF19` en las celdas del turno). `live.py`, `oop-vtanda.sh`, `oop-costs.py`, `dz.py`, sin cambios. Nuevos en el scratchpad: `lab.py` (etiqueta → dirección), `dead.py` (métodos muertos), `xref.py`, `lst.py`.

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Emlyn` | 38.688 | 36.476 | 87 métodos y 3 tajadas borrados; el pegamento; `ix()`/`iy()` |
| `Match` | 879 | 243 | la IA pasó a `Ai` |
| `Ai` | — | 627 | reparto, turno y marca (movidos) |
| `Chaser` | — | 760 | nuevo |
| `Z80Code` | 99 | 114 | `djnz`, `jump` devuelve el destino, las tablas de los seis rangos |
| `Ball` | 910 | 910 | usa `game.ix()` |
| Total de la copia | 43.271 | 41.825 | |

Neto: **−1.446 líneas** en la copia (el paso 0 solo, +14: la cabecera de `Ai` y `djnz`/`ix`/`iy` en su dueño). `OopFuzz.java` creció lo de `-Dchaser` y `-DswapAt`.

Se reusó: `Entity` (`direction`, `speed`, `joystick`, `actionTimer`, `identity`, `state`, `get`/`set`, `releaseJoystick`, `asIX`), `Geometry` entero (`copyA`, `copyB`, `measureDirection`, `measureDistance`, `measureDeltas`, `attackedGoalAsB`, `workDirection`, `aX`, `aY`, `bX`, `deltaX*`, `deltaY`, `distance*`), `Match.state`/`entityInTurn`, el reloj `Z80Code` (`enter`, `at`, `jump`, `exit`, `call` en sus dos formas, `djnz`), las rutinas del juego vía `code.call`, y las herramientas `oop-vtanda.sh`, `OopFuzz` (extendido), `live.py`, `oop-costs.py`.

## Lo que queda

1. **El perseguidor en reanudaciones** (`$CCE4-$CDC9`) junto con la marca en reanudaciones (`$C7C6-$C7ED`) y `standStill` (`$C7B4`): todos dependen de `$C94C`, que desenrolla.
2. **Apoyo** (`$C841`) y la **conducción** (`$B4B2-$B6C0`): son los destinos de casi todas las salidas de `Chaser`.
3. **El despacho** `$C760-$C777`.
