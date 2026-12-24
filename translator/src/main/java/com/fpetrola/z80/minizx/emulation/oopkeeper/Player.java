package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * Un jugador en pantalla (entidades 0 a 6) en la mitad de fisica de la interrupcion ($9E59-$A157): el joystick decide giro y velocidad,
 * despues se mueve, queda dentro de la cancha y sigue su salto. En la tarea 1 del bucle principal ($AE7B-$B0E7) toma, disputa, cabecea o le rebota la pelota. Al de la computadora lo conduce $B4AF-$B62E. Cada code.at(direccion) cobra el codigo original hasta esa instruccion; lo que sigue es su efecto.
 */
class Player extends Entity {
   private final Ball ball;
   private final Geometry geometry;

   Player(Emlyn game, int base) {
      super(game, base);
      ball = game.ball;
      geometry = game.geometry;
   }

   /** ENTITY_QUICK_TURN, el paso al costado: activo (bit 7) guarda el rumbo al que vuelve y el cuadro de animacion en que vuelve; pendiente guarda los toques y el rumbo pedido. */
   private record QuickTurn(int code) implements Cell {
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
      set(Emlyn.ENTITY_QUICK_TURN, value);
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

   void physics() {
      takeHumanControls();
      keepOrder();
      countDown();
      obeyJoystick();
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
      if (code.branch(0x9E5D, !control.hasControl()))
         return;
      if (code.branch(0x9E63, control.byComputer()))
         return;
      code.at(0x9E66);
      if (code.branch(0x9E6A, frozen()))
         return;
      code.at(0x9E74);
      int controls = game.cells.get(Emlyn.PLAYER1_CONTROLS + control.player());
      code.at(0x9E75);
      set(Emlyn.ENTITY_JOYSTICK, controls);
   }

   /** $9E78: soltar el disparo retenido sin la pelota deja una orden con la direccion pedida, si no habia otra. */
   private void keepOrder() {
      if (code.branch(0x9E7D, !fireHeld(0x9E78).isFire()))
         return;
      code.at(0x9E7F);
      if (code.branch(0x9E83, ball.owner() == index()))
         return;
      if (code.branch(0x9E89, orderPending(0x9E85)))
         return;
      Joystick joystick = joystick(0x9E8B);
      if (code.branch(0x9E90, joystick.isFire()))
         return;
      code.at(0x9E94);
      set(Emlyn.ENTITY_ORDER, joystick.asOrder());
   }

   /** $9E97: la espera entre giros baja de a 3 y el temporizador de la accion de a 1. */
   private void countDown() {
      code.at(0x9E97);
      int wait = turnCooldown();
      if (!code.branch(0x9E9B, wait == 0)) {
         wait -= 3;
         if (!code.branch(0x9E9F, wait >= 0))
            wait = 0;
         code.at(0x9EA3);
         set(Emlyn.ENTITY_TURN_COOLDOWN, wait);
      }
      code.at(0x9EA6);
      if (!code.branch(0x9EAA, actionTimer() == 0)) {
         code.at(0x9EAC);
         actionTimer(actionTimer() - 1 & 0xFF);
      }
   }

   /** $9EAF: las acciones con tiempo (salto, agachado, barrida, media altura, caido) bloquean el joystick hasta que vencen; despues decide el disparo o el giro. Termina en $A048. */
   private void obeyJoystick() {
      code.at(0x9EAF);
      Action action = action();
      if (action == Action.CELEBRATE)
         code.jump(0x9EB4, 0x9ECA);
      else if (action == Action.HEADER || action.atLeast(Action.CROUCH)) {
         code.branch(0x9EB8, action == Action.HEADER);
         code.at(0x9EBE);
         if (actionTimer() != 0) {
            code.jump(0x9EFD, 0xA048);
            return;
         }
         code.at(0x9EC4);
         action(Action.RUN);
         code.at(0x9EC7);
         set(Emlyn.ENTITY_FIRE_HELD, 0);
      } else
         code.jump(0x9EBC, 0x9ECA);
      if (code.branch(0x9ECE, fireHeld(0x9ECA).isIdle())) {
         steerWithoutFire();
      } else
         keepFireHeld();
   }

   /** $9ECA: con el disparo retenido no gira; lo suelta si el joystick se suelta, cambia de direccion o apunta al rumbo. */
   private void keepFireHeld() {
      Joystick joystick = joystick(0x9ED0);
      if (code.branch(0x9ED4, joystick.isIdle())) {
         holdFire(new Joystick(0));
         return;
      }
      if (joystick.isFire()) {
         code.jump(0x9EDA, 0x9EDE);
         holdFire(joystick);
         return;
      }
      code.jump(0x9ED8, 0x9EE4);
      Joystick held = fireHeld(0x9EE4).directionsOnly();
      if (code.branch(0x9EEC, !held.equals(joystick(0x9EE9)))) {
         holdFire(new Joystick(0));
         return;
      }
      joystick = joystick(0x9EEE);
      int wanted = joystick.direction(game, 0x9EF7);
      code.at(0x9EF8);
      if (code.branch(0x9EFB, wanted == direction())) {
         holdFire(new Joystick(0));
      } else
         code.jump(0x9EFD, 0xA048);
   }

