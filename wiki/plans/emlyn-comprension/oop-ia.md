# Experimento: el reparto de roles de la IA de Emlyn a objetos

Fecha: 2026-12-19. Sigue a `oop-arquero.md`, `oop-pelota.md`, `oop-jugador.md` y `oop-disputa.md` con la misma técnica, sobre la misma copia (`translator/src/annotated-oop`). No hay nada commiteado. Lo hizo Opus.

## Resultado

El reparto de roles (`IA.Roles`: `$C614-$C672`) con sus tres rutinas, `chooseChaser` (`$D46B`, la elección del perseguidor de `IA.Perseguidor` y el traspaso del mando), `findMostAdvancedFreeTeammate` (`$D5AD`) y `assignDefenderRole` (`$C6C1`), quedó reescrito sin registros ni banderas en `Match`. En `Emlyn` queda un adaptador de dos líneas (`assignSupportRoles`) y se borraron los otros tres métodos.

| Comprobación | Resultado |
|---|---|
| `oop-vtanda.sh` con los rangos anteriores y `C614-C672,C6C1-C6F1,D46B-D609` | PASS: cuadro 71451, `EMULATED 0`, memoria distinta en 0 cuadros, T-states distintos en 0 |
| Registros sueltos distintos | 2.428 cuadros (antes 1.016); explicados abajo |
| Fuzz diferencial (`OopFuzz -Droles`, nuevo) | 300.000 corridas, 0 diferencias; cubre las 234 instrucciones (ya con 20.000) |
| Fuzz de la tarea 1 (regresión, 20.000) | 0 diferencias |
| Mutantes | 3 de 4 detectados; el que no, explicado abajo |
| Vida de los registros sueltos (`live.py`) | ninguno vivo en las salidas nuevas; A exacto donde entra a rutinas del juego |

Las 234 instrucciones corrieron todas en r4 (perfil de la fase 2): no hay ramas sin probar en la grabación.

## Alcance: qué se convirtió y por qué ese bloque

El pedido sugería el despachador del turno con las 13 rutinas por rol más el perseguidor y el poseedor. Lo medí antes de empezar y no es un bloque verificable en una pasada:

- **El turno no es un método.** La tarea 6 (`$B3C7`) y la IA de juego (`$C41C-$C792`) están dentro de `matchMainLoop`, partidas en tajadas `$93CB_n` y `break` con etiquetas, igual que la tarea 1. Sacarla con la técnica de javac (`oop-disputa.md`) obliga a convertir **toda** la tarea: el `JP (HL)` de `$C777` va a las 13 rutinas por rol, y todas vuelven por `JP $B42A`/`$B4AF`/`$B521` a la conducción (`$B4B2`), que también es de la tarea. Eso incluye el árbitro y las reanudaciones (`$C48B-$C611`, `$C9F9-$CC8E`, `$D2EB`, etiqueta `Arbitro`/`Reanudacion`), el festejo, la salida del túnel, apoyo, marca, perseguidor (`$CCC1-$CF38`), poseedor (`$CF39-$D177`, `$D29D-$D2EA`) y conducción: varios miles de instrucciones, contra 292 de la tarea 1.
- **El perseguidor y el poseedor tampoco son métodos**: son destinos del `JP (HL)` y salen con `JP` a la conducción; convertirlos solos deja saltos entre Java y código con registros en el medio del planificador.
- **El reparto de roles sí es cerrado.** `$C614` es un método (`assignSupportRoles`) que cae en `$C673`; llama a `$D46B`, `$D5AD` y `$C6C1` con `CALL`, y nadie más los llama. Busqué en la imagen del cuadro 18614 todo `CALL`/`JP`/`JR` de afuera con destino en los tres rangos: solo `$C614` desde `$C463`, `$C488`, `$C4B3` y `$C597`. Los otros (`$CA33 → $D5CD`, `$CFB1 → $C6CF`, `$5B6B`, los `JR` de `$D44A-$D46A`) son bytes que caen en medio de instrucciones o en tablas.

