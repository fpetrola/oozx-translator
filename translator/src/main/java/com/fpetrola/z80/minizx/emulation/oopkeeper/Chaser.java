package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * El perseguidor de la computadora (ENTITY_STATE 1, $CCC1): sin la pelota la intercepta ($CE1B), con ella decide ($CF39): despejar, rematar, pasar, empujarla o gambetear.
 * Cada metodo devuelve por donde sigue el original: $B42A termina el turno, $B4AF, $B4B2, $B4BB y $B521 conducen.
 */
class Chaser extends Entity {
   private static final int BALL_HEIGHT_CLASS = 0x9277;
   private final Geometry geometry;

   Chaser(Emlyn game) {
      super(game, game.IY());
      geometry = game.geometry;
   }

   /** $CCC1: con practica, el rival del primer equipo se queda parado; con la pelota decide; en juego abierto la busca; si no, se ubica para la reanudacion. */
   int play() {
      code.enter(0xCCC1);
      code.at(0xCCC1);
      if (game.mem(Emlyn.OPTION_PRACTISE) == 0)
         code.jump(0xCCC5, 0xCCCD);
      else {
         code.at(0xCCC7);
         code.call(game::teamIndexFromFirstTeam);
         if (game.flag(64, true)) {
            code.jump(0xCCCA, 0xC7B4);
            return game.ai.standStill();
         }
      }
      code.at(0xCCCD);
      int owner = game.mem(Emlyn.BALL_OWNER);
      code.at(0xCCD1);
      if (owner == game.match.entityInTurn()) {
         code.jump(0xCCD5, 0xCF39);
         return carry();
      }
      Match.State state = game.match.state(0xCCD8);
      if (!state.contested()) {
         code.jump(0xCCDC, 0xCE1B);
         return chase();
      }
      if (state.taker().equals(Role.FREE)) {
         code.jump(0xCCE1, 0xCE1B);
         return chase();
      }
      return restart(state.taker());
   }

   /**
    * $CCE4: en una reanudacion de tipo type (MATCH_STATE & 0x0F). Saque de arco (8 a 0x0A): un humano sale del area; penal (0x0C): del area y la medialuna. Si
    * saca el rival: en corner, tiro libre (6, 7) y lateral (0x0B) se aleja de la pelota (keepDistance) y marca al lider. Si saca su equipo: corner y tiro libre se
    * ubica junto al arco rival (CORNER_SLOT_OFFSETS); el resto se ofrece en un puesto libre alrededor de la salida.
    */
   private int restart(Role type) {
      code.at(0xCCE5);
      geometry.copyA();
      if (!type.before(Role.PLACE_BALL) && type.before(Role.FREE_KICK)) {
         code.jump(0xCCEF, 0xC911);
         return game.restart.leaveArea();
      }
      if (type.before(Role.PLACE_BALL))
         code.jump(0xCCEB, 0xCCF2);
      if (type.equals(Role.PENALTY)) {
         code.at(0xCCF6);
         code.call(game::testInsideAreaOrArc);
         code.jump(0xCCF9, 0xC914);
         return game.restart.stepOut();
      }
      code.jump(0xCCF4, 0xCCFC);
      code.at(0xCCFC);
      int touch = game.mem(Emlyn.LAST_TOUCH_IDENTITY);
      code.at(0xCCFF);
      if (((touch ^ identity()) & 0x80) == 0) {
         code.jump(0xCD02, 0xCD1B);
         return offer(type);
      }
      boolean away = type.isCorner() || type.equals(Role.FREE_KICK);
      if (type.before(Role.CORNER))
         code.jump(0xCD08, 0xCD15);
      else if (type.before(Role.PLACE_BALL))
         code.jump(0xCD0C, 0xCD12);
      else if (!away)
         code.jump(0xCD10, 0xCD15);
      if (away) {
         code.at(0xCD12);
         int exit = game.restart.keepDistance(0xCD15);
         if (exit != 0)
            return exit;
      }
      code.at(0xCD15);
      int leader = game.mem(Emlyn.POSSESSION_LEADER);
      code.jump(0xCD18, 0xC794);
      return game.ai.mark(leader);
   }

