# Fase 11: código reescrito (P5), entradas a bucles (P6) y regiones irreducibles

Medición, 2026-12-10, rama `sirfred-1118` en `5f8b507`. Sin cambios de código. Clases: `nightly/runs/dm-f10b-b`
(12 juegos + JSW, contenido de `5f8b507`, lockstep pasado). Bomb Jack no tenía traducción reciente (la última es
`dm-b-close`, etapa B): se tradujo con esas mismas clases en `nightly/runs/dm-f11-measure` (solo traducción, **sin
lockstep**). Huellas, versiones, formas de bloque y transiciones de la grabación (pares `anterior → dirección`
distintos) por juego en `dm-f11-measure/<juego>/` (`Dump`, que carga la huella guardada y vuelve a correr la
grabación). Scripts en `dm-f11-measure/tools/`. [V] = medido; [I] = inferido.

"Usada" = la grabación llega a esa dirección desde fuera de su método (transiciones Z80, contando las partes que el
método llama). No es lo mismo que "el runtime entra por el despacho": eso solo lo midió la fase 10 (sonda) para Sir
Fred, Turbo Esprit, Emlyn, Renegade y Manic Miner.

## Resumen

- [V] **Un tercio de M1 no tiene por dónde entrar**: ningún `setNextAddress` de la clase pone esa dirección y no es
  caso de `runTranslated` (`isOwnAddress` ya no existe; `runTranslated` sin caso devuelve `false`). Sir Fred 9 de 51,
  Emlyn 31 de 57, Turbo 22 de 52, Skool Daze 8 de 96, HoH 11 de 25, Renegade 128 35 de 66, Zynaps 6 de 15, Bomb Jack
  15 de 34 (Renegade 28 de 41). Son aterrizajes que desde la fase 6 se resuelven después de la llamada y entradas
  "del emulador" que el código alcanza por etiqueta (copias de Emlyn, tablas de salto de Renegade).
- [V] **P5 hoy casi no es despacho de entrada**: lo reescrito ya corre traducido por versión (`codeHash` + versión
  en el lugar) y el emulador queda de respaldo. Lo que sí cuesta: las variantes de Emlyn (45 de 57 en M1, 23 muertas),
  los destinos de `CALL` reescritos en M3 (Sir Fred 20, Turbo 31, Renegade 128 17, Bomb Jack 11, HoH 6) y los saltos
  reescritos de Bomb Jack a `$DAE6` (9 usados).
- [V] **Los sitios mutantes sin versiones no corren en la grabación**: Sir Fred 13 de 15, Turbo 6 de 6, Renegade 128
  150 de 150, HoH 51 de 56. Los que corren (Sir Fred 2, HoH 5) corrieron siempre con un solo contenido.
- [V] **P6**: quedan 20 entradas desde otra rutina en el medio de un bucle en 8 juegos (Sir Fred 7, antes 17; Emlyn 2,
  antes 13); 11 las usa la grabación; 5 tienen un resto de vuelta de una sola salida.
- [V] **Regiones irreducibles**: 103 en 8 juegos; 76 son el bucle principal de su método; en 46 la irreducibilidad
  la pone solo el despacho de entrada. Formas: copiar 43, bandera 11, `switch` 3, trampolín 46.
- **Recomendación (parada 4):** fase 12 = 12a (casos sin entrada posible fuera del despacho), 12b (destinos de
  `CALL` reescritos con versiones fuera de `runTranslated`), 12c opcional (un solo contenido grabado = una versión).
  Se acepta como despacho: entradas del runtime usadas, P6 en bucles principales, variantes de Emlyn y Bomb Jack.

## 1. Piso de despacho: fase 0 contra hoy

