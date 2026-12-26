package com.fpetrola.z80.minizx.emulation;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

/** Los siete lugares de la cancha: que jugador de los 22 ocupa cada uno y donde se para. No va en Match ni en Ai: los usan los dos, y las reanudaciones. */
class Roster {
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
