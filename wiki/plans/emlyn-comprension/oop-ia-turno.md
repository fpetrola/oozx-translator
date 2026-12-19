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

# Cuarta pasada: el apoyo y la conducción

Fecha: 2026-12-19. Lo hizo Opus, sin commitear, sobre la misma copia.

## Resultado

| Pedido | Estado |
|---|---|
| Apoyo (`$C841`) | Hecho: `Ai.support(corrimiento)` (`$C843-$C860`), `Ai.place()` (`$C885-$C909`) y `Ai.unfreeze()` (`$C90A-$C90E`), 76 instrucciones. Quedan en el juego `LD A,23` de `$C841` (el pegamento del estado 2 lo sigue haciendo) y la parte de reanudaciones `$C861-$C884` (abajo) |
| Conducción (`$B4B2-$B6C0`) | Hecha entera la conducción propiamente dicha: `Driver.drive(entrada)` (`$B4AF-$B62E`, 175 instrucciones), entradas `$B4AF`, `$B4B2`, `$B4BB` y `$B521`. Quedan como rutinas del juego `$B641` (`loadFormationPosition`) y `$B69F` (`testEntityOutsideCamera`): las llaman también de afuera y vuelven; el Java llama a `$B69F` con `code.call` |
| `oop-vtanda.sh` con los rangos extendidos | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 (en la primera corrida) |
| Registros sueltos distintos | 5.852 cuadros (antes 4.329); explicados abajo |
| Fuzz (`OopFuzz -Dtask -Dslot=6 -Dsupport`, nuevo) | 400.000 corridas (20 JVM de 20.000), 0 diferencias; cada JVM de 20.000 sola cubre las 251 instrucciones nuevas |
| Mutantes | 14 de 16 detectados; los 2 que no, explicados (uno es equivalente) |
| `live.py` | todas las salidas nuevas muertas; los registros vivos en las llamadas al juego los pone el Java |

**Por qué `Driver` y no `Ai`**: la conducción es el último paso de todos los roles, también de los que no son de `Ai` (el perseguidor, el arquero, las reanudaciones, la formación); tiene etiqueta propia en la fuente anotada (`IA.Conduccion`, 42 métodos) y no decide nada: lleva a la entidad en IY hacia `POSITION_B`. En `Ai` quedaría mezclada con el reparto y el turno, y `Ai` pasaría de 900 líneas.

**Por qué el apoyo en `Ai` y no en una clase propia**: es un rol como la marca, que ya está en `Ai`, y comparte con ella el soltar el disparo (`firePressed`); son 150 líneas sin estado propio (el corrimiento va en `WORK_DIRECTION`, como en el original).

## La convención y el pegamento

Nuevo en `Emlyn`, junto a `ix()`/`iy()`: `int drive(int salida)`: si la salida es una entrada de la conducción (`$B4AF`, `$B4B2`, `$B4BB`) corre `new Driver(this).drive(salida)` y devuelve `$B42A`; si no, la devuelve igual. Con eso:

```java
int chase = drive(new Chaser(this).play());       // las tres lineas entry = 2, 3, 4 se borraron
...
default:                                          // switch(entry3): $C843, los estados 2, 3 y 4 (A = +35, 0, -35)
   if(drive(ai.support(A())) == 0xB42A) { break label1853; }
   // $C861: la reanudacion, como estaba (label1955)
```

Y en los aterrizajes del bucle principal (a donde llegaban los `break`):

| Etiqueta | Dirección | Antes | Ahora |
|---|---|---|---|
| fin de `label2090` | `$C885` (desde la reanudación del apoyo) | `testSupporterNearGoalLine(); switch($93CB_15)…` | `drive(ai.place()); break label1853;` |
| fin de `label1206` | `$B4AF` | `steerFromEntityPosition(); break label1212;` | `drive(0xB4AF); break label1853;` |
| fin de `label1950` | `$C90A` (desde `$C914`) | `releaseHumanAndSteer(); break label1212;` | `drive(ai.unfreeze()); break label1853;` |
| fin de `label1212` | `$B4B2` | `steerTowardPositionB();` | `drive(0xB4B2); break label1853;` |
| fin de `label1213` | `$B4BB` | `testAlwaysArrivedState();` | `drive(0xB4BB); break label1853;` |
| fin de `label2087` | `$B4C0` | `switch($93CB_54)…`, `$93CB_19` | `throw`: solo llegaba `entry = 5`, el `default` de `$93CB_21`, que nunca devuelve 0 |
| fin de `label2086` | `$B521` | `brakeAtTarget();` y `switch($93CB_13)` | `new Driver(this).drive(0xB521); break label1853;` |

javac pidió borrar dos aterrizajes que quedaron sin `break`: `$B5A5` (fin de `label2084`, `chooseTurnStyle(); switch($93CB_9)`) y `$B5A2` (fin de `label1847`, `pc(46498); break label1853`).

## Por qué no entró entero

- **`$C861-$C884`** (el apoyo en reanudaciones, `MATCH_STATE` ≥ `0xC6`): `CALL $C94C` (`keepDistanceFromRestartBall`, desde `$C86C`) no vuelve a su llamador, y `$C882 JP C,$C916` entra al medio de `$C911`, que comparte con la marca. Igual que la marca y el perseguidor en reanudaciones: pide convertir `$C94C` primero. `support` devuelve `$C861` con A = `MATCH_STATE`; esa parte sigue en el juego y vuelve al Java por `$C885` (`place`).
- **`$C841`** (`LD A,23`): queda en el `case 12` de `switch(entry2)`, el pegamento del estado 2 (el 4 hace `LD A,DD` en `$C9C0`, el 3 `LD A,00` en `$C9F4`, los dos en el juego); los tres entran en `$C843`.
- **`$B641`** (`loadFormationPosition`) lo llaman `$C83B`, `$B4AC` y dos más; **`$B69F`** lo llaman seis rutinas de afuera. Quedan como rutinas del juego.
- Entradas de afuera (imagen del cuadro 18614, como antes): hacia `$B4AF-$B630` solo `$B4AF` (9), `$B4B2` (12), `$B4BB` (4) y `$B521` (8: `$CAB2`, `$CBAF`, `$CD98`, `$D1C6`, `$D27D`, `$D285`, `$D322`, `$D953`), las cuatro entradas de `drive`; hacia `$C843-$C910`, `$C9C1`/`$C9C2`/`$C9F6 JP $C843` y `$C914 JR NC,$C90A`. Automodificado: `$C9F1 LD ($C901),A` (`SQUARE_SUPPORT_Y`, el operando de `$C900`, que se lee en su instrucción).

## Lo que el código deja ver

```java
void drive(entrada) {                       // $B4AF: POSITION_A = la entidad; $B4B2: WORK_DIRECTION = rumbo, DIRECTION_TO_TARGET = hacia POSITION_B
   estado 7 (apuntando el corner)          -> llegó
   distancia >= 256                        -> gira hacia el destino
   distancia < STOPPING_DISTANCE_BY_SPEED[velocidad / 16]  -> llegó
   si no                                   -> gira hacia el destino
}
```

