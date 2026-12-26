package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Que jugador de cada equipo tiene el mando y cuando pasa a otro. No va en Player: la regla compara a los siete y la espera es del equipo. */
class Command {
   static final int[] CELLS = {Emlyn.SWITCH_COOLDOWNS, Emlyn.SWITCH_COOLDOWNS + 1};
   private final Emlyn game;
   private final Z80Code code;

   Command(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   /** $B0F1: empieza a buscar a quien pasarle el mando. */
   void chooseNobody() {
      game.cells.set(Emlyn.MIN_DISTANCE + 1, 0xFF);
      game.cells.set(Emlyn.CHOSEN_ENTITY, 0xFF);
      game.cells.set(Emlyn.BEST_ANGLE, 0xFF);
   }

   /** $B121: el que lleva la pelota le saca el mando al companero que lo tenia. Devuelve si cambio. */
   boolean claim() {
      Player ballHolder = game.ball.holder();
      if (code.branch(0xB127, ballHolder == null))
         return false;
      game.asIX(0xB129, ballHolder.index());
      code.push(0xB12C);
      code.pop(0xB12E);
      ballHolder.asIY();
      if (code.branch(0xB133, !canTake(0xB130, ballHolder, ballHolder)))
         return false;
      game.ball.kickPower(0);
      code.at(0xB13A);
      Player holder = game.roster.first(game::IY, 0xB140, 0xB151, mate -> !code.branch(0xB146, !mate.identity(0xB140).sameTeam(ballHolder.identity(0xB143)))
            && code.branch(0xB14E, !mate.control(0xB149).isUncontrolled()));
      if (holder == null)
         return false;
      transfer(holder, ballHolder);
      code.jump(0xB29B, 0xB113);
      holder.dropOrder();
      return true;
   }

   /** $B1D7: a pedido, si el cambio no es automatico, holder pasa el mando a un companero a la vista a menos de 45 grados del rumbo pedido. BEST_ANGLE nunca baja de 0xFF (el juego guarda el que ya estaba), asi que gana el de menor numero de lugar y no el mas cercano. */
   void pass(Player holder) {
      code.enter(0xB1D7);
      if (code.branch(0xB1DC, holder.control(0xB1D7).isUncontrolled()) || code.branch(0xB1E2, game.mem(Emlyn.OPTION_AUTO_RESELECT) != 0)) {
         code.jump(0xB1D4, 0xB113);
         return;
      }
      for (int left = 7; left > 0; left--) {
         if (!code.branch(0xB1EB, holder.index() == left - 1)) {
            game.asIX(0xB1EF, left - 1);
            Player mate = game.ix();
            if (code.branch(0xB1F5, canTake(0xB1F2, mate, holder)) && visible(0xB1FC, mate, holder))
               tryToward(mate, holder);
         }
         code.djnz(left, 0xB1F7, 0xB1E6);
      }
      code.jump(0xB1F9, 0xB27D);
      giveToChosen(holder);
   }

   /** $B20D: lo elige si esta hacia donde se pidio (WORK_DIRECTION). */
   private void tryToward(Player mate, Player holder) {
      Geometry geometry = game.geometry;
      geometry.copyB(0xB20D, mate);
      geometry.copyA(0xB210, holder);
      geometry.measureDirection(0xB213);
      int wanted = game.cells.get(Emlyn.WORK_DIRECTION), angle = geometry.direction() - wanted;
      if (!code.branch(0xB21E, angle >= 0))
         angle = -angle;
      if (!code.branch(0xB224, angle < 0x20)) {
         if (code.branch(0xB228, angle < 0x70))
            return;
         angle &= 0x10;
      }
      int best = game.cells.get(Emlyn.BEST_ANGLE);
      if (!code.branch(0xB231, best == angle)) {
         if (code.branch(0xB233, best < angle))
            return;
         game.cells.set(Emlyn.BEST_ANGLE, best);
         game.cells.set(Emlyn.MIN_DISTANCE + 1, 0xFF);
      }
      if (!code.branch(0xB240, !geometry.measureDistance(0xB23D))) {
         game.cells.set(Emlyn.CHOSEN_ENTITY, mate.index());
         code.jump(0xB247, 0xB1F7);
      }
   }

   /** $B29E: el que tiene el mando y salio de la ventana se lo pasa al companero a la vista mas cercano a la pelota (POSITION_B). */
   void passIfHidden(Player holder) {
      code.enter(0xB29E);
      if (code.branch(0xB2A2, !holder.control(0xB29E).hasControl()) || code.branch(0xB2A7, !game.camera.hides(0xB2A4, holder))) {
         code.jump(0xB29B, 0xB113);
         return;
      }
      code.at(0xB2A9);
      game.roster.first(game::IX, 0xB2AF, 0xB2D9, mate -> {
         if (!code.branch(0xB2B4, mate == holder) && !code.branch(0xB2B9, !canTake(0xB2B6, mate, holder)) && visible(0xB2BB, mate, holder)) {
            game.geometry.measureDeltas(0xB2CC);
            if (!code.branch(0xB2D2, !game.geometry.measureDistance(0xB2CF)))
               game.cells.set(Emlyn.CHOSEN_ENTITY, mate.index());
         }
         return false;
      });
      code.jump(0xB2DD, 0xB27D);
      giveToChosen(holder);
   }

   private void giveToChosen(Player holder) {
      int chosen = game.cells.get(Emlyn.CHOSEN_ENTITY);
      if (code.branch(0xB281, chosen >= 0x80))
         return;
      game.asIX(0xB284, chosen);
      transfer(holder, game.ix());
      code.jump(0xB29B, 0xB113);
   }

   /** Desde at: mate, que pasa a IY mientras se mira, esta a la vista. */
   private boolean visible(int at, Player mate, Player holder) {
      game.cells.set16(Emlyn.SCRATCH_VALUE, holder.base);
      code.push(at + 4);
      code.pop(at + 6);
      mate.asIY();
      boolean hidden = game.camera.hides(at + 8, mate);
      code.at(at + 11);
      holder.asIY();
      return !code.branch(at + 15, hidden);
   }

   /** $B24A (CALL en call): puede sacarle el mando a holder: es de su equipo, no lo tiene, no reanuda, no es el arquero ni acaba de patear. */
   boolean canTake(int call, Player player, Player holder) {
      code.at(call);
      return code.call(0xB24A, () -> canTake(player, holder));
   }

   boolean canTake(Player player, Player holder) {
      code.enter(0xB24A);
      boolean can = !player.takesRestart(0xB24A) && !code.branch(0xB25A, !player.control(0xB255).isUncontrolled()) && !game.ball.lockedFor(0xB25C, player);
      if (can) {
         Entity.Identity identity = player.identity(0xB26A);
         can = !code.branch(0xB270, identity.isKeeper()) && !code.branch(0xB276, !identity.sameTeam(holder.identity(0xB273)));
      }
      code.exit(can ? 0xB27A : 0xB27C);
      return can;
   }

   /** $B287: el mando pasa de from (IY) a to (IX), los dos con el joystick suelto y el nuevo sin orden. */
   void transfer(Player from, Player to) {
      code.enter(0xB287);
      to.control(0xB28A, from.control(0xB287));
      from.control(0xB28F, Entity.Control.NONE);
      from.releaseJoystick();
      to.releaseJoystick();
      to.dropOrder();
   }

   /** $A160: en la interrupcion, baja la espera del cambio de jugador de cada equipo. */
   void cool() {
      for (int team = 0; team < 2; team++) {
         int start = 0xA160 + team * 10;
         code.at(start);
         int cooldown = game.cells.get(Emlyn.SWITCH_COOLDOWNS + team);
         if (cooldown == 0)
            code.jump(start + 4, start + 10);
         else {
            code.at(start + 7);
            game.cells.set(Emlyn.SWITCH_COOLDOWNS + team, cooldown - 1);
         }
      }
   }

   /** $D54C: el elegido (IX) toma el mando de su equipo si el mando esta en otro jugador y la espera del cambio termino: siempre en demostracion y para el rival del primer equipo, con OPTION_AUTO_RESELECT para el resto. */
   Void handOver() {
      int team = game.cells.get(Emlyn.SCRATCH_VALUE);
      code.branch(0xD553, team == 0);
      int cooldown = Emlyn.SWITCH_COOLDOWNS + (team == 0 ? 0 : 1);
      code.at(0xD556);
      if (game.cells.value(cooldown) != 0) {
         code.exit(0xD558);
         return null;
      }
      code.at(0xD559);
      game.cells.store(cooldown, 0x28);
      Match.Mode mode = game.match.mode();
      boolean always = mode.isDemo();
      if (always)
         code.jump(0xD560, 0xD571);
      else if (!code.branch(0xD564, mode.isHeadToHead())) {
         int side = game.cells.get(Emlyn.ATTACKING_SIDE);
         always = !game.match.firstTeam().sameTeam(new Entity.Identity(side));
         code.branch(0xD56E, !always);
      }
      if (always) {
         code.at(0xD571);
         game.cells.store(cooldown, 8);
      } else {
         if (game.cells.get(Emlyn.OPTION_AUTO_RESELECT) == 0) {
            code.exit(0xD5AC);
            return null;
         }
      }
      code.at(0xD573);
      Player holder = game.roster.first(game::IY, 0xD579, 0xD5A1, mate -> !code.branch(0xD57E, game.cells.get(Emlyn.CHOSEN_ENTITY) == mate.index())
            && !code.branch(0xD586, game.ai.rival(0xD580, 0xD583, mate)) && !code.branch(0xD58E, mate.control(0xD589).isUncontrolled()));
      if (holder != null) {
         game.asIX(0xD593, game.cells.get(Emlyn.CHOSEN_ENTITY));
         game.ix().control(0xD599, holder.control(0xD596));
         holder.control(0xD59C, Entity.Control.NONE);
      }
      code.exit(holder != null ? 0xD5A0 : 0xD5A5);
      return null;
   }
}
