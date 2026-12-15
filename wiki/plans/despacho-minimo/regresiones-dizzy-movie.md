# Despacho mínimo: regresiones de Dizzy y Movie en `dm-final`

- Corrida que las encontró: `runs/dm-final` (HEAD `ac0a255`). Dizzy 129800 → 236, Movie 55354 → 1442.
- Bisección con una corrida por commit (`runs/rg-<commit>`): worktree en el scratchpad, `mvn -o test-compile` del reactor
  (nada instalado en `~/.m2`), `prepare.sh` con `TRANSLATOR=<worktree>`, `game.sh`. El arnés se validó con `dfb1451`
  (Movie 55354, igual que `dm-f8a0-b`).

## 1. Bisección

| commit | dizzy | movie |
|---|---|---|
| `dfb1451` | - | 55354 |
| `b93035f` | - | 55354 |
| `07ae1ea` | - | 55354 |
| `4c8099b` (8c2) | - | 2, `no translated routine at E5D5` |
| `f1aef95` | 129800 | 2, ídem |
| `b5a7376` (10a) | 169, `no translated routine at D48E` | 2, ídem |
| `5f8b507` | 169, ídem | 2, ídem |
| `7196a76` (12a) | 169, ídem | 2, ídem |
| `47f9fec` | 169, ídem | - |
| `ada525e` | 236 | - |
| `f46cfe1` (12d) | 236 (la de `dm-final`) | 1442 (la de `dm-final`) |
| `3624255` (12e) | 236 | 1442 |
| `ac0a255` | 236 | 1442 |

- **Movie: primer commit malo `4c8099b`.** Lo que se ve cambia en `f46cfe1` (de cuadro 2 a 1442) porque el bucle de
  ejecución pasa a seguir en el emulador (`goOnFrom`) donde antes fallaba con `untranslated`; la causa es la misma.
- **Dizzy: primer commit malo `b5a7376`.** Desde `ada525e` el código mutante sigue en el emulador en vez de fallar en el
  cuadro 169, y la falla aparece después, en el 236.

## 2. Movie: un `LD SP` sobre otra pila tomado por reset

- `F29B` guarda la pila en el operando de `F523` (`LD (F524),SP`); `F4EF LD SP,842C` lleva el SP a una tabla de datos que
  se lee con `POP` (y donde también se llama, `F3FF CALL F529`), y el bucle `F4E8..F521` vuelve a `F4EF` con SP=842A;
  `F523 LD SP,nn; RET` pone la pila de vuelta (93FA) y vuelve a `F62F`.
- `4c8099b` anota en `recordedResets` todo `LD SP,nn` que sube el SP menos de 200 bytes fuera de un guardado: `F4EF`
  (842A → 842C) entra. Con eso el generador hace de `F4EF` un reset que suelta todos los marcos
  (`unwind(F4F2, $F4F2)` en `$F4E8`). En el juego los marcos de la pila verdadera (93xx: `$F088`, `$EC29`, ... o
  `$6F97`, ..., `$E56E`) siguen vivos.
- En `dm-final` la pila Java en `F29F` es la misma que en `dm-b-close` hasta el cuadro 1138; desde el 1196 `$F4F2` corre
  desde el bucle de ejecución, sin nadie debajo. En el 1442 la vuelta de `F523`/`F526` a `F62F` ya no tiene el marco que
  la espera: `$F62F` entra por `runTranslated`, `$F29B` hace el `POP` de `F62F` dentro del método y la pila queda dos
  bytes abajo (`SP below z80 before $f62f java=93fa z80=93fc`), hasta el `POP HL` de `F733`.

**Arreglo** (`StackAnalyzer.droppingReturnAddresses`): una subida cuyo marco vivo más cercano está a más de 2000
bytes por arriba es de otra pila (datos leídos con `POP`, como en Movie) y no deja nada atrás: el sitio va a
`raisesAnotherStack` y nunca a `recordedResets`, aunque otra pasada (un fork, o la primera vez, sin marcos) lo vea sin
marcos arriba. `learnFrom` lleva ese conjunto como los demás. El reset de Emlyn (`6E0E`, marcos pisados justo arriba
o ninguno) sigue igual.

