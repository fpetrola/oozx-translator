package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * Un jugador en pantalla (entidades 0 a 6) en la mitad de fisica de la interrupcion ($9E59-$A157): el joystick decide giro y velocidad,
 * despues se mueve, queda dentro de la cancha y sigue su salto. En la tarea 1 del bucle principal ($AE7B-$B0E7) toma, disputa, cabecea o le rebota la pelota. Al de la computadora lo conduce $B4AF-$B62E. Cada code.at(direccion) cobra el codigo original hasta esa instruccion; lo que sigue es su efecto.
 */
class Player extends Entity {
   private static final int FITNESS = 0xBB6D;
   private final Ball ball;
   private final Geometry geometry;

   Player(Emlyn game, int base) {
      super(game, base);
      ball = game.ball;
      geometry = game.geometry;
   }

   /** ENTITY_ORDER: con el bit 7, la direccion que pidio al soltar el disparo sin la pelota. */
   private record Order(int code) implements Cell {
      static final Order NONE = new Order(0);

      boolean isPending() {
         return code >= 0x80;
      }

      Joystick joystick() {
         return new Joystick(code & 0x0F);
      }

      Order older() {
         return new Order(code + 0x10 & 0xFF);
      }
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

   private Order order(int at) {
      code.at(at);
      return new Order(get(Emlyn.ENTITY_ORDER));
   }

   void dropOrder() {
      set(Emlyn.ENTITY_ORDER, Order.NONE);
   }

   private int turnCooldown() {
      return get(Emlyn.ENTITY_TURN_COOLDOWN);
   }

   private int animationFrame() {
      return get(Emlyn.ENTITY_SPRITE_FRAME) & 7;
   }

   /** $BAEA: al entrar o al sacar del medio, la aceleracion, el quite y la velocidad que le dan su ficha (2 bits de cada una) y su cansancio. */
   void refreshFitness() {
      code.enter(0xBAEA);
      code.push(0xBAEA);
      int skills = game.squad.skills(0xBAEE, identity(0xBAEB));
      int tiredness = game.squad.tiredness(this);
      set(Emlyn.ENTITY_ACCELERATION, game.mem(FITNESS + fitness(0xBB11, skills, tiredness)));
      set(Emlyn.ENTITY_TACKLE, game.mem(FITNESS + fitness(0xBB17, skills >> 2, tiredness)));
      set(Emlyn.ENTITY_SPEED_BANK, game.mem(FITNESS + 6 + fitness(0xBB1D, skills >> 4, tiredness)));
      code.pop(0xBB28);
      code.exit(0xBB29);
   }

   /** $BB45: de 0, el mejor, a 5; fuera del juego o sin habilidades individuales, todos 0. */
   private int fitness(int call, int skills, int tiredness) {
      code.at(call);
      return code.call(0xBB45, () -> {
         int step = (skills >> 2 & 3) + tiredness & 0xFF;
         if (!code.branch(0xBB4F, step < 6))
            step = 5;
         if (!code.branch(0xBB58, game.match.state(0xBB54).contested()))
            step = 0;
         if (!code.branch(0xBB5F, game.mem(Emlyn.OPTION_INDIVIDUAL_SKILLS) != 0))
            step = 0;
         code.exit(0xBB67);
         return step;
      });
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
      if (code.branch(0x9E6A, frozen()))
         return;
      code.at(0x9E74);
      set(Emlyn.ENTITY_JOYSTICK, game.match.controls(control.player()));
   }

   /** $9E78: soltar el disparo retenido sin la pelota deja una orden con la direccion pedida, si no habia otra. */
   private void keepOrder() {
      if (code.branch(0x9E7D, !fireHeld(0x9E78).isFire()))
         return;
      if (code.branch(0x9E83, ball.isHeldBy(0x9E7F, this)))
         return;
      if (code.branch(0x9E89, order(0x9E85).isPending()))
         return;
      Joystick joystick = joystick(0x9E8B);
      if (code.branch(0x9E90, joystick.isFire()))
         return;
      set(Emlyn.ENTITY_ORDER, joystick.asOrder());
   }

   /** $9E97: la espera entre giros baja de a 3 y el temporizador de la accion de a 1. */
   private void countDown() {
      int wait = turnCooldown();
      if (!code.branch(0x9E9B, wait == 0)) {
         wait -= 3;
         if (!code.branch(0x9E9F, wait >= 0))
            wait = 0;
         set(Emlyn.ENTITY_TURN_COOLDOWN, wait);
      }
      if (!code.branch(0x9EAA, actionTimer() == 0)) {
         actionTimer(actionTimer() - 1 & 0xFF);
      }
   }