   /** $CD1B: su equipo saca. */
   private int offer(Role type) {
      if (type.isCorner()) {
         code.jump(0xCD22, 0xCDA0);
         return nearAttackedGoal();
      }
      if (!type.before(Role.FREE_KICK))
         code.jump(0xCD1E, 0xCD24);
      code.at(0xCD24);
      code.call(game::classifyCameraZone);
      code.at(0xCD27);
      int zone = game.mem(Emlyn.CAMERA_ZONE);
      boolean throwIn = zone != 0 && zone != 4;
      if (throwIn)
         code.jump(0xCD2F, 0xCD49);
      else {
         if (zone == 0)
            code.jump(0xCD2B, 0xCD31);
         freeSlotInEndZone();
      }
      while (true) {
         if (throwIn)
            slotForThrowIn();
         int offset = slotOffset(Emlyn.RECEIVER_SLOT_OFFSETS);
         code.at(0xCD72);
         int ballY = game.mem(Emlyn.BALL_OUT_Y);
         code.at(0xCD77);
         int dy = game.mem(offset);
         if (ballY < 0x80)
            code.jump(0xCD78, 0xCD7D);
         else
            dy = -dy;
         code.at(0xCD7E);
         geometry.bY(dy + ballY & 0xFF);
         code.at(0xCD82);
         int dx = (byte) game.mem(offset + 1);
         if (dx >= 0)
            code.jump(0xCD85, 0xCD88);
         code.at(0xCD88);
         int x = game.mem16(Emlyn.BALL_OUT_X, 0);
         code.at(0xCD8C);
         geometry.bX(x + dx & 0xFFFF);
         code.at(0xCD8F);
         code.call(game::testStoppedAtPositionB);
         if (game.flag(64, true))
            return code.jump(0xCD92, 0xB4B2);
         code.at(0xCD95);
         code.call(game::testReceiverSpotMarked);
         if (game.flag(64, false))
            return code.jump(0xCD98, 0xB521);
         code.at(0xCD9B);
         code.call(game::pickRandomReceiverSlot);
         code.jump(0xCD9E, 0xCD49);
         throwIn = true;
      }
   }

   /** $CD31: en una punta de la cancha, sortea RECEIVER_SLOT hasta uno de los puestos del lado de adentro (menos de 2 con el extremo derecho a la vista, 6 o mas si no). Deja el cursor en $CD67, con el puesto leido. */
   private void freeSlotInEndZone() {
      while (true) {
         code.at(0xCD31);
         boolean right = game.match.rightEndInView();
         code.at(0xCD35);
         int slot = game.mem(Emlyn.RECEIVER_SLOT);
         if (right) {
            code.jump(0xCD38, 0xCD40);
            if (slot < 2) {
               code.jump(0xCD42, 0xCD67);
               break;
            }
         } else if (slot >= 6) {
            code.jump(0xCD3C, 0xCD67);
            break;
         } else
            code.jump(0xCD3E, 0xCD44);
         code.at(0xCD44);
         code.call(game::pickRandomReceiverSlot);
         code.jump(0xCD47, 0xCD31);
      }
      code.at(0xCD67);
   }

   /** $CD49: en el lateral (0xCB) sortea RECEIVER_SLOT hasta uno de su lado (4 o mas para el equipo sin el bit 7, menos de 4 para el otro). Deja el cursor en $CD67, con el puesto leido. */
   private void slotForThrowIn() {
      while (true) {
         if (!game.match.state(0xCD49).equals(Match.State.FREE_KICK)) {
            code.jump(0xCD4E, 0xCD67);
            break;
         }
         code.at(0xCD50);
         boolean high = game.mem(Emlyn.RECEIVER_SLOT) >= 4;
         code.at(0xCD55);
         game.push(0);
         code.at(0xCD56);
         boolean bit7 = identity() >= 0x80;
         if (bit7)
            code.jump(0xCD5A, 0xCD64);
         code.at(bit7 ? 0xCD64 : 0xCD5C);
         game.pop();
         if (bit7 != high) {
            if (bit7)
               code.at(0xCD65);
            else
               code.jump(0xCD5D, 0xCD67);
            break;
         }
         if (bit7)
            code.jump(0xCD65, 0xCD5F);
         code.at(0xCD5F);
         code.call(game::pickRandomReceiverSlot);
         code.jump(0xCD62, 0xCD49);
      }
      code.at(0xCD67);
   }

   /** $CDA0: POSITION_B = el arco rival + CORNER_SLOT_OFFSETS[RECEIVER_SLOT] (la X espejada, CPL, si el arco esta a la derecha), y conduce. */
   private int nearAttackedGoal() {
      code.at(0xCDA0);
      geometry.attackedGoalAsB();
      code.at(0xCDA3);
      int offset = slotOffset(Emlyn.CORNER_SLOT_OFFSETS);
      code.at(0xCDAE);
      int y = geometry.bY();
      code.at(0xCDB1);
      y = y + game.mem(offset) & 0xFF;
      code.at(0xCDB2);
      geometry.bY(y);
      code.at(0xCDB6);
      boolean right = game.mem(Emlyn.POSITION_B + 1) != 0;
      code.at(0xCDBA);
      int dx = game.mem(offset + 1);
      if (right)
         dx = ~dx;
      else
         code.jump(0xCDBB, 0xCDBF);
      code.at(0xCDC0);
      int x = geometry.bX();
      code.at(0xCDC4);
      geometry.bX(x + dx & 0xFFFF);
      return code.jump(0xCDC7, 0xB4AF);
   }

