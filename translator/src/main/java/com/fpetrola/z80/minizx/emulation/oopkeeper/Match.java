package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Vista del partido: estado, turno, temporizador general y opciones, sobre sus celdas. */
class Match {
   private static final int RIGHT_END_IN_VIEW = 0x924E;
   private final Emlyn game;
   private final Z80Code code;

   Match(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   int state() {
      return game.mem(Emlyn.MATCH_STATE);
   }

   boolean penalty() {
      return state() == 0xCC;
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
      code.call(game::startTimer);
   }

   boolean timerElapsed(int ticks) {
      game.A(ticks);
      code.call(game::testTimerElapsed);
      return game.flag(1, false);
   }

   void cameraLead(int identity) {
      game.wMem(Emlyn.CAMERA_LEAD, identity);
   }

   /** $BBBC: busca al arquero entre las entidades en pantalla, de la 6 a la 0, y si esta prueba si ataja. IY y B recorren las entidades como en el original: son los dos registros que el resto del juego sigue viendo mucho despues de volver de aca. */
   void keeperTriesToSave() {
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

   /** $9E36: la mitad de fisica de la interrupcion: frena y mueve la pelota si esta suelta, despues cada jugador del 6 al 0, y baja las esperas del cambio de jugador. IX y B recorren las entidades como en el original: la rutina del cuadro ($A682) lee IX. */
   void moveEntities() {
      Ball ball = game.ball;
      code.enter(0x9E36);
      code.at(0x9E36);
      game.IX(ball.base);
      code.at(0x9E3A);
      game.B(7);
      code.at(0x9E3C);
      if (ball.isLoose()) {
         ball.roll();
         code.jump(0x9E53, 0xA04B);
         ball.move();
         code.jump(0xA0F9, 0xA15A);
         nextEntity(7, 0xA15A, 0xA15C);
         code.jump(0xA15D, 0x9E59);
      } else {
         code.jump(0x9E40, 0x9E56);
         nextEntity(7, 0x9E56, 0x9E58);
      }
      for (int index = 6; index >= 0; index--) {
         new Player(game, Emlyn.ENTITIES + index).physics();
         nextEntity(index, 0xA15A, 0xA15C);
         if (index > 0)
            code.jump(0xA15D, 0x9E59);
         else
            code.at(0xA15D);
      }
      for (int team = 0; team < 2; team++) {
         int start = 0xA160 + team * 10;
         code.at(start);
         int cooldown = game.mem(Emlyn.SWITCH_COOLDOWNS + team);
         if (cooldown == 0)
            code.jump(start + 4, start + 10);
         else {
            code.at(start + 7);
            game.wMem(Emlyn.SWITCH_COOLDOWNS + team, cooldown - 1);
         }
      }
   }

   /** $AE63: tarea 1 del bucle principal: con el contacto permitido, las entidades del 6 al 0 (menos el poseedor) prueban si les llega la pelota; la primera que la toca termina la tarea. IX recorre las entidades como en el original. */
   void contestBall() {
      code.enter(0xAE63);
      code.at(0xAE63);
      if (game.mem(Emlyn.BALL_TOUCH_COOLDOWN) != 0) {
         code.exit(0xAE69);
         return;
      }
      code.jump(0xAE67, 0xAE6C);
      code.at(0xAE6C);
      if ((state() & 0x80) == 0) {
         code.jump(0xAE70, 0xAE69);
         code.exit(0xAE69);
         return;
      }
      code.at(0xAE74);
      game.wMem(Emlyn.SCRATCH_ENTITY, 6);
      code.at(0xAE77);
      game.IX(Emlyn.ENTITIES + 6);
      while (new Player(game, game.IX()).contestBall()) {
         code.at(0xAFEA);
         game.IX(game.IX() - 1 & 0xFFFF);
         code.at(0xAFEC);
         int left = game.mem(Emlyn.SCRATCH_ENTITY) - 1 & 0xFF;
         code.at(0xAFF0);
         game.wMem(Emlyn.SCRATCH_ENTITY, left);
         if (left >= 0x80) {
            code.exit(0xAFF6);
            return;
         }
         code.jump(0xAFF3, 0xAE7B);
      }
   }

   private void nextEntity(int index, int decrementIX, int decrementB) {
      code.at(decrementIX);
      game.IX(Emlyn.ENTITIES + index - 1);
      code.at(decrementB);
      game.B(index - 1 & 0xFF);
   }
}
