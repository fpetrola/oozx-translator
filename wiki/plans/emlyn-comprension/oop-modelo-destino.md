# Emlyn en objetos: modelo destino

Fecha: 2026-12-23. Solo análisis: no se tocó código ni se corrió nada. Todo se midió sobre la versión
commiteada (`git show HEAD`, d1ae19c) de `translator/src/annotated-oop/.../emulation/`. No cubre el paso que
está en curso (celdas sueltas del partido a campos).

**Medido** quiere decir contado con `grep` o un script sobre HEAD. **Supongo** quiere decir que sale de leer
el código y no se probó. Las "12 clases del partido" son `Ai`, `Ball`, `Camera`, `Chaser`, `Driver`,
`Entity`, `Geometry`, `Keeper`, `Match`, `Player`, `Restart` y `Screen`: 6.638 líneas, 5.903 sin comentarios
ni blancos.

## Resumen

- El modelo de hoy son rutinas del Z80 agrupadas en clases. Los datos ya tienen tipo; el comportamiento, el
  paso de parámetros y el flujo siguen siendo los del Z80.
- Lo que más ensucia la lectura, en orden: el reloj (2.164 de 6.638 líneas nombran `code.`), las salidas del
  Z80 como valor de retorno, los registros como parámetros ocultos, y cinco clases para una misma entidad.
- Dejar de escribir en la memoria **no mejora la lectura** por sí solo: ninguna línea de la lógica cambia.
  Recomiendo no hacerlo ahora y sí cerrar el acceso a las celdas detrás de sus dueños.
- El reloj se puede sacar casi entero de la lógica si los accesos a celdas lo mueven solos. Es una hipótesis
  con una medición barata que la confirma o la descarta antes de tocar nada.
- De las 26.395 líneas de `Emlyn.java` conviene convertir unas 5.000 a 8.000 (lo que las clases llaman y el
  árbitro). Dibujo, sprites, sonido, ROM y texto de menús se quedan como capa de máquina.

## 1. Diagnóstico

De lo más grave a lo menos. Todos los conteos son medidos.

### 1.1 El reloj está mezclado con la lógica

| marca | cantidad en las 12 clases |
|---|---|
| líneas que son solo `code.at(0x....);` | 1.243 (19 % de las líneas) |
| `code.branch(` | 399 |
| `code.jump(` | 284 |
| accesores con la dirección como parámetro (`role(0xB4BB)`) | 96 usos |
| literales hexadecimales de 4 dígitos (direcciones) | 2.807, contra 503 de 1 o 2 dígitos (valores) |

De las 1.243 marcas sueltas, lo que sigue en la línea de abajo es: un acceso a memoria o a una celda en
unas 1.050 (661 visibles por `mem`/`cells`/accesor con receptor, más casi todas las 391 que mi script no
clasificó y que al muestrear 22 eran accesores sin receptor como `speed()`); un registro que se le prepara a
una rutina sin convertir en 130; una llamada en 61.

### 1.2 Los métodos devuelven por dónde sigue el Z80

`Chaser` tiene 32 métodos `int` de 37; `Restart` 20 de 25; `Ai` 15; `Keeper` 15. El entero es una dirección:
`$B42A` termina el turno, `$B4AF/$B4B2/$B4BB/$B521` entran a la conducción, `$D6E3` sigue como sin rol,
`$CA60` reanuda el juego. Hay 57 `return code.jump(...)` y 92 usos de esas 9 direcciones como valor. Quien
las interpreta está lejos: `Ai.conclude`, `Emlyn.drive(exit)` y `Driver.drive(entry)`, que empieza con
`if (entry == 0xB521)`. `Ai.dispatch` y `Restart.play` eligen el rol con un `switch` sobre la dirección de
la rutina (`case 0xCCC1 -> new Chaser(game).play()`).

### 1.3 Los registros son parámetros ocultos