   /** table + RECEIVER_SLOT * 2 (RLCA), con el puesto leido en la instruccion en curso. */
   private int slotOffset(int table) {
      int slot = game.mem(Emlyn.RECEIVER_SLOT);
      return table + ((slot << 1 | slot >> 7) & 0xFF);
   }

   /** $CE1B: con el patear en curso o el disparo apretado mantiene el rumbo; si no, intercepta. */
   private int chase() {
      code.at(0xCE1B);
      if (actionTimer() != 0) {
         code.jump(0xCE1F, 0xCE28);
         return holdHeading();
      }
      if (!joystick(0xCE21).isFire()) {
         code.jump(0xCE26, 0xCE34);
         return intercept();
      }
      return holdHeading();
   }

   /** $CE28: el joystick apunta en ENTITY_DIRECTION. */
   private int holdHeading() {
      code.at(0xCE28);
      int direction = direction();
      code.at(0xCE2B);
      game.A(direction);
      code.call(game::directionToJoystickBits);
      code.at(0xCE2E);
      set(Emlyn.ENTITY_JOYSTICK, game.A());
      return code.jump(0xCE31, 0xB42A);
   }

   /**
    * $CE34: corre al punto donde va a estar la pelota (POSITION_B adelantada segun la distancia y la velocidad de la pelota). Ya mirando hacia ahi y cerca, la disputa:
    * barrida si la pelota viene baja y no de frente, volea si viene a media altura y por el costado que corresponde, salto si viene alta hacia el.
    */
   private int intercept() {
      code.at(0xCE34);
      int heading = direction();
      code.at(0xCE37);
      geometry.workDirection(heading);
      code.at(0xCE3A);
      geometry.copyA();
      code.at(0xCE3D);
      int toBall = geometry.measureDirection();
      code.at(0xCE40);
      game.wMem(Emlyn.DIRECTION_TO_BALL_OPERAND, toBall);
      code.at(0xCE43);
      geometry.measureDistance();
      code.at(0xCE48);
      int lead = geometry.distanceHigh();
      if (lead != 0)
         code.jump(0xCE4C, 0xCE74);
      else {
         code.at(0xCE4E);
         int distance = geometry.distanceLow();
         lead = distance + (distance >> 1);
         if (lead > 0xFF) {
            lead &= 0xFF;
            code.jump(0xCE55, 0xCE74);
         } else
            lead = leadBySpeed(lead >> 3);
      }
      code.at(0xCE74);
      game.ball.asIX();
      code.at(0xCE78);
      game.A(lead);
      code.call(game::projectPositionBAlongHeading);
      code.at(0xCE7B);
      if (geometry.distanceHigh() != 0)
         return steer(0xCE7F, 0xCEE1);
      code.at(0xCE81);
      code.call(game::classifyBallHeight);
      int height = game.A();
      code.at(0xCE84);
      game.wMem(BALL_HEIGHT_CLASS, height);
      if (height == 0) {
         code.jump(0xCE87, 0xCF18);
         return jumpToHighBall();
      }
      code.at(0xCE8A);
      int before = geometry.distanceLow();
      if (before >= 0x14)
         return steer(0xCE8F, 0xCEE1);
      code.at(0xCE91);
      game.wMem(Emlyn.SCRATCH_VALUE, before);
      code.at(0xCE94);
      int toTarget = geometry.measureDirection();
      code.at(0xCE98);
      if (game.mem(Emlyn.WORK_DIRECTION) != toTarget)
         return code.jump(0xCE9C, 0xB4BB);
      code.at(0xCE9F);
      geometry.measureDistance();
      code.at(0xCEA2);
      before = game.mem(Emlyn.SCRATCH_VALUE);
      code.at(0xCEA6);
      int closer = geometry.distanceLow() - before;
      if (closer < 0)
         return steer(0xCEAA, 0xCEE4);
      if (closer >= 4)
         return steer(0xCEAE, 0xCEE4);
      code.at(0xCEB0);
      if (game.mem(Emlyn.BALL_OWNER) >= 0x80)
         code.jump(0xCEB4, 0xCEBF);
      else {
         code.at(0xCEB6);
         int owner = game.ix().identity();
         code.at(0xCEB9);
         if (((owner ^ identity()) & 0x80) == 0)
            return steer(0xCEBC, 0xCEE4);
      }
      code.at(0xCEBF);
      if (game.mem(Emlyn.BALL_TOUCH_COOLDOWN) >= 2)
         return steer(0xCEC4, 0xCEE4);
      code.at(0xCEC6);
      int ballHeading = game.mem(Emlyn.BALL_DIRECTION);
      code.at(0xCECA);
      if (game.mem(Emlyn.WORK_DIRECTION) == ballHeading)
         return steer(0xCECE, 0xCEE4);
      code.at(0xCED0);
      if (game.mem(BALL_HEIGHT_CLASS) < 0x80) {
         code.jump(0xCED4, 0xCEE7);
         return volley();
      }
      code.at(0xCED7);
      if ((game.mem(Emlyn.WORK_DIRECTION) ^ ballHeading) == 0x40)
         return steer(0xCEDD, 0xCEE4);
      code.jump(0xCEDF, 0xCF03);
      return slide();
   }