| juego | M1 (`isNextPC`) | M2 (`setNextAddress`) | M3 (casos `runTranslated`) | M5 `jump` / `goOnFrom` / `codeHash` |
|---|---|---|---|---|
| Sir Fred | 583 → **51** | 610 → 48 | 138 → **84** | 8/46/37 → 6/45/36 |
| Emlyn | 318 → **57** | 438 → 26 | 126 → **27** | 26/2/50 → 26/2/50 |
| Turbo Esprit | 206 → **52** | 373 → 55 | 128 → **77** | 3/59/53 → 3/57/51 |
| Skool Daze | 721 → **96** | 781 → 112 | 143 → **116** | 61/7/7 → 59/7/7 |
| Head over Heels | 91 → **25** | 171 → 24 | 186 → **33** | 24/64/8 → 45/64/8 |
| Renegade 128 | 308 → **66** | 421 → 53 | 154 → **79** | 15/160/8 → 15/158/8 |
| Zynaps | 31 → **15** | 48 → 10 | 54 → **20** | 18/17/17 → 18/16/16 |
| Bomb Jack (sin lockstep) | 149 → **34** | 178 → 34 | 102 → **22** | 11/16/16 → 11/16/16 |
| Renegade · Manic Miner · JSW | 95 · 203 · 14 → 41 · 20 · 5 | 164 · 238 · 20 → 17 · 17 · 4 | 76 · 32 · 7 → 26 · 18 · 6 | — |

`goOnFrom` cuenta también el respaldo de `goOnAt` (10b); HoH `jump` sube por la regla de Wally (10a).

### 1.1 De qué está hecho M1 hoy

| juego | M1 | sin entrada posible | por `runTranslated`: usadas por el runtime (fase 10) | por `runTranslated`: resto | por `setNextAddress` en el código |
|---|---|---|---|---|---|
| Sir Fred | 51 | **9** (6 emulador, 3 aterrizaje) | 0 | 34 (29 aterrizaje, 4 emulador, 1 otra rutina) | 8 otra rutina (4 usadas) |
| Emlyn | 57 | **31** (23 copias de `$c0_9BBF`, 8 aterrizaje) | 2 (`FE65`, `FE5B`) | 13 (12 de las variantes: 9AFC–9B0C y 9BDC–9C97; `6078`) | 3 otra rutina (2 usadas) + 8 copias de `9AF7` |
| Turbo Esprit | 52 | **22** (16 aterrizaje, 6 emulador) | 7 (`740A`, `F92E`, `F9F5`, `FA15`, `FAFE`, `F96E`, `F8ED`) | 18 | 5 otra rutina (3 usadas) |
| Skool Daze | 96 | **8** | no medido | 84 (60 "emulador": destinos de `RET` con datos ajenos, decisión 10a; 57 nunca entran desde fuera de su método) | 4 |
| Head over Heels | 25 | **11** | no medido | 10 | 4 |
| Renegade 128 | 66 | **35** (`$9527` 15, `$9585` 8: tablas de salto) | no medido | 28 | 3 |
| Zynaps | 15 | **6** (todos en `$85E7`) | no medido | 7 | 2 (2 usadas) |
| Bomb Jack | 34 | **15** (todos en `$DAE6`) | no medido | 5 | 14 (11 destinos de `JP` reescritos, 9 usados; 3 otra rutina) |

- **Inevitable (con el runtime de hoy)** [V, fase 10]: interrupciones (`0038`, `FFFF`, `FCFC`), start, pila al
  empezar, `LD SP` que tira marcos (`6E11`, `F28F`, `840F`), desenrollados nacidos en una interrupción que nadie
  ataja (Turbo `740A`, `F9F5`, `FA15`, `F92E`), llamadas sin marco (Turbo `F96E`, `F8ED`, `FAFE`), `CALL` mutante de un
  sitio sin versiones (Sir Fred `7325`). En M1 eso es 0 en Sir Fred, 2 en Emlyn, 7 en Turbo.
