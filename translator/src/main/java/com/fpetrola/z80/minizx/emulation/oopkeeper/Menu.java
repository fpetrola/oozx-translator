package com.fpetrola.z80.minizx.emulation.oopkeeper;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * El motor de paginas del menu ($5F79-$6114): la barra de las 4 pestanas, el bucle de una pagina con su cursor, el dibujo de la pagina desde su descriptor
 * (MENU_PAGE_DESCRIPTORS) y el salto a la rutina de cada renglon (MENU_PAGE_HANDLERS) o a la pantalla en curso (CURRENT_SCREEN) por el JP (HL) de la ROM ($162C).
 */
class Menu {
   private static final int CURSOR_ROWS = 0x5C3F, FIRE = 0x5C7F, TAB_COLUMNS = 0x5CA6, TAB_LABELS = 0x6007, ROW_GEOMETRY = 0x6103, REDRAW = 0x5C29;
   private static final int NORMAL = 0x0F, HIGHLIGHT = 0x39, LAST_KEY = 0x5C08, KEY_TABLES = 0x7FCA, CONTROL_NAMES = 0x7D6C, NAME_LETTERS = 10, LIMITS = 0x6282;
   private final Emlyn game;
   private final Z80Code code;
   private final MenuText text;

   Menu(Emlyn game) {
      this.game = game;
      code = game.code;
      text = game.text;
   }

   /** Donde quedo el cursor: el renglon, el de antes y la columna de texto. */
   record Cursor(int row, int previous, int column) {
   }

   /** Las rutinas que el menu alcanza por $162C y la traduccion tiene como metodo; las demas las corre game.jump. */
   enum Routine {
      CLEAR_SCREEN(0x5CC0, Emlyn::clearMenuScreen), CHANGE_OPTION(0x62A3, Emlyn::changeOption), EDIT_TEAM(0x683D, Emlyn::editTeam),
      PLAY_MATCH(0x6DDA, Emlyn::playMatch), ARRANGE_FRIENDLY(0x70EC, Emlyn::arrangeFriendly), EXIT(0x6296, game -> game.menu.exit()),
      TEAM(0x62E1, game -> game.menu.team()), SHOW_TEAMS(0x6485, game -> game.squad.showTeams()), TEAMS(0x6488, game -> game.squad.teams()),
      PICK_TEAM(0x6844, game -> game.squad.pickTeam()), FIXTURES_OR_RESULTS(0x65B6, Emlyn::drawFixturesOrResults);
      final int address;
      final Consumer<Emlyn> body;

      Routine(int address, Consumer<Emlyn> body) {
         this.address = address;
         this.body = body;
      }

      static void run(Emlyn game, int address) {
         Arrays.stream(values()).filter(r -> r.address == address).findFirst().ifPresentOrElse(r -> r.body.accept(game), () -> game.jump(address));
      }
   }

   /** $5F84: entrada al menu (al arrancar y al volver de un partido): cursor al inicio y la pantalla en curso. No vuelve. */
   void start() {
      code.enter(0x5F84);
      code.at(0x5F84);
      code.call(game::resetMenuCursor);
      for (; ; ) {
         code.at(0x5FEE);
         int screen = word(Emlyn.CURRENT_SCREEN);
         code.at(0x5FF1);
         if (jumpTo(screen))
            return;
         code.at(0x5FF4);
         code.call(0x5FF9, this::tabLimits);
         code.jump(0x5FF7, 0x5FAA);
         tabs();
         if (game.unwinding())
            return;
      }
   }

