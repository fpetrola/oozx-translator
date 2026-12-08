## Phase 9 Complete: `runTranslated` con un solo lugar por dirección

Cada caso de `runTranslated` que es una dirección del medio de una rutina llama al método que esa dirección ya tiene (`$X() { setNextAddress(X); $R(); }`, el envoltorio que `StateBytecodeGenerator.translate` crea para `externalEntries`, `dispatchedEntries` y `emulatedTargets`), en vez de repetir `setNextAddress(X); $R()`. Los comienzos de rutina siguen con `enterThrough`: el de una cabeza da `$R()` o `runJumps(R)`, y el de una parte da `setNextAddress(P); $cabeza()`, porque el método propio de la parte no sigue en la cabeza al volver. Los 8 juegos y JSW pasan con los mismos cuadros.

**Files created/changed:**
- `bytecode/.../generators/StateBytecodeGenerator.java` (0: +3 por la regla; −3 sacando el `if (true || !routine.toString().contains("{7D9E:DE53}"))` muerto que envolvía a `generate()`)
- `translator/src/test/.../RecordedProgramTests.java` (+1: una afirmación en un test que ya existía, renombrado)
- **Neto de código:** 0 líneas.

**Functions created/changed:**
- `StateBytecodeGenerator.translate`, el armado de `runTranslated`: si la dirección no es el comienzo de su rutina (`findRoutineAt(a).getEntryPoint() != a`) el caso invoca `createLabelName(a)`. Toda clave del medio en `context.methods` sale del bucle de envoltorios (es el único que pide un método por una dirección que no es comienzo), así que ese método existe siempre.
- Reuso: `RoutineBytecodeGenerator.createLabelName` (el mismo nombre que le dio `getMethod` al envoltorio) y `enterThrough`, que queda para los comienzos y para armar los envoltorios.

**Tests created/changed:**
- `theLandingOfAStackResetThatDropsAReturnIsEnteredByNumberThroughItsOwnMethodOnly` (antes `…CanBeEnteredByNumber`, el caso de Wally 8185): 8054 es una entrada del emulador en el medio de 8050 a la que no llega ningún código traducido. Afirma, sobre el bytecode, que `setNextAddress(0x8054)` aparece una sola vez en la clase. Rojo: `expected:<1> but was:<2>` (el envoltorio `$8054` y el caso de `runTranslated`).
- Primero se probó con `aPushedContinuationInsideAnotherRoutineIsEnteredThere` (8043) y dio 3: además del envoltorio y del caso, `$8010` hace `setNextAddress(8043); $8040()` al tomar la continuación. Ese sitio no es de `runTranslated` y la fase no lo toca (ver Riesgos), así que el test quedó en el caso de Wally.
- Esperados cambiados: ninguno. Los textos esperados no muestran `runTranslated` (`ManualBytecodeGenerationTest.withoutDispatch` lo saca).

**Verificación** (`runs/dm-f9-a` contra `runs/dm-f3-a`, `compare-runs.py`):
- **Lockstep:** los 8 juegos dan los mismos cuadros (Sir Fred 21576, Turbo Esprit 36888, Emlyn 71451, Dynamite Dan 52879, Lords of Midnight 42451, Renegade 29994, Manic Miner 67812, Bruce Lee 31264). JSW pasa. Las líneas `RT`/`LOOP`/`CUT`/`ENTRY` de Sir Fred son las mismas.
- **Contadores:**

  | Juego | M1 | M2 total | M2 en `runTranslated` | M3 | Métodos | Método más grande |
  |---|---|---|---|---|---|---|
  | Emlyn | = 76 | 159 → 93 | 66 → 0 | = 110 | = 1423 | = 33588 `$BA29_body` |
  | Sir Fred | = 120 | 231 → 167 | 74 → 10 | = 134 | = 938 | = 17368 `$9F25_body` |
  | Turbo Esprit | = 84 | 189 → 130 | 64 → 5 | = 127 | = 750 | = 16352 `$8937` |
  | Renegade | = 49 | 107 → 67 | 44 → 4 | = 73 | = 291 | = 7620 |
  | Manic Miner | = 31 | 62 → 31 | 31 → 0 | = | = 70 | = 22537 |
  | Bruce Lee | = 27 | 52 → 29 | 24 → 1 | = | = 121 | = 17816 |
  | Dynamite Dan | = 19 | 39 → 23 | 16 → 0 | = | = 157 | = 8717 |
  | Lords of Midnight | = 5 | 10 → 7 | 3 → 0 | = | = 263 | = 14313 |
  | JSW | = 6 | 12 → 6 | 6 → 0 | = | = 42 | = 17611 |

  - El plan estimaba Sir Fred −49 y Emlyn −81 sobre otra base; acá da −64 y −66.
  - Los `setNextAddress` que quedan en `runTranslated` (Sir Fred 10, Turbo Esprit 5, Renegade 4, Bruce Lee 1) son comienzos de partes. Ninguna de esas direcciones tiene envoltorio: ninguna dirección tiene a la vez un envoltorio y un caso con `setNextAddress`.
  - Ningún otro contador cambia (M3, `jump`, `unwind`, chequeos de unwinding, `switch`, `goto_w`, regiones irreducibles, intentos).
  - La clase crece entre 10 y 198 bytes: cada caso nombra un método distinto y eso suma entradas al pool de constantes.
- **Profundidad:** Sir Fred igual. Emlyn igual salvo el primer tramo, que tiene una sola muestra (hasta el cuadro 2): mínimo 1 → 2. Es el marco del envoltorio: la grabación empieza en FE65, en el medio de FE61, y ahora se entra por `$FE65` → `$FE61` (`STACK sp ffe3 $FE61 < $FE65`). Los tramos siguientes no cambian.
- **Batería:** 368/0.
- **cerco:** `bytecode` da la misma salida que en la fase 3, sin hallazgos nuevos. `translator`, que solo cambió en un test, da 1156 hallazgos viejos y ninguno en `RecordedProgramTests`.

**Cambios fuera de la letra del plan:**
- La regla no vale para todos los casos: los comienzos de partes siguen entrando por la cabeza con `setNextAddress`. Llamar al método de la parte la correría sin volver a la cabeza.
- Se sacó el `if (true || …)` muerto de `translate` para compensar las líneas.

**Riesgos:**
- Cada entrada del emulador en el medio de una rutina deja un marco de Java más (el del envoltorio) mientras corre esa rutina. Es un marco por entrada y se suelta al volver. En Emlyn sube el mínimo del primer tramo (1 → 2), y la regla 5 dice que no tiene que subir. **Esta excepción espera que Fernando la acepte.**
- Un lugar por dirección queda incompleto. Hay sitios dentro de las rutinas que hacen `setNextAddress(X); $R()` aunque exista `$X`: Sir Fred unos 70, Turbo Esprit unos 25, Renegade unos 16 (cuenta aproximada sobre `javap`). Pasa porque los envoltorios se crean después de `generate()`. Mandarlos por `$X` no es un arreglo barato:
  - suma un marco de Java por cada llamada (M6, regla 5);
  - pierde el encadenado de `runJumps`. `invokeTransformedMethod` deja `entry = jumpLabel`, así que `chain` es falso, y el `int` que devuelve `runJumps` se pierde en un envoltorio `void`.
  
  Es una decisión de M2 contra M6 que tiene que tomar Fernando.

**Review Status:** pendiente.

**Git Commit Message:**
```
feature: Enter middle addresses by their method

- runTranslated calls the method an address in the middle
  already has instead of repeating setNextAddress
- Routine starts and part entries still enter through the head
- Remove a dead always-true condition around generate()
```
