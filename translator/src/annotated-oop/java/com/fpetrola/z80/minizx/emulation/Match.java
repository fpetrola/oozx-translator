package com.fpetrola.z80.minizx.emulation;

/** Vista del partido: estado, turno, temporizador general y opciones, sobre sus celdas. */
class Match {
   private static final int RIGHT_END_IN_VIEW = 0x924E, ENERGY_DRAIN_TABLE = 0x9510, TASK_TIMING = 0x94DF;
   private final Emlyn game;
   private final Z80Code code;
   private final Runnable[] tasks;
   private boolean over;

   /** Sus celdas en campos (Emlyn.cells): el marcador y el reloj (SCORE, la copia en pantalla, el tick del ultimo segundo, la duracion del tiempo, minutos y segundos), MATCH_STATE, TIMER_START, el lado que saca del medio, la espera del arbitro, el lado del primer equipo, el alargue, el plantel, el cartel, la pausa y la salida, los ticks, la tarea en curso, los controles leidos y la entidad en turno. */
   static final int[] CELLS = {Emlyn.SCORE, Emlyn.SCORE + 1, Emlyn.SCORE_SHOWN, Emlyn.SCORE_SHOWN + 1, Emlyn.CLOCK_LAST_SECOND_TICK, Emlyn.HALF_MINUTES, Emlyn.CLOCK_MINUTES, Emlyn.CLOCK_SECONDS,
         Emlyn.MATCH_STATE, Emlyn.TIMER_START, Emlyn.KICKOFF_SIDE, Emlyn.OUT_RECHECK_COUNTDOWN, Emlyn.FIRST_TEAM_SIDE, Emlyn.EXTRA_TIME, Emlyn.PITCH_TOP_LIMIT, Emlyn.ROSTER_FROZEN, Emlyn.ENTRY_LAST_TICK,
         Emlyn.ENERGY_DRAIN, Emlyn.ENERGY_DRAIN + 1, Emlyn.BANNER_STATE, Emlyn.SHOWN_PLAYER_IDENTITIES, Emlyn.SHOWN_PLAYER_IDENTITIES + 1, Emlyn.PAUSE_STATE, Emlyn.QUIT_REQUESTED, Emlyn.TICKS, Emlyn.ISR_PHASE,
         Emlyn.CURRENT_TASK, Emlyn.PLAYER1_CONTROLS, Emlyn.PLAYER2_CONTROLS, Emlyn.ROUND_ROBIN_ENTITY};

   Match(Emlyn game) {
      this.game = game;
      code = game.code;
      tasks = new Runnable[] {game::drawOrderTask, this::contestBall, game::ordersTask, game::bannerTask, game::scoreboardTask, game::rosterTask, game::turnTask, this::collisionsAndReferee};
   }

   /** MATCH_STATE: bit 7 se puede disputar la pelota, bit 6 la camara la sigue, nibble bajo el rol del que ejecuta la reanudacion. */
   record State(int code) implements Entity.Cell {
      static final State KICKOFF = new State(0), BACK_TO_CENTRE = new State(2), GOAL_PAUSE = new State(3), GOAL_CELEBRATION = new State(4), PLAY = Entity.Role.FREE.restart(),
            CORNER = Entity.Role.CORNER.restart(), CORNER_AIM = Entity.Role.CORNER_AIM.restart(), PLACE_BALL = Entity.Role.PLACE_BALL.restart(), GOAL_KICK = Entity.Role.GOAL_KICK.restart(),
            KEEPER_HOLDS_BALL = Entity.Role.KEEPER_WITH_BALL.restart(), FREE_KICK = Entity.Role.FREE_KICK.restart(), PENALTY = Entity.Role.PENALTY.restart();

      boolean contested() {
         return (code & 0x80) != 0;
      }

      boolean cameraFollowsBall() {
         return (code & 0x40) != 0;
      }

      Entity.Role taker() {
         return new Entity.Role(code & 0x0F);
      }

      boolean before(State other) {
         return code < other.code;
      }
   }

   Entity.Identity team(int at, int cell) {
      code.at(at);
      return new Entity.Identity(game.cells.get(cell));
   }

