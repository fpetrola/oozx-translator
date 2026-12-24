package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * El arquero (la entidad con numero de jugador 0): atajada ($BBBC), turno sin rol ($D6E3) y turno con la pelota ($D244).
 * Cada code.at(direccion) cobra el codigo original hasta esa instruccion; lo que sigue es su efecto.
 */
class Keeper {
   /** Su celda en un campo (Emlyn.cells): en guardia o no. */
   static final int[] CELLS = {Emlyn.KEEPER_STANCE};
   private final Emlyn game;
   private final Z80Code code;
   private final Ball ball;
   private final Match match;
   private final Geometry geometry;

   Keeper(Emlyn game) {
      this.game = game;
      code = game.code;
      ball = game.ball;
      match = game.match;
      geometry = game.geometry;
   }

   /** La pelota le pasa por arriba, le llega a las manos (la agarra o la desvia) o le pega en el cuerpo, segun su altura sobre el y KEEPER_REACH_HEIGHTS de su accion. */
   void tryToSave(Player keeper) {
      code.at(0xBBD0);
      game.wMem(Emlyn.SCRATCH_ENTITY, keeper.index());
      code.at(0xBBD3);
      ball.asIX();
      code.at(0xBBD7);
      geometry.copyB();
      code.at(0xBBDA);
      Entity.Action action = keeper.action();
      if (!action.atLeast(Entity.Action.READY)) {
         code.exit(0xBBDF);
         return;
      }
      code.at(0xBBEA);
      int ballHeight = ball.height();
      code.at(0xBBED);
      int above = ballHeight - keeper.height();
      if (!code.branch(0xBBF0, above >= 0))
         above = 0;
      int reach = Emlyn.KEEPER_REACH_HEIGHTS + tableRow(action, Entity.Action.READY);
      if (above >= game.mem(reach))
         code.exit(0xBBF5);
      else if (code.branch(0xBBF8, above < game.mem(reach + 1))) {
         blockWithBody(keeper);
      } else
         saveWithHands(keeper);
   }

   /** Fila de dos bytes en una tabla por accion que empieza en la accion first; como el RLCA original, tambien para una accion anterior a first. */
   private int tableRow(Entity.Action action, Entity.Action first) {
      int offset = action.ordinal() - first.ordinal() & 0xFF;
      return (offset << 1 | offset >> 7) & 0xFF;
   }

   private void saveWithHands(Player keeper) {
      code.at(0xBBFD);
      game.wMem16(Emlyn.SCRATCH_VALUE, 0x0403, 0);
      code.at(0xBC03);
      geometry.direction(0);
      code.at(0xBC06);
      if (code.branch(0xBC09, code.call(0xBCAE, () -> ballWithinReach(keeper)))) {
         holdOrDeflect(keeper);
         return;
      }
      code.at(0xBC0B);
      Entity.Action action = keeper.action();
      if (action == Entity.Action.CROUCH) {
         code.exit(0xBC10);
         return;
      }
      if (!action.atLeast(Entity.Action.STRETCH)) {
         code.exit(0xBC13);
         return;
      }
      code.jump(0xBC14, 0xBC63);
      blockWithBody(keeper);
   }

   /** Agachado o ya estirado la agarra siempre; parado, saltando o empezando a volar, segun el bit 0 de R. */
   private void holdOrDeflect(Player keeper) {
      code.at(0xBC16);
      Entity.Action action = keeper.action();
      if (action == Entity.Action.CROUCH)
         code.jump(0xBC1B, 0xBC26);
      else if (!code.branch(0xBC1F, action.atLeast(Entity.Action.STRETCH))) {
         code.at(0xBC21);
         if (code.branch(0xBC24, (game.R() & 1) != 0)) {
            deflect(keeper);
            return;
         }
      }
      code.at(0xBC28);
      keeper.releaseJoystick();
      code.at(0xBC2B);
      ball.clearKickPower();
      keeper.role(0xBC2E, Entity.Role.KEEPER_WITH_BALL);
      code.at(0xBC32);
      int me = game.mem(Emlyn.SCRATCH_ENTITY);
      code.at(0xBC35);
      ball.heldBy(me);
      match.state(0xBC3A, Match.State.KEEPER_HOLDS_BALL);
      code.jump(0xBC3D, 0xBC9D);
      touchedBall(keeper);
   }

