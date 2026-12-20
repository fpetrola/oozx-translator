package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * Un jugador en pantalla (entidades 0 a 6) en la mitad de fisica de la interrupcion ($9E59-$A157): el joystick decide giro y velocidad,
 * despues se mueve, queda dentro de la cancha y sigue su salto. En la tarea 1 del bucle principal ($AE7B-$B0E7) toma, disputa, cabecea o le rebota la pelota. Cada code.at(direccion) cobra el codigo original hasta esa instruccion; lo que sigue es su efecto.
 */
class Player extends Entity {
   private final Ball ball;

   Player(Emlyn game, int base) {
      super(game, base);
      ball = game.ball;
   }

   private Joystick fireHeld(int at) {
      code.at(at);
      return new Joystick(get(Emlyn.ENTITY_FIRE_HELD));
   }

   /** ENTITY_QUICK_TURN, el paso al costado: activo (bit 7) guarda el rumbo al que vuelve y el cuadro de animacion en que vuelve; pendiente guarda los toques y el rumbo pedido. */
   private record QuickTurn(int code) {
      static final QuickTurn NONE = new QuickTurn(0);

      static QuickTurn active(int headingAndFrame) {
         return new QuickTurn(headingAndFrame | 0x80);
      }

      boolean isActive() {
         return code >= 0x80;
      }

      int heading() {
         return code & 0x70;
      }

      int count() {
         return code & 0x0F;
      }
   }

   private QuickTurn quickTurn(int at) {
      code.at(at);
      return new QuickTurn(get(Emlyn.ENTITY_QUICK_TURN));
   }

   private void quickTurn(int at, QuickTurn value) {
      code.at(at);
      set(Emlyn.ENTITY_QUICK_TURN, value.code());
   }

   private boolean orderPending(int at) {
      code.at(at);
      return (get(Emlyn.ENTITY_ORDER) & 0x80) != 0;
   }

   private int turnCooldown() {
      return get(Emlyn.ENTITY_TURN_COOLDOWN);
   }

   private int animationFrame() {
      return get(Emlyn.ENTITY_SPRITE_FRAME) & 7;
   }

   /** Las tablas por cansancio tienen una fila por nibble alto de ENTITY_ACCELERATION (RRCA cuatro veces). */
   private int fitnessRow() {
      int acceleration = get(Emlyn.ENTITY_ACCELERATION);
      return (acceleration >> 4 | acceleration << 4) & 0xFF;
   }

   private int joystickDirection(int joystick) {
      return game.mem(Emlyn.JOYSTICK_TO_DIRECTION + joystick);
   }

   void physics() {
      takeHumanControls();
      keepOrder();
      countDown();
      steer();
      code.at(0xA048);
      code.call(game::selectEntitySpriteFrame);
      move();
      code.at(0xA0F9);
      stayOnPitch();
      jump();
   }

   /** $9E59: el humano que lo maneja (control 0x80/0x81, no congelado) le copia PLAYERn_CONTROLS. */
   private void takeHumanControls() {
      Control control = control(0x9E59);
      if (!control.hasControl()) {
         code.jump(0x9E5D, 0x9E78);
         return;
      }
      if (control.byComputer()) {
         code.jump(0x9E63, 0x9E78);
         return;
      }
      code.at(0x9E66);
      if (frozen()) {
         code.jump(0x9E6A, 0x9E78);
         return;
      }
      code.at(0x9E74);
      int controls = game.mem(Emlyn.PLAYER1_CONTROLS + control.player());
      code.at(0x9E75);
      set(Emlyn.ENTITY_JOYSTICK, controls);
   }

   /** $9E78: soltar el disparo retenido sin la pelota deja una orden con la direccion pedida, si no habia otra. */
   private void keepOrder() {
      if (!fireHeld(0x9E78).isFire()) {
         code.jump(0x9E7D, 0x9E97);
         return;
      }
      code.at(0x9E7F);
      if (ball.owner() == index()) {
         code.jump(0x9E83, 0x9E97);
         return;
      }
      if (orderPending(0x9E85)) {
         code.jump(0x9E89, 0x9E97);
         return;
      }
      Joystick joystick = joystick(0x9E8B);
      if (joystick.isFire()) {
         code.jump(0x9E90, 0x9E97);
         return;
      }
      code.at(0x9E94);
      set(Emlyn.ENTITY_ORDER, joystick.bits() | 0x80);
   }

   /** $9E97: la espera entre giros baja de a 3 y el temporizador de la accion de a 1. */
   private void countDown() {
      code.at(0x9E97);
      int wait = turnCooldown();
      if (wait == 0)
         code.jump(0x9E9B, 0x9EA6);
      else {
         wait -= 3;
         if (wait >= 0)
            code.jump(0x9E9F, 0x9EA3);
         else
            wait = 0;
         code.at(0x9EA3);
         set(Emlyn.ENTITY_TURN_COOLDOWN, wait);
      }
      code.at(0x9EA6);
      if (actionTimer() == 0)
         code.jump(0x9EAA, 0x9EAF);
      else {
         code.at(0x9EAC);
         actionTimer(actionTimer() - 1 & 0xFF);
      }
   }

   /** $9EAF: las acciones con tiempo (salto, agachado, barrida, media altura, caido) bloquean el joystick hasta que vencen; despues decide el disparo o el giro. Termina en $A048. */
   private void steer() {
      code.at(0x9EAF);
      Action action = action();
      if (action == Action.CELEBRATE)
         code.jump(0x9EB4, 0x9ECA);
      else if (action == Action.HEADER || action.atLeast(Action.CROUCH)) {
         if (action == Action.HEADER)
            code.jump(0x9EB8, 0x9EBE);
         code.at(0x9EBE);
         if (actionTimer() != 0) {
            code.jump(0x9EC2, 0x9EFD);
            code.jump(0x9EFD, 0xA048);
            return;
         }
         code.at(0x9EC4);
         action(Action.RUN);
         code.at(0x9EC7);
         set(Emlyn.ENTITY_FIRE_HELD, 0);
      } else
         code.jump(0x9EBC, 0x9ECA);
      if (fireHeld(0x9ECA).isIdle()) {
         code.jump(0x9ECE, 0x9F00);
         steerWithoutFire();
      } else
         keepFireHeld();
   }

