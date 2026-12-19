package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * Los planteles de los 8 equipos del menu: por equipo, 16 nombres empaquetados de 8 bytes (SQUADS, $76CA + 0xD0 * equipo) y cinco arreglos de 16 bytes desde SQUAD_SKILLS
 * ($774A + 0xD0 * equipo): habilidad, FIT, MAT, GLS y el puesto en la formacion (1 a 11). select() deja los punteros del equipo en $6A19 (nombres) y $6A1B-$6A23 (arreglos).
 * copyToMatch() ($6DBC) arma las fichas del partido: 11 de 13 bytes (nombre y habilidad) desde PLAYER_RECORDS y desde $7F0F, y la energia de cada una ($7FB4, $7FBF).
 * El original usa EXX: el juego alternativo se compara en cada fin de cuadro, por eso en cada EXX el juego principal queda como en el original (exx()).
 */
class Squad {
   private static final int NAMES = 0x6A19, ARRAYS = 0x6A1B, FITNESS = 0x6A1D, MATCHES = 0x6A1F, GOALS = 0x6A21, LINEUP = 0x6A23, ARRAYS_END = 0x6A25, ARRAY_OPERAND = 0x6D6E;
   private static final int SECOND_RECORDS = 0x7F0F, ENERGIES = 0x7FB4, SECOND_ENERGIES = 0x7FBF, PLAYERS = 11, NAME_LENGTH = 12, FULL_ENERGY = 99;
   private final Emlyn game;
   private final Z80Code code;

   Squad(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   /** CALL $6DBC ya cobrado: C = primer equipo, B = segundo; RET a back. */
   void copyToMatch(int teams, int back) {
      code.at(0x6DC1);
      code.jump(0x6DC4, 0x6DCF);
      copyTeam(teams & 0xFF, Emlyn.PLAYER_RECORDS, ENERGIES, teams, 0x6DC7);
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
         if (--left != 0)
            code.jump(0x6270, 0x626E);
         else {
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
         code.jump(0x6437, 0x5D7F);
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
         if (individualSkills(0x6D40))
            code.jump(0x6D43, 0x6D46);
         else {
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
         if (game.mem(lineup + player & 0xFFFF) == position) {
            code.jump(0x6D13, 0x6D19);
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
            if (individualSkills(0x6D85))
               code.jump(0x6D88, 0x6D8C);
            else {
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
            code.jump(0x6D59, 0x6D5F);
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
         code.jump(0x70BE, 0x70BC);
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
