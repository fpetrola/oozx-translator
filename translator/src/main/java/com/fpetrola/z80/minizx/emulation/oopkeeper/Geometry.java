package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Vista de las celdas de trabajo de la geometria: posiciones A y B, sus diferencias, distancia y direccion. Las rutinas que las llenan siguen siendo las del juego. Sus accesos mueven el reloj (Cells): quien las lee con un puntero usa game.mem. */
class Geometry {
   private final Emlyn game;

   Geometry(Emlyn game) {
      this.game = game;
   }

   /** A = posicion de la entidad que esta en IY. */
   void copyA() {
      game.code.call(game::copyEntityIYPosition);
   }

   /** B = posicion de la entidad que esta en IX. */
   void copyB() {
      game.code.call(game::copyEntityIXPosition);
   }

   void ownGoalAsB() {
      game.code.call(game::loadOwnGoalPosition);
   }

   void attackedGoalAsB() {
      game.code.call(game::loadAttackedGoalPosition);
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
