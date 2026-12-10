# Despacho mínimo: `LD SP,nn` sin marca (opción C para R4)

Investigación de solo lectura, 2026-12-09, rama `sirfred-1118` (HEAD `b93035f`), corrida `nightly/runs/dm-f8b-b`.
[V] = verificado (código, grabación, lockstep); [I] = inferido.

Herramientas: SkoolKit 10 (`rzxplay.py` con un `trace_exec` propio que anota cada `LD SP` ejecutado: SP viejo, SP
nuevo y las palabras que deja atrás) y `sna2skool.py` para el desensamblado. Scripts y salidas en
`/tmp/claude-1000/s/131919477303/scratchpad/ldsp/` (`spt2.py`, `*.out`). SkoolKit pierde la sincronía en Emlyn en el
cuadro 14642, antes de que 6E0E corra, así que Emlyn 6E0E se midió con el lockstep (`dm-f0-base/depth-check`,
`-DstacksAt=28174`, bajo el lock de JVM): `em-lock.txt`.

## 1. Por qué 6E0E, 93CC y D96D no quedan marcados

Hoy solo hay dos caminos que marcan un `LD SP` como POP virtual [V]:

1. `RoutineFinder` (exploración) escucha `StackListener.droppingReturnValues`, que sale de
   `StackAnalyzer.visitingLd` → `droppingReturnAddresses(old, new)` **solo si** `distance(old,new) < 200`,
   `!repointing` y hay en `[old,new)` una `Entry` con `returnAddress && pc != -1`.
2. `RoutineManager.planPoppedReturns` usa hechos de la grabación (`poppedCallSites`), pero esos solo los llena
   `takeReturn` (POP / EX (SP)): ningún `LD SP` llega ahí.

En la grabación (`Source.RECORDING`) `droppingReturnAddresses` corre igual, pero lo único que produce es `lastEvent`,
que nadie escucha durante la grabación, y `stackResetTo`/`returnsDropped`: **no queda ningún hecho** [V]. Por eso
`Facts` no muestra nada en 6E0E.

Condición que falla en cada sitio:

| sitio | qué es | exploración | grabación |
|---|---|---|---|
| 6E0E `LD SP,DC61` (+ `JP 5F84` en 6E59) | vuelta al menú | SP de la exploración ≈ FFDx–FFEx (en 93CC la exploración tiene SP FFE5 y la grabación DC5D): `distance > 2000` → rama "cambio de pila", sin `saved` ni repositorio activo, solo `stackResetTo`; no sale ningún evento [I] | SP DC5D → DC61 (`distance` 4) [V], pero las dos palabras que deja son **datos** (`0000 003F`, las tres veces: cuadros 19685, 37104, 55111) [V]: el juego escribió encima de los retornos del menú, `forgetOverwritten` borró esas `Entry` y `dropped == null` [I]. Aunque hubiera retornos, no se graba nada |
| 93CC `LD SP,0000` | comienzo de partida: `LD (924B),SP; DI; LD SP,0` | `saved` y `distance > 2000` → `beginUsingStackAsRepository` (en el log), cerrado en 953C [V] | DC5D → 0000 una vez [V] |
| D96D `LD SP,DC61` (+ `JP 5C14`) | init del cargador | no aparece en el log | FFE7 → DC61 en el cuadro 2334 [V]; el SP baja, no descarta nada |

Lo que muestra el lockstep en 6E0E [V]: SP Java = SP Z80 = DC5D, pila de Java
`$6DDA < $603C < $6031 < $5FEE < $5F84 < $FD37`, y crece de a 5 marcos por partida (1, 2, 3 copias).
Del desensamblado [I]: `5F84: CALL 5F37; JR 5FEE` (salto que en Java es llamada, entra con SP DC61),
`5FE8: CALL 6031` (entra con DC5F), `6031` cae en `603C` (DC5F), `6DDA` llamada (DC5D). En el Z80 solo hay dos
retornos debajo de DC61 y el juego los pisó; los otros tres marcos son llamadas de Java sin retorno en el Z80.

## 2. Opción C: regla de marca

Candidatas, con lo que dicen los datos:

