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

## Búsqueda de caminos que el reloj no resuelve (2026-12-24)

`emlyn_r1` cortó el partido en `Chaser.volley` (`dos caminos de CEFD a CF03`): con el rumbo en `0x60` o más nadie decía que
`$CEFD` y `$CF01` no se tomaban. Ni `r4` ni el fuzz pasaban por ahí. Se buscaron todos los casos iguales con dos
herramientas (en `nightly/emlyn-tools/caminos/`, fuera del repo).

**1. Cobertura por salida** (`instrumentar.py`, `cov.sh`, `salidas.py`). Una copia con `Z80Code` instrumentado anota, por cada
`JR`/`JP`/`DJNZ`/`CALL`/`RET` condicional del código convertido, cómo se decidió cada salida: tomada (con `exit`, `jump` o
`branch`, o inferida) y no tomada (con `branch` falso o marca, o inferida). Anota también cada par de marcas seguidas con las
instrucciones recorridas entre las dos.

**2. Auditoría de caminos** (`caminos.py`). Sobre los bytes del Z80 recorre **todos** los caminos silenciosos entre dos marcas
seguidas y repite en cada uno las reglas de `Z80Code` (`at`, `next`, `reaches`, `touch`, `find`). Lista los pares donde el reloj
lanzaría: `dos caminos`, `no se llega`, `no esta marcada` o un acceso con varias candidatas. Qué es una marca sale de la fuente
(literales de `at`, `branch`, `jump`, `no`, `exit`, `djnz` y de los métodos que reciben la dirección) y de las corridas (dónde
frenó el reloj por un acceso). En un salto condicional prueba todas las formas vistas o escritas: tomado con marca, tomado
inferido, no tomado con pista y no tomado inferido.

Qué garantiza: para cada camino del Z80 entre dos marcas, el reloj llega sin lanzar **si la lógica hace lo que hizo en las
corridas o lo que dice la fuente**: llama a cada `branch` cuando el Z80 pasa por su salto y marca cada instrucción marcada.
Qué no: un camino del Java que ninguna corrida ejecutó y que se saltea un `branch` que existe en la fuente, o que no lee una
celda con dueño que el Z80 lee. Eso solo se ve ejecutándolo; por eso la lista de salidas sin ejecutar de abajo.

Controles de la herramienta: sobre la fuente anterior al arreglo, con su propia cobertura, lista `CEFB -> CF03`. Con
`DROP=A628` (como si ese `branch` no estuviera) lista `dos caminos de A628 a A63E`, y con `DROP=BC8D`, `dos caminos de BC8D a
BC95`: los dos casos conocidos de la sección anterior.

**Corridas** (copia instrumentada de 4ea7996, 0 diferencias en todas): `r4` con `oop-vtanda.sh`; `r1`, `r2` y `r3` con
`other-recordings.sh`; los 13 modos del fuzz con semilla 13 a 1/20 y a 1/4 de las corridas; el que saca forzado a cada reanudación
(`-Dtaker=true -DtakerState=` 12, 11, 5, 6, 8 y 9, 20.000 corridas cada uno, semilla 17); los 8 modos de menú.

**Resultado: ningún caso nuevo.**

| | cantidad |
|---|---|
| saltos condicionales (`JR cc`, `JP cc`, `DJNZ`) del código convertido | 742: 442 con `branch`, 42 con `at` o `djnz`, 187 marcados solo cuando se toman (la forma de la volea), 71 sin marca |
| caminos entre dos marcas seguidas | 4.639; 3.498 recorridos por alguna corrida |
| pares que la auditoría lista | 10, de 6 saltos: `$9EB8`, `$B566`/`$B56A`, `$CCEB`, `$CD1E`, `$CD2B`, `$CFE3` |
| caminos que solo se resuelven por un `branch` falso | 198; 172 recorridos, 26 no |
| salidas de saltos, `CALL cc` y `RET cc` | 1.566; 64 sin ejecutar (31 del partido, 33 de menús) |

- Los 10 pares listados no son errores (leídos uno por uno). En cinco casos la auditoría combina un no tomado inferido con otro
  con pista que el Java nunca hace juntos: el `branch` de ese salto se llama después del salto siguiente (`$CCEF` antes que
  `$CCEB`, `$CD22` antes que `$CD1E`, `$CD2F` antes que `$CD2B`) o solo en una rama (`$9EB8`, `$B566`). `$CFE3` (`JR C` después de
  `SRL A` cuatro veces y `CP $10`) se toma siempre: su salida de no tomado no existe.
- Los 26 caminos con pista que ninguna corrida recorrió se leyeron en el Java: en todos el `branch` está en secuencia antes de
  la marca siguiente. Por el primer salto de cada uno, son de `Player` (`$9F73`, `$B001`, `$C0BF`), `Ball` (`$A33B`, `$A46C`), `Camera` (`$A5B8`, `$A610`), `Keeper`
  (`$BC59`, `$BC8D`, `$BCB6`, `$D7FB`, `$D82D`), `Match` (`$BF65`, `$6221`, `$7419`), `Ai` (`$C9E3`, `$C9E9`), `Chaser` (`$CE63`, `$D2AE`,
  `$D2D2`) y menús (`$5D06`, `$5D59`, `$6385`, `$6387`, `$70B8`).
- **Penal** (`$D2EB`-`$D395`): ninguna grabación lo ejecuta; con `-DtakerState=12` se ejecutan todas sus salidas, 0 diferencias en
  20.000 corridas. **Tiro libre** (`$CB58`): lo ejecutan `r2` y `-DtakerState=11`; quedan sin ejecutar `$CBBF` no tomado y las dos
  de `$CBD7` (el remate al arco desde la zona 4 con el bit 0 de R en 0). Ese tramo se siguió a mano, marca por marca.
- Dos `branch` están sobre un `JR` incondicional (`$D720` en `Keeper`, `$A024` en `Player`), anidados en el `branch` del salto
  anterior: funcionan, porque tomado cobra el `JR` y no tomado deja una pista que nadie usa.

Salidas sin ejecutar (`n` no tomado, `t` tomado):

| clase | salidas |
|---|---|
| `Keeper` (16) | `BC1Ft BC24t BC44n BC44t BC59n BC59t` (desvía en vez de agarrar: bit 0 de R en 1), `D7FBn D7FFn D7FFt D803n D803t D809n D80Dn D80Dt` (pelota que viene justo de frente), `D833t D83At` |
| `Restart` (4) | `C937t CBBFn CBD7n CBD7t` |
| `Player` (3) | `AF13t AF19t C0B4n` |
| `Screen` (3) | `971Cn 9ACFt 9AD9t` |
| `Ai` (2) | `C7B2n C882n` |
| `Chaser` (2) | `CEF7t`, `CFE3n` (no existe) |
| `Ball` (1) | `A46Cn` |
| `Squad` (26) | `67FDn 6804n 6840t 6875t 6883t 6887t 688Dt 6894t 689An 68E3n 698Dn 698Dt 69B7n 69B7t 69C7n 69C7t 69D4n 69D4t 69DBn 69DBt 69E0n 69E0t 69E4n 69E4t 69EAn 69EAt` |
| `Competition` (3), `MenuText` (3), `Menu` (1) | `6BBEt 6FB5t 7089t`, `5D59n 63D9n 7215t`, `613At` |

Las cinco instrucciones de `Keeper` y la de `Restart` que ninguna corrida alcanzó (`$BC44`, `$BC59`, `$D7FF`, `$D803`, `$D80D`,
`$CBD7`) se siguieron a mano contra el Z80. Para repetir: `cov.sh`, después `salidas.py` y `caminos.py` con los `.cov`.