- 171 usos de `game.A()/HL()/IX()/...` (`Match` 65, `Ai` 41, `Chaser` 20, `Restart` 17, `Player` 14).
- 24 `game.flag(64, true)` después de un `code.call`: el resultado de una rutina del juego se lee de un flag.
- 96 `code.call(game::rutina)` a 81 rutinas sin convertir distintas (155 usos contando los menús).
- `Geometry` no calcula: sus 8 operaciones son `game.code.call(game::...)` y el resultado se lee de `A` o de
  celdas de trabajo. `copyA()` copia "la entidad que está en IY": el parámetro no se ve.

### 1.4 Clases por rutina, no por concepto

Una misma entidad es `Player` en la física (`$9E36`), `Keeper` en la atajada y el turno sin rol (`$BBBC`,
`$D6E3`, `$D244`), `Chaser` con el rol 1 (`$CCC1`), `Driver` al conducir (`$B4AF`) y un `Entity` anónimo
en `Ai` y `Restart` (`game.iy()` 29 y 11 veces). `Chaser`, `Keeper` y `Driver` heredan de `Entity` solo para
tener los accesores. Cada uso crea un objeto: 22 sitios con `new Player/Keeper/Entity/...` más 52 `ix()/iy()`.
El comentario de `Entity` todavía dice "No guarda estado".

### 1.5 Envidia de atributos

- 228 `game.mem(` y 120 `game.wMem(` en las 12 clases; 460 referencias a `Emlyn.CONSTANTE`.
- `game.` aparece 894 veces; 184 son para llegar a otro objeto (`game.ball`, `game.match`, ...).
- `game.cells` es público: 70 `get` y 50 `set` desde `Emlyn.java`, y `Chaser` lee
  `game.cells.get(Emlyn.BALL_OWNER)` teniendo `ball.owner()`.
- `Ai` guarda el estado de la IA (`DECISION_STAMPS`, `POSSESSION_LEADER`, `CHOSEN_ENTITY`, operandos
  automodificados) con `game.mem/wMem` crudos: 41 y 24.

### 1.6 Números crudos que quedan

- La X de 16 bits se ve como dos mitades: 71 usos de `xLow/xHigh/distanceLow/deltaXHigh/...`.
- El poseedor de la pelota es un entero (25 usos): 0 a 6 entidad, `0xFF` suelta, `0xC0` recién pateada, y
  `isLoose()` es `(owner() & 0x80) != 0`.
- Las entidades se pasan por índice (`mark(int marked)`, `heldBy(int entityIndex)`), no por referencia.
- El rumbo sigue entero (111 usos de `direction(`). `oop-tipos.md` lo dejó así a propósito porque casi todo
  es aritmética; no lo discuto.

## 2. Modelo destino

### 2.1 Qué objetos quedan

| objeto | instancias | qué sabe | qué hace | con quién |
|---|---|---|---|---|
| `Player` | 7, creadas una vez (lugares 0 a 6 de la pantalla) | posición, rumbo, velocidad, acción, orden del joystick, mando, identidad, rol | `physics()`, `takeTurn()`, `contestBall()`, `collide(otro)`, `steerTo(destino)` | `Ball`, su `Role`, `Match` |
| `Ball` | 1 | posición, altura, pique, quién la tiene, último toque, dónde salió | `physics()`, `heldBy(player)`, patada, rebotes | `Player` que la tiene, `Match` |
| `Entity` | base de los dos | las columnas comunes | `move()` | `Cells` |
| `Role` | valor de `ENTITY_STATE` | su código y su conducta | `play(player)` | `Player`, `Ball`, `Geometry` |
| conductas de rol: `Chaser`, `Keeper`, `Restart`, y marca/apoyo en `Ai` | una por rol, sin estado propio | nada: leen del jugador que reciben | decidir destino y orden | `Player.steerTo`, `Geometry` |
| `Ai` (el técnico) | 1 | reparto, sellos de decisión, nivel | `assignRoles()`, `decides(player)` | `Player`, `Match` |
| `Match` | 1 | estado, reloj, marcador, turno | la física del cuadro, las 8 tareas | todos |
| `Geometry` | 1 | nada persistente | distancia y dirección entre dos `Position` | celdas de trabajo, mientras existan |
| `Camera`, `Screen` | 1 | como hoy | como hoy | `Ball`, `Match` |