   /** Parado o saltando la pelota sube y pierde 16 de velocidad; volando sale a 45 grados y pierde 32. */
   private void deflect(Player keeper) {
      code.at(0xBC3F);
      if (!keeper.action().atLeast(Entity.Action.DIVE)) {
         code.at(0xBC48);
         ball.jumpPhase(11);
         code.at(0xBC4B);
         int slowed = ball.speed() - 16;
         code.jump(0xBC50, 0xBC8D);
         slowBall(keeper, slowed);
         return;
      }
      code.jump(0xBC44, 0xBC52);
      code.at(0xBC54);
      int turn = 0xE0;
      if (code.branch(0xBC59, (keeper.action().ordinal() & 1) != 0))
         turn = 0x20;
      code.at(0xBC5D);
      int direction = ball.direction() + turn;
      code.jump(0xBC61, 0xBC83);
      rebound(keeper, direction);
   }

   private void blockWithBody(Player keeper) {
      code.at(0xBC63);
      int box = Emlyn.KEEPER_REACH_BOX + tableRow(keeper.action(), Entity.Action.READY);
      code.at(0xBC73);
      game.wMem16(Emlyn.SCRATCH_VALUE, game.mem16(box, 0), 0);
      code.at(0xBC79);
      geometry.direction(25);
      code.at(0xBC7C);
      if (!code.call(0xBCAE, () -> ballWithinReach(keeper))) {
         code.exit(0xBC7F);
         return;
      }
      code.at(0xBC80);
      rebound(keeper, ball.randomReboundDirection());
   }

   private void rebound(Player keeper, int direction) {
      code.at(0xBC85);
      ball.direction(direction & 0x78);
      code.at(0xBC88);
      slowBall(keeper, ball.speed() - 32);
   }

   private void slowBall(Player keeper, int slowed) {
      int speed = 32;
      if (!code.branch(0xBC8D, slowed < 0) && code.branch(0xBC91, slowed >= 32))
         speed = slowed;
      code.at(0xBC95);
      ball.speed(speed);
      code.at(0xBC9A);
      ball.setLoose();
      touchedBall(keeper);
   }

   private void touchedBall(Player keeper) {
      ball.lastTouch(0xBCA0, keeper.identity(0xBC9D));
      code.at(0xBCA5);
      ball.touchCooldown(5);
      code.at(0xBCAA);
      ball.postReboundCooldown(2);
      code.at(0xBCAD);
   }