   /** $9ECA: con el disparo retenido no gira; lo suelta si el joystick se suelta, cambia de direccion o apunta al rumbo. */
   private void keepFireHeld() {
      Joystick joystick = joystick(0x9ED0);
      if (joystick.isIdle()) {
         code.jump(0x9ED4, 0x9EDC);
         holdFire(0);
         return;
      }
      if (joystick.isFire()) {
         code.jump(0x9EDA, 0x9EDE);
         holdFire(joystick.bits());
         return;
      }
      code.jump(0x9ED8, 0x9EE4);
      int held = fireHeld(0x9EE4).directions();
      if (held != joystick(0x9EE9).bits()) {
         code.jump(0x9EEC, 0x9EDC);
         holdFire(0);
         return;
      }
      joystick = joystick(0x9EEE);
      code.at(0x9EF7);
      int wanted = joystickDirection(joystick.bits());
      code.at(0x9EF8);
      if (wanted == direction()) {
         code.jump(0x9EFB, 0x9EDC);
         holdFire(0);
      } else
         code.jump(0x9EFD, 0xA048);
   }

   private void holdFire(int joystick) {
      code.at(0x9EDE);
      set(Emlyn.ENTITY_FIRE_HELD, joystick);
      code.jump(0x9EE1, 0xA048);
   }

   /** $9F00: apretar el disparo lo retiene; si no, sigue el paso al costado en curso o gira y acelera hacia el joystick. */
   private void steerWithoutFire() {
      Joystick joystick = joystick(0x9F00);
      if (joystick.isFire()) {
         code.jump(0x9F05, 0x9EDE);
         holdFire(joystick.bits());
         return;
      }
      QuickTurn quickTurn = quickTurn(0x9F07);
      if (quickTurn.isActive()) {
         endQuickTurn(quickTurn.count());
         return;
      }
      code.jump(0x9F0B, 0x9F36);
      if (quickTurn.equals(QuickTurn.NONE))
         code.jump(0x9F36, 0x9F58);
      else {
         if (joystick(0x9F3B).isIdle()) {
            startQuickTurn(quickTurn.heading());
            return;
         }
         code.jump(0x9F3F, 0x9F58);
      }
      steerWithJoystick();
   }

   /** $9F0E: el paso al costado activo vuelve al rumbo anterior cuando la animacion llega al cuadro guardado; se cancela si frena. */
   private void endQuickTurn(int frame) {
      if (frame == 0)
         code.jump(0x9F10, 0x9F2E);
      else if (frame >= 6)
         code.jump(0x9F15, 0x9F2E);
      else {
         code.at(0x9F17);
         if (speed() < 0x10)
            code.jump(0x9F1C, 0x9F2E);
         else {
            code.at(0x9F1E);
            if (animationFrame() != frame) {
               code.jump(0x9F24, 0x9F33);
               code.jump(0x9F33, 0xA048);
               return;
            }
            int heading = quickTurn(0x9F26).heading();
            code.at(0x9F2B);
            direction(heading);
         }
      }
      quickTurn(0x9F30, QuickTurn.NONE);
      code.jump(0x9F33, 0xA048);
   }

   /** $9F41: al soltar el toque gira hacia ese lado y guarda el rumbo de antes y el cuadro de animacion en que volver. */
   private void startQuickTurn(int toward) {
      code.at(0x9F41);
      int frame = animationFrame();
      if (frame >= 3) {
         frame -= 3;
         code.jump(0x9F48, 0x9F4C);
      } else
         frame += 3;
      code.at(0x9F4C);
      frame |= direction();
      quickTurn(0x9F51, QuickTurn.active(frame));
      code.jump(0x9F55, 0xA012);
      turn(toward);
   }

   /** $9F58: sin joystick sigue corriendo a 16 o mas y si no frena; con joystick el angulo al rumbo decide: 0 acelera, 45 gira un paso, 90 paso al costado, 135 y 180 frenan y parado gira. */
   private void steerWithJoystick() {
      Joystick joystick = joystick(0x9F58);
      if (joystick.isIdle()) {
         code.at(0x9F5F);
         if (speed() < 0x10) {
            code.jump(0x9F64, 0x9FB4);
            brake();
         } else
            code.jump(0x9F66, 0xA048);
         return;
      }
      code.jump(0x9F5D, 0x9F69);
      code.at(0x9F6F);
      int wanted = joystickDirection(joystick.bits());
      code.at(0x9F70);
      int angle = wanted - direction();
      if (angle >= 0)
         code.jump(0x9F73, 0x9F79);
      else
         angle = -angle & 0x70;
      if (angle < 0x50)
         code.jump(0x9F7B, 0x9F80);
      else
         angle = (angle ^ 0x7F) + 1 & 0xFF;
      if (angle == 0) {
         accelerate();
         return;
      }
      code.jump(0x9F82, 0x9F9D);
      if (angle == 0x10) {
         code.at(0x9FA1);
         if (turnCooldown() == 0) {
            code.jump(0x9FA5, 0xA004);
            turnToJoystick();
         } else
            code.jump(0x9FA7, 0xA048);
         return;
      }
      code.jump(0x9F9F, 0x9FAA);
      if (angle == 0x20) {
         code.jump(0x9FAC, 0x9FD0);
         sidestep();
         return;
      }
      code.at(0x9FAE);
      if (speed() == 0) {
         code.jump(0x9FB2, 0x9FF1);
         turnAfterCooldown();
      } else
         brake();
   }

   private void accelerate() {
      code.at(0x9F84);
      int row = fitnessRow();
      code.at(0x9F92);
      int faster = game.mem(Emlyn.ACCELERATION_BY_FITNESS + row);
      code.at(0x9F93);
      faster = faster + speed() & 0xFF;
      if (faster < 0x80)
         code.jump(0x9F96, 0x9FCA);
      else {
         faster = 0x7F;
         code.jump(0x9F9B, 0x9FCA);
      }
      storeSpeed(faster);
   }

