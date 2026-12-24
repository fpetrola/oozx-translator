package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * El perseguidor de la computadora (ENTITY_STATE 1, $CCC1): sin la pelota la intercepta ($CE1B), con ella decide ($CF39): despejar, rematar, pasar, empujarla o gambetear.
 * Los metodos que devuelven un booleano dicen si terminaron el turno.
 */
class Chaser {
   private static final int BALL_HEIGHT_CLASS = 0x9277;
   private final Emlyn game;
   private final Z80Code code;
   private final Geometry geometry;

   Chaser(Emlyn game) {
      this.game = game;
      code = game.code;
      geometry = game.geometry;
   }

   /** $CCC1: con practica, el rival del primer equipo se queda parado; con la pelota decide; en juego abierto la busca; si no, se ubica para la reanudacion. */
   void play(Player chaser) {
      code.enter(0xCCC1);
      code.at(0xCCC1);
      if (!code.branch(0xCCC5, game.mem(Emlyn.OPTION_PRACTISE) == 0)) {
         code.at(0xCCC7);
         code.call(game::teamIndexFromFirstTeam);
         if (code.branch(0xCCCA, game.flag(64, true))) {
            chaser.standStill();
            return;
         }
      }
      code.at(0xCCCD);
      int owner = game.cells.get(Emlyn.BALL_OWNER);
      code.at(0xCCD1);
      if (code.branch(0xCCD5, owner == game.match.entityInTurn())) {
         carry(chaser);
         return;
      }
      Match.State state = game.match.state(0xCCD8);
      if (code.branch(0xCCDC, !state.contested()))
         chase(chaser);
      else if (code.branch(0xCCE1, state.taker().equals(Entity.Role.FREE)))
         chase(chaser);
      else
         restart(chaser, state.taker());
   }

   /**
    * $CCE4: en una reanudacion de tipo type (MATCH_STATE & 0x0F). Saque de arco (8 a 0x0A): un humano sale del area; penal (0x0C): del area y la medialuna. Si
    * saca el rival: en corner (6, 7) y tiro libre (0x0B) se aleja de la pelota (keepDistance) y marca al lider. Si saca su equipo: en el corner se
    * ubica junto al arco rival (CORNER_SLOT_OFFSETS); el resto se ofrece en un puesto libre alrededor de la salida.
    */
   private void restart(Player chaser, Entity.Role type) {
      code.at(0xCCE5);
      geometry.copyA();
      if (code.branch(0xCCEF, !type.before(Entity.Role.PLACE_BALL) && type.before(Entity.Role.FREE_KICK))) {
         game.restart.leaveArea(chaser);
         return;
      }
      code.branch(0xCCEB, type.before(Entity.Role.PLACE_BALL));
      if (type.equals(Entity.Role.PENALTY)) {
         code.at(0xCCF6);
         code.call(game::testInsideAreaOrArc);
         code.jump(0xCCF9, 0xC914);
         game.restart.stepOut(chaser);
         return;
      }
      code.jump(0xCCF4, 0xCCFC);
      Entity.Identity touch = game.ball.lastTouch(0xCCFC);
      if (code.branch(0xCD02, touch.sameTeam(chaser.identity(0xCCFF)))) {
         offer(chaser, type);
         return;
      }
      boolean away = type.isCorner() || type.equals(Entity.Role.FREE_KICK);
      if (!code.branch(0xCD08, type.before(Entity.Role.CORNER)) && !code.branch(0xCD0C, type.before(Entity.Role.PLACE_BALL)))
         code.branch(0xCD10, !away);
      if (away) {
         code.at(0xCD12);
         if (game.restart.keepDistance(chaser, 0xCD15))
            return;
      }
      code.at(0xCD15);
      int leader = game.cells.get(Emlyn.POSSESSION_LEADER);
      code.jump(0xCD18, 0xC794);
      game.ai.mark(chaser, leader);
   }