- **Reducible**: los casos sin entrada posible (todos, sin tocar el runtime); los destinos de `CALL` reescritos con
  versiones en M3; los aterrizajes que deja la excepción de R2 (necesita 8d) y las ROM salvo `0038` (separar el
  vector en la huella). Los 60 de Skool Daze se quedan por la decisión 10a.

### 1.2 M3 hoy

| origen (`RT … from=`) | Sir Fred | Emlyn | Turbo | Skool Daze | HoH | Renegade 128 | Zynaps |
|---|---|---|---|---|---|---|---|
| `externalEntries` (solo o con otros) | 43 | 26 | 53 | 81 | 23 | 51 | 8 |
| `landingsOf` (sin `externalEntries`) | 28 | 0 | 21 | 25 | 8 | 24 | 11 |
| `virtualPop` solo | 9 | 1 | 2 | 10 | 0 | 4 | 0 |
| otros (`emulatedTargets`, `dynamicInvocation`) | 4 | 0 | 1 | 0 | 2 | 0 | 1 |
| **de ellos, destinos de `CALL` reescritos con versiones** | **20** | 0 | **31** | 0 | **6** | **17** | 0 |

Bomb Jack: 22 casos (16 `externalEntries`, 3 `landingsOf`, 3 `virtualPop`); 11 son destinos del `CALL` reescrito de `CCC2`.

## 2. P6: entradas desde otra rutina que caen en un bucle

| juego | en bucle (antes de P1) | usadas | anidamiento (bucles entrados por otro lado) | resto de vuelta de una salida |
|---|---|---|---|---|
| Sir Fred | **7** (17) | 2 (`E966`, `B7DB`) | 1: 2 · 2: 2 · 3: 3 | 2 (`0020` bucle de 4 instr.; `B7DB` de 20) |
| Emlyn | **2** (13) | 2 (`93CB`, `9B23`) | 2: 2 | 2 (pero bucles de 997 y 444 instr.) |
| Turbo Esprit | 4 | 2 (`B4B6`, `B513`) | 1: 4 | 0 (2, 4, 4 y 8 salidas) |
| Skool Daze | 2 | 1 (`61B8`) | 1: 2 | 0 |
| Head over Heels | 0 | — | — | — |
| Renegade 128 | 2 | 1 (`9515`) | 1: 1 · 8: 1 | 0 (18 y 58 salidas) |
| Zynaps | 1 | 1 (`86CE`) | 1: 1 | 0 (7 salidas, bucle de 479 instr.) |
| Bomb Jack | 2 | 2 (`D99B`, `E5C0`) | 1: 1 · 2: 1 | 1 (`E5C0`) |
| **total** | **20** | **11** | | **5** |

- Fuera de bucle quedan además 15: Sir Fred `7024`, `940A` (usadas), Emlyn `9B0E`, Turbo `8550`, Zynaps `85B2`, HoH
  `76BA`, `8754`, `7CCC`, Renegade 128 `6CF2`, `7121`, Skool Daze `F6AA`, `62C9` (`CALL` propio), Lords of Midnight
  `E336`, Bruce Lee `9614`, Renegade `87FC`. Todas terminan ahí o vuelven a la cabeza, salvo `7CCC`, `6CF2` y `F6AA`,
  que siguen en el medio de código al que se llega por otro lado.
- Sir Fred `$9F25` concentra 4 (`951F`, `A3AA`, `E966`, `E9F9`, en 2 y 3 bucles anidados, restos de 2 a 92
  instrucciones con 4 a 10 salidas) y `$5D01` 1 (`E81E`, 3 niveles, 13 salidas): es el bucle principal.

## 3. P5: código reescrito

### 3.1 Sitios por juego y qué cambia entre versiones

