package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * La liga: el renglon de cada equipo en TEAM_LIST ($7602, 16 bytes: el nombre empaquetado de 15 letras y la tabla). La tabla, desde el byte 10: puntos, diferencia de gol + 0x80,
 * goles a favor, goles en contra, y dos bytes de cuentas de a nibble (jugados y ganados, empatados y perdidos).
 */
class Competition {
   private static final int ROW = 16, POINTS_FOR_WIN = 0x5C1D, TALLY = 15;
   private static final int RESULTS = 0x5C2E, BY_TEAM = 0x7D5A, SHOWN_WEEK = 0x7D5B, CUP = 4;

   private enum Side { HOME, AWAY, IDLE, NO_WEEK }
   private final Emlyn game;
   private final Z80Code code;

   Competition(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   /** CALL $6259: el renglon del equipo (16 * equipo, de 8 bits); RET a call + 3. */
   int row(int call, int team) {
      code.jump(call, 0x6259);
      code.at(0x625C);
      code.jump(0x650F, 0x5C5D);
      code.jump(0x5C61, 0x6512);
      code.jump(0x5D86, call + 3);
      return Emlyn.TEAM_LIST + (team * ROW & 0xFF) & 0xFFFF;
   }

   /** $7021, updateLeagueTable: con liga (bits 0-1 de COMPETITION_TYPE), el resultado del partido (B y C goles de MATCH_TEAMS + 1 y MATCH_TEAMS) en los renglones de los dos. */
   void updateTable() {
      code.enter(0x7021);
      code.at(0x7021);
      int league = game.mem(Emlyn.COMPETITION_TYPE) & 3, goals = game.BC();
      code.at(0x7024);
      game.A(game.alu("and", league, 3));
      if (league == 0) {
         code.exit(0x7026);
         return;
      }
      code.at(0x7028);
      int teams = game.mem(Emlyn.MATCH_TEAMS) | game.mem(Emlyn.MATCH_TEAMS + 1) << 8;
      code.at(0x702D);
      int first = row(0x702E, teams & 0xFF);
      code.at(0x7033);
      int second = row(0x7034, teams >> 8);
      code.at(0x703A);
      int home = goals >> 8, away = goals & 0xFF;
      if (home == away) {
         code.at(0x7073);
         code.jump(0x7076, 0x707B);
         draw(second, home, 0x7079);
         code.at(0x707A);
         draw(first, home, -1);
         return;
      }
      int winner = first, loser = second, scored = away, conceded = home;
      if (!code.branch(0x703D, home < away)) {
         code.at(0x7042);
         winner = second;
         loser = first;
         scored = home;
         conceded = away;
      }
      code.at(0x7045);
      code.jump(0x7048, 0x7058);
      int points = tally(winner, 0x0011, conceded, scored, 0x704B);
      code.at(0x704C);
      int win = game.mem(POINTS_FOR_WIN);
      code.at(0x704F);
      int total = game.alu("add", win, game.mem(points));
      code.at(0x7050);
      game.wMem(points, total);
      code.at(0x7055);
      tally(loser, 0x0110, scored, conceded, -1);
   }

   /** $707B: el empate en un renglon (CALL $7058 con DE = 0x1010) y un punto; RET a back o sale. */
   private void draw(int row, int goals, int back) {
      code.jump(0x707B, 0x7058);
      int points = tally(row, 0x1010, goals, goals, 0x707E);
      code.at(0x707F);
      game.wMem(points, game.alu("inc", game.mem(points)));
      game.HL(points);
      if (back < 0)
         code.exit(0x7080);
      else
         code.jump(0x7080, back);
   }

   /** $7058: suma las cuentas (D al byte 15, E al 14), los goles en contra (B) y a favor (C) y rehace la diferencia; devuelve la celda de los puntos (HL - 1 al volver), RET a back o sale. */
   private int tally(int row, int counts, int against, int scored, int back) {
      int cell = row + TALLY & 0xFFFF;
      code.jump(0x705A, 0x5D7F);
      code.at(0x5D84);
      int value = game.mem(cell);
      code.jump(0x5D86, 0x705D);
      code.at(0x705E);
      game.wMem(cell, value + (counts >> 8) & 0xFF);
      cell = cell - 1 & 0xFFFF;
      code.at(0x7060);
      value = game.mem(cell);
      code.at(0x7062);
      game.wMem(cell, value + (counts & 0xFF) & 0xFF);
      cell = cell - 1 & 0xFFFF;
      code.at(0x7064);
      int conceded = game.mem(cell) + against & 0xFF;
      code.at(0x7067);
      game.wMem(cell, conceded);
      cell = cell - 1 & 0xFFFF;
      code.at(0x7069);
      int forward = game.mem(cell) + scored & 0xFF;
      code.at(0x706B);
      game.wMem(cell, forward);
      cell = cell - 1 & 0xFFFF;
      code.at(0x706E);
      int difference = game.alu("add", game.alu("sub", forward, conceded), 0x80);
      code.at(0x7070);
      game.wMem(cell, difference);
      game.A(difference);
      game.DE(conceded << 8 | counts & 0xFF);
      game.HL(cell);
      game.BC(against << 8 | scored);
      if (back < 0)
         code.exit(0x7071);
      else
         code.jump(0x7071, back);
      return cell - 1 & 0xFFFF;
   }

   /**
    * $6FB1, storeResultInFixture: los goles (B y C, al reves si el bit 7 de (IY-10)) despues del byte del partido en CURRENT_FIXTURE. En copa un empate no avanza (se repite);
    * si no, CURRENT_FIXTURE pasa al siguiente y el cuarto partido o la marca 0xFF empiezan la semana siguiente (nextWeek). Cobra su RET.
    */
   Void storeResult() {
      int b = game.B(), c = game.C();
      code.at(0x6FB1);
      int swapped = game.mem(game.IY() - 10 & 0xFFFF) & 0x80;
      if (!code.branch(0x6FB5, swapped == 0)) {
         code.at(0x6FB9);
         game.A(b);
         game.B(c);
         game.C(b);
         c = b;
         b = game.B();
      }
      code.at(0x6FBA);
      int fixture = word(Emlyn.CURRENT_FIXTURE);
      code.at(0x6FBE);
      game.wMem(fixture + 1 & 0xFFFF, c);
      code.at(0x6FC0);
      game.wMem(fixture + 2 & 0xFFFF, b);
      fixture = fixture + 3 & 0xFFFF;
      game.HL(fixture);
      code.at(0x6FC2);
      int cup = game.mem(Emlyn.COMPETITION_TYPE);
      code.at(0x6FC5);
      game.A(game.alu("and", cup, 4));
      if (!code.branch(0x6FC7, (cup & 4) == 0)) {
         code.at(0x6FCA);
         game.A(game.alu("cp", b, c));
         if (b == c) {
            code.exit(0x6FCB);
            return null;
         }
      }
      code.at(0x6FCC);
      game.wMem(Emlyn.CURRENT_FIXTURE, fixture & 0xFF);
      game.wMem(Emlyn.CURRENT_FIXTURE + 1, fixture >> 8);
      code.at(0x6FCF);
      int next = game.mem(fixture);
      code.at(0x6FD0);
      int a = game.alu("inc", next);
      code.at(0x6FD1);
      int week = game.mem(Emlyn.COMPETITION_WEEK), played = game.mem(Emlyn.COMPETITION_WEEK + 1);
      if (!code.branch(0x6FD4, a == 0)) {
         code.at(0x6FD8);
         a = game.alu("and", game.alu("inc", played), 3);
      }
      code.at(0x6FDA);
      game.A(a);
      game.HL(a << 8 | week);
      if (a != 0) {
         code.at(0x6BD3);
         game.wMem(Emlyn.COMPETITION_WEEK, week);
         game.wMem(Emlyn.COMPETITION_WEEK + 1, a);
         code.at(0x6BD6);
         return null;
      }
      code.at(0x6FDE);
      week = game.alu("inc", week);
      game.L(week);
      code.at(0x6FDF);
      game.wMem(Emlyn.COMPETITION_WEEK, week);
      game.wMem(Emlyn.COMPETITION_WEEK + 1, 0);
      code.jump(0x6FE2, 0x6BAE);
      nextWeek(week);
      return null;
   }

   /** $6BAE: la semana week: su primer partido (fixtureOfWeek, o $6A17 si no hay); en la semana 13 y la 16 arma los cruces de la copa con los ganadores; recupera la forma y deja el tipo y CURRENT_FIXTURE. */
   private void nextWeek(int week) {
      boolean found = findWeek(0x6BAF, week);
      int number = game.A(), first = game.HL();
      if (!code.branch(0x6BB2, found)) {
         code.at(0x6BB4);
         first = 0x6A17;
      }
      code.at(0x6BB7);
      game.push(first);
      code.at(0x6BB8);
      game.alu("cp", number, 0x0D);
      if (number == 0x0D) {
         code.at(0x6BD7);
         int semifinal = winners(0x6BDA, 0x7574);
         code.at(0x6BDD);
         game.push(game.AF());
         int other = winners(0x6BDE, game.HL());
         code.at(0x6BE2);
         game.B(other);
         game.AF(game.pop());
         code.at(0x6BE6);
         game.wMem(0x75CF, other);
         code.at(0x6BEA);
         game.HL(0x75D2);
         game.wMem(0x75D2, semifinal);
      } else {
         code.at(0x6BBC);
         game.alu("cp", number, 0x10);
         if (number == 0x10) {
            code.at(0x6BED);
            int last = winners(0x6BF0, 0x75CF);
            code.at(0x6BF3);
            game.HL(0x75F6);
            code.at(0x6BEA);
            game.wMem(0x75F6, last);
            code.jump(0x6BEB, 0x6BC0);
         } else
            code.at(0x6BBE);
      }
      code.at(0x6BC0);
      code.call(game::recoverSquadsFitness);
      code.at(0x6BC3);
      int fixture = game.pop();
      game.HL(fixture);
      code.at(0x6BC4);
      int type = game.mem(fixture);
      code.at(0x6BC5);
      game.A(type);
      game.wMem(Emlyn.COMPETITION_TYPE, type);
      fixture = fixture + 1 & 0xFFFF;
      code.at(0x6BC9);
      game.HL(fixture);
      game.wMem(Emlyn.CURRENT_FIXTURE, fixture & 0xFF);
      game.wMem(Emlyn.CURRENT_FIXTURE + 1, fixture >> 8);
      code.at(0x6BCC);
   }

   /** CALL $708D en call: el cruce de los ganadores de los dos partidos jugados desde fixture (3 bytes cada uno): el primero en el nibble bajo; deja HL despues. */
   private int winners(int call, int fixture) {
      code.jump(call, 0x708D);
      code.jump(0x708D, 0x7081);
      int first = winner(fixture, 0x7090);
      code.at(0x7090);
      game.B(first);
      code.jump(0x7091, 0x7081);
      int second = winner(fixture + 3 & 0xFFFF, 0x7094);
      code.jump(0x7094, 0x5C5D);
      code.at(0x5C60);
      int shifted = second << 4 & 0xFF;
      code.jump(0x5C61, 0x7097);
      code.at(0x709A);
      int pair = game.alu("xor", game.alu("and", game.alu("xor", shifted, first), 0xF0), first);
      game.A(pair);
      code.jump(0x709B, call + 3);
      return pair;
   }

   /** $7081 con el cursor en ella: el equipo que gano el partido de fixture (el byte del cruce; el nibble alto si gano el segundo, si no el byte entero); deja HL despues de los goles. */
   private int winner(int fixture, int back) {
      code.at(0x7081);
      int teams = game.mem(fixture);
      code.at(0x7082);
      int goals = game.text.loadWord(0x7083, fixture + 1 & 0xFFFF);
      game.C(teams);
      game.DE(goals);
      game.HL(fixture + 3 & 0xFFFF);
      code.at(0x7087);
      game.alu("cp", goals & 0xFF, goals >> 8);
      code.at(0x7088);
      int team = teams;
      if ((goals & 0xFF) < goals >> 8)
         team = away(0x7089, teams);
      else
         code.at(0x7089);
      game.A(team);
      code.jump(0x708C, back);
      return team;
   }

   /** CALL $6515 en call (con su +7 si es condicional): el segundo equipo del cruce, el visitante: el nibble alto. */
   private int away(int call, int teams) {
      code.jump(call, 0x6515);
      code.at(0x6519);
      int team = game.alu("and", teams >> 4 | teams << 4 & 0xF0, 0x0F);
      code.jump(0x651B, call + 3);
      return team;
   }

   /** CALL $6595 en call: la semana number de las que juega la competencia mostrada; deja HL en su renglon del fixture y A en su numero entre todas. False si no hay tantas. */
   private boolean findWeek(int call, int number) {
      code.at(call);
      game.A(number);
      code.call(game::fixtureOfWeek);
      return game.flag(64, true);
   }

   /** $65B6, SHOW RESULTS: la pantalla borrada y RESULTS en 0xFF. Por semana (BY_TEAM en 0): el titulo y los cuatro partidos; por equipo, sus partidos. Abajo, el partido a jugar. */
   void fixturesOrResults() {
      code.enter(0x65B6);
      code.at(0x65B6);
      code.call(game::clearMenuScreen);
      code.at(0x65A7);
      game.wMem(RESULTS, 0xFF);
      code.at(0x65AA);
      if (code.branch(0x65AE, game.mem(BY_TEAM) == 0)) {
         code.at(0x661E);
         code.call(0x6CAA, this::weekTitle);
         code.at(0x6621);
         code.call(0x65BD, this::weekFixtures);
         code.jump(0x6624, 0x648E);
      } else
         teamFixtures();
      game.squad.nextMatch();
   }

   private boolean results(int at) {
      code.at(at);
      return (game.mem(RESULTS) & 1) != 0;
   }

   /** $65BD: los cuatro partidos de la semana elegida, uno por renglon desde la fila 6. */
   private Void weekFixtures() {
      code.at(0x65BD);
      findWeek(0x65C0, game.mem(SHOWN_WEEK));
      code.at(0x65C7);
      game.HL(game.HL() + 1 & 0xFFFF);
      game.DE(0x0602);
      for (int left = 4; left > 0; left--) {
         game.B(left);
         code.at(0x65C9);
         code.call(game::drawFixtureLine);
         code.at(0x65CF);
         game.HL(game.HL() + 3 & 0xFFFF);
         game.D(game.D() + 1);
         code.djnz(left, 0x65D0, 0x65C9);
      }
      code.exit(0x65D2);
      return null;
   }

   /** $6661: el nombre del equipo elegido y un renglon por cada semana en la que juega, hasta que no hay mas semanas. */
   private void teamFixtures() {
      game.DE(0x0207);
      game.text.setPosition(0x6664, 0x0207);
      code.at(0x6667);
      code.call(game::locateTeamListEntry);
      code.at(0x666A);
      code.call(game::printPackedTextTrimmed);
      boolean results = results(0x666D);
      code.branch(0x6674, !results);
      code.at(0x6679);
      game.HL(results ? 0x6659 : 0x664A);
      code.call(game::printTextUntilBang);
      code.at(0x667C);
      game.E(1);
      for (int week = 1; teamWeek(week); week++)
         game.E(week + 1);
      code.jump(0x6686, 0x648E);
   }

   /** $667E: si el equipo juega esa semana, su renglon: el numero, " vs ", el rival, de local o visitante (H o A, la letra de $66B0) y el resultado si son los resultados. False si no hay tal semana. */
   private boolean teamWeek(int week) {
      code.at(0x667F);
      game.A(week);
      Side side = code.call(0x6627, () -> side(week));
      if (code.branch(0x6682, side == Side.HOME || side == Side.AWAY)) {
         code.at(0x6689);
         int fixture = game.HL(), teams = game.mem(fixture);
         code.at(0x668C);
         game.push(game.DE());
         game.push(fixture);
         game.push(game.AF());
         code.at(0x668E);
         game.A(week);
         code.call(game::printTwoDigits);
         code.at(0x6691);
         code.call(game::printVersus);
         code.at(0x6695);
         int rival = side == Side.HOME ? away(0x6696, teams) : teams & 0x0F;
         code.at(0x669B);
         game.A(rival);
         code.call(game::locateTeamRecord);
         code.at(0x669E);
         code.call(game::printPackedText);
         code.at(0x66A8);
         game.pop();
         game.wMem(0x66B0, side == Side.HOME ? 'H' : 'A');
         code.at(0x66AB);
         code.inline(game::printInlineText);
         code.at(0x66B3);
         game.HL(game.pop());
         if (!code.branch(0x66B8, !results(0x66B4))) {
            code.at(0x66BB);
            game.HL(fixture + 1 & 0xFFFF);
            code.call(game::formatFixtureScore);
            code.at(0x66BE);
            game.wMem(Emlyn.MENU_PRINT_POS, 0x1C);
            code.at(0x66C5);
            game.HL(0x66CF);
            code.call(game::printTextUntilBang);
         }
         code.at(0x66C8);
         code.call(game::printMenuNewLine);
         code.at(0x66CB);
         game.DE(game.pop());
      } else if (!code.branch(0x6684, side == Side.IDLE))
         return false;
      code.at(0x66CC);
      return true;
   }

   /** $6627: busca al equipo elegido en los cuatro partidos de esa semana; si juega deja HL en el byte del partido (local en el nibble bajo). */
   private Side side(int week) {
      if (!findWeek(0x6627, week)) {
         code.exit(0x662A);
         return Side.NO_WEEK;
      }
      code.at(0x662B);
      int team = game.mem(Emlyn.SELECTED_TEAM);
      game.C(team);
      for (int left = 4; left > 0; left--) {
         int fixture = game.HL() + 1 & 0xFFFF;
         game.B(left);
         game.HL(fixture);
         code.at(0x6631);
         if (code.branch(0x6635, (game.mem(fixture) & 0x0F) == team)) {
            code.exit(0x6649);
            return Side.HOME;
         }
         code.at(0x6637);
         if (code.branch(0x663C, away(0x6638, game.mem(fixture)) == team)) {
            code.exit(0x6649);
            return Side.AWAY;
         }
         code.at(0x663F);
         game.HL(fixture + 2 & 0xFFFF);
         code.djnz(left, 0x6640, 0x6630);
      }
      code.exit(0x6644);
      return Side.IDLE;
   }

   /** $6CAA: en la fila 2, columna 8, el titulo de la semana elegida: el primer byte de su renglon dice de que competencia es. */
   private Void weekTitle() {
      game.DE(0x0208);
      game.text.setPosition(0x6CAD, 0x0208);
      code.at(0x6CB0);
      int week = game.mem(SHOWN_WEEK);
      code.at(0x6CB4);
      game.C(week);
      game.push(game.BC());
      findWeek(0x6CB5, week);
      code.at(0x6CB8);
      int type = game.mem(game.HL());
      code.at(0x6CB9);
      game.BC(game.pop());
      code.jump(0x6CBA, 0x6CCC);
      competitionAndRound(type, week);
      return null;
   }

   /** $6CCC como entrada: el tipo de la semana en A y su numero en C. */
   void printCompetitionAndRound() {
      code.enter(0x6CCC);
      competitionAndRound(game.A(), game.C());
   }

   /** $6CCC: "ASL" y, en liga, "LEAGUE - WEEK" con el numero; en copa "CUP" y la ronda segun la semana entre todas: la 6 "QUARTER FINAL", la 13 "SEMI FINAL" y si no "FINAL". */
   private void competitionAndRound(int type, int week) {
      code.at(0x6CCC);
      game.L(type);
      word(0x6CCF, 1);
      if (!code.branch(0x6CD4, (type & CUP) != 0)) {
         word(0x6CD8, 3);
         code.at(0x6CDB);
         game.A(week);
         code.jump(0x6CDC, 0x5D6D);
         game.text.printTwoDigits();
         return;
      }
      word(0x6CE1, 2);
      findWeek(0x6CE5, week);
      int played = game.A();
      if (played != 6) {
         if (!code.branch(0x6CEE, played != 0x0D))
            word(0x6CF2, 5);
         code.at(0x6CF5);
         game.A(7);
      }
      code.exit(played == 6 ? 0x6CEA : 0x6CF7);
      game.printCompetitionWord();
   }

   /** CALL $6C9A en call: la palabra index de la tabla de $6C4E. */
   private void word(int call, int index) {
      code.at(call);
      game.A(index);
      code.call(game::printCompetitionWord);
   }

   private int word(int address) {
      return game.mem(address) | game.mem(address + 1) << 8;
   }
}
