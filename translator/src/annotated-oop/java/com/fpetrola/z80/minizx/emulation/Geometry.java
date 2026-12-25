package com.fpetrola.z80.minizx.emulation;

import java.util.OptionalInt;

/** Vista de las celdas de trabajo de la geometria: posiciones A y B, sus diferencias, distancia y direccion. Las rutinas que miden siguen siendo las del juego. Sus accesos mueven el reloj (Cells): quien las lee con un puntero usa game.mem. */
class Geometry {
   private static final int DIRECTION_BY_OCTANT = 0xB3B8;
   private final Emlyn game;

   Geometry(Emlyn game) {
      this.game = game;
   }

   /** CALL $B2E0 en call: A = posicion de la entidad, que esta en IY. */
   int copyA(int call, Entity entity) {
      game.code.at(call);
      return game.code.call(0xB2E0, () -> copy(0xB2E0, Emlyn.POSITION_A, entity));
   }

   /** CALL $B2FE en call: B = posicion de la entidad, que esta en IX. */
   void copyB(int call, Entity entity) {
      game.code.at(call);
      game.code.call(() -> copy(0xB2FE, Emlyn.POSITION_B, entity));
   }

   /** Repite la copia hasta que la interrupcion, que mueve las posiciones, no corra en el medio: lee TICKS con un puntero, sin aviso. Devuelve ese tick, que el codigo sin convertir compara. */
   int copy(int routine, int position, Entity entity) {
      Z80Code code = game.code;
      code.enter(routine);
      code.push(routine);
      code.push(routine + 1);
      int ticks;
      do {
         code.at(routine + 5);
         ticks = game.cells.value(Emlyn.TICKS);
         code.push(routine + 6);
         int x = entity.x(routine + 7, routine + 10);
         game.cells.set16(position, x);
         int y = entity.y();
         game.cells.set(position + 2, y);
         code.pop(routine + 23);
         code.at(routine + 24);
      } while (code.branch(routine + 25, game.cells.value(Emlyn.TICKS) != ticks));
      code.pop(routine + 27);
      code.pop(routine + 28);
      code.exit(routine + 29);
      return ticks;
   }

   void ownGoalAsB(int call, Player player) {
      game.code.at(call);
      game.code.call(() -> goalAsB(0xD403, player));
   }

   void attackedGoalAsB(int call, Player player) {
      game.code.at(call);
      game.code.call(() -> goalAsB(0xD40B, player));
   }

   /** B = el centro del arco propio ($D403) o del que ataca ($D40B) el jugador, que esta en IY. */
   void goalAsB(int routine, Player player) {
      game.code.enter(routine);
      boolean left = player.attacksLeft();
      game.code.branch(routine + 4, left);
      bX(left == (routine == 0xD40B) ? 39 : 573);
      bY(111);
      game.code.exit(0xD41C);
   }

   void measureDeltas(int call) {
      game.code.at(call);
      game.code.call(this::computeDeltas);
   }

   /** $B31C: de A a B, DELTA_Y y DELTA_X en valor absoluto y el cuadrante en DIRECTION_TO_TARGET (0 arriba-derecha y sigue en el sentido del reloj). */
   void computeDeltas() {
      Z80Code code = game.code;
      code.enter(0xB31C);
      direction(1);
      code.push(0xB321);
      code.push(0xB322);
      int bY = bY();
      code.at(0xB329);
      int down = bY - game.cells.value(Emlyn.POSITION_A + 2);
      if (!code.branch(0xB32A, down >= 0)) {
         code.at(0xB331);
         game.cells.store(Emlyn.DIRECTION_TO_TARGET, game.cells.value(Emlyn.DIRECTION_TO_TARGET) - 1 & 0xFF);
      }
      deltaY(Math.abs(down));
      int bX = bX(), right = bX - aX();
      code.push(0xB33D);
      boolean mirrored = !code.branch(0xB340, right >= 0);
      if (mirrored)
         code.pop(0xB342);
      game.cells.set16(Emlyn.DELTA_X, Math.abs(right));
      if (mirrored) {
         int quadrant = direction();
         direction(quadrant ^ 3);
      } else
         code.pop(0xB357);
      code.pop(0xB358);
      code.pop(0xB359);
      code.exit(0xB35A);
   }

   boolean measureDistance(int call) {
      game.code.at(call);
      return game.code.call(0xB6C0, this::computeDistance);
   }

   /** $B6C0: DISTANCE = max(2 * DELTA_X, 3 * DELTA_Y). Si no supera MIN_DISTANCE, lo reemplaza y devuelve true. */
   boolean computeDistance() {
      Z80Code code = game.code;
      code.enter(0xB6C0);
      int tall = multiple(tall(), tall()) & 0xFFFF, wide = deltaX() * 2;
      code.push(0xB6CE);
      if (code.branch(0xB6D1, under(wide, tall))) {
         game.cells.set16(Emlyn.DISTANCE, tall);
         code.pop(0xB6DD);
      } else {
         code.pop(0xB6D3);
         game.cells.set16(Emlyn.DISTANCE, wide);
      }
      int best = game.cells.get16(Emlyn.MIN_DISTANCE), distance = game.cells.get16(Emlyn.DISTANCE);
      boolean nearer = !code.branch(0xB6E8, best < distance);
      if (nearer)
         game.cells.set16(Emlyn.MIN_DISTANCE, distance);
      code.exit(0xB6EE);
      return nearer;
   }