   private void brake() {
      code.at(0x9FB4);
      int row = fitnessRow();
      code.at(0x9FC2);
      int slower = speed();
      code.at(0x9FC5);
      slower -= game.mem(Emlyn.BRAKING_BY_FITNESS + row);
      if (slower >= 0)
         code.jump(0x9FC6, 0x9FCA);
      else
         slower = 0;
      storeSpeed(slower);
   }

   private void storeSpeed(int value) {
      code.at(0x9FCA);
      speed(value);
      code.jump(0x9FCD, 0xA048);
   }

   /** $9FD0: a 32 o mas, un toque de 1 o 2 ciclos a 90 grados se cuenta en ENTITY_QUICK_TURN junto con la direccion pedida. */
   private void sidestep() {
      code.at(0x9FD0);
      if (speed() < 0x20) {
         code.jump(0x9FD5, 0x9FF1);
         turnAfterCooldown();
         return;
      }
      int taps = quickTurn(0x9FD7).count() + 1;
      if (taps >= 3) {
         code.jump(0x9FDF, 0x9FF1);
         turnAfterCooldown();
         return;
      }
      Joystick joystick = joystick(0x9FE1);
      code.at(0x9FEA);
      taps |= joystickDirection(joystick.bits());
      quickTurn(0x9FEB, new QuickTurn(taps));
      code.jump(0x9FEE, 0xA048);
   }

   /** $9FF1: gira un paso hacia el joystick y empieza una espera que crece con el cansancio, si no habia una. */
   private void turnAfterCooldown() {
      code.at(0x9FF1);
      if (turnCooldown() != 0) {
         code.jump(0x9FF5, 0xA048);
         return;
      }
      code.at(0x9FF8);
      int wait = fitnessRow() + 4 & 0xFF;
      code.at(0xA001);
      set(Emlyn.ENTITY_TURN_COOLDOWN, wait);
      turnToJoystick();
   }

   private void turnToJoystick() {
      quickTurn(0xA004, QuickTurn.NONE);
      Joystick joystick = joystick(0xA008);
      code.at(0xA011);
      turn(joystickDirection(joystick.bits()));
   }

   /** $A012: un paso de 45 grados hacia el rumbo pedido, por el lado mas corto (la media vuelta exacta elige lado con R), y 16 menos de velocidad. */
   private void turn(int toward) {
      code.at(0xA012);
      int difference = toward - direction();
      code.at(0xA015);
      game.push((difference & 0xFF) << 8);
      if (difference >= 0)
         code.jump(0xA016, 0xA01A);
      int angle = Math.abs(difference);
      boolean increase;
      if (angle == 0x40) {
         code.at(0xA01E);
         game.pop();
         code.at(0xA01F);
         increase = (game.R() & 1) == 0;
         if (increase)
            code.jump(0xA024, 0xA02E);
         else
            code.jump(0xA022, 0xA032);
      } else {
         code.jump(0xA01C, 0xA026);
         code.at(0xA028);
         game.pop();
         increase = difference < 0 != angle < 0x40;
         if (!increase)
            code.jump(0xA02C, 0xA032);
      }
      if (increase)
         code.jump(0xA030, 0xA034);
      code.at(0xA034);
      int heading = (increase ? 0x10 : 0xF0) + direction() & 0x70;
      code.at(0xA039);
      direction(heading);
      code.at(0xA03C);
      int slower = speed() - 0x10;
      if (slower >= 0)
         code.jump(0xA041, 0xA045);
      else
         slower = 0;
      code.at(0xA045);
      speed(slower);
   }

   /** $A0FB: los fondos inclinados X = (187 - Y) / 2 y X = 518 + Y / 2 lo frenan, salvo del estado 5 en adelante (sin la marca del bit 7). */
   private void stayOnPitch() {
      Role role = role(0xA0FB);
      if (role.isMarker())
         code.jump(0xA0FF, 0xA106);
      else if (!role.before(Role.THROW_IN)) {
         code.jump(0xA104, 0xA13F);
         return;
      }
      code.at(0xA106);
      if (xHigh() == 0) {
         code.jump(0xA10A, 0xA12B);
         code.at(0xA12D);
         int line = (0xBB - y() & 0xFF) >> 1;
         code.at(0xA132);
         if (line < xLow()) {
            code.jump(0xA135, 0xA13F);
            return;
         }
         code.at(0xA138);
         xLow(line + 1);
      } else {
         code.at(0xA10F);
         int line = 0x206 + (y() >> 1);
         code.at(0xA117);
         game.push(line);
         code.at(0xA118);
         int x = xLow();
         code.at(0xA11B);
         x |= xHigh() << 8;
         code.at(0xA120);
         game.pop();
         if (line >= x) {
            code.jump(0xA121, 0xA13F);
            return;
         }
         code.at(0xA123);
         xLow(line & 0xFF);
         code.at(0xA126);
         xHigh(line >> 8);
         code.jump(0xA129, 0xA13B);
      }
      code.at(0xA13B);
      speed(0);
   }

   /** $A13F: la altura sigue la curva HEIGHT_STEPS; al tocar el piso queda en 0 y la fase en reposo (20). */
   private void jump() {
      code.at(0xA141);
      int phase = jumpPhase();
      code.at(0xA144);
      jumpPhase(jumpPhase() + 1 & 0xFF);
      code.at(0xA14B);
      int height = height();
      code.at(0xA14E);
      height = height + game.mem(Emlyn.HEIGHT_STEPS + 1 + phase) & 0xFF;
      if (height < 0x80)
         code.jump(0xA14F, 0xA157);
      else {
         code.at(0xA153);
         jumpPhase(0x14);
         height = 0;
      }
      code.at(0xA157);
      height(height);
   }