### 2.2 Instancias persistentes: sí, para los 7 lugares y la pelota

Un lugar de pantalla no es un futbolista: el plantel le cambia la identidad cuando sale de cámara
(`abstracciones.md`, sección Jugador). Lo que persiste es el lugar. `Emlyn.iy()` e `ix()` devuelven la
instancia del lugar en vez de crear una vista.

Hay un límite medido en `oop-estado.md`: el fuzz lleva `IX` a `ENTITIES - 1` en `$BF47`, y los bucles
`$C45E/$C46B` escriben la tabla con `HL`. Por eso `iy()` devuelve la instancia cuando el registro apunta a
uno de los 8 lugares y, si no, una vista por dirección como la de hoy. Supongo que con eso el fuzz no cambia.

### 2.3 Los roles: Strategy indexado por `ENTITY_STATE`, no State con memoria

Los roles no tienen estado propio (medido: `Chaser`, `Driver` y `Restart` no tienen campos fuera de
`game`, `code` y `geometry`). Todo lo que recuerdan está en las celdas de la entidad o del partido. Alcanza
una tabla `Role -> conducta` con 13 entradas más la marca, que es lo mismo que la tabla `$C778` del juego.
Reemplaza los dos `switch` por dirección de rutina. Las lecturas de la tabla (`$C773`, `$C775`) y el
`JP (HL)` (`$C777`) siguen cobrándose en `dispatch`.

El arquero no es subclase: la identidad cambia con la cámara. Es una conducta que se usa cuando
`identity.isKeeper()`: el rol libre (`guardGoal`), el rol 10 (`holdBall`) y la atajada.

### 2.4 Antes y después

Salidas (`Keeper.holdBall`, final):

```java
// antes
if (actionTimer() == 0) {
   return code.jump(0xD294, 0xCA60);
}
code.at(0xD297);
geometry.attackedGoalAsB();
return code.jump(0xD29A, 0xB4AF);
// despues
if (actionTimer() == 0) {
   resumePlay(0xD294);
   return;
}
code.at(0xD297);
steerTo(0xD29A, attackedGoal());
```

Despacho (`Ai.dispatch`):

```java
// antes
int exit = switch (role) {
   case 0xCCC1 -> new Chaser(game).play();
   case 0xD244 -> new Keeper(game, game.IY()).holdBall();
   default -> game.restart.play(role);
};
conclude(exit);
// despues
state.conduct().play(player);
```

Registros (`Chaser.play`):

```java
// antes
code.at(0xCCC7);
code.call(game::teamIndexFromFirstTeam);
if (code.branch(0xCCCA, game.flag(64, true)))
   return game.ai.standStill();
// despues
if (code.branch(0xCCCA, player.inFirstTeam(0xCCC7)))
   return standStill();
```

## 3. Dejar de escribir en la memoria

### 3.1 Cómo se compararía

`Lockstep.java` (fuera del repo, `investigacion/tools/traduccion/check/`) calcula `memoryHash(game.mem)`
sobre el arreglo, al final de cada cuadro. Para comparar una proyección alcanza con que el juego vuelque sus
campos al arreglo antes de ese punto: un gancho simétrico a `memoryLoaded()`. Supongo unas 10 líneas.

### 3.2 El código sin convertir

Medido en `Emlyn.java`: 129 lecturas `mem(IX/IY + ENTITY_*)`, 38 de celdas con nombre que ya tienen dueño,
254 lecturas por puntero (`mem(HL())` y parecidas, destino desconocido) y 22 operaciones de bloque
(`ldir`, `lddr`), que en `SpectrumApplication.blockStep` leen `mem[]` directo.

No se pueden convertir una por una. La única forma razonable es al revés: `Emlyn` redefine `mem(int)`,
`mem(int,int)`, `mem16` y `wMem`, y una dirección con dueño se resuelve en su campo. La memoria pasa a ser
la vista. Las operaciones de bloque necesitan el mismo desvío o la recarga de hoy.