| juego | sitios mutantes (`executeMutantCode`) | con versiones: qué cambia | sin versiones | ¿corren en la grabación? |
|---|---|---|---|---|
| Sir Fred | 45 | 30: desplazamiento `IX+d` 13 · destino `CALL` 4, `JR` 2, `JP` 1 · opcode entre 2 valores 6 (`JR NZ/Z`, `ADD/SUB`, `INC B/DEC C` ×2, `RET/PUSH HL`, `RET NZ/RET`) · bit de `SET`/`BIT` (CB) 3 · mismos bytes 1 | 15 | 13 nunca (10 solo en ramas exploradas, 3 solo en la exploración estática); `7045 CALL 7325` y `706B LD DE,000F` sí, 12 veces, siempre con el mismo contenido |
| Turbo Esprit | 57 | 51: destino `CALL`/`CALLcc` 10, `JR` 6, `JP` 1 · opcode entre 2–3 valores 17 (`INC L/DEC L` 7, `NOP`/instrucción 7, `AND/XOR/OR (HL)` 2, `INC/DEC HL` 1) · bit CB 5 · `IX+d` 6 · mismos bytes 6 | 6 | nunca (`F7DA`–`F824` es texto ASCII; `A684`, `A685`) |
| Emlyn | 2 + 6 sitios de variante | `RLCA/RRCA` en `9ACE`, `9AD8`; 2 regiones de bloque × 8 variantes | 0 | sí |
| Skool Daze | 7 | bit CB 6 · `PUSH BC/RET` 1 | 0 | sí |
| Head over Heels | 64 | 8: destino `JP` 3, `CALL` 2, `JR` 1 · operando 2 | 56 | 51 nunca (`$FF99` 22, `$E0E9` 21, `$ED23` 7, `$EB56` 1); 5 sí con un solo contenido (`FFFF`, `FFF4`: 174 mil veces en el emulador; `960F`, `75A3`, `715E`) |
| Renegade 128 | 158 | 8: destino `JR` 3, `CALL` 2 · mismos bytes 3 | 150 | nunca (`$6CF1` 117, `$70E2` 22, `$A3F7` 5, …) |
| Zynaps | 16 | opcode entre 2 valores 12 · bit CB 1 · `JP` 1 · mismos bytes 2 | 0 | sí |
| Bomb Jack | 16 | destino `JP` 13 (`$D9B5` 5, `$DAE6` 8) · `CALL` 1 (`CCC2`, 11 destinos) · mismos bytes 2 | 0 | sí |

- **Por qué no tienen versiones** [V]: la huella no ve otro contenido. El sitio queda mutante porque la exploración
  simbólica escribió sobre él (`SymbolicExecutionAdapter.findMutantCode`, con registros que la grabación nunca tuvo) o
  por un `LD (nn)` con destino fijo (Sir Fred `B92C`/`B940` `LD (706B),A`, `B932`/`B93B` `LD (7046),HL`, que corren
  pero no cambian lo que se ejecuta). En la mayoría el código ni corre en la grabación.
- Lo que pedía el brief ("unos 42 sitios de Sir Fred y 40 de Turbo sin versiones") no se ve en `5f8b507`: son 15 y 6.

### 3.2 Regiones de bloque (variantes `$cN_`)

| región | variantes | qué cambia | entradas | casos M1 hoy |
|---|---|---|---|---|
| Emlyn `9AFB`–`9B0D` (18 bytes; plantilla `9AF7`–`9B1C`) | 8 | anillo de `LD (HL),n; INC H` con un `INC L`/`DEC L` de 1 byte en otro lugar: las 8 son rotaciones y los límites de instrucción se corren | sitios `9AF7`, `9AFB`, `9B0D` × 8; `9AFC`, `9AFF`, `9B02`, `9B05`, `9B09`, `9B0C` (instrucciones de alguna rotación) | 6 en `$9AF7` (sin uso) + 1 por copia `$cN_9AF7` (8, desde el sitio `9B0D`) |
| Emlyn `9BDA`–`9BFC` (34 bytes; plantilla `9BBF`–`9C1D`) | 8 | código armado con fragmentos: prefijo (`LD A,C; JP 9BDF` o `LD H,FD; LD A,(HL); LD L,…`), `LD H,L`/`LD H,A`, y desplazamiento (`ADD HL,HL; RLA` ×2 o ×4, `RRA; RR H; RR L; JP 9C8F/9C97`): opcodes, largos y destinos de salto | sitios `9BBF`, `9BEA`, `9BFC` × 8 | 30 en `$c0_9BBF`: **23 sin entrada posible** (`E02B`…`E2E4`, entradas a las copias que el sitio alcanza por etiqueta), 6 sin uso (`9BDC`…`9C97`), `9B23` (otra rutina, usada) |
| Sir Fred `8813`, `9F62`, `A2D9` (3 bytes c/u) | 2 | la instrucción se reemplaza por `RET` (`C9`): cambia opcode y largo | 1 sitio c/u | `9F62` en `$9F25`; `400C` (la copia) sin entrada posible |

