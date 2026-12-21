# El reloj infiere el camino: `code.branch` en lugar de `code.jump`

`Z80Code` (annotated-oop) cobra las instrucciones originales entre dos marcas. Antes el camino era lineal: cada salto tomado
necesitaba un `code.jump(dir, destino)` en la lógica. Ahora `at` sigue los saltos solo y la lógica marca únicamente las
bifurcaciones que el reloj no puede decidir.

## Cómo infiere

- **Marcas.** `at(dir)` cobra desde el cursor hasta `dir` inclusive. La instrucción de `dir` queda corrida pero sin decidir
  a dónde sigue: lo decide el próximo `at`. Un salto condicional marcado con `at` cuenta como no tomado, igual que antes.
- **Saltos incondicionales** (`JR e`, `JP nn`): el camino los sigue.
- **Saltos condicionales** (`JR cc`, `JP cc`, `DJNZ`): se prueban los dos lados con `reaches`. Un lado sirve si llega a
  `dir` sin pasar por una instrucción que **escriba** memoria fuera de la pila, use puertos o salga (`CALL`, `RET`, `RST`,
  `JP (HL)`). La lógica marca toda escritura, así que el lado verdadero siempre llega. Si llega un solo lado, se toma ese
  (si es un `JR cc` o un `DJNZ`, con sus 5 T-states). Si llegan los dos, o ninguno, se lanza una excepción:
  `dos caminos de X a Y: falta un branch` o `de X no se llega a Y`. El reloj nunca adivina.
- **Lecturas.** Las lecturas no cortan el camino: la lógica deja sin marcar lecturas de tablas y `DJNZ` cuyo `B` maneja
  Java. Por eso los bucles que solo leen dan dos caminos y necesitan marca.
- **Dentro del camino** toda instrucción que no sea la marcada tiene que ser "quieta". Si no, también se lanza una
  excepción (`X no esta marcada camino a Y`).
- **`code.branch(dir, cond)`** se escribe en las bifurcaciones donde llegan los dos lados. Si `cond` es verdadera, cobra
  hasta `dir` más el costo del salto tomado y sigue en el destino, que se decodifica de los bytes (ya no se escribe).
  Si es falsa, no cobra: deja anotado que, si el camino pasa por `dir`, siga de largo. Devuelve `cond`, así que va
  dentro del `if`.
- **La interrupción.** La ISR también corre código reescrito y usa el mismo `Z80Code` en medio de un `at`. Por eso `at`
  copia las anotaciones de los branch no tomados al empezar.
- `call` apila la dirección que sigue a la marca (`resume`), porque ahora el cursor queda en la instrucción marcada.
- `jump` queda para lo que no es un salto inferible: entrar a una subrutina reescrita (`CALL`), un `RET` o un
  `JP (HL)`, un `return code.jump(...)` que le dice al despachador a dónde sigue, y los saltos después de los cuales lo
  siguiente no es una marca. Además comprueba que el destino escrito sea el de los bytes.

## Antes y después: `Camera.step` ($A618)

Antes:

```java
if (distance >= 0x100)
   code.jump(0xA628, 0xA62F);
else if (distance >= 0 && distance < 4)
   code.jump(0xA62D, 0xA63E);
else if (distance < 0) {
   code.jump(0xA625, 0xA633);
   if (distance < -0x100)
      code.jump(0xA635, 0xA63C);
   else if (distance >= -3)
      code.jump(0xA63A, 0xA63E);
}
if (distance >= 4)
   code.jump(0xA631, 0xA63E);
code.at(0xA63E);
```

Después:

```java
if (code.branch(0xA625, distance < 0)) {
   if (!code.branch(0xA635, distance < -0x100))
      code.branch(0xA63A, distance >= -3);
} else if (!code.branch(0xA628, distance >= 0x100))
   code.branch(0xA62D, distance < 4);
code.at(0xA63E);
```

Los cinco saltos condicionales terminan todos en `$A63E` sin escribir nada, así que cada uno necesita su marca. El
`JR $A63E` de `$A631` se infiere. Las marcas siguen el orden del Z80, no el de los casos.

## Cómo se convirtió

1. Se auditó con el código viejo (vtanda y los 24 modos del fuzz). Para cada salto se registró si el otro lado también
   llegaba a la marca siguiente, con el salto tomado y sin tomar.
2. Un script reescribió los sitios según ese registro:
   - Los saltos incondicionales se borran.
   - Los condicionales que nunca dieron dos caminos se borran.
   - El resto pasa a `if (code.branch(dir, cond))` o `if (!code.branch(dir, cond))`.
   - Lo que no se vio en ninguna corrida queda como branch.
   - Solo se borra un salto si lo siguiente es otra marca (`at`, `exit`, `branch`, `jump`, o un bucle que empieza con
     una). Si lo siguiente es una rutina del juego, nadie cobraría el salto.