- **Llegó, en una reanudación** (`$B4E4`): en juego o si la pelota es de la entidad en turno, frena. Si no, siguen girando hacia el destino el perseguidor del saque del medio, los estados 5, 6, 7, 9 y 10, y del 12 en adelante con `BALL_PLACED` ≥ 2; los demás (marca, 0 a 4, 8, 11) frenan.
- **Frena** (`$B521`): quieto en el lugar de su reanudación (estado = `MATCH_STATE & 0x0F`, distancia 0, velocidad < `0x30`) se planta (velocidad 0). Con velocidad 16 o más, el joystick hacia atrás (rumbo `^ 0x40`). Si no, velocidad 0 y mira: antes del saque (`MATCH_STATE` 0 y 2) al arco rival, los estados 5, 7 y 10 o más al destino, el resto a la pelota; si ya mira hacia ahí, joystick 0 (y velocidad 0 por debajo de `0x20`), si no gira.
- **Gira** (`$B5A5`): el arquero con `KEEPER_STANCE` y el perseguidor del equipo del primer jugador, o en modo 1 o 3, o con nivel 7 o más, giran de a `0x10` hacia el lado del destino si está a `0x20` o más de su rumbo (a `0x40` justo, el lado lo decide el bit 0 de R); los demás apuntan derecho. Un jugador de la computadora (no el arquero) fuera de la cámara toma el rumbo de una vez y, a 8 o más, corre a `0x70`.
- **El apoyo** (`$C843`): con el disparo apretado lo suelta. Pasado la línea inclinada a 19 del fondo vuelve hacia adentro (Y `0x9F` o `0x48` según su Y y su rumbo; la X baja según el extremo de la cancha a la vista). Si no, `POSITION_B` = el líder + corrimiento (signo cambiado para el equipo con el bit 7; `CPL`, o sea −corrimiento − 1; nunca menos de 0), con su propia Y o, el estado 3, `SQUARE_SUPPORT_Y`. Después devuelve el mando al humano (`ENTITY_FROZEN` 0) y conduce.

## El bucle principal: cómo se trató

- **Reloj**: `code.at` antes de cada lectura y escritura; las relecturas en su instrucción: `ENTITY_STATE` en `$B4BB`, `$B4FB`, `$B502`, `$B528`, `$B561`, `$B5A5` (el `DEC A` de `$B5B3` usa el leído en `$B5A5`, no relee); `ENTITY_SPEED` en `$B4CB`, `$B537`, `$B542`, `$B593`; `MATCH_STATE` en `$B4E4`, `$B521`, `$B557`; `WORK_DIRECTION` en `$B5D1` y otra vez en `$B5F9`; `DIRECTION_TO_TARGET` en `$B570`, `$B5D5`, `$B601`, `$B617`; el operando `SQUARE_SUPPORT_Y` en `$C900`.
- **R**: `game.R()` después de `code.at(0xB5E7)`.
- **Registros**: IX exacto (`PUSH IY; POP IX` de `$C885` con `game.push`/`game.pop`; `LD IX,9362` de `$B575` con `ball.asIX()`; `$BADC` en `$C8CE`). Se pasan A a `$D11B` (`$B54E`, `$B604`), `$BADC` y `$CC8E` (`0x13`). Se lee el acarreo de `$CC8E` y de `$B69F`.

## Registros sueltos: prueba de vida

`live.py` con los rangos de la tercera pasada más `B4AF-B62E,C843-C860,C885-C90E` (mismos `jp=`, `cut=`, `isr=`):

| Salida nueva | Vivos | Veredicto |
|---|---|---|
| `$C854`, `$B5A2`, `$B62E` → `$B42A` | ninguno | muertos |
| `$C85F` → `$C861` | A, H, L | A exacto (lo pone `support`); HL: el Java no lo toca y `$B2E0` corre sobre los reales (camino `$C87F CALL D67A; JP C,C916` → `$C926 LD ($9266),HL`, el mismo de la marca) |
| `CALL $D11B` (`$B54E`, `$B604`), `$BADC` (`$C8CE`) | A | exacto: lo pone el Java |
| `CALL $CC8E` (`$C88E`) | A → F, H, L, acarreo, vuelven al Java | A exacto (`0x13`); el Java solo lee el acarreo |
| `CALL $B6C0` (`$B4C2`) | A (en `$B6E8`, tras `AND A`) | el falso positivo de siempre |
| el resto de las llamadas | `->rw` | vuelven al Java |

Desaparecieron como salidas las que iban a la conducción desde los rangos anteriores (`$C828`, `$CE9C`, `$CEE4`, `$CF91`, `$CFF6`, `$D27D`, `$D285`, `$D29A`, `$D953`, `$D95A`): ahora son internas.

**Los 1.523 cuadros de más (5.852 contra 4.329)**: 452 dentro de los rangos nuevos (adentro 2.037 contra 1.585); afuera, por registro, A +786, F +709, H +294, L +291, E +220, D +155 (B −15, C −9). La conducción del original deja cargados A (el joystick, el último byte leído), F, E (la fila de la tabla de frenado, `$B4D4`), D (`$B4D8`) y HL (`STOPPING_DISTANCE_BY_SPEED` + fila, `$B4DA`); el apoyo, DE (el corrimiento) y HL (la X del destino). El Java no los pone; `live.py` los da muertos en todas las salidas (`$B42A` carga HL enseguida). Los cuadros que terminan dentro de las rutinas del juego llamadas desde el Java (`$B2E0`, `$B35B`, `$B6C0`, `$B69F`, `$D11B`) o en la ISR los cuentan como distintos.

## Verificación

