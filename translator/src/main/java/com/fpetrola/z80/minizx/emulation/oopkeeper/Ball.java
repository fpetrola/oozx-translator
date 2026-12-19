package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Vista de la pelota: la entidad 7 (altura, pique, rumbo y velocidad son sus campos de entidad) mas sus celdas sueltas. */
class Ball extends Entity {
   Ball(Emlyn game) {
      super(game, Emlyn.ENTITIES + 7);
   }

   boolean isLoose() {
      return (game.mem(Emlyn.BALL_OWNER) & 0x80) != 0;
   }

   void heldBy(int entityIndex) {
      game.wMem(Emlyn.BALL_OWNER, entityIndex);
   }

   void setLoose() {
      game.wMem(Emlyn.BALL_OWNER, 0xFF);
   }

   void clearKickPower() {
      game.wMem(Emlyn.KICK_POWER, 0);
   }

   int lastTouch() {
      return game.mem(Emlyn.LAST_TOUCH_IDENTITY);
   }

   void lastTouch(int identity) {
      game.wMem(Emlyn.LAST_TOUCH_IDENTITY, identity);
   }

   void touchCooldown(int cycles) {
      game.wMem(Emlyn.BALL_TOUCH_COOLDOWN, cycles);
   }

   void postReboundCooldown(int cycles) {
      game.wMem(Emlyn.POST_REBOUND_COOLDOWN, cycles);
   }

   int randomReboundDirection() {
      game.code.call(game::randomReboundDirection);
      return game.A();
   }
}