3. Los no tomados que daban dos caminos y no tenían un `if` donde colgarse se reescribieron a mano. Hubo unos 45 sitios;
   ejemplos: los `break` de bucles, `no(...)` del arquero y `Driver.facing`.
4. Se probó sacar los branch que la auditoría nunca vio necesarios, en ningún sentido (86). Se volvió atrás: `$A441`
   (`Ball.out`) da dos caminos en un caso raro que la auditoría no cubrió, y el fuzz lo encontró en el 0,25 % de las
   corridas de la pelota. Un branch de más es inofensivo; uno de menos rompe el reloj en el caso que nadie probó.
   Igual se habían borrado algunos: el fuzz con semilla 31 encontró `$BC8D` (`Keeper.slowBall`, `dos caminos de BC8D
   a BC95`) en `-Dslot=6 -Dsupport=true`; volvió el branch. Con semillas 41 y 53 no apareció ningún otro; queda
   1 diferencia vieja (ya está en d04c850) en `-Dslot=6`, semilla 41, corrida 12881: el cambio de estado del fuzz a mitad del
   turno pone la acción del arquero en 13 entre `$D706` y `$D735`, y `Action.values()[13 + 2]` no existe.

## Números

| | antes | después |
|---|---|---|
| `code.jump` | 1.038 | 482 (172 son CALL/RET/DJNZ/JP (HL), 57 son `return code.jump`, 142 son JR/JP seguidos de algo que no es marca, 61 condicionales en `else` o sentencias sueltas) |
| `code.branch` | 0 | 440 |
| líneas en annotated-oop | | -782 (16 archivos; `Z80Code` +102) |

## Pruebas

- `Z80CodeTest` (unidad, con la imagen m18614 y las direcciones reales de la cámara): salto incondicional, condicional
  tomado y no tomado inferido, dos caminos que exigen branch, branch que cobra según el resultado y devuelve la
  condición, `DJNZ` en bucle que exige marca, `djnz` explícito, `CALL` que apila la dirección siguiente y branch
  invertido. PASS 10/10.
- `oop-vtanda.sh`: PASS. Cuadro 71451, `EMULATED 0`, memoria y T-states iguales en los 71.450 cuadros, 8.513 cuadros
  sueltos (los mismos de antes).
- `OopFuzz` con el reloj estricto y una JVM nueva por modo: 0 diferencias en los 24 modos.
  - De menú (`prepareMatch` ×2, `handleMatchResult`, `menuStart`, `swapControlsScreen`, `unpackTextToBuffer`,
    `packTextFromBuffer`, `updateLeagueTable`, `showPlayersScreen`): entre 2.000 y 20.000 corridas.
  - Del partido, 20.000 corridas con semilla 13 y `-DemulateTurn=true` (5.000 en `-Ddraw=true`): `-Droles=m18614.bin`; `-Dball=m18614.bin` solo y con
    `-Dfrom` 9E36, A65F y A594; `-Ddraw=true` y `-Ddraw=true -Dfrom=9689`; `-Dtask=m18614.bin` en las tareas 1 y 7; `-Dslot=6` solo y con
    chaser, support, restart, keeper y taker.
  - `-Droles=m18614.bin` va sin `-DemulateTurn=true` (con él OopFuzz busca `assignSupportRoles`, que no existe).
  - `prepareMatch` con `-Drandom` difiere en 1 corrida de 5.000 con semilla 31 desde que existe `Squad` (b3574de): el
    puntero del alfabeto (`$6320`, en el juego siempre `$62FC`) cae al azar en la pila (`$FF9D`) y las letras salen de
    los registros apilados, que la reescritura no reproduce. Es un estado imposible del fuzz; no se tocó.
  - Las cantidades "over 3M fetches" y "left out" son las mismas que antes.
- Mutantes, `-Dball=m18614.bin -Dfrom=A594`, 5.000 corridas cada uno:

  | mutante | corridas que difieren |
  |---|---|
  | `branch` de `$A625` con la condición invertida | 5.000 |
  | costo del `JR cc` tomado e inferido cambiado de 5 a 4 | 5.000 |
  | sin la marca de `$A628` | 2.428, con la excepción `dos caminos de A628 a A63E` |
  | `branch` de `$A659` invertido | 4.450 |
- `live.py` no hizo falta: no cambió ninguna salida ni escritura de registros, solo cómo se cobran los saltos internos.
- El fuzz encontró un error que el vtanda no veía: un `JR` sin cobrar al final de `Camera.step` antes de volver a una
  rutina del juego (12 T-states, 10 % de las corridas de `-Dball=m18614.bin`). Ahí volvió el `jump`.