   /** $9EAF: las acciones con tiempo (salto, agachado, barrida, media altura, caido) bloquean el joystick hasta que vencen; despues decide el disparo o el giro. Termina en $A048. */
   private void obeyJoystick() {
      Action action = action();
      if (action == Action.CELEBRATE)
         code.jump(0x9EB4, 0x9ECA);
      else if (action == Action.HEADER || action.atLeast(Action.CROUCH)) {
         code.branch(0x9EB8, action == Action.HEADER);
         if (actionTimer() != 0) {
            code.jump(0x9EFD, 0xA048);
            return;
         }
         action(Action.RUN);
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
      if (code.branch(0x9EFB, wanted == direction())) {
         holdFire(new Joystick(0));
      } else
         code.jump(0x9EFD, 0xA048);
   }

   private void holdFire(Joystick joystick) {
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
            if (animationFrame() != frame) {
               code.jump(0x9F33, 0xA048);
               return;
            }
            int heading = quickTurn(0x9F26).heading();
            direction(heading);
         }
      }
      quickTurn(0x9F30, QuickTurn.NONE);
      code.jump(0x9F33, 0xA048);
   }

   /** $9F41: al soltar el toque gira hacia ese lado y guarda el rumbo de antes y el cuadro de animacion en que volver. */
   private void startQuickTurn(int toward) {
      int frame = animationFrame();
      if (code.branch(0x9F48, frame >= 3))
         frame -= 3;
      else
         frame += 3;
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
      faster = faster + speed() & 0xFF;
      if (!code.branch(0x9F96, faster < 0x80)) {
         faster = 0x7F;
         code.jump(0x9F9B, 0x9FCA);
      }
      storeSpeed(faster);
   }

   private void brake() {
      int row = fitnessRow();
      int slower = speed();
      code.at(0x9FC5);
      slower -= game.mem(Emlyn.BRAKING_BY_FITNESS + row);
      if (!code.branch(0x9FC6, slower >= 0))
         slower = 0;
      storeSpeed(slower);
   }

   private void storeSpeed(int value) {
      speed(value);
      code.jump(0x9FCD, 0xA048);
   }

   /** $9FD0: a 32 o mas, un toque de 1 o 2 ciclos a 90 grados se cuenta en ENTITY_QUICK_TURN junto con la direccion pedida. */
   private void sidestep() {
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
      if (code.branch(0x9FF5, turnCooldown() != 0))
         return;
      int wait = fitnessRow() + 4 & 0xFF;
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
      int heading = (increase ? 0x10 : 0xF0) + direction() & 0x70;
      direction(heading);
      int slower = speed() - 0x10;
      if (!code.branch(0xA041, slower >= 0))
         slower = 0;
      speed(slower);
   }

   /** $A0FB: los fondos inclinados X = (187 - Y) / 2 y X = 518 + Y / 2 lo frenan, salvo del estado 5 en adelante (sin la marca del bit 7). */
   private void stayOnPitch() {
      if (takesRestart(0xA0FB))
         return;
      if (xHigh() == 0) {
         code.at(0xA12D);
         int line = (0xBB - y() & 0xFF) >> 1;
         if (code.branch(0xA135, line < xLow()))
            return;
         xLow(line + 1);
      } else {
         code.at(0xA10F);
         int line = 0x206 + (y() >> 1);
         code.at(0xA117);
         game.push(line);
         int x = x(0xA118, 0xA11B);
         code.at(0xA120);
         game.pop();
         if (code.branch(0xA121, line >= x))
            return;
         x(0xA123, 0xA126, line);
      }
      speed(0);
   }

   /** $A13F: la altura sigue la curva HEIGHT_STEPS; al tocar el piso queda en 0 y la fase en reposo (20). */
   private void jump() {
      int phase = jumpPhase();
      jumpPhase(jumpPhase() + 1 & 0xFF);
      int height = height();
      code.at(0xA14E);
      height = height + game.mem(Emlyn.HEIGHT_STEPS + 1 + phase) & 0xFF;
      if (!code.branch(0xA14F, height < 0x80)) {
         jumpPhase(0x14);
         height = 0;
      }
      height(height);
   }

   /** Gasta su orden pendiente si es un disparo sin direccion. */
   boolean takeFireOrder() {
      Order order = order(0xD6CD);
      if (code.branch(0xD6D1, !order.isPending()) || !code.branch(0xD6D5, order.joystick().isIdle()))
         return false;
      dropOrder();
      return true;
   }