- [V] Las ideas del brief contra esto: **operando leído de memoria** ya existe (`varying`; Emlyn 25, Turbo 20 sitios
  de tipo `OPERAND`). No cubre el desplazamiento de `IX+d`/`IY+d`: `CodeVersions.operandOffsets` no lo cuenta y
  `OpcodeReferenceVisitor.visitMemoryPlusRegister8BitReference` lo fija como constante (Sir Fred 13, Turbo 6 sitios).
  **`if` sobre el byte** ya es lo que hacen las versiones en el lugar (`codeHash` == versión → la versión traducida);
  queda solo el respaldo del emulador para contenido no grabado. **Salto con destinos conocidos**: los `JP`/`JR`
  ya van al destino de cada versión (10b); los `CALL` también, pero sus destinos siguen como casos de M3 (tabla 1.2)
  aunque el respaldo nunca puede ejecutar un `CALL` grabado (el hash cubre la instrucción entera). **Achicar la
  región**: en Emlyn no alcanza, porque lo que cambia son límites de instrucción y saltos, no un byte.
- **Bomb Jack `$D9B5`** [V]: 5 `JP nn` reescritos (`DA0F` 4 destinos, `DA36` 2, `DA65` 3, `DA8A` 3, `DAAA` 4) más 8 en
  `$DAE6`; los destinos son bloques del bucle de `$DAE6` (una tabla desenrollada `DAE6`–`E645`, 78% del método).
  Hoy `$D9B5` se parte en los sitios y cada versión salta por dirección a `$DAE6`: 28 casos ahí, 15 sin entrada
  posible, 9 usados. Es la forma P6 elegida por código reescrito; en la fuente es un salto calculado de 2–4 destinos
  al medio de un bucle.

## 4. Regiones irreducibles (para el plan de la fuente)

| juego | regiones | bucle principal (≥ 50% del método) | entradas: despacho / código / aterrizaje / cabeza | usadas | solo por el despacho | quedan tras 12a | copiar · bandera · `switch` · trampolín |
|---|---|---|---|---|---|---|---|
| Sir Fred | 13 | 12 | 51 / 24 / 3 / 10 | 25 de 88 | 7 | 11 | 7 · 1 · 0 · 5 |
| Emlyn | 18 | 15 | 46 / 52 / 0 / 13 | 40 de 111 | 11 | 18 | 5 · 9 · 1 · 3 |
| Turbo Esprit | 25 | 17 | 46 / 37 / 24 / 10 | 65 de 117 | 9 | 22 | 10 · 0 · 1 · 14 |
| Skool Daze | 11 | 5 | 91 / 38 / 2 / 5 | 37 de 136 | 5 | 9 | 5 · 0 · 0 · 6 |
| Head over Heels | 14 | 10 | 19 / 16 / 0 / 10 | 26 de 45 | 5 | 13 | 8 · 0 · 1 · 5 |
| Renegade 128 | 9 | 6 | 50 / 52 / 3 (1 + 2 continuaciones de código mutante) / 6 | 48 de 111 | 1 | 8 | 1 · 0 · 0 · 8 |
| Zynaps | 7 | 6 | 15 / 7 / 0 / 4 | 14 de 26 | 5 | 7 | 4 · 0 · 0 · 3 |
| Bomb Jack | 6 | 5 | 34 / 9 / 0 / 4 | 26 de 47 | 3 | 6 | 3 · 1 · 0 · 2 |
| **total** | **103** | **76** | 352 / 235 / 32 / 62 | | **46** | **94** | **43 · 11 · 3 · 46** |

