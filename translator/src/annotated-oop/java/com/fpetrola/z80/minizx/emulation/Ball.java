package com.fpetrola.z80.minizx.emulation;

/** Vista de la pelota: la entidad 7 (altura, pique, rumbo y velocidad son sus campos de entidad) mas sus celdas sueltas, y su fisica de la mitad de fisica de la interrupcion ($A174-$A593). */
class Ball extends Entity {
   /** Sus celdas sueltas en campos (Emlyn.cells): el poseedor, donde salio, la patada en carga, las esperas, quien la toco y la pateo ultimo y el cuadro de la animacion. */
   static final int[] CELLS = {Emlyn.BALL_OWNER, Emlyn.BALL_OUT, Emlyn.BALL_OUT_X, Emlyn.BALL_OUT_X + 1, Emlyn.BALL_OUT_Y, Emlyn.BALL_OUT_HEIGHT, Emlyn.KICK_POWER, Emlyn.KICK_TYPE,
         Emlyn.BALL_TOUCH_COOLDOWN, Emlyn.POST_REBOUND_COOLDOWN, Emlyn.LAST_TOUCH_IDENTITY, Emlyn.LAST_KICKER_IDENTITY, Emlyn.KICKER_LOCKOUT, Emlyn.BALL_ROLL_FRAME};
   private static final int BACK_HEEL_OPTION = 0x7FE8;
   private static final int KICK_DIRECTIONS_OPTION = 0x7FE0;
   private static final int TOP = 0x14;

   Ball(Emlyn game) {
      super(game, Emlyn.ENTITIES + 7);
   }

   /** BALL_OWNER: el lugar del jugador que la tiene; con el bit 7 nadie (0xFF suelta, 0xC0 recien pateada, 0x81 muerta por una falta). */
   int owner() {
      return game.cells.get(Emlyn.BALL_OWNER);
   }

   boolean isLoose() {
      return (owner() & 0x80) != 0;
   }

   boolean isLoose(int at) {
      code.at(at);
      return isLoose();
   }

   boolean isHeldBy(int at, Entity entity) {
      code.at(at);
      return owner() == (entity.index() & 0xFF);
   }

   /** $9E43: suelta, pierde 1 de velocidad por ciclo y 2 en los ticks impares. */
   void roll() {
      code.at(0x9E43);
      int odd = game.cells.get(Emlyn.TICKS) & 1;
      code.at(0x9E47);
      int slower = speed() - 1 - odd;
      if (!code.branch(0x9E4C, slower >= 0))
         slower = 0;
      code.at(0x9E50);
      speed(slower);
   }

   void heldBy(int at, Entity entity) {
      owner(at, entity.index() & 0xFF);
   }

   void setLoose(int at) {
      owner(at, 0xFF);
   }

   void owner(int at, int owner) {
      code.at(at);
      game.cells.set(Emlyn.BALL_OWNER, owner);
   }

   boolean outOfPlay() {
      return game.cells.get(Emlyn.BALL_OUT) >= 0x80;
   }

   void clearKickPower() {
      game.cells.set(Emlyn.KICK_POWER, 0);
   }

   Identity lastTouch(int at) {
      return game.match.team(at, Emlyn.LAST_TOUCH_IDENTITY);
   }

   void lastTouch(int at, Identity identity) {
      code.at(at);
      identity.store(game, Emlyn.LAST_TOUCH_IDENTITY);
   }

   void kickSound(int volume) {
      game.wMem(Emlyn.SOUND_TRIGGERS + 5, volume);
   }

   void touchCooldown(int cycles) {
      game.cells.set(Emlyn.BALL_TOUCH_COOLDOWN, cycles);
   }

   void postReboundCooldown(int cycles) {
      game.cells.set(Emlyn.POST_REBOUND_COOLDOWN, cycles);
   }

   int randomReboundDirection() {
      game.code.call(game::randomReboundDirection);
      return game.A();
   }

   private int kickPower() {
      return game.cells.get(Emlyn.KICK_POWER);
   }

   private int kickType() {
      return game.cells.get(Emlyn.KICK_TYPE);
   }

   private void kickType(int bits) {
      game.cells.set(Emlyn.KICK_TYPE, bits);
   }

   private boolean penaltyBallPlaced(int atLeast) {
      return game.cells.get(Emlyn.BALL_PLACED) >= atLeast;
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
      if (code.branch(0xA178, owner < 0x80))
         return carriedBy(owner);
      penaltyCharge();
      return true;
   }

   private void toPitchRules(int address) {
      code.jump(address, 0xA1BD);
      code.jump(0xA1BD, 0xA3AC);
   }

