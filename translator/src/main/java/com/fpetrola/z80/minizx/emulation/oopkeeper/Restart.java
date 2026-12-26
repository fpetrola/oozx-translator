package com.fpetrola.z80.minizx.emulation.oopkeeper;

import java.util.OptionalInt;

/**
 * Las reanudaciones: los roles del que saca (lateral $C9F9, corner $CA80 y $CAA6, saque de arco $CBF3 y $CC6C, tiro libre $CB58, penal $D2EB) y la vuelta al juego ($CA60); y lo que hace
 * cualquier rol en una reanudacion ($C911-$C9BD): salir del area, alejarse de la pelota del rival y tomar o devolver el mando de un humano.
 */
class Restart {
   /** Sus celdas en campos (Emlyn.cells): hacia donde mira el del corner, si ya se puede patear, cuantas veces se coloco la pelota, la espera al azar, el puesto del que recibe y la espera para volver a mirar una salida. */
   static final int[] CELLS = {Emlyn.CORNER_AIM_DIRECTION, Emlyn.RESTART_KICK_READY, Emlyn.BALL_PLACED, Emlyn.RANDOM_DELAY, Emlyn.RECEIVER_SLOT, Emlyn.OUT_RECHECK_COUNTDOWN};
   private static final int GOAL_KICK_PLACES = 0xCC7E, GOAL_KICK_SPOTS = GOAL_KICK_PLACES + 12;
   private static final int FREE_KICK_AIM_OPERAND = 0xCBA0;
   private static final int PENALTY_KICKS = 0xD396;
   private final Emlyn game;
   private final Z80Code code;

