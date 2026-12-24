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

   /** El aviso al reloj va antes de leer o escribir el campo: la interrupcion puede correr dentro del aviso y tiene que ver el valor viejo. */
   int get(int address) {
      game.code.touch(address, false);
      return value(address);
   }

   /** Sin aviso: para el accesor que ya marco su instruccion con at (la que accede con un puntero). */
   int value(int address) {
      int i = Arrays.binarySearch(addresses, address);
      return i < 0 ? game.mem(address) : values[i];
   }

   void set(int address, int value) {
      game.code.touch(address, true);
      store(address, value);
   }

   /** Sin aviso, como value. */
   void store(int address, int value) {
      int i = Arrays.binarySearch(addresses, address);
      if (i >= 0)
         values[i] = value;
      game.wMem(address, value);
   }

   int get16(int address) {
      game.code.touch(address, false);
      return value(address + 1) << 8 | value(address);
   }

   void set16(int address, int value) {
      game.code.touch(address, true);
      store(address, value & 0xFF);
      store(address + 1, value >> 8 & 0xFF);
   }

   boolean owns(int address) {
      return Arrays.binarySearch(addresses, address) >= 0;
   }

   /** Vuelve a leer la memoria, que se cargo de afuera o se borro con un LDIR. */
   void reload() {
      for (int i = 0; i < addresses.length; i++)
         values[i] = game.mem(addresses[i]);
   }
}