   private void holdFire(Joystick joystick) {
      code.at(0x9EDE);
      set(Emlyn.ENTITY_FIRE_HELD, joystick);
      code.jump(0x9EE1, 0xA048);
   }

   /** $9F00: apretar el disparo lo retiene; si no, sigue el paso al costado en curso o gira y acelera hacia el joystick. */
   private void steerWithoutFire() {
      Joystick joystick = joystick(0x9F00);
      if (code.branch(0x9F05, joystick.isFire())) {
         holdFire(joystick);
         return;
      }
      QuickTurn quickTurn = quickTurn(0x9F07);
      if (quickTurn.isActive()) {
         endQuickTurn(quickTurn.count());
         return;
      }
      code.jump(0x9F0B, 0x9F36);
      if (!code.branch(0x9F36, quickTurn.equals(QuickTurn.NONE))) {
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
      else if (!code.branch(0x9F15, frame >= 6)) {
         code.at(0x9F17);
         if (!code.branch(0x9F1C, speed() < 0x10)) {
            code.at(0x9F1E);
            if (animationFrame() != frame) {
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
      if (code.branch(0x9F48, frame >= 3))
         frame -= 3;
      else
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
         if (code.branch(0x9F64, speed() < 0x10)) {
            brake();
         } else
            code.jump(0x9F66, 0xA048);
         return;
      }
      int wanted = joystick.direction(game, 0x9F6F);
      code.at(0x9F70);
      int angle = wanted - direction();
      if (!code.branch(0x9F73, angle >= 0))
         angle = -angle & 0x70;
      if (!code.branch(0x9F7B, angle < 0x50))
         angle = (angle ^ 0x7F) + 1 & 0xFF;
      if (angle == 0) {
         accelerate();
         return;
      }
      code.jump(0x9F82, 0x9F9D);
      if (angle == 0x10) {
         code.at(0x9FA1);
         if (code.branch(0x9FA5, turnCooldown() == 0)) {
            turnToJoystick();
         } else
            code.jump(0x9FA7, 0xA048);
         return;
      }
      code.jump(0x9F9F, 0x9FAA);
      if (code.branch(0x9FAC, angle == 0x20)) {
         sidestep();
         return;
      }
      code.at(0x9FAE);
      if (code.branch(0x9FB2, speed() == 0)) {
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
      if (!code.branch(0x9F96, faster < 0x80)) {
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
      if (!code.branch(0x9FC6, slower >= 0))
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
      if (code.branch(0x9FD5, speed() < 0x20)) {
         turnAfterCooldown();
         return;
      }
      int taps = quickTurn(0x9FD7).count() + 1;
      if (code.branch(0x9FDF, taps >= 3)) {
         turnAfterCooldown();
         return;
      }
      Joystick joystick = joystick(0x9FE1);
      taps |= joystick.direction(game, 0x9FEA);
      quickTurn(0x9FEB, new QuickTurn(taps));
      code.jump(0x9FEE, 0xA048);
   }

   /** $9FF1: gira un paso hacia el joystick y empieza una espera que crece con el cansancio, si no habia una. */
   private void turnAfterCooldown() {
      code.at(0x9FF1);
      if (code.branch(0x9FF5, turnCooldown() != 0))
         return;
      code.at(0x9FF8);
      int wait = fitnessRow() + 4 & 0xFF;
      code.at(0xA001);
      set(Emlyn.ENTITY_TURN_COOLDOWN, wait);
      turnToJoystick();
   }

   private void turnToJoystick() {
      quickTurn(0xA004, QuickTurn.NONE);
      Joystick joystick = joystick(0xA008);
      turn(joystick.direction(game, 0xA011));
   }

   /** $A012: un paso de 45 grados hacia el rumbo pedido, por el lado mas corto (la media vuelta exacta elige lado con R), y 16 menos de velocidad. */
   private void turn(int toward) {
      code.at(0xA012);
      int difference = toward - direction();
      code.at(0xA015);
      game.push((difference & 0xFF) << 8);
      code.branch(0xA016, difference >= 0);
      int angle = Math.abs(difference);
      boolean increase;
      if (angle == 0x40) {
         code.at(0xA01E);
         game.pop();
         code.at(0xA01F);
         increase = (game.R() & 1) == 0;
         code.branch(0xA022, !code.branch(0xA024, increase));
      } else {
         code.at(0xA028);
         game.pop();
         increase = difference < 0 != angle < 0x40;
         code.branch(0xA02C, !increase);
      }
      code.at(0xA034);
      int heading = (increase ? 0x10 : 0xF0) + direction() & 0x70;
      code.at(0xA039);
      direction(heading);
      code.at(0xA03C);
      int slower = speed() - 0x10;
      if (!code.branch(0xA041, slower >= 0))
         slower = 0;
      code.at(0xA045);
      speed(slower);
   }

   /** $A0FB: los fondos inclinados X = (187 - Y) / 2 y X = 518 + Y / 2 lo frenan, salvo del estado 5 en adelante (sin la marca del bit 7). */
   private void stayOnPitch() {
      Role role = role(0xA0FB);
      if (!code.branch(0xA0FF, role.isMarker()) && code.branch(0xA104, !role.before(Role.THROW_IN)))
         return;
      code.at(0xA106);
      if (xHigh() == 0) {
         code.at(0xA12D);
         int line = (0xBB - y() & 0xFF) >> 1;
         code.at(0xA132);
         if (code.branch(0xA135, line < xLow()))
            return;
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
         if (code.branch(0xA121, line >= x))
            return;
         code.at(0xA123);
         xLow(line & 0xFF);
         code.at(0xA126);
         xHigh(line >> 8);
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
      if (!code.branch(0xA14F, height < 0x80)) {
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
      if (!code.branch(0xAE83, game.mem(Emlyn.SCRATCH_ENTITY) != owner))
         return skip();
      code.at(0xAE88);
      if (!code.branch(0xAE8C, (game.cells.get(Emlyn.KICKER_LOCKOUT) & 0x80) == 0)) {
         if (ball.lastTouch(0xAE8E).equals(identity(0xAE91)))
            return skip(0xAE94);
      }
      Role restart = game.match.state(0xAE96).taker();
      if (!code.branch(0xAE9B, restart.equals(Role.FREE))) {
         if (!restart.equals(role(0xAE9D)))
            return skip(0xAEA0);
         if (restart.equals(Role.PLACE_BALL))
            return skip(0xAEA4);
         if (restart.equals(Role.FREE_KICK))
            return skip(0xAEA8);
         if (code.branch(0xAEAC, !restart.equals(Role.PENALTY)))
            return reachBall();
         code.at(0xAEAE);
         if (game.cells.get(Emlyn.BALL_PLACED) < 3)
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
      else if (!code.branch(0xAED2, action == Action.SLIDE)) {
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
         if (code.branch(0xAEE3, ballAbove() < 6))
            return deflect();
         return skip(0xAEE5);
      }
      code.at(0xAEE7);
      if (code.branch(0xAEEC, action() == Action.VOLLEY))
         return volley();
      code.at(0xAEEE);
      if (ballAbove() >= 6)
         return skip(0xAEF3);
      if (code.branch(0xAEF8, !nearBall(0xAEF5, 0xB04B, 8)))
         return deflect();
      code.at(0xAEFC);
      game.wMem(Emlyn.CHALLENGE_RANDOM_MASK_OPERAND, 7);
      Boolean won = challengeOwner(0xAEFF);
      if (won == null)
         return possess(this, 3);
      Player owner = game.iy();
      if (code.branch(0xAF02, !won))
         return ownerKeeps(owner);
      Identity mine = identity(0xAF04);
      if (mine.sameTeam(owner.identity(0xAF07)))
         return ignore(0xAF0A);
      code.at(0xAF0D);
      int heading = ball.direction();
      code.at(0xAF10);
      if (heading == direction())
         return ignore(0xAF13);
      code.at(0xAF15);
      if (code.branch(0xAF19, (game.R() & 3) == 0))
         return possess(this, 5);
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
      if (code.branch(0xAF2C, above < 0x0D))
         return deflect();
      if (code.branch(0xAF31, nearBall(0xAF2E, 0xB04B, 8)))
         return strike();
      return deflect();
   }

   /** $AF33: si la tiene encima rebota hacia atras al azar y queda suelta. */
   private boolean deflect() {
      if (!nearBall(0xAF35, 0xB051, 0x10))
         return ignore();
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
      if (!code.branch(0xAF58, ball.speed() >= least)) {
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
      if (code.branch(0xAF6A, !nearBall(0xAF67, 0xB04F, 0)))
         return true;
      code.at(0xAF6C);
      if (code.branch(0xAF71, ballAbove() >= 0x17))
         return bodyRebound();
      Boolean won = challengeOwner(0xAF74);
      if (won == null)
         return possess(this, 3);
      if (code.branch(0xAF77, won))
         return possess(this, 5);
      return ownerKeeps(game.iy());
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
      code.at(0xAF83);
      if (game.cells.get(Emlyn.BALL_TOUCH_COOLDOWN) != 0)
         return end(0xAF87);
      code.at(0xAF8A);
      ball.touchCooldown(cooldown);
      int index = taker.indexAsL(0xAF8D);
      code.at(0xAF96);
      int owner = ball.owner();
      code.at(0xAF9B);
      ball.heldBy(index);
      if (!code.branch(0xAF9E, owner == index)) {
         if (!code.branch(0xAFA7, game.match.state(0xAFA0).equals(Match.State.PENALTY))) {
            code.at(0xAFA9);
            ball.clearKickPower();
         }
         code.at(0xAFAC);
         game.cells.set(Emlyn.PASS_TARGET, 0);
         code.at(0xAFAF);
         taker.releaseJoystick();
         code.at(0xAFB2);
         game.cells.set(Emlyn.KICKER_LOCKOUT, 0);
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
      if ((game.cells.get(Emlyn.BALL_OUT) & 0x80) != 0)
         return end(0xAFC0);
      code.at(0xAFC2);
      boolean rightEnd = game.match.rightEndInView();
      code.at(0xAFC8);
      if (!code.branch(0xAFCB, rightEnd != attacksLeft())) {
         int index = indexAsL(0xAFCE);
         code.at(0xAFD7);
         if (!code.branch(0xAFDB, ball.owner() == index)) {
            code.at(0xAFDD);
            if (action() == Action.RUN)
               return end(0xAFE1);
         }
      }
      code.at(0xAFE4);
      toucher.store(game, Emlyn.LAST_KICKER_IDENTITY);
      code.exit(0xAFE7);
      return false;
   }

   /** $AFF9: una pelota alta que viene de frente (a menos de 48 de la direccion opuesta) le rebota hacia donde pide el joystick, o a la mitad de velocidad hacia atras al azar; en la cabeza sale hacia arriba. */
   private boolean bodyRebound() {
      code.at(0xAFF9);
      int opposite = ball.direction() ^ HALF_TURN;
      code.at(0xAFFE);
      int angle = opposite - direction();
      code.branch(0xB001, angle >= 0);
      if (code.branch(0xB007, Math.abs(angle) >= 0x30))
         return true;
      int heading = joystick(0xB009).directionsOnly().direction(game, 0xB015);
      if (!code.branch(0xB017, heading < 0x80)) {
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
      if (!code.branch(0xB02D, ball.speed() >= 0x20)) {
         code.at(0xB031);
         ball.speed(0x20);
      }
      code.at(0xB034);
      if (!code.branch(0xB039, ballAbove() < 0x1A)) {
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
         code.at(0xB051);
         game.wMem(Emlyn.REACH_VARIANT_OPERAND, variant);
         code.at(0xB054);
         ball.asIY();
         code.at(0xB058);
         geometry.copyA();
         code.at(0xB05B);
         geometry.copyB();
         code.at(0xB05E);
         int heading = direction();
         code.at(0xB065);
         int row = ((heading >> 4 | heading << 4) & 0xFF) + game.mem(Emlyn.REACH_VARIANT_OPERAND) & 0xFF;
         code.at(0xB06E);
         int ballY = geometry.aY();
         code.at(0xB072);
         int y = geometry.bY();
         code.at(0xB075);
         if ((y + game.mem(Emlyn.REACH_Y_OFFSETS + row) - ballY & 0xFF) >= 6)
            return away(0xB079);
         code.at(0xB07F);
         int offset = (byte) game.mem(Emlyn.REACH_X_OFFSETS + row);
         code.branch(0xB082, offset >= 0);
         code.at(0xB085);
         int x = geometry.bX() + offset;
         code.at(0xB08A);
         int gap = x - geometry.aX() & 0xFFFF;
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
         return challenge(game.iy());
      });
      if (won == null) {
         code.enter(0xB0A8);
         code.jump(0xB0A8, 0xAF81);
      }
      return won;
   }

   /** $B0AB: los dos pierden energia; gana (true) el que entra si el dueno esta casi parado, pierde si lo esta el; si no, (R & mascara) * 8 + aceleracion del dueno contra (R & 0xF0) / 2 + quite del que entra, y la mascara vuelve a 15. */
   boolean challenge(Player owner) {
      owner.identity(0xB0AB).toA(game);
      code.at(0xB0AE);
      code.call(game::drainPlayerEnergy);
      identity(0xB0B1).toA(game);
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
      if (!code.branch(0xBF88, dodging == other.quickTurn(0xBF85).isActive())) {
         if (code.branch(0xBF8F, !quickTurn(0xBF8B).isActive()))
            return swapWith(0xC022, other).bump(this);
         code.jump(0xBF92, 0xC025);
         return bump(other);
      }
      code.at(0xBF97);
      if (!code.branch(0xBF9A, actionCode() == 11)) {
         code.at(0xBF9C);
         if (code.branch(0xBF9F, other.actionCode() != 11))
            return faster(other);
      }
      if (code.branch(0xBFA8, (gap + 4 & 0xFF) >= 2))
         return false;
      code.at(0xBFAA);
      if (code.branch(0xBFAF, actionCode() == 11))
         return tackle(other);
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
      geometry.copyA();
      code.at(0xBFB7);
      geometry.copyB();
      code.at(0xBFBA);
      geometry.measureDirection();
      code.at(0xBFBD);
      if (!code.branch(0xBFC0, !ownsBall(0xC124)))
         return pushFrom(0xBFC2, victim);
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
      geometry.copyB();
      code.at(0xBFFA);
      int x = geometry.bX();
      code.at(0xBFFD);
      int y = geometry.bY();
      code.at(0xC000);
      game.cells.set16(Emlyn.BALL_OUT_X, x);
      code.at(0xC003);
      game.cells.set(Emlyn.BALL_OUT_Y, y);
      code.at(0xC008);
      game.cells.set(Emlyn.BALL_OUT, 0x81);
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
      if (code.branch(0xC020, mine >= other.speed()))
         return bump(other);
      return swapWith(0xC022, other).bump(this);
   }

   /** $C025: este (IY) choca con other (IX): si lo alcanza de atras toma su velocidad, si vienen de frente other queda parado; si este ya esquivaba con uno de los dos con la pelota, disputa; si no, esquiva a 45 grados o frena. Despues other queda un paso mas alla. */
   private boolean bump(Player other) {
      int toward;
      while (true) {
         code.at(0xC025);
         int ticks = game.cells.get(Emlyn.TICKS);
         code.at(0xC029);
         geometry.copyB();
         code.at(0xC02C);
         int heading = other.direction();
         code.at(0xC02F);
         game.wMem(Emlyn.BEST_ANGLE, heading);
         code.at(0xC032);
         geometry.copyA();
         code.at(0xC035);
         heading = direction();
         code.at(0xC038);
         geometry.workDirection(heading);
         code.at(0xC03B);
         if (game.cells.get(Emlyn.TICKS) == ticks)
            break;
      }
      code.at(0xC041);
      toward = geometry.measureDirection();
      code.at(0xC047);
      if (!code.branch(0xC048, toward != game.mem(Emlyn.WORK_DIRECTION))) {
         code.at(0xC04D);
         if (toward == game.mem(Emlyn.BEST_ANGLE)) {
            code.at(0xC0EF);
            return shove(other, other.speed());
         }
         code.at(0xC053);
         if ((toward ^ HALF_TURN) == game.mem(Emlyn.BEST_ANGLE)) {
            code.at(0xC056);
            other.speed(0);
            code.jump(0xC05A, 0xC0F2);
            return shove(other, toward ^ HALF_TURN);
         }
         code.jump(0xC054, 0xC05D);
      }
      if (code.branch(0xC061, !quickTurn(0xC05D).isActive()))
         return dodge(other);
      code.at(0xC063);
      if (!code.branch(0xC066, ownsBall(0xC124))) {
         code.at(0xC068);
         if (code.branch(0xC06B, !other.ownsBall(0xC120)))
            return dodge(other);
      }
      if (code.branch(0xC072, !game.match.state(0xC06D).equals(Match.State.PLAY)))
         return dodge(other);
      if (!sideBySide())
         return push(other);
      code.at(0xC08B);
      if (!code.branch(0xC08E, code.call(0xB0AB, () -> other.challenge(this)))) {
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
      if (code.branch(0xC07B, heading == game.mem(Emlyn.BEST_ANGLE)))
         return true;
      heading = heading + 0x10 & 0x70;
      code.at(0xC081);
      if (code.branch(0xC082, heading == game.mem(Emlyn.BEST_ANGLE)))
         return true;
      heading = heading - 0x20 & 0x70;
      code.at(0xC088);
      if (heading == game.mem(Emlyn.BEST_ANGLE)) {
         code.at(0xC089);
         return true;
      }
      code.jump(0xC095, 0xC109);
      return false;
   }

   /** $C098: con velocidad 32 o mas, sin esquivar ya y con accion 0, gira 45 grados a un lado (el RL E de $C0B2 hace que decida el bit 7 del E que dejo la rutina anterior) y anota en ENTITY_QUICK_TURN su rumbo y una cuenta para volver; mas lento, frena. */
   private boolean dodge(Player other) {
      code.at(0xC098);
      if (speed() < 0x20) {
         code.jump(0xC0E4, 0xC0F2);
         return shove(other, 0);
      }
      if (code.branch(0xC0A3, quickTurn(0xC09F).isActive())) {
         code.jump(0xC0DF, 0xC109);
         return push(other);
      }
      code.at(0xC0A5);
      if (actionCode() != 0) {
         code.jump(0xC0DF, 0xC109);
         return push(other);
      }
      code.at(0xC0AB);
      int heading = game.mem(Emlyn.WORK_DIRECTION);
      code.at(0xC0B1);
      int angle = heading - geometry.direction();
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
      if (code.branch(0xC0BF, angle < 0x40 != behind))
         turn = 0x10;
      code.at(0xC0C6);
      heading = turn + game.mem(Emlyn.WORK_DIRECTION) & 0x70;
      code.at(0xC0C9);
      direction(heading);
      code.at(0xC0CC);
      int frame = animationFrame();
      if (!code.branch(0xC0D3, frame < 3))
         code.branch(0xC0D5, frame > 3);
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
         if (code.branch(0xC0F8, (random & 1) != 0))
            return push(other);
         random = random >> 1 & 0x30;
         if (!code.branch(0xC0FE, random == 0x30))
            break;
      }
      code.at(0xC105);
      int direction = random - 0x10 + geometry.direction() & 0x78;
      code.at(0xC108);
      geometry.direction(direction);
      return push(other);
   }

   /** $C109: other queda un paso mas alla de este en DIRECTION_TO_TARGET. */
   private boolean push(Player other) {
      code.at(0xC10B);
      game.A(1);
      code.call(game::projectFromPositionA);
      code.at(0xC10E);
      int x = geometry.bX();
      code.at(0xC111);
      int y = geometry.bY();
      code.at(0xC114);
      other.xLow(x & 0xFF);
      code.at(0xC117);
      other.xHigh(x >> 8);
      code.at(0xC11A);
      other.y(y);
      code.exit(0xC11D);
      return true;
   }

   /** $B4AF: conduce hacia POSITION_B desde su posicion, poniendo su joystick. Es el ultimo paso de casi todos los roles (perseguidor, apoyos, marca, formacion, reanudaciones); termina el turno ($B42A). Con from, saltando desde ahi. */
   void steer() {
      code.enter(0xB4AF);
      code.at(0xB4AF);
      geometry.copyA();
      steerFromA();
   }

   void steer(int from) {
      code.jump(from, 0xB4AF);
      steer();
   }

   /** $B4B2: POSITION_A ya es su posicion. */
   void steerFromA() {
      code.enter(0xB4B2);
      code.at(0xB4B2);
      int heading = direction();
      code.at(0xB4B5);
      geometry.workDirection(heading);
      code.at(0xB4B8);
      geometry.measureDirection();
      steerMeasured();
   }

   void steerFromA(int from) {
      code.jump(from, 0xB4B2);
      steerFromA();
   }

   /** $B4BB: la direccion al destino ya esta medida. */
   void steerMeasured() {
      code.enter(0xB4BB);
      if (code.branch(0xB4C0, role(0xB4BB).equals(Role.CORNER_AIM))) {
         onArrival();
         return;
      }
      code.at(0xB4C2);
      geometry.measureDistance();
      code.at(0xB4C5);
      if (code.branch(0xB4C9, geometry.distanceHigh() != 0)) {
         turnToTarget(0xB4E1);
         return;
      }
      code.at(0xB4CB);
      int row = speed() >> 4;
      code.at(0xB4D5);
      int distance = geometry.distanceLow();
      code.at(0xB4DE);
      if (code.branch(0xB4DF, distance < game.mem(Emlyn.STOPPING_DISTANCE_BY_SPEED + row))) {
         onArrival();
      } else
         turnToTarget(0xB4E1);
   }

   void steerMeasured(int from) {
      code.jump(from, 0xB4BB);
      steerMeasured();
   }

   /** $B4E4: en juego, o si la tiene el de turno, llego. En una reanudacion sigue girando hacia el destino el perseguidor del saque del medio, los estados 5, 6, 7, 9 y 10, y los de 12 en adelante con BALL_PLACED 2 o mas. */
   private void onArrival() {
      Match.State match = game.match.state(0xB4E4);
      if (code.branch(0xB4E8, !match.contested())) {
         arrived();
         return;
      }
      code.at(0xB4EC);
      int inTurn = game.match.entityInTurn();
      code.at(0xB4F0);
      if (code.branch(0xB4F4, game.cells.get(Emlyn.BALL_OWNER) == inTurn)) {
         arrived();
         return;
      }
      if (!code.branch(0xB4F9, !match.taker().equals(Role.FREE))) {
         if (code.branch(0xB500, role(0xB4FB).equals(Role.CHASER))) {
            turnToTarget(0xB51E);
            return;
         }
      }
      Role role = role(0xB502);
      int stopAt = role.isMarker() ? 0xB506 : role.before(Role.THROW_IN) ? 0xB50B : role.equals(Role.PLACE_BALL) ? 0xB50F : role.equals(Role.FREE_KICK) ? 0xB513 : 0;
      if (code.branch(0xB515, stopAt == 0 && role.before(Role.FREE_KICK))) {
         turnToTarget(0xB51E);
         return;
      }
      if (stopAt == 0) {
         code.at(0xB517);
         if (game.cells.get(Emlyn.BALL_PLACED) >= 2) {
            turnToTarget(0xB51E);
            return;
         }
         stopAt = 0xB51C;
      }
      code.jump(stopAt, 0xB521);
      arrived();
   }

   /**
    * $B521: llego. Quieto en el lugar de su reanudacion se planta; con velocidad 16 o mas frena (joystick hacia atras); si no, se para y gira hacia donde
    * tiene que mirar: antes del saque (MATCH_STATE 0 y 2) al arco rival, los estados 5, 7 y 10 o mas al destino, el resto a la pelota.
    */
   void arrived() {
      code.enter(0xB521);
      Role restart = game.match.state(0xB521).taker();
      if (!code.branch(0xB526, restart.equals(Role.FREE))) {
         if (!code.branch(0xB52B, !restart.equals(role(0xB528)))) {
            code.at(0xB52D);
            int low = geometry.distanceLow();
            code.at(0xB531);
            if (!code.branch(0xB535, (low | geometry.distanceHigh()) != 0)) {
               code.at(0xB537);
               if (!code.branch(0xB53C, speed() >= 0x30)) {
                  code.at(0xB53E);
                  speed(0);
               }
            }
         }
      }
      code.at(0xB542);
      if (speed() >= 0x10) {
         code.at(0xB549);
         int heading = direction();
         code.at(0xB54E);
         game.A(heading ^ HALF_TURN);
         code.call(game::directionToJoystickBits);
         code.jump(0xB551, 0xB59F);
         stick(game.A());
         return;
      }
      code.at(0xB553);
      speed(0);
      int facing = facing(game.match.state(0xB557));
      code.at(0xB58B);
      geometry.direction(facing);
      code.at(0xB58E);
      if (facing != direction()) {
         turnToTarget(0xB591);
         return;
      }
      code.at(0xB593);
      if (!code.branch(0xB59A, speed() >= 0x20)) {
         code.at(0xB59C);
         speed(0);
      }
      stick(0);
   }

   void arrived(int from) {
      code.jump(from, 0xB521);
      arrived();
   }

   private int facing(Match.State match) {
      boolean kickoff = match.equals(Match.State.KICKOFF);
      if (kickoff || match.equals(Match.State.BACK_TO_CENTRE)) {
         code.jump(kickoff ? 0xB55B : 0xB55F, 0xB581);
         boolean leftward = identity(0xB581).isLeft();
         code.branch(0xB587, !leftward);
         return leftward ? LEFT : RIGHT;
      }
      Role role = role(0xB561);
      boolean aiming = role.equals(Role.CORNER_AIM), throwIn = role.equals(Role.THROW_IN);
      if (!aiming && role.before(Role.KEEPER_WITH_BALL) && !throwIn) {
         code.at(0xB575);
         game.ball.asIX();
         code.at(0xB579);
         geometry.copyB();
         code.at(0xB57C);
         int facing = geometry.measureDirection();
         code.jump(0xB57F, 0xB58B);
         return facing;
      }
      if (!code.branch(0xB566, aiming))
         code.branch(0xB56A, !throwIn);
      code.at(0xB570);
      int facing = geometry.direction();
      code.jump(0xB573, 0xB58B);
      return facing;
   }

   /** $B59F: el joystick queda en bits y termina. */
   private void stick(int bits) {
      code.at(0xB59F);
      set(Emlyn.ENTITY_JOYSTICK, bits);
      code.jump(0xB5A2, 0xB42A);
   }

   /**
    * $B5A5: el joystick apunta al destino. El arquero con la pelota en la mano, y el perseguidor del equipo del humano, en modo 1 o 3 o con nivel 7 o mas,
    * giran de a 45 grados si el destino esta a 45 o mas de su rumbo (a 90, al azar con R). Un jugador de la computadora fuera de la camara toma el rumbo al
    * destino de una vez y, si esta lejos, corre a 0x70.
    */
   private void turnToTarget(int from) {
      code.jump(from, 0xB5A5);
      Role role = role(0xB5A5);
      boolean gradual;
      if (role.equals(Role.FREE)) {
         code.at(0xB5AB);
         gradual = game.cells.get(Emlyn.KEEPER_STANCE) != 0;
         code.jump(gradual ? 0xB5B1 : 0xB5AF, gradual ? 0xB5D1 : 0xB601);
      } else {
         code.jump(0xB5A9, 0xB5B3);
         gradual = gradualChaser(role);
      }
      int heading = gradual ? gradualHeading() : -1;
      if (heading < 0) {
         code.at(0xB601);
         heading = geometry.direction();
      }
      code.at(0xB604);
      game.A(heading);
      code.call(game::directionToJoystickBits);
      code.at(0xB607);
      set(Emlyn.ENTITY_JOYSTICK, game.A());
      if (identity(0xB60A).isKeeper()) {
         code.jump(0xB5A2, 0xB42A);
         return;
      }
      code.at(0xB612);
      code.call(game::testEntityOutsideCamera);
      if (!game.flag(1, false)) {
         code.jump(0xB62E, 0xB42A);
         return;
      }
      code.at(0xB617);
      int target = geometry.direction();
      code.at(0xB61A);
      direction(target);
      code.at(0xB61D);
      if (!code.branch(0xB621, geometry.distanceHigh() != 0)) {
         code.at(0xB623);
         if (geometry.distanceLow() < 8) {
            code.jump(0xB62E, 0xB42A);
            return;
         }
      }
      code.at(0xB62A);
      speed(0x70);
      code.jump(0xB62E, 0xB42A);
   }

   /** $B5B3: el perseguidor gira de a poco en modo 1 o 3, en el equipo del primer jugador o con nivel 7 o mas. */
   private boolean gradualChaser(Role role) {
      if (code.branch(0xB5B4, !role.equals(Role.CHASER)))
         return false;
      code.at(0xB5B6);
      int mode = game.mem(Emlyn.OPTION_GAME_MODE);
      if (mode == 3 || mode == 1) {
         code.jump(mode == 3 ? 0xB5BB : 0xB5BF, 0xB5D1);
         return true;
      }
      Identity first = game.match.team(0xB5C1, Emlyn.FIRST_TEAM_SIDE);
      if (code.branch(0xB5C8, first.sameTeam(identity(0xB5C4))))
         return true;
      code.at(0xB5CA);
      if (code.branch(0xB5CF, game.mem(Emlyn.OPTION_SKILL_LEVEL) < 7))
         return false;
      return true;
   }

   /** $B5D1: con el destino a menos de 0x20 del rumbo (WORK_DIRECTION) va derecho (-1); si no, un paso de 0x10 hacia el lado del destino; a 0x40 justo, el lado lo decide el bit 0 de R. */
   private int gradualHeading() {
      code.at(0xB5D1);
      int work = game.mem(Emlyn.WORK_DIRECTION);
      code.at(0xB5D5);
      int diff = geometry.direction() - work;
      boolean borrow = diff < 0;
      diff &= 0xFF;
      if (!code.branch(0xB5D9, !borrow))
         diff = -diff & 0xFF;
      if (code.branch(0xB5E1, diff < 0x20))
         return -1;
      boolean left;
      if (diff == 0x40) {
         code.at(0xB5E7);
         left = (game.R() & 1) == 0;
         code.jump(left ? 0xB5EC : 0xB5EA, left ? 0xB5F3 : 0xB5F7);
      } else {
         code.jump(0xB5E5, 0xB5EE);
         left = diff < 0x40 != borrow;
         code.branch(0xB5F1, !left);
      }
      code.at(0xB5F9);
      int heading = game.mem(Emlyn.WORK_DIRECTION) + (left ? 0x10 : 0xF0) & 0x70;
      code.jump(0xB5FF, 0xB604);
      return heading;
   }

   /** $C7B4: POSITION_B = su propia posicion, y conduce. */
   void standStill() {
      code.enter(0xC7B4);
      targetSelf(0xC7B4);
      steer(0xC7BB);
   }

   /** PUSH IY; POP IX; CALL $B2FE desde at: POSITION_B = la entidad en IY, con IX igual que en el original. */
   void targetSelf(int at) {
      code.at(at);
      game.push(game.IY());
      code.at(at + 2);
      game.IX(game.pop());
      code.at(at + 4);
      geometry.copyB();
   }

   /** $C90A: ENTITY_FROZEN = 0 (el humano recupera el mando que la IA le saco para apartarlo) y conduce. */
   void unfreeze() {
      code.enter(0xC90A);
      code.at(0xC90A);
      set(Emlyn.ENTITY_FROZEN, 0);
      steerFromA(0xC90E);
   }

   /** El joystick con el bit 4 o el disparo retenido (LD A,(IY-74) en at; OR (IY+7) en at + 3). */
   boolean firePressed(int at) {
      return joystick(at).or(fireHeld(at + 3)).isFire();
   }

   /** $C93C (CALL desde at): la maneja un humano (bits 7 y 6 de ENTITY_CONTROL == 0x80). */
   boolean isHuman(int at) {
      code.at(at);
      return code.call(0xC93C, () -> {
         Control control = control(0xC93C);
         code.at(0xC943);
         return control.isHuman();
      });
   }

   /** $C944 (CALL desde at): si es de un humano, ENTITY_FROZEN = 0x80: la IA le saca el mando mientras lo aparta. */
   void freeze(int at) {
      code.at(at);
      code.call(0xC944, () -> {
         if (!isHuman(0xC944)) {
            code.exit(0xC947);
            return null;
         }
         code.at(0xC948);
         set(Emlyn.ENTITY_FROZEN, 0x80);
         code.at(0xC94B);
         return null;
      });
   }
}