   /** $CE57: el adelanto se achica a la mitad con la pelota lenta y a un cuarto con la muy lenta; tope 15. */
   private int leadBySpeed(int lead) {
      code.at(0xCE5E);
      int speed = game.mem(Emlyn.BALL_SPEED);
      if (speed >= 0xC0)
         code.jump(0xCE63, 0xCE6D);
      else {
         lead >>= 1;
         if (speed >= 0x40)
            code.jump(0xCE69, 0xCE6D);
         else
            lead >>= 1;
      }
      if (lead < 0x10) {
         code.jump(0xCE70, 0xCE74);
         return lead;
      }
      return 0x0F;
   }

   /** $CEE7: volea si la pelota cruza hacia el lado de la cancha que le toca segun su altura en la pantalla. */
   private int volley() {
      code.at(0xCEE7);
      boolean low = geometry.aY() >= 0x72;
      code.at(0xCEEC);
      int heading = game.mem(Emlyn.WORK_DIRECTION);
      if (!low) {
         if (heading < 0x20)
            return steer(0xCEF3, 0xCEE4);
         if (heading >= 0x70)
            return steer(0xCEF7, 0xCEE4);
         code.jump(0xCEF9, 0xCF03);
      } else {
         code.jump(0xCEEF, 0xCEFB);
         if (heading < 0x30)
            code.jump(0xCEFD, 0xCF03);
         else if (heading < 0x60)
            return steer(0xCF01, 0xCEE4);
      }
      return slide();
   }

   /** $CF03: rapido y con la pelota rapida, aprieta el disparo con el joystick hacia arriba ($11). */
   private int slide() {
      code.at(0xCF03);
      if (speed() < 0x40)
         return steer(0xCF08, 0xCEE4);
      code.at(0xCF0A);
      if (game.mem(Emlyn.BALL_SPEED) < 0x50)
         return steer(0xCF0F, 0xCEE4);
      return pressFire();
   }

   private int pressFire() {
      code.at(0xCF11);
      set(Emlyn.ENTITY_JOYSTICK, 0x11);
      return code.jump(0xCF15, 0xB42A);
   }

   /** $CF18: la pelota alta viene derecho hacia el (BALL_DIRECTION opuesta a la direccion hacia ella, releida del operando $CF19), casi de frente y cerca: salta. */
   private int jumpToHighBall() {
      code.at(0xCF18);
      int toBall = game.mem(Emlyn.DIRECTION_TO_BALL_OPERAND);
      code.at(0xCF1D);
      if (game.mem(Emlyn.BALL_DIRECTION) != (toBall ^ 0x40))
         return steer(0xCF21, 0xCEE4);
      code.at(0xCF26);
      int heading = direction();
      int off = toBall - heading & 0xFF;
      if (toBall >= heading)
         code.jump(0xCF29, 0xCF2C);
      else
         off ^= 0xFF;
      if (off >= 0x2F)
         return steer(0xCF2E, 0xCEE4);
      code.at(0xCF30);
      if (geometry.distanceLow() < 0x28) {
         code.jump(0xCF35, 0xCF11);
         return pressFire();
      }
      return steer(0xCF37, 0xCEE4);
   }

   /** $CEE1 o $CEE4: conduce hacia POSITION_B ($B4BB); desde $CEE1 antes mide la direccion. */
   private int steer(int jumpAt, int through) {
      code.jump(jumpAt, through);
      if (through == 0xCEE1) {
         code.at(0xCEE1);
         geometry.measureDirection();
      }
      return code.jump(0xCEE4, 0xB4BB);
   }

