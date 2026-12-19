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

   /** $9A42: la tecla T (semifila 0xFB, bit 4) deja QUIT_REQUESTED en 0x10. */
   void readQuitKey() {
      code.at(0x9A44);
      int keys = game.in(0xFBFE, 0x9A44);
      code.at(0x9A4A);
      game.wMem(Emlyn.QUIT_REQUESTED, keys & 0x10 ^ 0x10);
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

   /** $BF2B: tarea 7: con la pelota en juego, cada par (IY de la 6 a la 1, IX las de numero menor) a 1 linea y 3 unidades choca; el primer choque que se resuelve termina la tarea. Siempre sigue en el paso del arbitro ($B710). IX, IY y B recorren como en el original. */
   void collisions() {
      code.enter(0xBF2B);
      code.at(0xBF2B);
      if ((state() & 0x80) == 0) {
         code.exit(0xBF2F);
         return;
      }
      code.at(0xBF32);
      game.IY(Emlyn.ENTITIES + 6);
      code.at(0xBF38);
      game.wMem(Emlyn.SCRATCH_ENTITY, 5);
      int left;
      do {
         code.at(0xBF3B);
         int scratch = game.mem(Emlyn.SCRATCH_ENTITY);
         code.at(0xBF3E);
         game.B(scratch);
         code.at(0xBF3F);
         int b = scratch + 1 & 0xFF;
         game.B(b);
         code.at(0xBF40);
         game.A(scratch);
         code.call(game::entityIndexToIX);
         do {
            int gap = gap();
            if (gap >= 0 && new Player(game, game.IY()).collide(new Player(game, game.IX()), gap))
               return;
            code.at(0xBF72);
            game.IX(game.IX() - 1 & 0xFFFF);
            code.djnz(b, 0xBF74, 0xBF43);
            b = b - 1 & 0xFF;
         } while (b != 0);
         code.at(0xBF76);
         game.IY(game.IY() - 1 & 0xFFFF);
         code.at(0xBF7B);
         left = game.mem(Emlyn.SCRATCH_ENTITY) - 1 & 0xFF;
         game.wMem(Emlyn.SCRATCH_ENTITY, left);
         if (left < 0x80)
            code.jump(0xBF7C, 0xBF3B);
      } while (left < 0x80);
      code.exit(0xBF7F);
   }

   /** $BF43: X de IY + 3 - X de IX - 6 (HL del original) si estan a 1 linea y a 3 unidades; -1 si no, con el reloj en $BF72. Relee TICKS porque la ISR mueve las posiciones. */
   private int gap() {
      code.at(0xBF43);
      int dy = game.iy().y() + 1 & 0xFF;
      code.at(0xBF47);
      if ((dy - game.ix().y() & 0xFF) >= 3) {
         code.jump(0xBF4C, 0xBF72);
         return -1;
      }
      int first, second;
      while (true) {
         code.at(0xBF4E);
         int ticks = game.mem(Emlyn.TICKS);
         code.at(0xBF52);
         first = game.iy().xLow();
         code.at(0xBF55);
         first |= game.iy().xHigh() << 8;
         code.at(0xBF5B);
         second = game.ix().xLow();
         code.at(0xBF5E);
         second |= game.ix().xHigh() << 8;
         code.at(0xBF61);
         if (game.mem(Emlyn.TICKS) == ticks)
            break;
         code.jump(0xBF65, 0xBF4E);
      }
      int ahead = (first + 3 & 0xFFFF) - second;
      if (ahead < 0) {
         code.jump(0xBF69, 0xBF72);
         return -1;
      }
      game.DE(6);
      if (ahead >= 6) {
         code.at(0xBF70);
         return -1;
      }
      code.jump(0xBF70, 0xBF82);
      return ahead - 6 & 0xFFFF;
   }

   private void nextEntity(int index, int decrementIX, int decrementB) {
      code.at(decrementIX);
      game.IX(Emlyn.ENTITIES + index - 1);
      code.at(decrementB);
      game.B(index - 1 & 0xFF);
   }
}
