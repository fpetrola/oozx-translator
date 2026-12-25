package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * La competencia: el partido que se arma y su resultado, el fixture y la liga, con el renglon de cada equipo en TEAM_LIST ($7602, 16 bytes: el nombre empaquetado de 15 letras y la tabla). La tabla, desde el byte 10: puntos, diferencia de gol + 0x80,
 * goles a favor, goles en contra, y dos bytes de cuentas de a nibble (jugados y ganados, empatados y perdidos).
 */
class Competition {
   private static final int ROW = 16, POINTS_FOR_WIN = 0x5C1D, TALLY = 15;
   private static final int RESULTS = 0x5C2E, BY_TEAM = 0x7D5A, SHOWN_WEEK = 0x7D5B, CUP = 4;
   private static final int FRIENDLY_ARRANGED = 0x5C34, MATCH_STARTED = 0x5C31, SIDES = 0x5C30, KICKOFF = 0x5C32, KICKOFF_OPTION = 0x7D59, COMPUTER = 0x5C6C;
   private static final int MODES = 0x5C7B, TWO_HUMANS_TOGETHER = 0x7D55, KICK_DIRECTIONS = 0x7FE0, OPTION_COUNT = 11, NAME_LETTERS = 15;

   private enum Side { HOME, AWAY, IDLE, NO_WEEK }
   private final Emlyn game;
   private final Z80Code code;

