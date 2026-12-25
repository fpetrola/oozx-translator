package com.fpetrola.z80.minizx.emulation;

import java.util.OptionalInt;

/** La IA de la computadora: reparto de roles ($C614), el turno ($C6F2), el despacho por rol ($C760), la marca ($C794) y el apoyo ($C843). Lee el partido por Match, pero es otro concepto y Match ya era mitad IA. */
class Ai {
   /** Sus celdas en campos (Emlyn.cells): el turno y sus vueltas, el que lleva el juego, el reparto pendiente, el pase y la direccion del tiro decididos. */
   static final int[] CELLS = {Emlyn.ROUND_ROBIN_ENTITY, Emlyn.ROUND_ROBIN_LAPS, Emlyn.POSSESSION_LEADER, Emlyn.ROLES_STALE, Emlyn.PASS_TARGET, Emlyn.COMPUTER_KICK_DIRECTION};
   private static final int STATE_ROUTINES = 0xC778;
   private final Emlyn game;
   private final Z80Code code;
   private final Entity.Conduct[] conducts;

   Ai(Emlyn game) {
      this.game = game;
      code = game.code;
      Keeper keeper = game.keeper;
      Restart restart = game.restart;
      conducts = new Entity.Conduct[] {keeper::guardGoal, game.chaser::play, this::supportAhead, this::supportSide, this::supportBehind, restart::throwIn, restart::toCorner, restart::aimCorner,
            restart::placeBall, restart::goalKick, keeper::holdBall, restart::freeKick, restart::penalty};
   }

   /** POSSESSION_LEADER: el que lleva el juego. */
   int leader() {
      return game.cells.get(Emlyn.POSSESSION_LEADER);
   }

   /** COMPUTER_KICK_DIRECTION: hacia donde decidio patear la computadora. */
   int kickAim() {
      return game.cells.get(Emlyn.COMPUTER_KICK_DIRECTION);
   }

   void aimKick(int direction) {
      game.cells.set(Emlyn.COMPUTER_KICK_DIRECTION, direction);
   }

   /** PASS_TARGET: el companero elegido para el pase, con el bit 7; 0 si no hay. */
   int passTarget() {
      return game.cells.get(Emlyn.PASS_TARGET);
   }

   void passTarget(int target) {
      game.cells.set(Emlyn.PASS_TARGET, target);
   }

   int entityInTurn() {
      return game.cells.get(Emlyn.ROUND_ROBIN_ENTITY);
   }

   Player inTurn(int at) {
      code.at(at);
      return game.player(Emlyn.ENTITIES + entityInTurn());
   }

   /** $B42A (saltando desde from): termina el turno del jugador de la computadora. */
   void endTurn(int from) {
      code.jump(from, 0xB42A);
   }

   /** $B3C4: tarea 6: el jugador en turno. Con Y menor que 22 ya salio de la cancha y se detiene (en el fin del tiempo deja su lugar a otro); fuera de juego va a donde manda la fase. */
   void turn() {
      code.enter(0xB3C4);
      game.asIY(0xB3C7, entityInTurn());
      Player player = game.iy();
      int y = player.y();
      if (!code.branch(0xB3CF, y >= 22)) {
         player.speed(0);
         player.releaseJoystick();
         if (!code.branch(0xB3DD, !game.match.state(0xB3D9).equals(Match.State.HALF_END)))
            game.$93CB_16();
      } else if (!isWaiting(player, y)) {
         Entity.Action action = player.action();
         boolean busy = !code.branch(0xB455, action == Entity.Action.RUN) && code.branch(0xB459, action != Entity.Action.CELEBRATE);
         Match.State state = busy ? Match.State.PLAY : game.match.state(0xB45B);
         if (!busy && code.branch(0xB45F, !state.contested()))
            offPlay(player, state);
         else if (!live())
            return;
      }
      advance();
   }

   /** $B43A: todavia esta entrando a la cancha, o soltando el disparo. */
   private boolean isWaiting(Player player, int y) {
      if (!code.branch(0xB43C, y >= 0x41) && code.branch(0xB442, game.match.state(0xB43E).equals(Match.State.KICKOFF)))
         return true;
      return !code.branch(0xB449, player.joystick(0xB444).hasFireBit()) && code.branch(0xB44F, !player.fireHeld(0xB44B).isIdle());
   }

   /** $B465: antes del saque, a la formacion; en el fin del tiempo, al tunel; despues de un gol lo festeja quien lo hizo y el resto queda parado. */
   private void offPlay(Player player, Match.State state) {
      if (code.branch(0xB465, state.equals(Match.State.KICKOFF)) || !code.branch(0xB468, state.equals(Match.State.HALF_END)) && code.branch(0xB46B, state.equals(Match.State.BACK_TO_CENTRE))) {
         code.at(0xB4AC);
         code.call(() -> formationPlace(player));
         player.steer();
      } else if (state.equals(Match.State.HALF_END))
         player.walkOff();
      else if (code.branch(0xB46E, state.equals(Match.State.GOAL_PAUSE)) || code.branch(0xB476, !game.ball.lastKicker(0xB470).equals(player.identity(0xB473))))
         player.standStill(0xB4A2);
      else
         game.celebrateGoal();
   }