   /** $5FAA: la barra de pestanas hasta que el disparo elige una; entra a esa pagina y vuelve cuando su bucle sale por la fila 0. */
   private void tabs() {
      for (; ; ) {
         code.jump(0x5FAA, 0x5CCC);
         text.normal(0x5FAD);
         code.at(0x5FAD);
         game.HL(TAB_LABELS);
         code.jump(0x5FB0, 0x63DC);
         text.labelAt(0x5FB3);
         code.at(0x5FB3);
         code.call(game::xorMenuCursorAtPosition);
         for (; ; ) {
            code.at(0x5F9E);
            Cursor cursor = code.call(0x5F89, this::poll);
            code.at(0x5FA1);
            game.alu("cp", 0, cursor.row());
            if (cursor.row() != 0) {
               code.at(0x5FA2);
               code.at(0x5FA4);
               game.alu("cp", 0, cursor.previous());
               if (cursor.previous() != 0) {
                  continue;
               }
               code.at(0x5FA7);
               code.call(game::xorMenuCursorAtPosition);
               break;
            }
            code.jump(0x5FA2, 0x5FB8);
            int tab = highlightTab(cursor.column());
            code.at(0x5FDF);
            if (!code.call(0x5F79, this::fire)) {
               continue;
            }
            code.at(0x5FE5);
            game.A(tab);
            game.wMem(Emlyn.MENU_PAGE, tab);
            code.at(0x5FE8);
            code.call(0x6031, () -> enterPage(tab));
            if (game.unwinding())
               return;
            code.at(0x5FEB);
            code.call(game::xorMenuCursorAtPosition);
            return;
         }
      }
   }

   /** $5FB8: la pestana de la columna (sus decenas) resaltada y las otras tres normales; devuelve cual. */
   private int highlightTab(int column) {
      code.at(0x5FB8);
      code.jump(0x5FB9, 0x5D01);
      int tab = game.alu("sub", text.digits(column, 0x5FBC), '0');
      code.at(0x5FBF);
      game.A(tab);
      game.D(tab);
      game.B(4);
      for (int b = 4; ; ) {
         code.at(0x5FC6);
         int attribute = NORMAL, index = b - 1;
         game.A(game.alu("dec", b));
         game.E(NORMAL);
         game.alu("cp", index, tab);
         if (!code.branch(0x5FC7, index != tab)) {
            code.at(0x5FC9);
            attribute = HIGHLIGHT;
         }
         code.at(0x5FCC);
         game.push(tab << 8 | attribute);
         game.push(b << 8 | game.C());
         code.at(0x5FD0);
         game.A(index);
         code.jump(0x5FD1, 0x5D99);
         int columns = text.word(TAB_COLUMNS, index, 0x5FD4);
         code.at(0x5FD6);
         game.BC(columns & 0xFF);
         game.DE(columns & 0xFF00 | attribute);
         code.at(0x5FD8);
         code.call(game::paintMenuAttributeRun);
         code.at(0x5FDC);
         game.BC(game.pop());
         game.DE(game.pop());
         code.djnz(b, 0x5FDD, 0x5FC2);
         if (--b == 0)
            return tab;
      }
   }

   /** $5FF9: los limites del cursor en la barra de pestanas. */
   private Void tabLimits() {
      return limits(0xADE6, 0x0202);
   }

   /** $5FFF: HL y DE a MENU_CURSOR_LIMITS. */
   Void limits(int hl, int de) {
      code.at(0x5FFF);
      game.HL(hl);
      game.DE(de);
      game.wMem(Emlyn.MENU_CURSOR_LIMITS, hl & 0xFF);
      game.wMem(Emlyn.MENU_CURSOR_LIMITS + 1, hl >> 8);
      code.at(0x6002);
      game.wMem(Emlyn.MENU_CURSOR_LIMITS + 2, de & 0xFF);
      game.wMem(Emlyn.MENU_CURSOR_LIMITS + 3, de >> 8);
      code.at(0x6006);
      return null;
   }

   /** $5FF9 como entrada. */
   void setTabLimits() {
      code.enter(0x5FF9);
      tabLimits();
   }

   /** $5F89: lee los controles, mueve el cursor y lo pasa a celda; guarda el renglon actual y el anterior en CURSOR_ROWS. Deja D, E, A = 0 y HL de cursorToCell. */
   Cursor poll() {
      code.at(0x5F89);
      code.call(game::pollMenuControls);
      code.at(0x5F8C);
      code.call(game::moveMenuCursor);
      code.at(0x5F8F);
      code.call(game::cursorToCell);
      code.at(0x5F92);
      int previous = game.mem(CURSOR_ROWS + 1), row = game.H();
      code.at(0x5F98);
      game.wMem(CURSOR_ROWS, previous);
      game.wMem(CURSOR_ROWS + 1, row);
      code.at(0x5F9C);
      game.DE(row << 8 | previous);
      game.A(game.alu("xor", game.A(), game.A()));
      code.at(0x5F9D);
      return new Cursor(row, previous, game.L());
   }

   /** $5F89 como entrada. */
   void pollCursor() {
      code.enter(0x5F89);
      poll();
   }