### 3.3 La interrupción y el código que se reescribe

- La interrupción corre como una llamada Java dentro de `pc()` y usa los mismos objetos: con campos no
  cambia nada. Su parte sin convertir (dibujo, sprites) lee la tabla con `IX+d` y punteros: es el grueso de
  las 129 + 254 lecturas de arriba.
- Los operandos automodificados (`PERIOD_INDEX_OPERAND`, `CHALLENGE_RANDOM_MASK_OPERAND`, ...) son dato y
  código a la vez. `Z80Code` lee opcodes y destinos con `game.mem`, así que el desvío lo cubre. Ninguno de
  los que vi es un opcode o un destino de salto dentro de lo convertido; no lo comprobé para todos.

### 3.4 Qué no se gana

- **Ninguna línea de la lógica cambia.** `speed(slower)` es igual escriba donde escriba.
- Las celdas de trabajo (`POSITION_A/B`, `SCRATCH_VALUE`, operandos) no pueden desaparecer: el Z80 las
  escribe y el lockstep compara la memoria en cualquier corte. Tienen que existir con su valor en la
  instrucción correcta, en la memoria o en la proyección.
- Campos Java de verdad por instancia rompen un caso que hoy anda: 13 de las 29 columnas tienen 7 filas
  (medido en los desplazamientos: `JOYSTICK`, `IDENTITY`, `CONTROL`, `ORDER`, `FIRE_HELD`, ...), y la fila 7
  de una es la fila 0 de la siguiente. `Cells` por dirección lo resuelve solo. En el juego real nadie usa
  ese alias (supongo); el fuzz sí.

### 3.5 Recomendación

No ahora. Primero cerrar el acceso: que `Cells` deje de ser público y cada celda tenga un dueño con
métodos. Eso es lo que Fernando pide con "encapsular", y se puede hacer con la escritura simultánea de hoy.
Dejar de escribir queda como último paso opcional, cuando lo que lea la tabla desde afuera sea poco. Vale
solo si Fernando quiere campos Java de verdad sabiendo lo del alias.

## 4. El ruido del reloj

Lo que obliga (medido en `MiniZX.pc`): el corte de cuadro se decide por cantidad de lecturas de opcode, no
por T-states. `pc()` suma `rdelta` y, si el cuadro terminó, corre la interrupción ahí mismo. Por eso cada
instrucción original se tiene que cobrar, y cada acceso tiene que estar hecho o no hecho cuando cae el corte.

| alternativa | qué saca | costo | riesgo |
|---|---|---|---|
| A. La marca dentro del accesor (`speed(0x9E47)`), lo que ya se hizo con los tipos | las 1.243 líneas, no las direcciones | bajo, mecánico | bajo. Mejora poco: el hexadecimal sigue en cada línea |
| B. **El acceso mueve el reloj.** `Cells.get/set` avisan a `Z80Code` la dirección y si lee o escribe; el reloj avanza hasta la próxima instrucción original que hace ese acceso. `branch(cond)` sin dirección: es el próximo salto ambiguo del camino | unas 1.050 marcas y sus direcciones; las direcciones de los 399 `branch` | medio: unas 100 líneas en `Z80Code`, una herramienta de comparación, y sacar las marcas clase por clase | medio. Si la lógica lee una celda una vez y el Z80 dos, el reloj puede parar en la lectura equivocada. Se cubre con dos chequeos (abajo) |
| C. Tabla aparte por método (dirección por sitio) | todo, de la vista | alto: hace falta un identificador de sitio en la fuente o tejer bytecode | alto. El ruido se muda de archivo y se puede desfasar |
| D. Dos niveles: un modelo limpio sin reloj, comprobado por fuzz de método contra la copia exacta | todo, en el modelo limpio | alto: dos implementaciones de 6.600 líneas | el modelo limpio no puede reproducir la grabación solo (R y el corte divergen). Contradice "nunca una segunda implementación en paralelo" |

