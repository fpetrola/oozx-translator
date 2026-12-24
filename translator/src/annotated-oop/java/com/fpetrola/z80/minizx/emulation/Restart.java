package com.fpetrola.z80.minizx.emulation;

/**
 * Las reanudaciones: los roles del que saca (lateral $C9F9, corner $CA80 y $CAA6, saque de arco $CBF3 y $CC6C, tiro libre $CB58, penal $D2EB) y la vuelta al juego ($CA60); y lo que hace
 * cualquier rol en una reanudacion ($C911-$C9BD): salir del area, alejarse de la pelota del rival y tomar o devolver el mando de un humano.
 */
class Restart {
   /** Sus celdas en campos (Emlyn.cells): hacia donde mira el del corner, si ya se puede patear, cuantas veces se coloco la pelota, la espera al azar y el puesto del que recibe. */
   static final int[] CELLS = {Emlyn.CORNER_AIM_DIRECTION, Emlyn.RESTART_KICK_READY, Emlyn.BALL_PLACED, Emlyn.RANDOM_DELAY, Emlyn.RECEIVER_SLOT};
   private static final int GOAL_KICK_SPOTS = 0xCC8A;
   private static final int FREE_KICK_AIM_OPERAND = 0xCBA0;
   private static final int PENALTY_KICKS = 0xD396;
   private final Emlyn game;
   private final Z80Code code;