   /** $5F79: el disparo se acaba de apretar (en FIRE el anterior en 0 y el actual en 1); deja A y las banderas de CP 1. */
   boolean fire() {
      code.at(0x5F79);
      game.push(game.HL());
      code.at(0x5F7A);
      int state = game.mem(FIRE) * 2 & 0xFF | game.mem(FIRE + 1);
      code.at(0x5F80);
      game.pop();
      code.at(0x5F81);
      game.A(game.alu("cp", state, 1));
      code.at(0x5F83);
      return state == 1;
   }

   /** $5F79 como entrada. */
   void testFire() {
      code.enter(0x5F79);
      fire();
   }

   /** $6031: entra a la pagina: la dibuja con el cursor apagado y corre su bucle hasta el disparo en la fila 0. */
   private Void enterPage(int page) {
      code.at(0x6031);
      game.push(game.AF());
      code.at(0x6032);
      code.call(game::xorMenuCursorAtPosition);
      code.at(0x6035);
      game.AF(game.pop());
      code.at(0x6036);
      code.call(0x608A, () -> drawPage(page));
      code.at(0x6039);
      code.call(game::xorMenuCursorAtPosition);
      for (; ; ) {
         code.at(0x603C);
         Cursor cursor = code.call(0x5F89, this::poll);
         int row = cursor.row();
         code.at(0x6040);
         game.A(game.alu("cp", row, cursor.previous()));
         if (!code.branch(0x6041, row == cursor.previous())) {
            code.at(0x6044);
            game.B(cursor.previous());
            game.A(NORMAL);
            code.at(0x6046);
            code.call(0x6101, () -> paintRow(cursor.previous(), NORMAL));
            code.at(0x604A);
            game.B(row);
            game.A(HIGHLIGHT);
            code.at(0x604C);
            code.call(0x6101, () -> paintRow(row, HIGHLIGHT));
         }
         code.at(0x6050);
         game.A(game.alu("and", row, row));
         if (row == 0) {
            code.at(0x6053);
            if (code.call(0x5F79, this::fire)) {
               code.exit(0x6056);
               return null;
            }
            code.at(0x6056);
            continue;
         }
         code.at(0x6059);
         if (!code.call(0x5F79, this::fire)) {
            continue;
         }
         code.at(0x605E);
         code.call(game::xorCursorKeepingRegisters);
         if (choose(row))
            return null;
         code.at(0x6078);
         int current = game.mem(Emlyn.MENU_PAGE), redraw = game.mem(REDRAW);
         code.at(0x607C);
         game.A(current);
         game.HL((redraw + 1 & 0xFF) << 8 | current);
         game.alu("inc", redraw);
         code.at(0x607D);
         if (redraw == 0xFF)
            code.callTaken(0x608A, () -> drawPage(current));
         code.at(0x6080);
         code.call(game::xorMenuCursorAtPosition);
         code.at(0x6083);
         game.wMem(game.IY() - 17 & 0xFFFF, 0);
         code.jump(0x6087, 0x603C);
      }
   }

   /** $6061: la rutina del renglon row de la pagina, por CALL $162C, con A = renglon - 1, B = renglon, DE despues de la entrada y el renglon de impresion en row. */
   private boolean choose(int row) {
      code.at(0x6062);
      int page = game.mem(Emlyn.MENU_PAGE);
      code.at(0x6065);
      game.B(row);
      game.A(page);
      game.HL(Emlyn.MENU_PAGE_HANDLERS);
      code.jump(0x6068, 0x5D99);
      int handlers = text.word(Emlyn.MENU_PAGE_HANDLERS, page, 0x606B);
      code.at(0x606D);
      int after = game.HL();
      game.HL(handlers);
      game.DE(after);
      game.A(row);
      game.wMem(Emlyn.MENU_PRINT_POS + 1, row);
      code.at(0x6070);
      game.A(game.alu("dec", row));
      code.jump(0x6071, 0x5D99);
      int routine = text.word(handlers, row - 1 & 0xFF, 0x6074);
      code.at(0x6075);
      game.DE(game.HL());
      return jumpTo(routine);
   }

   /** CALL $162C ya cobrado: el JP (HL) de la ROM a routine; true si la rutina descarto su retorno y volvio al llamador de quien la llamo. */
   private boolean jumpTo(int routine) {
      game.HL(routine);
      return code.callOrDrop(() -> {
         code.enter(0x162C);
         code.at(0x162C);
         Routine.run(game, routine);
      });
   }

