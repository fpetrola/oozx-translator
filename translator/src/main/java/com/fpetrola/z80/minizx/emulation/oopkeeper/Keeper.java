package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * El arquero (la entidad con numero de jugador 0): atajada ($BBBC), turno sin rol ($D6E3) y turno con la pelota ($D244).
 * Cada code.at(direccion) cobra el codigo original hasta esa instruccion; lo que sigue es su efecto.
 */
class Keeper extends Entity {
   /** Por donde sigue el turno de la entidad en el codigo del juego que no se toco. */
   enum Turn { END, BRAKE, STEER, RESUME_PLAY, RUN_TO_TARGET, UNASSIGNED }

   private final Z80Code code;
   private final Ball ball;
   private final Match match;
   private final Geometry geometry;

   Keeper(Emlyn game, int base) {
      super(game, base);
      code = game.code;
      ball = game.ball;
      match = game.match;
      geometry = game.geometry;
   }

   /** La pelota le pasa por arriba, le llega a las manos (la agarra o la desvia) o le pega en el cuerpo, segun su altura sobre el y KEEPER_REACH_HEIGHTS de su accion. */
   void tryToSave() {
      code.at(0xBBD0);
      game.wMem(Emlyn.SCRATCH_ENTITY, index());
      code.at(0xBBD3);
      ball.asIX();
      code.at(0xBBD7);
      geometry.copyB();
      code.at(0xBBDA);
      Action action = action();
      if (!action.atLeast(Action.READY)) {
         code.exit(0xBBDF);
         return;
      }
      code.at(0xBBEA);
      int ballHeight = ball.height();
      code.at(0xBBED);
      int above = ballHeight - height();
      if (above >= 0)
         code.jump(0xBBF0, 0xBBF4);
      else
         above = 0;
      int reach = Emlyn.KEEPER_REACH_HEIGHTS + tableRow(action, Action.READY);
      if (above >= game.mem(reach)) {
         code.exit(0xBBF5);
         return;
      }
      if (above < game.mem(reach + 1)) {
         code.jump(0xBBF8, 0xBC63);
         blockWithBody();
      } else
         saveWithHands();
   }

   /** Fila de dos bytes en una tabla por accion que empieza en la accion first; como el RLCA original, tambien para una accion anterior a first. */
   private int tableRow(Action action, Action first) {
      int offset = action.ordinal() - first.ordinal() & 0xFF;
      return (offset << 1 | offset >> 7) & 0xFF;
   }

   private void saveWithHands() {
      code.at(0xBBFD);
      game.wMem16(Emlyn.SCRATCH_VALUE, 0x0403, 0);
      code.at(0xBC03);
      geometry.direction(0);
      code.at(0xBC06);
      if (code.call(0xBCAE, this::ballWithinReach)) {
         code.jump(0xBC09, 0xBC16);
         holdOrDeflect();
         return;
      }
      code.at(0xBC0B);
      Action action = action();
      if (action == Action.CROUCH) {
         code.exit(0xBC10);
         return;
      }
      if (!action.atLeast(Action.STRETCH)) {
         code.exit(0xBC13);
         return;
      }
      code.jump(0xBC14, 0xBC63);
      blockWithBody();
   }

   /** Agachado o ya estirado la agarra siempre; parado, saltando o empezando a volar, segun el bit 0 de R. */
   private void holdOrDeflect() {
      code.at(0xBC16);
      Action action = action();
      if (action == Action.CROUCH)
         code.jump(0xBC1B, 0xBC26);
      else if (action.atLeast(Action.STRETCH))
         code.jump(0xBC1F, 0xBC26);
      else {
         code.at(0xBC21);
         if ((game.R() & 1) != 0) {
            code.jump(0xBC24, 0xBC3F);
            deflect();
            return;
         }
      }
      code.at(0xBC28);
      releaseJoystick();
      code.at(0xBC2B);
      ball.clearKickPower();
      code.at(0xBC2E);
      becomeKeeperWithBall();
      code.at(0xBC32);
      int me = game.mem(Emlyn.SCRATCH_ENTITY);
      code.at(0xBC35);
      ball.heldBy(me);
      code.at(0xBC3A);
      match.keeperHoldsBall();
      code.jump(0xBC3D, 0xBC9D);
      touchedBall();
   }