   /** $C41C: con la pelota en juego: la atajada del arquero, cada 8 ticks (o con algo pendiente) el arbitro y los roles, y despues decide alguien. false si el arbitro corta la tarea. */
   private boolean live() {
      code.jump(0xB462, 0xC41C);
      if (!code.branch(0xC420, game.ball.touchCooldown() != 0) && game.match.state(0xC422).equals(Match.State.PLAY)) {
         code.at(0xC427);
         code.callTaken(game.keeper::tryToSave);
      }
      game.cells.set(Emlyn.ATTACKING_SIDE, game.ball.lastTouch(0xC42A).teamBit());
      if ((code.branch(0xC436, game.cells.get(Emlyn.ROLES_STALE) != 0) || code.branch(0xC43D, game.match.everyTicks(7)) || !code.branch(0xC443, !game.ball.outOfPlay())) && !referee())
         return false;
      code.enter(0xC673);
      code.at(0xC673);
      game.ball.asIX();
      game.geometry.copyB(0xC677, game.ball);
      do
         game.asIY(0xC67D, entityInTurn());
      while (!decides(game.iy()));
      return true;
   }

   /** $C446: nadie sigue con el rol de una reanudacion anterior; si no hay una en curso, los humanos recuperan el mando y se mira si salio la pelota. Despues reparte los roles; false si falta el que saca. */
   private boolean referee() {
      game.cells.set(Emlyn.ROLES_STALE, 0);
      Entity.Role taker = game.match.state(0xC44B).taker();
      game.roster.each(0xC457, 0xC460, player -> {
         if (code.branch(0xC458, player.role().equals(taker)))
            return;
         code.at(0xC45A);
         if (!code.branch(0xC45C, player.role().equals(Entity.Role.CHASER))) {
            code.at(0xC45E);
            player.role(Entity.Role.FREE);
         }
      });
      if (!code.branch(0xC463, !taker.equals(Entity.Role.FREE))) {
         game.roster.each(0xC46B, 0xC46D, Player::thaw);
         if (!game.restart.judge())
            return false;
      }
      assignRoles();
      return true;
   }

   /** $C680: si juega el; si no, el turno queda en el lugar anterior. */
   private boolean decides(Player player) {
      if (code.branch(0xC687, !player.control(0xC680).isHuman())) {
         if (takeTurn(player))
            return true;
      } else if (makesRoom(player)) {
         code.jump(0xC69D, 0xC760);
         dispatch(player);
         return true;
      }
      int next = entityInTurn() - 1 & 0xFF;
      if (!code.branch(0xC6B0, next < 0x80)) {
         game.cells.set(Emlyn.ROUND_ROBIN_LAPS, game.cells.get(Emlyn.ROUND_ROBIN_LAPS) + 1 & 0xFF);
         next = 6;
      }
      game.cells.set(Emlyn.ROUND_ROBIN_ENTITY, next);
      code.jump(0xC6BF, 0xC67A);
      return false;
   }

   /** $C689: al humano lo mueve la IA solo en una reanudacion: a cualquiera en el saque de arco y el penal, en el corner y el tiro libre al del equipo que no saca. */
   private boolean makesRoom(Player human) {
      Match.State state = game.match.state(0xC689);
      if (code.branch(0xC68E, state.before(Match.State.CORNER)))
         return false;
      if (code.branch(0xC692, !state.before(Match.State.PLACE_BALL))) {
         if (code.branch(0xC6A2, state.before(Match.State.KEEPER_HOLDS_BALL)))
            return true;
         if (!code.branch(0xC6A6, state.equals(Match.State.FREE_KICK)))
            return code.branch(0xC6AA, state.equals(Match.State.PENALTY));
      }
      return !code.branch(0xC69A, game.ball.lastTouch(0xC694).sameTeam(human.identity(0xC697)));
   }

   /** $B42A: el turno pasa al lugar anterior; despues del 0, al 6, con una vuelta mas. */
   private void advance() {
      code.enter(0xB42A);
      code.at(0xB42D);
      int next = game.cells.value(Emlyn.ROUND_ROBIN_ENTITY) - 1 & 0xFF;
      game.cells.store(Emlyn.ROUND_ROBIN_ENTITY, next);
      if (!code.branch(0xB42E, next < 0x80)) {
         code.at(0xB431);
         game.cells.store(Emlyn.ROUND_ROBIN_ENTITY, 6);
         code.at(0xB436);
         game.cells.store(Emlyn.ROUND_ROBIN_LAPS, game.cells.value(Emlyn.ROUND_ROBIN_LAPS) + 1 & 0xFF);
      }
      code.exit(0xB437);
   }