   State state(int at) {
      code.at(at);
      return new State(game.cells.get(Emlyn.MATCH_STATE));
   }

   void state(int at, State state) {
      code.at(at);
      state.store(game, Emlyn.MATCH_STATE);
   }

   boolean rightEndInView() {
      return game.cells.get(RIGHT_END_IN_VIEW) != 0;
   }

   int entityInTurn() {
      return game.cells.get(Emlyn.ROUND_ROBIN_ENTITY);
   }

   Player inTurn(int at) {
      code.at(at);
      return game.player(Emlyn.ENTITIES + entityInTurn());
   }

   boolean autoGoalie() {
      return game.cells.get(Emlyn.OPTION_AUTO_GOALIE) != 0;
   }

   boolean timerStarted() {
      return game.cells.get(Emlyn.TIMER_START) != 0;
   }

   /** $B6EF: TIMER_START = TICKS, o 0xFF si es 0 (0 es parado). */
   void startTimer() {
      code.enter(0xB6EF);
      int ticks = game.cells.get(Emlyn.TICKS);
      code.branch(0xB6F3, ticks != 0);
      game.cells.set(Emlyn.TIMER_START, ticks == 0 ? 0xFF : ticks);
      code.exit(0xB6F9);
   }

   void stopTimer() {
      game.cells.set(Emlyn.TIMER_START, 0);
   }

   /** Cada cuantos ticks de la interrupcion, por mascara: 1 los pares, 7 uno de cada ocho. */
   boolean everyTicks(int mask) {
      return (game.cells.get(Emlyn.TICKS) & mask) == 0;
   }

   /** Repite las lecturas hasta que la interrupcion, que mueve las posiciones, no corra en el medio. */
   void betweenTicks(Runnable readings) {
      int ticks;
      do {
         ticks = game.cells.get(Emlyn.TICKS);
         readings.run();
      } while (game.cells.get(Emlyn.TICKS) != ticks);
   }

   Entity.Identity firstTeam() {
      return new Entity.Identity(game.cells.get(Emlyn.FIRST_TEAM_SIDE));
   }

   /** Lo que la interrupcion leyo del mando de ese jugador (PLAYERn_CONTROLS); sin aviso al reloj: el original lo lee con un puntero. */
   int controls(int player) {
      return game.cells.value(Emlyn.PLAYER1_CONTROLS + player);
   }

   int pitchTop() {
      return game.cells.get(Emlyn.PITCH_TOP_LIMIT);
   }

   /** $B6FA: lo que falta para que pasen ticks desde startTimer; con 0 o menos ya pasaron, y lo para. */
   int timerLeft(int ticks) {
      code.enter(0xB6FA);
      code.push(0xB6FA);
      int start = game.cells.get(Emlyn.TIMER_START);
      int left = ticks - (game.cells.get(Emlyn.TICKS) - start & 0xFF);
      if (!code.branch(0xB705, left > 0))
         stopTimer();
      code.pop(0xB70D);
      code.exit(0xB70F);
      return left;
   }

   /** $D6B8: un jugador con el mando, del equipo del ultimo que toco, tiene pendiente una orden sin direccion (ENTITY_ORDER): la gasta. IX y B recorren las entidades como en el original. */
   boolean takeFireOrder() {
      code.at(0xD6B8);
      game.IX(Emlyn.ENTITIES + 6);
      code.at(0xD6BC);
      game.B(7);
      for (int b = 7; b > 0; b--) {
         Player player = game.ix();
         Entity.Identity touch = game.ball.lastTouch(0xD6BE);
         if (!code.branch(0xD6C4, !touch.sameTeam(player.identity(0xD6C1))) && !code.branch(0xD6CB, !player.control(0xD6C7).hasControl())) {
            int order = player.get(Emlyn.ENTITY_ORDER);
            if (!code.branch(0xD6D1, order < 0x80) && code.branch(0xD6D5, (order & 0x0F) == 0)) {
               player.set(Emlyn.ENTITY_ORDER, 0);
               code.exit(0xD6E2);
               return true;
            }
         }
         code.at(0xD6D7);
         game.IX(player.base - 1);
         code.djnz(b, 0xD6D9, 0xD6BE);
      }
      code.exit(0xD6DE);
      return false;
   }