   /** $608A: dibuja la pagina: de su descriptor saca cuantos renglones, la columna del valor y la de los rotulos; por renglon una vineta, el rotulo empaquetado y el valor; abajo el marco y los limites del cursor. */
   private Void drawPage(int page) {
      code.at(0x608A);
      game.HL(Emlyn.MENU_PAGE_DESCRIPTORS);
      code.jump(0x608D, 0x5D99);
      int descriptor = text.word(Emlyn.MENU_PAGE_DESCRIPTORS, page, 0x6090);
      code.jump(0x6090, 0x5CCC);
      text.normal(0x6093);
      code.at(0x6094);
      int rows = game.mem(descriptor);
      code.at(0x6096);
      int valueColumn = game.mem(descriptor + 1 & 0xFFFF);
      code.at(0x6098);
      int labelColumn = game.mem(descriptor + 2 & 0xFFFF);
      code.at(0x609A);
      game.HL(descriptor + 3 & 0xFFFF);
      int row = 1;
      for (int b = rows; ; ) {
         code.at(0x609E);
         game.push(b << 8 | row);
         game.push(valueColumn << 8 | labelColumn);
         game.BC(b << 8 | row);
         game.DE(row << 8 | labelColumn);
         text.setPosition(0x609F, row << 8 | labelColumn);
         code.at(0x60A2);
         game.A(0x25);
         code.jump(0x60A4, 0x5D24);
         text.print(0x25, 0x60A7);
         code.jump(0x60A7, 0x5D1A);
         text.space(0x60AA);
         code.jump(0x60AA, 0x63E2);
         text.label(0x60AD);
         code.at(0x60AE);
         game.DE(game.pop());
         game.BC(game.pop());
         code.jump(0x60AF, 0x6027);
         text.padTo(valueColumn, 0x60B2);
         code.at(0x60B2);
         game.A(0x22);
         code.jump(0x60B4, 0x5D24);
         text.print(0x22, 0x60B7);
         code.at(0x60B7);
         code.call(game::drawMenuItemValue);
         row = game.C();
         b = game.B();
         valueColumn = game.D();
         labelColumn = game.E();
         code.jump(0x60BA, 0x5CD8);
         text.clearInverse(0x60BD);
         code.at(0x60BD);
         game.C(game.alu("inc", row));
         row = row + 1 & 0xFF;
         code.djnz(b, 0x60BE, 0x609C);
         b = b - 1 & 0xFF;
         if (b == 0)
            break;
      }
      code.at(0x60C1);
      game.B(valueColumn);
      game.D(row);
      text.setPosition(0x60C2, row << 8 | labelColumn);
      code.at(0x60C5);
      game.A(0x3B);
      code.jump(0x60C7, 0x5D24);
      text.print(0x3B, 0x60CA);
      code.at(0x60CD);
      int width = game.alu("dec", game.alu("sub", valueColumn, labelColumn));
      game.A(width);
      game.B(width);
      code.at(0x60CF);
      game.push(game.DE());
      game.push(game.BC());
      for (int b = width; ; ) {
         code.at(0x60D0);
         game.A(0x5B);
         code.jump(0x60D2, 0x5D24);
         text.print(0x5B, 0x60D5);
         code.djnz(b, 0x60D5, 0x60D0);
         b = b - 1 & 0xFF;
         if (b == 0)
            break;
      }
      code.at(0x60D7);
      game.A(0x40);
      code.jump(0x60D9, 0x5D24);
      text.print(0x40, 0x60DC);
      code.at(0x60DC);
      int x = game.mem(Emlyn.MENU_CURSOR_POS);
      code.at(0x60E1);
      game.wMem(Emlyn.MENU_CURSOR_LIMITS, x);
      game.wMem(Emlyn.MENU_CURSOR_LIMITS + 1, 0xAD);
      code.at(0x60E5);
      game.BC(game.pop());
      game.DE(game.pop());
      code.at(0x60E6);
      int current = game.mem(Emlyn.MENU_PAGE);
      code.at(0x60E9);
      game.alu("cp", current, 1);
      code.at(0x60EB);
      int bottom = 0x16;
      if (!code.branch(0x60ED, current != 1)) {
         code.at(0x60EF);
         bottom = game.alu("inc", bottom);
      }
      code.at(0x60F7);
      int y = game.alu("add", game.alu("sub", bottom, row) * 8 & 0xFF, 2);
      game.A(y);
      game.HL(y << 8 | game.alu("inc", x));
      code.at(0x60F8);
      game.wMem(Emlyn.MENU_CURSOR_LIMITS + 2, x + 1 & 0xFF);
      game.wMem(Emlyn.MENU_CURSOR_LIMITS + 3, y);
      code.at(0x60FC);
      game.D(width);
      game.wMem(ROW_GEOMETRY, labelColumn);
      game.wMem(ROW_GEOMETRY + 1, width);
      code.at(0x6100);
      return null;
   }