   /** $C6F2: decide ahora la entidad de la computadora en IY? El estado 0, las reanudaciones (5 o mas) y el perseguidor del equipo del humano, siempre; el resto cuando paso su periodo (DECISION_PERIODS; el del perseguidor rival sale del nivel). La marca o el apoyo fuera de su zona vuelve a ella (formation). Devuelve si jugo el turno; si no, sigue la entidad anterior ($C6AC). */
   private boolean takeTurn(Player player) {
      code.enter(0xC6F2);
      Entity.Role role = player.role(0xC6F2);
      code.at(0xC6F5);
      if (role.equals(Entity.Role.FREE))
         return decide(player, 0xC6F6);
      code.at(0xC6F6);
      Entity.Role period = role;
      if (role.isMarker()) {
         period = new Entity.Role(entityInTurn() + 5 & 0xFF);
      } else {
         code.at(0xC702);
         if (role.takesRestart())
            return decide(player, 0xC704);
         code.at(0xC706);
         if (!code.branch(0xC708, !role.equals(Entity.Role.CHASER)))
            return chaserDecides(player);
      }
      period.store(game, Emlyn.PERIOD_INDEX_OPERAND);
      if (code.branch(0xC73F, !inZone(0xC73C, player))) {
         formation(player);
         return true;
      }
      return periodElapsed(player, game.cells.get(Emlyn.PERIOD_INDEX_OPERAND));
   }

   /** $C70A: el perseguidor rival (levelApplies) copia los 3 bytes de su nivel de SKILL_TABLE: SKILL_LUCK_LIMIT, PUSH_AHEAD_CHANCE y su periodo. */
   private boolean chaserDecides(Player player) {
      if (!levelApplies(0xC70A, player))
         return decide(player, 0xC70D);
      int skill = Emlyn.SKILL_TABLE + 3 * game.match.skillLevel(0xC717);
      code.at(0xC725);
      int luck = game.mem(skill & 0xFFFF);
      game.cells.set(Emlyn.SKILL_LUCK_LIMIT, luck);
      code.at(0xC72A);
      int push = game.mem(skill + 1 & 0xFFFF);
      game.cells.set(Emlyn.PUSH_AHEAD_CHANCE, push);
      code.at(0xC72F);
      int period = game.mem(skill + 2 & 0xFFFF);
      int team = player.inFirstTeam(0xC733) ? 0 : 1;
      code.at(0xC736);
      game.wMem(Emlyn.DECISION_PERIODS + team, period);
      code.jump(0xC737, 0xC744);
      return periodElapsed(player, team);
   }

   /** $D60A (CALL en call): se le aplica el nivel: a todos en demostracion, a nadie en el modo 1 y, en el resto, al equipo contrario a FIRST_TEAM_SIDE. */
   boolean levelApplies(int call, Player player) {
      code.at(call);
      return code.call(0xD60A, () -> {
         Match.Mode mode = game.match.mode();
         if (!code.branch(0xD60F, mode.isDemo())) {
            if (mode.isHeadToHead() || game.match.firstTeam().sameTeam(player.identity(0xD617))) {
               code.exit(mode.isHeadToHead() ? 0xD613 : 0xD61A);
               return false;
            }
         }
         code.exit(0xD61E);
         return true;
      });
   }

   /** $C744: ROUND_ROBIN_LAPS - DECISION_STAMPS[indice] contra DECISION_PERIODS[indice]; si paso, anota la vuelta y juega. DE, HL e IX quedan como en el original: la marca en reanudacion ($C916) usa HL. */
   private boolean periodElapsed(Player player, int index) {
      int stamp = Emlyn.DECISION_STAMPS + index;
      code.at(0xC745);
      game.DE(index);
      code.at(0xC74A);
      game.HL(stamp);
      code.at(0xC74B);
      game.push(stamp);
      code.at(0xC74C);
      game.IX(game.pop());
      int laps = game.cells.get(Emlyn.ROUND_ROBIN_LAPS);
      int elapsed = laps - game.cells.get(stamp) & 0xFF;
      if (code.branch(0xC757, elapsed < game.cells.get(stamp + 12)))
         return false;
      int now = game.cells.get(Emlyn.ROUND_ROBIN_LAPS);
      game.cells.set(stamp, now);
      dispatch(player);
      return true;
   }

   private boolean decide(Player player, int from) {
      code.jump(from, 0xC760);
      dispatch(player);
      return true;
   }

   /** $C760: el jugador hace lo que manda su ENTITY_STATE: con el bit 7 marca a la entidad de los otros 7 bits; si no, la conducta de la tabla $C778. Un estado fuera de la tabla salta a cualquier lado: falla como el JP (HL) del juego. */
   private void dispatch(Player player) {
      code.enter(0xC760);
      code.at(0xC760);
      game.ball.asIX();
      Entity.Role state = player.role(0xC764);
      if (state.isMarker()) {
         code.at(0xC792);
         mark(player, state.marked());
         return;
      }
      int entry = state.entryIn(STATE_ROUTINES);
      code.at(0xC773);
      int low = game.mem(entry);
      code.at(0xC775);
      int routine = game.mem(entry + 1) << 8 | low;
      code.jump(0xC777, routine);
      state.conductIn(conducts, lost -> game.untranslated(routine)).play(player);
   }