   /** $A17B, INCIERTO (no corrio en r4): con la pelota suelta en el penal, el humano que patea carga la patada antes de tocarla. */
   private void penaltyCharge() {
      if (!game.match.state(0xA17B).equals(Match.State.PENALTY)) {
         toPitchRules(0xA180);
         return;
      }
      code.at(0xA182);
      if (!penaltyBallPlaced(2)) {
         toPitchRules(0xA187);
         return;
      }
      code.at(0xA189);
      Entity kicker = game.player(Emlyn.ENTITIES + 7);
      while (true) {
         code.at(0xA18F);
         kicker = game.player(kicker.base - 1);
         kicker.asIX();
         if (!code.branch(0xA194, !kicker.role(0xA191).equals(Role.PENALTY)))
            break;
      }
      if (!kicker.control(0xA196).isHuman()) {
         toPitchRules(0xA19D);
         return;
      }
      int controls = Emlyn.PLAYER1_CONTROLS + (kicker.control(0xA19F).player() & 1);
      code.branch(0xA1A6, controls == Emlyn.PLAYER1_CONTROLS);
      code.at(0xA1A9);
      if (!code.branch(0xA1AD, kickPower() != 0)) {
         code.at(0xA1AF);
         kickType(0);
      }
      code.at(0xA1B2);
      Joystick bits = new Joystick(game.cells.get(controls));
      if (!bits.isFire()) {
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
      Entity holder = game.player(Emlyn.ENTITIES + owner);
      code.at(0xA1C8);
      holder.asIX();
      code.at(0xA1CA);
      int heading = holder.direction();
      code.at(0xA1CD);
      direction(heading);
      code.at(0xA1D0);
      int speed = holder.speed();
      if (!code.branch(0xA1D5, speed < 0x50))
         speed = 0x50;
      code.at(0xA1D9);
      holder.speed(speed);
      code.at(0xA1DC);
      speed(speed);
      if (!code.branch(0xA1E4, holder.role(0xA1DF).equals(Role.GOAL_KICK))) {
         code.at(0xA1E6);
         if (code.branch(0xA1EB, holder.action() != Action.PUNT)) {
            atFeetOf(holder);
            return true;
         }
         code.at(0xA1ED);
         if (code.branch(0xA1F2, holder.actionTimer() != 3)) {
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
      setLoose(0xA1FA);
      code.at(0xA1FD);
      speed(0xFF);
      code.at(0xA202);
      touchCooldown(5);
      code.at(0xA205);
      kickSound(5);
      code.jump(0xA208, 0xA527);
   }

   /** $A234: a 40 o mas de altura sobre el poseedor la pierde; si no la acomoda ($A802), y si esta a 12 o mas no la puede patear. */
   private void atFeetOf(Entity holder) {
      code.at(0xA234);
      int above = 0;
      if (!code.branch(0xA238, holder.action() == Action.BALL_OVERHEAD)) {
         code.at(0xA23A);
         int ballHeight = height();
         code.at(0xA23D);
         int difference = ballHeight - holder.height();
         if (difference < 0)
            code.jump(0xA240, 0xA24E);
         else if (code.branch(0xA244, difference < 0x28)) {
            above = difference;
         } else {
            setLoose(0xA248);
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
      if (code.branch(0xA266, !holder.joystick(0xA261).hasFireBit())) {
         kick(holder);
         return;
      }
      code.at(0xA268);
      if (!code.branch(0xA26C, kickPower() != 0)) {
         code.at(0xA26E);
         kickType(0);
      }
      code.at(0xA272);
      int action = holder.action().ordinal();
      if (!code.branch(0xA277, action < 8) && action < 0x0D) {
         code.jump(0xA2A1, 0xA3AC);
         return;
      }
      code.at(0xA27D);
      chargeKick(code.call(0xA20B, () -> kickClass(holder)));
   }

   /** $A20B: celda de KICK_CLASS_BY_RELATIVE_DIRECTION para el joystick de la entidad. */
   private int kickClass(Entity kicker) {
      return kickClass(kicker, kicker.joystick(0xA20B));
   }

   /** $A20E: celda de KICK_CLASS_BY_RELATIVE_DIRECTION para esos bits de control relativos a donde mira la entidad (la fila 8 sin direccion). */
   private int kickClass(Entity kicker, Joystick controls) {
      code.at(0xA211);
      int row = 8;
      Joystick directions = controls.directionsOnly();
      if (!code.branch(0xA213, directions.isIdle())) {
         int wanted = directions.direction(game, 0xA21A);
         code.at(0xA21B);
         row = (wanted - kicker.direction() & 0x70) >> 4;
      }
      code.at(0xA22A);
      return Emlyn.KICK_CLASS_BY_RELATIVE_DIRECTION + row;
   }

   /** $A280: con el disparo apretado se acumulan los bits de direccion (atras borra adelante) y la potencia sube 3, tope 28. */
   private void chargeKick(int kind) {
      if (!code.branch(0xA282, (game.mem(kind) & 2) == 0)) {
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
      if (!code.branch(0xA29A, power < 0x1D))
         power = 0x1C;
      code.at(0xA29E);
      game.cells.set(Emlyn.KICK_POWER, power);
      code.jump(0xA2A1, 0xA3AC);
   }

   /** $A2A4: disparo soltado con carga: velocidad = potencia * 4 + 48 + la del jugador, y la altura segun el tipo: adelante rasante, atras globo, taco, o media altura. */
   private void kick(Entity kicker) {
      code.at(0xA2A4);
      int power = kickPower();
      if (code.branch(0xA2A8, power == 0)) {
         code.jump(0xA2A1, 0xA3AC);
         return;
      }
      if (!code.branch(0xA2B0, !game.match.state(0xA2AB).equals(Match.State.PENALTY))) {
         code.at(0xA2B2);
         if (!penaltyBallPlaced(4)) {
            code.jump(0xA2A1, 0xA3AC);
            return;
         }
      }
      code.at(0xA2BB);
      clearKickPower();
      if (!code.branch(0xA2C1, power < 0x1D))
         power = 0x1C;
      code.at(0xA2CA);
      int speed = power * 4 + 0x30 + kicker.speed();
      if (!code.branch(0xA2CD, speed <= 0xFF))
         speed = 0xFF;
      code.at(0xA2D1);
      speed(speed);
      code.at(0xA2D6);
      touchCooldown(5);
      code.at(0xA2D9);
      if (!code.branch(0xA2DD, kicker.action() != Action.BALL_OVERHEAD)) {
         code.at(0xA2DF);
         kicker.action(Action.RUN);
      }
      code.at(0xA2E2);
      int type = kickType() & 3;
      if (code.branch(0xA2E9, type != 1)) {
         if (code.branch(0xA2F4, type != 3)) {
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
      kickSound(1);
      code.jump(0xA2F0, 0xA351);
   }

   /** $A2FC, INCIERTO (no corrio en r4): taco: resta potencia * 4 + 64 a la velocidad del jugador; si da negativo sale para atras, con el costado invertido. */
   private void backHeel(Entity kicker, int power) {
      int brake = power * 4 + 0x40;
      code.at(0xA303);
      kickSound(brake);
      code.at(0xA307);
      int speed = kicker.speed() - brake;
      code.at(0xA30B);
      speed(speed & 0xFF);
      if (code.branch(0xA30E, speed >= 0))
         return;
      code.at(0xA312);
      speed(-speed);
      code.at(0xA315);
      int heading = direction();
      code.at(0xA31A);
      direction(heading ^ HALF_TURN);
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
      if (code.branch(0xA32F, height() >= 0x0C)) {
         kind = 4;
      } else {
         code.at(0xA333);
         kickSound(1);
      }
      int row = power >> 1;
      if (!code.branch(0xA33B, kind == 2)) {
         if (!code.branch(0xA33F, kind != 4))
            row >>= 1;
         row >>= 2;
      }
      code.at(0xA34D);
      int phase = game.mem(Emlyn.KICK_LOFT_BY_POWER + row);
      code.at(0xA34E);
      jumpPhase(phase);
   }

   /** $A351: recien pateada; el rumbo es el que decidio la computadora, o el del jugador desviado por un costado apretado. */
   private void released(Entity kicker) {
      owner(0xA353, 0xC0);
      if (!kicker.control(0xA356).isHuman()) {
         code.at(0xA3A6);
         int heading = game.cells.get(Emlyn.COMPUTER_KICK_DIRECTION);
         code.at(0xA3A9);
         direction(heading);
         return;
      }
      code.at(0xA35D);
      int side = kickType() & 0x0C;
      if (code.branch(0xA362, side == 0))
         return;
      if (code.branch(0xA366, side == 0x0C))
         return;
      code.at(0xA369);
      int option = game.mem(KICK_DIRECTIONS_OPTION);
      if (code.branch(0xA36D, option == 0))
         return;
      int turn;
      if (code.branch(0xA36F, option >= 0x80)) {
         turn = swerveWithJoystick(kicker, side);
      } else {
         code.at(0xA372);
         if (code.branch(0xA376, kicker.frozen())) {
            turn = swerveWithJoystick(kicker, side);
         } else if (code.branch(0xA37D, side >= 8)) {
            turn = 0x10;
         } else {
            code.jump(0xA381, 0xA39F);
            turn = 0xF0;
         }
      }
      code.at(0xA39F);
      int heading = turn + kicker.direction() & 0x78;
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
      if (code.branch(0xA38B, stillPressed))
         return code.branch(0xA39B, side == 8) ? 0x18 : 0xE8;
      return code.branch(0xA390, side == 8) ? 8 : 0xF8;
   }

   /** $A3AC: cuenta las esperas y mira si salio. Devuelve false si va directo al pique ($A400): en juego o por encima del travesano. */
   private boolean netRulesApply() {
      code.at(0xA3AC);
      int cooldown = game.cells.get(Emlyn.BALL_TOUCH_COOLDOWN);
      if (!code.branch(0xA3B0, cooldown == 0)) {
         code.at(0xA3B3);
         touchCooldown(cooldown - 1);
      }
      code.at(0xA3B6);
      if (code.branch(0xA3BA, outOfPlay()))
         return true;
      code.at(0xA3BD);
      int postCooldown = game.cells.get(Emlyn.POST_REBOUND_COOLDOWN);
      if (postCooldown != 0) {
         code.at(0xA3C4);
         postReboundCooldown(postCooldown - 1);
         code.jump(0xA3C7, 0xA4BF);
         return true;
      }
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
      if (!code.branch(0xA3DE, xHigh != 0)) {
         if (code.branch(0xA3E6, (0xBD - y) >> 1 >= xLow))
            return out(y);
      } else {
         if (code.branch(0xA3F9, (y >> 1) + 0x206 < (xHigh << 8 | xLow)))
            return out(y);
      }
      code.at(0xA3FD);
      game.cells.set(Emlyn.BALL_OUT, 0);
      code.jump(0xA400, 0xA527);
      return false;
   }

   /** $A403: anota donde salio (una vez); por el arco, rebota en el travesano o en los palos, o pasa por encima (false). */
   private boolean out(int y) {
      code.at(0xA403);
      if ((game.cells.get(Emlyn.BALL_OUT) & 0x40) != 0)
         return toNet(0xA40A);
      code.at(0xA40E);
      game.cells.set(Emlyn.BALL_OUT_Y, y);
      code.at(0xA411);
      int xLow = xLow();
      code.at(0xA414);
      game.cells.set(Emlyn.BALL_OUT_X, xLow);
      code.at(0xA417);
      int xHigh = xHigh();
      code.at(0xA41A);
      game.cells.set(Emlyn.BALL_OUT_X + 1, xHigh);
      code.at(0xA41D);
      int ballHeight = height();
      code.at(0xA420);
      game.cells.set(Emlyn.BALL_OUT_HEIGHT, ballHeight);
      code.at(0xA425);
      game.cells.set(Emlyn.BALL_OUT, 0xFF);
      code.at(0xA428);
      if (speed() < 0x10)
         return toNet(0xA42D);
      if (y < 0x5C)
         return toNet(0xA432);
      if (y >= 0x84)
         return toNet(0xA436);
      code.at(0xA438);
      int outHeight = game.cells.get(Emlyn.BALL_OUT_HEIGHT);
      if (outHeight >= 0x1E) {
         code.jump(0xA400, 0xA527);
         return false;
      }
      if (code.branch(0xA441, outHeight < 0x18)) {
         if (code.branch(0xA48D, !post(y)))
            return true;
      } else if (code.branch(0xA445, outHeight < 0x1A)) {
         crossbarBottom();
      } else if (code.branch(0xA449, outHeight < 0x1C)) {
         reflectDirection();
      } else
         crossbarTop();
      code.at(0xA4B6);
      game.cells.set(Emlyn.BALL_OUT, 3);
      code.at(0xA4B9);
      postReboundCooldown(3);
      code.at(0xA4BC);
      kickSound(3);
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
      if (code.branch(0xA450, phase < TOP)) {
         slowDown();
      } else
         reflectPhase(phase);
   }

   /** $A475: el de abajo devuelve hacia abajo una que sube. */
   private void crossbarBottom() {
      code.at(0xA475);
      int phase = jumpPhase();
      if (code.branch(0xA47A, phase >= TOP)) {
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
      if (!code.branch(0xA46C, speed >= 0))
         speed = 0;
      code.at(0xA470);
      speed(speed);
      code.jump(0xA473, 0xA4B4);
   }

   /** $A47E: palos en Y 92 a 96 y 127 a 131: de frente rebota, de costado se desvia 16. Devuelve false entre los palos. */
   private boolean post(int y) {
      if (code.branch(0xA481, y < 0x5D)) {
         deflect(true);
      } else if (code.branch(0xA485, y < 0x60)) {
         reflectDirection();
      } else if (code.branch(0xA489, y < 0x61)) {
         deflect(false);
      } else if (y < 0x7F)
         return false;
      else if (code.branch(0xA491, y < 0x80)) {
         deflect(true);
      } else if (code.branch(0xA495, y < 0x83)) {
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
      code.branch(inner ? 0xA4AB : 0xA49E, rightGoal);
      heading += rightGoal == inner ? -0x10 : 0x10;
      code.at(0xA4B1);
      direction(heading & 0x70);
   }

   /** $A4BF: despues del gol (MATCH_STATE 3 a 0x7F) queda encerrada en la red y su techo la devuelve hacia abajo. */
   private void stayInsideNet() {
      Match.State state = game.match.state(0xA4BF);
      if (code.branch(0xA4C3, state.contested()))
         return;
      if (code.branch(0xA4C8, state.before(Match.State.GOAL_PAUSE)))
         return;
      code.at(0xA4CA);
      int y = y();
      if (!code.branch(0xA4CF, y >= 0x61))
         y = 0x61;
      else {
         if (!code.branch(0xA4D7, y < 0x7F))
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
         if (!code.branch(0xA4F0, back < xLow)) {
            code.at(0xA4F2);
            xLow(back);
         }
      } else {
         code.jump(0xA4E8, 0xA4F7);
         int back = (y >> 1) + 0x210;
         code.at(0xA503);
         game.push(back);
         code.at(0xA506);
         game.pop();
         if (!code.branch(0xA507, back >= (xHigh << 8 | xLow))) {
            code.at(0xA50A);
            xLow(back & 0xFF);
            code.at(0xA50E);
            xHigh(back >> 8);
         }
      }
      code.at(0xA511);
      if (code.branch(0xA516, height() < 0x18))
         return;
      code.at(0xA518);
      int phase = jumpPhase();
      if (code.branch(0xA51D, phase >= TOP))
         return;
      code.at(0xA524);
      jumpPhase(reflected(phase));
   }

   /** $A527: un paso de la curva HEIGHT_STEPS; al tocar el piso bajando vuelve a subir con la mitad del vuelo. */
   private void bounce() {
      code.at(0xA527);
      int phase = jumpPhase() + 1 & 0xFF;
      if (!code.branch(0xA52D, phase < 0x28))
         phase = 0x27;
      code.at(0xA531);
      jumpPhase(phase);
      code.at(0xA53B);
      int ballHeight = height();
      code.at(0xA53E);
      ballHeight = ballHeight + game.mem(Emlyn.HEIGHT_STEPS + phase) & 0xFF;
      if (!code.branch(0xA540, ballHeight < 0x80))
         ballHeight = 0;
      code.at(0xA545);
      height(ballHeight);
      if (code.branch(0xA549, ballHeight != 0))
         return;
      code.at(0xA54B);
      int falling = jumpPhase() - TOP;
      if (code.branch(0xA550, falling < 0))
         return;
      int rebound = ~((byte) falling >> 1) + 0x15 & 0xFF;
      code.at(0xA557);
      jumpPhase(rebound);
      if (code.branch(0xA55C, rebound == TOP))
         return;
      code.at(0xA55E);
      kickSound(rebound);
   }

   /** $A561: el giro del dibujo avanza con la velocidad; no gira en los saques ni en manos del arquero. */
   private void spin() {
      Match.State state = game.match.state(0xA561);
      if (!code.branch(0xA566, state.before(Match.State.GOAL_PAUSE)) && code.branch(0xA56A, !Match.State.GOAL_CELEBRATION.before(state)))
         return;
      code.at(0xA56C);
      int owner = owner();
      if (!code.branch(0xA570, owner >= 0x80)) {
         code.at(0xA573);
         game.A(owner);
         code.call(game::entityIndexToIX);
         if (code.branch(0xA57B, game.ix().role(0xA576).equals(Role.KEEPER_WITH_BALL)))
            return;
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
      set(Emlyn.ENTITY_ANIMATION, accumulated & 0xFF);
      code.at(0xA591);
      if (accumulated > 0xFF)
         rollFrame(accumulated & 0xFF);
   }

   private void rollFrame(int a) {
      game.A(a);
      code.callTaken(game::advanceBallRollFrame);
   }
}
