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

   Camera(Emlyn game) {
      this.game = game;
      code = game.code;
   }

   void follow(Ball ball) {
      code.at(0xA594);
      if ((game.mem(Emlyn.MATCH_STATE) & 0x40) != 0)
         aim(ball);
      else
         code.jump(0xA599, 0xA618);
      step();
   }

   /** $A59C: con CAMERA_LEAD 0 la pelota se mantiene entre 35 y 48 unidades del borde izquierdo de la ventana, con 0x80 entre 63 y 76, con 0xC0 entre 35 y 76. */
   private void aim(Ball ball) {
      code.at(0xA59C);
      int lead = lead();
      code.at(0xA5A0);
      int x = ball.xLow();
      code.at(0xA5A4);
      x |= ball.xHigh() << 8;
      code.at(0xA5A8);
      int offset = x - x() & 0xFFFF;
      if (offset >= 0x8000) {
         code.jump(0xA5B0, 0xA5F3);
         target(ball, 0xA5F3, 62);
         return;
      }
      if (offset >= 0x100) {
         code.jump(0xA5B3, 0xA5EC);
         target(ball, 0xA5EC, 49);
         return;
      }
      if ((lead & 0x40) != 0)
         code.jump(0xA5B8, 0xA5C1);
      else if ((lead & 0x80) != 0) {
         code.jump(0xA5BB, 0xA5D1);
         leadsLeft(ball, offset);
         return;
      } else if (offset >= 49) {
         code.jump(0xA5BF, 0xA5EC);
         target(ball, 0xA5EC, 49);
         return;
      }
      if (offset < 35) {
         code.at(0xA5C7);
         lead(LEADS_LEFT);
         target(ball, 0xA5CA, 35);
         return;
      }
      code.jump(0xA5C3, 0xA60E);
      if ((lead & 0x40) != 0) {
         code.jump(0xA610, 0xA5D5);
         leadsRight(ball, offset);
      } else
         hold();
   }

   private void leadsLeft(Ball ball, int offset) {
      if (offset < 63) {
         code.jump(0xA5D3, 0xA5F3);
         target(ball, 0xA5F3, 62);
      } else
         leadsRight(ball, offset);
   }

   private void leadsRight(Ball ball, int offset) {
      if (offset < 77) {
         code.jump(0xA5D7, 0xA612);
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
      if (read != 0xA5F3)
         code.jump(read + 5, 0xA5F8);
      code.at(0xA5F8);
      game.wMem(Emlyn.CAMERA_TARGET_X, low & 0xFF);
      code.at(0xA5FB);
      int high = ball.xHigh() - (low < 0 ? 1 : 0) & 0xFF;
      if (high < 0x80)
         code.jump(0xA602, 0xA609);
      else {
         code.at(0xA606);
         game.wMem(Emlyn.CAMERA_TARGET_X, 0);
         high = 0;
      }
      code.at(0xA609);
      game.wMem(Emlyn.CAMERA_TARGET_X + 1, high);
      code.jump(0xA60C, 0xA618);
   }

   private void hold() {
      code.at(0xA612);
      int x = x();
      code.at(0xA615);
      game.wMem16(Emlyn.CAMERA_TARGET_X, x, 0);
   }

   /** $A618: CAMERA_X += la distancia al objetivo, de -3 a 3, y despues se limita a 0..492. */
   private void step() {
      code.at(0xA618);
      int target = game.mem16(Emlyn.CAMERA_TARGET_X, 0);
      code.at(0xA61B);
      int distance = target - x();
      if (distance >= 0x100)
         code.jump(0xA628, 0xA62F);
      else if (distance >= 0 && distance < 4)
         code.jump(0xA62D, 0xA63E);
      else if (distance < 0) {
         code.jump(0xA625, 0xA633);
         if (distance < -0x100)
            code.jump(0xA635, 0xA63C);
         else if (distance >= -3)
            code.jump(0xA63A, 0xA63E);
      }
      if (distance >= 4)
         code.jump(0xA631, 0xA63E);
      code.at(0xA63E);
      int x = x() + Math.max(-3, Math.min(3, distance)) & 0xFFFF;
      code.at(0xA643);
      x(x);
      if (x >= 0x8000) {
         code.at(0xA64E);
         x(0);
         code.jump(0xA651, 0xA65F);
      } else {
         code.jump(0xA648, 0xA653);
         if (x <= RIGHT_END)
            code.jump(0xA659, 0xA65F);
         else {
            code.at(0xA65B);
            x(RIGHT_END);
         }
      }
   }

   /** $9A4D: CAMERA_X_PHASE = los 2 bits bajos de CAMERA_X y CAMERA_X_BYTE = CAMERA_X / 4, lo que usa el dibujo de la cancha. */
   int split() {
      code.at(0x9A4D);
      int x = x();
      code.at(0x9A53);
      game.wMem(Emlyn.CAMERA_X_PHASE, x & 3);
      code.at(0x9A60);
      game.wMem(Emlyn.CAMERA_X_BYTE, x >> 2 & 0xFF);
      return x;
   }

   private int x() {
      return game.mem16(Emlyn.CAMERA_X, 0);
   }

   private void x(int x) {
      game.wMem16(Emlyn.CAMERA_X, x, 0);
   }

   private int lead() {
      return game.mem(Emlyn.CAMERA_LEAD);
   }

   private void lead(int lead) {
      game.wMem(Emlyn.CAMERA_LEAD, lead);
   }
}