   private void supportAhead(Player supporter) {
      code.at(0xC841);
      support(supporter, 0x23);
   }

   private void supportBehind(Player supporter) {
      code.jump(0xC9C2, 0xC843);
      support(supporter, 0xDD);
   }

   /** $C9C5: el apoyo al costado (estado 3): SQUARE_SUPPORT_Y = su Y si esta a 0x21 o mas del lider en Y; si no, la del lider corrida de a 0x32 hasta quedar entre 0x41 y 0xA6 (primero hacia abajo si el lider esta arriba de el). Se ubica sin corrimiento. */
   private void supportSide(Player supporter) {
      Geometry geometry = game.geometry;
      geometry.copyA(0xC9C5, supporter);
      geometry.copyB(0xC9CE, game.asIX(0xC9CB, leader()));
      geometry.measureDeltas(0xC9D1);
      int dy = geometry.deltaY();
      int y = geometry.aY();
      if (!code.branch(0xC9DC, dy >= 0x21)) {
         int other = geometry.bY();
         boolean down = other < y;
         code.branch(0xC9E3, !down);
         while (true) {
            if (down) {
               other = other + 0x32 & 0xFF;
               if (code.branch(0xC9E9, other < 0xA6))
                  break;
            }
            other = other - 0x32 & 0xFF;
            if (!code.branch(0xC9EF, other < 0x41))
               break;
            down = true;
         }
         y = other;
      }
      game.cells.set(Emlyn.SQUARE_SUPPORT_Y, y);
      code.jump(0xC9F6, 0xC843);
      support(supporter, 0);
   }

   /** $C794: el que marca (IY) a la entidad marked la anota en MARKED_ENTITY_OPERAND. Con el disparo apretado lo suelta y termina; si no, conduce: parado (practica, rival del primer equipo), a la formacion (fuera de su zona), segun la reanudacion ($C7CE) o al costado del marcado. */
   void mark(Player marker, int marked) {
      code.enter(0xC794);
      game.cells.set(Emlyn.MARKED_ENTITY_OPERAND, marked);
      if (marker.firePressed(0xC797)) {
         marker.releaseJoystick();
         endTurn(0xC7A6);
         return;
      }
      if (!code.branch(0xC7AD, game.cells.get(Emlyn.OPTION_PRACTISE) == 0)) {
         if (!marker.inFirstTeam(0xC7AF)) {
            code.at(0xC7B2);
            marker.standStill(0xC7B4);
            return;
         }
      }
      if (code.branch(0xC7C1, inZone(0xC7BE, marker))) {
         markInRestart(marker);
         return;
      }
      code.at(0xC7C1);
      code.jump(0xC7C3, 0xC83B);
      formation(marker);
   }

   /** $C7CE: en juego, corner (0xC6, 0xC7) y tiro libre (0xCB) se para al costado del marcado, en los tres ultimos alejandose antes de la pelota (keepDistance); en el saque de arco (0xC8 a 0xCA) un humano sale del area y el resto vuelve a la formacion; en el penal sale del area y de la medialuna. */
   private void markInRestart(Player marker) {
      Match.State state = game.match.state(0xC7CE);
      if (code.branch(0xC7D3, state.before(Match.State.PLACE_BALL))) {
         if (code.branch(0xC7E6, state.before(Match.State.CORNER))) {
            markTarget(marker);
            return;
         }
      } else if (code.branch(0xC7D9, state.before(Match.State.FREE_KICK))) {
         if (marker.isHuman(0xC7C6)) {
            code.jump(0xC7CB, 0xC911);
            game.restart.leaveArea(marker);
         } else {
            code.jump(0xC7C3, 0xC83B);
            formation(marker);
         }
         return;
      } else if (!code.branch(0xC7D7, state.equals(Match.State.FREE_KICK))) {
         game.geometry.copyA(0xC7DB, marker);
         OptionalInt line = game.restart.insideArea(0xC7DE, marker, true);
         code.jump(0xC7E1, 0xC914);
         game.restart.stepOut(marker, line);
         return;
      }
      game.geometry.copyA(0xC7E8, marker);
      code.at(0xC7EB);
      if (!game.restart.keepDistance(marker, 0xC7EE))
         markTarget(marker);
   }

   boolean inZone(int call, Player player) {
      code.at(call);
      return code.call(0xADF0, () -> inZone(player));
   }