- **(a) estática: `LD SP,nn` seguido en todo camino por un `JP` a código que ya está en la pila de Java.** "Está en la
  pila de Java" no se sabe al traducir; la aproximación estática (sin RET, termina en JP) no cubre Renegade 840C
  ni HoH 70E6 (siguen con CALLs y bucle) y además tocaría los 24 "sitios" de Skool Daze y los de Sir Fred/Turbo, que
  son datos decodificados como código (sección 3). Descartada.
- **(b) grabación: los retornos viejos no se vuelven a sacar.** En Emlyn esas palabras ya no son retornos, así que el
  criterio es trivialmente cierto; termina siendo la (c) con un análisis hacia adelante más caro.
- **(c) grabación: el `LD SP` con operando inmediato sube el SP un poco y no es parte de un guardar/reponer.**
  Es exactamente la rama de `droppingReturnAddresses` (`distance < 200 && !repointing`) más `new > old`, sin exigir
  que lo descartado sean retornos con `pc`, y restringida a `LD SP,nn` (fuente `Memory16BitReference`; `placeOf`
  da `pc+1`). **Recomendada: es la más simple y la única que marca 6E0E.**

Por qué (c) no toca el SP como puntero de datos, con lo grabado [V]:

- guardar/reponer (`LD (nn),SP` antes): Renegade A33B, R128 9EDC, Emlyn 93CC, Turbo 8824/990A/DCEB, Zynaps
  91CA/B253 → `saved`/`repointing` o `distance > 2000`.
- el SP como sumando (`LD SP,0020; ADD IX,SP; LD SP,IX`): Zynaps 86C0 (F14C → 0020), 909A (F62E → 000C): baja.
- reponer: Zynaps 90A4/91C2, Turbo 9922/DD44, Renegade 9A33, Emlyn 9C19/9A19: baja o `distance > 2000`.
- el único `LD SP` que sube poco y es puntero de datos es **Emlyn 998A `LD SP,HL`** (DBA2 → DBA8, 265 veces):
  por eso la restricción a operando inmediato es necesaria.

Dónde (un dueño):

- `StackAnalyzer.visitingLd`, en la rama `distance < 200 && !repointing`: si `collecting()`, la fuente es inmediata
  y `newSp > oldSp`, anotar el `pcValue` como hecho grabado. Va en `StackAnalyzer` porque es el dueño de "qué hizo
  la pila en la grabación"; se copia con los demás hechos en `learnFrom` (líneas ~695–712).
- `RoutineManager.planEntries`, en el bloque que el implementador ya cambió (`virtualPop` de `Ld` →
  `externalEntries.add(addressAfter)` + `put(reset, reset)`): sumar los `LD SP` grabados a la misma lista. Así no hay
  segundo camino de marca, solo otra fuente para el mismo.
- Reuso posible en vez de un `Set` nuevo: `recordedPops` (hoy "POPs que la grabación vio tomar un retorno"; la
  única lectura, línea 305, es de POPs y nunca ve un `LD`) [I]. Un `Set` propio es más claro; decide Fernando.
- Neto estimado: +3 a +5 líneas, ninguna en el generador.

## 3. Clasificación de cada `LD SP,nn` del `.class`

"exp" = marcado hoy por la exploración (`droppingReturnValues` en `translate-*.log`). "C" = lo marca la regla (c).
Ejecuciones y SP de la grabación con SkoolKit, salvo Emlyn 6E0E (lockstep).

