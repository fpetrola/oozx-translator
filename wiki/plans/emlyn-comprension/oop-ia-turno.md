# Experimento: el turno de la IA de Emlyn a objetos (evaluación)

Fecha: 2026-12-19. Sigue a `oop-ia.md`. Lo hizo Opus. **No se cambió código**: `translator/src/annotated-oop` queda como en HEAD (compila y pasa `oop-vtanda.sh` con los rangos anteriores, sin rangos nuevos). Este documento es la evaluación del enfoque y el plan del primer bloque.

## Resultado

| Pedido | Estado |
|---|---|
| Evaluar el "salto de cola" en `Z80Code` | Hecho: no alcanza solo con `Z80Code` (abajo por qué); sí alcanza con `Z80Code` + un código de salida resuelto en el pegamento de `matchMainLoop` |
| Convertir despachador + perseguidor + poseedor | No hecho |
| Verificación (lockstep, fuzz, mutantes, `live.py`) | No corrida: no hay rangos nuevos que verificar |

## Por qué `Z80Code` solo no hace el salto de cola

`Z80Code.jump(dir, destino)` ya cobra el `JP` y deja el cursor en el destino. Lo que falta es *a dónde vuelve el control de Java*. Los destinos de las rutinas por rol (`$B42A`, `$B4AF`, `$B521`) **no son métodos**: son posiciones dentro de `matchMainLoop`, alcanzadas desde el código del rol con `break label1212` / `break label1213` (bloques etiquetados que terminan en `steerFromEntityPosition()` y `steerTowardPositionB()`, líneas ~12735-12765 de `Emlyn.java`) o con `entry = N; break label1843;` (la máquina de estados del planificador, `$93CB_36` en `$C76B`). No hay un `Runnable` que "sea" `$B4AF` y termine el turno: la conducción sigue de largo hasta el `JP` al planificador (`$9446`), que es el `continue` del `while` de `label1843`.

Entonces el salto de cola de un rol convertido no puede ser una llamada; tiene que ser un **valor de retorno** que el pegamento traduce a la etiqueta:

```java
switch (match.chase()) {          // devuelve la dirección del JP final, ya cobrado con code.jump
   case 0xB4AF -> { break label1212; }
   case 0xB4B2 -> { break label1213; }
   ...
}
```

(en Java real: `int exit = match.chase(); if (exit == 0xB4AF) break label1212; ...`). Esto es exacto si:

1. el método del rol cobra hasta el `JP` inclusive (`code.jump`) y no deja el cursor colgando;
2. deja en los registros lo que la conducción lee: **IY** (la entidad del turno), y A donde `live.py` lo dé vivo (`$B4B2` lee `(IY+dir)` de memoria, no A; `$B42A` hay que medirlo);
3. el bloque del rol queda léxicamente dentro de `label1212`/`label1213`; los roles que hoy salen por `entry = N` necesitan el mismo trato con `entry`.

Ninguna de las tres pide tocar `Z80Code`: `jump` ya existe. Lo nuevo es la convención "el método devuelve su salida" y el pegamento. Por eso no agregué nada a `Z80Code`.

## Por qué no lo convertí en esta pasada

- El despachador `$C76B` no es un `JP (HL)` en Java: es `switch($93CB_36(...))` con 17 casos que saltan a etiquetas distintas de un método de 1.900 líneas con ~60 etiquetas anidadas. Sacar el perseguidor (`$CCC1-$CF38`) obliga a identificar, de esos casos, cuáles son el perseguidor y en qué etiquetas termina cada salida, y aplicar la técnica de javac (`oop-disputa.md`) caso por caso.
- El perseguidor tiene 4 `LD A,R` y el poseedor varios más; los operandos `SKILL_LUCK_LIMIT` (`$D16D`) y `PUSH_AHEAD_CHANCE` (`$D0C3`) se escriben en `$C71D` y se leen en el poseedor: hay que convertir los dos o dejar la lectura en el código del juego.
- No alcanzó el tiempo de esta pasada para hacerlo con la verificación completa; preferí no dejar un bloque a medias.

## Plan del primer bloque (en orden)

1. **`IA.Nivel` + `IA.Turno` chico: `$C70A-$C75F`** (`testChaserSkillLimited`, `loadSkillLevel`, `loadOptionSkillLevel`, `applySkillLevel`, `testSupportBelongsToZone`, `testDecisionPeriodElapsed`, `stampDecision`). Está repartido entre `$93CB_34` (devuelve 0/2/3/4) y el `switch` de la línea ~11602 de `Emlyn.java`. Es cerrado: entra desde `testComputerEntityRole` y sale a `$C760` (decide), a `label1673` (no decide) o a `entry = 8`. Un método `Match.decides()` que devuelva esas tres salidas reemplaza `$93CB_34` y el `switch`. Incluye la copia de `$FAFD` (mutante sobre operando del nivel: leer `SKILL_TABLE + 3·nivel` una instrucción antes) y el operando automodificado `PERIOD_INDEX_OPERAND` (`$C743`, escrito en `$C739`, releído de memoria en `$C742`).
2. **`IA.Marca` (`$C794`)**: un rol con una sola salida a la conducción; prueba la convención "devuelve la salida".
3. **Perseguidor y poseedor** con la misma convención; el orden de R se cuida igual que el reloj (cada `LD A,R` con su `code.at`).
4. **Conducción** (`$B4B2-$B6C0`) al final, cuando todos los roles que caen en ella ya sean Java: ahí deja de ser etiqueta y pasa a ser un método.

## Líneas

Neto: 0 (sin cambios de código). Se reusó: nada nuevo; la evaluación confirma que `Z80Code.jump` alcanza para el salto de cola.