**Recomiendo B**, con A como salida si la medición da mal. Lo que queda en la lógica con B: `branch(cond)`
en las bifurcaciones que el reloj no puede decidir, las marcas antes de preparar registros para una rutina
sin convertir (130 hoy) y las llamadas (61). Esas dos últimas bajan a medida que se convierten las rutinas.

Las bifurcaciones son inevitables: cuando dos caminos sin accesos llegan al mismo punto con distinto costo
(`Camera.step`, cinco saltos a `$A63E`), solo la cuenta pura sabe cuál fue. O la lógica lo dice, o el reloj
emula los registros, que es volver al principio.

`Ball.roll` con B:

```java
// antes
code.at(0x9E43);
int odd = game.mem(Emlyn.TICKS) & 1;
code.at(0x9E47);
int slower = speed() - 1 - odd;
if (!code.branch(0x9E4C, slower >= 0))
   slower = 0;
code.at(0x9E50);
speed(slower);
// despues
int odd = match.ticks() & 1;
int slower = speed() - 1 - odd;
if (!code.branch(slower >= 0))
   slower = 0;
speed(slower);
```

Los dos chequeos que hacen falta (diseño, no probado):

1. **El reloj nunca adivina**, como hoy. Al sincronizar explora todos los caminos quietos desde el cursor;
   si la primera instrucción compatible no es la misma en todos, lanza una excepción y ese sitio conserva su
   `at`. Compatible: operando absoluto igual a la dirección; con `(IX+d)`/`(IY+d)`, que `dirección - d` sea
   un lugar de la tabla; con `(HL)`, cualquiera.
2. **Ninguna lectura original de una celda con dueño queda sin su acceso.** Si el camino pasa por una
   instrucción que lee una celda registrada y la lógica no avisó, excepción. Las tablas constantes no
   cuentan. Con esto la lógica y el Z80 leen el estado la misma cantidad de veces, en el mismo orden.

Y una prueba más fina que la de hoy, que conviene tener antes: **lockstep de escrituras**. `Lockstep.java`
ya registra un `addMemoryWriteListener` del lado del Z80 (línea 78) y cuenta instrucciones. Comparar por
cuadro la secuencia (instrucción, dirección, valor) de escrituras del Z80 con la del modelo comprueba que
cada escritura cae en su instrucción en toda la grabación, no solo donde cae un corte. Supongo que es
factible; no lo probé.

## 5. Las 26.395 líneas de `Emlyn.java`

Medido: 240 constantes, 696 métodos. 61 no tienen `pc()` (adaptadores y pegamento, unas 400 líneas). Los
otros 635 son traducción a nivel de registros: 25.464 líneas, 6.320 `pc()`, 701 `flag(`, 117 etiquetas.
21 métodos de más de 150 líneas suman 9.098. 12 métodos no los nombra nadie (177 líneas; `returnTo`,
`romStart` y parecidos los llama la base).

| zona (por dirección) | métodos | líneas | qué es | qué hacer |
|---|---|---|---|---|
| `$9660-$9E35` | 89 | 5.050 | la interrupción (635), pre-render de sprites (2.135), diagonales de la cancha | **no convertir**: es salida, usa EXX y código que se reescribe |
| `$93CB-$965F` | 48 | 4.854 | bucle principal (953 más sus trozos), entrada al partido, sonido | convertir el esqueleto del bucle y de la interrupción al final; el sonido no |
| `$5C-$74` | 140 | 4.278 | menús, texto, teclado | no convertir más: lo que tenía modelo ya está en `Squad`, `Competition`, `Menu` |
| `$BB-$C5` | 96 | 2.549 | resto del arquero, proyección de la pelota, el árbitro (por dónde salió, quién saca), carteles | **convertir el árbitro**; carteles no |
| `$B4-$BA` | 95 | 2.478 | turno, formación, temporizador, reinicios | **convertir**: lo llaman los roles |
| `$A680-$ADFF` | 61 | 1.969 | cuadro del sprite (475), llevar la pelota (336), leer controles, orden de dibujo | convertir llevar la pelota y controles; el resto no |
| `$C6-$D7` | 58 | 1.503 | pruebas de la IA: carril de pase, área, puntería | **convertir primero**: son las que los roles llaman por registro |
| `$D8-$FF` | 18 | 1.217 | barras del marcador, redefinir teclas | no convertir |
| `$AE-$B3` | 52 | 1.163 | geometría (dirección, distancia, cuadrante) y restos de la disputa | **convertir**: cuentas puras con celdas de trabajo |
| ROM y datos | 29 | 1.228 | rutinas de la ROM, equipos | no convertir |

