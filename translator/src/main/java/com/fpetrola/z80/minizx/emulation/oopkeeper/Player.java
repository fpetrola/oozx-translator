package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * Un jugador en pantalla (entidades 0 a 6) en la mitad de fisica de la interrupcion ($9E59-$A157): el joystick decide giro y velocidad,
 * despues se mueve, queda dentro de la cancha y sigue su salto. Cada code.at(direccion) cobra el codigo original hasta esa instruccion; lo que sigue es su efecto.
 */
class Player extends Entity {
   private final Ball ball;

   Player(Emlyn game, int base) {
      super(game, base);
      ball = game.ball;
   }

   private int fireHeld() {
      return get(Emlyn.ENTITY_FIRE_HELD);
   }

   private int quickTurn() {
      return get(Emlyn.ENTITY_QUICK_TURN);
   }

   private void quickTurn(int value) {
      set(Emlyn.ENTITY_QUICK_TURN, value);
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
      code.at(0x9E59);
      int control = control();
      if ((control & 0x80) == 0) {
         code.jump(0x9E5D, 0x9E78);
         return;
      }
      if ((control & 0x40) != 0) {
         code.jump(0x9E63, 0x9E78);
         return;
      }
      code.at(0x9E66);
      if (frozen()) {
         code.jump(0x9E6A, 0x9E78);
         return;
      }
      code.at(0x9E74);
      int controls = game.mem(Emlyn.PLAYER1_CONTROLS + (control & 0x7F));
      code.at(0x9E75);
      set(Emlyn.ENTITY_JOYSTICK, controls);
   }

   /** $9E78: soltar el disparo retenido sin la pelota deja una orden con la direccion pedida, si no habia otra. */
   private void keepOrder() {
      code.at(0x9E78);
      if (fireHeld() < 0x10) {
         code.jump(0x9E7D, 0x9E97);
         return;
      }
      code.at(0x9E7F);
      if (ball.owner() == index()) {
         code.jump(0x9E83, 0x9E97);
         return;
      }
      code.at(0x9E85);
      if ((get(Emlyn.ENTITY_ORDER) & 0x80) != 0) {
         code.jump(0x9E89, 0x9E97);
         return;
      }
      code.at(0x9E8B);
      int joystick = joystick();
      if (joystick >= 0x10) {
         code.jump(0x9E90, 0x9E97);
         return;
      }
      code.at(0x9E94);
      set(Emlyn.ENTITY_ORDER, joystick | 0x80);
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
      code.at(0x9ECA);
      if (fireHeld() == 0) {
         code.jump(0x9ECE, 0x9F00);
         steerWithoutFire();
      } else
         keepFireHeld();
   }

   /** $9ECA: con el disparo retenido no gira; lo suelta si el joystick se suelta, cambia de direccion o apunta al rumbo. */
   private void keepFireHeld() {
      code.at(0x9ED0);
      int joystick = joystick();
      if (joystick == 0) {
         code.jump(0x9ED4, 0x9EDC);
         holdFire(0);
         return;
      }
      if (joystick >= 0x10) {
         code.jump(0x9EDA, 0x9EDE);
         holdFire(joystick);
         return;
      }
      code.jump(0x9ED8, 0x9EE4);
      code.at(0x9EE4);
      int held = fireHeld() & 0x0F;
      code.at(0x9EE9);
      if (held != joystick()) {
         code.jump(0x9EEC, 0x9EDC);
         holdFire(0);
         return;
      }
      code.at(0x9EEE);
      joystick = joystick();
      code.at(0x9EF7);
      int wanted = joystickDirection(joystick);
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
      code.at(0x9F00);
      int joystick = joystick();
      if (joystick >= 0x10) {
         code.jump(0x9F05, 0x9EDE);
         holdFire(joystick);
         return;
      }
      code.at(0x9F07);
      int quickTurn = quickTurn();
      if ((quickTurn & 0x80) != 0) {
         endQuickTurn(quickTurn & 0x0F);
         return;
      }
      code.jump(0x9F0B, 0x9F36);
      if (quickTurn == 0)
         code.jump(0x9F36, 0x9F58);
      else {
         code.at(0x9F3B);
         if (joystick() == 0) {
            startQuickTurn(quickTurn & 0x70);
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
            code.at(0x9F26);
            int heading = quickTurn() & 0x70;
            code.at(0x9F2B);
            direction(heading);
         }
      }
      code.at(0x9F30);
      quickTurn(0);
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
      code.at(0x9F51);
      quickTurn(frame | 0x80);
      code.jump(0x9F55, 0xA012);
      turn(toward);
   }

   /** $9F58: sin joystick sigue corriendo a 16 o mas y si no frena; con joystick el angulo al rumbo decide: 0 acelera, 45 gira un paso, 90 paso al costado, 135 y 180 frenan y parado gira. */
   private void steerWithJoystick() {
      code.at(0x9F58);
      int joystick = joystick();
      if (joystick == 0) {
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
      int wanted = joystickDirection(joystick);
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
      code.at(0x9FD7);
      int taps = (quickTurn() & 0x0F) + 1;
      if (taps >= 3) {
         code.jump(0x9FDF, 0x9FF1);
         turnAfterCooldown();
         return;
      }
      code.at(0x9FE1);
      int joystick = joystick();
      code.at(0x9FEA);
      taps |= joystickDirection(joystick);
      code.at(0x9FEB);
      quickTurn(taps);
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
      code.at(0xA004);
      quickTurn(0);
      code.at(0xA008);
      int joystick = joystick();
      code.at(0xA011);
      turn(joystickDirection(joystick));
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
      code.at(0xA0FB);
      int state = state();
      if ((state & 0x80) != 0)
         code.jump(0xA0FF, 0xA106);
      else if (state >= 5) {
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
}