   /** $6101: pinta con attribute el renglon row de la pagina (paintMenuAttributeRun con la geometria que dejo drawPage en ROW_GEOMETRY); el renglon 0 no. */
   private Void paintRow(int row, int attribute) {
      code.at(0x6101);
      game.push(game.DE());
      code.at(0x6102);
      int first = game.mem(ROW_GEOMETRY), width = game.mem(ROW_GEOMETRY + 1);
      code.at(0x6107);
      game.C(game.alu("inc", game.alu("inc", first)));
      code.at(0x610A);
      game.DE(width << 8 | attribute);
      game.A(width);
      code.call(game::menuColumnToByteColumn);
      code.at(0x610F);
      game.D(game.A());
      game.A(game.alu("and", row, row));
      code.at(0x6110);
      if (row != 0)
         code.callTaken(game::paintMenuAttributeRun);
      code.at(0x6113);
      game.DE(game.pop());
      code.at(0x6114);
      return null;
   }

   /** $7174, swapControlsScreen: "SPACE TO SWAP CONTROLS" con el control de cada humano; Space intercambia las dos tablas de teclas y los dos nombres; cualquier otro control sigue. */
   void swapControls() {
      code.enter(0x7174);
      code.at(0x7174);
      game.HL(0x7162);
      code.jump(0x7177, 0x63DC);
      text.labelAt(0x717A);
      for (; ; ) {
         code.at(0x717A);
         game.DE(0x1704);
         text.setPosition(0x717D, 0x1704);
         code.at(0x7180);
         game.DE(CONTROL_NAMES);
         code.at(0x7183);
         game.BC(NAME_LETTERS);
         code.at(0x7186);
         game.push(NAME_LETTERS);
         code.jump(0x7187, 0x5CF6);
         text.printText(0x718A);
         code.at(0x718A);
         game.wMem(game.IY() - 28 & 0xFFFF, 0x17);
         code.at(0x718E);
         game.BC(game.pop());
         code.jump(0x718F, 0x5CF6);
         text.printText(0x7192);
         for (; ; ) {
            code.at(0x7192);
            game.HL(LAST_KEY);
            code.at(0x7195);
            int key = game.mem(LAST_KEY);
            code.at(0x7196);
            game.wMem(LAST_KEY, 0);
            code.at(0x7198);
            game.A(game.alu("cp", key, ' '));
            if (key == ' ')
               break;
            code.at(0x719C);
            code.call(game::pollControlsKeepingCursor);
            if (game.flag(64, true)) {
               code.exit(0x719F);
               return;
            }
            code.at(0x719F);
         }
         code.at(0x71A5);
         swap(0x71A8, KEY_TABLES, KEY_TABLES + NAME_LETTERS);
         code.at(0x71AE);
         swap(0x71B1, CONTROL_NAMES, CONTROL_NAMES + NAME_LETTERS);
         code.jump(0x71B4, 0x717A);
      }
   }

   /** CALL $7156 en call: intercambia los 10 bytes de first y second. */
   private void swap(int call, int first, int second) {
      code.jump(call, 0x7156);
      for (int b = NAME_LETTERS, hl = first, de = second; ; hl++, de++) {
         code.at(0x7158);
         int a = game.mem(de);
         code.at(0x7159);
         int c = game.mem(hl);
         code.at(0x715A);
         game.wMem(hl, a);
         code.at(0x715C);
         game.wMem(de, c);
         game.A(c);
         game.C(c);
         game.HL(hl + 1);
         game.DE(de + 1);
         code.djnz(b, 0x715F, 0x7158);
         if (--b == 0)
            break;
      }
      code.jump(0x7161, call + 3);
   }

