# Fuente: cómo escribir en Java las regiones irreducibles y los métodos enormes

> **Status**: Idea, para el plan de la fuente (después de cerrar `despacho-minimo`)
> **Created**: 2026-12-09 · **Last Updated**: 2026-12-09
> **Origen**: charla con Fernando durante la fase 8 de `wiki/plans/despacho-minimo-plan.md`
> **Depende de**: la medición por región que se pide en la sección 6, al cierre de `despacho-minimo`

Marcas: **[V]** verificado en el código o en una medición; **[I]** inferencia sin medir.

## Resumen

- No hay nada que sea imposible escribir en Java. El costo está en dos propiedades del flujo que generamos: las
  regiones **irreducibles** (bucles con más de una entrada) y el **tamaño** de los métodos. Fernflower falla justo ahí.
- La dirección que proponemos: **no depender del decompilador para estructurar.** Ya tenemos el grafo de control, los
  dominadores y las regiones. El decompilador queda como verificación.
- Una región irreducible no contagia al método: se envuelve **solo esa región**, y el resto del método sigue siendo
  Java normal.
- Con los registros y la memoria en campos, los bloques son llamadas sin estado. Copiar cuesta una línea, y un salto
  puede ser "devolver el método siguiente" (un trampolín local con referencias a métodos).

## 1. Qué se puede escribir en Java y qué no

- Java no tiene `goto`. Tiene bucles, `if` y `break`/`continue` con etiqueta, también sobre bloques. Con eso se escribe
  sin copiar cualquier flujo **reducible**, en el que a cada bucle se entra solo por su cabeza. Es el flujo que produce
  `javac`.
- El flujo **irreducible** no tiene forma directa. Hay tres salidas, y no hay una cuarta:
  1. **Copiar** la parte a la que se entra por el medio.
  2. **Una variable de estado local** (bandera o `switch`). Es un despacho, pero chico y local a la región. Es lo que
     hace *No More Gotos* (Yakdan et al., 2015).
  3. **Sacar la entrada del medio a otro método.** No siempre se puede.
- Con los saltos directos de `despacho-minimo` aceptamos regiones irreducibles en el bytecode. A la JVM no le importa,
  pero cada una va a necesitar una de esas salidas en la fuente. Conteo después de 8b [V]: Sir Fred 23 → 13,
  Turbo Esprit 33 → 25, Emlyn 19 → 18 (empezó en 26 después de la fase 1).
- Muchos "saltos al medio" del Z80 son reducibles: si al bucle se entra por un solo lugar, se rota y queda un
  `while` normal.

## 2. Lo propio del Z80

| Mecanismo | Hoy en el bytecode | En la fuente |
|---|---|---|
| Código que se reescribe | Variantes elegidas por hash | Un `if (hash == ...)` por variante |
| `JP (HL)` y `RET` a una dirección calculada | `if (HL == destino)` con los destinos de la grabación | Igual; el destino que no está grabado queda como último recurso |
| `RET` que no vuelve a quien llamó, `LD SP`, `POP` del retorno | Desenrollado (`unwinding()`, `ownAddress`) | Se parece a una excepción; es lo menos "Java" |
| Instrucciones que se solapan | Copias | Copias |
| Código y datos mezclados | Se resuelve con la grabación | Sin problema |

El piso es el desenrollado de los juegos que juegan con la pila de verdad, más las entradas desde el emulador.

## 3. Fernflower, otro decompilador, o un estructurador propio

- **Fernflower** está hecho para el bytecode de `javac`. Con flujo irreducible falla o se queda sin tiempo (límite de
  600 s [V]), y sus algoritmos crecen mal con métodos enormes. Mejorarlo es meterse en su estructurador, que no está
  pensado para este caso.
- **Vineflower, CFR, Procyon:** comparten el supuesto de que el bytecode viene de `javac`. Probarlos es barato, pero
  como mucho dejarían las regiones irreducibles menos rotas [I].
- **Propuesta:**
  - (a) Generar la fuente Java directamente con un estructurador propio y compilar con `javac`.
  - (b) Seguir generando bytecode, pero ya con la forma de `javac` en las regiones reducibles, y resolver las
    irreducibles antes de emitir.

  La (a) cuesta más de entrada, pero saca el límite de tiempo y la fragilidad.
- **Tamaño:** se corta con `methodBytes`, y los tramos rectos ya son métodos. Lo difícil es una región irreducible
  grande dentro de un método grande.

## 4. Formas para una región irreducible