1. `oop-vtanda.sh ... <rangos de la tercera pasada>,B4AF-B62E,C843-C860,C885-C90E`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 5852 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 2037 frames and outside in: {A: 2262, F: 2592, H: 749, L: 758, C: 290, D: 894, E: 1413, B: 428}`.
2. Fuzz: `OopFuzz -Dtask=m18614.bin -Dslot=6 -Dsupport=true` (nuevo, `supportState`): la entidad en turno es casi siempre apoyo (2, 3, 4) y si no otro estado (1, 5, 7, 0, marca, al azar); `MATCH_STATE` en juego, antes del saque, en reanudaciones y con el nibble igual a su estado; el líder cerca a 0, 2, 8, 35, 80 o 300 (más o menos el corrimiento), la entidad a veces junto a una línea de fondo; velocidad en los bordes (`0x0F`, `0x10`, `0x1F`, `0x20`, `0x2F`, `0x30`), rumbo, identidad (a veces arquero), joystick y disparo, `ENTITY_FROZEN`, `KEEPER_STANCE`, modo, nivel (6, 7), `FIRST_TEAM_SIDE`, `BALL_PLACED`, la cámara (dentro o fuera), `$9271`, `$9275-$9277`, `SQUARE_SUPPORT_Y`. El intercambio cae hasta 600 instrucciones después de que el PC entra en `$B4AF-$C90E` y cambia también `$C901`.
   - 15 corridas de 20.000 (semillas 10 a 24): las 15 `0 differ`. Cada una sola cubre las **251 de 251** instrucciones de los tres rangos.
   - 5 corridas de 20.000 con `-DswapAt=@allpcs4.txt` (las 251 direcciones; semillas 40 a 44): las 5 `0 differ`.
   - Regresión con las clases finales, 20.000 cada uno: tarea 1, tarea 7, roles, pelota, jugadores (`-Dfrom=9E36`), cámara (`-Dfrom=A594`), arquero (sin imagen), la tarea 6 sola, con `-Dchaser` (semilla 10) y con `-Dchaser -DswapAt=@allpcs.txt` (semilla 40): 0 diferencias en todas.
3. Mutantes, 20.000 corridas (semilla 7 salvo donde dice):
   - **operando automodificado** `SQUARE_SUPPORT_Y` leído antes de `$C900`, con `-DswapAt=C900`: 53.
   - **relectura** `WORK_DIRECTION` de `$B5F9` reemplazada por la de `$B5D1`: 3.
   - **lectura adelantada** `KEEPER_STANCE` antes de `$B5AB`, `-DswapAt=B5AB`: 384.
   - **lectura adelantada** `BALL_OWNER` antes de `$B4F0`, `-DswapAt=B4F0`: 63.
   - **lectura atrasada** el corrimiento leído en `$C8DF` en vez de `$C8D6`, `-DswapAt=C8DF`: 215.
   - **R** leído antes de `$B5E3` (3 búsquedas de opcode antes): 104. Leído justo antes de `$B5E7` (el mutante de siempre): 0 en las semillas 7 y 11, y es **equivalente**: desde el cursor hasta `$B5E7` hay 10 o 12 búsquedas (pares) y solo se usa el bit 0.
   - **registro**: sin `XOR 40` en el A que va a `$D11B`: 1.525. Sin `POP IX` en `$C887` (IX queda en el de antes): 361.
   - constante: fila de frenado `velocidad >> 3`: 29. Reanudaciones del apoyo desde `0xC7`: 95. Signo con `-x` en vez de `CPL`: 205. X del escape cambiada: 114.
   - borde: plantarse con velocidad `> 0x30` en vez de `>= 0x30`: 0 (pide velocidad `0x30` justa, distancia 0 y el estado igual a la reanudación).
   - **lectura atrasada** `ROUND_ROBIN_ENTITY` leído en `$B4F0` en vez de `$B4EC`: 0, y no puede verse: el intercambio del fuzz conserva `$92A7` a propósito (ver la primera pasada).
4. `live.py`: ver la sección anterior.

## Bitácora

- **Antes de escribir**: listé con `lst.py` `$C841-$C93F` y `$B42A-$B6C0`, la tabla de despacho `$C778` (el apoyo son los estados 2, 3 y 4: `$C841`, `$C9F6`, `$C9C0`, los tres a `$C843` con el corrimiento en A), las entradas de afuera (`xref.py`) y las escrituras en los rangos (solo `$C9F1` → `$C901`). Con `meths.py` (nuevo, scratchpad) vi que todos los métodos de `$B4AF-$B62E` y `$C843-$C90E` los llamaba solo `matchMainLoop` o sus tajadas, y con `lab.py` qué etiqueta aterriza en cada dirección (`entry` 2 → `$B4AF`, 3 → `$B4B2`, 4 → `$B4BB`, 5 → `$B4C0`, 6 → `$B521`, 12 → `$C841`, 13 → `$C843`).
- **La V-tanda pasó en la primera corrida**; el fuzz de 20.000 también, y cubrió todo con una JVM (tarda 17 s).
- **En la relectura antes de correr** encontré una relectura que no existe en el original: `gradualChaser` releía `ENTITY_STATE` en `$B5B3`, que es `DEC A` sobre el leído en `$B5A5`; se pasa el valor.
- **Se borraron** de `Emlyn` 66 métodos (`steerFromEntityPosition` … `testArrivalDuringPlay`, `runSupportRole` … `releaseHumanAndSteer`) y las tajadas `$93CB_9`, `$93CB_13`, `$93CB_15`, `$93CB_19`, `$93CB_54`, con `dead.py`; en `Ai.mark` el soltar el disparo pasó a `firePressed`, que usa también el apoyo.
- **Herramientas tocadas**: `OopFuzz.java` (`-Dsupport`, `supportState`, `$C901` en el intercambio). `live.py`, `oop-vtanda.sh`, `oop-costs.py`, `dz.py`, sin cambios. Nuevos en el scratchpad: `meths.py` (métodos con `pc()` en un rango y sus llamadores), `cov4.py`, `fz4.sh`, `muts4*.sh`, `reg4.sh`.

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Emlyn` | 36.476 | 35.169 | 66 métodos y 5 tajadas borrados; el pegamento; `drive(salida)` |
| `Ai` | 627 | 759 | `support`, `place`, `escape`, `unfreeze`, `firePressed` (la marca lo usa) |
| `Driver` | — | 330 | nuevo |
| `Z80Code` | 114 | 117 | las tablas de los tres rangos |
| Total de la copia | 41.825 | 40.983 | |

Neto: **−842 líneas** en la copia. `OopFuzz.java` creció 38.

Se reusó: `Entity` (`direction`, `speed`, `state`, `identity`, `joystick`, `releaseJoystick`, `get`/`set`), `Geometry` (`copyA`, `copyB`, `measureDirection`, `measureDistance`, `workDirection`, `direction` en sus dos formas, `distanceLow`/`High`, `aY`, `bX`, `bXLow`, `bY`), `Match` (`state`, `entityInTurn`, `rightEndInView`), `Ball.asIX`, el reloj `Z80Code` sin cambios, las rutinas del juego vía `code.call`, el soltar el disparo de la marca, y las herramientas `oop-vtanda.sh`, `OopFuzz` (extendido), `live.py`, `oop-costs.py`, `lab.py`, `dead.py`, `xref.py`, `lst.py`.

## Lo que queda

1. **Las reanudaciones de los roles**: el apoyo (`$C861-$C884`), la marca (`$C7C6-$C7ED`), el perseguidor (`$CCE4-$CDC9`) y `standStill` (`$C7B4`): dependen de `$C94C`, que desenrolla; y `$C911-$C92C` (`$C916` es entrada compartida).
2. **La formación** (`$B641`, y `$C83B`, `$B4AC` que la llaman) y `$B69F`: rutinas que vuelven, llamadas de afuera; pueden pasar a Java con `code.call(dir, cuerpo)` cuando sus llamadores lo sean.
3. **El despacho** `$C760-$C777`, y los roles de reanudación (`$C9C5`, `$C9F9`, `$CA80`, `$CAA6`, `$CB58`, `$CBF3`, `$CC6C`, `$D2EB`), que ahora terminan todos en `Driver`.
4. El aterrizaje de `$B4C0` (`throw`) y el `case 0`/`default` de `$93CB_21` que lo alimenta se pueden borrar juntos.

# Quinta pasada: las reanudaciones y el despacho

Fecha: 2026-12-19. Lo hizo Opus, sin commitear, sobre la misma copia.

## Resultado