   /** $AE7B: la tarea 1 para esta entidad (IX): si le llega la pelota la toma, la disputa con el poseedor, la cabecea o le rebota. Devuelve false si la tarea termino (el salto a $94AA ya cobrado). */
   boolean contestBall() {
      Player holder = ball.holder();
      if (!code.branch(0xAE83, game.player(Emlyn.ENTITIES + game.cells.get(Emlyn.SCRATCH_ENTITY)) != holder))
         return skip();
      if (!code.branch(0xAE8C, !ball.kickerLocked())) {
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
         if (!game.restart.stepAtLeast(3))
            return skip(0xAEB3);
      }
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
      int ballHeight = ball.height();
      int above = ballHeight - height() & 0xFF;
      if (above >= 0x1B)
         return skip(0xAEC4);
      game.cells.set(Emlyn.SCRATCH_VALUE, above);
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
      if (actionTimer() < 3) {
         code.at(0xAEDE);
         if (code.branch(0xAEE3, ballAbove() < 6))
            return deflect();
         return skip(0xAEE5);
      }
      if (code.branch(0xAEEC, action() == Action.VOLLEY))
         return volley();
      code.at(0xAEEE);
      if (ballAbove() >= 6)
         return skip(0xAEF3);
      if (code.branch(0xAEF8, !nearBall(0xAEF5, 0xB04B, 8)))
         return deflect();
      game.cells.set(Emlyn.CHALLENGE_RANDOM_MASK_OPERAND, 7);
      Boolean won = challengeOwner(0xAEFF);
      if (won == null)
         return possess(3);
      Player owner = game.iy();
      if (code.branch(0xAF02, !won))
         return ownerKeeps(owner);
      Identity mine = identity(0xAF04);
      if (mine.sameTeam(owner.identity(0xAF07)))
         return ignore(0xAF0A);
      int heading = ball.direction();
      if (heading == direction())
         return ignore(0xAF13);
      code.at(0xAF15);
      if (code.branch(0xAF19, (game.R() & 3) == 0))
         return possess(5);
      ball.setLoose(0xAF1D);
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
      int heading = ball.reboundDirection(0xAF3D);
      ball.direction(heading);
      code.at(0xAF45);
      ball.kickSound(0xFF);
      ball.setLoose(0xAF48);
      code.jump(0xAF4B, 0xAFB5);
      return recordTouch();
   }

   /** $AF4E: sale en la direccion del jugador, por lo menos a su velocidad mas 32. */
   private boolean strike() {
      int least = speed() + 0x20 & 0xFF;
      if (!code.branch(0xAF58, ball.speed() >= least)) {
         ball.speed(least);
      }
      int heading = direction();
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
         return possess(3);
      if (code.branch(0xAF77, won))
         return possess(5);
      return ownerKeeps(game.iy());
   }

   /** $AF79: gano el poseedor (IY): pasa a ser IX y se la vuelve a dar. */
   private boolean ownerKeeps(Player owner) {
      code.at(0xAF79);
      game.push(game.IY());
      code.at(0xAF7B);
      game.IX(game.pop());
      return owner.possess(5);
   }

   /** $AF7D (enfriamiento 5) y $AF81 (3, disputa sin poseedor): si nadie la toco recien, la pelota es suya; un dueno nuevo empieza sin patada, pase ni bloqueo. */
   private boolean possess(int cooldown) {
      if (ball.touchCooldown() != 0)
         return end(0xAF87);
      ball.touchCooldown(cooldown);
      indexAsL(0xAF8D);
      boolean had = ball.isHeldBy(0xAF96, this);
      ball.heldBy(0xAF9B, this);
      if (!code.branch(0xAF9E, had)) {
         if (!code.branch(0xAFA7, game.match.state(0xAFA0).equals(Match.State.PENALTY))) {
            ball.kickPower(0);
         }
         game.ai.passTarget(0);
         releaseJoystick();
         ball.kickerLockout(0);
      }
      return recordTouch();
   }

   /** PUSH IX; POP HL; SBC HL,ENTITIES: el indice en L, con la pila como el original. */
   private void indexAsL(int push) {
      code.at(push);
      game.push(base);
      code.at(push + 2);
      game.pop();
   }

   /** $AFB5: anota quien la toco; y como pateador si esta del lado de su equipo en la camara, si quedo con la pelota o si estaba en una accion. */
   private boolean recordTouch() {
      Identity toucher = identity(0xAFB5);
      ball.lastTouch(0xAFB8, toucher);
      if (ball.outOfPlay())
         return end(0xAFC0);
      boolean rightEnd = game.match.rightEndInView();
      if (!code.branch(0xAFCB, rightEnd != attacksLeft())) {
         indexAsL(0xAFCE);
         if (!code.branch(0xAFDB, ball.isHeldBy(0xAFD7, this))) {
            if (action() == Action.RUN)
               return end(0xAFE1);
         }
      }
      ball.lastKicker(toucher);
      code.exit(0xAFE7);
      return false;
   }

   /** $AFF9: una pelota alta que viene de frente (a menos de 48 de la direccion opuesta) le rebota hacia donde pide el joystick, o a la mitad de velocidad hacia atras al azar; en la cabeza sale hacia arriba. */
   private boolean bodyRebound() {
      int opposite = ball.direction() ^ HALF_TURN;
      int angle = opposite - direction();
      code.branch(0xB001, angle >= 0);
      if (code.branch(0xB007, Math.abs(angle) >= 0x30))
         return true;
      int heading = joystick(0xB009).directionsOnly().direction(game, 0xB015);
      if (!code.branch(0xB017, heading < 0x80)) {
         int slower = ball.speed() >> 1;
         ball.speed(slower);
         heading = ball.reboundDirection(0xB022);
      }
      ball.direction(heading);
      if (!code.branch(0xB02D, ball.speed() >= 0x20)) {
         ball.speed(0x20);
      }
      code.at(0xB034);
      if (!code.branch(0xB039, ballAbove() < 0x1A)) {
         ball.jumpPhase(0x0D);
      }
      return touched();
   }

