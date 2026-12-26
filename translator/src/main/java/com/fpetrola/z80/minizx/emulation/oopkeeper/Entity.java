package com.fpetrola.z80.minizx.emulation.oopkeeper;

import java.util.Arrays;

/** Vista de una entidad (6 jugadores en pantalla y la pelota): una columna de las tablas paralelas, base = ENTITIES + indice. Su estado esta en Emlyn.cells, por direccion: dos vistas con la misma base son la misma entidad. */
class Entity {
   enum Action {
      RUN, BALL_OVERHEAD, READY, JUMP, DIVE, DIVE_OTHER_SIDE, STRETCH, STRETCH_OTHER_SIDE, HEADER, PUNT, CROUCH, SLIDE, VOLLEY, CELEBRATE, FOULED;

      boolean atLeast(Action other) {
         return compareTo(other) >= 0;
      }
   }

   /** ENTITY_JOYSTICK: direcciones en los 4 bits bajos (indice de JOYSTICK_TO_DIRECTION) y disparo en el bit 4; el juego lo prueba con CP $10 o con BIT 4. */
   record Joystick(int code) implements Cell {
      boolean isIdle() {
         return code == 0;
      }

      boolean isFire() {
         return code >= 0x10;
      }

      boolean hasFireBit() {
         return (code & 0x10) != 0;
      }

      Joystick directionsOnly() {
         return new Joystick(code & 0x0F);
      }

      Joystick or(Joystick other) {
         return new Joystick(code | other.code);
      }

      Joystick asOrder() {
         return new Joystick(code | 0x80);
      }

      /** Rumbo de JOYSTICK_TO_DIRECTION para estos bits (LD A,(HL) en at). */
      int direction(Emlyn game, int at) {
         game.code.at(at);
         return game.mem(Emlyn.JOYSTICK_TO_DIRECTION + code);
      }

      /** $D11B (CALL en call), la inversa: los bits que llevan hacia ese rumbo. */
      static Joystick toward(Emlyn game, int call, int direction) {
         game.code.at(call);
         return game.code.call(0xD11B, () -> {
            game.code.at(0xD128);
            int bits = game.mem(Emlyn.DIRECTION_TO_JOYSTICK + (direction >> 4 & 7));
            game.code.exit(0xD129);
            return new Joystick(bits);
         });
      }
   }

   /** Un byte del juego con nombre: solo el tipo lo interpreta; afuera se escribe a memoria o se carga en A. */
   interface Cell {
      int code();

      default void store(Emlyn game, int address) {
         game.cells.set(address, code());
      }

      default void toA(Emlyn game) {
         game.A(code());
      }
   }

   /** Lo que hace en su turno un jugador de la computadora segun su rol. Toda conducta termina el turno ($B42A). */
   interface Conduct {
      void play(Player player);
   }

   /** ENTITY_STATE: el rol, indice de la tabla $C778; con el bit 7 marca a la entidad de los otros 7 bits. Los 5 a 12 son reanudaciones (el nibble bajo de MATCH_STATE). */
   record Role(int code) implements Cell {
      static final Role FREE = new Role(0), CHASER = new Role(1), SUPPORT_AHEAD = new Role(2), SUPPORT_SIDE = new Role(3), SUPPORT_BEHIND = new Role(4), THROW_IN = new Role(5), CORNER = new Role(6),
            CORNER_AIM = new Role(7), PLACE_BALL = new Role(8), GOAL_KICK = new Role(9), KEEPER_WITH_BALL = new Role(10), FREE_KICK = new Role(11), PENALTY = new Role(12);

      static Role marking(int entity) {
         return new Role(entity | 0x80);
      }

      boolean isMarker() {
         return code >= 0x80;
      }

      int marked() {
         return code & 0x7F;
      }

      boolean takesRestart() {
         return !isMarker() && !before(THROW_IN);
      }

