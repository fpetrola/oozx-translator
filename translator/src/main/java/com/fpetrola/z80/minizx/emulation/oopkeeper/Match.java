package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** Vista del partido: estado, turno, temporizador general y opciones, sobre sus celdas. */
class Match {
   private static final int RIGHT_END_IN_VIEW = 0x924E, ENERGY_DRAIN_TABLE = 0x9510, TASK_TIMING = 0x94DF, PHASES = 0xB74C, PHASE_ROUTINES = 0xB752, KICKOFF_CONTROLS = 0xB8BB;
   private final Emlyn game;
   private final Z80Code code;
   private final Runnable[] tasks, phases;
   private boolean over;

   /** Sus celdas en campos (Emlyn.cells): el marcador y el reloj (SCORE, la copia en pantalla, el tick del ultimo segundo, la duracion del tiempo, minutos y segundos), MATCH_STATE, TIMER_START, el lado que saca del medio, el lado del primer equipo, el alargue, el cartel, la pausa y la salida, los ticks, la tarea en curso, los controles leidos. */
   static final int[] CELLS = {Emlyn.SCORE, Emlyn.SCORE + 1, Emlyn.SCORE_SHOWN, Emlyn.SCORE_SHOWN + 1, Emlyn.CLOCK_LAST_SECOND_TICK, Emlyn.HALF_MINUTES, Emlyn.CLOCK_MINUTES, Emlyn.CLOCK_SECONDS,
         Emlyn.MATCH_STATE, Emlyn.TIMER_START, Emlyn.KICKOFF_SIDE, Emlyn.FIRST_TEAM_SIDE, Emlyn.EXTRA_TIME, Emlyn.PITCH_TOP_LIMIT,
         Emlyn.ENERGY_DRAIN, Emlyn.ENERGY_DRAIN + 1, Emlyn.BANNER_STATE, Emlyn.SHOWN_PLAYER_IDENTITIES, Emlyn.SHOWN_PLAYER_IDENTITIES + 1, Emlyn.PAUSE_STATE, Emlyn.QUIT_REQUESTED, Emlyn.TICKS, Emlyn.ISR_PHASE,
         Emlyn.CURRENT_TASK, Emlyn.PLAYER1_CONTROLS, Emlyn.PLAYER2_CONTROLS};

   Match(Emlyn game) {
      this.game = game;
      code = game.code;
      tasks = new Runnable[] {game::drawOrderTask, this::contestBall, this::orders, game::bannerTask, game::scoreboardTask, game.roster::rotate, () -> game.ai.turn(), this::collisionsAndStep};
      phases = new Runnable[] {this::awaitKickOff, this::halfEnd, this::awaitKickOff, this::afterGoal, () -> {
      }, this::inPlay};
   }

   /** MATCH_STATE: bit 7 se puede disputar la pelota, bit 6 la camara la sigue, nibble bajo el rol del que ejecuta la reanudacion. */
   record State(int code) implements Entity.Cell {
      static final State KICKOFF = new State(0), HALF_END = new State(1), BACK_TO_CENTRE = new State(2), GOAL_PAUSE = new State(3), GOAL_CELEBRATION = new State(4), PLAY = Entity.Role.FREE.restart(),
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

   /** OPTION_GAME_MODE: 1 dos humanos enfrentados, 3 demostracion; si no, uno (0) o dos juntos (2) contra la computadora. */
   record Mode(int code) {
      boolean isHeadToHead() {
         return code == 1;
      }

      boolean isDemo() {
         return code == 3;
      }
   }

   Mode mode() {
      return new Mode(game.cells.get(Emlyn.OPTION_GAME_MODE));
   }

