package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Vista de una entidad (6 jugadores en pantalla y la pelota): una columna de las tablas paralelas, base = ENTITIES + indice. No guarda estado: lee y escribe la memoria del juego. */
class Entity {
   enum Action {
      RUN, BALL_OVERHEAD, READY, JUMP, DIVE, DIVE_OTHER_SIDE, STRETCH, STRETCH_OTHER_SIDE, HEADER, PUNT, CROUCH, SLIDE, VOLLEY, CELEBRATE, FOULED;

      boolean atLeast(Action other) {
         return compareTo(other) >= 0;
      }
   }

   final Emlyn game;
   final int base;

   Entity(Emlyn game, int base) {
      this.game = game;
      this.base = base;
   }

   private int get(int field) {
      return game.mem(base + field);
   }

   private void set(int field, int value) {
      game.wMem(base + field, value);
   }

   int index() {
      return base - Emlyn.ENTITIES;
   }

   int identity() {
      return get(Emlyn.ENTITY_IDENTITY);
   }

   boolean isKeeper() {
      return (identity() & 0x7F) == 0;
   }

   boolean attacksLeft() {
      return (identity() & 0x80) != 0;
   }

   Action action() {
      return Action.values()[get(Emlyn.ENTITY_ACTION)];
   }

   void action(Action action) {
      set(Emlyn.ENTITY_ACTION, action.ordinal());
   }

   int actionTimer() {
      return get(Emlyn.ENTITY_ACTION_TIMER);
   }

   void actionTimer(int cycles) {
      set(Emlyn.ENTITY_ACTION_TIMER, cycles);
   }

   int height() {
      return get(Emlyn.ENTITY_HEIGHT);
   }

   void height(int height) {
      set(Emlyn.ENTITY_HEIGHT, height);
   }

   int state() {
      return get(Emlyn.ENTITY_STATE);
   }

   int joystick() {
      return get(Emlyn.ENTITY_JOYSTICK);
   }

   int control() {
      return get(Emlyn.ENTITY_CONTROL);
   }

   boolean frozen() {
      return get(Emlyn.ENTITY_FROZEN) != 0;
   }

   int jumpPhase() {
      return get(Emlyn.ENTITY_JUMP_PHASE);
   }

   void jumpPhase(int phase) {
      set(Emlyn.ENTITY_JUMP_PHASE, phase);
   }

   int direction() {
      return get(Emlyn.ENTITY_DIRECTION);
   }

   void direction(int direction) {
      set(Emlyn.ENTITY_DIRECTION, direction);
   }

   int speed() {
      return get(Emlyn.ENTITY_SPEED);
   }

   void speed(int speed) {
      set(Emlyn.ENTITY_SPEED, speed);
   }

   int y() {
      return get(Emlyn.ENTITY_Y);
   }

   void y(int y) {
      set(Emlyn.ENTITY_Y, y);
   }

   int xLow() {
      return get(Emlyn.ENTITY_X_LOW);
   }

   void xLow(int x) {
      set(Emlyn.ENTITY_X_LOW, x);
   }

   int xHigh() {
      return get(Emlyn.ENTITY_X_HIGH);
   }

   void xHigh(int x) {
      set(Emlyn.ENTITY_X_HIGH, x);
   }

   void releaseJoystick() {
      set(Emlyn.ENTITY_JOYSTICK, 0);
   }

   void becomeKeeperWithBall() {
      set(Emlyn.ENTITY_STATE, 10);
   }

   /** El resto del juego recibe "la entidad" en IY (o IX): asi se la pasa quien llama a sus rutinas. */
   void asIY() {
      game.IY(base);
   }

   void asIX() {
      game.IX(base);
   }
}