   /** $CD1B: su equipo saca. */
   private void offer(Player chaser, Entity.Role type) {
      if (code.branch(0xCD22, type.isCorner())) {
         nearAttackedGoal(chaser);
         return;
      }
      code.branch(0xCD1E, !type.before(Entity.Role.FREE_KICK));
      code.at(0xCD24);
      code.call(game::classifyCameraZone);
      code.at(0xCD27);
      int zone = game.mem(Emlyn.CAMERA_ZONE);
      boolean throwIn = zone != 0 && zone != 4;
      if (!code.branch(0xCD2F, throwIn)) {
         code.branch(0xCD2B, zone == 0);
         freeSlotInEndZone();
      }
      while (true) {
         if (throwIn)
            slotForThrowIn(chaser);
         int offset = slotOffset(Emlyn.RECEIVER_SLOT_OFFSETS);
         code.at(0xCD72);
         int ballY = game.cells.get(Emlyn.BALL_OUT_Y);
         code.at(0xCD77);
         int dy = game.mem(offset);
         if (!code.branch(0xCD78, ballY < 0x80))
            dy = -dy;
         code.at(0xCD7E);
         geometry.bY(dy + ballY & 0xFF);
         code.at(0xCD82);
         int dx = (byte) game.mem(offset + 1);
         code.branch(0xCD85, dx >= 0);
         code.at(0xCD88);
         int x = game.cells.get16(Emlyn.BALL_OUT_X);
         code.at(0xCD8C);
         geometry.bX(x + dx & 0xFFFF);
         code.at(0xCD8F);
         code.call(game::testStoppedAtPositionB);
         if (game.flag(64, true)) {
            chaser.steerFromA(0xCD92);
            return;
         }
         code.at(0xCD95);
         code.call(game::testReceiverSpotMarked);
         if (game.flag(64, false)) {
            chaser.arrived(0xCD98);
            return;
         }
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
         int slot = game.cells.get(Emlyn.RECEIVER_SLOT);
         if (code.branch(0xCD38, right)) {
            if (code.branch(0xCD42, slot < 2))
               break;
         } else if (code.branch(0xCD3C, slot >= 6)) {
            break;
         }
         code.at(0xCD44);
         code.call(game::pickRandomReceiverSlot);
      }
      code.at(0xCD67);
   }

   /** $CD49: en el tiro libre (0xCB) sortea RECEIVER_SLOT hasta uno de su lado (4 o mas para el equipo sin el bit 7, menos de 4 para el otro). Deja el cursor en $CD67, con el puesto leido. */
   private void slotForThrowIn(Player chaser) {
      while (true) {
         if (code.branch(0xCD4E, !game.match.state(0xCD49).equals(Match.State.FREE_KICK)))
            break;
         code.at(0xCD50);
         boolean high = game.cells.get(Emlyn.RECEIVER_SLOT) >= 4;
         code.at(0xCD55);
         game.push(0);
         boolean bit7 = chaser.identity(0xCD56).isLeft();
         code.at(bit7 ? 0xCD64 : 0xCD5C);
         game.pop();
         if (bit7 != high) {
            if (bit7)
               code.at(0xCD65);
            else
               code.jump(0xCD5D, 0xCD67);
            break;
         }
         code.at(0xCD5F);
         code.call(game::pickRandomReceiverSlot);
      }
      code.at(0xCD67);
   }

   /** $CDA0: POSITION_B = el arco rival + CORNER_SLOT_OFFSETS[RECEIVER_SLOT] (la X espejada, CPL, si el arco esta a la derecha), y conduce. */
   private void nearAttackedGoal(Player chaser) {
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
      if (!code.branch(0xCDBB, !right))
         dx = ~dx;
      code.at(0xCDC0);
      int x = geometry.bX();
      code.at(0xCDC4);
      geometry.bX(x + dx & 0xFFFF);
      chaser.steer(0xCDC7);
   }

   /** table + RECEIVER_SLOT * 2 (RLCA), con el puesto leido en la instruccion en curso. */
   private int slotOffset(int table) {
      int slot = game.cells.get(Emlyn.RECEIVER_SLOT);
      return table + ((slot << 1 | slot >> 7) & 0xFF);
   }