   /** $AE7B: la tarea 1 para esta entidad (IX): si le llega la pelota la toma, la disputa con el poseedor, la cabecea o le rebota. Devuelve false si la tarea termino (el salto a $94AA ya cobrado). */
   boolean contestBall() {
      code.at(0xAE7B);
      int owner = ball.owner();
      code.at(0xAE7F);
      if (game.mem(Emlyn.SCRATCH_ENTITY) == owner)
         return skip();
      code.jump(0xAE83, 0xAE88);
      code.at(0xAE88);
      if ((game.mem(Emlyn.KICKER_LOCKOUT) & 0x80) == 0)
         code.jump(0xAE8C, 0xAE96);
      else {
         if (ball.lastTouch(0xAE8E).equals(identity(0xAE91)))
            return skip(0xAE94);
      }
      Role restart = game.match.state(0xAE96).taker();
      if (restart.equals(Role.FREE))
         code.jump(0xAE9B, 0xAEB5);
      else {
         if (!restart.equals(role(0xAE9D)))
            return skip(0xAEA0);
         if (restart.equals(Role.PLACE_BALL))
            return skip(0xAEA4);
         if (restart.equals(Role.FREE_KICK))
            return skip(0xAEA8);
         if (!restart.equals(Role.PENALTY)) {
            code.jump(0xAEAC, 0xAEBC);
            return reachBall();
         }
         code.at(0xAEAE);
         if (game.mem(Emlyn.BALL_PLACED) < 3)
            return skip(0xAEB3);
      }
      code.at(0xAEB5);
      if (isKeeper())
         return skip(0xAEBA);
      return reachBall();
   }

   private boolean skip(int jump) {
      code.jump(jump, 0xAE85);
      return skip();
   }

   private boolean skip() {
      code.jump(0xAE85, 0xAFEA);
      return true;
   }

   private boolean ignore(int jump) {
      code.jump(jump, 0xAF3A);
      return ignore();
   }

   private boolean ignore() {
      code.jump(0xAF3A, 0xAFEA);
      return true;
   }

   private boolean end(int jump) {
      code.jump(jump, 0xAFE7);
      code.exit(0xAFE7);
      return false;
   }

   /** La altura de la pelota sobre el jugador, que $AEC6 deja en SCRATCH_VALUE. */
   private int ballAbove() {
      return game.mem(Emlyn.SCRATCH_VALUE);
   }

   /** $AEBC: la pelota a menos de 27 por encima; en el aire (barrida o media altura) o al pie. */
   private boolean reachBall() {
      code.at(0xAEBC);
      int ballHeight = ball.height();
      code.at(0xAEBF);
      int above = ballHeight - height() & 0xFF;
      if (above >= 0x1B)
         return skip(0xAEC4);
      code.at(0xAEC6);
      game.wMem(Emlyn.SCRATCH_VALUE, above);
      code.at(0xAEC9);
      Action action = action();
      if (action == Action.VOLLEY)
         code.jump(0xAECE, 0xAED7);
      else if (action == Action.SLIDE)
         code.jump(0xAED2, 0xAED7);
      else {
         code.jump(0xAED4, 0xAF67);
         return atFeet();
      }
      return inTheAir();
   }

   /** $AED7: terminando la accion solo le rebota una pelota baja; la barrida que llega disputa la pelota y si gana al rival se la queda 1 de cada 4 o la suelta golpeada. */
   private boolean inTheAir() {
      code.at(0xAED7);
      if (actionTimer() < 3) {
         code.at(0xAEDE);
         if (ballAbove() < 6) {
            code.jump(0xAEE3, 0xAF33);
            return deflect();
         }
         return skip(0xAEE5);
      }
      code.jump(0xAEDC, 0xAEE7);
      code.at(0xAEE7);
      if (action() == Action.VOLLEY) {
         code.jump(0xAEEC, 0xAF23);
         return volley();
      }
      code.at(0xAEEE);
      if (ballAbove() >= 6)
         return skip(0xAEF3);
      if (!nearBall(0xAEF5, 0xB04B, 8)) {
         code.jump(0xAEF8, 0xAF33);
         return deflect();
      }
      code.at(0xAEFC);
      game.wMem(Emlyn.CHALLENGE_RANDOM_MASK_OPERAND, 7);
      Boolean won = challengeOwner(0xAEFF);
      if (won == null)
         return possess(this, 3);
      Player owner = new Player(game, game.IY());
      if (!won) {
         code.jump(0xAF02, 0xAF79);
         return ownerKeeps(owner);
      }
      Identity mine = identity(0xAF04);
      if (mine.sameTeam(owner.identity(0xAF07)))
         return ignore(0xAF0A);
      code.at(0xAF0D);
      int heading = ball.direction();
      code.at(0xAF10);
      if (heading == direction())
         return ignore(0xAF13);
      code.at(0xAF15);
      if ((game.R() & 3) == 0) {
         code.jump(0xAF19, 0xAF7D);
         return possess(this, 5);
      }
      code.at(0xAF1D);
      ball.setLoose();
      code.jump(0xAF20, 0xAF4E);
      return strike();
   }

   /** $AF23: a media altura la pelota entre 13 y 22 y al alcance largo sale golpeada; mas baja rebota, mas alta no llega. */
   private boolean volley() {
      code.at(0xAF23);
      int above = ballAbove();
      if (above >= 0x17)
         return ignore(0xAF28);
      if (above < 0x0D) {
         code.jump(0xAF2C, 0xAF33);
         return deflect();
      }
      if (nearBall(0xAF2E, 0xB04B, 8)) {
         code.jump(0xAF31, 0xAF4E);
         return strike();
      }
      return deflect();
   }

   /** $AF33: si la tiene encima rebota hacia atras al azar y queda suelta. */
   private boolean deflect() {
      if (!nearBall(0xAF35, 0xB051, 0x10))
         return ignore();
      code.jump(0xAF38, 0xAF3D);
      code.at(0xAF3D);
      int heading = ball.randomReboundDirection();
      code.at(0xAF40);
      ball.direction(heading);
      code.at(0xAF45);
      ball.kickSound(0xFF);
      code.at(0xAF48);
      ball.setLoose();
      code.jump(0xAF4B, 0xAFB5);
      return recordTouch();
   }