Por dónde empezar: las 81 rutinas que las clases llaman con `code.call(game::...)` suman 5.097 líneas
(medido). Las más usadas son chicas: `entityIndexToIX/IY` (18 usos, 64 líneas; desaparecen con instancias
persistentes), `directionToJoystickBits`, `teamIndexFromFirstTeam`, `testInsideAreaOrArc`,
`testTimerElapsed`, `testRestartKickReady`. Cada una que se convierte saca un `game.A(...)` o un
`game.flag(...)` de quien la llama.

Estimo que quedan sin convertir unas 14.000 a 15.000 líneas (dibujo, sprites, sonido, ROM, texto y teclado
de menús). Es una estimación por zona, no un conteo por método.

## 6. Plan por pasos

Cada paso se verifica como siempre (`oop-vtanda.sh` PASS con cuadro 71451 y `EMULATED 0`; `OopFuzz` en los
13 modos con dos semillas, 0 diferencias; un mutante que demuestre que la prueba ve el cambio) y se commitea
solo. Orden por mejora de lectura sobre esfuerzo. El paso en curso de las celdas sueltas va antes de todo.

| # | paso | archivos | riesgo | quién |
|---|---|---|---|---|
| 1 | **Salidas por llamada directa.** Los roles llaman a `steerTo`, `endTurn`, `resumePlay`, `guardGoal` en vez de devolver la dirección. Se van `Ai.conclude`, `Emlyn.drive(exit)` y los `if (entry == ...)` de `Driver.drive`. Las marcas no cambian de orden | `Ai`, `Chaser`, `Keeper`, `Restart`, `Driver`, `Emlyn` | bajo: solo Java | Opus |
| 2 | **Instancias persistentes.** 7 `Player` y la `Ball` creados una vez; `ix()/iy()` devuelven la del lugar, o la vista por dirección si el registro apunta afuera. Se van los 22 `new` | `Emlyn`, `Entity`, `Player`, `Match`, `Ai`, `Ball` | bajo a medio: el fuzz con `IX` fuera de la tabla | Opus |
| 3 | **Una entidad, una clase.** `Chaser`, `Keeper` y `Driver` dejan de heredar de `Entity` y reciben al `Player`. `Driver` pasa a ser `Player.steerTo` | esas tres, `Player` | bajo, mecánico y grande (1.768 líneas tocadas) | Opus |
| 4 | **Tabla de roles.** `Role.conduct()` reemplaza el `switch` de `Ai.dispatch` y el de `Restart.play`; la marca y el apoyo quedan en `Ai` | `Entity` (`Role`), `Ai`, `Restart` | bajo. Cuidar el estado fuera de la tabla (`game.untranslated`) | Fable decide el corte; Opus lo escribe |
| 5 | **Valores que faltan.** `Position` (X de 16 bits e Y) anidada en `Geometry` en vez de las mitades; el poseedor como referencia (`ball.holder()`, `isLoose`, `justKicked`); entidades por referencia y no por índice | `Geometry`, `Ball`, `Entity`, quienes los usan | bajo: cuentas puras | Opus |
| 6 | **Medición del reloj por accesos** (no cambia el repo). Copia instrumentada: en cada `at` seguido de un acceso, ¿la regla 1 de la sección 4 da esa misma dirección? ¿cuántas lecturas viola la regla 2? Sale una tabla por sitio: inferible, ambiguo, equivocado | copia en el scratchpad, `nightly/emlyn-tools` | ninguno | **Fable** define las reglas y lee el resultado; Opus instrumenta |
| 7 | **Lockstep de escrituras.** La prueba fina de la sección 4 | `check/Lockstep.java`, `oop-vtanda.sh` (fuera del repo) | bajo | Opus, con el diseño de Fable |
| 8 | **Cerrar las celdas.** `Emlyn.cells` privado detrás de los dueños; el estado de la IA (`DECISION_*`, `POSSESSION_LEADER`, ...) con dueño en `Ai`; `TICKS`, `SWITCH_COOLDOWNS` y parecidas con el suyo | todas las clases, 120 sitios de `Emlyn.java` | medio: escritores que la grabación no ejercita (ya pasó dos veces, `oop-estado.md` parte 4) | Opus |
| 9 | **El acceso mueve el reloj**, si el paso 6 dio bien. Primero `Z80Code` y `Cells` con las marcas todavía puestas (tienen que coincidir); después se sacan clase por clase, de `Camera` (21 marcas) a `Player` (226) | `Z80Code`, `Cells`, las 11 clases | medio a alto. Cada clase es un commit; el paso 7 es la red | **Fable** el mecanismo; Opus el barrido |
| 10 | **Convertir lo que las clases llaman**, de a una rutina: primero `$C6-$D7` y la geometría `$AE-$B3`, después `$B4-$BA` y el árbitro | `Emlyn.java` hacia `Geometry`, `Ai`, `Match`, `Restart` | medio por rutina, con el método de siempre | Opus; Fable solo para decidir a qué objeto va cada una |
| 11 | Esqueleto del bucle principal y de la interrupción en `Match` (`for (Player p : players) p.physics()`) | `Emlyn.java`, `Match` | alto: 953 y 635 líneas con etiquetas, y los marcos Java muertos del `LD SP` | Fable |
| 12 | Opcional: la memoria como vista (sección 3) | `Emlyn`, `Cells`, `Lockstep` | medio | decidir al llegar |