   /** Parado o saltando la pelota sube y pierde 16 de velocidad; volando sale a 45 grados y pierde 32. */
   private void deflect() {
      code.at(0xBC3F);
      if (!action().atLeast(Action.DIVE)) {
         code.at(0xBC48);
         ball.jumpPhase(11);
         code.at(0xBC4B);
         int slowed = ball.speed() - 16;
         code.jump(0xBC50, 0xBC8D);
         slowBall(slowed);
         return;
      }
      code.jump(0xBC44, 0xBC52);
      code.at(0xBC54);
      int turn = 0xE0;
      if ((action().ordinal() & 1) != 0) {
         code.jump(0xBC59, 0xBC5D);
         turn = 0x20;
      }
      code.at(0xBC5D);
      int direction = ball.direction() + turn;
      code.jump(0xBC61, 0xBC83);
      rebound(direction);
   }

   private void blockWithBody() {
      code.at(0xBC63);
      int box = Emlyn.KEEPER_REACH_BOX + tableRow(action(), Action.READY);
      code.at(0xBC73);
      game.wMem16(Emlyn.SCRATCH_VALUE, game.mem16(box, 0), 0);
      code.at(0xBC79);
      geometry.direction(25);
      code.at(0xBC7C);
      if (!code.call(0xBCAE, this::ballWithinReach)) {
         code.exit(0xBC7F);
         return;
      }
      code.at(0xBC80);
      rebound(ball.randomReboundDirection());
   }

   private void rebound(int direction) {
      code.at(0xBC85);
      ball.direction(direction & 0x78);
      code.at(0xBC88);
      slowBall(ball.speed() - 32);
   }

   private void slowBall(int slowed) {
      int speed = 32;
      if (slowed < 0)
         code.jump(0xBC8D, 0xBC93);
      else if (slowed >= 32) {
         code.jump(0xBC91, 0xBC95);
         speed = slowed;
      }
      code.at(0xBC95);
      ball.speed(speed);
      code.at(0xBC9A);
      ball.setLoose();
      touchedBall();
   }

   private void touchedBall() {
      code.at(0xBC9D);
      int identity = identity();
      code.at(0xBCA0);
      ball.lastTouch(identity);
      code.at(0xBCA5);
      ball.touchCooldown(5);
      code.at(0xBCAA);
      ball.postReboundCooldown(2);
      code.at(0xBCAD);
   }

   /** $BCAE: la pelota (posicion B) esta en la caja de SCRATCH_VALUE (ancho, alto) desde el punto de KEEPER_HAND_OFFSETS de su accion y direccion; DIRECTION_TO_TARGET elige manos (0) o cuerpo (25). */
   private boolean ballWithinReach() {
      code.at(0xBCAE);
      geometry.copyA();
      code.at(0xBCB1);
      int row = action().ordinal() - Action.JUMP.ordinal();
      if (row >= 0)
         code.jump(0xBCB6, 0xBCBB);
      else
         row = 0;
      if (row != 7)
         code.jump(0xBCBD, 0xBCC1);
      else
         row = 0;
      code.at(0xBCC2);
      int facing = direction();
      int facingRow = game.mem(Emlyn.KEEPER_FACING_ROWS + ((facing >> 4 | facing << 4) & 0xFF));
      code.at(0xBCD8);
      int point = Emlyn.KEEPER_HAND_OFFSETS + (row * 5 + facingRow + geometry.direction() & 0xFF);
      code.at(0xBCDE);
      game.push(point);
      int offsetX = (byte) game.mem(point);
      if (offsetX >= 0)
         code.jump(0xBCE2, 0xBCE5);
      code.at(0xBCE6);
      int pointX = geometry.aX() - (offsetX & 0xFFFF);
      code.at(0xBCEC);
      int dx = geometry.bX() - (pointX & 0xFFFF) - (pointX < 0 ? 1 : 0) & 0xFFFF;
      code.at(0xBCF4);
      game.pop();
      if (dx > 0xFF)
         return outOfReach(0xBCF5);
      code.at(0xBCFA);
      if (dx >= game.mem(Emlyn.SCRATCH_VALUE))
         return outOfReach(0xBCFB);
      code.at(0xBD01);
      int pointY = geometry.aY() - game.mem(point + 50);
      code.at(0xBD06);
      int dy = geometry.bY() - pointY & 0xFF;
      code.at(0xBD0D);
      if (dy >= game.mem(Emlyn.SCRATCH_VALUE + 1))
         return outOfReach(0xBD0E);
      code.at(0xBD11);
      return true;
   }

   private boolean outOfReach(int jumpAt) {
      code.jump(jumpAt, 0xBD12);
      code.at(0xBD13);
      return false;
   }