   /** $AF4E: sale en la direccion del jugador, por lo menos a su velocidad mas 32. */
   private boolean strike() {
      code.at(0xAF4E);
      int least = speed() + 0x20 & 0xFF;
      code.at(0xAF54);
      if (ball.speed() >= least)
         code.jump(0xAF58, 0xAF5E);
      else {
         code.at(0xAF5B);
         ball.speed(least);
      }
      code.at(0xAF5E);
      int heading = direction();
      code.at(0xAF61);
      ball.direction(heading);
      code.jump(0xAF64, 0xB040);
      return touched();
   }

   /** $AF67: al pie: debajo de 23 la toma, disputandola si tiene dueno; mas alta le rebota en el cuerpo. */
   private boolean atFeet() {
      if (!nearBall(0xAF67, 0xB04F, 0)) {
         code.jump(0xAF6A, 0xAFEA);
         return true;
      }
      code.at(0xAF6C);
      if (ballAbove() >= 0x17) {
         code.jump(0xAF71, 0xAFF9);
         return bodyRebound();
      }
      Boolean won = challengeOwner(0xAF74);
      if (won == null)
         return possess(this, 3);
      if (won) {
         code.jump(0xAF77, 0xAF7D);
         return possess(this, 5);
      }
      return ownerKeeps(new Player(game, game.IY()));
   }

   /** $AF79: gano el poseedor (IY): pasa a ser IX y se la vuelve a dar. */
   private boolean ownerKeeps(Player owner) {
      code.at(0xAF79);
      game.push(game.IY());
      code.at(0xAF7B);
      game.IX(game.pop());
      return owner.possess(owner, 5);
   }

   /** $AF7D (enfriamiento 5) y $AF81 (3, disputa sin poseedor): si nadie la toco recien, la pelota es de taker; un dueno nuevo empieza sin patada, pase ni bloqueo. */
   private boolean possess(Player taker, int cooldown) {
      if (cooldown == 5)
         code.jump(0xAF7F, 0xAF83);
      code.at(0xAF83);
      if (game.mem(Emlyn.BALL_TOUCH_COOLDOWN) != 0)
         return end(0xAF87);
      code.at(0xAF8A);
      ball.touchCooldown(cooldown);
      int index = taker.indexAsL(0xAF8D);
      code.at(0xAF96);
      int owner = ball.owner();
      code.at(0xAF9B);
      ball.heldBy(index);
      if (owner == index)
         code.jump(0xAF9E, 0xAFB5);
      else {
         if (game.match.state(0xAFA0).equals(Match.State.PENALTY))
            code.jump(0xAFA7, 0xAFAC);
         else {
            code.at(0xAFA9);
            ball.clearKickPower();
         }
         code.at(0xAFAC);
         game.wMem(Emlyn.PASS_TARGET, 0);
         code.at(0xAFAF);
         taker.releaseJoystick();
         code.at(0xAFB2);
         game.wMem(Emlyn.KICKER_LOCKOUT, 0);
      }
      return taker.recordTouch();
   }

   /** PUSH IX; POP HL; SBC HL,ENTITIES: el indice en L, con la pila como el original. */
   private int indexAsL(int push) {
      code.at(push);
      game.push(base);
      code.at(push + 2);
      game.pop();
      return index() & 0xFF;
   }

   /** $AFB5: anota quien la toco; y como pateador si esta del lado de su equipo en la camara, si quedo con la pelota o si estaba en una accion. */
   private boolean recordTouch() {
      Identity toucher = identity(0xAFB5);
      ball.lastTouch(0xAFB8, toucher);
      code.at(0xAFBC);
      if ((game.mem(Emlyn.BALL_OUT) & 0x80) != 0)
         return end(0xAFC0);
      code.at(0xAFC2);
      boolean rightEnd = game.match.rightEndInView();
      code.at(0xAFC8);
      if (rightEnd != attacksLeft())
         code.jump(0xAFCB, 0xAFE3);
      else {
         int index = indexAsL(0xAFCE);
         code.at(0xAFD7);
         if (ball.owner() == index)
            code.jump(0xAFDB, 0xAFE3);
         else {
            code.at(0xAFDD);
            if (action() == Action.RUN)
               return end(0xAFE1);
         }
      }
      code.at(0xAFE4);
      game.wMem(Emlyn.LAST_KICKER_IDENTITY, toucher.code());
      code.exit(0xAFE7);
      return false;
   }

   /** $AFF9: una pelota alta que viene de frente (a menos de 48 de la direccion opuesta) le rebota hacia donde pide el joystick, o a la mitad de velocidad hacia atras al azar; en la cabeza sale hacia arriba. */
   private boolean bodyRebound() {
      code.at(0xAFF9);
      int opposite = ball.direction() ^ 0x40;
      code.at(0xAFFE);
      int angle = opposite - direction();
      if (angle >= 0)
         code.jump(0xB001, 0xB005);
      if (Math.abs(angle) >= 0x30) {
         code.jump(0xB007, 0xAFEA);
         return true;
      }
      int controls = joystick(0xB009).directions();
      code.at(0xB015);
      int heading = joystickDirection(controls);
      if (heading < 0x80)
         code.jump(0xB017, 0xB025);
      else {
         code.at(0xB01A);
         int slower = ball.speed() >> 1;
         code.at(0xB01F);
         ball.speed(slower);
         code.at(0xB022);
         heading = ball.randomReboundDirection();
      }
      code.at(0xB025);
      ball.direction(heading);
      code.at(0xB028);
      if (ball.speed() >= 0x20)
         code.jump(0xB02D, 0xB034);
      else {
         code.at(0xB031);
         ball.speed(0x20);
      }
      code.at(0xB034);
      if (ballAbove() < 0x1A)
         code.jump(0xB039, 0xB040);
      else {
         code.at(0xB03D);
         ball.jumpPhase(0x0D);
      }
      return touched();
   }

