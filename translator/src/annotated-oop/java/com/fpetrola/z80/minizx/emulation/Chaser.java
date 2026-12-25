package com.fpetrola.z80.minizx.emulation;

import java.util.OptionalInt;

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
      if (!code.branch(0xCCC5, game.cells.get(Emlyn.OPTION_PRACTISE) == 0)) {
         if (code.branch(0xCCCA, !chaser.inFirstTeam(0xCCC7))) {
            chaser.standStill();
            return;
         }
      }
      Player holder = game.ball.holder();
      if (code.branch(0xCCD5, holder == game.match.inTurn(0xCCD1))) {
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
      geometry.copyA(0xCCE5, chaser);
      if (code.branch(0xCCEF, !type.before(Entity.Role.PLACE_BALL) && type.before(Entity.Role.FREE_KICK))) {
         game.restart.leaveArea(chaser);
         return;
      }
      code.branch(0xCCEB, type.before(Entity.Role.PLACE_BALL));
      if (type.equals(Entity.Role.PENALTY)) {
         OptionalInt line = game.restart.insideArea(0xCCF6, chaser, true);
         code.jump(0xCCF9, 0xC914);
         game.restart.stepOut(chaser, line);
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
      int leader = game.ai.leader();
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
      game.ai.inZone(0xCD24, chaser);
      int zone = game.cells.get(Emlyn.CAMERA_ZONE);
      boolean throwIn = zone != 0 && zone != 4;
      if (!code.branch(0xCD2F, throwIn)) {
         code.branch(0xCD2B, zone == 0);
         freeSlotInEndZone();
      }
      while (true) {
         if (throwIn)
            slotForThrowIn(chaser);
         int offset = game.restart.receiverSlotOffset(Emlyn.RECEIVER_SLOT_OFFSETS);
         int ballY = game.cells.get(Emlyn.BALL_OUT_Y);
         code.at(0xCD77);
         int dy = game.mem(offset);
         if (!code.branch(0xCD78, ballY < 0x80))
            dy = -dy;
         geometry.bY(dy + ballY & 0xFF);
         code.at(0xCD82);
         int dx = (byte) game.mem(offset + 1);
         code.branch(0xCD85, dx >= 0);
         int x = game.cells.get16(Emlyn.BALL_OUT_X);
         geometry.bX(x + dx & 0xFFFF);
         if (!chaser.stoppedAtTarget(0xCD8F)) {
            chaser.steerFromA(0xCD92);
            return;
         }
         if (!laneBlocked(0xCD95, game.ball)) {
            chaser.arrived(0xCD98);
            return;
         }
         code.at(0xCD9B);
         code.call(game.restart::nextSlot);
         code.jump(0xCD9E, 0xCD49);
         throwIn = true;
      }
   }

   /** $CD31: en una punta de la cancha, sortea RECEIVER_SLOT hasta uno de los puestos del lado de adentro (menos de 2 con el extremo derecho a la vista, 6 o mas si no). Deja el cursor en $CD67, con el puesto leido. */
   private void freeSlotInEndZone() {
      while (true) {
         boolean right = game.match.rightEndInView();
         boolean inner = game.restart.receiverSlotBelow(right ? 2 : 6) == right;
         if (code.branch(0xCD38, right) ? code.branch(0xCD42, inner) : code.branch(0xCD3C, inner))
            break;
         code.at(0xCD44);
         code.call(game.restart::nextSlot);
      }
      code.at(0xCD67);
   }

   /** $CD49: en el tiro libre (0xCB) sortea RECEIVER_SLOT hasta uno de su lado (4 o mas para el equipo sin el bit 7, menos de 4 para el otro). Deja el cursor en $CD67, con el puesto leido. */
   private void slotForThrowIn(Player chaser) {
      while (true) {
         if (code.branch(0xCD4E, !game.match.state(0xCD49).equals(Match.State.FREE_KICK)))
            break;
         boolean high = !game.restart.receiverSlotBelow(4);
         code.push(0xCD55);
         boolean bit7 = chaser.identity(0xCD56).isLeft();
         code.pop(bit7 ? 0xCD64 : 0xCD5C);
         if (bit7 != high) {
            if (bit7)
               code.at(0xCD65);
            else
               code.jump(0xCD5D, 0xCD67);
            break;
         }
         code.at(0xCD5F);
         code.call(game.restart::nextSlot);
      }
      code.at(0xCD67);
   }

   /** $CDA0: POSITION_B = el arco rival + CORNER_SLOT_OFFSETS[RECEIVER_SLOT] (la X espejada, CPL, si el arco esta a la derecha), y conduce. */
   private void nearAttackedGoal(Player chaser) {
      geometry.attackedGoalAsB(0xCDA0, chaser);
      code.at(0xCDA3);
      int offset = game.restart.receiverSlotOffset(Emlyn.CORNER_SLOT_OFFSETS);
      int y = geometry.bY();
      code.at(0xCDB1);
      y = y + game.mem(offset) & 0xFF;
      geometry.bY(y);
      boolean right = game.cells.get(Emlyn.POSITION_B + 1) != 0;
      code.at(0xCDBA);
      int dx = game.mem(offset + 1);
      if (!code.branch(0xCDBB, !right))
         dx = ~dx;
      int x = geometry.bX();
      geometry.bX(x + dx & 0xFFFF);
      chaser.steer(0xCDC7);
   }

   /** $CE1B: con el patear en curso o el disparo apretado mantiene el rumbo; si no, intercepta. */
   private void chase(Player chaser) {
      if (code.branch(0xCE1F, chaser.actionTimer() != 0) || !code.branch(0xCE26, !chaser.joystick(0xCE21).isFire()))
         holdHeading(chaser);
      else if (!intercept(chaser))
         chaser.steerMeasured(0xCEE4);
   }

   /** $CE28: el joystick apunta en ENTITY_DIRECTION. */
   private void holdHeading(Player chaser) {
      chaser.set(Emlyn.ENTITY_JOYSTICK, Entity.Joystick.toward(game, 0xCE2B, chaser.direction()));
      game.match.endTurn(0xCE31);
   }

   /**
    * $CE34: corre al punto donde va a estar la pelota (POSITION_B adelantada segun la distancia y la velocidad de la pelota). Ya mirando hacia ahi y cerca, la disputa:
    * barrida si la pelota viene baja y no de frente, volea si viene a media altura y por el costado que corresponde, salto si viene alta hacia el. Devuelve si la disputo; si no, falta conducir hacia ese punto.
    */
   private boolean intercept(Player chaser) {
      int heading = chaser.direction();
      geometry.workDirection(heading);
      geometry.copyA(0xCE3A, chaser);
      int toBall = geometry.measureDirection(0xCE3D);
      game.cells.set(Emlyn.DIRECTION_TO_BALL_OPERAND, toBall);
      geometry.measureDistance(0xCE43);
      int lead = geometry.distanceHigh();
      if (!code.branch(0xCE4C, lead != 0)) {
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
      if (geometry.distanceHigh() != 0)
         return remeasure(0xCE7F);
      code.at(0xCE81);
      int height = code.call(0xBD9E, game.ball::heightClass);
      game.cells.set(BALL_HEIGHT_CLASS, height);
      if (code.branch(0xCE87, height == 0))
         return jumpToHighBall(chaser);
      int before = geometry.distanceLow();
      if (before >= 0x14)
         return remeasure(0xCE8F);
      game.cells.set(Emlyn.SCRATCH_VALUE, before);
      int toTarget = geometry.measureDirection(0xCE94);
      if (game.cells.get(Emlyn.WORK_DIRECTION) != toTarget) {
         chaser.steerMeasured(0xCE9C);
         return true;
      }
      geometry.measureDistance(0xCE9F);
      before = game.cells.get(Emlyn.SCRATCH_VALUE);
      int closer = geometry.distanceLow() - before;
      if (closer < 0)
         return code.no(0xCEAA, 0xCEE4);
      if (closer >= 4)
         return code.no(0xCEAE, 0xCEE4);
      if (!code.branch(0xCEB4, game.ball.isLoose(0xCEB0))) {
         Entity.Identity owner = game.ix().identity(0xCEB6);
         if (owner.sameTeam(chaser.identity(0xCEB9)))
            return code.no(0xCEBC, 0xCEE4);
      }
      if (game.cells.get(Emlyn.BALL_TOUCH_COOLDOWN) >= 2)
         return code.no(0xCEC4, 0xCEE4);
      int ballHeading = game.cells.get(Emlyn.BALL_DIRECTION);
      if (game.cells.get(Emlyn.WORK_DIRECTION) == ballHeading)
         return code.no(0xCECE, 0xCEE4);
      if (code.branch(0xCED4, game.cells.get(BALL_HEIGHT_CLASS) < 0x80))
         return volley(chaser);
      if ((game.cells.get(Emlyn.WORK_DIRECTION) ^ ballHeading) == 0x40)
         return code.no(0xCEDD, 0xCEE4);
      code.jump(0xCEDF, 0xCF03);
      return slide(chaser);
   }

   /** $CE57: el adelanto se achica a la mitad con la pelota lenta y a un cuarto con la muy lenta; tope 15. */
   private int leadBySpeed(int lead) {
      int speed = game.cells.get(Emlyn.BALL_SPEED);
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
      boolean low = geometry.aY() >= 0x72;
      int heading = game.cells.get(Emlyn.WORK_DIRECTION);
      if (!low) {
         if (heading < 0x20)
            return code.no(0xCEF3, 0xCEE4);
         if (heading >= 0x70)
            return code.no(0xCEF7, 0xCEE4);
         code.jump(0xCEF9, 0xCF03);
      } else {
         code.jump(0xCEEF, 0xCEFB);
         if (!code.branch(0xCEFD, heading < 0x30) && code.branch(0xCF01, heading < 0x60))
            return false;
      }
      return slide(chaser);
   }

   /** $CF03: rapido y con la pelota rapida, aprieta el disparo con el joystick hacia arriba ($11). */
   private boolean slide(Player chaser) {
      if (chaser.speed() < 0x40)
         return code.no(0xCF08, 0xCEE4);
      if (game.cells.get(Emlyn.BALL_SPEED) < 0x50)
         return code.no(0xCF0F, 0xCEE4);
      return pressFire(chaser);
   }

   private boolean pressFire(Player chaser) {
      chaser.set(Emlyn.ENTITY_JOYSTICK, 0x11);
      game.match.endTurn(0xCF15);
      return true;
   }

   /** $CF18: la pelota alta viene derecho hacia el (BALL_DIRECTION opuesta a la direccion hacia ella, releida del operando $CF19), casi de frente y cerca: salta. */
   private boolean jumpToHighBall(Player chaser) {
      int toBall = game.cells.get(Emlyn.DIRECTION_TO_BALL_OPERAND);
      if (game.cells.get(Emlyn.BALL_DIRECTION) != (toBall ^ Entity.HALF_TURN))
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
      geometry.measureDirection(0xCEE1);
      return false;
   }

   /**
    * $CF39: con la pelota. Mientras carga el disparo lo mantiene; una gambeta en curso se termina; parado decide segun la zona de la camara:
    * en la propia despeja hacia arriba si ya mira para alla y va rapido, si no corre al arco; en el area rival remata; en el resto pasa o empuja.
    */
   private void carry(Player chaser) {
      if (!code.branch(0xCF3E, !chaser.joystick(0xCF39).hasFireBit())) {
         if (chaser.actionTimer() != 0) {
            game.match.endTurn(0xCF44);
            return;
         }
         code.jump(0xCF47, 0xCE28);
         holdHeading(chaser);
         return;
      }
      if (!code.branch(0xCF4E, chaser.get(Emlyn.ENTITY_QUICK_TURN) >= 0x80)) {
         if (code.branch(0xCF54, chaser.get(Emlyn.ENTITY_SIDESTEP) == 0)) {
            decide(chaser);
            return;
         }
      }
      chaser.set(Emlyn.ENTITY_SIDESTEP, 0);
      chaser.releaseJoystick();
      game.match.endTurn(0xCF5E);
   }

   private void decide(Player chaser) {
      if (code.branch(0xCF65, chaser.get(Emlyn.ENTITY_ACTION) != 0)) {
         game.match.endTurn(0xCF5E);
         return;
      }
      game.ai.inZone(0xCF67, chaser);
      if (code.branch(0xCF6E, game.cells.get(Emlyn.CAMERA_ZONE) != 0)) {
         attack(chaser);
         return;
      }
      boolean leftward = game.ball.lastTouch(0xCF70).isLeft();
      code.branch(0xCF76, !leftward);
      int upfield = leftward ? Entity.LEFT : Entity.RIGHT;
      if (upfield != chaser.direction()) {
         runAtGoal(chaser, 0xCF7D);
         return;
      }
      game.ai.aimKick(upfield);
      if (chaser.speed() < 0x30) {
         runAtGoal(chaser, 0xCF87);
         return;
      }
      code.jump(0xCF8B, 0xD29D);
      kick(chaser, 0x18);
   }

   private void runAtGoal(Player chaser, int jumpAt) {
      code.jump(jumpAt, 0xCF8E);
      geometry.attackedGoalAsB(0xCF8E, chaser);
      chaser.steer(0xCF91);
   }

   /** $CF94: en el area rival remata al arco con 10 mas de fuerza; en el resto pasa al companero elegido (PASS_TARGET con el bit 7) o busca uno. */
   private void attack(Player chaser) {
      int heading = chaser.direction();
      geometry.workDirection(heading);
      geometry.copyA(0xCF9A, chaser);
      if (game.cells.get(Emlyn.CAMERA_ZONE) != 4) {
         int target = game.ai.passTarget();
         if (!code.branch(0xCFBF, target < 0x80))
            passTo(chaser, target);
         else if (!forwardPass(chaser))
            rivalInFront(chaser);
         return;
      }
      chaser.aimAtGoal(0xCFA4);
      code.jump(0xCFB0, 0xCFEA);
      kickWhenFacing(chaser);
   }

   /** $CFC2: apunta el pase a la entidad target & 7, adelantado segun la distancia (tope 15). */
   private void passTo(Player chaser, int target) {
      geometry.copyB(0xCFC7, game.asIX(0xCFC4, target));
      geometry.measureDeltas(0xCFCA);
      geometry.measureDistance(0xCFCD);
      code.at(0xCFD0);
      int lead = 0x0F;
      if (!code.branch(0xCFD4, geometry.distanceHigh() != 0)) {
         lead = geometry.distanceLow() >> 4;
         code.jump(0xCFE3, 0xCFE7);
      }
      chaser.aimKick(0xCFE7, lead);
      kickWhenFacing(chaser);
   }

   /** $CFEA: patea cuando mira a menos de 0x20 de COMPUTER_KICK_DIRECTION; si no, gira conduciendo. */
   private void kickWhenFacing(Player chaser) {
      int aim = game.ai.kickAim();
      int heading = chaser.direction();
      int off = aim - heading & 0xFF;
      if (!code.branch(0xCFF0, aim >= heading))
         off = -off & 0xFF;
      if (off >= 0x20) {
         chaser.steerFromA(0xCFF6);
         return;
      }
      game.ai.passTarget(0);
      code.jump(0xCFFE, 0xD2A0);
      kickType(chaser);
   }

   /** $D001: el apoyo adelantado del mismo equipo, si esta adelante, con suerte, 1 de cada 2 y con el camino libre, es el destino del pase. Devuelve si pasa. */
   private boolean forwardPass(Player chaser) {
      code.at(0xD001);
      if (findRole(0xD003, Entity.Role.SUPPORT_AHEAD))
         return code.no(0xD006, 0xD05E);
      geometry.copyB(0xD009, game.ix());
      int x = geometry.aX();
      boolean behind = x < geometry.bX();
      code.push(0xD016);
      boolean leftward = game.ball.lastTouch(0xD017).isLeft();
      code.pop(leftward ? 0xD022 : 0xD01D);
      if (leftward == behind)
         return code.no(leftward ? 0xD023 : 0xD01E, 0xD05E);
      code.at(0xD025);
      if (luck(chaser))
         return code.no(0xD028, 0xD05E);
      code.at(0xD02A);
      if ((game.R() & 1) != 0)
         return code.no(0xD02D, 0xD05E);
      if (laneBlocked(0xD02F, game.ix()))
         return code.no(0xD032, 0xD05E);
      choosePass(chaser);
      return true;
   }

   /** CALL $D639 (o $D635, si es la pelota) en call: entre POSITION_A y target, que esta en IX, hay un rival mas cerca y en la misma de las 8 direcciones. */
   private boolean laneBlocked(int call, Entity target) {
      code.at(call);
      return code.call(target == game.ball ? 0xD635 : 0xD639, () -> {
         if (target == game.ball) {
            code.at(0xD635);
            game.ball.asIX();
         }
         geometry.copyB(0xD639, target);
         int lane = geometry.measureDirection(0xD63C);
         game.cells.set(Emlyn.LANE_DIRECTION_OPERAND, lane);
         geometry.measureDistance(0xD642);
         geometry.distanceToBeat();
         code.push(0xD64B);
         code.at(0xD64F);
         game.IX(Emlyn.ENTITIES + 6);
         boolean blocked = false;
         for (int b = 7; b > 0 && !blocked; ) {
            Entity.Identity holder = game.ball.lastTouch(0xD653);
            if (!code.branch(0xD659, holder.sameTeam(game.ix().identity(0xD656)))) {
               geometry.copyB(0xD65C, game.ix());
               int toRival = geometry.measureDirection(0xD65F);
               blocked = !code.branch(0xD664, toRival != game.cells.get(Emlyn.LANE_DIRECTION_OPERAND)) && !code.branch(0xD669, !geometry.measureDistance(0xD666));
            }
            if (!blocked) {
               code.at(0xD66F);
               game.IX(game.IX() - 1);
               code.djnz(b--, 0xD671, 0xD653);
            }
         }
         code.pop(0xD675);
         game.IX(target.base);
         code.exit(0xD679);
         return blocked;
      });
   }

   private void choosePass(Player chaser) {
      int target = game.cells.get(Emlyn.SCRATCH_ENTITY) | 0x80;
      game.ai.passTarget(target);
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
               game.cells.set(Emlyn.SCRATCH_ENTITY, b);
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
      game.cells.set(Emlyn.MIN_DISTANCE + 1, 0xFF);
      game.cells.set(Emlyn.CHOSEN_ENTITY, 0xFF);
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
      if (code.branch(0xD0A8, game.cells.get(Emlyn.CHOSEN_ENTITY) < 0x80) && (sidestep(chaser) || tryPasses(chaser)))
         return;
      if (!pushAhead(chaser))
         runAtGoal(chaser, 0xD0B8);
   }

   /** $D075: el rival en IX viene de frente (su rumbo es el opuesto a la direccion hacia el) y esta cerca; si es el mas cercano hasta ahora, queda en CHOSEN_ENTITY. Devuelve si vino de frente. */
   private boolean headOn(int b) {
      geometry.copyB(0xD075, game.ix());
      int toRival = geometry.measureDirection(0xD078);
      if ((toRival ^ Entity.HALF_TURN) != game.ix().direction())
         return false;
      if (!code.branch(0xD087, geometry.deltaY() >= 0x0E)) {
         if (!code.branch(0xD08D, geometry.deltaXHigh() != 0)) {
            if (!code.branch(0xD094, geometry.deltaXLow() >= 0x16)) {
               if (!code.branch(0xD099, !geometry.measureDistance(0xD096))) {
                  game.cells.set(Emlyn.CHOSEN_ENTITY, b - 1);
               }
            }
         }
      }
      return true;
   }

   /** $D0AB: mirando al arco rival, con PUSH_AHEAD_CHANCE (operando $D0C3) y rapido, patea suave hacia adelante. Devuelve si pateo. */
   private boolean pushAhead(Player chaser) {
      boolean leftward = game.ball.lastTouch(0xD0AB).isLeft();
      int heading = chaser.direction();
      if (code.branch(0xD0B2, leftward)) {
         if (heading != Entity.LEFT)
            return code.no(0xD0BD, 0xD0B8);
      } else if (!code.branch(0xD0B6, heading == Entity.RIGHT))
         return false;
      code.at(0xD0BF);
      int random = game.R();
      if (((random << 1 | random >> 7) & 0xFF) >= game.cells.get(Emlyn.PUSH_AHEAD_CHANCE))
         return code.no(0xD0C4, 0xD0B8);
      if (chaser.speed() < 0x20)
         return code.no(0xD0CB, 0xD0B8);
      heading = chaser.direction();
      game.ai.aimKick(heading);
      code.jump(0xD0D5, 0xD29D);
      kick(chaser, 1);
      return true;
   }

   /** $D0D8: con suerte y rapido, si el rival esta dentro de SIDESTEP_RANGE de su rumbo, gambetea 0x20 a un lado al azar. Devuelve si lo hizo. */
   private boolean sidestep(Player chaser) {
      code.at(0xD0D8);
      if (luck(chaser))
         return code.no(0xD0DB, 0xD132);
      if (chaser.speed() < 0x40)
         return code.no(0xD0E2, 0xD132);
      geometry.measureDeltas(0xD0E4);
      int range = Emlyn.SIDESTEP_RANGE + (chaser.direction() >> 3 & 6);
      int dx = geometry.deltaXLow();
      code.at(0xD0F9);
      if (dx >= game.mem(range))
         return code.no(0xD0FA, 0xD132);
      int dy = geometry.deltaY();
      code.at(0xD100);
      if (dy >= game.mem(range + 1))
         return code.no(0xD101, 0xD132);
      code.at(0xD103);
      int side = 0x20;
      if (!code.branch(0xD108, (game.R() & 1) != 0))
         side = 0xE0;
      Entity.Joystick aside = Entity.Joystick.toward(game, 0xD10F, side + chaser.direction());
      chaser.set(Emlyn.ENTITY_JOYSTICK, aside);
      chaser.set(Emlyn.ENTITY_SIDESTEP, aside);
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
         boolean free = !laneBlocked(at + 8, game.ix());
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
         if (code.branch(0xD16A, random < chaser.speed())) {
            code.exit(0xD177);
            return false;
         }
         if (!code.branch(0xD16E, random >= game.cells.get(Emlyn.SKILL_LUCK_LIMIT)) && random >= 0x80) {
            code.exit(0xD177);
            return false;
         }
         code.exit(0xD175);
         return true;
      });
   }

   /** $D29D: COMPUTER_KICK_POWER = power y patea. */
   private void kick(Player chaser, int power) {
      game.cells.set(Emlyn.COMPUTER_KICK_POWER, power);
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
      game.cells.set(Emlyn.KICK_TYPE, type);
      code.at(0xD2B5);
      int level = 10;
      if (!code.branch(0xD2BC, game.mem(Emlyn.OPTION_GAME_MODE) == 3)) {
         level = game.cells.get(Emlyn.OPTION_SKILL_LEVEL);
      }
      int skill = level - 1 & 0xFF;
      int power = game.cells.get(Emlyn.COMPUTER_KICK_POWER);
      if (power < skill)
         code.jump(0xD2C7, 0xD2DE);
      else if (!code.branch(0xD2C9, power == skill)) {
         int count = 0xFF;
         for (int rest = power - skill + 2 & 0xFF; ; rest -= 3) {
            count = count + 1 & 0xFF;
            if (!code.branch(0xD2D2, rest >= 3))
               break;
         }
         chaser.actionTimer(count);
         chaser.set(Emlyn.ENTITY_JOYSTICK, 0x10);
         code.jump(0xD2DC, 0xD2E5);
         storeKickPower(skill);
         return;
      }
      chaser.releaseJoystick();
      storeKickPower(game.cells.get(Emlyn.COMPUTER_KICK_POWER));
   }

   private void storeKickPower(int power) {
      game.cells.set(Emlyn.KICK_POWER, power);
      game.match.endTurn(0xD2E8);
   }
}