Es la decisión central de la IA (quién persigue, quién apoya, quién marca a quién, quién recibe el mando) y escribe los operandos automodificados que leen las marcas. Por eso es el primer bloque.

## Las clases

| Clase | Antes | Después | Qué cambió |
|---|---|---|---|
| `Match` | 159 | 614 | `assignRoles()` (`$C614`), `chooseChaser` y sus pasos (`ownerChases`, `reelect`, `nearestFree`, `tryNearest`, `keepLeader`, `handOverControl`), `mostAdvancedFreeTeammate` y `tryAhead`, `markOrSupport` y `supportSlot`; `rival`, `ix`, `iy`, `nextB`. 193 de las líneas nuevas son del reloj |
| `Entity` | 274 | 282 | `state(int)` y `control(int)`; `becomeKeeperWithBall` usa `state(10)` |
| `Z80Code` | 89 | 92 | la tabla de costos de los tres rangos |
| `Emlyn` | 41.698 | 40.848 | `assignSupportRoles` → `code.enter(0xC614); match.assignRoles();`; `chooseChaser`, `findMostAdvancedFreeTeammate` y `assignDefenderRole` borrados |

Por qué en `Match` y no en una clase nueva: el reparto es un recorrido de las 7 entidades por equipo, con IX, IY y B exactos, como `keeperTriesToSave`, `moveEntities` y `contestBall`, que ya están ahí; no guarda nada propio y todo lo que decide es del partido (`ATTACKING_SIDE`, `POSSESSION_LEADER`, `CHOSEN_ENTITY`, las esperas del cambio de jugador). Una clase `Roles` solo movería esos métodos. Si `Match` sigue creciendo con la IA (el turno), ahí sí conviene separar.

## Lo que el código deja ver

```java
void assignRoles() {
   ... POSITION_B = la pelota, adelantada BALL_SPEED / 16 pasos ...
   code.call(0xD46B, this::chooseChaser);
   ... POSSESSION_LEADER = CHOSEN_ENTITY ...
   for (int role = 2; role <= 4; role++) {
      int supporter = code.call(0xD5AD, this::mostAdvancedFreeTeammate);
      game.wMem(Emlyn.MARKED_ATTACKER_OPERANDS + (role - 2) * 8, supporter);
      ix().state(role);
   }
   ... ATTACKING_SIDE ^= 0x80; chooseChaser del otro equipo ...
   for (int support = 0; support < 3; support++) {
      code.call(0xD5AD, this::mostAdvancedFreeTeammate);
      int attacker = game.mem(Emlyn.MARKED_ATTACKER_OPERANDS + support * 8);
      code.call(0xC6C1, () -> markOrSupport(attacker));
   }
}
```

- El equipo que ataca elige perseguidor y después sus tres libres más adelantados, en orden, para apoyo adelante (2), al costado (3) y atrás (4). El otro equipo elige perseguidor y sus tres libres más adelantados marcan, en el mismo orden, a esos tres apoyos.
- "Más adelantado" (`$D5AD`) es la X más alta o más baja según el bit 7 de `LAST_TOUCH_IDENTITY` (el equipo que tocó último), no según el equipo que se recorre: los dos equipos se ordenan hacia el mismo arco.
- Sin atacante que marcar (no quedó un libre: 7), el defensor es apoyo 3, o 4 si un compañero ya tiene el 3.
- Cuando el equipo no tiene ningún libre, `$D5AD` devuelve 7 y deja IX en la **pelota** (`ENTITIES + 7`): el `LD (IX-37),n` escribe el estado de la entidad 7. Se reproduce tal cual (`ix().state(role)` con IX de la rutina del juego).

## El bucle principal: cómo se trató

Igual que la tarea 1: corre fuera de la ISR y hay fines de cuadro adentro (927 cuadros con registros distintos dentro de los rangos convertidos, contando los anteriores).

