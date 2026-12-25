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
      to.set(Emlyn.ENTITY_ORDER, 0);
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