- Test rojo → verde: `RecordedProgramTests.aStackPointerRaisedOverDataReadThroughPopUnwindsNothing` (sin el arreglo,
  `unwind(0x801B, ...)` y la traducción cae al emulador). Sigue verde
  `aStackResetOverWordsTheGameOverwroteDropsTheFramesItLeavesBehind`.
- Hizo falta la segunda mitad (no hacer volver el sitio): con solo la condición de distancia, una de las ~4000 pasadas
  por `F4EF` no tenía ningún marco vivo arriba (`above none`, medido con un `StackAnalyzer` instrumentado), y con eso
  bastaba. Test: `aForkThatSeesNoFrameAboveARaiseOverAnotherStackDoesNotMakeItAReset` (un fork que trae el sitio como
  reset no lo vuelve a poner; rojo sin `recordedResets.removeAll(raisesAnotherStack)` en `learnFrom`).

## 3. Dizzy: la vuelta del reset de `F877` ya no tiene entrada

- `F877`: `DI; LD (FDFE),0038; LD SP,5BFD; EXX; EI; RET`. El `RET` de `F886` toma `D252` de 5BFD y suelta todos los
  marcos (`[$F877, $D255, $F85B, $F85A, $FDFD, $F7AE, $F83D]` en el cuadro 169).
- Hasta `f1aef95`, `D252` era caso de `runTranslated` (`RT D252 from=externalEntries,dynamicInvocation`).
  `b5a7376` deja de juntar `dynamicInvocation` en `runTranslated` salvo para `shiftedReturns`, `abandoningRets` y
  `stackSwitches`; este `RET` no es ninguno de esos, y `D252` desaparece (`dm-final` tiene 7 casos: 38 DD6C E0B4 E192
  EAF1 EB3F F7AB; `dm-b-close` tenía 33).
- Sin la entrada: hasta `7196a76` el bucle de ejecución hace `jump` y falla en el cuadro 169; desde `f46cfe1` hace
  `goOnFrom(D252)` y **el juego entero corre en el emulador** desde ahí (todo `runTranslated` da falso salvo esos 7).
  En el cuadro 236 el emulador hace `F88B CALL F9B4`; `F9B4` saca su retorno para indexar una tabla de saltos y el
  casillero (`F89D POP HL; RET`) vuelve del que llamó (a `F7AB`). `executeMutantCode` volvía a `F88E` porque, cuando el
  SP no quedaba donde lo dejó el `CALL`, seguía en el retorno de todos modos.

**Arreglo hecho, parcial** (`SpectrumApplication.executeMutantCode`): si el llamado volvió con el SP por encima de su
marco, el `CALL` devuelve -1, como un `RET`, y el que lo corre hace el `POP` que queda. Test rojo → verde:
`SpectrumApplicationTest.aCallWhoseTargetPopsItsReturnReturnsOneLevelUp`. Con esto Dizzy llega a 129800, **pero corriendo
en el emulador**: medido con `-DstacksAt=0xD571 -DjavaStackFrom=300`, las 3083993 pasadas por `D571` tienen la pila Java
vacía. El lockstep no lo ve (no mira el anidamiento Java).

**Lo que falta, para decidir:** que la vuelta de un `RET` tras un `LD SP` que suelta todos los marcos sea entrada del
tiempo de ejecución, como lo era antes de 10a. Opciones:

1. En `RoutineManager`, agregar a `runTimeEntries` los `dynamicInvocation` de los `RET` de las rutinas con `ldSpReset`
   (la forma de F877). Chico y local; vuelve a sumar un caso por cada vuelta de ese tipo.
2. Que el `unwind` del reset entregue el método al bucle (como `unwind(nextPC, goOn)` de 12d) cuando el destino del
   `RET` está grabado: sin búsqueda por dirección, pero el destino sale de la memoria en tiempo de ejecución y puede
   haber más de uno.