   /** $9A42: la tecla T (semifila 0xFB, bit 4) deja QUIT_REQUESTED en 0x10. */
   void readQuitKey() {
      code.at(0x9A44);
      int keys = game.in(0xFBFE, 0x9A44);
      game.cells.set(Emlyn.QUIT_REQUESTED, keys & 0x10 ^ 0x10);
   }

   /** $B42A (saltando desde from): termina el turno del jugador de la computadora. */
   void endTurn(int from) {
      code.jump(from, 0xB42A);
   }

   /** $BBBC: busca al arquero entre las entidades en pantalla, de la 6 a la 0, y si esta prueba si ataja. IY y B recorren las entidades como en el original: son los dos registros que el resto del juego sigue viendo mucho despues de volver de aca. */
   void keeperTriesToSave() {
      code.enter(0xBBBC);
      code.at(0xBBBE);
      game.IY(Emlyn.ENTITIES + 6);
      for (int index = 6; index >= 0; index--) {
         Player candidate = game.iy();
         code.at(0xBBC2);
         game.B(index);
         if (code.branch(0xBBC7, candidate.isKeeper())) {
            game.keeper.tryToSave(candidate);
            return;
         }
         code.at(0xBBC9);
         game.IY(candidate.base - 1);
         code.branch(0xBBCB, index > 0);
      }
      code.at(0xBBCD);
   }

   /** $93CB: el partido, desde que el menu lo llama hasta que vuelve: una tarea por vuelta, en el orden de la tabla $94EF. La interrupcion mueve y dibuja mientras tanto. */
   void play() {
      begin();
      while (!over) {
         code.enter(0x94AA);
         if (code.branch(0x94B0, game.cells.get(Emlyn.QUIT_REQUESTED) != 0)) {
            game.E(0xFF);
            leave();
         } else {
            int task = game.cells.get(Emlyn.CURRENT_TASK) + 1 & 7;
            game.cells.set(Emlyn.CURRENT_TASK, task);
            if (code.branch(0x94C4, paused()) || due(task)) {
               code.exit(0x94DE);
               tasks[task].run();
            }
         }
      }
   }

   /** $94C6: pasaron los ticks del periodo de la tarea desde su ultima corrida (TASK_TIMING: ultimo tick y periodo); si pasaron la anota. En pausa no se pregunta: corren todas. */
   private boolean due(int task) {
      int last = TASK_TIMING + 2 * task, period = game.mem(last + 1);
      if (code.branch(0x94D0, (game.cells.get(Emlyn.TICKS) - game.mem(last) & 0xFF) < period))
         return false;
      code.at(0x94D5);
      game.wMem(last, game.mem(last) + period & 0xFF);
      return true;
   }

   /** $93CB: entra al partido. Con A = 0 es nuevo y todo vuelve a cero; si no, sigue el que se dejo en pausa. Desde el EI corre la interrupcion. */
   void begin() {
      over = false;
      game.enterMatch();
      code.enter(0x9429);
      game.cells.set(Emlyn.QUIT_REQUESTED, 0);
      for (int shown = Emlyn.SCORE_SHOWN; shown <= Emlyn.SHOWN_PLAYER_IDENTITIES + 1; shown++)
         game.cells.set(shown, 0xFF);
      game.cells.set16(Emlyn.ENERGY_DRAIN, energyDrain());
      code.at(0x945B);
      if (!code.branch(0x945D, game.pop() >> 8 != 0))
         reset();
      code.at(0x949C);
      code.call(game::drawTeamNames);
      game.cells.set(Emlyn.ISR_PHASE, 0);
      game.cells.set(Emlyn.OUT_RECHECK_COUNTDOWN, 10);
      code.at(0x94A9);
      game.ei();
   }

   /** $9534: vuelve al menu, que lee en E como termino: 0xFF con la tecla T, 1 dejado en pausa, 0 terminado, con los goles en BC. */
   void leave() {
      game.leaveMatch();
      over = true;
   }