- Región = parte cíclica que queda al sacar las vueltas naturales (`irreducible.py`); entradas = bloques con
  predecesor afuera. "Solo por el despacho": a lo sumo una entrada que no es caso de M1.
- Forma: 2 entradas y copia ≤ 8 instrucciones Z80 → copiar; 2 entradas, más → bandera; ≥ 3 entradas que se siguen en
  ciclo → `switch`; el resto → trampolín. Las copias de 2 entradas son chicas: Sir Fred 1–7 instr. (una de 17), Turbo
  1–6, HoH 1–5, Zynaps 1–7; las 8 copias `$cN_9AF7` de Emlyn piden 9 (bandera).
- Las grandes, todas bucle principal: Sir Fred `$9F25` (95% de 28,9 KB, 49 entradas: 36 despacho, 5 sin entrada
  posible), `$5D01` (91%, 12); Emlyn `$BA29` (81% de 32 KB, 41: 33 de código), `$c0_9BBF` (86%, 29: 23 sin entrada
  posible); Turbo `$EF87` (77%, 3), `$E0F0` (93%, 15: 10 sin entrada posible), `$A368` (90%, 25: 16 aterrizajes);
  Renegade 128 `$844F` (40%, 33: 22 de código); Zynaps `$85E7` (97%, 11: 6 sin entrada posible).
- [I] Para la fuente: casi la mitad de las regiones son irreducibles solo por el despacho, y las grandes son bucles
  principales con muchas entradas. Copiar sirve para las chicas; para las principales la forma es la bandera o el
  `switch` local de la idea, o el trampolín cuando hay entradas de código cruzadas (Emlyn `$BA29`, Renegade 128).

## 5. Opciones del brief contra los números

| opción | dónde aplica | qué baja | veredicto |
|---|---|---|---|
| P5: operando de memoria (`varying`) | ya aplicado a `OPERAND`; falta `IX+d` (Sir Fred 13, Turbo 6) | M5: `codeHash` y respaldo −13 / −6; M1/M3 nada | opcional |
| P5: `JP`/`CALL` reescrito como salto calculado | `JP`/`JR` hecho (10b); `CALL` con versiones: destinos en M3 | M3 Sir Fred −20, Turbo −31, Renegade 128 −17, Bomb Jack −11, HoH −6 | **sí (12b)** |
| P5: `if` sobre el byte | ya lo hacen las versiones en el lugar | nada nuevo | no |
| P5: achicar la región | Emlyn: cambian límites de instrucción y saltos | nada | no |
| P5: un solo contenido grabado como versión | Sir Fred `7045`, `706B`; HoH `FFFF`, `FFF4`, `960F`, `75A3`, `715E` | M3 Sir Fred −1 (`7325`, usado); emulador fuera de 174 mil pasos de HoH | opcional (12c) |
| P6: copia del esqueleto del bucle | 5 con una salida; solo Sir Fred `0020` (4 instr.) y `B7DB` (20) son chicos | M1 Sir Fred −2 | no por ahora; al plan de la fuente |
| P6: etiqueta al principio (forma aceptada) | las otras 15, casi todas en bucles principales | — | aceptar |
| (nuevo) casos sin entrada posible | 9 / 31 / 22 / 8 / 11 / 35 / 6 / 15 (+ Renegade 28, Manic 3, JSW 1) | M1 −137 en los 8; 9 regiones irreducibles menos | **sí (12a)** |