   /** $ADF0: CAMERA_ZONE = la zona de la camara desde el arco propio, ATTACKING_SIDE = el equipo del jugador. Devuelve si por su numero le toca esa zona; en la vuelta al medio, siempre al 7 rival del que saca. */
   boolean inZone(Player player) {
      code.enter(0xADF0);
      code.push(0xADF0);
      code.push(0xADF1);
      code.push(0xADF2);
      int zone = game.camera.zone();
      Entity.Identity identity = player.identity(0xAE08);
      code.push(0xAE0B);
      game.cells.set(Emlyn.SCRATCH_ENTITY, identity.number());
      code.pop(0xAE11);
      game.cells.set(Emlyn.ATTACKING_SIDE, identity.teamBit());
      if (!code.branch(0xAE18, !identity.isLeft()))
         zone = 4 - zone & 0xFF;
      game.cells.set(Emlyn.CAMERA_ZONE, zone);
      boolean outside = false;
      if (!code.branch(0xAE27, !game.match.state(0xAE22).equals(Match.State.BACK_TO_CENTRE)))
         outside = code.branch(0xAE31, (game.cells.get(Emlyn.KICKOFF_SIDE) ^ player.identity(0xAE2C).code()) == 0x87);
      if (!outside) {
         int number = game.cells.get(Emlyn.SCRATCH_ENTITY), range = Emlyn.ZONE_NUMBER_RANGES + 2 * zone;
         code.at(0xAE3D);
         outside = code.branch(0xAE3E, number < game.mem(range));
         if (!outside) {
            code.at(0xAE41);
            outside = code.branch(0xAE42, number >= game.mem(range + 1));
         }
      }
      code.pop(0xAE4A);
      code.pop(0xAE4B);
      code.pop(0xAE4C);
      code.exit(0xAE4E);
      return !outside;
   }

   /** $C83B: va a su lugar en la formacion. */
   void formation(Player player) {
      code.enter(0xC83B);
      code.at(0xC83B);
      code.call(() -> formationPlace(player));
      player.steer(0xC83E);
   }

   /** $B641: POSITION_B = su lugar en la formacion; antes del saque el 7 y el 9 del que saca van a la pelota, en el centro. */
   void formationPlace(Player player) {
      Geometry geometry = game.geometry;
      code.enter(0xB641);
      code.push(0xB641);
      Entity.Identity identity = player.identity(0xB642);
      code.push(0xB645);
      code.at(0xB64F);
      int y = game.mem(Emlyn.FORMATION_Y + identity.number());
      geometry.bY(y);
      code.pop(0xB653);
      int place = Emlyn.FORMATION_X + 2 * identity.number();
      if (!code.branch(0xB65B, !identity.isLeft()))
         place += 22;
      code.at(0xB660);
      int low = game.mem(place);
      geometry.bXLow(low);
      code.at(0xB665);
      int high = game.mem(place + 1);
      game.cells.set(Emlyn.POSITION_B + 1, high);
      if (!code.branch(0xB66D, game.match.state(0xB669).contested())) {
         int fromKicker = game.cells.get(Emlyn.KICKOFF_SIDE) ^ player.identity(0xB672).code();
         if (!code.branch(0xB677, fromKicker != 7)) {
            geometry.bY(0x6C);
            geometry.bX(code.branch(0xB685, game.cells.get(Emlyn.KICKOFF_SIDE) < 0x80) ? 0x12E : 0x136);
         } else if (!code.branch(0xB68D, fromKicker != 0x89))
            geometry.bX(code.branch(0xB696, game.cells.get(Emlyn.KICKOFF_SIDE) >= 0x80) ? 0x10D : 0x156);
      }
      code.pop(0xB69D);
      code.exit(0xB69E);
   }

   /**
    * $C843: el apoyo en IY (estados 2, 3 y 4) con offset = su corrimiento en X respecto del lider (+35, 0, -35), que queda en WORK_DIRECTION. Con el disparo
    * apretado lo suelta y termina ($B42A); si no, se ubica (en las reanudaciones de MATCH_STATE 0xC6 o mas, supportInRestart) y conduce.
    */
   private void support(Player supporter, int offset) {
      code.enter(0xC843);
      game.cells.set(Emlyn.WORK_DIRECTION, offset);
      if (supporter.firePressed(0xC846)) {
         supporter.releaseJoystick();
         endTurn(0xC854);
         return;
      }
      game.geometry.copyA(0xC857, supporter);
      Match.State state = game.match.state(0xC85A);
      if (!state.before(Match.State.CORNER)) {
         supportInRestart(supporter, state);
         return;
      }
      code.jump(0xC85F, 0xC885);
      place(supporter);
   }

   /** $C861: en corner (0xC6, 0xC7) y tiro libre (0xCB) se aleja de la pelota (keepDistance, POSITION_B = la pelota) antes de ubicarse; en el saque de arco (0xC8, 0xC9) sale del area; en el penal (0xCC) sale del area y de la medialuna. */
   private void supportInRestart(Player supporter, Match.State state) {
      boolean freeKick = state.equals(Match.State.FREE_KICK);
      if (state.before(Match.State.PLACE_BALL) || freeKick) {
         code.branch(0xC863, freeKick);
         code.at(0xC865);
         game.ball.asIX();
         game.geometry.copyB(0xC869, game.ball);
         code.at(0xC86C);
         if (!game.restart.keepDistance(supporter, 0xC86F)) {
            code.jump(0xC86F, 0xC885);
            place(supporter);
         }
         return;
      }
      code.jump(0xC863, 0xC872);
      if (code.branch(0xC874, state.before(Match.State.KEEPER_HOLDS_BALL)))
         game.restart.leaveArea(supporter);
      else if (code.branch(0xC87D, !state.equals(Match.State.PENALTY)))
         place(supporter);
      else {
         OptionalInt line = game.restart.insideArea(0xC87F, supporter, true);
         if (code.branch(0xC882, line.isPresent()))
            game.restart.walkOut(supporter, line.getAsInt());
         else {
            code.at(0xC882);
            place(supporter);
         }
      }
   }