3. Dejarlo en el emulador (lo que hay ahora). No es una traducción de Dizzy.

**Hecho: opción 1** (2026-12-15). En la grabación `F877 LD SP,5BFD` no es un `recordedReset` (salta más de 2000 bytes):
el `RET` de `F886` queda en `abandoningRets` como `UNKNOWN_STACK` (`Facts`: `F886->Abandon(sp 5BFD UNKNOWN_STACK)`,
`dynamicInvocation F886->D252`). Por eso la regla no mira rutinas con reset sino ese tipo de abandono:
`RoutineManager.planEntries` pasa los destinos de los `RET` `UNKNOWN_STACK` por `enteredByTheRunTime` (+1 línea).

- Test rojo → verde: `RecordedProgramTests.theReturnAfterAStackResetThatDropsEveryFrameIsEnteredByTheRunTime`.
- Casos de `runTranslated` (M3) de Dizzy: 7 → 11 (`D252`, y `D2C9`, `D3B9`, `F877` por `landingsOf` de las rutinas
  que el tiempo de ejecución entra).
- Dizzy 129800 traducido: con `-DstacksAt=0xD571 -DjavaStackFrom=300` las 31537319 pasadas por `D571` tienen la pila
  Java `[$D56E, $D563, $F877, $D252]`, ninguna vacía.
- **El arreglo de `executeMutantCode` sobra**: sin él (`runs/rg-fix6b`) Dizzy da lo mismo (129800, misma pila Java).
  Se sacó junto con su test.

## 4. Saboteur 2

4685 → 2801 en `dm-final`, 2801 también con los dos arreglos. Es `StackOverflowError`
(`$88A8 → $98FD → $9891` en ciclo, desde `returnTo → $EAAA`), el mismo tipo de falla que en `dm-b-close` (4685): la
pila Java crece sin volver. No es la misma causa que las dos de arriba.

## 5. Verificación

`runs/rg-fix5`: árbol de trabajo sobre `ac0a255` con los dos arreglos; Dizzy, Movie, Saboteur 2 y los 13 juegos de
`runs/dm-ri`, solo bytecode. Batería: `OK (416 tests)`.

| juego | dm-ri / dm-final | rg-fix5 |
|---|---|---|
| dizzy | 236 (dm-final) | 129800, en el emulador desde el cuadro 169 (sección 3) |
| movie | 1442 (dm-final) | 55354 |
| saboteur2 | 2801 (dm-final) | 2801 |
| emlyn | 71451 | 71451 |
| sirfred | 21576 | 21576 |
| turboesprit | 36888 | 36888 |
| dynamitedan | 52879 | 52879 |
| lordsofmidnight | 42451 | 42451 |
| renegade | 29994 | 29994 |
| manicminer | 67812 | 67812 |
| brucelee | 31264 | 31264 |
| headoverheels | 174364 | 174364 |
| renegade128 | 111690 | 111690 |
| zynaps | 75680 | 75680 |
| skooldaze | 133033 | 133033 |
| rainbowislands | 136288 | 136288 |

Todos los que pasan terminan en `rzx finished`.

### 5b. Verificación con la opción 1 (2026-12-15)

`runs/rg-fix6b`: árbol de trabajo sobre `ac0a255` con el arreglo de Movie, su test de `learnFrom` y la opción 1 para
Dizzy, **sin** el arreglo de `executeMutantCode`; Dizzy, Movie y los 13 juegos de `runs/dm-ri`, solo bytecode.
Batería: `OK (417 tests)`. Todos con los mismos cuadros que `rg-fix5` (Dizzy 129800, Movie 55354, Emlyn 71451, Sir
Fred 21576, Turbo Esprit 36888, Dynamite Dan 52879, Lords of Midnight 42451, Renegade 29994, Manic Miner 67812,
Bruce Lee 31264, Head over Heels 174364, Renegade 128 111690, Zynaps 75680, Skool Daze 133033, Rainbow Islands
136288), todos `rzx finished`. `runs/rg-fix6` (lo mismo con el arreglo de `executeMutantCode`, batería 418) dio igual.