## 6. Recomendación para la parada 4

**Fase 12** (cada una con su test en rojo y su contador):

1. **12a. Ningún caso de despacho sin entrada.** Un método despacha al principio solo direcciones que `runTranslated`
   tiene o que un sitio de otro método pone con `setNextAddress`. Es el pendiente anotado en la 10b (los 31 de Emlyn),
   medido ahora en todos los juegos. Dueño: el conjunto que alimenta `RoutineBytecodeGenerator.entriesOf`; se achican
   sus productores: aterrizajes que ataja el marco después de la llamada (Turbo 16, Emlyn 8, Skool 7, HoH 5, Sir Fred
   3, Renegade 128 4, Manic Miner 3), entradas "del emulador" que el código alcanza por etiqueta: copias de regiones
   reescritas (Emlyn 23, Sir Fred `400C`), destinos de tablas de salto y de saltos reescritos dentro de la misma rutina
   (Renegade 128 31, Renegade 25, Bomb Jack 15, Turbo 6, HoH 6, Zynaps 6, Sir Fred 5). Contador: M1 Sir Fred 51 → 42, Emlyn 57 → 26, Turbo 52 → 30, Skool 96 → 88, HoH 25 → 14,
   Renegade 128 66 → 31, Zynaps 15 → 9, Bomb Jack 34 → 19. Sin cambio en el runtime.
2. **12b. Destinos de `CALL` reescritos fuera de `runTranslated` cuando el sitio tiene versiones.** El respaldo del
   emulador solo corre contenido no grabado, y un `CALL` grabado nunca lo es. Quedan los de sitios sin versiones
   (`7325`). Contador [I, cota: algunos pueden tener además otro origen]: M3 Sir Fred 84 → 64, Turbo 77 → 46, Renegade 128 79 → 62, HoH 33 → 27, Bomb Jack 22 → 11.
   Dueño: `CodeVersions` (ya separa los `CALL` en `successors()` desde la 10b) y `emulatedTargets()`.
3. **12c (opcional).** Instrucción mutante que corrió con un solo contenido: ese contenido es su versión (se traduce en
   el lugar, el emulador queda de respaldo). Contador: M3 Sir Fred −1; saca a HoH `FFFF`/`FFF4` del emulador.

**Se acepta como despacho:**

- Entradas del runtime usadas: interrupciones, start, pila al empezar, `LD SP` que tira marcos, desenrollados que nadie
  ataja (Turbo), llamadas sin marco.
- P6: las 20 entradas desde otra rutina en bucle; las de bucles principales (Sir Fred `$9F25`/`$5D01`, Emlyn `$BA29`,
  Zynaps `$85E7`) con la etiqueta al principio.
- P5: variantes de Emlyn (después de 12a, 22 casos: 6 + 8 de `9AF7`, 7 de `9BBF`, `9B23`) y los saltos reescritos de
  Bomb Jack a `$DAE6` (11 casos, 9 usados).
- Conservadores que necesitan otra decisión: la excepción de R2 (8d, 27 casos en la fase 10), las entradas a la ROM
  salvo `0038` (Sir Fred 11, Emlyn 3), y los 60 destinos de `RET` con datos ajenos de Skool Daze (decisión 10a; 57 nunca
  entran desde fuera de su método en la grabación).

**Piso esperado después de 12a + 12b** [I]: M1 Sir Fred 42, Emlyn 26, Turbo 30; M3 Sir Fred 64, Emlyn 27, Turbo 46.

## 7. Dudas

- "Usada" en las tablas 2 y 4 sale de transiciones Z80, no de una sonda del despacho; para las copias de variantes
  (direcciones relocalizadas) no distingue cuál copia corrió.
- Bomb Jack se midió sin lockstep.
- 12a tiene que decidir dónde se conoce "quién pone esta dirección": los sitios de otros métodos se generan después
  del despacho del método. La medición es sobre la clase terminada.