   /** $B040: suena el toque y nadie la puede volver a tocar por 3 ciclos. */
   private boolean touched() {
      code.at(0xB042);
      ball.kickSound(3);
      code.at(0xB045);
      ball.touchCooldown(3);
      code.jump(0xB048, 0xAFB5);
      return recordTouch();
   }

   /** $B051 (entradas $B04B variante 8, $B04F variante 0): la pelota esta junto al jugador: su Y a menos de 6 de Y + REACH_Y_OFFSETS[variante + rumbo / 16] y su X a menos de 4 de X + REACH_X_OFFSETS[...]. */
   private boolean nearBall(int call, int routine, int variant) {
      code.at(call);
      return code.call(routine, () -> {
         if (routine == 0xB04B)
            code.jump(0xB04D, 0xB051);
         code.at(0xB051);
         game.wMem(Emlyn.REACH_VARIANT_OPERAND, variant);
         code.at(0xB054);
         ball.asIY();
         code.at(0xB058);
         game.geometry.copyA();
         code.at(0xB05B);
         game.geometry.copyB();
         code.at(0xB05E);
         int heading = direction();
         code.at(0xB065);
         int row = ((heading >> 4 | heading << 4) & 0xFF) + game.mem(Emlyn.REACH_VARIANT_OPERAND) & 0xFF;
         code.at(0xB06E);
         int ballY = game.geometry.aY();
         code.at(0xB072);
         int y = game.geometry.bY();
         code.at(0xB075);
         if ((y + game.mem(Emlyn.REACH_Y_OFFSETS + row) - ballY & 0xFF) >= 6)
            return away(0xB079);
         code.at(0xB07F);
         int offset = (byte) game.mem(Emlyn.REACH_X_OFFSETS + row);
         if (offset >= 0)
            code.jump(0xB082, 0xB085);
         code.at(0xB085);
         int x = game.geometry.bX() + offset;
         code.at(0xB08A);
         int gap = x - game.geometry.aX() & 0xFFFF;
         if (gap > 0xFF)
            return away(0xB092);
         code.at(0xB097);
         return gap < 4;
      });
   }

   private boolean away(int jump) {
      code.jump(jump, 0xB098);
      code.at(0xB099);
      return false;
   }

   /** $B09A: si la pelota tiene dueno (queda en IY) la disputa con el; null si no lo tiene: la rutina descarta su retorno y sigue en $AF81. */
   private Boolean challengeOwner(int call) {
      code.at(call);
      Boolean won = code.call(0xB09A, () -> {
         code.at(0xB09A);
         game.A(ball.owner());
         code.at(0xB09D);
         code.call(game::entityIndexToIY);
         code.at(0xB0A0);
         if (ball.isLoose()) {
            code.at(0xB0A7);
            return null;
         }
         code.jump(0xB0A4, 0xB0AB);
         return challenge(new Player(game, game.IY()));
      });
      if (won == null) {
         code.enter(0xB0A8);
         code.jump(0xB0A8, 0xAF81);
      }
      return won;
   }

   /** $B0AB: los dos pierden energia; gana (true) el que entra si el dueno esta casi parado, pierde si lo esta el; si no, (R & mascara) * 8 + aceleracion del dueno contra (R & 0xF0) / 2 + quite del que entra, y la mascara vuelve a 15. */
   boolean challenge(Player owner) {
      game.A(owner.identity(0xB0AB).code());
      code.at(0xB0AE);
      code.call(game::drainPlayerEnergy);
      game.A(identity(0xB0B1).code());
      code.at(0xB0B4);
      code.call(game::drainPlayerEnergy);
      code.at(0xB0B7);
      if (owner.speed() < 0x10)
         return won(0xB0BC, true);
      code.at(0xB0BE);
      if (speed() < 0x10)
         return won(0xB0C3, false);
      code.at(0xB0C5);
      int random = game.R() & 0xFF;
      code.at(0xB0C7);
      game.push(random << 8);
      code.at(0xB0C8);
      int holding = (random & game.mem(Emlyn.CHALLENGE_RANDOM_MASK_OPERAND)) << 3 & 0xFF;
      code.at(0xB0D0);
      holding = holding + owner.get(Emlyn.ENTITY_ACCELERATION) & 0xFF;
      code.at(0xB0D6);
      game.wMem(Emlyn.CHALLENGE_RANDOM_MASK_OPERAND, 0x0F);
      code.at(0xB0D9);
      game.pop();
      code.at(0xB0DE);
      int tackle = ((random & 0xF0) >> 1) + get(Emlyn.ENTITY_TACKLE) & 0xFF;
      if (tackle < holding)
         return won(0xB0E2, true);
      code.at(0xB0E5);
      return false;
   }

   private boolean won(int jump, boolean won) {
      code.jump(jump, won ? 0xB0E6 : 0xB0E4);
      code.at(won ? 0xB0E7 : 0xB0E5);
      return won;
   }

   private int actionCode() {
      return get(Emlyn.ENTITY_ACTION);
   }

   /** $BF82: choque de este jugador (IY) con other (IX). Si uno solo esquiva, ese pasa a IY; una barrida a 1 unidad puede ser falta; si no, el mas rapido pasa a IY. false: la barrida no alcanza y sigue el recorrido ($BF72). gap es el HL del original. */
   boolean collide(Player other, int gap) {
      boolean dodging = quickTurn(0xBF82).isActive();
      if (dodging != other.quickTurn(0xBF85).isActive()) {
         if (!quickTurn(0xBF8B).isActive()) {
            code.jump(0xBF8F, 0xC022);
            return swapWith(0xC022, other).bump(this);
         }
         code.jump(0xBF92, 0xC025);
         return bump(other);
      }
      code.jump(0xBF88, 0xBF95);
      code.at(0xBF97);
      if (actionCode() == 11)
         code.jump(0xBF9A, 0xBFA2);
      else {
         code.at(0xBF9C);
         if (other.actionCode() != 11) {
            code.jump(0xBF9F, 0xC01A);
            return faster(other);
         }
      }
      if ((gap + 4 & 0xFF) >= 2) {
         code.jump(0xBFA8, 0xBF72);
         return false;
      }
      code.at(0xBFAA);
      if (actionCode() == 11) {
         code.jump(0xBFAF, 0xBFB4);
         return tackle(other);
      }
      return swapWith(0xBFB1, other).tackle(this);
   }

