package com.fpetrola.z80.minizx.emulation.oopkeeper;

/**
 * La camara de la mitad de fisica de la interrupcion ($A594-$A65E): CAMERA_X va hacia CAMERA_TARGET_X a 3 unidades por ciclo como maximo, entre 0 y 492.
 * Con el bit 6 de MATCH_STATE el objetivo se recalcula para que la pelota quede en el tercio de atras de la ventana; CAMERA_LEAD dice de que lado.
 */
class Camera {
   private static final int RIGHT_END = 492;
   private static final int LEADS_LEFT = 0x80;
   private final Emlyn game;
   private final Z80Code code;
   private int x, target, lead, edge;

   Camera(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   int left(int at) {
      code.at(at);
      return x;
   }

   void follow(Ball ball) {
      if (game.match.state(0xA594).cameraFollowsBall())
         aim(ball);
      step();
   }

   /** $A59C: con CAMERA_LEAD 0 la pelota se mantiene entre 35 y 48 unidades del borde izquierdo de la ventana, con 0x80 entre 63 y 76, con 0xC0 entre 35 y 76. */
   private void aim(Ball ball) {
      code.at(0xA59C);
      int lead = this.lead;
      int x = ball.x(0xA5A0, 0xA5A4);
      code.at(0xA5A8);
      int offset = x - this.x & 0xFFFF;
      if (code.branch(0xA5B0, offset >= 0x8000)) {
         target(ball, 0xA5F3, 62);
         return;
      }
      if (code.branch(0xA5B3, offset >= 0x100)) {
         target(ball, 0xA5EC, 49);
         return;
      }
      if (!code.branch(0xA5B8, (lead & 0x40) != 0)) {
         if (code.branch(0xA5BB, (lead & 0x80) != 0)) {
            leadsLeft(ball, offset);
            return;
         }
         if (offset >= 49) {
            target(ball, 0xA5EC, 49);
            return;
         }
      }
      if (offset < 35) {
         code.at(0xA5C7);
         lead(LEADS_LEFT);
         target(ball, 0xA5CA, 35);
         return;
      }
      if (code.branch(0xA610, (lead & 0x40) != 0))
         leadsRight(ball, offset);
      else
         hold();
   }

   private void leadsLeft(Ball ball, int offset) {
      if (offset < 63)
         target(ball, 0xA5F3, 62);
      else
         leadsRight(ball, offset);
   }

   private void leadsRight(Ball ball, int offset) {
      if (offset < 77) {
         hold();
         return;
      }
      code.at(0xA5DB);
      lead(0);
      target(ball, 0xA5DE, 77);
   }

   /** LD A,(BALL_X_LOW); SUB distance; JR $A5F8 (el de $A5F3 cae): CAMERA_TARGET_X = X de la pelota - distance, 0 si da negativo. */
   private void target(Ball ball, int read, int distance) {
      code.at(read);
      int low = ball.xLow() - distance;
      code.at(0xA5F8);
      targetByte(0, low & 0xFF);
      code.at(0xA5FB);
      int high = ball.xHigh() - (low < 0 ? 1 : 0) & 0xFF;
      if (!code.branch(0xA602, high < 0x80)) {
         code.at(0xA606);
         targetByte(0, 0);
         high = 0;
      }
      code.at(0xA609);
      targetByte(1, high);
   }

   private void hold() {
      code.at(0xA612);
      int x = this.x;
      code.at(0xA615);
      target(x);
   }

   /** $A618: CAMERA_X += la distancia al objetivo, de -3 a 3, y despues se limita a 0..492. */
   private void step() {
      code.at(0xA618);
      int target = this.target;
      code.at(0xA61B);
      int distance = target - x;
      if (code.branch(0xA625, distance < 0)) {
         if (!code.branch(0xA635, distance < -0x100))
            code.branch(0xA63A, distance >= -3);
      } else if (!code.branch(0xA628, distance >= 0x100))
         code.branch(0xA62D, distance < 4);
      code.at(0xA63E);
      int x = this.x + Math.max(-3, Math.min(3, distance)) & 0xFFFF;
      code.at(0xA643);
      x(x);
      if (x >= 0x8000) {
         code.at(0xA64E);
         x(0);
         code.jump(0xA651, 0xA65F);
      } else if (!code.branch(0xA659, x <= RIGHT_END)) {
         code.at(0xA65B);
         x(RIGHT_END);
      }
   }

   /** $ADF3: la zona de la cancha, de 0 a 4, donde esta la ventana. */
   int zone() {
      int zone = -1, limit;
      do {
         zone++;
         code.at(0xADFA);
         limit = game.mem(Emlyn.CAMERA_ZONE_LIMITS + 2 * zone & 0xFFFF);
         code.at(0xADFC);
         limit |= game.mem(Emlyn.CAMERA_ZONE_LIMITS + 2 * zone + 1 & 0xFFFF) << 8;
         code.at(0xADFF);
      } while (code.branch(0xAE05, x >= limit));
      return zone & 0xFF;
   }

   /** El byte bajo del borde que comparo la ultima vez hides: $B69F lo deja en E y $AD1D lo usa de moneda. */
   int edge() {
      return edge;
   }

   boolean hides(int call, Entity entity) {
      code.at(call);
      return code.call(0xB69F, () -> hides(entity));
   }

   /** $B69F: la entidad (en IY) queda fuera de la ventana, de 112 de ancho. Repite hasta leer a las dos en el mismo ciclo. */
   boolean hides(Entity entity) {
      code.enter(0xB69F);
      int ticks, left;
      do {
         ticks = game.geometry.copyA(0xB69F, entity);
         code.at(0xB6A3);
         left = x;
      } while (code.branch(0xB6AB, game.cells.get(Emlyn.TICKS) != ticks));
      int offset = game.geometry.aX() - left;
      edge = offset < 0 ? left & 0xFF : 112;
      boolean hidden = code.branch(0xB6B3, offset < 0) || code.branch(0xB6BA, offset >= 112);
      code.exit(hidden ? 0xB6BF : 0xB6BD);
      return hidden;
   }

   /** $9A4D: CAMERA_X_PHASE = los 2 bits bajos de CAMERA_X y CAMERA_X_BYTE = CAMERA_X / 4, lo que usa el dibujo de la cancha. */
   int split() {
      code.at(0x9A4D);
      int x = this.x;
      code.at(0x9A53);
      game.wMem(Emlyn.CAMERA_X_PHASE, x & 3);
      code.at(0x9A60);
      game.wMem(Emlyn.CAMERA_X_BYTE, x >> 2 & 0xFF);
      return x;
   }

   /** Carga X y el objetivo de la memoria: la cargan de afuera (un snapshot, el fuzz) y el resto del juego las escribe solo por aca. */
   void reload() {
      x = game.mem16(Emlyn.CAMERA_X, 0);
      target = game.mem16(Emlyn.CAMERA_TARGET_X, 0);
      lead = game.mem(Emlyn.CAMERA_LEAD);
   }

   void x(int x) {
      this.x = x;
      game.wMem16(Emlyn.CAMERA_X, x, 0);
   }

   boolean arrived(int at) {
      code.at(at);
      int here = x;
      code.at(at + 3);
      return here == target;
   }

   void target(int target) {
      this.target = target;
      game.wMem16(Emlyn.CAMERA_TARGET_X, target, 0);
   }

   private void targetByte(int index, int value) {
      target = target & ~(0xFF << 8 * index) | value << 8 * index;
      game.wMem(Emlyn.CAMERA_TARGET_X + index, value);
   }

   void lead(int lead) {
      this.lead = lead;
      game.wMem(Emlyn.CAMERA_LEAD, lead);
   }
}