   Restart(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   /** El rol de la reanudacion en la direccion de la tabla $C778, ya saltada; falso si no es uno de estos. */
   boolean play(int role) {
      switch (role) {
         case 0xC9F9 -> throwIn();
         case 0xCA80 -> toCorner();
         case 0xCAA6 -> aimCorner();
         case 0xCBF3 -> placeBall();
         case 0xCC6C -> goalKick();
         case 0xCB58 -> freeKick();
         case 0xD2EB -> penalty();
         default -> {
            return false;
         }
      }
      return true;
   }

   /** $C9F9: el que saca el lateral (estado 5). Sin la pelota corre a buscarla; si todavia no la levanto, llega al punto de salida; gira hacia adentro de la cancha (0x40 desde arriba, 0 desde abajo) apuntando a quien le tira, la levanta y, cuando RESTART_KICK_READY, la saca. */
   private void throwIn() {
      Entity taker = game.iy();
      Geometry geometry = game.geometry;
      code.at(0xC9F9);
      int turn = game.match.entityInTurn();
      code.at(0xC9FD);
      if (game.ball.owner() != turn) {
         runToBall();
         return;
      }
      code.at(0xCA0B);
      if (!code.branch(0xCA0F, taker.get(Emlyn.ENTITY_ACTION) != 0)) {
         code.at(0xCA11);
         if (!atSpot(0xCA16))
            return;
      }
      code.at(0xCA19);
      geometry.copyA();
      code.at(0xCA1C);
      int heading = taker.direction();
      code.at(0xCA1F);
      geometry.workDirection(heading);
      code.at(0xCA22);
      aim(false, 0xCA25);
      code.at(0xCA34);
      code.call(game::testRestartKickReady);
      code.at(0xCA37);
      boolean fromBelow = game.cells.get(Emlyn.BALL_OUT_Y) >= 0x80;
      int inward = 0x40;
      if (!code.branch(0xCA3D, !fromBelow)) {
         code.at(0xCA3F);
         inward = 0;
      }
      code.at(0xCA41);
      geometry.direction(inward);
      code.at(0xCA45);
      if (game.mem(Emlyn.WORK_DIRECTION) != inward) {
         wait(0xCA49);
         return;
      }
      code.at(0xCA4B);
      taker.set(Emlyn.ENTITY_ACTION, 1);
      code.at(0xCA4F);
      if (game.cells.get(Emlyn.RESTART_KICK_READY) == 0)
         wait(0xCA53);
      else
         kick(0);
   }

   /** $CA03: corre hacia la pelota. */
   private void runToBall() {
      code.at(0xCA05);
      game.A(7);
      code.call(game::entityIndexToIX);
      game.iy().steer(0xCA08);
   }

   /** CALL $D3E0 (ya cobrado): POSITION_B = BALL_OUT; si no esta parado ahi conduce, saltando desde elsewhere. */
   private boolean atSpot(int elsewhere) {
      code.call(game::testAtRestartSpot);
      if (game.flag(64, false))
         return true;
      game.iy().steerFromA(elsewhere);
      return false;
   }

   /** $CAB2 (saltando desde at): sigue esperando, frenado. */
   private void wait(int at) {
      code.jump(at, 0xCAB2);
      game.iy().arrived(0xCAB2);
   }

   /** CALL $CDF9 (ya cobrado): a quien tirarle; despues, desde at, su direccion ($B35B, el lateral) o POSITION_A ($B2E0, el corner), el pase de la computadora ($CAF0) y su direccion recortada al cuadrante de la reanudacion ($D3CD, $D422: el lateral 0 o 2 segun el lado, el corner 4 a 7). */
   private void aim(boolean corner, int at) {
      code.call(game::aimAtHumanTeammateOrLeader);
      code.at(at);
      if (corner)
         game.geometry.copyA();
      else
         game.geometry.measureDirection();
      code.at(at + 3);
      code.call(game::chooseRestartKick);
      code.at(at + 6);
      code.call(game::restartQuadrant);
      int quadrant = game.A();
      code.at(at + 12);
      game.A(corner ? (quadrant << 1) + 4 : quadrant << 1 & 2);
      code.call(game::clampRestartKickDirection);
   }

   /** $CA57: KICK_TYPE = type (0 lateral, 2 corner), KICK_POWER = COMPUTER_KICK_POWER y vuelve el juego ($CA60). */
   private void kick(int type) {
      code.at(0xCA57);
      game.cells.set(Emlyn.KICK_TYPE, type);
      code.at(0xCA5A);
      int power = game.mem(Emlyn.COMPUTER_KICK_POWER);
      code.at(0xCA5D);
      game.cells.set(Emlyn.KICK_POWER, power);
      resumePlay();
   }

   /** $CA60: la reanudacion se ejecuto: BALL_OUT se corre un bit, MATCH_STATE y KICKER_LOCKOUT = 0xC0, temporizador en 0, ENTITY_STATE = 0 y BALL_TOUCH_COOLDOWN = 5; termina el turno. */
   void resumePlay() {
      code.at(0xCA60);
      int out = game.cells.get(Emlyn.BALL_OUT);
      code.at(0xCA65);
      game.cells.set(Emlyn.BALL_OUT, out >> 1);
      game.match.state(0xCA6A, Match.State.PLAY);
      code.at(0xCA6D);
      game.cells.set(Emlyn.KICKER_LOCKOUT, 0xC0);
      code.at(0xCA72);
      game.cells.set(Emlyn.TIMER_START, 0);
      game.iy().role(0xCA75, Entity.Role.FREE);
      code.at(0xCA7A);
      game.cells.set(Emlyn.BALL_TOUCH_COOLDOWN, 5);
      game.match.endTurn(0xCA7D);
   }

   void resumePlay(int from) {
      code.jump(from, 0xCA60);
      resumePlay();
   }

   /** $CA80: el que saca el corner (estado 6). Con el temporizador andando coloca la pelota ($CBF3); sin la pelota corre a buscarla; con ella va a la esquina y ahi MATCH_STATE = 0xC7 y pasa a apuntar (estado 7). */
   private void toCorner() {
      Entity taker = game.iy();
      code.at(0xCA80);
      if (code.branch(0xCA84, game.match.timerStarted())) {
         placeBall();
         return;
      }
      code.at(0xCA90);
      if (code.branch(0xCA94, game.ball.owner() != taker.index())) {
         runToBall();
         return;
      }
      code.at(0xCA97);
      if (!atSpot(0xCA9A))
         return;
      game.match.state(0xCA9F, Match.State.CORNER_AIM);
      taker.role(0xCAA2, Entity.Role.CORNER_AIM);
      aimCorner();
   }

   /** $CAA6: el corner (estado 7): gira hasta CORNER_AIM_DIRECTION; cuando RESTART_KICK_READY elige a quien y patea de globo (KICK_TYPE 2). */
   private void aimCorner() {
      Entity taker = game.iy();
      code.at(0xCAA6);
      int aim = game.cells.get(Emlyn.CORNER_AIM_DIRECTION);
      code.at(0xCAA9);
      boolean facing = taker.direction() == aim;
      code.at(0xCAAC);
      game.geometry.direction(aim);
      if (!facing) {
         game.iy().arrived(0xCAB2);
         return;
      }
      code.at(0xCAB5);
      code.call(game::testRestartKickReady);
      code.at(0xCAB8);
      if (game.cells.get(Emlyn.RESTART_KICK_READY) == 0) {
         wait(0xCABC);
         return;
      }
      code.at(0xCABE);
      aim(true, 0xCAC1);
      code.jump(0xCAD2, 0xCA57);
      kick(2);
   }

   /** $CBF3: colocar la pelota (estado 8; el corner con el temporizador andando). El arquero con una accion en curso sigue sin rol ($D6E3). Con el temporizador andando espera 100 ticks parado y pone la pelota en BALL_OUT, quieta; en el saque de arco (0xC8) sigue: CAMERA_LEAD = el ultimo que toco, el arquero va al punto del saque segun el cuadrante (tabla $CC8A) y ahi MATCH_STATE = 0xC9 y patea (estado 9). */
   private void placeBall() {
      Entity taker = game.iy();
      code.at(0xCBF3);
      if (taker.isKeeper()) {
         code.at(0xCBFA);
         if (taker.get(Emlyn.ENTITY_ACTION) != 0) {
            code.jump(0xCC00, 0xD6E3);
            new Keeper(game, game.IY()).guardGoal();
            return;
         }
      } else
         code.jump(0xCBF8, 0xCC03);
      code.at(0xCC03);
      if (game.match.timerStarted()) {
         code.at(0xCC0B);
         game.A(0x64);
         code.call(game::testTimerElapsed);
         if (game.flag(1, true)) {
            game.ai.targetSelf(0xCC10);
            game.iy().steer(0xCC17);
            return;
         }
         code.at(0xCC1A);
         int y = game.cells.get(Emlyn.BALL_OUT_Y);
         code.at(0xCC1D);
         game.ball.y(y);
         code.at(0xCC20);
         int low = game.cells.get(Emlyn.BALL_OUT_X);
         code.at(0xCC23);
         game.ball.xLow(low);
         code.at(0xCC26);
         int high = game.cells.get(Emlyn.BALL_OUT_X + 1);
         code.at(0xCC29);
         game.ball.xHigh(high);
         code.at(0xCC2C);
         int placed = game.cells.get(Emlyn.BALL_PLACED);
         code.at(0xCC30);
         game.cells.set(Emlyn.BALL_PLACED, placed + 1 & 0xFF);
         code.at(0xCC35);
         taker.releaseJoystick();
         code.at(0xCC38);
         game.ball.speed(0);
         if (!game.match.state(0xCC3B).equals(Match.State.PLACE_BALL)) {
            game.match.endTurn(0xCC40);
            return;
         }
      } else
         code.jump(0xCC07, 0xCC43);
      Entity.Identity lead = game.ball.lastTouch(0xCC43);
      code.at(0xCC46);
      game.camera.lead(lead.code());
      code.at(0xCC49);
      int out = game.cells.get(Emlyn.BALL_OUT);
      code.at(0xCC4E);
      game.cells.set(Emlyn.BALL_OUT, out >> 1);
      code.at(0xCC51);
      code.call(game::restartQuadrant);
      int spot = GOAL_KICK_SPOTS + game.DE() & 0xFFFF;
      code.at(0xCC58);
      int x = game.mem(spot);
      code.at(0xCC59);
      game.cells.set(Emlyn.BALL_OUT_X, x);
      code.at(0xCC5C);
      if (!atSpot(0xCC5F))
         return;
      game.match.state(0xCC64, Match.State.GOAL_KICK);
      taker.role(0xCC69, Entity.Role.GOAL_KICK);
      goalKick();
   }

   /** $CC6C: el saque de arco (estado 9): va hacia la pelota; cuando se mueve, vuelve el juego ($CA60). */
   private void goalKick() {
      code.at(0xCC6E);
      game.A(7);
      code.call(game::entityIndexToIX);
      code.at(0xCC71);
      game.geometry.copyB();
      code.at(0xCC74);
      if (game.ball.speed() == 0)
         game.iy().steer(0xCC78);
      else
         resumePlay(0xCC7B);
   }

   /**
    * $CB58: el tiro libre (estado 11). Sin la pelota colocada la coloca ($CBF3). Elige a quien tirarle ($CDF9) y se para detras de la pelota, en contra de la
    * direccion de la pelota hacia el (que anota en el operando de $CB9F); parado ahi, cuando mira hacia esa direccion y RESTART_KICK_READY, apunta y la saca.
    */
   private void freeKick() {
      Entity taker = game.iy();
      Geometry geometry = game.geometry;
      code.at(0xCB58);
      if (code.branch(0xCB5C, game.cells.get(Emlyn.BALL_PLACED) == 0)) {
         placeBall();
         return;
      }
      code.at(0xCB5F);
      code.call(game::aimAtHumanTeammateOrLeader);
      Entity.Identity identity = taker.identity(0xCB62);
      code.at(0xCB65);
      game.camera.lead(identity.code());
      code.at(0xCB6A);
      game.A(7);
      code.call(game::entityIndexToIY);
      code.at(0xCB6D);
      geometry.copyA();
      code.at(0xCB70);
      int heading = game.ix().direction();
      code.at(0xCB73);
      geometry.workDirection(heading);
      code.at(0xCB76);
      int turn = game.match.entityInTurn();
      code.at(0xCB79);
      game.A(turn);
      code.call(game::entityIndexToIY);
      code.at(0xCB7C);
      geometry.measureDirection();
      code.at(0xCB7F);
      game.ball.asIX();
      code.at(0xCB83);
      geometry.copyB();
      code.at(0xCB86);
      int aim = geometry.direction();
      code.at(0xCB89);
      game.wMem(FREE_KICK_AIM_OPERAND, aim);
      code.at(0xCB8E);
      game.ball.direction(aim ^ Entity.HALF_TURN);
      code.at(0xCB93);
      game.A(1);
      code.call(game::projectPositionBAlongHeading);
      code.at(0xCB96);
      code.call(game::testStoppedAtPositionB);
      if (game.flag(64, true)) {
         game.iy().steerFromA(0xCB99);
         return;
      }
      code.at(0xCB9C);
      code.call(game::testRestartKickReady);
      code.at(0xCB9F);
      aim = game.mem(FREE_KICK_AIM_OPERAND);
      code.at(0xCBA1);
      geometry.direction(aim);
      code.at(0xCBA4);
      if (!code.branch(0xCBA7, taker.direction() != aim)) {
         code.at(0xCBA9);
         if (code.branch(0xCBAD, game.cells.get(Emlyn.RESTART_KICK_READY) != 0)) {
            aimFreeKick(taker);
            game.ball.lastTouch(0xCBE2, taker.identity(0xCBDF));
            code.at(0xCBE7);
            game.cells.set(Emlyn.KICKER_LOCKOUT, 0xFF);
            code.at(0xCBEA);
            turn = game.match.entityInTurn();
            code.at(0xCBED);
            game.ball.heldBy(turn);
            code.jump(0xCBF0, 0xCA55);
            kick(0);
            return;
         }
      }
      game.iy().arrived(0xCBAF);
   }

   /** $CBB2: la mitad de las veces (bit 0 de R), en la zona 4 de la camara, al arco ($D40B, $CB08, 10 de potencia mas) si queda a menos de 0x1A de su rumbo; si no, a quien tirarle ($CDF9, $CAF0). */
   private void aimFreeKick(Entity taker) {
      code.at(0xCBB2);
      if (!code.branch(0xCBB5, (game.R() & 1) != 0)) {
         code.at(0xCBB7);
         code.call(game::classifyCameraZone);
         code.at(0xCBBA);
         if (!code.branch(0xCBBF, game.mem(Emlyn.CAMERA_ZONE) != 4)) {
            code.at(0xCBC1);
            game.geometry.attackedGoalAsB();
            code.at(0xCBC4);
            code.call(game::aimKickAtPositionB);
            code.at(0xCBC7);
            code.call(game::addTenToKickPower);
            code.at(0xCBCA);
            game.wMem(Emlyn.COMPUTER_KICK_POWER, game.A());
            code.at(0xCBCD);
            int kick = game.cells.get(Emlyn.COMPUTER_KICK_DIRECTION);
            code.at(0xCBD0);
            if (code.branch(0xCBD7, (kick - taker.direction() + 0x1A & 0xFF) < 0x38))
               return;
         }
      }
      code.at(0xCBD9);
      code.call(game::aimAtHumanTeammateOrLeader);
      code.at(0xCBDC);
      code.call(game::chooseRestartKick);
   }

   /**
    * $D2EB: el penal (estado 12); la IA le saca el mando a un humano. Segun BALL_PLACED: 0 coloca la pelota ($CBF3); 1 va al punto (X 0x1FD, o 0x67 si el ultimo
    * toque fue del equipo con el bit 7) y ahi, mirando al arco (0x20 o 0x60), suelta el joystick y arranca el temporizador; 2 espera 100 ticks (desde el 75 suena el canal 0 de SOUND_TRIGGERS, con lo esperado); 3 con la pelota
    * elige al azar direccion, tipo y potencia de PENALTY_KICKS (si no los tiene) y sin ella va al arco ($CF8E); despues, patea cuando la pelota deja de ser suya.
    */
   private void penalty() {
      Entity taker = game.iy();
      if (human(0xD2EB)) {
         code.at(0xD2F0);
         taker.set(Emlyn.ENTITY_FROZEN, 0x80);
      }
      code.at(0xD2F3);
      int placed = game.cells.get(Emlyn.BALL_PLACED);
      if (code.branch(0xD2F7, placed == 0)) {
         placeBall();
         return;
      }
      if (placed == 1) {
         toPenaltySpot(taker);
         return;
      }
      code.jump(0xD2FB, 0xD333);
      if (placed == 2) {
         code.at(0xD338);
         game.A(0x64);
         code.call(game::testTimerElapsed);
         if (code.branch(0xD33B, game.flag(64, false))) {
            nextPenaltyPhase();
            return;
         }
         int waited = game.A();
         if (waited >= 0x4B) {
            code.at(0xD341);
            game.wMem(Emlyn.SOUND_TRIGGERS, waited);
            code.jump(0xD344, 0xD330);
         } else
            code.jump(0xD33F, 0xD330);
         game.match.endTurn(0xD330);
         return;
      }
      code.jump(0xD334, 0xD34C);
      if (placed == 3) {
         chooseShot(taker);
         return;
      }
      code.at(0xD38D);
      int turn = game.match.entityInTurn();
      code.at(0xD390);
      if (game.ball.owner() != turn) {
         resumePlay(0xD393);
         return;
      }
      code.jump(0xD391, 0xD330);
      game.match.endTurn(0xD330);
   }

   /** $D2FD: BALL_OUT_X = el punto del penal; parado ahi y mirando al arco suelta el joystick, pasa a la espera y arranca el temporizador ($B6EF). */
   private void toPenaltySpot(Entity taker) {
      boolean left = game.ball.lastTouch(0xD300).isLeft();
      code.branch(0xD304, !left);
      code.at(0xD309);
      game.cells.set16(Emlyn.BALL_OUT_X, left ? 0x67 : 0x1FD);
      code.at(0xD30C);
      if (!atSpot(0xD30F))
         return;
      int aim = game.ball.lastTouch(0xD312).isLeft() ? Entity.LEFT : Entity.RIGHT;
      code.branch(0xD318, aim == Entity.RIGHT);
      code.at(0xD31C);
      boolean facing = taker.direction() == aim;
      code.at(0xD31F);
      game.geometry.direction(aim);
      if (!facing) {
         game.iy().arrived(0xD322);
         return;
      }
      code.at(0xD325);
      taker.releaseJoystick();
      code.at(0xD32C);
      game.cells.set(Emlyn.BALL_PLACED, game.cells.get(Emlyn.BALL_PLACED) + 1 & 0xFF);
      code.at(0xD32D);
      code.call(game::startTimer);
      game.match.endTurn(0xD330);
   }

   /** $D34F: sin la pelota va hacia el arco que ataca ($CF8E); con ella anota LAST_KICKER_IDENTITY y, si KICK_POWER es 0, sortea una fila de PENALTY_KICKS: direccion (sumada a su rumbo), tipo y potencia. Suelta el joystick y pasa a patear. */
   private void chooseShot(Entity taker) {
      code.at(0xD352);
      int turn = game.match.entityInTurn();
      code.at(0xD355);
      if (game.ball.owner() != turn) {
         code.at(0xCF8E);
         game.geometry.attackedGoalAsB();
         game.iy().steer(0xCF91);
         return;
      }
      Entity.Identity identity = taker.identity(0xD359);
      code.at(0xD35C);
      identity.store(game, Emlyn.LAST_KICKER_IDENTITY);
      code.at(0xD35F);
      if (!code.branch(0xD363, game.cells.get(Emlyn.KICK_POWER) != 0)) {
         code.at(0xD365);
         int shot = PENALTY_KICKS + 3 * (game.R() & 7);
         code.at(0xD373);
         int heading = taker.direction();
         code.at(0xD376);
         int direction = heading + game.mem(shot) & 0xFF;
         code.at(0xD377);
         game.cells.set(Emlyn.COMPUTER_KICK_DIRECTION, direction);
         code.at(0xD37B);
         int type = game.mem(shot + 1);
         code.at(0xD37C);
         game.cells.set(Emlyn.KICK_TYPE, type);
         code.at(0xD380);
         int power = game.mem(shot + 2);
         code.at(0xD381);
         game.cells.set(Emlyn.KICK_POWER, power);
      }
      code.at(0xD384);
      taker.releaseJoystick();
      code.jump(0xD388, 0xD346);
      nextPenaltyPhase();
   }

   /** $D346: BALL_PLACED++ y termina el turno. */
   private void nextPenaltyPhase() {
      code.at(0xD349);
      game.cells.set(Emlyn.BALL_PLACED, game.cells.get(Emlyn.BALL_PLACED) + 1 & 0xFF);
      code.jump(0xD34A, 0xD330);
      game.match.endTurn(0xD330);
   }

   /** $C93C (CALL desde at): la maneja un humano (bits 7 y 6 de ENTITY_CONTROL == 0x80). */
   boolean human(int at) {
      code.at(at);
      return code.call(0xC93C, () -> {
         Entity.Control control = game.iy().control(0xC93C);
         code.at(0xC943);
         return control.isHuman();
      });
   }

   /** $C944 (CALL desde at): si es de un humano, ENTITY_FROZEN = 0x80: la IA le saca el mando mientras lo aparta. */
   private void takeOver(int at) {
      code.at(at);
      code.call(0xC944, () -> {
         if (!human(0xC944)) {
            code.exit(0xC947);
            return null;
         }
         code.at(0xC948);
         game.iy().set(Emlyn.ENTITY_FROZEN, 0x80);
         code.at(0xC94B);
         return null;
      });
   }

   /** $C911: dentro del area (testInsidePenaltyArea) sale caminando; si no, devuelve el mando (unfreeze). */
   void leaveArea() {
      code.at(0xC911);
      code.call(game::testInsidePenaltyArea);
      stepOut();
   }

   /** $C914: con el acarreo de la prueba de area que hizo el llamador. */
   void stepOut() {
      if (code.branch(0xC914, game.flag(1, true)))
         game.ai.unfreeze();
      else
         walkOut();
   }

   /** $C916: POSITION_B = HL (lo deja la prueba de area) 3 unidades hacia el centro, segun el extremo de la cancha a la vista; la IA toma el mando y conduce. */
   void walkOut() {
      code.at(0xC916);
      int step = 3;
      if (code.branch(0xC91B, game.match.rightEndInView()))
         step = -3;
      code.at(0xC926);
      game.geometry.bX(game.HL() + step & 0xFFFF);
      takeOver(0xC929);
      game.iy().steerFromA(0xC92C);
   }

   /**
    * $C94C (CALL desde back - 3): en la reanudacion del rival (LAST_TOUCH_IDENTITY de otro equipo), a menos de 65 de la pelota (POSITION_B) se aleja: direccion
    * contraria, o de costado a menos de 23 de las lineas de Y 0x41 y 0xA6 o pasada la linea inclinada a 33 del fondo; la IA toma el mando, WORK_DIRECTION = su
    * rumbo y conduce ($B4BB). Si no, devuelve el mando: un humano termina el turno ($B42A), el resto vuelve al llamador. Devuelve si termino el turno.
    */
   boolean keepDistance(int back) {
      Entity entity = game.iy();
      Geometry geometry = game.geometry;
      game.push(back);
      code.enter(0xC94C);
      Entity.Identity touch = game.ball.lastTouch(0xC94C);
      if (touch.sameTeam(entity.identity(0xC94F)))
         return giveBack(entity, back, 0xC953);
      code.at(0xC955);
      geometry.measureDirection();
      code.at(0xC958);
      geometry.measureDistance();
      code.at(0xC95B);
      if (geometry.distanceHigh() != 0)
         return giveBack(entity, back, 0xC95F);
      code.at(0xC961);
      if (geometry.distanceLow() >= 0x41)
         return giveBack(entity, back, 0xC966);
      code.at(0xC968);
      int away = geometry.direction() ^ Entity.HALF_TURN;
      code.at(0xC96D);
      geometry.direction(away);
      code.at(0xC970);
      int ballY = geometry.bY();
      code.at(0xC977);
      int margin;
      if (code.branch(0xC97C, geometry.aY() < ballY)) {
         margin = ballY - 0x41 & 0xFF;
      } else
         margin = 0xA6 - ballY & 0xFF;
      if (margin < 0x17) {
         code.at(0xC987);
         geometry.direction(0x20);
         code.at(0xC98A);
         game.HL(geometry.aX());
         code.at(0xC98D);
         code.call(game::compareWithPositionBX);
         if (!code.branch(0xC990, game.flag(1, false))) {
            code.at(0xC994);
            geometry.direction(0x60);
         }
      }
      code.at(0xC999);
      game.A(0x21);
      code.call(game::testBeyondSlantedLine);
      if (game.flag(1, false)) {
         code.at(0xC99E);
         boolean left = game.mem(Emlyn.POSITION_B + 1) == 0;
         code.branch(0xC9A4, left);
         code.at(0xC9A8);
         geometry.direction(left ? Entity.RIGHT : Entity.LEFT);
      } else
         code.jump(0xC99C, 0xC9AB);
      takeOver(0xC9AB);
      code.at(0xC9AE);
      game.HL(game.pop());
      code.at(0xC9AF);
      int heading = entity.direction();
      code.at(0xC9B2);
      geometry.workDirection(heading);
      game.iy().steerMeasured(0xC9B5);
      return true;
   }

   /** $C9B8 (saltando desde at): ENTITY_FROZEN = 0; un humano descarta el retorno y termina el turno, el resto vuelve al llamador. */
   private boolean giveBack(Entity entity, int back, int at) {
      code.jump(at, 0xC9B8);
      code.at(0xC9BA);
      entity.set(Emlyn.ENTITY_FROZEN, 0);
      code.jump(0xC9BD, 0xC92F);
      if (human(0xC92F)) {
         code.at(0xC933);
         if (!entity.frozen()) {
            code.at(0xC938);
            game.HL(game.pop());
            game.match.endTurn(0xC939);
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
