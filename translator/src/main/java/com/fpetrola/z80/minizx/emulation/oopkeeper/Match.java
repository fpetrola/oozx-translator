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
            nextB(b, 0xBF74, 0xBF43);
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
      int dy = iy().y() + 1 & 0xFF;
      code.at(0xBF47);
      if ((dy - ix().y() & 0xFF) >= 3) {
         code.jump(0xBF4C, 0xBF72);
         return -1;
      }
      int first, second;
      while (true) {
         code.at(0xBF4E);
         int ticks = game.mem(Emlyn.TICKS);
         code.at(0xBF52);
         first = iy().xLow();
         code.at(0xBF55);
         first |= iy().xHigh() << 8;
         code.at(0xBF5B);
         second = ix().xLow();
         code.at(0xBF5E);
         second |= ix().xHigh() << 8;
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

   /** $C6F2: decide ahora la entidad de la computadora en IY? El estado 0, las reanudaciones (5 o mas) y el perseguidor del equipo del humano, siempre; el resto cuando paso su periodo (DECISION_PERIODS; el del perseguidor rival sale del nivel). Devuelve a donde sigue el original: $C760 decide, $C6AC pasa a la entidad anterior, $C83B la marca o el apoyo vuelve a su zona. */
   int decides() {
      code.enter(0xC6F2);
      code.at(0xC6F2);
      int state = iy().state();
      code.at(0xC6F5);
      if (state == 0)
         return jump(0xC6F6, 0xC760);
      code.at(0xC6F6);
      int index;
      if ((state & 0x80) != 0) {
         code.at(0xC6FB);
         index = entityInTurn() + 5 & 0xFF;
         code.jump(0xC700, 0xC739);
      } else {
         code.jump(0xC6F8, 0xC702);
         code.at(0xC702);
         if (state >= 5)
            return jump(0xC704, 0xC760);
         code.at(0xC706);
         if (state != 1) {
            code.jump(0xC708, 0xC739);
            index = state;
         } else
            return chaserDecides();
      }
      code.at(0xC739);
      game.wMem(Emlyn.PERIOD_INDEX_OPERAND, index);
      code.at(0xC73C);
      code.call(game::classifyCameraZone);
      if (game.flag(64, true))
         return jump(0xC73F, 0xC83B);
      code.at(0xC742);
      return periodElapsed(game.mem(Emlyn.PERIOD_INDEX_OPERAND));
   }

   /** $C70A: el perseguidor rival (testSkillLimitedEntity) copia los 3 bytes de su nivel de SKILL_TABLE: SKILL_LUCK_LIMIT, PUSH_AHEAD_CHANCE y su periodo. */
   private int chaserDecides() {
      code.at(0xC70A);
      code.call(game::testSkillLimitedEntity);
      if (game.flag(128, true))
         return jump(0xC70D, 0xC760);
      code.at(0xC712);
      int level = 10;
      if (game.mem(Emlyn.OPTION_GAME_MODE) == 3)
         code.jump(0xC717, 0xC71D);
      else {
         code.at(0xC719);
         level = game.mem(Emlyn.OPTION_SKILL_LEVEL);
      }
      int skill = Emlyn.SKILL_TABLE + 3 * level;
      code.at(0xC725);
      int luck = game.mem(skill & 0xFFFF);
      code.at(0xC726);
      game.wMem(Emlyn.SKILL_LUCK_LIMIT, luck);
      code.at(0xC72A);
      int push = game.mem(skill + 1 & 0xFFFF);
      code.at(0xC72B);
      game.wMem(Emlyn.PUSH_AHEAD_CHANCE, push);
      code.at(0xC72F);
      int period = game.mem(skill + 2 & 0xFFFF);
      code.at(0xC730);
      game.HL(Emlyn.DECISION_PERIODS);
      code.at(0xC733);
      code.call(game::teamIndexFromFirstTeam);
      code.at(0xC736);
      game.wMem(game.HL(), period);
      int team = game.A();
      code.jump(0xC737, 0xC744);
      return periodElapsed(team);
   }

   /** $C744: ROUND_ROBIN_LAPS - DECISION_STAMPS[indice] contra DECISION_PERIODS[indice]; si paso, anota la vuelta. DE, HL e IX quedan como en el original: la marca en reanudacion ($C916) usa HL. */
   private int periodElapsed(int index) {
      int stamp = Emlyn.DECISION_STAMPS + index;
      code.at(0xC745);
      game.DE(index);
      code.at(0xC74A);
      game.HL(stamp);
      code.at(0xC74B);
      game.push(stamp);
      code.at(0xC74C);
      game.IX(game.pop());
      code.at(0xC74E);
      int laps = game.mem(Emlyn.ROUND_ROBIN_LAPS);
      code.at(0xC751);
      int elapsed = laps - game.mem(stamp) & 0xFF;
      code.at(0xC754);
      if (elapsed < game.mem(stamp + 12))
         return jump(0xC757, 0xC6AC);
      code.at(0xC75A);
      int now = game.mem(Emlyn.ROUND_ROBIN_LAPS);
      code.at(0xC75D);
      game.wMem(stamp, now);
      return 0xC760;
   }

   /** $C794: el que marca (IY) a la entidad marked la anota en MARKED_ENTITY_OPERAND. Devuelve a donde sigue el original: $B42A si tenia el disparo apretado (lo suelta), $C7B4 se queda parado (practica, rival del primer equipo), $C83B vuelve a la formacion (fuera de su zona), $C7CE elige segun la reanudacion. */
   int mark(int marked) {
      Entity marker = iy();
      code.enter(0xC794);
      code.at(0xC794);
      game.wMem(Emlyn.MARKED_ENTITY_OPERAND, marked);
      code.at(0xC797);
      int joystick = marker.joystick();
      code.at(0xC79A);
      if ((joystick | marker.get(Emlyn.ENTITY_FIRE_HELD)) >= 0x10) {
         code.at(0xC7A3);
         marker.releaseJoystick();
         return jump(0xC7A6, 0xB42A);
      }
      code.jump(0xC79F, 0xC7A9);
      code.at(0xC7A9);
      if (game.mem(Emlyn.OPTION_PRACTISE) == 0)
         code.jump(0xC7AD, 0xC7BE);
      else {
         code.at(0xC7AF);
         code.call(game::teamIndexFromFirstTeam);
         if (game.flag(64, true)) {
            code.at(0xC7B2);
            return 0xC7B4;
         }
         code.jump(0xC7B2, 0xC7BE);
      }
      code.at(0xC7BE);
      code.call(game::classifyCameraZone);
      if (game.flag(64, false))
         return jump(0xC7C1, 0xC7CE);
      code.at(0xC7C1);
      return jump(0xC7C3, 0xC83B);
   }

   /** $C7EE: el que marca (IY) se para al costado del marcado (MARKED_ENTITY_OPERAND, escrito en $C794): POSITION_B = el marcado + MARK_OFFSETS[direccion del marcado hacia la pelota, o hacia el arco propio en la zona 0]. Sigue en la conduccion ($B4AF). */
   void markTarget() {
      Geometry geometry = game.geometry;
      code.enter(0xC7EE);
      code.at(0xC7EE);
      int marked = game.mem(Emlyn.MARKED_ENTITY_OPERAND);
      code.at(0xC7F0);
      game.push(game.IY());
      code.at(0xC7F2);
      game.A(marked);
      code.call(game::entityIndexToIY);
      code.at(0xC7F5);
      geometry.copyA();
      code.at(0xC7F8);
      game.IY(game.pop());
      code.at(0xC7FA);
      if (game.mem(Emlyn.CAMERA_ZONE) != 0)
         code.jump(0xC7FE, 0xC803);
      else {
         code.at(0xC800);
         geometry.ownGoalAsB();
      }
      code.at(0xC803);
      geometry.measureDirection();
      code.at(0xC806);
      int direction = geometry.direction();
      int offset = Emlyn.MARK_OFFSETS + ((direction >> 3 | direction << 5) & 0xFF);
      code.at(0xC813);
      int y = geometry.aY();
      code.at(0xC816);
      y = y + game.mem(offset) & 0xFF;
      code.at(0xC817);
      geometry.bY(y);
      code.at(0xC81B);
      int dx = (byte) game.mem(offset + 1);
      if (dx >= 0)
         code.jump(0xC81E, 0xC821);
      code.at(0xC821);
      int x = geometry.aX();
      code.at(0xC825);
      geometry.bX(x + dx & 0xFFFF);
      code.jump(0xC828, 0xB4AF);
   }

   private int jump(int address, int target) {
      code.jump(address, target);
      return target;
   }

   /** $C614: reparto de roles: la pelota adelantada segun su velocidad es el destino; el equipo que ataca elige perseguidor y sus tres apoyos (estados 2, 3 y 4); despues el otro equipo elige perseguidor y pone un marcador sobre cada apoyo. Los apoyos quedan escritos en los operandos de $C65E, $C666 y $C66E, que se releen ahi. */
   void assignRoles() {
      code.at(0xC614);
      game.IX(game.ball.base);
      code.at(0xC618);
      game.geometry.copyB();
      code.at(0xC61B);
      int lead = game.mem(Emlyn.BALL_SPEED) >> 4;
      code.at(0xC626);
      game.A(lead);
      code.call(game::projectPositionBAlongHeading);
      code.at(0xC629);
      code.call(0xD46B, this::chooseChaser);
      code.at(0xC62C);
      int chaser = game.mem(Emlyn.CHOSEN_ENTITY);
      code.at(0xC62F);
      game.wMem(Emlyn.POSSESSION_LEADER, chaser);
      for (int role = 2; role <= 4; role++) {
         int at = 0xC632 + (role - 2) * 10;
         code.at(at);
         int supporter = code.call(0xD5AD, this::mostAdvancedFreeTeammate);
         code.at(at + 3);
         game.wMem(Emlyn.MARKED_ATTACKER_OPERANDS + (role - 2) * 8, supporter);
         code.at(at + 6);
         ix().state(role);
      }
      code.at(0xC650);
      int side = game.mem(Emlyn.ATTACKING_SIDE);
      code.at(0xC655);
      game.wMem(Emlyn.ATTACKING_SIDE, side ^ 0x80);
      code.at(0xC658);
      code.call(0xD46B, this::chooseChaser);
      for (int support = 0; support < 3; support++) {
         int at = 0xC65B + support * 8;
         code.at(at);
         code.call(0xD5AD, this::mostAdvancedFreeTeammate);
         code.at(at + 3);
         int attacker = game.mem(Emlyn.MARKED_ATTACKER_OPERANDS + support * 8);
         code.at(at + 5);
         code.call(0xC6C1, () -> markOrSupport(attacker));
      }
   }

   private boolean rival(int sideAt, int identityAt, Entity entity) {
      code.at(sideAt);
      int side = game.mem(Emlyn.ATTACKING_SIDE);
      code.at(identityAt);
      return ((side ^ entity.identity()) & 0x80) != 0;
   }

   private Entity ix() {
      return new Entity(game, game.IX());
   }

   private Entity iy() {
      return new Entity(game, game.IY());
   }

   /** $C6C1: el defensor en IX marca al atacante (estado 0x80 + su entidad); sin atacante (7) es apoyo 3, o 4 si un companero ya tiene el 3. */
   private Void markOrSupport(int attacker) {
      code.at(0xC6C1);
      int state = attacker | 0x80;
      if (attacker != 7)
         code.jump(0xC6C3, 0xC6EC);
      else
         state = supportSlot();
      code.at(0xC6EE);
      ix().state(state);
      code.exit(0xC6F1);
      return null;
   }

   private int supportSlot() {
      code.at(0xC6C5);
      game.B(7);
      code.at(0xC6C7);
      game.IY(Emlyn.ENTITIES + 6);
      for (int b = 7; b > 0; b--) {
         code.at(0xC6CB);
         int me = ix().identity();
         code.at(0xC6CE);
         if (me == iy().identity())
            code.jump(0xC6D1, 0xC6E0);
         else {
            code.at(0xC6D3);
            if (((me ^ iy().identity()) & 0x80) != 0)
               code.jump(0xC6D6, 0xC6E0);
            else {
               code.at(0xC6D9);
               if (iy().state() == 3) {
                  code.jump(0xC6DE, 0xC6E8);
                  code.jump(0xC6EA, 0xC6EE);
                  return 4;
               }
            }
         }
         code.at(0xC6E0);
         game.IY(game.IY() - 1);
         nextB(b, 0xC6E2, 0xC6CB);
      }
      code.jump(0xC6E6, 0xC6EE);
      return 3;
   }

   private void nextB(int b, int djnz, int loop) {
      if ((b - 1 & 0xFF) != 0)
         code.jump(djnz, loop);
      else
         code.at(djnz);
      game.B(b - 1 & 0xFF);
   }

   /** $D46B: el perseguidor del equipo ATTACKING_SIDE en CHOSEN_ENTITY. El poseedor, si es de ese equipo; si no, 1 de cada 8 ticks el mas cercano a POSITION_B entre los libres (en una reanudacion se queda el que estaba), y los otros ticks POSSESSION_LEADER. El elegido recibe el mando de su equipo si hace falta. */
   private Void chooseChaser() {
      code.at(0xD46D);
      game.wMem(Emlyn.CHOSEN_ENTITY, 0xFF);
      code.at(0xD470);
      game.wMem(Emlyn.MIN_DISTANCE + 1, 0xFF);
      code.at(0xD473);
      int owner = game.mem(Emlyn.BALL_OWNER);
      if (owner >= 0x80) {
         code.jump(0xD477, 0xD4C1);
         return reelect();
      }
      code.at(0xD47A);
      game.A(owner);
      code.call(game::entityIndexToIY);
      if (rival(0xD47D, 0xD480, iy())) {
         code.jump(0xD483, 0xD4C1);
         return reelect();
      }
      code.at(0xD486);
      int state = iy().state();
      if (state == 1) {
         code.jump(0xD48B, 0xD4B4);
         return ownerChases();
      }
      if (state > 1) {
         code.jump(0xD48D, 0xD4C1);
         return reelect();
      }
      code.at(0xD48F);
      iy().state(1);
      code.at(0xD493);
      game.B(7);
      code.at(0xD495);
      game.IX(Emlyn.ENTITIES + 6);
      for (int b = 7; b > 0; b--) {
         if (rival(0xD499, 0xD49C, ix()))
            code.jump(0xD49F, 0xD4BB);
         else {
            code.at(0xD4A2);
            if ((game.mem(Emlyn.BALL_OWNER) + 1 & 0xFF) == b)
               code.jump(0xD4A7, 0xD4BB);
            else {
               code.at(0xD4A9);
               if (ix().state() != 1)
                  code.jump(0xD4AE, 0xD4BB);
               else {
                  code.at(0xD4B0);
                  ix().state(0);
                  return ownerChases();
               }
            }
         }
         code.at(0xD4BB);
         game.IX(game.IX() - 1);
         nextB(b, 0xD4BD, 0xD499);
      }
      code.jump(0xD4BF, 0xD4B4);
      return ownerChases();
   }

   private Void ownerChases() {
      code.at(0xD4B4);
      int owner = game.mem(Emlyn.BALL_OWNER);
      code.at(0xD4B7);
      game.wMem(Emlyn.CHOSEN_ENTITY, owner);
      code.exit(0xD4BA);
      return null;
   }

   private Void keepLeader() {
      code.at(0xD4D1);
      int leader = game.mem(Emlyn.POSSESSION_LEADER);
      code.at(0xD4D4);
      game.wMem(Emlyn.CHOSEN_ENTITY, leader);
      code.exit(0xD4D7);
      return null;
   }

   private Void reelect() {
      code.at(0xD4C1);
      int side = game.mem(Emlyn.ATTACKING_SIDE);
      code.at(0xD4C7);
      game.wMem(Emlyn.SCRATCH_VALUE, side >> 7 & 1);
      code.at(0xD4CA);
      if ((game.mem(Emlyn.TICKS) & 7) != 0)
         return keepLeader();
      code.jump(0xD4CF, 0xD4D8);
      code.at(0xD4D8);
      game.IY(Emlyn.ENTITIES + 6);
      code.at(0xD4DC);
      game.B(7);
      nearestFree();
      code.at(0xD531);
      int chosen = game.mem(Emlyn.CHOSEN_ENTITY);
      if (chosen >= 0x80) {
         code.jump(0xD535, 0xD4D1);
         return keepLeader();
      }
      code.at(0xD538);
      game.A(chosen);
      code.call(game::entityIndexToIX);
      code.at(0xD53B);
      if (ix().state() == 0x0C)
         code.jump(0xD540, 0xD546);
      else {
         code.at(0xD542);
         ix().state(1);
      }
      code.at(0xD546);
      if ((ix().control() & 0xC0) != 0) {
         code.exit(0xD54B);
         return null;
      }
      return handOverControl();
   }

   /** $D4DE: recorre de la 6 a la 0 y deja en CHOSEN_ENTITY la mas cercana; con una reanudacion en curso, el perseguidor que ya estaba. */
   private void nearestFree() {
      for (int b = 7; b > 0; b--) {
         Entity entity = iy();
         if (rival(0xD4DE, 0xD4E1, entity))
            code.jump(0xD4E4, 0xD52D);
         else {
            code.at(0xD4E7);
            int state = entity.state();
            boolean chasing = state == 1;
            if (chasing)
               code.jump(0xD4EC, 0xD4F2);
            else {
               code.at(0xD4EE);
               chasing = state == 0x0C;
               if (!chasing)
                  code.jump(0xD4F0, 0xD505);
            }
            if (chasing) {
               code.at(0xD4F2);
               if ((game.mem(Emlyn.MATCH_STATE) & 0x0F) != 0) {
                  code.at(0xD4FB);
                  game.wMem(Emlyn.CHOSEN_ENTITY, b - 1);
                  code.jump(0xD4FE, 0xD531);
                  return;
               }
               code.jump(0xD4F7, 0xD500);
               code.at(0xD502);
               entity.state(0);
               state = 0;
            }
            code.at(0xD505);
            if (state != 0)
               code.jump(0xD506, 0xD52D);
            else
               tryNearest(entity, b - 1);
         }
         code.at(0xD52D);
         game.IY(entity.base - 1);
         nextB(b, 0xD52F, 0xD4DE);
      }
   }

   /** $D508: si no acaba de patear, no es el arquero y esta mas cerca de POSITION_B que la mejor hasta ahora, pasa a ser la elegida. */
   private void tryNearest(Entity entity, int index) {
      code.at(0xD508);
      int lastTouch = game.mem(Emlyn.LAST_TOUCH_IDENTITY);
      code.at(0xD50B);
      if (lastTouch != entity.identity())
         code.jump(0xD50E, 0xD516);
      else {
         code.at(0xD510);
         if ((game.mem(Emlyn.KICKER_LOCKOUT) & 0x80) != 0) {
            code.jump(0xD514, 0xD52D);
            return;
         }
      }
      code.at(0xD516);
      if (entity.isKeeper()) {
         code.jump(0xD51B, 0xD52D);
         return;
      }
      code.at(0xD51D);
      game.geometry.copyA();
      code.at(0xD520);
      game.geometry.measureDeltas();
      code.at(0xD523);
      game.geometry.measureDistance();
      if (game.flag(1, false)) {
         code.jump(0xD526, 0xD52D);
         return;
      }
      code.at(0xD52A);
      game.wMem(Emlyn.CHOSEN_ENTITY, index);
   }

   /** $D54C: el elegido (IX) toma el mando de su equipo si el mando esta en otro jugador y la espera del cambio termino: siempre en demostracion y para el rival del primer equipo, con OPTION_AUTO_RESELECT para el resto. */
   private Void handOverControl() {
      code.at(0xD54C);
      int team = game.mem(Emlyn.SCRATCH_VALUE);
      if (team == 0)
         code.jump(0xD553, 0xD556);
      int cooldown = Emlyn.SWITCH_COOLDOWNS + (team == 0 ? 0 : 1);
      code.at(0xD556);
      if (game.mem(cooldown) != 0) {
         code.exit(0xD558);
         return null;
      }
      code.at(0xD559);
      game.wMem(cooldown, 0x28);
      code.at(0xD55B);
      int mode = game.mem(Emlyn.OPTION_GAME_MODE);
      boolean always = mode == 3;
      if (always)
         code.jump(0xD560, 0xD571);
      else if (mode == 1)
         code.jump(0xD564, 0xD5A6);
      else {
         code.at(0xD566);
         int side = game.mem(Emlyn.ATTACKING_SIDE);
         code.at(0xD56A);
         always = ((game.mem(Emlyn.FIRST_TEAM_SIDE) ^ side) & 0x80) != 0;
         if (!always)
            code.jump(0xD56E, 0xD5A6);
      }
      if (always) {
         code.at(0xD571);
         game.wMem(cooldown, 8);
      } else {
         code.at(0xD5A6);
         if (game.mem(Emlyn.OPTION_AUTO_RESELECT) == 0) {
            code.exit(0xD5AC);
            return null;
         }
         code.jump(0xD5AA, 0xD573);
      }
      code.at(0xD573);
      game.IY(Emlyn.ENTITIES + 6);
      code.at(0xD577);
      game.B(7);
      for (int b = 7; b > 0; b--) {
         code.at(0xD579);
         if ((game.mem(Emlyn.CHOSEN_ENTITY) + 1 & 0xFF) == b)
            code.jump(0xD57E, 0xD5A1);
         else if (rival(0xD580, 0xD583, iy()))
            code.jump(0xD586, 0xD5A1);
         else {
            code.at(0xD589);
            if ((iy().control() & 0xC0) == 0)
               code.jump(0xD58E, 0xD5A1);
            else {
               code.at(0xD590);
               game.A(game.mem(Emlyn.CHOSEN_ENTITY));
               code.at(0xD593);
               code.call(game::entityIndexToIX);
               code.at(0xD596);
               int control = iy().control();
               code.at(0xD599);
               ix().control(control);
               code.at(0xD59C);
               iy().control(0);
               code.exit(0xD5A0);
               return null;
            }
         }
         code.at(0xD5A1);
         game.IY(game.IY() - 1);
         nextB(b, 0xD5A3, 0xD579);
      }
      code.exit(0xD5A5);
      return null;
   }

   /** $D5AD: del equipo ATTACKING_SIDE, el libre (estado 0, no el arquero) mas adelantado hacia el arco del equipo LAST_TOUCH_IDENTITY; 7 si no hay. Deja IX en esa entidad. */
   private int mostAdvancedFreeTeammate() {
      code.at(0xD5AD);
      int start = game.mem(Emlyn.LAST_TOUCH_IDENTITY) & 0x80;
      code.at(0xD5B2);
      game.wMem(Emlyn.MIN_DISTANCE + 1, start);
      code.at(0xD5B5);
      game.wMem(Emlyn.MIN_DISTANCE, start);
      code.at(0xD5B8);
      game.IY(Emlyn.ENTITIES + 6);
      code.at(0xD5BC);
      game.B(7);
      code.at(0xD5BF);
      game.wMem(Emlyn.CHOSEN_ENTITY, 7);
      for (int b = 7; b > 0; b--) {
         code.at(0xD5C2);
         if (iy().state() != 0)
            code.jump(0xD5C6, 0xD5FC);
         else {
            code.at(0xD5C8);
            int side = game.mem(Emlyn.ATTACKING_SIDE);
            code.at(0xD5CB);
            int other = side ^ iy().identity();
            if ((other & 0x80) != 0)
               code.jump(0xD5CE, 0xD5FC);
            else if ((other & 0x7F) == 0)
               code.jump(0xD5D3, 0xD5FC);
            else
               tryAhead(b - 1);
         }
         code.at(0xD5FC);
         game.IY(game.IY() - 1);
         nextB(b, 0xD5FE, 0xD5C2);
      }
      code.at(0xD600);
      game.A(game.mem(Emlyn.CHOSEN_ENTITY));
      code.at(0xD603);
      code.call(game::entityIndexToIX);
      code.at(0xD606);
      int chosen = game.mem(Emlyn.CHOSEN_ENTITY);
      code.exit(0xD609);
      return chosen;
   }

   private void tryAhead(int index) {
      code.at(0xD5D5);
      game.geometry.copyA();
      code.at(0xD5D8);
      int x = game.geometry.aX();
      code.at(0xD5DB);
      boolean behind = x < game.mem16(Emlyn.MIN_DISTANCE, 0);
      code.at(0xD5E2);
      game.push(0);
      code.at(0xD5E3);
      boolean leftward = (game.mem(Emlyn.LAST_TOUCH_IDENTITY) & 0x80) != 0;
      if (leftward)
         code.jump(0xD5E7, 0xD5EE);
      code.at(leftward ? 0xD5EE : 0xD5E9);
      game.pop();
      if (leftward != behind) {
         code.jump(leftward ? 0xD5EF : 0xD5EA, 0xD5FC);
         return;
      }
      if (!leftward)
         code.jump(0xD5EC, 0xD5F1);
      code.at(0xD5F1);
      x = game.geometry.aX();
      code.at(0xD5F4);
      game.wMem16(Emlyn.MIN_DISTANCE, x, 0);
      code.at(0xD5F9);
      game.wMem(Emlyn.CHOSEN_ENTITY, index);
   }
}