- **El reloj en cada acceso.** `code.at` antes de cada lectura y escritura. Cada relectura en su instrucción: `BALL_OWNER` en `$D473`, `$D4A2` y `$D4B4`; `ATTACKING_SIDE` en cada vuelta de cada recorrido (`rival(sideAt, identityAt, ...)`, dos instrucciones); `CHOSEN_ENTITY` en `$D531`, `$D579`, `$D590`, `$D600` y `$D606`; `SCRATCH_VALUE` se escribe en `$D4C7` y se relee en `$D54C`; la X de la entidad en `$D5D8` y otra vez en `$D5F1`.
- **Operandos automodificados.** `$C65F`, `$C667` y `$C66F` (los `LD A,n` de `$C65E`, `$C666`, `$C66E`) se escriben en `$C635`, `$C63F`, `$C649` y se releen de memoria en su instrucción, nunca del valor Java que se escribió. El fuzz cambia esos tres bytes en la interrupción simulada, para que una lectura corrida se vea (mutante 1).
- **La tabla de nivel `$FAFD`** no se toca en este bloque: la copia a `$D16D`/`$D0C3` está en `$C710-$C736`, en el turno. Por eso el mutante sobre un operando se hizo sobre los de `$C65F`.
- **R.** No hay `LD A,R` en el bloque; los 11 de la IA están en el perseguidor, el poseedor y las reanudaciones. El orden de R se mantiene solo con el reloj.
- **IX, IY y B exactos.** IY y B recorren en `$C6C5`, `$D4D8`, `$D573` y `$D5B8`; IX en `$D495`. B se escribe después de cobrar cada `DJNZ` (`nextB`). IX e IY que ponen las rutinas del juego (`$BACE`, `$BADC`, `$B2FE`) son los suyos.
- **SP.** Las tres subrutinas internas usan `code.call(dirección, cuerpo)` (empuja el retorno; el cuerpo cobra su `RET`, condicional o no). El `PUSH AF`/`POP AF` de `$D5E2` se reproduce con `game.push(0)`/`game.pop()`: el valor empujado no es AF, pero cae en la pila, que la comparación excluye; SP es exacto.

## Registros sueltos: prueba de vida

```
python3 live.py BBBC-BD13,D244-D29C,D6E3-D95C,A174-A22A,A234-A593,9E36-A173,AE63-B0E7,C614-C672,C6C1-C6F1,D46B-D609 \
  jp=C777:C778:13 jp=9571:9572:6 jp=94DE:94EF:8 jp=954E=6E0E jp=162C=5CC0 cut=6E18 isr=963E
```

| Salida nueva | Vivos | Veredicto |
|---|---|---|
| `$C670` cae en `$C673` | ninguno | muertos |
| `$C618 CALL $B2FE`, `$D51D CALL $B2E0`, `$D520 CALL $B31C` | ninguno; pasan de vuelta al código reescrito | el Java no los lee |
| `$C626 CALL $BE3B` | A | exacto: `game.A(lead)` = `BALL_SPEED` con cuatro `SRL A` |
| `$D47A CALL $BACE` | A | exacto: `game.A(owner)` = `LD A,(BALL_OWNER)` |
| `$D538`, `$D593`, `$D603 CALL $BADC` | A | exacto: `game.A(chosen)` = el `LD A,(CHOSEN_ENTITY)` de `$D531`, `$D590`, `$D600` |
| `$D523 CALL $B6C0` | A ("vivo" en `$B6E8 JR C`) | falso positivo, el mismo que `$D7C4` en `oop-arquero.md`: A llega al `AND A` de `$B6DE`, que deja el acarreo en 0 sea cual sea A, y el `SBC HL,DE` siguiente lo decide sin A. Además A sale de `$B31C`, llamada justo antes, y esa salida no depende de ningún registro de entrada |
| Salidas anteriores (arquero, pelota, jugadores, tarea 1) | iguales que antes | |

**Falsos llamadores nuevos.** `RET to caller CA33 → CA36`: en `$CA33` están los bytes `D4 CD D5` (`CALL NC,$D5CD`), pero `$CA33` es el byte alto del operando de `CALL $D422`, y `$D5CD` es el desplazamiento de `XOR (IY-67)` en `$D5CB`, no un comienzo de instrucción. `RET to caller CF90 → CF93` es el mismo caso dentro del `CALL $D40B` de `$CF8E`, y da todo muerto. Son de la clase de `$DD13`, `$FD3B` y `$913C`.