   /**
    * $CF39: con la pelota. Mientras carga el disparo lo mantiene; una gambeta en curso se termina; parado decide segun la zona de la camara:
    * en la propia despeja hacia arriba si ya mira para alla y va rapido, si no corre al arco; en el area rival remata; en el resto pasa o empuja.
    */
   private int carry() {
      if (!joystick(0xCF39).hasFireBit())
         code.jump(0xCF3E, 0xCF4A);
      else {
         code.at(0xCF40);
         if (actionTimer() != 0)
            return code.jump(0xCF44, 0xB42A);
         code.jump(0xCF47, 0xCE28);
         return holdHeading();
      }
      code.at(0xCF4A);
      if (get(Emlyn.ENTITY_QUICK_TURN) >= 0x80)
         code.jump(0xCF4E, 0xCF56);
      else {
         code.at(0xCF50);
         if (get(Emlyn.ENTITY_SIDESTEP) == 0) {
            code.jump(0xCF54, 0xCF61);
            return decide();
         }
      }
      code.at(0xCF58);
      set(Emlyn.ENTITY_SIDESTEP, 0);
      code.at(0xCF5B);
      releaseJoystick();
      return code.jump(0xCF5E, 0xB42A);
   }

   private int decide() {
      code.at(0xCF61);
      if (get(Emlyn.ENTITY_ACTION) != 0) {
         code.jump(0xCF65, 0xCF5E);
         return code.jump(0xCF5E, 0xB42A);
      }
      code.at(0xCF67);
      code.call(game::classifyCameraZone);
      code.at(0xCF6A);
      if (game.mem(Emlyn.CAMERA_ZONE) != 0) {
         code.jump(0xCF6E, 0xCF94);
         return attack();
      }
      code.at(0xCF70);
      boolean leftward = game.mem(Emlyn.LAST_TOUCH_IDENTITY) >= 0x80;
      if (!leftward)
         code.jump(0xCF76, 0xCF7A);
      int upfield = leftward ? 0x60 : 0x20;
      code.at(0xCF7A);
      if (upfield != direction())
         return runAtGoal(0xCF7D);
      code.at(0xCF7F);
      game.wMem(Emlyn.COMPUTER_KICK_DIRECTION, upfield);
      code.at(0xCF82);
      if (speed() < 0x30)
         return runAtGoal(0xCF87);
      code.jump(0xCF8B, 0xD29D);
      return kick(0x18);
   }

   private int runAtGoal(int jumpAt) {
      code.jump(jumpAt, 0xCF8E);
      code.at(0xCF8E);
      geometry.attackedGoalAsB();
      return code.jump(0xCF91, 0xB4AF);
   }

   /** $CF94: en el area rival remata al arco con 10 mas de fuerza; en el resto pasa al companero elegido (PASS_TARGET con el bit 7) o busca uno. */
   private int attack() {
      code.at(0xCF94);
      int heading = direction();
      code.at(0xCF97);
      geometry.workDirection(heading);
      code.at(0xCF9A);
      geometry.copyA();
      code.at(0xCF9D);
      if (game.mem(Emlyn.CAMERA_ZONE) != 4) {
         code.jump(0xCFA2, 0xCFBB);
         code.at(0xCFBB);
         int target = game.mem(Emlyn.PASS_TARGET);
         if (target < 0x80) {
            code.jump(0xCFBF, 0xD001);
            return forwardPass();
         }
         return passTo(target);
      }
      code.at(0xCFA4);
      geometry.attackedGoalAsB();
      code.at(0xCFA7);
      code.call(game::aimKickAtPositionB);
      code.at(0xCFAA);
      code.call(game::addTenToKickPower);
      code.at(0xCFAD);
      game.wMem(Emlyn.COMPUTER_KICK_POWER, game.A());
      code.jump(0xCFB0, 0xCFEA);
      return kickWhenFacing();
   }

   /** $CFC2: apunta el pase a la entidad target & 7, adelantado segun la distancia (tope 15). */
   private int passTo(int target) {
      code.at(0xCFC4);
      game.A(target & 7);
      code.call(game::entityIndexToIX);
      code.at(0xCFC7);
      geometry.copyB();
      code.at(0xCFCA);
      geometry.measureDeltas();
      code.at(0xCFCD);
      geometry.measureDistance();
      code.at(0xCFD0);
      int lead = 0x0F;
      if (geometry.distanceHigh() != 0)
         code.jump(0xCFD4, 0xCFE5);
      else {
         code.at(0xCFD6);
         lead = geometry.distanceLow() >> 4;
         code.jump(0xCFE3, 0xCFE7);
      }
      code.at(0xCFE7);
      game.A(lead);
      code.call(game::aimKickAtLedTarget);
      return kickWhenFacing();
   }