| Pedido | Estado |
|---|---|
| `$C94C` (se aleja de la pelota y desenrolla) | Hecho: `Ai.keepDistance(back)` (`$C94C-$C9B5`) y `giveBack` (`$C9B8`, `$C92F-$C939`). Devuelve 0 si vuelve al llamador, `$B42A` (un humano: `POP HL; JP B42A`) o `$B4BB` (se aleja: `POP HL`, `WORK_DIRECTION` = su rumbo). El `POP HL` se hace con `game.pop()` y va a HL, como en el original |
| `$C911-$C92C` y `$C93C`, `$C944` | Hecho: `leaveArea` (`$C911`), `stepOut` (`$C914`), `walkOut` (`$C916`), `human(at)` (`$C93C`, con su `RET`), `takeOver(at)` (`$C944`, con su `RET`) |
| Apoyo en reanudaciones `$C861-$C884` | Hecho: `Ai.supportInRestart`; `support` ya no devuelve `$C861` |
| Marca en reanudaciones `$C7C6-$C7ED` | Hecho: `Ai.markInRestart`; `mark` ya no devuelve `$C7CE`, `$C7B4` ni `$C83B` |
| Perseguidor en reanudaciones `$CCE4-$CDC9` | Hecho: `Chaser.restart`, `offer`, `freeSlotInEndZone`, `slotForThrowIn`, `nearAttackedGoal`, `slotOffset`; `play` ya no devuelve `$CCE4` ni `$C7B4` |
| `standStill` `$C7B4` | Hecho: `Ai.standStill()`; lo llaman `mark` y `Chaser.play` |
| `$C83B` (`returnToFormation`) | Hecho: `Ai.formation()`; lo llaman `decides`, `mark` y `markInRestart` |
| Despacho `$C760-$C777`, `$C792` | Hecho: `Ai.dispatch()`. En Java: estados 0 y 10 (`Keeper`), 1 (`Chaser`), 2, 3, 4 (apoyo; `$C841`, `$C9C0` y el estado 3 entero, `$C9C5-$C9F6`, en `Ai.square`) y la marca (bit 7). Los demás (5 `$C9F9`, 6 `$CA80`, 7 `$CAA6`, 8 `$CBF3`, 9 `$CC6C`, 11 `$CB58`, 12 `$D2EB`) siguen en el juego: `dispatch` devuelve su dirección con HL = ella y el pegamento sigue como antes |
| Roles de reanudación `$C9F9`, `$CA80`, `$CAA6`, `$CB58`, `$CBF3`, `$CC6C`, `$D2EB` | No (ver "Lo que queda"); solo `$C9C5` |
| Aterrizaje `$B4C0` y `default` de `$93CB_21` | Borrados: el `case 0`/`default` de `$93CB_21` pasó a `return` (nunca devuelve 0 ni 1) y con eso `entry = 5`, su cadena de `case` y el `throw` de `$B4C0` quedaron muertos |
| `oop-vtanda.sh` con los rangos extendidos | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 |
| Registros sueltos distintos | 6.112 cuadros (antes 5.852); explicados abajo |
| Fuzz (`OopFuzz -Dtask -Dslot=6 -Drestart`, nuevo) | 400.000 corridas (20 JVM de 20.000), 0 diferencias; cada JVM de 20.000 sola cubre las 405 instrucciones de los rangos tocados |
| Mutantes | ver Verificación |
| `live.py` | todas las salidas nuevas muertas |

**Por qué en `Ai` y no en una clase `Reanudacion`**: las piezas compartidas (`keepDistance`, `leaveArea`, `stepOut`, `walkOut`, `human`, `takeOver`) son lo que hacen los roles de `Ai` (la marca, el apoyo) y el perseguidor en una reanudación; no tienen estado propio y `Chaser` las llama por `game.ai`. `Ai` pasó de 759 a 1.099 líneas: si se quiere partir, esas siete (unas 150 líneas, etiqueta `Reanudacion` en la fuente anotada) son el candidato natural.

**Por qué `Keeper` devuelve direcciones**: para que el despacho conduzca a los estados 0 y 10 como a los demás, `guardGoal` y `holdBall` devuelven ahora la salida (`$B42A`, `$B4AF`, `$B4BB`, `$B521`, `$CA60`, y `$D6E3` cuando el arquero con la pelota sigue como sin rol) en vez del `enum Turn`, que se borró. Los adaptadores `$93CB_2` y `$93CB_20` quedan (el fuzz del arquero los llama por nombre y el pegamento llega a `$D6E3`/`$D244` desde roles del juego) y traducen la dirección al código de antes.

## La convención y el pegamento

`$C94C` no vuelve siempre a su llamador: o `RET` (y el llamador sigue), o `POP HL` y salta. En Java, `keepDistance(back)` recibe la dirección de retorno, la apila como el `CALL` (`game.push(back)`), y:

```java
int exit = keepDistance(0xC7EE);        // CALL $C94C desde $C7EB
return exit != 0 ? exit : markTarget(); // 0: el RET volvio a $C7EE
```

En los dos `RET NZ` (`$C932`, `$C937`) cobra el `RET` con `code.exit`, desapila y deja el cursor en `back`; en los dos `POP HL` lo desapila a HL y salta. `human(at)` y `takeOver(at)` son subrutinas con `code.call(dir, cuerpo)`, que cobran su propio `RET`.

`Emlyn.drive` acepta también `$B521` (el perseguidor en reanudaciones frena ahí). El pegamento en `matchMainLoop`:

| Dónde | Antes | Ahora |
|---|---|---|
| `ai.decides()` | `if(decision == 0xC83B) { entry = 8; ... }` | `if(drive(decision) == 0xB42A) break label1853;` |
| `dispatchByEntityState(); switch($93CB_36)` | el despacho del juego y 14 casos | `int role = ai.dispatch();` `$B42A` termina el turno, `$CA60` va a `resumePlay` (`label1848`), el resto entra al `switch($93CB_36)` que ahora solo compara HL con los 5 roles del juego |
| `case 4` (perseguidor) | `drive(new Chaser(this).play())` + `$C7B4`/`$B42A` + `switch($93CB_10)` (166 líneas) | muerto: lo hace `dispatch` |
| `default` de `switch(entry3)` (apoyo) | `drive(ai.support(A()))` + `label1955` (`$93CB_38`, `$93CB_45`) | muerto |
| `default` de `switch(entry4)` (marca) | `ai.mark(A())` + `$C7B4`/`$B42A`/`$C83B` + `chooseMarkerBehaviourByMatchState(); switch($93CB_22)` | muerto |
| `switch($93CB_20)` (arquero con la pelota, desde roles del juego) | 5 casos | `drive(holdBall())`; `$CA60` → `label1848`, `$D6E3` → `label2079` (el aterrizaje de `guardGoal`) |
| `switch($93CB_2)` (arquero sin rol, desde roles del juego) | 5 casos | `drive(guardGoal()); break label1853;` |

Después de cada cambio el resto del pegamento muerto lo encontró javac: `scratchpad/c5/cases.py` borra los `case N` de `switch(entry…)`/`var21…` cuyo `N` ya nadie asigna (si el caso anterior no puede caer en él) y `c5/unr.py` borra cada "unreachable statement" con el resto de su bloque; se itera hasta que compila sin cambios. Después `dead.py` borra los métodos sin llamadores.

## Por qué no entró entero

- **Los roles de reanudación del juego** (`$C9F9` lateral, `$CA80` va al corner, `$CAA6` apunta el corner, `$CBF3`, `$CC6C` saque de arco, `$CB58`, `$D2EB`): unas 230 instrucciones con sus propias entradas compartidas (`$CA60`, `resumePlay`; `$CDF9`/`aimAtHumanTeammateOrLeader`, `$CB05`/`$CB08`); `$CB58` y `$D2EB` no corrieron nunca en r4 ni están en la fuente anotada. Siguen en el pegamento por `switch($93CB_36)`.
- **`$B641`** (`loadFormationPosition`) y **`$B69F`**: rutinas que vuelven y llaman de afuera; `formation()` llama a `$B641` con `code.call`.
- **`$93CB_2`/`$93CB_20`**: no se pueden borrar mientras el fuzz del arquero los use como entradas y el pegamento llegue a `$D6E3`/`$D244` desde roles del juego.

## Lo que el código deja ver

```java
int dispatch() {                              // $C760, IX = la pelota
   bit 7 del estado       -> mark(estado & 0x7F)
   0 arquero sin rol, 10 arquero con la pelota (Keeper), 1 perseguidor (Chaser)
   2, 3, 4 apoyo con corrimiento +35, 0 (square), -35
   el resto               -> la rutina del juego
}
```