      boolean isCorner() {
         return equals(CORNER) || equals(CORNER_AIM);
      }

      boolean before(Role other) {
         return code < other.code;
      }

      int entryIn(int table) {
         return table + 2 * code;
      }

      /** Su conducta en una tabla por estado como $C778; outside para un estado que no esta en la tabla. */
      Conduct conductIn(Conduct[] table, Conduct outside) {
         return code < table.length ? table[code] : outside;
      }

      Match.State restart() {
         return new Match.State(0xC0 | code);
      }
   }

   /** ENTITY_IDENTITY, y con el mismo formato LAST_TOUCH_IDENTITY, ATTACKING_SIDE y FIRST_TEAM_SIDE: bit 7 el equipo que ataca hacia la izquierda, los otros 7 el numero (0 el arquero). */
   record Identity(int code) implements Cell {
      boolean isLeft() {
         return code >= 0x80;
      }

      int number() {
         return code & 0x7F;
      }

      boolean isKeeper() {
         return number() == 0;
      }

      int teamBit() {
         return code & 0x80;
      }

      /** Desde un byte de equipo: su jugador con ese numero. */
      Identity player(int number) {
         return new Identity(code | number);
      }

      boolean sameTeam(Identity other) {
         return ((code ^ other.code) & 0x80) == 0;
      }
   }

   /** ENTITY_CONTROL: bit 7 tiene el mando, bit 6 lo ejerce la computadora, los bits bajos cual jugador (PLAYERn_CONTROLS). */
   record Control(int code) implements Cell {
      static final Control NONE = new Control(0);

      boolean hasControl() {
         return code >= 0x80;
      }

      boolean byComputer() {
         return (code & 0x40) != 0;
      }

      boolean isHuman() {
         return (code & 0xC0) == 0x80;
      }

      boolean isUncontrolled() {
         return (code & 0xC0) == 0;
      }

      int player() {
         return code & 0x7F;
      }
   }

   /** Rumbos de ENTITY_DIRECTION (de a 0x10, 0x00 arriba): hacia cada arco y media vuelta. */
   static final int RIGHT = 0x20, LEFT = 0x60, HALF_TURN = 0x40;

   final Emlyn game;
   final Z80Code code;
   final int base;

   Entity(Emlyn game, int base) {
      this.game = game;
      this.base = base;
      code = game.code;
   }

   /** Las columnas de la tabla: cada entidad guarda las suyas en campos (CELLS, en Emlyn.cells). */
   static final int[] COLUMNS = {Emlyn.ENTITY_Y, Emlyn.ENTITY_X_LOW, Emlyn.ENTITY_X_HIGH, Emlyn.ENTITY_HEIGHT, Emlyn.ENTITY_SPEED, Emlyn.ENTITY_DIRECTION, Emlyn.ENTITY_ACTION,
         Emlyn.ENTITY_Y_FRACTION, Emlyn.ENTITY_X_FRACTION, Emlyn.ENTITY_STATE, Emlyn.ENTITY_FROZEN, Emlyn.ENTITY_JOYSTICK, Emlyn.ENTITY_IDENTITY, Emlyn.ENTITY_CONTROL, Emlyn.ENTITY_SPEED_BANK,
         Emlyn.ENTITY_ANIMATION, Emlyn.ENTITY_TURN_COOLDOWN, Emlyn.ENTITY_SIDESTEP, Emlyn.ENTITY_ORDER, Emlyn.ENTITY_FIRE_HELD, Emlyn.ENTITY_QUICK_TURN, Emlyn.ENTITY_TACKLE,
         Emlyn.ENTITY_JUMP_PHASE, Emlyn.ENTITY_ACTION_TIMER, Emlyn.ENTITY_ACCELERATION, Emlyn.ENTITY_SPRITE_FRAME, Emlyn.ENTITY_SPRITE_ROWS, Emlyn.ENTITY_SPRITE_BUFFER_LOW,
         Emlyn.ENTITY_SPRITE_BUFFER_HIGH};

