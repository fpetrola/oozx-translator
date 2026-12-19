package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * La conduccion ($B4AF-$B62E): lleva a la entidad de la computadora en IY hacia POSITION_B poniendo su joystick. Es el ultimo paso de casi todos los roles
 * (perseguidor, apoyos, marca, formacion, reanudaciones), que dejan el destino y saltan a una de sus entradas. Todas sus salidas terminan el turno ($B42A).
 */
class Driver extends Entity {
   private final Geometry geometry;

   Driver(Emlyn game) {
      super(game, game.IY());
      geometry = game.geometry;
   }

   /** Entradas: $B4AF (POSITION_A = la entidad), $B4B2 (mide la direccion al destino), $B4BB (ya medida), $B521 (llego). */
   void drive(int entry) {
      code.enter(entry);
      if (entry == 0xB521) {
         arrived();
         return;
      }
      if (entry == 0xB4AF) {
         code.at(0xB4AF);
         geometry.copyA();
      }
      if (entry != 0xB4BB) {
         code.at(0xB4B2);
         int heading = direction();
         code.at(0xB4B5);
         geometry.workDirection(heading);
         code.at(0xB4B8);
         geometry.measureDirection();
      }
      code.at(0xB4BB);
      if (state() == 7) {
         code.jump(0xB4C0, 0xB4E4);
         onArrival();
         return;
      }
      code.at(0xB4C2);
      geometry.measureDistance();
      code.at(0xB4C5);
      if (geometry.distanceHigh() != 0) {
         code.jump(0xB4C9, 0xB4E1);
         turn(0xB4E1);
         return;
      }
      code.at(0xB4CB);
      int row = speed() >> 4;
      code.at(0xB4D5);
      int distance = geometry.distanceLow();
      code.at(0xB4DE);
      if (distance < game.mem(Emlyn.STOPPING_DISTANCE_BY_SPEED + row)) {
         code.jump(0xB4DF, 0xB4E4);
         onArrival();
      } else
         turn(0xB4E1);
   }