**Las 1.412 diferencias de más (2.428 contra 1.016).**
- **567 dentro del código reescrito** (927 contra 360): la ISR devuelve cada registro intacto.
- **845 afuera**, en A (+513), D (+435), E (+593), F (+649), H y L (+171). B y C no cambiaron (455 y 259): B se mantiene exacto y el bloque no usa C. El original deja en DE y HL lo que cargó (`LD HL,(9263)`, `LD DE,(926B)`, `LD HL,92C9`, `LD E,A`, y lo que dejan `$B31C`/`$B6C0`) y en A/F lo último que comparó; la reescritura deja lo de antes. Esos valores siguen en los registros por las rutinas llamadas (que los pasan sin leer) y por `$C673` en adelante, donde `live.py` los da muertos; como el reparto corre cada 8 ticks y lo que sigue tarda en pisar D y E, los cuadros sueltos son muchos, pero en ninguno la memoria, el PC, R, IX ni IY se apartaron.

## Verificación

1. `oop-vtanda.sh ... BBBC-BD13,D244-D29C,D6E3-D95C,A174-A593,9E36-A173,AE63-B0E7,C614-C672,C6C1-C6F1,D46B-D609`:
   `OOP-V-TANDA PASS | lockstep trace frame 71451 emulated 0 loose-register frames 2428 | frames 71450/71450, memory differs in 0, T-states differ in 0, registers differ inside the rewritten code in 927 frames and outside in: {A: 819, C: 259, D: 549, E: 769, H: 312, L: 313, F: 1000, B: 455}`. Es la misma corrida para todas las conversiones anteriores.
2. Fuzz: `OopFuzz -Droles=m18614.bin`, nuevo (`rolesState`, +36 líneas). Llama a `assignSupportRoles` sobre la imagen con el estado al azar (dueño de la pelota o no, `ATTACKING_SIDE`, `TICKS` múltiplo de 8 sobrerrepresentado, `LAST_TOUCH_IDENTITY` igual a la identidad de una entidad, reanudaciones, modo de juego, `OPTION_AUTO_RESELECT`, esperas del cambio en 0, por entidad identidad, estado —0, 1, 2, 3, 4, 12, marcas `0x80+n`—, mando —0x80, 0x81, 0xC0, 0xC1— y posición alrededor de la pelota). En la mitad de las corridas, hasta 2.500 instrucciones después de entrar, la interrupción simulada cambia `$9240-$939D` **y los tres operandos automodificados**.
   - 2.000 (semilla 1): **1 diferencia** (ver bitácora), arreglada; después 0.
   - 20.000 (semilla 2): 0 diferencias, 234 de 234 instrucciones.
   - 300.000 (semilla 4): `FUZZ 300000 runs, 0 differ`.
   - Tarea 1 (`-Dtask`, semilla 2), 20.000: 0 diferencias.
3. Mutantes, 20.000 corridas (semilla 7):
   - **operando automodificado**: la lectura de `$C65F`/`$C667`/`$C66F` adelantada a antes del `CALL $D5AD` (era en `$C65E`): 525 diferencias.
   - constante: el estado de reanudación `0x0C` → `0x0D` en la reelección: 5.497.
   - escritura de `0x28` en la espera del cambio adelantada a `$D556` (era `$D559`): **0 diferencias**. No lo ve: el camino (elegido sin mando, espera en 0) es angosto y la interrupción simulada tiene que caer justo en el `RET NZ` de `$D558`, una instrucción. Es el mismo caso que el golpe en `oop-disputa.md`.
   - (reemplazo del anterior) escritura de `POSSESSION_LEADER` adelantada una instrucción (`$C62C`): 6.
4. `live.py`: ver la sección anterior.

## Bitácora