   /** $62A3, changeOption: el renglon de OPTIONS segun su descriptor: un si / no (descriptor < 0x42) se invierte con el disparo; un numero se ajusta entre los limites
    * de su tipo (la tabla $6282 por el nibble alto) mientras se mantengan los controles, entre dos textos en linea. */
   void changeOption() {
      code.enter(0x62A3);
      code.at(0x62A3);
      game.A(game.mem(Emlyn.MENU_PRINT_POS + 1));
      code.at(0x62A6);
      code.call(game::loadOptionDescriptor);
      int kind = game.A();
      code.at(0x62A9);
      game.alu("cp", kind, 0x42);
      if (code.branch(0x62AB, kind < 0x42)) {
         toggle();
         return;
      }
      code.at(0x62AE);
      int type = game.alu("sub", kind, 0x40);
      game.A(type);
      code.at(0x62B0);
      game.push(game.HL());
      code.at(0x62B1);
      game.push(game.AF());
      code.at(0x62B2);
      code.call(game::setValuePrintPosition);
      code.at(0x62B5);
      code.inline(game::printInlineText);
      code.at(0x62BE);
      game.AF(game.pop());
      code.jump(0x62BF, 0x6515);
      code.at(0x6519);
      game.A(game.alu("and", type >> 4 | type << 4 & 0xF0, 0x0F));
      code.jump(0x651B, 0x62C2);
      code.at(0x62C2);
      game.HL(LIMITS);
      code.jump(0x62C5, 0x5D99);
      text.word(LIMITS, game.A(), 0x62C8);
      code.at(0x62C8);
      game.HL(game.pop());
      code.at(0x62C9);
      code.call(0x62E7, this::adjustWhileHeld);
      code.at(0x62CC);
      code.inline(game::printInlineText);
      code.exit(0x62D6);
   }

   /** $6137: con el disparo, invierte el byte de HL y lo redibuja. */
   private void toggle() {
      code.at(0x6137);
      if (!code.call(0x5F79, this::fire)) {
         code.exit(0x613A);
         return;
      }
      code.at(0x613B);
      int cell = game.HL(), value = game.alu("cpl", game.mem(cell));
      code.at(0x613D);
      game.wMem(cell, value);
      game.A(value);
      code.jump(0x613E, 0x616E);
      game.drawMenuItemValue();
   }

   /** $6296, EXIT MENU: descarta su retorno, asi que vuelve a quien entro a la pagina, con $5C40 en 0. */
   void exit() {
      code.enter(0x6296);
      code.at(0x6296);
      game.HL(game.pop());
      code.at(0x6298);
      game.A(game.alu("xor", 0, 0));
      game.wMem(0x5C40, 0);
      code.exit(0x629B);
   }

   /** $62E1, TEAM: el equipo elegido, de 0 a 7, mientras se mantengan los controles. */
   void team() {
      code.enter(0x62E1);
      code.at(0x62E4);
      game.HL(Emlyn.SELECTED_TEAM);
      game.DE(0x0800);
      adjustWhileHeld();
   }

   /** $62E7 como entrada. */
   void adjustValue() {
      code.enter(0x62E7);
      adjustWhileHeld();
   }

   /** $62E7: ajusta el valor de HL entre los limites de DE con los controles y lo redibuja, cada 12 cuadros mientras se sigan apretando. */
   private Void adjustWhileHeld() {
      for (; ; ) {
         code.at(0x62E7);
         game.push(game.DE());
         code.at(0x62E8);
         game.push(game.HL());
         code.at(0x62E9);
         code.call(game::adjustValueWithControls);
         code.at(0x62EC);
         code.call(game::drawMenuItemValue);
         code.at(0x62F1);
         game.B(12);
         code.call(game::waitFrames);
         code.at(0x62F4);
         code.call(game::pollControlsKeepingCursor);
         code.at(0x62F7);
         game.HL(game.pop());
         code.at(0x62F8);
         game.DE(game.pop());
         if (!game.flag(64, true))
            break;
      }
      code.at(0x62F9);
      code.at(0x62FB);
      return null;
   }

   private int word(int address) {
      return game.mem(address) | game.mem(address + 1 & 0xFFFF) << 8;
   }
}
