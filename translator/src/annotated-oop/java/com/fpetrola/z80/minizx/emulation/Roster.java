package com.fpetrola.z80.minizx.emulation;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

/** Los siete lugares de la cancha. No va en Match ni en Ai: los recorren los dos, y las reanudaciones. */
class Roster {
   private final Emlyn game;

   Roster(Emlyn game) {
      this.game = game;
   }

   /** El primero, del 6 al 0, con el que visit da true; null si ninguno. register (IX o IY) y B lo siguen como en el original, que en next pasa al anterior y en next + 2 vuelve a loop con DJNZ. La cabecera, que carga register, la cobra quien llama. */
   Player first(IntConsumer register, int loop, int next, Predicate<Player> visit) {
      register.accept(Emlyn.ENTITIES + 6);
      game.B(7);
      for (int left = 7; left > 0; left--) {
         Player player = game.player(Emlyn.ENTITIES + left - 1);
         if (visit.test(player))
            return player;
         game.code.at(next);
         register.accept(player.base - 1);
         game.code.djnz(left, next + 2, loop);
      }
      return null;
   }

   /** Los siete, del 6 al 0, que el original recorre con HL. */
   void each(int loop, int djnz, Consumer<Player> visit) {
      for (int left = 7; left > 0; left--) {
         game.code.at(loop);
         visit.accept(game.player(Emlyn.ENTITIES + left - 1));
         game.code.djnz(left, djnz, loop);
      }
   }
}
