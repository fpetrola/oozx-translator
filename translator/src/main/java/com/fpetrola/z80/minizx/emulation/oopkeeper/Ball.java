package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Vista de la pelota: la entidad 7 (altura, pique, rumbo y velocidad son sus campos de entidad) mas sus celdas sueltas, y su fisica de la mitad de fisica de la interrupcion ($A174-$A593). */
class Ball extends Entity {
   private static final int KICK_SOUND = Emlyn.SOUND_TRIGGERS + 5;
   private static final int BACK_HEEL_OPTION = 0x7FE8;
   private static final int KICK_DIRECTIONS_OPTION = 0x7FE0;
   private static final int PENALTY = 0xCC;
   private static final int TOP = 0x14;

   Ball(Emlyn game) {
      super(game, Emlyn.ENTITIES + 7);
   }

   int owner() {
      return game.mem(Emlyn.BALL_OWNER);
   }

   boolean isLoose() {
      return (owner() & 0x80) != 0;
   }

   /** $9E43: suelta, pierde 1 de velocidad por ciclo y 2 en los ticks impares. */
   void roll() {
      code.at(0x9E43);
      int odd = game.mem(Emlyn.TICKS) & 1;
      code.at(0x9E47);
      int slower = speed() - 1 - odd;
      if (slower >= 0)
         code.jump(0x9E4C, 0x9E50);
      else
         slower = 0;
      code.at(0x9E50);
      speed(slower);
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

   private int kickPower() {
      return game.mem(Emlyn.KICK_POWER);
   }

   private int kickType() {
      return game.mem(Emlyn.KICK_TYPE);
   }

   private void kickType(int bits) {
      game.wMem(Emlyn.KICK_TYPE, bits);
   }

   private boolean penaltyBallPlaced(int atLeast) {
      return game.mem(Emlyn.BALL_PLACED) >= atLeast;
   }

   private static int reflected(int phase) {
      return 0x28 - phase & 0xFF;
   }

   /** $A174: un ciclo de la pelota en la interrupcion: posesion y patada, fuera de la cancha, palos y red, pique y giro. Termina donde sigue la camara ($A594). */
   void physics() {
      code.enter(0xA174);
      if (possession() && netRulesApply())
         stayInsideNet();
      bounce();
      spin();
   }

   /** Devuelve false si la pelota sale despedida sin pasar por las reglas de la cancha (saque largo). */
   private boolean possession() {
      code.at(0xA174);
      int owner = owner();
      if (owner < 0x80) {
         code.jump(0xA178, 0xA1C0);
         return carriedBy(owner);
      }
      penaltyCharge();
      return true;
   }

   private void toPitchRules(int address) {
      code.jump(address, 0xA1BD);
      code.jump(0xA1BD, 0xA3AC);
   }

   /** $A17B, INCIERTO (no corrio en r4): con la pelota suelta en el penal, el humano que patea carga la patada antes de tocarla. */
   private void penaltyCharge() {
      code.at(0xA17B);
      if (game.mem(Emlyn.MATCH_STATE) != PENALTY) {
         toPitchRules(0xA180);
         return;
      }
      code.at(0xA182);
      if (!penaltyBallPlaced(2)) {
         toPitchRules(0xA187);
         return;
      }
      code.at(0xA189);
      Entity kicker = new Entity(game, Emlyn.ENTITIES + 7);
      while (true) {
         code.at(0xA18F);
         kicker = new Entity(game, kicker.base - 1);
         kicker.asIX();
         code.at(0xA191);
         if (kicker.state() == 12)
            break;
         code.jump(0xA194, 0xA18F);
      }
      code.at(0xA196);
      if ((kicker.control() & 0xC0) != 0x80) {
         toPitchRules(0xA19D);
         return;
      }
      code.at(0xA19F);
      int controls = Emlyn.PLAYER1_CONTROLS + (kicker.control() & 1);
      if (controls == Emlyn.PLAYER1_CONTROLS)
         code.jump(0xA1A6, 0xA1A9);
      code.at(0xA1A9);
      if (kickPower() != 0)
         code.jump(0xA1AD, 0xA1B2);
      else {
         code.at(0xA1AF);
         kickType(0);
      }
      code.at(0xA1B2);
      int bits = game.mem(controls);
      if (bits < 0x10) {
         toPitchRules(0xA1B5);
         return;
      }
      code.at(0xA1B7);
      Entity human = kicker;
      int kind = code.call(0xA20E, () -> kickClass(human, bits));
      code.jump(0xA1BA, 0xA280);
      chargeKick(kind);
   }

   /** $A1C0: la lleva un jugador: rumbo y velocidad (tope 80) del poseedor, que la suelta en el saque largo; si no, la acomoda a sus pies y atiende el disparo. */
   private boolean carriedBy(int owner) {
      Entity holder = new Entity(game, Emlyn.ENTITIES + owner);
      code.at(0xA1C8);
      holder.asIX();
      code.at(0xA1CA);
      int heading = holder.direction();
      code.at(0xA1CD);
      direction(heading);
      code.at(0xA1D0);
      int speed = holder.speed();
      if (speed < 0x50)
         code.jump(0xA1D5, 0xA1D9);
      else
         speed = 0x50;
      code.at(0xA1D9);
      holder.speed(speed);
      code.at(0xA1DC);
      speed(speed);
      code.at(0xA1DF);
      if (holder.state() == 9)
         code.jump(0xA1E4, 0xA1F4);
      else {
         code.at(0xA1E6);
         if (holder.action() != Action.PUNT) {
            code.jump(0xA1EB, 0xA234);
            atFeetOf(holder);
            return true;
         }
         code.at(0xA1ED);
         if (holder.actionTimer() != 3) {
            code.jump(0xA1F2, 0xA234);
            atFeetOf(holder);
            return true;
         }
      }
      longThrow();
      return false;
   }

   /** $A1F4: saque largo del arquero: suelta a toda velocidad con el arco mas alto. */
   private void longThrow() {
      code.at(0xA1F6);
      jumpPhase(0);
      code.at(0xA1FA);
      setLoose();
      code.at(0xA1FD);
      speed(0xFF);
      code.at(0xA202);
      touchCooldown(5);
      code.at(0xA205);
      game.wMem(KICK_SOUND, 5);
      code.jump(0xA208, 0xA527);
   }

   /** $A234: a 40 o mas de altura sobre el poseedor la pierde; si no la acomoda ($A802), y si esta a 12 o mas no la puede patear. */
   private void atFeetOf(Entity holder) {
      code.at(0xA234);
      int above = 0;
      if (holder.action() == Action.BALL_OVERHEAD)
         code.jump(0xA238, 0xA24E);
      else {
         code.at(0xA23A);
         int ballHeight = height();
         code.at(0xA23D);
         int difference = ballHeight - holder.height();
         if (difference < 0)
            code.jump(0xA240, 0xA24E);
         else if (difference < 0x28) {
            code.jump(0xA244, 0xA250);
            above = difference;
         } else {
            code.at(0xA248);
            setLoose();
            code.jump(0xA24B, 0xA3AC);
            return;
         }
      }
      code.at(0xA251);
      game.push(above << 8);
      code.call(game::carryBall);
      code.at(0xA254);
      game.pop();
      if (above >= 0x0C) {
         code.at(0xA25B);
         clearKickPower();
         code.jump(0xA25E, 0xA3AC);
         return;
      }
      code.jump(0xA257, 0xA261);
      code.at(0xA261);
      if ((holder.joystick() & 0x10) == 0) {
         code.jump(0xA266, 0xA2A4);
         kick(holder);
         return;
      }
      code.at(0xA268);
      if (kickPower() != 0)
         code.jump(0xA26C, 0xA271);
      else {
         code.at(0xA26E);
         kickType(0);
      }
      code.at(0xA272);
      int action = holder.action().ordinal();
      if (action < 8)
         code.jump(0xA277, 0xA27D);
      else if (action < 0x0D) {
         code.jump(0xA27B, 0xA2A1);
         code.jump(0xA2A1, 0xA3AC);
         return;
      }
      code.at(0xA27D);
      chargeKick(code.call(0xA20B, () -> kickClass(holder)));
   }

   /** $A20B: celda de KICK_CLASS_BY_RELATIVE_DIRECTION para el joystick de la entidad. */
   private int kickClass(Entity kicker) {
      code.at(0xA20B);
      return kickClass(kicker, kicker.joystick());
   }

   /** $A20E: celda de KICK_CLASS_BY_RELATIVE_DIRECTION para esos bits de control relativos a donde mira la entidad (la fila 8 sin direccion). */
   private int kickClass(Entity kicker, int controls) {
      code.at(0xA211);
      int row = 8;
      if ((controls & 0x0F) == 0)
         code.jump(0xA213, 0xA225);
      else {
         code.at(0xA21A);
         int wanted = game.mem(Emlyn.JOYSTICK_TO_DIRECTION + (controls & 0x0F));
         code.at(0xA21B);
         row = (wanted - kicker.direction() & 0x70) >> 4;
      }
      code.at(0xA22A);
      return Emlyn.KICK_CLASS_BY_RELATIVE_DIRECTION + row;
   }

   /** $A280: con el disparo apretado se acumulan los bits de direccion (atras borra adelante) y la potencia sube 3, tope 28. */
   private void chargeKick(int kind) {
      if ((game.mem(kind) & 2) == 0)
         code.jump(0xA282, 0xA28C);
      else {
         code.at(0xA284);
         int bits = kickType();
         code.at(0xA289);
         kickType(bits & 0x0E);
      }
      code.at(0xA28C);
      int bits = kickType();
      code.at(0xA28F);
      bits |= game.mem(kind);
      code.at(0xA290);
      kickType(bits);
      code.at(0xA293);
      int power = kickPower() + 3 & 0xFF;
      if (power < 0x1D)
         code.jump(0xA29A, 0xA29E);
      else
         power = 0x1C;
      code.at(0xA29E);
      game.wMem(Emlyn.KICK_POWER, power);
      code.jump(0xA2A1, 0xA3AC);
   }

   /** $A2A4: disparo soltado con carga: velocidad = potencia * 4 + 48 + la del jugador, y la altura segun el tipo: adelante rasante, atras globo, taco, o media altura. */
   private void kick(Entity kicker) {
      code.at(0xA2A4);
      int power = kickPower();
      if (power == 0) {
         code.jump(0xA2A8, 0xA2A1);
         code.jump(0xA2A1, 0xA3AC);
         return;
      }
      code.at(0xA2AB);
      if (game.mem(Emlyn.MATCH_STATE) != PENALTY)
         code.jump(0xA2B0, 0xA2B9);
      else {
         code.at(0xA2B2);
         if (!penaltyBallPlaced(4)) {
            code.jump(0xA2B7, 0xA2A1);
            code.jump(0xA2A1, 0xA3AC);
            return;
         }
      }
      code.at(0xA2BB);
      clearKickPower();
      if (power < 0x1D)
         code.jump(0xA2C1, 0xA2C5);
      else
         power = 0x1C;
      code.at(0xA2CA);
      int speed = power * 4 + 0x30 + kicker.speed();
      if (speed <= 0xFF)
         code.jump(0xA2CD, 0xA2D1);
      else
         speed = 0xFF;
      code.at(0xA2D1);
      speed(speed);
      code.at(0xA2D6);
      touchCooldown(5);
      code.at(0xA2D9);
      if (kicker.action() != Action.BALL_OVERHEAD)
         code.jump(0xA2DD, 0xA2E2);
      else {
         code.at(0xA2DF);
         kicker.action(Action.RUN);
      }
      code.at(0xA2E2);
      int type = kickType() & 3;
      if (type != 1) {
         code.jump(0xA2E9, 0xA2F2);
         if (type != 3) {
            code.jump(0xA2F4, 0xA327);
            loft(type, power);
         } else {
            code.at(0xA2F6);
            if (game.mem(BACK_HEEL_OPTION) != 0)
               backHeel(kicker, power);
            else {
               code.jump(0xA2FA, 0xA2EB);
               lowKick();
            }
         }
      } else
         lowKick();
      released(kicker);
   }

   private void lowKick() {
      code.at(0xA2ED);
      game.wMem(KICK_SOUND, 1);
      code.jump(0xA2F0, 0xA351);
   }

   /** $A2FC, INCIERTO (no corrio en r4): taco: resta potencia * 4 + 64 a la velocidad del jugador; si da negativo sale para atras, con el costado invertido. */
   private void backHeel(Entity kicker, int power) {
      int brake = power * 4 + 0x40;
      code.at(0xA303);
      game.wMem(KICK_SOUND, brake);
      code.at(0xA307);
      int speed = kicker.speed() - brake;
      code.at(0xA30B);
      speed(speed & 0xFF);
      if (speed >= 0) {
         code.jump(0xA30E, 0xA351);
         return;
      }
      code.at(0xA312);
      speed(-speed);
      code.at(0xA315);
      int heading = direction();
      code.at(0xA31A);
      direction(heading ^ 0x40);
      code.at(0xA31D);
      int bits = kickType();
      code.at(0xA322);
      kickType(bits ^ 0x0C);
      code.jump(0xA325, 0xA351);
   }

   /** $A327: fase inicial del pique segun la potencia: globo potencia / 2, media altura / 8, y / 16 si la pelota ya estaba en el aire. */
   private void loft(int type, int power) {
      code.at(0xA328);
      int kind = type;
      if (height() >= 0x0C) {
         code.jump(0xA32F, 0xA337);
         kind = 4;
      } else {
         code.at(0xA333);
         game.wMem(KICK_SOUND, 1);
      }
      int row = power >> 1;
      if (kind == 2)
         code.jump(0xA33B, 0xA347);
      else {
         if (kind == 4)
            row >>= 1;
         else
            code.jump(0xA33F, 0xA343);
         row >>= 2;
      }
      code.at(0xA34D);
      int phase = game.mem(Emlyn.KICK_LOFT_BY_POWER + row);
      code.at(0xA34E);
      jumpPhase(phase);
   }

   /** $A351: recien pateada; el rumbo es el que decidio la computadora, o el del jugador desviado por un costado apretado. */
   private void released(Entity kicker) {
      code.at(0xA353);
      heldBy(0xC0);
      code.at(0xA356);
      if ((0xC0 & kicker.control()) != 0x80) {
         code.jump(0xA35B, 0xA3A6);
         code.at(0xA3A6);
         int heading = game.mem(Emlyn.COMPUTER_KICK_DIRECTION);
         code.at(0xA3A9);
         direction(heading);
         return;
      }
      code.at(0xA35D);
      int side = kickType() & 0x0C;
      if (side == 0) {
         code.jump(0xA362, 0xA3AC);
         return;
      }
      if (side == 0x0C) {
         code.jump(0xA366, 0xA3AC);
         return;
      }
      code.at(0xA369);
      int option = game.mem(KICK_DIRECTIONS_OPTION);
      if (option == 0) {
         code.jump(0xA36D, 0xA3AC);
         return;
      }
      int turn;
      if (option >= 0x80) {
         code.jump(0xA36F, 0xA383);
         turn = swerveWithJoystick(kicker, side);
      } else {
         code.at(0xA372);
         if (kicker.frozen()) {
            code.jump(0xA376, 0xA383);
            turn = swerveWithJoystick(kicker, side);
         } else if (side >= 8) {
            code.jump(0xA37D, 0xA39F);
            turn = 0x10;
         } else {
            code.jump(0xA381, 0xA39F);
            turn = 0xF0;
         }
      }
      code.at(0xA39F);
      int heading = turn + kicker.direction() & 0x78;
      code.jump(0xA3A4, 0xA3A9);
      code.at(0xA3A9);
      direction(heading);
   }

   /** $A383, INCIERTO (la opcion valia 0 en r4): desvio de 24 si sigue apretando ese costado, de 8 si no. */
   private int swerveWithJoystick(Entity kicker, int side) {
      code.at(0xA384);
      game.push(side);
      int kind = code.call(0xA20B, () -> kickClass(kicker));
      code.at(0xA387);
      game.pop();
      boolean stillPressed = (game.mem(kind) & 0x0C) == side;
      if (stillPressed) {
         code.jump(0xA38B, 0xA396);
         if (side != 8)
            return 0xE8;
      }
      int turn = stillPressed ? 0x18 : 8;
      if (side == 8) {
         code.jump(stillPressed ? 0xA39B : 0xA390, 0xA39F);
         return turn;
      }
      code.jump(0xA394, 0xA39F);
      return 0xF8;
   }

   /** $A3AC: cuenta las esperas y mira si salio. Devuelve false si va directo al pique ($A400): en juego o por encima del travesano. */
   private boolean netRulesApply() {
      code.at(0xA3AC);
      int cooldown = game.mem(Emlyn.BALL_TOUCH_COOLDOWN);
      if (cooldown == 0)
         code.jump(0xA3B0, 0xA3B6);
      else {
         code.at(0xA3B3);
         touchCooldown(cooldown - 1);
      }
      code.at(0xA3B6);
      if (game.mem(Emlyn.BALL_OUT) >= 0x80) {
         code.jump(0xA3BA, 0xA4BF);
         return true;
      }
      code.at(0xA3BD);
      int postCooldown = game.mem(Emlyn.POST_REBOUND_COOLDOWN);
      if (postCooldown != 0) {
         code.at(0xA3C4);
         postReboundCooldown(postCooldown - 1);
         code.jump(0xA3C7, 0xA4BF);
         return true;
      }
      code.jump(0xA3C1, 0xA3CA);
      code.at(0xA3CA);
      int y = y();
      if (y < 0x41 || y >= 0xA6) {
         code.jump(y < 0x41 ? 0xA3D0 : 0xA3D4, 0xA403);
         return out(y);
      }
      code.at(0xA3D6);
      int xLow = xLow();
      code.at(0xA3DA);
      int xHigh = xHigh();
      if (xHigh == 0) {
         if ((0xBD - y) >> 1 >= xLow) {
            code.jump(0xA3E6, 0xA403);
            return out(y);
         }
         code.jump(0xA3E8, 0xA3FB);
      } else {
         code.jump(0xA3DE, 0xA3EA);
         if ((y >> 1) + 0x206 < (xHigh << 8 | xLow)) {
            code.jump(0xA3F9, 0xA403);
            return out(y);
         }
      }
      code.at(0xA3FD);
      game.wMem(Emlyn.BALL_OUT, 0);
      code.jump(0xA400, 0xA527);
      return false;
   }

   /** $A403: anota donde salio (una vez); por el arco, rebota en el travesano o en los palos, o pasa por encima (false). */
   private boolean out(int y) {
      code.at(0xA403);
      if ((game.mem(Emlyn.BALL_OUT) & 0x40) != 0)
         return toNet(0xA40A);
      code.jump(0xA408, 0xA40D);
      code.at(0xA40E);
      game.wMem(Emlyn.BALL_OUT_Y, y);
      code.at(0xA411);
      int xLow = xLow();
      code.at(0xA414);
      game.wMem(Emlyn.BALL_OUT_X, xLow);
      code.at(0xA417);
      int xHigh = xHigh();
      code.at(0xA41A);
      game.wMem(Emlyn.BALL_OUT_X + 1, xHigh);
      code.at(0xA41D);
      int ballHeight = height();
      code.at(0xA420);
      game.wMem(Emlyn.BALL_OUT_HEIGHT, ballHeight);
      code.at(0xA425);
      game.wMem(Emlyn.BALL_OUT, 0xFF);
      code.at(0xA428);
      if (speed() < 0x10)
         return toNet(0xA42D);
      if (y < 0x5C)
         return toNet(0xA432);
      if (y >= 0x84)
         return toNet(0xA436);
      code.at(0xA438);
      int outHeight = game.mem(Emlyn.BALL_OUT_HEIGHT);
      if (outHeight >= 0x1E) {
         code.jump(0xA43D, 0xA400);
         code.jump(0xA400, 0xA527);
         return false;
      }
      if (outHeight < 0x18) {
         code.jump(0xA441, 0xA47E);
         if (!post(y)) {
            code.jump(0xA48D, 0xA4BF);
            return true;
         }
      } else if (outHeight < 0x1A) {
         code.jump(0xA445, 0xA475);
         crossbarBottom();
      } else if (outHeight < 0x1C) {
         code.jump(0xA449, 0xA45C);
         reflectDirection();
      } else
         crossbarTop();
      code.at(0xA4B6);
      game.wMem(Emlyn.BALL_OUT, 3);
      code.at(0xA4B9);
      postReboundCooldown(3);
      code.at(0xA4BC);
      game.wMem(KICK_SOUND, 3);
      return true;
   }

   private boolean toNet(int address) {
      if (address != 0xA40A)
         code.jump(address, 0xA40A);
      code.jump(0xA40A, 0xA4BF);
      return true;
   }

   /** $A44B: el canto de arriba del travesano devuelve hacia arriba una pelota que baja. */
   private void crossbarTop() {
      code.at(0xA44B);
      int phase = jumpPhase();
      if (phase < TOP) {
         code.jump(0xA450, 0xA467);
         slowDown();
      } else
         reflectPhase(phase);
   }

   /** $A475: el de abajo devuelve hacia abajo una que sube. */
   private void crossbarBottom() {
      code.at(0xA475);
      int phase = jumpPhase();
      if (phase >= TOP) {
         code.jump(0xA47A, 0xA467);
         slowDown();
      } else {
         code.jump(0xA47C, 0xA452);
         reflectPhase(phase);
      }
   }

   private void reflectPhase(int phase) {
      code.at(0xA457);
      jumpPhase(reflected(phase));
      code.jump(0xA45A, 0xA4B4);
   }

   /** $A45C: de frente contra el palo o el canto: rumbo espejado y frenada. */
   private void reflectDirection() {
      code.at(0xA45C);
      int heading = direction();
      code.at(0xA464);
      direction(0x80 - heading & 0x70);
      slowDown();
   }

   private void slowDown() {
      code.at(0xA467);
      int speed = speed() - 0x10;
      if (speed >= 0)
         code.jump(0xA46C, 0xA470);
      else
         speed = 0;
      code.at(0xA470);
      speed(speed);
      code.jump(0xA473, 0xA4B4);
   }

   /** $A47E: palos en Y 92 a 96 y 127 a 131: de frente rebota, de costado se desvia 16. Devuelve false entre los palos. */
   private boolean post(int y) {
      if (y < 0x5D) {
         code.jump(0xA481, 0xA4A4);
         deflect(true);
      } else if (y < 0x60) {
         code.jump(0xA485, 0xA45C);
         reflectDirection();
      } else if (y < 0x61) {
         code.jump(0xA489, 0xA497);
         deflect(false);
      } else if (y < 0x7F)
         return false;
      else if (y < 0x80) {
         code.jump(0xA491, 0xA4A4);
         deflect(true);
      } else if (y < 0x83) {
         code.jump(0xA495, 0xA45C);
         reflectDirection();
      } else
         deflect(false);
      return true;
   }

   /** $A497 (palo de afuera) y $A4A4 (de adentro): 16 de rumbo hacia un lado u otro segun el arco. */
   private void deflect(boolean inner) {
      code.at(inner ? 0xA4A4 : 0xA497);
      boolean rightGoal = xHigh() != 0;
      code.at(inner ? 0xA4A8 : 0xA49B);
      int heading = direction();
      if (rightGoal == inner) {
         if (inner)
            code.jump(0xA4AB, 0xA4A0);
         heading -= 0x10;
         code.jump(0xA4A2, 0xA4AF);
      } else {
         if (!inner)
            code.jump(0xA49E, 0xA4AD);
         heading += 0x10;
      }
      code.at(0xA4B1);
      direction(heading & 0x70);
   }

   /** $A4BF: despues del gol (MATCH_STATE 3 a 0x7F) queda encerrada en la red y su techo la devuelve hacia abajo. */
   private void stayInsideNet() {
      code.at(0xA4BF);
      int state = game.mem(Emlyn.MATCH_STATE);
      if (state >= 0x80) {
         code.jump(0xA4C3, 0xA527);
         return;
      }
      if (state < 3) {
         code.jump(0xA4C8, 0xA527);
         return;
      }
      code.at(0xA4CA);
      int y = y();
      if (y < 0x61) {
         y = 0x61;
         code.jump(0xA4D3, 0xA4DB);
      } else {
         code.jump(0xA4CF, 0xA4D5);
         if (y < 0x7F)
            code.jump(0xA4D7, 0xA4DB);
         else
            y = 0x7E;
      }
      code.at(0xA4DB);
      y(y);
      code.at(0xA4DF);
      int xLow = xLow();
      code.at(0xA4E3);
      int xHigh = xHigh();
      if (xHigh == 0) {
         int back = (0xA8 - y) >> 1;
         if (back < xLow)
            code.jump(0xA4F0, 0xA511);
         else {
            code.at(0xA4F2);
            xLow(back);
            code.jump(0xA4F5, 0xA511);
         }
      } else {
         code.jump(0xA4E8, 0xA4F7);
         int back = (y >> 1) + 0x210;
         code.at(0xA503);
         game.push(back);
         code.at(0xA506);
         game.pop();
         if (back >= (xHigh << 8 | xLow))
            code.jump(0xA507, 0xA511);
         else {
            code.at(0xA50A);
            xLow(back & 0xFF);
            code.at(0xA50E);
            xHigh(back >> 8);
         }
      }
      code.at(0xA511);
      if (height() < 0x18) {
         code.jump(0xA516, 0xA527);
         return;
      }
      code.at(0xA518);
      int phase = jumpPhase();
      if (phase >= TOP) {
         code.jump(0xA51D, 0xA527);
         return;
      }
      code.at(0xA524);
      jumpPhase(reflected(phase));
   }

   /** $A527: un paso de la curva HEIGHT_STEPS; al tocar el piso bajando vuelve a subir con la mitad del vuelo. */
   private void bounce() {
      code.at(0xA527);
      int phase = jumpPhase() + 1 & 0xFF;
      if (phase < 0x28)
         code.jump(0xA52D, 0xA531);
      else
         phase = 0x27;
      code.at(0xA531);
      jumpPhase(phase);
      code.at(0xA53B);
      int ballHeight = height();
      code.at(0xA53E);
      ballHeight = ballHeight + game.mem(Emlyn.HEIGHT_STEPS + phase) & 0xFF;
      if (ballHeight < 0x80)
         code.jump(0xA540, 0xA545);
      else
         ballHeight = 0;
      code.at(0xA545);
      height(ballHeight);
      if (ballHeight != 0) {
         code.jump(0xA549, 0xA561);
         return;
      }
      code.at(0xA54B);
      int falling = jumpPhase() - TOP;
      if (falling < 0) {
         code.jump(0xA550, 0xA561);
         return;
      }
      int rebound = ~((byte) falling >> 1) + 0x15 & 0xFF;
      code.at(0xA557);
      jumpPhase(rebound);
      if (rebound == TOP) {
         code.jump(0xA55C, 0xA561);
         return;
      }
      code.at(0xA55E);
      game.wMem(KICK_SOUND, rebound);
   }

   /** $A561: el giro del dibujo avanza con la velocidad; no gira en los saques ni en manos del arquero. */
   private void spin() {
      code.at(0xA561);
      int state = game.mem(Emlyn.MATCH_STATE);
      if (state < 3)
         code.jump(0xA566, 0xA56C);
      else if (state < 5) {
         code.jump(0xA56A, 0xA594);
         return;
      }
      code.at(0xA56C);
      int owner = owner();
      if (owner >= 0x80)
         code.jump(0xA570, 0xA57D);
      else {
         code.at(0xA573);
         game.A(owner);
         code.call(game::entityIndexToIX);
         code.at(0xA576);
         if (new Entity(game, game.IX()).state() == 10) {
            code.jump(0xA57B, 0xA594);
            return;
         }
      }
      code.at(0xA57D);
      int speed = speed();
      int turn = (speed << 1 | speed >> 7) & 0xFF;
      code.at(0xA582);
      if (speed >= 0x80)
         rollFrame(turn);
      code.at(0xA585);
      int sum = turn + speed;
      code.at(0xA586);
      if (sum > 0xFF)
         rollFrame(sum & 0xFF);
      code.at(0xA58A);
      int accumulated = game.mem(Emlyn.BALL_SPIN_ACCUMULATOR) + (sum & 0xFF);
      code.at(0xA58E);
      game.wMem(Emlyn.BALL_SPIN_ACCUMULATOR, accumulated & 0xFF);
      code.at(0xA591);
      if (accumulated > 0xFF)
         rollFrame(accumulated & 0xFF);
   }

   private void rollFrame(int a) {
      game.A(a);
      code.callTaken(game::advanceBallRollFrame);
   }
}