   Restart(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   void ballIn() {
      game.cells.set(Emlyn.OUT_RECHECK_COUNTDOWN, 10);
   }

   /** $C46F: si la pelota salio o hubo una falta, dice como sigue el juego y quien saca. false si el que tiene que sacar no esta en pantalla: se prueba en la pasada siguiente. */
   boolean judge() {
      if (!code.branch(0xC473, game.ball.outOfPlay())) {
         code.jump(0xC475, 0xC483);
         ballIn();
         code.jump(0xC488, 0xC614);
         return true;
      }
      boolean appointed;
      if (code.branch(0xC490, game.ball.out().equals(Ball.Out.FOUL)))
         appointed = awardFoul();
      else {
         int y = game.ball.outY();
         if (code.branch(0xC498, y < 0x41) || code.branch(0xC49D, y >= 0xA6))
            appointed = awardAtLine(Entity.Role.THROW_IN);
         else if (isGoal(y))
            return true;
         else
            appointed = lastTouchedByDefenders() ? awardCorner() : awardGoalKick();
      }
      if (appointed)
         handOver();
      return appointed;
   }

   /** Entre los palos y bajo el travesaño: lo cobra el partido. */
   private boolean isGoal(int y) {
      return !code.branch(0xC4A2, y < 0x5E) && !code.branch(0xC4A6, y >= 0x81) && !code.branch(0xC4AD, game.ball.outHeight() >= 0x1E)
            && code.branch(0xC4B3, game.cells.get(Emlyn.OUT_RECHECK_COUNTDOWN) != 0);
   }

   private boolean lastTouchedByDefenders() {
      if (code.branch(0xC4BA, !game.ball.lastTouch(0xC4B6).isLeft()))
         return code.branch(0xC4C8, !game.ball.outOnRight());
      return code.branch(0xC4C0, game.ball.outOnRight());
   }

   /** $C59A: penal si fue en el area del que la hizo; si no, tiro libre. */
   private boolean awardFoul() {
      code.at(0xC59A);
      code.call(game.match::startTimer);
      code.at(0xC59D);
      game.ball.asIY();
      if (code.branch(0xC5A4, insideArea(0xC5A1, game.ball, false).isEmpty()) || code.branch(0xC5B1, game.ball.outOnRight() != game.ball.lastTouch(0xC5AB).isLeft()))
         return awardFreeKick();
      awardPenalty();
      return true;
   }

   /** $C5B4: patea el ultimo del otro equipo con el mando; lo busca sin tope. */
   private void awardPenalty() {
      code.at(0xC5B4);
      game.ball.asIY();
      Player kicker;
      do {
         code.at(0xC5B8);
         game.IY(game.IY() - 1 & 0xFFFF);
         kicker = game.iy();
      } while (code.branch(0xC5C0, game.ball.lastTouch(0xC5BA).sameTeam(kicker.identity(0xC5BD))) || code.branch(0xC5C8, kicker.control(0xC5C3).isUncontrolled()));
      game.match.state(0xC5CC, Match.State.PENALTY);
      game.ball.outY(0x6F);
      game.ball.outX(code.branch(0xC5DB, game.ball.lastTouch(0xC5D7).isLeft()) ? 0x210 : 0x54);
      code.jump(0xC5E3, 0xC566);
      appoint(kicker);
   }

   /** $C5E5: desde donde fue, sin acercarse a las lineas de la cancha. */
   private boolean awardFreeKick() {
      game.match.state(0xC5E7, Match.State.FREE_KICK);
      int y = game.ball.outY();
      game.geometry.bY(y);
      if (!code.branch(0xC5F4, y > 0x45))
         game.ball.outY(0x45);
      if (!code.branch(0xC5FC, y <= 0xA2))
         game.ball.outY(0xA2);
      game.geometry.bX(game.ball.outX());
      OptionalInt line = game.geometry.goalLineBeforeB(0xC609, 4);
      if (!code.branch(0xC60C, line.isEmpty()))
         game.ball.outX(line.getAsInt());
      code.jump(0xC611, 0xC546);
      return appointTaker();
   }

   /** $DDFA: la opcion $7FEA, pausa mas B: falta del otro equipo contra el que la tiene. */
   void foulHolder() {
      code.enter(0xDDFA);
      int holder = game.ball.owner();
      if (holder >= 0x80) {
         code.exit(0xDDFE);
         return;
      }
      game.asIY(0xDE01, holder);
      Player victim = game.iy();
      int x = game.ball.x(0xDE04, 0xDE08);
      game.ball.outY(game.ball.y());
      game.ball.outX(x);
      victim.fall();
      game.ball.lastTouch(0xDE22, new Entity.Identity(victim.identity(0xDE1D).code() ^ 0x80));
      game.ball.die(0xDE2A);
      code.exit(0xDE2D);
   }

   /** $C4CA: el arquero la coloca en la esquina del area chica del lado por donde salio. */
   private boolean awardGoalKick() {
      code.at(0xC4CA);
      code.call(game.match::startTimer);
      code.at(0xC4CD);
      Player keeper = game.roster.first(game::IY, 0xC4D3, 0xC4DA, player -> code.branch(0xC4D8, player.identity(0xC4D3).isKeeper()));
      if (keeper == null) {
         code.exit(0xC4DE);
         return false;
      }
      keeper.role(0xC4E1, Entity.Role.PLACE_BALL);
      code.at(0xC4E5);
      int place = GOAL_KICK_PLACES + code.call(0xD3CD, this::quadrant);
      game.ball.outX(game.mem(place) | game.mem(place + 4) << 8);
      game.ball.outY(game.mem(place + 8));
      game.match.state(0xC4FC, Match.State.PLACE_BALL);
      return true;
   }

   /** $C501 */
   private boolean awardCorner() {
      boolean below = code.branch(0xC506, game.ball.outY() >= 0x72), right = game.ball.outOnRight();
      code.branch(below ? 0xC51C : 0xC50F, !right);
      game.ball.outXLow(below ? right ? 0x59 : 0x0B : right ? 0x27 : 0x3D);
      game.cells.set(Emlyn.CORNER_AIM_DIRECTION, below ? right ? 0x70 : 0x10 : 0x40);
      code.at(0xC529);
      code.call(game.match::startTimer);
      return awardAtLine(Entity.Role.CORNER);
   }

   /** $C532: se saca desde la linea de Y mas cercana. */
   private boolean awardAtLine(Entity.Role taker) {
      game.match.state(0xC532, taker.restart());
      game.ball.outY(code.branch(0xC53C, game.ball.outY() < 0x72) ? 0x40 : 0xA7);
      code.at(0xC543);
      code.call(this::nextSlot);
      return appointTaker();
   }

   /** $C546: saca el primero del equipo que no la toco, sin mando y que no sea el arquero (el numero 0, como el de ATTACKING_SIDE). */
   private boolean appointTaker() {
      code.at(0xC546);
      Player taker = game.roster.first(game::IY, 0xC54C, 0xC55F, player -> {
         Entity.Identity side = game.match.team(0xC54C, Emlyn.ATTACKING_SIDE), identity = player.identity(0xC54F);
         return !code.branch(0xC552, side.sameTeam(identity)) && !code.branch(0xC557, identity.number() == side.number()) && code.branch(0xC55D, player.control(0xC559).equals(Entity.Control.NONE));
      });
      if (taker == null) {
         code.exit(0xC563);
         return false;
      }
      appoint(taker);
      return true;
   }

   /** $C566 */
   private void appoint(Player taker) {
      taker.role(0xC56B, game.match.state(0xC566).taker());
      step(0);
      game.cells.set(Emlyn.RESTART_KICK_READY, 0);
   }

   /** $C576: el ultimo toque pasa al equipo que saca, suena el silbato y nadie tiene la pelota. */
   private void handOver() {
      Entity.Identity taking = new Entity.Identity(game.ball.lastTouch(0xC576).code() ^ 0x90);
      game.ball.lastTouch(0xC57B, taking);
      game.cells.set(Emlyn.ATTACKING_SIDE, taking.teamBit());
      game.cells.set(Emlyn.SOUND_TRIGGERS, 1);
      if (!code.branch(0xC58C, game.ball.isLoose())) {
         game.ball.setLoose(0xC590);
         game.ball.speed(0);
      }
      code.jump(0xC597, 0xC614);
   }

   /** BALL_PLACED: el paso de la reanudacion en curso (0 sin colocar la pelota; el penal sigue con 1 al punto, 2 espera, 3 elige y 4 patea). */
   int step() {
      return game.cells.get(Emlyn.BALL_PLACED);
   }

   void step(int step) {
      game.cells.set(Emlyn.BALL_PLACED, step);
   }

   boolean stepAtLeast(int step) {
      return step() >= step;
   }

   /** El paso siguiente, con HL en at. */
   void nextStep(int at) {
      code.at(at);
      game.cells.store(Emlyn.BALL_PLACED, game.cells.value(Emlyn.BALL_PLACED) + 1 & 0xFF);
   }

   boolean receiverSlotBelow(int slot) {
      return game.cells.get(Emlyn.RECEIVER_SLOT) < slot;
   }

   /** table + RECEIVER_SLOT * 2 (RLCA), con el puesto leido en la instruccion en curso. */
   int receiverSlotOffset(int table) {
      int slot = game.cells.get(Emlyn.RECEIVER_SLOT);
      return table + ((slot << 1 | slot >> 7) & 0xFF);
   }

   /** $CAD5: RESTART_KICK_READY = 1 con la orden de disparo de quien tiene el mando o, si no la hay, cuando pasa una espera al azar. */
   private void checkKickReady() {
      code.enter(0xCAD5);
      if (game.cells.get(Emlyn.RESTART_KICK_READY) != 0) {
         code.exit(0xCAD9);
         return;
      }
      code.at(0xCADA);
      if (!code.branch(0xCADD, code.call(0xD6B8, this::takeFireOrder))) {
         code.at(0xCAE0);
         if (!code.branch(0xCAE3, code.call(0xD3AE, this::delayElapsed))) {
            code.exit(0xCAE8);
            return;
         }
      }
      game.cells.set(Emlyn.RESTART_KICK_READY, 1);
      code.exit(0xCAEF);
   }

   /** $D6B8: uno con el mando, del equipo del ultimo que toco, tenia pendiente una orden de disparo: la gasta. */
   boolean takeFireOrder() {
      code.at(0xD6B8);
      boolean fires = game.roster.first(game::IX, 0xD6BE, 0xD6D7, player -> {
         Entity.Identity touch = game.ball.lastTouch(0xD6BE);
         return !code.branch(0xD6C4, !touch.sameTeam(player.identity(0xD6C1))) && !code.branch(0xD6CB, !player.control(0xD6C7).hasControl()) && player.takeFireOrder();
      }) != null;
      code.exit(fires ? 0xD6E2 : 0xD6DE);
      return fires;
   }

   /** $D3AE: con el temporizador parado sortea la espera (RANDOM_DELAY, de 75 a 229 ticks) y lo arranca. Devuelve si ya paso. */
   private boolean delayElapsed() {
      int delay = 0xFF;
      while (delay >= 230 && !code.branch(0xD3B2, game.match.timerStarted())) {
         code.at(0xD3B4);
         delay = (game.R() << 1 | game.R() >> 7) & 0xFF;
         if (!code.branch(0xD3B9, delay >= 75))
            delay += 75;
         if (!code.branch(0xD3BF, delay >= 230)) {
            game.cells.set(Emlyn.RANDOM_DELAY, delay);
            code.at(0xD3C4);
            code.call(game.match::startTimer);
         }
      }
      int wait = game.cells.get(Emlyn.RANDOM_DELAY);
      code.jump(0xD3CA, 0xB6FA);
      return game.match.timerLeft(wait) <= 0;
   }

   /** $CDCA: RECEIVER_SLOT = 3 bits de R, distinto del anterior. */
   void nextSlot() {
      code.enter(0xCDCA);
      int before, slot;
      do {
         before = game.cells.get(Emlyn.RECEIVER_SLOT);
         code.at(0xCDCE);
         slot = game.R() & 7;
      } while (code.branch(0xCDD3, slot == before));
      game.cells.set(Emlyn.RECEIVER_SLOT, slot);
      code.exit(0xCDD8);
   }

   /** $D3CD: el cuadrante de la reanudacion: bit 1 el lado del ultimo toque, bit 0 la mitad de abajo (BALL_OUT_Y 114 o mas). */
   int quadrant() {
      int side = game.ball.lastTouch(0xD3CD).isLeft() ? 2 : 0;
      int half = game.ball.outY() >= 114 ? 1 : 0;
      code.exit(0xD3DF);
      return side | half;
   }

   /** $D422: si la direccion decidida para el tiro cae en el rango prohibido de la fila row o de la siguiente, la cambia: el saque no sale hacia afuera de la cancha. */
   private void keepKickInside(int row) {
      code.enter(0xD422);
      int direction = game.ai.kickAim();
      code.at(0xD426);
      if (code.call(0xD42B, () -> replaced(direction, row)))
         code.exit(0xD429);
      else
         replaced(direction, row + 1);
   }

   /** $D42B: una fila de KICK_DIRECTION_MIN / MAX / REPLACEMENT. */
   private boolean replaced(int direction, int row) {
      code.at(0xD431);
      if (!code.branch(0xD432, direction < game.mem(Emlyn.KICK_DIRECTION_MIN + row))) {
         code.at(0xD438);
         if (!code.branch(0xD439, direction >= game.mem(Emlyn.KICK_DIRECTION_MAX + row))) {
            code.at(0xD43F);
            game.ai.aimKick(game.mem(Emlyn.KICK_DIRECTION_REPLACEMENT + row));
            code.exit(0xD444);
            return true;
         }
      }
      code.exit(0xD446);
      return false;
   }

   /** $C9F9: el que saca el lateral (estado 5). Sin la pelota corre a buscarla; si todavia no la levanto, llega al punto de salida; gira hacia adentro de la cancha (0x40 desde arriba, 0 desde abajo) apuntando a quien le tira, la levanta y, cuando RESTART_KICK_READY, la saca. */
   void throwIn(Player taker) {
      Geometry geometry = game.geometry;
      if (!game.ball.isHeldBy(0xC9FD, game.ai.inTurn(0xC9F9))) {
         runToBall(taker);
         return;
      }
      if (!code.branch(0xCA0F, taker.get(Emlyn.ENTITY_ACTION) != 0)) {
         if (!atSpot(taker, 0xCA11, 0xCA16))
            return;
      }
      geometry.copyA(0xCA19, taker);
      int heading = taker.direction();
      geometry.workDirection(heading);
      aim(taker, false, 0xCA22, 0xCA25);
      code.at(0xCA34);
      code.call(this::checkKickReady);
      boolean fromBelow = game.ball.outY() >= 0x80;
      int inward = 0x40;
      if (!code.branch(0xCA3D, !fromBelow)) {
         code.at(0xCA3F);
         inward = 0;
      }
      geometry.direction(inward);
      if (game.cells.get(Emlyn.WORK_DIRECTION) != inward) {
         wait(taker, 0xCA49);
         return;
      }
      taker.set(Emlyn.ENTITY_ACTION, 1);
      if (game.cells.get(Emlyn.RESTART_KICK_READY) == 0)
         wait(taker, 0xCA53);
      else
         kick(taker, 0);
   }

   /** $CA03: corre hacia la pelota. */
   private void runToBall(Player taker) {
      game.asIX(0xCA05, 7);
      taker.steer(0xCA08);
   }

   /** CALL $D3E0 en call: esta parado en la salida (BALL_OUT, que pasa a POSITION_B); si no, conduce saltando desde elsewhere. */
   private boolean atSpot(Player taker, int call, int elsewhere) {
      code.at(call);
      boolean there = code.call(0xD3E0, () -> {
         game.geometry.bX(game.ball.outX());
         game.geometry.bY(game.ball.outY());
         return taker.stoppedAtTarget();
      });
      if (!there)
         taker.steerFromA(elsewhere);
      return there;
   }

   /** DIRECTION = aim; si todavia no mira hacia ahi (marcas en at) gira, saltando desde elsewhere. */
   private boolean faces(Player taker, int aim, int at, int elsewhere) {
      code.at(at);
      boolean facing = taker.direction() == aim;
      code.at(at + 3);
      game.geometry.direction(aim);
      if (!facing)
         taker.arrived(elsewhere);
      return facing;
   }

   /** $CAB2 (saltando desde at): sigue esperando, frenado. */
   private void wait(Player taker, int at) {
      code.jump(at, 0xCAB2);
      taker.arrived(0xCAB2);
   }

   /** CALL $CDF9 en call: a quien tirarle, un companero con el mando si hay y si no el lider; queda en IX y en POSITION_B. */
   private Player receiver(int call, Player taker) {
      code.at(call);
      return code.call(0xCDF9, () -> {
         code.at(0xCDFB);
         if (game.roster.first(game::IX, 0xCDFF, 0xCE0E, mate -> !code.branch(0xCE05, !mate.identity(0xCDFF).sameTeam(taker.identity(0xCE02))) && code.branch(0xCE0C, mate.control(0xCE08).hasControl())) == null)
            game.asIX(0xCE15, game.ai.leader());
         Player receiver = game.ix();
         code.jump(0xCE18, 0xB2FE);
         game.geometry.copy(0xB2FE, Emlyn.POSITION_B, receiver);
         return receiver;
      });
   }

   /** CALL $CAF0 en call: el pase de la computadora, adelantado segun la velocidad del destinatario. */
   private void aimPass(int call, Player taker, Player receiver) {
      code.at(call);
      code.call(() -> {
         code.enter(0xCAF0);
         int steps = receiver.speed() >> 4;
         taker.aimHarder(0xCAFE, taker.aimKick(0xCAFB, receiver, steps));
         code.exit(0xCB04);
      });
   }

   /** Desde call, a quien tirarle; despues, desde at, su direccion ($B35B, el lateral) o POSITION_A ($B2E0, el corner), el pase de la computadora ($CAF0) y su direccion recortada al cuadrante de la reanudacion ($D3CD, $D422: el lateral 0 o 2 segun el lado, el corner 4 a 7). */
   private void aim(Player taker, boolean corner, int call, int at) {
      Player receiver = receiver(call, taker);
      if (corner)
         game.geometry.copyA(at, taker);
      else
         game.geometry.measureDirection(at);
      aimPass(at + 3, taker, receiver);
      code.at(at + 6);
      int quadrant = code.call(0xD3CD, this::quadrant);
      code.at(at + 12);
      code.call(() -> keepKickInside(corner ? (quadrant << 1) + 4 : quadrant << 1 & 2));
   }

   /** $CA57: KICK_TYPE = type (0 lateral, 2 corner), KICK_POWER = COMPUTER_KICK_POWER y vuelve el juego ($CA60). */
   private void kick(Player taker, int type) {
      game.ball.kickType(type);
      game.ball.kickPower(game.cells.get(Emlyn.COMPUTER_KICK_POWER));
      resumePlay(taker);
   }

   /** $CA60: la reanudacion se ejecuto: BALL_OUT se corre un bit, MATCH_STATE y KICKER_LOCKOUT = 0xC0, temporizador en 0, ENTITY_STATE = 0 y BALL_TOUCH_COOLDOWN = 5; termina el turno. */
   void resumePlay(Player player) {
      game.ball.attendOut();
      game.match.state(0xCA6A, Match.State.PLAY);
      game.ball.kickerLockout(0xC0);
      game.match.stopTimer();
      player.role(0xCA75, Entity.Role.FREE);
      game.ball.touchCooldown(5);
      game.ai.endTurn(0xCA7D);
   }

   void resumePlay(Player player, int from) {
      code.jump(from, 0xCA60);
      resumePlay(player);
   }

   /** $CA80: el que saca el corner (estado 6). Con el temporizador andando coloca la pelota ($CBF3); sin la pelota corre a buscarla; con ella va a la esquina y ahi MATCH_STATE = 0xC7 y pasa a apuntar (estado 7). */
   void toCorner(Player taker) {
      if (code.branch(0xCA84, game.match.timerStarted()))
         placeBall(taker);
      else if (code.branch(0xCA94, !game.ball.isHeldBy(0xCA90, taker)))
         runToBall(taker);
      else {
         if (!atSpot(taker, 0xCA97, 0xCA9A))
            return;
         game.match.state(0xCA9F, Match.State.CORNER_AIM);
         taker.role(0xCAA2, Entity.Role.CORNER_AIM);
         aimCorner(taker);
      }
   }

   /** $CAA6: el corner (estado 7): gira hasta CORNER_AIM_DIRECTION; cuando RESTART_KICK_READY elige a quien y patea de globo (KICK_TYPE 2). */
   void aimCorner(Player taker) {
      int aim = game.cells.get(Emlyn.CORNER_AIM_DIRECTION);
      if (!faces(taker, aim, 0xCAA9, 0xCAB2))
         return;
      code.at(0xCAB5);
      code.call(this::checkKickReady);
      if (game.cells.get(Emlyn.RESTART_KICK_READY) == 0) {
         wait(taker, 0xCABC);
         return;
      }
      aim(taker, true, 0xCABE, 0xCAC1);
      code.jump(0xCAD2, 0xCA57);
      kick(taker, 2);
   }

   /** $CBF3: colocar la pelota (estado 8; el corner con el temporizador andando). El arquero con una accion en curso sigue sin rol ($D6E3). Con el temporizador andando espera 100 ticks parado y pone la pelota en BALL_OUT, quieta; en el saque de arco (0xC8) sigue: CAMERA_LEAD = el ultimo que toco, el arquero va al punto del saque segun el cuadrante (tabla $CC8A) y ahi MATCH_STATE = 0xC9 y patea (estado 9). */
   void placeBall(Player taker) {
      if (taker.isKeeper()) {
         if (taker.get(Emlyn.ENTITY_ACTION) != 0) {
            code.jump(0xCC00, 0xD6E3);
            game.keeper.guardGoal(taker);
            return;
         }
      } else
         code.jump(0xCBF8, 0xCC03);
      if (game.match.timerStarted()) {
         code.at(0xCC0B);
         if (code.call(0xB6FA, () -> game.match.timerLeft(100)) > 0) {
            taker.targetSelf(0xCC10);
            taker.steer(0xCC17);
            return;
         }
         game.ball.placeWhereOut();
         int placed = step();
         step(placed + 1 & 0xFF);
         taker.releaseJoystick();
         game.ball.speed(0);
         if (!game.match.state(0xCC3B).equals(Match.State.PLACE_BALL)) {
            game.ai.endTurn(0xCC40);
            return;
         }
      } else
         code.jump(0xCC07, 0xCC43);
      Entity.Identity lead = game.ball.lastTouch(0xCC43);
      code.at(0xCC46);
      game.camera.lead(lead.code());
      game.ball.attendOut();
      code.at(0xCC51);
      int spot = GOAL_KICK_SPOTS + code.call(0xD3CD, this::quadrant);
      code.at(0xCC58);
      game.ball.outXLow(game.mem(spot));
      if (!atSpot(taker, 0xCC5C, 0xCC5F))
         return;
      game.match.state(0xCC64, Match.State.GOAL_KICK);
      taker.role(0xCC69, Entity.Role.GOAL_KICK);
      goalKick(taker);
   }

   /** $CC6C: el saque de arco (estado 9): va hacia la pelota; cuando se mueve, vuelve el juego ($CA60). */
   void goalKick(Player taker) {
      game.geometry.copyB(0xCC71, game.asIX(0xCC6E, 7));
      if (game.ball.speed() == 0)
         taker.steer(0xCC78);
      else
         resumePlay(taker, 0xCC7B);
   }

   /**
    * $CB58: el tiro libre (estado 11). Sin la pelota colocada la coloca ($CBF3). Elige a quien tirarle ($CDF9) y se para detras de la pelota, en contra de la
    * direccion de la pelota hacia el (que anota en el operando de $CB9F); parado ahi, cuando mira hacia esa direccion y RESTART_KICK_READY, apunta y la saca.
    */
   void freeKick(Player taker) {
      Geometry geometry = game.geometry;
      if (code.branch(0xCB5C, step() == 0)) {
         placeBall(taker);
         return;
      }
      Player receiver = receiver(0xCB5F, taker);
      Entity.Identity identity = taker.identity(0xCB62);
      code.at(0xCB65);
      game.camera.lead(identity.code());
      geometry.copyA(0xCB6D, game.asIY(0xCB6A, 7));
      int heading = receiver.direction();
      geometry.workDirection(heading);
      int turn = game.ai.entityInTurn();
      game.asIY(0xCB79, turn);
      geometry.measureDirection(0xCB7C);
      code.at(0xCB7F);
      game.ball.asIX();
      geometry.copyB(0xCB83, game.ball);
      int aim = geometry.direction();
      game.cells.set(FREE_KICK_AIM_OPERAND, aim);
      game.ball.direction(aim ^ Entity.HALF_TURN);
      geometry.lead(0xCB93, game.ball, 1);
      if (!taker.stoppedAtTarget(0xCB96)) {
         taker.steerFromA(0xCB99);
         return;
      }
      code.at(0xCB9C);
      code.call(this::checkKickReady);
      aim = game.cells.get(FREE_KICK_AIM_OPERAND);
      geometry.direction(aim);
      if (!code.branch(0xCBA7, taker.direction() != aim)) {
         if (code.branch(0xCBAD, game.cells.get(Emlyn.RESTART_KICK_READY) != 0)) {
            aimFreeKick(taker);
            game.ball.lastTouch(0xCBE2, taker.identity(0xCBDF));
            game.ball.kickerLockout(0xFF);
            game.ball.heldBy(0xCBED, game.ai.inTurn(0xCBEA));
            code.jump(0xCBF0, 0xCA55);
            kick(taker, 0);
            return;
         }
      }
      taker.arrived(0xCBAF);
   }

   /** $CBB2: la mitad de las veces (bit 0 de R), en la zona 4 de la camara, al arco ($D40B, $CB08, 10 de potencia mas) si queda a menos de 0x1A de su rumbo; si no, a quien tirarle ($CDF9, $CAF0). */
   private void aimFreeKick(Player taker) {
      code.at(0xCBB2);
      if (!code.branch(0xCBB5, (game.R() & 1) != 0)) {
         game.roster.inZone(0xCBB7, taker);
         if (!code.branch(0xCBBF, game.cells.get(Emlyn.CAMERA_ZONE) != 4)) {
            taker.aimAtGoal(0xCBC1);
            code.at(0xCBCD);
            int kick = game.ai.kickAim();
            code.at(0xCBD0);
            if (code.branch(0xCBD7, (kick - taker.direction() + 0x1A & 0xFF) < 0x38))
               return;
         }
      }
      aimPass(0xCBDC, taker, receiver(0xCBD9, taker));
   }

   /**
    * $D2EB: el penal (estado 12); la IA le saca el mando a un humano. Segun BALL_PLACED: 0 coloca la pelota ($CBF3); 1 va al punto (X 0x1FD, o 0x67 si el ultimo
    * toque fue del equipo con el bit 7) y ahi, mirando al arco (0x20 o 0x60), suelta el joystick y arranca el temporizador; 2 espera 100 ticks (desde el 75 suena el canal 0 de SOUND_TRIGGERS, con lo esperado); 3 con la pelota
    * elige al azar direccion, tipo y potencia de PENALTY_KICKS (si no los tiene) y sin ella va al arco ($CF8E); despues, patea cuando la pelota deja de ser suya.
    */
   void penalty(Player taker) {
      if (taker.isHuman(0xD2EB)) {
         taker.set(Emlyn.ENTITY_FROZEN, 0x80);
      }
      int placed = step();
      if (code.branch(0xD2F7, placed == 0)) {
         placeBall(taker);
         return;
      }
      if (placed == 1) {
         toPenaltySpot(taker);
         return;
      }
      code.jump(0xD2FB, 0xD333);
      if (placed == 2) {
         code.at(0xD338);
         int left = code.call(0xB6FA, () -> game.match.timerLeft(100));
         if (code.branch(0xD33B, left <= 0)) {
            nextPenaltyPhase();
            return;
         }
         int waited = 100 - left;
         if (waited >= 0x4B) {
            game.cells.set(Emlyn.SOUND_TRIGGERS, waited);
            code.jump(0xD344, 0xD330);
         } else
            code.jump(0xD33F, 0xD330);
         game.ai.endTurn(0xD330);
         return;
      }
      code.jump(0xD334, 0xD34C);
      if (placed == 3)
         chooseShot(taker);
      else if (!game.ball.isHeldBy(0xD390, game.ai.inTurn(0xD38D)))
         resumePlay(taker, 0xD393);
      else {
         code.jump(0xD391, 0xD330);
         game.ai.endTurn(0xD330);
      }
   }

   /** $D2FD: BALL_OUT_X = el punto del penal; parado ahi y mirando al arco suelta el joystick, pasa a la espera y arranca el temporizador ($B6EF). */
   private void toPenaltySpot(Player taker) {
      boolean left = game.ball.lastTouch(0xD300).isLeft();
      code.branch(0xD304, !left);
      game.ball.outX(left ? 0x67 : 0x1FD);
      if (!atSpot(taker, 0xD30C, 0xD30F))
         return;
      int aim = game.ball.lastTouch(0xD312).isLeft() ? Entity.LEFT : Entity.RIGHT;
      code.branch(0xD318, aim == Entity.RIGHT);
      if (!faces(taker, aim, 0xD31C, 0xD322))
         return;
      code.at(0xD325);
      taker.releaseJoystick();
      nextStep(0xD32C);
      code.at(0xD32D);
      code.call(game.match::startTimer);
      game.ai.endTurn(0xD330);
   }

   /** $D34F: sin la pelota va hacia el arco que ataca ($CF8E); con ella anota LAST_KICKER_IDENTITY y, si KICK_POWER es 0, sortea una fila de PENALTY_KICKS: direccion (sumada a su rumbo), tipo y potencia. Suelta el joystick y pasa a patear. */
   private void chooseShot(Player taker) {
      if (!game.ball.isHeldBy(0xD355, game.ai.inTurn(0xD352))) {
         game.geometry.attackedGoalAsB(0xCF8E, taker);
         taker.steer(0xCF91);
         return;
      }
      game.ball.lastKicker(taker.identity(0xD359));
      if (!code.branch(0xD363, game.ball.kickPower() != 0)) {
         code.at(0xD365);
         int shot = PENALTY_KICKS + 3 * (game.R() & 7);
         int heading = taker.direction();
         code.at(0xD376);
         int direction = heading + game.mem(shot) & 0xFF;
         game.ai.aimKick(direction);
         code.at(0xD37B);
         game.ball.kickType(game.mem(shot + 1));
         code.at(0xD380);
         game.ball.kickPower(game.mem(shot + 2));
      }
      taker.releaseJoystick();
      code.jump(0xD388, 0xD346);
      nextPenaltyPhase();
   }

   /** $D346: BALL_PLACED++ y termina el turno. */
   private void nextPenaltyPhase() {
      nextStep(0xD349);
      code.jump(0xD34A, 0xD330);
      game.ai.endTurn(0xD330);
   }

   OptionalInt insideArea(int call, Entity player, boolean withArc) {
      code.at(call);
      return code.call(withArc ? 0xD67A : 0xD67E, () -> insideArea(player, withArc));
   }

   /** $D67A con la medialuna, $D67E sin: la X de la linea que cruzo el jugador (en IY; queda en IX y en POSITION_B) si esta adentro del area. */
   OptionalInt insideArea(Entity player, boolean withArc) {
      Geometry geometry = game.geometry;
      code.enter(withArc ? 0xD67A : 0xD67E);
      game.cells.set(Emlyn.SCRATCH_VALUE, withArc ? 0xFF : 0);
      player.targetSelf(0xD683);
      OptionalInt line = OptionalInt.empty();
      if (between(0xD68F, 0x4C, 0x9A)) {
         line = geometry.goalLineBeforeB(0xD697, 0x4C);
         if (!code.branch(0xD69A, line.isPresent()) && !code.branch(0xD6A0, game.cells.get(Emlyn.SCRATCH_VALUE) < 0x80) && between(0xD6A7, 0x56, 0x8C)) {
            line = geometry.goalLineBeforeB(0xD6AF, 0x59);
            code.branch(0xD6B2, line.isEmpty());
         }
      }
      code.exit(line.isPresent() ? 0xD6B5 : 0xD6B7);
      return line;
   }

   /** La Y de POSITION_B entre top y bottom; at: el primero de los dos saltos. */
   private boolean between(int at, int top, int bottom) {
      int y = game.geometry.bY();
      return !code.branch(at, y < top) && !code.branch(at + 4, y >= bottom);
   }

   /** $C911: dentro del area sale caminando; si no, devuelve el mando (unfreeze). */
   void leaveArea(Player player) {
      stepOut(player, insideArea(0xC911, player, false));
   }

   void stepOut(Player player, OptionalInt line) {
      if (code.branch(0xC914, line.isEmpty()))
         player.unfreeze();
      else
         walkOut(player, line.getAsInt());
   }

   /** $C916: POSITION_B = la linea que cruzo, 3 unidades hacia el centro, segun el extremo de la cancha a la vista; la IA toma el mando y conduce. */
   void walkOut(Player player, int line) {
      code.at(0xC916);
      int step = 3;
      if (code.branch(0xC91B, game.match.rightEndInView()))
         step = -3;
      game.geometry.bX(line + step & 0xFFFF);
      player.freeze(0xC929);
      player.steerFromA(0xC92C);
   }

   /**
    * $C94C (CALL desde back - 3): en la reanudacion del rival (LAST_TOUCH_IDENTITY de otro equipo), a menos de 65 de la pelota (POSITION_B) se aleja: direccion
    * contraria, o de costado a menos de 23 de las lineas de Y 0x41 y 0xA6 o pasada la linea inclinada a 33 del fondo; la IA toma el mando, WORK_DIRECTION = su
    * rumbo y conduce ($B4BB). Si no, devuelve el mando: un humano termina el turno ($B42A), el resto vuelve al llamador. Devuelve si termino el turno.
    */
   boolean keepDistance(Player player, int back) {
      Geometry geometry = game.geometry;
      game.push(back);
      code.enter(0xC94C);
      Entity.Identity touch = game.ball.lastTouch(0xC94C);
      if (touch.sameTeam(player.identity(0xC94F)))
         return giveBack(player, back, 0xC953);
      geometry.measureDirection(0xC955);
      geometry.measureDistance(0xC958);
      if (geometry.distanceHigh() != 0)
         return giveBack(player, back, 0xC95F);
      if (geometry.distanceLow() >= 0x41)
         return giveBack(player, back, 0xC966);
      int away = geometry.direction() ^ Entity.HALF_TURN;
      geometry.direction(away);
      int ballY = geometry.bY();
      code.at(0xC977);
      int margin;
      if (code.branch(0xC97C, geometry.aY() < ballY)) {
         margin = ballY - 0x41 & 0xFF;
      } else
         margin = 0xA6 - ballY & 0xFF;
      if (margin < 0x17) {
         geometry.direction(0x20);
         if (!code.branch(0xC990, geometry.reachesB(0xC98D, geometry.aX()))) {
            geometry.direction(0x60);
         }
      }
      if (geometry.goalLineBeforeB(0xC999, 0x21).isPresent()) {
         boolean left = game.cells.get(Emlyn.POSITION_B + 1) == 0;
         code.branch(0xC9A4, left);
         geometry.direction(left ? Entity.RIGHT : Entity.LEFT);
      } else
         code.jump(0xC99C, 0xC9AB);
      player.freeze(0xC9AB);
      code.at(0xC9AE);
      game.HL(game.pop());
      int heading = player.direction();
      geometry.workDirection(heading);
      player.steerMeasured(0xC9B5);
      return true;
   }

   /** $C9B8 (saltando desde at): ENTITY_FROZEN = 0; un humano descarta el retorno y termina el turno, el resto vuelve al llamador. */
   private boolean giveBack(Player player, int back, int at) {
      code.jump(at, 0xC9B8);
      player.set(Emlyn.ENTITY_FROZEN, 0);
      code.jump(0xC9BD, 0xC92F);
      if (player.isHuman(0xC92F)) {
         if (!player.frozen()) {
            code.at(0xC938);
            game.HL(game.pop());
            game.ai.endTurn(0xC939);
            return true;
         }
         code.exit(0xC937);
      } else
         code.exit(0xC932);
      game.pop();
      code.enter(back);
      return false;
   }
}