   /**
    * $C885: pasada la linea inclinada a 19 del fondo (testBeyondSlantedLine) vuelve hacia adentro; si no, POSITION_B = el lider (POSSESSION_LEADER) mas el
    * corrimiento (con el signo cambiado para el equipo con el bit 7, sin bajar de 0), a su propia Y o, el estado 3, a SQUARE_SUPPORT_Y (operando de $C900 que
    * escribe $C9F1). Sigue en $C90A.
    */
   private void place(Player supporter) {
      Geometry geometry = game.geometry;
      code.enter(0xC885);
      supporter.targetSelf(0xC885);
      if (geometry.goalLineBeforeB(0xC88E, 0x13).isPresent()) {
         escape(supporter);
         return;
      }
      geometry.copyB(0xC8D1, game.asIX(0xC8CE, leader()));
      int offset = (byte) game.cells.get(Emlyn.WORK_DIRECTION);
      code.branch(0xC8DB, offset >= 0);
      if (!code.branch(0xC8E3, !supporter.identity(0xC8DF).isLeft()))
         offset = ~offset;
      int x = geometry.bX() + offset & 0xFFFF;
      if (!code.branch(0xC8F1, x < 0x8000)) {
         code.at(0xC8F3);
         x = 0;
      }
      geometry.bX(x);
      int y;
      if (supporter.role(0xC8F9).equals(Entity.Role.SUPPORT_SIDE)) {
         y = game.cells.get(Emlyn.SQUARE_SUPPORT_Y);
      } else {
         y = geometry.aY();
      }
      geometry.bY(y);
      supporter.unfreeze();
   }

   /** $C893: cerca del fondo vuelve a Y 0x9F si esta arriba de 0x48, o entre 0x48 y 0x9F mirando abajo (rumbo 0x30 a 0x6F); si no, a 0x48. La X baja segun el extremo de la cancha a la vista. */
   private void escape(Player supporter) {
      int y = game.geometry.bY();
      boolean down = y < 0x48;
      if (down)
         code.jump(0xC898, 0xC8A7);
      else if (!code.branch(0xC89C, y >= 0x9F)) {
         down = (supporter.direction() - 0x30 & 0xFF) < 0x40;
         code.branch(0xC8A5, !down);
      }
      code.at(down ? 0xC8A9 : 0xC8B7);
      boolean right = game.match.rightEndInView();
      if (down)
         code.jump(right ? 0xC8AF : 0xC8B3, 0xC8C1);
      else
         code.branch(0xC8BD, right);
      game.geometry.bXLow(down ? right ? 0x41 : 0x34 : right ? 0x26 : 0x4F);
      game.geometry.bY(down ? 0x9F : 0x48);
      supporter.steerFromA(0xC8C8);
   }

   /** $C7EE: el que marca (IY) se para al costado del marcado (MARKED_ENTITY_OPERAND, escrito en $C794): POSITION_B = el marcado + MARK_OFFSETS[direccion del marcado hacia la pelota, o hacia el arco propio en la zona 0]. Sigue en la conduccion ($B4AF). */
   private void markTarget(Player marker) {
      Geometry geometry = game.geometry;
      code.enter(0xC7EE);
      int marked = game.cells.get(Emlyn.MARKED_ENTITY_OPERAND);
      code.at(0xC7F0);
      game.push(game.IY());
      geometry.copyA(0xC7F5, game.asIY(0xC7F2, marked));
      code.at(0xC7F8);
      game.IY(game.pop());
      if (!code.branch(0xC7FE, game.cells.get(Emlyn.CAMERA_ZONE) != 0)) {
         geometry.ownGoalAsB(0xC800, marker);
      }
      geometry.measureDirection(0xC803);
      int direction = geometry.direction();
      int offset = Emlyn.MARK_OFFSETS + ((direction >> 3 | direction << 5) & 0xFF);
      int y = geometry.aY();
      code.at(0xC816);
      y = y + game.mem(offset) & 0xFF;
      geometry.bY(y);
      code.at(0xC81B);
      int dx = (byte) game.mem(offset + 1);
      code.branch(0xC81E, dx >= 0);
      int x = geometry.aX();
      geometry.bX(x + dx & 0xFFFF);
      marker.steer(0xC828);
   }