   /** $B4E4: en juego, o si la tiene el de turno, llego. En una reanudacion sigue girando hacia el destino el perseguidor del saque del medio, los estados 5, 6, 7, 9 y 10, y los de 12 en adelante con BALL_PLACED 2 o mas. */
   private void onArrival() {
      code.at(0xB4E4);
      int match = game.match.state();
      if (match < 0x80) {
         code.jump(0xB4E8, 0xB521);
         arrived();
         return;
      }
      code.at(0xB4EC);
      int inTurn = game.match.entityInTurn();
      code.at(0xB4F0);
      if (game.mem(Emlyn.BALL_OWNER) == inTurn) {
         code.jump(0xB4F4, 0xB521);
         arrived();
         return;
      }
      if ((match & 0x0F) != 0)
         code.jump(0xB4F9, 0xB502);
      else {
         code.at(0xB4FB);
         if (state() == 1) {
            code.jump(0xB500, 0xB51E);
            turn(0xB51E);
            return;
         }
      }
      code.at(0xB502);
      int state = state();
      int stopAt = state >= 0x80 ? 0xB506 : state < 5 ? 0xB50B : state == 8 ? 0xB50F : state == 0x0B ? 0xB513 : 0;
      if (stopAt == 0 && state < 0x0B) {
         code.jump(0xB515, 0xB51E);
         turn(0xB51E);
         return;
      }
      if (stopAt == 0) {
         code.at(0xB517);
         if (game.mem(Emlyn.BALL_PLACED) >= 2) {
            turn(0xB51E);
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
   private void arrived() {
      code.at(0xB521);
      int restart = game.match.state() & 0x0F;
      if (restart == 0)
         code.jump(0xB526, 0xB542);
      else {
         code.at(0xB528);
         if (restart != state())
            code.jump(0xB52B, 0xB542);
         else {
            code.at(0xB52D);
            int low = geometry.distanceLow();
            code.at(0xB531);
            if ((low | geometry.distanceHigh()) != 0)
               code.jump(0xB535, 0xB542);
            else {
               code.at(0xB537);
               if (speed() >= 0x30)
                  code.jump(0xB53C, 0xB542);
               else {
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
         game.A(heading ^ 0x40);
         code.call(game::directionToJoystickBits);
         code.jump(0xB551, 0xB59F);
         stick(game.A());
         return;
      }
      code.jump(0xB547, 0xB553);
      code.at(0xB553);
      speed(0);
      code.at(0xB557);
      int match = game.match.state();
      int facing = facing(match);
      code.at(0xB58B);
      geometry.direction(facing);
      code.at(0xB58E);
      if (facing != direction()) {
         turn(0xB591);
         return;
      }
      code.at(0xB593);
      if (speed() >= 0x20)
         code.jump(0xB59A, 0xB59F);
      else {
         code.at(0xB59C);
         speed(0);
      }
      stick(0);
   }

   private int facing(int match) {
      if (match == 0 || match == 2) {
         code.jump(match == 0 ? 0xB55B : 0xB55F, 0xB581);
         code.at(0xB581);
         boolean leftward = identity() >= 0x80;
         if (!leftward)
            code.jump(0xB587, 0xB58B);
         return leftward ? 0x60 : 0x20;
      }
      code.at(0xB561);
      int state = state();
      if (state != 7 && state < 0x0A && state != 5) {
         code.jump(0xB56E, 0xB575);
         code.at(0xB575);
         game.ball.asIX();
         code.at(0xB579);
         geometry.copyB();
         code.at(0xB57C);
         int facing = geometry.measureDirection();
         code.jump(0xB57F, 0xB58B);
         return facing;
      }
      if (state != 5)
         code.jump(state == 7 ? 0xB566 : 0xB56A, 0xB570);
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
   private void turn(int from) {
      code.jump(from, 0xB5A5);
      code.at(0xB5A5);
      int state = state();
      boolean gradual;
      if (state == 0) {
         code.at(0xB5AB);
         gradual = game.mem(Emlyn.KEEPER_STANCE) != 0;
         code.jump(gradual ? 0xB5B1 : 0xB5AF, gradual ? 0xB5D1 : 0xB601);
      } else {
         code.jump(0xB5A9, 0xB5B3);
         gradual = gradualChaser(state);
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
      code.at(0xB60A);
      if ((identity() & 0x7F) == 0) {
         code.jump(0xB60F, 0xB5A2);
         code.jump(0xB5A2, 0xB42A);
         return;
      }
      code.at(0xB612);
      code.call(game::testEntityOutsideCamera);
      if (!game.flag(1, false)) {
         code.jump(0xB615, 0xB62E);
         code.jump(0xB62E, 0xB42A);
         return;
      }
      code.at(0xB617);
      int target = geometry.direction();
      code.at(0xB61A);
      direction(target);
      code.at(0xB61D);
      if (geometry.distanceHigh() != 0)
         code.jump(0xB621, 0xB62A);
      else {
         code.at(0xB623);
         if (geometry.distanceLow() < 8) {
            code.jump(0xB628, 0xB62E);
            code.jump(0xB62E, 0xB42A);
            return;
         }
      }
      code.at(0xB62A);
      speed(0x70);
      code.jump(0xB62E, 0xB42A);
   }

   /** $B5B3: el perseguidor gira de a poco en modo 1 o 3, en el equipo del primer jugador o con nivel 7 o mas. */
   private boolean gradualChaser(int state) {
      if (state != 1) {
         code.jump(0xB5B4, 0xB601);
         return false;
      }
      code.at(0xB5B6);
      int mode = game.mem(Emlyn.OPTION_GAME_MODE);
      if (mode == 3 || mode == 1) {
         code.jump(mode == 3 ? 0xB5BB : 0xB5BF, 0xB5D1);
         return true;
      }
      code.at(0xB5C1);
      int first = game.mem(Emlyn.FIRST_TEAM_SIDE);
      code.at(0xB5C4);
      if (((first ^ identity()) & 0x80) == 0) {
         code.jump(0xB5C8, 0xB5D1);
         return true;
      }
      code.at(0xB5CA);
      if (game.mem(Emlyn.OPTION_SKILL_LEVEL) < 7) {
         code.jump(0xB5CF, 0xB601);
         return false;
      }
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
      if (borrow)
         diff = -diff & 0xFF;
      else
         code.jump(0xB5D9, 0xB5DD);
      if (diff < 0x20) {
         code.jump(0xB5E1, 0xB601);
         return -1;
      }
      boolean left;
      if (diff == 0x40) {
         code.at(0xB5E7);
         left = (game.R() & 1) == 0;
         code.jump(left ? 0xB5EC : 0xB5EA, left ? 0xB5F3 : 0xB5F7);
      } else {
         code.jump(0xB5E5, 0xB5EE);
         left = diff < 0x40 != borrow;
         if (!left)
            code.jump(0xB5F1, 0xB5F7);
      }
      if (left)
         code.jump(0xB5F5, 0xB5F9);
      code.at(0xB5F9);
      int heading = game.mem(Emlyn.WORK_DIRECTION) + (left ? 0x10 : 0xF0) & 0x70;
      code.jump(0xB5FF, 0xB604);
      return heading;
   }
}