- **Alejarse** (`keepDistance`, `$C94C`): solo en la reanudación del rival (`LAST_TOUCH_IDENTITY` del otro equipo, bit 7). A menos de 65 de `POSITION_B` (la pelota, o lo que haya dejado el llamador) se aleja en la dirección contraria; si la pelota está a menos de 23 de las líneas de Y `0x41` o `0xA6`, de costado (`0x20` o `0x60` según la X); pasada la línea inclinada a 33 del fondo, de costado según el lado de la cancha. La IA toma el mando de un humano (`ENTITY_FROZEN` = `0x80`) y conduce sin recalcular el destino. Si no (lejos, o reanudación propia) devuelve el mando (`ENTITY_FROZEN` = 0): un humano termina el turno, la computadora vuelve al llamador.
- **Salir del área** (`leaveArea`/`walkOut`, `$C911`): dentro del área (o del área y la medialuna, en el penal) camina 3 unidades por vez hacia el centro, con la IA al mando; afuera le devuelve el mando (`unfreeze`).
- **La marca** (`markInRestart`, `$C7CE`): en juego, corner, tiro libre y lateral se para al costado del marcado; en los tres últimos se aleja primero. Saque de arco: un humano sale del área, la computadora vuelve a la formación. Penal: sale del área y la medialuna.
- **El apoyo** (`supportInRestart`, `$C861`): corner, tiro libre y lateral se aleja de la pelota y se ubica; saque de arco (`0xC8`, `0xC9`) sale del área; penal sale del área y la medialuna; el resto se ubica.
- **El perseguidor** (`Chaser.restart`, `$CCE4`): saque de arco y penal salen del área. Si saca el rival, en corner, tiro libre y lateral se aleja y marca al líder (`mark(POSSESSION_LEADER)`). Si saca su equipo: corner y tiro libre se ubica junto al arco rival (`CORNER_SLOT_OFFSETS[RECEIVER_SLOT]`, X espejada si el arco está a la derecha); el resto se ofrece en un puesto alrededor de donde salió la pelota (`RECEIVER_SLOT_OFFSETS`, Y espejada con la pelota abajo): en las puntas de la cancha sortea hasta un puesto del lado de adentro, en el lateral hasta uno de su lado; si ya está parado ahí y nadie del rival lo tapa, frena (`$B521`); si lo tapan, sortea otro.
- **El apoyo al costado** (`square`, `$C9C5`, estado 3): `SQUARE_SUPPORT_Y` = su propia Y si está a `0x21` o más del líder en Y; si no, la del líder corrida de a `0x32` hasta caer entre `0x41` y `0xA6`.

## El bucle principal: cómo se trató

- **Reloj**: `code.at` antes de cada lectura y escritura; relecturas en su instrucción: `ENTITY_FROZEN` escrito en `$C9BA` y releído en `$C933`; `DIRECTION_TO_TARGET` leído en `$C968`, escrito en `$C96D`, `$C987`, `$C994`, `$C9A8`; `RECEIVER_SLOT` en `$CD35`, `$CD50`, `$CD67` y `$CDA3` (cada vuelta de los sorteos, con un `code.jump` por vuelta); `MATCH_STATE` en `$C7CE`, `$CD49` (por vuelta); `POSITION_B` en `$C970`, `$C99E`, `$CDAE`, `$CDB6`, `$CDC0`.
- **Pila**: el `CALL $C94C` apila el retorno y los `POP HL` lo sacan a HL; `PUSH AF`/`POP AF` de `$CD55` con `game.push(0)`/`game.pop()` (la pila no se compara).
- **Registros**: IX exacto (`LD IX,9362` de `$C760` y `$C865` con `ball.asIX()`; `PUSH IY; POP IX` de `$C7B4` y `$C885` con `targetSelf`; `$BADC` en `$C9CB`). HL exacto donde el original lo carga y lo usa una rutina del juego o el pegamento: `$C98A` (para `$CCA2`), `$C938`/`$C9AE` (`POP HL`) y el despacho (HL = la rutina, para `$93CB_36`). `walkOut` usa el HL real que dejó la prueba de área del juego. Se pasan A a `$BADC` (`$C9CB`) y a `$CC8E` (`0x21`). Se leen el acarreo de `$D67A`, `$D67E`, `$CCA2`, `$CC8E` y Z de `$D3EC`, `$D635`.

## Registros sueltos: prueba de vida

`live.py` con los rangos de la cuarta pasada más `C760-C777,C792-C82A,C83B-C9F8,CCC1-CDC9` (mismos `jp=`, `cut=`, `isr=`). `live.py` no trataba un `JP (HL)` dentro de los rangos como salida: se agregó una línea para que, si tiene `jp=` con tabla, cada destino de afuera sea una salida (`$C777` → los 7 roles del juego).

| Salida nueva | Vivos | Veredicto |
|---|---|---|
| `$C777 JP (HL)` → `$C9F9`, `$CA80`, `$CAA6`, `$CB58`, `$CBF3`, `$CC6C`, `$D2EB` | ninguno | muertos (HL lo pone igual el Java, para el pegamento) |
| `$C939 JP B42A` | ninguno | muerto |
| `CALL $BADC` (`$C9CB`) | A | exacto: lo pone el Java |
| `CALL $CC8E` (`$C999`), `$CCA2` (`$C98D`) | A → banderas, HL | A exacto (`0x21`); para `$CCA2`, A no cambia el acarreo (`AND A`) y HL lo pone el Java |
| `CALL $B6C0` (`$C958`) | A (en `$B6E8`, tras `AND A`) | el falso positivo de siempre |
| `RET to caller D2EB` | A, F | falso positivo: `$D2EB` llama a `$C93C` del juego (no corrió en r4 y no está en la fuente anotada); el Java de `human` no vuelve ahí |
| `RET to caller C77B`, `CCBE`, `CDD6`, `6271`, `6FAE` | | bytes que no son instrucciones (la tabla `$C778`, operandos) |
| el resto de las llamadas | `->rw` | vuelven al Java |

**Los 260 cuadros de más (6.112 contra 5.852)**: adentro 2.115 contra 2.037; afuera H +230, L +225, E +193, D +96, A +18, F +49. Son los que el despacho deja cargados en el original y el Java no pone para los roles en Java: E y D (`ENTITY_STATE · 2`, `$C76C`), HL (la dirección de la rutina); y los de los roles de reanudación (D, E del perseguidor, `$CCE4` y `$CD6B`; HL de `$CD6E`, `$CDA8`). `live.py` los da muertos en todas las salidas.

## Verificación