   private void collisionsAndReferee() {
      collisions();
      game.refereeTask();
   }

   /** $943E: lo que baja la energia: con las habilidades de cada uno, la palabra de ENERGY_DRAIN_TABLE (640 a 14) que toca a la duracion del tiempo (tabla $94FF, justo antes); si no, el 0 del final. */
   private int energyDrain() {
      int entry = ENERGY_DRAIN_TABLE + 34;
      if (!code.branch(0x9445, game.cells.get(Emlyn.OPTION_INDIVIDUAL_SKILLS) == 0)) {
         int length = game.cells.get(Emlyn.OPTION_HALF_LENGTH), duration = ENERGY_DRAIN_TABLE;
         do
            entry -= 2;
         while (code.branch(0x9451, length < game.mem(--duration)));
      }
      return game.mem(entry) | game.mem(entry + 1) << 8;
   }

   /** $945F: partido nuevo: las variables ($925C-$93AB) en 0, los 7 en el suelo, la camara y la pelota al medio, sin goles. */
   private void reset() {
      int phases = Emlyn.ENTITIES + Emlyn.ENTITY_JUMP_PHASE;
      code.at(0x9465);
      game.wMem(Emlyn.QUIT_REQUESTED, 0);
      spread(Emlyn.QUIT_REQUESTED, 0x14F, 0x9469);
      code.at(0x946E);
      game.wMem(phases, 20);
      spread(phases, 6, 0x9475);
      game.memoryLoaded();
      code.at(0x947A);
      game.camera.x(246);
      game.ball.setLoose(0x947F);
      code.at(0x9482);
      code.call(game::resetBallToCentre);
      game.cells.set(Emlyn.HALF_MINUTES, game.cells.get(Emlyn.OPTION_HALF_LENGTH));
      for (int player = 0; player < 22; player++) {
         code.at(0x9492);
         game.wMem(Emlyn.PLAYER_GOALS + player, 0);
         code.djnz(22 - player, 0x9494, 0x9492);
      }
      game.cells.set(Emlyn.SCORE, 0);
      game.cells.set(Emlyn.SCORE + 1, 0);
   }

   /** El LDIR de ldir: copia el byte de from en los length siguientes. */
   private void spread(int from, int length, int ldir) {
      game.HL(from);
      game.DE(from + 1);
      game.BC(length);
      code.at(ldir);
      game.ldir(ldir);
   }

   /** $963E: la interrupcion del partido. Sin pausa avanzan los ticks; una vez mueve a los jugadores, la pelota y la camara y prepara el dibujo, la siguiente dibuja. */
   void interrupt() {
      game.saveRegisters();
      code.enter(0x964A);
      if (!code.branch(0x964E, paused()))
         advanceTicks();
      if (physicsHalf()) {
         if (!code.branch(0x9E33, paused())) {
            code.at(0x9E33);
            moveEntities();
            game.ball.physics();
            game.camera.follow(game.ball);
         }
         game.screen.prepare(game.camera, this);
      } else
         game.drawHalf();
      game.finishMatchInterrupt();
   }

   boolean paused() {
      return game.cells.get(Emlyn.PAUSE_STATE) != 0;
   }

   /** $9650: TICKS sube 1 en la interrupcion que mueve y 2 en la que dibuja. */
   private void advanceTicks() {
      int extra = game.cells.get(Emlyn.ISR_PHASE) >> 7;
      game.cells.set(Emlyn.TICKS, game.cells.get(Emlyn.TICKS) + 1 + extra & 0xFF);
   }

   /** $965C: invierte ISR_PHASE; con el bit 7 toca mover. */
   private boolean physicsHalf() {
      int phase = ~game.cells.get(Emlyn.ISR_PHASE) & 0xFF;
      game.cells.set(Emlyn.ISR_PHASE, phase);
      boolean physics = code.branch(0x9664, phase >= 0x80);
      if (!physics)
         code.at(0x9664);
      return physics;
   }

