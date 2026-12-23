package com.fpetrola.z80.minizx.emulation.oopkeeper;

import java.util.Arrays;

/** Celdas del juego que un objeto guarda en campos: se leen del campo y se escriben en el campo y en la memoria (write-through), porque el codigo sin convertir las lee. Por direccion, porque muchas se escriben con un puntero. */
final class Cells {
   private final Emlyn game;
   private final int[] addresses;
   private final int[] values;

   Cells(Emlyn game, int[]... owners) {
      this.game = game;
      addresses = Arrays.stream(owners).flatMapToInt(Arrays::stream).sorted().distinct().toArray();
      values = new int[addresses.length];
   }

   int get(int address) {
      int i = Arrays.binarySearch(addresses, address);
      return i < 0 ? game.mem(address) : values[i];
   }

   void set(int address, int value) {
      int i = Arrays.binarySearch(addresses, address);
      if (i >= 0)
         values[i] = value;
      game.wMem(address, value);
   }

   int get16(int address) {
      return get(address + 1) << 8 | get(address);
   }

   void set16(int address, int value) {
      set(address, value & 0xFF);
      set(address + 1, value >> 8 & 0xFF);
   }

   /** Vuelve a leer la memoria, que se cargo de afuera o se borro con un LDIR. */
   void reload() {
      for (int i = 0; i < addresses.length; i++)
         values[i] = game.mem(addresses[i]);
   }
}
