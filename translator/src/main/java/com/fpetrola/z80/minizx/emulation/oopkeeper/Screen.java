package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * La pantalla del partido, que se dibuja toda en la interrupcion. En la mitad de fisica, prepare() deja listo el cuadro siguiente ($A65F-$A681, $9A42-$9AE2): publica el orden de dibujo,
 * pre-renderiza las entidades 6 a 3, busca en la franja de marcas curvas la columna de la camara y genera el codigo de las lineas inclinadas ($9AFB, lo corre drawPitchDiagonal).
 * En la mitad de dibujo, clear() borra la ventana de la cancha ($9689-$971E) y halfwayLine() dibuja la linea de mitad de cancha ($971F-$9766).
 */
class Screen {
   private static final int CURVES_POINTER = 0x989C, DIAGONAL_ENTRY = 0x9AF4, DIAGONAL_BODY = 0x9AFB, STRIPS = 0x8000;
   private static final int ROTATE = 0x9ACE, LAST_ROTATE = 0x9AD8, COLUMN_CHANGE = 0x9AE0, RLCA = 0x07, RRCA = 0x0F, INC_H = 0x24, LD_HL_N = 0x36;
   private final Emlyn game;
   private final Z80Code code;
   private int generated;

   Screen(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   void prepare(Camera camera, Match match) {
      code.enter(0xA65F);
      code.at(0xA65F);
      if (game.mem(Emlyn.DRAW_ORDER_READY) == 0)
         code.jump(0xA663, 0xA674);
      else
         publishDrawOrder();
      game.IY(0x9361);
      game.A(4);
      game.E(0);
      code.at(0xA67C);
      code.call(game::prerenderSprites);
      code.jump(0xA67F, 0x9A42);
      match.readQuitKey();
      int x = camera.split();
      int curves = skipColumns(strip(x), (x >> 2 & 7) ^ 7);
      code.at(0x9A8F);
      game.wMem16(CURVES_POINTER, curves, 0);
      generateDiagonal();
   }

   /** $9689: borra la ventana de la cancha, columnas 3 a 28 de la fila de caracteres 7 y de las 16 de abajo, con PUSH DE (DE = 0) desde el final de cada linea de pixeles. */
   void clear() {
      code.enter(0x9689);
      int hl = 0x40FD, sp = 0;
      for (int third = 3, rows = 1; ; rows = 8) {
         for (int row = rows; row > 0; row--) {
            for (int line = 0; line < 8; line++) {
               sp = ((hl >> 8) + line & 0xFF) << 8 | hl & 0xFF;
               for (int push = 0; push < 13; push++) {
                  code.at(0x9699 + 15 * line + push);
                  sp = sp - 2 & 0xFFFF;
                  game.wMem(sp + 1 & 0xFFFF, 0);
                  game.wMem(sp, 0);
               }
            }
            hl = ((hl >> 8) + 7 & 0xFF) << 8 | hl & 0xFF;
            hl = hl + 0xF920 & 0xFFFF;
            if (row > 1)
               code.jump(0x9711, 0x9698);
         }
         hl = ((hl >> 8) + 7 & 0xFF) << 8 | hl & 0xFF;
         if (--third == 0)
            break;
         code.jump(0x971C, 0x9697);
      }
      code.at(0x971C);
      game.SP(sp);
   }

   /** $971F: la linea de mitad de cancha, un pixel de ancho (HALFWAY_LINE_PIXELS segun la fase fina) en la columna 0x4D - CAMERA_X_BYTE, si cae en la ventana. */
   void halfwayLine() {
      code.enter(0x971F);
      code.at(0x971F);
      int phase = game.mem(Emlyn.CAMERA_X_PHASE);
      code.at(0x9729);
      int mask = game.mem(Emlyn.HALFWAY_LINE_PIXELS + phase);
      code.at(0x972C);
      int column = (~game.mem(Emlyn.CAMERA_X_BYTE) & 0xFF) + 0x4D + (phase < 3 ? 1 : 0) & 0xFF;
      if (column >= 0x1D) {
         code.jump(0x9734, 0x9767);
         return;
      }
      int l = column + 0x60 & 0xFF, h = 0, top = 0x48;
      for (int rows = 5; ; rows = 7) {
         for (int b = rows; b > 0; b--) {
            h = top;
            for (int line = 0; line < 8; line++, h = h + 1 & 0xFF) {
               code.at(0x973F + 2 * line);
               game.wMem(h << 8 | l, mask);
            }
            h = h - 1 & 0xFF;
            l = l + 0x20 & 0xFF;
            code.djnz(b, 0x9750, 0x973E);
         }
         top = h + 1 & 0xFF;
         if (top != 0x50)
            break;
         code.jump(0x975A, 0x973E);
      }
      h = top - 8 & 0xFF;
      for (int line = 0; line < 4; line++, h = h + 1 & 0xFF) {
         code.at(0x9760 + 2 * line);
         game.wMem(h << 8 | l, mask);
      }
   }

   private void publishDrawOrder() {
      game.HL(Emlyn.DRAW_ORDER_NEXT);
      game.DE(Emlyn.DRAW_ORDER);
      game.BC(8);
      code.at(0xA66E);
      game.ldir(0xA66E);
      code.at(0xA671);
      game.wMem(Emlyn.DRAW_ORDER_READY, 0);
   }

   /** $9A70: la franja de marcas curvas de la camara: tabla de punteros en $8000, una fila de 32 bytes por fase fina y una palabra por cada 8 bytes de camara. */
   private int strip(int x) {
      int row = STRIPS | x >> 4 & 0x3E;
      for (int phase = x & 3; phase > 0; phase--) {
         code.at(0x9A77);
         row += 0x20;
         code.jump(0x9A78, 0x9A73);
      }
      code.jump(0x9A74, 0x9A7A);
      code.at(0x9A7A);
      int low = game.mem(row);
      code.at(0x9A7C);
      return game.mem(row & 0xFF00 | row + 1 & 0xFF) << 8 | low;
   }

   /** $9A80: cada columna es una lista de (marca != 0, largo, largo + 1 bytes) que termina en 0. */
   private int skipColumns(int strip, int columns) {
      for (; columns > 0; columns--) {
         code.at(0x9A84);
         int mark = game.mem(strip);
         strip = strip + 1 & 0xFFFF;
         while (mark != 0) {
            code.at(0x9A89);
            strip = strip + game.mem(strip) + 1 & 0xFFFF;
            code.jump(0x9A8D, 0x9A84);
            code.at(0x9A84);
            mark = game.mem(strip);
            strip = strip + 1 & 0xFFFF;
         }
         code.jump(0x9A87, 0x9A80);
      }
      code.jump(0x9A81, 0x9A8F);
      return strip;
   }

   /** $9A92: escribe el sentido (RLCA/DEC L a la izquierda de la mitad, RRCA/INC L a la derecha) y despues el cuerpo: 6 veces mascara rotada, LD (HL),mascara, INC H. */
   private void generateDiagonal() {
      code.at(0x9A95);
      boolean right = game.mem(Emlyn.CAMERA_X_BYTE) >= 0x46;
      if (right)
         code.jump(0x9A9C, 0x9AA3);
      else
         code.at(0x9AA1);
      code.at(0x9AA4);
      game.wMem(ROTATE, right ? RRCA : RLCA);
      code.at(0x9AA7);
      game.wMem(LAST_ROTATE, right ? RRCA : RLCA);
      code.at(0x9AAB);
      game.wMem(COLUMN_CHANGE, right ? 0x2C : 0x2D);
      code.at(0x9AB1);
      int index = game.mem(Emlyn.CAMERA_X_PHASE) + (right ? 4 : 0) & 0xFF;
      int masks = Emlyn.DIAGONAL_MASKS + ((index << 1 | index >> 7) & 0xFF);
      code.at(0x9ABA);
      int low = game.mem(masks);
      code.at(0x9ABC);
      int mask = game.mem(masks + 1);
      code.at(0x9ABD);
      game.wMem16(DIAGONAL_ENTRY, mask << 8 | low, 0);
      code.jump(0x9ACA, 0x9ACE);
      generated = DIAGONAL_BODY;
      for (int b = 6; ; ) {
         mask = rotate(ROTATE, mask);
         code.at(0x9AD2);
         emit(LD_HL_N);
         code.at(0x9AD4);
         emit(mask);
         code.djnz(b--, 0x9AD6, 0x9ACC);
         if (b == 0)
            break;
         code.at(0x9ACC);
         emit(INC_H);
      }
      rotate(LAST_ROTATE, mask);
      code.jump(0x9ADC, 0x9A2C);
   }

   /** RLCA o RRCA segun el opcode que el generador escribio en esa direccion; si el bit sale, CALL C,$9ADF emite el cambio de columna. */
   private int rotate(int address, int mask) {
      code.at(address);
      int opcode = game.mem(address);
      boolean carry = opcode == RLCA ? mask >= 0x80 : opcode == RRCA ? (mask & 1) != 0 : unknown(address, opcode);
      mask = (opcode == RLCA ? mask << 1 | mask >> 7 : mask >> 1 | mask << 7) & 0xFF;
      if (carry) {
         code.at(address + 1);
         game.tstates(7);
         code.call(0x9ADF, () -> {
            code.at(0x9ADF);
            emit(game.mem(COLUMN_CHANGE));
            code.at(0x9AE2);
            return null;
         });
      }
      return mask;
   }

   private void emit(int value) {
      game.wMem(generated++, value);
   }

   private boolean unknown(int address, int opcode) {
      throw new IllegalStateException("el generador escribio %02X en %04X".formatted(opcode, address));
   }
}