- **Corridas completas de verificación**: 2 lockstep (las dos pasaron: antes y después del arreglo del fuzz). Fuzz: 2.000 ×2, 20.000, 300.000, 4 mutantes, 1 de regresión de la tarea 1.
- **Lo que pasó el lockstep y encontró el fuzz** (el único arreglo): la primera corrida de 2.000 dio una diferencia con la interrupción en la instrucción 170: la reescritura hizo 104 instrucciones más. Causa: en `$D538` (`CALL $BADC`) usaba `game.A(game.mem(CHOSEN_ENTITY))`, una relectura; el original llama con el A que leyó en `$D531`. Si la ISR cambia `CHOSEN_ENTITY` entre las dos, IX queda en otra entidad. Ahora pasa el valor de `$D531`. En r4 no pasó nunca: por eso el lockstep pasaba.
- **Lo que hice distinto de lo previsto**: no convertí el despachador del turno ni las rutinas por rol (ver Alcance). El mutante "sobre un operando del nivel" se hizo sobre los operandos automodificados del reparto, porque los del nivel no están en el bloque.
- **Herramientas tocadas**: `OopFuzz.java` (`-Droles`, `rolesState`, la interrupción simulada cambia los tres operandos; 279 → 314 líneas). `live.py`, `oop-vtanda.sh`, `oop-costs.py`, `Lockstep.java`, sin cambios.

## Líneas

| | Antes | Después |
|---|---|---|
| `Emlyn.java` | 41.698 | 40.848 |
| `Match.java` | 159 | 614 |
| `Entity.java` | 274 | 282 |
| `Z80Code.java` | 89 | 92 |
| Total de la copia | 44.996 | 44.612 |

Neto: **−384 líneas** en la copia (−850 en `Emlyn`, +455 en `Match`). `OopFuzz.java` creció 35.

Se reusó: `Entity` como vista (`identity`, `state`, `control`, `isKeeper`; se agregaron los setters `state` y `control`), `Geometry` (`copyA`, `copyB`, `measureDeltas`, `measureDistance`, `aX`), el reloj `Z80Code` entero (`call(dirección, cuerpo)` para las tres subrutinas internas, `jump`, `exit` con los `RET` condicionales) y su generador `oop-costs.py`, y las herramientas `oop-vtanda.sh`, `OopFuzz` (extendido) y `live.py`. Las rutinas de geometría y de índice (`$B2E0`, `$B2FE`, `$B31C`, `$B6C0`, `$BACE`, `$BADC`, `$BE3B`) siguen siendo las del juego.

## Lo que queda de la IA

En orden de lo que conviene hacer:

1. **El turno entero (tarea 6, `$B3C7-$B4B1` y `$C41C-$C792`)** con el despachador `$C777`: `IA.Turno` (avance de `ROUND_ROBIN_ENTITY`, períodos de decisión `$FB1E`/`$FB2A`, el operando `$C743`) e `IA.Nivel` (la copia de `$FAFD` a `$D16D`/`$D0C3` en `$C710`). Hay que sacarla de `matchMainLoop` con la técnica de javac de `oop-disputa.md`, y obliga a convertir a la vez las 13 rutinas por rol y la conducción, o a dejarlas como "tajadas" llamadas desde el Java, que hoy el reloj no sabe hacer (`Z80Code.call` necesita una rutina que vuelva con `RET`, y estas salen con `JP`).
2. **`IA.Perseguidor`** (`$CCC1-$CF38`, `planInterception` y el disparo sin pelota; 4 `LD A,R`) e **`IA.Poseedor`** (`$CF39-$D177`, `$D29D-$D2EA`: despeje, remate, pase, gambeta, empujar; lee `$D16D` y `$D0C3`; varios `LD A,R`). Dependen del punto 1.
3. **`IA.Apoyo`** (`$C841`, `$C9C0`, `$C9C5`) e **`IA.Marca`** (`$C794`, lee `$C7EF`).
4. **`IA.Conduccion`** (`steerTowardPositionB` `$B4B2-$B6C0`), donde terminan todas.
5. Las reanudaciones (`Arbitro`/`Reanudacion`, `$C48B-$C611`, `$C9F9-$CC8E`, `$D2EB`): están en el medio del turno.
