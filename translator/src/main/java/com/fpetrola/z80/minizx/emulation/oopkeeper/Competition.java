package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * La liga: el renglon de cada equipo en TEAM_LIST ($7602, 16 bytes: el nombre empaquetado de 15 letras y la tabla). La tabla, desde el byte 10: puntos, diferencia de gol + 0x80,
 * goles a favor, goles en contra, y dos bytes de cuentas de a nibble (jugados y ganados, empatados y perdidos).
 */
class Competition {
   private static final int ROW = 16, POINTS_FOR_WIN = 0x5C1D, TALLY = 15;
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
      code.jump(0x625F, 0x650F);
      code.jump(0x650F, 0x5C5D);
      code.jump(0x5C61, 0x6512);
      code.jump(0x6512, 0x5D7F);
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
         code.jump(0x703B, 0x7072);
         code.at(0x7073);
         code.jump(0x7076, 0x707B);
         draw(second, home, 0x7079);
         code.at(0x707A);
         draw(first, home, -1);
         return;
      }
      int winner = first, loser = second, scored = away, conceded = home;
      if (home < away)
         code.jump(0x703D, 0x7043);
      else {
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
}
