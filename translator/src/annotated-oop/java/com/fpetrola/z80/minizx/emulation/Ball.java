package com.fpetrola.z80.minizx.emulation;

/** Vista de la pelota: la entidad 7 (altura, pique, rumbo y velocidad son sus campos de entidad) mas sus celdas sueltas, y su fisica de la mitad de fisica de la interrupcion ($A174-$A593). */
class Ball extends Entity {
   /** Sus celdas sueltas en campos (Emlyn.cells): el poseedor, donde salio, la patada en carga, las esperas, quien la toco y la pateo ultimo y el cuadro de la animacion. */
   static final int[] CELLS = {Emlyn.BALL_OWNER, Emlyn.BALL_OUT, Emlyn.BALL_OUT_X, Emlyn.BALL_OUT_X + 1, Emlyn.BALL_OUT_Y, Emlyn.BALL_OUT_HEIGHT, Emlyn.KICK_POWER, Emlyn.KICK_TYPE,
         Emlyn.BALL_TOUCH_COOLDOWN, Emlyn.POST_REBOUND_COOLDOWN, Emlyn.LAST_TOUCH_IDENTITY, Emlyn.LAST_KICKER_IDENTITY, Emlyn.KICKER_LOCKOUT, Emlyn.BALL_ROLL_FRAME};
   private static final int BACK_HEEL_OPTION = 0x7FE8;
   private static final int KICK_DIRECTIONS_OPTION = 0x7FE0;
   private static final int TOP = 0x14, POSE_BY_DIRECTION = 0xA8BB;

   /** BALL_OUT: 0 adentro, 0xFF recien salio, 0x81 falta (con el bit 7 falta cobrarla), 3 rebote en el palo; atendida se corre un bit. */
   record Out(int code) implements Cell {
      static final Out IN = new Out(0), JUST_LEFT = new Out(0xFF), FOUL = new Out(0x81), POST = new Out(3);

      boolean isPending() {
         return code >= 0x80;
      }
   }

   Ball(Emlyn game) {
      super(game, Emlyn.ENTITIES + 7);
   }

   /** BALL_OWNER: el lugar del jugador que la tiene; con el bit 7 nadie (0xFF suelta, 0xC0 recien pateada, 0x81 muerta por una falta). */
   int owner() {
      return game.cells.get(Emlyn.BALL_OWNER);
   }

   /** El jugador que la tiene, traducido de BALL_OWNER en cada lectura; null si nadie. */
   Player holder() {
      return holderOf(owner());
   }

   private Player holderOf(int owner) {
      return owner < 0x80 ? game.player(Emlyn.ENTITIES + owner) : null;
   }

   boolean isLoose() {
      return holder() == null;
   }

   boolean isLoose(int at) {
      code.at(at);
      return isLoose();
   }

   /** Sin aviso al reloj: en $D355 y $D390 se lee con un puntero ((HL)) y no lo deduce. */
   boolean isHeldBy(int at, Entity entity) {
      code.at(at);
      return holderOf(game.cells.value(Emlyn.BALL_OWNER)) == entity;
   }

   /** $BD9E: a que altura viene: 0xFF baja (al pie), 1 media, 0 alta; bajando los limites son mas altos. */
   int heightClass() {
      boolean falling = jumpPhase() >= TOP;
      int height = height();
      code.branch(0xBDA6, falling);
      if (code.branch(falling ? 0xBDB4 : 0xBDAA, height >= (falling ? 26 : 15))) {
         code.exit(0xBDC1);
         return 0;
      }
      if (code.branch(falling ? 0xBDB8 : 0xBDAE, height >= (falling ? 16 : 7))) {
         code.exit(0xBDC5);
         return 1;
      }
      code.exit(0xBDBD);
      return 0xFF;
   }