En todas, la guarda se **escribe una sola vez**, en la cabeza de la región. Se **evalúa** solo al entrar a la región o
al dar la vuelta, y es una comparación sobre una variable local. El `switch` no se puede pasar a un método compartido:
Java no puede saltar al medio de otro método, y hacerlo sería volver al despacho global. Lo que va a métodos son los
**cuerpos**, que ya lo son desde la fase 2.

### 4.1 Dos entradas: copiar (con los bloques como llamadas, es casi gratis)

```
8000: LD B,10
8002: OR A
8003: JR Z,8008      ; a veces entra al medio
8005: CALL dibujar   ; A
8008: CALL mover     ; B
800B: DJNZ 8005
```
```java
B = 10;
if (A != 0) dibujar();          // la primera vuelta, separada
mover();
while (--B != 0) { dibujar(); mover(); }
```

### 4.2 Dos entradas: bandera

```java
B = 10;
boolean alMedio = A == 0;
do {
  if (!alMedio) dibujar();
  alMedio = false;
  mover();
} while (--B != 0);
```

### 4.3 Tres o más entradas en orden: `switch` sin `break`

```java
int sigue = A == 1 ? 2 : A == 2 ? 1 : 0;
do {
  switch (sigue) {
    case 0: a();
    case 1: b();
    case 2: c();
  }
  sigue = 0;
} while (--B != 0);
```

### 4.4 Saltos cruzados: trampolín local con referencias a métodos

Esta forma usa que los registros y la memoria son campos: un bloque no necesita recibir ni devolver estado.

```java
interface Salto { Salto run(); }

static Salto a() { dibujar(); return Juego::b; }
static Salto b() { mover(); return --B != 0 ? Juego::a : null; }

for (Salto s = A == 0 ? Juego::b : Juego::a; s != null; ) s = s.run();
```

- Sin `switch` y sin numerar estados: `return Juego::b` se lee como `JP b`.
- La pila de Java no crece aunque los bloques se salten entre sí miles de veces. Si se llamaran directamente, sí
  crecería, porque Java no elimina las llamadas de cola. Es el mismo problema que los marcos muertos de Emlyn.
- Con métodos `static`, `Juego::b` no captura nada y la JVM reusa el mismo objeto. Con métodos de instancia, `this::b`
  crea un objeto por salto, salvo que se guarde en un campo `final`.
- Costo [I]: `s.run()` apunta a varios métodos, y el JIT no puede incluir los cuerpos en el lugar como haría con un
  `switch` sobre `int`. En una región de 2 o 3 entradas casi no se nota.
- Es `runTranslated` en chico: local a la región, con referencias a métodos en vez de direcciones.

### 4.5 Cómo elegir

| Región | Forma |
|---|---|
| 2 entradas, poco para copiar | Copiar las llamadas (4.1) |
| 2 entradas, mucho para copiar | Bandera (4.2) |
| 3 o más entradas en orden | `switch` sin `break` (4.3) |
| Saltos cruzados desordenados | Trampolín de referencias a métodos (4.4) |

## 5. Cuándo la región ocupa casi todo el método

Si la región irreducible es el bucle principal (por ejemplo `$9F25` de Sir Fred [I]), la forma elegida envuelve casi
todo el método. Igual tiene pocos casos, y lo de adentro sigue estructurado. Hay dos cosas que lo achican:

- **Copiar la entrada rara** cuando son pocas llamadas: la región deja de ser irreducible.
- **Elegir como cabeza la entrada más usada,** así el despacho decide solo en la primera vuelta y queda la forma de
  bandera.

## 6. Qué medir al cerrar `despacho-minimo` (entrada del plan de la fuente)

Por cada región irreducible y por juego:
- tamaño en bytes y porcentaje de su método;
- cantidad de entradas, y cuáles se usan en la grabación;
- cuánto habría que copiar para sacarla (bytes y cantidad de llamadas);
- si es el bucle principal del método.

Con eso se elige forma por región, y entre estructurador propio y decompilador.

## 7. Para más adelante: continuaciones en la pila

En lugar de empujar una dirección, un `CALL` podría empujar una lambda con la continuación. Un `RET` que vuelve a otro
lado, o un `POP` del retorno, tomaría y llamaría ese objeto, y no haría falta desenrollar buscando qué marco ataja.
Sería otro diseño del runtime, con la pila guardando números y continuaciones a la vez. Choca con los juegos que leen el
retorno como dato (`RST 08` lee el byte que sigue). Queda para pensarlo con el plan de la fuente.