   /** $CFEA: patea cuando mira a menos de 0x20 de COMPUTER_KICK_DIRECTION; si no, gira conduciendo. */
   private int kickWhenFacing() {
      code.at(0xCFEA);
      int aim = game.mem(Emlyn.COMPUTER_KICK_DIRECTION);
      code.at(0xCFED);
      int heading = direction();
      int off = aim - heading & 0xFF;
      if (aim >= heading)
         code.jump(0xCFF0, 0xCFF4);
      else
         off = -off & 0xFF;
      if (off >= 0x20)
         return code.jump(0xCFF6, 0xB4B2);
      code.at(0xCFFB);
      game.wMem(Emlyn.PASS_TARGET, 0);
      code.jump(0xCFFE, 0xD2A0);
      return kickType();
   }

   /** $D001: el apoyo adelantado del mismo equipo, si esta adelante, con suerte, 1 de cada 2 y con el camino libre, es el destino del pase. */
   private int forwardPass() {
      code.at(0xD001);
      if (findRole(0xD003, Role.SUPPORT_AHEAD))
         return rivalInFront(0xD006);
      code.at(0xD009);
      geometry.copyB();
      code.at(0xD00C);
      int x = geometry.aX();
      code.at(0xD00F);
      boolean behind = x < geometry.bX();
      code.at(0xD016);
      game.push(0);
      code.at(0xD017);
      boolean leftward = game.mem(Emlyn.LAST_TOUCH_IDENTITY) >= 0x80;
      if (leftward)
         code.jump(0xD01B, 0xD022);
      code.at(leftward ? 0xD022 : 0xD01D);
      game.pop();
      if (leftward == behind)
         return rivalInFront(leftward ? 0xD023 : 0xD01E);
      if (!leftward)
         code.jump(0xD020, 0xD025);
      code.at(0xD025);
      if (luck())
         return rivalInFront(0xD028);
      code.at(0xD02A);
      if ((game.R() & 1) != 0)
         return rivalInFront(0xD02D);
      code.at(0xD02F);
      code.call(game::testPassLaneBlocked);
      if (game.flag(64, true))
         return rivalInFront(0xD032);
      return choosePass();
   }

   private int choosePass() {
      code.at(0xD034);
      int target = game.mem(Emlyn.SCRATCH_ENTITY) | 0x80;
      code.at(0xD039);
      game.wMem(Emlyn.PASS_TARGET, target);
      code.jump(0xD03C, 0xCFC2);
      return passTo(target);
   }

   /** CALL $D03F con A = role en la instruccion call: IX en la entidad (6 a 0) con ese ENTITY_STATE y su numero en SCRATCH_ENTITY. Devuelve el signo (M): no la hay o es del otro equipo. */
   private boolean findRole(int call, Role role) {
      code.at(call);
      return code.call(0xD03F, () -> {
         code.at(0xD03F);
         game.B(6);
         code.at(0xD041);
         game.IX(Emlyn.ENTITIES + 6);
         for (int b = 6; ; b--) {
            if (game.ix().role(0xD045).equals(role)) {
               code.at(0xD04B);
               game.wMem(Emlyn.SCRATCH_ENTITY, b);
               code.at(0xD04E);
               int lastTouch = game.mem(Emlyn.LAST_TOUCH_IDENTITY);
               code.at(0xD051);
               boolean rival = ((lastTouch ^ game.ix().identity()) & 0x80) != 0;
               code.exit(0xD056);
               return rival;
            }
            code.jump(0xD048, 0xD057);
            code.at(0xD057);
            game.IX(game.IX() - 1);
            code.at(0xD059);
            game.B(b - 1 & 0xFF);
            if (b == 0) {
               code.exit(0xD05D);
               return true;
            }
            code.jump(0xD05A, 0xD045);
         }
      });
   }

   /** $D05E: el rival mas cercano que viene de frente, cerca en X (0x16) y en Y (0x0E), en CHOSEN_ENTITY; si hay, gambetea o pasa; si no, empuja la pelota adelante o corre al arco. */
   private int rivalInFront(int jumpAt) {
      code.jump(jumpAt, 0xD05E);
      code.at(0xD05E);
      game.B(7);
      code.at(0xD062);
      game.wMem(Emlyn.MIN_DISTANCE + 1, 0xFF);
      code.at(0xD065);
      game.wMem(Emlyn.CHOSEN_ENTITY, 0xFF);
      code.at(0xD068);
      game.IX(Emlyn.ENTITIES + 6);
      for (int b = 7; b > 0; b--) {
         code.at(0xD06C);
         int lastTouch = game.mem(Emlyn.LAST_TOUCH_IDENTITY);
         code.at(0xD06F);
         if (((lastTouch ^ game.ix().identity()) & 0x80) == 0)
            code.jump(0xD072, 0xD0A0);
         else if (!headOn(b))
            code.jump(0xD080, 0xD0A0);
         code.at(0xD0A0);
         game.IX(game.IX() - 1);
         code.djnz(b, 0xD0A2, 0xD06C);
      }
      code.at(0xD0A4);
      if (game.mem(Emlyn.CHOSEN_ENTITY) < 0x80) {
         code.jump(0xD0A8, 0xD0D8);
         return sidestepOrPass();
      }
      return pushAhead();
   }