   static final int[] CELLS = java.util.stream.IntStream.range(0, 8).flatMap(row -> Arrays.stream(COLUMNS).map(column -> Emlyn.ENTITIES + row + column)).toArray();

   int get(int field) {
      return game.cells.get(base + field);
   }

   void set(int field, int value) {
      game.cells.set(base + field, value);
   }

   void set(int field, Cell value) {
      set(field, value.code());
   }

   int index() {
      return base - Emlyn.ENTITIES;
   }

   private Identity identity() {
      return new Identity(get(Emlyn.ENTITY_IDENTITY));
   }

   Identity identity(int at) {
      code.at(at);
      return identity();
   }

   boolean isKeeper() {
      return identity().isKeeper();
   }

   boolean attacksLeft() {
      return identity().isLeft();
   }

   Action action() {
      return Action.values()[get(Emlyn.ENTITY_ACTION)];
   }

   void action(Action action) {
      set(Emlyn.ENTITY_ACTION, action.ordinal());
   }

   int actionTimer() {
      return get(Emlyn.ENTITY_ACTION_TIMER);
   }

   void actionTimer(int cycles) {
      set(Emlyn.ENTITY_ACTION_TIMER, cycles);
   }

   int height() {
      return get(Emlyn.ENTITY_HEIGHT);
   }

   void height(int height) {
      set(Emlyn.ENTITY_HEIGHT, height);
   }

   /** El rol, sin aviso al reloj: se accede con HL. */
   Role role() {
      return new Role(game.cells.value(base + Emlyn.ENTITY_STATE));
   }

   void role(Role role) {
      game.cells.store(base + Emlyn.ENTITY_STATE, role.code());
   }

   Role role(int at) {
      code.at(at);
      return new Role(get(Emlyn.ENTITY_STATE));
   }

   void role(int at, Role role) {
      code.at(at);
      set(Emlyn.ENTITY_STATE, role);
   }

   Joystick joystick(int at) {
      code.at(at);
      return new Joystick(get(Emlyn.ENTITY_JOYSTICK));
   }

   Joystick fireHeld(int at) {
      code.at(at);
      return new Joystick(get(Emlyn.ENTITY_FIRE_HELD));
   }

   Control control(int at) {
      code.at(at);
      return new Control(get(Emlyn.ENTITY_CONTROL));
   }

   void control(int at, Control control) {
      code.at(at);
      set(Emlyn.ENTITY_CONTROL, control);
   }

   boolean frozen() {
      return get(Emlyn.ENTITY_FROZEN) != 0;
   }

   int jumpPhase() {
      return get(Emlyn.ENTITY_JUMP_PHASE);
   }

   void jumpPhase(int phase) {
      set(Emlyn.ENTITY_JUMP_PHASE, phase);
   }

   int direction() {
      return get(Emlyn.ENTITY_DIRECTION);
   }

   void direction(int direction) {
      set(Emlyn.ENTITY_DIRECTION, direction);
   }

   int speed() {
      return get(Emlyn.ENTITY_SPEED);
   }

   void speed(int speed) {
      set(Emlyn.ENTITY_SPEED, speed);
   }

   int y() {
      return get(Emlyn.ENTITY_Y);
   }

   void y(int y) {
      set(Emlyn.ENTITY_Y, y);
   }

   int xLow() {
      return get(Emlyn.ENTITY_X_LOW);
   }

   void xLow(int x) {
      set(Emlyn.ENTITY_X_LOW, x);
   }

   int xHigh() {
      return get(Emlyn.ENTITY_X_HIGH);
   }

   void xHigh(int x) {
      set(Emlyn.ENTITY_X_HIGH, x);
   }