   /** $BCAE: la pelota (posicion B) esta en la caja de SCRATCH_VALUE (ancho, alto) desde el punto de KEEPER_HAND_OFFSETS de su accion y direccion; DIRECTION_TO_TARGET elige manos (0) o cuerpo (25). */
   private boolean ballWithinReach(Player keeper) {
      code.at(0xBCAE);
      geometry.copyA();
      code.at(0xBCB1);
      int row = keeper.action().ordinal() - Entity.Action.JUMP.ordinal();
      if (!code.branch(0xBCB6, row >= 0))
         row = 0;
      if (!code.branch(0xBCBD, row != 7))
         row = 0;
      code.at(0xBCC2);
      int facing = keeper.direction();
      int facingRow = game.mem(Emlyn.KEEPER_FACING_ROWS + ((facing >> 4 | facing << 4) & 0xFF));
      code.at(0xBCD8);
      int point = Emlyn.KEEPER_HAND_OFFSETS + (row * 5 + facingRow + geometry.direction() & 0xFF);
      code.at(0xBCDE);
      game.push(point);
      int offsetX = (byte) game.mem(point);
      code.branch(0xBCE2, offsetX >= 0);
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
   void guardGoal(Player keeper) {
      code.enter(0xD6E3);
      code.at(0xD6E3);
      if (!keeper.isKeeper()) {
         match.endTurn(0xD6E8);
         return;
      }
      if (landedFromJump(keeper)) {
         code.at(0xD6FF);
         keeper.action(Entity.Action.READY);
         match.endTurn(0xD703);
         return;
      }
      code.at(0xD706);
      Entity.Action action = keeper.action();
      if (action == Entity.Action.CROUCH) {
         endTurn(0xD70B, 0xD703);
         return;
      }
      if (action.atLeast(Entity.Action.STRETCH)) {
         finishAction(keeper);
         return;
      }
      code.jump(0xD70F, 0xD72A);
      if (action.atLeast(Entity.Action.DIVE)) {
         stretchDive(keeper);
         return;
      }
      code.jump(0xD72C, 0xD740);
      if (action == Entity.Action.JUMP) {
         endTurn(0xD742, 0xD703);
         return;
      }
      if (ballInDispute(match.state(0xD744))) {
         if (!watchBall(keeper))
            takePosition(keeper);
         return;
      }
      code.at(0xD755);
      keeper.action(Entity.Action.RUN);
      match.endTurn(0xD759);
   }

   private void endTurn(int jumpAt, int through) {
      code.jump(jumpAt, through);
      match.endTurn(through);
   }

   private boolean landedFromJump(Player keeper) {
      code.at(0xD6EB);
      if (keeper.height() != 0)
         return code.no(0xD6EF, 0xD706);
      code.at(0xD6F1);
      if (keeper.jumpPhase() < 20)
         return code.no(0xD6F6, 0xD706);
      code.at(0xD6F8);
      return keeper.action() == Entity.Action.JUMP || code.no(0xD6FD, 0xD706);
   }

   /** Estirado, saque o cabezazo: al vencer el temporizador vuelve a correr (tras el saque) o a en guardia. */
   private void finishAction(Player keeper) {
      code.at(0xD711);
      if (keeper.actionTimer() != 0) {
         endTurn(0xD715, 0xD703);
         return;
      }
      code.at(0xD717);
      Entity.Action next = Entity.Action.RUN;
      if (code.branch(0xD71C, !code.branch(0xD720, keeper.action() == Entity.Action.PUNT)))
         next = Entity.Action.READY;
      code.at(0xD724);
      keeper.action(next);
      match.endTurn(0xD727);
   }

   /** Volando: cuando al temporizador le quedan menos de 13 pasa a estirado (accion + 2) y se desplaza otro tramo. */
   private void stretchDive(Player keeper) {
      code.at(0xD72E);
      if (keeper.actionTimer() >= 13) {
         endTurn(0xD733, 0xD703);
         return;
      }
      code.at(0xD735);
      Entity.Action stretched = Entity.Action.values()[keeper.action().ordinal() + 2];
      code.at(0xD73A);
      keeper.action(stretched);
      code.jump(0xD73D, 0xD894);
      shiftForDive(keeper);
   }

   /** En juego, salvo saque de arco y arquero con la pelota (reanudaciones 8 a 10). */
   private boolean ballInDispute(Match.State state) {
      if (code.branch(0xD748, !state.contested()))
         return false;
      Entity.Role restart = state.taker();
      if (!restart.before(Entity.Role.FREE_KICK))
         return !code.no(0xD74F, 0xD75C);
      return restart.before(Entity.Role.PLACE_BALL) && !code.no(0xD753, 0xD75C);
   }

   /** Mira la pelota y reacciona si le toca. Devuelve si termino el turno; si no, le queda ubicarse. */
   private boolean watchBall(Player keeper) {
      code.at(0xD75C);
      boolean rightEnd = match.rightEndInView();
      code.at(0xD760);
      Entity.Action stance = ballComesToGoal(rightEnd, ball.direction()) ? Entity.Action.READY : Entity.Action.RUN;
      code.at(0xD778);
      stance(stance);
      if (code.branch(0xD77C, stance == Entity.Action.RUN))
         return false;
      if (!match.state(0xD77F).taker().equals(Entity.Role.FREE))
         return code.no(0xD784, 0xD7B4);
      code.at(0xD786);
      if (!code.branch(0xD789, computerControlled())) {
         code.at(0xD78C);
         if (!match.autoGoalie())
            return reactOnFire(keeper);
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
         return code.no(0xD7CB, 0xD7B4);
      code.at(0xD7CD);
      if (geometry.distanceLow() >= 24)
         return code.no(0xD7D2, 0xD7B4);
      return reactToBall(keeper);
   }

   /** Hacia el fondo que se ve: en el izquierdo rumbo 0 o de 0x50 en adelante; en el derecho menor que 0x40. */
   private boolean ballComesToGoal(boolean rightEnd, int heading) {
      if (code.branch(0xD763, rightEnd))
         return code.branch(0xD770, heading < 0x40);
      if (heading == 0)
         return !code.no(0xD766, 0xD776);
      if (heading >= 0x50)
         return !code.no(0xD76A, 0xD776);
      return code.no(0xD76C, 0xD772);
   }

   private void stance(Entity.Action stance) {
      game.cells.set(Emlyn.KEEPER_STANCE, stance.ordinal());
   }

   private Entity.Action stance() {
      return Entity.Action.values()[game.cells.get(Emlyn.KEEPER_STANCE)];
   }

   private boolean computerControlled() {
      code.call(game::testSkillLimitedEntity);
      return game.flag(128, false);
   }

   /** Sin arquero automatico se tira cuando un humano de su equipo aprieta el disparo: la rutina lo busca por LAST_TOUCH_IDENTITY, que se presta y se devuelve. */
   private boolean reactOnFire(Player keeper) {
      Entity.Identity lastTouch = ball.lastTouch(0xD792);
      ball.lastTouch(0xD799, keeper.identity(0xD796));
      code.at(0xD79C);
      code.call(game::testHumanFiresRestart);
      boolean nobodyFires = game.flag(128, false);
      ball.lastTouch(0xD7A0, lastTouch);
      if (code.branch(0xD7A3, nobodyFires))
         return false;
      code.at(0xD7A6);
      game.A(7);
      code.at(0xD7A8);
      code.call(game::entityIndexToIX);
      code.at(0xD7AB);
      geometry.copyB();
      code.at(0xD7AE);
      geometry.copyA();
      code.jump(0xD7B1, 0xD7D4);
      return reactToBall(keeper);
   }

   /** Si la pelota viene justo hacia el: alta salta, a media altura espera, baja se agacha a tomarla. Si viene cruzada, vuela. */
   private boolean reactToBall(Player keeper) {
      code.at(0xD7D4);
      keeper.releaseJoystick();
      code.at(0xD7D8);
      int toBall = geometry.fineDirection();
      code.at(0xD7DB);
      geometry.direction(toBall);
      code.at(0xD7E1);
      if (code.branch(0xD7E5, ball.direction() != (toBall ^ Entity.HALF_TURN))) {
         dive(keeper);
         return true;
      }
      code.at(0xD7E7);
      int facing = geometry.direction() & 0x70;
      code.at(0xD7EC);
      keeper.direction(facing);
      code.at(0xD7EF);
      keeper.speed(0);
      code.at(0xD7F3);
      boolean pastBounceTop = ball.jumpPhase() >= 20;
      code.at(0xD7F8);
      int height = ball.height();
      code.branch(0xD7FB, pastBounceTop);
      if (height < (pastBounceTop ? 16 : 1)) {
         code.jump(pastBounceTop ? 0xD809 : 0xD7FF, 0xD81A);
         return collectLowBall(keeper);
      }
      if (height < (pastBounceTop ? 25 : 11)) {
         endTurn(pastBounceTop ? 0xD80D : 0xD803, 0xD817);
         return true;
      }
      code.at(0xD80F);
      keeper.jumpPhase(14);
      code.at(0xD813);
      keeper.action(Entity.Action.JUMP);
      match.endTurn(0xD817);
      return true;
   }

   /** Pelota baja de frente: si viaja horizontal tiene que estar a menos de 2 lineas de su Y (si no, se reubica); se agacha 13 ciclos. */
   private boolean collectLowBall(Player keeper) {
      code.at(0xD81A);
      int heading = ball.direction();
      code.branch(0xD81F, heading == Entity.LEFT);
      if (heading == Entity.LEFT || heading == Entity.RIGHT) {
         code.at(0xD825);
         int ballY = ball.y();
         code.at(0xD829);
         int offLine = keeper.y() - ballY;
         code.branch(0xD82D, offLine >= 0);
         if (code.branch(0xD833, Math.abs(offLine) >= 2))
            return false;
      } else
         code.jump(0xD823, 0xD836);
      code.at(0xD836);
      if (keeper.actionTimer() != 0) {
         endTurn(0xD83A, 0xD817);
         return true;
      }
      code.at(0xD83C);
      keeper.actionTimer(13);
      code.at(0xD840);
      keeper.action(Entity.Action.CROUCH);
      match.endTurn(0xD844);
      return true;
   }

   /** Lado de la volada por el signo y el tamano del angulo entre el rumbo de la pelota y la direccion hacia ella; mira contra la pelota, 20 ciclos (15 si viene baja). */
   private void dive(Player keeper) {
      code.at(0xD847);
      int heading = ball.direction();
      code.at(0xD84B);
      int angle = geometry.direction() - heading;
      code.at(0xD84F);
      game.push(angle);
      code.branch(0xD850, angle >= 0);
      code.at(0xD858);
      game.pop();
      boolean firstSide = angle < 0 != Math.abs(angle) < 0x40;
      code.branch(0xD85E, firstSide);
      code.at(0xD862);
      keeper.action(firstSide ? Entity.Action.DIVE : Entity.Action.DIVE_OTHER_SIDE);
      code.at(0xD865);
      keeper.speed(0);
      code.at(0xD869);
      int facing = (ball.direction() ^ Entity.HALF_TURN) & 0x70;
      code.at(0xD870);
      keeper.direction(facing);
      code.at(0xD873);
      keeper.actionTimer(20);
      code.at(0xD877);
      keeper.jumpPhase(17);
      code.at(0xD87B);
      if (ball.height() >= 16)
         code.jump(0xD880, 0xD894);
      else if (lowBall()) {
         code.at(0xD890);
         keeper.actionTimer(15);
      }
      shiftForDive(keeper);
   }

   private boolean lowBall() {
      code.at(0xD882);
      if (ball.jumpPhase() >= 20)
         return !code.no(0xD887, 0xD890);
      code.at(0xD889);
      return ball.height() < 3 || code.no(0xD88E, 0xD894);
   }

   /** Desplaza al arquero el par (dx, dy) de KEEPER_DIVE_SHIFT de su accion y direccion. */
   private void shiftForDive(Player keeper) {
      code.at(0xD894);
      int row = tableRow(keeper.action(), Entity.Action.DIVE);
      code.at(0xD89B);
      int shift = Emlyn.KEEPER_DIVE_SHIFT + (row | keeper.direction() >> 1);
      code.at(0xD8A9);
      int x = game.mem(shift) + keeper.xLow() & 0xFF;
      code.at(0xD8AC);
      keeper.xLow(x);
      code.at(0xD8B1);
      int y = game.mem(shift + 1) + keeper.y() & 0xFF;
      code.at(0xD8B4);
      keeper.y(y);
      match.endTurn(0xD8B7);
   }

   /** $D8BA: destino frente al arco: la Y del centro mas o menos la diferencia de Y con la pelota (achicada por distancia, tope 15), la X unas unidades delante de la linea. En su lugar queda en la accion de guardia; si no, camina. Conduce la entidad en turno, que $D8C8 deja en IY. */
   private void takePosition(Player keeper) {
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
      code.branch(0xD8D2, !loose);
      if (!(loose && ballCrosses()))
         shrinkOffsetByDistance();
      code.at(0xD8FE);
      if (!code.branch(0xD8FF, geometry.deltaY() <= 15)) {
         code.at(0xD901);
         geometry.deltaY(15);
      }
      code.at(0xD902);
      int goalY = geometry.bY();
      code.at(0xD906);
      int ballY = geometry.aY();
      code.at(0xD90A);
      int offset = geometry.deltaY();
      if (!code.branch(0xD90B, ballY >= goalY))
         offset = -offset;
      code.at(0xD911);
      geometry.bY(offset + goalY & 0xFF);
      code.at(0xD914);
      int advance = -offset - 1 + 13;
      if (code.branch(0xD91A, keeper.attacksLeft()))
         advance = offset - 13;
      code.at(0xD924);
      int goalX = geometry.bXLow();
      code.at(0xD92A);
      geometry.bXLow(goalX + ((byte) advance >> 1) & 0xFF);
      code.at(0xD92D);
      int facing = keeper.direction();
      code.at(0xD930);
      geometry.workDirection(facing);
      code.at(0xD933);
      geometry.copyA();
      code.at(0xD936);
      geometry.measureDirection();
      if (!atTarget()) {
         code.at(0xD956);
         keeper.action(Entity.Action.RUN);
         game.iy().steerMeasured(0xD95A);
         return;
      }
      code.at(0xD94D);
      Entity.Action stance = stance();
      code.at(0xD950);
      keeper.action(stance);
      game.iy().arrived(0xD953);
   }

   /** Pelota suelta que viaja horizontal: no achica la diferencia. */
   private boolean ballCrosses() {
      code.at(0xD8D4);
      return (ball.direction() & 0x38) == 0x20 && !code.no(0xD8DB, 0xD8F9);
   }

   /** Divide la diferencia de Y por 2 una vez menos que 12 * dx / 256. */
   private void shrinkOffsetByDistance() {
      code.at(0xD8DD);
      int dx = geometry.deltaX();
      code.at(0xD8E0);
      int halvings = (dx * 2 + geometry.deltaX()) * 4 >> 8 & 0xFF;
      if (code.branch(0xD8EB, halvings == 0))
         return;
      code.at(0xD8ED);
      int offset = geometry.deltaY();
      for (int left = halvings; code.branch(0xD8F4, left > 1); left--)
         offset >>= 1;
      code.at(0xD8F6);
      geometry.deltaY(offset);
   }

   private boolean atTarget() {
      code.at(0xD939);
      if (geometry.deltaXHigh() != 0)
         return code.no(0xD93D, 0xD956);
      code.at(0xD93F);
      if (geometry.deltaXLow() >= 2)
         return code.no(0xD944, 0xD956);
      code.at(0xD946);
      return geometry.deltaY() < 2 || code.no(0xD94B, 0xD956);
   }

   private boolean busyOrInTheAir(Player keeper) {
      code.at(0xD24B);
      if (keeper.actionTimer() != 0)
         return !code.no(0xD24F, 0xD258);
      code.at(0xD251);
      return keeper.height() != 0 || code.no(0xD255, 0xD25B);
   }

   /** $D244: arquero con la pelota: mientras dura la accion sigue como sin rol; en el suelo mira al campo rival, la retiene 100 ticks y saca largo (accion PUNT, 24 ciclos); al terminar se reanuda el juego. */
   void holdBall(Player keeper) {
      code.enter(0xD244);
      code.at(0xD244);
      if (!code.branch(0xD249, keeper.action() == Entity.Action.PUNT)) {
         if (busyOrInTheAir(keeper)) {
            code.jump(0xD258, 0xD6E3);
            guardGoal(keeper);
            return;
         }
         code.at(0xD25B);
         if (!code.branch(0xD25F, match.timerStarted())) {
            code.at(0xD261);
            keeper.action(Entity.Action.RUN);
            Entity.Identity lastTouch = ball.lastTouch(0xD264);
            code.at(0xD267);
            game.camera.lead(lastTouch.code());
            code.at(0xD26A);
            match.startTimer();
         }
         code.at(0xD26D);
         int upfield = Entity.LEFT;
         if (code.branch(0xD273, !keeper.attacksLeft()))
            upfield = Entity.RIGHT;
         code.at(0xD277);
         geometry.direction(upfield);
         code.at(0xD27A);
         if (keeper.direction() != upfield) {
            keeper.arrived(0xD27D);
            return;
         }
         code.at(0xD282);
         if (!match.timerElapsed(100)) {
            keeper.arrived(0xD285);
            return;
         }
         code.at(0xD288);
         keeper.actionTimer(24);
         code.at(0xD28C);
         keeper.action(Entity.Action.PUNT);
      }
      code.at(0xD290);
      if (keeper.actionTimer() == 0) {
         game.restart.resumePlay(keeper, 0xD294);
         return;
      }
      code.at(0xD297);
      geometry.attackedGoalAsB();
      keeper.steer(0xD29A);
   }
}