   /** $D075: el rival en IX viene de frente (su rumbo es el opuesto a la direccion hacia el) y esta cerca; si es el mas cercano hasta ahora, queda en CHOSEN_ENTITY. Devuelve si vino de frente. */
   private boolean headOn(int b) {
      code.at(0xD075);
      geometry.copyB();
      code.at(0xD078);
      int toRival = geometry.measureDirection();
      code.at(0xD07D);
      if ((toRival ^ 0x40) != game.ix().direction())
         return false;
      code.at(0xD082);
      if (geometry.deltaY() >= 0x0E)
         code.jump(0xD087, 0xD0A0);
      else {
         code.at(0xD089);
         if (geometry.deltaXHigh() != 0)
            code.jump(0xD08D, 0xD0A0);
         else {
            code.at(0xD08F);
            if (geometry.deltaXLow() >= 0x16)
               code.jump(0xD094, 0xD0A0);
            else {
               code.at(0xD096);
               geometry.measureDistance();
               if (game.flag(1, false))
                  code.jump(0xD099, 0xD0A0);
               else {
                  code.at(0xD09D);
                  game.wMem(Emlyn.CHOSEN_ENTITY, b - 1);
               }
            }
         }
      }
      return true;
   }

   /** $D0AB: mirando al arco rival, con PUSH_AHEAD_CHANCE (operando $D0C3) y rapido, patea suave hacia adelante; si no, corre al arco. */
   private int pushAhead() {
      code.at(0xD0AB);
      boolean leftward = game.mem(Emlyn.LAST_TOUCH_IDENTITY) >= 0x80;
      code.at(0xD0AF);
      int heading = direction();
      if (leftward) {
         code.jump(0xD0B2, 0xD0BB);
         if (heading != 0x60)
            return runAtGoal(0xD0B8, 0xD0BD);
      } else if (heading == 0x20)
         code.jump(0xD0B6, 0xD0BF);
      else
         return runAtGoal(0xD0B8);
      code.at(0xD0BF);
      int random = game.R();
      code.at(0xD0C2);
      if (((random << 1 | random >> 7) & 0xFF) >= game.mem(Emlyn.PUSH_AHEAD_CHANCE))
         return runAtGoal(0xD0B8, 0xD0C4);
      code.at(0xD0C6);
      if (speed() < 0x20)
         return runAtGoal(0xD0B8, 0xD0CB);
      code.at(0xD0CD);
      heading = direction();
      code.at(0xD0D0);
      game.wMem(Emlyn.COMPUTER_KICK_DIRECTION, heading);
      code.jump(0xD0D5, 0xD29D);
      return kick(1);
   }

   private int runAtGoal(int through, int jumpAt) {
      code.jump(jumpAt, through);
      return runAtGoal(through);
   }

   /** $D0D8: con suerte y rapido, si el rival esta dentro de SIDESTEP_RANGE de su rumbo, gambetea 0x20 a un lado al azar; si no, prueba pasar a los apoyos. */
   private int sidestepOrPass() {
      code.at(0xD0D8);
      if (luck())
         return tryPasses(0xD0DB);
      code.at(0xD0DD);
      if (speed() < 0x40)
         return tryPasses(0xD0E2);
      code.at(0xD0E4);
      geometry.measureDeltas();
      code.at(0xD0E7);
      int range = Emlyn.SIDESTEP_RANGE + (direction() >> 3 & 6);
      code.at(0xD0F6);
      int dx = geometry.deltaXLow();
      code.at(0xD0F9);
      if (dx >= game.mem(range))
         return tryPasses(0xD0FA);
      code.at(0xD0FC);
      int dy = geometry.deltaY();
      code.at(0xD100);
      if (dy >= game.mem(range + 1))
         return tryPasses(0xD101);
      code.at(0xD103);
      int side = 0x20;
      if ((game.R() & 1) != 0)
         code.jump(0xD108, 0xD10C);
      else
         side = 0xE0;
      code.at(0xD10C);
      game.A(side + direction() & 0xFF);
      code.at(0xD10F);
      code.call(game::directionToJoystickBits);
      code.at(0xD112);
      set(Emlyn.ENTITY_JOYSTICK, game.A());
      code.at(0xD115);
      set(Emlyn.ENTITY_SIDESTEP, game.A());
      return code.jump(0xD118, 0xB42A);
   }