Neto esperado, estimado: los pasos 1 a 5 bajan poco (decenas de líneas cada uno); el 9 saca hasta unas
1.000; el 10 pasa líneas de `Emlyn.java` a las clases con una reducción parecida a la de las conversiones
anteriores.

### Qué hacer con Fable antes del 25 de diciembre

Lo que pide razonamiento y no se puede revisar de un vistazo:

1. Paso 6 completo: las reglas de compatibilidad, leer la tabla de sitios y decidir si el paso 9 se hace.
2. El diseño del paso 7 (qué se compara y cómo se alinean las dos secuencias).
3. El corte del paso 4: qué métodos de `Ai` son del técnico y cuáles son conducta de un rol; qué es el arquero.
4. La lista del paso 10: de las 81 rutinas, a qué objeto va cada una y en qué orden.
5. Si sobra cupo: el mecanismo del paso 9 en `Z80Code`, con las marcas puestas.

Los pasos 1, 2, 3, 5 y 8 son mecánicos con una especificación exacta y los puede hacer Opus.

## 7. Decisiones de Fernando

1. **Campos Java de verdad o celdas por dirección detrás de un dueño.** Recomiendo lo segundo: se lee
   igual, y lo primero pierde el alias de las columnas de 7 filas.
2. **El reloj.** Aprobar la medición del paso 6. Si da bien, alternativa B; si no, A.
3. **Los estados imposibles del fuzz** (`IX` fuera de la tabla, alias de columnas): ¿siguen mandando?
   Recomiendo que sí; cuesta la vista por dirección de reserva en el paso 2.
4. **Qué no se convierte**: dibujo, sprites, sonido, ROM, texto y teclado de menús, unas 14.000 líneas.
5. **Celdas de trabajo**: cuando la geometría esté convertida, ¿se las deja de comparar (`-DmemIgnore`)
   para que `POSITION_A/B` sean valores Java? Recomiendo no decidirlo hasta contar cuántas quedan.
6. **Clases nuevas**: el plan no agrega archivos. `Position` va anidada en `Geometry`; la tabla de roles en
   `Role`; `Driver` se disuelve en `Player`.