   /** $CE1B: con el patear en curso o el disparo apretado mantiene el rumbo; si no, intercepta. */
   private void chase(Player chaser) {
      code.at(0xCE1B);
      if (code.branch(0xCE1F, chaser.actionTimer() != 0) || !code.branch(0xCE26, !chaser.joystick(0xCE21).isFire()))
         holdHeading(chaser);
      else if (!intercept(chaser))
         chaser.steerMeasured(0xCEE4);
   }

   /** $CE28: el joystick apunta en ENTITY_DIRECTION. */
   private void holdHeading(Player chaser) {
      code.at(0xCE28);
      int direction = chaser.direction();
      code.at(0xCE2B);
      game.A(direction);
      code.call(game::directionToJoystickBits);
      code.at(0xCE2E);
      chaser.set(Emlyn.ENTITY_JOYSTICK, game.A());
      game.match.endTurn(0xCE31);
   }

   /**
    * $CE34: corre al punto donde va a estar la pelota (POSITION_B adelantada segun la distancia y la velocidad de la pelota). Ya mirando hacia ahi y cerca, la disputa:
    * barrida si la pelota viene baja y no de frente, volea si viene a media altura y por el costado que corresponde, salto si viene alta hacia el. Devuelve si la disputo; si no, falta conducir hacia ese punto.
    */
   private boolean intercept(Player chaser) {
      code.at(0xCE34);
      int heading = chaser.direction();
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
      if (!code.branch(0xCE4C, lead != 0)) {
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
         return remeasure(0xCE7F);
      code.at(0xCE81);
      code.call(game::classifyBallHeight);
      int height = game.A();
      code.at(0xCE84);
      game.wMem(BALL_HEIGHT_CLASS, height);
      if (code.branch(0xCE87, height == 0))
         return jumpToHighBall(chaser);
      code.at(0xCE8A);
      int before = geometry.distanceLow();
      if (before >= 0x14)
         return remeasure(0xCE8F);
      code.at(0xCE91);
      game.wMem(Emlyn.SCRATCH_VALUE, before);
      code.at(0xCE94);
      int toTarget = geometry.measureDirection();
      code.at(0xCE98);
      if (game.mem(Emlyn.WORK_DIRECTION) != toTarget) {
         chaser.steerMeasured(0xCE9C);
         return true;
      }
      code.at(0xCE9F);
      geometry.measureDistance();
      code.at(0xCEA2);
      before = game.mem(Emlyn.SCRATCH_VALUE);
      code.at(0xCEA6);
      int closer = geometry.distanceLow() - before;
      if (closer < 0)
         return code.no(0xCEAA, 0xCEE4);
      if (closer >= 4)
         return code.no(0xCEAE, 0xCEE4);
      code.at(0xCEB0);
      if (!code.branch(0xCEB4, game.cells.get(Emlyn.BALL_OWNER) >= 0x80)) {
         Entity.Identity owner = game.ix().identity(0xCEB6);
         if (owner.sameTeam(chaser.identity(0xCEB9)))
            return code.no(0xCEBC, 0xCEE4);
      }
      code.at(0xCEBF);
      if (game.cells.get(Emlyn.BALL_TOUCH_COOLDOWN) >= 2)
         return code.no(0xCEC4, 0xCEE4);
      code.at(0xCEC6);
      int ballHeading = game.mem(Emlyn.BALL_DIRECTION);
      code.at(0xCECA);
      if (game.mem(Emlyn.WORK_DIRECTION) == ballHeading)
         return code.no(0xCECE, 0xCEE4);
      code.at(0xCED0);
      if (code.branch(0xCED4, game.mem(BALL_HEIGHT_CLASS) < 0x80))
         return volley(chaser);
      code.at(0xCED7);
      if ((game.mem(Emlyn.WORK_DIRECTION) ^ ballHeading) == 0x40)
         return code.no(0xCEDD, 0xCEE4);
      code.jump(0xCEDF, 0xCF03);
      return slide(chaser);
   }

   /** $CE57: el adelanto se achica a la mitad con la pelota lenta y a un cuarto con la muy lenta; tope 15. */
   private int leadBySpeed(int lead) {
      code.at(0xCE5E);
      int speed = game.mem(Emlyn.BALL_SPEED);
      if (!code.branch(0xCE63, speed >= 0xC0)) {
         lead >>= 1;
         if (!code.branch(0xCE69, speed >= 0x40))
            lead >>= 1;
      }
      if (code.branch(0xCE70, lead < 0x10))
         return lead;
      return 0x0F;
   }

   /** $CEE7: volea si la pelota cruza hacia el lado de la cancha que le toca segun su altura en la pantalla. */
   private boolean volley(Player chaser) {
      code.at(0xCEE7);
      boolean low = geometry.aY() >= 0x72;
      code.at(0xCEEC);
      int heading = game.mem(Emlyn.WORK_DIRECTION);
      if (!low) {
         if (heading < 0x20)
            return code.no(0xCEF3, 0xCEE4);
         if (heading >= 0x70)
            return code.no(0xCEF7, 0xCEE4);
         code.jump(0xCEF9, 0xCF03);
      } else {
         code.jump(0xCEEF, 0xCEFB);
         if (heading < 0x30)
            code.jump(0xCEFD, 0xCF03);
         else if (heading < 0x60)
            return code.no(0xCF01, 0xCEE4);
      }
      return slide(chaser);
   }

   /** $CF03: rapido y con la pelota rapida, aprieta el disparo con el joystick hacia arriba ($11). */
   private boolean slide(Player chaser) {
      code.at(0xCF03);
      if (chaser.speed() < 0x40)
         return code.no(0xCF08, 0xCEE4);
      code.at(0xCF0A);
      if (game.mem(Emlyn.BALL_SPEED) < 0x50)
         return code.no(0xCF0F, 0xCEE4);
      return pressFire(chaser);
   }

   private boolean pressFire(Player chaser) {
      code.at(0xCF11);
      chaser.set(Emlyn.ENTITY_JOYSTICK, 0x11);
      game.match.endTurn(0xCF15);
      return true;
   }

   /** $CF18: la pelota alta viene derecho hacia el (BALL_DIRECTION opuesta a la direccion hacia ella, releida del operando $CF19), casi de frente y cerca: salta. */
   private boolean jumpToHighBall(Player chaser) {
      code.at(0xCF18);
      int toBall = game.mem(Emlyn.DIRECTION_TO_BALL_OPERAND);
      code.at(0xCF1D);
      if (game.mem(Emlyn.BALL_DIRECTION) != (toBall ^ Entity.HALF_TURN))
         return code.no(0xCF21, 0xCEE4);
      code.at(0xCF26);
      int heading = chaser.direction();
      int off = toBall - heading & 0xFF;
      if (!code.branch(0xCF29, toBall >= heading))
         off ^= 0xFF;
      if (off >= 0x2F)
         return code.no(0xCF2E, 0xCEE4);
      code.at(0xCF30);
      if (code.branch(0xCF35, geometry.distanceLow() < 0x28))
         return pressFire(chaser);
      return code.no(0xCF37, 0xCEE4);
   }

   /** $CEE1: mide la direccion a POSITION_B, que falta para conducir. */
   private boolean remeasure(int jumpAt) {
      code.jump(jumpAt, 0xCEE1);
      code.at(0xCEE1);
      geometry.measureDirection();
      return false;
   }

   /**
    * $CF39: con la pelota. Mientras carga el disparo lo mantiene; una gambeta en curso se termina; parado decide segun la zona de la camara:
    * en la propia despeja hacia arriba si ya mira para alla y va rapido, si no corre al arco; en el area rival remata; en el resto pasa o empuja.
    */
   private void carry(Player chaser) {
      if (!code.branch(0xCF3E, !chaser.joystick(0xCF39).hasFireBit())) {
         code.at(0xCF40);
         if (chaser.actionTimer() != 0) {
            game.match.endTurn(0xCF44);
            return;
         }
         code.jump(0xCF47, 0xCE28);
         holdHeading(chaser);
         return;
      }
      code.at(0xCF4A);
      if (!code.branch(0xCF4E, chaser.get(Emlyn.ENTITY_QUICK_TURN) >= 0x80)) {
         code.at(0xCF50);
         if (code.branch(0xCF54, chaser.get(Emlyn.ENTITY_SIDESTEP) == 0)) {
            decide(chaser);
            return;
         }
      }
      code.at(0xCF58);
      chaser.set(Emlyn.ENTITY_SIDESTEP, 0);
      code.at(0xCF5B);
      chaser.releaseJoystick();
      game.match.endTurn(0xCF5E);
   }

   private void decide(Player chaser) {
      code.at(0xCF61);
      if (code.branch(0xCF65, chaser.get(Emlyn.ENTITY_ACTION) != 0)) {
         game.match.endTurn(0xCF5E);
         return;
      }
      code.at(0xCF67);
      code.call(game::classifyCameraZone);
      code.at(0xCF6A);
      if (code.branch(0xCF6E, game.mem(Emlyn.CAMERA_ZONE) != 0)) {
         attack(chaser);
         return;
      }
      boolean leftward = game.ball.lastTouch(0xCF70).isLeft();
      code.branch(0xCF76, !leftward);
      int upfield = leftward ? Entity.LEFT : Entity.RIGHT;
      code.at(0xCF7A);
      if (upfield != chaser.direction()) {
         runAtGoal(chaser, 0xCF7D);
         return;
      }
      code.at(0xCF7F);
      game.cells.set(Emlyn.COMPUTER_KICK_DIRECTION, upfield);
      code.at(0xCF82);
      if (chaser.speed() < 0x30) {
         runAtGoal(chaser, 0xCF87);
         return;
      }
      code.jump(0xCF8B, 0xD29D);
      kick(chaser, 0x18);
   }

   private void runAtGoal(Player chaser, int jumpAt) {
      code.jump(jumpAt, 0xCF8E);
      code.at(0xCF8E);
      geometry.attackedGoalAsB();
      chaser.steer(0xCF91);
   }

   /** $CF94: en el area rival remata al arco con 10 mas de fuerza; en el resto pasa al companero elegido (PASS_TARGET con el bit 7) o busca uno. */
   private void attack(Player chaser) {
      code.at(0xCF94);
      int heading = chaser.direction();
      code.at(0xCF97);
      geometry.workDirection(heading);
      code.at(0xCF9A);
      geometry.copyA();
      code.at(0xCF9D);
      if (game.mem(Emlyn.CAMERA_ZONE) != 4) {
         code.at(0xCFBB);
         int target = game.cells.get(Emlyn.PASS_TARGET);
         if (!code.branch(0xCFBF, target < 0x80))
            passTo(chaser, target);
         else if (!forwardPass(chaser))
            rivalInFront(chaser);
         return;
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
      kickWhenFacing(chaser);
   }

   /** $CFC2: apunta el pase a la entidad target & 7, adelantado segun la distancia (tope 15). */
   private void passTo(Player chaser, int target) {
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
      if (!code.branch(0xCFD4, geometry.distanceHigh() != 0)) {
         code.at(0xCFD6);
         lead = geometry.distanceLow() >> 4;
         code.jump(0xCFE3, 0xCFE7);
      }
      code.at(0xCFE7);
      game.A(lead);
      code.call(game::aimKickAtLedTarget);
      kickWhenFacing(chaser);
   }

   /** $CFEA: patea cuando mira a menos de 0x20 de COMPUTER_KICK_DIRECTION; si no, gira conduciendo. */
   private void kickWhenFacing(Player chaser) {
      code.at(0xCFEA);
      int aim = game.cells.get(Emlyn.COMPUTER_KICK_DIRECTION);
      code.at(0xCFED);
      int heading = chaser.direction();
      int off = aim - heading & 0xFF;
      if (!code.branch(0xCFF0, aim >= heading))
         off = -off & 0xFF;
      if (off >= 0x20) {
         chaser.steerFromA(0xCFF6);
         return;
      }
      code.at(0xCFFB);
      game.cells.set(Emlyn.PASS_TARGET, 0);
      code.jump(0xCFFE, 0xD2A0);
      kickType(chaser);
   }

   /** $D001: el apoyo adelantado del mismo equipo, si esta adelante, con suerte, 1 de cada 2 y con el camino libre, es el destino del pase. Devuelve si pasa. */
   private boolean forwardPass(Player chaser) {
      code.at(0xD001);
      if (findRole(0xD003, Entity.Role.SUPPORT_AHEAD))
         return code.no(0xD006, 0xD05E);
      code.at(0xD009);
      geometry.copyB();
      code.at(0xD00C);
      int x = geometry.aX();
      code.at(0xD00F);
      boolean behind = x < geometry.bX();
      code.at(0xD016);
      game.push(0);
      boolean leftward = game.ball.lastTouch(0xD017).isLeft();
      code.at(leftward ? 0xD022 : 0xD01D);
      game.pop();
      if (leftward == behind)
         return code.no(leftward ? 0xD023 : 0xD01E, 0xD05E);
      code.at(0xD025);
      if (luck(chaser))
         return code.no(0xD028, 0xD05E);
      code.at(0xD02A);
      if ((game.R() & 1) != 0)
         return code.no(0xD02D, 0xD05E);
      code.at(0xD02F);
      code.call(game::testPassLaneBlocked);
      if (game.flag(64, true))
         return code.no(0xD032, 0xD05E);
      choosePass(chaser);
      return true;
   }

   private void choosePass(Player chaser) {
      code.at(0xD034);
      int target = game.mem(Emlyn.SCRATCH_ENTITY) | 0x80;
      code.at(0xD039);
      game.cells.set(Emlyn.PASS_TARGET, target);
      code.jump(0xD03C, 0xCFC2);
      passTo(chaser, target);
   }

   /** CALL $D03F con A = role en la instruccion call: IX en la entidad (6 a 0) con ese ENTITY_STATE y su numero en SCRATCH_ENTITY. Devuelve el signo (M): no la hay o es del otro equipo. */
   private boolean findRole(int call, Entity.Role role) {
      code.at(call);
      return code.call(0xD03F, () -> {
         code.at(0xD03F);
         game.B(6);
         code.at(0xD041);
         game.IX(Emlyn.ENTITIES + 6);
         for (int b = 6; ; b--) {
            if (!code.branch(0xD048, !game.ix().role(0xD045).equals(role))) {
               code.at(0xD04B);
               game.wMem(Emlyn.SCRATCH_ENTITY, b);
               Entity.Identity lastTouch = game.ball.lastTouch(0xD04E);
               boolean rival = !lastTouch.sameTeam(game.ix().identity(0xD051));
               code.exit(0xD056);
               return rival;
            }
            code.at(0xD057);
            game.IX(game.IX() - 1);
            code.at(0xD059);
            game.B(b - 1 & 0xFF);
            if (!code.branch(0xD05A, b != 0)) {
               code.exit(0xD05D);
               return true;
            }
         }
      });
   }

   /** $D05E: el rival mas cercano que viene de frente, cerca en X (0x16) y en Y (0x0E), en CHOSEN_ENTITY; si hay, gambetea o pasa; si no, empuja la pelota adelante o corre al arco. */
   private void rivalInFront(Player chaser) {
      code.at(0xD05E);
      game.B(7);
      code.at(0xD062);
      game.wMem(Emlyn.MIN_DISTANCE + 1, 0xFF);
      code.at(0xD065);
      game.wMem(Emlyn.CHOSEN_ENTITY, 0xFF);
      code.at(0xD068);
      game.IX(Emlyn.ENTITIES + 6);
      for (int b = 7; b > 0; b--) {
         Entity.Identity lastTouch = game.ball.lastTouch(0xD06C);
         if (!code.branch(0xD072, lastTouch.sameTeam(game.ix().identity(0xD06F))))
            code.branch(0xD080, !headOn(b));
         code.at(0xD0A0);
         game.IX(game.IX() - 1);
         code.djnz(b, 0xD0A2, 0xD06C);
      }
      code.at(0xD0A4);
      if (code.branch(0xD0A8, game.mem(Emlyn.CHOSEN_ENTITY) < 0x80) && (sidestep(chaser) || tryPasses(chaser)))
         return;
      if (!pushAhead(chaser))
         runAtGoal(chaser, 0xD0B8);
   }

   /** $D075: el rival en IX viene de frente (su rumbo es el opuesto a la direccion hacia el) y esta cerca; si es el mas cercano hasta ahora, queda en CHOSEN_ENTITY. Devuelve si vino de frente. */
   private boolean headOn(int b) {
      code.at(0xD075);
      geometry.copyB();
      code.at(0xD078);
      int toRival = geometry.measureDirection();
      code.at(0xD07D);
      if ((toRival ^ Entity.HALF_TURN) != game.ix().direction())
         return false;
      code.at(0xD082);
      if (!code.branch(0xD087, geometry.deltaY() >= 0x0E)) {
         code.at(0xD089);
         if (!code.branch(0xD08D, geometry.deltaXHigh() != 0)) {
            code.at(0xD08F);
            if (!code.branch(0xD094, geometry.deltaXLow() >= 0x16)) {
               code.at(0xD096);
               geometry.measureDistance();
               if (!code.branch(0xD099, game.flag(1, false))) {
                  code.at(0xD09D);
                  game.wMem(Emlyn.CHOSEN_ENTITY, b - 1);
               }
            }
         }
      }
      return true;
   }

   /** $D0AB: mirando al arco rival, con PUSH_AHEAD_CHANCE (operando $D0C3) y rapido, patea suave hacia adelante. Devuelve si pateo. */
   private boolean pushAhead(Player chaser) {
      boolean leftward = game.ball.lastTouch(0xD0AB).isLeft();
      code.at(0xD0AF);
      int heading = chaser.direction();
      if (code.branch(0xD0B2, leftward)) {
         if (heading != Entity.LEFT)
            return code.no(0xD0BD, 0xD0B8);
      } else if (!code.branch(0xD0B6, heading == Entity.RIGHT))
         return false;
      code.at(0xD0BF);
      int random = game.R();
      code.at(0xD0C2);
      if (((random << 1 | random >> 7) & 0xFF) >= game.mem(Emlyn.PUSH_AHEAD_CHANCE))
         return code.no(0xD0C4, 0xD0B8);
      code.at(0xD0C6);
      if (chaser.speed() < 0x20)
         return code.no(0xD0CB, 0xD0B8);
      code.at(0xD0CD);
      heading = chaser.direction();
      code.at(0xD0D0);
      game.cells.set(Emlyn.COMPUTER_KICK_DIRECTION, heading);
      code.jump(0xD0D5, 0xD29D);
      kick(chaser, 1);
      return true;
   }

   /** $D0D8: con suerte y rapido, si el rival esta dentro de SIDESTEP_RANGE de su rumbo, gambetea 0x20 a un lado al azar. Devuelve si lo hizo. */
   private boolean sidestep(Player chaser) {
      code.at(0xD0D8);
      if (luck(chaser))
         return code.no(0xD0DB, 0xD132);
      code.at(0xD0DD);
      if (chaser.speed() < 0x40)
         return code.no(0xD0E2, 0xD132);
      code.at(0xD0E4);
      geometry.measureDeltas();
      code.at(0xD0E7);
      int range = Emlyn.SIDESTEP_RANGE + (chaser.direction() >> 3 & 6);
      code.at(0xD0F6);
      int dx = geometry.deltaXLow();
      code.at(0xD0F9);
      if (dx >= game.mem(range))
         return code.no(0xD0FA, 0xD132);
      code.at(0xD0FC);
      int dy = geometry.deltaY();
      code.at(0xD100);
      if (dy >= game.mem(range + 1))
         return code.no(0xD101, 0xD132);
      code.at(0xD103);
      int side = 0x20;
      if (!code.branch(0xD108, (game.R() & 1) != 0))
         side = 0xE0;
      code.at(0xD10C);
      game.A(side + chaser.direction() & 0xFF);
      code.at(0xD10F);
      code.call(game::directionToJoystickBits);
      code.at(0xD112);
      chaser.set(Emlyn.ENTITY_JOYSTICK, game.A());
      code.at(0xD115);
      chaser.set(Emlyn.ENTITY_SIDESTEP, game.A());
      game.match.endTurn(0xD118);
      return true;
   }

   /** $D132: con suerte, pasa al primer apoyo del mismo equipo (adelante, costado, atras) con el camino libre. Devuelve si paso. */
   private boolean tryPasses(Player chaser) {
      code.at(0xD132);
      if (luck(chaser))
         return code.no(0xD135, 0xD161);
      for (int role = 2; role <= 4; role++) {
         int at = 0xD137 + (role - 2) * 13;
         if (findRole(at + 2, new Entity.Role(role)))
            return code.no(at + 5, 0xD161);
         code.at(at + 8);
         code.call(game::testPassLaneBlocked);
         boolean free = game.flag(64, false);
         if (free && role < 4) {
            code.jump(at + 11, 0xD15E);
            break;
         }
         if (!free && role == 4)
            return code.no(0xD15C, 0xD161);
      }
      code.jump(0xD15E, 0xD034);
      choosePass(chaser);
      return true;
   }

   /** CALL $D164 (ya en la instruccion call): suerte segun el nivel. R rotado tiene que ser al menos la velocidad propia y, por debajo de 0x80, al menos SKILL_LUCK_LIMIT (operando $D16D). */
   private boolean luck(Player chaser) {
      return code.call(0xD164, () -> {
         code.at(0xD164);
         int random = game.R();
         random = (random << 1 | random >> 7) & 0xFF;
         code.at(0xD167);
         if (code.branch(0xD16A, random < chaser.speed())) {
            code.exit(0xD177);
            return false;
         }
         code.at(0xD16C);
         if (!code.branch(0xD16E, random >= game.mem(Emlyn.SKILL_LUCK_LIMIT)) && random >= 0x80) {
            code.exit(0xD177);
            return false;
         }
         code.exit(0xD175);
         return true;
      });
   }

   /** $D29D: COMPUTER_KICK_POWER = power y patea. */
   private void kick(Player chaser, int power) {
      code.at(0xD29D);
      game.wMem(Emlyn.COMPUTER_KICK_POWER, power);
      kickType(chaser);
   }

   /**
    * $D2A0: KICK_TYPE 1 con la pelota en el aire, si no al azar (0 a 2). La fuerza que pasa del nivel (10 en demostracion u OPTION_SKILL_LEVEL) se carga
    * apretando el disparo un ciclo cada 3; si no pasa, patea en el acto con la fuerza pedida.
    */
   private void kickType(Player chaser) {
      code.at(0xD2A0);
      int type = 1;
      if (!code.branch(0xD2A6, game.mem(Emlyn.BALL_HEIGHT) != 0)) {
         code.at(0xD2A8);
         type = game.R();
      }
      type &= 3;
      if (!code.branch(0xD2AE, type != 3))
         type = 2;
      code.at(0xD2B2);
      game.cells.set(Emlyn.KICK_TYPE, type);
      code.at(0xD2B5);
      int level = 10;
      if (!code.branch(0xD2BC, game.mem(Emlyn.OPTION_GAME_MODE) == 3)) {
         code.at(0xD2BE);
         level = game.mem(Emlyn.OPTION_SKILL_LEVEL);
      }
      int skill = level - 1 & 0xFF;
      code.at(0xD2C3);
      int power = game.mem(Emlyn.COMPUTER_KICK_POWER);
      if (power < skill)
         code.jump(0xD2C7, 0xD2DE);
      else if (!code.branch(0xD2C9, power == skill)) {
         int count = 0xFF;
         for (int rest = power - skill + 2 & 0xFF; ; rest -= 3) {
            count = count + 1 & 0xFF;
            if (!code.branch(0xD2D2, rest >= 3))
               break;
         }
         code.at(0xD2D4);
         chaser.actionTimer(count);
         code.at(0xD2D7);
         chaser.set(Emlyn.ENTITY_JOYSTICK, 0x10);
         code.jump(0xD2DC, 0xD2E5);
         storeKickPower(skill);
         return;
      }
      code.at(0xD2DE);
      chaser.releaseJoystick();
      code.at(0xD2E2);
      storeKickPower(game.mem(Emlyn.COMPUTER_KICK_POWER));
   }

   private void storeKickPower(int power) {
      code.at(0xD2E5);
      game.cells.set(Emlyn.KICK_POWER, power);
      game.match.endTurn(0xD2E8);
   }
}
