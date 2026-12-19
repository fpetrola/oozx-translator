package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Vista del partido: estado, turno, temporizador general y opciones, sobre sus celdas. */
class Match {
   private static final int RIGHT_END_IN_VIEW = 0x924E;
   private final Emlyn game;

   Match(Emlyn game) {
      this.game = game;
   }

   int state() {
      return game.mem(Emlyn.MATCH_STATE);
   }

   void keeperHoldsBall() {
      game.wMem(Emlyn.MATCH_STATE, 0xCA);
   }

   boolean rightEndInView() {
      return game.mem(RIGHT_END_IN_VIEW) != 0;
   }

   int entityInTurn() {
      return game.mem(Emlyn.ROUND_ROBIN_ENTITY);
   }

   boolean autoGoalie() {
      return game.mem(Emlyn.OPTION_AUTO_GOALIE) != 0;
   }

   boolean timerStarted() {
      return game.mem(Emlyn.TIMER_START) != 0;
   }

   void startTimer() {
      game.code.call(game::startTimer);
   }

   boolean timerElapsed(int ticks) {
      game.A(ticks);
      game.code.call(game::testTimerElapsed);
      return game.flag(1, false);
   }

   void cameraLead(int identity) {
      game.wMem(Emlyn.CAMERA_LEAD, identity);
   }

   /** $BBBC: busca al arquero entre las entidades en pantalla, de la 6 a la 0, y si esta prueba si ataja. IY y B recorren las entidades como en el original: son los dos registros que el resto del juego sigue viendo mucho despues de volver de aca. */
   void keeperTriesToSave() {
      Z80Code code = game.code;
      code.enter(0xBBBC);
      code.at(0xBBBE);
      game.IY(Emlyn.ENTITIES + 6);
      for (int index = 6; index >= 0; index--) {
         Keeper candidate = new Keeper(game, game.IY());
         code.at(0xBBC2);
         game.B(index);
         if (candidate.isKeeper()) {
            code.jump(0xBBC7, 0xBBCE);
            candidate.tryToSave();
            return;
         }
         code.at(0xBBC9);
         game.IY(candidate.base - 1);
         if (index > 0)
            code.jump(0xBBCB, 0xBBC2);
      }
      code.at(0xBBCD);
   }
}