   Competition(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   /**
    * $6E5C, prepareMatch: arma el partido del menu. Los dos equipos salen del partido arreglado (nibble alto el local); los que maneja un humano dan HUMAN_TEAMS, el modo
    * y, si solo el local es humano, se dan vuelta. Copia los nombres, las 11 opciones (con sus ajustes) y los planteles.
    */
   void prepareMatch() {
      code.enter(0x6E5C);
      code.jump(0x6E5C, 0x64AE);
      int fixture = game.cells.get16(Emlyn.CURRENT_FIXTURE);
      if (friendly(0x64B1)) {
         code.at(0x64B5);
         fixture = Emlyn.FRIENDLY_FIXTURE;
         code.jump(0x64B8, 0x6E5F);
      } else
         code.jump(0x64B4, 0x6E5F);
      code.at(0x6E5F);
      int away = game.mem(fixture) & 0x0F;
      code.at(0x6E63);
      int home = game.mem(fixture) >> 4;
      code.jump(0x6E64, 0x6515);
      code.jump(0x651B, 0x6E67);
      code.at(0x6E69);
      game.HL(fixture);
      game.E(0);
      game.BC(home << 8 | away);
      int humans = humanManaged(0x6E6A, home) ? 2 : 0;
      code.at(0x6E6F);
      game.E(humans >> 1);
      humans |= humanManaged(0x6E70, away) ? 1 : 0;
      game.cells.set(Emlyn.HUMAN_TEAMS, humans);
      int sides = humans, first = away, second = home;
      code.at(0x6E79);
      if (!code.branch(0x6E7B, humans != 2)) {
         code.at(0x6E81);
         sides |= 0x80;
         first = home;
         second = away;
      }
      game.cells.set(SIDES, sides);
      game.cells.set(Emlyn.MATCH_TEAMS, first);
      game.wMem(Emlyn.MATCH_TEAMS + 1, second);
      code.jump(0x6E89, 0x6EDD);
      storeGameMode(sides);
      code.at(0x6E90);
      int names = game.text.unpack(teamRecord(0x6E91, first), Emlyn.MATCH_TEAM_NAMES, NAME_LETTERS, 0x6E97);
      code.at(0x6E98);
      game.text.unpack(teamRecord(0x6E99, second), names, NAME_LETTERS, 0x6E9F);
      game.HL(Emlyn.OPTION_VALUES);
      game.DE(Emlyn.OPTION_PRACTISE);
      game.BC(OPTION_COUNT);
      code.at(0x6EA8);
      game.ldir(0x6EA8);
      code.at(0x6EAB);
      int skills = ~game.mem(Emlyn.OPTION_INDIVIDUAL_SKILLS) & 0xFF;
      if (friendly(0x6EAD)) {
         code.at(0x6EB2);
         skills = 0;
      } else
         code.jump(0x6EB0, 0x6EB3);
      code.at(0x6EB3);
      game.wMem(Emlyn.OPTION_INDIVIDUAL_SKILLS, skills);
      code.jump(0x6EB5, 0x6DBC);
      game.squad.copyToMatch(second << 8 | first, 0x6EB8);
      code.at(0x6EBB);
      game.wMem(KICK_DIRECTIONS, game.mem(KICK_DIRECTIONS) - 1 & 0xFF);
      code.at(0x6EBC);
      game.wMem(KICK_DIRECTIONS, rotateRight(game.mem(KICK_DIRECTIONS)));
      code.at(0x6EBE);
      game.wMem(KICK_DIRECTIONS, rotateRight(game.mem(KICK_DIRECTIONS)));
      code.at(0x6EC1);
      int minutes = rotateRight(doubleMinutes(game.mem(Emlyn.OPTION_HALF_LENGTH)));
      code.at(0x6EC6);
      game.wMem(Emlyn.OPTION_HALF_LENGTH, minutes);
      game.HL(Emlyn.OPTION_HALF_LENGTH);
      int cup = game.cells.get(Emlyn.COMPETITION_TYPE) & 4;
      game.A(cup);
      if (!code.branch(0x6ECC, cup != 0)) {
         game.cells.set(Emlyn.OPTION_EXTRA_TIME, 0);
      }
      if ((game.cells.get(MATCH_STARTED) & 1) != 0) {
         code.exit(0x6ED5);
         return;
      }
      int kickoff = game.cells.get(KICKOFF_OPTION);
      game.cells.set(KICKOFF, kickoff);
      game.A(kickoff);
      code.exit(0x6EDC);
   }

   /**
    * $6E11, handleMatchResult: la vuelta del partido, con E = como termino y BC = los goles. Abandonado (o practica) no anota nada; si no es amistoso pasa la energia al FIT,
    * los goles al plantel y completa los suplentes 12 y 14. E = 1 lo deja empezado; terminado y no amistoso: tabla, resultado en la lista, partidos jugados. Vuelve al menu ($5F84).
    */
   void matchResult() {
      code.enter(0x6E11);
      int ended = game.cells.get(Emlyn.OPTION_PRACTISE) | game.E(), goals = game.BC();
      code.at(0x6E15);
      game.A(game.alu("add", ended, ended));
      if (code.branch(0x6E16, (ended & 0x80) != 0)) {
         abandon();
         return;
      }
      code.at(0x6E19);
      if (!code.branch(0x6E1D, friendly(0x6E1A))) {
         if (game.squad.individualSkills(0x6E1F)) {
            code.jump(0x6E22, 0x6FF8);
            game.squad.restKeepers();
            code.jump(0x7004, 0x700C);
            game.squad.forBothTeams(Squad.Step.FITNESS_BACK, 0x6E25);
         } else
            code.at(0x6E22);
         code.jump(0x6E25, 0x7006);
         game.HL(Emlyn.PLAYER_GOALS);
         code.at(0x7009);
         game.squad.forBothTeams(Squad.Step.GOALS, 0x6E28);
         code.jump(0x6E2B, 0x700C);
         game.squad.forBothTeams(Squad.Step.SUBSTITUTES, 0x6E2E);
      }
      code.at(0x6E2F);
      game.BC(goals);
      game.A(game.alu("add", ended, ended));
      if ((ended << 1 & 0xFF) != 0) {
         code.at(0x6E32);
         game.wMem(MATCH_STARTED, game.mem(MATCH_STARTED) | 1);
         code.at(0x6E59);
         return;
      }
      code.jump(0x6E30, 0x6E38);
      if (code.branch(0x6E3B, friendly(0x6E38))) {
         abandon();
         return;
      }
      code.at(0x6E3D);
      int week = game.mem(Emlyn.COMPETITION_WEEK);
      code.at(0x6E40);
      game.wMem(SHOWN_WEEK, week);
      game.BC(goals);
      code.at(0x6E44);
      code.call(this::updateTable);
      game.BC(goals);
      code.at(0x6E48);
      code.call(0x6FB1, this::storeResult);
      code.jump(0x6E4B, 0x6FE5);
      code.jump(0x6FE8, 0x700C);
      game.squad.forBothTeams(Squad.Step.MATCHES, 0x6E4E);
      code.jump(0x6E4E, 0x7143);
      code.at(0x7144);
      game.A(game.alu("xor", 0, 0));
      game.wMem(BY_TEAM, 0);
      code.at(0x7147);
      currentScreen(0x65B6, 0x6E51);
      code.at(0x6E59);
   }

   /** $6E53: sin anotar nada, el menu vuelve a la pantalla de $5CC0. */
   private void abandon() {
      code.at(0x6E53);
      code.jump(0x6E56, 0x714A);
      currentScreen(0x5CC0, 0x6E59);
      code.at(0x6E59);
   }

   /** $714A: CURRENT_SCREEN = screen, sin amistoso arreglado ni partido empezado. */
   private void currentScreen(int screen, int back) {
      game.HL(screen);
      game.cells.set(Emlyn.CURRENT_SCREEN, screen & 0xFF);
      game.wMem(Emlyn.CURRENT_SCREEN + 1, screen >> 8);
      game.cells.set(FRIENDLY_ARRANGED, 0);
      game.cells.set(MATCH_STARTED, 0);
      code.jump(0x7155, back);
   }

   private static int rotateRight(int value) {
      return value >> 1 | (value & 1) << 7;
   }

   /** CALL $6B2E: bit 0 de FRIENDLY_ARRANGED; vuelve con el cursor despues del CALL. */
   private boolean friendly(int call) {
      code.jump(call, 0x6B2E);
      int flags = game.cells.get(FRIENDLY_ARRANGED);
      game.bit(0, flags);
      boolean arranged = (flags & 1) != 0;
      code.jump(0x6B32, call + 3);
      return arranged;
   }

   /** CALL $6CF9: quien maneja el equipo no es "COMPUTER" (las 8 letras de PLAYED_BY_NAMES contra $5C6C). Entre los EXX el juego principal queda como en el original. */
   private boolean humanManaged(int call, int team) {
      code.jump(call, 0x6CF9);
      code.at(0x6CF9);
      game.exx();
      int name = game.squad.managerName(0x6CFA, team), same = 0;
      code.at(0x6D00);
      code.jump(0x6D02, 0x7414);
      for (; ; ) {
         code.at(0x7414);
         int letter = game.mem(COMPUTER + same);
         code.at(0x7415);
         if (letter != game.mem(name + same & 0xFFFF)) {
            code.jump(0x7416, 0x6D05);
            break;
         }
         code.at(0x7418);
         same++;
         if (same < 8)
            code.jump(0x7419, 0x7414);
         else {
            code.at(0x7419);
            code.jump(0x741B, 0x6D05);
            break;
         }
      }
      code.at(0x6D05);
      game.HL(name + same & 0xFFFF);
      game.DE(COMPUTER + same);
      game.BC((8 - same) << 8 | game.C());
      game.exx();
      if (same == 8) {
         code.jump(0x6D06, call + 3);
         return false;
      }
      code.at(0x6D07);
      code.jump(0x6D08, call + 3);
      return true;
   }

   /** CALL $6EDD ya cobrado: OPTION_GAME_MODE = la tabla $5C7B por los lados (2 se filtra con la opcion de dos humanos juntos). */
   private void storeGameMode(int sides) {
      code.at(0x6EE0);
      int index = sides & game.mem(MODES);
      code.jump(0x6EE1, 0x5D7F);
      code.at(0x5D84);
      int mode = game.mem(MODES + index);
      code.jump(0x5D86, 0x6EE4);
      if (!code.branch(0x6EE6, mode != 2)) {
         code.at(0x6EEB);
         mode &= game.mem(TWO_HUMANS_TOGETHER);
      }
      game.cells.set(Emlyn.OPTION_GAME_MODE, mode);
      code.jump(0x6EEF, 0x6E8C);
   }

   /** CALL $6259 y el CALL $634D que lo sigue, hasta su LD B,C: el renglon del equipo en TEAM_LIST. */
   private int teamRecord(int call, int team) {
      int row = row(call, team);
      code.jump(call + 3, 0x634D);
      code.at(0x634D);
      return row;
   }

   /** CALL $6215 ya cobrado hasta el LD A: la duracion de la opcion en minutos * 2 (hasta 9, el doble; desde 10, 10 * (n - 8)). */
   private int doubleMinutes(int length) {
      code.jump(0x6EC2, 0x6215);
      if (length < 10) {
         code.at(0x6217);
         code.at(0x6219);
         code.jump(0x621A, 0x6EC5);
         return length * 2 & 0xFF;
      }
      code.at(0x621E);
      int b = length - 8 & 0xFF;
      for (int left = b; ; ) {
         code.at(0x621F);
         left = left - 1 & 0xFF;
         if (left != 0)
            code.jump(0x6221, 0x621F);
         else {
            code.at(0x6221);
            break;
         }
      }
      game.B(0);
      code.jump(0x6223, 0x6EC5);
      return 10 * b & 0xFF;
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
   private Void storeResult() {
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