   /** El nivel de la computadora: 10 en demostracion (salto en demoAt), si no el elegido. */
   int skillLevel(int demoAt) {
      return code.branch(demoAt, mode().isDemo()) ? 10 : game.cells.get(Emlyn.OPTION_SKILL_LEVEL);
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

   /** $9A42: la tecla T (semifila 0xFB, bit 4) deja QUIT_REQUESTED en 0x10. */
   void readQuitKey() {
      code.at(0x9A44);
      int keys = game.in(0xFBFE, 0x9A44);
      game.cells.set(Emlyn.QUIT_REQUESTED, keys & 0x10 ^ 0x10);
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
      game.restart.ballIn();
      code.at(0x94A9);
      game.ei();
   }

   /** $9534: vuelve al menu, que lee en E como termino: 0xFF con la tecla T, 1 dejado en pausa, 0 terminado, con los goles en BC. */
   void leave() {
      game.leaveMatch();
      over = true;
   }

   /** $BA95: para reanudar, los siete quedan sin mando ni rol y nadie tiene la pelota. */
   void releasePlayers() {
      code.enter(0xBA95);
      code.at(0xBA97);
      game.roster.first(game::IY, 0xBA9B, 0xBABB, player -> {
         player.release();
         return false;
      });
      if (game.ball.isLoose()) {
         code.exit(0xBAC3);
         return;
      }
      game.ball.setLoose(0xBAC6);
      game.ball.speed(0);
      code.exit(0xBACD);
   }

   /** $7DD6: un segundo cada 50 ticks, parado antes del saque inicial, en el fin del tiempo y al cumplirse los minutos. Devuelve si hay que volver a escribirlo. */
   boolean clock() {
      code.enter(0x7DD6);
      if (state(0x7DD6).before(State.BACK_TO_CENTRE)) {
         code.exit(0x7DDB);
         return true;
      }
      int last = game.cells.get(Emlyn.CLOCK_LAST_SECOND_TICK);
      if ((game.cells.get(Emlyn.TICKS) - last & 0xFF) < 50) {
         code.exit(0x7DE7);
         return false;
      }
      game.cells.set(Emlyn.CLOCK_LAST_SECOND_TICK, last + 50 & 0xFF);
      int minutes = game.cells.get(Emlyn.CLOCK_MINUTES), seconds = game.cells.get(Emlyn.CLOCK_SECONDS);
      if (!code.branch(0x7DF8, seconds != 0) && game.cells.get(Emlyn.HALF_MINUTES) == minutes) {
         code.exit(0x7DFE);
         return false;
      }
      seconds = seconds + 1 & 0xFF;
      if (!code.branch(0x7E04, seconds < 60)) {
         seconds = 0;
         minutes = minutes + 1 & 0xFF;
      }
      game.cells.set(Emlyn.CLOCK_SECONDS, seconds);
      game.cells.set(Emlyn.CLOCK_MINUTES, minutes);
      game.squad.tire(0x7E10);
      return true;
   }

   private void collisionsAndStep() {
      collisions();
      step();
   }

   /** $B710: el publico, al azar y pocas veces, y lo que toca segun MATCH_STATE. En la tabla estan los cinco estados con la pelota detenida y el juego abierto; las reanudaciones, que no estan, van con el juego. */
   private void step() {
      code.enter(0xB710);
      if (!code.branch(0xB715, game.cells.get(Emlyn.TICKS) >= 8)) {
         code.at(0xB717);
         int chance = game.R();
         if (!code.branch(0xB71C, (chance & 7) != 0))
            game.cells.set(Emlyn.SOUND_TRIGGERS + (code.branch(0xB723, (chance & 0x10) == 0) ? 3 : 4), 1);
      }
      State state = state(0xB72D);
      int phase = phases.length - 1;
      while (!code.branch(0xB737, state.code() == game.mem(PHASES + phase)))
         if (!code.branch(0xB73B, --phase >= 0)) {
            code.jump(0xB73E, 0xB973);
            inPlay();
            return;
         }
      code.jump(0xB74B, game.mem16(PHASE_ROUTINES + 2 * phase, 0));
      phases[phase].run();
   }

   /** $B7C7: antes del saque del medio: cuando todos estan en su lugar y la camara llego, 50 ticks. */
   private void awaitKickOff() {
      if (code.branch(0xB7CB, timerStarted())) {
         countDown();
         return;
      }
      code.at(0xB7D1);
      if (code.branch(0xB7D4, code.call(0xBF0D, () -> {
         boolean pressed = spacePressed(0xBF0D);
         code.exit(0xBF10);
         return pressed;
      }))) {
         game.appear();
         return;
      }
      code.at(0xB7D8);
      if (game.roster.first(game::IY, 0xB7DC, 0xB7F0, player -> !player.settled()) == null && !code.branch(0xB7FE, !game.camera.arrived(0xB7F4))) {
         code.at(0xB800);
         code.call(game::clearBanner);
         code.at(0xB803);
         code.call(this::startTimer);
      }
      code.exit(0xB806);
   }

   private boolean spacePressed(int at) {
      code.at(at);
      return (game.in(0x7FFE, at) & 1) == 0;
   }

   /** $B821: el silbato suena de los 23 ticks en adelante, con el reloj detenido. */
   private void countDown() {
      int left = timerLeft(0xB823, 50), elapsed = 50 - left;
      if (code.branch(0xB826, left <= 0)) {
         kickOff();
         return;
      }
      if (!code.branch(0xB82A, elapsed < 23)) {
         game.cells.set(Emlyn.SOUND_TRIGGERS, elapsed);
         game.cells.set(Emlyn.CLOCK_LAST_SECOND_TICK, game.cells.get(Emlyn.TICKS));
      }
      code.exit(0xB806);
   }

   /** $B837: empieza el juego: saca el 7 del equipo de KICKOFF_SIDE, hacia atras. */
   private void kickOff() {
      game.cells.set(Emlyn.ROSTER_FROZEN, 0);
      state(0xB83E, State.PLAY);
      code.at(0xB843);
      game.roster.first(game::IY, 0xB847, 0xB894, player -> {
         kickOff(player);
         return false;
      });
      game.ball.kickerLockout(0xFF);
      game.ai.aimKick(code.branch(0xB8A3, game.cells.get(Emlyn.KICKOFF_SIDE) < 0x80) ? 0x28 : 0x58);
      game.ball.kickType(1);
      game.ball.kickPower(1);
      game.cells.set(Emlyn.PITCH_TOP_LIMIT, 0x3F);
      code.exit(0xB8B8);
   }

   /** $B847: el mando del 8 y el 9 del primer equipo y del 9 del otro sale de una tabla por modo; el 7 que saca se queda con la pelota. IX apunta a la tabla como en el original. */
   private void kickOff(Player player) {
      code.at(0xB847);
      code.call(player::refreshFitness);
      int controls = KICKOFF_CONTROLS + game.cells.get(Emlyn.OPTION_GAME_MODE);
      code.at(0xB855);
      game.push(controls);
      code.at(0xB856);
      game.IX(game.pop());
      int first = firstTeam().code() ^ player.identity(0xB85B).code();
      int group = !code.branch(0xB860, first != 8) ? 0 : !code.branch(0xB869, first != 9) ? 4 : !code.branch(0xB872, first != 0x89) ? 8 : -1;
      if (group >= 0)
         player.control(0xB877, new Entity.Control(game.mem(controls + group)));
      else if (!code.branch(0xB884, (game.cells.get(Emlyn.KICKOFF_SIDE) ^ player.identity(0xB87F).code()) != 7)) {
         Entity.Identity kicker = player.identity(0xB886);
         game.ball.lastTouch(0xB889, kicker);
         game.ball.lastKicker(kicker);
         game.ball.heldBy(0xB891, player);
      }
   }

   /** $B8C7: fin del tiempo: cuando salieron todos, o con Space, cambian de lado. */
   private void halfEnd() {
      if (!code.branch(0xB8D1, !game.camera.arrived(0xB8C7)))
         game.cells.set(Emlyn.ROSTER_FROZEN, 0xFF);
      if (!code.branch(0xB8DE, spacePressed(0xB8DA)) && !everyoneLeft()) {
         code.exit(0xB8B8);
         return;
      }
      int score = game.cells.get16(Emlyn.SCORE);
      game.cells.set16(Emlyn.SCORE, (score & 0xFF) << 8 | score >> 8);
      Entity.Identity first = new Entity.Identity(firstTeam().code() ^ 0x80);
      first.store(game, Emlyn.FIRST_TEAM_SIDE);
      if (code.branch(0xB8FF, first.isLeft()) || extraTime((score & 0xFF) == score >> 8))
         newHalf();
      else
         finish();
   }

   private boolean everyoneLeft() {
      code.at(0xB8E0);
      for (int left = 22; left > 0; left--) {
         code.at(0xB8E7);
         if (code.branch(0xB8E8, game.mem(Emlyn.PLAYERS_ENTERED + 22 - left) != 0))
            return false;
         code.djnz(left, 0xB8EB, 0xB8E7);
      }
      return true;
   }

   /** $B901: empatados, con la opcion y una sola vez: dos tiempos mas, de un tercio. */
   private boolean extraTime(boolean draw) {
      if (code.branch(0xB905, game.cells.get(Emlyn.EXTRA_TIME) != 0) || code.branch(0xB90B, game.cells.get(Emlyn.OPTION_EXTRA_TIME) == 0) || code.branch(0xB90F, !draw))
         return false;
      int left = game.cells.get(Emlyn.OPTION_HALF_LENGTH) + 2 & 0xFF, third = -1;
      do {
         third++;
         left -= 3;
      } while (code.branch(0xB91B, left >= 0));
      game.cells.set(Emlyn.HALF_MINUTES, third);
      game.cells.set(Emlyn.EXTRA_TIME, third);
      return true;
   }

   /** $B926: al menu con los goles; si no se entro desde el, otro partido. */
   private void finish() {
      if (code.branch(0xB92B, game.cells.get(Emlyn.MENU_RETURN_ADDRESS + 1) < 0x78)) {
         game.E(0);
         game.BC(game.cells.get16(Emlyn.SCORE));
         code.jump(0xB93A, 0x9534);
         leave();
      } else {
         code.at(0xB92D);
         game.di();
         code.at(0xB92E);
         code.call(game::swapTeamBadges);
         code.jump(0xB931, 0x93CB);
         begin();
      }
   }

   private void newHalf() {
      code.at(0xB93D);
      for (int player = 0; player < 22; player++) {
         code.at(0xB944);
         game.wMem(Emlyn.PLAYERS_ENTERED + player, 0);
         code.djnz(22 - player, 0xB946, 0xB944);
      }
      code.at(0xB948);
      game.roster.first(game::IY, 0xB94E, 0xB95D, player -> {
         player.vanish();
         return false;
      });
      game.cells.set(Emlyn.KICKOFF_SIDE, 0);
      state(0xB964, State.KICKOFF);
      game.cells.set(Emlyn.ROSTER_FROZEN, 0);
      game.cells.set(Emlyn.CLOCK_MINUTES, 0);
      code.at(0xB96D);
      code.call(game::drawTeamNames);
      code.exit(0xB970);
   }

   /** $B973: con la pelota en juego: se cumple el tiempo, o entra un gol. */
   private void inPlay() {
      if (!code.branch(0xB977, !timerStarted()) && !code.branch(0xB97E, State.PLAY.before(state(0xB979)))) {
         code.exit(0xB980);
         return;
      }
      if (!code.branch(0xB987, game.cells.get(Emlyn.CLOCK_SECONDS) != 0) && code.branch(0xB991, game.cells.get(Emlyn.CLOCK_MINUTES) == game.cells.get(Emlyn.HALF_MINUTES)))
         endHalf();
      else if (isGoal())
         goal();
      else
         code.exit(0xB9AB);
   }

   private void endHalf() {
      stopTimer();
      state(0xB99C, State.HALF_END);
      game.cells.set(Emlyn.SOUND_TRIGGERS + 1, 1);
      code.at(0xB9A2);
      code.call(this::releasePlayers);
      code.at(0xB9A5);
      code.call(game.ball::toCentre);
      code.at(0xB9A8);
      code.call(game::clearBanner);
      code.exit(0xB9AB);
   }

   /** $B9AE: salio, no por una falta, entre los palos y bajo el travesaño, sin una reanudacion en curso. */
   private boolean isGoal() {
      Ball.Out out = game.ball.out();
      if (code.branch(0xB9B2, !out.isPending()) || code.branch(0xB9B7, out.equals(Ball.Out.FOUL)) || code.branch(0xB9BE, game.ball.outHeight() >= 0x1E))
         return false;
      int y = game.ball.outY();
      return !code.branch(0xB9C5, y < 0x5E) && !code.branch(0xB9C9, y >= 0x81) && !code.branch(0xB9D0, !state(0xB9CB).taker().equals(Entity.Role.FREE));
   }

   /** $B9D2: suma en el arco donde entro. Si no fue en contra y el goleador esta en pantalla, lo festeja. */
   private void goal() {
      int score = Emlyn.SCORE + (code.branch(0xB9D9, game.ball.outOnRight()) ? 0 : 1);
      code.at(0xB9DC);
      game.cells.store(score, game.cells.value(score) + 1 & 0xFF);
      game.cells.set(Emlyn.SOUND_TRIGGERS, 1);
      game.ball.attendOut();
      code.at(0xB9EA);
      code.call(this::releasePlayers);
      Player scorer = null;
      if (!code.branch(0xB9F8, game.ball.lastKicker(0xB9ED).isLeft() == game.ball.outOnRight())) {
         code.at(0xB9FD);
         game.IX(Emlyn.ENTITIES + 6);
         Entity.Identity kicker = game.ball.lastKicker(0xBA01);
         game.ball.lastTouch(0xBA04, kicker);
         scorer = game.roster.first(game::IX, 0xBA07, 0xBA0C, player -> code.branch(0xBA0A, player.identity(0xBA07).equals(kicker)));
      }
      if (scorer == null) {
         code.at(0xBA10);
         code.call(this::startTimer);
      } else
         game.cells.set(Emlyn.ROSTER_FROZEN, 0xFF);
      state(0xBA1E, scorer == null ? State.GOAL_PAUSE : State.GOAL_CELEBRATION);
      game.restart.step(0);
      code.exit(0xBA26);
   }

   /** $BA29: 125 ticks despues del gol, al medio; saca el que lo recibio. */
   private void afterGoal() {
      game.cells.set(Emlyn.SOUND_TRIGGERS + 2, 125);
      if (!code.branch(0xBA31, timerLeft(0xBA2E, 125) > 0)) {
         code.at(0xBA33);
         code.call(game.ball::toCentre);
         state(0xBA38, State.BACK_TO_CENTRE);
         game.cells.set(Emlyn.KICKOFF_SIDE, code.branch(0xBA3F, !rightEndInView()) ? 0 : 0x80);
      }
      code.exit(0xBA46);
   }

   private int timerLeft(int call, int ticks) {
      code.at(call);
      return code.call(0xB6FA, () -> timerLeft(ticks));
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
      code.call(game.ball::toCentre);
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
      game.command.cool();
   }

   /** $B0E8: tarea 2: cada jugador, del 6 al 0, cumple su orden; despues el que lleva la pelota pide el mando de su equipo. */
   private void orders() {
      code.enter(0xB0E8);
      code.at(0xB0E8);
      game.IY(Emlyn.ENTITIES + 6);
      game.cells.set(Emlyn.SCRATCH_ENTITY, 6);
      do {
         game.command.chooseNobody();
         game.iy().obey();
      } while (nextToObey());
      while (game.command.claim())
         nextToObey();
      code.exit(0xB155);
   }

   private boolean nextToObey() {
      code.at(0xB118);
      game.IY(game.IY() - 1 & 0xFFFF);
      code.at(0xB11D);
      int left = game.cells.value(Emlyn.SCRATCH_ENTITY) - 1 & 0xFF;
      game.cells.store(Emlyn.SCRATCH_ENTITY, left);
      return code.branch(0xB11E, left < 0x80);
   }

   /** $AE63: tarea 1 del bucle principal: con el contacto permitido, las entidades del 6 al 0 (menos el poseedor) prueban si les llega la pelota; la primera que la toca termina la tarea. IX recorre las entidades como en el original. */
   void contestBall() {
      code.enter(0xAE63);
      if (!code.branch(0xAE67, game.ball.touchCooldown() == 0)) {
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
}
