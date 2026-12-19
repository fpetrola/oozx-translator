package com.fpetrola.z80.minizx.emulation.oopkeeper;

/** La IA de la computadora: reparto de roles ($C614), el turno ($C6F2), el despacho por rol ($C760), la marca ($C794), el apoyo ($C843) y lo que hacen en las reanudaciones ($C911-$C9BD). Lee el partido por Match, pero es otro concepto y Match ya era mitad IA. */
class Ai {
   private static final int STATE_ROUTINES = 0xC778;
   private final Emlyn game;
   private final Z80Code code;

   Ai(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   /** $C6F2: decide ahora la entidad de la computadora en IY? El estado 0, las reanudaciones (5 o mas) y el perseguidor del equipo del humano, siempre; el resto cuando paso su periodo (DECISION_PERIODS; el del perseguidor rival sale del nivel). Devuelve a donde sigue el original: $C760 decide, $C6AC pasa a la entidad anterior, $B4AF la marca o el apoyo vuelve a su zona (formation). */
   int decides() {
      code.enter(0xC6F2);
      code.at(0xC6F2);
      int state = game.iy().state();
      code.at(0xC6F5);
      if (state == 0)
         return code.jump(0xC6F6, 0xC760);
      code.at(0xC6F6);
      int index;
      if ((state & 0x80) != 0) {
         code.at(0xC6FB);
         index = game.match.entityInTurn() + 5 & 0xFF;
         code.jump(0xC700, 0xC739);
      } else {
         code.jump(0xC6F8, 0xC702);
         code.at(0xC702);
         if (state >= 5)
            return code.jump(0xC704, 0xC760);
         code.at(0xC706);
         if (state != 1) {
            code.jump(0xC708, 0xC739);
            index = state;
         } else
            return chaserDecides();
      }
      code.at(0xC739);
      game.wMem(Emlyn.PERIOD_INDEX_OPERAND, index);
      code.at(0xC73C);
      code.call(game::classifyCameraZone);
      if (game.flag(64, true)) {
         code.jump(0xC73F, 0xC83B);
         return formation();
      }
      code.at(0xC742);
      return periodElapsed(game.mem(Emlyn.PERIOD_INDEX_OPERAND));
   }

   /** $C70A: el perseguidor rival (testSkillLimitedEntity) copia los 3 bytes de su nivel de SKILL_TABLE: SKILL_LUCK_LIMIT, PUSH_AHEAD_CHANCE y su periodo. */
   private int chaserDecides() {
      code.at(0xC70A);
      code.call(game::testSkillLimitedEntity);
      if (game.flag(128, true))
         return code.jump(0xC70D, 0xC760);
      code.at(0xC712);
      int level = 10;
      if (game.mem(Emlyn.OPTION_GAME_MODE) == 3)
         code.jump(0xC717, 0xC71D);
      else {
         code.at(0xC719);
         level = game.mem(Emlyn.OPTION_SKILL_LEVEL);
      }
      int skill = Emlyn.SKILL_TABLE + 3 * level;
      code.at(0xC725);
      int luck = game.mem(skill & 0xFFFF);
      code.at(0xC726);
      game.wMem(Emlyn.SKILL_LUCK_LIMIT, luck);
      code.at(0xC72A);
      int push = game.mem(skill + 1 & 0xFFFF);
      code.at(0xC72B);
      game.wMem(Emlyn.PUSH_AHEAD_CHANCE, push);
      code.at(0xC72F);
      int period = game.mem(skill + 2 & 0xFFFF);
      code.at(0xC730);
      game.HL(Emlyn.DECISION_PERIODS);
      code.at(0xC733);
      code.call(game::teamIndexFromFirstTeam);
      code.at(0xC736);
      game.wMem(game.HL(), period);
      int team = game.A();
      code.jump(0xC737, 0xC744);
      return periodElapsed(team);
   }

   /** $C744: ROUND_ROBIN_LAPS - DECISION_STAMPS[indice] contra DECISION_PERIODS[indice]; si paso, anota la vuelta. DE, HL e IX quedan como en el original: la marca en reanudacion ($C916) usa HL. */
   private int periodElapsed(int index) {
      int stamp = Emlyn.DECISION_STAMPS + index;
      code.at(0xC745);
      game.DE(index);
      code.at(0xC74A);
      game.HL(stamp);
      code.at(0xC74B);
      game.push(stamp);
      code.at(0xC74C);
      game.IX(game.pop());
      code.at(0xC74E);
      int laps = game.mem(Emlyn.ROUND_ROBIN_LAPS);
      code.at(0xC751);
      int elapsed = laps - game.mem(stamp) & 0xFF;
      code.at(0xC754);
      if (elapsed < game.mem(stamp + 12))
         return code.jump(0xC757, 0xC6AC);
      code.at(0xC75A);
      int now = game.mem(Emlyn.ROUND_ROBIN_LAPS);
      code.at(0xC75D);
      game.wMem(stamp, now);
      return 0xC760;
   }

   /**
    * $C760: el rol de la entidad en IY segun ENTITY_STATE (con el bit 7, marca a la entidad de los otros 7 bits). Los roles en Java conducen y devuelven $B42A
    * (el arquero con la pelota, $CA60 al reanudar el juego); para los que siguen en el juego devuelve la direccion de la tabla $C778, ya saltada (JP (HL)), con HL = ella.
    */
   int dispatch() {
      code.enter(0xC760);
      code.at(0xC760);
      game.ball.asIX();
      code.at(0xC764);
      int state = game.iy().state();
      if (state >= 0x80) {
         code.jump(0xC768, 0xC792);
         code.at(0xC792);
         return game.drive(mark(state & 0x7F));
      }
      int entry = STATE_ROUTINES + 2 * state;
      code.at(0xC773);
      int low = game.mem(entry);
      code.at(0xC775);
      int role = game.mem(entry + 1) << 8 | low;
      code.jump(0xC777, role);
      switch (role) {
         case 0xCCC1:
            return game.drive(new Chaser(game).play());
         case 0xC841:
            code.at(0xC841);
            return game.drive(support(0x23));
         case 0xC9C0:
            code.jump(0xC9C2, 0xC843);
            return game.drive(support(0xDD));
         case 0xC9C5:
            return game.drive(square());
         case 0xD244:
            int held = game.drive(new Keeper(game, game.IY()).holdBall());
            if (held != 0xD6E3)
               return held;
         case 0xD6E3:
            return game.drive(new Keeper(game, game.IY()).guardGoal());
      }
      game.HL(role);
      return role;
   }

   /** $C9C5: el apoyo al costado (estado 3): SQUARE_SUPPORT_Y = su Y si esta a 0x21 o mas del lider en Y; si no, la del lider corrida de a 0x32 hasta quedar entre 0x41 y 0xA6 (primero hacia abajo si el lider esta arriba de el). Se ubica sin corrimiento. */
   private int square() {
      Geometry geometry = game.geometry;
      code.at(0xC9C5);
      geometry.copyA();
      code.at(0xC9C8);
      int leader = game.mem(Emlyn.POSSESSION_LEADER);
      code.at(0xC9CB);
      game.A(leader);
      code.call(game::entityIndexToIX);
      code.at(0xC9CE);
      geometry.copyB();
      code.at(0xC9D1);
      geometry.measureDeltas();
      code.at(0xC9D4);
      int dy = geometry.deltaY();
      code.at(0xC9D9);
      int y = geometry.aY();
      if (dy >= 0x21)
         code.jump(0xC9DC, 0xC9F1);
      else {
         code.at(0xC9DF);
         int other = geometry.bY();
         boolean down = other < y;
         if (!down)
            code.jump(0xC9E3, 0xC9EB);
         while (true) {
            if (down) {
               other = other + 0x32 & 0xFF;
               if (other < 0xA6) {
                  code.jump(0xC9E9, 0xC9F1);
                  break;
               }
            }
            other = other - 0x32 & 0xFF;
            if (other >= 0x41)
               break;
            code.jump(0xC9EF, 0xC9E5);
            down = true;
         }
         y = other;
      }
      code.at(0xC9F1);
      game.wMem(Emlyn.SQUARE_SUPPORT_Y, y);
      code.jump(0xC9F6, 0xC843);
      return support(0);
   }

   /** $C794: el que marca (IY) a la entidad marked la anota en MARKED_ENTITY_OPERAND. Devuelve a donde sigue el original: $B42A si tenia el disparo apretado (lo suelta); si no, una entrada de la conduccion: parado (practica, rival del primer equipo), a la formacion (fuera de su zona), segun la reanudacion ($C7CE) o al costado del marcado. */
   int mark(int marked) {
      Entity marker = game.iy();
      code.enter(0xC794);
      code.at(0xC794);
      game.wMem(Emlyn.MARKED_ENTITY_OPERAND, marked);
      if (firePressed(marker, 0xC797)) {
         code.at(0xC7A3);
         marker.releaseJoystick();
         return code.jump(0xC7A6, 0xB42A);
      }
      code.jump(0xC79F, 0xC7A9);
      code.at(0xC7A9);
      if (game.mem(Emlyn.OPTION_PRACTISE) == 0)
         code.jump(0xC7AD, 0xC7BE);
      else {
         code.at(0xC7AF);
         code.call(game::teamIndexFromFirstTeam);
         if (game.flag(64, true)) {
            code.at(0xC7B2);
            return standStill();
         }
         code.jump(0xC7B2, 0xC7BE);
      }
      code.at(0xC7BE);
      code.call(game::classifyCameraZone);
      if (game.flag(64, false)) {
         code.jump(0xC7C1, 0xC7CE);
         return markInRestart();
      }
      code.at(0xC7C1);
      code.jump(0xC7C3, 0xC83B);
      return formation();
   }

   /** $C7CE: en juego, corner o tiro libre (0xC6, 0xC7) y lateral (0xCB) se para al costado del marcado, en los tres ultimos alejandose antes de la pelota (keepDistance); en el saque de arco (0xC8 a 0xCA) un humano sale del area y el resto vuelve a la formacion; en el penal sale del area y de la medialuna. */
   private int markInRestart() {
      code.at(0xC7CE);
      int state = game.match.state();
      if (state < 0xC8) {
         code.jump(0xC7D3, 0xC7E4);
         if (state < 0xC6) {
            code.jump(0xC7E6, 0xC7EE);
            return markTarget();
         }
      } else if (state < 0xCB) {
         code.jump(0xC7D9, 0xC7C6);
         if (human(0xC7C6)) {
            code.jump(0xC7CB, 0xC911);
            return leaveArea();
         }
         code.jump(0xC7C9, 0xC7C3);
         code.jump(0xC7C3, 0xC83B);
         return formation();
      } else if (state == 0xCB)
         code.jump(0xC7D7, 0xC7E8);
      else {
         code.at(0xC7DB);
         game.geometry.copyA();
         code.at(0xC7DE);
         code.call(game::testInsideAreaOrArc);
         code.jump(0xC7E1, 0xC914);
         return stepOut();
      }
      code.at(0xC7E8);
      game.geometry.copyA();
      code.at(0xC7EB);
      int exit = keepDistance(0xC7EE);
      return exit != 0 ? exit : markTarget();
   }

   /** $C7B4: POSITION_B = su propia posicion, y conduce. */
   int standStill() {
      code.enter(0xC7B4);
      targetSelf(0xC7B4);
      return code.jump(0xC7BB, 0xB4AF);
   }

   /** PUSH IY; POP IX; CALL $B2FE desde at: POSITION_B = la entidad en IY, con IX igual que en el original. */
   private void targetSelf(int at) {
      code.at(at);
      game.push(game.IY());
      code.at(at + 2);
      game.IX(game.pop());
      code.at(at + 4);
      game.geometry.copyB();
   }

   /** $C83B: POSITION_B = su lugar en la formacion (loadFormationPosition), y conduce. */
   int formation() {
      code.enter(0xC83B);
      code.at(0xC83B);
      code.call(game::loadFormationPosition);
      return code.jump(0xC83E, 0xB4AF);
   }

   /** $C93C (CALL desde at): la maneja un humano (bits 7 y 6 de ENTITY_CONTROL == 0x80). */
   private boolean human(int at) {
      code.at(at);
      return code.call(0xC93C, () -> {
         code.at(0xC93C);
         int control = game.iy().control();
         code.at(0xC943);
         return (control & 0xC0) == 0x80;
      });
   }

   /** $C944 (CALL desde at): si es de un humano, ENTITY_FROZEN = 0x80: la IA le saca el mando mientras lo aparta. */
   private void takeOver(int at) {
      code.at(at);
      code.call(0xC944, () -> {
         if (!human(0xC944)) {
            code.exit(0xC947);
            return null;
         }
         code.at(0xC948);
         game.iy().set(Emlyn.ENTITY_FROZEN, 0x80);
         code.at(0xC94B);
         return null;
      });
   }

   /** $C911: dentro del area (testInsidePenaltyArea) sale caminando; si no, devuelve el mando (unfreeze). */
   int leaveArea() {
      code.at(0xC911);
      code.call(game::testInsidePenaltyArea);
      return stepOut();
   }

   /** $C914: con el acarreo de la prueba de area que hizo el llamador. */
   int stepOut() {
      if (game.flag(1, true)) {
         code.jump(0xC914, 0xC90A);
         return unfreeze();
      }
      return walkOut();
   }

   /** $C916: POSITION_B = HL (lo deja la prueba de area) 3 unidades hacia el centro, segun el extremo de la cancha a la vista; la IA toma el mando y conduce. */
   int walkOut() {
      code.at(0xC916);
      int step = 3;
      if (game.match.rightEndInView()) {
         code.jump(0xC91B, 0xC922);
         step = -3;
      } else
         code.jump(0xC920, 0xC925);
      code.at(0xC926);
      game.geometry.bX(game.HL() + step & 0xFFFF);
      takeOver(0xC929);
      return code.jump(0xC92C, 0xB4B2);
   }

   /**
    * $C94C (CALL desde back - 3): en la reanudacion del rival (LAST_TOUCH_IDENTITY de otro equipo), a menos de 65 de la pelota (POSITION_B) se aleja: direccion
    * contraria, o de costado a menos de 23 de las lineas de Y 0x41 y 0xA6 o pasada la linea inclinada a 33 del fondo; la IA toma el mando, WORK_DIRECTION = su
    * rumbo y conduce ($B4BB). Si no, devuelve el mando: un humano termina el turno ($B42A), el resto vuelve al llamador (devuelve 0).
    */
   int keepDistance(int back) {
      Entity entity = game.iy();
      Geometry geometry = game.geometry;
      game.push(back);
      code.enter(0xC94C);
      code.at(0xC94C);
      int touch = game.mem(Emlyn.LAST_TOUCH_IDENTITY);
      code.at(0xC94F);
      if (((touch ^ entity.identity()) & 0x80) == 0)
         return giveBack(entity, back, 0xC953);
      code.at(0xC955);
      geometry.measureDirection();
      code.at(0xC958);
      geometry.measureDistance();
      code.at(0xC95B);
      if (geometry.distanceHigh() != 0)
         return giveBack(entity, back, 0xC95F);
      code.at(0xC961);
      if (geometry.distanceLow() >= 0x41)
         return giveBack(entity, back, 0xC966);
      code.at(0xC968);
      int away = geometry.direction() ^ 0x40;
      code.at(0xC96D);
      geometry.direction(away);
      code.at(0xC970);
      int ballY = geometry.bY();
      code.at(0xC977);
      int margin;
      if (geometry.aY() < ballY) {
         code.jump(0xC97C, 0xC981);
         margin = ballY - 0x41 & 0xFF;
      } else
         margin = 0xA6 - ballY & 0xFF;
      if (margin < 0x17) {
         code.at(0xC987);
         geometry.direction(0x20);
         code.at(0xC98A);
         game.HL(geometry.aX());
         code.at(0xC98D);
         code.call(game::compareWithPositionBX);
         if (game.flag(1, false))
            code.jump(0xC990, 0xC997);
         else {
            code.at(0xC994);
            geometry.direction(0x60);
         }
      } else
         code.jump(0xC983, 0xC997);
      code.at(0xC999);
      game.A(0x21);
      code.call(game::testBeyondSlantedLine);
      if (game.flag(1, false)) {
         code.at(0xC99E);
         boolean left = game.mem(Emlyn.POSITION_B + 1) == 0;
         if (left)
            code.jump(0xC9A4, 0xC9A8);
         code.at(0xC9A8);
         geometry.direction(left ? 0x20 : 0x60);
      } else
         code.jump(0xC99C, 0xC9AB);
      takeOver(0xC9AB);
      code.at(0xC9AE);
      game.HL(game.pop());
      code.at(0xC9AF);
      int heading = entity.direction();
      code.at(0xC9B2);
      geometry.workDirection(heading);
      return code.jump(0xC9B5, 0xB4BB);
   }

   /** $C9B8 (saltando desde at): ENTITY_FROZEN = 0; un humano descarta el retorno y termina el turno, el resto vuelve al llamador. */
   private int giveBack(Entity entity, int back, int at) {
      code.jump(at, 0xC9B8);
      code.at(0xC9BA);
      entity.set(Emlyn.ENTITY_FROZEN, 0);
      code.jump(0xC9BD, 0xC92F);
      if (human(0xC92F)) {
         code.at(0xC933);
         if (!entity.frozen()) {
            code.at(0xC938);
            game.HL(game.pop());
            return code.jump(0xC939, 0xB42A);
         }
         code.exit(0xC937);
      } else
         code.exit(0xC932);
      game.pop();
      code.enter(back);
      return 0;
   }

   /** El joystick con el bit 4 o el disparo retenido (LD A,(IY-74) en at; OR (IY+7) en at + 3). */
   private boolean firePressed(Entity entity, int at) {
      code.at(at);
      int joystick = entity.joystick();
      code.at(at + 3);
      return (joystick | entity.get(Emlyn.ENTITY_FIRE_HELD)) >= 0x10;
   }

   /**
    * $C843: el apoyo en IY (estados 2, 3 y 4) con offset = su corrimiento en X respecto del lider (+35, 0, -35), que queda en WORK_DIRECTION. Con el disparo
    * apretado lo suelta y termina ($B42A); si no, se ubica (en las reanudaciones de MATCH_STATE 0xC6 o mas, supportInRestart) y devuelve la entrada de la conduccion.
    */
   int support(int offset) {
      Entity supporter = game.iy();
      code.enter(0xC843);
      code.at(0xC843);
      game.wMem(Emlyn.WORK_DIRECTION, offset);
      if (firePressed(supporter, 0xC846)) {
         code.at(0xC850);
         supporter.releaseJoystick();
         return code.jump(0xC854, 0xB42A);
      }
      code.jump(0xC84E, 0xC857);
      code.at(0xC857);
      game.geometry.copyA();
      code.at(0xC85A);
      int state = game.match.state();
      if (state >= 0xC6)
         return supportInRestart(state);
      code.jump(0xC85F, 0xC885);
      return place();
   }

   /** $C861: en corner, tiro libre (0xC6, 0xC7) y lateral (0xCB) se aleja de la pelota (keepDistance, POSITION_B = la pelota) antes de ubicarse; en el saque de arco (0xC8, 0xC9) sale del area; en el penal (0xCC) sale del area y de la medialuna. */
   private int supportInRestart(int state) {
      if (state < 0xC8 || state == 0xCB) {
         if (state == 0xCB) {
            code.jump(0xC863, 0xC872);
            code.jump(0xC879, 0xC865);
         }
         code.at(0xC865);
         game.ball.asIX();
         code.at(0xC869);
         game.geometry.copyB();
         code.at(0xC86C);
         int exit = keepDistance(0xC86F);
         if (exit != 0)
            return exit;
         code.jump(0xC86F, 0xC885);
         return place();
      }
      code.jump(0xC863, 0xC872);
      if (state < 0xCA) {
         code.jump(0xC874, 0xC911);
         return leaveArea();
      }
      if (state != 0xCC) {
         code.jump(0xC87D, 0xC885);
         return place();
      }
      code.at(0xC87F);
      code.call(game::testInsideAreaOrArc);
      if (game.flag(1, false)) {
         code.jump(0xC882, 0xC916);
         return walkOut();
      }
      code.at(0xC882);
      return place();
   }

   /**
    * $C885: pasada la linea inclinada a 19 del fondo (testBeyondSlantedLine) vuelve hacia adentro; si no, POSITION_B = el lider (POSSESSION_LEADER) mas el
    * corrimiento (con el signo cambiado para el equipo con el bit 7, sin bajar de 0), a su propia Y o, el estado 3, a SQUARE_SUPPORT_Y (operando de $C900 que
    * escribe $C9F1). Sigue en $C90A.
    */
   int place() {
      Entity supporter = game.iy();
      Geometry geometry = game.geometry;
      code.enter(0xC885);
      targetSelf(0xC885);
      code.at(0xC88E);
      game.A(0x13);
      code.call(game::testBeyondSlantedLine);
      if (game.flag(1, false))
         return escape(supporter);
      code.jump(0xC891, 0xC8CB);
      code.at(0xC8CB);
      int leader = game.mem(Emlyn.POSSESSION_LEADER);
      code.at(0xC8CE);
      game.A(leader);
      code.call(game::entityIndexToIX);
      code.at(0xC8D1);
      geometry.copyB();
      code.at(0xC8D6);
      int offset = (byte) game.mem(Emlyn.WORK_DIRECTION);
      if (offset >= 0)
         code.jump(0xC8DB, 0xC8DF);
      code.at(0xC8DF);
      if (supporter.identity() >= 0x80)
         offset = ~offset;
      else
         code.jump(0xC8E3, 0xC8EB);
      code.at(0xC8EB);
      int x = geometry.bX() + offset & 0xFFFF;
      if (x < 0x8000)
         code.jump(0xC8F1, 0xC8F6);
      else {
         code.at(0xC8F3);
         x = 0;
      }
      code.at(0xC8F6);
      geometry.bX(x);
      code.at(0xC8F9);
      int y;
      if (supporter.state() == 3) {
         code.at(0xC900);
         y = game.mem(Emlyn.SQUARE_SUPPORT_Y);
         code.jump(0xC902, 0xC907);
      } else {
         code.jump(0xC8FE, 0xC904);
         code.at(0xC904);
         y = geometry.aY();
      }
      code.at(0xC907);
      geometry.bY(y);
      return unfreeze();
   }

   /** $C893: cerca del fondo vuelve a Y 0x9F si esta arriba de 0x48, o entre 0x48 y 0x9F mirando abajo (rumbo 0x30 a 0x6F); si no, a 0x48. La X baja segun el extremo de la cancha a la vista. */
   private int escape(Entity supporter) {
      code.at(0xC893);
      int y = game.geometry.bY();
      boolean down = y < 0x48;
      if (down)
         code.jump(0xC898, 0xC8A7);
      else if (y >= 0x9F)
         code.jump(0xC89C, 0xC8B5);
      else {
         code.at(0xC89E);
         down = (supporter.direction() - 0x30 & 0xFF) < 0x40;
         if (!down)
            code.jump(0xC8A5, 0xC8B5);
      }
      code.at(down ? 0xC8A9 : 0xC8B7);
      boolean right = game.match.rightEndInView();
      if (down)
         code.jump(right ? 0xC8AF : 0xC8B3, 0xC8C1);
      else if (right)
         code.jump(0xC8BD, 0xC8C1);
      code.at(0xC8C1);
      game.geometry.bXLow(down ? right ? 0x41 : 0x34 : right ? 0x26 : 0x4F);
      code.at(0xC8C5);
      game.geometry.bY(down ? 0x9F : 0x48);
      return code.jump(0xC8C8, 0xB4B2);
   }

   /** $C90A: ENTITY_FROZEN = 0 (el humano recupera el mando que la IA le saco para apartarlo) y conduce. */
   int unfreeze() {
      code.enter(0xC90A);
      code.at(0xC90A);
      game.iy().set(Emlyn.ENTITY_FROZEN, 0);
      return code.jump(0xC90E, 0xB4B2);
   }

   /** $C7EE: el que marca (IY) se para al costado del marcado (MARKED_ENTITY_OPERAND, escrito en $C794): POSITION_B = el marcado + MARK_OFFSETS[direccion del marcado hacia la pelota, o hacia el arco propio en la zona 0]. Sigue en la conduccion ($B4AF). */
   int markTarget() {
      Geometry geometry = game.geometry;
      code.enter(0xC7EE);
      code.at(0xC7EE);
      int marked = game.mem(Emlyn.MARKED_ENTITY_OPERAND);
      code.at(0xC7F0);
      game.push(game.IY());
      code.at(0xC7F2);
      game.A(marked);
      code.call(game::entityIndexToIY);
      code.at(0xC7F5);
      geometry.copyA();
      code.at(0xC7F8);
      game.IY(game.pop());
      code.at(0xC7FA);
      if (game.mem(Emlyn.CAMERA_ZONE) != 0)
         code.jump(0xC7FE, 0xC803);
      else {
         code.at(0xC800);
         geometry.ownGoalAsB();
      }
      code.at(0xC803);
      geometry.measureDirection();
      code.at(0xC806);
      int direction = geometry.direction();
      int offset = Emlyn.MARK_OFFSETS + ((direction >> 3 | direction << 5) & 0xFF);
      code.at(0xC813);
      int y = geometry.aY();
      code.at(0xC816);
      y = y + game.mem(offset) & 0xFF;
      code.at(0xC817);
      geometry.bY(y);
      code.at(0xC81B);
      int dx = (byte) game.mem(offset + 1);
      if (dx >= 0)
         code.jump(0xC81E, 0xC821);
      code.at(0xC821);
      int x = geometry.aX();
      code.at(0xC825);
      geometry.bX(x + dx & 0xFFFF);
      return code.jump(0xC828, 0xB4AF);
   }

   /** $C614: reparto de roles: la pelota adelantada segun su velocidad es el destino; el equipo que ataca elige perseguidor y sus tres apoyos (estados 2, 3 y 4); despues el otro equipo elige perseguidor y pone un marcador sobre cada apoyo. Los apoyos quedan escritos en los operandos de $C65E, $C666 y $C66E, que se releen ahi. */
   void assignRoles() {
      code.at(0xC614);
      game.IX(game.ball.base);
      code.at(0xC618);
      game.geometry.copyB();
      code.at(0xC61B);
      int lead = game.mem(Emlyn.BALL_SPEED) >> 4;
      code.at(0xC626);
      game.A(lead);
      code.call(game::projectPositionBAlongHeading);
      code.at(0xC629);
      code.call(0xD46B, this::chooseChaser);
      code.at(0xC62C);
      int chaser = game.mem(Emlyn.CHOSEN_ENTITY);
      code.at(0xC62F);
      game.wMem(Emlyn.POSSESSION_LEADER, chaser);
      for (int role = 2; role <= 4; role++) {
         int at = 0xC632 + (role - 2) * 10;
         code.at(at);
         int supporter = code.call(0xD5AD, this::mostAdvancedFreeTeammate);
         code.at(at + 3);
         game.wMem(Emlyn.MARKED_ATTACKER_OPERANDS + (role - 2) * 8, supporter);
         code.at(at + 6);
         game.ix().state(role);
      }
      code.at(0xC650);
      int side = game.mem(Emlyn.ATTACKING_SIDE);
      code.at(0xC655);
      game.wMem(Emlyn.ATTACKING_SIDE, side ^ 0x80);
      code.at(0xC658);
      code.call(0xD46B, this::chooseChaser);
      for (int support = 0; support < 3; support++) {
         int at = 0xC65B + support * 8;
         code.at(at);
         code.call(0xD5AD, this::mostAdvancedFreeTeammate);
         code.at(at + 3);
         int attacker = game.mem(Emlyn.MARKED_ATTACKER_OPERANDS + support * 8);
         code.at(at + 5);
         code.call(0xC6C1, () -> markOrSupport(attacker));
      }
   }

   private boolean rival(int sideAt, int identityAt, Entity entity) {
      code.at(sideAt);
      int side = game.mem(Emlyn.ATTACKING_SIDE);
      code.at(identityAt);
      return ((side ^ entity.identity()) & 0x80) != 0;
   }

   /** $C6C1: el defensor en IX marca al atacante (estado 0x80 + su entidad); sin atacante (7) es apoyo 3, o 4 si un companero ya tiene el 3. */
   private Void markOrSupport(int attacker) {
      code.at(0xC6C1);
      int state = attacker | 0x80;
      if (attacker != 7)
         code.jump(0xC6C3, 0xC6EC);
      else
         state = supportSlot();
      code.at(0xC6EE);
      game.ix().state(state);
      code.exit(0xC6F1);
      return null;
   }

   private int supportSlot() {
      code.at(0xC6C5);
      game.B(7);
      code.at(0xC6C7);
      game.IY(Emlyn.ENTITIES + 6);
      for (int b = 7; b > 0; b--) {
         code.at(0xC6CB);
         int me = game.ix().identity();
         code.at(0xC6CE);
         if (me == game.iy().identity())
            code.jump(0xC6D1, 0xC6E0);
         else {
            code.at(0xC6D3);
            if (((me ^ game.iy().identity()) & 0x80) != 0)
               code.jump(0xC6D6, 0xC6E0);
            else {
               code.at(0xC6D9);
               if (game.iy().state() == 3) {
                  code.jump(0xC6DE, 0xC6E8);
                  code.jump(0xC6EA, 0xC6EE);
                  return 4;
               }
            }
         }
         code.at(0xC6E0);
         game.IY(game.IY() - 1);
         code.djnz(b, 0xC6E2, 0xC6CB);
      }
      code.jump(0xC6E6, 0xC6EE);
      return 3;
   }

   /** $D46B: el perseguidor del equipo ATTACKING_SIDE en CHOSEN_ENTITY. El poseedor, si es de ese equipo; si no, 1 de cada 8 ticks el mas cercano a POSITION_B entre los libres (en una reanudacion se queda el que estaba), y los otros ticks POSSESSION_LEADER. El elegido recibe el mando de su equipo si hace falta. */
   private Void chooseChaser() {
      code.at(0xD46D);
      game.wMem(Emlyn.CHOSEN_ENTITY, 0xFF);
      code.at(0xD470);
      game.wMem(Emlyn.MIN_DISTANCE + 1, 0xFF);
      code.at(0xD473);
      int owner = game.mem(Emlyn.BALL_OWNER);
      if (owner >= 0x80) {
         code.jump(0xD477, 0xD4C1);
         return reelect();
      }
      code.at(0xD47A);
      game.A(owner);
      code.call(game::entityIndexToIY);
      if (rival(0xD47D, 0xD480, game.iy())) {
         code.jump(0xD483, 0xD4C1);
         return reelect();
      }
      code.at(0xD486);
      int state = game.iy().state();
      if (state == 1) {
         code.jump(0xD48B, 0xD4B4);
         return ownerChases();
      }
      if (state > 1) {
         code.jump(0xD48D, 0xD4C1);
         return reelect();
      }
      code.at(0xD48F);
      game.iy().state(1);
      code.at(0xD493);
      game.B(7);
      code.at(0xD495);
      game.IX(Emlyn.ENTITIES + 6);
      for (int b = 7; b > 0; b--) {
         if (rival(0xD499, 0xD49C, game.ix()))
            code.jump(0xD49F, 0xD4BB);
         else {
            code.at(0xD4A2);
            if ((game.mem(Emlyn.BALL_OWNER) + 1 & 0xFF) == b)
               code.jump(0xD4A7, 0xD4BB);
            else {
               code.at(0xD4A9);
               if (game.ix().state() != 1)
                  code.jump(0xD4AE, 0xD4BB);
               else {
                  code.at(0xD4B0);
                  game.ix().state(0);
                  return ownerChases();
               }
            }
         }
         code.at(0xD4BB);
         game.IX(game.IX() - 1);
         code.djnz(b, 0xD4BD, 0xD499);
      }
      code.jump(0xD4BF, 0xD4B4);
      return ownerChases();
   }

   private Void ownerChases() {
      code.at(0xD4B4);
      int owner = game.mem(Emlyn.BALL_OWNER);
      code.at(0xD4B7);
      game.wMem(Emlyn.CHOSEN_ENTITY, owner);
      code.exit(0xD4BA);
      return null;
   }

   private Void keepLeader() {
      code.at(0xD4D1);
      int leader = game.mem(Emlyn.POSSESSION_LEADER);
      code.at(0xD4D4);
      game.wMem(Emlyn.CHOSEN_ENTITY, leader);
      code.exit(0xD4D7);
      return null;
   }

   private Void reelect() {
      code.at(0xD4C1);
      int side = game.mem(Emlyn.ATTACKING_SIDE);
      code.at(0xD4C7);
      game.wMem(Emlyn.SCRATCH_VALUE, side >> 7 & 1);
      code.at(0xD4CA);
      if ((game.mem(Emlyn.TICKS) & 7) != 0)
         return keepLeader();
      code.jump(0xD4CF, 0xD4D8);
      code.at(0xD4D8);
      game.IY(Emlyn.ENTITIES + 6);
      code.at(0xD4DC);
      game.B(7);
      nearestFree();
      code.at(0xD531);
      int chosen = game.mem(Emlyn.CHOSEN_ENTITY);
      if (chosen >= 0x80) {
         code.jump(0xD535, 0xD4D1);
         return keepLeader();
      }
      code.at(0xD538);
      game.A(chosen);
      code.call(game::entityIndexToIX);
      code.at(0xD53B);
      if (game.ix().state() == 0x0C)
         code.jump(0xD540, 0xD546);
      else {
         code.at(0xD542);
         game.ix().state(1);
      }
      code.at(0xD546);
      if ((game.ix().control() & 0xC0) != 0) {
         code.exit(0xD54B);
         return null;
      }
      return handOverControl();
   }

   /** $D4DE: recorre de la 6 a la 0 y deja en CHOSEN_ENTITY la mas cercana; con una reanudacion en curso, el perseguidor que ya estaba. */
   private void nearestFree() {
      for (int b = 7; b > 0; b--) {
         Entity entity = game.iy();
         if (rival(0xD4DE, 0xD4E1, entity))
            code.jump(0xD4E4, 0xD52D);
         else {
            code.at(0xD4E7);
            int state = entity.state();
            boolean chasing = state == 1;
            if (chasing)
               code.jump(0xD4EC, 0xD4F2);
            else {
               code.at(0xD4EE);
               chasing = state == 0x0C;
               if (!chasing)
                  code.jump(0xD4F0, 0xD505);
            }
            if (chasing) {
               code.at(0xD4F2);
               if ((game.mem(Emlyn.MATCH_STATE) & 0x0F) != 0) {
                  code.at(0xD4FB);
                  game.wMem(Emlyn.CHOSEN_ENTITY, b - 1);
                  code.jump(0xD4FE, 0xD531);
                  return;
               }
               code.jump(0xD4F7, 0xD500);
               code.at(0xD502);
               entity.state(0);
               state = 0;
            }
            code.at(0xD505);
            if (state != 0)
               code.jump(0xD506, 0xD52D);
            else
               tryNearest(entity, b - 1);
         }
         code.at(0xD52D);
         game.IY(entity.base - 1);
         code.djnz(b, 0xD52F, 0xD4DE);
      }
   }

   /** $D508: si no acaba de patear, no es el arquero y esta mas cerca de POSITION_B que la mejor hasta ahora, pasa a ser la elegida. */
   private void tryNearest(Entity entity, int index) {
      code.at(0xD508);
      int lastTouch = game.mem(Emlyn.LAST_TOUCH_IDENTITY);
      code.at(0xD50B);
      if (lastTouch != entity.identity())
         code.jump(0xD50E, 0xD516);
      else {
         code.at(0xD510);
         if ((game.mem(Emlyn.KICKER_LOCKOUT) & 0x80) != 0) {
            code.jump(0xD514, 0xD52D);
            return;
         }
      }
      code.at(0xD516);
      if (entity.isKeeper()) {
         code.jump(0xD51B, 0xD52D);
         return;
      }
      code.at(0xD51D);
      game.geometry.copyA();
      code.at(0xD520);
      game.geometry.measureDeltas();
      code.at(0xD523);
      game.geometry.measureDistance();
      if (game.flag(1, false)) {
         code.jump(0xD526, 0xD52D);
         return;
      }
      code.at(0xD52A);
      game.wMem(Emlyn.CHOSEN_ENTITY, index);
   }

   /** $D54C: el elegido (IX) toma el mando de su equipo si el mando esta en otro jugador y la espera del cambio termino: siempre en demostracion y para el rival del primer equipo, con OPTION_AUTO_RESELECT para el resto. */
   private Void handOverControl() {
      code.at(0xD54C);
      int team = game.mem(Emlyn.SCRATCH_VALUE);
      if (team == 0)
         code.jump(0xD553, 0xD556);
      int cooldown = Emlyn.SWITCH_COOLDOWNS + (team == 0 ? 0 : 1);
      code.at(0xD556);
      if (game.mem(cooldown) != 0) {
         code.exit(0xD558);
         return null;
      }
      code.at(0xD559);
      game.wMem(cooldown, 0x28);
      code.at(0xD55B);
      int mode = game.mem(Emlyn.OPTION_GAME_MODE);
      boolean always = mode == 3;
      if (always)
         code.jump(0xD560, 0xD571);
      else if (mode == 1)
         code.jump(0xD564, 0xD5A6);
      else {
         code.at(0xD566);
         int side = game.mem(Emlyn.ATTACKING_SIDE);
         code.at(0xD56A);
         always = ((game.mem(Emlyn.FIRST_TEAM_SIDE) ^ side) & 0x80) != 0;
         if (!always)
            code.jump(0xD56E, 0xD5A6);
      }
      if (always) {
         code.at(0xD571);
         game.wMem(cooldown, 8);
      } else {
         code.at(0xD5A6);
         if (game.mem(Emlyn.OPTION_AUTO_RESELECT) == 0) {
            code.exit(0xD5AC);
            return null;
         }
         code.jump(0xD5AA, 0xD573);
      }
      code.at(0xD573);
      game.IY(Emlyn.ENTITIES + 6);
      code.at(0xD577);
      game.B(7);
      for (int b = 7; b > 0; b--) {
         code.at(0xD579);
         if ((game.mem(Emlyn.CHOSEN_ENTITY) + 1 & 0xFF) == b)
            code.jump(0xD57E, 0xD5A1);
         else if (rival(0xD580, 0xD583, game.iy()))
            code.jump(0xD586, 0xD5A1);
         else {
            code.at(0xD589);
            if ((game.iy().control() & 0xC0) == 0)
               code.jump(0xD58E, 0xD5A1);
            else {
               code.at(0xD590);
               game.A(game.mem(Emlyn.CHOSEN_ENTITY));
               code.at(0xD593);
               code.call(game::entityIndexToIX);
               code.at(0xD596);
               int control = game.iy().control();
               code.at(0xD599);
               game.ix().control(control);
               code.at(0xD59C);
               game.iy().control(0);
               code.exit(0xD5A0);
               return null;
            }
         }
         code.at(0xD5A1);
         game.IY(game.IY() - 1);
         code.djnz(b, 0xD5A3, 0xD579);
      }
      code.exit(0xD5A5);
      return null;
   }

   /** $D5AD: del equipo ATTACKING_SIDE, el libre (estado 0, no el arquero) mas adelantado hacia el arco del equipo LAST_TOUCH_IDENTITY; 7 si no hay. Deja IX en esa entidad. */
   private int mostAdvancedFreeTeammate() {
      code.at(0xD5AD);
      int start = game.mem(Emlyn.LAST_TOUCH_IDENTITY) & 0x80;
      code.at(0xD5B2);
      game.wMem(Emlyn.MIN_DISTANCE + 1, start);
      code.at(0xD5B5);
      game.wMem(Emlyn.MIN_DISTANCE, start);
      code.at(0xD5B8);
      game.IY(Emlyn.ENTITIES + 6);
      code.at(0xD5BC);
      game.B(7);
      code.at(0xD5BF);
      game.wMem(Emlyn.CHOSEN_ENTITY, 7);
      for (int b = 7; b > 0; b--) {
         code.at(0xD5C2);
         if (game.iy().state() != 0)
            code.jump(0xD5C6, 0xD5FC);
         else {
            code.at(0xD5C8);
            int side = game.mem(Emlyn.ATTACKING_SIDE);
            code.at(0xD5CB);
            int other = side ^ game.iy().identity();
            if ((other & 0x80) != 0)
               code.jump(0xD5CE, 0xD5FC);
            else if ((other & 0x7F) == 0)
               code.jump(0xD5D3, 0xD5FC);
            else
               tryAhead(b - 1);
         }
         code.at(0xD5FC);
         game.IY(game.IY() - 1);
         code.djnz(b, 0xD5FE, 0xD5C2);
      }
      code.at(0xD600);
      game.A(game.mem(Emlyn.CHOSEN_ENTITY));
      code.at(0xD603);
      code.call(game::entityIndexToIX);
      code.at(0xD606);
      int chosen = game.mem(Emlyn.CHOSEN_ENTITY);
      code.exit(0xD609);
      return chosen;
   }

   private void tryAhead(int index) {
      code.at(0xD5D5);
      game.geometry.copyA();
      code.at(0xD5D8);
      int x = game.geometry.aX();
      code.at(0xD5DB);
      boolean behind = x < game.mem16(Emlyn.MIN_DISTANCE, 0);
      code.at(0xD5E2);
      game.push(0);
      code.at(0xD5E3);
      boolean leftward = (game.mem(Emlyn.LAST_TOUCH_IDENTITY) & 0x80) != 0;
      if (leftward)
         code.jump(0xD5E7, 0xD5EE);
      code.at(leftward ? 0xD5EE : 0xD5E9);
      game.pop();
      if (leftward != behind) {
         code.jump(leftward ? 0xD5EF : 0xD5EA, 0xD5FC);
         return;
      }
      if (!leftward)
         code.jump(0xD5EC, 0xD5F1);
      code.at(0xD5F1);
      x = game.geometry.aX();
      code.at(0xD5F4);
      game.wMem16(Emlyn.MIN_DISTANCE, x, 0);
      code.at(0xD5F9);
      game.wMem(Emlyn.CHOSEN_ENTITY, index);
   }
}
