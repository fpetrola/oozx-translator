package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Vista de las celdas de trabajo de la geometria: posiciones A y B, sus diferencias, distancia y direccion. Las rutinas que miden siguen siendo las del juego. Sus accesos mueven el reloj (Cells): quien las lee con un puntero usa game.mem. */
class Geometry {
   private final Emlyn game;

   Geometry(Emlyn game) {
      this.game = game;
   }

   /** CALL $B2E0 en call: A = posicion de la entidad, que esta en IY. */
   void copyA(int call, Entity entity) {
      game.code.at(call);
      game.code.call(() -> copy(0xB2E0, Emlyn.POSITION_A, entity));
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

   void measureDeltas() {
      game.code.call(game::positionDeltaAndQuadrant);
   }

   void measureDistance() {
      game.code.call(game::approximateDistance);
   }

   int measureDirection() {
      game.code.call(game::directionToTarget);
      return game.A();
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
