package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * El texto empaquetado del menu ($631C-$63C8): tres letras en dos bytes, cinco bits cada una (la tercera con seis), indices de PACKED_ALPHABET ($62FC, 31 letras;
 * 31 = no esta). Asi estan los nombres de equipos, jugadores y quien los maneja, y los rotulos. Se desempaqueta de a tres letras hasta agotar la cuenta o hasta que la tercera sea '!'.
 */
class MenuText {
   private static final int ALPHABET_POINTER = 0x6320, END_MARK = '!';
   private final Emlyn game;
   private final Z80Code code;

   MenuText(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   /** $63C2: desempaqueta C letras de HL a TEXT_BUFFER, con dos espacios atras; deja DE = TEXT_BUFFER y BC como estaba. */
   private void unpackLetters(int back) {
      int bc = game.BC();
      code.at(0x63C3);
      code.jump(0x63C4, 0x633F);
      unpackToBuffer(game.HL(), bc & 0xFF, 0x63C7);
      code.at(0x63C7);
      game.BC(bc);
      ret(0x63C8, back);
   }

   /** $63B9: 12 letras (un nombre de jugador) como printPackedText. */
   void printPackedName() {
      code.enter(0x63B9);
      code.at(0x63B9);
      game.BC(12);
      printPacked();
   }

   /** $63BC: desempaqueta C letras de HL e imprime BC caracteres del texto. */
   void printPackedText() {
      code.enter(0x63BC);
      printPacked();
   }

   private void printPacked() {
      code.jump(0x63BC, 0x63C2);
      unpackLetters(0x63BF);
      code.jump(0x63BF, 0x5CF6);
      printText(-1);
   }

   /** $63C9: como printPackedText, pero los espacios del final de las 15 letras se imprimen primero, uno por cada uno, y no se cuentan. */
   void printPackedTextTrimmed() {
      code.enter(0x63C9);
      code.jump(0x63C9, 0x63C2);
      unpackLetters(0x63CC);
      int hl = Emlyn.TEXT_BUFFER + 14, c = game.C();
      code.at(0x63CC);
      for (; ; ) {
         code.at(0x63D1);
         if (game.mem(hl) != ' ') {
            game.HL(hl);
            game.C(c);
            game.A(game.alu("cp", ' ', game.mem(hl)));
            code.jump(0x63D2, 0x63BF);
            code.jump(0x63BF, 0x5CF6);
            printText(-1);
            return;
         }
         game.HL(hl);
         game.C(c);
         code.jump(0x63D4, 0x5D1A);
         space(0x63D7);
         hl = hl - 1 & 0xFFFF;
         c = c - 1 & 0xFF;
         code.at(0x63D8);
         game.HL(hl);
         game.C(c);
         game.alu("dec", c + 1 & 0xFF);
         if (c != 0)
            code.jump(0x63D9, 0x63CF);
         else {
            code.at(0x63D9);
            code.exit(0x63DB);
            return;
         }
      }
   }

   /** $63DC: printPackedLabel en la posicion de la palabra de HL. */
   void printPackedLabelAt() {
      code.enter(0x63DC);
      labelAt(-1);
   }

   void labelAt(int back) {
      int hl = game.HL(), position = loadWord(0x63DC, hl);
      game.HL(hl + 2 & 0xFFFF);
      game.DE(position);
      setPosition(0x63DF, position);
      label(back);
   }

   /** $63E2: un rotulo de hasta 60 letras hasta el '!', en minusculas salvo la primera de cada palabra; deja HL despues del texto empaquetado. */
   void printPackedLabel() {
      code.enter(0x63E2);
      label(-1);
   }

   void label(int back) {
      code.at(0x63E2);
      game.C(0x3C);
      code.jump(0x63E4, 0x63C2);
      unpackLetters(0x63E7);
      int source = game.HL(), hl = Emlyn.TEXT_BUFFER;
      code.at(0x63E8);
      for (; ; ) {
         code.at(0x63E9);
         int letter = game.mem(hl);
         code.at(0x63EA);
         if (letter == END_MARK) {
            code.jump(0x63EC, 0x63F8);
            break;
         }
         code.at(0x63EE);
         hl = hl + 1 & 0xFFFF;
         code.at(0x63EF);
         letter &= game.mem(hl);
         code.at(0x63F0);
         if ((letter & 0x40) == 0)
            code.jump(0x63F2, 0x63E9);
         else {
            code.at(0x63F4);
            game.wMem(hl, game.mem(hl) | 0x20);
            code.jump(0x63F6, 0x63E9);
         }
      }
      code.at(0x63F8);
      game.HL(Emlyn.TEXT_BUFFER);
      game.DE(source);
      code.jump(0x63F9, 0x720A);
      untilEnd(0x63FC);
      code.at(0x63FC);
      int printed = game.HL();
      game.HL(source);
      game.DE(printed);
      ret(0x63FD, back);
   }

   /** $7204: el texto hasta '!' de la palabra de HL en adelante, en la posicion que dice esa palabra. */
   void printTextAt() {
      code.enter(0x7204);
      int hl = game.HL(), position = loadWord(0x7204, hl);
      game.HL(hl + 2 & 0xFFFF);
      game.DE(position);
      setPosition(0x7207, position);
      untilEnd(-1);
   }

   /** $720A: imprime desde HL hasta el '!' (o 256 letras); C cuenta las impresas. */
   void printTextUntilBang() {
      code.enter(0x720A);
      untilEnd(-1);
   }

   private void untilEnd(int back) {
      code.at(0x720A);
      int hl = game.HL();
      for (int c = 0; ; ) {
         code.at(0x720C);
         int letter = game.mem(hl);
         hl = hl + 1 & 0xFFFF;
         code.at(0x720E);
         game.HL(hl);
         game.C(c);
         game.A(game.alu("cp", letter, END_MARK));
         if (letter == END_MARK) {
            ret(0x7210, back);
            return;
         }
         code.at(0x7210);
         code.jump(0x7211, 0x5D24);
         print(letter, 0x7214);
         c = c + 1 & 0xFF;
         code.at(0x7214);
         game.C(game.alu("inc", c - 1 & 0xFF));
         if (c == 0) {
            ret(0x7215, back);
            return;
         }
         code.at(0x7215);
         code.jump(0x7216, 0x720C);
      }
   }

   /** CALL $5DA8 en call: MENU_PRINT_POS = position (DE). */
   void setPosition(int call, int position) {
      code.jump(call, 0x5DA8);
      code.at(0x5DA8);
      game.wMem(Emlyn.MENU_PRINT_POS, position & 0xFF);
      game.wMem(Emlyn.MENU_PRINT_POS + 1, position >> 8);
      code.jump(0x5DAC, call + 3);
   }

   /** $5CF5: printMenuText con el texto en HL. */
   void printTextFromHL() {
      code.enter(0x5CF5);
      textFromHL(-1);
   }

   /** $5CF5 con el cursor en ella. */
   void textFromHL(int back) {
      code.at(0x5CF5);
      int hl = game.HL();
      game.HL(game.DE());
      game.DE(hl);
      printText(back);
   }

   /** $5CF6: BC caracteres desde DE. */
   void printText() {
      code.enter(0x5CF6);
      printText(-1);
   }

   void printText(int back) {
      int bc = game.BC(), de = game.DE();
      for (; ; ) {
         code.at(0x5CF8);
         boolean done = bc == 0;
         bc = bc - 1 & 0xFFFF;
         game.BC(bc);
         if (done) {
            game.A(game.alu("or", 0, 0));
            ret(0x5CF9, back);
            return;
         }
         code.at(0x5CFA);
         int letter = game.mem(de);
         de = de + 1 & 0xFFFF;
         game.DE(de);
         code.jump(0x5CFC, 0x5D24);
         print(letter, 0x5CFF);
         code.jump(0x5CFF, 0x5CF6);
      }
   }

   /** $5D1A: un espacio. */
   void printSpace() {
      code.enter(0x5D1A);
      space(-1);
   }

   void space(int back) {
      code.at(0x5D1A);
      code.jump(0x5D1C, 0x5D24);
      print(' ', back);
   }

   /** $5D1E: retrocede una columna. */
   void printBackspace() {
      code.enter(0x5D1E);
      code.at(0x5D1E);
      code.jump(0x5D20, 0x5D24);
      print(0x08, -1);
   }

   /** $5D01: E y D = las dos cifras de A (las decenas pueden pasar de 9: siguen las letras despues del '9'). */
   void decimalDigits() {
      code.enter(0x5D01);
      digits(game.A(), -1);
   }

   /** $5D5D: como decimalDigits, con espacio en vez del 0 de las decenas. */
   void decimalDigitsBlankZero() {
      code.enter(0x5D5D);
      digitsBlankZero(-1);
   }

   /** $5D67: las dos cifras de A, o dos espacios si es 0. */
   void printTwoDigitsOrBlank() {
      code.enter(0x5D67);
      code.at(0x5D68);
      if (game.A() == 0) {
         game.alu("and", 0, 0);
         game.DE(0x2020);
         code.jump(0x5D6B, 0x5D70);
      } else {
         game.alu("and", game.A(), game.A());
         game.DE(0x2020);
         code.at(0x5D6B);
         code.jump(0x5D6D, 0x5D5D);
         digitsBlankZero(0x5D70);
      }
      printDE();
   }

   /** $5D6D: las dos cifras de A, con espacio en vez del 0 de las decenas. */
   void printTwoDigits() {
      code.enter(0x5D6D);
      code.jump(0x5D6D, 0x5D5D);
      digitsBlankZero(0x5D70);
      printDE();
   }

   /** $5D70: imprime E y D. */
   void printCharsED() {
      code.enter(0x5D70);
      printDE();
   }

   private void printDE() {
      code.at(0x5D70);
      int de = game.DE();
      game.A(de & 0xFF);
      code.jump(0x5D71, 0x5D24);
      print(de & 0xFF, 0x5D74);
      code.at(0x5D74);
      game.A(de >> 8);
      code.jump(0x5D75, 0x5D24);
      print(de >> 8, -1);
   }

   private void digitsBlankZero(int back) {
      code.jump(0x5D5D, 0x5D01);
      digits(game.A(), 0x5D60);
      code.at(0x5D61);
      int tens = game.E();
      game.A(game.alu("cp", tens, '0'));
      if (tens != '0') {
         ret(0x5D63, back);
         return;
      }
      code.at(0x5D64);
      game.E(' ');
      ret(0x5D66, back);
   }

   /** $5D01 con el cursor en ella; devuelve las decenas. */
   int digits(int value, int back) {
      code.at(0x5D01);
      int tens = '/';
      for (; ; ) {
         code.at(0x5D04);
         tens++;
         int left = game.alu("sub", value, 10);
         if (value >= 10) {
            value = left;
            code.jump(0x5D06, 0x5D03);
         } else {
            value = left;
            code.at(0x5D06);
            break;
         }
      }
      code.at(0x5D0A);
      int units = game.alu("add", value, 0x3A);
      game.A(units);
      game.D(units);
      game.E(tens & 0xFF);
      ret(0x5D0B, back);
      return tens & 0xFF;
   }

   /** $633F con B letras. */
   void unpackToBuffer() {
      code.enter(0x633F);
      unpackToBuffer(game.HL(), game.B(), -1);
   }

   /** $634D: B = C letras de HL a DE. */
   void unpackLengthC() {
      code.enter(0x634D);
      code.at(0x634D);
      unpack(game.HL(), game.DE(), game.C(), -1);
   }

   /** $633F, con el CALL ya cobrado: letters letras de source a TEXT_BUFFER y dos espacios; RET a back (o sale si es negativo). */
   void unpackToBuffer(int source, int letters, int back) {
      code.at(0x6342);
      code.jump(0x6343, 0x634E);
      int end = unpack(source, Emlyn.TEXT_BUFFER, letters, 0x6346);
      code.at(0x6348);
      game.wMem(end, ' ');
      code.at(0x634A);
      game.wMem(end + 1 & 0xFFFF, ' ');
      game.A(' ');
      game.DE(Emlyn.TEXT_BUFFER);
      ret(0x634C, back);
   }

   /** $634E: deja HL y DE despues de lo leido y lo escrito, B la cuenta, C la primera letra y A la ultima, con las banderas de compararla con '!'. Devuelve DE. */
   int unpack(int source, int target, int letters, int back) {
      for (int b = letters; ; ) {
         code.at(0x634F);
         int word = loadWord(0x6350, source);
         code.at(0x6363);
         code.jump(0x6365, 0x6324);
         code.at(0x6325);
         code.jump(0x6328, 0x632E);
         int third = alphabet(0x632F, word >> 10), second = alphabet(0x6334, word >> 5 & 0x1F), first = alphabet(0x6339, word & 0x1F);
         code.at(0x633D);
         code.jump(0x633E, 0x6368);
         code.at(0x6369);
         game.wMem(target, first);
         code.at(0x636B);
         game.wMem(target + 1 & 0xFFFF, second);
         code.at(0x636D);
         game.wMem(target + 2 & 0xFFFF, third);
         source = source + 2 & 0xFFFF;
         target = target + 3 & 0xFFFF;
         b = b - 2 & 0xFF;
         code.at(0x6376);
         if (third != END_MARK) {
            code.at(0x6378);
            code.djnz(b, 0x6379, 0x634E);
            b = game.B();
         }
         if (third == END_MARK || b == 0) {
            game.HL(source);
            game.DE(target);
            game.B(b);
            game.C(first);
            game.A(third);
            game.alu("cp", third, END_MARK);
            ret(third == END_MARK ? 0x6378 : 0x637B, back);
            return target;
         }
      }
   }

   /** $638F: empaqueta B letras de TEXT_BUFFER en DE, de a tres letras en dos bytes. */
   void pack() {
      code.enter(0x638F);
      code.at(0x638F);
      int source = Emlyn.TEXT_BUFFER, target = game.DE();
      for (int b = game.B(); ; ) {
         code.at(0x6392);
         int first = game.mem(source);
         source = source + 1 & 0xFFFF;
         code.at(0x6395);
         int rest = loadWord(0x6396, source);
         code.jump(0x6399, 0x632A);
         code.at(0x632B);
         int third = alphabetCode(0x632F, rest >> 8), second = alphabetCode(0x6334, rest & 0xFF), firstCode = alphabetCode(0x6339, first);
         code.at(0x633D);
         code.jump(0x633E, 0x639C);
         code.at(0x63A1);
         code.jump(0x63A2, 0x5E2A);
         code.at(0x5E2D);
         code.jump(0x5E2E, 0x63A5);
         int word = firstCode | second << 5 | third << 10;
         code.at(0x63AC);
         game.wMem(target, word & 0xFF);
         code.at(0x63AE);
         game.wMem(target + 1 & 0xFFFF, word >> 8);
         source = source + 2 & 0xFFFF;
         target = target + 2 & 0xFFFF;
         b = b - 2 & 0xFF;
         code.at(0x63B5);
         code.djnz(b, 0x63B6, 0x6392);
         if (game.B() == 0) {
            game.HL(source);
            game.DE(target);
            code.exit(0x63B8);
            return;
         }
         b = game.B();
      }
   }

   private void ret(int address, int back) {
      if (back < 0)
         code.exit(address);
      else
         code.jump(address, back);
   }

   /** $5CCC: el atributo normal (0x0F); como entrada con back -1. */
   void normal(int back) {
      code.at(0x5CCC);
      code.jump(0x5CCE, 0x5CD2);
      attribute(0x0F, back);
   }

   /** $5CD0: el atributo resaltado (0x39). */
   void highlight() {
      code.enter(0x5CD0);
      code.at(0x5CD0);
      attribute(0x39, -1);
   }

   /** $5CD2: A como atributo del menu (MENU_ATTR y el ATTR_P de la ROM) y apaga el bit 0 de NO_ATTRIBUTES. */
   void setAttribute() {
      code.enter(0x5CD2);
      attribute(game.A(), -1);
   }

   private void attribute(int value, int back) {
      game.A(value);
      code.at(0x5CD2);
      game.wMem(ATTR_P, value);
      code.at(0x5CD5);
      game.wMem(Emlyn.MENU_ATTR, value);
      clearInverse(back);
   }

   /** $5CD8 con el cursor en ella. */
   void clearInverse(int back) {
      code.at(0x5CD8);
      int cell = game.IY() + 84 & 0xFFFF;
      game.wMem(cell, game.mem(cell) & ~1);
      ret(0x5CDC, back);
   }

   /** $5DA8 como entrada. */
   void setPosition() {
      code.enter(0x5DA8);
      code.at(0x5DA8);
      game.wMem(Emlyn.MENU_PRINT_POS, game.E());
      game.wMem(Emlyn.MENU_PRINT_POS + 1, game.D());
      code.at(0x5DAC);
   }

   /** $6027 con el cursor en ella: espacios hasta la columna column. */
   void padTo(int column, int back) {
      for (; ; ) {
         code.at(0x6027);
         int at = game.mem(Emlyn.MENU_PRINT_POS);
         code.at(0x602A);
         game.A(game.alu("cp", at, column));
         if (at >= column) {
            ret(0x602B, back);
            return;
         }
         code.at(0x602B);
         code.jump(0x602C, 0x5D1A);
         space(0x602F);
         code.jump(0x602F, 0x6027);
      }
   }

   /** $5D99 como entrada: la palabra A de la tabla HL. */
   void wordAtHL() {
      code.enter(0x5D99);
      word(game.HL(), game.A(), -1);
   }

   /** $5D99 con el cursor en ella: la palabra index de table; deja DE = la palabra y HL despues de ella. */
   int word(int table, int index, int back) {
      code.at(0x5D9D);
      int address = game.alu("add16", game.alu("add16", table, index), index), word = readWord(address, back);
      game.DE(word);
      game.HL(address + 2 & 0xFFFF);
      return word;
   }

   /** $5D9E como entrada. */
   void loadWordFromHL() {
      code.enter(0x5D9E);
      int address = game.HL();
      game.DE(readWord(address, -1));
      game.HL(address + 2 & 0xFFFF);
   }

   /** CALL $5D9E en call: la palabra en address. */
   int loadWord(int call, int address) {
      code.jump(call, 0x5D9E);
      return readWord(address, call + 3);
   }

   private int readWord(int address, int back) {
      code.at(0x5D9E);
      int low = game.mem(address);
      code.at(0x5DA0);
      int high = game.mem(address + 1 & 0xFFFF);
      ret(0x5DA2, back);
      return high << 8 | low;
   }

   /** CALL $162C (JP (HL)) con HL = $631C: la letra del indice, de la tabla cuya direccion esta despues del CALL $5D78 (inlineTableByte). */
   private int alphabet(int call, int index) {
      code.jump(call, 0x162C);
      code.jump(0x162C, 0x631C);
      code.at(0x631C);
      code.jump(0x631D, 0x5D78);
      code.at(0x5D79);
      int table = loadWord(0x5D7A, ALPHABET_POINTER);
      code.at(0x5D83);
      code.at(0x5D84);
      int letter = game.mem(table + index & 0xFFFF);
      code.jump(0x5D86, 0x6322);
      code.at(0x6322);
      code.jump(0x6323, call + 3);
      return letter;
   }

   /** CALL $162C con HL = $637C: el indice de la letra en el alfabeto, 31 si no esta. */
   private int alphabetCode(int call, int letter) {
      code.jump(call, 0x162C);
      code.jump(0x162C, 0x637C);
      code.at(0x6380);
      int left = 0x1F;
      for (int entry = game.mem(0x6381) | game.mem(0x6382) << 8; ; entry = entry + 1 & 0xFFFF) {
         code.at(0x6383);
         boolean found = letter == game.mem(entry);
         code.at(0x6384);
         if (found) {
            code.jump(0x6385, 0x6389);
            break;
         }
         code.at(0x6385);
         if (--left != 0)
            code.jump(0x6387, 0x6383);
         else {
            code.at(0x6387);
            break;
         }
      }
      code.at(0x638D);
      code.jump(0x638E, call + 3);
      return 0x1F - left;
   }

   private static final int GLYPH_MASK = 0xDB68, SHIFTED_BYTES = 0x21, INVERSE = 0x5C91, NO_ATTRIBUTES = 0x5C8E, ATTR_P = 0x5C8D, COLUMNS = 42, ROWS = 24;

   /** $5D24, printMenuChar: A en la posicion del menu (MENU_PRINT_POS: columna, fila) con la letra de 6 pixeles; 13 baja de renglon y 8 retrocede. Conserva BC, DE, HL e IX. */
   void printChar() {
      code.enter(0x5D24);
      print(game.A(), -1);
   }

   /** $5D24 con el cursor en ella; RET a back (o sale). */
   void print(int ch, int back) {
      int bc = game.BC(), de = game.DE(), hl = game.HL(), ix = game.IX();
      code.at(0x5D29);
      int column = game.mem(Emlyn.MENU_PRINT_POS), row = game.mem(Emlyn.MENU_PRINT_POS + 1);
      code.at(0x5D2D);
      if (ch == 0x0D) {
         code.jump(0x5D2F, 0x5D40);
         row = newLine(row);
         column = 0;
      } else if (ch == 0x08) {
         code.jump(0x5D33, 0x5D56);
         code.at(0x5D57);
         game.A(game.alu("sub", column, 1));
         if (column > 0) {
            code.jump(0x5D59, 0x5D4B);
            column--;
         } else
            code.jump(0x5D5B, 0x5D4C);
      } else {
         code.at(0x5D35);
         code.jump(0x5D36, 0x5DAD);
         drawGlyph(ch, row, column);
         code.at(0x5D3C);
         game.A(game.alu("cp", column + 1 & 0xFF, COLUMNS));
         if ((column + 1 & 0xFF) < COLUMNS) {
            code.jump(0x5D3E, 0x5D4B);
            column = column + 1 & 0xFF;
         } else {
            code.at(0x5D3E);
            row = newLine(row);
            column = 0;
         }
      }
      code.at(0x5D4C);
      game.wMem(Emlyn.MENU_PRINT_POS, column);
      game.wMem(Emlyn.MENU_PRINT_POS + 1, row);
      code.at(0x5D50);
      game.IX(ix);
      game.BC(bc);
      game.DE(de);
      game.HL(hl);
      ret(0x5D55, back);
   }

   /** $5D40: columna 0 y la fila siguiente, si no es la ultima; deja A y las banderas del CP. */
   private int newLine(int row) {
      code.at(0x5D44);
      int next = row + 1 & 0xFF;
      game.A(game.alu("cp", next, ROWS));
      if (next >= ROWS) {
         code.jump(0x5D46, 0x5D4C);
         return row;
      }
      code.at(0x5D48);
      code.jump(0x5D49, 0x5D4C);
      return next;
   }

   /** $5DAD: la letra de MENU_FONT a GLYPH_BUFFER (un byte y un 0 por linea), corrida a su pixel con la mascara, y las 8 lineas a la pantalla; RET a $5D39. */
   private void drawGlyph(int ch, int row, int column) {
      code.at(0x5DBE);
      int font = Emlyn.MENU_FONT + ch * 8 & 0xFFFF;
      for (int line = 0; line < 8; line++) {
         code.at(0x5DBF);
         game.wMem(Emlyn.GLYPH_BUFFER + 2 * line, game.mem(font + line & 0xFFFF));
         code.at(0x5DC1);
         game.wMem(Emlyn.GLYPH_BUFFER + 2 * line + 1, 0);
         code.at(0x5DC3);
         if (line < 7)
            code.jump(0x5DC4, 0x5DBF);
         else
            code.at(0x5DC4);
      }
      code.at(0x5DCB);
      int mask = 0xFF03;
      if ((game.mem(INVERSE) & 1) == 0)
         code.jump(0x5DCF, 0x5DD2);
      else {
         code.at(0x5DD1);
         mask = 0xFFFF;
      }
      code.at(0x5DD2);
      game.wMem(GLYPH_MASK, mask & 0xFF);
      game.wMem(GLYPH_MASK + 1, mask >> 8);
      code.at(0x5DD6);
      game.wMem(GLYPH_MASK - 1, mask >> 8);
      code.jump(0x5DD9, 0x5E1C);
      code.at(0x5E26);
      game.A(row * 8 & 0xFF);
      game.C(column * 6 & 0xFF);
      code.tail(game::romPixelAddress, 0x5DDC);
      int screen = game.HL(), shift = game.A();
      code.at(0x5DDC);
      if (shift == 0)
         code.jump(0x5DDD, 0x5DEB);
      else {
         code.at(0x5DE0);
         if ((shift & 2) != 0) {
            code.jump(0x5DE2, 0x5D8A);
            shiftTwice(0x5DE5);
         } else
            code.at(0x5DE2);
         code.at(0x5DE5);
         if ((shift & 4) != 0) {
            code.jump(0x5DE7, 0x5D87);
            code.jump(0x5D87, 0x5D8A);
            shiftTwice(0x5D8A);
            shiftTwice(0x5DEA);
         } else
            code.at(0x5DE7);
         code.at(0x5DEA);
      }
      code.at(0x5DEB);
      if ((game.mem(NO_ATTRIBUTES) & 1) == 0) {
         code.jump(0x5DEF, 0x5CDD);
         paintAttribute(screen);
      } else
         code.at(0x5DEF);
      code.at(0x5DF4);
      int ix = Emlyn.GLYPH_BUFFER;
      game.IX(ix);
      for (int line = 0; line < 8; line++, screen = screen + 0x100 & 0xFFFF) {
         code.at(0x5DFA);
         int left = game.mem(screen);
         code.at(0x5DFC);
         int right = game.mem(screen + 1 & 0xFFFF);
         code.at(0x5DFD);
         int glyphLeft = game.mem(ix);
         code.at(0x5E00);
         game.IX(++ix);
         code.at(0x5E02);
         int glyphRight = game.mem(ix);
         code.at(0x5E05);
         game.IX(++ix);
         code.at(0x5E07);
         int keepLeft = game.mem(GLYPH_MASK), keepRight = game.mem(GLYPH_MASK + 1);
         code.at(0x5E13);
         code.jump(0x5E14, 0x5DA3);
         code.at(0x5DA3);
         game.wMem(screen, left & keepLeft ^ glyphLeft);
         code.at(0x5DA5);
         game.wMem(screen + 1 & 0xFFFF, right & keepRight ^ glyphRight);
         code.jump(0x5DA7, 0x5E17);
         code.at(0x5E18);
         if (line < 7)
            code.jump(0x5E19, 0x5DF8);
         else
            code.at(0x5E19);
      }
      code.jump(0x5E1B, 0x5D39);
   }

   /** CALL $5D8A ya cobrado: dos veces $5D8D, que corre un bit a la derecha los 33 bytes desde GLYPH_BUFFER (la letra y la mascara); RET a back. */
   private void shiftTwice(int back) {
      code.jump(0x5D8A, 0x5D8D);
      shiftRight();
      code.jump(0x5D98, 0x5D8D);
      shiftRight();
      code.jump(0x5D98, back);
   }

   private void shiftRight() {
      code.at(0x5D91);
      for (int k = 0, carry = 0; k < SHIFTED_BYTES; k++) {
         code.at(0x5D93);
         int cell = Emlyn.GLYPH_BUFFER + k, value = game.mem(cell);
         game.wMem(cell, value >> 1 | carry << 7);
         carry = value & 1;
         code.at(0x5D95);
         if (k < SHIFTED_BYTES - 1)
            code.jump(0x5D96, 0x5D93);
         else
            code.at(0x5D96);
      }
   }

   /** CALL $5CDD ya cobrado: el atributo MENU_ATTR en la celda de screen y en la de al lado si la mascara corrida llego a ella; RET a $5DF2. */
   private void paintAttribute(int screen) {
      code.at(0x5CE7);
      int attribute = 0x5800 | (screen >> 11 & 3) << 8 | screen & 0xFF;
      boolean one = game.mem(GLYPH_MASK + 1) == 0xFF;
      code.at(0x5CEB);
      int value = game.mem(Emlyn.MENU_ATTR);
      code.at(0x5CEE);
      game.wMem(attribute, value);
      code.at(0x5CEF);
      if (one)
         code.jump(0x5CF0, 0x5CF3);
      else {
         code.at(0x5CF2);
         game.wMem(attribute + 1 & 0xFFFF, value);
      }
      code.at(0x5CF3);
      code.jump(0x5CF4, 0x5DF2);
   }
}
