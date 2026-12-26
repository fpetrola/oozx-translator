package com.fpetrola.z80.minizx.emulation.oopkeeper;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

/** Los siete lugares de la cancha: que jugador de los 22 ocupa cada uno y donde se para. No va en Match ni en Ai: los usan los dos, y las reanudaciones. */
class Roster {
   static final int[] CELLS = {Emlyn.ROSTER_FROZEN, Emlyn.ENTRY_LAST_TICK};
   private static final int RIVALS = Emlyn.TEAM_COUNTS + 1, SPARE_MATES = Emlyn.TEAM_COUNTS + 2, SPARE_RIVALS = Emlyn.TEAM_COUNTS + 3;

   /** A costa de quien entra el arquero. */
   private enum Leaver {
      RIVAL, MATE, VISIBLE_MATE
   }

   private final Emlyn game;
   private final Z80Code code;

   Roster(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   /** El primero, del 6 al 0, con el que visit da true; null si ninguno. register (IX o IY) y B lo siguen como en el original, que en next pasa al anterior y en next + 2 vuelve a loop con DJNZ. La cabecera, que carga register, la cobra quien llama. */
   Player first(IntConsumer register, int loop, int next, Predicate<Player> visit) {
      register.accept(Emlyn.ENTITIES + 6);
      game.B(7);
      for (int left = 7; left > 0; left--) {
         Player player = game.player(Emlyn.ENTITIES + left - 1);
         if (visit.test(player))
            return player;
         code.at(next);
         register.accept(player.base - 1);
         code.djnz(left, next + 2, loop);
      }
      return null;
   }

   /** Los siete, del 6 al 0, que el original recorre con HL. */
   void each(int loop, int djnz, Consumer<Player> visit) {
      for (int left = 7; left > 0; left--) {
         code.at(loop);
         visit.accept(game.player(Emlyn.ENTITIES + left - 1));
         code.djnz(left, djnz, loop);
      }
   }

   /** $ABBC: tarea 5: antes del saque hace entrar a los que faltan; en juego recicla un lugar que no se ve por el que corresponde a la zona. */
   void rotate() {
      code.enter(0xABBC);
      if (code.branch(0xABC0, game.cells.get(Emlyn.ROSTER_FROZEN) >= 0x80)) {
         code.exit(0xAC00);
         return;
      }
      code.at(0xABC3);
      Player changed = first(game::IY, 0xABC9, 0xABE1, place -> {
         if (code.branch(0xABCE, !place.control(0xABC9).isUncontrolled()) || place.takesRestart(0xABD0) || !code.branch(0xABDE, game.camera.hides(0xABDB, place)))
            return false;
         if (code.branch(0xACA0, !game.match.state(0xAC9C).equals(Match.State.KICKOFF)))
            return replace(place);
         enter(place);
         return true;
      });
      if (changed == null)
         bringKeeper();
   }

   /** $ACA2: cada 30 ticks sale del tunel, corriendo hacia abajo, el siguiente de los 22 que no entro. */
   private void enter(Player place) {
      int last = game.cells.get(Emlyn.ENTRY_LAST_TICK);
      if (!code.branch(0xACAC, (game.cells.get(Emlyn.TICKS) - last & 0xFF) < 30)) {
         int now = game.cells.get(Emlyn.TICKS);
         game.cells.set(Emlyn.ENTRY_LAST_TICK, now);
         int next = nextToEnter();
         if (next < 22) {
            code.at(0xACC7);
            game.wMem(Emlyn.PLAYERS_ENTERED + next, 0xFF);
            place.set(Emlyn.ENTITY_IDENTITY, (next >> 1 | next << 7) & 0xFF);
            place.direction(Entity.HALF_TURN);
            place.xLow(0x32);
            place.xHigh(1);
            place.set(Emlyn.ENTITY_JOYSTICK, 2);
            place.y(25);
            place.speed(0x70);
            code.jump(0xACE5, 0xAC93);
         } else
            code.jump(0xACC4, 0xAC93);
      }
      code.exit(0xAC93);
   }

   private int nextToEnter() {
      int next = 0;
      do {
         code.at(0xACB9);
         if (code.branch(0xACBB, game.mem(Emlyn.PLAYERS_ENTERED + next) == 0))
            return next;
         next++;
      } while (code.branch(0xACC2, next < 22));
      return next;
   }

   /** $ABE5: con la ventana cerca de un fondo y sin arqueros en los lugares, entra el que ataja ahi. Sale uno que no se vea: un rival si son 4 o mas, si no uno de su equipo; si no hay, uno de su equipo aunque se vea. */
   void bringKeeper() {
      code.enter(0xABE5);
      int x = game.camera.left(0xABE5);
      new Entity.Identity(x >= 0x100 ? 0x80 : 0).store(game, Emlyn.ATTACKING_SIDE);
      if (!code.branch(0xABF7, x < 40) && !code.branch(0xABFE, x >= 462) || countTeams()) {
         code.exit(0xAC00);
         return;
      }
      code.at(0xAC47);
      game.IY(Emlyn.ENTITIES + 6);
      Leaver leaver = leaver();
      Player place = first(game::IY, 0xAC6C, 0xAC8F, candidate -> leaves(candidate, leaver));
      if (place == null)
         code.exit(0xAC93);
      else {
         Entity.Identity keeper = game.match.team(0xAC96, Emlyn.ATTACKING_SIDE);
         code.jump(0xAC99, 0xAD6C);
         assign(place, keeper);
      }
   }

   /** $AC03: TEAM_COUNTS = los del equipo de ese arco y los rivales, y de cada uno los que pueden salir. Devuelve true si ya hay un arquero. */
   private boolean countTeams() {
      game.cells.set16(Emlyn.TEAM_COUNTS, 0);
      game.cells.set16(Emlyn.TEAM_COUNTS + 2, 0);
      code.at(0xAC10);
      return first(game::IY, 0xAC14, 0xAC43, place -> {
         code.at(0xAC14);
         game.IX(Emlyn.TEAM_COUNTS);
         Entity.Identity side = game.match.team(0xAC18, Emlyn.ATTACKING_SIDE), identity = place.identity(0xAC1B);
         if (code.branch(0xAC20, identity.isKeeper()))
            return true;
         int counts = Emlyn.TEAM_COUNTS;
         if (!code.branch(0xAC22, identity.sameTeam(side))) {
            code.at(0xAC24);
            game.IX(++counts);
         }
         countOne(counts);
         if (!place.takesRestart(0xAC29) && !code.branch(0xAC37, !game.camera.hides(0xAC34, place)) && !code.branch(0xAC3E, !place.control(0xAC39).isUncontrolled()))
            countOne(counts + 2);
         return false;
      }) != null;
   }

   private void countOne(int cell) {
      int players = game.cells.get(cell);
      game.cells.set(cell, players + 1 & 0xFF);
   }

   private Leaver leaver() {
      if (!code.branch(0xAC54, game.cells.get(RIVALS) < 4) && code.branch(0xAC5A, game.cells.get(SPARE_RIVALS) != 0))
         return Leaver.RIVAL;
      if (code.branch(0xAC61, game.cells.get(SPARE_MATES) != 0))
         return Leaver.MATE;
      return code.branch(0xAC68, game.cells.get(SPARE_RIVALS) != 0) ? Leaver.RIVAL : Leaver.VISIBLE_MATE;
   }

   private boolean leaves(Player place, Leaver leaver) {
      if (code.branch(0xAC71, !place.control(0xAC6C).isUncontrolled()))
         return false;
      if (code.branch(0xAC79, game.match.team(0xAC73, Emlyn.ATTACKING_SIDE).sameTeam(place.identity(0xAC76)))) {
         if (code.branch(0xAC85, leaver == Leaver.RIVAL))
            return false;
         if (code.branch(0xAC88, leaver == Leaver.VISIBLE_MATE))
            return true;
      } else {
         if (code.branch(0xAC7E, leaver != Leaver.RIVAL))
            return false;
         code.jump(0xAC81, 0xAC8A);
      }
      return code.branch(0xAC8D, game.camera.hides(0xAC8A, place));
   }

   /** $ACE7: el que no es de la zona a la vista deja el lugar a uno que si; en juego, el delantero que si lo es, al 7 cuando se ve el medio y falta. Devuelve si hubo cambio. */
   boolean replace(Player place) {
      code.enter(0xACE7);
      if (code.branch(0xACEA, !inZone(0xACE7, place))) {
         assign(place, missingInZone());
         return true;
      }
      if (!code.branch(0xACF0, !game.match.state(0xACEC).contested()) && code.branch(0xACF9, place.identity(0xACF2).number() >= 8)
            && !code.branch(0xAD03, game.cells.get(Emlyn.CAMERA_ZONE) != 2)) {
         Entity.Identity seven = game.match.team(0xAD05, Emlyn.ATTACKING_SIDE).player(7);
         if (!hasPlace(seven, 0xAD10)) {
            code.jump(0xAD1A, 0xAD6C);
            assign(place, seven);
            return true;
         }
      }
      return code.no(0xACFB, 0xABE1);
   }

   /** $AD1D: de los 4 numeros de la zona a la vista, desde uno al azar, el primero que no esta en la cancha; si estan todos, los del otro equipo en esa zona. */
   private Entity.Identity missingInZone() {
      code.at(0xAD1D);
      int start = 0;
      if (!code.branch(0xAD1F, game.camera.edge() == 0)) {
         code.at(0xAD21);
         start = game.R() & 3;
      }
      while (true) {
         int pick = start;
         do {
            int range = Emlyn.ZONE_NUMBER_RANGES + 2 * game.cells.get(Emlyn.CAMERA_ZONE), number = game.mem(range) + pick & 0xFF;
            code.at(0xAD35);
            if (code.branch(0xAD36, number < game.mem(range + 1))) {
               game.cells.set(Emlyn.SCRATCH_ENTITY, number);
               Entity.Identity identity = game.match.team(0xAD58, Emlyn.ATTACKING_SIDE).player(number);
               if (!hasPlace(identity, 0xAD62))
                  return identity;
            }
            pick = pick + 1 & 3;
         } while (code.branch(0xAD3E, pick != start));
         new Entity.Identity(game.match.team(0xAD40, Emlyn.ATTACKING_SIDE).code() ^ 0x80).store(game, Emlyn.ATTACKING_SIDE);
         int zone = game.cells.get(Emlyn.CAMERA_ZONE);
         game.cells.set(Emlyn.CAMERA_ZONE, 4 - zone & 0xFF);
         code.jump(0xAD52, 0xAD27);
      }
   }

   /** Desde loop: alguno de los siete es ese jugador. IX los recorre. */
   private boolean hasPlace(Entity.Identity identity, int loop) {
      code.at(loop - 6);
      game.IX(Emlyn.ENTITIES + 6);
      for (int left = 7; left > 0; left--) {
         Player place = game.ix();
         if (code.branch(loop + 3, place.identity(loop).equals(identity)))
            return true;
         code.at(loop + 5);
         game.IX(place.base - 1);
         code.branch(loop + 8, left > 1);
      }
      code.at(loop + 8);
      return false;
   }

   /** $AD6C: ese lugar pasa a ser ese jugador, quieto en su puesto; si el puesto esta a la vista, en el borde mas cercano de la ventana que no quede fuera de la cancha. */
   void assign(Player place, Entity.Identity identity) {
      code.enter(0xAD6C);
      place.set(Emlyn.ENTITY_IDENTITY, identity);
      code.at(0xAD6F);
      code.call(() -> formationPlace(place));
      Geometry geometry = game.geometry;
      int offset = geometry.bX() - game.camera.left(0xAD75);
      if (!code.branch(0xAD7C, offset < 0) && !code.branch(0xAD85, offset >= 112)) {
         boolean right = code.branch(0xAD8D, offset >= 56);
         while (!placeAtEdge(right))
            right = !right;
      }
      place.xLow(geometry.bXLow());
      place.xHigh(game.cells.get(Emlyn.POSITION_B + 1));
      int y = geometry.bY();
      place.y(y);
      game.ai.staleRoles(y);
      place.releaseJoystick();
      place.speed(0);
      place.actionTimer(0);
      place.action(Entity.Action.RUN);
      code.at(0xADEA);
      code.call(place::refreshFitness);
      code.exit(0xADED);
   }

   /** Los fondos son inclinados: a la izquierda X = 97 - Y / 2, a la derecha X = 423 + Y / 2. */
   private boolean placeAtEdge(boolean right) {
      Geometry geometry = game.geometry;
      Camera camera = game.camera;
      int slant = geometry.bY() >> 1;
      if (right) {
         if (code.branch(0xADBB, 423 + slant < camera.left(0xADB5)))
            return false;
         geometry.bX(camera.left(0xADBD) + 112);
         return true;
      }
      if (code.branch(0xAD9F, camera.left(0xAD97) + slant < 97))
         return false;
      geometry.bX(camera.left(0xADA1));
      code.jump(0xADA7, 0xADC7);
      return true;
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
}