1. `oop-vtanda.sh ... BBBC-BD13,D244-D29C,D6E3-D95C,A174-A593,9E36-A173,AE63-B0E7,C614-C672,C6C1-C6F1,D46B-D609,BF2B-C131,A594-A65E,C6F2-C777,C792-C82A,C83B-C9F8,CCC1-CDC9,CE1B-CF38,CF39-CFB2,CFBB-D11A,D132-D177,D29D-D2EA,B4AF-B62E`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 6112 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 2115 frames and outside in: {A: 2280, F: 2641, H: 979, L: 983, C: 289, D: 990, E: 1606, B: 427}`. Pasó igual en los tres pasos intermedios (solo `$C94C` y las reanudaciones: 5.882; con el despacho: 6.111; con el arquero en el despacho: 6.112).
2. Fuzz: `OopFuzz -Dtask=m18614.bin -Dslot=6 -Drestart=true` (nuevo, `restartState`): `MATCH_STATE` `0xC0 | tipo` (corner, tiro libre, saque de arco, lateral, penal y al azar) y `0x80 | tipo` como lo lee el perseguidor; la entidad en turno marca, apoya (2, 3, 4), persigue o al azar; `LAST_TOUCH_IDENTITY` de cualquier equipo, su identidad, humano o no (`ENTITY_CONTROL`), `ENTITY_FROZEN`; `POSITION_B` y la pelota cerca (y en Y junto a `0x41`/`0xA6`, con `0x58` y `0x8F` justos); la entidad dentro de un área, junto a una línea de fondo o en cualquier lado; `RECEIVER_SLOT` (a veces con el bit 7), dónde salió la pelota (`$92A9-$92AB`) y una de cada cuatro veces la entidad parada justo en el puesto que su equipo ofrece; la cámara. El intercambio cae hasta 600 instrucciones después de que el PC entra en `$C760-$CDC9`. Nuevo también: el resumen cuenta las corridas que pasan de 3 millones de búsquedas (`over 3M fetches`, en el código del juego, iguales en las dos copias) y `-Dslowlog` muestra las primeras.
   - 15 corridas de 20.000 (semillas 10 a 24): las 15 `0 differ`. Cada una sola cubre las **405 de 405** instrucciones de `C760-C777,C792-C82A,C83B-C9F8,CCC1-CDC9`.
   - 5 corridas de 20.000 con `-DswapAt=@allpcs5.txt` (las 270 direcciones nuevas; semillas 40 a 44): las 5 `0 differ`, cubren las 270.
   - Con la versión final del fuzz (con `0x58`/`0x8F`, agregados por el mutante `margin18`): semillas 30 y 31, `0 differ`, 270 de 270.
   - Regresión con las clases finales, 20.000 cada uno: tarea 1, tarea 7, roles, pelota, jugadores (`-Dfrom=9E36`), cámara (`-Dfrom=A594`), arquero (sin imagen: llama a `$93CB_2` y `$93CB_20`, los adaptadores nuevos), la tarea 6 sola, `-Dchaser` (semilla 10 y con `-DswapAt=@allpcs.txt`), `-Dsupport` (semilla 10 y con `-DswapAt=@allpcs4.txt`): 0 diferencias en todas.
3. Mutantes, 20.000 corridas (semilla 7), los 21 detectados:
   - **lectura adelantada** `LAST_TOUCH_IDENTITY` antes de `$C94C` (`-DswapAt=C94C`): 416; `DIRECTION_TO_TARGET` antes de `$C968`: 24; `ENTITY_CONTROL` antes de `$C93C`: 567; `DELTA_Y` antes de la llamada a `$B31C` (`square`): 421.
   - **lectura atrasada** `POSITION_B + 1` después de `$C99E`: 1; `BALL_OUT_Y` en `$CD77` en vez de `$CD72`: 161.
   - **relectura** `ENTITY_FROZEN` de `$C933` supuesta 0 (la escribió `$C9BA`), `-DswapAt=C933`: 19.
   - **registro / pila**: `walkOut` con la X de `POSITION_A` en vez del HL de la prueba de área: 540; sin `HL = POSITION_A` antes de `$CCA2`: 11; sin desapilar en el `RET NZ`: 804; el despacho sin `IX = la pelota`: 1.995.
   - **constante / borde**: el paso `-3` como `+3`: 277; `ENTITY_FROZEN` `0x40`: 320; margen `< 0x18`: 8 (0 antes de agregar `0x58`/`0x8F` al fuzz); el puesto `slot << 1` sin rotar el bit 7: 66; el lado del lateral invertido: 25; la X del corner con `-dx` en vez de `CPL`: 105; `square` de a `0x31`: 328; sin alejarse en el lateral (`0x0B`): 319; el arquero con la pelota que no sigue como sin rol (`$D6E3`): 8.
4. `live.py`: ver la sección anterior.

### Lo que r4 nunca corre

De las instrucciones nuevas, el registro no pasa nunca por: `$C7AF-$C7BB` (práctica: `standStill`), `$C7CB` (un humano que marca sale del área), `$C7DB-$C7E1` (la marca en el penal), `$C87F`/`$C882` (el apoyo en el penal), `$C922` (salir del área hacia la izquierda), `$C985-$C994` y `$C9A6` (alejarse de costado junto a las líneas de Y y del lado derecho), `$CCF6`/`$CCF9` (el perseguidor en el penal), `$CD0E`/`$CD10` (rival, tipo 8 o más), `$CD31-$CD47` (el sorteo en las puntas), `$CD50-$CD65` (el sorteo del lateral), `$CD7B`/`$CD7C` (Y espejada), `$CD87`, `$CD95-$CD9E` (el puesto tapado: `$D635` y volver a sortear), `$CDBD`/`$CDBE` (X espejada del corner). Todas las cubre el fuzz.

## Bitácora

- **Antes de escribir**: listé con `lst.py` `$C760-$C7EE`, `$C83B`, `$C861-$C884`, `$C911-$C9F8`, `$CCE4-$CDC9`, `$D67A-$D6B7` (qué deja la prueba de área) y `$CCA2` (qué usa de A y HL); busqué entradas de afuera con `xref.py` filtrado por `pcs.txt`: `$C94C` solo desde `$C7EB`, `$C86C`, `$CD12`; `$C911` desde `$C7CB`, `$C874`, `$CCEF`; `$C914` desde `$C7E1`, `$CCF9`; `$C916` desde `$C882`; `$C944` desde `$C929`, `$C9AB`; `$C93C` además desde `$D2EB` (código del juego que no corrió); la tabla `$C778` (13 rutinas).
- **Error encontrado antes de correr**: usé `flag(1, true)` como "acarreo" en cuatro lugares; es `NC` (`flag(mask, negate)`). Lo vi al releer `place()`. Y en `supportInRestart` el lateral (`0xCB`) saltaba de `$C879` sin haber cobrado el `JR NC` de `$C863`.
- **La V-tanda pasó en la primera corrida** cada vez (tres pasos).
- **El fuzz parecía lento** (2.000 corridas en 2 minutos): era `slot.sh` esperando turno; la corrida en sí tarda un minuto por 20.000.
- **Se borraron** de `Emlyn` 48 métodos (7 tajadas: `$93CB_10`, `22`, `28`, `38`, `43`, `45`, `51`; `keepDistanceFromRestartBall`, `dispatchByEntityState`, `jumpToStateRoutine`, `standStill`, `returnToFormation`, `testEntityIsHumanPlayer`, `takeOverHumanEntity`, los del perseguidor, la marca y el apoyo en reanudaciones y los del estado 3) (unas 1.120 líneas) y unas 580 de pegamento muerto con `cases.py`/`unr.py`; `$93CB_36` quedó en 17 líneas. En `Keeper` se borró el `enum Turn`.
- **Herramientas tocadas**: `OopFuzz.java` (`-Drestart`, `restartState`, el conteo `over 3M fetches`, `-Dslowlog`); `live.py` (una línea: `JP (HL)` con tabla dentro de los rangos es salida). Nuevos en el scratchpad: `c5/cases.py`, `c5/unr.py`, `c5/b.sh` (compila solo la copia, sin tocar las clases del fuzz que corre), `fz5.sh`, `muts5.sh`, `reg5.sh`, `allpcs5.txt`.

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Emlyn` | 35.169 | 33.469 | 48 métodos y el pegamento muerto; `drive` acepta `$B521`; `$93CB_2`/`$93CB_20` traducen direcciones |
| `Ai` | 759 | 1.099 | `dispatch`, `square`, `markInRestart`, `standStill`, `targetSelf` (lo usa también `place`), `formation`, `human`, `takeOver`, `leaveArea`, `stepOut`, `walkOut`, `keepDistance`, `giveBack`, `supportInRestart`; `markTarget` devuelve la salida |
| `Chaser` | 760 | 957 | `restart`, `offer`, `freeSlotInEndZone`, `slotForThrowIn`, `nearAttackedGoal`, `slotOffset` |
| `Keeper` | 758 | 747 | devuelve direcciones; sin `enum Turn` |
| `Z80Code` | 117 | 115 | las tablas: `C760-C777`, `C792-C828` y `C83B-C9F6` en una, `CCC1-CDC7` |
| Total de la copia | 40.983 | 39.807 | |