   /** $C614: reparto de roles: la pelota adelantada segun su velocidad es el destino; el equipo que ataca elige perseguidor y sus tres apoyos (estados 2, 3 y 4); despues el otro equipo elige perseguidor y pone un marcador sobre cada apoyo. Los apoyos quedan escritos en los operandos de $C65E, $C666 y $C66E, que se releen ahi. */
   void assignRoles() {
      code.at(0xC614);
      game.IX(game.ball.base);
      game.geometry.copyB(0xC618, game.ball);
      int lead = game.ball.speed() >> 4;
      game.geometry.lead(0xC626, game.ball, lead);
      code.at(0xC629);
      code.call(0xD46B, this::chooseChaser);
      int chaser = game.cells.get(Emlyn.CHOSEN_ENTITY);
      game.cells.set(Emlyn.POSSESSION_LEADER, chaser);
      for (int role = 2; role <= 4; role++) {
         int at = 0xC632 + (role - 2) * 10;
         code.at(at);
         int supporter = code.call(0xD5AD, this::mostAdvancedFreeTeammate);
         code.at(at + 3);
         game.wMem(Emlyn.MARKED_ATTACKER_OPERANDS + (role - 2) * 8, supporter);
         game.ix().role(at + 6, new Entity.Role(role));
      }
      int side = game.cells.get(Emlyn.ATTACKING_SIDE);
      game.cells.set(Emlyn.ATTACKING_SIDE, side ^ 0x80);
      code.at(0xC658);
      code.call(0xD46B, this::chooseChaser);
      for (int support = 0; support < 3; support++) {
         int at = 0xC65B + support * 8;
         code.at(at);
         code.call(0xD5AD, this::mostAdvancedFreeTeammate);
         code.at(at + 3);
         int attacker = game.mem(Emlyn.MARKED_ATTACKER_OPERANDS + support * 8);
         code.at(at + 5);
         code.call(0xC6C1, () -> markOrSupport(attacker));
      }
   }

   boolean rival(int sideAt, int identityAt, Entity entity) {
      Entity.Identity side = game.match.team(sideAt, Emlyn.ATTACKING_SIDE);
      return !side.sameTeam(entity.identity(identityAt));
   }

   /** $C6C1: el defensor en IX marca al atacante (estado 0x80 + su entidad); sin atacante (7) es apoyo 3, o 4 si un companero ya tiene el 3. */
   private Void markOrSupport(int attacker) {
      code.at(0xC6C1);
      Entity.Role role = Entity.Role.marking(attacker);
      if (!code.branch(0xC6C3, attacker != 7))
         role = supportSlot();
      game.ix().role(0xC6EE, role);
      code.exit(0xC6F1);
      return null;
   }

   private Entity.Role supportSlot() {
      Player me = game.ix();
      code.at(0xC6C7);
      boolean taken = game.roster.first(game::IY, 0xC6CB, 0xC6E0, other -> {
         Entity.Identity mine = me.identity(0xC6CB);
         return !code.branch(0xC6D1, mine.equals(other.identity(0xC6CE))) && !code.branch(0xC6D6, !mine.sameTeam(other.identity(0xC6D3)))
               && code.branch(0xC6DE, other.role(0xC6D9).equals(Entity.Role.SUPPORT_SIDE));
      }) != null;
      code.jump(taken ? 0xC6EA : 0xC6E6, 0xC6EE);
      return taken ? Entity.Role.SUPPORT_BEHIND : Entity.Role.SUPPORT_SIDE;
   }

   /** $D46B: el perseguidor del equipo ATTACKING_SIDE en CHOSEN_ENTITY. El poseedor, si es de ese equipo; si no, 1 de cada 8 ticks el mas cercano a POSITION_B entre los libres (en una reanudacion se queda el que estaba), y los otros ticks POSSESSION_LEADER. El elegido recibe el mando de su equipo si hace falta. */
   private Void chooseChaser() {
      game.cells.set(Emlyn.CHOSEN_ENTITY, 0xFF);
      game.cells.set(Emlyn.MIN_DISTANCE + 1, 0xFF);
      Player holder = game.ball.holder();
      if (code.branch(0xD477, holder == null))
         return reelect();
      Entity chaser = game.asIY(0xD47A, holder.index());
      if (code.branch(0xD483, rival(0xD47D, 0xD480, chaser)))
         return reelect();
      Entity.Role role = chaser.role(0xD486);
      if (code.branch(0xD48B, role.equals(Entity.Role.CHASER)))
         return ownerChases();
      if (code.branch(0xD48D, Entity.Role.CHASER.before(role)))
         return reelect();
      chaser.role(0xD48F, Entity.Role.CHASER);
      code.at(0xD495);
      Player former = game.roster.first(game::IX, 0xD499, 0xD4BB, mate -> !code.branch(0xD49F, rival(0xD499, 0xD49C, mate)) && !code.branch(0xD4A7, game.ball.isHeldBy(0xD4A2, mate))
            && !code.branch(0xD4AE, !mate.role(0xD4A9).equals(Entity.Role.CHASER)));
      if (former == null)
         code.jump(0xD4BF, 0xD4B4);
      else
         former.role(0xD4B0, Entity.Role.FREE);
      return ownerChases();
   }

   private Void ownerChases() {
      int owner = game.ball.owner();
      game.cells.set(Emlyn.CHOSEN_ENTITY, owner);
      code.exit(0xD4BA);
      return null;
   }

   private Void keepLeader() {
      int leader = leader();
      game.cells.set(Emlyn.CHOSEN_ENTITY, leader);
      code.exit(0xD4D7);
      return null;
   }

