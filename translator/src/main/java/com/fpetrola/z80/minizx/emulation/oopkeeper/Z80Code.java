package com.fpetrola.z80.minizx.emulation.oopkeeper;

import java.util.function.BooleanSupplier;

/**
 * Por donde iria el Z80 original mientras corre codigo reescrito sin registros. Cobra cada instruccion original (pc, lecturas de opcode, T-states)
 * para que R, el corte de cuadro y la ISR caigan en el mismo punto: quien reescribe llama a at() antes de cada acceso a memoria.
 * La tabla sale de los pc() de la fuente anotada (emlyn-tools/oop-costs.py): largo * 1000 + lecturas de opcode * 100 + T-states.
 */
class Z80Code {
   private final Emlyn game;
   private final int[] costs = new int[0x10000];
   private int cursor;

   Z80Code(Emlyn game) {
      this.game = game;
      region(0xBBBC, 2107, 4214, 3219, 2107, 2107, 2210, 2108, 1110, 1104, 1104, 3113, 4214, 3117, 3219, 2107, 1105, 2107, 1104, 1104, 2107, 3110, 1111, 3113, 3219, 2107, 2107, 1107, 1105, 1106, 1107, 2107, 3110, 4220, 2107, 3113, 3117, 2107, 3219, 2107, 1105, 2107, 1105, 2112, 3219, 2107, 2107, 2107, 2107, 2209, 1104, 2107, 2107, 3219, 3113, 4219, 3113, 3113, 2107, 3113, 2112, 3219, 2107, 2107, 2107, 3113, 3113, 2107, 2112, 2107, 3219, 2107, 2107, 2107, 3113, 1104, 2112, 3219, 2107, 1104, 1104, 2107, 3110, 1111, 1107, 1106, 1107, 4220, 2107, 3113, 3117, 1105, 3117, 2107, 3113, 3113, 2107, 2107, 2107, 2107, 2107, 3113, 2107, 3113, 3219, 3113, 2107, 3113, 2107, 3113, 1110, 3117, 3219, 2107, 3110, 2107, 2107, 2107, 2107, 1104, 3219, 1104, 1104, 1104, 1104, 1104, 2107, 3110, 1111, 1104, 1104, 1104, 1104, 1107, 3110, 1107, 1104, 3110, 1111, 1111, 1107, 2208, 2107, 1104, 1104, 3116, 2215, 1104, 3116, 2215, 1104, 1104, 1104, 1110, 2107, 3110, 1107, 2107, 3110, 1111, 3113, 1107, 1104, 3113, 1104, 3110, 1107, 2107, 1104, 1110, 1104, 1110);
      region(0xD244, 3219, 2107, 2107, 3219, 1104, 2107, 3219, 1104, 3110, 3110, 3113, 1104, 2107, 3219, 3113, 3113, 3117, 3219, 1104, 2107, 2107, 2107, 3113, 3219, 3110, 2107, 3117, 3110, 4219, 4219, 3219, 1104, 3110, 3117, 3110);
      region(0xD6E3, 3219, 2107, 3110, 3219, 1104, 2107, 3219, 2107, 2107, 3219, 2107, 2107, 4219, 3110, 3219, 2107, 2107, 2107, 2107, 3219, 1104, 2107, 3219, 2107, 2107, 2107, 2112, 2107, 3219, 3110, 2107, 2107, 3219, 2107, 2107, 3219, 2107, 3219, 3110, 2107, 2107, 3113, 1104, 3110, 2107, 2107, 2107, 2107, 2107, 4219, 3110, 3113, 1104, 3113, 2107, 1104, 2107, 2107, 2107, 2112, 2107, 2107, 2107, 2112, 2107, 3113, 1104, 3110, 3113, 2107, 2107, 3117, 3110, 3113, 1104, 2107, 3113, 1104, 3219, 3113, 3117, 1104, 3113, 3110, 2107, 3117, 3117, 3117, 3110, 3110, 3117, 4214, 3117, 3117, 3117, 3113, 1104, 2107, 3113, 2107, 2107, 4219, 3117, 3113, 2107, 1104, 3113, 1104, 2107, 3113, 2107, 3219, 4219, 3113, 2107, 3113, 2107, 2107, 2107, 2107, 2107, 2112, 2107, 2107, 2107, 2107, 4219, 4219, 3110, 3113, 2107, 2107, 2107, 2107, 3113, 1104, 3219, 1104, 2107, 1104, 1104, 2107, 3110, 3219, 1104, 2107, 4219, 4219, 3110, 3113, 1104, 3113, 1104, 1111, 2107, 1104, 1104, 2107, 2208, 1110, 1104, 1104, 1104, 2107, 2107, 2107, 3219, 4219, 3113, 2107, 2107, 3219, 4219, 4219, 3113, 2107, 2107, 3113, 2107, 2107, 3113, 2107, 2107, 4219, 3219, 2107, 1104, 1104, 3219, 2208, 1104, 1104, 2107, 3110, 1111, 1107, 3219, 3219, 1106, 1107, 3219, 3219, 3110, 3117, 2107, 3117, 3117, 3113, 3117, 3117, 3113, 1104, 2107, 3113, 2107, 2107, 2107, 3116, 4220, 1111, 1111, 1111, 1111, 1104, 1104, 1104, 2107, 3113, 2112, 2208, 2108, 3113, 2107, 3110, 1107, 2107, 1107, 3113, 1104, 3113, 1104, 1107, 2107, 1104, 1104, 1104, 1104, 3113, 3219, 2208, 1104, 2107, 1104, 2107, 2112, 2107, 1104, 3113, 2208, 1104, 3113, 3219, 3113, 3117, 3117, 3113, 1104, 2107, 3113, 2107, 2107, 3113, 2107, 2107, 3113, 3219, 3110, 4219, 3110);
   }

