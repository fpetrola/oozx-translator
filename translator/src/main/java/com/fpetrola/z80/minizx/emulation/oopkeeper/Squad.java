package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * Los planteles de los 8 equipos del menu: por equipo, 16 nombres empaquetados de 8 bytes (SQUADS, $76CA + 0xD0 * equipo) y cinco arreglos de 16 bytes desde SQUAD_SKILLS
 * ($774A + 0xD0 * equipo): habilidad, FIT, MAT, GLS y el puesto en la formacion (1 a 11). select() deja los punteros del equipo en $6A19 (nombres) y $6A1B-$6A23 (arreglos).
 * copyToMatch() ($6DBC) arma las fichas del partido: 11 de 13 bytes (nombre y habilidad) desde PLAYER_RECORDS y desde $7F0F, y la energia de cada una ($7FB4, $7FBF).
 * El original usa EXX: el juego alternativo se compara en cada fin de cuadro, por eso en cada EXX el juego principal queda como en el original (exx()).
 */
class Squad {
   private static final int NAMES = 0x6A19, ARRAYS = 0x6A1B, FITNESS = 0x6A1D, MATCHES = 0x6A1F, GOALS = 0x6A21, LINEUP = 0x6A23, ARRAYS_END = 0x6A25, ARRAY_OPERAND = 0x6D6E;
   private static final int SECOND_RECORDS = 0x7F0F, SECOND_ENERGIES = 0x7FBF, ENERGY_LIMITS = 0xBB68, PLAYERS = 11, NAME_LENGTH = 12, RECORD_LENGTH = 13, FULL_ENERGY = 99;
   private static final int SUBSTITUTIONS_ONLY = 0x6A27, BLOCK = 0xD0, FIRST_PLAYER_ROW = 5, BENCH = 12, SUBSTITUTIONS_OPTION = 0x7D59;
   private static final int ROW = -27, REDRAW = -17, HELD = -15, LIMITED = -9, SUBSTITUTIONS_LEFT = -8, LIMITS = 0x6859, CURSOR = 0x6862, POLL = 0x6865, DONE = -1;
   private final Emlyn game;
   private final Z80Code code;