Neto: **−1.176 líneas** en la copia. `OopFuzz.java` creció 53, `live.py` 1.

Se reusó: `support`, `place`, `unfreeze`, `mark`, `markTarget`, `formation` desde varias entradas; `Entity` (`identity`, `control`, `frozen`, `direction`, `state`, `set`), `Geometry` (`copyA`, `copyB`, `measureDirection`, `measureDistance`, `measureDeltas`, `attackedGoalAsB`, `aX`, `aY`, `bX`, `bY`, `deltaY`, `direction`, `workDirection`, `distanceLow`/`High`), `Match` (`state`, `rightEndInView`), `Ball.asIX`, `Emlyn.drive`, el reloj `Z80Code` sin cambios (`call(dir, cuerpo)` para `$C93C` y `$C944`), las rutinas del juego vía `code.call` (`$D67A`, `$D67E`, `$CCA2`, `$CC8E`, `$ADF0`, `$CDCA`, `$D3EC`, `$D635`, `$B641`, `$BADC`), y las herramientas `oop-vtanda.sh`, `OopFuzz`, `live.py`, `oop-costs.py`, `dead.py`, `lab.py`, `xref.py`, `lst.py`, `cov4.py`.

## Lo que queda

1. **Los roles de reanudación del juego**: `$C9F9` (estado 5, lateral), `$CA80` (6, va al corner), `$CAA6` (7, apunta y patea el corner), `$CBF3` (8), `$CC6C` (9, saque de arco), `$CB58` (11) y `$D2EB` (12; estos dos no corrieron en r4 ni están en la fuente anotada). Con ellos en Java muere el `switch($93CB_36)` y el resto del pegamento del turno; `$CA60` (`resumePlay`) es su salida común.
2. **`Ai` pasó de 1.000 líneas**: si se parte, la parte de reanudación (`keepDistance`, `giveBack`, `leaveArea`, `stepOut`, `walkOut`, `human`, `takeOver`) es el candidato.
3. **La formación** (`$B641`, y `$B4AC` que la llama) y `$B69F`: rutinas que vuelven, llamadas de afuera.
4. **`$93CB_2`/`$93CB_20`**: quedan mientras el fuzz del arquero entre por ellos y el pegamento llegue a `$D6E3`/`$D244` desde roles del juego (se van con el punto 1 si el fuzz pasa a entrar por `dispatch`).

# Sexta pasada: los roles del que saca y el fin del pegamento del turno

Fecha: 2026-12-19. Lo hizo Opus, sin commitear, sobre la misma copia.

## Resultado

| Pedido | Estado |
|---|---|
| Partir la reanudación de `Ai` | Hecho, movida pura: `Restart` (`human`, `takeOver`, `leaveArea`, `stepOut`, `walkOut`, `keepDistance`, `giveBack`); `Ai` y `Chaser` la llaman por `game.restart`. V-tanda y fuzz iguales antes de seguir |
| Lateral `$C9F9` (estado 5) | Hecho: `Restart.throwIn`, `runToBall` (`$CA03`), `atSpot` (`$D3E0`), `wait` (`$CAB2`), `aim`, `kick` |
| Corner `$CA80` (6) y `$CAA6` (7) | Hecho: `Restart.toCorner`, `aimCorner` (comparten `aim` y `kick` con el lateral) |
| Saque de arco `$CBF3` (8) y `$CC6C` (9) | Hecho: `Restart.placeBall` (reusa `Ai.targetSelf`), `goalKick` |
| Tiro libre `$CB58` (11) | Hecho: `Restart.freeKick`, `aimFreeKick` (`$CBB2`). **No verificado por la grabación**: r4 nunca lo corre; solo el fuzz contra el turno emulado |
| Penal `$D2EB` (12) | Hecho: `Restart.penalty`, `toPenaltySpot` (`$D2FD`), `chooseShot` (`$D34F`), `nextPenaltyPhase` (`$D346`), y `$CF8E` adentro de `chooseShot`. **No verificado por la grabación**, igual que `$CB58` |
| `$CA60` (vuelta al juego) | Hecho: `Restart.resumePlay`; la llaman `kick`, `penalty` y `Ai.conclude` |
| `switch($93CB_36)` y el pegamento del turno | Borrados: el turno entero entra por `ai.dispatch()`; `Ai.conclude(salida)` conduce (`$B42A`, `$B4AF`, `$B4B2`, `$B4BB`, `$B521`, `$D6E3`, `$CA60`). Lo único que queda del arquero en el pegamento es el que tiene la pelota después de `$93CB_11`: `ai.conclude(new Keeper(this, IY()).holdBall())` |
| Adaptadores `$93CB_2`/`$93CB_20` | Borrados. El fuzz del arquero (`-Dkeeper`, nuevo) entra por el turno (`assignSupportRoles` con el arquero de turno), ya no por nombre |
| `$B641`/`$B69F` | No: `$B641` lo llaman también `assignPlayerToEntity`, `targetFormationPosition` y `resetPlacedEntity` (juego), y `$B69F` seis rutinas del juego |
| `oop-vtanda.sh` con los rangos extendidos (`ranges5` + `C9F9-CAD4`, `CBF3-CC7D`, `CB58-CBF2`, `D2EB-D395`) | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 |
| Registros sueltos distintos | 6.124 cuadros (antes 6.112): los roles nuevos dejan E, D y F sueltos donde el juego los dejaba con basura de las rutinas; `live.py` los da muertos |
| `live.py` | todas las salidas nuevas muertas (`$B42A`, `$B4AF`, `$B4B2`, `$B521`, `$CA60`); el único vivo es A hacia `$BACE`/`$BADC`, `$B6FA`, `$BE3B`, `$CFB3`, `$D422`, que Java pone. Desaparecieron las dos entradas `C777 JP (HL)` |
| Fuzz | ver Verificación: 0 diferencias salvo estados fuera de la tabla, cobertura completa de los 279 puntos nuevos |

**Por qué `Restart` y no `Ai`**: son las jugadas de reanudación que comparten los roles de `Ai`, `Chaser` y los roles del que saca; con estos últimos `Ai` habría pasado las 1.400 líneas, y no usan nada de `Ai` salvo `targetSelf` y `unfreeze`.

## El oráculo para `$CB58` y `$D2EB`

La fuente anotada no tiene `$CB58` ni `$D2EB` (su `$93CB_36` hacía `jump(HL())` y caía en "no translated routine"), así que el fuzz de siempre no tiene contra qué comparar. `OopFuzz -DemulateTurn` (nuevo, clase `EmulatedTurn`): el juego de referencia corre el turno (`dispatchByEntityState`, desde `$C760` hasta volver a `$B42A`) en un `OOZ80` puro, instrucción por instrucción, con la memoria del juego, sumando los T-states del reloj del emulador y copiando los registros de vuelta. Se validó con 3.000 corridas contra la referencia traducida: iguales salvo `$CB58`/`$D2EB` (que la referencia no tiene) y un estado fuera de la tabla `$C778`. Con `-DemulateTurn`, ningún estado salta afuera de la tabla (el emulador correría lo que encuentre; la traducción se detiene): el fuzz los limita a 0-12.