   /** $9E43: suelta, pierde 1 de velocidad por ciclo y 2 en los ticks impares. */
   void roll() {
      int odd = game.match.everyTicks(1) ? 0 : 1;
      int slower = speed() - 1 - odd;
      if (!code.branch(0x9E4C, slower >= 0))
         slower = 0;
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

   Out out() {
      return new Out(game.cells.get(Emlyn.BALL_OUT));
   }

   private void out(Out out) {
      out.store(game, Emlyn.BALL_OUT);
   }

   boolean outOfPlay() {
      return out().isPending();
   }

   void attendOut() {
      out(new Out(out().code() >> 1));
   }

   int outX() {
      return game.cells.get16(Emlyn.BALL_OUT_X);
   }

   void outX(int x) {
      game.cells.set16(Emlyn.BALL_OUT_X, x);
   }

   /** $BA49: al medio de la cancha, quieta y en el piso, con la camara centrada; al terminar el segundo tiempo sin alargue por jugar, en el borde de arriba: ya no se saca. */
   void toCentre() {
      code.enter(0xBA49);
      game.cells.set(Emlyn.PITCH_TOP_LIMIT, 0);
      height(0);
      speed(0);
      xLow(0x32);
      xHigh(1);
      jumpPhase(TOP);
      code.at(0xBA65);
      game.camera.lead(0xC0);
      code.at(0xBA6B);
      game.camera.target(0xF6);
      boolean atTop = !code.branch(0xBA72, !game.match.state(0xBA6E).equals(Match.State.HALF_END)) && !code.branch(0xBA78, !game.match.firstTeam().isLeft())
            && (code.branch(0xBA7E, game.mem(Emlyn.OPTION_EXTRA_TIME) == 0) || !code.branch(0xBA84, game.cells.get(Emlyn.EXTRA_TIME) == 0));
      if (atTop)
         code.jump(0xBA88, 0xBA8C);
      y(atTop ? 0 : 0x6F);
      out(Out.IN);
      code.exit(0xBA94);
   }

   void outXLow(int x) {
      game.cells.set(Emlyn.BALL_OUT_X, x);
   }

   int outY() {
      return game.cells.get(Emlyn.BALL_OUT_Y);
   }

   void outY(int y) {
      game.cells.set(Emlyn.BALL_OUT_Y, y);
   }

   boolean outOnRight() {
      return game.cells.get(Emlyn.BALL_OUT_X + 1) != 0;
   }

   int outHeight() {
      return game.cells.get(Emlyn.BALL_OUT_HEIGHT);
   }

   void placeWhereOut() {
      y(outY());
      xLow(game.cells.get(Emlyn.BALL_OUT_X));
      xHigh(game.cells.get(Emlyn.BALL_OUT_X + 1));
   }

   /** Una falta en x, y: sin dueño (en ownerAt) hasta que se cobre. */
   void dieAt(int x, int y, int ownerAt) {
      outX(x);
      outY(y);
      out(Out.FOUL);
      owner(ownerAt, 0x81);
   }

   Identity lastTouch(int at) {
      return game.match.team(at, Emlyn.LAST_TOUCH_IDENTITY);
   }

   void lastTouch(int at, Identity identity) {
      code.at(at);
      identity.store(game, Emlyn.LAST_TOUCH_IDENTITY);
   }

   void kickSound(int volume) {
      game.cells.set(Emlyn.SOUND_TRIGGERS + 5, volume);
   }

   Identity lastKicker(int at) {
      return game.match.team(at, Emlyn.LAST_KICKER_IDENTITY);
   }

   void lastKicker(Identity identity) {
      identity.store(game, Emlyn.LAST_KICKER_IDENTITY);
   }

   /** KICKER_LOCKOUT, con el bit 7: el ultimo que la toco no la puede volver a tomar. */
   boolean kickerLocked() {
      return game.cells.get(Emlyn.KICKER_LOCKOUT) >= 0x80;
   }

   /** Ese jugador es el ultimo que la toco y no la puede volver a tomar. */
   boolean lockedFor(int at, Entity player) {
      return !code.branch(at + 6, !lastTouch(at).equals(player.identity(at + 3))) && code.branch(at + 12, kickerLocked());
   }

   void kickerLockout(int value) {
      game.cells.set(Emlyn.KICKER_LOCKOUT, value);
   }

   int touchCooldown() {
      return game.cells.get(Emlyn.BALL_TOUCH_COOLDOWN);
   }

   void touchCooldown(int cycles) {
      game.cells.set(Emlyn.BALL_TOUCH_COOLDOWN, cycles);
   }

   void postReboundCooldown(int cycles) {
      game.cells.set(Emlyn.POST_REBOUND_COOLDOWN, cycles);
   }

   /** CALL $BBA8 en call: la direccion opuesta a la que trae con un desvio al azar de -16 a 24. */
   int reboundDirection(int call) {
      code.at(call);
      return code.call(0xBBA8, () -> {
         int swing;
         do {
            code.at(0xBBA8);
            swing = game.R() & 0x38;
         } while (code.branch(0xBBAE, swing >= 0x30));
         int back = (direction() ^ HALF_TURN) + swing - 0x10 & 0x78;
         code.exit(0xBBBB);
         return back;
      });
   }

   int kickPower() {
      return game.cells.get(Emlyn.KICK_POWER);
   }

   void kickPower(int power) {
      game.cells.set(Emlyn.KICK_POWER, power);
   }

   private int kickType() {
      return game.cells.get(Emlyn.KICK_TYPE);
   }

   void kickType(int bits) {
      game.cells.set(Emlyn.KICK_TYPE, bits);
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
      Player holder = holder();
      if (code.branch(0xA178, holder != null))
         return carriedBy(holder);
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
      if (!game.restart.stepAtLeast(2)) {
         toPitchRules(0xA187);
         return;
      }
      code.at(0xA189);
      Entity kicker = this;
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
      int pad = kicker.control(0xA19F).player() & 1;
      code.branch(0xA1A6, pad == 0);
      if (!code.branch(0xA1AD, kickPower() != 0))
         kickType(0);
      code.at(0xA1B2);
      Joystick bits = new Joystick(game.match.controls(pad));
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
   private boolean carriedBy(Player holder) {
      code.at(0xA1C8);
      holder.asIX();
      int heading = holder.direction();
      direction(heading);
      int speed = holder.speed();
      if (!code.branch(0xA1D5, speed < 0x50))
         speed = 0x50;
      holder.speed(speed);
      speed(speed);
      if (!code.branch(0xA1E4, holder.role(0xA1DF).equals(Role.GOAL_KICK))) {
         if (code.branch(0xA1EB, holder.action() != Action.PUNT)) {
            atFeetOf(holder);
            return true;
         }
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
      jumpPhase(0);
      setLoose(0xA1FA);
      speed(0xFF);
      touchCooldown(5);
      kickSound(5);
      code.jump(0xA208, 0xA527);
   }

   /** $A234: a 40 o mas de altura sobre el poseedor la pierde; si no la acomoda ($A802), y si esta a 12 o mas no la puede patear. */
   private void atFeetOf(Entity holder) {
      int above = 0;
      if (!code.branch(0xA238, holder.action() == Action.BALL_OVERHEAD)) {
         int ballHeight = height();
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
      code.call(() -> follow(holder));
      code.at(0xA254);
      game.pop();
      if (above >= 0x0C) {
         code.at(0xA25B);
         kickPower(0);
         code.jump(0xA25E, 0xA3AC);
         return;
      }
      code.jump(0xA257, 0xA261);
      if (code.branch(0xA266, !holder.joystick(0xA261).hasFireBit())) {
         kick(holder);
         return;
      }
      if (!code.branch(0xA26C, kickPower() != 0))
         kickType(0);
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
         row = (wanted - kicker.direction() & 0x70) >> 4;
      }
      code.at(0xA22A);
      return Emlyn.KICK_CLASS_BY_RELATIVE_DIRECTION + row;
   }

   /** $A280: con el disparo apretado se acumulan los bits de direccion (atras borra adelante) y la potencia sube 3, tope 28. */
   private void chargeKick(int kind) {
      if (!code.branch(0xA282, (game.mem(kind) & 2) == 0))
         kickType(kickType() & 0x0E);
      int bits = kickType();
      code.at(0xA28F);
      bits |= game.mem(kind);
      kickType(bits);
      int power = kickPower() + 3 & 0xFF;
      if (!code.branch(0xA29A, power < 0x1D))
         power = 0x1C;
      kickPower(power);
      code.jump(0xA2A1, 0xA3AC);
   }

   /** $A2A4: disparo soltado con carga: velocidad = potencia * 4 + 48 + la del jugador, y la altura segun el tipo: adelante rasante, atras globo, taco, o media altura. */
   private void kick(Entity kicker) {
      int power = kickPower();
      if (code.branch(0xA2A8, power == 0)) {
         code.jump(0xA2A1, 0xA3AC);
         return;
      }
      if (!code.branch(0xA2B0, !game.match.state(0xA2AB).equals(Match.State.PENALTY))) {
         if (!game.restart.stepAtLeast(4)) {
            code.jump(0xA2A1, 0xA3AC);
            return;
         }
      }
      kickPower(0);
      if (!code.branch(0xA2C1, power < 0x1D))
         power = 0x1C;
      int speed = power * 4 + 0x30 + kicker.speed();
      if (!code.branch(0xA2CD, speed <= 0xFF))
         speed = 0xFF;
      speed(speed);
      touchCooldown(5);
      if (!code.branch(0xA2DD, kicker.action() != Action.BALL_OVERHEAD)) {
         kicker.action(Action.RUN);
      }
      int type = kickType() & 3;
      if (code.branch(0xA2E9, type != 1)) {
         if (code.branch(0xA2F4, type != 3)) {
            loft(type, power);
         } else {
            if (game.cells.get(BACK_HEEL_OPTION) != 0)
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
      kickSound(1);
      code.jump(0xA2F0, 0xA351);
   }

   /** $A2FC, INCIERTO (no corrio en r4): taco: resta potencia * 4 + 64 a la velocidad del jugador; si da negativo sale para atras, con el costado invertido. */
   private void backHeel(Entity kicker, int power) {
      int brake = power * 4 + 0x40;
      code.at(0xA303);
      kickSound(brake);
      int speed = kicker.speed() - brake;
      speed(speed & 0xFF);
      if (code.branch(0xA30E, speed >= 0))
         return;
      speed(-speed);
      int heading = direction();
      direction(heading ^ HALF_TURN);
      kickType(kickType() ^ 0x0C);
      code.jump(0xA325, 0xA351);
   }

   /** $A327: fase inicial del pique segun la potencia: globo potencia / 2, media altura / 8, y / 16 si la pelota ya estaba en el aire. */
   private void loft(int type, int power) {
      int kind = type;
      if (code.branch(0xA32F, height() >= 0x0C)) {
         kind = 4;
      } else {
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
      jumpPhase(phase);
   }

   /** $A351: recien pateada; el rumbo es el que decidio la computadora, o el del jugador desviado por un costado apretado. */
   private void released(Entity kicker) {
      owner(0xA353, 0xC0);
      if (!kicker.control(0xA356).isHuman()) {
         int heading = game.ai.kickAim();
         direction(heading);
         return;
      }
      int side = kickType() & 0x0C;
      if (code.branch(0xA362, side == 0))
         return;
      if (code.branch(0xA366, side == 0x0C))
         return;
      int option = game.cells.get(KICK_DIRECTIONS_OPTION);
      if (code.branch(0xA36D, option == 0))
         return;
      int turn;
      if (code.branch(0xA36F, option >= 0x80)) {
         turn = swerveWithJoystick(kicker, side);
      } else {
         if (code.branch(0xA376, kicker.frozen())) {
            turn = swerveWithJoystick(kicker, side);
         } else if (code.branch(0xA37D, side >= 8)) {
            turn = 0x10;
         } else {
            code.jump(0xA381, 0xA39F);
            turn = 0xF0;
         }
      }
      int heading = turn + kicker.direction() & 0x78;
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
      int cooldown = touchCooldown();
      if (!code.branch(0xA3B0, cooldown == 0))
         touchCooldown(cooldown - 1);
      if (code.branch(0xA3BA, outOfPlay()))
         return true;
      int postCooldown = game.cells.get(Emlyn.POST_REBOUND_COOLDOWN);
      if (postCooldown != 0) {
         postReboundCooldown(postCooldown - 1);
         code.jump(0xA3C7, 0xA4BF);
         return true;
      }
      int y = y();
      if (y < 0x41 || y >= 0xA6) {
         code.jump(y < 0x41 ? 0xA3D0 : 0xA3D4, 0xA403);
         return goesOut(y);
      }
      int x = x(0xA3D6, 0xA3DA);
      if (!code.branch(0xA3DE, x > 0xFF)) {
         if (code.branch(0xA3E6, (0xBD - y) >> 1 >= x))
            return goesOut(y);
      } else {
         if (code.branch(0xA3F9, (y >> 1) + 0x206 < x))
            return goesOut(y);
      }
      out(Out.IN);
      code.jump(0xA400, 0xA527);
      return false;
   }

   /** $A403: anota donde salio (una vez); por el arco, rebota en el travesano o en los palos, o pasa por encima (false). */
   private boolean goesOut(int y) {
      if ((out().code() & 0x40) != 0)
         return toNet(0xA40A);
      game.cells.set(Emlyn.BALL_OUT_Y, y);
      outXLow(xLow());
      game.cells.set(Emlyn.BALL_OUT_X + 1, xHigh());
      game.cells.set(Emlyn.BALL_OUT_HEIGHT, height());
      out(Out.JUST_LEFT);
      if (speed() < 0x10)
         return toNet(0xA42D);
      if (y < 0x5C)
         return toNet(0xA432);
      if (y >= 0x84)
         return toNet(0xA436);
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
      out(Out.POST);
      postReboundCooldown(3);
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
      int phase = jumpPhase();
      if (code.branch(0xA47A, phase >= TOP)) {
         slowDown();
      } else {
         code.jump(0xA47C, 0xA452);
         reflectPhase(phase);
      }
   }

   private void reflectPhase(int phase) {
      jumpPhase(reflected(phase));
      code.jump(0xA45A, 0xA4B4);
   }

   /** $A45C: de frente contra el palo o el canto: rumbo espejado y frenada. */
   private void reflectDirection() {
      int heading = direction();
      direction(0x80 - heading & 0x70);
      slowDown();
   }

   private void slowDown() {
      int speed = speed() - 0x10;
      if (!code.branch(0xA46C, speed >= 0))
         speed = 0;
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
      direction(heading & 0x70);
   }

   /** $A4BF: despues del gol (MATCH_STATE 3 a 0x7F) queda encerrada en la red y su techo la devuelve hacia abajo. */
   private void stayInsideNet() {
      Match.State state = game.match.state(0xA4BF);
      if (code.branch(0xA4C3, state.contested()))
         return;
      if (code.branch(0xA4C8, state.before(Match.State.GOAL_PAUSE)))
         return;
      int y = y();
      if (!code.branch(0xA4CF, y >= 0x61))
         y = 0x61;
      else {
         if (!code.branch(0xA4D7, y < 0x7F))
            y = 0x7E;
      }
      y(y);
      int x = x(0xA4DF, 0xA4E3);
      if (x <= 0xFF) {
         int back = (0xA8 - y) >> 1;
         if (!code.branch(0xA4F0, back < x)) {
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
         if (!code.branch(0xA507, back >= x))
            x(0xA50A, 0xA50E, back);
      }
      if (code.branch(0xA516, height() < 0x18))
         return;
      int phase = jumpPhase();
      if (code.branch(0xA51D, phase >= TOP))
         return;
      jumpPhase(reflected(phase));
   }

   /** $A527: un paso de la curva HEIGHT_STEPS; al tocar el piso bajando vuelve a subir con la mitad del vuelo. */
   private void bounce() {
      int phase = jumpPhase() + 1 & 0xFF;
      if (!code.branch(0xA52D, phase < 0x28))
         phase = 0x27;
      jumpPhase(phase);
      int ballHeight = height();
      code.at(0xA53E);
      ballHeight = ballHeight + game.mem(Emlyn.HEIGHT_STEPS + phase) & 0xFF;
      if (!code.branch(0xA540, ballHeight < 0x80))
         ballHeight = 0;
      height(ballHeight);
      if (code.branch(0xA549, ballHeight != 0))
         return;
      int falling = jumpPhase() - TOP;
      if (code.branch(0xA550, falling < 0))
         return;
      int rebound = ~((byte) falling >> 1) + 0x15 & 0xFF;
      jumpPhase(rebound);
      if (code.branch(0xA55C, rebound == TOP))
         return;
      kickSound(rebound);
   }

   /** $A561: el giro del dibujo avanza con la velocidad; no gira en los saques ni en manos del arquero. */
   private void spin() {
      Match.State state = game.match.state(0xA561);
      if (!code.branch(0xA566, state.before(Match.State.GOAL_PAUSE)) && code.branch(0xA56A, !Match.State.GOAL_CELEBRATION.before(state)))
         return;
      Player holder = holder();
      if (!code.branch(0xA570, holder == null)) {
         if (code.branch(0xA57B, game.asIX(0xA573, holder.index()).role(0xA576).equals(Role.KEEPER_WITH_BALL)))
            return;
      }
      int speed = speed();
      int turn = (speed << 1 | speed >> 7) & 0xFF;
      code.at(0xA582);
      if (speed >= 0x80)
         rollFrame();
      code.at(0xA585);
      int sum = turn + speed;
      code.at(0xA586);
      if (sum > 0xFF)
         rollFrame();
      int accumulated = game.cells.get(Emlyn.BALL_SPIN_ACCUMULATOR) + (sum & 0xFF);
      set(Emlyn.ENTITY_ANIMATION, accumulated & 0xFF);
      code.at(0xA591);
      if (accumulated > 0xFF)
         rollFrame();
   }

   /** CALL cc $A962, ya cobrado: el cuadro siguiente de los 3 que dibujan el giro. */
   private void rollFrame() {
      code.callTaken(() -> {
         code.enter(0xA962);
         int frame = game.cells.get(Emlyn.BALL_ROLL_FRAME) + 1 & 0xFF;
         game.cells.set(Emlyn.BALL_ROLL_FRAME, code.branch(0xA969, frame < 3) ? frame : 0);
         code.exit(0xA971);
      });
   }

   /** $A802: se ubica junto al que la lleva, que esta en IX, segun su postura; y a su altura si la tiene en las manos o en la cabeza. */
   private void follow(Entity holder) {
      code.enter(0xA802);
      int heading = holder.direction(), step = heading >> 4 | heading << 4 & 0xF0;
      Action action = holder.action();
      int pose = switch (action) {
         case RUN -> from(0xA810, 0xA84A, step);
         case CROUCH -> from(0xA814, 0xA84A, step);
         case JUMP -> from(0xA818, 0xA826, 8);
         case HEADER -> from(0xA81C, 0xA84A, step);
         case READY -> from(0xA820, 0xA84A, step);
         case BALL_OVERHEAD -> {
            code.at(0xA824);
            yield 8;
         }
         case PUNT -> from(0xA82C, 0xA84A, step);
         case VOLLEY -> from(0xA830, 0xA84A, step);
         case SLIDE -> from(0xA83A, 0xA84A, step + 0x1D & 0xFF);
         default -> {
            code.at(0xA848);
            yield (action.ordinal() - 4) * 5 + 9 + game.mem(POSE_BY_DIRECTION + step) & 0xFF;
         }
      };
      code.push(0xA84E);
      code.at(0xA84F);
      int ahead = (byte) game.mem(Emlyn.BALL_CARRY_X_OFFSETS + pose);
      code.branch(0xA852, ahead >= 0);
      int x = holder.x(0xA855, 0xA858) + ahead;
      xLow(x & 0xFF);
      xHigh(x >> 8 & 0xFF);
      code.pop(0xA864);
      int y = holder.y();
      code.at(0xA86C);
      y(y + game.mem(Emlyn.BALL_CARRY_Y_OFFSETS + pose) & 0xFF);
      action = holder.action();
      if (action == Action.RUN && !holder.role(0xA876).equals(Role.KEEPER_WITH_BALL)) {
         code.exit(0xA87D);
         return;
      }
      if (action == Action.HEADER) {
         code.exit(0xA880);
         return;
      }
      if (action == Action.PUNT && holder.actionTimer() < 10) {
         code.exit(0xA8A2);
         return;
      }
      int above = switch (action) {
         case RUN -> from(0xA87B, 0xA8A3, 11);
         case READY -> from(0xA883, 0xA8A3, 11);
         case PUNT -> from(0xA8A5, 0xA8AF, 11);
         case JUMP -> from(0xA887, 0xA895, 22);
         case BALL_OVERHEAD -> from(0xA88B, 0xA895, 22);
         case CROUCH -> from(0xA893, 0xA8AF, 4);
         case DIVE, DIVE_OTHER_SIDE -> {
            code.at(0xA8AD);
            yield 17;
         }
         default -> from(0xA8AB, 0xA8AF, 0);
      };
      int height = holder.height();
      height(height + above & 0xFF);
      jumpPhase(TOP);
      code.exit(0xA8BA);
   }

   private int from(int jump, int target, int value) {
      code.jump(jump, target);
      return value;
   }
}