   Squad(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   /** CALL $BF11 en call: cada medio minuto del reloj se cansan los 22. */
   void tire(int call) {
      code.at(call);
      code.call(() -> {
         code.enter(0xBF11);
         int seconds = game.cells.get(Emlyn.CLOCK_SECONDS);
         if (!code.branch(0xBF15, seconds == 0) && seconds != 30) {
            code.exit(0xBF19);
            return;
         }
         for (int number = 10; number >= 0; number--) {
            drain(0xBF1C, new Entity.Identity(number));
            drain(0xBF21, new Entity.Identity(number | 0x80));
            code.branch(0xBF27, number > 0);
         }
         code.exit(0xBF2A);
      });
   }

   void drain(int call, Entity.Identity player) {
      code.at(call);
      code.call(() -> drain(player));
   }

   /** Su lugar entre los 22: los 11 del primer equipo y despues los del otro. */
   private int slot(Entity.Identity firstTeam, Entity.Identity player, int jump) {
      int slot = firstTeam.code() ^ player.code();
      return code.branch(jump, slot < 0x80) ? slot : slot + 0x8B & 0xFF;
   }

   /** $BB2A: la ficha de ese jugador en PLAYER_RECORDS: el nombre y, detras, su habilidad. */
   int record(Entity.Identity player) {
      code.enter(0xBB2A);
      int slot = slot(game.match.firstTeam(), player, 0xBB2F);
      code.push(0xBB37);
      code.push(0xBB39);
      code.pop(0xBB3B);
      code.pop(0xBB3E);
      code.exit(0xBB44);
      return Emlyn.PLAYER_RECORDS + slot * RECORD_LENGTH;
   }

   int skills(int call, Entity.Identity player) {
      code.at(call);
      return game.mem(code.call(0xBB2A, () -> record(player)) + NAME_LENGTH);
   }

   /** $BAF6: cuantos de los limites de energia de $BB68 no alcanza: 0 descansado, 4 agotado. */
   int tiredness(Player player) {
      int slot = slot(game.match.firstTeam(), player.identity(0xBAF9), 0xBAFC);
      code.at(0xBB06);
      int energy = game.mem(Emlyn.PLAYER_ENERGY_HIGH + slot), below = 5;
      do {
         code.at(0xBB0E);
         below--;
      } while (code.branch(0xBB0F, energy >= game.mem(ENERGY_LIMITS + below & 0xFFFF)));
      return below;
   }

   /** $BB79: ese jugador pierde ENERGY_DRAIN de energia, hasta 0. */
   private void drain(Entity.Identity identity) {
      code.enter(0xBB79);
      code.push(0xBB79);
      int player = slot(game.match.firstTeam(), identity, 0xBB7F);
      code.at(0xBB8B);
      int lowCell = Emlyn.PLAYER_ENERGY_LOW + player & 0xFFFF, low = game.mem(lowCell);
      code.push(0xBB8C);
      code.at(0xBB91);
      int energy = game.mem(Emlyn.PLAYER_ENERGY_HIGH + player) << 8 | low;
      code.push(0xBB93);
      energy -= game.cells.get16(Emlyn.ENERGY_DRAIN);
      if (!code.branch(0xBB9C, energy >= 0))
         energy = 0;
      code.pop(0xBBA2);
      code.at(0xBBA3);
      game.wMem(Emlyn.PLAYER_ENERGY_HIGH + player, energy >> 8);
      code.pop(0xBBA4);
      code.at(0xBBA5);
      game.wMem(lowCell, energy & 0xFF);
      code.pop(0xBBA6);
      code.exit(0xBBA7);
   }

   /** $6FFD: los dos arqueros no se cansan. */
   void restKeepers() {
      code.at(0x6FFD);
      game.wMem(Emlyn.PLAYER_ENERGY_HIGH, FULL_ENERGY);
      code.at(0x6FFE);
      game.wMem(SECOND_ENERGIES, FULL_ENERGY);
      game.HL(Emlyn.PLAYER_ENERGY_HIGH);
   }

   /** CALL $6DBC ya cobrado: C = primer equipo, B = segundo; RET a back. */
   void copyToMatch(int teams, int back) {
      code.at(0x6DC1);
      code.jump(0x6DC4, 0x6DCF);
      copyTeam(teams & 0xFF, Emlyn.PLAYER_RECORDS, Emlyn.PLAYER_ENERGY_HIGH, teams, 0x6DC7);
      code.at(0x6DCC);
      copyTeam(teams >> 8, SECOND_RECORDS, SECOND_ENERGIES, teams, back);
   }

   private void copyTeam(int team, int records, int energies, int teams, int back) {
      code.jump(0x6DCF, 0x6D96);
      select(team, records, energies, teams, 0x6DD2);
      code.at(0x6DD2);
      code.jump(0x6DD3, 0x6D1C);
      copyLineup(records);
      code.at(0x6DD6);
      code.jump(0x6DD7, 0x6D5B);
      copyEnergies(energies, teams & 0xFF, back);
   }

   /** $6D96: el equipo elegido y sus punteros; hl, de y bc son el juego principal del llamador, que pasa al alternativo. */
   private void select(int team, int hl, int de, int bc, int back) {
      code.at(0x6D96);
      game.wMem(Emlyn.SELECTED_TEAM, team);
      code.at(0x6D99);
      exx(hl, de, bc);
      code.jump(0x6D9A, 0x6262);
      int names = blockOf(Emlyn.SQUADS, 0x6D9D);
      code.at(0x6D9D);
      game.wMem(NAMES, names & 0xFF);
      game.wMem(NAMES + 1, names >> 8);
      code.at(0x6DA0);
      code.jump(0x6DA3, 0x6265);
      int array = blockOf(Emlyn.SQUAD_SKILLS, 0x6DA6);
      code.at(0x6DA9);
      for (int pointer = ARRAYS, b = 5; ; pointer += 2, array = array + 0x10 & 0xFFFF) {
         code.at(0x6DAD);
         code.jump(0x6DAE, 0x5DA3);
         code.at(0x5DA3);
         game.wMem(pointer, array & 0xFF);
         code.at(0x5DA5);
         game.wMem(pointer + 1, array >> 8);
         code.jump(0x5DA7, 0x6DB1);
         code.at(0x6DB7);
         if (--b != 0)
            code.jump(0x6DB8, 0x6DAC);
         else {
            code.at(0x6DBA);
            exx(array + 0x10 & 0xFFFF, ARRAYS_END, 0x0010);
            code.jump(0x6DBB, back);
            return;
         }
      }
   }

   /** $6262 o $6265 hasta su RET a back: base + 0xD0 * SELECTED_TEAM. */
   private int blockOf(int base, int back) {
      code.at(0x6265);
      int team = game.mem(Emlyn.SELECTED_TEAM);
      if (team == 0) {
         code.jump(0x6269, back);
         return base;
      }
      code.at(0x626B);
      for (int left = team; ; ) {
         code.at(0x626F);
         base = base + 0xD0 & 0xFFFF;
         if (!code.branch(0x6270, --left != 0)) {
            code.at(0x6272);
            code.jump(0x6273, back);
            return base;
         }
      }
   }

   /** $6D1C: las 11 fichas, 12 letras del nombre y la habilidad (0 sin habilidades individuales), de los jugadores en los puestos 1 a 11. */
   private void copyLineup(int records) {
      for (int position = 1; position <= PLAYERS; position++, records += NAME_LENGTH + 1) {
         code.at(0x6D1E);
         int player = lineupPlayer(0x6D1F, position);
         code.at(0x6D24);
         int names = word(NAMES);
         code.jump(0x6D27, 0x6434);
         code.jump(0x5D86, 0x6D2A);
         code.at(0x6D2A);
         code.jump(0x6D2C, 0x633F);
         game.text.unpackToBuffer(names + (player << 3 & 0xFF) & 0xFFFF, NAME_LENGTH, 0x6D2F);
         game.HL(Emlyn.TEXT_BUFFER);
         game.DE(records);
         game.BC(NAME_LENGTH);
         code.at(0x6D34);
         game.ldir(0x6D34);
         code.at(0x6D38);
         exx(records + NAME_LENGTH & 0xFFFF, Emlyn.TEXT_BUFFER + NAME_LENGTH, 0);
         code.at(0x6D39);
         int skill = word(ARRAYS) + player & 0xFFFF;
         code.jump(0x6D3C, 0x5D7F);
         code.at(0x5D84);
         int value = game.mem(skill);
         code.jump(0x5D86, 0x6D3F);
         code.at(0x6D3F);
         exx(skill, ARRAYS_END, 0x0010);
         if (!code.branch(0x6D43, individualSkills(0x6D40))) {
            code.at(0x6D45);
            value = 0;
         }
         code.at(0x6D46);
         game.wMem(records + NAME_LENGTH & 0xFFFF, value);
         code.at(0x6D48);
         if (position < PLAYERS)
            code.jump(0x6D49, 0x6D1E);
         else
            code.at(0x6D49);
      }
      code.jump(0x6D4B, 0x6DD6);
   }

   /** CALL $6D09: el jugador (indice de 8 bits) cuyo puesto es position; busca sin tope desde el arreglo de la formacion. */
   private int lineupPlayer(int call, int position) {
      code.jump(call, 0x6D09);
      code.at(0x6D0D);
      int lineup = word(LINEUP);
      code.at(0x6D10);
      for (int player = 0; ; player++) {
         code.at(0x6D12);
         if (code.branch(0x6D13, game.mem(lineup + player & 0xFFFF) == position)) {
            code.at(0x6D1A);
            code.jump(0x6D1B, call + 3);
            return player & 0xFF;
         }
         code.at(0x6D16);
         code.jump(0x6D17, 0x6D12);
      }
   }

   /** CALL $6D8E: BIT 0 de OPTION_INDIVIDUAL_SKILLS. */
   boolean individualSkills(int call) {
      code.jump(call, 0x6D8E);
      code.at(0x6D92);
      boolean on = (game.mem(Emlyn.OPTION_INDIVIDUAL_SKILLS) & 1) != 0;
      code.at(0x6D94);
      code.jump(0x6D95, call + 3);
      return on;
   }

   /** Lo que hace $6D62 en cada puesto (la rutina de IX), con la celda del partido (HL, que avanza) y la del arreglo del plantel del jugador en ese puesto. */
   enum Each {
      FITNESS_OR_FULL(0x6D85), COPY_BACK(0x6D7C), ADD_AND_CLEAR(0x6D7F), COUNT(0x6FF4);
      final int routine;

      Each(int routine) {
         this.routine = routine;
      }
   }

   /** Lo que forBothTeams() hace con cada equipo (la rutina de DE). */
   enum Step {
      FITNESS_BACK(0x6D55), GOALS(0x6D4C), MATCHES(0x6FEA), SUBSTITUTES(0x70C2);
      final int routine;

      Step(int routine) {
         this.routine = routine;
      }
   }

   /** $6D5B: la energia de las 11 fichas, su FIT o 99 sin habilidades individuales. */
   private void copyEnergies(int energies, int c, int back) {
      code.at(0x6D5B);
      game.IX(Each.FITNESS_OR_FULL.routine);
      code.at(0x6D5F);
      forEachPlayer(FITNESS, Each.FITNESS_OR_FULL, energies, c, back);
   }

   /** $6D62: el arreglo cuyo puntero esta en arrayCell va al operando de $6D6D; termina en el RET de $6D7B con los registros del original. */
   private void forEachPlayer(int arrayCell, Each each, int hl, int c, int back) {
      code.at(0x6D62);
      game.wMem(ARRAY_OPERAND, arrayCell & 0xFF);
      game.wMem(ARRAY_OPERAND + 1, arrayCell >> 8);
      code.at(0x6D66);
      int cell = 0, value = 0;
      for (int position = 1; position <= PLAYERS; position++, hl = hl + 1 & 0xFFFF) {
         code.at(0x6D68);
         int player = lineupPlayer(0x6D69, position);
         code.at(0x6D6D);
         cell = word(word(ARRAY_OPERAND)) + player & 0xFFFF;
         code.jump(0x6D70, 0x5D7F);
         code.at(0x5D84);
         value = game.mem(cell);
         code.jump(0x5D86, 0x6D73);
         code.at(0x6D73);
         code.jump(0x6D74, 0x03F4);
         code.jump(0x03F4, each.routine);
         value = apply(each, hl, cell, value);
         code.at(0x6D78);
         if (position < PLAYERS)
            code.jump(0x6D79, 0x6D68);
         else
            code.at(0x6D79);
      }
      game.HL(hl);
      game.DE(cell);
      game.BC(c);
      game.A(value);
      code.jump(0x6D7B, back);
   }

   /** La rutina de IX hasta su RET a $6D77; devuelve A. */
   private int apply(Each each, int match, int squad, int value) {
      switch (each) {
         case FITNESS_OR_FULL -> {
            if (!code.branch(0x6D88, individualSkills(0x6D85))) {
               code.at(0x6D8A);
               value = FULL_ENERGY;
            }
            code.at(0x6D8C);
            game.wMem(match, value);
            code.jump(0x6D8D, 0x6D77);
         }
         case COPY_BACK -> {
            code.at(0x6D7C);
            value = game.mem(match);
            code.at(0x6D7D);
            game.wMem(squad, value);
            code.jump(0x6D7E, 0x6D77);
         }
         case ADD_AND_CLEAR -> {
            code.at(0x6D7F);
            value = game.mem(squad);
            code.at(0x6D80);
            value = value + game.mem(match) & 0xFF;
            code.at(0x6D81);
            game.wMem(squad, value);
            code.at(0x6D83);
            game.wMem(match, 0);
            value = 0;
            code.jump(0x6D84, 0x6D77);
         }
         case COUNT -> {
            code.at(0x6FF4);
            value = game.mem(squad) + 1 & 0xFF;
            code.at(0x6FF6);
            game.wMem(squad, value);
            code.jump(0x6FF7, 0x6D77);
         }
      }
      return value;
   }

   /** $700C: step con los dos equipos del partido (MATCH_TEAMS), cada uno elegido con select(); el segundo vuelve a back. */
   void forBothTeams(Step step, int back) {
      code.at(0x700C);
      int teams = word(Emlyn.MATCH_TEAMS);
      code.at(0x7010);
      code.jump(0x7011, 0x6D96);
      select(teams & 0xFF, game.HL(), step.routine, teams, 0x7014);
      code.at(0x7015);
      code.jump(0x7016, 0x701F);
      code.at(0x701F);
      code.jump(0x7020, step.routine);
      run(step, teams, 0x7019);
      code.at(0x701B);
      code.jump(0x701C, 0x6D96);
      select(teams >> 8, game.HL(), step.routine, teams, 0x701F);
      code.at(0x701F);
      code.jump(0x7020, step.routine);
      run(step, teams, back);
   }

   private void run(Step step, int teams, int back) {
      switch (step) {
         case FITNESS_BACK -> {
            code.at(0x6D55);
            game.IX(Each.COPY_BACK.routine);
            code.at(0x6D5F);
            forEachPlayer(FITNESS, Each.COPY_BACK, game.HL(), teams & 0xFF, back);
         }
         case GOALS -> {
            code.at(0x6D4F);
            game.IX(Each.ADD_AND_CLEAR.routine);
            code.jump(0x6D53, 0x6D62);
            forEachPlayer(GOALS, Each.ADD_AND_CLEAR, game.HL(), teams & 0xFF, back);
         }
         case MATCHES -> {
            code.at(0x6FED);
            game.IX(Each.COUNT.routine);
            code.jump(0x6FF1, 0x6D62);
            forEachPlayer(MATCHES, Each.COUNT, game.HL(), teams & 0xFF, back);
         }
         case SUBSTITUTES -> {
            code.at(0x70C2);
            int lineup = word(LINEUP);
            code.at(0x70C6);
            code.jump(0x70C8, 0x70B3);
            ensureNumber(lineup, 12, 0x70CB);
            code.at(0x70CC);
            code.jump(0x70CE, 0x70B3);
            ensureNumber(lineup, 14, back);
         }
      }
   }

   /** $70B3: si ninguno de los 16 tiene ese numero, se lo da al ultimo 0 antes (buscando hacia atras sin tope). */
   private void ensureNumber(int lineup, int number, int back) {
      code.at(0x70B3);
      int hl = lineup;
      for (int b = 16; ; hl = hl + 1 & 0xFFFF) {
         code.at(0x70B5);
         if (game.mem(hl) == number) {
            game.HL(hl);
            game.A(number);
            game.BC(b << 8 | game.C());
            code.jump(0x70B6, back);
            return;
         }
         code.at(0x70B7);
         if (--b != 0)
            code.jump(0x70B8, 0x70B5);
         else {
            code.at(0x70B8);
            break;
         }
      }
      hl = hl + 1 & 0xFFFF;
      code.at(0x70BB);
      for (; ; ) {
         code.at(0x70BC);
         hl = hl - 1 & 0xFFFF;
         code.at(0x70BD);
         if (game.mem(hl) == 0)
            break;
      }
      code.at(0x70BE);
      code.at(0x70C0);
      game.wMem(hl, number);
      game.HL(hl);
      game.BC(number << 8 | game.C());
      game.A(0);
      code.jump(0x70C1, back);
   }

   /** $709C: el FIT de los 128 jugadores se recupera hacia 100: FIT / 2 + 50. */
   void recoverFitness() {
      code.enter(0x709C);
      code.at(0x709F);
      int hl = Emlyn.SQUAD_SKILLS + 0x10, fitness = 0;
      for (int team = 0; team < 8; team++, hl = hl + 0xC0 & 0xFFFF) {
         code.at(0x70A3);
         for (int player = 0; player < 16; player++, hl++) {
            code.at(0x70A5);
            fitness = game.mem(hl) >> 1;
            code.at(0x70AA);
            game.wMem(hl, fitness + 0x32 & 0xFF);
            code.at(0x70AB);
            if (player < 15)
               code.jump(0x70AC, 0x70A5);
            else
               code.at(0x70AC);
         }
         code.at(0x70AF);
         if (team < 7)
            code.jump(0x70B0, 0x70A2);
         else
            code.at(0x70B0);
      }
      game.A(game.alu("add", fitness, 0x32));
      game.alu("add16", hl - 0xC0 & 0xFFFF, 0xC0);
      game.HL(hl);
      game.BC(0x00C0);
      code.exit(0x70B2);
   }

   /** CALL $6431 en call: el nombre de quien maneja el equipo (PLAYED_BY_NAMES, 8 bytes por equipo; "COMPUTER" es la computadora). */
   int managerName(int call, int team) {
      code.jump(call, 0x6431);
      return entry(Emlyn.PLAYED_BY_NAMES, team, call + 3);
   }

   /** $6434 hasta su RET a back: HL = base + 8 * index (de 8 bits) y A su primer byte. */
   private int entry(int base, int index, int back) {
      code.jump(0x6437, 0x5D7F);
      int address = base + (index << 3 & 0xFF) & 0xFFFF;
      code.at(0x5D84);
      game.A(game.mem(address));
      game.HL(address);
      code.jump(0x5D86, back);
      return address;
   }

   /** $640A, showPlayersScreen: los 16 nombres del plantel de SELECTED_TEAM, el nombre del equipo, "Played by:" con quien lo maneja, el titulo y el partido a jugar. */
   void showPlayers() {
      code.enter(0x640A);
      players();
   }

   private Void players() {
      code.at(0x640A);
      code.call(game::clearMenuScreen);
      code.jump(0x640D, 0x6262);
      game.HL(blockOf(Emlyn.SQUADS, 0x6410));
      game.A(0);
      code.at(0x6413);
      game.DE(0x0500);
      game.BC(0x100C);
      code.at(0x6416);
      code.call(game::drawPackedColumn);
      code.at(0x6419);
      game.wMem(iy(ROW), 2);
      code.at(0x641D);
      code.call(game::locateTeamListEntry);
      code.at(0x6420);
      code.call(game::printPackedText);
      code.at(0x6423);
      code.call(game::printPlayedByLabel);
      code.at(0x6426);
      int team = game.mem(Emlyn.SELECTED_TEAM);
      managerName(0x6429, team);
      code.at(0x642C);
      code.call(game::printPackedName);
      code.jump(0x642F, 0x648E);
      return nextMatch();
   }

   /** $6485, SHOW TEAMS: teams queda como pantalla en curso. */
   void showTeams() {
      code.enter(0x6485);
      current(0x6485);
      teams();
   }

   /** $6488: los equipos con quien los maneja, "Played by:" y el partido a jugar. */
   void teams() {
      code.enter(0x6488);
      code.at(0x6488);
      code.call(game::showTeamsAndManagersScreen);
      code.at(0x648B);
      code.call(game::printPlayedByLabel);
      nextMatch();
   }

   /** $648E: "NEXT MATCH", el titulo del partido a jugar y sus dos equipos. */
   Void nextMatch() {
      code.enter(0x648E);
      code.at(0x648E);
      code.inline(game::printInlineTextAt);
      code.at(0x64A2);
      code.call(game::printMatchTitle);
      code.at(0x64A5);
      code.call(game::currentFixturePointer);
      code.at(0x64A8);
      code.call(game::drawFixtureIfSet);
      code.jump(0x64AB, 0x5CCC);
      game.text.normal(-1);
      return null;
   }

   /** $67B6 como entrada. */
   void showEditTeam() {
      code.enter(0x67B6);
      editScreen();
   }

   /** $67B6: showPlayers mas las columnas SPD DEF ATT (barras de 2 bits por habilidad, en el byte de SQUAD_SKILLS), FIT, MAT y GLS, y la formacion. */
   private Void editScreen() {
      code.at(0x67B6);
      code.call(0x640A, this::players);
      code.at(0x67B9);
      code.call(game::setHighlightMenuAttribute);
      code.at(0x67BC);
      game.HL(0x6797);
      code.jump(0x67BF, 0x63DC);
      game.text.labelAt(0x67C2);
      code.jump(0x67C2, 0x63DC);
      game.text.labelAt(0x67C5);
      code.at(0x67C8);
      game.BC(0x0340);
      game.E(0x12);
      for (int b = 3; ; b--) {
         code.at(0x67CA);
         game.push(game.BC());
         code.at(0x67CB);
         code.call(game::drawSquadSkillColumn);
         code.at(0x67CE);
         game.BC(game.pop());
         code.at(0x67D1);
         game.C(game.alu("srl", game.alu("srl", game.C())));
         code.djnz(b, 0x67D3, 0x67CA);
         if (b == 1)
            break;
      }
      code.at(0x67D5);
      game.IX(0x6782);
      code.at(0x67D9);
      int column = Emlyn.SQUAD_FITNESS;
      for (int call = 0x67DC; call <= 0x67E8; call += 6, column += 0x10) {
         game.HL(column);
         code.at(call);
         code.call(game::drawSquadNumberColumn);
         code.at(call + 3);
      }
      code.at(0x67F0);
      game.HL(Emlyn.SQUAD_LINEUP);
      game.E(0x0E);
      game.IX(0x678D);
      code.jump(0x67F4, 0x6761);
      game.drawSquadNumberColumn();
      return null;
   }

   /** $683D, editTeam: con la temporada sin empezar, la pantalla del plantel como pantalla en curso, una copia de TEAM_LIST y del plantel para deshacer, y el bucle de edicion. */
   void editTeam() {
      code.enter(0x683D);
      code.at(0x683D);
      code.call(game::testSeasonStarted);
      if (game.flag(1, true)) {
         code.exit(0x6840);
         return;
      }
      code.at(0x6841);
      game.A(game.alu("xor", 0, 0));
      editAs();
   }

   /** $6844, PICK TEAM: con el cursor al comienzo, la misma edicion pero solo de los puestos. */
   void pickTeam() {
      code.enter(0x6844);
      code.at(0x6844);
      game.A(1);
      code.at(0x6846);
      code.call(game::resetMenuCursor);
      editAs();
   }

   /** $6849: SUBSTITUTIONS_ONLY = A y la edicion. */
   private void editAs() {
      code.at(0x6849);
      game.wMem(SUBSTITUTIONS_ONLY, game.A());
      code.at(0x684C);
      code.call(0x67B3, this::editScreenAsCurrent);
      teamBackup(0x684F);
      code.at(0x6852);
      game.ldir(0x6852);
      squadBackup(0x6854);
      code.at(0x6857);
      game.ldir(0x6857);
      for (int next = LIMITS; next != DONE; )
         next = switch (next) {
            case LIMITS -> {
               code.at(0x685F);
               code.call(0x5FFF, () -> game.menu.limits(0xADB0, 0x0A02));
               yield CURSOR;
            }
            case CURSOR -> {
               code.at(0x6862);
               code.call(game::xorMenuCursorAtPosition);
               yield POLL;
            }
            default -> edit();
         };
   }

   /** $67B3: la pantalla del plantel queda como CURRENT_SCREEN y se dibuja. */
   private Void editScreenAsCurrent() {
      current(0x67B3);
      return editScreen();
   }

   /** CALL $63FE en call: lo que le sigue queda como CURRENT_SCREEN (saca su retorno, lo guarda y salta ahi). */
   private void current(int call) {
      int screen = call + 3;
      code.jump(call, 0x63FE);
      code.at(0x63FF);
      game.HL(screen);
      game.wMem(Emlyn.CURRENT_SCREEN, screen & 0xFF);
      game.wMem(Emlyn.CURRENT_SCREEN + 1, screen >> 8);
      code.at(0x6402);
      game.wMem(iy(REDRAW), 0xFF);
      code.jump(0x6406, screen);
   }

   /** $6865: espera el disparo en una celda y la edita; devuelve por donde sigue el bucle. Fila 0: salir; fila 2: el nombre del equipo o el de quien lo maneja;
    * desde la 6, un jugador: su nombre, su puesto en la formacion o una de sus tres habilidades. Con SUBSTITUTIONS_ONLY, solo el puesto. */
   private int edit() {
      code.at(0x6865);
      Menu.Cursor cursor = code.call(0x5F89, game.menu::poll);
      code.at(0x6868);
      if (code.branch(0x686B, !code.call(0x5F79, game.menu::fire)))
         return POLL;
      int row = cursor.row(), column = cursor.column();
      code.at(0x686E);
      game.A(game.alu("and", row, row));
      if (code.branch(0x686F, row == 0))
         return leave();
      code.at(0x6871);
      int substitutionsOnly = game.mem(SUBSTITUTIONS_ONLY);
      code.at(0x6874);
      game.A(game.alu("and", substitutionsOnly, substitutionsOnly));
      if (code.branch(0x6875, substitutionsOnly != 0))
         return lineup(row);
      code.at(0x6879);
      game.A(row);
      game.alu("cp", row, 2);
      if (code.branch(0x687B, row == 2))
         return teamName(column);
      if (!onPlayerRows(0x687D, row))
         return POLL;
      code.at(0x6881);
      game.A(column);
      game.alu("cp", column, 0x0D);
      if (code.branch(0x6883, column < 0x0D))
         return playerName(row);
      code.at(0x6885);
      game.alu("cp", column, 0x12);
      if (code.branch(0x6887, column < 0x12))
         return lineup(row);
      code.at(0x688B);
      game.A(row);
      game.alu("cp", row, FIRST_PLAYER_ROW);
      if (code.branch(0x688D, row == FIRST_PLAYER_ROW))
         return POLL;
      return skill(row, column);
   }

   /** CALL $6836 en call: true si el cursor esta en las filas de los jugadores; si no, el original descarta el retorno y vuelve a $6865. */
   private boolean onPlayerRows(int call, int row) {
      code.jump(call, 0x6836);
      code.at(0x6837);
      game.A(row);
      game.alu("cp", row, FIRST_PLAYER_ROW);
      if (row >= FIRST_PLAYER_ROW) {
         code.jump(0x6839, call + 3);
         return true;
      }
      code.at(0x683A);
      game.HL(call + 3);
      code.jump(0x683B, 0x6865);
      return false;
   }

   /** $688F: la habilidad de la columna (SPD, DEF o ATT: 2 bits de su byte en SQUAD_SKILLS) baja un paso, salteando el valor 3, y se redibuja su barra. */
   private int skill(int row, int column) {
      code.at(0x6890);
      game.A(column);
      int step = 0x40;
      game.C(step);
      code.at(0x6892);
      game.alu("cp", column, 0x16);
      if (!code.branch(0x6894, column < 0x16)) {
         code.at(0x6896);
         step = 0x10;
         game.C(step);
         code.at(0x6898);
         game.alu("cp", column, 0x1A);
         if (!code.branch(0x689A, column < 0x1A)) {
            code.at(0x689C);
            step = 4;
            game.C(step);
         }
      }
      code.at(0x689E);
      code.call(game::xorCursorKeepingRegisters);
      code.at(0x68A9);
      int e = game.alu("add", game.alu("and", game.alu("sub", column, 2), 0xFC), 2);
      game.A(e);
      game.DE(row << 8 | e);
      game.text.setPosition(0x68AA, row << 8 | e);
      code.at(0x68AE);
      game.B(row);
      code.jump(0x68B1, 0x6265);
      int skills = blockOf(Emlyn.SQUAD_SKILLS, 0x68B4);
      code.at(0x68B5);
      int player = game.alu("sub", row, FIRST_PLAYER_ROW);
      game.A(player);
      code.jump(0x68B7, 0x5D7F);
      int cell = skills + player & 0xFFFF;
      game.HL(cell);
      code.at(0x5D84);
      game.A(game.mem(cell));
      code.jump(0x5D86, 0x68BA);
      code.at(0x68BD);
      int mask = step << 1 | step;
      game.B(mask);
      code.at(0x68BE);
      int a = game.mem(cell);
      for (; ; ) {
         code.at(0x68C1);
         a = game.alu("and", game.alu("sub", a, step), mask);
         game.alu("cp", a, mask);
         if (!code.branch(0x68C2, a == mask))
            break;
      }
      code.at(0x68C4);
      a = game.alu("and", game.alu("xor", a, game.mem(cell)), mask);
      code.at(0x68C6);
      a = game.alu("xor", a, game.mem(cell));
      code.at(0x68C7);
      game.wMem(cell, a);
      game.A(a);
      code.at(0x68C8);
      code.call(game::drawSkillBar);
      for (; ; ) {
         code.at(0x68CB);
         code.call(game::pollControlsKeepingCursor);
         if (!game.flag(64, true))
            break;
      }
      code.at(0x68CE);
      code.jump(0x68D0, 0x6862);
      return CURSOR;
   }

   /** $68D2: el nombre del jugador de la fila (8 bytes en SQUADS). */
   private int playerName(int row) {
      code.at(0x68D2);
      game.D(row);
      code.jump(0x68D3, 0x6262);
      int names = blockOf(Emlyn.SQUADS, 0x68D6);
      game.HL(names);
      code.at(0x68D7);
      int player = game.alu("sub", row, FIRST_PLAYER_ROW);
      game.A(player);
      code.jump(0x68D9, 0x6434);
      entry(names, player, 0x68DC);
      code.at(0x68DC);
      game.E(0);
      code.jump(0x68DE, 0x68F7);
      return name();
   }

   /** $68E0: en la fila 2, el nombre del equipo (su renglon de TEAM_LIST, 15 letras) o el de quien lo maneja (desde la columna 0x12). */
   private int teamName(int column) {
      code.at(0x68E1);
      game.A(column);
      game.alu("cp", column, 0x12);
      if (column < 0x12) {
         code.at(0x68E5);
         code.call(game::locateTeamListEntry);
         code.at(0x68E9);
         game.B(game.C());
         game.DE(0x0200);
         code.jump(0x68EC, 0x68F9);
         return editName();
      }
      code.at(0x68EE);
      int team = game.mem(Emlyn.SELECTED_TEAM);
      managerName(0x68F1, team);
      code.at(0x68F4);
      game.DE(0x021B);
      return name();
   }

   /** $68F7: un nombre de 12 letras. */
   private int name() {
      code.at(0x68F7);
      game.B(NAME_LENGTH);
      return editName();
   }

   /** $68F9: el nombre de B letras empaquetado en HL, en la posicion DE: lo desempaqueta, lo edita con inputName y lo vuelve a empaquetar. */
   private int editName() {
      code.at(0x68F9);
      code.call(game::xorCursorKeepingRegisters);
      code.at(0x68FC);
      code.call(game::setMenuPrintPosition);
      code.at(0x68FF);
      game.push(game.HL());
      code.at(0x6900);
      game.push(game.BC());
      code.at(0x6901);
      code.call(game::unpackTextToBuffer);
      code.at(0x6904);
      game.BC(game.pop());
      code.at(0x6905);
      code.call(game::inputName);
      code.at(0x6908);
      game.HL(game.pop());
      code.at(0x6909);
      game.exHLDE();
      code.at(0x690A);
      game.B(game.C());
      code.at(0x690B);
      code.call(game::packTextFromBuffer);
      code.jump(0x68D0, 0x6862);
      return CURSOR;
   }

   /** $698A: el puesto en la formacion (filas 6 en adelante): el disparo toma el numero de una celda (HELD) y lo deja en otra, intercambiandolos. Con cambios
    * limitados (bit 0 de IY-9), solo se saca un titular (menor que 12) y solo se lo cambia por uno del banco, descontando SUBSTITUTIONS_LEFT. Sale con HELD vacio. */
   private int lineup(int row) {
      if (!onPlayerRows(0x698A, row))
         return POLL;
      if (code.branch(0x698D, row == FIRST_PLAYER_ROW))
         return POLL;
      code.at(0x6990);
      code.call(game::xorCursorKeepingRegisters);
      code.at(0x6995);
      game.A(0x7D);
      game.wMem(Emlyn.MENU_CURSOR_LIMITS + 1, 0x7D);
      code.at(0x6999);
      game.A(game.alu("xor", 0, 0));
      game.wMem(iy(HELD), 0);
      code.at(0x699C);
      code.call(game::printLineupNumberAtRow);
      code.jump(0x699F, 0x69C9);
      for (; ; ) {
         place();
         for (; ; ) {
            code.at(0x69A1);
            code.call(game::pollMenuControls);
            code.at(0x69A4);
            code.call(game::cursorToCell);
            code.at(0x69A7);
            game.push(game.HL());
            code.at(0x69A8);
            game.HL(word(Emlyn.MENU_CURSOR_SAVED));
            code.at(0x69AB);
            code.call(game::cursorYToRow);
            code.at(0x69AE);
            game.A(game.alu("xor", 0, 0));
            code.at(0x69AF);
            code.call(game::printLineupNumberAtRow);
            code.at(0x69B2);
            game.HL(game.pop());
            code.at(0x69B3);
            int held = game.mem(iy(HELD));
            code.at(0x69B6);
            game.A(game.alu("and", held, held));
            if (code.branch(0x69B7, held == 0))
               return LIMITS;
            code.at(0x69BA);
            int attribute = iy(-26);
            game.wMem(attribute, game.mem(attribute) & ~1);
            code.at(0x69BE);
            code.call(game::printLineupNumberAtRow);
            code.at(0x69C1);
            code.call(game::setHighlightMenuAttribute);
            code.at(0x69C4);
            if (code.call(0x5F79, game.menu::fire))
               break;
            code.jump(0x69C7, 0x69A1);
         }
         code.at(0x69C7);
      }
   }

   /** $69C9: el numero de la celda del cursor y el de HELD se intercambian, si los cambios limitados lo permiten; sigue en $69A1. */
   private void place() {
      code.at(0x69C9);
      game.A(game.H());
      code.at(0x69CA);
      code.call(game::lineupNumberOfRow);
      int number = game.A(), give = number;
      code.at(0x69CD);
      int held = game.mem(iy(HELD));
      game.B(held);
      code.at(0x69D0);
      int rules = game.mem(iy(LIMITED));
      game.bit(0, rules);
      if (!code.branch(0x69D4, (rules & 1) == 0)) {
         code.at(0x69D6);
         game.C(number);
         code.at(0x69D7);
         int left = game.mem(iy(SUBSTITUTIONS_LEFT));
         code.at(0x69DA);
         game.A(game.alu("and", left, left));
         if (code.branch(0x69DB, left == 0))
            return;
         code.at(0x69DE);
         game.alu("and", held, held);
         code.at(0x69DF);
         game.A(number);
         if (held == 0) {
            code.at(0x69E2);
            game.alu("cp", number, BENCH);
            if (code.branch(0x69E4, number >= BENCH))
               return;
            code.jump(0x69E6, 0x69F0);
         } else {
            code.jump(0x69E0, 0x69E8);
            code.at(0x69E8);
            game.alu("cp", number, BENCH);
            if (code.branch(0x69EA, number < BENCH))
               return;
            code.at(0x69EC);
            give = game.alu("xor", 0, 0);
            game.A(give);
            code.at(0x69ED);
            int cell = iy(SUBSTITUTIONS_LEFT);
            game.wMem(cell, game.alu("dec", game.mem(cell)));
         }
      }
      code.at(0x69F0);
      game.wMem(iy(HELD), give);
      code.at(0x69F3);
      game.wMem(game.HL(), held);
      code.at(0x69F5);
      game.A(held);
      code.call(game::printTwoDigitsOrBlank);
      code.jump(0x69F8, 0x69A1);
   }

   /** $67F7: fila 0: confirmChoice; con acarreo se redibuja y se sigue; si no, sin Z se deshace todo (la copia de TEAM_LIST y del plantel, los cambios que quedaban),
    * y la pantalla en curso vuelve a ser la limpia ($5CC0), por un JP (HL) a ella. */
   private int leave() {
      code.at(0x67F7);
      code.call(game::xorMenuCursorAtPosition);
      code.at(0x67FA);
      code.call(game::confirmChoice);
      if (!game.flag(1, true)) {
         code.at(0x67FF);
         code.call(0x67B6, this::editScreen);
         code.jump(0x6802, 0x6859);
         return LIMITS;
      }
      code.jump(0x67FD, 0x6804);
      if (!code.branch(0x6804, game.flag(64, true))) {
         code.at(0x6804);
         teamBackup(0x6806);
         code.at(0x6809);
         game.exHLDE();
         code.at(0x680A);
         game.ldir(0x680A);
         code.at(0x680C);
         game.exHLDE();
         squadBackup(0x680D);
         code.at(0x6810);
         game.exHLDE();
         code.at(0x6811);
         game.ldir(0x6811);
         code.at(0x6813);
         int substitutions = game.mem(SUBSTITUTIONS_OPTION);
         game.A(substitutions);
         code.at(0x6816);
         game.wMem(iy(SUBSTITUTIONS_LEFT), substitutions);
      }
      code.at(0x6819);
      game.wMem(iy(REDRAW), 0xFF);
      code.at(0x681D);
      code.call(game::resetMenuCursor);
      code.at(0x6823);
      game.HL(0x5CC0);
      game.wMem(Emlyn.CURRENT_SCREEN, 0xC0);
      game.wMem(Emlyn.CURRENT_SCREEN + 1, 0x5C);
      code.jump(0x6826, 0x5CC0);
      game.clearMenuScreen();
      return DONE;
   }

   /** CALL $682C en call: HL = TEAM_LIST, DE = su copia, BC = 0xD0. */
   private void teamBackup(int call) {
      code.jump(call, 0x682C);
      code.at(0x6832);
      game.HL(Emlyn.TEAM_LIST);
      game.DE(Emlyn.TEAM_LIST_BACKUP);
      game.BC(BLOCK);
      code.jump(0x6835, call + 3);
   }

   /** CALL $6827 en call: HL = el plantel elegido, BC = 0xD0. */
   private void squadBackup(int call) {
      code.jump(call, 0x6827);
      code.jump(0x6827, 0x6262);
      game.HL(blockOf(Emlyn.SQUADS, 0x682A));
      game.A(0);
      code.at(0x6832);
      game.BC(BLOCK);
      code.jump(0x6835, call + 3);
   }

   /** $6F24, showLineupsScreen: la pantalla previa al partido: el titulo, los 11 nombres de cada equipo (de PLAYER_RECORDS, en las columnas 4 y 23) y el partido abajo. */
   void showLineups() {
      code.enter(0x6F24);
      code.at(0x6F24);
      code.call(game::clearMenuScreen);
      code.at(0x6F27);
      game.DE(0x0208);
      game.text.setPosition(0x6F2A, 0x0208);
      code.at(0x6F2D);
      code.call(game::printMatchTitle);
      code.at(0x6F38);
      game.B(4);
      game.HL(Emlyn.PLAYER_RECORDS);
      game.DE(SECOND_RECORDS);
      game.push(SECOND_RECORDS);
      code.at(0x6F39);
      code.call(0x6F56, () -> lineupColumn(4));
      code.at(0x6F3D);
      game.HL(game.pop());
      game.B(0x17);
      code.at(0x6F3F);
      code.call(0x6F56, () -> lineupColumn(0x17));
      code.at(0x6F42);
      code.call(game::currentFixturePointer);
      code.at(0x6F45);
      int teams = game.mem(game.HL());
      int swapped = game.cells.get(game.IY() - 10 & 0xFFFF) & 0x80;
      if (!code.branch(0x6F4A, swapped == 0)) {
         code.at(0x6F4F);
         teams = teams >> 4 | teams << 4 & 0xF0;
      }
      code.at(0x6F50);
      game.A(teams);
      game.DE(0x1303);
      code.jump(0x6F53, 0x65D4);
      game.drawFixtureLineAtPosition();
   }

   /** $6F56: la columna b de 11 nombres de 12 letras desde HL, por drawListColumn con printLineupName. */
   private Void lineupColumn(int b) {
      code.at(0x6F5C);
      game.DE(0x0700 | b);
      game.BC(0x0B0C);
      game.IX(0x6F63);
      code.jump(0x6F60, 0x645D);
      game.drawListColumn();
      return null;
   }

   /** $6F63, printLineupName: imprime C letras desde HL y deja HL en el nombre siguiente (salta un byte). */
   void printLineupName() {
      code.enter(0x6F63);
      code.jump(0x6F63, 0x5CF5);
      game.text.textFromHL(0x6F66);
      code.at(0x6F67);
      game.exHLDE();
      game.HL(game.HL() + 1 & 0xFFFF);
      code.exit(0x6F68);
   }

   private int iy(int offset) {
      return game.IY() + offset & 0xFFFF;
   }

   private int word(int address) {
      return game.mem(address) | game.mem(address + 1 & 0xFFFF) << 8;
   }

   /** EXX con el juego principal que tenia el original. */
   private void exx(int hl, int de, int bc) {
      game.HL(hl);
      game.DE(de);
      game.BC(bc);
      game.exx();
   }
}