   /** MIN_DISTANCE = DISTANCE: el minimo a superar es la ultima medida. */
   void distanceToBeat() {
      int distance = game.cells.get16(Emlyn.DISTANCE);
      game.cells.set16(Emlyn.MIN_DISTANCE, distance);
   }

   int measureDirection(int call) {
      game.code.at(call);
      return game.code.call(0xB35B, this::computeDirection);
   }

   /** $B35B: DIRECTION_TO_TARGET = la mas cercana de las 8 direcciones de A a B. Quien ya mira en diagonal (WORK_DIRECTION) la conserva con mas margen: 4 a 1 en vez de 3 a 1. */
   int computeDirection() {
      Z80Code code = game.code;
      code.enter(0xB35B);
      measureDeltas(0xB35B);
      code.push(0xB35E);
      code.push(0xB35F);
      int wide = deltaX(), tall = tall();
      boolean vertical, horizontal = false;
      if (code.branch(0xB36C, (game.cells.get(Emlyn.WORK_DIRECTION) & 0x10) == 0)) {
         wide = multiple(wide, deltaX());
         tall = tall();
         vertical = code.branch(0xB38C, under(wide, tall));
         if (!vertical)
            horizontal = !code.branch(0xB39A, !under(multiple(tall, tall()), deltaX()));
      } else {
         vertical = code.branch(0xB372, under(multiple(wide, wide * 2 & 0xFFFF), tall));
         if (!vertical)
            horizontal = code.branch(0xB37C, under(multiple(tall, tall * 2 & 0xFFFF), deltaX()));
      }
      int octant = direction() + (vertical ? 8 : horizontal ? 4 : 0) & 0xFF;
      code.at(0xB3B1);
      int direction = game.mem(DIRECTION_BY_OCTANT + octant);
      direction(direction);
      code.pop(0xB3B5);
      code.pop(0xB3B6);
      code.exit(0xB3B7);
      return direction;
   }

   /** DELTA_Y como palabra, que es como la leen las cuentas. */
   private int tall() {
      return game.cells.get16(Emlyn.DELTA_Y);
   }

   private static int multiple(int side, int more) {
      return (side * 2 & 0xFFFF) + more;
   }

   /** Compara como el Z80 una suma de 17 bits: el acarreo entra en el SBC. */
   private static boolean under(int sum, int other) {
      return (sum & 0xFFFF) - (sum >> 16) < other;
   }

   /** CALL $CCA2 en call: x es la de B o esta mas a la derecha. */
   boolean reachesB(int call, int x) {
      game.code.at(call);
      return game.code.call(0xCCA2, () -> reachesB(x));
   }

   boolean reachesB(int x) {
      game.code.enter(0xCCA2);
      game.code.push(0xCCA2);
      int bX = bX();
      game.code.pop(0xCCAA);
      game.code.exit(0xCCAC);
      return x >= bX;
   }

   OptionalInt goalLineBeforeB(int call, int margin) {
      game.code.at(call);
      return game.code.call(0xCC8E, () -> goalLine(margin));
   }

   /** $CC8E: la X, a la altura de B, de la paralela a margin de la linea de fondo de su lado (que es inclinada), si B esta entre las dos. */
   OptionalInt goalLine(int margin) {
      Z80Code code = game.code;
      code.enter(0xCC8E);
      boolean right = game.cells.get(Emlyn.POSITION_B + 1) != 0, beyond;
      code.branch(0xCC95, right);
      int y = bY(), line = right ? 0x206 + (y >> 1) - margin : (0xBD - y & 0xFF) / 2 + margin;
      if (right) {
         beyond = !reachesB(0xCCBC, line);
         code.exit(0xCCC0);
      } else {
         code.at(0xCCA1);
         beyond = reachesB(line);
      }
      return beyond ? OptionalInt.of(line) : OptionalInt.empty();
   }

   int fineDirection() {
      game.code.call(game::fineDirectionToTarget);
      return game.A();
   }

   int aX() {
      return game.cells.get16(Emlyn.POSITION_A);
   }

   int aY() {
      return game.cells.get(Emlyn.POSITION_A + 2);
   }

   int bX() {
      return game.cells.get16(Emlyn.POSITION_B);
   }

   void bX(int x) {
      game.cells.set16(Emlyn.POSITION_B, x);
   }

   int bXLow() {
      return game.cells.get(Emlyn.POSITION_B);
   }

   void bXLow(int x) {
      game.cells.set(Emlyn.POSITION_B, x);
   }

   int bY() {
      return game.cells.get(Emlyn.POSITION_B + 2);
   }

   void bY(int y) {
      game.cells.set(Emlyn.POSITION_B + 2, y);
   }

   int deltaX() {
      return game.cells.get16(Emlyn.DELTA_X);
   }

   int deltaXLow() {
      return game.cells.get(Emlyn.DELTA_X);
   }

   int deltaXHigh() {
      return game.cells.get(Emlyn.DELTA_X + 1);
   }

   int deltaY() {
      return game.cells.get(Emlyn.DELTA_Y);
   }

   void deltaY(int lines) {
      game.cells.set(Emlyn.DELTA_Y, lines);
   }

   int distanceLow() {
      return game.cells.get(Emlyn.DISTANCE);
   }

   int distanceHigh() {
      return game.cells.get(Emlyn.DISTANCE + 1);
   }

   int direction() {
      return game.cells.get(Emlyn.DIRECTION_TO_TARGET);
   }

   void direction(int direction) {
      game.cells.set(Emlyn.DIRECTION_TO_TARGET, direction);
   }

   void workDirection(int direction) {
      game.cells.set(Emlyn.WORK_DIRECTION, direction);
   }
}