   /** $9E36: la mitad de fisica de la interrupcion: frena y mueve la pelota si esta suelta, despues cada jugador del 6 al 0, y baja las esperas del cambio de jugador. IX y B recorren las entidades como en el original: la rutina del cuadro ($A682) lee IX. */
   void moveEntities() {
      Ball ball = game.ball;
      code.enter(0x9E36);
      code.at(0x9E36);
      game.IX(ball.base);
      code.at(0x9E3A);
      game.B(7);
      if (ball.isLoose(0x9E3C)) {
         ball.roll();
         code.jump(0x9E53, 0xA04B);
         ball.move();
         code.jump(0xA0F9, 0xA15A);
         nextEntity(7, 0xA15A, 0xA15C);
         code.jump(0xA15D, 0x9E59);
      } else {
         code.jump(0x9E40, 0x9E56);
         nextEntity(7, 0x9E56, 0x9E58);
      }
      for (int index = 6; index >= 0; index--) {
         game.player(Emlyn.ENTITIES + index).physics();
         nextEntity(index, 0xA15A, 0xA15C);
         if (!code.branch(0xA15D, index > 0))
            code.at(0xA15D);
      }
      game.ai.coolSwitches();
   }

   /** $AE63: tarea 1 del bucle principal: con el contacto permitido, las entidades del 6 al 0 (menos el poseedor) prueban si les llega la pelota; la primera que la toca termina la tarea. IX recorre las entidades como en el original. */
   void contestBall() {
      code.enter(0xAE63);
      if (!code.branch(0xAE67, game.cells.get(Emlyn.BALL_TOUCH_COOLDOWN) == 0)) {
         code.exit(0xAE69);
         return;
      }
      if (!state(0xAE6C).contested()) {
         code.exit(0xAE69);
         return;
      }
      game.cells.set(Emlyn.SCRATCH_ENTITY, 6);
      code.at(0xAE77);
      game.IX(Emlyn.ENTITIES + 6);
      while (game.ix().contestBall()) {
         code.at(0xAFEA);
         game.IX(game.IX() - 1 & 0xFFFF);
         int left = game.cells.get(Emlyn.SCRATCH_ENTITY) - 1 & 0xFF;
         game.cells.set(Emlyn.SCRATCH_ENTITY, left);
         if (left >= 0x80) {
            code.exit(0xAFF6);
            return;
         }
         code.jump(0xAFF3, 0xAE7B);
      }
   }

   /** $BF2B: tarea 7: con la pelota en juego, cada par (IY de la 6 a la 1, IX las de numero menor) a 1 linea y 3 unidades choca; el primer choque que se resuelve termina la tarea. Siempre sigue en el paso del arbitro ($B710). IX, IY y B recorren como en el original. */
   void collisions() {
      code.enter(0xBF2B);
      if (!state(0xBF2B).contested()) {
         code.exit(0xBF2F);
         return;
      }
      code.at(0xBF32);
      game.IY(Emlyn.ENTITIES + 6);
      game.cells.set(Emlyn.SCRATCH_ENTITY, 5);
      int left;
      do {
         int scratch = game.cells.get(Emlyn.SCRATCH_ENTITY);
         code.at(0xBF3E);
         game.B(scratch);
         code.at(0xBF3F);
         int b = scratch + 1 & 0xFF;
         game.B(b);
         game.asIX(0xBF40, scratch);
         do {
            int gap = gap();
            if (gap >= 0 && game.iy().collide(game.ix(), gap))
               return;
            code.at(0xBF72);
            game.IX(game.IX() - 1 & 0xFFFF);
            code.djnz(b, 0xBF74, 0xBF43);
            b = b - 1 & 0xFF;
         } while (b != 0);
         code.at(0xBF76);
         game.IY(game.IY() - 1 & 0xFFFF);
         code.at(0xBF7B);
         left = game.mem(Emlyn.SCRATCH_ENTITY) - 1 & 0xFF;
         game.wMem(Emlyn.SCRATCH_ENTITY, left);
         code.branch(0xBF7C, left < 0x80);
      } while (left < 0x80);
      code.exit(0xBF7F);
   }

