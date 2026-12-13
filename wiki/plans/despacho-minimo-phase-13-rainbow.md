## Phase 13 Complete: Rainbow Islands vuelve a pasar (destinos grabados en las copias de regiones reescritas)

Desde b5a7376 `runTranslated` ya no tiene los destinos de los `JP (HL)` y `RET` grabados (`dynamicInvocation`): cada sitio los tiene que alcanzar en el lugar. Las copias de bancos (`translateBankedCode`) copiaban esos destinos a la dirección reubicada del sitio, pero las copias de regiones reescritas (`translateCodeVariants`) no. En Rainbow Islands el `JP (HL)` de la copia `$c0_EDA1` quedaba sin destinos, iba a `jump(var)` y el run time no tenía método para EB75: el lockstep paraba en el cuadro 373 (antes de b5a7376 llegaba a 136288).

**Files changed:**
- `translator/.../bytecode/RealCodeBytecodeCreationBase.java` (+6 −1, neto +5): `carryRecordedTargets(CodeVariant)` lleva los destinos grabados de cada instrucción de la copia a su dirección reubicada; la usan `translateCodeVariants` (antes de explorar las copias) y `translateBankedCode` (reemplaza la línea que hacía lo mismo, así hay un solo dueño).
- `translator/src/test/.../RecordedProgramTests.java` (+11): un test.

**Reuso:** la línea que ya existía en `translateBankedCode`, ahora método; `CodeVariant.hasInstructionAt` y `CodeVariant.relocated`.

**Los destinos no se reubican:** en el run time el registro tiene la dirección original (el `LD HL,nn` de la copia no se reubica, solo `JP`/`CALL` absolutos), así que la comparación del sitio es contra la original. Si el destino cae dentro de la región, el método de la dirección original despacha a la copia por el hash del contenido (`codeVariantsAt`).

**Test:** `aJumpThroughARegisterInACopyOfRewrittenCodeGoesOnAtTheTargetTheRecordingSaw`: 8100 (`NOP NOP NOP INC A RET`) se llama, un LDIR le copia `LD HL,8300; JP (HL); RET` encima y se llama de nuevo; 8300 es `INC C; RET`. Rojo: `IllegalStateException: no translated routine at 8300` (`$c1_8100` hacía `jump(HL)` directo). Verde: `$c1_8100` compara HL con 0x8300 y llama a `$8300`. Una primera forma con la región de 4 bytes no reproducía: el `JP (HL)` quedaba fuera de la parte variable (8100-8103) y no se copiaba.

**Verificación** (`runs/dm-ri` contra `runs/dm-f12e2`, junto con la clave de footprint de 5b7aaa4/bef9a76):
- Los 12 juegos, JSW y Bomb Jack: mismos cuadros, clases byte a byte iguales y mismos casos `RT`.
- Rainbow Islands: cuadro 136288 (rzx finished). `runTranslated` 50 casos (176 en `dm-f8a0`, antes de b5a7376).
- Batería: OK (410 tests).