   /** $D132: con suerte, pasa al primer apoyo del mismo equipo (adelante, costado, atras) con el camino libre; si no, empuja. */
   private int tryPasses(int jumpAt) {
      code.jump(jumpAt, 0xD132);
      code.at(0xD132);
      if (luck())
         return pushAhead(0xD135);
      for (int role = 2; role <= 4; role++) {
         int at = 0xD137 + (role - 2) * 13;
         if (findRole(at + 2, new Role(role)))
            return pushAhead(at + 5);
         code.at(at + 8);
         code.call(game::testPassLaneBlocked);
         boolean free = game.flag(64, false);
         if (free && role < 4)
            return choosePass(at + 11);
         if (!free && role == 4)
            return pushAhead(0xD15C);
      }
      return choosePass(0xD15E);
   }

   private int pushAhead(int jumpAt) {
      code.jump(jumpAt, 0xD161);
      code.jump(0xD161, 0xD0AB);
      return pushAhead();
   }

   private int choosePass(int jumpAt) {
      if (jumpAt != 0xD15E)
         code.jump(jumpAt, 0xD15E);
      code.jump(0xD15E, 0xD034);
      return choosePass();
   }

   /** CALL $D164 (ya en la instruccion call): suerte segun el nivel. R rotado tiene que ser al menos la velocidad propia y, por debajo de 0x80, al menos SKILL_LUCK_LIMIT (operando $D16D). */
   private boolean luck() {
      return code.call(0xD164, () -> {
         code.at(0xD164);
         int random = game.R();
         random = (random << 1 | random >> 7) & 0xFF;
         code.at(0xD167);
         if (random < speed()) {
            code.jump(0xD16A, 0xD176);
            code.exit(0xD177);
            return false;
         }
         code.at(0xD16C);
         if (random >= game.mem(Emlyn.SKILL_LUCK_LIMIT))
            code.jump(0xD16E, 0xD174);
         else if (random >= 0x80) {
            code.jump(0xD172, 0xD176);
            code.exit(0xD177);
            return false;
         }
         code.exit(0xD175);
         return true;
      });
   }

   /** $D29D: COMPUTER_KICK_POWER = power y patea. */
   private int kick(int power) {
      code.at(0xD29D);
      game.wMem(Emlyn.COMPUTER_KICK_POWER, power);
      return kickType();
   }

   /**
    * $D2A0: KICK_TYPE 1 con la pelota en el aire, si no al azar (0 a 2). La fuerza que pasa del nivel (10 en demostracion u OPTION_SKILL_LEVEL) se carga
    * apretando el disparo un ciclo cada 3; si no pasa, patea en el acto con la fuerza pedida.
    */
   private int kickType() {
      code.at(0xD2A0);
      int type = 1;
      if (game.mem(Emlyn.BALL_HEIGHT) != 0)
         code.jump(0xD2A6, 0xD2AA);
      else {
         code.at(0xD2A8);
         type = game.R();
      }
      type &= 3;
      if (type != 3)
         code.jump(0xD2AE, 0xD2B2);
      else
         type = 2;
      code.at(0xD2B2);
      game.wMem(Emlyn.KICK_TYPE, type);
      code.at(0xD2B5);
      int level = 10;
      if (game.mem(Emlyn.OPTION_GAME_MODE) == 3)
         code.jump(0xD2BC, 0xD2C1);
      else {
         code.at(0xD2BE);
         level = game.mem(Emlyn.OPTION_SKILL_LEVEL);
      }
      int skill = level - 1 & 0xFF;
      code.at(0xD2C3);
      int power = game.mem(Emlyn.COMPUTER_KICK_POWER);
      if (power < skill)
         code.jump(0xD2C7, 0xD2DE);
      else if (power == skill)
         code.jump(0xD2C9, 0xD2DE);
      else {
         int count = 0xFF;
         for (int rest = power - skill + 2 & 0xFF; ; rest -= 3) {
            count = count + 1 & 0xFF;
            if (rest < 3)
               break;
            code.jump(0xD2D2, 0xD2CF);
         }
         code.at(0xD2D4);
         actionTimer(count);
         code.at(0xD2D7);
         set(Emlyn.ENTITY_JOYSTICK, 0x10);
         code.jump(0xD2DC, 0xD2E5);
         return storeKickPower(skill);
      }
      code.at(0xD2DE);
      releaseJoystick();
      code.at(0xD2E2);
      return storeKickPower(game.mem(Emlyn.COMPUTER_KICK_POWER));
   }

   private int storeKickPower(int power) {
      code.at(0xD2E5);
      game.wMem(Emlyn.KICK_POWER, power);
      return code.jump(0xD2E8, 0xB42A);
   }
}