   /** $D6E3: turno de una entidad sin rol. Solo actua el arquero: termina la accion en curso, queda en guardia si la pelota viaja a su arco, reacciona si la tiene cerca o se ubica frente al arco. */
   Turn guardGoal() {
      code.enter(0xD6E3);
      code.at(0xD6E3);
      if (!isKeeper())
         return endTurn(0xD6E8);
      if (landedFromJump()) {
         code.at(0xD6FF);
         action(Action.READY);
         return endTurn(0xD703);
      }
      code.at(0xD706);
      Action action = action();
      if (action == Action.CROUCH)
         return endTurn(0xD70B, 0xD703);
      if (action.atLeast(Action.STRETCH))
         return finishAction();
      code.jump(0xD70F, 0xD72A);
      if (action.atLeast(Action.DIVE))
         return stretchDive();
      code.jump(0xD72C, 0xD740);
      if (action == Action.JUMP)
         return endTurn(0xD742, 0xD703);
      code.at(0xD744);
      int state = match.state();
      if (ballInDispute(state))
         return watchBall();
      code.at(0xD755);
      action(Action.RUN);
      return endTurn(0xD759);
   }

   private Turn endTurn(int jumpAt) {
      code.exit(jumpAt);
      return Turn.END;
   }

   private Turn endTurn(int jumpAt, int through) {
      code.jump(jumpAt, through);
      return endTurn(through);
   }

   private boolean no(int jumpAt, int target) {
      code.jump(jumpAt, target);
      return false;
   }

   private boolean landedFromJump() {
      code.at(0xD6EB);
      if (height() != 0)
         return no(0xD6EF, 0xD706);
      code.at(0xD6F1);
      if (jumpPhase() < 20)
         return no(0xD6F6, 0xD706);
      code.at(0xD6F8);
      return action() == Action.JUMP || no(0xD6FD, 0xD706);
   }

   /** Estirado, saque o cabezazo: al vencer el temporizador vuelve a correr (tras el saque) o a en guardia. */
   private Turn finishAction() {
      code.at(0xD711);
      if (actionTimer() != 0)
         return endTurn(0xD715, 0xD703);
      code.at(0xD717);
      Action next = Action.RUN;
      if (action() == Action.PUNT)
         code.jump(0xD720, 0xD724);
      else {
         code.jump(0xD71C, 0xD722);
         next = Action.READY;
      }
      code.at(0xD724);
      action(next);
      return endTurn(0xD727);
   }

   /** Volando: cuando al temporizador le quedan menos de 13 pasa a estirado (accion + 2) y se desplaza otro tramo. */
   private Turn stretchDive() {
      code.at(0xD72E);
      if (actionTimer() >= 13)
         return endTurn(0xD733, 0xD703);
      code.at(0xD735);
      Action stretched = Action.values()[action().ordinal() + 2];
      code.at(0xD73A);
      action(stretched);
      code.jump(0xD73D, 0xD894);
      return shiftForDive();
   }

   /** En juego, salvo saque de arco y arquero con la pelota (reanudaciones 8 a 10). */
   private boolean ballInDispute(int matchState) {
      if ((matchState & 0x80) == 0)
         return no(0xD748, 0xD755);
      int restart = matchState & 15;
      if (restart >= 11)
         return !no(0xD74F, 0xD75C);
      return restart < 8 && !no(0xD753, 0xD75C);
   }

   private Turn watchBall() {
      code.at(0xD75C);
      boolean rightEnd = match.rightEndInView();
      code.at(0xD760);
      Action stance = ballComesToGoal(rightEnd, ball.direction()) ? Action.READY : Action.RUN;
      if (stance == Action.RUN)
         code.jump(0xD774, 0xD778);
      code.at(0xD778);
      stance(stance);
      if (stance == Action.RUN) {
         code.jump(0xD77C, 0xD8BA);
         return takePosition();
      }
      code.at(0xD77F);
      if ((match.state() & 15) != 0)
         return keepPosition(0xD784);
      code.at(0xD786);
      if (computerControlled())
         code.jump(0xD789, 0xD7B7);
      else {
         code.at(0xD78C);
         if (!match.autoGoalie())
            return reactOnFire();
         code.jump(0xD790, 0xD7B7);
      }
      code.at(0xD7B7);
      geometry.copyA();
      code.at(0xD7BA);
      ball.asIX();
      code.at(0xD7BE);
      geometry.copyB();
      code.at(0xD7C1);
      geometry.measureDeltas();
      code.at(0xD7C4);
      geometry.measureDistance();
      code.at(0xD7C7);
      if (geometry.distanceHigh() != 0)
         return keepPosition(0xD7CB);
      code.at(0xD7CD);
      if (geometry.distanceLow() >= 24)
         return keepPosition(0xD7D2);
      return reactToBall();
   }

