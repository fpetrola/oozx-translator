package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Vista de las celdas de trabajo de la geometria: posiciones A y B, sus diferencias, distancia y direccion. Las rutinas que las llenan siguen siendo las del juego. */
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
      return game.mem16(Emlyn.POSITION_A, 0);
   }

   int aY() {
      return game.mem(Emlyn.POSITION_A + 2);
   }

   int bX() {
      return game.mem16(Emlyn.POSITION_B, 0);
   }

   void bX(int x) {
      game.wMem16(Emlyn.POSITION_B, x, 0);
   }

   int bXLow() {
      return game.mem(Emlyn.POSITION_B);
   }

   void bXLow(int x) {
      game.wMem(Emlyn.POSITION_B, x);
   }

   int bY() {
      return game.mem(Emlyn.POSITION_B + 2);
   }

   void bY(int y) {
      game.wMem(Emlyn.POSITION_B + 2, y);
   }

   int deltaX() {
      return game.mem16(Emlyn.DELTA_X, 0);
   }

   int deltaXLow() {
      return game.mem(Emlyn.DELTA_X);
   }

   int deltaXHigh() {
      return game.mem(Emlyn.DELTA_X + 1);
   }

   int deltaY() {
      return game.mem(Emlyn.DELTA_Y);
   }

   void deltaY(int lines) {
      game.wMem(Emlyn.DELTA_Y, lines);
   }

   int distanceLow() {
      return game.mem(Emlyn.DISTANCE);
   }

   int distanceHigh() {
      return game.mem(Emlyn.DISTANCE + 1);
   }

   int direction() {
      return game.mem(Emlyn.DIRECTION_TO_TARGET);
   }

   void direction(int direction) {
      game.wMem(Emlyn.DIRECTION_TO_TARGET, direction);
   }

   void workDirection(int direction) {
      game.wMem(Emlyn.WORK_DIRECTION, direction);
   }
}