| juego | sitio | qué es | grabación | exp | C |
|---|---|---|---|---|---|
| Emlyn | 6E0E | reset (vuelta al menú, mata marcos) | DC5D→DC61 ×3, deja datos | no | **sí (nuevo)** |
| Emlyn | 93CC | cambio de pila guardado (partida en SP 0000) | DC5D→0000 ×1 | no | no |
| Emlyn | D96D | init | FFE7→DC61 ×1 | no | no |
| Renegade | 840C | reset del bucle principal | BDFB/BDFD→BDFF ×15, deja F4F5 F2B4 / 8467 | sí | sí |
| Renegade | F28C | init + reset | 5D4F→BDFF, luego BDF9/BDFB→BDFF ×10, deja F4F5 F37A 8467 | sí | sí |
| Renegade | A33B | guardar/reponer (`LD (5B1C),SP`) | no corre | no | no |
| Renegade 128 | 7C18 | reset | no corre | sí | no (queda la de exp) |
| Renegade 128 | 7C46 | reset | BDF9..BDFD→BDFF ×3 (deja 007D) | sí | sí |
| Renegade 128 | 8011 | reset | BDFB/BDFD→BDFF ×30, deja 7C7E | sí | sí |
| Renegade 128 | 9EDC | guardar/reponer (`LD (70D8),SP`) | no corre | no | no |
| Renegade 128 | F354, F366 | datos decodificados como código | no corre | no | no |
| Head over Heels | 7030 | init (`FF77: LD SP,FFFF; JP 7030`) | no corre | no | no |
| Head over Heels | 7049 | reset | no corre | sí | no (queda la de exp) |
| Head over Heels | 70E6 | reset | FFF0→FFF4 ×367, deja 93BB 7077 | sí | sí |
| Head over Heels | B803 | datos | no corre | no | no |
| Head over Heels | FF77 | init | no corre | no | no |
| Turbo Esprit | 8824 | puntero de datos (guardado en 881F) | 8927→8917, 72F8→8917 | no | no |
| Turbo Esprit | 990A, 9916 | borrado con PUSH (guardado en 9903, repone 9922) | 72F4→6400, 5C00→0000 | no | no |
| Turbo Esprit | DCEB | pila local debajo (guardado en DCE7, repone DD44) | 72F0→72D0 | no | no |
| Turbo Esprit | F7D0 F7E4 F7EE F7F8 F816 F820 | datos (texto) | no corre | no | no |
| Zynaps | 86C0, 909A | SP como sumando | F14C→0020, F62E→000C | no | no |
| Zynaps | 88B2 | sprite con POP | 5BDE→F12C | no | no |
| Zynaps | 91CA, B253 | borrado con PUSH (guardado antes) | 5BDE→FD90, 5BFC→80E0 | no | no |
| Sir Fred | DABF DADF DB23 DB61 | datos (gráficos) | ningún `LD SP` corre en toda la grabación | no | no |
| Skool Daze | 6921 | reset | 5CFC→5CFE ×1, deja 6791 | sí | sí |
| Skool Daze | E2F0 … E4E8 (24) | **datos: texto ASCII** (`31 30 36` = "106"), no stack blasting | no corre | no | no |

Nota [V]: los 24 de Skool Daze, los 4 de Sir Fred, 6 de Turbo, 2 de R128 y B803 de HoH no son `LD SP` del programa
sino bytes de datos que la traducción decodificó como código. Cualquier regla que mire la grabación los deja afuera
sola; una regla estática los tocaría. Por qué están en el `.class` es otra pregunta (forks o exploración sobre datos).

Zynaps 90A4 y 91C2 son `LD SP,nn` con operando escrito por el programa (reponen el SP guardado): `ldsp.py` no los
lista y bajan el SP desde datos, así que la regla no los toca [V para la grabación, I para el `.class`].

## 4. Efecto esperado y riesgo

- **M3**: +1 (Emlyn 6E11 pasa a ser entrada del emulador). Los demás sitios que marca C ya están marcados por la
  exploración: 0. [I]
- **Marcos de Emlyn por partida** (hoy 5: `$6DDA $603C $6031 $5FEE $5F84`, lockstep [V]): depende de cómo compare
  R4 en tiempo de ejecución [I]. Con "SP nuevo > SP de entrada" mueren `$6DDA`, `$603C`, `$6031` (entraron con
  DC5D/DC5F) y quedan `$5FEE` y `$5F84` (entraron con DC61, por salto): sigue creciendo de a 2. Con "≥" mueren los
  5 y el `JP 5F84` vuelve a entrar sobre `$FD37`: constante. Hay que medirlo con `depth.sh` después de 8c.
- **Riesgo de la regla**: un `LD SP,nn` que sube el SP sobre un retorno vivo que después se vuelve a usar bajando el SP
  (el truco de Movie FEAE con `DEC SP`). No se vio ninguno en los 8 juegos. Si R4 compara por SP, una marca de más
  en un sitio sin marcos muertos no desenrolla nada; el costo es solo la entrada del emulador (+1 M3).
- Lo que la regla no cubre: sitios que la grabación no ejecuta (R128 7C18, HoH 7049) siguen dependiendo de la
  exploración, como hoy.