   /** $BF43: X de IY + 3 - X de IX - 6 (HL del original) si estan a 1 linea y a 3 unidades; -1 si no, con el reloj en $BF72. Relee TICKS porque la ISR mueve las posiciones. */
   private int gap() {
      int dy = game.iy().y() + 1 & 0xFF;
      if (code.branch(0xBF4C, (dy - game.ix().y() & 0xFF) >= 3))
         return -1;
      int first, second;
      while (true) {
         int ticks = game.cells.get(Emlyn.TICKS);
         first = game.iy().x(0xBF52, 0xBF55);
         second = game.ix().x(0xBF5B, 0xBF5E);
         if (!code.branch(0xBF65, game.cells.get(Emlyn.TICKS) != ticks))
            break;
      }
      int ahead = (first + 3 & 0xFFFF) - second;
      if (code.branch(0xBF69, ahead < 0))
         return -1;
      game.DE(6);
      if (ahead >= 6) {
         code.at(0xBF70);
         return -1;
      }
      code.jump(0xBF70, 0xBF82);
      return ahead - 6 & 0xFFFF;
   }

   private void nextEntity(int index, int decrementIX, int decrementB) {
      code.at(decrementIX);
      game.IX(Emlyn.ENTITIES + index - 1);
      code.at(decrementB);
      game.B(index - 1 & 0xFF);
   }

   private static final int FRIENDLY_ARRANGED = 0x5C34, MATCH_STARTED = 0x5C31, SIDES = 0x5C30, KICKOFF = 0x5C32, KICKOFF_OPTION = 0x7D59, COMPUTER = 0x5C6C;
   private static final int MODES = 0x5C7B, TWO_HUMANS_TOGETHER = 0x7D55, KICK_DIRECTIONS = 0x7FE0, OPTION_COUNT = 11, NAME_LETTERS = 15;
   private static final int ENERGIES = 0x7FB4, SECOND_ENERGIES = 0x7FBF, FULL_ENERGY = 99, MATCH_GOALS = 0x7F9E, WEEK_PLAYED = 0x7D5A, CURRENT_SCREEN = 0x5C2C, LINEUP = 0x8F;

   /**
    * $6E5C, prepareMatch: arma el partido del menu. Los dos equipos salen del partido arreglado (nibble alto el local); los que maneja un humano dan HUMAN_TEAMS, el modo
    * y, si solo el local es humano, se dan vuelta. Copia los nombres, las 11 opciones (con sus ajustes) y los planteles.
    */
   void prepare() {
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
   void result() {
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
            code.at(0x6FFD);
            game.wMem(ENERGIES, FULL_ENERGY);
            code.at(0x6FFE);
            game.wMem(SECOND_ENERGIES, FULL_ENERGY);
            game.HL(ENERGIES);
            code.jump(0x7004, 0x700C);
            game.squad.forBothTeams(Squad.Step.FITNESS_BACK, 0x6E25);
         } else
            code.at(0x6E22);
         code.jump(0x6E25, 0x7006);
         game.HL(MATCH_GOALS);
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
      game.wMem(Emlyn.COMPETITION_WEEK - 1, week);
      game.BC(goals);
      code.at(0x6E44);
      code.call(game::updateLeagueTable);
      game.BC(goals);
      code.at(0x6E48);
      code.call(0x6FB1, game.competition::storeResult);
      code.jump(0x6E4B, 0x6FE5);
      code.jump(0x6FE8, 0x700C);
      game.squad.forBothTeams(Squad.Step.MATCHES, 0x6E4E);
      code.jump(0x6E4E, 0x7143);
      code.at(0x7144);
      game.A(game.alu("xor", 0, 0));
      game.wMem(WEEK_PLAYED, 0);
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
      game.cells.set(CURRENT_SCREEN, screen & 0xFF);
      game.wMem(CURRENT_SCREEN + 1, screen >> 8);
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
      int row = game.competition.row(call, team);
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
      game.DE(Emlyn.PLAYER_RECORDS + LINEUP);
      game.push(Emlyn.PLAYER_RECORDS + LINEUP);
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
}