   /** CALL $C0E6: intercambia IX e IY por la pila; devuelve el que queda en IY. */
   private Player swapWith(int call, Player other) {
      code.at(call);
      code.call(0xC0E6, () -> {
         code.at(0xC0E6);
         game.push(game.IX());
         code.at(0xC0E8);
         game.push(game.IY());
         code.at(0xC0EA);
         game.IX(game.pop());
         code.at(0xC0EC);
         game.IY(game.pop());
         code.at(0xC0EE);
         return null;
      });
      return other;
   }

   /** $C120 (IX) o $C124 (IY): si esta entidad es la duena de la pelota; la llamada ya esta cobrada. */
   private boolean ownsBall(int routine) {
      return code.call(routine, () -> {
         code.at(routine);
         game.push(base);
         if (routine == 0xC120)
            code.jump(0xC122, 0xC126);
         code.at(0xC126);
         int index = game.pop() - Emlyn.ENTITIES & 0xFF;
         code.at(0xC127);
         game.DE(Emlyn.ENTITIES);
         code.at(0xC12D);
         boolean owns = ball.owner() == index;
         code.at(0xC131);
         return owns;
      });
   }

   /** $BFB4: este (IY) se barre contra victim (IX). Es falta si victim es el dueno rival, no se barre, la pelota esta adentro y en juego; si no, empujon. */
   private boolean tackle(Player victim) {
      code.at(0xBFB4);
      game.geometry.copyA();
      code.at(0xBFB7);
      game.geometry.copyB();
      code.at(0xBFBA);
      game.geometry.measureDirection();
      code.at(0xBFBD);
      if (ownsBall(0xC124))
         return pushFrom(0xBFC2, victim);
      code.jump(0xBFC0, 0xBFC5);
      code.at(0xBFC5);
      if (victim.actionCode() == 11)
         return pushFrom(0xBFCA, victim);
      Identity team = identity(0xBFCC);
      if (team.sameTeam(victim.identity(0xBFCF)))
         return pushFrom(0xBFD2, victim);
      code.at(0xBFD5);
      if (!victim.ownsBall(0xC120))
         return pushFrom(0xBFD8, victim);
      code.at(0xBFDA);
      if (ball.outOfPlay())
         return pushFrom(0xBFDE, victim);
      if (!game.match.state(0xBFE0).equals(Match.State.PLAY))
         return pushFrom(0xBFE5, victim);
      return foul(victim);
   }

   private boolean pushFrom(int jump, Player other) {
      if (jump != 0xBFC2)
         code.jump(jump, 0xBFC2);
      code.jump(0xBFC2, 0xC109);
      return push(other);
   }

   /** $BFE7: falta: victim cae (accion 14 por 20 ciclos), la pelota queda muerta donde esta (BALL_OUT = BALL_OWNER = 0x81) y el ultimo toque es de este; decideRestart cobra tiro libre o penal. IX queda en la pelota. */
   private boolean foul(Player victim) {
      code.at(0xBFE7);
      victim.action(Action.FOULED);
      code.at(0xBFED);
      victim.actionTimer(20);
      code.at(0xBFF0);
      ball.touchCooldown(20);
      code.at(0xBFF3);
      ball.asIX();
      code.at(0xBFF7);
      game.geometry.copyB();
      code.at(0xBFFA);
      int x = game.geometry.bX();
      code.at(0xBFFD);
      int y = game.geometry.bY();
      code.at(0xC000);
      game.wMem16(Emlyn.BALL_OUT_X, x, 0);
      code.at(0xC003);
      game.wMem(Emlyn.BALL_OUT_Y, y);
      code.at(0xC008);
      game.wMem(Emlyn.BALL_OUT, 0x81);
      code.at(0xC00B);
      ball.heldBy(0x81);
      code.at(0xC00E);
      ball.kickSound(0x81);
      ball.lastTouch(0xC014, identity(0xC011));
      code.exit(0xC017);
      return true;
   }

   /** $C01A: el mas rapido pasa a ser IY. */
   private boolean faster(Player other) {
      code.at(0xC01A);
      int mine = speed();
      code.at(0xC01D);
      if (mine >= other.speed()) {
         code.jump(0xC020, 0xC025);
         return bump(other);
      }
      return swapWith(0xC022, other).bump(this);
   }