**`$D340` no es `RST 28`.** El desensamblado que usé arrancaba mal alineado y daba `RST 28` en `$D340`; el primer intento lo dejó como `untranslated`. El emulador mostró que el código nunca ejecuta `$D340`: es el desplazamiento del `JR C` de `$D33F`, y lo que sigue es `$D341 LD (92DB),A` (el canal 0 de `SOUND_TRIGGERS` con lo esperado, entre 75 y 99 ticks) y `JR D330`. Se tradujo así.

**Bug del oráculo**: el reloj del emulador se da vuelta (20 bits); `tstates` sumaba la diferencia negativa. Se arregló con `floorMod`.

**Cobertura del tiro libre**: el azar de `-Dtaker` casi nunca deja al que saca parado detrás de la pelota mirando hacia su compañero. `takerState` ahora, la mitad de las veces en el estado 11, lo deja quieto a 4 o menos de la pelota, mirando sobre X, sin humanos, con el compañero que elige `$CDF9` (`$929B`) a 100 en X; y en el 12, la mitad de las veces en el punto del penal. `-DtakerState=N` fija el estado.

## Verificación

- V-tanda: PASS (arriba), corrida al final sobre la copia final.
- Fuzz del que saca (`-Dtaker -DemulateTurn`), 20.000 por JVM: semillas 50-54 y, con `-DswapAt` en los 279 puntos, 60-62: 0 diferencias. Estado 11 (semillas 72, 80, 81, 83) y 12 (80): 0 diferencias; juntas cubren 135 de 135 de `$CB58-$CBF0`, `$D2EB-$D393`; cada semilla sola de `-Dtaker` cubre 144 de 144 de `$C9F9-$CAD4`, `$CBF3-$CC7D`.
- Antes del oráculo, la parte de los estados 5-9 se fuzzeó contra la referencia traducida: semillas 10-14, 20-22, 30-34 y `swapAt` 40-42, 0 diferencias.
- Regresión (`reg7.sh`, 20.000 cada uno): `-Dtask`, `-Dslot=7`, `-Droles`, `-Dball` (y `from=9E36`, `A594`), `keeperTryToSave`, y con `-DemulateTurn` `-Dslot=6`, `-Dchaser`, `-Dsupport`, `-Drestart` (con y sin `swapAt`), `-Dkeeper`: 0 diferencias. El modo arquero cubre 312 de 314 de `$D244-$D29C`, `$D6E3-$D95C` (el adaptador viejo, 293).
- Mutantes: `muts6.sh` (22, estados 5-9 y el arquero) y `muts7.sh` (26, tiro libre y penal). En `muts6`, 20 de 22 detectados; los 2 vivos, en la bitácora. En `muts7`, 24 de 26: `fkWindow` (`< 0x38` contra `< 0x37`, el borde exacto de la ventana de tiro al arco) y `fkLockout` (`KICKER_LOCKOUT` 0xFF contra 0xFE: en un turno solo se mira si es distinto de 0) siguen vivos. Los raros: `fkZone` 3, `fkRbit` 4, `fkReadyIgnored` 5, `pnWaitEdge` 2 diferencias.
- Las únicas diferencias de la regresión: una en `-Dsupport` semilla 10 y una en `-Drestart` semilla 10, las dos un estado escrito a mitad de corrida fuera de la tabla (`$C777` salta a `$FDC7`/`$7FE6`; la referencia emulada corre basura hasta el límite de 3M). Y `-Dkeeper` sin `-DemulateTurn` difiere en todas las corridas que llegan a `$CB58`/`$D2EB` (la referencia traducida no los tiene: 96 y 88 de 184 en 3.000).
- `live.py`: arriba.

## Bitácora

- **El primer recorte del pegamento rompió llaves**: `c5/cases.py` sacó tres `case` juntos. Se rehízo uno por uno con `javac` entre medio (`c6/prune.sh`, `cases1.py`), después `labels.py` (44 etiquetas sin uso) y `dead.py` (28 métodos de bloque, de `testThrowInTakerOwnsBall` a `$93CB_58`, y el `resumePlay` del juego).
- **El oráculo, tres intentos**: con `goOnFrom` (híbrido) discrepaba en SP y R; la clase anónima daba `IllegalAccessError` (se carga primero por prefijo); sobraban 13 T-states (no hay que ejecutar la instrucción de parada).
- **Dos mutantes vivos de `muts6`** (`belowEdge`, `cornerNoRotate`): el primero porque el fuzz no generaba Y de pelota en el borde (se agregaron 0x7F, 0x80; `belowEdge2` lo cubre); el segundo era código equivalente (`quadrant >> 7` es siempre 0 con cuadrantes 0-3) y se simplificó.
- **Herramientas**: `OopFuzz.java` (`-Dtaker`, `-DtakerState`, `-Dkeeper`, `-Dshow`, `-DemulateTurn`; `ENTRIES` sin los adaptadores), creció 117 líneas. Scratchpad: `c6/` (`glue1.py`, `prune.sh`, `cases1.py`, `labels.py`, `cost.py`: tabla de costos desde los bytes, igual a `oop-costs.py` donde hay anotación), `fz6.sh`, `fz7.sh`, `reg6.sh`, `reg7.sh`, `muts6.sh`, `muts7.sh`, `cov7.py`, `allpcs6.txt`, `allpcs7.txt`, `ranges6`, `ranges7`.

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Emlyn` | 33.469 | 32.553 | sin `$93CB_36`, `$93CB_2`, `$93CB_20`, 28 métodos de bloque, 44 etiquetas y el pegamento; campo `restart` |
| `Ai` | 1.099 | 951 | sin la reanudación; `dispatch` conduce, `conclude` nuevo |
| `Restart` | — | 682 | lo movido (unas 150) y los siete roles del que saca y `$CA60` |
| `Chaser` | 957 | 956 | llama a `game.restart` |
| `Z80Code` | 115 | 119 | tablas `C9F9`, `CBF3`, `CB58`, `D2EB` |
| Total de la copia | 39.807 | 39.428 | |

Neto: **−379 líneas** en la copia, con siete roles más en Java.

Se reusó: `Entity`, `Geometry` (`copyA`, `copyB`, `measureDirection`, `attackedGoalAsB`, `direction`, `workDirection`), `Ball` (`asIX`, `owner`, `heldBy`, `direction`), `Match.entityInTurn`, `Ai.targetSelf`, `Ai.unfreeze`, `Ai.mark`, `Keeper.holdBall`, `Emlyn.drive`, `Restart.human`, el reloj `Z80Code` sin cambios, y las rutinas del juego vía `code.call` (`$CDF9`, `$BACE`, `$BE3B`, `$D3EC`, `$D3E0`, `$CAD5`, `$ADF0`, `$CB08`, `$CFB3`, `$CAF0`, `$B6EF`, `$B6FA`).

## Lo que queda

1. **`$CB58` y `$D2EB` sin grabación**: verificados solo contra el turno emulado; si aparece una grabación con tiro libre o penal, pasarla por la V-tanda.
2. **`$B641`/`$B69F`**: siguen en el juego (llamadores del juego, ver arriba); pasan cuando pasen `assignPlayerToEntity`, `targetFormationPosition` y `resetPlacedEntity`.
3. **El arquero con la pelota después de `$93CB_11`**: la única entrada del turno que no viene de `dispatch`; se va cuando `$93CB_11` (la atajada, `$BBBC`) pase a `Keeper`.
4. `$D82F`/`$D830` (arquero) siguen sin cubrir por el fuzz.