   /** La X entera, que el juego lee y escribe de a una mitad por instruccion: la baja en at y la alta en atHigh. */
   int x(int at, int atHigh) {
      code.at(at);
      int low = xLow();
      code.at(atHigh);
      return xHigh() << 8 | low;
   }

   void x(int at, int atHigh, int x) {
      code.at(at);
      xLow(x & 0xFF);
      code.at(atHigh);
      xHigh(x >> 8);
   }

   int speedBank() {
      return get(Emlyn.ENTITY_SPEED_BANK);
   }

   void releaseJoystick() {
      set(Emlyn.ENTITY_JOYSTICK, 0);
   }

   /** El resto del juego recibe "la entidad" en IY (o IX): asi se la pasa quien llama a sus rutinas. */
   void targetSelf(int at) {
      code.at(at);
      game.push(game.IY());
      code.at(at + 2);
      game.IX(game.pop());
      game.geometry.copyB(at + 4, this);
   }

   void asIY() {
      game.IY(base);
   }

   void asIX() {
      game.IX(base);
   }

   /** $A04B: avanza un paso de Y_STEP_TABLE y X_STEP_TABLE segun rumbo, velocidad y banco; Y queda entre PITCH_TOP_LIMIT y 168 (al tope se frena), X no baja de 0. Es el unico codigo que cambia posiciones, de jugadores y pelota. */
   void move() {
      int row = direction() & 0x18;
      if (!code.branch(0xA055, index() != 7))
         row = (row << 2) + 0x60 & 0xFF;
      row |= speed() >> 3 & 0x1E;
      row |= speedBank();
      if (!code.branch(0xA075, (direction() & 0x28) != 0x28))
         row ^= 0x40;
      moveY(word(0xA082, Emlyn.Y_STEP_TABLE + row));
      moveX(word(0xA0C6, Emlyn.X_STEP_TABLE + row));
   }

   private int word(int at, int address) {
      code.at(at);
      int low = game.mem(address);
      code.at(at + 2);
      return game.mem(address + 1) << 8 | low;
   }

   private void moveY(int step) {
      int y = y() << 8;
      y |= get(Emlyn.ENTITY_Y_FRACTION);
      int heading = direction() - 0x20 & 0xFF;
      if (code.branch(0xA090, heading == 0))
         return;
      if (code.branch(0xA094, heading == 0x40))
         return;
      int stepped, row;
      if (code.branch(0xA096, heading < 0x40)) {
         stepped = y + step;
         row = stepped >> 8 & 0xFF;
         if (!code.branch(0xA0B1, row < 0xA9)) {
            speed(0);
            row = 0xA8;
         }
      } else {
         stepped = y - step;
         boolean above = stepped < 0;
         if (!code.branch(0xA09A, above)) {
            above = stepped >> 8 < game.match.pitchTop();
         }
         row = stepped >> 8;
         if (above) {
            row = game.match.pitchTop();
            speed(0);
            code.jump(0xA0AB, 0xA0B9);
         } else
            code.jump(0xA0A2, 0xA0B9);
      }
      y(row);
      set(Emlyn.ENTITY_Y_FRACTION, stepped & 0xFF);
   }

   private void moveX(int step) {
      int x = get(Emlyn.ENTITY_X_FRACTION);
      x |= xLow() << 8;
      int heading = direction();
      if (code.branch(0xA0D3, heading == 0))
         return;
      int high = xHigh();
      if (code.branch(0xA0DA, heading == 0x40))
         return;
      if (code.branch(0xA0DC, heading < 0x40)) {
         x += step;
         high = high + (x >> 16) & 0xFF;
      } else {
         x -= step;
         high -= x < 0 ? 1 : 0;
         if (!code.branch(0xA0E2, high >= 0)) {
            high = x = 0;
            code.jump(0xA0E8, 0xA0ED);
         }
      }
      set(Emlyn.ENTITY_X_FRACTION, x & 0xFF);
      xLow(x >> 8 & 0xFF);
      xHigh(high);
   }
}