   /** Hacia el fondo que se ve: en el izquierdo rumbo 0 o de 0x50 en adelante; en el derecho menor que 0x40. */
   private boolean ballComesToGoal(boolean rightEnd, int heading) {
      if (rightEnd) {
         code.jump(0xD763, 0xD76E);
         return heading < 0x40 && !no(0xD770, 0xD776);
      }
      if (heading == 0)
         return !no(0xD766, 0xD776);
      if (heading >= 0x50)
         return !no(0xD76A, 0xD776);
      return no(0xD76C, 0xD772);
   }

   private void stance(Action stance) {
      game.wMem(Emlyn.KEEPER_STANCE, stance.ordinal());
   }

   private Action stance() {
      return Action.values()[game.mem(Emlyn.KEEPER_STANCE)];
   }

   private Turn keepPosition(int jumpAt) {
      code.jump(jumpAt, 0xD7B4);
      code.jump(0xD7B4, 0xD8BA);
      return takePosition();
   }

   private boolean computerControlled() {
      code.call(game::testSkillLimitedEntity);
      return game.flag(128, false);
   }

   /** Sin arquero automatico se tira cuando un humano de su equipo aprieta el disparo: la rutina lo busca por LAST_TOUCH_IDENTITY, que se presta y se devuelve. */
   private Turn reactOnFire() {
      code.at(0xD792);
      int lastTouch = ball.lastTouch();
      code.at(0xD796);
      int identity = identity();
      code.at(0xD799);
      ball.lastTouch(identity);
      code.at(0xD79C);
      code.call(game::testHumanFiresRestart);
      boolean nobodyFires = game.flag(128, false);
      code.at(0xD7A0);
      ball.lastTouch(lastTouch);
      if (nobodyFires) {
         code.jump(0xD7A3, 0xD8BA);
         return takePosition();
      }
      code.at(0xD7A6);
      game.A(7);
      code.at(0xD7A8);
      code.call(game::entityIndexToIX);
      code.at(0xD7AB);
      geometry.copyB();
      code.at(0xD7AE);
      geometry.copyA();
      code.jump(0xD7B1, 0xD7D4);
      return reactToBall();
   }

   /** Si la pelota viene justo hacia el: alta salta, a media altura espera, baja se agacha a tomarla. Si viene cruzada, vuela. */
   private Turn reactToBall() {
      code.at(0xD7D4);
      releaseJoystick();
      code.at(0xD7D8);
      int toBall = geometry.fineDirection();
      code.at(0xD7DB);
      geometry.direction(toBall);
      code.at(0xD7E1);
      if (ball.direction() != (toBall ^ 0x40)) {
         code.jump(0xD7E5, 0xD847);
         return dive();
      }
      code.at(0xD7E7);
      int facing = geometry.direction() & 0x70;
      code.at(0xD7EC);
      direction(facing);
      code.at(0xD7EF);
      speed(0);
      code.at(0xD7F3);
      boolean pastBounceTop = ball.jumpPhase() >= 20;
      code.at(0xD7F8);
      int height = ball.height();
      if (pastBounceTop)
         code.jump(0xD7FB, 0xD807);
      if (height < (pastBounceTop ? 16 : 1)) {
         code.jump(pastBounceTop ? 0xD809 : 0xD7FF, 0xD81A);
         return collectLowBall();
      }
      if (height < (pastBounceTop ? 25 : 11))
         return endTurn(pastBounceTop ? 0xD80D : 0xD803, 0xD817);
      if (!pastBounceTop)
         code.jump(0xD805, 0xD80F);
      code.at(0xD80F);
      jumpPhase(14);
      code.at(0xD813);
      action(Action.JUMP);
      return endTurn(0xD817);
   }