   /** $C025: este (IY) choca con other (IX): si lo alcanza de atras toma su velocidad, si vienen de frente other queda parado; si este ya esquivaba con uno de los dos con la pelota, disputa; si no, esquiva a 45 grados o frena. Despues other queda un paso mas alla. */
   private boolean bump(Player other) {
      int toward;
      while (true) {
         code.at(0xC025);
         int ticks = game.mem(Emlyn.TICKS);
         code.at(0xC029);
         game.geometry.copyB();
         code.at(0xC02C);
         int heading = other.direction();
         code.at(0xC02F);
         game.wMem(Emlyn.BEST_ANGLE, heading);
         code.at(0xC032);
         game.geometry.copyA();
         code.at(0xC035);
         heading = direction();
         code.at(0xC038);
         game.geometry.workDirection(heading);
         code.at(0xC03B);
         if (game.mem(Emlyn.TICKS) == ticks)
            break;
         code.jump(0xC03F, 0xC025);
      }
      code.at(0xC041);
      toward = game.geometry.measureDirection();
      code.at(0xC047);
      if (toward != game.mem(Emlyn.WORK_DIRECTION))
         code.jump(0xC048, 0xC05D);
      else {
         code.at(0xC04D);
         if (toward == game.mem(Emlyn.BEST_ANGLE)) {
            code.jump(0xC04E, 0xC0EF);
            code.at(0xC0EF);
            return shove(other, other.speed());
         }
         code.at(0xC053);
         if ((toward ^ 0x40) == game.mem(Emlyn.BEST_ANGLE)) {
            code.at(0xC056);
            other.speed(0);
            code.jump(0xC05A, 0xC0F2);
            return shove(other, toward ^ 0x40);
         }
         code.jump(0xC054, 0xC05D);
      }
      if (!quickTurn(0xC05D).isActive()) {
         code.jump(0xC061, 0xC098);
         return dodge(other);
      }
      code.at(0xC063);
      if (ownsBall(0xC124))
         code.jump(0xC066, 0xC06D);
      else {
         code.at(0xC068);
         if (!other.ownsBall(0xC120)) {
            code.jump(0xC06B, 0xC098);
            return dodge(other);
         }
      }
      if (!game.match.state(0xC06D).equals(Match.State.PLAY)) {
         code.jump(0xC072, 0xC098);
         return dodge(other);
      }
      if (!sideBySide())
         return push(other);
      code.at(0xC08B);
      if (code.call(0xB0AB, () -> other.challenge(this)))
         code.jump(0xC08E, 0xC095);
      else {
         code.at(0xC092);
         ball.setLoose();
      }
      code.jump(0xC095, 0xC109);
      return push(other);
   }

   /** $C074: los dos corren en la misma direccion o a 45 grados; si no, el reloj queda en $C109. */
   private boolean sideBySide() {
      code.at(0xC074);
      int heading = game.mem(Emlyn.WORK_DIRECTION);
      code.at(0xC07A);
      if (heading == game.mem(Emlyn.BEST_ANGLE)) {
         code.jump(0xC07B, 0xC08B);
         return true;
      }
      heading = heading + 0x10 & 0x70;
      code.at(0xC081);
      if (heading == game.mem(Emlyn.BEST_ANGLE)) {
         code.jump(0xC082, 0xC08B);
         return true;
      }
      heading = heading - 0x20 & 0x70;
      code.at(0xC088);
      if (heading == game.mem(Emlyn.BEST_ANGLE)) {
         code.at(0xC089);
         return true;
      }
      code.jump(0xC089, 0xC095);
      code.jump(0xC095, 0xC109);
      return false;
   }

   /** $C098: con velocidad 32 o mas, sin esquivar ya y con accion 0, gira 45 grados a un lado (el RL E de $C0B2 hace que decida el bit 7 del E que dejo la rutina anterior) y anota en ENTITY_QUICK_TURN su rumbo y una cuenta para volver; mas lento, frena. */
   private boolean dodge(Player other) {
      code.at(0xC098);
      if (speed() < 0x20) {
         code.jump(0xC09D, 0xC0E2);
         code.jump(0xC0E4, 0xC0F2);
         return shove(other, 0);
      }
      if (quickTurn(0xC09F).isActive()) {
         code.jump(0xC0A3, 0xC0DF);
         code.jump(0xC0DF, 0xC109);
         return push(other);
      }
      code.at(0xC0A5);
      if (actionCode() != 0) {
         code.jump(0xC0A9, 0xC0DF);
         code.jump(0xC0DF, 0xC109);
         return push(other);
      }
      code.at(0xC0AB);
      int heading = game.mem(Emlyn.WORK_DIRECTION);
      code.at(0xC0B1);
      int angle = heading - game.geometry.direction();
      boolean behind = angle < 0;
      angle &= 0xFF;
      int e = game.E();
      game.E(e << 1 & 0xFF | (behind ? 1 : 0));
      if (e >= 0x80) {
         code.at(0xC0B7);
         angle = -angle & 0xFF;
      } else
         code.jump(0xC0B4, 0xC0B8);
      int turn = 0xF0;
      if (angle < 0x40 != behind) {
         turn = 0x10;
         code.jump(0xC0BF, 0xC0C3);
      }
      code.at(0xC0C6);
      heading = turn + game.mem(Emlyn.WORK_DIRECTION) & 0x70;
      code.at(0xC0C9);
      direction(heading);
      code.at(0xC0CC);
      int frame = animationFrame();
      if (frame < 3)
         code.jump(0xC0D3, 0xC0D7);
      else if (frame > 3)
         code.jump(0xC0D5, 0xC0D9);
      int count = frame > 3 ? frame - 3 : frame + 2;
      code.at(0xC0D9);
      count |= game.mem(Emlyn.WORK_DIRECTION);
      quickTurn(0xC0DC, QuickTurn.active(count));
      code.jump(0xC0DF, 0xC109);
      return push(other);
   }

   /** $C0F2: este toma esa velocidad; la mitad de las veces (bit 0 de R) el empujon sale 45 grados a un lado, al otro o derecho. */
   private boolean shove(Player other, int speed) {
      code.at(0xC0F2);
      speed(speed);
      int random;
      while (true) {
         code.at(0xC0F5);
         random = game.R() & 0xFF;
         if ((random & 1) != 0) {
            code.jump(0xC0F8, 0xC109);
            return push(other);
         }
         random = random >> 1 & 0x30;
         if (random != 0x30)
            break;
         code.jump(0xC0FE, 0xC0F5);
      }
      code.at(0xC105);
      int direction = random - 0x10 + game.geometry.direction() & 0x78;
      code.at(0xC108);
      game.geometry.direction(direction);
      return push(other);
   }

   /** $C109: other queda un paso mas alla de este en DIRECTION_TO_TARGET. */
   private boolean push(Player other) {
      code.at(0xC10B);
      game.A(1);
      code.call(game::projectFromPositionA);
      code.at(0xC10E);
      int x = game.geometry.bX();
      code.at(0xC111);
      int y = game.geometry.bY();
      code.at(0xC114);
      other.xLow(x & 0xFF);
      code.at(0xC117);
      other.xHigh(x >> 8);
      code.at(0xC11A);
      other.y(y);
      code.exit(0xC11D);
      return true;
   }
}