   private void region(int start, int... instructions) {
      int address = start;
      for (int cost : instructions) {
         costs[address] = cost;
         address += cost / 1000;
      }
   }

   void enter(int address) {
      cursor = address;
   }

   /** Corre las instrucciones originales desde el cursor hasta la de esa direccion inclusive; su efecto es lo que el llamador hace despues. */
   void at(int address) {
      int last = -1;
      while (cursor <= address && costs[cursor] != 0) {
         last = cursor;
         game.pc(last, costs[last] / 100 % 10, costs[last] % 100);
         cursor = last + costs[last] / 1000;
      }
      if (last != address)
         throw new IllegalStateException("el codigo original no llega a %04X: quedo en %04X".formatted(address, cursor));
   }

   /** La instruccion de esa direccion es un salto o RET que se toma y sale del codigo reescrito. */
   void exit(int address) {
      at(address);
      int opcode = game.mem(address);
      game.tstates(opcode == 0x10 || (opcode & 0xE7) == 0x20 ? 5 : (opcode & 0xC7) == 0xC0 ? 6 : 0);
   }

   void jump(int address, int target) {
      exit(address);
      cursor = target;
   }

   /** CALL (ya cobrado con at) a una rutina del juego que sigue con registros: deja en la pila el retorno del original. */
   void call(Runnable routine) {
      int back = cursor;
      game.push(back);
      int pushedAt = game.SP();
      routine.run();
      if (game.unwinding() || game.returned(pushedAt))
         throw new IllegalStateException("la rutina llamada desde %04X no volvio a su llamador".formatted(back));
      cursor = back;
   }

   /** CALL (ya cobrado con at) a una subrutina tambien reescrita, que cobra su propio RET. */
   boolean call(int routine, BooleanSupplier body) {
      int back = cursor;
      game.push(back);
      cursor = routine;
      boolean result = body.getAsBoolean();
      game.pop();
      cursor = back;
      return result;
   }
}