   /** Pelota baja de frente: si viaja horizontal tiene que estar a menos de 2 lineas de su Y (si no, se reubica); se agacha 13 ciclos. */
   private Turn collectLowBall() {
      code.at(0xD81A);
      int heading = ball.direction();
      if (heading == 0x60)
         code.jump(0xD81F, 0xD825);
      if (heading == 0x60 || heading == 0x20) {
         code.at(0xD825);
         int ballY = ball.y();
         code.at(0xD829);
         int offLine = y() - ballY;
         if (offLine >= 0)
            code.jump(0xD82D, 0xD831);
         if (Math.abs(offLine) >= 2) {
            code.jump(0xD833, 0xD8BA);
            return takePosition();
         }
      } else
         code.jump(0xD823, 0xD836);
      code.at(0xD836);
      if (actionTimer() != 0)
         return endTurn(0xD83A, 0xD817);
      code.at(0xD83C);
      actionTimer(13);
      code.at(0xD840);
      action(Action.CROUCH);
      return endTurn(0xD844);
   }

   /** Lado de la volada por el signo y el tamano del angulo entre el rumbo de la pelota y la direccion hacia ella; mira contra la pelota, 20 ciclos (15 si viene baja). */
   private Turn dive() {
      code.at(0xD847);
      int heading = ball.direction();
      code.at(0xD84B);
      int angle = geometry.direction() - heading;
      code.at(0xD84F);
      game.push(angle);
      if (angle >= 0)
         code.jump(0xD850, 0xD854);
      code.at(0xD858);
      game.pop();
      boolean firstSide = angle < 0 != Math.abs(angle) < 0x40;
      if (firstSide)
         code.jump(0xD85E, 0xD862);
      code.at(0xD862);
      action(firstSide ? Action.DIVE : Action.DIVE_OTHER_SIDE);
      code.at(0xD865);
      speed(0);
      code.at(0xD869);
      int facing = (ball.direction() ^ 0x40) & 0x70;
      code.at(0xD870);
      direction(facing);
      code.at(0xD873);
      actionTimer(20);
      code.at(0xD877);
      jumpPhase(17);
      code.at(0xD87B);
      if (ball.height() >= 16)
         code.jump(0xD880, 0xD894);
      else if (lowBall()) {
         code.at(0xD890);
         actionTimer(15);
      }
      return shiftForDive();
   }

   private boolean lowBall() {
      code.at(0xD882);
      if (ball.jumpPhase() >= 20)
         return !no(0xD887, 0xD890);
      code.at(0xD889);
      return ball.height() < 3 || no(0xD88E, 0xD894);
   }

   /** Desplaza al arquero el par (dx, dy) de KEEPER_DIVE_SHIFT de su accion y direccion. */
   private Turn shiftForDive() {
      code.at(0xD894);
      int row = tableRow(action(), Action.DIVE);
      code.at(0xD89B);
      int shift = Emlyn.KEEPER_DIVE_SHIFT + (row | direction() >> 1);
      code.at(0xD8A9);
      int x = game.mem(shift) + xLow() & 0xFF;
      code.at(0xD8AC);
      xLow(x);
      code.at(0xD8B1);
      int y = game.mem(shift + 1) + y() & 0xFF;
      code.at(0xD8B4);
      y(y);
      return endTurn(0xD8B7);
   }

   /** $D8BA: destino frente al arco: la Y del centro mas o menos la diferencia de Y con la pelota (achicada por distancia, tope 15), la X unas unidades delante de la linea. En su lugar queda en la accion de guardia; si no, camina. */
   private Turn takePosition() {
      code.at(0xD8BA);
      geometry.ownGoalAsB();
      code.at(0xD8BD);
      game.A(7);
      code.at(0xD8BF);
      code.call(game::entityIndexToIY);
      code.at(0xD8C2);
      geometry.copyA();
      code.at(0xD8C5);
      game.A(match.entityInTurn());
      code.at(0xD8C8);
      code.call(game::entityIndexToIY);
      code.at(0xD8CB);
      geometry.measureDeltas();
      code.at(0xD8CE);
      boolean loose = ball.isLoose();
      if (!loose)
         code.jump(0xD8D2, 0xD8DD);
      if (!(loose && ballCrosses()))
         shrinkOffsetByDistance();
      code.at(0xD8FE);
      if (geometry.deltaY() <= 15)
         code.jump(0xD8FF, 0xD902);
      else {
         code.at(0xD901);
         geometry.deltaY(15);
      }
      code.at(0xD902);
      int goalY = geometry.bY();
      code.at(0xD906);
      int ballY = geometry.aY();
      code.at(0xD90A);
      int offset = geometry.deltaY();
      if (ballY >= goalY)
         code.jump(0xD90B, 0xD90F);
      else
         offset = -offset;
      code.at(0xD911);
      geometry.bY(offset + goalY & 0xFF);
      code.at(0xD914);
      int advance = -offset - 1 + 13;
      if (attacksLeft()) {
         code.jump(0xD91A, 0xD921);
         advance = offset - 13;
      } else
         code.jump(0xD91F, 0xD923);
      code.at(0xD924);
      int goalX = geometry.bXLow();
      code.at(0xD92A);
      geometry.bXLow(goalX + ((byte) advance >> 1) & 0xFF);
      code.at(0xD92D);
      int facing = direction();
      code.at(0xD930);
      geometry.workDirection(facing);
      code.at(0xD933);
      geometry.copyA();
      code.at(0xD936);
      geometry.measureDirection();
      if (!atTarget()) {
         code.at(0xD956);
         action(Action.RUN);
         code.at(0xD95A);
         return Turn.STEER;
      }
      code.at(0xD94D);
      Action stance = stance();
      code.at(0xD950);
      action(stance);
      code.at(0xD953);
      return Turn.BRAKE;
   }