   /** $B040: suena el toque y nadie la puede volver a tocar por 3 ciclos. */
   private boolean touched() {
      code.at(0xB042);
      ball.kickSound(3);
      ball.touchCooldown(3);
      code.jump(0xB048, 0xAFB5);
      return recordTouch();
   }

   /** $B051 (entradas $B04B variante 8, $B04F variante 0): la pelota esta junto al jugador: su Y a menos de 6 de Y + REACH_Y_OFFSETS[variante + rumbo / 16] y su X a menos de 4 de X + REACH_X_OFFSETS[...]. */
   private boolean nearBall(int call, int routine, int variant) {
      code.at(call);
      return code.call(routine, () -> {
         game.cells.set(Emlyn.REACH_VARIANT_OPERAND, variant);
         code.at(0xB054);
         ball.asIY();
         geometry.copyA(0xB058, ball);
         geometry.copyB(0xB05B, this);
         int heading = direction();
         int row = ((heading >> 4 | heading << 4) & 0xFF) + game.cells.get(Emlyn.REACH_VARIANT_OPERAND) & 0xFF;
         int ballY = geometry.aY();
         int y = geometry.bY();
         code.at(0xB075);
         if ((y + game.mem(Emlyn.REACH_Y_OFFSETS + row) - ballY & 0xFF) >= 6)
            return away(0xB079);
         code.at(0xB07F);
         int offset = (byte) game.mem(Emlyn.REACH_X_OFFSETS + row);
         code.branch(0xB082, offset >= 0);
         int x = geometry.bX() + offset;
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
         game.asIY(0xB09D, ball.owner());
         if (ball.isLoose(0xB0A0)) {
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
      game.squad.drain(0xB0AE, owner.identity(0xB0AB));
      game.squad.drain(0xB0B4, identity(0xB0B1));
      if (owner.speed() < 0x10)
         return won(0xB0BC, true);
      if (speed() < 0x10)
         return won(0xB0C3, false);
      code.at(0xB0C5);
      int random = game.R() & 0xFF;
      code.at(0xB0C7);
      game.push(random << 8);
      int holding = (random & game.cells.get(Emlyn.CHALLENGE_RANDOM_MASK_OPERAND)) << 3 & 0xFF;
      holding = holding + owner.get(Emlyn.ENTITY_ACCELERATION) & 0xFF;
      game.cells.set(Emlyn.CHALLENGE_RANDOM_MASK_OPERAND, 0x0F);
      code.at(0xB0D9);
      game.pop();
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

   /** $BA9B: sin mando, joystick, rol ni impulso; el que iba a sacar del costado baja la pelota. */
   void release() {
      control(0xBA9D, Control.NONE);
      releaseJoystick();
      set(Emlyn.ENTITY_FIRE_HELD, 0);
      quickTurn(0xBAA6, QuickTurn.NONE);
      role(0xBAA9, Role.FREE);
      set(Emlyn.ENTITY_SPEED_BANK, 0);
      set(Emlyn.ENTITY_ACCELERATION, 0);
      if (!code.branch(0xBAB6, actionCode() != Action.BALL_OVERHEAD.ordinal()))
         action(Action.RUN);
   }

   /** Tiene un rol de reanudacion: lee ENTITY_STATE en at, descarta al que marca (JP M en at + 4) y compara con 5 (salto en at + 9). */
   boolean takesRestart(int at) {
      Role role = role(at);
      return !code.branch(at + 4, role.isMarker()) && code.branch(at + 9, role.takesRestart());
   }

   /** $B0FC: la orden pendiente, el disparo que solto sin la pelota: cerca de ella la juega; lejos pide pasarle el mando a otro. Sin orden, si tiene el mando y salio de la ventana, lo pasa. */
   void obey() {
      Order next = Order.NONE;
      if (!code.branch(0xB100, frozen())) {
         code.at(0xB102);
         ball.asIX();
         geometry.copyB(0xB106, ball);
         if (code.branch(0xB10D, order(0xB109).isPending()))
            next = carryOut();
         else {
            code.jump(0xB110, 0xB29E);
            game.command.passIfHidden(this);
         }
      }
      code.at(0xB115);
      set(Emlyn.ENTITY_ORDER, next);
   }

   /** Devuelve la orden que queda: sin direccion espera, de a 0x10, hasta vencer sola. */
   private Order carryOut() {
      if (code.branch(0xB160, ball.isHeldBy(0xB158, this)))
         return Order.NONE;
      Joystick wanted = order(0xB162).joystick();
      if (!code.branch(0xB167, !wanted.isIdle())) {
         Order older = order(0xB169).older();
         code.jump(0xB16E, 0xB115);
         return older;
      }
      int direction = wanted.direction(game, 0xB177);
      geometry.workDirection(direction);
      if (code.branch(0xB17C, direction >= 0x80))
         return Order.NONE;
      geometry.copyA(0xB17F, this);
      geometry.measureDeltas(0xB182);
      geometry.measureDistance(0xB185);
      if (code.branch(0xB18C, geometry.distanceHigh() != 0) || code.branch(0xB193, geometry.distanceLow() >= 40))
         game.command.pass(this);
      else {
         challengeBall();
         code.jump(0xB1D4, 0xB113);
      }
      return Order.NONE;
   }

   /** $B195: cabecea la que viene alta, se barre a la baja si corre, y a media altura la empalma; estas dos si no fue el ultimo que la toco. */
   private void challengeBall() {
      if (code.branch(0xB199, actionCode() != 0))
         return;
      code.at(0xB19B);
      int height = code.call(0xBD9E, ball::heightClass), cycles = 11;
      Action challenge = Action.VOLLEY;
      if (code.branch(0xB19E, height == 0xFF)) {
         if (code.branch(0xB1BC, speed() < 0x20))
            return;
         challenge = Action.SLIDE;
         code.jump(0xB1C0, 0xB1C4);
      } else if (code.branch(0xB1A7, !ball.isLoose(0xB1A2)))
         return;
      else if (!code.branch(0xB1AA, height != 0)) {
         challenge = Action.HEADER;
         cycles = 16;
         jumpPhase(13);
         code.jump(0xB1B5, 0xB1CE);
      }
      if (challenge != Action.HEADER && code.branch(0xB1CA, ball.lastTouch(0xB1C4).equals(identity(0xB1C7))))
         return;
      actionTimer(cycles);
      action(challenge);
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
      if (!code.branch(0xBF9A, actionCode() == 11)) {
         if (code.branch(0xBF9F, other.actionCode() != 11))
            return faster(other);
      }
      if (code.branch(0xBFA8, (gap + 4 & 0xFF) >= 2))
         return false;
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
         game.pop();
         code.at(0xC127);
         game.DE(Emlyn.ENTITIES);
         boolean owns = ball.isHeldBy(0xC12D, this);
         code.at(0xC131);
         return owns;
      });
   }

   /** $BFB4: este (IY) se barre contra victim (IX). Es falta si victim es el dueno rival, no se barre, la pelota esta adentro y en juego; si no, empujon. */
   private boolean tackle(Player victim) {
      geometry.copyA(0xBFB4, this);
      geometry.copyB(0xBFB7, victim);
      geometry.measureDirection(0xBFBA);
      code.at(0xBFBD);
      if (!code.branch(0xBFC0, !ownsBall(0xC124)))
         return pushFrom(0xBFC2, victim);
      if (victim.actionCode() == 11)
         return pushFrom(0xBFCA, victim);
      Identity team = identity(0xBFCC);
      if (team.sameTeam(victim.identity(0xBFCF)))
         return pushFrom(0xBFD2, victim);
      code.at(0xBFD5);
      if (!victim.ownsBall(0xC120))
         return pushFrom(0xBFD8, victim);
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
      victim.fall();
      ball.touchCooldown(20);
      code.at(0xBFF3);
      ball.asIX();
      geometry.copyB(0xBFF7, ball);
      int x = geometry.bX(), y = geometry.bY();
      ball.outX(x);
      ball.outY(y);
      ball.die(0xC00B);
      code.at(0xC00E);
      ball.kickSound(0x81);
      ball.lastTouch(0xC014, identity(0xC011));
      code.exit(0xC017);
      return true;
   }

   /** $C01A: el mas rapido pasa a ser IY. */
   private boolean faster(Player other) {
      int mine = speed();
      if (code.branch(0xC020, mine >= other.speed()))
         return bump(other);
      return swapWith(0xC022, other).bump(this);
   }

   /** $C025: este (IY) choca con other (IX): si lo alcanza de atras toma su velocidad, si vienen de frente other queda parado; si este ya esquivaba con uno de los dos con la pelota, disputa; si no, esquiva a 45 grados o frena. Despues other queda un paso mas alla. */
   private boolean bump(Player other) {
      int toward;
      game.match.betweenTicks(() -> {
         geometry.copyB(0xC029, other);
         int heading = other.direction();
         game.cells.set(Emlyn.BEST_ANGLE, heading);
         geometry.copyA(0xC032, this);
         heading = direction();
         geometry.workDirection(heading);
      });
      toward = geometry.measureDirection(0xC041);
      code.at(0xC047);
      if (!code.branch(0xC048, toward != game.mem(Emlyn.WORK_DIRECTION))) {
         code.at(0xC04D);
         if (toward == game.mem(Emlyn.BEST_ANGLE)) {
            code.at(0xC0EF);
            return shove(other, other.speed());
         }
         code.at(0xC053);
         if ((toward ^ HALF_TURN) == game.mem(Emlyn.BEST_ANGLE)) {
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
         ball.setLoose(0xC092);
      }
      code.jump(0xC095, 0xC109);
      return push(other);
   }

   /** $C074: los dos corren en la misma direccion o a 45 grados; si no, el reloj queda en $C109. */
   private boolean sideBySide() {
      int heading = game.cells.get(Emlyn.WORK_DIRECTION);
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
      if (speed() < 0x20) {
         code.jump(0xC0E4, 0xC0F2);
         return shove(other, 0);
      }
      if (code.branch(0xC0A3, quickTurn(0xC09F).isActive())) {
         code.jump(0xC0DF, 0xC109);
         return push(other);
      }
      if (actionCode() != 0) {
         code.jump(0xC0DF, 0xC109);
         return push(other);
      }
      int heading = game.cells.get(Emlyn.WORK_DIRECTION);
      code.at(0xC0B1);
      int angle = heading - game.mem(Emlyn.DIRECTION_TO_TARGET);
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
      direction(heading);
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
      int direction = random - 0x10 + game.mem(Emlyn.DIRECTION_TO_TARGET) & 0x78;
      code.at(0xC108);
      game.wMem(Emlyn.DIRECTION_TO_TARGET, direction);
      return push(other);
   }

   /** $C109: other queda un paso mas alla de este en DIRECTION_TO_TARGET. */
   private boolean push(Player other) {
      geometry.projectFromA(0xC10B, 1);
      int x = geometry.bX();
      int y = geometry.bY();
      other.x(0xC114, 0xC117, x);
      other.y(y);
      code.exit(0xC11D);
      return true;
   }

   /** $B4AF: conduce hacia POSITION_B desde su posicion, poniendo su joystick. Es el ultimo paso de casi todos los roles (perseguidor, apoyos, marca, formacion, reanudaciones); termina el turno ($B42A). Con from, saltando desde ahi. */
   void steer() {
      code.enter(0xB4AF);
      geometry.copyA(0xB4AF, this);
      steerFromA();
   }

   void steer(int from) {
      code.jump(from, 0xB4AF);
      steer();
   }

   /** $B4B2: POSITION_A ya es su posicion. */
   void steerFromA() {
      code.enter(0xB4B2);
      int heading = direction();
      geometry.workDirection(heading);
      geometry.measureDirection(0xB4B8);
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
      geometry.measureDistance(0xB4C2);
      if (code.branch(0xB4C9, geometry.distanceHigh() != 0)) {
         turnToTarget(0xB4E1);
         return;
      }
      int row = speed() >> 4;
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
      if (code.branch(0xB4F4, ball.isHeldBy(0xB4F0, game.ai.inTurn(0xB4EC)))) {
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
      int stopAt = role.isMarker() ? 0xB506 : !role.takesRestart() ? 0xB50B : role.equals(Role.PLACE_BALL) ? 0xB50F : role.equals(Role.FREE_KICK) ? 0xB513 : 0;
      if (code.branch(0xB515, stopAt == 0 && role.before(Role.FREE_KICK))) {
         turnToTarget(0xB51E);
         return;
      }
      if (stopAt == 0) {
         if (game.restart.stepAtLeast(2)) {
            turnToTarget(0xB51E);
            return;
         }
         stopAt = 0xB51C;
      }
      code.jump(stopAt, 0xB521);
      arrived();
   }

   /** $D61F (CALL en call): es del equipo de FIRST_TEAM_SIDE. */
   boolean inFirstTeam(int call) {
      code.at(call);
      return code.call(0xD61F, () -> {
         boolean first = game.match.firstTeam().sameTeam(identity(0xD622));
         code.exit(first ? 0xD628 : 0xD62A);
         return first;
      });
   }

   /** Apunta al arco que ataca, con 10 mas de fuerza. */
   void aimAtGoal(int at) {
      geometry.attackedGoalAsB(at, this);
      aimHarder(at + 6, aimKick(at + 3));
   }

   /** CALL $CFB3 en call y su LD (COMPUTER_KICK_POWER),A: 10 mas de potencia, tope 28. */
   void aimHarder(int call, int power) {
      code.at(call);
      int harder = code.call(0xCFB3, () -> {
         int more = power + 10 & 0xFF;
         code.exit(more < 29 ? 0xCFB7 : 0xCFBA);
         return Math.min(more, 28);
      });
      game.cells.set(Emlyn.COMPUTER_KICK_POWER, harder);
   }

   int aimKick(int call) {
      code.at(call);
      return code.call(0xCB08, this::aimKick);
   }

   /** CALL $CB05 en call: aimKick a donde va a estar target en steps pasos. */
   int aimKick(int call, Player target, int steps) {
      code.at(call);
      return code.call(0xCB05, () -> {
         geometry.lead(0xCB05, target, steps);
         return aimKick();
      });
   }

   /** $CB08: COMPUTER_KICK_DIRECTION = la direccion fina a POSITION_B y COMPUTER_KICK_POWER (que devuelve) la justa para que la pelota llegue, descontada su velocidad. */
   private int aimKick() {
      code.enter(0xCB08);
      int aim = geometry.fineDirection(0xCB08);
      game.ai.aimKick(aim);
      geometry.measureDistance(0xCB0E);
      int spare = (ballSpeedFor() - speed() & 0xFF) - 0x30, power = 1;
      if (!code.branch(0xCB3C, spare < 0)) {
         power = spare >> 2;
         if (!code.branch(0xCB44, power < 29))
            power = 28;
      }
      game.cells.set(Emlyn.COMPUTER_KICK_POWER, power);
      code.exit(0xCB4F);
      return power;
   }

   /** La velocidad de pelota para la distancia medida: 0xC0 desde 171, 0x70 a menos de 51, y en el medio los pares (velocidad, desde) de KICK_POWER_BY_DISTANCE. */
   private int ballSpeedFor() {
      if (code.branch(0xCB15, geometry.distanceHigh() != 0))
         return 0xC0;
      int distance = geometry.distanceLow();
      if (code.branch(0xCB1C, distance >= 171))
         return 0xC0;
      if (code.branch(0xCB20, distance < 51))
         return 0x70;
      int row = Emlyn.KICK_POWER_BY_DISTANCE + 6;
      code.at(0xCB28);
      while (!code.branch(0xCB2A, distance >= game.mem(row + 1))) {
         row -= 2;
         code.jump(0xCB2C, 0xCB27);
         code.at(0xCB28);
      }
      code.at(0xCB2E);
      return game.mem(row);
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
            int low = geometry.distanceLow();
            if (!code.branch(0xB535, (low | geometry.distanceHigh()) != 0)) {
               if (!code.branch(0xB53C, speed() >= 0x30)) {
                  speed(0);
               }
            }
         }
      }
      if (speed() >= 0x10) {
         Joystick back = Joystick.toward(game, 0xB54E, direction() ^ HALF_TURN);
         code.jump(0xB551, 0xB59F);
         stick(back.code());
         return;
      }
      speed(0);
      int facing = facing(game.match.state(0xB557));
      geometry.direction(facing);
      if (facing != direction()) {
         turnToTarget(0xB591);
         return;
      }
      if (!code.branch(0xB59A, speed() >= 0x20)) {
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
         geometry.copyB(0xB579, game.ball);
         int facing = geometry.measureDirection(0xB57C);
         code.jump(0xB57F, 0xB58B);
         return facing;
      }
      if (!code.branch(0xB566, aiming))
         code.branch(0xB56A, !throwIn);
      int facing = geometry.direction();
      code.jump(0xB573, 0xB58B);
      return facing;
   }

   /** $B59F: el joystick queda en bits y termina. */
   private void stick(int bits) {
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
         gradual = game.keeper.onGuard();
         code.jump(gradual ? 0xB5B1 : 0xB5AF, gradual ? 0xB5D1 : 0xB601);
      } else {
         code.jump(0xB5A9, 0xB5B3);
         gradual = gradualChaser(role);
      }
      int heading = gradual ? gradualHeading() : -1;
      if (heading < 0) {
         heading = geometry.direction();
      }
      set(Emlyn.ENTITY_JOYSTICK, Joystick.toward(game, 0xB604, heading));
      if (identity(0xB60A).isKeeper()) {
         code.jump(0xB5A2, 0xB42A);
         return;
      }
      if (!game.camera.hides(0xB612, this)) {
         code.jump(0xB62E, 0xB42A);
         return;
      }
      int target = geometry.direction();
      direction(target);
      if (!code.branch(0xB621, geometry.distanceHigh() != 0)) {
         if (geometry.distanceLow() < 8) {
            code.jump(0xB62E, 0xB42A);
            return;
         }
      }
      speed(0x70);
      code.jump(0xB62E, 0xB42A);
   }

   /** $B5B3: el perseguidor gira de a poco en modo 1 o 3, en el equipo del primer jugador o con nivel 7 o mas. */
   private boolean gradualChaser(Role role) {
      if (code.branch(0xB5B4, !role.equals(Role.CHASER)))
         return false;
      Match.Mode mode = game.match.mode();
      if (mode.isDemo() || mode.isHeadToHead()) {
         code.jump(mode.isDemo() ? 0xB5BB : 0xB5BF, 0xB5D1);
         return true;
      }
      code.at(0xB5C1);
      Identity first = game.match.firstTeam();
      if (code.branch(0xB5C8, first.sameTeam(identity(0xB5C4))))
         return true;
      if (code.branch(0xB5CF, game.cells.get(Emlyn.OPTION_SKILL_LEVEL) < 7))
         return false;
      return true;
   }

   /** $B5D1: con el destino a menos de 0x20 del rumbo (WORK_DIRECTION) va derecho (-1); si no, un paso de 0x10 hacia el lado del destino; a 0x40 justo, el lado lo decide el bit 0 de R. */
   private int gradualHeading() {
      int work = game.cells.get(Emlyn.WORK_DIRECTION);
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
      int heading = game.cells.get(Emlyn.WORK_DIRECTION) + (left ? 0x10 : 0xF0) & 0x70;
      code.jump(0xB5FF, 0xB604);
      return heading;
   }

   /** $C7B4: POSITION_B = su propia posicion, y conduce. */
   void standStill(int at) {
      code.enter(at);
      targetSelf(at);
      steer(at + 7);
   }

   /** $B47B: al tunel, en X 0x132: baja derecho si esta en frente (X 0x12C a 0x13A); si no, primero a Y 0x41. */
   void walkOff() {
      geometry.bX(0x132);
      geometry.copyA(0xB481, this);
      int away = geometry.aX() - 0x12C;
      boolean far = code.branch(0xB48D, away < 0) || code.branch(0xB494, away >= 0x0F);
      geometry.bY(far ? 0x41 : 0x14);
      steerFromA(0xB49F);
   }

   /** PUSH IY; POP IX; CALL $B2FE desde at: POSITION_B = la entidad en IY, con IX igual que en el original. */
   boolean stoppedAtTarget(int call) {
      code.at(call);
      return code.call(0xD3EC, this::stoppedAtTarget);
   }

   /** $D3EC: parado (velocidad menor que 0x10) justo en POSITION_B. */
   boolean stoppedAtTarget() {
      geometry.copyA(0xD3EC, this);
      if (speed() >= 0x10) {
         code.exit(0xD3F4);
         return false;
      }
      geometry.measureDeltas(0xD3F5);
      if (geometry.deltaX() != 0) {
         code.exit(0xD3FD);
         return false;
      }
      boolean there = geometry.deltaY() == 0;
      code.exit(0xD402);
      return there;
   }

   /** $C90A: ENTITY_FROZEN = 0 (el humano recupera el mando que la IA le saco para apartarlo) y conduce. */
   void unfreeze() {
      code.enter(0xC90A);
      set(Emlyn.ENTITY_FROZEN, 0);
      steerFromA(0xC90E);
   }

   /** $D178: el que hizo el gol. Corre hasta pasar el borde del area (paso 0 de la reanudacion); de ahi hacia abajo, donde salta de cara a la tribuna (paso 1); al terminar, la pausa del gol (0xFF). */
   void celebrate() {
      code.jump(0xB478, 0xD178);
      Identity scorer = identity(0xD178);
      scorer.store(game, Emlyn.SCRATCH_ENTITY);
      scorer.store(game, Emlyn.SOUND_TRIGGERS + 2);
      int step = game.restart.step();
      if (!code.branch(0xD185, step < 0x80)) {
         if (!code.branch(0xD18C, actionTimer() != 0)) {
            game.cells.set(Emlyn.ROSTER_FROZEN, 0);
            game.match.state(0xD193, Match.State.GOAL_PAUSE);
         }
      } else if (code.branch(0xD199, step == 0)) {
         if (!code.branch(0xD1E3, actionTimer() != 0)) {
            if (code.branch(0xD1E8, !fireHeld(0xD1E5).isIdle()))
               releaseJoystick();
            else if (stillRuns()) {
               geometry.attackedGoalAsB(0xD21F, this);
               steerFromA(0xD222);
               return;
            } else {
               actionTimer(40);
               game.restart.nextStep(0xD21B);
               code.jump(0xD21C, 0xB42A);
               return;
            }
         }
      } else if (!code.branch(0xD1A0, y() < 0xA6)) {
         game.restart.step(0);
         releaseJoystick();
      } else {
         boolean left = !code.branch(0xD1AD, !game.match.team(0xD1A6, Emlyn.SCRATCH_ENTITY).isLeft());
         if (!code.branch(0xD1B6, actionTimer() == 0))
            set(Emlyn.ENTITY_JOYSTICK, left ? 9 : 5);
         else {
            geometry.workDirection(left ? 0x10 : 0x70);
            if (code.branch(0xD1C6, speed() >= 7)) {
               arrived();
               return;
            }
            code.at(0xD1C9);
            code.call(game.match::startTimer);
            actionTimer(20);
            action(Action.CELEBRATE);
            game.restart.step(0xFF);
            releaseJoystick();
         }
      }
      code.jump(0xD196, 0xB42A);
   }

   /** $D1EA: todavia no llego al costado del arco (X 0x3E o 0x226) o esta muy arriba. */
   private boolean stillRuns() {
      boolean left = game.match.team(0xD1ED, Emlyn.SCRATCH_ENTITY).isLeft();
      code.push(0xD1F1);
      geometry.bX(code.branch(0xD1F2, left) ? 0x3E : 0x226);
      geometry.copyA(0xD1FA, this);
      boolean beyond = code.branch(0xD203, geometry.reachesB(0xD200, geometry.aX()));
      code.pop(beyond ? 0xD20A : 0xD205);
      return (beyond ? code.branch(0xD20B, left) : code.branch(0xD206, !left)) || code.branch(0xD212, geometry.aY() < 0x58);
   }

   /** $B7DC: parado y sin ordenes, adentro de la cancha. */
   boolean settled() {
      return !code.branch(0xB7E1, speed() >= 0x10) && !code.branch(0xB7E8, y() < 0x41) && !code.branch(0xB7EE, !joystick(0xB7EA).isIdle());
   }

   /** $B94E: fuera de la cancha y sin rol, para volver a entrar. */
   void vanish() {
      action(Action.RUN);
      y(0);
      xLow(0);
      xHigh(0);
      role(0xB95A, Role.FREE);
   }

   void fall() {
      action(Action.FOULED);
      actionTimer(20);
   }

   /** ENTITY_FROZEN = 0, con HL: el humano recupera el mando. */
   void thaw() {
      game.cells.store(base + Emlyn.ENTITY_FROZEN, 0);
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
         set(Emlyn.ENTITY_FROZEN, 0x80);
         code.at(0xC94B);
         return null;
      });
   }
}