   private Void reelect() {
      int side = game.cells.get(Emlyn.ATTACKING_SIDE);
      game.cells.set(Emlyn.SCRATCH_VALUE, side >> 7 & 1);
      if (!code.branch(0xD4CF, game.match.everyTicks(7)))
         return keepLeader();
      code.at(0xD4D8);
      game.roster.first(game::IY, 0xD4DE, 0xD52D, this::staysChaser);
      int chosen = game.cells.get(Emlyn.CHOSEN_ENTITY);
      if (code.branch(0xD535, chosen >= 0x80))
         return keepLeader();
      game.asIX(0xD538, chosen);
      if (!code.branch(0xD540, game.ix().role(0xD53B).equals(Entity.Role.PENALTY)))
         game.ix().role(0xD542, Entity.Role.CHASER);
      if (!game.ix().control(0xD546).isUncontrolled()) {
         code.exit(0xD54B);
         return null;
      }
      return game.command.handOver();
   }

   /** $D4DE: CHOSEN_ENTITY pasa a ser este si esta mas cerca; con una reanudacion en curso, el perseguidor que ya estaba (true: no se busca mas). */
   private boolean staysChaser(Player player) {
      if (code.branch(0xD4E4, rival(0xD4DE, 0xD4E1, player)))
         return false;
      Entity.Role role = player.role(0xD4E7);
      boolean chasing = role.equals(Entity.Role.CHASER);
      if (!code.branch(0xD4EC, chasing)) {
         code.at(0xD4EE);
         chasing = role.equals(Entity.Role.PENALTY);
         code.branch(0xD4F0, !chasing);
      }
      if (chasing) {
         if (!game.match.state(0xD4F2).taker().equals(Entity.Role.FREE)) {
            game.cells.set(Emlyn.CHOSEN_ENTITY, player.index());
            code.jump(0xD4FE, 0xD531);
            return true;
         }
         code.jump(0xD4F7, 0xD500);
         player.role(0xD502, Entity.Role.FREE);
         role = Entity.Role.FREE;
      }
      code.at(0xD505);
      if (!code.branch(0xD506, !role.equals(Entity.Role.FREE)))
         tryNearest(player);
      return false;
   }

   /** $D508: si no acaba de patear, no es el arquero y esta mas cerca de POSITION_B que la mejor hasta ahora, pasa a ser la elegida. */
   private void tryNearest(Player entity) {
      if (game.ball.lockedFor(0xD508, entity) || code.branch(0xD51B, entity.isKeeper()))
         return;
      game.geometry.copyA(0xD51D, entity);
      game.geometry.measureDeltas(0xD520);
      if (code.branch(0xD526, !game.geometry.measureDistance(0xD523)))
         return;
      game.cells.set(Emlyn.CHOSEN_ENTITY, entity.index());
   }

   /** $D5AD: del equipo ATTACKING_SIDE, el libre (estado 0, no el arquero) mas adelantado hacia el arco del equipo LAST_TOUCH_IDENTITY; 7 si no hay. Deja IX en esa entidad. */
   private int mostAdvancedFreeTeammate() {
      int start = game.ball.lastTouch(0xD5AD).teamBit();
      game.cells.set(Emlyn.MIN_DISTANCE + 1, start);
      game.cells.set(Emlyn.MIN_DISTANCE, start);
      code.at(0xD5B8);
      game.IY(Emlyn.ENTITIES + 6);
      game.cells.set(Emlyn.CHOSEN_ENTITY, 7);
      game.roster.first(game::IY, 0xD5C2, 0xD5FC, player -> {
         if (!code.branch(0xD5C6, !player.role(0xD5C2).equals(Entity.Role.FREE))) {
            Entity.Identity side = game.match.team(0xD5C8, Emlyn.ATTACKING_SIDE), identity = player.identity(0xD5CB);
            if (!code.branch(0xD5CE, !side.sameTeam(identity)) && !code.branch(0xD5D3, side.number() == identity.number()))
               tryAhead(player);
         }
         return false;
      });
      game.asIX(0xD603, game.cells.get(Emlyn.CHOSEN_ENTITY));
      int chosen = game.cells.get(Emlyn.CHOSEN_ENTITY);
      code.exit(0xD609);
      return chosen;
   }

   private void tryAhead(Player player) {
      game.geometry.copyA(0xD5D5, player);
      int x = game.geometry.aX();
      boolean behind = x < game.cells.get16(Emlyn.MIN_DISTANCE);
      code.push(0xD5E2);
      boolean leftward = game.ball.lastTouch(0xD5E3).isLeft();
      code.pop(leftward ? 0xD5EE : 0xD5E9);
      if (leftward != behind) {
         code.jump(leftward ? 0xD5EF : 0xD5EA, 0xD5FC);
         return;
      }
      x = game.geometry.aX();
      game.cells.set16(Emlyn.MIN_DISTANCE, x);
      game.cells.set(Emlyn.CHOSEN_ENTITY, player.index());
   }
}