   /** Pelota suelta que viaja horizontal: no achica la diferencia. */
   private boolean ballCrosses() {
      code.at(0xD8D4);
      return (ball.direction() & 0x38) == 0x20 && !no(0xD8DB, 0xD8F9);
   }

   /** Divide la diferencia de Y por 2 una vez menos que 12 * dx / 256. */
   private void shrinkOffsetByDistance() {
      code.at(0xD8DD);
      int dx = geometry.deltaX();
      code.at(0xD8E0);
      int halvings = (dx * 2 + geometry.deltaX()) * 4 >> 8 & 0xFF;
      if (halvings == 0) {
         code.jump(0xD8EB, 0xD8F9);
         return;
      }
      code.at(0xD8ED);
      int offset = geometry.deltaY();
      code.jump(0xD8F0, 0xD8F4);
      for (int left = halvings; left > 1; left--) {
         code.jump(0xD8F4, 0xD8F2);
         offset >>= 1;
      }
      code.at(0xD8F6);
      geometry.deltaY(offset);
   }

   private boolean atTarget() {
      code.at(0xD939);
      if (geometry.deltaXHigh() != 0)
         return no(0xD93D, 0xD956);
      code.at(0xD93F);
      if (geometry.deltaXLow() >= 2)
         return no(0xD944, 0xD956);
      code.at(0xD946);
      return geometry.deltaY() < 2 || no(0xD94B, 0xD956);
   }

   private boolean busyOrInTheAir() {
      code.at(0xD24B);
      if (actionTimer() != 0)
         return !no(0xD24F, 0xD258);
      code.at(0xD251);
      return height() != 0 || no(0xD255, 0xD25B);
   }

   /** $D244: arquero con la pelota: mientras dura la accion sigue como sin rol; en el suelo mira al campo rival, la retiene 100 ticks y saca largo (accion PUNT, 24 ciclos); al terminar se reanuda el juego. */
   Turn holdBall() {
      code.enter(0xD244);
      code.at(0xD244);
      if (action() == Action.PUNT)
         code.jump(0xD249, 0xD290);
      else {
         if (busyOrInTheAir()) {
            code.at(0xD258);
            return Turn.UNASSIGNED;
         }
         code.at(0xD25B);
         if (match.timerStarted())
            code.jump(0xD25F, 0xD26D);
         else {
            code.at(0xD261);
            action(Action.RUN);
            code.at(0xD264);
            int lastTouch = ball.lastTouch();
            code.at(0xD267);
            match.cameraLead(lastTouch);
            code.at(0xD26A);
            match.startTimer();
         }
         code.at(0xD26D);
         int upfield = 0x60;
         if (!attacksLeft()) {
            code.jump(0xD273, 0xD277);
            upfield = 0x20;
         }
         code.at(0xD277);
         geometry.direction(upfield);
         code.at(0xD27A);
         if (direction() != upfield) {
            code.exit(0xD27D);
            return Turn.BRAKE;
         }
         code.at(0xD282);
         if (!match.timerElapsed(100)) {
            code.exit(0xD285);
            return Turn.BRAKE;
         }
         code.at(0xD288);
         actionTimer(24);
         code.at(0xD28C);
         action(Action.PUNT);
      }
      code.at(0xD290);
      if (actionTimer() == 0) {
         code.exit(0xD294);
         return Turn.RESUME_PLAY;
      }
      code.at(0xD297);
      geometry.attackedGoalAsB();
      code.at(0xD29A);
      return Turn.RUN_TO_TARGET;
   }
}
