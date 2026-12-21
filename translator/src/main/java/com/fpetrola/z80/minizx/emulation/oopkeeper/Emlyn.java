package com.fpetrola.z80.minizx.emulation.oopkeeper;

import com.fpetrola.z80.cpu.State;
import com.fpetrola.z80.minizx.MiniZX;
/**
 * Emlyn Hughes International Soccer: EXPERIMENTO a objetos sobre la copia anotada (wiki/plans/emlyn-comprension/oop-arquero.md): el arquero pasa a Keeper, Match, Ball, Entity y Geometry;
 * el turno de la IA entra entero por Ai.dispatch y del arquero queda aca la atajada ($BBBC) como adaptador. Lo comprueba nightly/emlyn-tools/oop-vtanda.sh, no emlyn-vtanda.sh.
 * Lo que sigue es el encabezado de la copia anotada de la que sale.
 * Emlyn Hughes International Soccer: copia ANOTADA de la fuente del catalogo.
 * Origen: Emlyn.java del commit b0158fc (el catalogo la regenera; esta copia queda atada a esa version).
 * Misma clase y mismo paquete que el catalogo, en una raiz de fuentes fuera de Maven (decision D, alternativa por cerco).
 * Solo se permite: renombrar metodos, comentarios, constantes static final int. Ninguna logica cambia: nightly/emlyn-vtanda.sh (investigacion/tools/traduccion) lo comprueba.
 *
 * Convenciones (plan wiki/plans/emlyn-comprension-plan.md, 2.3):
 * - nombres de metodo en ingles, comentarios en castellano;
 * - primera linea del comentario de un metodo: su direccion original ($93CB, o $c0_93CB en codigo automodificado);
 * - INCIERTO: <que falta> marca un nombre probable; la evidencia va en una linea; @abstraccion <Nombre> si pertenece a una;
 * - cada constante de direccion lleva en su comentario la direccion original en hexadecimal.
 */

public class Emlyn extends MiniZX {
   final Z80Code code = new Z80Code(this);
   final Ball ball = new Ball(this);
   final Match match = new Match(this);
   final Ai ai = new Ai(this);
   final Restart restart = new Restart(this);
   final Camera camera = new Camera(this);
   final Screen screen = new Screen(this);
   final MenuText text = new MenuText(this);
   final Squad squad = new Squad(this);
   final Competition competition = new Competition(this);
   final Menu menu = new Menu(this);
   final Geometry geometry = new Geometry(this);

   @Override
   public void loadState(State state) {
      super.loadState(state);
      memoryLoaded();
   }

   /** Los objetos que guardan su estado en campos lo vuelven a leer de la memoria que se cargo de afuera. */
   public void memoryLoaded() {
      camera.reload();
   }

   Entity ix() {
      return new Entity(this, IX());
   }

   Entity iy() {
      return new Entity(this, IY());
   }

   /** Las salidas de los roles hacia la conduccion ($B4AF, $B4B2, $B4BB, $B521) siguen en Driver, que termina el turno ($B42A). */
   int drive(int exit) {
      if (exit != 0xB4AF && exit != 0xB4B2 && exit != 0xB4BB && exit != 0xB521)
         return exit;
      new Driver(this).drive(exit);
      return 0xB42A;
   }
   // ---- Constantes del piloto de teclado/control (direccion original en hexadecimal en cada una) ----
   // Puerto 0xFE: teclado de la ULA; el byte alto de la direccion elige la semifila. @abstraccion Teclado
   static final int PORT_KEYBOARD = 254;
   // Puerto 0x1F: joystick Kempston (bit0 derecha, bit1 izquierda, bit2 abajo, bit3 arriba, bit4 disparo). @abstraccion Control
   static final int PORT_KEMPSTON = 31;
   // $7FCA: tabla de control del jugador 1, 10 bytes: 5 pares (semifila, mascara) en el orden disparo, derecha, izquierda, abajo, arriba; primer byte 0 = Kempston. La escribe el menu ($FEA8). @abstraccion Control
   static final int P1_CONTROL_TABLE = 32714;
   // $7FD4: tabla de control del jugador 2, mismo formato que la del 1 (en r4 su primer byte es 0: Kempston). @abstraccion Control
   static final int P2_CONTROL_TABLE = 32724;
   // $9297: bits de control leidos del jugador 1 en este cuadro (bit0 arriba, bit1 abajo, bit2 izquierda, bit3 derecha, bit4 disparo). Lo escribe readBothPlayersControls. @abstraccion Control
   static final int PLAYER1_CONTROLS = 37527;
   // $9298: lo mismo para el jugador 2 (va justo despues del 1: se indexa con el numero de jugador). @abstraccion Control
   static final int PLAYER2_CONTROLS = 37528;
   // $92C7: estado de pausa: 0 jugando, 0x80 pausado con Caps Shift apretada, 0x40 pausado, 0xC0 saliendo de la pausa. @abstraccion Partido
   static final int PAUSE_STATE = 37575;
   // $925C: 0x10 si la tecla T esta apretada (pedido de salir del partido); el bucle principal sale cuando no es 0. Es tambien el primer byte de la zona de variables del partido que borra $945F. @abstraccion Partido
   static final int QUIT_REQUESTED = 37468;
   // $A90D: tabla de 16 bytes, bits de joystick (0-15) -> direccion (0x00 arriba, 0x20 derecha, 0x40 abajo, 0x60 izquierda, diagonales 0x10/0x30/0x50/0x70; 0xFF = combinacion sin direccion). INCIERTO: que 0x00 sea "arriba en pantalla" sale del bit de arriba del joystick, no se miro la tabla de movimiento. @abstraccion Control
   static final int JOYSTICK_TO_DIRECTION = 43277;
   // $B639: tabla de 8 bytes, direccion / 0x10 -> bits de joystick (inversa de JOYSTICK_TO_DIRECTION); la usa la computadora. @abstraccion IA
   static final int DIRECTION_TO_JOYSTICK = 46649;
   // Campo de entidad (IX o IY = $935B + numero de entidad, 0-6 jugadores en pantalla): desplazamiento -74 (arreglo en $9311) = byte de joystick de la entidad, con los mismos bits que PLAYER1_CONTROLS. Lo escribe la fisica para un humano y la IA para el resto. @abstraccion Jugador
   static final int ENTITY_JOYSTICK = -74;
   // Campo de entidad: desplazamiento -60 (arreglo en $931F) = control: bit 7 tiene el mando (indicador en pantalla), bit 0 cual jugador (0 = 1, 1 = 2). Fase 4h: bit 6 = ese mando lo ejerce la computadora: 0x80 / 0x81 es un humano, 0xC1 el jugador activo del equipo rival (lo recibe el perseguidor, chooseChaser; 18 veces en la entidad 0 en r4), 0xC0 / 0xC1 los dos en demostracion. @abstraccion Jugador
   static final int ENTITY_CONTROL = -60;
   // Campo de entidad: desplazamiento 0 (arreglo en $935B) = orden para el jugador; bit 7 = pendiente. Fase 4h: bits 0-3 = direccion del joystick al soltar el disparo sin pelota, bits 4-6 = pasadas esperando una direccion; la atiende la tarea 2 (barrida, salto o cambio de jugador). Solo se nombro en los accesos leidos en el piloto. @abstraccion Jugador
   static final int ENTITY_ORDER = 0;

   // ---- Constantes de la fase 4a/4b: pantalla y sonido ----
   // $9247: ultimo valor sacado por el puerto 0xFE; el bit 4 es el parlante. @abstraccion Sonido (3 accesos)
   static final int SPEAKER_STATE = 37447;
   // $92DB-$92E0: 6 disparadores de sonido, uno por canal: el juego escribe un valor distinto de 0 y la ISR arranca el canal y lo borra. Escritores en r4: canal 0 (tono corto) $B82C, $B9DF, $C585; canal 1 (tono con trino, 50 ticks) $B99F; canal 2 (rafaga de ruido) $BA2B, $D17E; canal 3 (tono con ritmo) $B72A; canal 4 (ruido con ritmo) $B725; canal 5 (golpe) $A2ED, $A333, $A55E, $B042 (la fisica de la pelota). Corridas en r4: $B82C 28 (tambien reinicia el segundo del reloj: reanudacion del juego), $B9DF 4 (junto al incremento de SCORE + 1: gol), $B99F 1 (cuadro 19625, justo antes de salir del partido), $BA2B 44, $D17E 294 (cuadros 14291-16899), $B725 6 (la primera en el cuadro 7999, el arranque del partido). INCIERTO: el evento de cada canal; por esos datos y la forma serian 0 = silbato, 1 = silbato largo del final, 2 = tribuna, 3 y 4 = canto y palmas, 5 = pique o patada de la pelota. @abstraccion Sonido (18 accesos)
   static final int SOUND_TRIGGERS = 37595;
   // $9572: tabla de 6 punteros, el generador de cada canal ($958A, $958F, $95AC, $95B3, $95BC, $95A3). @abstraccion Sonido (1 accesos)
   static final int SOUND_HANDLERS = 38258;
   // $957E: 6 canales de 2 bytes (duracion inicial en ticks, contador en curso). Duraciones: 14, 50, 75, 119, 119, 3. @abstraccion Sonido (2 accesos)
   static final int SOUND_CHANNELS = 38270;
   // $961B-$961E: registro de 32 bits del generador de ruido. @abstraccion Sonido (2 accesos)
   static final int NOISE_LFSR = 38427;
   // $9248: costo acumulado del pre-render de este ciclo; el igualador de tiempo quema lo que falta hasta 56. @abstraccion Sprite (6 accesos)
   static final int PRERENDER_ROWS = 37448;
   // $924D: X de la camara en el mundo, 16 bits, 0 a 492; 1 unidad = 2 pixeles. La mueve la mitad de fisica de la ISR. @abstraccion Camara (22 accesos)
   static final int CAMERA_X = 37453;
   // $9251: SP al entrar a la ISR (adentro SP se usa como puntero de datos y se recupera de aca). @abstraccion Partido (3 accesos)
   static final int ISR_SAVED_SP = 37457;
   // $925F: contador de los bucles de sprites de la ISR (pre-render y volcado). @abstraccion Sprite (13 accesos)
   static final int SPRITE_LOOP_COUNTER = 37471;
   // $927E: CAMERA_X / 4: columna de bytes del borde izquierdo de la ventana. @abstraccion Camara (7 accesos)
   static final int CAMERA_X_BYTE = 37502;
   // $927F: CAMERA_X mod 4, la fase fina del scroll (pasos de 2 pixeles). Durante el volcado de sprites se pisa con la fase de cada entidad. @abstraccion Camara (7 accesos)
   static final int CAMERA_X_PHASE = 37503;
   // $9280: contador de ticks del partido; avanza 1 o 2 por interrupcion sin pausa (1,5 en promedio). 50 ticks = 1 segundo del reloj. @abstraccion Partido (22 accesos)
   static final int TICKS = 37504;
   // $9281: alterna 0x00 / 0xFF en cada interrupcion: mitad de dibujo o mitad de fisica. @abstraccion Partido (4 accesos)
   static final int ISR_PHASE = 37505;
   // $9284: 8 indices de entidad ordenados por profundidad, recien calculados por el bucle principal. @abstraccion Sprite (2 accesos)
   static final int DRAW_ORDER_NEXT = 37508;
   // $928C: la lista de 8 indices que usa el dibujo (copia de DRAW_ORDER_NEXT). @abstraccion Sprite (2 accesos)
   static final int DRAW_ORDER = 37516;
   // $9294: distinto de 0 = hay una lista nueva en DRAW_ORDER_NEXT. @abstraccion Sprite (4 accesos)
   static final int DRAW_ORDER_READY = 37524;
   // $92D3: fase del parpadeo del indicador (3,2,1,0 por cuadro de dibujo). @abstraccion Sprite (3 accesos)
   static final int BLINK_PHASE = 37587;
   // $935B: base de los arreglos de entidades: IX o IY = ENTITIES + indice (0-6 jugadores, 7 pelota) y cada campo es un desplazamiento. @abstraccion Jugador (9 accesos)
   static final int ENTITIES = 37723;
   // $9253, $9254: goles de cada equipo. @abstraccion Marcador (6 accesos)
   static final int SCORE = 37459;
   // $9255, $9256: copia de SCORE que esta en pantalla (0xFF = redibujar). @abstraccion Marcador (1 accesos)
   static final int SCORE_SHOWN = 37461;
   // $9257: valor de TICKS en el ultimo segundo contado. @abstraccion Marcador (4 accesos)
   static final int CLOCK_LAST_SECOND_TICK = 37463;
   // $9282: duracion de un tiempo en minutos. INCIERTO: de donde se copia (pista: opcion $7FE1). @abstraccion Partido (5 accesos)
   static final int HALF_MINUTES = 37506;
   // $92A3: minutos del reloj del partido. @abstraccion Marcador (6 accesos)
   static final int CLOCK_MINUTES = 37539;
   // $92A4: segundos del reloj del partido (0-59). @abstraccion Marcador (6 accesos)
   static final int CLOCK_SECONDS = 37540;
   // $C201: texto del marcador, 5 caracteres "00-00". @abstraccion Marcador (2 accesos)
   static final int SCORE_TEXT = 49665;
   // $C206: texto del reloj, 5 caracteres "mm:ss". @abstraccion Marcador (5 accesos)
   static final int CLOCK_TEXT = 49670;
   // $3C00: fuente de la ROM menos 256 (codigo * 8 da el glifo). @abstraccion Pantalla (1 accesos)
   static final int ROM_FONT = 15360;
   // $9D26: 12 imagenes de la pelota (3 fases de bote por 4 fases finas), 5 filas de 2 bytes. @abstraccion Sprite (1 accesos)
   static final int BALL_IMAGES = 40230;
   // $9D9E: 4 bytes, el pixel de una linea vertical para cada fase fina (0x08, 0x20, 0x80, 0x02). @abstraccion Cancha (1 accesos)
   static final int HALFWAY_LINE_PIXELS = 40350;
   // $9AE3: 8 pares de mascaras iniciales de las lineas inclinadas (4 fases por 2 sentidos). @abstraccion Cancha (1 accesos)
   static final int DIAGONAL_MASKS = 39651;
   // $DE56: tabla de imagenes de sprite por numero de cuadro (2 bytes: 12 bits de desplazamiento / 2 desde esta base, 4 bits de alto). @abstraccion Sprite (1 accesos)
   static final int SPRITE_IMAGE_POINTERS = 56918;
   // $DDC9: lista de rectangulos de atributos de la pantalla del partido (formato de fillAttributeRects). @abstraccion Marcador (1 accesos)
   static final int MATCH_ATTRIBUTE_RECTS = 56777;
   // $DCF2: 96 bytes, escudo de la izquierda del marcador. @abstraccion Marcador (1 accesos)
   static final int BADGE_LEFT_BUFFER = 56562;
   // $DC92: 96 bytes, escudo de la derecha del marcador. @abstraccion Marcador (1 accesos)
   static final int BADGE_RIGHT_BUFFER = 56466;
   // $5C1E: posicion de impresion del menu (byte bajo columna 0-41, alto fila). @abstraccion MenuTexto (8 accesos)
   static final int MENU_PRINT_POS = 23582;
   // $5C20: atributo con que imprime el menu. @abstraccion MenuTexto (3 accesos)
   static final int MENU_ATTR = 23584;
   // $5C76: posicion en pixeles del cursor del menu (C = x, B = y). @abstraccion MenuTexto (6 accesos)
   static final int MENU_CURSOR_POS = 23670;
   // $70C4: fuente del menu menos 256, 8 bytes por caracter, 6 pixeles de ancho. @abstraccion MenuTexto (1 accesos)
   static final int MENU_FONT = 28868;
   // $7494: imagen del cursor del menu, 11 filas de 3 bytes. @abstraccion MenuTexto (1 accesos)
   static final int MENU_CURSOR_IMAGE = 29844;
   // $DB56: buffer de trabajo de 33 bytes donde el menu arma y desplaza un glifo o el cursor. @abstraccion MenuTexto (5 accesos)
   static final int GLYPH_BUFFER = 56150;
   // Campo de entidad, desplazamiento -122: (arreglo en $92E1) Y en pantalla en pixeles de la linea de arriba del sprite de 24 filas (los pies quedan 24 lineas mas abajo: 87 a 188 son las lineas de banda). $92E8 es la de la pelota. INCIERTO: que sea tambien la clave del orden de profundidad (pista del informe). @abstraccion Jugador (23 accesos)
   static final int ENTITY_Y = -122;
   // Campo de entidad, desplazamiento -114: (arreglo en $92E9) byte bajo de la X en el mundo (1 unidad = 2 pixeles). @abstraccion Jugador (21 accesos)
   static final int ENTITY_X_LOW = -114;
   // Campo de entidad, desplazamiento -106: (arreglo en $92F1) byte alto de la X en el mundo. @abstraccion Jugador (17 accesos)
   static final int ENTITY_X_HIGH = -106;
   // Campo de entidad, desplazamiento -67: (arreglo en $9318) identidad: bit 7 = equipo (el pre-render lo compara con $9283 para el color), bits 0-6 = numero, 0 = vacio. INCIERTO: el detalle del numero; solo se leyo su uso en el pre-render. @abstraccion Jugador (87 accesos)
   static final int ENTITY_IDENTITY = -67;
   // Campo de entidad, desplazamiento 28: (arreglo en $9377) altura sobre el suelo en pixeles (salto); $937E es la de la pelota. @abstraccion Jugador (9 accesos)
   static final int ENTITY_HEIGHT = 28;
   // Campo de entidad, desplazamiento 51: (arreglo en $938E) distinto de 0 = el indicador del humano parpadea. Fase 4h: 0x80 = la IA le saco el mando al humano para apartarlo en una reanudacion (takeOverHumanEntity); vuelve a 0 cuando ya no hace falta. @abstraccion Jugador (8 accesos)
   static final int ENTITY_FROZEN = 51;
   // Campo de entidad, desplazamiento 65: (arreglo en $939C) numero de cuadro de sprite; bit 7 = espejado. @abstraccion Sprite (12 accesos)
   static final int ENTITY_SPRITE_FRAME = 65;
   // Campo de entidad, desplazamiento 73: (arreglo en $93A4) alto en filas del sprite pre-renderizado. @abstraccion Sprite (3 accesos)
   static final int ENTITY_SPRITE_ROWS = 73;
   // Campo de entidad, desplazamiento 82: (arreglo en $93AD) byte bajo del puntero al buffer pre-renderizado de la entidad. @abstraccion Sprite (1 accesos)
   static final int ENTITY_SPRITE_BUFFER_LOW = 82;
   // Campo de entidad, desplazamiento 90: (arreglo en $93B5) byte alto del puntero al buffer pre-renderizado. @abstraccion Sprite (1 accesos)
   static final int ENTITY_SPRITE_BUFFER_HIGH = 90;

   // ---- Constantes de la fase 4c/4d: pelota, jugadores y equipos ----
   // $9296: poseedor de la pelota: 0 a 6 = entidad que la lleva; bit 7 = suelta (0xFF nadie, 0xC0 recien pateada). En r4: 107 tomas ($AF9B 99, saque $B891 6, arquero $BC35 2) y 74 patadas ($A353). @abstraccion Pelota (40 accesos)
   static final int BALL_OWNER = 37526;
   // $9299: potencia de la patada que se esta cargando: +3 por ciclo con el disparo apretado, tope 28; 0 = sin carga. @abstraccion Pelota (13 accesos)
   static final int KICK_POWER = 37529;
   // $929A: tipo de la patada en carga, bits acumulados de kickClassFromJoystick: bit 0 adelante, bit 1 atras, bit 2 izquierda, bit 3 derecha (relativos a donde mira el jugador). Tambien lo escribe la computadora ($D2B2: 0, 1 o 2). @abstraccion Pelota (13 accesos)
   static final int KICK_TYPE = 37530;
   // $929E: ciclos de fisica en que nadie puede tomar la pelota (5 tras una patada o una toma, 3 tras un toque); la ISR lo descuenta. @abstraccion Pelota (13 accesos)
   static final int BALL_TOUCH_COOLDOWN = 37534;
   // $92A0: estado del partido. Valores de r4: 0 antes del saque, 0xC0 en juego, 3 y 4 gol (pelota en la red), 2 vuelta al centro, 0xC5 lateral, 0xC6 / 0xC7 corner, 0xCA arquero con la pelota, 1 fin del tiempo. Bit 7 = se puede disputar la pelota; bit 6 = la camara sigue a la pelota. Fase 4e: 0xC7 = el del corner ya apunta; 0xC8 saque de arco, 0xC9 el arquero ya corre a patearlo, 0xCB tiro libre, 0xCC penal (por el codigo de decideRestart y la tabla del cartel; no aparecieron en r4). El nibble bajo es el ENTITY_STATE del que ejecuta la reanudacion. Las transiciones estan en refereeStep, decideRestart y resumePlay. @abstraccion Partido (57 accesos)
   static final int MATCH_STATE = 37536;
   // $92A1: adelanto de la camara: 0 deja ver mas campo a la derecha de la pelota, 0x80 a la izquierda, 0xC0 recien reiniciada. @abstraccion Camara (6 accesos)
   static final int CAMERA_LEAD = 37537;
   // $92A2: valor de TICKS cuando entro el ultimo jugador a la cancha. @abstraccion Plantel (2 accesos)
   static final int ENTRY_LAST_TICK = 37538;
   // $92A8: pelota fuera de la cancha: 0 adentro, 0xFF salio (posicion anotada), 0x7F salida ya atendida por el arbitro, 3 reboto en un palo. @abstraccion Pelota (20 accesos)
   static final int BALL_OUT = 37544;
   // $92A9, $92AA: X de la pelota cuando salio. @abstraccion Pelota (21 accesos)
   static final int BALL_OUT_X = 37545;
   // $92AB: Y de la pelota cuando salio. @abstraccion Pelota (18 accesos)
   static final int BALL_OUT_Y = 37547;
   // $92AC: altura de la pelota cuando salio (contra el travesano: 24 a 29). @abstraccion Pelota (4 accesos)
   static final int BALL_OUT_HEIGHT = 37548;
   // $92AE-$92C3: 22 bytes, uno por jugador (indice = numero * 2 + equipo): 0 = fuera de la cancha (todavia no entro, o ya salio en el entretiempo), 0xFF = adentro. @abstraccion Plantel (5 accesos)
   static final int PLAYERS_ENTERED = 37550;
   // $92C8: identidad (equipo y numero) del ultimo jugador que toco la pelota. @abstraccion Pelota (37 accesos)
   static final int LAST_TOUCH_IDENTITY = 37576;
   // $92C9, $92CA: enfriamiento del cambio de jugador controlado, uno por humano; la ISR los descuenta. INCIERTO: quien los carga ($D559) es de la fase del cambio de jugador. @abstraccion Control (5 accesos)
   static final int SWITCH_COOLDOWNS = 37577;
   // $92CE: direccion con que sale la pelota cuando patea un jugador que no maneja un humano; la decide la computadora antes de soltar. INCIERTO: quien la calcula (fase 4h). @abstraccion IA (8 accesos)
   static final int COMPUTER_KICK_DIRECTION = 37582;
   // $92D5: ciclos sin examinar si la pelota salio, despues de un rebote en el arco. @abstraccion Pelota (4 accesos)
   static final int POST_REBOUND_COOLDOWN = 37589;
   // $92E8: Y de la pelota en pantalla (ENTITY_Y de la entidad 7). La cancha va de 65 a 165; el arco de 97 a 126. @abstraccion Pelota (10 accesos)
   static final int BALL_Y = 37608;
   // $92F0: byte bajo de la X de la pelota (ENTITY_X_LOW de la entidad 7). @abstraccion Pelota (14 accesos)
   static final int BALL_X_LOW = 37616;
   // $92F8: byte alto de la X de la pelota; 0 = mitad izquierda. @abstraccion Pelota (12 accesos)
   static final int BALL_X_HIGH = 37624;
   // $9310: direccion de la pelota, 16 valores (pasos de 8): 0x00 arriba, 0x20 derecha, 0x40 abajo, 0x60 izquierda. @abstraccion Pelota (25 accesos)
   static final int BALL_DIRECTION = 37648;
   // $932D: velocidad de la pelota, 0 a 255; suelta pierde 1 o 2 por ciclo. @abstraccion Pelota (28 accesos)
   static final int BALL_SPEED = 37677;
   // $934C: acumulador de la animacion de rodar. @abstraccion Pelota (2 accesos)
   static final int BALL_SPIN_ACCUMULATOR = 37708;
   // $937E: altura de la pelota sobre el suelo en pixeles (0 a 50 en r4). @abstraccion Pelota (16 accesos)
   static final int BALL_HEIGHT = 37758;
   // $9386: fase del pique, indice en HEIGHT_STEPS: 0 a 19 sube, 20 es el punto mas alto o el reposo, 21 a 39 baja. @abstraccion Pelota (18 accesos)
   static final int BALL_BOUNCE_PHASE = 37766;
   // $925D: cuadro de la animacion de rodar (0 a 2). @abstraccion Pelota (4 accesos)
   static final int BALL_ROLL_FRAME = 37469;
   // $9260: Y minima de las entidades: 0x3F desde el saque hasta el final de la jugada, 0 fuera del juego (los jugadores entran desde arriba). @abstraccion Cancha (4 accesos)
   static final int PITCH_TOP_LIMIT = 37472;
   // $924F: X a la que va la camara; CAMERA_X se acerca de a 3 por ciclo. @abstraccion Camara (8 accesos)
   static final int CAMERA_TARGET_X = 37455;
   // $925A: cuanto se descuenta de la energia de un jugador en cada evento (16 bits). INCIERTO: sale de la tabla $9510 segun una opcion del menu (pista del informe). @abstraccion Plantel (2 accesos)
   static final int ENERGY_DRAIN = 37466;
   // $9263-$9265: posicion de trabajo A (X de 16 bits, Y): la de la entidad IY. @abstraccion Geometria (25 accesos)
   static final int POSITION_A = 37475;
   // $9266-$9268: posicion de trabajo B: la de la entidad IX o un destino. @abstraccion Geometria (74 accesos)
   static final int POSITION_B = 37478;
   // $9261: distancia aproximada de A a B: max(2 * dx, 3 * dy). @abstraccion Geometria (16 accesos)
   static final int DISTANCE = 37473;
   // $926B: la menor DISTANCE vista en la busqueda en curso. @abstraccion Geometria (6 accesos)
   static final int MIN_DISTANCE = 37483;
   // $926D: |X de B - X de A|, 16 bits. @abstraccion Geometria (16 accesos)
   static final int DELTA_X = 37485;
   // $926F: |Y de B - Y de A|. @abstraccion Geometria (17 accesos)
   static final int DELTA_Y = 37487;
   // $9271: cuadrante y despues direccion (0x00 a 0x70) de A hacia B. @abstraccion Geometria (34 accesos)
   static final int DIRECTION_TO_TARGET = 37489;
   // $9272: bit 7 = equipo en estudio (el de la entidad o el de la mitad donde esta la camara). INCIERTO: el nombre; el informe lo llama equipo que ataca. @abstraccion Plantel (21 accesos)
   static final int ATTACKING_SIDE = 37490;
   // $9273: zona de la cancha (0 a 4) donde esta la camara, vista desde el equipo en estudio. @abstraccion Plantel (9 accesos)
   static final int CAMERA_ZONE = 37491;
   // $9283: bit de equipo (bit 7 de la identidad) que corresponde al primer equipo de PLAYER_RECORDS; cambia en el entretiempo (0 -> 0x80 en el cuadro 19675 de r4): el bit 7 de la identidad es el lado de la cancha, no el equipo. INCIERTO: el nombre. @abstraccion Plantel (17 accesos)
   static final int FIRST_TEAM_SIDE = 37507;
   // $7E80: plantel, 22 registros de 13 bytes (11 por equipo): 12 caracteres de nombre y un byte de habilidad (bits 2-3 aceleracion, 4-5 disputa, 6-7 velocidad; mas alto = peor). El registro 0 de cada equipo lleva el nombre del equipo. INCIERTO: los bits 0-1. @abstraccion Plantel (5 accesos)
   static final int PLAYER_RECORDS = 32384;
   // $7FB4: 22 bytes altos de la energia de cada jugador (99 al empezar; umbrales de cansancio 75, 50, 30, 15). @abstraccion Plantel (6 accesos)
   static final int PLAYER_ENERGY_HIGH = 32692;
   // $FFB4: 22 bytes bajos de la energia. @abstraccion Plantel (1 accesos)
   static final int PLAYER_ENERGY_LOW = 65460;
   // $7602: lista de los 8 equipos, registros de 16 bytes: nombre de 12 letras empaquetado en 8 bytes (ENGLAND, SCOTLAND, WEST GERMANY, SPAIN, ITALY...) y 8 bytes de la tabla de la liga (ver updateLeagueTable). Los 0xD0 bytes por equipo del informe de octubre son los planteles (SQUADS). @abstraccion Plantel (3 accesos)
   static final int TEAM_LIST = 30210;
   // $7D80: nombres de los dos equipos del partido, 15 caracteres cada uno (los copia el menu). @abstraccion Plantel (2 accesos)
   static final int MATCH_TEAM_NAMES = 32128;
   // $FCC0: 11 bytes, Y de formacion por numero de jugador. @abstraccion Plantel (2 accesos)
   static final int FORMATION_Y = 64704;
   // $FCCB: X de formacion, 11 palabras por equipo (22 bytes cada uno). @abstraccion Plantel (1 accesos)
   static final int FORMATION_X = 64715;
   // $FC00: 3 variantes de 8 bytes: desplazamiento en Y del punto de contacto con la pelota, por direccion del jugador. @abstraccion Pelota (1 accesos)
   static final int REACH_Y_OFFSETS = 64512;
   // $FC18: 8 bytes con signo: desplazamiento en X del punto de contacto, por direccion. @abstraccion Pelota (1 accesos)
   static final int REACH_X_OFFSETS = 64536;
   // $A91D: 6 bytes, aceleracion por escalon de cansancio (15, 12, 9, 6, 3, 3). @abstraccion Jugador (1 accesos)
   static final int ACCELERATION_BY_FITNESS = 43293;
   // $A923: 6 bytes, frenado por escalon (24, 18, 12, 9, 6, 3). @abstraccion Jugador (1 accesos)
   static final int BRAKING_BY_FITNESS = 43299;
   // $A929: 16 bytes, fase inicial del pique segun la potencia (18 la mas floja, 0 la mas fuerte). @abstraccion Pelota (1 accesos)
   static final int KICK_LOFT_BY_POWER = 43305;
   // $A22B: 9 bytes (1, 9, 8, 10, 2, 6, 4, 5, 0): bits adelante / atras / izquierda / derecha por direccion relativa. @abstraccion Pelota (1 accesos)
   static final int KICK_CLASS_BY_RELATIVE_DIRECTION = 41515;
   // $AA52: pasos en Y (palabras, punto fijo 8.8) por banco y velocidad. @abstraccion Jugador (1 accesos)
   static final int Y_STEP_TABLE = 43602;
   // $A972: pasos en X (palabras) con el mismo indice. @abstraccion Jugador (1 accesos)
   static final int X_STEP_TABLE = 43378;
   // $AB31: 40 pasos de altura con signo: la curva de salto de los jugadores (desde $AB32) y de pique de la pelota. @abstraccion Pelota (2 accesos)
   static final int HEIGHT_STEPS = 43825;
   // $A8C3: desplazamiento en X de la pelota respecto de su poseedor, por direccion o accion. @abstraccion Pelota (1 accesos)
   static final int BALL_CARRY_X_OFFSETS = 43203;
   // $A8E8: lo mismo en Y. @abstraccion Pelota (1 accesos)
   static final int BALL_CARRY_Y_OFFSETS = 43240;
   // $AE4F: 5 pares (desde, hasta): numeros de jugador que corresponden a cada zona de la cancha. @abstraccion Plantel (2 accesos)
   static final int ZONE_NUMBER_RANGES = 44623;
   // $AE59: 5 palabras: limite derecho de cada zona en X de camara (109, 187, 305, 383, 4000). @abstraccion Plantel (1 accesos)
   static final int CAMERA_ZONE_LIMITS = 44633;
   // Campo de entidad, desplazamiento -98: (arreglo en $92F9) fraccion de la Y (punto fijo 8.8). @abstraccion Jugador (2 accesos)
   static final int ENTITY_Y_FRACTION = -98;
   // Campo de entidad, desplazamiento -90: (arreglo en $9301) fraccion de la X. @abstraccion Jugador (2 accesos)
   static final int ENTITY_X_FRACTION = -90;
   // Campo de entidad, desplazamiento -82: (arreglo en $9309) direccion en que mira y avanza: 0x00 arriba, 0x10 arriba-derecha, 0x20 derecha, 0x30 abajo-derecha, 0x40 abajo, 0x50 abajo-izquierda, 0x60 izquierda, 0x70 arriba-izquierda. $9310 es la de la pelota. @abstraccion Jugador (55 accesos)
   static final int ENTITY_DIRECTION = -82;
   // Campo de entidad, desplazamiento -53: (arreglo en $9326) velocidad, 0 a 127 (tope 80 con la pelota). $932D es la de la pelota. @abstraccion Jugador (54 accesos)
   static final int ENTITY_SPEED = -53;
   // Campo de entidad, desplazamiento -45: (arreglo en $932E) banco de las tablas de paso segun cansancio y habilidad: 0, 0x20 o 0x40 (mas alto = mas lento). @abstraccion Jugador (3 accesos)
   static final int ENTITY_SPEED_BANK = -45;
   // Campo de entidad, desplazamiento -37: (arreglo en $9336) estado del jugador, 13 valores; bit 7 = marcado. Fase 4h, rutina por estado (tabla $C778): 0 sin rol (solo actua el arquero), 1 va a la pelota o la lleva, 2 apoyo adelantado, 3 apoyo al costado, 4 apoyo retrasado, 0x80 + n marca a la entidad n, 5 lateral, 6 y 7 corner, 8 colocar la pelota, 9 saque de arco, 10 arquero con la pelota, 11 tiro libre, 12 penal. Los roles 0 a 4 y las marcas se reparten cada 8 ticks (assignSupportRoles). @abstraccion Jugador (42 accesos)
   static final int ENTITY_STATE = -37;
   // Campo de entidad, desplazamiento -29: (arreglo en $933E) accion en curso: 0 correr, 1 pelota en alto con las manos, Fase 4h: 2 arquero en guardia, 3 arquero salta, 4 y 5 arquero vuela (a cada lado), 6 y 7 estirado, 8 salto a cabecear, 9 saque largo del arquero, 10 arquero agachado sobre la pelota, 11 barrida, 12 jugada a media altura (INCIERTO: volea o palomita), 13 salto del festejo, 14 caido por una falta. @abstraccion Jugador (59 accesos)
   static final int ENTITY_ACTION = -29;
   // Campo de entidad, desplazamiento -22: (arreglo en $9345) acumulador de la animacion de correr. @abstraccion Jugador (2 accesos)
   static final int ENTITY_ANIMATION = -22;
   // Campo de entidad, desplazamiento -14: (arreglo en $934D) espera antes del proximo paso de giro; baja 3 por ciclo. @abstraccion Jugador (5 accesos)
   static final int ENTITY_TURN_COOLDOWN = -14;
   // Campo de entidad, desplazamiento 7: (arreglo en $9362) joystick con disparo retenido: mientras no es 0 el jugador no gira. @abstraccion Jugador (10 accesos)
   static final int ENTITY_FIRE_HELD = 7;
   // Campo de entidad, desplazamiento 14: (arreglo en $9369) giro rapido: bit 7 activo, bits 4-6 direccion pedida, bits 0-3 cuenta. Fase 4h: tambien lo pone la tarea de choques cuando un jugador esquiva a otro (storeDodgeState). INCIERTO el nombre. @abstraccion Jugador (16 accesos)
   static final int ENTITY_QUICK_TURN = 14;
   // Campo de entidad, desplazamiento 21: (arreglo en $9370) cualidad para la disputa (0 a 80, mas alto = peor); sale de refreshEntityFitness. @abstraccion Jugador (2 accesos)
   static final int ENTITY_TACKLE = 21;
   // Campo de entidad, desplazamiento 36: (arreglo en $937F) fase del salto, indice en HEIGHT_STEPS + 1; 20 = en el suelo. $9386 es la del pique de la pelota. @abstraccion Jugador (7 accesos)
   static final int ENTITY_JUMP_PHASE = 36;
   // Campo de entidad, desplazamiento 44: (arreglo en $9387) temporizador de la accion; la ISR lo descuenta. @abstraccion Jugador (32 accesos)
   static final int ENTITY_ACTION_TIMER = 44;
   // Campo de entidad, desplazamiento 58: (arreglo en $9395) escalon de aceleracion * 16 (0 fresco a 80 agotado); indice de ACCELERATION_BY_FITNESS y BRAKING_BY_FITNESS. @abstraccion Jugador (6 accesos)
   static final int ENTITY_ACCELERATION = 58;

   // ---- Constantes de la fase 4e: estado del partido ----
   // $9249: direccion del menu a la que vuelve leaveMatch. @abstraccion Partido (3 accesos)
   static final int MENU_RETURN_ADDRESS = 37449;
   // $924B: pila del menu mientras dura el partido. @abstraccion Partido (2 accesos)
   static final int MENU_SAVED_SP = 37451;
   // $9258, $9259: identidad del jugador cuyo nombre esta escrito abajo, una por humano; 0xFF = hay que redibujar. @abstraccion Cartel (8 accesos)
   static final int SHOWN_PLAYER_IDENTITIES = 37464;
   // $9295: tarea del planificador en curso, 0 a 7. @abstraccion Planificador (2 accesos)
   static final int CURRENT_TASK = 37525;
   // $94DF: 8 pares (ultimo tick, periodo) del planificador; periodos 12, 3, 3, 12, 9, 3, 0, 6. @abstraccion Planificador (1 accesos)
   static final int TASK_TIMING = 38111;
   // $94EF: 8 direcciones de tarea: $AB5A, $AE63, $B0E8, $C25E, $DE30, $ABBC, $B3C4, $BF2B. @abstraccion Planificador (1 accesos)
   static final int TASK_ADDRESSES = 38127;
   // $9510: 16 palabras de descuento de energia, una por duracion de la tabla $94FF, mas un 0 final en $9532 para "sin cansancio". @abstraccion Plantel (2 accesos)
   static final int ENERGY_DRAIN_TABLE = 38160;
   // $929D: direccion hacia la que tiene que mirar el que saca el corner. @abstraccion Reanudacion (2 accesos)
   static final int CORNER_AIM_DIRECTION = 37533;
   // $92A6: bit 7 = lado del equipo que saca del medio (0 al empezar cada tiempo; despues de un gol, el que lo recibio). @abstraccion Partido (9 accesos)
   static final int KICKOFF_SIDE = 37542;
   // $92A7: entidad en turno de la tarea $B3C4, de 6 a 0. Pista para la fase 4h. @abstraccion IA (10 accesos)
   static final int ROUND_ROBIN_ENTITY = 37543;
   // $92AD: identidad del ultimo que pateo la pelota: es el goleador del cartel y de PLAYER_GOALS. INCIERTO: la diferencia exacta con LAST_TOUCH_IDENTITY, que el arbitro invierte al dar una reanudacion. @abstraccion Pelota (8 accesos)
   static final int LAST_KICKER_IDENTITY = 37549;
   // $92C4: valor de TICKS cuando arranco el temporizador general (startTimer); 0 = parado. @abstraccion Partido (11 accesos)
   static final int TIMER_START = 37572;
   // $92C5: distinto de 0 = se juega el alargue (guarda su duracion). @abstraccion Partido (4 accesos)
   static final int EXTRA_TIME = 37573;
   // $92C6: con bit 7 la tarea del plantel no recicla entidades: 0x80 durante el salto de la entrada con Space, 0xFF en el fin del tiempo y mientras festeja el goleador. @abstraccion Plantel (7 accesos)
   static final int ROSTER_FROZEN = 37574;
   // $92CF: potencia que eligio la computadora para la patada; va a KICK_POWER al soltar. INCIERTO: quien la calcula (fase 4h). @abstraccion IA (7 accesos)
   static final int COMPUTER_KICK_POWER = 37583;
   // $92D0: 1 = el que saca ya puede soltar la pelota (un humano apreto el disparo o paso la espera al azar). @abstraccion Reanudacion (5 accesos)
   static final int RESTART_KICK_READY = 37584;
   // $92D1: cuenta de veces que se coloco la pelota para la reanudacion en curso; 0 = todavia no. INCIERTO: el uso del bit 7 en el festejo ($D178). @abstraccion Reanudacion (11 accesos)
   static final int BALL_PLACED = 37585;
   // $92D2: vueltas completas del turno de entidades; reloj de los periodos por rol de $FB1E. Pista para la fase 4h. @abstraccion IA (5 accesos)
   static final int ROUND_ROBIN_LAPS = 37586;
   // $92D4: cartel de abajo: 0 = nombres de los jugadores, distinto de 0 = mensaje ya dibujado, 0xFF = cartel de gol. @abstraccion Cartel (5 accesos)
   static final int BANNER_STATE = 37588;
   // $92D6-$92D9: entidades por equipo en pantalla (2 bytes) y cuantas de ellas son reciclables (2 bytes). @abstraccion Plantel (7 accesos)
   static final int TEAM_COUNTS = 37590;
   // $92DA: pasadas del arbitro que faltan para volver a examinar una salida ya atendida; 10 con la pelota adentro. @abstraccion Arbitro (5 accesos)
   static final int OUT_RECHECK_COUNTDOWN = 37594;
   // $7F9E: 22 bytes, goles de cada jugador en este partido. @abstraccion Plantel (2 accesos)
   static final int PLAYER_GOALS = 32670;
   // $7FDE: modo de juego, 0 a 3: 0 un humano contra la computadora, 1 dos humanos enfrentados, 2 dos humanos en el mismo equipo, 3 demostracion (ver assignKickoffControl). INCIERTO: 2 y 3 salen de leer la tabla $B8BB; en r4 vale 0. @abstraccion Opciones (7 accesos)
   static final int OPTION_GAME_MODE = 32734;
   // $7FE1: minutos de cada tiempo (2 en r4). @abstraccion Opciones (3 accesos)
   static final int OPTION_HALF_LENGTH = 32737;
   // $7FE4: nivel de la computadora, indice de la tabla $FAFD (el modo 3 usa 10). Pista para la fase 4h. @abstraccion Opciones (3 accesos)
   static final int OPTION_SKILL_LEVEL = 32740;
   // $7FE5: color de fondo de la cancha. @abstraccion Opciones (1 accesos)
   static final int OPTION_PITCH_PAPER = 32741;
   // $7FE6: color de tinta de la cancha. @abstraccion Opciones (1 accesos)
   static final int OPTION_PITCH_INK = 32742;
   // $7FE7: distinto de 0 = con empate se juega alargue. @abstraccion Opciones (3 accesos)
   static final int OPTION_EXTRA_TIME = 32743;
   // $7FE9: distinto de 0 = valen las habilidades y el cansancio de cada jugador; 0 = todos iguales y sin cansancio (opcion EQUAL SKILL, o un amistoso). @abstraccion Opciones (3 accesos)
   static final int OPTION_INDIVIDUAL_SKILLS = 32745;
   // $FF01: 31 letras del cartel de abajo cuando no es un texto fijo (gol, borrado). @abstraccion Cartel (5 accesos)
   static final int BANNER_TEXT = 65281;
   // $C211: ultimo de los 7 valores de MATCH_STATE con cartel ($C20B-$C211: 0xC5, 0xC6, 0xCB, 0xCC, 0xC8, 3, 4); la busqueda va hacia atras. @abstraccion Cartel (1 accesos)
   static final int BANNER_STATES = 49681;
   // $C212: 5 mensajes de 12 letras: THROW-IN, CORNER, FREE-KICK, PENALTY, GOAL-KICK; sigue "GAME PAUSED" en $C24E. @abstraccion Cartel (3 accesos)
   static final int BANNER_MESSAGES = 49682;
   // ---- Constantes de la fase 4f: menus ----
   // $5C0B-$5C0E: limites del cursor del menu (maximos X, Y y minimos X, Y), en el lugar de variables del sistema de la ROM. @abstraccion Menu (5 accesos)
   static final int MENU_CURSOR_LIMITS = 23563;
   // $5C0F: bit 1 = al local lo maneja un humano, bit 0 = al visitante. @abstraccion Competencia (2 accesos)
   static final int HUMAN_TEAMS = 23567;
   // $5C21: posicion del cursor antes del ultimo movimiento. @abstraccion Menu (5 accesos)
   static final int MENU_CURSOR_SAVED = 23585;
   // $5C28: pagina del menu principal: 0 OPTIONS, 1 COLOURS, 2 GAME, 3 DISPLAYS. @abstraccion Menu (6 accesos)
   static final int MENU_PAGE = 23592;
   // $5C2C: rutina que dibuja la pantalla actual del menu; runCurrentScreen la llama al entrar. @abstraccion Menu (4 accesos)
   static final int CURRENT_SCREEN = 23596;
   // $5C2F: equipo elegido, 0 a 7. @abstraccion Equipos (5 accesos)
   static final int SELECTED_TEAM = 23599;
   // $5C33: los dos equipos del amistoso arreglado, un nibble cada uno. @abstraccion Competencia (2 accesos)
   static final int FRIENDLY_FIXTURE = 23603;
   // $5C7F: disparo en la lectura anterior. @abstraccion Menu (2 accesos)
   static final int MENU_FIRE_PREVIOUS = 23679;
   // $5C80: disparo en esta lectura; $5C81 = bit 0 izquierda, bit 1 derecha. @abstraccion Menu (2 accesos)
   static final int MENU_FIRE_CURRENT = 23680;
   // $5C96: 4 punteros al descriptor de cada pagina: cantidad de renglones, 2 bytes de columnas y los rotulos empaquetados. @abstraccion Menu (1 accesos)
   static final int MENU_PAGE_DESCRIPTORS = 23702;
   // $5C9E: 4 punteros a la tabla de rutinas de cada pagina ($66F5, $5C42, $6713, $672F), una por renglon. @abstraccion Menu (1 accesos)
   static final int MENU_PAGE_HANDLERS = 23710;
   // $6A25, $6A26: numeros de los dos equipos del partido. @abstraccion Competencia (3 accesos)
   static final int MATCH_TEAMS = 27173;
   // $7523: puntero al proximo partido de la lista de la competencia. @abstraccion Competencia (4 accesos)
   static final int CURRENT_FIXTURE = 29987;
   // $7682: 8 nombres empaquetados de 8 bytes: quien maneja cada equipo ("COMPUTER" = la computadora). @abstraccion Equipos (2 accesos)
   static final int PLAYED_BY_NAMES = 30338;
   // $76CA: planteles, 0xD0 bytes por equipo: 16 nombres empaquetados de 8 bytes y 5 columnas de 16 bytes (habilidades, FIT, MAT, GLS y numero en la formacion). @abstraccion Equipos (1 accesos)
   static final int SQUADS = 30410;
   // $774A: columna de habilidades del equipo 0 (bits 6-7 SPD, 4-5 DEF, 2-3 ATT); $774B la misma desde el segundo byte. @abstraccion Equipos (3 accesos)
   static final int SQUAD_SKILLS = 30538;
   // $775A: columna FIT del equipo 0 (99 = entero); le siguen MAT ($776A) y GLS ($777A). @abstraccion Equipos (4 accesos)
   static final int SQUAD_FITNESS = 30554;
   // $778A: columna del numero en la formacion del equipo 0: 1 a 11 juegan, 0 = afuera. @abstraccion Equipos (2 accesos)
   static final int SQUAD_LINEUP = 30602;
   // $7D4A: valores de las opciones del menu; los 11 primeros se copian a $7FDF-$7FE9 al armar el partido ($7D4B direcciones de patada, $7D4C duracion, $7D4F nivel, $7D50 / $7D51 colores, $7D52 alargue, $7D53 tacos, $7D54 EQUAL SKILL). INCIERTO: $7D4A, $7D4D y $7D4E. @abstraccion Opciones (1 accesos)
   static final int OPTION_VALUES = 32074;
   // $7D5C, $7D5D: semana y partido dentro de la semana de la competencia. @abstraccion Competencia (6 accesos)
   static final int COMPETITION_WEEK = 32092;
   // $7D5F: competencia en curso: 0 ninguna; bits 0-1 liga (se lleva tabla), bit 2 copa (alargue y repeticion). INCIERTO: no hubo competencia en r4. @abstraccion Competencia (6 accesos)
   static final int COMPETITION_TYPE = 32095;
   // $7D6C, $7D76: nombre de 10 letras del control de cada humano ("SINCLAIR  ", "KEMPSTON  "). @abstraccion Control (4 accesos)
   static final int CONTROL_NAMES = 32108;
   // $D962: copia de TEAM_LIST y del plantel en edicion (2 bloques de 0xD0) para deshacer EDIT TEAM; en el partido esa zona es de los sprites. @abstraccion Equipos (1 accesos)
   static final int TEAM_LIST_BACKUP = 55650;
   // $DB88: texto desempaquetado en curso (hasta 14 letras). @abstraccion MenuTexto (3 accesos)
   static final int TEXT_BUFFER = 56200;

   // ---- Constantes de la fase 4h: la IA del equipo de la computadora ----
   // $9269: entidad elegida por la ultima busqueda (0xFF = ninguna). @abstraccion IA.Roles (20 accesos)
   static final int CHOSEN_ENTITY = 37481;
   // $926A: mejor clase de angulo de la busqueda de cambio de jugador; en los choques, la direccion del segundo. @abstraccion Control.Seleccion (6 accesos)
   static final int BEST_ANGLE = 37482;
   // $9274: entidad en proceso en los recorridos (y la identidad del goleador en el festejo). @abstraccion IA.Roles (22 accesos)
   static final int SCRATCH_ENTITY = 37492;
   // $9275: direccion de trabajo: casi siempre hacia donde mira el jugador en turno, contra la que se compara DIRECTION_TO_TARGET; runSupportRole la usa para el corrimiento en X. @abstraccion IA.Conduccion (24 accesos)
   static final int WORK_DIRECTION = 37493;
   // $929B: entidad que lleva el juego del equipo que tiene la pelota (su perseguidor, elegido por chooseChaser): la referencia de los roles de apoyo y de las marcas. @abstraccion IA.Roles (8 accesos)
   static final int POSSESSION_LEADER = 37531;
   // $929C: destinatario del pase decidido: bit 7 = hay, bits 0-2 = entidad. En r4: 38 pases ($D039). @abstraccion IA.Poseedor (4 accesos)
   static final int PASS_TARGET = 37532;
   // $929F: distinto de 0 = hay que repartir los roles ya (entro una entidad nueva, $ADD9), sin esperar el tick multiplo de 8. @abstraccion IA.Roles (3 accesos)
   static final int ROLES_STALE = 37535;
   // $92A5: 2 = la pelota viaja hacia el fondo que se ve (el arquero queda en guardia, accion 2), 0 = se aleja. En r4 paso a 2 16 veces. @abstraccion IA.Arquero (3 accesos)
   static final int KEEPER_STANCE = 37541;
   // $92CB: espera al azar (75 a 229 ticks) de testRandomDelayElapsed. @abstraccion Reanudacion (2 accesos)
   static final int RANDOM_DELAY = 37579;
   // $92CC: puesto (0 a 7) elegido al azar para recibir una reanudacion. @abstraccion IA.Perseguidor (6 accesos)
   static final int RECEIVER_SLOT = 37580;
   // $92CD: bit 7 = el ultimo que toco la pelota (LAST_TOUCH_IDENTITY) no puede volver a tomarla ni ser elegido para ir a buscarla. @abstraccion Pelota (6 accesos)
   static final int KICKER_LOCKOUT = 37581;
   // $7FDF: distinto de 0 = el equipo rival del primero se queda parado. INCIERTO: que sea la opcion PRACTISE del menu; en r4 valio 0. @abstraccion Opciones (4 accesos)
   static final int OPTION_PRACTISE = 32735;
   // $7FE2: distinto de 0 = el arquero del humano se tira solo; 0 = se tira cuando el humano aprieta el disparo. INCIERTO: el nombre de la opcion; en r4 valio 0xFF. @abstraccion Opciones (1 accesos)
   static final int OPTION_AUTO_GOALIE = 32738;
   // $7FE3: distinto de 0 = el mando del humano pasa solo al jugador mas cercano a la pelota; 0 = lo cambia el humano con disparo mas direccion lejos de la pelota. INCIERTO: el nombre de la opcion; en r4 valio 0. @abstraccion Opciones (2 accesos)
   static final int OPTION_AUTO_RESELECT = 32739;
   // $FAFD: 11 niveles x 3 bytes: limite del sorteo (SKILL_LUCK_LIMIT), probabilidad de empujar la pelota (PUSH_AHEAD_CHANCE) y periodo del perseguidor en vueltas. Nivel 1: 0x90, 10, 20; nivel 10: 0xD0, 64, 1. @abstraccion IA.Nivel (1 accesos)
   static final int SKILL_TABLE = 64253;
   // $FB1E: 12 bytes, vuelta (ROUND_ROBIN_LAPS) de la ultima decision por indice: 0 y 1 perseguidor de cada equipo, 2 a 4 roles de apoyo, 5 a 11 marca por entidad. @abstraccion IA.Turno (1 accesos)
   static final int DECISION_STAMPS = 64286;
   // $FB2A: 12 bytes, vueltas entre decisiones: perseguidores segun el nivel, apoyo 5, 6 y 7, marcas 6. @abstraccion IA.Turno (1 accesos)
   static final int DECISION_PERIODS = 64298;
   // $D16D: operando del CP de Chaser.luck, escrito por Ai.decides (codigo automodificado). @abstraccion IA.Nivel (2 accesos)
   static final int SKILL_LUCK_LIMIT = 53613;
   // $D0C3: operando del CP de Chaser.pushAhead, escrito por Ai.decides (codigo automodificado). @abstraccion IA.Nivel (2 accesos)
   static final int PUSH_AHEAD_CHANCE = 53443;
   // $C743: operando de LD A,n: indice del periodo de la entidad en turno (codigo automodificado). @abstraccion IA.Turno (2 accesos)
   static final int PERIOD_INDEX_OPERAND = 51011;
   // $C65F, $C667, $C66F: operandos de LD A,n en assignSupportRoles: entidades de los atacantes con estado 2, 3 y 4, que los tres defensores van a marcar (codigo automodificado). @abstraccion IA.Roles (6 accesos)
   static final int MARKED_ATTACKER_OPERANDS = 50783;
   // $C7EF: operando de LD A,n: la entidad que marca el jugador en turno (codigo automodificado). @abstraccion IA.Marca (2 accesos)
   static final int MARKED_ENTITY_OPERAND = 51183;
   // $C901: operando de LD A,n: Y del destino del rol de apoyo 3 (codigo automodificado). @abstraccion IA.Apoyo (2 accesos)
   static final int SQUARE_SUPPORT_Y = 51457;
   // $CF19: operando de LD A,n: direccion del perseguidor a la pelota (codigo automodificado). @abstraccion IA.Perseguidor (2 accesos)
   static final int DIRECTION_TO_BALL_OPERAND = 53017;
   // $D663: operando de CP n: direccion hacia el destinatario, contra la que se compara la de cada rival (codigo automodificado). @abstraccion IA.Poseedor (2 accesos)
   static final int LANE_DIRECTION_OPERAND = 54883;
   // $B631: 8 bytes, distancia a la que el jugador empieza a frenar por velocidad / 16: 2, 3, 6, 11, 18, 21, 21, 21. @abstraccion IA.Conduccion (1 accesos)
   static final int STOPPING_DISTANCE_BY_SPEED = 46641;
   // $C82B: 8 pares (dy, dx) por direccion: donde se para el que marca respecto del marcado. @abstraccion IA.Marca (1 accesos)
   static final int MARK_OFFSETS = 51243;
   // $BE15: 5 clases de pendiente x 4 cuadrantes: direccion en 16 rumbos. @abstraccion Geometria (1 accesos)
   static final int FINE_DIRECTION_TABLE = 48661;
   // $BE8D: 4 filas de 16 de adelanto en Y y, 64 bytes despues, 4 de adelanto en X, por direccion y cantidad. @abstraccion Geometria (1 accesos)
   static final int LEAD_TABLE = 48781;
   // $BD14: 8 bytes por direccion del arquero: fila de KEEPER_HAND_OFFSETS. @abstraccion IA.Arquero (1 accesos)
   static final int KEEPER_FACING_ROWS = 48404;
   // $BD1C: por accion del arquero (2 a 10), 2 bytes: altura desde la que la pelota le pasa por arriba y altura desde la que la alcanza con las manos. En guardia 15 y 10; saltando 21 y 15; volando 17 y 13; estirado 5 y 0; agachado 12 y 0. @abstraccion IA.Arquero (1 accesos)
   static final int KEEPER_REACH_HEIGHTS = 48412;
   // $BD2E: por accion, caja (ancho, alto) en la que el cuerpo del arquero para la pelota. @abstraccion IA.Arquero (1 accesos)
   static final int KEEPER_REACH_BOX = 48430;
   // $BD3A: corrimiento en X de las manos del arquero (y, 50 bytes despues, en Y) por accion y direccion. @abstraccion IA.Arquero (1 accesos)
   static final int KEEPER_HAND_OFFSETS = 48442;
   // $FBC0: pares (dx, dy) que desplazan al arquero al volar, por accion y direccion. @abstraccion IA.Arquero (1 accesos)
   static final int KEEPER_DIVE_SHIFT = 64448;
   // $CB50: 4 pares (velocidad de la pelota, distancia) recorridos desde el final: 0x80 desde 51, 0x90 desde 79, 0xA0 desde 108, 0xB0 desde 139. @abstraccion IA.Poseedor (1 accesos)
   static final int KICK_POWER_BY_DISTANCE = 52048;
   // $CDD9: 8 pares (dy, dx) alrededor del punto de la reanudacion: puestos para recibir un lateral o un tiro libre. @abstraccion IA.Perseguidor (1 accesos)
   static final int RECEIVER_SLOT_OFFSETS = 52697;
   // $CDE9: 8 pares (dy, dx) alrededor del arco: puestos para esperar un corner. @abstraccion IA.Perseguidor (1 accesos)
   static final int CORNER_SLOT_OFFSETS = 52713;
   // $D12A: 4 pares (dx, dy) por direccion del que lleva la pelota: distancia maxima del rival para gambetear. @abstraccion IA.Poseedor (1 accesos)
   static final int SIDESTEP_RANGE = 53546;
   // $D447: 12 limites inferiores de direccion prohibida para un saque, por cuadrante. @abstraccion Reanudacion (1 accesos)
   static final int KICK_DIRECTION_MIN = 54343;
   // $D453: 12 limites superiores. @abstraccion Reanudacion (1 accesos)
   static final int KICK_DIRECTION_MAX = 54355;
   // $D45F: 12 direcciones de reemplazo. @abstraccion Reanudacion (1 accesos)
   static final int KICK_DIRECTION_REPLACEMENT = 54367;
   // Campo de entidad, desplazamiento -7: (arreglo en $9354) joystick de la gambeta en curso de un jugador de la computadora (sidestep); 0 = ninguna. INCIERTO: no corrio en r4. @abstraccion IA.Poseedor (3 accesos)
   static final int ENTITY_SIDESTEP = -7;

   // ---- Fase 4g: celdas de trabajo y operandos automodificados que faltaban ----
   // $9276: celda de trabajo general de 1 u 8 bytes: la diferencia de altura entre la pelota y el jugador en la tarea de contacto, la copia de las 8 Y en la tarea del orden de dibujo, y otros usos sueltos del menu y de la IA. @abstraccion Planificador (29 accesos)
   static final int SCRATCH_VALUE = 37494;
   // $AB94: operando de CP n en compareWithMinimum: la Y mas chica vista en la pasada (codigo automodificado). @abstraccion Sprite (4 accesos)
   static final int DRAW_SORT_MINIMUM_OPERAND = 43924;
   // $B0C9: operando de AND n en la disputa (Player.challenge): mascara del azar del poseedor, 15 normal y 7 en una barrida (codigo automodificado). @abstraccion Pelota (3 accesos)
   static final int CHALLENGE_RANDOM_MASK_OPERAND = 45257;
   // $B066: operando de ADD A,n en testBallNearEntity: variante de las tablas de alcance (0 pie, 8 largo, 16 cuerpo). @abstraccion Pelota (2 accesos)
   static final int REACH_VARIANT_OPERAND = 45158;
   // $9DEE: operando de LD E,n al final del indicador: repone en E la columna del sprite (codigo automodificado). @abstraccion Sprite (2 accesos)
   static final int CONTROL_MARKER_COLUMN_OPERAND = 40430;

   public String getProgramBytes() {
      return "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";
   }

   public boolean pushesInterruptReturns() {
      return true;
   }

   // $0: direccion 0 de la ROM (arranque): metodo vacio, sin ninguna llamada en la fuente.
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Menu
   public void romStart() {
   }

   // $38: ROM MASK-INT: interrupcion enmascarable de la ROM (incrementa FRAMES $5C78 y llama a KEYBOARD).
   // Evidencia: direccion estandar de la ROM; escribe 23672 (FRAMES); 26716 corridas. @abstraccion Teclado
   public void romMaskableInterrupt() {
      pc(56, 1, 11);
      push(AF());
      pc(57, 1, 11);
      push(HL());
      pc(58, 1, 16);
      HL(mem16(23672, 58));
      pc(61, 1, 6);
      HL(inc16(HL()));
      pc(62, 1, 16);
      int var1 = HL();
      wMem16(23672, var1, 62);
      pc(65, 1, 4);
      A(H());
      pc(66, 1, 4);
      int var2 = L();
      int var3 = A();
      A(alu("or", var3, var2));
      pc(67, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         pc(69, 2, 23);
         int var4 = IY() + 64;
         int var5 = mem(var4, 69);
         int var6 = alu("inc", var5);
         wMem(var4, var6, 69);
      }

      pc(72, 1, 11);
      push(BC());
      pc(73, 1, 11);
      push(DE());
      pc(74, 1, 17);
      push(77);
      int var7 = SP();
      romKeyboard();
      if(!returned(var7)) {
         pc(77, 1, 10);
         DE(pop());
         pc(78, 1, 10);
         BC(pop());
         pc(79, 1, 10);
         HL(pop());
         pc(80, 1, 10);
         AF(pop());
         pc(81, 1, 4);
         ei();
         pc(82, 1, 10);
      }
   }

   // $28E: ROM KEY-SCAN: barre las 8 semifilas del teclado y deja el codigo de tecla en DE.
   // Evidencia: direccion estandar de la ROM de 48K; unico inC del juego; 26715 corridas, 201707 lecturas de las 8 semifilas.
   // @abstraccion Teclado
   public void romKeyScan() {
      pc(654, 1, 7);
      L(47);
      pc(656, 1, 10);
      DE(65535);
      pc(659, 1, 10);
      BC(65278);

      while(true) {
         pc(662, 2, 12);
         A(inC(BC(), 662));
         pc(664, 1, 4);
         int var1 = A();
         A(alu("cpl", var1));
         pc(665, 1, 7);
         int var2 = A();
         A(alu("and", var2, 31));
         pc(667, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(669, 1, 4);
            H(A());
            pc(670, 1, 4);
            A(L());

            label44:
            while(true) {
               pc(671, 1, 4);
               int var3 = D();
               D(alu("inc", var3));
               pc(672, 1, 5);
               if(flag(64, true)) {
                  tstates(6);
                  return;
               }

               while(true) {
                  pc(673, 1, 7);
                  int var4 = A();
                  A(alu("sub", var4, 8));
                  pc(675, 2, 8);
                  int var5 = H();
                  H(alu("srl", var5));
                  pc(677, 1, 7);
                  if(!flag(1, true)) {
                     pc(679, 1, 4);
                     D(E());
                     pc(680, 1, 4);
                     E(A());
                     pc(681, 1, 7);
                     if(!flag(64, true)) {
                        break label44;
                     }

                     tstates(5);
                     break;
                  }

                  tstates(5);
               }
            }
         }

         pc(683, 1, 4);
         int var6 = L();
         L(alu("dec", var6));
         pc(684, 2, 8);
         int var7 = B();
         B(alu("rlc", var7));
         pc(686, 1, 7);
         if(!flag(1, false)) {
            pc(688, 1, 4);
            A(D());
            pc(689, 1, 4);
            int var8 = A();
            A(alu("inc", var8));
            pc(690, 1, 5);
            if(flag(64, false)) {
               tstates(6);
               return;
            }

            pc(691, 1, 7);
            int var9 = A();
            alu("cp", var9, 40);
            pc(693, 1, 5);
            if(flag(64, false)) {
               tstates(6);
               return;
            }

            pc(694, 1, 7);
            int var10 = A();
            alu("cp", var10, 25);
            pc(696, 1, 5);
            if(flag(64, false)) {
               tstates(6);
               return;
            }

            pc(697, 1, 4);
            A(E());
            pc(698, 1, 4);
            E(D());
            pc(699, 1, 4);
            D(A());
            pc(700, 1, 7);
            int var11 = A();
            alu("cp", var11, 24);
            pc(702, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $2BF: ROM KEYBOARD: rutina de teclado de la interrupcion de la ROM (llama a KEY-SCAN y actualiza LAST_K $5C08).
   // Evidencia: direccion estandar de la ROM; llama a $28E; 26715 corridas (una por cuadro mientras corre la ISR de la ROM: menu).
   // @abstraccion Teclado
   public void romKeyboard() {
      pc(703, 1, 17);
      push(706);
      int var1 = SP();
      romKeyScan();
      if(!returned(var1)) {
         pc(706, 1, 5);
         if(flag(64, true)) {
            tstates(6);
         } else {
            pc(707, 1, 10);
            HL(23552);

            while(true) {
               pc(710, 2, 12);
               int var2 = mem(HL(), 710);
               bit(7, var2);
               pc(712, 1, 7);
               if(flag(64, true)) {
                  tstates(5);
               } else {
                  pc(714, 1, 6);
                  HL(inc16(HL()));
                  pc(715, 1, 11);
                  int var3 = mem(HL(), 715);
                  int var4 = alu("dec", var3);
                  wMem(HL(), var4, 715);
                  pc(716, 1, 6);
                  HL(dec16(HL()));
                  pc(717, 1, 7);
                  if(flag(64, true)) {
                     tstates(5);
                  } else {
                     pc(719, 1, 10);
                     wMem(HL(), 255, 719);
                  }
               }

               pc(721, 1, 4);
               A(L());
               pc(722, 1, 10);
               HL(23556);
               pc(725, 1, 4);
               int var5 = L();
               int var6 = A();
               alu("cp", var6, var5);
               pc(726, 1, 7);
               if(!flag(64, true)) {
                  pc(728, 1, 17);
                  push(731);
                  int var7 = SP();
                  romKeyTest();
                  if(returned(var7)) {
                     return;
                  }

                  pc(731, 1, 5);
                  if(flag(1, true)) {
                     tstates(6);
                     return;
                  }

                  label67: {
                     pc(732, 1, 10);
                     HL(23552);
                     pc(735, 1, 7);
                     int var8 = mem(HL(), 735);
                     int var9 = A();
                     alu("cp", var9, var8);
                     pc(736, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                     } else {
                        pc(738, 1, 4);
                        exHLDE();
                        pc(739, 1, 10);
                        HL(23556);
                        pc(742, 1, 7);
                        int var10 = mem(HL(), 742);
                        int var11 = A();
                        alu("cp", var11, var10);
                        pc(743, 1, 7);
                        if(!flag(64, false)) {
                           pc(745, 2, 12);
                           int var12 = mem(HL(), 745);
                           bit(7, var12);
                           pc(747, 1, 7);
                           if(flag(64, true)) {
                              tstates(5);
                           } else {
                              pc(749, 1, 4);
                              exHLDE();
                              pc(750, 2, 12);
                              int var13 = mem(HL(), 750);
                              bit(7, var13);
                              pc(752, 1, 5);
                              if(flag(64, false)) {
                                 tstates(6);
                                 return;
                              }
                           }

                           pc(753, 1, 4);
                           E(A());
                           pc(754, 1, 7);
                           int var14 = A();
                           wMem(HL(), var14, 754);
                           pc(755, 1, 6);
                           HL(inc16(HL()));
                           pc(756, 1, 10);
                           wMem(HL(), 5, 756);
                           pc(758, 1, 6);
                           HL(inc16(HL()));
                           pc(759, 1, 13);
                           A(mem(23561, 759));
                           pc(762, 1, 7);
                           int var15 = A();
                           wMem(HL(), var15, 762);
                           pc(763, 1, 6);
                           HL(inc16(HL()));
                           pc(764, 2, 19);
                           C(mem(IY() + 7, 764));
                           pc(767, 2, 19);
                           D(mem(IY() + 1, 767));
                           pc(770, 1, 11);
                           push(HL());
                           pc(771, 1, 17);
                           push(774);
                           int var16 = SP();
                           romKeyDecode();
                           if(returned(var16)) {
                              return;
                           }

                           pc(774, 1, 10);
                           HL(pop());
                           pc(775, 1, 7);
                           int var17 = A();
                           wMem(HL(), var17, 775);
                           break label67;
                        }

                        tstates(5);
                     }

                     pc(784, 1, 6);
                     HL(inc16(HL()));
                     pc(785, 1, 10);
                     wMem(HL(), 5, 785);
                     pc(787, 1, 6);
                     HL(inc16(HL()));
                     pc(788, 1, 11);
                     int var21 = mem(HL(), 788);
                     int var22 = alu("dec", var21);
                     wMem(HL(), var22, 788);
                     pc(789, 1, 5);
                     if(flag(64, true)) {
                        tstates(6);
                        return;
                     }

                     pc(790, 1, 13);
                     A(mem(23562, 790));
                     pc(793, 1, 7);
                     int var23 = A();
                     wMem(HL(), var23, 793);
                     pc(794, 1, 6);
                     HL(inc16(HL()));
                     pc(795, 1, 7);
                     A(mem(HL(), 795));
                     pc(796, 1, 12);
                  }

                  pc(776, 1, 13);
                  int var18 = A();
                  wMem(23560, var18, 776);
                  pc(779, 2, 23);
                  int var19 = IY() + 1;
                  int var20 = mem(var19, 779) | 32;
                  wMem(var19, var20, 779);
                  pc(783, 1, 10);
                  return;
               }

               tstates(5);
            }
         }
      }
   }

   // $31E: K-TEST de la ROM: convierte la tecla de KEY-SCAN en el codigo principal.
   // @abstraccion Teclado
   public void romKeyTest() {
      pc(798, 1, 4);
      B(D());
      pc(799, 1, 7);
      D(0);
      pc(801, 1, 4);
      A(E());
      pc(802, 1, 7);
      int var1 = A();
      alu("cp", var1, 39);
      pc(804, 1, 5);
      if(flag(1, true)) {
         tstates(6);
      } else {
         pc(805, 1, 7);
         int var2 = A();
         alu("cp", var2, 24);
         pc(807, 1, 7);
         if(flag(64, true)) {
            tstates(5);
         } else {
            pc(809, 2, 8);
            int var3 = B();
            bit(7, var3);
            pc(811, 1, 5);
            if(flag(64, true)) {
               tstates(6);
               return;
            }
         }

         pc(812, 1, 10);
         HL(517);
         pc(815, 1, 11);
         int var4 = DE();
         int var5 = HL();
         HL(alu("add16", var5, var4));
         pc(816, 1, 7);
         A(mem(HL(), 816));
         pc(817, 1, 4);
         int var6 = A();
         alu("scf", var6);
         pc(818, 1, 10);
      }
   }

   // $333: K-DECODE de la ROM: aplica mayusculas y modo al codigo de la tecla.
   // @abstraccion Teclado
   public void romKeyDecode() {
      pc(819, 1, 4);
      A(E());
      pc(820, 1, 7);
      int var1 = A();
      alu("cp", var1, 58);
      pc(822, 1, 7);
      if(flag(1, false)) {
         tstates(5);
         pc(871, 1, 7);
         int var13 = A();
         alu("cp", var13, 48);
         pc(873, 1, 5);
         if(flag(1, false)) {
            tstates(6);
            return;
         }

         pc(874, 1, 4);
         int var14 = C();
         C(alu("dec", var14));
         pc(875, 1, 10);
         if(!flag(128, false)) {
            pc(878, 1, 7);
            if(flag(64, true)) {
               tstates(5);
               pc(905, 1, 10);
               HL(560);
               pc(908, 1, 7);
               int var28 = A();
               alu("cp", var28, 57);
               pc(910, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  pc(912, 1, 7);
                  int var29 = A();
                  alu("cp", var29, 48);
                  pc(914, 1, 7);
                  if(!flag(64, false)) {
                     pc(916, 1, 7);
                     int var30 = A();
                     A(alu("and", var30, 7));
                     pc(918, 1, 7);
                     int var31 = A();
                     A(alu("add", var31, 128));
                     pc(920, 1, 4);
                     int var32 = B();
                     B(alu("inc", var32));
                     pc(921, 1, 5);
                     if(flag(64, false)) {
                        tstates(6);
                        return;
                     }

                     pc(922, 1, 7);
                     int var33 = A();
                     A(alu("xor", var33, 15));
                     pc(924, 1, 10);
                     return;
                  }

                  tstates(5);
               }
            } else {
               pc(880, 1, 10);
               HL(596);
               pc(883, 2, 8);
               int var20 = B();
               bit(5, var20);
               pc(885, 1, 7);
               if(!flag(64, false)) {
                  pc(887, 1, 7);
                  int var21 = A();
                  alu("cp", var21, 56);
                  pc(889, 1, 7);
                  if(flag(1, true)) {
                     tstates(5);
                     pc(898, 1, 7);
                     int var25 = A();
                     A(alu("sub", var25, 54));
                     pc(900, 1, 4);
                     int var26 = B();
                     B(alu("inc", var26));
                     pc(901, 1, 5);
                     if(flag(64, false)) {
                        tstates(6);
                        return;
                     }

                     pc(902, 1, 7);
                     int var27 = A();
                     A(alu("add", var27, 254));
                     pc(904, 1, 10);
                     return;
                  }

                  pc(891, 1, 7);
                  int var22 = A();
                  A(alu("sub", var22, 32));
                  pc(893, 1, 4);
                  int var23 = B();
                  B(alu("inc", var23));
                  pc(894, 1, 5);
                  if(flag(64, false)) {
                     tstates(6);
                     return;
                  }

                  pc(895, 1, 7);
                  int var24 = A();
                  A(alu("add", var24, 8));
                  pc(897, 1, 10);
                  return;
               }

               tstates(5);
            }
         } else {
            pc(925, 1, 4);
            int var15 = B();
            B(alu("inc", var15));
            pc(926, 1, 5);
            if(flag(64, false)) {
               tstates(6);
               return;
            }

            pc(927, 2, 8);
            int var16 = B();
            bit(5, var16);
            pc(929, 1, 10);
            HL(560);
            pc(932, 1, 7);
            if(!flag(64, true)) {
               pc(934, 1, 7);
               int var17 = A();
               A(alu("sub", var17, 16));
               pc(936, 1, 7);
               int var18 = A();
               alu("cp", var18, 34);
               pc(938, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
                  pc(946, 1, 7);
                  A(64);
                  pc(948, 1, 10);
                  return;
               }

               pc(940, 1, 7);
               int var19 = A();
               alu("cp", var19, 32);
               pc(942, 1, 5);
               if(flag(64, true)) {
                  tstates(6);
                  return;
               }

               pc(943, 1, 7);
               A(95);
               pc(945, 1, 10);
               return;
            }

            tstates(5);
         }
      } else {
         pc(824, 1, 4);
         int var2 = C();
         C(alu("dec", var2));
         pc(825, 1, 10);
         if(!flag(128, false)) {
            pc(828, 1, 7);
            if(!flag(64, false)) {
               pc(830, 1, 7);
               int var11 = A();
               A(alu("add", var11, 79));
               pc(832, 1, 10);
               return;
            }

            tstates(5);
            pc(833, 1, 10);
            HL(491);
            pc(836, 1, 4);
            int var12 = B();
            B(alu("inc", var12));
            pc(837, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               pc(839, 1, 10);
               HL(517);
            }
         } else {
            pc(847, 1, 10);
            HL(553);
            pc(850, 2, 8);
            int var3 = B();
            bit(0, var3);
            pc(852, 1, 7);
            if(!flag(64, false)) {
               pc(854, 2, 8);
               int var4 = D();
               bit(3, var4);
               pc(856, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
                  pc(868, 1, 7);
                  int var8 = A();
                  A(alu("add", var8, 165));
                  pc(870, 1, 10);
                  return;
               }

               pc(858, 2, 20);
               int var5 = mem(IY() + 48, 858);
               bit(3, var5);
               pc(862, 1, 5);
               if(flag(64, true)) {
                  tstates(6);
                  return;
               }

               pc(863, 1, 4);
               int var6 = B();
               B(alu("inc", var6));
               pc(864, 1, 5);
               if(flag(64, true)) {
                  tstates(6);
                  return;
               }

               pc(865, 1, 7);
               int var7 = A();
               A(alu("add", var7, 32));
               pc(867, 1, 10);
               return;
            }

            tstates(5);
         }
      }

      pc(842, 1, 7);
      D(0);
      pc(844, 1, 11);
      int var9 = DE();
      int var10 = HL();
      HL(alu("add16", var10, var9));
      pc(845, 1, 7);
      A(mem(HL(), 845));
      pc(846, 1, 10);
   }

   // $E44: ROM CL-LINE: borra las B lineas de texto de abajo de la pantalla con el atributo permanente (ATTR_P).
   // Evidencia: direccion estandar de la ROM de 48K; 19 corridas, 111872 escrituras de pixel y 13984 de atributo.
   // @abstraccion Pantalla
   public void romClearLines() {
      pc(3652, 1, 11);
      push(BC());
      pc(3653, 1, 17);
      push(3656);
      int var1 = SP();
      romLineAddress();
      if(!returned(var1)) {
         pc(3656, 1, 7);
         C(8);

         while(true) {
            pc(3658, 1, 11);
            push(BC());
            pc(3659, 1, 11);
            push(HL());
            pc(3660, 1, 4);
            A(B());

            while(true) {
               pc(3661, 1, 7);
               int var2 = A();
               A(alu("and", var2, 7));
               pc(3663, 1, 4);
               int var3 = A();
               A(alu("rrca", var3));
               pc(3664, 1, 4);
               int var4 = A();
               A(alu("rrca", var4));
               pc(3665, 1, 4);
               int var5 = A();
               A(alu("rrca", var5));
               pc(3666, 1, 4);
               C(A());
               pc(3667, 1, 4);
               A(B());
               pc(3668, 1, 7);
               B(0);
               pc(3670, 1, 4);
               int var6 = C();
               C(alu("dec", var6));
               pc(3671, 1, 4);
               D(H());
               pc(3672, 1, 4);
               E(L());
               pc(3673, 1, 10);
               wMem(HL(), 0, 3673);
               pc(3675, 1, 6);
               DE(inc16(DE()));
               pc(3676, 2, 21);
               ldir(3676);
               pc(3678, 1, 10);
               DE(1793);
               pc(3681, 1, 11);
               int var7 = DE();
               int var8 = HL();
               HL(alu("add16", var8, var7));
               pc(3682, 1, 4);
               int var9 = A();
               A(alu("dec", var9));
               pc(3683, 1, 7);
               int var10 = A();
               A(alu("and", var10, 248));
               pc(3685, 1, 4);
               B(A());
               pc(3686, 1, 7);
               if(!flag(64, true)) {
                  pc(3688, 1, 10);
                  HL(pop());
                  pc(3689, 1, 4);
                  int var11 = H();
                  H(alu("inc", var11));
                  pc(3690, 1, 10);
                  BC(pop());
                  pc(3691, 1, 4);
                  int var12 = C();
                  C(alu("dec", var12));
                  pc(3692, 1, 7);
                  if(!flag(64, true)) {
                     pc(3694, 1, 17);
                     push(3697);
                     int var13 = SP();
                     romAttributeAddress();
                     if(returned(var13)) {
                        return;
                     }

                     pc(3697, 1, 4);
                     H(D());
                     pc(3698, 1, 4);
                     L(E());
                     pc(3699, 1, 6);
                     DE(inc16(DE()));
                     pc(3700, 1, 13);
                     A(mem(23693, 3700));
                     pc(3703, 2, 20);
                     int var14 = mem(IY() + 2, 3703);
                     bit(0, var14);
                     pc(3707, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                     } else {
                        pc(3709, 1, 13);
                        A(mem(23624, 3709));
                     }

                     pc(3712, 1, 7);
                     int var15 = A();
                     wMem(HL(), var15, 3712);
                     pc(3713, 1, 6);
                     BC(dec16(BC()));
                     pc(3714, 2, 21);
                     ldir(3714);
                     pc(3716, 1, 10);
                     BC(pop());
                     pc(3717, 1, 7);
                     C(33);
                     pc(3719, 1, 10);
                     return;
                  }

                  tstates(5);
                  break;
               }

               tstates(5);
            }
         }
      }
   }

   // $E88: CL-ATTR de la ROM: direccion de atributos de una linea.
   // @abstraccion Pantalla
   public void romAttributeAddress() {
      pc(3720, 1, 4);
      A(H());
      pc(3721, 1, 4);
      int var1 = A();
      A(alu("rrca", var1));
      pc(3722, 1, 4);
      int var2 = A();
      A(alu("rrca", var2));
      pc(3723, 1, 4);
      int var3 = A();
      A(alu("rrca", var3));
      pc(3724, 1, 4);
      int var4 = A();
      A(alu("dec", var4));
      pc(3725, 1, 7);
      int var5 = A();
      A(alu("or", var5, 80));
      pc(3727, 1, 4);
      H(A());
      pc(3728, 1, 4);
      exHLDE();
      pc(3729, 1, 4);
      H(C());
      pc(3730, 1, 4);
      L(B());
      pc(3731, 1, 11);
      int var6 = HL();
      int var7 = HL();
      HL(alu("add16", var7, var6));
      pc(3732, 1, 11);
      int var8 = HL();
      int var9 = HL();
      HL(alu("add16", var9, var8));
      pc(3733, 1, 11);
      int var10 = HL();
      int var11 = HL();
      HL(alu("add16", var11, var10));
      pc(3734, 1, 11);
      int var12 = HL();
      int var13 = HL();
      HL(alu("add16", var13, var12));
      pc(3735, 1, 11);
      int var14 = HL();
      int var15 = HL();
      HL(alu("add16", var15, var14));
      pc(3736, 1, 4);
      B(H());
      pc(3737, 1, 4);
      C(L());
      pc(3738, 1, 10);
   }

   // $E9B: CL-ADDR de la ROM: direccion de pantalla de la linea B.
   // @abstraccion Pantalla
   public void romLineAddress() {
      pc(3739, 1, 7);
      A(24);
      pc(3741, 1, 4);
      int var1 = B();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(3742, 1, 4);
      D(A());
      pc(3743, 1, 4);
      int var3 = A();
      A(alu("rrca", var3));
      pc(3744, 1, 4);
      int var4 = A();
      A(alu("rrca", var4));
      pc(3745, 1, 4);
      int var5 = A();
      A(alu("rrca", var5));
      pc(3746, 1, 7);
      int var6 = A();
      A(alu("and", var6, 224));
      pc(3748, 1, 4);
      L(A());
      pc(3749, 1, 4);
      A(D());
      pc(3750, 1, 7);
      int var7 = A();
      A(alu("and", var7, 24));
      pc(3752, 1, 7);
      int var8 = A();
      A(alu("or", var8, 64));
      pc(3754, 1, 4);
      H(A());
      pc(3755, 1, 10);
   }

   // $22B0: ROM PIXEL-ADD (entrada en $22B0, despues del chequeo de rango): de C = x y A = y en pixeles deja HL = direccion de pantalla y A = x mod 8.
   // Evidencia: direccion estandar de la ROM; lo llaman menuCellPixelAddress y xorMenuCursor.
   // @abstraccion Pantalla
   public void romPixelAddress() {
      pc(8880, 1, 4);
      B(A());
      pc(8881, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(8882, 1, 4);
      int var3 = A();
      A(alu("rra", var3));
      pc(8883, 1, 4);
      int var4 = A();
      alu("scf", var4);
      pc(8884, 1, 4);
      int var5 = A();
      A(alu("rra", var5));
      pc(8885, 1, 4);
      int var6 = A();
      int var7 = A();
      A(alu("and", var7, var6));
      pc(8886, 1, 4);
      int var8 = A();
      A(alu("rra", var8));
      pc(8887, 1, 4);
      int var9 = B();
      int var10 = A();
      A(alu("xor", var10, var9));
      pc(8888, 1, 7);
      int var11 = A();
      A(alu("and", var11, 248));
      pc(8890, 1, 4);
      int var12 = B();
      int var13 = A();
      A(alu("xor", var13, var12));
      pc(8891, 1, 4);
      H(A());
      pc(8892, 1, 4);
      A(C());
      pc(8893, 1, 4);
      int var14 = A();
      A(alu("rlca", var14));
      pc(8894, 1, 4);
      int var15 = A();
      A(alu("rlca", var15));
      pc(8895, 1, 4);
      int var16 = A();
      A(alu("rlca", var16));
      pc(8896, 1, 4);
      int var17 = B();
      int var18 = A();
      A(alu("xor", var18, var17));
      pc(8897, 1, 7);
      int var19 = A();
      A(alu("and", var19, 199));
      pc(8899, 1, 4);
      int var20 = B();
      int var21 = A();
      A(alu("xor", var21, var20));
      pc(8900, 1, 4);
      int var22 = A();
      A(alu("rlca", var22));
      pc(8901, 1, 4);
      int var23 = A();
      A(alu("rlca", var23));
      pc(8902, 1, 4);
      L(A());
      pc(8903, 1, 4);
      A(C());
      pc(8904, 1, 7);
      int var24 = A();
      A(alu("and", var24, 7));
      pc(8906, 1, 10);
   }

   // $2C8D: ALPHA de la ROM: carry = A es una letra.
   // @abstraccion Teclado
   public void romIsAlpha() {
      pc(11405, 1, 7);
      int var1 = A();
      alu("cp", var1, 65);
      pc(11407, 1, 4);
      int var2 = A();
      alu("ccf", var2);
      pc(11408, 1, 5);
      if(flag(1, true)) {
         tstates(6);
      } else {
         pc(11409, 1, 7);
         int var3 = A();
         alu("cp", var3, 91);
         pc(11411, 1, 5);
         if(flag(1, false)) {
            tstates(6);
         } else {
            pc(11412, 1, 7);
            int var4 = A();
            alu("cp", var4, 97);
            pc(11414, 1, 4);
            int var5 = A();
            alu("ccf", var5);
            pc(11415, 1, 5);
            if(flag(1, true)) {
               tstates(6);
            } else {
               pc(11416, 1, 7);
               int var6 = A();
               alu("cp", var6, 123);
               pc(11418, 1, 10);
            }
         }
      }
   }

   // $5C55: espera B interrupciones (HALT; DJNZ).
   // @abstraccion Menu
   public void waitFrames() {
      while(true) {
         pc(23637, 1, 4);
         halt(23637);
         pc(23638, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(23640, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $5C5D: A = A * 16.
   // @abstraccion Menu
   public void multiplyBy16() {
      pc(23645, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("add", var2, var1));
      pc(23646, 1, 4);
      int var3 = A();
      int var4 = A();
      A(alu("add", var4, var3));
      pc(23647, 1, 4);
      int var5 = A();
      int var6 = A();
      A(alu("add", var6, var5));
      pc(23648, 1, 4);
      int var7 = A();
      int var8 = A();
      A(alu("add", var8, var7));
      pc(23649, 1, 10);
   }

   // $5C9E: no es codigo: son los bytes de la tabla MENU_PAGE_HANDLERS traducidos como instrucciones; nadie lo llama y termina en untranslated.
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Menu
   public void menuPageHandlersAsCode() {
      pc(23710, 1, 11);
      push(AF());
      pc(23711, 1, 7);
      H(mem(HL(), 23711));
      pc(23712, 1, 4);
      B(D());
      pc(23713, 1, 4);
      E(H());
      pc(23714, 1, 6);
      DE(inc16(DE()));
      pc(23715, 1, 4);
      H(A());
      pc(23716, 1, 4);
      int var1 = A();
      A(alu("cpl", var1));
      pc(23717, 1, 4);
      H(A());
      pc(23718, 1, 4);
      pc(23719, 1, 4);
      exAF(AF());
      pc(23720, 1, 11);
      int var2 = BC();
      int var3 = HL();
      HL(alu("add16", var3, var2));
      pc(23721, 1, 11);
      int var4 = BC();
      int var5 = HL();
      HL(alu("add16", var5, var4));
      pc(23722, 1, 6);
      DE(inc16(DE()));
      pc(23723, 1, 11);
      int var6 = BC();
      int var7 = HL();
      HL(alu("add16", var7, var6));
      pc(23724, 1, 6);
      DE(dec16(DE()));
      pc(23725, 1, 4);
      int var8 = C();
      C(alu("inc", var8));
      pc(23726, 1, 4);
      int var9 = B();
      B(alu("inc", var9));
      pc(23727, 1, 7);
      int var10 = A();
      wMem(BC(), var10, 23727);
      pc(23728, 1, 7);
      B(0);
      pc(23730, 1, 7);
      int var11 = A();
      alu("cp", var11, 255);
      pc(23732, 1, 11);
      romMaskableInterrupt();
      untranslated(23733);
   }

   // $5CC0: borra la pantalla del menu: atributo 0x39 (papel blanco, tinta azul), borde blanco y romClearLines.
   // Evidencia: 19 corridas; es uno de los 4 metodos que cambian el borde.
   // @abstraccion MenuTexto
   public void clearMenuScreen() {
      pc(23744, 1, 17);
      push(23747);
      int var1 = SP();
      setHighlightMenuAttribute();
      if(!returned(var1)) {
         pc(23747, 1, 7);
         A(7);
         pc(23749, 1, 11);
         int var2 = A() << 8 | 254;
         int var3 = A();
         out(var2, var3);
         pc(23751, 1, 7);
         B(23);
         pc(23753, 1, 10);
         romClearLines();
      }
   }

   // $5CCC: atributo de texto normal (0x0F) por setMenuAttribute.
   // @abstraccion MenuTexto
   public void setNormalMenuAttribute() {
      code.enter(0x5CCC);
      text.normal(-1);
   }

   // $5CD0: atributo de texto resaltado (0x39) por setMenuAttribute.
   // @abstraccion MenuTexto
   public void setHighlightMenuAttribute() {
      text.highlight();
   }

   // $5CD2: fija A como atributo del menu (MENU_ATTR y ATTR_P de la ROM, $5C8D) y apaga el bit 0 de (IY+84).
   // INCIERTO: el bit 0 de (IY+84): drawMenuGlyph solo pinta el atributo si esta en 0.
   // @abstraccion MenuTexto
   public void setMenuAttribute() {
      text.setAttribute();
   }

   // $5CD8: RES 0,(IY+84): apaga el bit 0 de $5C8E.
   // INCIERTO: el efecto de ese bit en drawMenuGlyph.
   // @abstraccion MenuTexto
   public void clearInverseVideo() {
      code.enter(0x5CD8);
      text.clearInverse(-1);
   }

   // $5CF5: printMenuText con el texto en HL.
   // @abstraccion MenuTexto
   public void printMenuTextFromHL() {
      text.printTextFromHL();
   }

   // $5CF6: imprime BC caracteres del texto DE con printMenuChar.
   // @abstraccion MenuTexto
   public void printMenuText() {
      text.printText();
   }

   // $5D01: A (0 a 99) -> E = caracter de las decenas, D = el de las unidades.
   // @abstraccion MenuTexto
   public void byteToDecimalChars() {
      text.decimalDigits();
   }

   // $5D0C: espera una tecla nueva de la ROM (bit 5 de FLAGS) y devuelve LAST_K en A.
   // Evidencia: 464688 corridas (el bucle de espera del nombre en EDIT TEAM).
   // @abstraccion Teclado
   public void waitRomKey() {
      while(true) {
         pc(23820, 2, 20);
         int var1 = mem(IY() + 1, 23820);
         bit(5, var1);
         pc(23824, 1, 7);
         if(!flag(64, false)) {
            pc(23826, 2, 23);
            int var2 = IY() + 1;
            int var3 = mem(var2, 23826) & -33;
            wMem(var2, var3, 23826);
            pc(23830, 1, 13);
            A(mem(23560, 23830));
            pc(23833, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $5D1A: imprime un espacio.
   // @abstraccion MenuTexto
   public void printMenuSpace() {
      text.printSpace();
   }

   // $5D1E: retrocede una columna la posicion de impresion (caracter 8).
   // @abstraccion MenuTexto
   public void printMenuBackspace() {
      text.printBackspace();
   }

   // $5D24: imprime el caracter A en MENU_PRINT_POS (C = columna de 0 a 41, B = fila) y avanza: 13 baja de linea, 8 retrocede, a la columna 42 pasa a la fila siguiente (tope 24).
   // Conserva BC, DE, HL e IX.
   // Evidencia: llama a drawMenuGlyph; 42 columnas porque la fuente del menu es de 6 pixeles.
   // @abstraccion MenuTexto
   public void printMenuChar() {
      text.printChar();
   }

   // $5D5D: como byteToDecimalChars pero la decena 0 sale como espacio.
   // @abstraccion MenuTexto
   public void byteToDecimalCharsBlankZero() {
      text.decimalDigitsBlankZero();
   }

   // $5D67: imprime A en dos caracteres; si A es 0 imprime dos espacios.
   // @abstraccion MenuTexto
   public void printTwoDigitsOrBlank() {
      text.printTwoDigitsOrBlank();
   }

   // $5D6D: imprime A en dos caracteres, sin cero a la izquierda.
   // @abstraccion MenuTexto
   public void printTwoDigits() {
      text.printTwoDigits();
   }

   // $5D70: imprime el caracter E y despues el D.
   // @abstraccion MenuTexto
   public void printCharsED() {
      text.printCharsED();
   }

   // $5D78: A = byte numero A de la tabla cuya direccion esta escrita en los 2 bytes que siguen al CALL (parametro en linea: la rutina corrige su direccion de retorno). HL queda apuntando al byte.
   // Evidencia: 5584 corridas; el POP HL / CALL loadWordFromHL / EX (SP),HL del principio.
   // @abstraccion Menu
   public void inlineTableByte() {
      pc(23928, 1, 10);
      HL(pop());
      pc(23929, 1, 11);
      push(DE());
      pc(23930, 1, 17);
      push(23933);
      int var1 = SP();
      loadWordFromHL();
      if(!returned(var1)) {
         pc(23933, 1, 19);
         HL(ex_iSP_REG(HL()));
         pc(23934, 1, 4);
         exHLDE();
         byteAtHLPlusA();
         int var2 = peek();
         if(var2 == 24906 || var2 == 25164 || var2 == 25172 || var2 == 25376 || var2 == 25378 || var2 == 25995 || var2 == 27808 || var2 == 27813) {
            pop();
         }

      }
   }

   // $5D7F: HL += A; A = (HL). Conserva DE.
   // @abstraccion Menu
   public void byteAtHLPlusA() {
      pc(23935, 1, 11);
      push(DE());
      pc(23936, 1, 4);
      E(A());
      pc(23937, 1, 7);
      D(0);
      pc(23939, 1, 11);
      int var1 = DE();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(23940, 1, 7);
      A(mem(HL(), 23940));
      pc(23941, 1, 10);
      DE(pop());
      pc(23942, 1, 10);
   }

   // $5D87: corre GLYPH_BUFFER 4 pixeles a la derecha.
   // @abstraccion MenuTexto
   public void shiftGlyphBufferRight4() {
      pc(23943, 1, 17);
      push(23946);
      int var1 = SP();
      shiftGlyphBufferRight2();
      if(!returned(var1)) {
         shiftGlyphBufferRight2();
      }
   }

   // $5D8A: corre GLYPH_BUFFER 2 pixeles a la derecha.
   // @abstraccion MenuTexto
   public void shiftGlyphBufferRight2() {
      pc(23946, 1, 17);
      push(23949);
      int var1 = SP();
      shiftGlyphBufferRight();
      if(!returned(var1)) {
         shiftGlyphBufferRight();
      }
   }

   // $5D8D: corre GLYPH_BUFFER (33 bytes) un pixel a la derecha (RR encadenado).
   // @abstraccion MenuTexto
   public void shiftGlyphBufferRight() {
      pc(23949, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(23950, 1, 10);
      HL(GLYPH_BUFFER);
      pc(23953, 1, 7);
      B(33);

      while(true) {
         pc(23955, 2, 15);
         int var3 = mem(HL(), 23955);
         int var4 = alu("rr", var3);
         wMem(HL(), var4, 23955);
         pc(23957, 1, 6);
         HL(inc16(HL()));
         pc(23958, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(23960, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $5D99: HL += 2 * A y sigue en loadWordFromHL.
   // @abstraccion Menu
   public void wordAtHLPlus2A() {
      text.wordAtHL();
   }

   // $5D9E: DE = palabra en (HL); HL += 2.
   // @abstraccion Menu
   public void loadWordFromHL() {
      text.loadWordFromHL();
   }

   // $5DA3: escribe una fila de glifo de 2 bytes (E, D) en la pantalla (HL).
   // Evidencia: 69182 corridas, 138304 escrituras.
   // @abstraccion MenuTexto
   public void writeGlyphRow() {
      pc(23971, 1, 7);
      int var1 = E();
      wMem(HL(), var1, 23971);
      pc(23972, 1, 6);
      HL(inc16(HL()));
      pc(23973, 1, 7);
      int var2 = D();
      wMem(HL(), var2, 23973);
      pc(23974, 1, 6);
      HL(dec16(HL()));
      pc(23975, 1, 10);
   }

   // $5DA8: MENU_PRINT_POS = DE (E = columna, D = fila).
   // @abstraccion MenuTexto
   public void setMenuPrintPosition() {
      text.setPosition();
   }

   // $5E1C: direccion de pantalla de la celda de texto del menu: x = C * 6, y = B * 8, por romPixelAddress.
   // @abstraccion MenuTexto
   public void menuCellPixelAddress() {
      pc(24092, 1, 4);
      A(C());
      pc(24093, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("add", var2, var1));
      pc(24094, 1, 4);
      C(A());
      pc(24095, 1, 4);
      int var3 = A();
      int var4 = A();
      A(alu("add", var4, var3));
      pc(24096, 1, 4);
      int var5 = C();
      int var6 = A();
      A(alu("add", var6, var5));
      pc(24097, 1, 4);
      C(A());
      pc(24098, 1, 4);
      A(B());
      pc(24099, 1, 4);
      int var7 = A();
      int var8 = A();
      A(alu("add", var8, var7));
      pc(24100, 1, 4);
      int var9 = A();
      int var10 = A();
      A(alu("add", var10, var9));
      pc(24101, 1, 4);
      int var11 = A();
      int var12 = A();
      A(alu("add", var12, var11));
      pc(24102, 1, 10);
      romPixelAddress();
   }

   // $5E29: HL = HL * 32.
   // @abstraccion Menu
   public void multiplyHLBy32() {
      pc(24105, 1, 11);
      int var1 = HL();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      multiplyHLBy16();
   }

   // $5E2A: HL = HL * 16.
   // @abstraccion Menu
   public void multiplyHLBy16() {
      pc(24106, 1, 11);
      int var1 = HL();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(24107, 1, 11);
      int var3 = HL();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(24108, 1, 11);
      int var5 = HL();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(24109, 1, 11);
      int var7 = HL();
      int var8 = HL();
      HL(alu("add16", var8, var7));
      pc(24110, 1, 10);
   }

   // $5E2F: espera un cuadro (HALT) y una demora segun la fila, borra el cursor de su posicion anterior ($5C21) y lo dibuja en la nueva (MENU_CURSOR_POS), las dos veces con xorMenuCursor.
   // INCIERTO: la demora y el antirrebote del final ($5E4F).
   // @abstraccion MenuTexto
   public void moveMenuCursor() {
      pc(24111, 1, 11);
      push(BC());
      pc(24112, 1, 4);
      halt(24112);
      pc(24113, 2, 20);
      BC(mem16(MENU_CURSOR_POS, 24113));
      pc(24117, 1, 7);
      A(221);
      pc(24119, 1, 4);
      int var1 = B();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(24120, 1, 7);
      int var3 = A();
      alu("cp", var3, 98);
      pc(24122, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         pc(24124, 1, 4);
         B(A());

         label35:
         while(true) {
            pc(24125, 1, 7);
            C(17);

            while(true) {
               pc(24127, 1, 4);
               int var4 = C();
               C(alu("dec", var4));
               pc(24128, 1, 7);
               if(!flag(64, true)) {
                  pc(24130, 1, 8);
                  B(B() - 1 & 255);
                  if(B() == 0) {
                     break label35;
                  }

                  tstates(5);
                  break;
               }

               tstates(5);
            }
         }
      }

      pc(24132, 2, 20);
      BC(mem16(MENU_CURSOR_SAVED, 24132));
      pc(24136, 1, 17);
      push(24139);
      int var5 = SP();
      xorMenuCursor();
      if(!returned(var5)) {
         pc(24139, 1, 17);
         push(24142);
         int var6 = SP();
         xorMenuCursorAtPosition();
         if(!returned(var6)) {
            pc(24142, 1, 7);
            B(mem(24143, 24142));
            pc(24144, 1, 10);
            AF(pop());
            pc(24145, 1, 13);
            int var7 = A();
            wMem(24143, var7, 24145);
            pc(24148, 1, 4);
            A(B());
            pc(24149, 1, 4);
            int var8 = A();
            int var9 = A();
            A(alu("and", var9, var8));
            pc(24150, 1, 5);
            if(flag(64, true)) {
               tstates(6);
            } else {
               pc(24151, 1, 7);
               B(6);
               pc(24153, 1, 10);
               waitFrames();
            }
         }
      }
   }

   // $5E5C: xorMenuCursor en MENU_CURSOR_POS.
   // @abstraccion MenuTexto
   public void xorMenuCursorAtPosition() {
      pc(24156, 2, 20);
      BC(mem16(MENU_CURSOR_POS, 24156));
      xorMenuCursor();
   }

   // $5E60: dibuja o borra el cursor del menu con XOR: copia la imagen de MENU_CURSOR_IMAGE (11 filas de 3 bytes) a GLYPH_BUFFER, la corre segun x mod 8 y la aplica en el pixel (C, B) con romPixelAddress.
   // Evidencia: 38191 corridas, 1.260.303 escrituras: es el mayor escritor de pantalla del menu.
   // @abstraccion MenuTexto
   public void xorMenuCursor() {
      pc(24160, 1, 11);
      push(HL());
      pc(24161, 1, 11);
      push(BC());
      pc(24162, 1, 4);
      A(C());
      pc(24163, 1, 10);
      HL(MENU_CURSOR_IMAGE);
      pc(24166, 1, 10);
      DE(GLYPH_BUFFER);
      pc(24169, 1, 10);
      BC(33);
      pc(24172, 2, 21);
      ldir(24172);
      pc(24174, 1, 7);
      int var1 = A();
      A(alu("and", var1, 7));
      pc(24176, 1, 4);
      int var2 = A();
      A(alu("inc", var2));
      pc(24177, 2, 8);
      int var3 = A();
      bit(3, var3);
      pc(24179, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         pc(24181, 1, 10);
         DE(56183);
         pc(24184, 1, 4);
         H(D());
         pc(24185, 1, 4);
         L(E());
         pc(24186, 1, 6);
         HL(dec16(HL()));
         pc(24187, 1, 10);
         BC(33);
         pc(24190, 2, 21);
         lddr(24190);
         pc(24192, 1, 4);
         int var4 = A();
         int var5 = A();
         A(alu("xor", var5, var4));
         pc(24193, 1, 7);
         int var6 = A();
         wMem(DE(), var6, 24193);
      }

      pc(24194, 2, 8);
      int var7 = A();
      bit(2, var7);
      pc(24196, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         pc(24198, 1, 4);
         C(A());
         pc(24199, 1, 17);
         push(24202);
         int var8 = SP();
         shiftGlyphBufferRight4();
         if(returned(var8)) {
            return;
         }

         pc(24202, 1, 4);
         A(C());
      }

      pc(24203, 1, 7);
      int var9 = A();
      A(alu("and", var9, 3));
      pc(24205, 1, 7);
      int var10 = A();
      alu("cp", var10, 1);
      pc(24207, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         label65: {
            pc(24209, 1, 7);
            int var11 = A();
            alu("cp", var11, 2);
            pc(24211, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               pc(24213, 1, 7);
               int var12 = A();
               alu("cp", var12, 0);
               pc(24215, 1, 7);
               if(!flag(64, true)) {
                  pc(24217, 1, 4);
                  int var13 = A();
                  int var14 = A();
                  A(alu("and", var14, var13));
                  pc(24218, 1, 10);
                  HL(56182);
                  pc(24221, 1, 7);
                  B(33);

                  while(true) {
                     pc(24223, 2, 15);
                     int var15 = mem(HL(), 24223);
                     int var16 = alu("rl", var15);
                     wMem(HL(), var16, 24223);
                     pc(24225, 1, 6);
                     HL(dec16(HL()));
                     pc(24226, 1, 8);
                     B(B() - 1 & 255);
                     if(B() == 0) {
                        pc(24228, 1, 12);
                        break label65;
                     }

                     tstates(5);
                  }
               }

               tstates(5);
               pc(24230, 1, 17);
               push(24233);
               int var25 = SP();
               shiftGlyphBufferRight();
               if(returned(var25)) {
                  return;
               }
            }

            pc(24233, 1, 17);
            push(24236);
            int var26 = SP();
            shiftGlyphBufferRight();
            if(returned(var26)) {
               return;
            }
         }
      }

      pc(24236, 1, 10);
      DE(GLYPH_BUFFER);
      pc(24239, 1, 10);
      BC(pop());
      pc(24240, 1, 7);
      A(11);

      while(true) {
         pc(24242, 1, 4);
         exAF(AF());
         pc(24243, 1, 11);
         push(BC());
         pc(24244, 1, 11);
         push(DE());
         pc(24245, 1, 7);
         A(175);
         pc(24247, 1, 4);
         int var17 = B();
         int var18 = A();
         A(alu("sub", var18, var17));
         pc(24248, 1, 17);
         push(24251);
         int var19 = SP();
         romPixelAddress();
         if(returned(var19)) {
            return;
         }

         pc(24251, 1, 10);
         DE(pop());
         pc(24252, 1, 7);
         B(3);

         while(true) {
            pc(24254, 1, 7);
            A(mem(DE(), 24254));
            pc(24255, 1, 7);
            int var20 = mem(HL(), 24255);
            int var21 = A();
            A(alu("xor", var21, var20));
            pc(24256, 1, 7);
            int var22 = A();
            wMem(HL(), var22, 24256);
            pc(24257, 1, 6);
            DE(inc16(DE()));
            pc(24258, 1, 6);
            HL(inc16(HL()));
            pc(24259, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(24261, 1, 10);
               BC(pop());
               pc(24262, 1, 4);
               int var23 = B();
               B(alu("dec", var23));
               pc(24263, 1, 4);
               exAF(AF());
               pc(24264, 1, 4);
               int var24 = A();
               A(alu("dec", var24));
               pc(24265, 1, 7);
               if(!flag(64, true)) {
                  pc(24267, 1, 10);
                  HL(pop());
                  pc(24268, 1, 10);
                  return;
               }

               tstates(5);
               break;
            }

            tstates(5);
         }
      }
   }

   // $5ECD: menu: lee el control del jugador 1 y, si no hay nada apretado, el del jugador 2 (por readControlsVector); el resultado mueve la seleccion del menu.
   // INCIERTO: no se leyo lo que hace con el resultado.
   // Evidencia: HL = las dos tablas y llamadas a $7FF4.
   // @abstraccion Control
   public void pollMenuControls() {
      pc(24269, 2, 14);
      IX(MENU_CURSOR_LIMITS);
      pc(24273, 1, 10);
      HL(P1_CONTROL_TABLE);
      pc(24276, 1, 17);
      push(24279);
      int var1 = SP();
      readControlsVector();
      if(!returned(var1)) {
         pc(24279, 1, 4);
         int var2 = A();
         int var3 = A();
         A(alu("and", var3, var2));
         pc(24280, 1, 7);
         if(flag(64, true)) {
            tstates(5);
         } else {
            pc(24282, 1, 10);
            HL(P2_CONTROL_TABLE);
            pc(24285, 1, 17);
            push(24288);
            int var4 = SP();
            readControlsVector();
            if(returned(var4)) {
               return;
            }
         }

         pc(24288, 1, 16);
         HL(mem16(MENU_CURSOR_POS, 24288));
         pc(24291, 1, 16);
         int var5 = HL();
         wMem16(MENU_CURSOR_SAVED, var5, 24291);
         pc(24294, 1, 4);
         B(A());
         pc(24295, 1, 13);
         A(mem(MENU_FIRE_CURRENT, 24295));
         pc(24298, 1, 13);
         int var6 = A();
         wMem(MENU_FIRE_PREVIOUS, var6, 24298);
         pc(24301, 1, 10);
         DE(0);
         pc(24304, 2, 8);
         int var7 = B();
         bit(4, var7);
         pc(24306, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(24308, 1, 4);
            int var8 = E();
            E(alu("inc", var8));
         }

         pc(24309, 2, 8);
         int var9 = B();
         bit(2, var9);
         pc(24311, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(24313, 2, 8);
            D(D() | 1);
            pc(24315, 1, 4);
            A(L());
            pc(24316, 2, 19);
            int var10 = mem(IX() + 2, 24316);
            int var11 = A();
            alu("cp", var11, var10);
            pc(24319, 1, 7);
            if(flag(1, false)) {
               tstates(5);
            } else {
               pc(24321, 1, 4);
               int var12 = L();
               L(alu("dec", var12));
               pc(24322, 1, 4);
               int var13 = L();
               L(alu("dec", var13));
            }
         }

         pc(24323, 2, 8);
         int var14 = B();
         bit(1, var14);
         pc(24325, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(24327, 1, 4);
            A(H());
            pc(24328, 2, 19);
            int var15 = mem(IX() + 3, 24328);
            int var16 = A();
            alu("cp", var16, var15);
            pc(24331, 1, 7);
            if(flag(1, false)) {
               tstates(5);
            } else {
               pc(24333, 1, 4);
               int var17 = H();
               H(alu("dec", var17));
               pc(24334, 1, 4);
               int var18 = H();
               H(alu("dec", var18));
            }
         }

         pc(24335, 2, 8);
         int var19 = B();
         bit(0, var19);
         pc(24337, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(24339, 1, 4);
            A(H());
            pc(24340, 2, 19);
            int var20 = mem(IX() + 1, 24340);
            int var21 = A();
            alu("cp", var21, var20);
            pc(24343, 1, 7);
            if(flag(1, true)) {
               tstates(5);
            } else {
               pc(24345, 1, 4);
               int var22 = H();
               H(alu("inc", var22));
               pc(24346, 1, 4);
               int var23 = H();
               H(alu("inc", var23));
            }
         }

         pc(24347, 2, 8);
         int var24 = B();
         bit(3, var24);
         pc(24349, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(24351, 2, 8);
            D(D() | 2);
            pc(24353, 1, 4);
            A(L());
            pc(24354, 2, 19);
            int var25 = mem(IX() + 0, 24354);
            int var26 = A();
            alu("cp", var26, var25);
            pc(24357, 1, 7);
            if(flag(1, true)) {
               tstates(5);
            } else {
               pc(24359, 1, 4);
               int var27 = L();
               L(alu("inc", var27));
               pc(24360, 1, 4);
               int var28 = L();
               L(alu("inc", var28));
            }
         }

         pc(24361, 1, 4);
         A(E());
         pc(24362, 2, 20);
         int var29 = DE();
         wMem16(MENU_FIRE_CURRENT, var29, 24362);
         storeMenuCursor();
      }
   }

   // $5F2E: MENU_CURSOR_POS = HL.
   // @abstraccion Menu
   public void storeMenuCursor() {
      pc(24366, 1, 16);
      int var1 = HL();
      wMem16(MENU_CURSOR_POS, var1, 24366);
      pc(24369, 1, 10);
   }

   // $5F32: MENU_CURSOR_POS = MENU_CURSOR_SAVED: deshace el movimiento que hizo pollMenuControls.
   // @abstraccion Menu
   public void restoreMenuCursor() {
      pc(24370, 1, 16);
      HL(mem16(MENU_CURSOR_SAVED, 24370));
      pc(24373, 1, 12);
      storeMenuCursor();
   }

   // $5F37: cursor en su posicion inicial ($6480).
   // @abstraccion Menu
   public void resetMenuCursor() {
      pc(24375, 1, 10);
      HL(25728);
      setMenuCursor();
   }

   // $5F3A: MENU_CURSOR_SAVED = MENU_CURSOR_POS = HL.
   // @abstraccion Menu
   public void setMenuCursor() {
      pc(24378, 1, 16);
      int var1 = HL();
      wMem16(MENU_CURSOR_SAVED, var1, 24378);
      pc(24381, 1, 12);
      storeMenuCursor();
   }

   // $5F4E: pinta D celdas de atributo con el color E desde la columna de texto C (pasada a bytes con menuColumnToByteColumn), fila B.
   // Evidencia: 2025 corridas, 20700 escrituras de atributo (la barra de seleccion del menu).
   // @abstraccion MenuTexto
   public void paintMenuAttributeRun() {
      pc(24398, 1, 4);
      A(C());
      pc(24399, 1, 17);
      push(24402);
      int var1 = SP();
      menuColumnToByteColumn();
      if(!returned(var1)) {
         pc(24402, 1, 4);
         C(A());
         pc(24403, 1, 7);
         H(0);
         pc(24405, 1, 4);
         L(B());
         pc(24406, 1, 7);
         B(88);
         pc(24408, 1, 17);
         push(24411);
         int var2 = SP();
         multiplyHLBy32();
         if(!returned(var2)) {
            pc(24411, 1, 11);
            int var3 = BC();
            int var4 = HL();
            HL(alu("add16", var4, var3));
            pc(24412, 1, 4);
            B(D());

            while(true) {
               pc(24413, 1, 7);
               int var5 = E();
               wMem(HL(), var5, 24413);
               pc(24414, 1, 6);
               HL(inc16(HL()));
               pc(24415, 1, 8);
               B(B() - 1 & 255);
               if(B() == 0) {
                  pc(24417, 1, 10);
                  return;
               }

               tstates(5);
            }
         }
      }
   }

   // $5F62: convierte MENU_CURSOR_POS (pixeles) en celda de texto: H = fila ((175 - Y) / 8), L = columna de 6 pixeles.
   // @abstraccion Menu
   public void cursorToCell() {
      pc(24418, 1, 16);
      HL(mem16(MENU_CURSOR_POS, 24418));
      cursorYToRow();
   }

   // $5F65: la misma cuenta desde H.
   // @abstraccion Menu
   public void cursorYToRow() {
      pc(24421, 1, 7);
      A(175);
      pc(24423, 1, 4);
      int var1 = H();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(24424, 1, 4);
      int var3 = A();
      A(alu("rrca", var3));
      pc(24425, 1, 4);
      int var4 = A();
      A(alu("rrca", var4));
      pc(24426, 1, 4);
      int var5 = A();
      A(alu("rrca", var5));
      pc(24427, 1, 7);
      int var6 = A();
      A(alu("and", var6, 31));
      pc(24429, 1, 4);
      H(A());
      pc(24430, 1, 4);
      A(L());
      pc(24431, 1, 7);
      L(0);
      pc(24433, 1, 7);
      int var7 = A();
      A(alu("add", var7, 2));

      while(true) {
         pc(24435, 1, 7);
         int var8 = A();
         A(alu("sub", var8, 6));
         pc(24437, 1, 5);
         if(flag(1, false)) {
            tstates(6);
            return;
         }

         pc(24438, 1, 4);
         int var9 = L();
         L(alu("inc", var9));
         pc(24439, 1, 12);
      }
   }

   // $5F79: Z = el disparo se acaba de apretar (MENU_FIRE_PREVIOUS en 0 y MENU_FIRE_CURRENT en 1).
   // Evidencia: 2560 corridas.
   // @abstraccion Menu
   public void testFireJustPressed() {
      menu.testFire();
   }

   // $5F84: entrada al menu (JP desde $5C14 al arrancar y al volver de un partido): cursor al inicio y runCurrentScreen.
   // Evidencia: 4 corridas (el arranque y las 3 vueltas del partido).
   // @abstraccion Menu
   public void menuStart() {
      menu.start();
   }

   // $5F89: un paso del cursor: pollMenuControls, moveMenuCursor, cursorToCell; D = fila actual, E = fila anterior (se guardan en $5C3F/$5C40), A = 0.
   // Evidencia: 19026 corridas, una por cuadro de menu.
   // @abstraccion Menu
   public void pollMenuCursor() {
      menu.pollCursor();
   }

   // $5FF9: limites del cursor para toda la pantalla del menu principal.
   // @abstraccion Menu
   public void setTabBarCursorLimits() {
      menu.setTabLimits();
   }

   // $5FFF: MENU_CURSOR_LIMITS = HL (maximos) y DE (minimos); los usa pollMenuControls.
   // @abstraccion Menu
   public void setCursorLimits() {
      pc(24575, 1, 16);
      int var1 = HL();
      wMem16(MENU_CURSOR_LIMITS, var1, 24575);
      pc(24578, 2, 20);
      int var2 = DE();
      wMem16(MENU_CURSOR_LIMITS + 2, var2, 24578);
      pc(24582, 1, 10);
   }

   // $6115: cambia el byte (HL) de una opcion: con el disparo recien apretado o izquierda / derecha ($5C81: 1 baja, 2 sube) lo mueve de a 1 entre E (minimo) y D (maximo, sin incluir).
   // @abstraccion Opciones
   public void adjustValueWithControls() {
      boolean entry = false;
      pc(24853, 1, 17);
      push(24856);
      int var1 = SP();
      testFireJustPressed();
      if(!returned(var1)) {
         pc(24856, 1, 4);
         int var2 = A();
         A(alu("rrca", var2));
         pc(24857, 1, 5);
         if(flag(1, true)) {
            tstates(6);
         } else {
            pc(24858, 1, 13);
            A(mem(23681, 24858));
            pc(24861, 1, 7);
            int var3 = A();
            alu("cp", var3, 3);
            pc(24863, 1, 5);
            if(flag(64, false)) {
               tstates(6);
            } else {
               pc(24864, 1, 7);
               int var4 = A();
               alu("cp", var4, 1);
               pc(24866, 1, 7);
               A(mem(HL(), 24866));
               pc(24867, 1, 5);
               if(flag(1, false)) {
                  tstates(6);
               } else {
                  pc(24868, 1, 7);
                  if(flag(64, true)) {
                     tstates(5);
                     entry = true;
                  }

                  while(true) {
                     int var6;
                     label41: {
                        if(entry) {
                           entry = false;
                        } else {
                           pc(24870, 1, 7);
                           int var5 = A();
                           A(alu("sub", var5, 1));
                           pc(24872, 1, 7);
                           if(flag(1, true)) {
                              tstates(5);
                              break label41;
                           }
                        }

                        pc(24874, 1, 7);
                        var6 = A();
                        A(alu("add", var6, 1));
                     }

                     while(true) {
                        pc(24876, 1, 4);
                        int var7 = E();
                        int var8 = A();
                        alu("cp", var8, var7);
                        pc(24877, 1, 7);
                        if(!flag(1, false)) {
                           pc(24879, 1, 4);
                           int var9 = D();
                           int var10 = A();
                           alu("cp", var10, var9);
                           pc(24880, 1, 7);
                           if(!flag(1, true)) {
                              pc(24882, 1, 7);
                              int var11 = A();
                              wMem(HL(), var11, 24882);
                              pc(24883, 1, 10);
                              return;
                           }

                           tstates(5);
                           break;
                        }

                        tstates(5);
                        pc(24874, 1, 7);
                        var6 = A();
                        A(alu("add", var6, 1));
                     }
                  }
               }
            }
         }
      }
   }

   // $6140: columna de impresion = la columna del valor de la pagina actual (tabla en linea por MENU_PAGE).
   // @abstraccion Menu
   public void setValuePrintPosition() {
      pc(24896, 1, 11);
      push(HL());
      pc(24897, 1, 11);
      push(AF());
      pc(24898, 1, 13);
      A(mem(MENU_PAGE, 24898));
      pc(24901, 1, 17);
      push(24904);
      int var1 = SP();
      inlineTableByte();
      returned(var1);
      pc(24906, 1, 13);
      int var2 = A();
      wMem(MENU_PRINT_POS, var2, 24906);
      pc(24909, 1, 10);
      AF(pop());
      pc(24910, 1, 10);
      HL(pop());
      pc(24911, 1, 10);
      pc(23587, 2, 23);
      int var3 = IY() + 84;
      int var4 = mem(var3, 23587) | 1;
      wMem(var3, var4, 23587);
      pc(23591, 1, 10);
   }

   // $616E: dibuja el valor del renglon $5C1F de la pagina MENU_PAGE: opciones con su descriptor (loadOptionDescriptor), colores, o el dato del renglon de GAME / DISPLAYS (equipo elegido, semana).
   // Evidencia: 231 corridas.
   // @abstraccion Opciones
   public void drawMenuItemValue() {
      pc(24942, 1, 4);
      exx();
      pc(24943, 1, 17);
      push(24946);
      int var1 = SP();
      setValuePrintPosition();
      if(!returned(var1)) {
         pc(24946, 1, 10);
         HL(26125);
         pc(24949, 1, 11);
         push(HL());
         pc(24950, 2, 19);
         B(mem(IY() + -27, 24950));
         pc(24953, 1, 13);
         A(mem(MENU_PAGE, 24953));
         pc(24956, 1, 4);
         int var2 = A();
         int var3 = A();
         A(alu("and", var3, var2));
         pc(24957, 1, 7);
         if(flag(64, false)) {
            tstates(5);
            pc(25077, 1, 4);
            A(B());
            pc(25078, 1, 7);
            int var45 = A();
            alu("cp", var45, 15);
            pc(25080, 1, 5);
            if(flag(64, false)) {
               tstates(6);
               int var57 = pop();
               if(var57 == 26125) {
                  swapRegistersAndReturn();
               } else {
                  jump(var57);
                  if(unwinding()) {
                     ;
                  }

               }
            } else {
               pc(25081, 1, 17);
               push(25084);
               int var46 = SP();
               loadOptionDescriptor();
               if(!returned(var46)) {
                  pc(25084, 1, 7);
                  int var47 = A();
                  alu("cp", var47, 66);
                  pc(25086, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     pc(25101, 1, 13);
                     A(mem(32076, 25101));
                     pc(25104, 1, 17);
                     push(25107);
                     int var55 = SP();
                     durationIndexToDoubleMinutes();
                     if(!returned(var55)) {
                        pc(25107, 1, 12);
                        printOptionNumber();
                        if(peek() == 26125) {
                           int var56 = pop();
                           if(var56 == 26125) {
                              swapRegistersAndReturn();
                              return;
                           }

                           jump(var56);
                           if(unwinding()) {
                              return;
                           }
                        }

                     }
                  } else {
                     pc(25088, 1, 7);
                     if(flag(1, false)) {
                        tstates(5);
                        printToggleValue();
                        if(peek() == 26125) {
                           int var54 = pop();
                           if(var54 == 26125) {
                              swapRegistersAndReturn();
                              return;
                           }

                           jump(var54);
                           if(unwinding()) {
                              return;
                           }
                        }

                     } else {
                        pc(25090, 1, 7);
                        int var48 = A();
                        alu("cp", var48, 113);
                        pc(25092, 1, 7);
                        if(flag(64, true)) {
                           tstates(5);
                           printOptionByte();
                           if(peek() == 26125) {
                              int var53 = pop();
                              if(var53 == 26125) {
                                 swapRegistersAndReturn();
                                 return;
                              }

                              jump(var53);
                              if(unwinding()) {
                                 return;
                              }
                           }

                        } else {
                           pc(25094, 1, 13);
                           A(mem(32075, 25094));
                           pc(25097, 1, 4);
                           int var49 = A();
                           int var50 = A();
                           A(alu("add", var50, var49));
                           pc(25098, 1, 4);
                           int var51 = A();
                           A(alu("dec", var51));
                           pc(25099, 1, 12);
                           printOptionNumber();
                           if(peek() == 26125) {
                              int var52 = pop();
                              if(var52 == 26125) {
                                 swapRegistersAndReturn();
                                 return;
                              }

                              jump(var52);
                              if(unwinding()) {
                                 return;
                              }
                           }

                        }
                     }
                  }
               }
            }
         } else {
            pc(24959, 1, 7);
            int var4 = A();
            alu("cp", var4, 1);
            pc(24961, 1, 7);
            if(flag(64, false)) {
               tstates(5);
               pc(25032, 1, 16);
               HL(mem16(32080, 25032));
               pc(25035, 1, 4);
               A(L());
               pc(25036, 1, 4);
               int var33 = A();
               int var34 = A();
               A(alu("add", var34, var33));
               pc(25037, 1, 4);
               int var35 = A();
               int var36 = A();
               A(alu("add", var36, var35));
               pc(25038, 1, 4);
               int var37 = A();
               int var38 = A();
               A(alu("add", var38, var37));
               pc(25039, 1, 4);
               int var39 = H();
               int var40 = A();
               A(alu("add", var40, var39));
               pc(25040, 1, 13);
               int var41 = A();
               wMem(MENU_ATTR, var41, 25040);
               pc(25043, 1, 17);
               push(25046);
               int var42 = SP();
               clearInverseVideo();
               if(!returned(var42)) {
                  pc(25046, 1, 17);
                  push(25049);
                  int var43 = SP();
                  printInlineTextAt();
                  if(!unwinding()) {
                     returned(var43);
                     pc(25061, 1, 10);
                     setNormalMenuAttribute();
                     if(peek() == 26125) {
                        int var44 = pop();
                        if(var44 == 26125) {
                           swapRegistersAndReturn();
                           return;
                        }

                        jump(var44);
                        if(unwinding()) {
                           return;
                        }
                     }

                  }
               }
            } else {
               pc(24963, 1, 7);
               int var5 = A();
               alu("cp", var5, 2);
               pc(24965, 1, 7);
               if(flag(64, true)) {
                  tstates(5);
                  pc(24995, 1, 4);
                  A(B());
                  pc(24996, 1, 7);
                  int var22 = A();
                  alu("cp", var22, 3);
                  pc(24998, 1, 7);
                  if(!flag(64, false)) {
                     pc(25000, 1, 10);
                     HL(32090);
                     pc(25003, 1, 7);
                     int var23 = A();
                     alu("cp", var23, 7);
                     pc(25005, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                     } else {
                        pc(25007, 1, 7);
                        int var24 = A();
                        alu("cp", var24, 8);
                        pc(25009, 1, 7);
                        if(!flag(64, false)) {
                           pc(25011, 1, 7);
                           int var25 = A();
                           alu("cp", var25, 9);
                           pc(25013, 1, 5);
                           if(flag(64, true)) {
                              tstates(6);
                              return;
                           }

                           pc(25014, 1, 10);
                           printCurrentWeek();
                           if(peek() == 26125) {
                              int var26 = pop();
                              if(var26 == 26125) {
                                 swapRegistersAndReturn();
                                 return;
                              }

                              jump(var26);
                              if(unwinding()) {
                                 return;
                              }
                           }

                           return;
                        }

                        tstates(5);
                     }

                     pc(25017, 2, 19);
                     wMem(IY() + -27, 7, 25017);
                     pc(25021, 1, 17);
                     push(25024);
                     int var27 = SP();
                     printToggleValue();
                     if(returned(var27)) {
                        return;
                     }

                     pc(25024, 2, 23);
                     int var28 = IY() + -27;
                     int var29 = mem(var28, 25024);
                     int var30 = alu("inc", var29);
                     wMem(var28, var30, 25024);
                     pc(25027, 1, 7);
                     A(mem(HL(), 25027));
                     pc(25028, 1, 4);
                     int var31 = A();
                     A(alu("cpl", var31));
                     pc(25029, 1, 10);
                     printToggleChar();
                     if(peek() == 26125) {
                        int var32 = pop();
                        if(var32 == 26125) {
                           swapRegistersAndReturn();
                           return;
                        }

                        jump(var32);
                        if(unwinding()) {
                           return;
                        }
                     }

                     return;
                  }

                  tstates(5);
               } else {
                  pc(24967, 1, 4);
                  A(B());
                  pc(24968, 1, 7);
                  int var6 = A();
                  alu("cp", var6, 9);
                  pc(24970, 1, 7);
                  if(!flag(64, false)) {
                     pc(24972, 1, 7);
                     int var7 = A();
                     alu("cp", var7, 1);
                     pc(24974, 1, 7);
                     if(flag(64, true)) {
                        tstates(5);
                        pc(24982, 1, 7);
                        int var14 = A();
                        alu("cp", var14, 8);
                        pc(24984, 1, 7);
                        if(flag(64, false)) {
                           tstates(5);
                        } else {
                           pc(24986, 1, 7);
                           int var15 = A();
                           alu("cp", var15, 10);
                           pc(24988, 1, 5);
                           if(flag(64, true)) {
                              tstates(6);
                              int var18 = pop();
                              if(var18 == 26125) {
                                 swapRegistersAndReturn();
                                 return;
                              }

                              jump(var18);
                              if(unwinding()) {
                                 ;
                              }

                              return;
                           }
                        }

                        pc(24989, 1, 17);
                        push(24992);
                        int var16 = SP();
                        testSeasonStarted();
                        if(returned(var16)) {
                           return;
                        }

                        pc(24992, 1, 5);
                        if(flag(1, false)) {
                           tstates(6);
                           int var17 = pop();
                           if(var17 == 26125) {
                              swapRegistersAndReturn();
                              return;
                           }

                           jump(var17);
                           if(unwinding()) {
                              ;
                           }

                           return;
                        }

                        pc(24993, 1, 12);
                     } else {
                        pc(24976, 1, 17);
                        push(24979);
                        int var8 = SP();
                        testMatchArranged();
                        if(returned(var8)) {
                           return;
                        }

                        pc(24979, 1, 5);
                        if(flag(64, true)) {
                           tstates(6);
                           int var13 = pop();
                           if(var13 == 26125) {
                              swapRegistersAndReturn();
                              return;
                           }

                           jump(var13);
                           if(unwinding()) {
                              ;
                           }

                           return;
                        }

                        pc(24980, 1, 12);
                     }

                     pc(24914, 2, 19);
                     B(mem(IY() + -27, 24914));
                     pc(24917, 1, 7);
                     C(14);
                     pc(24919, 1, 17);
                     menuCellPixelAddress();
                     pc(24922, 1, 7);
                     E(85);
                     pc(24924, 1, 10);
                     BC(2057);

                     while(true) {
                        pc(24927, 1, 11);
                        push(BC());
                        pc(24928, 1, 11);
                        push(HL());
                        pc(24929, 1, 4);
                        B(C());

                        while(true) {
                           pc(24930, 1, 7);
                           A(mem(HL(), 24930));
                           pc(24931, 1, 4);
                           int var9 = E();
                           int var10 = A();
                           A(alu("and", var10, var9));
                           pc(24932, 1, 7);
                           int var11 = A();
                           wMem(HL(), var11, 24932);
                           pc(24933, 1, 6);
                           HL(inc16(HL()));
                           pc(24934, 1, 8);
                           B(B() - 1 & 255);
                           if(B() == 0) {
                              pc(24936, 1, 10);
                              HL(pop());
                              pc(24937, 1, 10);
                              BC(pop());
                              pc(24938, 1, 4);
                              int var12 = H();
                              H(alu("inc", var12));
                              pc(24939, 1, 8);
                              B(B() - 1 & 255);
                              if(B() == 0) {
                                 pc(24941, 1, 10);
                                 return;
                              }

                              tstates(5);
                              break;
                           }

                           tstates(5);
                        }
                     }
                  }

                  tstates(5);
               }

               pc(25064, 1, 7);
               B(10);

               while(true) {
                  pc(25066, 1, 17);
                  push(25069);
                  int var19 = SP();
                  printMenuBackspace();
                  if(returned(var19)) {
                     return;
                  }

                  pc(25069, 1, 8);
                  B(B() - 1 & 255);
                  if(B() == 0) {
                     pc(25071, 1, 17);
                     push(25074);
                     int var20 = SP();
                     locateTeamListEntry();
                     if(returned(var20)) {
                        return;
                     }

                     pc(25074, 1, 10);
                     printPackedName();
                     if(peek() == 26125) {
                        int var21 = pop();
                        if(var21 == 26125) {
                           swapRegistersAndReturn();
                           return;
                        }

                        jump(var21);
                        if(unwinding()) {
                           return;
                        }
                     }

                     return;
                  }

                  tstates(5);
               }
            }
         }
      }
   }

   // $6215: duracion elegida -> el doble de los minutos por tiempo: menos de 10 = A * 2; desde 10 = (A - 8) * 10.
   // prepareMatch lo divide por 2 para OPTION_HALF_LENGTH: 1 a 9, 10, 15, 20... minutos.
   // @abstraccion Opciones
   public void durationIndexToDoubleMinutes() {
      pc(25109, 1, 7);
      int var1 = A();
      alu("cp", var1, 10);
      pc(25111, 1, 7);
      if(!flag(1, true)) {
         pc(25113, 1, 4);
         int var2 = A();
         int var3 = A();
         A(alu("add", var3, var2));
         pc(25114, 1, 10);
      } else {
         tstates(5);
         pc(25115, 1, 7);
         int var4 = A();
         A(alu("sub", var4, 8));
         pc(25117, 1, 4);
         B(A());
         pc(25118, 1, 4);
         int var5 = A();
         int var6 = A();
         A(alu("xor", var6, var5));

         while(true) {
            pc(25119, 1, 7);
            int var7 = A();
            A(alu("add", var7, 10));
            pc(25121, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(25123, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $6224: NZ = hay un partido para jugar: un amistoso arreglado (testFriendlyArranged) o una competencia en curso (COMPETITION_TYPE).
   // @abstraccion Competencia
   public void testMatchArranged() {
      pc(25124, 1, 17);
      push(25127);
      int var1 = SP();
      testFriendlyArranged();
      if(!returned(var1)) {
         pc(25127, 1, 5);
         if(flag(64, true)) {
            tstates(6);
         } else {
            loadCompetitionType();
         }
      }
   }

   // $6228: A = COMPETITION_TYPE; Z = no hay competencia.
   // @abstraccion Competencia
   public void loadCompetitionType() {
      pc(25128, 1, 13);
      A(mem(COMPETITION_TYPE, 25128));
      pc(25131, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(25132, 1, 10);
   }

   // $622D: imprime el valor de una opcion si / no: el caracter 0x5C menos el byte (0 o 0xFF).
   // @abstraccion Opciones
   public void printToggleValue() {
      pc(25133, 1, 7);
      A(mem(HL(), 25133));
      printToggleChar();
   }

   // $622E: cuerpo de printToggleValue con el byte en A.
   // @abstraccion Opciones
   public void printToggleChar() {
      pc(25134, 2, 8);
      int var1 = A();
      A(alu("neg", var1));
      pc(25136, 1, 7);
      int var2 = A();
      A(alu("add", var2, 92));
      pc(25138, 1, 11);
      push(AF());
      pc(25139, 1, 17);
      push(25142);
      int var3 = SP();
      setValuePrintPosition();
      if(!returned(var3)) {
         pc(25142, 1, 17);
         push(25145);
         int var4 = SP();
         printMenuSpace();
         if(!returned(var4)) {
            pc(25145, 1, 10);
            AF(pop());
            pc(25146, 1, 10);
            printMenuChar();
         }
      }
   }

   // $623D: imprime $7D5B (la semana que se muestra).
   // INCIERTO: no corrio en r4, leido solo del codigo.
   // @abstraccion Competencia
   public void printCurrentWeek() {
      pc(25149, 1, 13);
      A(mem(32091, 25149));
      pc(25152, 1, 12);
      printOptionNumber();
   }

   // $6242: imprime el byte (HL) en dos caracteres.
   // @abstraccion Opciones
   public void printOptionByte() {
      pc(25154, 1, 7);
      A(mem(HL(), 25154));
      printOptionNumber();
   }

   // $6243: JP printTwoDigits.
   // @abstraccion Opciones
   public void printOptionNumber() {
      pc(25155, 1, 10);
      printTwoDigits();
   }

   // $6246: A = descriptor de la opcion A (tabla $6274, un byte: nibble alto tipo, nibble bajo indice) y HL = su byte en OPTION_VALUES.
   // Evidencia: 134 corridas.
   // @abstraccion Opciones
   public void loadOptionDescriptor() {
      pc(25158, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
      pc(25159, 1, 17);
      push(25162);
      int var2 = SP();
      inlineTableByte();
      returned(var2);
      pc(25164, 1, 11);
      push(AF());
      pc(25165, 1, 7);
      int var3 = A();
      A(alu("and", var3, 15));
      pc(25167, 1, 17);
      push(25170);
      int var4 = SP();
      inlineTableByte();
      returned(var4);
      pc(25172, 1, 10);
      AF(pop());
      pc(25173, 1, 10);
   }

   // $6256: menu: HL = registro de TEAM_LIST del equipo SELECTED_TEAM (16 bytes por equipo; el 15 que carga en BC no se usa); sigue en teamRecordByte.
   // @abstraccion Plantel
   public void locateTeamListEntry() {
      pc(25174, 1, 13);
      A(mem(SELECTED_TEAM, 25174));
      locateTeamRecord();
   }

   // $6259: HL = TEAM_LIST + 16 * A.
   // @abstraccion Equipos
   public void locateTeamRecord() {
      pc(25177, 1, 10);
      HL(TEAM_LIST);
      pc(25180, 1, 10);
      BC(15);
      pc(25183, 1, 10);
      teamRecordByte();
   }

   // $6265: HL += 0xD0 * SELECTED_TEAM: lleva un puntero del bloque del equipo 0 al equipo elegido.
   // @abstraccion Equipos
   public void addSquadOffset() {
      pc(25189, 1, 13);
      A(mem(SELECTED_TEAM, 25189));
      pc(25192, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(25193, 1, 5);
      if(flag(64, false)) {
         tstates(6);
      } else {
         pc(25194, 1, 11);
         push(DE());
         pc(25195, 1, 10);
         DE(208);

         while(true) {
            pc(25198, 1, 11);
            int var3 = DE();
            int var4 = HL();
            HL(alu("add16", var4, var3));
            pc(25199, 1, 4);
            int var5 = A();
            A(alu("dec", var5));
            pc(25200, 1, 7);
            if(!flag(64, true)) {
               pc(25202, 1, 10);
               DE(pop());
               pc(25203, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $62A3: rutina de los 14 renglones de OPTIONS: segun el descriptor invierte un si / no o ajusta un numero entre sus limites mientras se mantenga apretado (adjustValueWhileHeld).
   // Evidencia: 10 corridas.
   // @abstraccion Opciones
   public void changeOption() {
      menu.changeOption();
   }

   // $62E7: repite adjustValueWithControls, redibuja el valor y espera 12 cuadros hasta que se suelten los controles.
   // Evidencia: 50 corridas.
   // @abstraccion Opciones
   public void adjustValueWhileHeld() {
      menu.adjustValue();
   }

   // $633F: desempaqueta B letras de (HL) a TEXT_BUFFER y agrega dos espacios; DE = TEXT_BUFFER.
   // @abstraccion MenuTexto
   public void unpackTextToBuffer() {
      text.unpackToBuffer();
   }

   // $634D: B = C y unpackText.
   // @abstraccion MenuTexto
   public void unpackTextOfLengthC() {
      text.unpackLengthC();
   }

   // $638F: empaqueta B letras de TEXT_BUFFER en (DE): la inversa de unpackText.
   // Evidencia: 1 corrida (el nombre que se edito en r4).
   // @abstraccion MenuTexto
   public void packTextFromBuffer() {
      text.pack();
   }

   // $63B9: imprime 12 letras empaquetadas desde (HL).
   // @abstraccion MenuTexto
   public void printPackedName() {
      text.printPackedName();
   }

   // $63BC: imprime C letras empaquetadas desde (HL).
   // @abstraccion MenuTexto
   public void printPackedText() {
      text.printPackedText();
   }

   // $63C9: como printPackedText pero sin los espacios del final.
   // @abstraccion MenuTexto
   public void printPackedTextTrimmed() {
      text.printPackedTextTrimmed();
   }

   // $63DC: (HL) = posicion (2 bytes) y despues texto empaquetado hasta "!": lo imprime con mayuscula inicial (pone en minuscula cada letra que sigue a otra letra).
   // Evidencia: 21 corridas.
   // @abstraccion MenuTexto
   public void printPackedLabelAt() {
      text.printPackedLabelAt();
   }

   // $63E2: lo mismo sin la posicion.
   // Evidencia: 198 corridas (los rotulos de los renglones).
   // @abstraccion MenuTexto
   public void printPackedLabel() {
      text.printPackedLabel();
   }

   // $640A: pantalla SHOW PLAYERS: borra, lista los 16 nombres del plantel de SELECTED_TEAM, el nombre del equipo y "Played by:" con quien lo maneja.
   // Evidencia: 2 corridas.
   // @abstraccion Equipos
   public void showPlayersScreen() {
      squad.showPlayers();
   }

   // $6431: HL = PLAYED_BY_NAMES + 8 * A: el nombre (12 letras empaquetadas) de quien maneja el equipo A; "COMPUTER" = la computadora.
   // @abstraccion Equipos
   public void locatePlayedByName() {
      pc(25649, 1, 10);
      HL(PLAYED_BY_NAMES);
      addEightTimesA();
   }

   // $6434: HL += 8 * A y lee el byte.
   // @abstraccion Equipos
   public void addEightTimesA() {
      pc(25652, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("add", var2, var1));
      pc(25653, 1, 4);
      int var3 = A();
      int var4 = A();
      A(alu("add", var4, var3));
      pc(25654, 1, 4);
      int var5 = A();
      int var6 = A();
      A(alu("add", var6, var5));
      pc(25655, 1, 10);
      byteAtHLPlusA();
   }

   // $643A: imprime "Played by:" ($5BF2).
   // @abstraccion Equipos
   public void printPlayedByLabel() {
      pc(25658, 1, 10);
      HL(23538);
      pc(25661, 1, 10);
      printTextAt();
   }

   // $6440: renglon de la lista de equipos: imprime el nombre y avanza HL al equipo siguiente.
   // @abstraccion Equipos
   public void printTeamNameAndStep() {
      pc(25664, 1, 17);
      push(25667);
      int var1 = SP();
      printPackedText();
      if(!returned(var1)) {
         pc(25667, 1, 10);
         DE(6);
         pc(25670, 1, 11);
         int var2 = DE();
         int var3 = HL();
         HL(alu("add16", var3, var2));
         pc(25671, 1, 10);
      }
   }

   // $6448: columna con los 8 nombres de TEAM_LIST.
   // @abstraccion Equipos
   public void drawTeamNamesColumn() {
      pc(25672, 1, 10);
      DE(1280);
      pc(25675, 1, 10);
      HL(TEAM_LIST);
      pc(25678, 2, 14);
      IX(25664);
      pc(25682, 1, 10);
      BC(2063);
      pc(25685, 1, 12);
      drawListColumn();
   }

   // $6459: drawListColumn con printPackedText como rutina de renglon.
   // @abstraccion Menu
   public void drawPackedColumn() {
      pc(25689, 2, 14);
      IX(25532);
      drawListColumn();
   }

   // $645D: columna de B renglones desde la posicion DE: en cada uno llama a la rutina IX y baja una fila.
   // La llamada es CALL $03F4: en la ROM esa direccion es el JP (IX) final de BEEPER, usado como "CALL (IX)". El informe de octubre lo tomo por un tono; no suena nada.
   // @abstraccion Menu
   public void drawListColumn() {
      pc(25693, 1, 17);
      push(25696);
      int var1 = SP();
      setMenuPrintPosition();
      if(!returned(var1)) {
         while(true) {
            pc(25696, 1, 11);
            push(BC());
            pc(25697, 1, 7);
            B(0);
            pc(25699, 1, 17);
            push(25702);
            int var2 = SP();
            pc(1012, 2, 8);
            int var3 = IX();
            if(var3 == 25532) {
               printPackedText();
            } else if(var3 == 25664) {
               printTeamNameAndStep();
            } else if(var3 == 26457) {
               drawSkillBarAndStep();
            } else if(var3 == 26498) {
               printSquadNumber();
            } else if(var3 == 26509) {
               printSquadNumberOrBlank();
            } else if(var3 == 28515) {
               printLineupName();
            } else {
               jump(var3);
               if(unwinding()) {
                  return;
               }
            }

            if(returned(var2)) {
               return;
            }

            pc(25702, 1, 10);
            BC(pop());
            pc(25703, 1, 13);
            A(mem(MENU_PRINT_POS, 25703));
            pc(25706, 1, 4);
            int var4 = C();
            int var5 = A();
            A(alu("sub", var5, var4));
            pc(25707, 1, 13);
            int var6 = A();
            wMem(MENU_PRINT_POS, var6, 25707);
            pc(25710, 2, 23);
            int var7 = IY() + -27;
            int var8 = mem(var7, 25710);
            int var9 = alu("inc", var8);
            wMem(var7, var9, 25710);
            pc(25713, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(25715, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $6474: borra y dibuja la columna de equipos y, al lado, la de quien maneja cada uno (PLAYED_BY_NAMES).
   // Evidencia: 2 corridas (ARRANGE FRIENDLY).
   // @abstraccion Equipos
   public void showTeamsAndManagersScreen() {
      pc(25716, 1, 17);
      push(25719);
      int var1 = SP();
      clearMenuScreen();
      if(!returned(var1)) {
         pc(25719, 1, 17);
         push(25722);
         int var2 = SP();
         drawTeamNamesColumn();
         if(!returned(var2)) {
            pc(25722, 1, 10);
            DE(1297);
            pc(25725, 1, 10);
            HL(PLAYED_BY_NAMES);
            pc(25728, 1, 7);
            C(12);
            pc(25730, 1, 10);
            pc(25687, 1, 7);
            B(8);
            drawPackedColumn();
         }
      }
   }

   // $64AE: HL = el partido a jugar: FRIENDLY_FIXTURE si hay amistoso, si no CURRENT_FIXTURE (la lista de partidos de la competencia).
   // Un partido es un byte con los dos equipos (nibble alto y nibble bajo); en la lista le siguen los dos goles.
   // @abstraccion Competencia
   public void currentFixturePointer() {
      pc(25774, 1, 16);
      HL(mem16(CURRENT_FIXTURE, 25774));
      pc(25777, 1, 17);
      push(25780);
      int var1 = SP();
      testFriendlyArranged();
      if(!returned(var1)) {
         pc(25780, 1, 5);
         if(flag(64, false)) {
            tstates(6);
         } else {
            pc(25781, 1, 10);
            HL(FRIENDLY_FIXTURE);
            pc(25784, 1, 10);
         }
      }
   }

   // $64B9: si el byte del partido no es 0 lo escribe en la fila 23.
   // @abstraccion Competencia
   public void drawFixtureIfSet() {
      pc(25785, 1, 7);
      A(mem(HL(), 25785));
      pc(25786, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(25787, 1, 10);
      DE(5890);
      pc(25790, 2, 19);
      wMem(IY() + -12, 0, 25790);
      pc(25794, 1, 10);
      if(flag(64, true)) {
         tstates(7);
         push(25797);
         int var3 = SP();
         drawFixtureLine();
         if(unwinding()) {
            return;
         }

         if(returned(var3)) {
            return;
         }
      }

      pc(25797, 1, 10);
   }

   // $650F: HL += 16 * A y lee el byte.
   // @abstraccion Equipos
   public void teamRecordByte() {
      pc(25871, 1, 17);
      push(25874);
      int var1 = SP();
      multiplyBy16();
      if(!returned(var1)) {
         pc(25874, 1, 10);
         byteAtHLPlusA();
      }
   }

   // $6515: A = A >> 4.
   // @abstraccion Menu
   public void highNibble() {
      pc(25877, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(25878, 1, 4);
      int var2 = A();
      A(alu("rlca", var2));
      pc(25879, 1, 4);
      int var3 = A();
      A(alu("rlca", var3));
      pc(25880, 1, 4);
      int var4 = A();
      A(alu("rlca", var4));
      pc(25881, 1, 7);
      int var5 = A();
      A(alu("and", var5, 15));
      pc(25883, 1, 10);
   }

   // $6579: avanza por la lista de partidos salteando los que no son de los equipos pedidos.
   // INCIERTO: no corrio en r4, leido solo del codigo. solo se leyo por arriba.
   // @abstraccion Competencia
   public void nextFixtureOfSelectedTeams() {
      while(true) {
         pc(25977, 1, 4);
         int var1 = A();
         A(alu("inc", var1));
         pc(25978, 1, 7);
         int var2 = A();
         alu("cp", var2, 17);
         pc(25980, 1, 5);
         if(flag(64, false)) {
            tstates(6);
            return;
         }

         pc(25981, 1, 11);
         push(AF());
         pc(25982, 1, 11);
         push(BC());
         pc(25983, 1, 4);
         C(A());
         pc(25984, 1, 7);
         B(12);

         while(true) {
            pc(25986, 1, 4);
            int var3 = C();
            int var4 = A();
            A(alu("add", var4, var3));
            pc(25987, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(25989, 1, 10);
               BC(pop());
               pc(25990, 1, 17);
               push(25993);
               int var5 = SP();
               inlineTableByte();
               returned(var5);
               pc(25995, 1, 10);
               AF(pop());
               pc(25996, 1, 4);
               C(A());
               pc(25997, 1, 13);
               A(mem(32094, 25997));
               pc(26000, 1, 7);
               int var6 = mem(HL(), 26000);
               int var7 = A();
               A(alu("and", var7, var6));
               pc(26001, 1, 4);
               A(C());
               pc(26002, 1, 7);
               if(!flag(64, false)) {
                  pc(26004, 1, 10);
                  return;
               }

               tstates(5);
               break;
            }

            tstates(5);
         }
      }
   }

   // $6595: busca el partido numero A.
   // INCIERTO: no corrio en r4, leido solo del codigo. idem.
   // @abstraccion Competencia
   public void fixtureOfWeek() {
      pc(26005, 1, 4);
      B(A());
      pc(26006, 1, 7);
      A(255);

      while(true) {
         pc(26008, 1, 17);
         push(26011);
         int var1 = SP();
         nextFixtureOfSelectedTeams();
         if(returned(var1)) {
            return;
         }

         pc(26011, 1, 5);
         if(flag(64, false)) {
            tstates(6);
            return;
         }

         pc(26012, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(26014, 1, 4);
            int var2 = A();
            alu("scf", var2);
            pc(26015, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $65D3: escribe "EQUIPO vs EQUIPO" del partido (HL) en la posicion DE.
   // @abstraccion Competencia
   public void drawFixtureLine() {
      pc(26067, 1, 7);
      A(mem(HL(), 26067));
      drawFixtureLineAtPosition();
      if(!unwinding()) {
         ;
      }
   }

   // $65D4: cuerpo de drawFixtureLine: un byte 0 o de 0xE0 en adelante no es un partido.
   // @abstraccion Competencia
   public void drawFixtureLineAtPosition() {
      pc(26068, 1, 17);
      push(26071);
      int var1 = SP();
      setMenuPrintPosition();
      if(!returned(var1)) {
         pc(26071, 1, 4);
         int var2 = A();
         int var3 = A();
         A(alu("and", var3, var2));
         pc(26072, 1, 5);
         if(flag(64, false)) {
            tstates(6);
         } else {
            pc(26073, 1, 7);
            int var4 = A();
            alu("cp", var4, 224);
            pc(26075, 1, 5);
            if(flag(1, true)) {
               tstates(6);
            } else {
               pc(26076, 1, 4);
               exx();
               pc(26077, 1, 11);
               push(AF());
               pc(26078, 1, 7);
               int var5 = A();
               A(alu("and", var5, 15));
               pc(26080, 1, 17);
               push(26083);
               int var6 = SP();
               locateTeamRecord();
               if(!returned(var6)) {
                  pc(26083, 1, 17);
                  push(26086);
                  int var7 = SP();
                  printPackedTextTrimmed();
                  if(!returned(var7)) {
                     pc(26086, 2, 20);
                     int var8 = mem(IY() + -12, 26086);
                     bit(0, var8);
                     pc(26090, 1, 7);
                     if(flag(64, true)) {
                        tstates(5);
                        pc(26097, 1, 4);
                        exx();
                        pc(26098, 1, 6);
                        HL(inc16(HL()));
                        pc(26099, 1, 17);
                        push(26102);
                        int var14 = SP();
                        formatFixtureScore();
                        if(returned(var14)) {
                           return;
                        }

                        pc(26102, 1, 6);
                        HL(dec16(HL()));
                        pc(26103, 1, 6);
                        HL(dec16(HL()));
                        pc(26104, 1, 4);
                        exx();
                        pc(26105, 1, 10);
                        HL(26319);
                        pc(26108, 1, 17);
                        push(26111);
                        int var15 = SP();
                        printTextUntilBang();
                        if(returned(var15)) {
                           return;
                        }
                     } else {
                        pc(26092, 1, 17);
                        push(26095);
                        int var9 = SP();
                        printVersus();
                        if(unwinding()) {
                           return;
                        }

                        if(returned(var9)) {
                           return;
                        }

                        pc(26095, 1, 12);
                     }

                     pc(26111, 1, 10);
                     AF(pop());
                     pc(26112, 1, 17);
                     push(26115);
                     int var10 = SP();
                     highNibble();
                     if(!returned(var10)) {
                        pc(26115, 1, 7);
                        int var11 = A();
                        alu("cp", var11, 8);
                        pc(26117, 1, 7);
                        if(flag(1, true)) {
                           tstates(5);
                           swapRegistersAndReturn();
                        } else {
                           pc(26119, 1, 17);
                           push(26122);
                           int var12 = SP();
                           locateTeamRecord();
                           if(!returned(var12)) {
                              pc(26122, 1, 17);
                              push(26125);
                              int var13 = SP();
                              printPackedText();
                              if(!returned(var13)) {
                                 swapRegistersAndReturn();
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   // $660D: EXX final de drawMenuItemValue.
   // @abstraccion Menu
   public void swapRegistersAndReturn() {
      pc(26125, 1, 4);
      exx();
      pc(26126, 1, 10);
   }

   // $660F: xorMenuCursorAtPosition entre dos EXX.
   // @abstraccion Menu
   public void xorCursorKeepingRegisters() {
      pc(26127, 1, 4);
      exx();
      pc(26128, 1, 17);
      push(26131);
      int var1 = SP();
      xorMenuCursorAtPosition();
      if(!returned(var1)) {
         pc(26131, 1, 4);
         exx();
         pc(26132, 1, 10);
      }
   }

   // $6615: imprime " vs ".
   // @abstraccion Competencia
   public void printVersus() {
      pc(26133, 1, 17);
      push(26136);
      int var1 = SP();
      printInlineText();
      if(!unwinding()) {
         returned(var1);
         pc(26141, 1, 10);
      }
   }

   // $66D8: pone los dos goles en el texto "LL -LL" ($66CF).
   // INCIERTO: no corrio en r4, leido solo del codigo.
   // @abstraccion Competencia
   public void formatFixtureScore() {
      pc(26328, 1, 11);
      push(DE());
      pc(26329, 1, 17);
      push(26332);
      int var1 = SP();
      scoreDigitsOrBlank();
      if(!returned(var1)) {
         pc(26332, 2, 20);
         int var2 = DE();
         wMem16(26320, var2, 26332);
         pc(26336, 1, 6);
         HL(inc16(HL()));
         pc(26337, 1, 10);
         if(flag(1, false)) {
            tstates(7);
            scoreDigitsOrBlank();
         }

         pc(26340, 2, 20);
         int var3 = DE();
         wMem16(26324, var3, 26340);
         pc(26344, 1, 10);
         DE(pop());
         pc(26345, 1, 10);
      }
   }

   // $66EA: dos caracteres de un gol; "L " si todavia no se jugo.
   // INCIERTO: no corrio en r4, leido solo del codigo. el caso del valor sin jugar.
   // @abstraccion Competencia
   public void scoreDigitsOrBlank() {
      pc(26346, 1, 7);
      A(mem(HL(), 26346));
      pc(26347, 1, 17);
      push(26350);
      int var1 = SP();
      byteToDecimalCharsBlankZero();
      if(!returned(var1)) {
         pc(26350, 1, 7);
         int var2 = A();
         alu("cp", var2, 58);
         pc(26352, 1, 5);
         if(flag(1, false)) {
            tstates(6);
         } else {
            pc(26353, 1, 10);
            DE(19488);
            pc(26356, 1, 10);
         }
      }
   }

   // $6743: dibuja una habilidad de 2 bits (mascara C sobre el byte de SQUAD_SKILLS) como 3 simbolos, llenos hasta el nivel.
   // Evidencia: 117 corridas.
   // @abstraccion Equipos
   public void drawSkillBar() {
      pc(26435, 1, 4);
      A(C());
      pc(26436, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("add", var2, var1));
      pc(26437, 1, 4);
      int var3 = C();
      int var4 = A();
      A(alu("or", var4, var3));
      pc(26438, 1, 7);
      int var5 = mem(HL(), 26438);
      int var6 = A();
      A(alu("and", var6, var5));
      pc(26439, 1, 4);
      D(A());
      pc(26440, 1, 4);
      int var7 = A();
      int var8 = A();
      A(alu("xor", var8, var7));
      pc(26441, 1, 7);
      B(3);

      while(true) {
         pc(26443, 1, 4);
         int var9 = D();
         int var10 = A();
         alu("cp", var10, var9);
         pc(26444, 1, 11);
         push(AF());
         pc(26445, 1, 7);
         A(36);
         pc(26447, 1, 7);
         int var11 = A();
         A(alu("sbc", var11, 0));
         pc(26449, 1, 17);
         push(26452);
         int var12 = SP();
         printMenuChar();
         if(returned(var12)) {
            return;
         }

         pc(26452, 1, 10);
         AF(pop());
         pc(26453, 1, 4);
         int var13 = C();
         int var14 = A();
         A(alu("add", var14, var13));
         pc(26454, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(26456, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $6759: renglon de la columna de barras.
   // @abstraccion Equipos
   public void drawSkillBarAndStep() {
      pc(26457, 2, 19);
      C(mem(IY() + -16, 26457));
      pc(26460, 1, 17);
      push(26463);
      int var1 = SP();
      drawSkillBar();
      if(!returned(var1)) {
         pc(26463, 1, 6);
         HL(inc16(HL()));
         pc(26464, 1, 10);
      }
   }

   // $6761: columna de 16 numeros de un arreglo del plantel.
   // @abstraccion Equipos
   public void drawSquadNumberColumn() {
      pc(26465, 1, 7);
      D(5);
      pc(26467, 1, 7);
      B(16);
      pc(26469, 1, 12);
      drawSquadColumn();
   }

   // $6767: columna de 16 barras de SQUAD_SKILLS con la mascara C (0x40 SPD, 0x10 DEF, 0x04 ATT).
   // @abstraccion Equipos
   public void drawSquadSkillColumn() {
      pc(26471, 1, 10);
      HL(SQUAD_SKILLS + 1);
      pc(26474, 2, 14);
      IX(26457);
      pc(26478, 2, 19);
      int var1 = IY() + -16;
      int var2 = C();
      wMem(var1, var2, 26478);
      pc(26481, 1, 7);
      D(6);
      pc(26483, 1, 7);
      B(15);
      drawSquadColumn();
   }

   // $6775: comun: lleva HL al equipo elegido y llama a drawListColumn.
   // @abstraccion Equipos
   public void drawSquadColumn() {
      pc(26485, 1, 17);
      push(26488);
      int var1 = SP();
      addSquadOffset();
      if(!returned(var1)) {
         pc(26488, 1, 7);
         C(3);
         pc(26490, 1, 17);
         push(26493);
         int var2 = SP();
         drawListColumn();
         if(!returned(var2)) {
            pc(26493, 1, 4);
            int var3 = E();
            E(alu("inc", var3));
            pc(26494, 1, 4);
            int var4 = E();
            E(alu("inc", var4));
            pc(26495, 1, 4);
            int var5 = E();
            E(alu("inc", var5));
            pc(26496, 1, 4);
            int var6 = E();
            E(alu("inc", var6));
            pc(26497, 1, 10);
         }
      }
   }

   // $6782: renglon: espacio y el byte en dos caracteres.
   // @abstraccion Equipos
   public void printSquadNumber() {
      pc(26498, 1, 17);
      push(26501);
      int var1 = SP();
      printMenuSpace();
      if(!returned(var1)) {
         pc(26501, 1, 7);
         A(mem(HL(), 26501));
         pc(26502, 1, 11);
         push(DE());
         pc(26503, 1, 17);
         push(26506);
         int var2 = SP();
         printTwoDigits();
         if(!returned(var2)) {
            stepSquadRow();
         }
      }
   }

   // $678A: POP DE; INC HL.
   // @abstraccion Equipos
   public void stepSquadRow() {
      pc(26506, 1, 10);
      DE(pop());
      pc(26507, 1, 6);
      HL(inc16(HL()));
      pc(26508, 1, 10);
   }

   // $678D: renglon: espacio y el byte, en blanco si es 0 (el numero en la formacion).
   // @abstraccion Equipos
   public void printSquadNumberOrBlank() {
      pc(26509, 1, 17);
      push(26512);
      int var1 = SP();
      printMenuSpace();
      if(!returned(var1)) {
         pc(26512, 1, 7);
         A(mem(HL(), 26512));
         pc(26513, 1, 11);
         push(DE());
         pc(26514, 1, 17);
         push(26517);
         int var2 = SP();
         printTwoDigitsOrBlank();
         if(!returned(var2)) {
            pc(26517, 1, 12);
            stepSquadRow();
         }
      }
   }

   // $67B6: pantalla del plantel: showPlayersScreen mas las columnas SPD DEF ATT (barras), FIT, MAT y GLS de los 16 jugadores.
   // Evidencia: 2 corridas.
   // @abstraccion Equipos
   public void showEditTeamScreen() {
      squad.showEditTeam();
   }

   // $683D: EDIT TEAM: solo si la temporada no empezo (testSeasonStarted).
   // Evidencia: 2 corridas.
   // @abstraccion Equipos
   public void editTeam() {
      squad.editTeam();
   }

   // $6910: dibuja el cursor de escritura ("_" en inverso) y la letra que sigue.
   // @abstraccion MenuTexto
   public void drawTextCursor() {
      pc(26896, 2, 23);
      int var1 = IY() + 87;
      int var2 = mem(var1, 26896) | 1;
      wMem(var1, var2, 26896);
      pc(26900, 1, 7);
      A(95);
      pc(26902, 1, 17);
      push(26905);
      int var3 = SP();
      printMenuChar();
      if(!returned(var3)) {
         pc(26905, 2, 23);
         int var4 = IY() + 87;
         int var5 = mem(var4, 26905) & -2;
         wMem(var4, var5, 26905);
         pc(26909, 1, 6);
         HL(inc16(HL()));
         pc(26910, 1, 7);
         A(mem(HL(), 26910));
         pc(26911, 1, 6);
         HL(dec16(HL()));
         pc(26912, 1, 17);
         push(26915);
         int var6 = SP();
         printMenuChar();
         if(!returned(var6)) {
            pc(26915, 1, 17);
            push(26918);
            int var7 = SP();
            printMenuBackspace();
            if(!returned(var7)) {
               pc(26918, 1, 10);
               printMenuBackspace();
            }
         }
      }
   }

   // $6929: espera una tecla (waitRomKey); Z = es DELETE (12).
   // @abstraccion Teclado
   public void waitKeyTestDelete() {
      pc(26921, 1, 17);
      push(26924);
      int var1 = SP();
      waitRomKey();
      if(!returned(var1)) {
         pc(26924, 1, 7);
         int var2 = A();
         alu("cp", var2, 12);
         pc(26926, 1, 10);
      }
   }

   // $692F: acepta espacio, apostrofe o una letra (ALPHA de la ROM), que pasa a mayuscula; carry = rechazada.
   // @abstraccion Teclado
   public void acceptNameChar() {
      pc(26927, 1, 7);
      int var1 = A();
      alu("cp", var1, 32);
      pc(26929, 1, 5);
      if(flag(64, false)) {
         tstates(6);
      } else {
         pc(26930, 1, 7);
         int var2 = A();
         alu("cp", var2, 39);
         pc(26932, 1, 5);
         if(flag(64, false)) {
            tstates(6);
         } else {
            pc(26933, 1, 17);
            push(26936);
            int var3 = SP();
            romIsAlpha();
            if(!returned(var3)) {
               pc(26936, 1, 4);
               int var4 = A();
               alu("ccf", var4);
               pc(26937, 2, 8);
               A(A() & -33);
               pc(26939, 1, 10);
            }
         }
      }
   }

   // $693C: lee un nombre de hasta B letras en TEXT_BUFFER, con DELETE y ENTER.
   // Evidencia: 1 corrida (cuadros de EDIT TEAM en r4).
   // @abstraccion Equipos
   // @abstraccion Teclado
   public void inputName() {
      pc(26940, 1, 10);
      HL(TEXT_BUFFER);
      pc(26943, 1, 4);
      C(B());
      pc(26944, 2, 23);
      int var1 = IY() + 1;
      int var2 = mem(var1, 26944) & -33;
      wMem(var1, var2, 26944);

      label68:
      while(true) {
         pc(26948, 1, 17);
         push(26951);
         int var3 = SP();
         drawTextCursor();
         if(returned(var3)) {
            return;
         }

         while(true) {
            while(true) {
               pc(26951, 1, 17);
               push(26954);
               int var4 = SP();
               waitKeyTestDelete();
               if(returned(var4)) {
                  return;
               }

               pc(26954, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  pc(26956, 1, 7);
                  int var5 = A();
                  alu("cp", var5, 13);
                  pc(26958, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     drawTextCursor();
                     return;
                  }

                  pc(26960, 1, 17);
                  push(26963);
                  int var6 = SP();
                  acceptNameChar();
                  if(returned(var6)) {
                     return;
                  }

                  pc(26963, 1, 7);
                  if(flag(1, false)) {
                     tstates(5);
                     continue;
                  }

                  pc(26965, 1, 7);
                  int var7 = A();
                  wMem(HL(), var7, 26965);
                  pc(26966, 1, 17);
                  push(26969);
                  int var8 = SP();
                  printMenuChar();
                  if(returned(var8)) {
                     return;
                  }

                  pc(26969, 1, 6);
                  HL(inc16(HL()));
                  pc(26970, 1, 8);
                  B(B() - 1 & 255);
                  if(B() != 0) {
                     tstates(5);
                     continue label68;
                  }

                  pc(26972, 1, 17);
                  push(26975);
                  int var9 = SP();
                  drawTextCursor();
                  if(returned(var9)) {
                     return;
                  }

                  while(true) {
                     pc(26975, 1, 17);
                     push(26978);
                     int var10 = SP();
                     waitKeyTestDelete();
                     if(returned(var10)) {
                        return;
                     }

                     pc(26978, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                        break;
                     }

                     pc(26980, 1, 7);
                     int var11 = A();
                     alu("cp", var11, 13);
                     pc(26982, 1, 7);
                     if(!flag(64, true)) {
                        pc(26984, 1, 12);
                        drawTextCursor();
                        return;
                     }

                     tstates(5);
                  }
               }

               pc(26986, 1, 4);
               A(C());
               pc(26987, 1, 4);
               int var12 = B();
               int var13 = A();
               alu("cp", var13, var12);
               pc(26988, 1, 7);
               if(!flag(64, false)) {
                  pc(26990, 1, 17);
                  printMenuBackspace();
                  pc(26993, 1, 6);
                  HL(dec16(HL()));
                  pc(26994, 1, 4);
                  int var14 = B();
                  B(alu("inc", var14));
                  pc(26995, 1, 12);
                  continue label68;
               }

               tstates(5);
            }
         }
      }
   }

   // $6975: lee el numero de formacion (SQUAD_LINEUP) del jugador de la fila.
   // INCIERTO: no corrio en r4, leido solo del codigo.
   // @abstraccion Equipos
   public void lineupNumberOfRow() {
      pc(26997, 1, 4);
      D(A());
      pc(26998, 1, 10);
      HL(SQUAD_LINEUP);
      pc(27001, 1, 17);
      push(27004);
      int var1 = SP();
      addSquadOffset();
      if(!returned(var1)) {
         pc(27004, 1, 4);
         A(D());
         pc(27005, 1, 7);
         int var2 = A();
         A(alu("sub", var2, 5));
         lineupNumberAtOffset();
      }
   }

   // $697F: tramo final de lineupNumberOfRow.
   // INCIERTO: no corrio en r4, leido solo del codigo.
   // @abstraccion Equipos
   public void lineupNumberAtOffset() {
      pc(27007, 1, 10);
      byteAtHLPlusA();
   }

   // $6982: imprime el numero de formacion en la columna 13 de la fila.
   // INCIERTO: no corrio en r4, leido solo del codigo.
   // @abstraccion Equipos
   public void printLineupNumberAtRow() {
      pc(27010, 1, 7);
      L(13);
      pc(27012, 1, 16);
      int var1 = HL();
      wMem16(MENU_PRINT_POS, var1, 27012);
      pc(27015, 1, 10);
      printTwoDigitsOrBlank();
   }

   // $6B2E: NZ = hay un amistoso arreglado (bit 0 de $5C34).
   // @abstraccion Competencia
   public void testFriendlyArranged() {
      pc(27438, 2, 20);
      int var1 = mem(IY() + -6, 27438);
      bit(0, var1);
      pc(27442, 1, 10);
   }

   // $6BF8: dibuja el cuadro de confirmacion (atributo 0x27, textos en linea).
   // @abstraccion Menu
   public void drawConfirmBox() {
      pc(27640, 1, 7);
      A(39);
      pc(27642, 1, 17);
      push(27645);
      int var1 = SP();
      setMenuAttribute();
      if(!returned(var1)) {
         pc(27645, 1, 17);
         push(27648);
         int var2 = SP();
         printInlineTextAt();
         if(!unwinding()) {
            returned(var2);
            pc(27660, 1, 17);
            push(27663);
            int var3 = SP();
            printInlineTextAt();
            if(!unwinding()) {
               returned(var3);
               pc(27675, 1, 10);
               DE(3344);
               pc(27678, 1, 17);
               push(27681);
               int var4 = SP();
               setMenuPrintPosition();
               if(!returned(var4)) {
                  pc(27681, 1, 10);
                  HL(27650);
                  pc(27684, 1, 10);
                  printTextUntilBang();
               }
            }
         }
      }
   }

   // $6C27: cuadro de confirmacion: mueve el cursor entre las respuestas y devuelve cual se eligio en las banderas (carry, Z).
   // Evidencia: 4 corridas.
   // INCIERTO: que respuesta es cada bandera.
   // @abstraccion Menu
   public void confirmChoice() {
      pc(27687, 1, 17);
      push(27690);
      int var1 = SP();
      drawConfirmBox();
      if(!unwinding()) {
         if(!returned(var1)) {
            pc(27690, 1, 10);
            HL(19854);
            pc(27693, 1, 17);
            push(27696);
            int var2 = SP();
            setMenuCursor();
            if(!returned(var2)) {
               pc(27696, 1, 10);
               DE(19303);
               pc(27699, 1, 17);
               push(27702);
               int var3 = SP();
               setCursorLimits();
               if(!returned(var3)) {
                  pc(27702, 1, 17);
                  push(27705);
                  int var4 = SP();
                  xorMenuCursorAtPosition();
                  if(!returned(var4)) {
                     pc(27705, 2, 19);
                     wMem(IY() + -17, 255, 27705);

                     while(true) {
                        pc(27709, 1, 17);
                        push(27712);
                        int var5 = SP();
                        pollMenuCursor();
                        if(unwinding()) {
                           return;
                        }

                        if(returned(var5)) {
                           return;
                        }

                        pc(27712, 1, 17);
                        push(27715);
                        int var6 = SP();
                        testFireJustPressed();
                        if(returned(var6)) {
                           return;
                        }

                        pc(27715, 1, 7);
                        if(!flag(64, true)) {
                           pc(27717, 1, 4);
                           A(L());
                           pc(27718, 1, 7);
                           int var7 = A();
                           alu("cp", var7, 19);
                           pc(27720, 1, 5);
                           if(flag(1, false)) {
                              tstates(6);
                              return;
                           }

                           pc(27721, 1, 5);
                           if(flag(64, false)) {
                              tstates(6);
                              return;
                           }

                           pc(27722, 1, 4);
                           int var8 = A();
                           A(alu("rra", var8));
                           pc(27723, 1, 7);
                           int var9 = A();
                           A(alu("sub", var9, 10));
                           pc(27725, 1, 10);
                           return;
                        }

                        tstates(5);
                     }
                  }
               }
            }
         }
      }
   }

   // $6C9A: imprime la palabra A de la tabla $6C4E: TO BE ARRANGED, ASL, CUP, LEAGUE - WEEK, FRIENDLY, SEMI, QUARTER FINAL.
   // @abstraccion Competencia
   public void printCompetitionWord() {
      pc(27802, 1, 4);
      exx();
      pc(27803, 1, 17);
      push(27806);
      int var1 = SP();
      inlineTableByte();
      returned(var1);
      pc(27808, 1, 17);
      push(27811);
      int var2 = SP();
      inlineTableByte();
      returned(var2);
      pc(27813, 1, 17);
      push(27816);
      int var3 = SP();
      printTextUntilBang();
      if(!returned(var3)) {
         pc(27816, 1, 4);
         exx();
         pc(27817, 1, 10);
      }
   }

   // $6CBC: titulo del partido: FRIENDLY, o el nombre de la competencia con la semana o la ronda.
   // Evidencia: 5 corridas (en r4 siempre FRIENDLY).
   // @abstraccion Competencia
   public void printMatchTitle() {
      pc(27836, 1, 17);
      push(27839);
      int var1 = SP();
      testFriendlyArranged();
      if(!returned(var1)) {
         pc(27839, 1, 7);
         A(4);
         pc(27841, 1, 7);
         if(flag(64, true)) {
            tstates(5);
            printCompetitionWord();
         } else {
            pc(27843, 1, 13);
            A(mem(COMPETITION_WEEK, 27843));
            pc(27846, 1, 4);
            C(A());
            pc(27847, 1, 17);
            push(27850);
            int var2 = SP();
            loadCompetitionType();
            if(!returned(var2)) {
               pc(27850, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
                  printCompetitionWord();
               } else {
                  pc(27852, 1, 4);
                  L(A());
                  pc(27853, 1, 7);
                  A(1);
                  pc(27855, 1, 17);
                  push(27858);
                  int var3 = SP();
                  printCompetitionWord();
                  if(!returned(var3)) {
                     pc(27858, 2, 8);
                     int var4 = L();
                     bit(2, var4);
                     pc(27860, 1, 7);
                     if(flag(64, true)) {
                        tstates(5);
                        pc(27871, 1, 7);
                        A(2);
                        pc(27873, 1, 17);
                        push(27876);
                        int var6 = SP();
                        printCompetitionWord();
                        if(!returned(var6)) {
                           pc(27876, 1, 4);
                           A(C());
                           pc(27877, 1, 17);
                           push(27880);
                           int var7 = SP();
                           fixtureOfWeek();
                           if(!returned(var7)) {
                              pc(27880, 1, 7);
                              int var8 = A();
                              alu("cp", var8, 6);
                              pc(27882, 1, 7);
                              if(flag(64, false)) {
                                 tstates(5);
                                 printCompetitionWord();
                              } else {
                                 pc(27884, 1, 7);
                                 int var9 = A();
                                 alu("cp", var9, 13);
                                 pc(27886, 1, 7);
                                 if(flag(64, true)) {
                                    tstates(5);
                                 } else {
                                    pc(27888, 1, 7);
                                    A(5);
                                    pc(27890, 1, 17);
                                    push(27893);
                                    int var10 = SP();
                                    printCompetitionWord();
                                    if(returned(var10)) {
                                       return;
                                    }
                                 }

                                 pc(27893, 1, 7);
                                 A(7);
                                 pc(27895, 1, 12);
                                 printCompetitionWord();
                              }
                           }
                        }
                     } else {
                        pc(27862, 1, 7);
                        A(3);
                        pc(27864, 1, 17);
                        push(27867);
                        int var5 = SP();
                        printCompetitionWord();
                        if(!returned(var5)) {
                           pc(27867, 1, 4);
                           A(C());
                           pc(27868, 1, 10);
                           printTwoDigits();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   // $6CF9: compara el nombre de quien maneja el equipo A con "COMPUTER" ($5C6C); carry = lo maneja un humano.
   // Evidencia: 6 corridas.
   // @abstraccion Competencia
   public void testTeamHumanManaged() {
      pc(27897, 1, 4);
      exx();
      pc(27898, 1, 17);
      push(27901);
      int var1 = SP();
      locatePlayedByName();
      if(!returned(var1)) {
         pc(27901, 1, 10);
         DE(23660);
         pc(27904, 1, 7);
         B(8);
         pc(27906, 1, 17);
         push(27909);
         int var2 = SP();
         compareBytes();
         if(!returned(var2)) {
            pc(27909, 1, 4);
            exx();
            pc(27910, 1, 5);
            if(flag(64, false)) {
               tstates(6);
            } else {
               pc(27911, 1, 4);
               int var3 = A();
               alu("scf", var3);
               pc(27912, 1, 10);
            }
         }
      }
   }

   // $6DDA: PLAY MATCH: si hay partido arreglado lo prepara (prepareMatch), muestra las formaciones y los controles y llama al partido: newMatchVector, resumeMatchVector si quedo uno empezado, o la simulacion $6F69 cuando juegan dos equipos de la computadora y no se pidio verlo.
   // Evidencia: 3 corridas (los 3 partidos de r4).
   // @abstraccion Competencia
   public void playMatch() {
      int var1 = SP();
      pc(28122, 1, 17);
      push(28125);
      int var3 = SP();
      testMatchArranged();
      if(!returned(var3)) {
         pc(28125, 1, 5);
         if(flag(64, false)) {
            tstates(6);
         } else {
            pc(28126, 1, 17);
            push(28129);
            int var4 = SP();
            prepareMatch();
            if(!unwinding()) {
               if(!returned(var4)) {
                  pc(28129, 2, 20);
                  int var5 = mem(IY() + -9, 28129);
                  bit(0, var5);
                  pc(28133, 1, 10);
                  HL(32762);
                  pc(28136, 1, 7);
                  if(flag(64, true)) {
                     tstates(5);
                  } else {
                     pc(28138, 1, 17);
                     push(28141);
                     int var6 = SP();
                     showLineupsScreen();
                     if(unwinding()) {
                        return;
                     }

                     if(returned(var6)) {
                        return;
                     }

                     pc(28141, 1, 13);
                     A(mem(HUMAN_TEAMS, 28141));
                     pc(28144, 1, 4);
                     int var7 = A();
                     int var8 = A();
                     A(alu("and", var8, var7));
                     pc(28145, 1, 11);
                     push(AF());
                     pc(28146, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);

                        while(true) {
                           pc(28153, 1, 17);
                           push(28156);
                           int var18 = SP();
                           pollControlsKeepingCursor();
                           if(returned(var18)) {
                              return;
                           }

                           pc(28156, 1, 7);
                           if(!flag(64, false)) {
                              break;
                           }

                           tstates(5);
                        }
                     } else {
                        pc(28148, 1, 17);
                        push(28151);
                        int var9 = SP();
                        swapControlsScreen();
                        if(returned(var9)) {
                           return;
                        }

                        pc(28151, 1, 12);
                     }

                     pc(28158, 1, 10);
                     AF(pop());
                     pc(28159, 1, 10);
                     HL(32086);
                     pc(28162, 1, 7);
                     int var10 = mem(HL(), 28162);
                     int var11 = A();
                     A(alu("or", var11, var10));
                     pc(28163, 1, 10);
                     HL(28521);
                     pc(28166, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                     } else {
                        pc(28168, 1, 10);
                        HL(32759);
                     }
                  }

                  label62: {
                     pc(28171, 1, 17);
                     push(28174);
                     int var12 = SP();
                     pc(5676, 1, 4);
                     int var13 = HL();
                     int var2;
                     if(var13 == 32759) {
                        newMatchVector();
                        if(unwinding()) {
                           var2 = var12 + 2;
                           int[] var17 = new int[]{28174};
                           if(ownAddress(var1, var2, var17) != 28174) {
                              return;
                           }
                           break label62;
                        }
                     } else if(var13 == 32762) {
                        resumeMatchVector();
                        if(unwinding()) {
                           var2 = var12 + 2;
                           int[] var16 = new int[]{28174};
                           if(ownAddress(var1, var2, var16) != 28174) {
                              return;
                           }
                           break label62;
                        }
                     } else {
                        jump(var13);
                        if(unwinding()) {
                           var2 = var12 + 2;
                           int[] var15 = new int[]{28174};
                           if(ownAddress(var1, var2, var15) != 28174) {
                              return;
                           }
                           break label62;
                        }
                     }

                     returned(var12);
                  }

                  pc(28174, 1, 10);
                  SP(56417);
                  Runnable var14 = this::handleMatchResult;
                  unwind(28177, var14);
               }
            }
         }
      }
   }

   // $6E11: vuelta del partido (E = como termino, BC = goles; la pila vuelve a $DC61): con T o un amistoso no se anota nada; E = 1 deja el partido marcado como empezado; si termino, pasa goles y partidos jugados al plantel, anota el resultado en la lista y actualiza la tabla.
   // Evidencia: 3 corridas, las tres por la rama de abandono ($6E53).
   // INCIERTO: las ramas de partido terminado no corrieron.
   // @abstraccion Competencia
   public void handleMatchResult() {
      match.result();
      menuStart();
   }

   // $6E5C: arma el partido: HUMAN_TEAMS (bit 1 = el local lo maneja un humano, bit 0 = el visitante), MATCH_TEAMS, modo de juego, nombres a MATCH_TEAM_NAMES, las 11 opciones de OPTION_VALUES a $7FDF-$7FE9 y los planteles (copySquadsToMatch).
   // Ajustes despues de copiar: $7FE9 se invierte (EQUAL SKILL) o queda en 0 en un amistoso; $7FE0 pasa de 1-3 a 0, 0x40, 0x80; la duracion pasa a minutos; sin copa (bit 2 de COMPETITION_TYPE) no hay alargue.
   // Evidencia: 3 corridas; las escrituras de $7FDE-$7FE9 en el cuadro 7792 de r4.
   // @abstraccion Competencia
   // @abstraccion Opciones
   public void prepareMatch() {
      match.prepare();
   }

   // $6F24: pantalla previa al partido: titulo (printMatchTitle), los 11 nombres de cada equipo desde PLAYER_RECORDS y el partido abajo.
   // Evidencia: 3 corridas.
   // @abstraccion Competencia
   public void showLineupsScreen() {
      match.showLineups();
   }

   // $6F63: renglon: 12 letras con printMenuTextFromHL y salta el byte de habilidad.
   // @abstraccion Competencia
   public void printLineupName() {
      match.printLineupName();
   }

   // $7021: solo en liga: suma el resultado a los registros de los dos equipos en TEAM_LIST.
   // Bytes 10 a 15 del registro: puntos, diferencia de gol + 0x80, goles a favor, goles en contra, jugados * 16 + perdidos, empatados * 16 + ganados. Los puntos por ganar salen de la opcion PTS FOR WIN ($5C1D).
   // INCIERTO: no corrio en r4, leido solo del codigo.
   // @abstraccion Competencia
   public void updateLeagueTable() {
      competition.updateTable();
   }

   // $709C: entre partidos: FIT = FIT / 2 + 50 para los 16 jugadores de los 8 equipos.
   // INCIERTO: no corrio en r4, leido solo del codigo.
   // @abstraccion Equipos
   public void recoverSquadsFitness() {
      squad.recoverFitness();
   }

   // $70D0: showTeamsAndManagersScreen y waitTeamChoice.
   // @abstraccion Competencia
   public void chooseTeam() {
      pc(28880, 1, 17);
      push(28883);
      int var1 = SP();
      showTeamsAndManagersScreen();
      if(!returned(var1)) {
         pc(28883, 1, 17);
         push(28886);
         int var2 = SP();
         xorMenuCursorAtPosition();
         if(!returned(var2)) {
            waitTeamChoice();
            if(!unwinding()) {
               ;
            }
         }
      }
   }

   // $70D6: espera el disparo sobre uno de los 8 equipos (filas 5 a 12); A = numero de equipo con bit 7.
   // Evidencia: 609 corridas.
   // @abstraccion Competencia
   public void waitTeamChoice() {
      while(true) {
         pc(28886, 1, 17);
         push(28889);
         int var1 = SP();
         pollMenuCursor();
         if(unwinding()) {
            return;
         }

         if(returned(var1)) {
            return;
         }

         pc(28889, 1, 17);
         push(28892);
         int var2 = SP();
         testFireJustPressed();
         if(returned(var2)) {
            return;
         }

         pc(28892, 1, 7);
         if(flag(64, true)) {
            tstates(5);
         } else {
            pc(28894, 1, 4);
            A(H());
            pc(28895, 1, 7);
            int var3 = A();
            alu("cp", var3, 5);
            pc(28897, 1, 7);
            if(flag(1, false)) {
               tstates(5);
            } else {
               pc(28899, 1, 7);
               int var4 = A();
               alu("cp", var4, 13);
               pc(28901, 1, 7);
               if(!flag(1, true)) {
                  pc(28903, 1, 7);
                  int var5 = A();
                  A(alu("sub", var5, 5));
                  pc(28905, 1, 7);
                  int var6 = A();
                  A(alu("or", var6, 128));
                  pc(28907, 1, 10);
                  return;
               }

               tstates(5);
            }
         }
      }
   }

   // $70EC: ARRANGE FRIENDLY: se eligen los dos equipos en la pantalla de equipos (chooseTeam), se guardan en FRIENDLY_FIXTURE como dos nibbles, se confirma y se marca el amistoso.
   // Evidencia: 2 corridas; FRIENDLY_FIXTURE queda en 0x40 (cuadro 40005) y 0x60 (44031).
   // @abstraccion Competencia
   public void arrangeFriendly() {
      while(true) {
         pc(28908, 1, 17);
         push(28911);
         int var1 = SP();
         setTabBarCursorLimits();
         if(returned(var1)) {
            return;
         }

         pc(28911, 1, 17);
         push(28914);
         int var2 = SP();
         chooseTeam();
         if(unwinding()) {
            return;
         }

         if(returned(var2)) {
            return;
         }

         pc(28914, 1, 10);
         HL(FRIENDLY_FIXTURE);
         pc(28917, 1, 7);
         int var3 = A();
         wMem(HL(), var3, 28917);

         while(true) {
            pc(28918, 1, 11);
            push(HL());
            pc(28919, 1, 17);
            push(28922);
            int var4 = SP();
            drawFixtureIfSet();
            if(unwinding()) {
               return;
            }

            if(returned(var4)) {
               return;
            }

            pc(28922, 1, 17);
            push(28925);
            int var5 = SP();
            waitTeamChoice();
            if(unwinding()) {
               return;
            }

            if(returned(var5)) {
               return;
            }

            pc(28925, 1, 10);
            HL(pop());
            pc(28926, 1, 7);
            int var6 = mem(HL(), 28926);
            int var7 = A();
            alu("cp", var7, var6);
            pc(28927, 1, 7);
            if(!flag(64, false)) {
               pc(28929, 1, 17);
               push(28932);
               int var8 = SP();
               multiplyBy16();
               if(returned(var8)) {
                  return;
               }

               pc(28932, 1, 7);
               int var9 = mem(HL(), 28932);
               int var10 = A();
               A(alu("or", var10, var9));
               pc(28933, 1, 7);
               int var11 = A();
               A(alu("and", var11, 119));
               pc(28935, 1, 7);
               int var12 = A();
               wMem(HL(), var12, 28935);
               pc(28936, 1, 17);
               push(28939);
               int var13 = SP();
               drawFixtureIfSet();
               if(unwinding()) {
                  return;
               }

               if(returned(var13)) {
                  return;
               }

               pc(28939, 1, 17);
               push(28942);
               int var14 = SP();
               xorMenuCursorAtPosition();
               if(returned(var14)) {
                  return;
               }

               pc(28942, 1, 17);
               push(28945);
               int var15 = SP();
               confirmChoice();
               if(unwinding()) {
                  return;
               }

               if(returned(var15)) {
                  return;
               }

               pc(28945, 1, 7);
               if(!flag(1, false)) {
                  pc(28947, 1, 5);
                  if(flag(64, false)) {
                     tstates(6);
                     return;
                  }

                  pc(28948, 2, 23);
                  int var16 = IY() + -6;
                  int var17 = mem(var16, 28948) | 1;
                  wMem(var16, var17, 28948);
                  pc(28952, 1, 12);
                  clearMatchInProgress();
                  return;
               }

               tstates(5);
               break;
            }

            tstates(5);
         }
      }
   }

   // $714A: CURRENT_SCREEN = HL y borra las banderas de amistoso arreglado ($5C34) y de partido empezado ($5C31).
   // @abstraccion Menu
   public void setCurrentScreenTo() {
      pc(29002, 1, 16);
      int var1 = HL();
      wMem16(CURRENT_SCREEN, var1, 29002);
      pc(29005, 2, 19);
      wMem(IY() + -6, 0, 29005);
      clearMatchInProgress();
   }

   // $7151: borra el bit de partido empezado ($5C31).
   // @abstraccion Competencia
   public void clearMatchInProgress() {
      pc(29009, 2, 19);
      wMem(IY() + -9, 0, 29009);
      pc(29013, 1, 10);
   }

   // $7174: "SPACE TO SWAP CONTROLS": muestra el control de cada humano (CONTROL_NAMES: SINCLAIR, KEMPSTON); Space intercambia las dos tablas de teclas y los dos nombres; cualquier control sigue.
   // Evidencia: 3 corridas (cuadros 7876 a 44559).
   // @abstraccion Control
   public void swapControlsScreen() {
      menu.swapControls();
   }

   // $71B6: carry = todavia no se jugo nada (semana y partido en menos de 2); si no, segun COMPETITION_TYPE.
   // INCIERTO: la regla.
   // @abstraccion Competencia
   public void testSeasonStarted() {
      pc(29110, 1, 16);
      HL(mem16(COMPETITION_WEEK, 29110));
      pc(29113, 1, 4);
      A(L());
      pc(29114, 1, 4);
      int var1 = H();
      int var2 = A();
      A(alu("add", var2, var1));
      pc(29115, 1, 7);
      int var3 = A();
      alu("cp", var3, 2);
      pc(29117, 1, 5);
      if(flag(1, false)) {
         tstates(6);
      } else {
         pc(29118, 1, 13);
         A(mem(COMPETITION_TYPE, 29118));
         pc(29121, 1, 7);
         int var4 = A();
         A(alu("sub", var4, 1));
         pc(29123, 1, 10);
      }
   }

   // $7204: (HL) = posicion (2 bytes) y texto ASCII hasta "!".
   // @abstraccion MenuTexto
   public void printTextAt() {
      text.printTextAt();
   }

   // $720A: imprime el texto ASCII de (HL) hasta "!"; C = letras impresas.
   // @abstraccion MenuTexto
   public void printTextUntilBang() {
      text.printTextUntilBang();
   }

   // $7218: imprime el texto ASCII que sigue al CALL (parametro en linea) y vuelve despues del "!".
   // @abstraccion MenuTexto
   public void printInlineText() {
      pc(29208, 1, 10);
      HL(pop());
      pc(29209, 1, 17);
      push(29212);
      int var1 = SP();
      printTextUntilBang();
      if(!returned(var1)) {
         pc(29212, 1, 4);
      }
   }

   // $721D: lo mismo con la posicion en los 2 primeros bytes.
   // @abstraccion MenuTexto
   public void printInlineTextAt() {
      pc(29213, 1, 10);
      HL(pop());
      pc(29214, 1, 17);
      push(29217);
      int var1 = SP();
      printTextAt();
      if(!returned(var1)) {
         pc(29217, 1, 4);
      }
   }

   // $7222: pasa una columna de texto de 6 pixeles a columna de bytes: A = A * 3 / 4.
   // @abstraccion MenuTexto
   public void menuColumnToByteColumn() {
      pc(29218, 1, 11);
      push(BC());
      pc(29219, 1, 4);
      C(A());
      pc(29220, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("add", var2, var1));
      pc(29221, 1, 4);
      int var3 = C();
      int var4 = A();
      A(alu("add", var4, var3));
      pc(29222, 2, 8);
      int var5 = A();
      A(alu("srl", var5));
      pc(29224, 2, 8);
      int var6 = A();
      A(alu("srl", var6));
      pc(29226, 1, 10);
      BC(pop());
      pc(29227, 1, 10);
   }

   // $72AC: lee los controles (pollMenuControls) sin mover el cursor; NZ = hay algo apretado.
   // Evidencia: 60946 corridas.
   // @abstraccion Menu
   public void pollControlsKeepingCursor() {
      pc(29356, 1, 17);
      push(29359);
      int var1 = SP();
      pollMenuControls();
      if(!returned(var1)) {
         pc(29359, 1, 17);
         push(29362);
         int var2 = SP();
         restoreMenuCursor();
         if(!returned(var2)) {
            pc(29362, 1, 4);
            int var3 = A();
            int var4 = A();
            A(alu("and", var4, var3));
            pc(29363, 1, 10);
         }
      }
   }

   // $7414: Z = los B bytes de (DE) y (HL) son iguales.
   // @abstraccion Menu
   public void compareBytes() {
      while(true) {
         pc(29716, 1, 7);
         A(mem(DE(), 29716));
         pc(29717, 1, 7);
         int var1 = mem(HL(), 29717);
         int var2 = A();
         alu("cp", var2, var1);
         pc(29718, 1, 5);
         if(flag(64, true)) {
            tstates(6);
            return;
         }

         pc(29719, 1, 6);
         DE(inc16(DE()));
         pc(29720, 1, 6);
         HL(inc16(HL()));
         pc(29721, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(29723, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $7D60: convierte A (0-99) en dos caracteres ASCII: E = decena, A = unidad.
   // @abstraccion Marcador
   public void byteToTwoDigits() {
      pc(32096, 1, 7);
      E(48);

      while(true) {
         pc(32098, 1, 7);
         int var1 = A();
         A(alu("sub", var1, 10));
         pc(32100, 1, 4);
         int var2 = E();
         E(alu("inc", var2));
         pc(32101, 1, 7);
         if(!flag(1, true)) {
            pc(32103, 1, 4);
            int var3 = E();
            E(alu("dec", var3));
            pc(32104, 1, 7);
            int var4 = A();
            A(alu("add", var4, 58));
            pc(32106, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $7D9E: en pausa y sin B: solo con la pelota en juego (bit 7 de MATCH_STATE) mira la tecla V.
   // @abstraccion Partido
   public void testInPlayForClockSkip() {
      pc(32158, 1, 13);
      A(mem(MATCH_STATE, 32158));
      pc(32161, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
   }

   // $7DA4: pregunta por la tecla V (semifila 0xFE, bit 4) con testKeyRow.
   // Fase 4e: pausa mas V termina el tiempo (skipClockToEndOfHalf); solo se mira en pausa y con la pelota en juego.
   // Evidencia: A = 0xFE, E = 0x10; 14 corridas, sin llamador estatico (entra por despacho).
   // @abstraccion Control
   public void testVKey() {
      pc(32164, 1, 7);
      A(254);
      pc(32166, 1, 7);
      E(16);
      pc(32168, 1, 17);
      push(32171);
      int var1 = SP();
      testKeyRow();
      if(!returned(var1)) {
         ;
      }
   }

   // $7DAD: pausa mas V: CLOCK_SECONDS = 0 y CLOCK_MINUTES = HALF_MINUTES: el tiempo termina en la proxima pasada del arbitro.
   // Evidencia: el codigo; no corrio en r4.
   // @abstraccion Partido
   public void skipClockToEndOfHalf() {
      pc(32173, 1, 13);
      int var1 = A();
      wMem(CLOCK_SECONDS, var1, 32173);
      pc(32176, 1, 13);
      A(mem(HALF_MINUTES, 32176));
      pc(32179, 1, 13);
      int var2 = A();
      wMem(CLOCK_MINUTES, var2, 32179);
      pc(32182, 1, 12);
   }

   // $7DB8: tramo de la tarea del marcador: actualiza el texto de los dos equipos (updateScoreDigits 0 y 1); Z = no cambio nada.
   // @abstraccion Marcador
   public void refreshScoreText() {
      pc(32184, 1, 7);
      A(0);
      pc(32186, 1, 13);
      int var1 = A();
      wMem(SCRATCH_VALUE, var1, 32186);
      pc(32189, 1, 17);
      push(32192);
      int var2 = SP();
      updateScoreDigits();
      if(!returned(var2)) {
         pc(32192, 1, 7);
         A(1);
         pc(32194, 1, 17);
         push(32197);
         int var3 = SP();
         updateScoreDigits();
         if(!returned(var3)) {
            pc(32197, 1, 13);
            A(mem(SCRATCH_VALUE, 32197));
            pc(32200, 1, 4);
            int var4 = A();
            int var5 = A();
            A(alu("and", var5, var4));
         }
      }
   }

   // $7DCB: tramo: escribe los 5 caracteres de SCORE_TEXT ("00-00") en $406E.
   // @abstraccion Marcador
   public void drawScore() {
      pc(32203, 1, 7);
      B(5);
      pc(32205, 1, 10);
      HL(16494);
      pc(32208, 1, 10);
      DE(SCORE_TEXT);
      pc(32211, 1, 17);
      push(32214);
      int var1 = SP();
      drawText();
      if(!returned(var1)) {
         ;
      }
   }

   // $7DD6: el reloj solo corre con MATCH_STATE 2 o mas (no antes del saque inicial ni en el fin del tiempo).
   // @abstraccion Marcador
   public void testClockRunning() {
      pc(32214, 1, 13);
      A(mem(MATCH_STATE, 32214));
      pc(32217, 1, 7);
      int var1 = A();
      alu("cp", var1, 2);
   }

   // $7DDD: tramo del reloj: compara TICKS con CLOCK_LAST_SECOND_TICK; pasaron 50 ticks = un segundo de partido.
   // @abstraccion Marcador
   public void testSecondElapsed() {
      pc(32221, 1, 13);
      A(mem(CLOCK_LAST_SECOND_TICK, 32221));
      pc(32224, 1, 4);
      E(A());
      pc(32225, 1, 13);
      A(mem(TICKS, 32225));
      pc(32228, 1, 4);
      int var1 = E();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(32229, 1, 7);
      int var3 = A();
      alu("cp", var3, 50);
   }

   // $7DE9: tramo del reloj: adelanta CLOCK_LAST_SECOND_TICK en 50 y carga E = minutos, D = segundos.
   // @abstraccion Marcador
   public void loadClock() {
      pc(32233, 1, 4);
      A(E());
      pc(32234, 1, 7);
      int var1 = A();
      A(alu("add", var1, 50));
      pc(32236, 1, 13);
      int var2 = A();
      wMem(CLOCK_LAST_SECOND_TICK, var2, 32236);
      pc(32239, 1, 13);
      A(mem(CLOCK_MINUTES, 32239));
      pc(32242, 1, 4);
      E(A());
      pc(32243, 1, 13);
      A(mem(CLOCK_SECONDS, 32243));
      pc(32246, 1, 4);
      D(A());
      pc(32247, 1, 4);
      int var3 = A();
      int var4 = A();
      A(alu("and", var4, var3));
   }

   // $7DFA: con los segundos en 0 y los minutos iguales a HALF_MINUTES el reloj queda quieto.
   // @abstraccion Marcador
   public void testClockAtHalfEnd() {
      pc(32250, 1, 13);
      A(mem(HALF_MINUTES, 32250));
      pc(32253, 1, 4);
      int var1 = E();
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $7E00: tramo del reloj: segundos + 1, compara con 60.
   // @abstraccion Marcador
   public void advanceClockSecond() {
      pc(32256, 1, 4);
      int var1 = D();
      D(alu("inc", var1));
      pc(32257, 1, 4);
      A(D());
      pc(32258, 1, 7);
      int var2 = A();
      alu("cp", var2, 60);
   }

   // $7E06: tramo del reloj: minutos + 1, segundos = 0.
   // @abstraccion Marcador
   public void advanceClockMinute() {
      pc(32262, 1, 4);
      int var1 = E();
      E(alu("inc", var1));
      pc(32263, 1, 7);
      A(0);
   }

   // $7E09: tramo del reloj: guarda CLOCK_SECONDS y CLOCK_MINUTES y llama a $BF11 (una vez por minuto).
   // INCIERTO: que hace $BF11 (el informe de octubre dice: descuento de energia de los jugadores).
   // @abstraccion Marcador
   public void storeClock() {
      pc(32265, 1, 13);
      int var1 = A();
      wMem(CLOCK_SECONDS, var1, 32265);
      pc(32268, 1, 4);
      A(E());
      pc(32269, 1, 13);
      int var2 = A();
      wMem(CLOCK_MINUTES, var2, 32269);
      pc(32272, 1, 17);
      push(32275);
      int var3 = SP();
      drainAllPlayersEveryHalfMinute();
      if(!returned(var3)) {
         ;
      }
   }

   // $7E13: tramo del reloj: pasa los minutos a texto (CLOCK_TEXT + 1; la decena en CLOCK_TEXT la escribe el tramo siguiente, $7E23).
   // @abstraccion Marcador
   public void formatClockMinutes() {
      pc(32275, 1, 13);
      A(mem(CLOCK_MINUTES, 32275));
      pc(32278, 1, 17);
      push(32281);
      int var1 = SP();
      byteToTwoDigits();
      if(!returned(var1)) {
         pc(32281, 1, 13);
         int var2 = A();
         wMem(CLOCK_TEXT + 1, var2, 32281);
         pc(32284, 1, 4);
         A(E());
         pc(32285, 1, 7);
         int var3 = A();
         alu("cp", var3, 48);
      }
   }

   // $7E23: tramo del reloj: escribe la decena de minutos y pasa los segundos a texto (CLOCK_TEXT + 3 y + 4).
   // @abstraccion Marcador
   public void formatClockSeconds() {
      pc(32291, 1, 13);
      int var1 = A();
      wMem(CLOCK_TEXT, var1, 32291);
      pc(32294, 1, 13);
      A(mem(CLOCK_SECONDS, 32294));
      pc(32297, 1, 17);
      push(32300);
      int var2 = SP();
      byteToTwoDigits();
      if(!returned(var2)) {
         pc(32300, 1, 13);
         int var3 = A();
         wMem(CLOCK_TEXT + 4, var3, 32300);
         pc(32303, 1, 4);
         A(E());
         pc(32304, 1, 13);
         int var4 = A();
         wMem(CLOCK_TEXT + 3, var4, 32304);
         pc(32307, 1, 13);
         int var5 = A();
         wMem(SCRATCH_VALUE, var5, 32307);
      }
   }

   // $7E36: si el texto del reloj cambio lo dibuja (drawClock); despues vuelve al planificador.
   // @abstraccion Marcador
   public void testClockTextChanged() {
      pc(32310, 1, 13);
      A(mem(SCRATCH_VALUE, 32310));
      pc(32313, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $7E3C: tramo del reloj: escribe los 5 caracteres de CLOCK_TEXT ("mm:ss") en $4081.
   // Evidencia: CLOCK_SECONDS toma 60 valores y tiene 253 escrituras en r4.
   // @abstraccion Marcador
   public void drawClock() {
      pc(32316, 1, 10);
      DE(CLOCK_TEXT);
      pc(32319, 1, 7);
      B(5);
      pc(32321, 1, 10);
      HL(16513);
      pc(32324, 1, 17);
      push(32327);
      int var1 = SP();
      drawText();
      if(!returned(var1)) {
         ;
      }
   }

   // $7E4A: marcador de un equipo (A = 0 o 1): si SCORE + A cambio respecto de la copia en pantalla (SCORE_SHOWN + A), la actualiza, escribe los dos digitos en SCORE_TEXT (+0 o +3; el cero a la izquierda queda como espacio del lado de afuera) y marca $9276 = 1.
   // Evidencia: SCORE ($9253) lo escribe $B8F3 y $9254 $B9DC (4 y 8 escrituras en r4).
   // @abstraccion Marcador
   public void updateScoreDigits() {
      pc(32330, 1, 4);
      C(A());
      pc(32331, 1, 10);
      HL(SCORE);
      pc(32334, 1, 4);
      int var1 = C();
      C(alu("dec", var1));
      pc(32335, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         pc(32337, 1, 6);
         HL(inc16(HL()));
      }

      pc(32338, 1, 4);
      int var2 = C();
      C(alu("inc", var2));
      pc(32339, 1, 7);
      A(mem(HL(), 32339));
      pc(32340, 1, 6);
      HL(inc16(HL()));
      pc(32341, 1, 6);
      HL(inc16(HL()));
      pc(32342, 1, 7);
      int var3 = mem(HL(), 32342);
      int var4 = A();
      alu("cp", var4, var3);
      pc(32343, 1, 5);
      if(flag(64, false)) {
         tstates(6);
      } else {
         pc(32344, 1, 7);
         int var5 = A();
         wMem(HL(), var5, 32344);
         pc(32345, 1, 11);
         push(AF());
         pc(32346, 1, 7);
         A(1);
         pc(32348, 1, 13);
         int var6 = A();
         wMem(SCRATCH_VALUE, var6, 32348);
         pc(32351, 1, 4);
         A(C());
         pc(32352, 1, 4);
         int var7 = A();
         A(alu("rlca", var7));
         pc(32353, 1, 4);
         int var8 = C();
         int var9 = A();
         A(alu("add", var9, var8));
         pc(32354, 1, 4);
         E(A());
         pc(32355, 1, 7);
         D(0);
         pc(32357, 1, 10);
         HL(SCORE_TEXT);
         pc(32360, 1, 11);
         int var10 = DE();
         int var11 = HL();
         HL(alu("add16", var11, var10));
         pc(32361, 1, 10);
         AF(pop());
         pc(32362, 1, 17);
         push(32365);
         int var12 = SP();
         byteToTwoDigits();
         if(!returned(var12)) {
            pc(32365, 1, 4);
            D(A());
            pc(32366, 1, 4);
            A(E());
            pc(32367, 1, 7);
            int var13 = A();
            alu("cp", var13, 48);
            pc(32369, 1, 7);
            if(flag(64, false)) {
               tstates(5);
               pc(32375, 1, 7);
               A(32);
               pc(32377, 1, 4);
               int var16 = C();
               C(alu("dec", var16));
               pc(32378, 1, 7);
               if(!flag(64, true)) {
                  pc(32380, 1, 7);
                  int var17 = D();
                  wMem(HL(), var17, 32380);
                  pc(32381, 1, 6);
                  HL(inc16(HL()));
                  pc(32382, 1, 7);
                  int var18 = A();
                  wMem(HL(), var18, 32382);
                  pc(32383, 1, 10);
                  return;
               }

               tstates(5);
            }

            pc(32371, 1, 7);
            int var14 = A();
            wMem(HL(), var14, 32371);
            pc(32372, 1, 6);
            HL(inc16(HL()));
            pc(32373, 1, 7);
            int var15 = D();
            wMem(HL(), var15, 32373);
            pc(32374, 1, 10);
         }
      }
   }

   // $7FF4: entrada de la tabla de saltos de $7FF4 (JP $A939): es por donde el menu lee el control de un jugador.
   // Evidencia: su unico cuerpo es la llamada a $A939; 153209 corridas, todas desde el menu ($5ECD).
   // @abstraccion Control
   public void readControlsVector() {
      pc(32756, 1, 10);
      readControls();
   }

   // $7FF7: vector de la tabla de saltos: JP $93BD, que pone A = 0 (partido nuevo) y entra en callMatchFromMenu. El menu lo llama con CALL $162C (JP (HL) de la ROM).
   // @abstraccion Partido
   public void newMatchVector() {
      pc(32759, 1, 10);
      pc(37821, 1, 7);
      A(0);
      pc(37823, 1, 12);
      callMatchFromMenu();
      if(!unwinding()) {
         ;
      }
   }

   // $7FFA: vector de la tabla de saltos: JP $93C1, que pone A = 1 (reanudar el partido que se dejo con T) y entra en callMatchFromMenu.
   // Evidencia: el menu ($6DDE) lo elige cuando el bit 0 de $5C31 dice que hay un partido empezado.
   // @abstraccion Partido
   public void resumeMatchVector() {
      pc(32762, 1, 10);
      pc(37825, 1, 7);
      A(1);
      callMatchFromMenu();
      if(!unwinding()) {
         ;
      }
   }

   // $93C3: el partido es una subrutina del menu: saca la direccion de retorno a MENU_RETURN_ADDRESS, guarda la pila del menu en MENU_SAVED_SP y sigue en matchMainLoop. A = 0 partido nuevo, distinto de 0 reanudar.
   // Vuelve por leaveMatch con E = resultado (0xFF se apreto T, 0 termino el partido, 1 pausa mas B con la pelota parada) y BC = SCORE.
   // @abstraccion Partido
   public void callMatchFromMenu() {
      pc(37827, 1, 10);
      HL(pop());
      pc(37828, 1, 16);
      int var1 = HL();
      wMem16(MENU_RETURN_ADDRESS, var1, 37828);
      pc(37831, 2, 20);
      int var2 = SP();
      wMem16(MENU_SAVED_SP, var2, 37831);
      matchMainLoop();
      if(!unwinding()) {
         ;
      }
   }

   // $93CB: el partido entero visto desde el bucle principal: DI, enterMatch (pantalla y variables), EI y el planificador de 8 tareas ($94AA), que no vuelve hasta leaveMatch.
   // El metodo es gigante porque las tareas terminan con JP $94AA (no son llamadas): todas quedaron dentro de este cuerpo, con sus piezas $93CB_n.
   // Tareas (TASK_ADDRESSES, periodo en ticks de TASK_TIMING): 0 $AB5A orden de dibujo (12); 1 $AE63 toma y disputa de la pelota (3); 2 $B0E8 a quien se manda a la pelota (3, IA); 3 $C25E cartel de abajo (12);
   // 4 $DE30 marcador, reloj y teclas de pausa (9); 5 $ABBC plantel: entrada y reciclado de entidades (3); 6 $B3C4 jugador en turno: arbitro de la pelota afuera, roles y estado de cada jugador (0 = siempre); 7 $BF2B choques y paso del arbitro (6).
   // Evidencia: 3 corridas en r4 (3 partidos, los tres abandonados con T: QUIT_REQUESTED pasa a 0x10 en los cuadros 19684, 37102 y 55110).
   // @abstraccion Planificador
   public void matchMainLoop() {
      boolean entry5 = false;
      byte entry4 = 0;
      byte entry3 = 0;
      byte entry2 = 0;
      byte entry = 0;
      int[] shared = new int[3];
      Object[] sharedReferences = new Object[0];
      boolean var217 = false;
      shared[2] = 0;
      byte var215 = 0;
      byte var214 = 0;
      shared[0] = SP();
      shared[1] = shared[0];

      label1921:
      while(true) {
         switch($93CB_33(shared, sharedReferences)) {
         case 0:
         default:
            while(true) {
               while(true) {
                  label1886:
                  while(true) {
                     label1880:
                     while(true) {
                        label1858:
                        while(true) {
                           label1926: {
                              label1854: {
                                 label1853: {
                                    label1850: {
                                          label1845:
                                          while(true) {
                                             label1843:
                                             while(true) {
                                                // planificador: una vuelta por tarea; cada tarea termina saltando aca
                                                pc(38058, 1, 13);
                                                A(mem(QUIT_REQUESTED, 38058));
                                                testQuitRequested();
                                                pc(38064, 1, 10);
                                                if(flag(64, true)) {
                                                   var214 = 1;
                                                   break;
                                                }

                                                label1804: {
                                                      label1931: {
                                                         label1778:
                                                         switch($93CB_37(shared, sharedReferences)) {
                                                         case 0:
                                                         default:
                                                            entry = 1;
                                                            break label1843;
                                                         case 1:
                                                            return;
                                                         case 2:
                                                            continue;
                                                         case 3:
                                                            switch($93CB_35(shared, sharedReferences)) {
                                                            case 0:
                                                            default:
                                                               entry = 17;
                                                               break label1843;
                                                            case 1:
                                                               return;
                                                            case 2:
                                                               pc(32201, 1, 7);
                                                               if(flag(64, false)) {
                                                                  tstates(5);
                                                               } else {
                                                                  drawScore();
                                                               }

                                                               testClockRunning();
                                                               pc(32219, 1, 7);
                                                               if(flag(1, false)) {
                                                                  tstates(5);
                                                               } else {
                                                                  testSecondElapsed();
                                                                  pc(32231, 1, 7);
                                                                  if(flag(1, false)) {
                                                                     tstates(5);
                                                                     break label1858;
                                                                  }

                                                                  switch($93CB_52(shared, sharedReferences)) {
                                                                  case 0:
                                                                  default:
                                                                     break label1854;
                                                                  case 1:
                                                                     return;
                                                                  case 2:
                                                                     break label1858;
                                                                  case 3:
                                                                  }
                                                               }
                                                               break label1850;
                                                            case 3:
                                                               pc(32162, 1, 7);
                                                               if(flag(1, true)) {
                                                                  tstates(5);
                                                               } else {
                                                                  testVKey();
                                                                  pc(32171, 1, 7);
                                                                  if(flag(64, true)) {
                                                                     tstates(5);
                                                                  } else {
                                                                     skipClockToEndOfHalf();
                                                                  }
                                                               }
                                                               break label1850;
                                                            case 4:
                                                               break label1886;
                                                            case 5:
                                                               var214 = 1;
                                                               break label1843;
                                                            }
                                                         case 4:
                                                            switch($93CB_47(shared, sharedReferences)) {
                                                            case 0:
                                                            default:
                                                               break label1843;
                                                            case 1:
                                                               return;
                                                            case 2:
                                                               continue;
                                                            }
                                                         case 6:
                                                            // tarea 2 (periodo 3): a quien se manda a la pelota (IA, fase 4h)
                                                            // tarea 2 (periodo 3): ordenes del disparo sin pelota (barrida, salto, cambio de jugador) y mando al poseedor
                                                            pc(45288, 2, 14);
                                                            IY(37729);
                                                            beginOrderScan();

                                                            label1776:
                                                            while(true) {
                                                               label1774:
                                                               while(true) {
                                                                  resetSwitchSearch();
                                                                  pc(45312, 1, 7);
                                                                  if(flag(64, true)) {
                                                                     tstates(5);
                                                                  } else {
                                                                     testEntityOrderPending();
                                                                     pc(45325, 1, 10);
                                                                     if(flag(128, false)) {
                                                                        testOrderEntityOwnsBall();
                                                                        break;
                                                                     }

                                                                     checkHumanLeftCamera();
                                                                     switch($93CB_25(shared, sharedReferences)) {
                                                                     case 0:
                                                                     default:
                                                                        break label1776;
                                                                     case 1:
                                                                        return;
                                                                     case 3:
                                                                        testSwitchCandidateChosen();
                                                                        pc(45697, 1, 10);
                                                                        if(flag(128, false)) {
                                                                           break;
                                                                        }

                                                                        loadSwitchCandidate();
                                                                        transferHumanControl();
                                                                     case 2:
                                                                        pc(45723, 1, 10);
                                                                     }
                                                                  }

                                                                  pc(45331, 1, 7);
                                                                  A(0);

                                                                  while(true) {
                                                                     switch($93CB_32(shared, sharedReferences)) {
                                                                     case 0:
                                                                     default:
                                                                        break label1774;
                                                                     case 1:
                                                                        return;
                                                                     case 2:
                                                                        continue label1774;
                                                                     case 3:
                                                                        pc(45723, 1, 10);
                                                                        pc(45331, 1, 7);
                                                                        A(0);
                                                                        break;
                                                                     case 4:
                                                                        continue label1843;
                                                                     }
                                                                  }
                                                               }

                                                               label1747:
                                                               while(true) {
                                                                  label2081: {
                                                                     switch($93CB_12(shared, sharedReferences)) {
                                                                     case 0:
                                                                     default:
                                                                        label1730:
                                                                        while(true) {
                                                                           scanSwitchCandidates();
                                                                           pc(45547, 1, 7);
                                                                           if(flag(64, false)) {
                                                                              tstates(5);
                                                                           } else {
                                                                              testSwitchCandidateEntity();
                                                                              pc(45557, 1, 7);
                                                                              if(flag(1, true)) {
                                                                                 tstates(5);
                                                                                 testCandidateOnCamera();
                                                                                 switch($93CB_18(shared, sharedReferences)) {
                                                                                 case 0:
                                                                                 default:
                                                                                    break label1730;
                                                                                 case 1:
                                                                                    return;
                                                                                 case 2:
                                                                                 }
                                                                              }
                                                                           }

                                                                           pc(45559, 1, 8);
                                                                           B(B() - 1 & 255);
                                                                           if(B() == 0) {
                                                                              pc(45561, 1, 10);
                                                                              testSwitchCandidateChosen();
                                                                              break;
                                                                           }

                                                                           tstates(5);
                                                                        }

                                                                        pc(45697, 1, 10);
                                                                        if(!flag(128, false)) {
                                                                           loadSwitchCandidate();
                                                                           transferHumanControl();
                                                                           pc(45723, 1, 10);
                                                                        }
                                                                        break;
                                                                     case 1:
                                                                        return;
                                                                     case 2:
                                                                        break;
                                                                     case 3:
                                                                        break label2081;
                                                                     }

                                                                     pc(45331, 1, 7);
                                                                     A(0);
                                                                  }

                                                                  while(true) {
                                                                     switch($93CB_32(shared, sharedReferences)) {
                                                                     case 0:
                                                                     default:
                                                                        continue label1747;
                                                                     case 1:
                                                                        return;
                                                                     case 2:
                                                                        continue label1776;
                                                                     case 3:
                                                                        pc(45723, 1, 10);
                                                                        pc(45331, 1, 7);
                                                                        A(0);
                                                                        break;
                                                                     case 4:
                                                                        continue label1843;
                                                                     }
                                                                  }
                                                               }
                                                            }
                                                         case 5:
                                                            // tarea 6 (siempre): jugador en turno (ROUND_ROBIN_ENTITY)
                                                            // tarea 6: el jugador en turno. Fuera del juego (MATCH_STATE sin bit 7) le da un destino fijo; en juego sigue en $C41C
                                                            pc(46020, 1, 13);
                                                            A(mem(ROUND_ROBIN_ENTITY, 46020));
                                                            testTurnEntityLeftPitch();
                                                            pc(46031, 1, 7);
                                                            if(!flag(1, true)) {
                                                               stopEntityOffPitch();
                                                               pc(46045, 1, 7);
                                                               if(flag(64, true)) {
                                                                  tstates(5);
                                                               } else {
                                                                  switch($93CB_16(shared, sharedReferences)) {
                                                                  case 0:
                                                                  default:
                                                                     break label1880;
                                                                  case 1:
                                                                     return;
                                                                  case 2:
                                                                  }
                                                               }
                                                               break label1853;
                                                            }

                                                            tstates(5);
                                                            switch($93CB_24(shared, sharedReferences)) {
                                                            case 0:
                                                            default:
                                                               break label1804;
                                                            case 1:
                                                               return;
                                                            case 2:
                                                               break label1853;
                                                            case 3:
                                                               break label1778;
                                                            case 4:
                                                               switch($93CB_21(shared, sharedReferences)) {
                                                               default:
                                                                  return;
                                                               case 2:
                                                                  break label1804;
                                                               case 3:
                                                                  entry = 2;
                                                                  break label1843;
                                                               case 4:
                                                                  break label1931;
                                                               case 5:
                                                                  entry = 3;
                                                                  break label1843;
                                                               }
                                                            }
                                                         case 7:
                                                            switch($93CB_14(shared, sharedReferences)) {
                                                            case 0:
                                                            default:
                                                               break label1926;
                                                            case 1:
                                                               return;
                                                            case 2:
                                                               continue;
                                                            case 3:
                                                               var214 = 8;
                                                               break label1843;
                                                            case 4:
                                                               var214 = 8;
                                                               break label1843;
                                                            case 5:
                                                               var214 = 8;
                                                               break label1843;
                                                            }
                                                         case 8:
                                                            entry = 7;
                                                            break label1843;
                                                         case 9:
                                                            break label1926;
                                                         case 10:
                                                            switch($93CB_8(shared, sharedReferences)) {
                                                            case 0:
                                                            default:
                                                               break label1778;
                                                            case 1:
                                                               return;
                                                            case 2:
                                                               continue;
                                                            }
                                                         case 11:
                                                            var214 = 8;
                                                            break label1843;
                                                         }

                                                         pc(50208, 1, 7);
                                                         if(flag(64, true)) {
                                                            tstates(5);
                                                         } else {
                                                            testKeeperWhileInPlay();
                                                         }

                                                         label1690: {
                                                            label1689: {
                                                               loadLastTouchSide();
                                                               pc(50230, 1, 7);
                                                               if(flag(64, true)) {
                                                                  tstates(5);
                                                               } else {
                                                                  testRefereeTick();
                                                                  pc(50237, 1, 7);
                                                                  if(flag(64, false)) {
                                                                     tstates(5);
                                                                  } else {
                                                                     testBallJustOut();
                                                                     pc(50243, 1, 10);
                                                                     if(flag(1, true)) {
                                                                        break label1689;
                                                                     }
                                                                  }
                                                               }

                                                               clearStaleRestartRoles();
                                                               switch($93CB_5(shared, sharedReferences)) {
                                                               case 0:
                                                               default:
                                                                  entry5 = true;
                                                                  break label1690;
                                                               case 1:
                                                                  return;
                                                               case 2:
                                                                  var214 = 8;
                                                                  break label1843;
                                                               case 3:
                                                                  break;
                                                               case 4:
                                                                  continue;
                                                               }
                                                            }

                                                            beginTurnEntity();
                                                         }

                                                         label1673:
                                                         while(true) {
                                                            if(entry5) {
                                                               entry5 = false;
                                                            } else {
                                                               loadTurnEntity();
                                                            }

                                                            label1936: {
                                                               label1669: {
                                                                  pc(50823, 1, 7);
                                                                  if(flag(64, true)) {
                                                                     tstates(5);
                                                                     int decision = ai.decides();
                                                                     if(decision == 0xC760) {
                                                                        break label1673;
                                                                     }
                                                                     if(drive(decision) == 0xB42A) {
                                                                        break label1853;
                                                                     }
                                                                  } else {
                                                                     testHumanActsInRestart();
                                                                     pc(50830, 1, 7);
                                                                     if(flag(1, false)) {
                                                                        tstates(5);
                                                                     } else {
                                                                        label1666: {
                                                                           pc(50832, 1, 7);
                                                                           int var84 = A();
                                                                           alu("cp", var84, 200);
                                                                           pc(50834, 1, 7);
                                                                           if(flag(1, true)) {
                                                                              tstates(5);
                                                                              switch($93CB_42(shared, sharedReferences)) {
                                                                              case 0:
                                                                              default:
                                                                                 break label1669;
                                                                              case 1:
                                                                                 return;
                                                                              case 2:
                                                                                 break label1936;
                                                                              case 3:
                                                                                 break;
                                                                              case 4:
                                                                                 break label1666;
                                                                              }
                                                                           }

                                                                           testHumanOnDefendingSide();
                                                                           pc(50842, 1, 10);
                                                                           if(!flag(128, true)) {
                                                                              break label1936;
                                                                           }
                                                                        }
                                                                     }
                                                                  }

                                                                  skipToNextTurnEntity();
                                                               }

                                                               pc(50864, 1, 10);
                                                               if(!flag(128, true)) {
                                                                  wrapTurnEntity();
                                                               }

                                                               storeTurnEntity();
                                                               continue;
                                                            }

                                                            pc(50845, 1, 10);
                                                            break;
                                                         }

                                                         ai.dispatch();
                                                         break label1853;
                                                      }

                                                      switch($93CB_11(shared, sharedReferences)) {
                                                      case 0:
                                                      default:
                                                         break;
                                                      case 1:
                                                         return;
                                                      case 2:
                                                         break label1853;
                                                      case 3:
                                                         entry = 6;
                                                         break label1843;
                                                      case 4:
                                                         entry = 3;
                                                         break label1843;
                                                      }

                                                      ai.conclude(new Keeper(this, IY()).holdBall());
                                                      break label1853;


                                                   // ENTITY_STATE 9: corre a patear el saque de arco

                                                }

                                                targetFormationPosition();
                                                entry = 2;
                                                break;


                                             }

                                             while(true) {
                                                do {
                                                   while(true) {
                                                      while(true) {
                                                         while(true) {
                                                            while(true) {
                                                               while(true) {
                                                                  while(true) {
                                                                     while(true) {
                                                                        while(true) {
                                                                           while(true) {
                                                                              label1323:
                                                                              while(true) {
                                                                                 switch(entry) {
                                                                                 case 1:
                                                                                    entry = 0;
                                                                                    entry2 = 1;
                                                                                    break;
                                                                                 case 2:
                                                                                    entry = 0;
                                                                                    entry2 = 2;
                                                                                    break;
                                                                                 case 3:
                                                                                    entry = 0;
                                                                                    entry2 = 3;
                                                                                    break;
                                                                                 case 6:
                                                                                    entry = 0;
                                                                                    entry2 = 6;
                                                                                    break;
                                                                                 case 7:
                                                                                    entry = 0;
                                                                                    break;
                                                                                 case 17:
                                                                                    entry = 0;
                                                                                    entry2 = 17;
                                                                                    break;
                                                                                 default:
                                                                                    label1320: {
                                                                                       switch(var214) {
                                                                                       case 1:
                                                                                          var214 = 0;
                                                                                          var215 = 1;
                                                                                          entry2 = 7;
                                                                                          break label1320;
                                                                                       case 2:
                                                                                          var214 = 0;
                                                                                          entry2 = 7;
                                                                                          break label1320;
                                                                                       case 8:
                                                                                          var214 = 0;
                                                                                          var215 = 4;
                                                                                          entry2 = 7;
                                                                                          break label1320;
                                                                                       default:
                                                                                          throw new IllegalStateException("la tarea 1 corre en Match.contestBall");
                                                                                       }


                                                                                    }
                                                                                 }

                                                                                 label1295:
                                                                                 while(true) {
                                                                                    switch(entry2) {
                                                                                    case 1:
                                                                                       entry2 = 0;
                                                                                       entry3 = 1;
                                                                                       break;
                                                                                    case 2:
                                                                                       entry2 = 0;
                                                                                       entry3 = 2;
                                                                                       break;
                                                                                    case 3:
                                                                                       entry2 = 0;
                                                                                       entry3 = 3;
                                                                                       break;
                                                                                    case 6:
                                                                                       entry2 = 0;
                                                                                       entry3 = 6;
                                                                                       break;
                                                                                    case 7:
                                                                                       entry2 = 0;
                                                                                       entry3 = 7;
                                                                                       break;
                                                                                    case 17:
                                                                                       entry2 = 0;
                                                                                       entry3 = 16;
                                                                                       break;
                                                                                    default:
                                                                                       match.collisions();
                                                                                       var214 = 2;
                                                                                       continue label1323;
                                                                                    }

                                                                                    while(true) {
                                                                                       switch(entry3) {
                                                                                       case 1:
                                                                                          entry3 = 0;
                                                                                          pc(38222, 1, 4);
                                                                                          if(HL() != 28174) {
                                                                                             return;
                                                                                          }

                                                                                          unwind(28174);
                                                                                          shared[1] = shared[0];
                                                                                          shared[2] = 1;
                                                                                          break;
                                                                                       case 2:
                                                                                          entry3 = 0;
                                                                                          entry4 = 1;
                                                                                          break;
                                                                                       case 3:
                                                                                          entry3 = 0;
                                                                                          entry4 = 2;
                                                                                          break;
                                                                                       case 6:
                                                                                          entry3 = 0;
                                                                                          entry4 = 5;
                                                                                          break;
                                                                                       case 7:
                                                                                          entry3 = 0;
                                                                                          entry4 = 6;
                                                                                          break;
                                                                                       case 16:
                                                                                          entry3 = 0;
                                                                                          entry4 = 16;
                                                                                          break;
                                                                                       default:
                                                                                          drive(ai.support(A()));
                                                                                          break label1853;
                                                                                       }

                                                                                       while(true) {
                                                                                          while(true) {
                                                                                             while(true) {
                                                                                                while(true) {
                                                                                                   while(true) {
                                                                                                      label1227:
                                                                                                      while(true) {
                                                                                                         label1225: {
                                                                                                            label1948: {
                                                                                                               label2086: {
                                                                                                                  label1212: {
                                                                                                                     label1206: {
                                                                                                                        label2090: {
                                                                                                                           label2091: {
                                                                                                                              switch(entry4) {
                                                                                                                              case 1:
                                                                                                                                 entry4 = 0;
                                                                                                                                 break label1206;
                                                                                                                              case 2:
                                                                                                                                 entry4 = 0;
                                                                                                                                 break label1212;
                                                                                                                              case 5:
                                                                                                                                 entry4 = 0;
                                                                                                                                 break label2086;
                                                                                                                              case 6:
                                                                                                                                 entry4 = 0;
                                                                                                                                 break label1948;
                                                                                                                              case 16:
                                                                                                                                 entry4 = 0;
                                                                                                                                 break;
                                                                                                                              default:
                                                                                                                                 if(shared[2] != 0) {
                                                                                                                                    shared[2] = 0;
                                                                                                                                    break;
                                                                                                                                 }
                                                                                                                                 drive(ai.mark(A()));
                                                                                                                                 break label1853;
                                                                                                                              }

                                                                                                                              switch($93CB_53(shared, sharedReferences)) {
                                                                                                                              case 0:
                                                                                                                              default:
                                                                                                                                 var214 = 1;
                                                                                                                                 continue label1323;
                                                                                                                              case 1:
                                                                                                                                 return;
                                                                                                                              case 5:
                                                                                                                                 break label2091;
                                                                                                                              case 6:
                                                                                                                                 break;
                                                                                                                              case 7:
                                                                                                                                 pc(52501, 1, 13);
                                                                                                                                 A(mem(POSSESSION_LEADER, 52501));
                                                                                                                                 pc(52504, 1, 10);
                                                                                                                                 continue;
                                                                                                                              }

                                                                                                                              pc(51311, 1, 10);
                                                                                                                              break label2090;


                                                                                                                           }

                                                                                                                           ai.markTarget();
                                                                                                                           break label1206;
                                                                                                                        }

                                                                                                                        drive(ai.place());
                                                                                                                        break label1853;



                                                                                                                     }

                                                                                                                     drive(0xB4AF);
                                                                                                                     break label1853;



                                                                                                                  }

                                                                                                                  drive(0xB4B2);
                                                                                                                  break label1853;


                                                                                                               }

                                                                                                               new Driver(this).drive(0xB521);
                                                                                                               break label1853;


                                                                                                            }

                                                                                                            switch(var215) {
                                                                                                            case 1:
                                                                                                               var215 = 0;
                                                                                                               break label1227;
                                                                                                            case 4:
                                                                                                               var215 = 0;
                                                                                                               shared[2] = 1;
                                                                                                               continue;
                                                                                                            default:
                                                                                                               refereeStep();
                                                                                                               break label1225;
                                                                                                            }
                                                                                                         }

                                                                                                         switch($93CB_1(shared, sharedReferences)) {
                                                                                                         case 0:
                                                                                                         default:
                                                                                                            continue label1295;
                                                                                                         case 1:
                                                                                                            return;
                                                                                                         case 2:
                                                                                                            continue label1845;
                                                                                                         case 3:
                                                                                                            shared[2] = 1;
                                                                                                            break;
                                                                                                         case 4:
                                                                                                            shared[2] = 1;
                                                                                                            break;
                                                                                                         case 5:
                                                                                                            break label1227;
                                                                                                         case 6:
                                                                                                            continue label1921;
                                                                                                         }
                                                                                                      }

                                                                                                      leaveMatch();
                                                                                                      if(unwinding()) {
                                                                                                         shared[1] = shared[0];
                                                                                                         shared[2] = 1;
                                                                                                      } else {
                                                                                                         pc(38222, 1, 4);
                                                                                                         if(HL() != 28174) {
                                                                                                            return;
                                                                                                         }

                                                                                                         unwind(28174);
                                                                                                         shared[1] = shared[0];
                                                                                                         shared[2] = 1;
                                                                                                      }
                                                                                                   }
                                                                                                }
                                                                                             }
                                                                                          }
                                                                                       }
                                                                                    }
                                                                                 }
                                                                              }










                                                                           }
                                                                        }

                                                                     }
                                                                  }

                                                               }


                                                            }

                                                         }

                                                      }
                                                   }

                                                } while(flag(128, true));

                                             }
                                          }



                                    }

                                    formatClockMinutes();
                                    break label1854;


                                 }

                                 advanceRoundRobin();
                                 break label1880;
                              }

                              pc(32287, 1, 7);
                              if(flag(64, true)) {
                                 tstates(5);
                              } else {
                                 pc(32289, 1, 7);
                                 A(32);
                              }

                              formatClockSeconds();
                              break;
                           }

                           switch($93CB_4(shared, sharedReferences)) {
                           case 1:
                              return;
                           case 2:
                              break;
                           case 3:
                              testFormationRightOfCamera();
                              pc(44421, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                              } else {
                                 label758: {
                                    label757: {
                                       testFormationInLeftHalfOfWindow();
                                       pc(44429, 1, 7);
                                       if(flag(1, true)) {
                                          tstates(5);
                                       } else {
                                          testLeftEdgeInsidePitch();
                                          pc(44447, 1, 7);
                                          if(!flag(1, false)) {
                                             break label757;
                                          }

                                          tstates(5);
                                       }

                                       while(true) {
                                          testRightEdgeInsidePitch();
                                          pc(44475, 1, 7);
                                          if(!flag(1, false)) {
                                             placeAtRightCameraEdge();
                                             break label758;
                                          }

                                          tstates(5);
                                          testLeftEdgeInsidePitch();
                                          pc(44447, 1, 7);
                                          if(!flag(1, false)) {
                                             break;
                                          }

                                          tstates(5);
                                       }
                                    }

                                    placeAtLeftCameraEdge();
                                 }
                              }
                           case 0:
                           default:
                              placeEntityAtFormationPosition();
                           }
                        }

                        testClockTextChanged();
                        pc(32314, 1, 7);
                        if(flag(64, false)) {
                           tstates(5);
                        } else {
                           drawClock();
                        }

                        pc(32327, 1, 10);
                     }

                     pc(46126, 1, 10);
                     if(!flag(128, true)) {
                        wrapRoundRobin();
                     }

                     pc(46135, 1, 10);
                  }

                  pc(56830, 1, 10);
                  if(!flag(128, false)) {
                     markFoulAtBall();
                  }
               }

            }
         case 1:
            return;
         }
      }
   }

   // $93CC: entrada al partido: pila en $0000, guarda I y IY del menu ($9544, $954B), arma la tabla de vectores IM 2 en $FE00 (257 bytes $FC -> salta a $FCFC -> ISR), borra los pixeles de pantalla, pinta los atributos y arma el marcador.
   // Marcador: fillAttributeRects con MATCH_ATTRIBUTE_RECTS (el color de la cancha sale de las opciones $7FE5/$7FE6 y se escribe en la lista, $DDD8), drawScoreboardBars, los textos "TIME" ($4062) y "HALF" ($409A), swapTeamBadges; invalida la copia del marcador ($9255-$9259 = 0xFF).
   // INCIERTO: lo que sigue al marcador (inicializacion de variables del partido), que no es de pantalla.
   // Evidencia: 3 corridas (3 partidos en r4), 6144 escrituras de pixel (el LDIR de borrado).
   // @abstraccion Partido
   public void enterMatch() {
      pc(37836, 1, 10);
      SP(0);
      pc(37839, 1, 11);
      push(AF());
      pc(37840, 2, 9);
      A(ldAI());
      pc(37842, 1, 13);
      int var1 = A();
      wMem(38212, var1, 37842);
      pc(37845, 2, 20);
      int var2 = IY();
      wMem16(38219, var2, 37845);
      pc(37849, 1, 10);
      HL(65024);
      pc(37852, 1, 10);
      wMem(HL(), 252, 37852);
      pc(37854, 1, 10);
      DE(65025);
      pc(37857, 1, 10);
      BC(256);
      pc(37860, 2, 21);
      ldir(37860);
      pc(37862, 1, 7);
      A(254);
      pc(37864, 2, 9);
      I(A());
      pc(37866, 2, 8);
      im(2);
      pc(37868, 1, 10);
      HL(16384);
      pc(37871, 1, 10);
      wMem(HL(), 0, 37871);
      pc(37873, 1, 10);
      DE(16385);
      pc(37876, 1, 10);
      BC(2047);
      pc(37879, 2, 21);
      ldir(37879);
      pc(37881, 1, 13);
      A(mem(OPTION_PITCH_PAPER, 37881));
      pc(37884, 1, 4);
      int var3 = A();
      A(alu("rlca", var3));
      pc(37885, 1, 4);
      int var4 = A();
      A(alu("rlca", var4));
      pc(37886, 1, 4);
      int var5 = A();
      A(alu("rlca", var5));
      pc(37887, 1, 4);
      E(A());
      pc(37888, 1, 13);
      A(mem(OPTION_PITCH_INK, 37888));
      pc(37891, 1, 4);
      int var6 = E();
      int var7 = A();
      A(alu("or", var7, var6));
      pc(37892, 1, 13);
      int var8 = A();
      wMem(56792, var8, 37892);
      pc(37895, 1, 10);
      HL(MATCH_ATTRIBUTE_RECTS);
      pc(37898, 1, 17);
      push(37901);
      int var9 = SP();
      fillAttributeRects();
      if(!returned(var9)) {
         pc(37901, 1, 17);
         push(37904);
         int var10 = SP();
         drawScoreboardBars();
         if(!returned(var10)) {
            pc(37904, 1, 10);
            HL(16482);
            pc(37907, 1, 10);
            DE(49458);
            pc(37910, 1, 7);
            B(4);
            pc(37912, 1, 17);
            push(37915);
            int var11 = SP();
            drawText();
            if(!returned(var11)) {
               pc(37915, 1, 10);
               HL(16538);
               pc(37918, 1, 10);
               DE(49462);
               pc(37921, 1, 7);
               B(4);
               pc(37923, 1, 17);
               push(37926);
               int var12 = SP();
               drawText();
               if(!returned(var12)) {
                  pc(37926, 1, 17);
                  push(37929);
                  int var13 = SP();
                  swapTeamBadges();
                  if(!returned(var13)) {
                     pc(37929, 1, 7);
                     A(0);
                     pc(37931, 1, 13);
                     int var14 = A();
                     wMem(QUIT_REQUESTED, var14, 37931);
                     pc(37934, 1, 4);
                     int var15 = A();
                     A(alu("dec", var15));
                     pc(37935, 1, 13);
                     int var16 = A();
                     wMem(SCORE_SHOWN, var16, 37935);
                     pc(37938, 1, 13);
                     int var17 = A();
                     wMem(37462, var17, 37938);
                     pc(37941, 1, 13);
                     int var18 = A();
                     wMem(CLOCK_LAST_SECOND_TICK, var18, 37941);
                     pc(37944, 1, 13);
                     int var19 = A();
                     wMem(SHOWN_PLAYER_IDENTITIES, var19, 37944);
                     pc(37947, 1, 13);
                     int var20 = A();
                     wMem(SHOWN_PLAYER_IDENTITIES + 1, var20, 37947);
                     pc(37950, 1, 10);
                     DE(ENERGY_DRAIN_TABLE + 34);
                     pc(37953, 1, 13);
                     A(mem(OPTION_INDIVIDUAL_SKILLS, 37953));
                     pc(37956, 1, 4);
                     int var21 = A();
                     int var22 = A();
                     A(alu("and", var22, var21));
                  }
               }
            }
         }
      }
   }

   // $9447: con cansancio activado (OPTION_INDIVIDUAL_SKILLS distinto de 0): busca OPTION_HALF_LENGTH en la tabla $94FF-$950F para elegir el descuento de energia.
   // Tabla de duraciones $94FF: 0, 2 a 10, 15, 20, 25, 30, 35, 40 minutos; a cada una le toca una palabra de ENERGY_DRAIN_TABLE (640 para la mas corta, 14 para la mas larga). Sin cansancio el descuento es 0.
   // @abstraccion Plantel
   public void selectEnergyDrain() {
      pc(37959, 1, 13);
      A(mem(OPTION_HALF_LENGTH, 37959));
      pc(37962, 1, 10);
      HL(ENERGY_DRAIN_TABLE);
   }

   // $944D: bucle: retrocede en la tabla de duraciones (HL) y en la de descuentos (DE, de a 2) hasta la primera duracion que no supera la elegida.
   // @abstraccion Plantel
   public void scanHalfLengthTable() {
      pc(37965, 1, 6);
      HL(dec16(HL()));
      pc(37966, 1, 6);
      DE(dec16(DE()));
      pc(37967, 1, 6);
      DE(dec16(DE()));
      pc(37968, 1, 7);
      int var1 = mem(HL(), 37968);
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $9453: ENERGY_DRAIN = la palabra elegida; despues, con A distinto de 0 (reanudar) saltea el reinicio de variables.
   // @abstraccion Plantel
   public void storeEnergyDrain() {
      pc(37971, 1, 4);
      exHLDE();
      pc(37972, 1, 7);
      E(mem(HL(), 37972));
      pc(37973, 1, 6);
      HL(inc16(HL()));
      pc(37974, 1, 7);
      D(mem(HL(), 37974));
      pc(37975, 2, 20);
      int var1 = DE();
      wMem16(ENERGY_DRAIN, var1, 37975);
      pc(37979, 1, 10);
      AF(pop());
      pc(37980, 1, 4);
      int var2 = A();
      int var3 = A();
      A(alu("and", var3, var2));
   }

   // $945F: partido nuevo: pone en 0 los 0x150 bytes de variables desde QUIT_REQUESTED ($925C-$93AB), fase de salto 20 (en el suelo) para las 7 entidades, CAMERA_X = 246, BALL_OWNER = 0xFF, pelota al centro, HALF_MINUTES = OPTION_HALF_LENGTH y PLAYER_GOALS en 0.
   // Evidencia: 3 corridas; MATCH_STATE pasa a 0 en $9469 (cuadro 45024, el LDIR).
   // @abstraccion Partido
   public void resetMatchVariables() {
      pc(37983, 1, 10);
      HL(37468);
      pc(37986, 1, 10);
      DE(BALL_ROLL_FRAME);
      pc(37989, 1, 7);
      int var1 = A();
      wMem(HL(), var1, 37989);
      pc(37990, 1, 10);
      BC(335);
      pc(37993, 2, 21);
      ldir(37993);
      pc(37995, 1, 10);
      HL(37759);
      pc(37998, 1, 10);
      wMem(HL(), 20, 37998);
      pc(38000, 1, 10);
      DE(37760);
      pc(38003, 1, 7);
      C(6);
      pc(38005, 2, 21);
      ldir(38005);
      pc(38007, 1, 10);
      HL(246);
      pc(38010, 1, 16);
      int var2 = HL();
      camera.x(var2);
      pc(38013, 1, 7);
      A(255);
      pc(38015, 1, 13);
      int var3 = A();
      wMem(BALL_OWNER, var3, 38015);
      pc(38018, 1, 17);
      push(38021);
      int var4 = SP();
      resetBallToCentre();
      if(!returned(var4)) {
         pc(38021, 1, 13);
         A(mem(OPTION_HALF_LENGTH, 38021));
         pc(38024, 1, 13);
         int var5 = A();
         wMem(HALF_MINUTES, var5, 38024);
         pc(38027, 1, 7);
         A(0);
         pc(38029, 1, 10);
         HL(PLAYER_GOALS);
         pc(38032, 1, 7);
         B(22);
      }
   }

   // $9496: SCORE = 0 a 0.
   // @abstraccion Marcador
   public void clearScore() {
      pc(38038, 1, 13);
      int var1 = A();
      wMem(SCORE, var1, 38038);
      pc(38041, 1, 13);
      int var2 = A();
      wMem(37460, var2, 38041);
   }

   // $949C: dibuja los nombres de los equipos, ISR_PHASE = 0, OUT_RECHECK_COUNTDOWN = 10 y EI: desde aca corre la ISR del partido. Sigue el planificador.
   // @abstraccion Partido
   public void startMatchInterrupts() {
      pc(38044, 1, 17);
      push(38047);
      int var1 = SP();
      drawTeamNames();
      if(!returned(var1)) {
         pc(38047, 1, 7);
         A(0);
         pc(38049, 1, 13);
         int var2 = A();
         wMem(ISR_PHASE, var2, 38049);
         pc(38052, 1, 7);
         A(10);
         pc(38054, 1, 13);
         int var3 = A();
         wMem(OUT_RECHECK_COUNTDOWN, var3, 38054);
         pc(38057, 1, 4);
         ei();
      }
   }

   // $94AD: planificador, en cada vuelta: con QUIT_REQUESTED distinto de 0 (tecla T, la lee la ISR) sale por leaveMatch con E = 0xFF.
   // Evidencia: las 3 salidas de r4 fueron por aca (el menu siguio en $6E53).
   // @abstraccion Planificador
   public void testQuitRequested() {
      pc(38061, 1, 7);
      E(255);
      pc(38063, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $94B3: planificador: CURRENT_TASK = (CURRENT_TASK + 1) & 7; BC = indice * 2. Con PAUSE_STATE distinto de 0 no mira periodos: todas las tareas corren en cada vuelta.
   // @abstraccion Planificador
   public void selectNextTask() {
      pc(38067, 1, 13);
      A(mem(CURRENT_TASK, 38067));
      pc(38070, 1, 4);
      int var1 = A();
      A(alu("inc", var1));
      pc(38071, 1, 7);
      int var2 = A();
      A(alu("and", var2, 7));
      pc(38073, 1, 13);
      int var3 = A();
      wMem(CURRENT_TASK, var3, 38073);
      pc(38076, 1, 4);
      int var4 = A();
      A(alu("rlca", var4));
      pc(38077, 1, 4);
      C(A());
      pc(38078, 1, 7);
      B(0);
      pc(38080, 1, 13);
      A(mem(PAUSE_STATE, 38080));
      pc(38083, 1, 4);
      int var5 = A();
      int var6 = A();
      A(alu("and", var6, var5));
   }

   // $94C6: planificador: si TICKS - ultimo tick de la tarea es menor que su periodo, pasa a la tarea siguiente.
   // @abstraccion Planificador
   public void testTaskPeriodElapsed() {
      pc(38086, 1, 10);
      HL(TASK_TIMING);
      pc(38089, 1, 11);
      int var1 = BC();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(38090, 1, 13);
      A(mem(TICKS, 38090));
      pc(38093, 1, 7);
      int var3 = mem(HL(), 38093);
      int var4 = A();
      A(alu("sub", var4, var3));
      pc(38094, 1, 6);
      HL(inc16(HL()));
      pc(38095, 1, 7);
      int var5 = mem(HL(), 38095);
      int var6 = A();
      alu("cp", var6, var5);
   }

   // $94D2: planificador: ultimo tick de la tarea += periodo.
   // @abstraccion Planificador
   public void stampTaskRun() {
      pc(38098, 1, 7);
      A(mem(HL(), 38098));
      pc(38099, 1, 6);
      HL(dec16(HL()));
      pc(38100, 1, 7);
      int var1 = mem(HL(), 38100);
      int var2 = A();
      A(alu("add", var2, var1));
      pc(38101, 1, 7);
      int var3 = A();
      wMem(HL(), var3, 38101);
   }

   // $94D6: planificador: HL = TASK_ADDRESSES[tarea]; el JP (HL) que sigue entra a la tarea, que termina con JP $94AA.
   // @abstraccion Planificador
   public void loadTaskAddress() {
      pc(38102, 1, 10);
      HL(TASK_ADDRESSES);
      pc(38105, 1, 11);
      int var1 = BC();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(38106, 1, 7);
      E(mem(HL(), 38106));
      pc(38107, 1, 6);
      HL(inc16(HL()));
      pc(38108, 1, 7);
      D(mem(HL(), 38108));
      pc(38109, 1, 4);
      exHLDE();
   }

   // $9534: salida del partido al menu: DI, swapTeamBadges, recupera SP ($924B), HL ($9249), I, IM 1 e IY del menu, EI.
   // Evidencia: 3 corridas (cuadros 19685 a 55111).
   // @abstraccion Partido
   public void leaveMatch() {
      pc(38196, 1, 4);
      di();
      pc(38197, 1, 11);
      push(DE());
      pc(38198, 1, 11);
      push(BC());
      pc(38199, 1, 17);
      push(38202);
      int var1 = SP();
      swapTeamBadges();
      if(!returned(var1)) {
         pc(38202, 1, 10);
         BC(pop());
         pc(38203, 1, 10);
         DE(pop());
         pc(38204, 2, 20);
         SP(mem16(MENU_SAVED_SP, 38204));
         pc(38208, 1, 16);
         HL(mem16(MENU_RETURN_ADDRESS, 38208));
         pc(38211, 1, 7);
         A(mem(38212, 38211));
         pc(38213, 2, 9);
         I(A());
         pc(38215, 2, 8);
         im(1);
         pc(38217, 2, 14);
         IY(mem16(38219, 38217));
         pc(38221, 1, 4);
         ei();
      }
   }

   // $954F: sonido del partido, una pasada por interrupcion: descuenta los 6 canales activos de SOUND_CHANNELS y hace sonar SOLO el primero activo (el de indice mas bajo gana).
   // Recorre los contadores ($957F, $9581, ...): cada uno distinto de 0 se decrementa; D = contador del primero activo, indice = 6 - C. Salta por SOUND_HANDLERS al generador de ese canal:
   // canal 0 $958A tono corto (21 semiperiodos, retardo 15); canal 1 $958F el mismo tono con trino (retardo 16 en los ticks impares entre 7 y 24); canal 2 $95AC rafaga de ruido de D/2+1 bits (se apaga sola);
   // canal 3 $95B3 tono (20 semiperiodos, retardo 16) cortado por soundRhythmGate; canal 4 $95BC 28 bits de ruido cortados por el mismo ritmo; canal 5 $95A3 un golpe grave (2 semiperiodos, retardo 200) cuando el contador vale 2.
   // Todo el sonido se genera dentro de la ISR con bucles de espera: no hay sonido fuera de la interrupcion.
   // INCIERTO: a que evento del partido corresponde cada canal (ver SOUND_TRIGGERS). Fase 4c: el canal 5 es confirmado el golpe de la pelota: patada (lowKick, testBallAirborneAtKick), pique (triggerBounceSound), palo (markPostRebound), toque de un jugador (triggerTouchSound) y saque largo.
   // Evidencia: los 3 metodos que mueven el bit 4 del puerto 0xFE cuelgan de aca (toggleSpeaker 8271 cambios, outputNoiseBit 11743); lo llama finishMatchInterrupt si no hay pausa; tabla de saltos en $9572.
   // @abstraccion Sonido
   public void playSoundEffects() {
      pc(38223, 1, 7);
      B(6);
      pc(38225, 1, 7);
      C(0);
      pc(38227, 1, 10);
      HL(SOUND_CHANNELS + 1);

      while(true) {
         pc(38230, 1, 7);
         A(mem(HL(), 38230));
         pc(38231, 1, 4);
         int var1 = A();
         int var2 = A();
         A(alu("or", var2, var1));
         pc(38232, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(38234, 1, 11);
            int var3 = mem(HL(), 38234);
            int var4 = alu("dec", var3);
            wMem(HL(), var4, 38234);
            pc(38235, 1, 4);
            int var5 = C();
            C(alu("inc", var5));
            pc(38236, 1, 4);
            int var6 = C();
            C(alu("dec", var6));
            pc(38237, 1, 7);
            if(flag(64, true)) {
               tstates(5);
            } else {
               pc(38239, 1, 4);
               D(A());
               pc(38240, 1, 4);
               C(B());
            }
         }

         pc(38241, 1, 6);
         HL(inc16(HL()));
         pc(38242, 1, 6);
         HL(inc16(HL()));
         pc(38243, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(38245, 1, 4);
            A(C());
            pc(38246, 1, 4);
            int var7 = A();
            int var8 = A();
            A(alu("or", var8, var7));
            pc(38247, 1, 5);
            if(flag(64, false)) {
               tstates(6);
               return;
            }

            pc(38248, 1, 7);
            A(6);
            pc(38250, 1, 4);
            int var9 = C();
            int var10 = A();
            A(alu("sub", var10, var9));
            pc(38251, 1, 10);
            HL(SOUND_HANDLERS);
            pc(38254, 1, 17);
            push(38257);
            int var11 = SP();
            loadTableWord();
            if(returned(var11)) {
               return;
            }

            pc(38257, 1, 4);
            if(HL() != 38323) {
               if(HL() != 38307) {
                  if(HL() != 38282) {
                     label102: {
                        if(HL() != 38332) {
                           if(HL() != 38316) {
                              if(HL() != 38287) {
                                 jump(HL());
                                 if(unwinding()) {
                                    ;
                                 }

                                 return;
                              }

                              // canal 1: el mismo tono; con el contador entre 7 y 24 e impar el retardo pasa a 16 (trino)
                              pc(38287, 1, 10);
                              BC(5391);
                              pc(38290, 1, 4);
                              A(D());
                              pc(38291, 1, 7);
                              int var22 = A();
                              alu("cp", var22, 25);
                              pc(38293, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                              } else {
                                 pc(38295, 1, 7);
                                 int var23 = A();
                                 alu("cp", var23, 7);
                                 pc(38297, 1, 7);
                                 if(flag(1, false)) {
                                    tstates(5);
                                 } else {
                                    pc(38299, 2, 8);
                                    int var24 = D();
                                    bit(0, var24);
                                    pc(38301, 1, 7);
                                    if(flag(64, false)) {
                                       tstates(5);
                                    } else {
                                       pc(38303, 1, 7);
                                       C(16);
                                       pc(38305, 1, 12);
                                    }
                                 }
                              }
                              break label102;
                           }

                           // canal 2: rafaga de ruido de D/2 + 1 bits
                           pc(38316, 1, 4);
                           A(D());
                           pc(38317, 2, 8);
                           int var20 = A();
                           A(alu("srl", var20));
                           pc(38319, 1, 4);
                           int var21 = A();
                           A(alu("inc", var21));
                           pc(38320, 1, 4);
                           B(A());
                           pc(38321, 1, 12);
                        } else {
                           // canal 4: 28 bits de ruido si la compuerta ritmica da acarreo
                           pc(38332, 1, 17);
                           push(38335);
                           int var17 = SP();
                           soundRhythmGate();
                           if(returned(var17)) {
                              return;
                           }

                           pc(38335, 1, 5);
                           if(flag(1, true)) {
                              tstates(6);
                              return;
                           }

                           pc(38336, 1, 7);
                           B(28);
                        }

                        while(true) {
                           // bucle de ruido: B bits del generador al parlante
                           pc(38338, 1, 17);
                           push(38341);
                           int var18 = SP();
                           stepNoiseGenerator();
                           if(returned(var18)) {
                              return;
                           }

                           pc(38341, 1, 17);
                           push(38344);
                           int var19 = SP();
                           outputNoiseBit();
                           if(returned(var19)) {
                              return;
                           }

                           pc(38344, 1, 8);
                           B(B() - 1 & 255);
                           if(B() == 0) {
                              pc(38346, 1, 10);
                              return;
                           }

                           tstates(5);
                        }
                     }
                  } else {
                     // canal 0: tono corto, B = 21 semiperiodos, C = retardo 15
                     pc(38282, 1, 10);
                     BC(5391);
                     pc(38285, 1, 12);
                  }
               } else {
                  // canal 5: un golpe grave solo cuando el contador vale 2 (2 semiperiodos, retardo 200)
                  pc(38307, 1, 4);
                  A(D());
                  pc(38308, 1, 7);
                  int var16 = A();
                  alu("cp", var16, 2);
                  pc(38310, 1, 5);
                  if(flag(64, true)) {
                     tstates(6);
                     return;
                  }

                  pc(38311, 1, 10);
                  BC(712);
                  pc(38314, 1, 12);
               }
            } else {
               // canal 3: tono de 20 semiperiodos, retardo 16, si la compuerta ritmica da acarreo
               pc(38323, 1, 17);
               push(38326);
               int var12 = SP();
               soundRhythmGate();
               if(returned(var12)) {
                  return;
               }

               pc(38326, 1, 5);
               if(flag(1, true)) {
                  tstates(6);
                  return;
               }

               pc(38327, 1, 10);
               BC(5136);
               pc(38330, 1, 12);
            }

            // bucle de tono: E semiperiodos con retardo C
            pc(38347, 1, 4);
            E(B());
            pc(38348, 1, 7);
            B(0);

            while(true) {
               pc(38350, 1, 17);
               push(38353);
               int var13 = SP();
               toggleSpeaker();
               if(returned(var13)) {
                  return;
               }

               pc(38353, 1, 11);
               push(BC());
               pc(38354, 1, 17);
               push(38357);
               int var14 = SP();
               delayLoop();
               if(returned(var14)) {
                  return;
               }

               pc(38357, 1, 10);
               BC(pop());
               pc(38358, 1, 4);
               int var15 = E();
               E(alu("dec", var15));
               pc(38359, 1, 7);
               if(!flag(64, true)) {
                  pc(38361, 1, 10);
                  return;
               }

               tstates(5);
            }
         }

         tstates(5);
      }
   }

   // $95DA: compuerta ritmica de los canales 3 y 4: con D = contador del canal devuelve C (acarreo) = suena en este tick.
   // De cada 8 ticks, 4 son silencio (bit 2 del contador en 0) y en los otros 4 decide un bit de un patron de 8 bits: $95F2 (0xDE) si quedan menos de 64 ticks, $95F3 (0xEA) si quedan mas; el bit es 7 - (D/8 mod 8).
   // INCIERTO: que el ritmo sea el canto o las palmas de la tribuna (se oye como golpes agrupados; no se verifico con audio).
   // @abstraccion Sonido
   public void soundRhythmGate() {
      pc(38362, 2, 8);
      int var1 = D();
      D(alu("srl", var1));
      pc(38364, 2, 8);
      int var2 = D();
      D(alu("srl", var2));
      pc(38366, 2, 8);
      int var3 = D();
      D(alu("srl", var3));
      pc(38368, 1, 5);
      if(flag(1, true)) {
         tstates(6);
      } else {
         pc(38369, 1, 10);
         HL(38386);
         pc(38372, 1, 4);
         A(D());
         pc(38373, 1, 7);
         int var4 = A();
         A(alu("and", var4, 7));
         pc(38375, 1, 4);
         int var5 = D();
         int var6 = A();
         alu("cp", var6, var5);
         pc(38376, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(38378, 1, 6);
            HL(inc16(HL()));
         }

         pc(38379, 1, 4);
         int var7 = A();
         A(alu("inc", var7));
         pc(38380, 1, 4);
         B(A());
         pc(38381, 1, 7);
         A(mem(HL(), 38381));

         while(true) {
            pc(38382, 1, 4);
            int var8 = A();
            int var9 = A();
            A(alu("add", var9, var8));
            pc(38383, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(38385, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $95F4: HL = palabra de 16 bits en HL + 2*A (indexa una tabla de punteros).
   // Evidencia: A+A, addAToHL, lee (HL) y (HL+1). Lo usa playSoundEffects con SOUND_HANDLERS. @abstraccion Sonido
   public void loadTableWord() {
      pc(38388, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("add", var2, var1));
      pc(38389, 1, 17);
      push(38392);
      int var3 = SP();
      addAToHL();
      if(!returned(var3)) {
         pc(38392, 1, 7);
         A(mem(HL(), 38392));
         pc(38393, 1, 6);
         HL(inc16(HL()));
         pc(38394, 1, 7);
         H(mem(HL(), 38394));
         pc(38395, 1, 4);
         L(A());
         pc(38396, 1, 10);
      }
   }

   // $95FD: HL = HL + A (suma de 8 bits a 16 sin tocar otros registros). @abstraccion Sonido
   public void addAToHL() {
      pc(38397, 1, 4);
      int var1 = L();
      int var2 = A();
      A(alu("add", var2, var1));
      pc(38398, 1, 4);
      L(A());
      pc(38399, 1, 4);
      int var3 = H();
      int var4 = A();
      A(alu("adc", var4, var3));
      pc(38400, 1, 4);
      int var5 = L();
      int var6 = A();
      A(alu("sub", var6, var5));
      pc(38401, 1, 4);
      H(A());
      pc(38402, 1, 10);
   }

   // $9603: generador de ruido: registro de desplazamiento de 32 bits en NOISE_LFSR ($961B-$961E); la realimentacion sale de los bits 3 y 6 de $961B. Deja en el acarreo el bit que sale.
   // Evidencia: cuatro RL (HL) encadenados de $961E a $961B; 23385 corridas, las 4 celdas toman 256 valores distintos. Solo lo usa el sonido (no es el azar del juego, que usa el registro R).
   // @abstraccion Sonido
   public void stepNoiseGenerator() {
      pc(38403, 1, 10);
      HL(NOISE_LFSR + 3);
      pc(38406, 1, 13);
      A(mem(NOISE_LFSR, 38406));
      pc(38409, 1, 7);
      int var1 = A();
      A(alu("and", var1, 72));
      pc(38411, 1, 7);
      int var2 = A();
      A(alu("add", var2, 56));
      pc(38413, 1, 4);
      int var3 = A();
      A(alu("rla", var3));
      pc(38414, 1, 4);
      int var4 = A();
      A(alu("rla", var4));
      pc(38415, 2, 15);
      int var5 = mem(HL(), 38415);
      int var6 = alu("rl", var5);
      wMem(HL(), var6, 38415);
      pc(38417, 1, 6);
      HL(dec16(HL()));
      pc(38418, 2, 15);
      int var7 = mem(HL(), 38418);
      int var8 = alu("rl", var7);
      wMem(HL(), var8, 38418);
      pc(38420, 1, 6);
      HL(dec16(HL()));
      pc(38421, 2, 15);
      int var9 = mem(HL(), 38421);
      int var10 = alu("rl", var9);
      wMem(HL(), var10, 38421);
      pc(38423, 1, 6);
      HL(dec16(HL()));
      pc(38424, 2, 15);
      int var11 = mem(HL(), 38424);
      int var12 = alu("rl", var11);
      wMem(HL(), var12, 38424);
      pc(38426, 1, 10);
   }

   // $961F: saca SPEAKER_STATE por el puerto 0xFE y le invierte el bit 4: medio periodo de un tono.
   // Evidencia: out + xor 16; 8499 corridas, 8271 cambios del parlante en r4.
   // @abstraccion Sonido
   public void toggleSpeaker() {
      pc(38431, 1, 13);
      A(mem(SPEAKER_STATE, 38431));
      pc(38434, 1, 11);
      int var1 = A() << 8 | 254;
      int var2 = A();
      out(var1, var2);
      pc(38436, 1, 7);
      int var3 = A();
      A(alu("xor", var3, 16));
      pc(38438, 1, 13);
      int var4 = A();
      wMem(SPEAKER_STATE, var4, 38438);
      pc(38441, 1, 10);
   }

   // $962A: pone el parlante segun el acarreo (C = bit 4 en 1, NC = en 0) y lo saca por el puerto 0xFE: un bit de ruido.
   // Evidencia: 23385 corridas (una por stepNoiseGenerator), 11743 cambios del parlante.
   // @abstraccion Sonido
   public void outputNoiseBit() {
      pc(38442, 1, 13);
      A(mem(SPEAKER_STATE, 38442));
      pc(38445, 1, 7);
      if(flag(1, false)) {
         tstates(5);
         pc(38451, 1, 7);
         int var4 = A();
         A(alu("or", var4, 16));
      } else {
         pc(38447, 1, 7);
         int var1 = A();
         A(alu("and", var1, 15));
         pc(38449, 1, 12);
      }

      pc(38453, 1, 11);
      int var2 = A() << 8 | 254;
      int var3 = A();
      out(var2, var3);
      pc(38455, 1, 10);
   }

   // $9638: espera activa: cuenta BC hasta 0 (el retardo entre dos medios periodos de un tono).
   // @abstraccion Sonido
   public void delayLoop() {
      while(true) {
         pc(38456, 1, 6);
         BC(dec16(BC()));
         pc(38457, 1, 4);
         A(B());
         pc(38458, 1, 4);
         int var1 = C();
         int var2 = A();
         A(alu("or", var2, var1));
         pc(38459, 1, 7);
         if(!flag(64, true)) {
            pc(38461, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $963E: rutina de interrupcion del partido: guarda los registros y SP ($9251); si no hay pausa avanza los ticks ($9280); en interrupciones alternadas ($9281) mueve las 7 entidades y la pelota (fisica) o dibuja; lee la pausa, los controles y la tecla T; sale por finishMatchInterrupt.
   // Aca es donde el byte de joystick de cada entidad (ENTITY_JOYSTICK) se convierte en giro, aceleracion y movimiento, venga de un humano o de la computadora.
   // Mitad de dibujo (ISR_PHASE par), en orden: prerenderEntities2To0 + igualador de tiempo; borrado de la ventana (clearPitchCharacterRow); linea de mitad de cancha; lineas de banda y areas; lineas inclinadas del extremo (drawPitchDiagonal);
   // marcas curvas (beginPitchCurves); los 8 sprites en orden de profundidad (selectSpriteInDrawOrder: pelota con sombra, indicador del humano, blitSpriteRow); disparadores de sonido; pausa; controles.
   // Mitad de fisica ($9E2F): mueve las entidades y la pelota, mueve la camara, publica el orden de dibujo (publishDrawOrder), pre-renderiza las entidades 6 a 3, lee la tecla T y prepara las marcas del cuadro siguiente.
   // Toda la pantalla del partido se dibuja aca adentro; el bucle principal solo escribe textos del marcador. INCIERTO: la mitad de fisica, que se leyo solo en el camino de la entrada (piloto) y en la preparacion del dibujo (fase 4).
   // Evidencia: push de todos los registros al entrar, pop + EI en $9A2C; 8937 corridas en 4467 cuadros.
   // @abstraccion Partido
   public void matchInterruptHandler() {
      boolean entry = false;
      pc(38462, 2, 15);
      push(IX());
      saveRegistersAndTestPause();
      pc(38478, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         advanceTicks();
      }

      toggleIsrPhase();
      pc(38500, 1, 10);
      if(flag(1, false)) {
         beginPhysicsHalf();
         pc(40499, 1, 10);
         if(!flag(64, true)) {
            match.moveEntities();
            ball.physics();
            camera.follow(ball);
         }

         screen.prepare(camera, match);
      } else {
         prerenderEntities2To0();
         if(unwinding()) {
            return;
         }

         pc(38524, 1, 10);
         if(!flag(1, false)) {
            pc(38527, 1, 4);
            int var1 = A();
            A(alu("inc", var1));

            do {
               burnEqualizerCycle();
               pc(38534, 1, 10);
            } while(flag(64, true));
         }

         screen.clear();

         screen.halfwayLine();

         label1612: {
            drawBottomTouchline();
            pc(38792, 1, 10);
            if(flag(1, true)) {
               drawTopTouchlineRightView();
               pc(38839, 1, 7);
               if(flag(1, false)) {
                  tstates(5);
               } else {
                  pc(38841, 1, 4);
                  A(E());
               }

               pc(38842, 2, 8);
               int var10 = A();
               A(alu("srl", var10));
               pc(38844, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  pc(38846, 1, 4);
                  B(A());

                  while(true) {
                     pc(38847, 1, 11);
                     push(DE());
                     pc(38848, 1, 8);
                     B(B() - 1 & 255);
                     if(B() == 0) {
                        break;
                     }

                     tstates(5);
                  }
               }

               pc(38850, 1, 4);
               int var11 = E();
               E(alu("dec", var11));
               pc(38851, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
               } else {
                  pc(38853, 1, 11);
                  push(DE());
               }

               drawTopTouchlineRightLinePart();
               pc(38860, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  pc(38862, 1, 4);
                  B(A());

                  while(true) {
                     pc(38863, 1, 11);
                     push(DE());
                     pc(38864, 1, 8);
                     B(B() - 1 & 255);
                     if(B() == 0) {
                        break;
                     }

                     tstates(5);
                  }
               }

               drawTopTouchlineRightEnd();
               pc(38878, 1, 10);
               if(flag(1, true)) {
                  break label1612;
               }

               selectRightAreaLines();
            } else {
               drawTopTouchlineLeftView();
               pc(38804, 1, 7);
               if(flag(1, false)) {
                  tstates(5);
               } else {
                  pc(38806, 1, 7);
                  A(14);
               }

               drawTopTouchlineRun();
               pc(38811, 1, 10);
               if(!flag(64, false)) {
                  while(true) {
                     pc(38814, 1, 11);
                     push(DE());
                     pc(38815, 1, 8);
                     B(B() - 1 & 255);
                     if(B() == 0) {
                        break;
                     }

                     tstates(5);
                  }
               }

               pc(38817, 1, 10);
               if(!flag(1, true)) {
                  pc(38820, 1, 11);
                  push(HL());
               }

               testLeftAreaVisible();
               pc(38825, 1, 10);
               if(flag(1, true)) {
                  break label1612;
               }

               selectLeftAreaLines();
            }

            beginPenaltyAreaLines();

            do {
               drawPenaltyAreaLine();
               pc(38917, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  pc(38919, 1, 4);
                  B(A());

                  while(true) {
                     pc(38920, 1, 11);
                     push(DE());
                     pc(38921, 1, 8);
                     B(B() - 1 & 255);
                     if(B() == 0) {
                        break;
                     }

                     tstates(5);
                  }
               }

               pc(38923, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
               } else {
                  pc(38925, 1, 11);
                  push(HL());
               }

               nextPenaltyAreaLine();
               pc(38930, 1, 10);
            } while(flag(64, true));
         }

         selectPitchEndDiagonals();
         pc(38944, 1, 10);
         if(!flag(1, true)) {
            selectLeftEndDiagonals();

            while(true) {
               testLeftDiagonalVisible();
               pc(38967, 1, 7);
               if(flag(1, false)) {
                  tstates(5);
               } else {
                  clipLeftDiagonalLength();
                  pc(38977, 1, 7);
                  if(flag(1, true)) {
                     tstates(5);
                  } else {
                     pc(38979, 1, 4);
                     B(A());
                  }

                  drawLeftDiagonal();
                  if(unwinding()) {
                     return;
                  }
               }

               nextLeftDiagonal();
               pc(38993, 1, 10);
               if(!flag(64, true)) {
                  pc(38996, 1, 10);
                  break;
               }
            }
         } else {
            selectRightEndDiagonals();

            do {
               label1620: {
                  testRightDiagonalVisible();
                  pc(39029, 1, 10);
                  if(!flag(128, false)) {
                     pc(39032, 1, 7);
                     int var9 = A();
                     alu("cp", var9, 26);
                     pc(39034, 1, 7);
                     if(flag(1, true)) {
                        tstates(5);
                        break label1620;
                     }
                  }

                  clipRightDiagonalLength();
                  pc(39054, 1, 7);
                  if(flag(1, true)) {
                     tstates(5);
                  } else {
                     pc(39056, 1, 4);
                     B(A());
                  }

                  drawRightDiagonal();
                  if(unwinding()) {
                     return;
                  }
               }

               nextRightDiagonal();
               pc(39064, 1, 10);
            } while(flag(64, true));
         }

         beginPitchCurves();
         if(unwinding()) {
            return;
         }

         label1119:
         while(true) {
            pc(39073, 1, 4);
            exx();

            while(true) {
               while(true) {
                  readPitchCurveRow();
                  pc(39077, 1, 7);
                  if(!flag(64, true)) {
                     pc(39079, 1, 6);
                     SP(dec16(SP()));
                     pc(39080, 1, 4);
                     exx();
                     pc(39081, 1, 8);
                     B(B() - 1 & 255);
                     if(B() == 0) {
                        beginSpriteLoop();
                        if(unwinding()) {
                           return;
                        }

                        do {
                           selectSpriteInDrawOrder();
                           if(unwinding()) {
                              return;
                           }

                           pc(39222, 1, 10);
                           if(!flag(1, false)) {
                              spriteScreenColumn();
                              pc(39237, 1, 10);
                              if(!flag(1, true)) {
                                 testSpriteIsBall();
                                 pc(39246, 1, 10);
                                 if(flag(64, false)) {
                                    locateBallImage();
                                    pc(40133, 1, 10);
                                    if(!flag(1, false)) {
                                       pc(40136, 1, 7);
                                       int var5 = A();
                                       alu("cp", var5, 196);
                                       pc(40138, 1, 10);
                                       if(!flag(1, true)) {
                                          pc(40141, 1, 7);
                                          int var6 = A();
                                          alu("cp", var6, 192);
                                          pc(40143, 1, 7);
                                          if(flag(1, true)) {
                                             tstates(5);
                                          } else {
                                             drawBallShadow();
                                          }

                                          ballScreenY();
                                          pc(40177, 1, 10);
                                          if(!flag(1, false)) {
                                             ballScreenAddress();

                                             while(true) {
                                                drawBallRow();
                                                pc(40202, 1, 7);
                                                if(flag(64, false)) {
                                                   tstates(5);
                                                   ballRowDown();
                                                   pc(40213, 1, 7);
                                                   if(flag(1, false)) {
                                                      tstates(5);
                                                      testBallReachedAttributes();
                                                      pc(40225, 1, 7);
                                                      if(!flag(64, true)) {
                                                         pc(40227, 1, 10);
                                                         break;
                                                      }

                                                      tstates(5);
                                                   } else {
                                                      ballSameScreenThird();
                                                   }
                                                }

                                                pc(40204, 1, 8);
                                                B(B() - 1 & 255);
                                                if(B() == 0) {
                                                   pc(40206, 1, 10);
                                                   break;
                                                }

                                                tstates(5);
                                             }
                                          }
                                       }
                                    }
                                 } else {
                                    testEntityIsHumanForMarker();
                                    pc(39257, 1, 10);
                                    if(flag(64, false)) {
                                       label1627: {
                                          testMarkerHidden();
                                          pc(40358, 1, 7);
                                          if(flag(64, false)) {
                                             tstates(5);
                                          } else {
                                             testMarkerBlinkPhase();
                                             pc(40365, 1, 7);
                                             if(flag(1, true)) {
                                                tstates(5);
                                                break label1627;
                                             }
                                          }

                                          locateControlMarker();

                                          while(true) {
                                             drawControlMarkerRow();
                                             pc(40425, 1, 7);
                                             if(flag(64, false)) {
                                                tstates(5);
                                                markerRowDown();
                                                pc(40438, 1, 7);
                                                if(flag(1, false)) {
                                                   tstates(5);
                                                } else {
                                                   markerSameScreenThird();
                                                }
                                             }

                                             pc(40427, 1, 8);
                                             B(B() - 1 & 255);
                                             if(B() == 0) {
                                                pc(40429, 1, 7);
                                                E(mem(CONTROL_MARKER_COLUMN_OPERAND, 40429));
                                                break;
                                             }

                                             tstates(5);
                                          }
                                       }

                                       pc(40431, 1, 10);
                                    }

                                    spriteTopScreenY();
                                    pc(39268, 1, 10);
                                    if(!flag(1, false)) {
                                       testSpriteAboveWindow();
                                       pc(39276, 1, 7);
                                       if(flag(1, true)) {
                                          tstates(5);
                                       } else {
                                          clipSpriteRowsAbove();
                                       }

                                       testSpriteLeadingRows();
                                       pc(39287, 1, 7);
                                       if(flag(1, true)) {
                                          tstates(5);
                                       } else {
                                          skipSpriteLeadingRows();
                                       }

                                       locateSpriteRows();

                                       while(true) {
                                          blitSpriteRow();
                                          pc(39348, 1, 7);
                                          if(flag(64, false)) {
                                             tstates(5);
                                             spriteRowDown();
                                             pc(39366, 1, 7);
                                             if(flag(1, false)) {
                                                tstates(5);
                                                testSpriteReachedAttributes();
                                                pc(39378, 1, 7);
                                                if(!flag(64, true)) {
                                                   pc(39380, 1, 12);
                                                   break;
                                                }

                                                tstates(5);
                                             } else {
                                                spriteSameScreenThird();
                                             }
                                          }

                                          pc(39350, 1, 4);
                                          exx();
                                          pc(39351, 1, 8);
                                          B(B() - 1 & 255);
                                          if(B() == 0) {
                                             break;
                                          }

                                          tstates(5);
                                       }
                                    }
                                 }
                              }
                           }

                           nextSpriteInLoop();
                           pc(39357, 1, 10);
                        } while(flag(128, true));

                        beginSoundTriggerScan();

                        while(true) {
                           testSoundTrigger();
                           pc(39394, 1, 7);
                           if(flag(64, false)) {
                              tstates(5);
                           } else {
                              restartSoundChannel();
                           }

                           pc(39399, 1, 6);
                           HL(inc16(HL()));
                           pc(39400, 1, 6);
                           DE(inc16(DE()));
                           pc(39401, 1, 8);
                           B(B() - 1 & 255);
                           if(B() == 0) {
                              label1031: {
                                 testPauseKey();
                                 pc(39412, 1, 7);
                                 if(flag(64, true)) {
                                    tstates(5);
                                    pc(39418, 1, 4);
                                    int var3 = A();
                                    int var4 = A();
                                    A(alu("and", var4, var3));
                                    pc(39419, 1, 7);
                                    if(flag(64, false)) {
                                       tstates(5);
                                       break label1031;
                                    }

                                    nextPauseStateOnKeyRelease();
                                    pc(39425, 1, 7);
                                    if(flag(64, false)) {
                                       tstates(5);
                                    } else {
                                       pc(39427, 1, 7);
                                       A(64);
                                    }
                                 } else {
                                    pc(39414, 1, 7);
                                    int var2 = A();
                                    A(alu("or", var2, 128));
                                    pc(39416, 1, 12);
                                 }

                                 storePauseState();
                              }

                              label1025: {
                                 advanceBlinkPhase();
                                 pc(39436, 1, 10);
                                 if(!flag(128, false)) {
                                    pc(39439, 1, 7);
                                    if(flag(64, true)) {
                                       tstates(5);
                                       break label1025;
                                    }
                                 }

                                 pc(39441, 1, 7);
                                 A(3);
                              }

                              readBothPlayersControls();
                              if(unwinding()) {
                                 return;
                              }
                              break label1119;
                           }

                           tstates(5);
                        }
                     }

                     tstates(5);
                     continue label1119;
                  }

                  tstates(5);
                  drawPitchCurveRun();
                  pc(39104, 1, 7);
                  if(flag(1, true)) {
                     tstates(5);
                  } else {
                     drawCurveOddFirstByte();
                     pc(39109, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                        continue;
                     }

                     pc(39111, 1, 4);
                     int var7 = H();
                     H(alu("inc", var7));
                     pc(39112, 1, 4);
                     int var8 = C();
                     C(alu("dec", var8));
                     pc(39113, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                        curveRowDownAfterOddByte();
                        pc(39137, 1, 10);
                        if(!flag(1, false)) {
                           curveSameThirdAfterOddByte();
                        }
                     }
                  }

                  while(true) {
                     drawCurveFirstByteOfPair();
                     pc(39119, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                        curveRowDownAfterFirstByte();
                        pc(39152, 1, 10);
                        if(!flag(1, false)) {
                           curveSameThirdAfterFirstByte();
                        }
                     }

                     drawCurveSecondByteOfPair();
                     pc(39124, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                        curveRowDownAfterSecondByte();
                        pc(39167, 1, 10);
                        if(!flag(1, false)) {
                           curveSameThirdAfterSecondByte();
                        }
                     }

                     pc(39126, 1, 8);
                     B(B() - 1 & 255);
                     if(B() == 0) {
                        pc(39128, 1, 10);
                        break;
                     }

                     tstates(5);
                  }
               }
            }
         }
      }

      finishMatchInterrupt();
      if(!unwinding()) {
         pc(39488, 2, 14);
      }
   }

   // $9640: tramo de la ISR: guarda IY, HL, DE, BC, AF y SP (ISR_SAVED_SP) y lee PAUSE_STATE: con pausa los ticks no avanzan.
   // @abstraccion Partido
   public void saveRegistersAndTestPause() {
      pc(38464, 2, 15);
      push(IY());
      pc(38466, 1, 11);
      push(HL());
      pc(38467, 1, 11);
      push(DE());
      pc(38468, 1, 11);
      push(BC());
      pc(38469, 1, 11);
      push(AF());
      pc(38470, 2, 20);
      int savedSp = SP();
      wMem16(ISR_SAVED_SP, savedSp, 38470);
      pc(38474, 1, 13);
      A(mem(PAUSE_STATE, 38474));
      pc(38477, 1, 4);
      int var2 = A();
      int var3 = A();
      A(alu("and", var3, var2));
   }

   // $9650: tramo de la ISR: TICKS += 1 + bit 7 de ISR_PHASE (1 en una interrupcion, 2 en la siguiente: 1,5 en promedio).
   // @abstraccion Partido
   public void advanceTicks() {
      pc(38480, 1, 13);
      A(mem(ISR_PHASE, 38480));
      pc(38483, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(38484, 1, 13);
      A(mem(TICKS, 38484));
      pc(38487, 1, 7);
      int var2 = A();
      A(alu("adc", var2, 1));
      pc(38489, 1, 13);
      int var3 = A();
      wMem(TICKS, var3, 38489);
   }

   // $965C: tramo de la ISR: invierte ISR_PHASE; con el bit 7 nuevo en 1 toca la mitad de fisica (beginPhysicsHalf), si no la de dibujo.
   // @abstraccion Partido
   public void toggleIsrPhase() {
      pc(38492, 1, 13);
      A(mem(ISR_PHASE, 38492));
      pc(38495, 1, 4);
      int var1 = A();
      A(alu("cpl", var1));
      pc(38496, 1, 13);
      int var2 = A();
      wMem(ISR_PHASE, var2, 38496);
      pc(38499, 1, 4);
      int var3 = A();
      A(alu("rlca", var3));
   }

   // $9667: tramo de la ISR (mitad de dibujo): pone en 0 PRERENDER_ROWS y pre-renderiza los sprites de las entidades 2, 1 y 0 (IY = $935D, A = 3). Las otras cuatro (6 a 3) se hacen en la mitad de fisica.
   // Lo que sigue en la ISR ($9677) es el igualador de tiempo: si se pre-renderizaron menos de 56 unidades, burnEqualizerCycle quema el tiempo que falta para que el dibujo empiece siempre en el mismo punto del barrido.
   // @abstraccion Sprite
   public void prerenderEntities2To0() {
      pc(38503, 1, 7);
      A(0);
      pc(38505, 1, 13);
      int var1 = A();
      wMem(PRERENDER_ROWS, var1, 38505);
      pc(38508, 2, 14);
      IY(37725);
      pc(38512, 1, 7);
      A(3);
      pc(38514, 1, 7);
      E(255);
      pc(38516, 1, 17);
      push(38519);
      int var2 = SP();
      prerenderSprites();
      if(!unwinding()) {
         if(!returned(var2)) {
            pc(38519, 1, 13);
            A(mem(PRERENDER_ROWS, 38519));
            pc(38522, 1, 7);
            int var3 = A();
            A(alu("sub", var3, 56));
         }
      }
   }

   // $9680: tramo de la ISR: una vuelta del igualador de tiempo (RLC (HL); RRC (HL) no cambia nada, solo gasta ciclos).
   // @abstraccion Sprite
   public void burnEqualizerCycle() {
      pc(38528, 2, 15);
      int var1 = mem(HL(), 38528);
      int var2 = alu("rlc", var1);
      wMem(HL(), var2, 38528);
      pc(38530, 2, 15);
      int var3 = mem(HL(), 38530);
      int var4 = alu("rrc", var3);
      wMem(HL(), var4, 38530);
      pc(38532, 1, 4);
      int var5 = B();
      B(alu("dec", var5));
      pc(38533, 1, 4);
      int var6 = A();
      A(alu("dec", var6));
   }

   // $9767: dibuja la linea de banda de abajo (13 PUSH $FFFF en $54FD: y = 188, todo el ancho de la ventana) y deja SP en $4F5D (y = 87) para la linea de banda de arriba; C = CAMERA_X_BYTE comparado con 62.
   // Evidencia: 4467 corridas (una por cuadro de dibujo), 116142 escrituras.
   // @abstraccion Cancha
   public void drawBottomTouchline() {
      pc(38759, 1, 10);
      DE(65535);
      pc(38762, 1, 10);
      HL(21757);
      pc(38765, 1, 6);
      SP(HL());
      pc(38766, 1, 11);
      push(DE());
      pc(38767, 1, 11);
      push(DE());
      pc(38768, 1, 11);
      push(DE());
      pc(38769, 1, 11);
      push(DE());
      pc(38770, 1, 11);
      push(DE());
      pc(38771, 1, 11);
      push(DE());
      pc(38772, 1, 11);
      push(DE());
      pc(38773, 1, 11);
      push(DE());
      pc(38774, 1, 11);
      push(DE());
      pc(38775, 1, 11);
      push(DE());
      pc(38776, 1, 11);
      push(DE());
      pc(38777, 1, 11);
      push(DE());
      pc(38778, 1, 11);
      push(DE());
      pc(38779, 1, 10);
      HL(20317);
      pc(38782, 1, 6);
      SP(HL());
      pc(38783, 1, 10);
      HL(65280);
      pc(38786, 1, 13);
      A(mem(CAMERA_X_BYTE, 38786));
      pc(38789, 1, 4);
      C(A());
      pc(38790, 1, 7);
      int var1 = A();
      alu("cp", var1, 62);
   }

   // $978B: tramo de la ISR: linea de banda de arriba cuando la camara NO esta en el extremo derecho (CAMERA_X_BYTE < 62): PUSH de $FFFF desde la derecha, con largo recortado cerca del arco izquierdo.
   // INCIERTO: la cuenta exacta del recorte (la linea de fondo es inclinada).
   // Evidencia: 3853 corridas; con drawTopTouchlineRightEnd (614) suman las 4467 de un cuadro de dibujo.
   // @abstraccion Cancha
   public void drawTopTouchlineLeftView() {
      pc(38795, 1, 4);
      int var1 = A();
      A(alu("inc", var1));
      pc(38796, 1, 11);
      push(DE());
      pc(38797, 1, 11);
      push(DE());
      pc(38798, 1, 11);
      push(DE());
      pc(38799, 1, 11);
      push(DE());
      pc(38800, 1, 11);
      push(DE());
      pc(38801, 1, 11);
      push(DE());
      pc(38802, 1, 7);
      int var2 = A();
      alu("cp", var2, 15);
   }

   // $9798: tramo de A bytes de la linea de banda de arriba: A / 2 PUSH de $FFFF y, si A es impar, un PUSH de $FF00 (medio).
   // @abstraccion Cancha
   public void drawTopTouchlineRun() {
      pc(38808, 1, 4);
      B(A());
      pc(38809, 2, 8);
      int var1 = B();
      B(alu("srl", var1));
   }

   // $97A5: con CAMERA_X_BYTE menor que 32 el area izquierda esta a la vista; si no, sigue en selectPitchEndDiagonals.
   // @abstraccion Cancha
   public void testLeftAreaVisible() {
      pc(38821, 1, 4);
      A(C());
      pc(38822, 1, 4);
      exx();
      pc(38823, 1, 7);
      int var1 = A();
      alu("cp", var1, 32);
   }

   // $97AC: HL = $911F, la tabla de bytes bajos de pantalla de las lineas del area izquierda; sigue en beginPenaltyAreaLines.
   // @abstraccion Cancha
   public void selectLeftAreaLines() {
      pc(38828, 1, 10);
      HL(37151);
      pc(38831, 1, 10);
   }

   // $97B2: tramo de la ISR: linea de banda de arriba con la camara cerca del extremo derecho (CAMERA_X_BYTE >= 62).
   // INCIERTO: la cuenta exacta del recorte.
   // @abstraccion Cancha
   public void drawTopTouchlineRightView() {
      pc(38834, 1, 6);
      DE(inc16(DE()));
      pc(38835, 1, 7);
      int var1 = A();
      A(alu("sub", var1, 109));
      pc(38837, 1, 7);
      int var2 = A();
      alu("cp", var2, 15);
   }

   // $97C6: vista derecha, despues del tramo en blanco de mas alla del fondo: DE = $FFFF y dibuja 8 - A - carry palabras de linea.
   // @abstraccion Cancha
   public void drawTopTouchlineRightLinePart() {
      pc(38854, 1, 4);
      int var1 = D();
      D(alu("dec", var1));
      pc(38855, 1, 7);
      int var2 = A();
      A(alu("adc", var2, 0));
      pc(38857, 1, 4);
      int var3 = A();
      A(alu("cpl", var3));
      pc(38858, 1, 7);
      int var4 = A();
      A(alu("add", var4, 9));
   }

   // $97D2: tramo de la ISR: los ultimos 6 PUSH de la linea de banda de arriba en la vista derecha; decide si el area derecha entra en la ventana.
   // Evidencia: 614 corridas, 7368 escrituras.
   // @abstraccion Cancha
   public void drawTopTouchlineRightEnd() {
      pc(38866, 1, 11);
      push(DE());
      pc(38867, 1, 11);
      push(DE());
      pc(38868, 1, 11);
      push(DE());
      pc(38869, 1, 11);
      push(DE());
      pc(38870, 1, 11);
      push(DE());
      pc(38871, 1, 11);
      push(DE());
      pc(38872, 1, 7);
      A(123);
      pc(38874, 1, 4);
      int var1 = C();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(38875, 1, 4);
      exx();
      pc(38876, 1, 7);
      int var3 = A();
      alu("cp", var3, 32);
   }

   // $97E1: HL = $91A3, la tabla de las lineas del area derecha.
   // @abstraccion Cancha
   public void selectRightAreaLines() {
      pc(38881, 1, 10);
      HL(37283);
   }

   // $97E4: tramo de la ISR: prepara las 4 lineas horizontales del area que esta a la vista; el bucle que sigue ($97F9) pinta cada una con PUSH.
   // Tablas: $911F (area izquierda) o $91A3 (derecha) con el byte bajo de pantalla por posicion de camara, $FF30 con los largos y $FF2C con los 4 bytes altos de pantalla.
   // INCIERTO: que linea es cada una (area grande, area chica); se leyo la estructura, no los datos.
   // @abstraccion Cancha
   public void beginPenaltyAreaLines() {
      pc(38884, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(38885, 1, 4);
      int var2 = A();
      A(alu("rlca", var2));
      pc(38886, 1, 4);
      C(A());
      pc(38887, 1, 7);
      B(0);
      pc(38889, 1, 11);
      int var3 = BC();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(38890, 1, 4);
      exHLDE();
      pc(38891, 1, 10);
      HL(65328);
      pc(38894, 1, 11);
      int var5 = BC();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(38895, 1, 4);
      C(L());
      pc(38896, 1, 4);
      B(H());
      pc(38897, 2, 14);
      IX(65324);
      pc(38901, 1, 4);
      exx();
      pc(38902, 1, 7);
      C(4);
      pc(38904, 1, 4);
      exx();
   }

   // $97F9: una linea horizontal del area: SP = direccion de pantalla (byte alto de $FF2C, bajo de la tabla del area), largo de la tabla $FF30; largo / 2 PUSH de $FFFF y medio si es impar.
   // @abstraccion Cancha
   public void drawPenaltyAreaLine() {
      pc(38905, 2, 19);
      H(mem(IX() + 0, 38905));
      pc(38908, 1, 7);
      A(mem(DE(), 38908));
      pc(38909, 1, 4);
      L(A());
      pc(38910, 1, 6);
      DE(inc16(DE()));
      pc(38911, 1, 6);
      SP(HL());
      pc(38912, 1, 7);
      A(mem(BC(), 38912));
      pc(38913, 1, 6);
      BC(inc16(BC()));
      pc(38914, 1, 4);
      exx();
      pc(38915, 2, 8);
      int var1 = A();
      A(alu("srl", var1));
   }

   // $980E: linea siguiente del area (IX++), 4 en total (contador en C').
   // @abstraccion Cancha
   public void nextPenaltyAreaLine() {
      pc(38926, 2, 10);
      IX(inc16(IX()));
      pc(38928, 1, 4);
      int var1 = C();
      C(alu("dec", var1));
      pc(38929, 1, 4);
      exx();
   }

   // $9815: tramo de la ISR: recupera SP (ISR_SAVED_SP) y elige las 3 lineas inclinadas del extremo a la vista: la tabla $9857 (izquierdo) si CAMERA_X_BYTE < 62, si no $9860 (derecho).
   // Cada tabla son 3 columnas de mundo, 3 largos en filas de caracteres y 3 lineas de pixel de arranque. Son la linea de fondo y los costados de las areas, inclinados por la perspectiva.
   // Cada linea visible se pinta con drawPitchDiagonal.
   // @abstraccion Cancha
   public void selectPitchEndDiagonals() {
      pc(38933, 2, 20);
      SP(mem16(ISR_SAVED_SP, 38933));
      pc(38937, 1, 13);
      A(mem(CAMERA_X_BYTE, 38937));
      pc(38940, 1, 7);
      int var1 = A();
      alu("cp", var1, 62);
      pc(38942, 1, 7);
      A(3);
   }

   // $9823: vista izquierda (CAMERA_X_BYTE menor que 62): IX = $9857, las 3 lineas inclinadas del extremo izquierdo (columna, largo y linea de pantalla, 3 bytes de cada cosa).
   // @abstraccion Cancha
   public void selectLeftEndDiagonals() {
      pc(38947, 2, 14);
      IX(38999);
   }

   // $9827: columna de la linea inclinada = tabla[0] - CAMERA_X_BYTE (+1 con la fase fina en 0); negativa = fuera de la ventana. Contador de las 3 lineas en A'.
   // @abstraccion Cancha
   public void testLeftDiagonalVisible() {
      pc(38951, 1, 4);
      exAF(AF());
      pc(38952, 1, 13);
      A(mem(CAMERA_X_BYTE, 38952));
      pc(38955, 1, 4);
      C(A());
      pc(38956, 1, 13);
      A(mem(CAMERA_X_PHASE, 38956));
      pc(38959, 1, 7);
      int var1 = A();
      alu("cp", var1, 1);
      pc(38961, 2, 19);
      A(mem(IX() + 0, 38961));
      pc(38964, 1, 7);
      int var2 = A();
      A(alu("adc", var2, 0));
      pc(38966, 1, 4);
      int var3 = C();
      int var4 = A();
      A(alu("sub", var4, var3));
   }

   // $9839: B = largo de la linea (tabla[3]) recortado a columna + 1; L = linea de pantalla donde empieza (tabla[6]).
   // @abstraccion Cancha
   public void clipLeftDiagonalLength() {
      pc(38969, 1, 4);
      int var1 = A();
      A(alu("inc", var1));
      pc(38970, 2, 19);
      B(mem(IX() + 3, 38970));
      pc(38973, 2, 19);
      L(mem(IX() + 6, 38973));
      pc(38976, 1, 4);
      int var2 = B();
      int var3 = A();
      alu("cp", var3, var2);
   }

   // $9844: HL = direccion de pantalla (tabla de lineas $FB00 / $FC00 + columna) y llama a drawPitchDiagonal.
   // @abstraccion Cancha
   public void drawLeftDiagonal() {
      pc(38980, 1, 7);
      H(251);
      pc(38982, 1, 7);
      int var1 = mem(HL(), 38982);
      int var2 = A();
      A(alu("add", var2, var1));
      pc(38983, 1, 4);
      int var3 = H();
      H(alu("inc", var3));
      pc(38984, 1, 7);
      H(mem(HL(), 38984));
      pc(38985, 1, 4);
      L(A());
      pc(38986, 1, 17);
      push(38989);
      int var4 = SP();
      drawPitchDiagonal();
      if(!unwinding()) {
         if(!returned(var4)) {
            ;
         }
      }
   }

   // $984D: linea inclinada siguiente; despues de las 3 sigue en beginPitchCurves.
   // @abstraccion Cancha
   public void nextLeftDiagonal() {
      pc(38989, 2, 10);
      IX(inc16(IX()));
      pc(38991, 1, 4);
      exAF(AF());
      pc(38992, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
   }

   // $9869: vista derecha: IX = $9860, las 3 lineas inclinadas del extremo derecho.
   // @abstraccion Cancha
   public void selectRightEndDiagonals() {
      pc(39017, 2, 14);
      IX(39008);
   }

   // $986D: columna = tabla[0] - CAMERA_X_BYTE - 1; de 26 en adelante la linea queda fuera de la ventana por la derecha.
   // INCIERTO: por que una columna negativa se dibuja igual (JP M al tramo que dibuja).
   // @abstraccion Cancha
   public void testRightDiagonalVisible() {
      pc(39021, 1, 4);
      exAF(AF());
      pc(39022, 1, 13);
      A(mem(CAMERA_X_BYTE, 39022));
      pc(39025, 1, 4);
      int var1 = A();
      A(alu("cpl", var1));
      pc(39026, 2, 19);
      int var2 = mem(IX() + 0, 39026);
      int var3 = A();
      A(alu("add", var3, var2));
   }

   // $987C: HL = direccion de pantalla de la linea tabla[6] en la columna + 1; B = largo (tabla[3]) recortado a 26 - columna.
   // @abstraccion Cancha
   public void clipRightDiagonalLength() {
      pc(39036, 1, 4);
      C(A());
      pc(39037, 2, 19);
      B(mem(IX() + 3, 39037));
      pc(39040, 2, 19);
      L(mem(IX() + 6, 39040));
      pc(39043, 1, 7);
      H(251);
      pc(39045, 1, 4);
      int var1 = A();
      A(alu("inc", var1));
      pc(39046, 1, 7);
      int var2 = mem(HL(), 39046);
      int var3 = A();
      A(alu("add", var3, var2));
      pc(39047, 1, 4);
      int var4 = H();
      H(alu("inc", var4));
      pc(39048, 1, 7);
      H(mem(HL(), 39048));
      pc(39049, 1, 4);
      L(A());
      pc(39050, 1, 7);
      A(26);
      pc(39052, 1, 4);
      int var5 = C();
      int var6 = A();
      A(alu("sub", var6, var5));
      pc(39053, 1, 4);
      int var7 = B();
      int var8 = A();
      alu("cp", var8, var7);
   }

   // $9891: llama a drawPitchDiagonal con HL y B ya preparados.
   // @abstraccion Cancha
   public void drawRightDiagonal() {
      pc(39057, 1, 17);
      push(39060);
      int var1 = SP();
      drawPitchDiagonal();
      if(!unwinding()) {
         if(!returned(var1)) {
            ;
         }
      }
   }

   // $9894: linea inclinada siguiente del extremo derecho (3 en total).
   // @abstraccion Cancha
   public void nextRightDiagonal() {
      pc(39060, 2, 10);
      IX(inc16(IX()));
      pc(39062, 1, 4);
      exAF(AF());
      pc(39063, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
   }

   // $989B: tramo de la ISR: SP = puntero a la franja de marcas curvas (operando automodificado en $989C, lo calcula la mitad de fisica desde la camara) y B' = 26 columnas.
   // Lo que sigue ($98A2) saca por columna una lista de tramos: byte 0 = fin de la columna; si no, linea de arranque y bytes a pintar hacia abajo (drawPitchCurveRun). Son el circulo central y los arcos.
   // INCIERTO: el formato exacto del descriptor (se leyo el bucle, no los datos de $8000).
   // @abstraccion Cancha
   public void beginPitchCurves() {
      pc(39067, 1, 10);
      SP(mem16(39068, 39067));
      pc(39070, 1, 4);
      exx();
      pc(39071, 1, 7);
      B(26);
   }

   // $98A2: lee de la franja de marcas curvas (SP) la entrada de una fila de caracteres: un byte 0 = fila sin marcas. 26 filas, contador en B'.
   // @abstraccion Cancha
   public void readPitchCurveRow() {
      pc(39074, 1, 10);
      HL(pop());
      pc(39075, 1, 4);
      A(L());
      pc(39076, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $98AB: tramo de la ISR, entra en $9908: empieza el volcado de los 8 sprites, SPRITE_LOOP_COUNTER = 7.
   // @abstraccion Sprite
   public void beginSpriteLoop() {
      pc(39083, 1, 10);
      pc(39176, 1, 7);
      A(7);
      pc(39178, 1, 13);
      int var1 = A();
      wMem(SPRITE_LOOP_COUNTER, var1, 39178);
   }

   // $98AE: tramo de la ISR: un tramo vertical de una marca curva: calcula la direccion de pantalla (tabla de lineas $FB00/$FC00 + columna) y la cantidad de bytes; los escriben $98C2, $98CB y $98D1 con POP DE.
   // Evidencia: $98CB y $98D1 escriben 232269 pixeles cada uno, $98C2 46877.
   // @abstraccion Cancha
   public void drawPitchCurveRun() {
      pc(39086, 1, 7);
      int var1 = A();
      A(alu("and", var1, 7));
      pc(39088, 1, 7);
      int var2 = A();
      A(alu("xor", var2, 7));
      pc(39090, 1, 4);
      C(A());
      pc(39091, 1, 4);
      int var3 = C();
      C(alu("inc", var3));
      pc(39092, 1, 4);
      B(H());
      pc(39093, 1, 7);
      H(251);
      pc(39095, 1, 7);
      A(mem(HL(), 39095));
      pc(39096, 1, 4);
      exx();
      pc(39097, 1, 4);
      int var4 = B();
      int var5 = A();
      A(alu("add", var5, var4));
      pc(39098, 1, 4);
      exx();
      pc(39099, 1, 4);
      int var6 = H();
      H(alu("inc", var6));
      pc(39100, 1, 7);
      H(mem(HL(), 39100));
      pc(39101, 1, 4);
      L(A());
      pc(39102, 2, 8);
      int var7 = B();
      B(alu("srl", var7));
   }

   // $98C2: tramo de largo impar: escribe un byte suelto antes de los pares; con largo 1 vuelve a readPitchCurveRow.
   // @abstraccion Cancha
   public void drawCurveOddFirstByte() {
      pc(39106, 1, 10);
      DE(pop());
      pc(39107, 1, 6);
      SP(dec16(SP()));
      pc(39108, 1, 7);
      int var1 = E();
      wMem(HL(), var1, 39108);
   }

   // $98CB: POP DE y escribe E; baja una linea de pixel (C cuenta las 8 lineas del caracter).
   // @abstraccion Cancha
   public void drawCurveFirstByteOfPair() {
      pc(39115, 1, 10);
      DE(pop());
      pc(39116, 1, 7);
      int var1 = E();
      wMem(HL(), var1, 39116);
      pc(39117, 1, 4);
      int var2 = H();
      H(alu("inc", var2));
      pc(39118, 1, 4);
      int var3 = C();
      C(alu("dec", var3));
   }

   // $98D1: escribe D y baja una linea; B cuenta los pares.
   // @abstraccion Cancha
   public void drawCurveSecondByteOfPair() {
      pc(39121, 1, 7);
      int var1 = D();
      wMem(HL(), var1, 39121);
      pc(39122, 1, 4);
      int var2 = H();
      H(alu("inc", var2));
      pc(39123, 1, 4);
      int var3 = C();
      C(alu("dec", var3));
   }

   // $98DB: fin del caracter despues del byte suelto: L += 32 (fila de caracteres siguiente); con acarreo ya esta en el tercio siguiente.
   // @abstraccion Cancha
   public void curveRowDownAfterOddByte() {
      pc(39131, 1, 4);
      A(L());
      pc(39132, 1, 7);
      int var1 = A();
      A(alu("add", var1, 32));
      pc(39134, 1, 4);
      L(A());
      pc(39135, 1, 7);
      C(8);
   }

   // $98E4: mismo tercio de pantalla: H -= 8.
   // @abstraccion Cancha
   public void curveSameThirdAfterOddByte() {
      pc(39140, 1, 4);
      A(H());
      pc(39141, 1, 4);
      int var1 = C();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(39142, 1, 4);
      H(A());
      pc(39143, 1, 10);
   }

   // $98EA: fin del caracter despues del primer byte del par: L += 32.
   // @abstraccion Cancha
   public void curveRowDownAfterFirstByte() {
      pc(39146, 1, 4);
      A(L());
      pc(39147, 1, 7);
      int var1 = A();
      A(alu("add", var1, 32));
      pc(39149, 1, 4);
      L(A());
      pc(39150, 1, 7);
      C(8);
   }

   // $98F3: mismo tercio de pantalla: H -= 8.
   // @abstraccion Cancha
   public void curveSameThirdAfterFirstByte() {
      pc(39155, 1, 4);
      A(H());
      pc(39156, 1, 4);
      int var1 = C();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(39157, 1, 4);
      H(A());
      pc(39158, 1, 10);
   }

   // $98F9: fin del caracter despues del segundo byte del par: L += 32.
   // @abstraccion Cancha
   public void curveRowDownAfterSecondByte() {
      pc(39161, 1, 4);
      A(L());
      pc(39162, 1, 7);
      int var1 = A();
      A(alu("add", var1, 32));
      pc(39164, 1, 4);
      L(A());
      pc(39165, 1, 7);
      C(8);
   }

   // $9902: mismo tercio de pantalla: H -= 8.
   // @abstraccion Cancha
   public void curveSameThirdAfterSecondByte() {
      pc(39170, 1, 4);
      A(H());
      pc(39171, 1, 4);
      int var1 = C();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(39172, 1, 4);
      H(A());
      pc(39173, 1, 10);
   }

   // $990D: toma la entidad que toca dibujar: indice = DRAW_ORDER[SPRITE_LOOP_COUNTER] (el contador baja de 7 a 0: el lugar 7 es la Y mas chica, el mas lejano, ver emitFarthestRemaining), IX = ENTITIES + indice (por el operando automodificado de $9925), HL = X de la entidad - CAMERA_X.
   // Deja en $925E el indice - 6 (1 = la pelota, entidad 7). Acarreo = la entidad quedo a la izquierda de la ventana.
   // Evidencia: 4467*8 pasadas; lee $928C + contador y los campos ENTITY_X_LOW/HIGH.
   // @abstraccion Sprite
   public void selectSpriteInDrawOrder() {
      pc(39181, 1, 13);
      A(mem(SPRITE_LOOP_COUNTER, 39181));
      pc(39184, 1, 4);
      E(A());
      pc(39185, 1, 7);
      D(0);
      pc(39187, 1, 10);
      HL(DRAW_ORDER);
      pc(39190, 1, 11);
      int var1 = DE();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(39191, 1, 7);
      E(mem(HL(), 39191));
      pc(39192, 1, 4);
      A(E());
      pc(39193, 1, 7);
      int var3 = A();
      A(alu("sub", var3, 6));
      pc(39195, 1, 13);
      int var4 = A();
      wMem(37470, var4, 39195);
      pc(39198, 1, 10);
      HL(ENTITIES);
      pc(39201, 1, 11);
      int var5 = DE();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(39202, 1, 16);
      int var7 = HL();
      wMem16(39207, var7, 39202);
      pc(39205, 2, 14);
      IX(mem16(39207, 39205));
      pc(39209, 2, 19);
      L(mem(IX() + ENTITY_X_LOW, 39209));
      pc(39212, 2, 19);
      H(mem(IX() + ENTITY_X_HIGH, 39212));
      pc(39215, 1, 4);
      int var8 = A();
      int var9 = A();
      A(alu("and", var9, var8));
      pc(39216, 2, 20);
      DE(mem16(CAMERA_X, 39216));
      pc(39220, 2, 15);
      int var10 = DE();
      int var11 = HL();
      HL(alu("sbc16", var11, var10));
   }

   // $9939: tramo de la ISR: de la X relativa a la camara saca la fase fina (byte bajo, a CAMERA_X_PHASE: la usan la pelota y el indicador) y la columna de pantalla (X/4); fuera si es 30 o mas.
   // @abstraccion Sprite
   public void spriteScreenColumn() {
      pc(39225, 1, 4);
      A(L());
      pc(39226, 1, 13);
      int var1 = A();
      wMem(CAMERA_X_PHASE, var1, 39226);
      pc(39229, 2, 8);
      int var2 = H();
      H(alu("srl", var2));
      pc(39231, 1, 4);
      int var3 = A();
      A(alu("rra", var3));
      pc(39232, 2, 8);
      int var4 = H();
      H(alu("srl", var4));
      pc(39234, 1, 4);
      int var5 = A();
      A(alu("rra", var5));
      pc(39235, 1, 7);
      int var6 = A();
      alu("cp", var6, 30);
   }

   // $9948: columna -= 2; la entrada 7 de la lista (la pelota) sigue en locateBallImage.
   // @abstraccion Sprite
   public void testSpriteIsBall() {
      pc(39240, 1, 7);
      int var1 = A();
      A(alu("sub", var1, 2));
      pc(39242, 1, 10);
      HL(37470);
      pc(39245, 1, 11);
      int var2 = mem(HL(), 39245);
      int var3 = alu("dec", var2);
      wMem(HL(), var3, 39245);
   }

   // $9951: tramo de la ISR: E = columna; pregunta si la entidad la maneja un humano (ENTITY_CONTROL & 0xC0 == 0x80) para dibujarle el indicador encima.
   // @abstraccion Sprite
   public void testEntityIsHumanForMarker() {
      pc(39249, 1, 4);
      E(A());
      pc(39250, 2, 19);
      A(mem(IX() + ENTITY_CONTROL, 39250));
      pc(39253, 1, 7);
      int var1 = A();
      A(alu("and", var1, 192));
      pc(39255, 1, 7);
      int var2 = A();
      alu("cp", var2, 128);
   }

   // $995C: tramo de la ISR: linea de pantalla de arriba del sprite = ENTITY_Y - ENTITY_HEIGHT (altura del salto); fuera si es menor que 33; lo que sigue recorta contra el borde de arriba de la ventana (linea 56).
   // @abstraccion Sprite
   public void spriteTopScreenY() {
      pc(39260, 2, 19);
      A(mem(IX() + ENTITY_Y, 39260));
      pc(39263, 2, 19);
      int var1 = mem(IX() + ENTITY_HEIGHT, 39263);
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(39266, 1, 7);
      int var3 = A();
      alu("cp", var3, 33);
   }

   // $9967: B = linea de arriba del sprite, C = 0; por encima de la linea 56 (borde de arriba de la ventana) hay que recortar.
   // @abstraccion Sprite
   public void testSpriteAboveWindow() {
      pc(39271, 1, 4);
      B(A());
      pc(39272, 1, 7);
      C(0);
      pc(39274, 1, 7);
      int var1 = A();
      alu("cp", var1, 56);
   }

   // $996E: C = 56 - linea: filas del sprite que quedan arriba de la ventana.
   // @abstraccion Sprite
   public void clipSpriteRowsAbove() {
      pc(39278, 1, 7);
      int var1 = A();
      A(alu("sub", var1, 56));
      pc(39280, 1, 4);
      int var2 = A();
      A(alu("cpl", var2));
      pc(39281, 1, 4);
      int var3 = A();
      A(alu("inc", var3));
      pc(39282, 1, 4);
      C(A());
   }

   // $9973: compara C con ENTITY_SPRITE_ROWS.
   // INCIERTO: este uso (C = max(C, campo), y se dibujan 24 - C filas) dice que ENTITY_SPRITE_ROWS son las filas vacias de arriba del buffer, no el alto del sprite.
   // @abstraccion Sprite
   public void testSpriteLeadingRows() {
      pc(39283, 1, 4);
      A(C());
      pc(39284, 2, 19);
      int spriteRows = mem(IX() + ENTITY_SPRITE_ROWS, 39284);
      int var2 = A();
      alu("cp", var2, spriteRows);
   }

   // $9979: C = ENTITY_SPRITE_ROWS: se saltean por lo menos esas filas de arriba del buffer.
   // @abstraccion Sprite
   public void skipSpriteLeadingRows() {
      pc(39289, 2, 19);
      C(mem(IX() + ENTITY_SPRITE_ROWS, 39289));
   }

   // $997C: prepara el volcado de un sprite: SP = buffer pre-renderizado de la entidad + 6 * C (filas recortadas arriba), HL = direccion de pantalla (tabla de lineas + columna E), B' = 24 - C filas.
   // Evidencia: usa ENTITY_SPRITE_BUFFER_LOW/HIGH; cada fila del buffer son 6 bytes (3 POP).
   // @abstraccion Sprite
   public void locateSpriteRows() {
      pc(39292, 1, 4);
      A(C());
      pc(39293, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(39294, 1, 4);
      int var2 = C();
      int var3 = A();
      A(alu("add", var3, var2));
      pc(39295, 1, 4);
      int var4 = A();
      A(alu("rlca", var4));
      pc(39296, 2, 19);
      int var5 = mem(IX() + ENTITY_SPRITE_BUFFER_LOW, 39296);
      int var6 = A();
      A(alu("add", var6, var5));
      pc(39299, 1, 4);
      L(A());
      pc(39300, 1, 7);
      A(0);
      pc(39302, 2, 19);
      int var7 = mem(IX() + ENTITY_SPRITE_BUFFER_HIGH, 39302);
      int var8 = A();
      A(alu("adc", var8, var7));
      pc(39305, 1, 4);
      H(A());
      pc(39306, 1, 6);
      SP(HL());
      pc(39307, 1, 4);
      A(C());
      pc(39308, 1, 4);
      int var9 = B();
      int var10 = A();
      A(alu("add", var10, var9));
      pc(39309, 1, 4);
      L(A());
      pc(39310, 1, 7);
      H(251);
      pc(39312, 1, 4);
      A(E());
      pc(39313, 1, 7);
      int var11 = mem(HL(), 39313);
      int var12 = A();
      A(alu("add", var12, var11));
      pc(39314, 1, 4);
      int var13 = H();
      H(alu("inc", var13));
      pc(39315, 1, 7);
      H(mem(HL(), 39315));
      pc(39316, 1, 4);
      L(A());
      pc(39317, 1, 7);
      A(24);
      pc(39319, 1, 4);
      int var14 = C();
      int var15 = A();
      A(alu("sub", var15, var14));
      pc(39320, 1, 4);
      exx();
      pc(39321, 1, 4);
      B(A());
   }

   // $999A: vuelca una fila de sprite de 3 bytes con mascara: primer byte (HL) = (HL) AND E XOR D; los otros dos = (HL) AND NOT mascara, XOR/OR dato. Baja una linea de pixel.
   // Entrada: SP = fila en el buffer pre-renderizado, HL = pantalla. Los datos salen con POP DE, POP DE, POP BC.
   // Evidencia: 603331 corridas, 1.809.993 escrituras (3 por fila).
   // @abstraccion Sprite
   public void blitSpriteRow() {
      pc(39322, 1, 4);
      exx();
      pc(39323, 1, 10);
      DE(pop());
      pc(39324, 1, 4);
      A(E());
      pc(39325, 1, 7);
      int var1 = mem(HL(), 39325);
      int var2 = A();
      A(alu("and", var2, var1));
      pc(39326, 1, 4);
      int var3 = D();
      int var4 = A();
      A(alu("xor", var4, var3));
      pc(39327, 1, 7);
      int var5 = A();
      wMem(HL(), var5, 39327);
      pc(39328, 1, 4);
      int var6 = L();
      L(alu("inc", var6));
      pc(39329, 1, 10);
      DE(pop());
      pc(39330, 1, 10);
      BC(pop());
      pc(39331, 1, 4);
      A(D());
      pc(39332, 1, 4);
      int var7 = A();
      A(alu("cpl", var7));
      pc(39333, 1, 7);
      int var8 = mem(HL(), 39333);
      int var9 = A();
      A(alu("and", var9, var8));
      pc(39334, 1, 4);
      int var10 = B();
      int var11 = A();
      A(alu("xor", var11, var10));
      pc(39335, 1, 7);
      int var12 = A();
      wMem(HL(), var12, 39335);
      pc(39336, 1, 4);
      int var13 = L();
      L(alu("inc", var13));
      pc(39337, 1, 4);
      A(E());
      pc(39338, 1, 4);
      int var14 = A();
      A(alu("cpl", var14));
      pc(39339, 1, 7);
      int var15 = mem(HL(), 39339);
      int var16 = A();
      A(alu("and", var16, var15));
      pc(39340, 1, 4);
      int var17 = C();
      int var18 = A();
      A(alu("or", var18, var17));
      pc(39341, 1, 7);
      int var19 = A();
      wMem(HL(), var19, 39341);
      pc(39342, 1, 4);
      int var20 = L();
      L(alu("dec", var20));
      pc(39343, 1, 4);
      int var21 = L();
      L(alu("dec", var21));
      pc(39344, 1, 4);
      int var22 = H();
      H(alu("inc", var22));
      pc(39345, 1, 4);
      A(H());
      pc(39346, 1, 7);
      int var23 = A();
      A(alu("and", var23, 7));
   }

   // $99B9: tramo de la ISR: decrementa SPRITE_LOOP_COUNTER; el bucle de sprites sigue mientras no sea negativo.
   // @abstraccion Sprite
   public void nextSpriteInLoop() {
      pc(39353, 1, 10);
      HL(SPRITE_LOOP_COUNTER);
      pc(39356, 1, 11);
      int var1 = mem(HL(), 39356);
      int var2 = alu("dec", var1);
      wMem(HL(), var2, 39356);
   }

   // $99C0: tramo de la ISR (mitad de dibujo), entra en $99D6: prepara el paso de SOUND_TRIGGERS a SOUND_CHANNELS. El bucle que sigue ($99DE/$99E4) copia, por cada disparador distinto de 0, la duracion inicial del canal a su contador y borra el disparador.
   // Evidencia: HL = $92DB, DE = $957E, B = 6; $99DE lee los 6 disparadores 4467 veces cada uno (una por cuadro de dibujo).
   // @abstraccion Sonido
   public void beginSoundTriggerScan() {
      pc(39360, 1, 12);
      pc(39382, 1, 10);
      HL(SOUND_TRIGGERS);
      pc(39385, 1, 10);
      DE(SOUND_CHANNELS);
      pc(39388, 1, 7);
      B(6);
   }

   // $99C2: fin del caracter en blitSpriteRow: L += 32; con acarreo paso al tercio siguiente.
   // @abstraccion Sprite
   public void spriteRowDown() {
      pc(39362, 1, 4);
      A(L());
      pc(39363, 1, 7);
      int var1 = A();
      A(alu("add", var1, 32));
      pc(39365, 1, 4);
      L(A());
   }

   // $99C8: mismo tercio de pantalla: H -= 8 y sigue con la fila siguiente.
   // @abstraccion Sprite
   public void spriteSameScreenThird() {
      pc(39368, 1, 4);
      A(H());
      pc(39369, 1, 7);
      int var1 = A();
      A(alu("sub", var1, 8));
      pc(39371, 1, 4);
      H(A());
      pc(39372, 1, 10);
   }

   // $99CF: H = $58: se termino la pantalla; el sprite queda cortado abajo.
   // @abstraccion Sprite
   public void testSpriteReachedAttributes() {
      pc(39375, 1, 4);
      A(H());
      pc(39376, 1, 7);
      int var1 = A();
      alu("cp", var1, 88);
   }

   // $99DE: por canal (6): lee SOUND_TRIGGERS[i] y el primer byte del canal en SOUND_CHANNELS.
   // @abstraccion Sonido
   public void testSoundTrigger() {
      pc(39390, 1, 7);
      A(mem(HL(), 39390));
      pc(39391, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("or", var2, var1));
      pc(39392, 1, 7);
      A(mem(DE(), 39392));
      pc(39393, 1, 6);
      DE(inc16(DE()));
   }

   // $99E4: hay disparo: copia el primer byte del canal al segundo (el efecto vuelve a empezar) y borra el disparo.
   // @abstraccion Sonido
   public void restartSoundChannel() {
      pc(39396, 1, 7);
      int var1 = A();
      wMem(DE(), var1, 39396);
      pc(39397, 1, 10);
      wMem(HL(), 0, 39397);
   }

   // $99EB: tramo de la ISR del partido: lee Caps Shift (semifila 0xFE, bit 0) y carga en A el estado de pausa (PAUSE_STATE). Z = tecla apretada.
   // Lo que sigue en la ISR es un biestable con antirrebote: 0 jugando -> 0x80 pausado con la tecla apretada -> 0x40 pausado, tecla suelta -> 0xC0 tecla apretada otra vez -> 0 jugando.
   // Evidencia: in( de la semifila 0xFE con mascara 1; 4467 lecturas, una por cuadro de partido.
   // @abstraccion Control
   public void testPauseKey() {
      pc(39403, 1, 7);
      A(254);
      pc(39405, 1, 11);
      A(in(A() << 8 | PORT_KEYBOARD, 39405));
      pc(39407, 1, 7);
      int var1 = A();
      A(alu("and", var1, 1));
      pc(39409, 1, 13);
      A(mem(PAUSE_STATE, 39409));
   }

   // $99FD: tramo de la ISR: con Caps Shift suelta, decide el estado de pausa siguiente (0xC0 -> 0, cualquier otro -> 0x40).
   // @abstraccion Control
   public void nextPauseStateOnKeyRelease() {
      pc(39421, 1, 7);
      int var1 = A();
      alu("cp", var1, 192);
      pc(39423, 1, 7);
      A(0);
   }

   // $9A05: tramo de la ISR: guarda A en PAUSE_STATE.
   // @abstraccion Control
   public void storePauseState() {
      pc(39429, 1, 13);
      int var1 = A();
      wMem(PAUSE_STATE, var1, 39429);
   }

   // $9A08: tramo de la ISR: decrementa BLINK_PHASE y la vuelve a 3 cuando pasa de 0 (ciclo 3,2,1,0 por cuadro de dibujo; readBothPlayersControls la guarda).
   // @abstraccion Sprite
   public void advanceBlinkPhase() {
      pc(39432, 1, 13);
      A(mem(BLINK_PHASE, 39432));
      pc(39435, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
   }

   // $9A13: tramo de la ISR del partido: guarda la fase del parpadeo ($92D3) y lee el control de los dos jugadores a PLAYER1_CONTROLS y PLAYER2_CONTROLS.
   // Corre una vez por cuadro de partido (4467 corridas, igual que la tecla de pausa). Recarga SP desde $9251 (el SP guardado al entrar a la ISR).
   // Evidencia: HL = las dos tablas, llamada a $A939, escritura de $9297 y $9298 (unicos escritores fuera del borrado inicial de $945F).
   // @abstraccion Control
   public void readBothPlayersControls() {
      pc(39443, 1, 13);
      int var1 = A();
      wMem(BLINK_PHASE, var1, 39443);
      pc(39446, 1, 10);
      // jugador 1: tabla -> PLAYER1_CONTROLS; despues lo mismo con el jugador 2
      HL(P1_CONTROL_TABLE);
      pc(39449, 2, 20);
      SP(mem16(ISR_SAVED_SP, 39449));
      pc(39453, 1, 17);
      push(39456);
      int var2 = SP();
      readControls();
      if(!returned(var2)) {
         pc(39456, 1, 13);
         int var3 = A();
         wMem(PLAYER1_CONTROLS, var3, 39456);
         pc(39459, 1, 10);
         HL(P2_CONTROL_TABLE);
         pc(39462, 1, 17);
         push(39465);
         int var4 = SP();
         readControls();
         if(!returned(var4)) {
            pc(39465, 1, 13);
            int var5 = A();
            wMem(PLAYER2_CONTROLS, var5, 39465);
         }
      }
   }

   // $9A2C: fin de la ISR del partido: si no hay pausa llama al sonido ($954F), pone el puerto 0xFE en 0, recupera los registros y habilita interrupciones.
   // El sonido es playSoundEffects ($954F), confirmado en la fase 4. El out de 0 al final apaga el parlante y deja el borde negro.
   // @abstraccion Partido
   public void finishMatchInterrupt() {
      pc(39468, 1, 13);
      A(mem(PAUSE_STATE, 39468));
      pc(39471, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(39472, 1, 10);
      if(flag(64, false)) {
         tstates(7);
         push(39475);
         int var5 = SP();
         playSoundEffects();
         if(unwinding()) {
            return;
         }

         if(returned(var5)) {
            return;
         }
      }

      pc(39475, 1, 7);
      A(0);
      pc(39477, 1, 11);
      int var3 = A() << 8 | 254;
      int var4 = A();
      out(var3, var4);
      pc(39479, 1, 10);
      AF(pop());
      pc(39480, 1, 10);
      BC(pop());
      pc(39481, 1, 10);
      DE(pop());
      pc(39482, 1, 10);
      HL(pop());
      pc(39483, 2, 14);
      IY(pop());
      pc(39485, 2, 14);
      IX(pop());
      pc(39487, 1, 4);
      ei();
   }

   // $9AF3: dibuja una linea inclinada de la cancha (un pixel por linea): carga DE con las dos primeras mascaras (operando generado en $9AF4) y entra en el cuerpo generado.
   // Entrada: HL = direccion de pantalla, B = largo en filas de caracteres.
   // Evidencia: lo llaman los dos bucles de selectPitchEndDiagonals; 36629 corridas del cuerpo.
   // @abstraccion Cancha
   public void drawPitchDiagonal() {
      pc(39667, 1, 10);
      DE(mem16(39668, 39667));
      pc(39670, 1, 4);
      C(H());
      drawPitchDiagonalBody();
      if(!unwinding()) {
         ;
      }
   }

   // $9AF7: cuerpo generado de la linea inclinada: 8 lineas por pasada (2 con DE y 6 LD (HL),n), corriendo un pixel por linea. Despacha a la version que coincide con los 18 bytes generados en $9AFB.
   // Evidencia: 36629 corridas, 293032 escrituras.
   // @abstraccion Cancha
   public void drawPitchDiagonalBody() {
      while(true) {
         int[] var1 = new int[0];
         if(codeHash(39675, 18, var1) == -333224919) {
            drawPitchDiagonalBodyV0();
            return;
         }

         int[] var2 = new int[0];
         if(codeHash(39675, 18, var2) == -1189382339) {
            drawPitchDiagonalBodyV1();
            return;
         }

         int[] var3 = new int[0];
         if(codeHash(39675, 18, var3) == 1585332237) {
            drawPitchDiagonalBodyV2();
            return;
         }

         int[] var4 = new int[0];
         if(codeHash(39675, 18, var4) == 671644598) {
            drawPitchDiagonalBodyV3();
            return;
         }

         int[] var5 = new int[0];
         if(codeHash(39675, 18, var5) == -1539598043) {
            drawPitchDiagonalBodyV4();
            return;
         }

         int[] var6 = new int[0];
         if(codeHash(39675, 18, var6) == 461191754) {
            drawPitchDiagonalBodyV5();
            return;
         }

         int[] var7 = new int[0];
         if(codeHash(39675, 18, var7) == 419347486) {
            drawPitchDiagonalBodyV6();
            return;
         }

         int[] var8 = new int[0];
         if(codeHash(39675, 18, var8) == 39506366) {
            drawPitchDiagonalBodyV7();
            return;
         }

         unknownCodeVariant(39671, 39675, 18);
         pc(39671, 1, 7);
         int var9 = E();
         wMem(HL(), var9, 39671);
         pc(39672, 1, 4);
         int var10 = H();
         H(alu("inc", var10));
         pc(39673, 1, 7);
         int var11 = D();
         wMem(HL(), var11, 39673);
         pc(39674, 1, 4);
         int var12 = H();
         H(alu("inc", var12));
         int[] var13 = new int[0];
         if(codeHash(39675, 18, var13) != -333224919) {
            int[] var30 = new int[0];
            if(codeHash(39675, 18, var30) != -1189382339) {
               int[] var37 = new int[0];
               if(codeHash(39675, 18, var37) != 1585332237) {
                  int[] var44 = new int[0];
                  if(codeHash(39675, 18, var44) != 671644598) {
                     int[] var51 = new int[0];
                     if(codeHash(39675, 18, var51) != -1539598043) {
                        int[] var58 = new int[0];
                        if(codeHash(39675, 18, var58) != 461191754) {
                           int[] var65 = new int[0];
                           if(codeHash(39675, 18, var65) != 419347486) {
                              int[] var72 = new int[0];
                              if(codeHash(39675, 18, var72) != 39506366) {
                                 unknownCodeVariant(39675, 39675, 18);
                                 pc(39675, 1, 10);
                                 wMem(HL(), 54, 39675);
                                 pc(39677, 1, 4);
                                 int var79 = H();
                                 H(alu("inc", var79));
                                 pc(39678, 1, 10);
                                 wMem(HL(), 54, 39678);
                                 pc(39680, 1, 4);
                                 int var80 = H();
                                 H(alu("inc", var80));
                                 pc(39681, 1, 10);
                                 wMem(HL(), 54, 39681);
                                 pc(39683, 1, 4);
                                 int var81 = H();
                                 H(alu("inc", var81));
                                 pc(39684, 1, 10);
                                 wMem(HL(), 54, 39684);
                                 pc(39686, 1, 4);
                                 int var82 = H();
                                 H(alu("inc", var82));
                                 pc(39687, 1, 4);
                                 int var83 = L();
                                 L(alu("dec", var83));
                                 pc(39688, 1, 10);
                                 wMem(HL(), 36, 39688);
                                 pc(39690, 1, 4);
                                 int var84 = H();
                                 H(alu("inc", var84));
                                 pc(39691, 1, 10);
                                 wMem(HL(), 45, 39691);
                              } else {
                                 pc(39675, 1, 10);
                                 wMem(HL(), 32, 16582);
                                 pc(39677, 1, 4);
                                 int var73 = H();
                                 H(alu("inc", var73));
                                 pc(39678, 1, 10);
                                 wMem(HL(), 16, 16585);
                                 pc(39680, 1, 4);
                                 int var74 = H();
                                 H(alu("inc", var74));
                                 pc(39681, 1, 10);
                                 wMem(HL(), 8, 16588);
                                 pc(39683, 1, 4);
                                 int var75 = H();
                                 H(alu("inc", var75));
                                 pc(39684, 1, 10);
                                 wMem(HL(), 4, 16591);
                                 pc(39686, 1, 4);
                                 int var76 = H();
                                 H(alu("inc", var76));
                                 pc(39687, 1, 10);
                                 wMem(HL(), 2, 16594);
                                 pc(39689, 1, 4);
                                 int var77 = H();
                                 H(alu("inc", var77));
                                 pc(39690, 1, 10);
                                 wMem(HL(), 1, 16597);
                                 pc(39692, 1, 4);
                                 int var78 = L();
                                 L(alu("inc", var78));
                              }
                           } else {
                              pc(39675, 1, 10);
                              wMem(HL(), 8, 16561);
                              pc(39677, 1, 4);
                              int var66 = H();
                              H(alu("inc", var66));
                              pc(39678, 1, 10);
                              wMem(HL(), 4, 16564);
                              pc(39680, 1, 4);
                              int var67 = H();
                              H(alu("inc", var67));
                              pc(39681, 1, 10);
                              wMem(HL(), 2, 16567);
                              pc(39683, 1, 4);
                              int var68 = H();
                              H(alu("inc", var68));
                              pc(39684, 1, 10);
                              wMem(HL(), 1, 16570);
                              pc(39686, 1, 4);
                              int var69 = H();
                              H(alu("inc", var69));
                              pc(39687, 1, 4);
                              int var70 = L();
                              L(alu("inc", var70));
                              pc(39688, 1, 10);
                              wMem(HL(), 128, 16574);
                              pc(39690, 1, 4);
                              int var71 = H();
                              H(alu("inc", var71));
                              pc(39691, 1, 10);
                              wMem(HL(), 64, 16577);
                           }
                        } else {
                           pc(39675, 1, 10);
                           wMem(HL(), 2, 16540);
                           pc(39677, 1, 4);
                           int var59 = H();
                           H(alu("inc", var59));
                           pc(39678, 1, 10);
                           wMem(HL(), 1, 16543);
                           pc(39680, 1, 4);
                           int var60 = H();
                           H(alu("inc", var60));
                           pc(39681, 1, 4);
                           int var61 = L();
                           L(alu("inc", var61));
                           pc(39682, 1, 10);
                           wMem(HL(), 128, 16547);
                           pc(39684, 1, 4);
                           int var62 = H();
                           H(alu("inc", var62));
                           pc(39685, 1, 10);
                           wMem(HL(), 64, 16550);
                           pc(39687, 1, 4);
                           int var63 = H();
                           H(alu("inc", var63));
                           pc(39688, 1, 10);
                           wMem(HL(), 32, 16553);
                           pc(39690, 1, 4);
                           int var64 = H();
                           H(alu("inc", var64));
                           pc(39691, 1, 10);
                           wMem(HL(), 16, 16556);
                        }
                     } else {
                        pc(39675, 1, 4);
                        int var52 = L();
                        L(alu("inc", var52));
                        pc(39676, 1, 10);
                        wMem(HL(), 128, 16520);
                        pc(39678, 1, 4);
                        int var53 = H();
                        H(alu("inc", var53));
                        pc(39679, 1, 10);
                        wMem(HL(), 64, 16523);
                        pc(39681, 1, 4);
                        int var54 = H();
                        H(alu("inc", var54));
                        pc(39682, 1, 10);
                        wMem(HL(), 32, 16526);
                        pc(39684, 1, 4);
                        int var55 = H();
                        H(alu("inc", var55));
                        pc(39685, 1, 10);
                        wMem(HL(), 16, 16529);
                        pc(39687, 1, 4);
                        int var56 = H();
                        H(alu("inc", var56));
                        pc(39688, 1, 10);
                        wMem(HL(), 8, 16532);
                        pc(39690, 1, 4);
                        int var57 = H();
                        H(alu("inc", var57));
                        pc(39691, 1, 10);
                        wMem(HL(), 4, 16535);
                     }
                  } else {
                     pc(39675, 1, 10);
                     wMem(HL(), 4, 16498);
                     pc(39677, 1, 4);
                     int var45 = H();
                     H(alu("inc", var45));
                     pc(39678, 1, 10);
                     wMem(HL(), 8, 16501);
                     pc(39680, 1, 4);
                     int var46 = H();
                     H(alu("inc", var46));
                     pc(39681, 1, 10);
                     wMem(HL(), 16, 16504);
                     pc(39683, 1, 4);
                     int var47 = H();
                     H(alu("inc", var47));
                     pc(39684, 1, 10);
                     wMem(HL(), 32, 16507);
                     pc(39686, 1, 4);
                     int var48 = H();
                     H(alu("inc", var48));
                     pc(39687, 1, 10);
                     wMem(HL(), 64, 16510);
                     pc(39689, 1, 4);
                     int var49 = H();
                     H(alu("inc", var49));
                     pc(39690, 1, 10);
                     wMem(HL(), 128, 16513);
                     pc(39692, 1, 4);
                     int var50 = L();
                     L(alu("dec", var50));
                  }
               } else {
                  pc(39675, 1, 4);
                  int var38 = L();
                  L(alu("dec", var38));
                  pc(39676, 1, 10);
                  wMem(HL(), 1, 16478);
                  pc(39678, 1, 4);
                  int var39 = H();
                  H(alu("inc", var39));
                  pc(39679, 1, 10);
                  wMem(HL(), 2, 16481);
                  pc(39681, 1, 4);
                  int var40 = H();
                  H(alu("inc", var40));
                  pc(39682, 1, 10);
                  wMem(HL(), 4, 16484);
                  pc(39684, 1, 4);
                  int var41 = H();
                  H(alu("inc", var41));
                  pc(39685, 1, 10);
                  wMem(HL(), 8, 16487);
                  pc(39687, 1, 4);
                  int var42 = H();
                  H(alu("inc", var42));
                  pc(39688, 1, 10);
                  wMem(HL(), 16, 16490);
                  pc(39690, 1, 4);
                  int var43 = H();
                  H(alu("inc", var43));
                  pc(39691, 1, 10);
                  wMem(HL(), 32, 16493);
               }
            } else {
               pc(39675, 1, 10);
               wMem(HL(), 64, 16456);
               pc(39677, 1, 4);
               int var31 = H();
               H(alu("inc", var31));
               pc(39678, 1, 10);
               wMem(HL(), 128, 16459);
               pc(39680, 1, 4);
               int var32 = H();
               H(alu("inc", var32));
               pc(39681, 1, 4);
               int var33 = L();
               L(alu("dec", var33));
               pc(39682, 1, 10);
               wMem(HL(), 1, 16463);
               pc(39684, 1, 4);
               int var34 = H();
               H(alu("inc", var34));
               pc(39685, 1, 10);
               wMem(HL(), 2, 16466);
               pc(39687, 1, 4);
               int var35 = H();
               H(alu("inc", var35));
               pc(39688, 1, 10);
               wMem(HL(), 4, 16469);
               pc(39690, 1, 4);
               int var36 = H();
               H(alu("inc", var36));
               pc(39691, 1, 10);
               wMem(HL(), 8, 16472);
            }
         } else {
            pc(39675, 1, 10);
            wMem(HL(), 16, 16435);
            pc(39677, 1, 4);
            int var14 = H();
            H(alu("inc", var14));
            pc(39678, 1, 10);
            wMem(HL(), 32, 16438);
            pc(39680, 1, 4);
            int var15 = H();
            H(alu("inc", var15));
            pc(39681, 1, 10);
            wMem(HL(), 64, 16441);
            pc(39683, 1, 4);
            int var16 = H();
            H(alu("inc", var16));
            pc(39684, 1, 10);
            wMem(HL(), 128, 16444);
            pc(39686, 1, 4);
            int var17 = H();
            H(alu("inc", var17));
            pc(39687, 1, 4);
            int var18 = L();
            L(alu("dec", var18));
            pc(39688, 1, 10);
            wMem(HL(), 1, 16448);
            pc(39690, 1, 4);
            int var19 = H();
            H(alu("inc", var19));
            pc(39691, 1, 10);
            wMem(HL(), 2, 16451);
         }

         int[] var20 = new int[0];
         if(codeHash(39675, 18, var20) == -333224919) {
            setNextAddress(58142);
            drawPitchDiagonalBodyV0();
            return;
         }

         int[] var21 = new int[0];
         if(codeHash(39675, 18, var21) == -1189382339) {
            setNextAddress(58182);
            drawPitchDiagonalBodyV1();
            return;
         }

         int[] var22 = new int[0];
         if(codeHash(39675, 18, var22) == 1585332237) {
            setNextAddress(58222);
            drawPitchDiagonalBodyV2();
            return;
         }

         int[] var23 = new int[0];
         if(codeHash(39675, 18, var23) == 671644598) {
            setNextAddress(58262);
            drawPitchDiagonalBodyV3();
            return;
         }

         int[] var24 = new int[0];
         if(codeHash(39675, 18, var24) == -1539598043) {
            setNextAddress(58302);
            drawPitchDiagonalBodyV4();
            return;
         }

         int[] var25 = new int[0];
         if(codeHash(39675, 18, var25) == 461191754) {
            setNextAddress(58342);
            drawPitchDiagonalBodyV5();
            return;
         }

         int[] var26 = new int[0];
         if(codeHash(39675, 18, var26) == 419347486) {
            setNextAddress(58382);
            drawPitchDiagonalBodyV6();
            return;
         }

         int[] var27 = new int[0];
         if(codeHash(39675, 18, var27) == 39506366) {
            setNextAddress(58422);
            drawPitchDiagonalBodyV7();
            return;
         }

         unknownCodeVariant(39693, 39675, 18);
         pc(39693, 1, 4);
         A(L());
         pc(39694, 1, 7);
         int var28 = A();
         A(alu("add", var28, 32));
         pc(39696, 1, 4);
         L(A());
         pc(39697, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            pc(39703, 1, 4);
            int var29 = H();
            H(alu("inc", var29));
            pc(39704, 1, 4);
            C(H());
            pc(39705, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39707, 1, 10);
               return;
            }

            tstates(5);
         } else {
            pc(39699, 1, 4);
            H(C());
            pc(39700, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39702, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $9B1C: pre-renderiza A sprites empezando por la entidad de IY y bajando: guarda SP en el operando de $9C1A (lo va a usar como puntero de escritura) y A en SPRITE_LOOP_COUNTER, y entra en prerenderSpritesLoop.
   // Lo llaman prerenderEntities2To0 (mitad de dibujo) y prerenderEntities6To3AndReadQuitKey (mitad de fisica): el trabajo queda repartido 3 + 4.
   // @abstraccion Sprite
   public void prerenderSprites() {
      pc(39708, 2, 20);
      int var1 = SP();
      wMem16(39962, var1, 39708);
      pc(39712, 1, 13);
      int var2 = A();
      wMem(SPRITE_LOOP_COUNTER, var2, 39712);
      prerenderSpritesLoop();
      if(!unwinding()) {
         ;
      }
   }

   // $9B23: pre-render de un sprite por vuelta: arma en el buffer propio de la entidad su imagen ya desplazada, espejada y con mascara, lista para blitSpriteRow.
   // Por entidad: SP = fin de su buffer (el puntero de la entidad siguiente: IY+83/IY+91); D = 0x00 o 0xFF segun el equipo (ENTITY_IDENTITY bit 7 contra $9283; INCIERTO: seria el relleno de la camiseta); copia a los huecos $9BDA/$9BEC el fragmento de espejo
   // ($9C1D normal o $9C28 que pasa cada byte por la tabla de bits invertidos de $FD00, segun el bit 7 de ENTITY_SPRITE_FRAME) y a $9BDF/$9BF1 el de desplazamiento ($9C33 + 11 * fase, fase = (X - CAMERA_X) & 3);
   // busca la imagen en SPRITE_IMAGE_POINTERS (cuadro * 2: 12 bits de desplazamiento y 4 de alto, que guarda en ENTITY_SPRITE_ROWS) y escribe con PUSH 6 bytes por fila. Suma a PRERENDER_ROWS el costo de cada fragmento.
   // El bucle interno es codigo armado por LDIR: las ramas por codeHash($9BDA, 34) son las 8 versiones (2 espejos por 4 fases) que vio la traduccion.
   // INCIERTO: el formato exacto de la imagen fuente y como se arma la mascara (se leyo la preparacion, no las 8 versiones del bucle).
   // Evidencia: los LDIR a $9BDA, $9BEC, $9BDF y $9BF1; $9248 tiene 67029 escrituras; la zona $D962-$DD51 recibe los buffers (informe de octubre).
   // @abstraccion Sprite
   public void prerenderSpritesLoop() {
      byte entry8 = 0;
      byte entry7 = 0;
      byte entry6 = 0;
      byte entry5 = 0;
      byte entry4 = 0;
      byte entry3 = 0;
      boolean entry2 = false;
      boolean entry = false;

      label284:
      do {
         label282:
         while(true) {
            pc(39715, 2, 19);
            L(mem(IY() + 83, 39715));
            pc(39718, 2, 19);
            H(mem(IY() + 91, 39718));
            pc(39721, 1, 6);
            SP(HL());
            pc(39722, 1, 13);
            A(mem(FIRST_TEAM_SIDE, 39722));
            pc(39725, 2, 19);
            int var1 = mem(IY() + ENTITY_IDENTITY, 39725);
            int var2 = A();
            A(alu("xor", var2, var1));
            pc(39728, 1, 4);
            int var3 = A();
            A(alu("rlca", var3));
            pc(39729, 1, 7);
            A(255);
            pc(39731, 1, 7);
            int var4 = A();
            A(alu("adc", var4, 0));
            pc(39733, 1, 4);
            D(A());
            pc(39734, 2, 19);
            A(mem(IY() + ENTITY_IDENTITY, 39734));
            pc(39737, 1, 7);
            int var5 = A();
            A(alu("and", var5, 127));
            pc(39739, 1, 7);
            A(255);
            pc(39741, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               pc(39743, 1, 4);
               int var6 = A();
               A(alu("inc", var6));
            }

            pc(39744, 1, 4);
            L(A());
            pc(39745, 1, 4);
            exx();
            pc(39746, 2, 19);
            A(mem(IY() + ENTITY_SPRITE_FRAME, 39746));
            pc(39749, 1, 4);
            int var7 = A();
            A(alu("rlca", var7));
            // fragmento de espejo segun el bit 7 del cuadro: $9C1D (normal) o $9C28 (por la tabla de bits invertidos), 5 bytes a $9BDA y 5 a $9BEC
            pc(39750, 1, 10);
            HL(39965);
            pc(39753, 1, 7);
            if(flag(1, true)) {
               tstates(5);
            } else {
               pc(39755, 1, 10);
               HL(39976);
            }

            pc(39758, 1, 10);
            DE(39898);
            pc(39761, 1, 10);
            BC(5);
            pc(39764, 2, 21);
            ldir(39764);
            pc(39766, 1, 7);
            C(5);
            pc(39768, 1, 10);
            DE(39916);
            pc(39771, 2, 21);
            ldir(39771);
            pc(39773, 1, 13);
            A(mem(PRERENDER_ROWS, 39773));
            pc(39776, 1, 7);
            int var8 = mem(HL(), 39776);
            int var9 = A();
            A(alu("add", var9, var8));
            pc(39777, 1, 13);
            int var10 = A();
            wMem(PRERENDER_ROWS, var10, 39777);
            // fase horizontal = (X - CAMERA_X) & 3: fragmento de desplazamiento de 11 bytes desde $9C33 + 11 * fase a $9BDF y $9BF1
            pc(39780, 1, 13);
            A(mem(CAMERA_X, 39780));
            pc(39783, 1, 10);
            BC(11);
            pc(39786, 1, 4);
            E(A());
            pc(39787, 2, 19);
            A(mem(IY() + ENTITY_X_LOW, 39787));
            pc(39790, 1, 4);
            int var11 = E();
            int var12 = A();
            A(alu("sub", var12, var11));
            pc(39791, 1, 7);
            int var13 = A();
            A(alu("and", var13, 3));
            pc(39793, 1, 4);
            E(A());
            pc(39794, 1, 4);
            int var14 = A();
            A(alu("rlca", var14));
            pc(39795, 1, 4);
            int var15 = A();
            A(alu("rlca", var15));
            pc(39796, 1, 4);
            int var16 = A();
            A(alu("rlca", var16));
            pc(39797, 1, 4);
            D(A());
            pc(39798, 1, 4);
            int var17 = A();
            A(alu("rlca", var17));
            pc(39799, 1, 4);
            int var18 = D();
            int var19 = A();
            A(alu("add", var19, var18));
            pc(39800, 1, 4);
            int var20 = E();
            int var21 = A();
            A(alu("sub", var21, var20));
            pc(39801, 1, 4);
            E(A());
            pc(39802, 1, 4);
            D(B());
            pc(39803, 1, 10);
            HL(39987);
            pc(39806, 1, 11);
            int var22 = DE();
            int var23 = HL();
            HL(alu("add16", var23, var22));
            pc(39807, 1, 10);
            DE(39903);
            pc(39810, 2, 21);
            ldir(39810);
            pc(39812, 1, 10);
            DE(39921);
            pc(39815, 1, 7);
            C(11);
            pc(39817, 2, 21);
            ldir(39817);
            pc(39819, 1, 13);
            A(mem(PRERENDER_ROWS, 39819));
            pc(39822, 1, 7);
            int var24 = mem(HL(), 39822);
            int var25 = A();
            A(alu("add", var25, var24));
            pc(39823, 1, 13);
            int var26 = A();
            wMem(PRERENDER_ROWS, var26, 39823);
            // imagen del cuadro: SPRITE_IMAGE_POINTERS[cuadro]; el alto va a ENTITY_SPRITE_ROWS
            pc(39826, 2, 19);
            A(mem(IY() + ENTITY_SPRITE_FRAME, 39826));
            pc(39829, 2, 8);
            int var27 = A();
            A(alu("sla", var27));
            pc(39831, 1, 7);
            int var28 = A();
            A(alu("add", var28, 86));
            pc(39833, 1, 4);
            L(A());
            pc(39834, 1, 7);
            A(0);
            pc(39836, 1, 7);
            int var29 = A();
            A(alu("adc", var29, 222));
            pc(39838, 1, 4);
            H(A());
            pc(39839, 1, 7);
            E(mem(HL(), 39839));
            pc(39840, 1, 6);
            HL(inc16(HL()));
            pc(39841, 1, 7);
            A(mem(HL(), 39841));
            pc(39842, 1, 4);
            C(A());
            pc(39843, 1, 7);
            int var30 = A();
            A(alu("and", var30, 15));
            pc(39845, 1, 4);
            D(A());
            pc(39846, 1, 4);
            exAF(AF());
            pc(39847, 1, 4);
            A(C());
            pc(39848, 1, 4);
            int var31 = A();
            A(alu("rrca", var31));
            pc(39849, 1, 4);
            int var32 = A();
            A(alu("rrca", var32));
            pc(39850, 1, 4);
            int var33 = A();
            A(alu("rrca", var33));
            pc(39851, 1, 4);
            int var34 = A();
            A(alu("rrca", var34));
            pc(39852, 1, 7);
            int var35 = A();
            A(alu("and", var35, 15));
            pc(39854, 2, 19);
            int var36 = IY() + ENTITY_SPRITE_ROWS;
            int var37 = A();
            wMem(var36, var37, 39854);
            pc(39857, 1, 10);
            HL(SPRITE_IMAGE_POINTERS);
            pc(39860, 1, 11);
            int var38 = DE();
            int var39 = HL();
            HL(alu("add16", var39, var38));
            pc(39861, 1, 11);
            int var40 = DE();
            int var41 = HL();
            HL(alu("add16", var41, var40));
            pc(39862, 1, 4);
            exx();
            pc(39863, 1, 4);
            B(A());
            pc(39864, 1, 4);
            int var42 = E();
            int var43 = A();
            A(alu("and", var43, var42));
            pc(39865, 1, 4);
            C(A());
            pc(39866, 1, 4);
            A(B());
            pc(39867, 1, 4);
            int var44 = A();
            A(alu("cpl", var44));
            pc(39868, 1, 7);
            int var45 = A();
            A(alu("add", var45, 25));
            pc(39870, 1, 4);
            B(A());

            label279:
            while(true) {
               int[] var46 = new int[0];
               if(codeHash(39898, 34, var46) == 1639923450) {
                  break;
               }

               label276: {
                  label275: {
                     label294: {
                        int[] var73 = new int[0];
                        if(codeHash(39898, 34, var73) != 846401861) {
                           label303: {
                              label269: {
                                 int[] var124 = new int[0];
                                 if(codeHash(39898, 34, var124) != 99857861) {
                                    int[] var370 = new int[0];
                                    if(codeHash(39898, 34, var370) == 755222199) {
                                       break label275;
                                    }

                                    int[] var371 = new int[0];
                                    if(codeHash(39898, 34, var371) == 796475031) {
                                       break label276;
                                    }

                                    int[] var372 = new int[0];
                                    if(codeHash(39898, 34, var372) != 943306280) {
                                       int[] var373 = new int[0];
                                       if(codeHash(39898, 34, var373) != 1689850280) {
                                          int[] var374 = new int[0];
                                          if(codeHash(39898, 34, var374) != 1598670618) {
                                             unknownCodeVariant(39871, 39898, 34);
                                             pc(39871, 1, 4);
                                             exx();
                                             pc(39872, 1, 6);
                                             HL(dec16(HL()));
                                             pc(39873, 1, 7);
                                             E(mem(HL(), 39873));
                                             pc(39874, 1, 4);
                                             int var375 = L();
                                             L(alu("dec", var375));
                                             pc(39875, 1, 4);
                                             A(E());
                                             pc(39876, 1, 7);
                                             int var376 = mem(HL(), 39876);
                                             int var377 = A();
                                             A(alu("or", var377, var376));
                                             pc(39877, 1, 4);
                                             C(A());
                                             pc(39878, 1, 4);
                                             int var378 = E();
                                             int var379 = A();
                                             A(alu("xor", var379, var378));
                                             pc(39879, 1, 4);
                                             exx();
                                             pc(39880, 1, 4);
                                             int var380 = D();
                                             int var381 = A();
                                             A(alu("and", var381, var380));
                                             pc(39881, 1, 4);
                                             exx();
                                             pc(39882, 1, 7);
                                             int var382 = mem(HL(), 39882);
                                             int var383 = A();
                                             A(alu("xor", var383, var382));
                                             pc(39883, 1, 4);
                                             E(A());
                                             pc(39884, 1, 4);
                                             int var384 = L();
                                             L(alu("dec", var384));
                                             pc(39885, 1, 7);
                                             D(mem(HL(), 39885));
                                             pc(39886, 1, 4);
                                             int var385 = L();
                                             L(alu("dec", var385));
                                             pc(39887, 1, 4);
                                             A(D());
                                             pc(39888, 1, 7);
                                             int var386 = mem(HL(), 39888);
                                             int var387 = A();
                                             A(alu("or", var387, var386));
                                             pc(39889, 1, 4);
                                             B(A());
                                             pc(39890, 1, 4);
                                             int var388 = D();
                                             int var389 = A();
                                             A(alu("xor", var389, var388));
                                             pc(39891, 1, 4);
                                             exx();
                                             pc(39892, 1, 4);
                                             int var390 = D();
                                             int var391 = A();
                                             A(alu("and", var391, var390));
                                             pc(39893, 1, 4);
                                             exx();
                                             pc(39894, 1, 7);
                                             int var392 = mem(HL(), 39894);
                                             int var393 = A();
                                             A(alu("xor", var393, var392));
                                             pc(39895, 1, 11);
                                             push(BC());
                                             pc(39896, 1, 4);
                                             C(A());
                                             pc(39897, 1, 4);
                                             exHLDE();
                                             pc(39898, 1, 4);
                                             A(C());
                                             pc(39899, 1, 10);
                                             untranslated(27006);
                                             return;
                                          }
                                          break label294;
                                       }
                                       break label269;
                                    }

                                    entry = true;
                                 }

                                 label268:
                                 while(true) {
                                    if(entry) {
                                       entry = false;
                                       entry2 = true;
                                    } else {
                                       pc(39871, 1, 4);
                                       exx();
                                       pc(39872, 1, 6);
                                       HL(dec16(HL()));
                                       pc(39873, 1, 7);
                                       E(mem(HL(), 57540));
                                       pc(39874, 1, 4);
                                       int var125 = L();
                                       L(alu("dec", var125));
                                       pc(39875, 1, 4);
                                       A(E());
                                       pc(39876, 1, 7);
                                       int var126 = mem(HL(), 57543);
                                       int var127 = A();
                                       A(alu("or", var127, var126));
                                       pc(39877, 1, 4);
                                       C(A());
                                       pc(39878, 1, 4);
                                       int var128 = E();
                                       int var129 = A();
                                       A(alu("xor", var129, var128));
                                       pc(39879, 1, 4);
                                       exx();
                                       pc(39880, 1, 4);
                                       int var130 = D();
                                       int var131 = A();
                                       A(alu("and", var131, var130));
                                       pc(39881, 1, 4);
                                       exx();
                                       pc(39882, 1, 7);
                                       int var132 = mem(HL(), 57549);
                                       int var133 = A();
                                       A(alu("xor", var133, var132));
                                       pc(39883, 1, 4);
                                       E(A());
                                       pc(39884, 1, 4);
                                       int var134 = L();
                                       L(alu("dec", var134));
                                       pc(39885, 1, 7);
                                       D(mem(HL(), 57552));
                                       pc(39886, 1, 4);
                                       int var135 = L();
                                       L(alu("dec", var135));
                                       pc(39887, 1, 4);
                                       A(D());
                                       pc(39888, 1, 7);
                                       int var136 = mem(HL(), 57555);
                                       int var137 = A();
                                       A(alu("or", var137, var136));
                                       pc(39889, 1, 4);
                                       B(A());
                                       pc(39890, 1, 4);
                                       int var138 = D();
                                       int var139 = A();
                                       A(alu("xor", var139, var138));
                                       pc(39891, 1, 4);
                                       exx();
                                       pc(39892, 1, 4);
                                       int var140 = D();
                                       int var141 = A();
                                       A(alu("and", var141, var140));
                                       pc(39893, 1, 4);
                                       exx();
                                       pc(39894, 1, 7);
                                       int var142 = mem(HL(), 57561);
                                       int var143 = A();
                                       A(alu("xor", var143, var142));
                                       pc(39895, 1, 11);
                                       push(BC());
                                       pc(39896, 1, 4);
                                       C(A());
                                       pc(39897, 1, 4);
                                       exHLDE();
                                       pc(39898, 1, 7);
                                       H(253);
                                       pc(39900, 1, 7);
                                       A(mem(HL(), 57567));
                                       pc(39901, 1, 4);
                                       L(C());
                                       pc(39902, 1, 7);
                                       L(mem(HL(), 57569));
                                       pc(39903, 1, 4);
                                       H(L());
                                       pc(39904, 1, 7);
                                       L(0);
                                       pc(39906, 1, 4);
                                       int var144 = A();
                                       A(alu("rra", var144));
                                       pc(39907, 2, 8);
                                       int var145 = H();
                                       H(alu("rr", var145));
                                       pc(39909, 2, 8);
                                       int var146 = L();
                                       L(alu("rr", var146));
                                       pc(39911, 1, 10);
                                    }

                                    while(true) {
                                       if(entry2) {
                                          entry2 = false;
                                       } else {
                                          pc(40079, 1, 4);
                                          int var147 = A();
                                          A(alu("rra", var147));
                                          pc(40080, 2, 8);
                                          int var148 = H();
                                          H(alu("rr", var148));
                                          pc(40082, 2, 8);
                                          int var149 = L();
                                          L(alu("rr", var149));
                                          pc(40084, 1, 10);
                                          int[] var150 = new int[0];
                                          if(codeHash(39898, 34, var150) == 1639923450) {
                                             entry3 = 1;
                                             break label279;
                                          }

                                          int[] var151 = new int[0];
                                          if(codeHash(39898, 34, var151) == 846401861) {
                                             entry4 = 1;
                                             break label303;
                                          }

                                          int[] var152 = new int[0];
                                          if(codeHash(39898, 34, var152) != 99857861) {
                                             int[] var362 = new int[0];
                                             if(codeHash(39898, 34, var362) == 755222199) {
                                                entry5 = 1;
                                                break label275;
                                             }

                                             int[] var363 = new int[0];
                                             if(codeHash(39898, 34, var363) == 796475031) {
                                                entry6 = 1;
                                                break label276;
                                             }

                                             int[] var364 = new int[0];
                                             if(codeHash(39898, 34, var364) != 943306280) {
                                                int[] var368 = new int[0];
                                                if(codeHash(39898, 34, var368) != 1689850280) {
                                                   int[] var369 = new int[0];
                                                   if(codeHash(39898, 34, var369) != 1598670618) {
                                                      unknownCodeVariant(39914, 39898, 34);
                                                      pc(39914, 1, 4);
                                                      exAF(AF());
                                                      pc(39915, 1, 19);
                                                      HL(ex_iSP_REG(HL()));
                                                      pc(39916, 1, 4);
                                                      A(B());
                                                      pc(39917, 1, 10);
                                                      untranslated(26750);
                                                      return;
                                                   }

                                                   entry8 = 1;
                                                   break label294;
                                                }

                                                entry7 = 1;
                                                break label268;
                                             }

                                             pc(39914, 1, 4);
                                             exAF(AF());
                                             pc(39915, 1, 19);
                                             HL(ex_iSP_REG(HL()));
                                             pc(39916, 1, 4);
                                             A(B());
                                             pc(39917, 1, 10);
                                             pc(39921, 1, 4);
                                             H(L());
                                             pc(39922, 1, 7);
                                             L(0);
                                             pc(39924, 1, 4);
                                             int var365 = A();
                                             A(alu("rra", var365));
                                             pc(39925, 2, 8);
                                             int var366 = H();
                                             H(alu("rr", var366));
                                             pc(39927, 2, 8);
                                             int var367 = L();
                                             L(alu("rr", var367));
                                             pc(39929, 1, 10);
                                          } else {
                                             pc(39914, 1, 4);
                                             exAF(AF());
                                             pc(39915, 1, 19);
                                             HL(ex_iSP_REG(HL()));
                                             pc(39916, 1, 7);
                                             H(253);
                                             pc(39918, 1, 7);
                                             A(mem(HL(), 57585));
                                             pc(39919, 1, 4);
                                             L(B());
                                             pc(39920, 1, 7);
                                             L(mem(HL(), 57587));
                                             pc(39921, 1, 4);
                                             H(L());
                                             pc(39922, 1, 7);
                                             L(0);
                                             pc(39924, 1, 4);
                                             int var153 = A();
                                             A(alu("rra", var153));
                                             pc(39925, 2, 8);
                                             int var154 = H();
                                             H(alu("rr", var154));
                                             pc(39927, 2, 8);
                                             int var155 = L();
                                             L(alu("rr", var155));
                                             pc(39929, 1, 10);
                                          }

                                          pc(40087, 1, 4);
                                          int var156 = A();
                                          A(alu("rra", var156));
                                          pc(40088, 2, 8);
                                          int var157 = H();
                                          H(alu("rr", var157));
                                          pc(40090, 2, 8);
                                          int var158 = L();
                                          L(alu("rr", var158));
                                          pc(40092, 1, 10);
                                          int[] var159 = new int[0];
                                          if(codeHash(39898, 34, var159) == 1639923450) {
                                             entry3 = 2;
                                             break label279;
                                          }

                                          int[] var160 = new int[0];
                                          if(codeHash(39898, 34, var160) == 846401861) {
                                             entry4 = 2;
                                             break label303;
                                          }

                                          int[] var161 = new int[0];
                                          if(codeHash(39898, 34, var161) == 99857861) {
                                             pc(39932, 1, 11);
                                             push(HL());
                                             pc(39933, 1, 4);
                                             int var162 = A();
                                             A(alu("cpl", var162));
                                             pc(39934, 1, 4);
                                             L(A());
                                             pc(39935, 1, 4);
                                             exAF(AF());
                                             pc(39936, 1, 4);
                                             H(A());
                                             pc(39937, 1, 11);
                                             push(HL());
                                             pc(39938, 1, 4);
                                             exHLDE();
                                             pc(39939, 1, 4);
                                             exx();
                                             pc(39940, 1, 4);
                                             A(D());
                                             pc(39941, 1, 4);
                                             int var163 = L();
                                             int var164 = A();
                                             A(alu("xor", var164, var163));
                                             pc(39942, 1, 4);
                                             D(A());
                                             pc(39943, 1, 8);
                                             B(B() - 1 & 255);
                                             if(B() != 0) {
                                                tstates(5);
                                             } else {
                                                pc(39945, 1, 4);
                                                A(C());
                                                pc(39946, 1, 4);
                                                C(B());
                                                pc(39947, 1, 4);
                                                B(A());
                                                pc(39948, 1, 4);
                                                int var165 = A();
                                                int var166 = A();
                                                A(alu("and", var166, var165));
                                                pc(39949, 1, 10);
                                                if(!flag(64, true)) {
                                                   pc(39952, 2, 10);
                                                   IY(dec16(IY()));
                                                   pc(39954, 1, 10);
                                                   HL(SPRITE_LOOP_COUNTER);
                                                   pc(39957, 1, 11);
                                                   int var167 = mem(HL(), 57624);
                                                   int var168 = alu("dec", var167);
                                                   wMem(HL(), var168, 57624);
                                                   pc(39958, 1, 10);
                                                   if(!flag(64, true)) {
                                                      pc(39961, 1, 10);
                                                      SP(mem16(39962, 57628));
                                                      pc(39964, 1, 10);
                                                      return;
                                                   }
                                                   continue label282;
                                                }
                                             }
                                             break;
                                          }

                                          int[] var169 = new int[0];
                                          if(codeHash(39898, 34, var169) == 755222199) {
                                             entry5 = 2;
                                             break label275;
                                          }

                                          int[] var208 = new int[0];
                                          if(codeHash(39898, 34, var208) == 796475031) {
                                             entry6 = 2;
                                             break label276;
                                          }

                                          int[] var235 = new int[0];
                                          if(codeHash(39898, 34, var235) != 943306280) {
                                             int[] var265 = new int[0];
                                             if(codeHash(39898, 34, var265) != 1689850280) {
                                                int[] var316 = new int[0];
                                                if(codeHash(39898, 34, var316) != 1598670618) {
                                                   unknownCodeVariant(39932, 39898, 34);
                                                   pc(39932, 1, 11);
                                                   push(HL());
                                                   pc(39933, 1, 4);
                                                   int var355 = A();
                                                   A(alu("cpl", var355));
                                                   pc(39934, 1, 4);
                                                   L(A());
                                                   pc(39935, 1, 4);
                                                   exAF(AF());
                                                   pc(39936, 1, 4);
                                                   H(A());
                                                   pc(39937, 1, 11);
                                                   push(HL());
                                                   pc(39938, 1, 4);
                                                   exHLDE();
                                                   pc(39939, 1, 4);
                                                   exx();
                                                   pc(39940, 1, 4);
                                                   A(D());
                                                   pc(39941, 1, 4);
                                                   int var356 = L();
                                                   int var357 = A();
                                                   A(alu("xor", var357, var356));
                                                   pc(39942, 1, 4);
                                                   D(A());
                                                   pc(39943, 1, 8);
                                                   B(B() - 1 & 255);
                                                   if(B() != 0) {
                                                      tstates(5);
                                                   } else {
                                                      pc(39945, 1, 4);
                                                      A(C());
                                                      pc(39946, 1, 4);
                                                      C(B());
                                                      pc(39947, 1, 4);
                                                      B(A());
                                                      pc(39948, 1, 4);
                                                      int var358 = A();
                                                      int var359 = A();
                                                      A(alu("and", var359, var358));
                                                      pc(39949, 1, 10);
                                                      if(!flag(64, true)) {
                                                         pc(39952, 2, 10);
                                                         IY(dec16(IY()));
                                                         pc(39954, 1, 10);
                                                         HL(SPRITE_LOOP_COUNTER);
                                                         pc(39957, 1, 11);
                                                         int var360 = mem(HL(), 39957);
                                                         int var361 = alu("dec", var360);
                                                         wMem(HL(), var361, 39957);
                                                         pc(39958, 1, 10);
                                                         continue label284;
                                                      }
                                                   }
                                                   continue label279;
                                                }

                                                entry8 = 2;
                                                break label294;
                                             }

                                             entry7 = 2;
                                             break label268;
                                          }

                                          pc(39932, 1, 11);
                                          push(HL());
                                          pc(39933, 1, 4);
                                          int var236 = A();
                                          A(alu("cpl", var236));
                                          pc(39934, 1, 4);
                                          L(A());
                                          pc(39935, 1, 4);
                                          exAF(AF());
                                          pc(39936, 1, 4);
                                          H(A());
                                          pc(39937, 1, 11);
                                          push(HL());
                                          pc(39938, 1, 4);
                                          exHLDE();
                                          pc(39939, 1, 4);
                                          exx();
                                          pc(39940, 1, 4);
                                          A(D());
                                          pc(39941, 1, 4);
                                          int var237 = L();
                                          int var238 = A();
                                          A(alu("xor", var238, var237));
                                          pc(39942, 1, 4);
                                          D(A());
                                          pc(39943, 1, 8);
                                          B(B() - 1 & 255);
                                          if(B() != 0) {
                                             tstates(5);
                                          } else {
                                             pc(39945, 1, 4);
                                             A(C());
                                             pc(39946, 1, 4);
                                             C(B());
                                             pc(39947, 1, 4);
                                             B(A());
                                             pc(39948, 1, 4);
                                             int var239 = A();
                                             int var240 = A();
                                             A(alu("and", var240, var239));
                                             pc(39949, 1, 10);
                                             if(!flag(64, true)) {
                                                pc(39952, 2, 10);
                                                IY(dec16(IY()));
                                                pc(39954, 1, 10);
                                                HL(SPRITE_LOOP_COUNTER);
                                                pc(39957, 1, 11);
                                                int var263 = mem(HL(), 57915);
                                                int var264 = alu("dec", var263);
                                                wMem(HL(), var264, 57915);
                                                pc(39958, 1, 10);
                                                if(!flag(64, true)) {
                                                   pc(39961, 1, 10);
                                                   SP(mem16(39962, 57919));
                                                   pc(39964, 1, 10);
                                                   return;
                                                }
                                                continue label282;
                                             }
                                          }
                                       }

                                       pc(39871, 1, 4);
                                       exx();
                                       pc(39872, 1, 6);
                                       HL(dec16(HL()));
                                       pc(39873, 1, 7);
                                       E(mem(HL(), 57831));
                                       pc(39874, 1, 4);
                                       int var241 = L();
                                       L(alu("dec", var241));
                                       pc(39875, 1, 4);
                                       A(E());
                                       pc(39876, 1, 7);
                                       int var242 = mem(HL(), 57834);
                                       int var243 = A();
                                       A(alu("or", var243, var242));
                                       pc(39877, 1, 4);
                                       C(A());
                                       pc(39878, 1, 4);
                                       int var244 = E();
                                       int var245 = A();
                                       A(alu("xor", var245, var244));
                                       pc(39879, 1, 4);
                                       exx();
                                       pc(39880, 1, 4);
                                       int var246 = D();
                                       int var247 = A();
                                       A(alu("and", var247, var246));
                                       pc(39881, 1, 4);
                                       exx();
                                       pc(39882, 1, 7);
                                       int var248 = mem(HL(), 57840);
                                       int var249 = A();
                                       A(alu("xor", var249, var248));
                                       pc(39883, 1, 4);
                                       E(A());
                                       pc(39884, 1, 4);
                                       int var250 = L();
                                       L(alu("dec", var250));
                                       pc(39885, 1, 7);
                                       D(mem(HL(), 57843));
                                       pc(39886, 1, 4);
                                       int var251 = L();
                                       L(alu("dec", var251));
                                       pc(39887, 1, 4);
                                       A(D());
                                       pc(39888, 1, 7);
                                       int var252 = mem(HL(), 57846);
                                       int var253 = A();
                                       A(alu("or", var253, var252));
                                       pc(39889, 1, 4);
                                       B(A());
                                       pc(39890, 1, 4);
                                       int var254 = D();
                                       int var255 = A();
                                       A(alu("xor", var255, var254));
                                       pc(39891, 1, 4);
                                       exx();
                                       pc(39892, 1, 4);
                                       int var256 = D();
                                       int var257 = A();
                                       A(alu("and", var257, var256));
                                       pc(39893, 1, 4);
                                       exx();
                                       pc(39894, 1, 7);
                                       int var258 = mem(HL(), 57852);
                                       int var259 = A();
                                       A(alu("xor", var259, var258));
                                       pc(39895, 1, 11);
                                       push(BC());
                                       pc(39896, 1, 4);
                                       C(A());
                                       pc(39897, 1, 4);
                                       exHLDE();
                                       pc(39898, 1, 4);
                                       A(C());
                                       pc(39899, 1, 10);
                                       pc(39903, 1, 4);
                                       H(L());
                                       pc(39904, 1, 7);
                                       L(0);
                                       pc(39906, 1, 4);
                                       int var260 = A();
                                       A(alu("rra", var260));
                                       pc(39907, 2, 8);
                                       int var261 = H();
                                       H(alu("rr", var261));
                                       pc(39909, 2, 8);
                                       int var262 = L();
                                       L(alu("rr", var262));
                                       pc(39911, 1, 10);
                                    }
                                 }
                              }

                              while(true) {
                                 label188: {
                                    switch(entry7) {
                                    case 1:
                                       entry7 = 0;
                                       break;
                                    case 2:
                                       entry7 = 0;
                                       break label188;
                                    default:
                                       pc(39871, 1, 4);
                                       exx();
                                       pc(39872, 1, 6);
                                       HL(dec16(HL()));
                                       pc(39873, 1, 7);
                                       E(mem(HL(), 57928));
                                       pc(39874, 1, 4);
                                       int var271 = L();
                                       L(alu("dec", var271));
                                       pc(39875, 1, 4);
                                       A(E());
                                       pc(39876, 1, 7);
                                       int var272 = mem(HL(), 57931);
                                       int var273 = A();
                                       A(alu("or", var273, var272));
                                       pc(39877, 1, 4);
                                       C(A());
                                       pc(39878, 1, 4);
                                       int var274 = E();
                                       int var275 = A();
                                       A(alu("xor", var275, var274));
                                       pc(39879, 1, 4);
                                       exx();
                                       pc(39880, 1, 4);
                                       int var276 = D();
                                       int var277 = A();
                                       A(alu("and", var277, var276));
                                       pc(39881, 1, 4);
                                       exx();
                                       pc(39882, 1, 7);
                                       int var278 = mem(HL(), 57937);
                                       int var279 = A();
                                       A(alu("xor", var279, var278));
                                       pc(39883, 1, 4);
                                       E(A());
                                       pc(39884, 1, 4);
                                       int var280 = L();
                                       L(alu("dec", var280));
                                       pc(39885, 1, 7);
                                       D(mem(HL(), 57940));
                                       pc(39886, 1, 4);
                                       int var281 = L();
                                       L(alu("dec", var281));
                                       pc(39887, 1, 4);
                                       A(D());
                                       pc(39888, 1, 7);
                                       int var282 = mem(HL(), 57943);
                                       int var283 = A();
                                       A(alu("or", var283, var282));
                                       pc(39889, 1, 4);
                                       B(A());
                                       pc(39890, 1, 4);
                                       int var284 = D();
                                       int var285 = A();
                                       A(alu("xor", var285, var284));
                                       pc(39891, 1, 4);
                                       exx();
                                       pc(39892, 1, 4);
                                       int var286 = D();
                                       int var287 = A();
                                       A(alu("and", var287, var286));
                                       pc(39893, 1, 4);
                                       exx();
                                       pc(39894, 1, 7);
                                       int var288 = mem(HL(), 57949);
                                       int var289 = A();
                                       A(alu("xor", var289, var288));
                                       pc(39895, 1, 11);
                                       push(BC());
                                       pc(39896, 1, 4);
                                       C(A());
                                       pc(39897, 1, 4);
                                       exHLDE();
                                       pc(39898, 1, 4);
                                       A(C());
                                       pc(39899, 1, 10);
                                       pc(39903, 1, 4);
                                       H(A());
                                       pc(39904, 1, 7);
                                       A(0);
                                       pc(39906, 1, 11);
                                       int var290 = HL();
                                       int var291 = HL();
                                       HL(alu("add16", var291, var290));
                                       pc(39907, 1, 4);
                                       int var292 = A();
                                       A(alu("rla", var292));
                                       pc(39908, 1, 11);
                                       int var293 = HL();
                                       int var294 = HL();
                                       HL(alu("add16", var294, var293));
                                       pc(39909, 1, 4);
                                       int var295 = A();
                                       A(alu("rla", var295));
                                       pc(39910, 1, 11);
                                       int var296 = HL();
                                       int var297 = HL();
                                       HL(alu("add16", var297, var296));
                                       pc(39911, 1, 4);
                                       int var298 = A();
                                       A(alu("rla", var298));
                                       pc(39912, 1, 11);
                                       int var299 = HL();
                                       int var300 = HL();
                                       HL(alu("add16", var300, var299));
                                       pc(39913, 1, 4);
                                       int var301 = A();
                                       A(alu("rla", var301));
                                    }

                                    pc(39914, 1, 4);
                                    exAF(AF());
                                    pc(39915, 1, 19);
                                    HL(ex_iSP_REG(HL()));
                                    pc(39916, 1, 4);
                                    A(B());
                                    pc(39917, 1, 10);
                                    pc(39921, 1, 4);
                                    H(A());
                                    pc(39922, 1, 7);
                                    A(0);
                                    pc(39924, 1, 11);
                                    int var302 = HL();
                                    int var303 = HL();
                                    HL(alu("add16", var303, var302));
                                    pc(39925, 1, 4);
                                    int var304 = A();
                                    A(alu("rla", var304));
                                    pc(39926, 1, 11);
                                    int var305 = HL();
                                    int var306 = HL();
                                    HL(alu("add16", var306, var305));
                                    pc(39927, 1, 4);
                                    int var307 = A();
                                    A(alu("rla", var307));
                                    pc(39928, 1, 11);
                                    int var308 = HL();
                                    int var309 = HL();
                                    HL(alu("add16", var309, var308));
                                    pc(39929, 1, 4);
                                    int var310 = A();
                                    A(alu("rla", var310));
                                    pc(39930, 1, 11);
                                    int var311 = HL();
                                    int var312 = HL();
                                    HL(alu("add16", var312, var311));
                                    pc(39931, 1, 4);
                                    int var313 = A();
                                    A(alu("rla", var313));
                                 }

                                 pc(39932, 1, 11);
                                 push(HL());
                                 pc(39933, 1, 4);
                                 int var266 = A();
                                 A(alu("cpl", var266));
                                 pc(39934, 1, 4);
                                 L(A());
                                 pc(39935, 1, 4);
                                 exAF(AF());
                                 pc(39936, 1, 4);
                                 H(A());
                                 pc(39937, 1, 11);
                                 push(HL());
                                 pc(39938, 1, 4);
                                 exHLDE();
                                 pc(39939, 1, 4);
                                 exx();
                                 pc(39940, 1, 4);
                                 A(D());
                                 pc(39941, 1, 4);
                                 int var267 = L();
                                 int var268 = A();
                                 A(alu("xor", var268, var267));
                                 pc(39942, 1, 4);
                                 D(A());
                                 pc(39943, 1, 8);
                                 B(B() - 1 & 255);
                                 if(B() != 0) {
                                    tstates(5);
                                 } else {
                                    pc(39945, 1, 4);
                                    A(C());
                                    pc(39946, 1, 4);
                                    C(B());
                                    pc(39947, 1, 4);
                                    B(A());
                                    pc(39948, 1, 4);
                                    int var269 = A();
                                    int var270 = A();
                                    A(alu("and", var270, var269));
                                    pc(39949, 1, 10);
                                    if(!flag(64, true)) {
                                       pc(39952, 2, 10);
                                       IY(dec16(IY()));
                                       pc(39954, 1, 10);
                                       HL(SPRITE_LOOP_COUNTER);
                                       pc(39957, 1, 11);
                                       int var314 = mem(HL(), 58012);
                                       int var315 = alu("dec", var314);
                                       wMem(HL(), var315, 58012);
                                       pc(39958, 1, 10);
                                       if(!flag(64, true)) {
                                          pc(39961, 1, 10);
                                          SP(mem16(39962, 58016));
                                          pc(39964, 1, 10);
                                          return;
                                       }
                                       continue label282;
                                    }
                                 }
                              }
                           }
                        }

                        while(true) {
                           label203: {
                              switch(entry4) {
                              case 1:
                                 entry4 = 0;
                                 break;
                              case 2:
                                 entry4 = 0;
                                 break label203;
                              default:
                                 pc(39871, 1, 4);
                                 exx();
                                 pc(39872, 1, 6);
                                 HL(dec16(HL()));
                                 pc(39873, 1, 7);
                                 E(mem(HL(), 57443));
                                 pc(39874, 1, 4);
                                 int var74 = L();
                                 L(alu("dec", var74));
                                 pc(39875, 1, 4);
                                 A(E());
                                 pc(39876, 1, 7);
                                 int var75 = mem(HL(), 57446);
                                 int var76 = A();
                                 A(alu("or", var76, var75));
                                 pc(39877, 1, 4);
                                 C(A());
                                 pc(39878, 1, 4);
                                 int var77 = E();
                                 int var78 = A();
                                 A(alu("xor", var78, var77));
                                 pc(39879, 1, 4);
                                 exx();
                                 pc(39880, 1, 4);
                                 int var79 = D();
                                 int var80 = A();
                                 A(alu("and", var80, var79));
                                 pc(39881, 1, 4);
                                 exx();
                                 pc(39882, 1, 7);
                                 int var81 = mem(HL(), 57452);
                                 int var82 = A();
                                 A(alu("xor", var82, var81));
                                 pc(39883, 1, 4);
                                 E(A());
                                 pc(39884, 1, 4);
                                 int var83 = L();
                                 L(alu("dec", var83));
                                 pc(39885, 1, 7);
                                 D(mem(HL(), 57455));
                                 pc(39886, 1, 4);
                                 int var84 = L();
                                 L(alu("dec", var84));
                                 pc(39887, 1, 4);
                                 A(D());
                                 pc(39888, 1, 7);
                                 int var85 = mem(HL(), 57458);
                                 int var86 = A();
                                 A(alu("or", var86, var85));
                                 pc(39889, 1, 4);
                                 B(A());
                                 pc(39890, 1, 4);
                                 int var87 = D();
                                 int var88 = A();
                                 A(alu("xor", var88, var87));
                                 pc(39891, 1, 4);
                                 exx();
                                 pc(39892, 1, 4);
                                 int var89 = D();
                                 int var90 = A();
                                 A(alu("and", var90, var89));
                                 pc(39893, 1, 4);
                                 exx();
                                 pc(39894, 1, 7);
                                 int var91 = mem(HL(), 57464);
                                 int var92 = A();
                                 A(alu("xor", var92, var91));
                                 pc(39895, 1, 11);
                                 push(BC());
                                 pc(39896, 1, 4);
                                 C(A());
                                 pc(39897, 1, 4);
                                 exHLDE();
                                 pc(39898, 1, 7);
                                 H(253);
                                 pc(39900, 1, 7);
                                 A(mem(HL(), 57470));
                                 pc(39901, 1, 4);
                                 L(C());
                                 pc(39902, 1, 7);
                                 L(mem(HL(), 57472));
                                 pc(39903, 1, 4);
                                 H(A());
                                 pc(39904, 1, 7);
                                 A(0);
                                 pc(39906, 1, 11);
                                 int var93 = HL();
                                 int var94 = HL();
                                 HL(alu("add16", var94, var93));
                                 pc(39907, 1, 4);
                                 int var95 = A();
                                 A(alu("rla", var95));
                                 pc(39908, 1, 11);
                                 int var96 = HL();
                                 int var97 = HL();
                                 HL(alu("add16", var97, var96));
                                 pc(39909, 1, 4);
                                 int var98 = A();
                                 A(alu("rla", var98));
                                 pc(39910, 1, 11);
                                 int var99 = HL();
                                 int var100 = HL();
                                 HL(alu("add16", var100, var99));
                                 pc(39911, 1, 4);
                                 int var101 = A();
                                 A(alu("rla", var101));
                                 pc(39912, 1, 11);
                                 int var102 = HL();
                                 int var103 = HL();
                                 HL(alu("add16", var103, var102));
                                 pc(39913, 1, 4);
                                 int var104 = A();
                                 A(alu("rla", var104));
                              }

                              pc(39914, 1, 4);
                              exAF(AF());
                              pc(39915, 1, 19);
                              HL(ex_iSP_REG(HL()));
                              pc(39916, 1, 7);
                              H(253);
                              pc(39918, 1, 7);
                              A(mem(HL(), 57488));
                              pc(39919, 1, 4);
                              L(B());
                              pc(39920, 1, 7);
                              L(mem(HL(), 57490));
                              pc(39921, 1, 4);
                              H(A());
                              pc(39922, 1, 7);
                              A(0);
                              pc(39924, 1, 11);
                              int var105 = HL();
                              int var106 = HL();
                              HL(alu("add16", var106, var105));
                              pc(39925, 1, 4);
                              int var107 = A();
                              A(alu("rla", var107));
                              pc(39926, 1, 11);
                              int var108 = HL();
                              int var109 = HL();
                              HL(alu("add16", var109, var108));
                              pc(39927, 1, 4);
                              int var110 = A();
                              A(alu("rla", var110));
                              pc(39928, 1, 11);
                              int var111 = HL();
                              int var112 = HL();
                              HL(alu("add16", var112, var111));
                              pc(39929, 1, 4);
                              int var113 = A();
                              A(alu("rla", var113));
                              pc(39930, 1, 11);
                              int var114 = HL();
                              int var115 = HL();
                              HL(alu("add16", var115, var114));
                              pc(39931, 1, 4);
                              int var116 = A();
                              A(alu("rla", var116));
                           }

                           pc(39932, 1, 11);
                           push(HL());
                           pc(39933, 1, 4);
                           int var117 = A();
                           A(alu("cpl", var117));
                           pc(39934, 1, 4);
                           L(A());
                           pc(39935, 1, 4);
                           exAF(AF());
                           pc(39936, 1, 4);
                           H(A());
                           pc(39937, 1, 11);
                           push(HL());
                           pc(39938, 1, 4);
                           exHLDE();
                           pc(39939, 1, 4);
                           exx();
                           pc(39940, 1, 4);
                           A(D());
                           pc(39941, 1, 4);
                           int var118 = L();
                           int var119 = A();
                           A(alu("xor", var119, var118));
                           pc(39942, 1, 4);
                           D(A());
                           pc(39943, 1, 8);
                           B(B() - 1 & 255);
                           if(B() != 0) {
                              tstates(5);
                           } else {
                              pc(39945, 1, 4);
                              A(C());
                              pc(39946, 1, 4);
                              C(B());
                              pc(39947, 1, 4);
                              B(A());
                              pc(39948, 1, 4);
                              int var120 = A();
                              int var121 = A();
                              A(alu("and", var121, var120));
                              pc(39949, 1, 10);
                              if(!flag(64, true)) {
                                 pc(39952, 2, 10);
                                 IY(dec16(IY()));
                                 pc(39954, 1, 10);
                                 HL(SPRITE_LOOP_COUNTER);
                                 pc(39957, 1, 11);
                                 int var122 = mem(HL(), 57527);
                                 int var123 = alu("dec", var122);
                                 wMem(HL(), var123, 57527);
                                 pc(39958, 1, 10);
                                 if(!flag(64, true)) {
                                    pc(39961, 1, 10);
                                    SP(mem16(39962, 57531));
                                    pc(39964, 1, 10);
                                    return;
                                 }
                                 continue label282;
                              }
                           }
                        }
                     }

                     while(true) {
                        label183: {
                           switch(entry8) {
                           case 1:
                              entry8 = 0;
                              break;
                           case 2:
                              entry8 = 0;
                              break label183;
                           default:
                              pc(39871, 1, 4);
                              exx();
                              pc(39872, 1, 6);
                              HL(dec16(HL()));
                              pc(39873, 1, 7);
                              E(mem(HL(), 58025));
                              pc(39874, 1, 4);
                              int var322 = L();
                              L(alu("dec", var322));
                              pc(39875, 1, 4);
                              A(E());
                              pc(39876, 1, 7);
                              int var323 = mem(HL(), 58028);
                              int var324 = A();
                              A(alu("or", var324, var323));
                              pc(39877, 1, 4);
                              C(A());
                              pc(39878, 1, 4);
                              int var325 = E();
                              int var326 = A();
                              A(alu("xor", var326, var325));
                              pc(39879, 1, 4);
                              exx();
                              pc(39880, 1, 4);
                              int var327 = D();
                              int var328 = A();
                              A(alu("and", var328, var327));
                              pc(39881, 1, 4);
                              exx();
                              pc(39882, 1, 7);
                              int var329 = mem(HL(), 58034);
                              int var330 = A();
                              A(alu("xor", var330, var329));
                              pc(39883, 1, 4);
                              E(A());
                              pc(39884, 1, 4);
                              int var331 = L();
                              L(alu("dec", var331));
                              pc(39885, 1, 7);
                              D(mem(HL(), 58037));
                              pc(39886, 1, 4);
                              int var332 = L();
                              L(alu("dec", var332));
                              pc(39887, 1, 4);
                              A(D());
                              pc(39888, 1, 7);
                              int var333 = mem(HL(), 58040);
                              int var334 = A();
                              A(alu("or", var334, var333));
                              pc(39889, 1, 4);
                              B(A());
                              pc(39890, 1, 4);
                              int var335 = D();
                              int var336 = A();
                              A(alu("xor", var336, var335));
                              pc(39891, 1, 4);
                              exx();
                              pc(39892, 1, 4);
                              int var337 = D();
                              int var338 = A();
                              A(alu("and", var338, var337));
                              pc(39893, 1, 4);
                              exx();
                              pc(39894, 1, 7);
                              int var339 = mem(HL(), 58046);
                              int var340 = A();
                              A(alu("xor", var340, var339));
                              pc(39895, 1, 11);
                              push(BC());
                              pc(39896, 1, 4);
                              C(A());
                              pc(39897, 1, 4);
                              exHLDE();
                              pc(39898, 1, 4);
                              A(C());
                              pc(39899, 1, 10);
                              pc(39903, 1, 4);
                              H(A());
                              pc(39904, 1, 7);
                              A(0);
                              pc(39906, 1, 11);
                              int var341 = HL();
                              int var342 = HL();
                              HL(alu("add16", var342, var341));
                              pc(39907, 1, 4);
                              int var343 = A();
                              A(alu("rla", var343));
                              pc(39908, 1, 11);
                              int var344 = HL();
                              int var345 = HL();
                              HL(alu("add16", var345, var344));
                              pc(39909, 1, 4);
                              int var346 = A();
                              A(alu("rla", var346));
                              pc(39910, 1, 10);
                           }

                           pc(39914, 1, 4);
                           exAF(AF());
                           pc(39915, 1, 19);
                           HL(ex_iSP_REG(HL()));
                           pc(39916, 1, 4);
                           A(B());
                           pc(39917, 1, 10);
                           pc(39921, 1, 4);
                           H(A());
                           pc(39922, 1, 7);
                           A(0);
                           pc(39924, 1, 11);
                           int var347 = HL();
                           int var348 = HL();
                           HL(alu("add16", var348, var347));
                           pc(39925, 1, 4);
                           int var349 = A();
                           A(alu("rla", var349));
                           pc(39926, 1, 11);
                           int var350 = HL();
                           int var351 = HL();
                           HL(alu("add16", var351, var350));
                           pc(39927, 1, 4);
                           int var352 = A();
                           A(alu("rla", var352));
                           pc(39928, 1, 10);
                        }

                        pc(39932, 1, 11);
                        push(HL());
                        pc(39933, 1, 4);
                        int var317 = A();
                        A(alu("cpl", var317));
                        pc(39934, 1, 4);
                        L(A());
                        pc(39935, 1, 4);
                        exAF(AF());
                        pc(39936, 1, 4);
                        H(A());
                        pc(39937, 1, 11);
                        push(HL());
                        pc(39938, 1, 4);
                        exHLDE();
                        pc(39939, 1, 4);
                        exx();
                        pc(39940, 1, 4);
                        A(D());
                        pc(39941, 1, 4);
                        int var318 = L();
                        int var319 = A();
                        A(alu("xor", var319, var318));
                        pc(39942, 1, 4);
                        D(A());
                        pc(39943, 1, 8);
                        B(B() - 1 & 255);
                        if(B() != 0) {
                           tstates(5);
                        } else {
                           pc(39945, 1, 4);
                           A(C());
                           pc(39946, 1, 4);
                           C(B());
                           pc(39947, 1, 4);
                           B(A());
                           pc(39948, 1, 4);
                           int var320 = A();
                           int var321 = A();
                           A(alu("and", var321, var320));
                           pc(39949, 1, 10);
                           if(!flag(64, true)) {
                              pc(39952, 2, 10);
                              IY(dec16(IY()));
                              pc(39954, 1, 10);
                              HL(SPRITE_LOOP_COUNTER);
                              pc(39957, 1, 11);
                              int var353 = mem(HL(), 58109);
                              int var354 = alu("dec", var353);
                              wMem(HL(), var354, 58109);
                              pc(39958, 1, 10);
                              if(!flag(64, true)) {
                                 pc(39961, 1, 10);
                                 SP(mem16(39962, 58113));
                                 pc(39964, 1, 10);
                                 return;
                              }
                              continue label282;
                           }
                        }
                     }
                  }

                  while(true) {
                     label198: {
                        switch(entry5) {
                        case 1:
                           entry5 = 0;
                           break;
                        case 2:
                           entry5 = 0;
                           break label198;
                        default:
                           pc(39871, 1, 4);
                           exx();
                           pc(39872, 1, 6);
                           HL(dec16(HL()));
                           pc(39873, 1, 7);
                           E(mem(HL(), 57637));
                           pc(39874, 1, 4);
                           int var175 = L();
                           L(alu("dec", var175));
                           pc(39875, 1, 4);
                           A(E());
                           pc(39876, 1, 7);
                           int var176 = mem(HL(), 57640);
                           int var177 = A();
                           A(alu("or", var177, var176));
                           pc(39877, 1, 4);
                           C(A());
                           pc(39878, 1, 4);
                           int var178 = E();
                           int var179 = A();
                           A(alu("xor", var179, var178));
                           pc(39879, 1, 4);
                           exx();
                           pc(39880, 1, 4);
                           int var180 = D();
                           int var181 = A();
                           A(alu("and", var181, var180));
                           pc(39881, 1, 4);
                           exx();
                           pc(39882, 1, 7);
                           int var182 = mem(HL(), 57646);
                           int var183 = A();
                           A(alu("xor", var183, var182));
                           pc(39883, 1, 4);
                           E(A());
                           pc(39884, 1, 4);
                           int var184 = L();
                           L(alu("dec", var184));
                           pc(39885, 1, 7);
                           D(mem(HL(), 57649));
                           pc(39886, 1, 4);
                           int var185 = L();
                           L(alu("dec", var185));
                           pc(39887, 1, 4);
                           A(D());
                           pc(39888, 1, 7);
                           int var186 = mem(HL(), 57652);
                           int var187 = A();
                           A(alu("or", var187, var186));
                           pc(39889, 1, 4);
                           B(A());
                           pc(39890, 1, 4);
                           int var188 = D();
                           int var189 = A();
                           A(alu("xor", var189, var188));
                           pc(39891, 1, 4);
                           exx();
                           pc(39892, 1, 4);
                           int var190 = D();
                           int var191 = A();
                           A(alu("and", var191, var190));
                           pc(39893, 1, 4);
                           exx();
                           pc(39894, 1, 7);
                           int var192 = mem(HL(), 57658);
                           int var193 = A();
                           A(alu("xor", var193, var192));
                           pc(39895, 1, 11);
                           push(BC());
                           pc(39896, 1, 4);
                           C(A());
                           pc(39897, 1, 4);
                           exHLDE();
                           pc(39898, 1, 7);
                           H(253);
                           pc(39900, 1, 7);
                           A(mem(HL(), 57664));
                           pc(39901, 1, 4);
                           L(C());
                           pc(39902, 1, 7);
                           L(mem(HL(), 57666));
                           pc(39903, 1, 4);
                           H(A());
                           pc(39904, 1, 7);
                           A(0);
                           pc(39906, 1, 11);
                           int var194 = HL();
                           int var195 = HL();
                           HL(alu("add16", var195, var194));
                           pc(39907, 1, 4);
                           int var196 = A();
                           A(alu("rla", var196));
                           pc(39908, 1, 11);
                           int var197 = HL();
                           int var198 = HL();
                           HL(alu("add16", var198, var197));
                           pc(39909, 1, 4);
                           int var199 = A();
                           A(alu("rla", var199));
                           pc(39910, 1, 10);
                        }

                        pc(39914, 1, 4);
                        exAF(AF());
                        pc(39915, 1, 19);
                        HL(ex_iSP_REG(HL()));
                        pc(39916, 1, 7);
                        H(253);
                        pc(39918, 1, 7);
                        A(mem(HL(), 57682));
                        pc(39919, 1, 4);
                        L(B());
                        pc(39920, 1, 7);
                        L(mem(HL(), 57684));
                        pc(39921, 1, 4);
                        H(A());
                        pc(39922, 1, 7);
                        A(0);
                        pc(39924, 1, 11);
                        int var200 = HL();
                        int var201 = HL();
                        HL(alu("add16", var201, var200));
                        pc(39925, 1, 4);
                        int var202 = A();
                        A(alu("rla", var202));
                        pc(39926, 1, 11);
                        int var203 = HL();
                        int var204 = HL();
                        HL(alu("add16", var204, var203));
                        pc(39927, 1, 4);
                        int var205 = A();
                        A(alu("rla", var205));
                        pc(39928, 1, 10);
                     }

                     pc(39932, 1, 11);
                     push(HL());
                     pc(39933, 1, 4);
                     int var170 = A();
                     A(alu("cpl", var170));
                     pc(39934, 1, 4);
                     L(A());
                     pc(39935, 1, 4);
                     exAF(AF());
                     pc(39936, 1, 4);
                     H(A());
                     pc(39937, 1, 11);
                     push(HL());
                     pc(39938, 1, 4);
                     exHLDE();
                     pc(39939, 1, 4);
                     exx();
                     pc(39940, 1, 4);
                     A(D());
                     pc(39941, 1, 4);
                     int var171 = L();
                     int var172 = A();
                     A(alu("xor", var172, var171));
                     pc(39942, 1, 4);
                     D(A());
                     pc(39943, 1, 8);
                     B(B() - 1 & 255);
                     if(B() != 0) {
                        tstates(5);
                     } else {
                        pc(39945, 1, 4);
                        A(C());
                        pc(39946, 1, 4);
                        C(B());
                        pc(39947, 1, 4);
                        B(A());
                        pc(39948, 1, 4);
                        int var173 = A();
                        int var174 = A();
                        A(alu("and", var174, var173));
                        pc(39949, 1, 10);
                        if(!flag(64, true)) {
                           pc(39952, 2, 10);
                           IY(dec16(IY()));
                           pc(39954, 1, 10);
                           HL(SPRITE_LOOP_COUNTER);
                           pc(39957, 1, 11);
                           int var206 = mem(HL(), 57721);
                           int var207 = alu("dec", var206);
                           wMem(HL(), var207, 57721);
                           pc(39958, 1, 10);
                           if(!flag(64, true)) {
                              pc(39961, 1, 10);
                              SP(mem16(39962, 57725));
                              pc(39964, 1, 10);
                              return;
                           }
                           continue label282;
                        }
                     }
                  }
               }

               while(true) {
                  label193: {
                     switch(entry6) {
                     case 1:
                        entry6 = 0;
                        break;
                     case 2:
                        entry6 = 0;
                        break label193;
                     default:
                        pc(39871, 1, 4);
                        exx();
                        pc(39872, 1, 6);
                        HL(dec16(HL()));
                        pc(39873, 1, 7);
                        E(mem(HL(), 57734));
                        pc(39874, 1, 4);
                        int var214 = L();
                        L(alu("dec", var214));
                        pc(39875, 1, 4);
                        A(E());
                        pc(39876, 1, 7);
                        int var215 = mem(HL(), 57737);
                        int var216 = A();
                        A(alu("or", var216, var215));
                        pc(39877, 1, 4);
                        C(A());
                        pc(39878, 1, 4);
                        int var217 = E();
                        int var218 = A();
                        A(alu("xor", var218, var217));
                        pc(39879, 1, 4);
                        exx();
                        pc(39880, 1, 4);
                        int var219 = D();
                        int var220 = A();
                        A(alu("and", var220, var219));
                        pc(39881, 1, 4);
                        exx();
                        pc(39882, 1, 7);
                        int var221 = mem(HL(), 57743);
                        int var222 = A();
                        A(alu("xor", var222, var221));
                        pc(39883, 1, 4);
                        E(A());
                        pc(39884, 1, 4);
                        int var223 = L();
                        L(alu("dec", var223));
                        pc(39885, 1, 7);
                        D(mem(HL(), 57746));
                        pc(39886, 1, 4);
                        int var224 = L();
                        L(alu("dec", var224));
                        pc(39887, 1, 4);
                        A(D());
                        pc(39888, 1, 7);
                        int var225 = mem(HL(), 57749);
                        int var226 = A();
                        A(alu("or", var226, var225));
                        pc(39889, 1, 4);
                        B(A());
                        pc(39890, 1, 4);
                        int var227 = D();
                        int var228 = A();
                        A(alu("xor", var228, var227));
                        pc(39891, 1, 4);
                        exx();
                        pc(39892, 1, 4);
                        int var229 = D();
                        int var230 = A();
                        A(alu("and", var230, var229));
                        pc(39893, 1, 4);
                        exx();
                        pc(39894, 1, 7);
                        int var231 = mem(HL(), 57755);
                        int var232 = A();
                        A(alu("xor", var232, var231));
                        pc(39895, 1, 11);
                        push(BC());
                        pc(39896, 1, 4);
                        C(A());
                        pc(39897, 1, 4);
                        exHLDE();
                        pc(39898, 1, 7);
                        H(253);
                        pc(39900, 1, 7);
                        A(mem(HL(), 57761));
                        pc(39901, 1, 4);
                        L(C());
                        pc(39902, 1, 7);
                        L(mem(HL(), 57763));
                        pc(39903, 1, 4);
                        H(L());
                        pc(39904, 1, 7);
                        L(0);
                        pc(39906, 1, 10);
                     }

                     pc(39914, 1, 4);
                     exAF(AF());
                     pc(39915, 1, 19);
                     HL(ex_iSP_REG(HL()));
                     pc(39916, 1, 7);
                     H(253);
                     pc(39918, 1, 7);
                     A(mem(HL(), 57779));
                     pc(39919, 1, 4);
                     L(B());
                     pc(39920, 1, 7);
                     L(mem(HL(), 57781));
                     pc(39921, 1, 4);
                     H(L());
                     pc(39922, 1, 7);
                     L(0);
                     pc(39924, 1, 10);
                  }

                  pc(39932, 1, 11);
                  push(HL());
                  pc(39933, 1, 4);
                  int var209 = A();
                  A(alu("cpl", var209));
                  pc(39934, 1, 4);
                  L(A());
                  pc(39935, 1, 4);
                  exAF(AF());
                  pc(39936, 1, 4);
                  H(A());
                  pc(39937, 1, 11);
                  push(HL());
                  pc(39938, 1, 4);
                  exHLDE();
                  pc(39939, 1, 4);
                  exx();
                  pc(39940, 1, 4);
                  A(D());
                  pc(39941, 1, 4);
                  int var210 = L();
                  int var211 = A();
                  A(alu("xor", var211, var210));
                  pc(39942, 1, 4);
                  D(A());
                  pc(39943, 1, 8);
                  B(B() - 1 & 255);
                  if(B() != 0) {
                     tstates(5);
                  } else {
                     pc(39945, 1, 4);
                     A(C());
                     pc(39946, 1, 4);
                     C(B());
                     pc(39947, 1, 4);
                     B(A());
                     pc(39948, 1, 4);
                     int var212 = A();
                     int var213 = A();
                     A(alu("and", var213, var212));
                     pc(39949, 1, 10);
                     if(!flag(64, true)) {
                        pc(39952, 2, 10);
                        IY(dec16(IY()));
                        pc(39954, 1, 10);
                        HL(SPRITE_LOOP_COUNTER);
                        pc(39957, 1, 11);
                        int var233 = mem(HL(), 57818);
                        int var234 = alu("dec", var233);
                        wMem(HL(), var234, 57818);
                        pc(39958, 1, 10);
                        if(!flag(64, true)) {
                           pc(39961, 1, 10);
                           SP(mem16(39962, 57822));
                           pc(39964, 1, 10);
                           return;
                        }
                        continue label282;
                     }
                  }
               }
            }

            while(true) {
               label208: {
                  switch(entry3) {
                  case 1:
                     entry3 = 0;
                     break;
                  case 2:
                     entry3 = 0;
                     break label208;
                  default:
                     pc(39871, 1, 4);
                     exx();
                     pc(39872, 1, 6);
                     HL(dec16(HL()));
                     pc(39873, 1, 7);
                     E(mem(HL(), 57346));
                     pc(39874, 1, 4);
                     int var47 = L();
                     L(alu("dec", var47));
                     pc(39875, 1, 4);
                     A(E());
                     pc(39876, 1, 7);
                     int var48 = mem(HL(), 57349);
                     int var49 = A();
                     A(alu("or", var49, var48));
                     pc(39877, 1, 4);
                     C(A());
                     pc(39878, 1, 4);
                     int var50 = E();
                     int var51 = A();
                     A(alu("xor", var51, var50));
                     pc(39879, 1, 4);
                     exx();
                     pc(39880, 1, 4);
                     int var52 = D();
                     int var53 = A();
                     A(alu("and", var53, var52));
                     pc(39881, 1, 4);
                     exx();
                     pc(39882, 1, 7);
                     int var54 = mem(HL(), 57355);
                     int var55 = A();
                     A(alu("xor", var55, var54));
                     pc(39883, 1, 4);
                     E(A());
                     pc(39884, 1, 4);
                     int var56 = L();
                     L(alu("dec", var56));
                     pc(39885, 1, 7);
                     D(mem(HL(), 57358));
                     pc(39886, 1, 4);
                     int var57 = L();
                     L(alu("dec", var57));
                     pc(39887, 1, 4);
                     A(D());
                     pc(39888, 1, 7);
                     int var58 = mem(HL(), 57361);
                     int var59 = A();
                     A(alu("or", var59, var58));
                     pc(39889, 1, 4);
                     B(A());
                     pc(39890, 1, 4);
                     int var60 = D();
                     int var61 = A();
                     A(alu("xor", var61, var60));
                     pc(39891, 1, 4);
                     exx();
                     pc(39892, 1, 4);
                     int var62 = D();
                     int var63 = A();
                     A(alu("and", var63, var62));
                     pc(39893, 1, 4);
                     exx();
                     pc(39894, 1, 7);
                     int var64 = mem(HL(), 57367);
                     int var65 = A();
                     A(alu("xor", var65, var64));
                     pc(39895, 1, 11);
                     push(BC());
                     pc(39896, 1, 4);
                     C(A());
                     pc(39897, 1, 4);
                     exHLDE();
                     pc(39898, 1, 4);
                     A(C());
                     pc(39899, 1, 10);
                     pc(39903, 1, 4);
                     H(L());
                     pc(39904, 1, 7);
                     L(0);
                     pc(39906, 1, 10);
                  }

                  pc(39914, 1, 4);
                  exAF(AF());
                  pc(39915, 1, 19);
                  HL(ex_iSP_REG(HL()));
                  pc(39916, 1, 4);
                  A(B());
                  pc(39917, 1, 10);
                  pc(39921, 1, 4);
                  H(L());
                  pc(39922, 1, 7);
                  L(0);
                  pc(39924, 1, 10);
               }

               pc(39932, 1, 11);
               push(HL());
               pc(39933, 1, 4);
               int var66 = A();
               A(alu("cpl", var66));
               pc(39934, 1, 4);
               L(A());
               pc(39935, 1, 4);
               exAF(AF());
               pc(39936, 1, 4);
               H(A());
               pc(39937, 1, 11);
               push(HL());
               pc(39938, 1, 4);
               exHLDE();
               pc(39939, 1, 4);
               exx();
               pc(39940, 1, 4);
               A(D());
               pc(39941, 1, 4);
               int var67 = L();
               int var68 = A();
               A(alu("xor", var68, var67));
               pc(39942, 1, 4);
               D(A());
               pc(39943, 1, 8);
               B(B() - 1 & 255);
               if(B() != 0) {
                  tstates(5);
               } else {
                  pc(39945, 1, 4);
                  A(C());
                  pc(39946, 1, 4);
                  C(B());
                  pc(39947, 1, 4);
                  B(A());
                  pc(39948, 1, 4);
                  int var69 = A();
                  int var70 = A();
                  A(alu("and", var70, var69));
                  pc(39949, 1, 10);
                  if(!flag(64, true)) {
                     pc(39952, 2, 10);
                     IY(dec16(IY()));
                     pc(39954, 1, 10);
                     HL(SPRITE_LOOP_COUNTER);
                     pc(39957, 1, 11);
                     int var71 = mem(HL(), 57430);
                     int var72 = alu("dec", var71);
                     wMem(HL(), var72, 57430);
                     pc(39958, 1, 10);
                     if(!flag(64, true)) {
                        pc(39961, 1, 10);
                        SP(mem16(39962, 57434));
                        pc(39964, 1, 10);
                        return;
                     }
                     break;
                  }
               }
            }
         }
      } while(flag(64, true));

      pc(39961, 1, 10);
      SP(mem16(39962, 39961));
      pc(39964, 1, 10);
   }

   // $9C9F: prepara el dibujo de la pelota (entidad 7): SP = BALL_IMAGES + 40 * fase de bote ($925D, 0-2) + 10 * fase fina (0-3); A = Y de la sombra ($92E8 + 22) comparada con 56.
   // Cada imagen son 5 filas de 2 bytes: 12 imagenes en $9D26-$9D9D.
   // @abstraccion Sprite
   public void locateBallImage() {
      pc(40095, 1, 4);
      C(A());
      pc(40096, 1, 13);
      A(mem(CAMERA_X_PHASE, 40096));
      pc(40099, 1, 7);
      int var1 = A();
      A(alu("and", var1, 3));
      pc(40101, 1, 4);
      int var2 = A();
      A(alu("rlca", var2));
      pc(40102, 1, 4);
      E(A());
      pc(40103, 1, 4);
      int var3 = A();
      A(alu("rlca", var3));
      pc(40104, 1, 4);
      int var4 = A();
      A(alu("rlca", var4));
      pc(40105, 1, 4);
      int var5 = E();
      int var6 = A();
      A(alu("add", var6, var5));
      pc(40106, 1, 4);
      E(A());
      pc(40107, 1, 13);
      A(mem(BALL_ROLL_FRAME, 40107));
      pc(40110, 1, 4);
      D(A());
      pc(40111, 1, 4);
      int var7 = A();
      A(alu("rlca", var7));
      pc(40112, 1, 4);
      int var8 = A();
      A(alu("rlca", var8));
      pc(40113, 1, 4);
      int var9 = D();
      int var10 = A();
      A(alu("add", var10, var9));
      pc(40114, 1, 4);
      int var11 = A();
      A(alu("rlca", var11));
      pc(40115, 1, 4);
      int var12 = A();
      A(alu("rlca", var12));
      pc(40116, 1, 4);
      int var13 = A();
      A(alu("rlca", var13));
      pc(40117, 1, 4);
      int var14 = E();
      int var15 = A();
      A(alu("add", var15, var14));
      pc(40118, 1, 4);
      E(A());
      pc(40119, 1, 7);
      D(0);
      pc(40121, 1, 10);
      HL(BALL_IMAGES);
      pc(40124, 1, 11);
      int var16 = DE();
      int var17 = HL();
      HL(alu("add16", var17, var16));
      pc(40125, 1, 6);
      SP(HL());
      pc(40126, 1, 13);
      A(mem(BALL_Y, 40126));
      pc(40129, 1, 7);
      int var18 = A();
      A(alu("add", var18, 22));
      pc(40131, 1, 7);
      int var19 = A();
      alu("cp", var19, 56);
   }

   // $9CD1: dibuja la sombra de la pelota: una fila de 2 bytes con OR en la linea A, columna C; vuelve a dejar SP en la misma fila (la pelota la usa otra vez).
   // Evidencia: 4218 corridas, 8436 escrituras.
   // @abstraccion Sprite
   public void drawBallShadow() {
      pc(40145, 1, 4);
      L(A());
      pc(40146, 1, 7);
      H(251);
      pc(40148, 1, 4);
      A(C());
      pc(40149, 1, 7);
      int var1 = mem(HL(), 40149);
      int var2 = A();
      A(alu("add", var2, var1));
      pc(40150, 1, 4);
      int var3 = H();
      H(alu("inc", var3));
      pc(40151, 1, 7);
      H(mem(HL(), 40151));
      pc(40152, 1, 4);
      L(A());
      pc(40153, 1, 10);
      DE(pop());
      pc(40154, 1, 4);
      A(E());
      pc(40155, 1, 7);
      int var4 = mem(HL(), 40155);
      int var5 = A();
      A(alu("or", var5, var4));
      pc(40156, 1, 7);
      int var6 = A();
      wMem(HL(), var6, 40156);
      pc(40157, 1, 4);
      int var7 = L();
      L(alu("inc", var7));
      pc(40158, 1, 4);
      A(D());
      pc(40159, 1, 7);
      int var8 = mem(HL(), 40159);
      int var9 = A();
      A(alu("or", var9, var8));
      pc(40160, 1, 7);
      int var10 = A();
      wMem(HL(), var10, 40160);
      pc(40161, 1, 6);
      SP(dec16(SP()));
      pc(40162, 1, 6);
      SP(dec16(SP()));
   }

   // $9CE3: tramo de la ISR: linea de pantalla de la pelota = $92E8 (Y en el suelo) + 19 - altura ($937E); fuera si queda arriba de la ventana.
   // @abstraccion Sprite
   public void ballScreenY() {
      pc(40163, 1, 13);
      A(mem(BALL_HEIGHT, 40163));
      pc(40166, 1, 4);
      int var1 = A();
      A(alu("cpl", var1));
      pc(40167, 1, 7);
      int var2 = A();
      A(alu("add", var2, 19));
      pc(40169, 1, 4);
      B(A());
      pc(40170, 1, 13);
      A(mem(BALL_Y, 40170));
      pc(40173, 1, 4);
      int var3 = B();
      int var4 = A();
      A(alu("add", var4, var3));
      pc(40174, 1, 4);
      L(A());
      pc(40175, 1, 7);
      int var5 = A();
      alu("cp", var5, 56);
   }

   // $9CF4: HL = direccion de pantalla de la linea L en la columna C (tabla de lineas); B = 5 filas de pelota.
   // @abstraccion Sprite
   public void ballScreenAddress() {
      pc(40180, 1, 7);
      H(251);
      pc(40182, 1, 4);
      A(C());
      pc(40183, 1, 7);
      int var1 = mem(HL(), 40183);
      int var2 = A();
      A(alu("add", var2, var1));
      pc(40184, 1, 4);
      int var3 = H();
      H(alu("inc", var3));
      pc(40185, 1, 7);
      H(mem(HL(), 40185));
      pc(40186, 1, 4);
      L(A());
      pc(40187, 1, 7);
      B(5);
   }

   // $9CFD: una fila de la pelota: POP DE y OR de 2 bytes sobre la pantalla; baja una linea de pixel (5 filas).
   // Evidencia: 21268 corridas, 42536 escrituras.
   // @abstraccion Sprite
   public void drawBallRow() {
      pc(40189, 1, 10);
      DE(pop());
      pc(40190, 1, 4);
      A(E());
      pc(40191, 1, 7);
      int var1 = mem(HL(), 40191);
      int var2 = A();
      A(alu("or", var2, var1));
      pc(40192, 1, 7);
      int var3 = A();
      wMem(HL(), var3, 40192);
      pc(40193, 1, 4);
      int var4 = L();
      L(alu("inc", var4));
      pc(40194, 1, 4);
      A(D());
      pc(40195, 1, 7);
      int var5 = mem(HL(), 40195);
      int var6 = A();
      A(alu("or", var6, var5));
      pc(40196, 1, 7);
      int var7 = A();
      wMem(HL(), var7, 40196);
      pc(40197, 1, 4);
      int var8 = L();
      L(alu("dec", var8));
      pc(40198, 1, 4);
      int var9 = H();
      H(alu("inc", var9));
      pc(40199, 1, 4);
      A(H());
      pc(40200, 1, 7);
      int var10 = A();
      A(alu("and", var10, 7));
   }

   // $9D11: fin del caracter en drawBallRow: L += 32.
   // @abstraccion Sprite
   public void ballRowDown() {
      pc(40209, 1, 4);
      A(L());
      pc(40210, 1, 7);
      int var1 = A();
      A(alu("add", var1, 32));
      pc(40212, 1, 4);
      L(A());
   }

   // $9D17: mismo tercio de pantalla: H -= 8.
   // @abstraccion Sprite
   public void ballSameScreenThird() {
      pc(40215, 1, 4);
      A(H());
      pc(40216, 1, 7);
      int var1 = A();
      A(alu("sub", var1, 8));
      pc(40218, 1, 4);
      H(A());
      pc(40219, 1, 10);
   }

   // $9D1E: H = $58: se termino la pantalla.
   // @abstraccion Sprite
   public void testBallReachedAttributes() {
      pc(40222, 1, 4);
      A(H());
      pc(40223, 1, 7);
      int var1 = A();
      alu("cp", var1, 88);
   }

   // $9DA2: tramo de la ISR: si la entidad esta congelada (ENTITY_FROZEN distinto de 0) el indicador parpadea con BLINK_PHASE (se dibuja solo en las fases 0 y 1).
   // @abstraccion Sprite
   public void testMarkerHidden() {
      pc(40354, 2, 19);
      A(mem(IX() + ENTITY_FROZEN, 40354));
      pc(40357, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $9DA8: con ENTITY_FROZEN distinto de 0 el indicador parpadea: solo se dibuja con BLINK_PHASE menor que 2.
   // @abstraccion Sprite
   public void testMarkerBlinkPhase() {
      pc(40360, 1, 13);
      A(mem(BLINK_PHASE, 40360));
      pc(40363, 1, 7);
      int var1 = A();
      alu("cp", var1, 2);
   }

   // $9DAF: prepara el indicador del jugador controlado: SP = imagen en $9DFF + 6 * (fase fina + 4 si es el jugador 2), HL = pantalla 4 lineas arriba de la Y de la entidad, B = 3 filas de 2 bytes.
   // Guarda la columna en el operando de $9DED para recuperarla despues.
   // Evidencia: 2 juegos de 4 fases de 3 filas en $9DFF-$9E2E; drawControlMarkerRow corre 10824 veces = 3 filas * 3608.
   // @abstraccion Sprite
   public void locateControlMarker() {
      pc(40367, 2, 19);
      A(mem(IX() + ENTITY_CONTROL, 40367));
      pc(40370, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(40371, 1, 4);
      int var2 = A();
      A(alu("rlca", var2));
      pc(40372, 1, 7);
      int var3 = A();
      A(alu("and", var3, 4));
      pc(40374, 1, 4);
      D(A());
      pc(40375, 1, 13);
      A(mem(CAMERA_X_PHASE, 40375));
      pc(40378, 1, 7);
      int var4 = A();
      A(alu("and", var4, 3));
      pc(40380, 1, 4);
      int var5 = D();
      int var6 = A();
      A(alu("or", var6, var5));
      pc(40381, 1, 4);
      int var7 = A();
      A(alu("rlca", var7));
      pc(40382, 1, 4);
      D(A());
      pc(40383, 1, 4);
      int var8 = A();
      A(alu("rlca", var8));
      pc(40384, 1, 4);
      int var9 = D();
      int var10 = A();
      A(alu("add", var10, var9));
      pc(40385, 1, 7);
      int var11 = A();
      A(alu("add", var11, 255));
      pc(40387, 1, 4);
      L(A());
      pc(40388, 1, 7);
      A(157);
      pc(40390, 1, 7);
      int var12 = A();
      A(alu("adc", var12, 0));
      pc(40392, 1, 4);
      H(A());
      pc(40393, 1, 6);
      SP(HL());
      pc(40394, 2, 19);
      A(mem(IX() + ENTITY_Y, 40394));
      pc(40397, 1, 7);
      int var13 = A();
      A(alu("sub", var13, 4));
      pc(40399, 1, 4);
      L(A());
      pc(40400, 1, 7);
      H(251);
      pc(40402, 1, 4);
      A(E());
      pc(40403, 1, 13);
      int var14 = A();
      wMem(CONTROL_MARKER_COLUMN_OPERAND, var14, 40403);
      pc(40406, 1, 7);
      int var15 = mem(HL(), 40406);
      int var16 = A();
      A(alu("add", var16, var15));
      pc(40407, 1, 4);
      int var17 = H();
      H(alu("inc", var17));
      pc(40408, 1, 7);
      H(mem(HL(), 40408));
      pc(40409, 1, 4);
      L(A());
      pc(40410, 1, 7);
      B(3);
   }

   // $9DDC: una fila del indicador: POP DE y OR de 2 bytes sobre la pantalla; baja una linea de pixel.
   // Evidencia: 10824 corridas, 21648 escrituras.
   // @abstraccion Sprite
   public void drawControlMarkerRow() {
      pc(40412, 1, 10);
      DE(pop());
      pc(40413, 1, 4);
      A(E());
      pc(40414, 1, 7);
      int var1 = mem(HL(), 40414);
      int var2 = A();
      A(alu("or", var2, var1));
      pc(40415, 1, 7);
      int var3 = A();
      wMem(HL(), var3, 40415);
      pc(40416, 1, 4);
      int var4 = L();
      L(alu("inc", var4));
      pc(40417, 1, 4);
      A(D());
      pc(40418, 1, 7);
      int var5 = mem(HL(), 40418);
      int var6 = A();
      A(alu("or", var6, var5));
      pc(40419, 1, 7);
      int var7 = A();
      wMem(HL(), var7, 40419);
      pc(40420, 1, 4);
      int var8 = L();
      L(alu("dec", var8));
      pc(40421, 1, 4);
      int var9 = H();
      H(alu("inc", var9));
      pc(40422, 1, 4);
      A(H());
      pc(40423, 1, 7);
      int var10 = A();
      A(alu("and", var10, 7));
   }

   // $9DF2: fin del caracter en drawControlMarkerRow: L += 32.
   // @abstraccion Sprite
   public void markerRowDown() {
      pc(40434, 1, 4);
      A(L());
      pc(40435, 1, 7);
      int var1 = A();
      A(alu("add", var1, 32));
      pc(40437, 1, 4);
      L(A());
   }

   // $9DF8: mismo tercio de pantalla: H -= 8.
   // @abstraccion Sprite
   public void markerSameScreenThird() {
      pc(40440, 1, 4);
      A(H());
      pc(40441, 1, 7);
      int var1 = A();
      A(alu("sub", var1, 8));
      pc(40443, 1, 4);
      H(A());
      pc(40444, 1, 10);
   }

   // $9E2F: mitad de fisica de la ISR del partido: con pausa (PAUSE_STATE distinto de 0) no hay fisica y se salta a publicar el orden de dibujo.
   // Orden de la mitad de fisica: 1) bucle de entidades de la 7 (pelota, solo si esta suelta) a la 0: entrada, giro, aceleracion, cuadro de sprite, movimiento, limites, salto; 2) enfriamientos del cambio de jugador;
   // 3) pelota: llevada por el poseedor (carga y suelta de la patada) o suelta (fuera, palos, red, pique); 4) giro de la pelota; 5) camara; 6) orden de dibujo y pre-render.
   // Evidencia: 4467 corridas en r4 (una por cuadro de partido).
   // @abstraccion Partido
   public void beginPhysicsHalf() {
      pc(40495, 1, 13);
      A(mem(PAUSE_STATE, 40495));
      pc(40498, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $A682: elige ENTITY_SPRITE_FRAME de la entidad IX segun ENTITY_ACTION, la direccion y la animacion.
   // Accion 0 (correr): nibble bajo = paso de animacion (0 parado con velocidad menor que 16; 1 a 5 en ciclo, avanza con el acarreo de ENTITY_ANIMATION += velocidad * 1,5); bits 4-6 = direccion; las direcciones 0x50 a 0x70 usan la imagen espejada de 0x30 a 0x10 (bit 7).
   // Accion 1: cuadros 6 o 0x16 (brazos arriba, saque de banda). Acciones 2 a 7: tabla $A705 por accion y direccion. Accion 8: tabla $A6CE por temporizador. Accion 9: tabla $A74B por temporizador, con el bit de equipo. Acciones 10 en adelante: frenan 6 por ciclo y usan los cuadros 12 a 14.
   // INCIERTO: que representa cada accion en pantalla (patada, barrida, cabezazo, estirada): no hay captura de pantalla.
   // Evidencia: 31269 corridas (7 por ciclo de fisica).
   // @abstraccion Jugador
   // @abstraccion Sprite
   public void selectEntitySpriteFrame() {
      pc(42626, 1, 7);
      D(0);
      pc(42628, 2, 19);
      A(mem(IX() + ENTITY_ACTION, 42628));
      pc(42631, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(42632, 1, 10);
      if(!flag(64, false)) {
         pc(42635, 1, 7);
         int var25 = A();
         alu("cp", var25, 13);
         pc(42637, 1, 10);
         if(flag(64, false)) {
            pc(53797, 2, 19);
            A(mem(IX() + ENTITY_ACTION_TIMER, 53797));
            pc(53800, 1, 4);
            int var26 = A();
            int var27 = A();
            A(alu("and", var27, var26));
            pc(53801, 1, 7);
            if(flag(64, true)) {
               tstates(5);
               pc(53807, 1, 4);
               int var30 = A();
               A(alu("rrca", var30));
               pc(53808, 1, 4);
               int var31 = A();
               A(alu("rrca", var31));
               pc(53809, 1, 7);
               C(15);
               pc(53811, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
               } else {
                  pc(53813, 1, 7);
                  C(31);
               }

               pc(53815, 2, 19);
               A(mem(IX() + ENTITY_IDENTITY, 53815));
               pc(53818, 1, 4);
               int var32 = A();
               A(alu("rlca", var32));
               pc(53819, 1, 4);
               A(C());
               pc(53820, 1, 7);
               if(flag(1, false)) {
                  tstates(5);
               } else {
                  pc(53822, 1, 7);
                  int var33 = A();
                  A(alu("or", var33, 128));
               }

               pc(53824, 2, 19);
               int var34 = IX() + ENTITY_SPRITE_FRAME;
               int var35 = A();
               wMem(var34, var35, 53824);
               pc(53827, 1, 10);
               return;
            }

            pc(53803, 2, 19);
            int var28 = IX() + ENTITY_ACTION;
            int var29 = A();
            wMem(var28, var29, 53803);
            pc(53806, 1, 10);
            return;
         }

         pc(42640, 1, 7);
         int var36 = A();
         alu("cp", var36, 1);
         pc(42642, 1, 7);
         if(!flag(64, true)) {
            pc(42644, 2, 19);
            A(mem(IX() + ENTITY_DIRECTION, 42644));
            pc(42647, 1, 4);
            int var37 = A();
            int var38 = A();
            A(alu("and", var38, var37));
            pc(42648, 1, 7);
            A(6);
            pc(42650, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               pc(42652, 1, 7);
               A(22);
            }

            pc(42654, 2, 19);
            int var39 = IX() + ENTITY_SPRITE_FRAME;
            int var40 = A();
            wMem(var39, var40, 42654);
            pc(42657, 1, 10);
            return;
         }

         tstates(5);
         pc(42658, 1, 7);
         E(12);
         pc(42660, 1, 7);
         int var41 = A();
         alu("cp", var41, 10);
         pc(42662, 1, 10);
         if(!flag(64, false)) {
            pc(42665, 1, 7);
            int var42 = A();
            alu("cp", var42, 8);
            pc(42667, 1, 7);
            if(flag(64, true)) {
               tstates(5);
               pc(42724, 1, 7);
               int var56 = A();
               alu("cp", var56, 9);
               pc(42726, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
                  pc(42805, 2, 19);
                  A(mem(IX() + ENTITY_ACTION_TIMER, 42805));
                  pc(42808, 1, 4);
                  E(A());
                  pc(42809, 2, 8);
                  int var92 = E();
                  E(alu("srl", var92));
                  pc(42811, 1, 4);
                  int var93 = E();
                  int var94 = A();
                  A(alu("add", var94, var93));
                  pc(42812, 1, 4);
                  E(A());
                  pc(42813, 1, 10);
                  HL(42827);
                  pc(42816, 1, 11);
                  int var95 = DE();
                  int var96 = HL();
                  HL(alu("add16", var96, var95));
                  pc(42817, 2, 19);
                  A(mem(IX() + ENTITY_IDENTITY, 42817));
                  pc(42820, 1, 7);
                  int var97 = A();
                  A(alu("and", var97, 128));
                  pc(42822, 1, 7);
                  int var98 = mem(HL(), 42822);
                  int var99 = A();
                  A(alu("or", var99, var98));
                  pc(42823, 2, 19);
                  int var100 = IX() + ENTITY_SPRITE_FRAME;
                  int var101 = A();
                  wMem(var100, var101, 42823);
                  pc(42826, 1, 10);
                  return;
               }

               pc(42728, 1, 7);
               int var57 = A();
               alu("cp", var57, 8);
               pc(42730, 1, 10);
               if(!flag(1, true)) {
                  pc(42733, 1, 7);
                  int var78 = A();
                  A(alu("sub", var78, 2));
                  pc(42735, 1, 4);
                  int var79 = A();
                  A(alu("rlca", var79));
                  pc(42736, 1, 4);
                  int var80 = A();
                  A(alu("rlca", var80));
                  pc(42737, 1, 4);
                  int var81 = A();
                  A(alu("rlca", var81));
                  pc(42738, 1, 4);
                  E(A());
                  pc(42739, 2, 19);
                  A(mem(IX() + ENTITY_DIRECTION, 42739));
                  pc(42742, 1, 4);
                  int var82 = A();
                  A(alu("rrca", var82));
                  pc(42743, 1, 4);
                  int var83 = A();
                  A(alu("rrca", var83));
                  pc(42744, 1, 4);
                  int var84 = A();
                  A(alu("rrca", var84));
                  pc(42745, 1, 4);
                  int var85 = A();
                  A(alu("rrca", var85));
                  pc(42746, 1, 4);
                  int var86 = E();
                  int var87 = A();
                  A(alu("or", var87, var86));
                  pc(42747, 1, 4);
                  E(A());
                  pc(42748, 1, 10);
                  HL(42757);
                  pc(42751, 1, 11);
                  int var88 = DE();
                  int var89 = HL();
                  HL(alu("add16", var89, var88));
                  pc(42752, 1, 7);
                  A(mem(HL(), 42752));
                  pc(42753, 2, 19);
                  int var90 = IX() + ENTITY_SPRITE_FRAME;
                  int var91 = A();
                  wMem(var90, var91, 42753);
                  pc(42756, 1, 10);
                  return;
               }

               pc(42927, 2, 19);
               A(mem(IX() + ENTITY_SPEED, 42927));
               pc(42930, 1, 7);
               int var58 = A();
               A(alu("sub", var58, 6));
               pc(42932, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
               } else {
                  pc(42934, 1, 7);
                  A(0);
               }

               pc(42936, 2, 19);
               int var59 = IX() + ENTITY_SPEED;
               int var60 = A();
               wMem(var59, var60, 42936);
               pc(42939, 1, 7);
               E(12);
               pc(42941, 2, 19);
               A(mem(IX() + ENTITY_ACTION_TIMER, 42941));
               pc(42944, 1, 7);
               int var61 = A();
               alu("cp", var61, 3);
               pc(42946, 1, 7);
               if(flag(1, false)) {
                  tstates(5);
               } else {
                  pc(42948, 1, 4);
                  int var62 = E();
                  E(alu("inc", var62));
                  pc(42949, 1, 7);
                  int var63 = A();
                  alu("cp", var63, 10);
                  pc(42951, 1, 7);
                  if(flag(1, true)) {
                     tstates(5);
                  } else {
                     pc(42953, 1, 4);
                     int var64 = E();
                     E(alu("inc", var64));
                  }

                  pc(42954, 2, 19);
                  A(mem(IX() + ENTITY_ACTION, 42954));
                  pc(42957, 1, 7);
                  int var65 = A();
                  alu("cp", var65, 14);
                  pc(42959, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     pc(42970, 2, 19);
                     A(mem(IX() + ENTITY_DIRECTION, 42970));
                     pc(42973, 1, 4);
                     int var70 = A();
                     A(alu("rrca", var70));
                     pc(42974, 1, 4);
                     int var71 = A();
                     A(alu("rrca", var71));
                     pc(42975, 1, 4);
                     int var72 = A();
                     A(alu("rrca", var72));
                     pc(42976, 1, 4);
                     E(A());
                     pc(42977, 1, 10);
                     HL(42994);
                     pc(42980, 1, 11);
                     int var73 = DE();
                     int var74 = HL();
                     HL(alu("add16", var74, var73));
                     pc(42981, 2, 19);
                     A(mem(IX() + ENTITY_ACTION_TIMER, 42981));
                     pc(42984, 1, 7);
                     int var75 = A();
                     alu("cp", var75, 19);
                     pc(42986, 1, 7);
                     if(flag(1, true)) {
                        tstates(5);
                     } else {
                        pc(42988, 1, 6);
                        HL(inc16(HL()));
                     }

                     pc(42989, 1, 7);
                     A(mem(HL(), 42989));
                     pc(42990, 2, 19);
                     int var76 = IX() + ENTITY_SPRITE_FRAME;
                     int var77 = A();
                     wMem(var76, var77, 42990);
                     pc(42993, 1, 10);
                     return;
                  }

                  pc(42961, 1, 7);
                  int var66 = A();
                  alu("cp", var66, 12);
                  pc(42963, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                  } else {
                     pc(42965, 1, 4);
                     int var67 = E();
                     E(alu("dec", var67));
                     pc(42966, 1, 4);
                     int var68 = E();
                     E(alu("dec", var68));
                     pc(42967, 1, 4);
                     int var69 = E();
                     E(alu("dec", var69));
                     pc(42968, 1, 12);
                  }
               }
            } else {
               pc(42669, 2, 19);
               A(mem(IX() + ENTITY_ACTION_TIMER, 42669));
               pc(42672, 2, 8);
               int var43 = A();
               A(alu("srl", var43));
               pc(42674, 1, 4);
               E(A());
               pc(42675, 1, 10);
               HL(42702);
               pc(42678, 1, 11);
               int var44 = DE();
               int var45 = HL();
               HL(alu("add16", var45, var44));
               pc(42679, 1, 7);
               A(mem(HL(), 42679));
               pc(42680, 1, 4);
               int var46 = A();
               int var47 = A();
               A(alu("and", var47, var46));
               pc(42681, 1, 10);
               if(!flag(128, true)) {
                  pc(42684, 1, 4);
                  int var48 = E();
                  E(alu("dec", var48));
                  pc(42685, 2, 19);
                  A(mem(IX() + ENTITY_DIRECTION, 42685));
                  pc(42688, 1, 4);
                  int var49 = A();
                  A(alu("rrca", var49));
                  pc(42689, 1, 4);
                  int var50 = A();
                  A(alu("rrca", var50));
                  pc(42690, 1, 4);
                  int var51 = A();
                  A(alu("rrca", var51));
                  pc(42691, 1, 4);
                  int var52 = E();
                  int var53 = A();
                  A(alu("or", var53, var52));
                  pc(42692, 1, 4);
                  E(A());
                  pc(42693, 1, 10);
                  HL(42708);
                  pc(42696, 1, 11);
                  int var54 = DE();
                  int var55 = HL();
                  HL(alu("add16", var55, var54));
                  pc(42697, 1, 7);
                  A(mem(HL(), 42697));
               }

               pc(42698, 1, 4);
               E(A());
               pc(42699, 1, 10);
            }
         }
      } else {
         pc(42863, 2, 19);
         A(mem(IX() + ENTITY_SPRITE_FRAME, 42863));
         pc(42866, 1, 7);
         int var3 = A();
         A(alu("and", var3, 15));
         pc(42868, 1, 4);
         E(A());
         pc(42869, 2, 19);
         A(mem(IX() + ENTITY_SPEED, 42869));
         pc(42872, 1, 7);
         int var4 = A();
         alu("cp", var4, 16);
         pc(42874, 1, 7);
         if(flag(1, true)) {
            tstates(5);
            pc(42880, 1, 7);
            int var15 = A();
            A(alu("and", var15, 112));
            pc(42882, 1, 4);
            C(A());
            pc(42883, 2, 8);
            int var16 = A();
            A(alu("srl", var16));
            pc(42885, 1, 4);
            int var17 = C();
            int var18 = A();
            A(alu("add", var18, var17));
            pc(42886, 2, 19);
            int var19 = mem(IX() + ENTITY_ANIMATION, 42886);
            int var20 = A();
            A(alu("add", var20, var19));
            pc(42889, 2, 19);
            int var21 = IX() + ENTITY_ANIMATION;
            int var22 = A();
            wMem(var21, var22, 42889);
            pc(42892, 1, 7);
            if(flag(1, true)) {
               tstates(5);
            } else {
               pc(42894, 1, 4);
               int var23 = E();
               E(alu("inc", var23));
            }

            pc(42895, 1, 4);
            A(E());
            pc(42896, 1, 7);
            int var24 = A();
            alu("cp", var24, 6);
            pc(42898, 1, 7);
            if(flag(1, false)) {
               tstates(5);
            } else {
               pc(42900, 1, 7);
               E(1);
            }
         } else {
            pc(42876, 1, 7);
            E(0);
            pc(42878, 1, 12);
         }
      }

      pc(42902, 2, 19);
      A(mem(IX() + ENTITY_QUICK_TURN, 42902));
      pc(42905, 1, 4);
      int var5 = A();
      int var6 = A();
      A(alu("and", var6, var5));
      pc(42906, 1, 10);
      if(!flag(128, true)) {
         pc(42909, 1, 7);
         int var14 = A();
         A(alu("and", var14, 112));
         pc(42911, 1, 12);
      } else {
         pc(42913, 2, 19);
         A(mem(IX() + ENTITY_DIRECTION, 42913));
      }

      pc(42916, 1, 7);
      int var7 = A();
      alu("cp", var7, 80);
      pc(42918, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         pc(42920, 1, 4);
         int var8 = A();
         A(alu("cpl", var8));
         pc(42921, 1, 4);
         int var9 = A();
         A(alu("inc", var9));
      }

      pc(42922, 1, 4);
      int var10 = E();
      int var11 = A();
      A(alu("or", var11, var10));
      pc(42923, 2, 19);
      int var12 = IX() + ENTITY_SPRITE_FRAME;
      int var13 = A();
      wMem(var12, var13, 42923);
      pc(42926, 1, 10);
   }

   // $A802: ubica la pelota junto a su poseedor IX: BALL_X = X del jugador + BALL_CARRY_X_OFFSETS[i], BALL_Y = Y + BALL_CARRY_Y_OFFSETS[i], con i = direccion / 16 (pelota al pie, adelante) u otro indice segun la accion.
   // Tambien la altura: accion 1 o 3 = 22 sobre el jugador (arriba de la cabeza); accion 2, arquero con la pelota (estado 10) y accion 9 = 11 (en las manos); acciones 4 y 5 = 17; en esos casos BALL_BOUNCE_PHASE = 20.
   // Evidencia: escritores de BALL_Y ($A86D) y BALL_X ($A85D, $A861); 4409 corridas.
   // @abstraccion Pelota
   public void carryBall() {
      pc(43010, 1, 7);
      D(0);
      pc(43012, 2, 19);
      A(mem(IX() + ENTITY_DIRECTION, 43012));
      pc(43015, 1, 4);
      int var1 = A();
      A(alu("rrca", var1));
      pc(43016, 1, 4);
      int var2 = A();
      A(alu("rrca", var2));
      pc(43017, 1, 4);
      int var3 = A();
      A(alu("rrca", var3));
      pc(43018, 1, 4);
      int var4 = A();
      A(alu("rrca", var4));
      pc(43019, 1, 4);
      E(A());
      pc(43020, 2, 19);
      A(mem(IX() + ENTITY_ACTION, 43020));
      pc(43023, 1, 4);
      int var5 = A();
      int var6 = A();
      A(alu("and", var6, var5));
      pc(43024, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         pc(43026, 1, 7);
         int var7 = A();
         alu("cp", var7, 10);
         pc(43028, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            label88: {
               pc(43030, 1, 7);
               int var8 = A();
               alu("cp", var8, 3);
               pc(43032, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  pc(43034, 1, 7);
                  int var9 = A();
                  alu("cp", var9, 8);
                  pc(43036, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     break label88;
                  }

                  pc(43038, 1, 7);
                  int var10 = A();
                  alu("cp", var10, 2);
                  pc(43040, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     break label88;
                  }

                  pc(43042, 1, 7);
                  int var11 = A();
                  alu("cp", var11, 1);
                  pc(43044, 1, 7);
                  if(flag(64, true)) {
                     tstates(5);
                     pc(43050, 1, 7);
                     int var40 = A();
                     alu("cp", var40, 9);
                     pc(43052, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                     } else {
                        pc(43054, 1, 7);
                        int var41 = A();
                        alu("cp", var41, 12);
                        pc(43056, 1, 7);
                        if(flag(64, false)) {
                           tstates(5);
                        } else {
                           pc(43058, 1, 7);
                           int var42 = A();
                           alu("cp", var42, 11);
                           pc(43060, 1, 7);
                           if(flag(64, true)) {
                              tstates(5);
                              pc(43068, 1, 7);
                              int var44 = A();
                              A(alu("sub", var44, 4));
                              pc(43070, 1, 4);
                              C(A());
                              pc(43071, 1, 4);
                              int var45 = A();
                              A(alu("rlca", var45));
                              pc(43072, 1, 4);
                              int var46 = A();
                              A(alu("rlca", var46));
                              pc(43073, 1, 4);
                              int var47 = C();
                              int var48 = A();
                              A(alu("add", var48, var47));
                              pc(43074, 1, 7);
                              int var49 = A();
                              A(alu("add", var49, 9));
                              pc(43076, 1, 10);
                              HL(43195);
                              pc(43079, 1, 11);
                              int var50 = DE();
                              int var51 = HL();
                              HL(alu("add16", var51, var50));
                              pc(43080, 1, 7);
                              int var52 = mem(HL(), 43080);
                              int var53 = A();
                              A(alu("add", var53, var52));
                              pc(43081, 1, 4);
                              E(A());
                           } else {
                              pc(43062, 1, 4);
                              A(E());
                              pc(43063, 1, 7);
                              int var43 = A();
                              A(alu("add", var43, 29));
                              pc(43065, 1, 4);
                              E(A());
                              pc(43066, 1, 12);
                           }
                        }
                     }
                     break label88;
                  }
               }

               pc(43046, 1, 7);
               E(8);
               pc(43048, 1, 12);
            }
         }
      }

      pc(43082, 1, 10);
      HL(BALL_CARRY_X_OFFSETS);
      pc(43085, 1, 11);
      int var12 = DE();
      int var13 = HL();
      HL(alu("add16", var13, var12));
      pc(43086, 1, 11);
      push(DE());
      pc(43087, 1, 7);
      E(mem(HL(), 43087));
      pc(43088, 2, 8);
      int var14 = E();
      bit(7, var14);
      pc(43090, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         pc(43092, 1, 4);
         int var15 = D();
         D(alu("dec", var15));
      }

      label78: {
         label77: {
            pc(43093, 2, 19);
            L(mem(IX() + ENTITY_X_LOW, 43093));
            pc(43096, 2, 19);
            H(mem(IX() + ENTITY_X_HIGH, 43096));
            pc(43099, 1, 11);
            int var16 = DE();
            int var17 = HL();
            HL(alu("add16", var17, var16));
            pc(43100, 1, 4);
            A(L());
            pc(43101, 1, 13);
            int var18 = A();
            wMem(BALL_X_LOW, var18, 43101);
            pc(43104, 1, 4);
            A(H());
            pc(43105, 1, 13);
            int var19 = A();
            wMem(BALL_X_HIGH, var19, 43105);
            pc(43108, 1, 10);
            DE(pop());
            pc(43109, 1, 10);
            HL(BALL_CARRY_Y_OFFSETS);
            pc(43112, 1, 11);
            int var20 = DE();
            int var21 = HL();
            HL(alu("add16", var21, var20));
            pc(43113, 2, 19);
            A(mem(IX() + ENTITY_Y, 43113));
            pc(43116, 1, 7);
            int var22 = mem(HL(), 43116);
            int var23 = A();
            A(alu("add", var23, var22));
            pc(43117, 1, 13);
            int var24 = A();
            wMem(BALL_Y, var24, 43117);
            pc(43120, 2, 19);
            A(mem(IX() + ENTITY_ACTION, 43120));
            pc(43123, 1, 4);
            int var25 = A();
            int var26 = A();
            A(alu("and", var26, var25));
            pc(43124, 1, 7);
            if(flag(64, true)) {
               tstates(5);
               pc(43134, 1, 7);
               int var32 = A();
               alu("cp", var32, 8);
               pc(43136, 1, 5);
               if(flag(64, false)) {
                  tstates(6);
                  return;
               }

               pc(43137, 1, 7);
               int var33 = A();
               alu("cp", var33, 2);
               pc(43139, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  pc(43141, 1, 7);
                  int var34 = A();
                  alu("cp", var34, 3);
                  pc(43143, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     break label77;
                  }

                  pc(43145, 1, 7);
                  int var35 = A();
                  alu("cp", var35, 1);
                  pc(43147, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     break label77;
                  }

                  pc(43149, 1, 7);
                  int var36 = A();
                  alu("cp", var36, 10);
                  pc(43151, 1, 7);
                  if(!flag(64, true)) {
                     pc(43153, 1, 7);
                     A(4);
                     pc(43155, 1, 12);
                     break label78;
                  }

                  tstates(5);
                  pc(43161, 1, 7);
                  int var37 = A();
                  alu("cp", var37, 9);
                  pc(43163, 1, 7);
                  if(flag(64, true)) {
                     tstates(5);
                     pc(43175, 1, 7);
                     int var39 = A();
                     alu("cp", var39, 6);
                     pc(43177, 1, 7);
                     A(0);
                     pc(43179, 1, 7);
                     if(flag(1, true)) {
                        tstates(5);
                     } else {
                        pc(43181, 1, 7);
                        A(17);
                     }
                     break label78;
                  }

                  pc(43165, 2, 19);
                  A(mem(IX() + ENTITY_ACTION_TIMER, 43165));
                  pc(43168, 1, 7);
                  int var38 = A();
                  alu("cp", var38, 10);
                  pc(43170, 1, 5);
                  if(flag(1, false)) {
                     tstates(6);
                     return;
                  }
               }
            } else {
               pc(43126, 2, 19);
               A(mem(IX() + ENTITY_STATE, 43126));
               pc(43129, 1, 7);
               int var27 = A();
               alu("cp", var27, 10);
               pc(43131, 1, 7);
               if(!flag(64, false)) {
                  pc(43133, 1, 10);
                  return;
               }

               tstates(5);
            }

            pc(43171, 1, 7);
            A(11);
            pc(43173, 1, 12);
            break label78;
         }

         pc(43157, 1, 7);
         A(22);
         pc(43159, 1, 12);
      }

      pc(43183, 2, 19);
      int var28 = mem(IX() + ENTITY_HEIGHT, 43183);
      int var29 = A();
      A(alu("add", var29, var28));
      pc(43186, 1, 13);
      int var30 = A();
      wMem(BALL_HEIGHT, var30, 43186);
      pc(43189, 1, 7);
      A(20);
      pc(43191, 1, 13);
      int var31 = A();
      wMem(BALL_BOUNCE_PHASE, var31, 43191);
      pc(43194, 1, 10);
   }

   // $A939: lee el control de UN jugador y lo devuelve en A como 5 bits: bit0 arriba, bit1 abajo, bit2 izquierda, bit3 derecha, bit4 disparo.
   // Entrada: HL = tabla de control del jugador (P1_CONTROL_TABLE o P2_CONTROL_TABLE). Si su primer byte es 0 el jugador usa joystick Kempston (puerto 0x1F);
   // si no, la tabla son 5 pares (semifila, mascara) en el orden disparo, derecha, izquierda, abajo, arriba, y se lee cada tecla del puerto 0xFE.
   // Salida: A = bits de joystick (1 = apretado); usa B, E, HL.
   // Evidencia: los dos in( del metodo; 162143 corridas, 499899 lecturas (semifilas 0xBF, 0xDF, 0xFD y puerto 0x1F en r4); el orden de bits sale del cableado
   // Kempston (derecha, izquierda, abajo, arriba, disparo rotados a A) y del texto del menu en $FE33 "Fire Right Left Down Up", el orden en que $FEA8 llena la tabla.
   // El informe de octubre decia bit0 = abajo: el cableado Kempston y la tabla Sinclair dicen bit0 = arriba.
   // @abstraccion Control
   public void readControls() {
      pc(43321, 1, 7);
      B(5);
      pc(43323, 1, 7);
      A(mem(HL(), 43323));
      pc(43324, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(43325, 1, 7);
      if(flag(64, true)) {
         tstates(5);

         while(true) {
            // teclado: 5 pares (semifila, mascara); cada tecla apretada entra como 1 por la derecha de E
            pc(43345, 1, 7);
            A(mem(HL(), 43345));
            pc(43346, 1, 11);
            A(in(A() << 8 | PORT_KEYBOARD, 43346));
            pc(43348, 1, 6);
            HL(inc16(HL()));
            pc(43349, 1, 7);
            int var9 = mem(HL(), 43349);
            int var10 = A();
            A(alu("and", var10, var9));
            pc(43350, 1, 7);
            if(flag(64, true)) {
               tstates(5);
            } else {
               pc(43352, 1, 4);
               int var11 = A();
               alu("scf", var11);
            }

            pc(43353, 2, 8);
            int var12 = E();
            E(alu("rl", var12));
            pc(43355, 1, 6);
            HL(inc16(HL()));
            pc(43356, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(43358, 1, 4);
               A(E());
               pc(43359, 1, 7);
               int var13 = A();
               A(alu("and", var13, 31));
               pc(43361, 1, 10);
               return;
            }

            tstates(5);
         }
      } else {
         // Kempston: los 4 bits de direccion se rotan a A (queda derecha, izquierda, abajo, arriba en los bits 3..0) y el disparo pasa al bit 4
         pc(43327, 1, 11);
         A(in(A() << 8 | PORT_KEMPSTON, 43327));
         pc(43329, 1, 4);
         E(A());
         pc(43330, 1, 4);
         int var3 = B();
         B(alu("dec", var3));

         while(true) {
            pc(43331, 2, 8);
            int var4 = E();
            E(alu("rr", var4));
            pc(43333, 2, 8);
            int var5 = A();
            A(alu("rl", var5));
            pc(43335, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(43337, 1, 7);
               int var6 = A();
               A(alu("and", var6, 15));
               pc(43339, 2, 8);
               int var7 = E();
               E(alu("rr", var7));
               pc(43341, 1, 5);
               if(flag(1, true)) {
                  tstates(6);
                  return;
               } else {
                  pc(43342, 1, 7);
                  int var8 = A();
                  A(alu("or", var8, 16));
                  pc(43344, 1, 10);
                  return;
               }
            }

            tstates(5);
         }
      }
   }

   // $A962: BALL_ROLL_FRAME = (cuadro + 1) mod 3. Conserva A.
   // @abstraccion Pelota
   public void advanceBallRollFrame() {
      pc(43362, 1, 4);
      D(A());
      pc(43363, 1, 13);
      A(mem(BALL_ROLL_FRAME, 43363));
      pc(43366, 1, 4);
      int var1 = A();
      A(alu("inc", var1));
      pc(43367, 1, 7);
      int var2 = A();
      alu("cp", var2, 3);
      pc(43369, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         pc(43371, 1, 7);
         A(0);
      }

      pc(43373, 1, 13);
      int var3 = A();
      wMem(BALL_ROLL_FRAME, var3, 43373);
      pc(43376, 1, 4);
      A(D());
      pc(43377, 1, 10);
   }

   // $AB61: tarea del orden de dibujo (solo si DRAW_ORDER_READY esta en 0): llena DRAW_ORDER_NEXT con 0xFF.
   // @abstraccion Sprite
   public void clearDrawOrderNext() {
      pc(43873, 1, 10);
      HL(DRAW_ORDER_NEXT);
      pc(43876, 1, 7);
      B(8);
      pc(43878, 1, 7);
      A(255);
   }

   // $AB6C: minimo = 0xFF (operando de la comparacion, DRAW_SORT_MINIMUM_OPERAND); IX = TICKS.
   // @abstraccion Sprite
   public void resetDrawSortMinimum() {
      pc(43884, 1, 13);
      int var1 = A();
      wMem(DRAW_SORT_MINIMUM_OPERAND, var1, 43884);
      pc(43887, 2, 14);
      IX(TICKS);
   }

   // $AB73: copia las 8 Y (7 entidades y la pelota, desde $92E1) a SCRATCH_VALUE; repite si TICKS cambio mientras copiaba (entro la ISR).
   // @abstraccion Sprite
   public void snapshotEntityYs() {
      pc(43891, 1, 7);
      C(8);
      pc(43893, 1, 13);
      A(mem(TICKS, 43893));
      pc(43896, 1, 10);
      HL(37601);
      pc(43899, 1, 10);
      DE(SCRATCH_VALUE);
      pc(43902, 2, 21);
      ldir(43902);
      pc(43904, 2, 19);
      int var1 = mem(IX() + 0, 43904);
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $AB85: DE = ultimo lugar de DRAW_ORDER_NEXT; contador de 8 pasadas en DIRECTION_TO_TARGET (aca es solo una celda de trabajo).
   // @abstraccion Sprite
   public void beginDrawSort() {
      pc(43909, 1, 10);
      DE(37515);
      pc(43912, 1, 7);
      A(7);
      pc(43914, 1, 13);
      int var1 = A();
      wMem(DIRECTION_TO_TARGET, var1, 43914);
   }

   // $AB8D: una pasada: recorre las 8 Y copiadas desde la ultima.
   // @abstraccion Sprite
   public void beginMinimumScan() {
      pc(43917, 1, 7);
      B(8);
      pc(43919, 1, 10);
      HL(37501);
   }

   // $AB92: compara la Y con el minimo de la pasada.
   // @abstraccion Sprite
   public void compareWithMinimum() {
      pc(43922, 1, 7);
      A(mem(HL(), 43922));
      pc(43923, 1, 7);
      int minimum = mem(DRAW_SORT_MINIMUM_OPERAND, 43923);
      int var2 = A();
      alu("cp", var2, minimum);
   }

   // $AB97: minimo nuevo: lo guarda en el operando y C = su posicion.
   // @abstraccion Sprite
   public void storeNewMinimum() {
      pc(43927, 1, 13);
      int var1 = A();
      wMem(DRAW_SORT_MINIMUM_OPERAND, var1, 43927);
      pc(43930, 1, 4);
      C(B());
   }

   // $AB9E: tacha la Y elegida (0xFF) y anota su indice en DRAW_ORDER_NEXT de atras hacia adelante: el ultimo lugar queda con la Y mas chica.
   // Como selectSpriteInDrawOrder recorre la lista del lugar 7 al 0, se dibuja primero el de mas arriba en pantalla (el mas lejano) y al final el mas cercano. Resuelve el INCIERTO de selectSpriteInDrawOrder.
   // @abstraccion Sprite
   public void emitFarthestRemaining() {
      pc(43934, 1, 7);
      A(255);
      pc(43936, 1, 13);
      int var1 = A();
      wMem(DRAW_SORT_MINIMUM_OPERAND, var1, 43936);
      pc(43939, 1, 4);
      int var2 = C();
      C(alu("dec", var2));
      pc(43940, 1, 10);
      HL(SCRATCH_VALUE);
      pc(43943, 1, 11);
      int var3 = BC();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(43944, 1, 7);
      int var5 = A();
      wMem(HL(), var5, 43944);
      pc(43945, 1, 4);
      A(C());
      pc(43946, 1, 7);
      int var6 = A();
      wMem(DE(), var6, 43946);
      pc(43947, 1, 6);
      DE(dec16(DE()));
      pc(43948, 1, 13);
      A(mem(DIRECTION_TO_TARGET, 43948));
      pc(43951, 1, 4);
      int var7 = A();
      A(alu("dec", var7));
      pc(43952, 1, 13);
      int var8 = A();
      wMem(DIRECTION_TO_TARGET, var8, 43952);
   }

   // $ABB6: DRAW_ORDER_READY = 0xFF: la ISR puede copiar la lista (publishDrawOrder).
   // @abstraccion Sprite
   public void markDrawOrderReady() {
      pc(43958, 1, 13);
      int var1 = A();
      wMem(DRAW_ORDER_READY, var1, 43958);
      pc(43961, 1, 10);
   }

   // $ABC3: tarea del plantel (entrada $ABBC del planificador, periodo 3): recorre las 7 entidades buscando una que se pueda reciclar.
   // Las 7 entidades son una ventana sobre los 22 jugadores: la que queda fuera de la camara, no es de un humano y esta en un estado libre se reasigna a otro jugador que corresponda a la zona que se esta viendo.
   // Evidencia: 4003 corridas; ENTITY_IDENTITY cambia 13 a 38 veces por entidad en r4.
   // @abstraccion Plantel
   public void beginRosterScan() {
      pc(43971, 2, 14);
      IY(37729);
      pc(43975, 1, 7);
      B(7);
   }

   // $ABC9: reciclable = sin control humano (ENTITY_CONTROL & 0xC0 = 0), estado menor que 5 o con bit 7, y fuera de la camara.
   // @abstraccion Plantel
   public void testEntityRecyclable() {
      pc(43977, 2, 19);
      A(mem(IY() + ENTITY_CONTROL, 43977));
      pc(43980, 1, 7);
      int var1 = A();
      A(alu("and", var1, 192));
   }

   // $ABD0: reciclable: ENTITY_STATE menor que 5 o con el bit 7.
   // @abstraccion Plantel
   public void testRecyclableState() {
      pc(43984, 2, 19);
      A(mem(IY() + ENTITY_STATE, 43984));
      pc(43987, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $ABDB: y fuera de la camara (testEntityOutsideCamera): sigue en testTeamsEntering.
   // @abstraccion Plantel
   public void testRecyclableOffCamera() {
      pc(43995, 1, 17);
      push(43998);
      int var1 = SP();
      testEntityOutsideCamera();
      if(!returned(var1)) {
         ;
      }
   }

   // $ABE5: ATTACKING_SIDE = mitad de la cancha donde esta la camara; solo con la camara cerca de un fondo (X menor que 40 o desde 462) sigue al balance de equipos.
   // Fase 4e: el balance es countTeamsOnScreen y chooseTeamToReinforce; no es fuera de juego (el arbitro no tiene esa reanudacion: ver decideRestart).
   // @abstraccion Plantel
   public void testCameraNearGoalEnd() {
      pc(44005, 1, 16);
      HL(mem16(CAMERA_X, 44005));
      pc(44008, 1, 4);
      A(H());
      pc(44009, 1, 7);
      int var1 = A();
      alu("cp", var1, 1);
      pc(44011, 1, 4);
      int var2 = A();
      alu("ccf", var2);
      pc(44012, 1, 4);
      int var3 = A();
      A(alu("rra", var3));
      pc(44013, 1, 7);
      int var4 = A();
      A(alu("and", var4, 128));
      pc(44015, 1, 13);
      int var5 = A();
      wMem(ATTACKING_SIDE, var5, 44015);
      pc(44018, 1, 10);
      DE(40);
      pc(44021, 2, 15);
      int var6 = DE();
      int var7 = HL();
      HL(alu("sbc16", var7, var6));
   }

   // $ABF9: CAMERA_X de 462 en adelante: cerca del fondo derecho.
   // @abstraccion Plantel
   public void testCameraNearRightEnd() {
      pc(44025, 1, 10);
      DE(422);
      pc(44028, 2, 15);
      int var1 = DE();
      int var2 = HL();
      HL(alu("sbc16", var2, var1));
   }

   // $AC03: camara cerca de un fondo: cuenta por equipo cuantas de las 7 entidades hay (TEAM_COUNTS + 0 y + 1) y cuantas de ellas son reciclables (+ 2 y + 3: fuera de camara, estado libre, sin humano).
   // El informe de octubre leyo esto como fuera de juego. No hay fuera de juego: el resultado solo decide de que equipo es el proximo jugador que entra a pantalla.
   // @abstraccion Plantel
   public void countTeamsOnScreen() {
      pc(44035, 1, 10);
      BC(0);
      pc(44038, 2, 20);
      int var1 = BC();
      wMem16(TEAM_COUNTS, var1, 44038);
      pc(44042, 2, 20);
      int var2 = BC();
      wMem16(TEAM_COUNTS + 2, var2, 44042);
      pc(44046, 1, 7);
      B(7);
      pc(44048, 2, 14);
      IY(37729);
   }

   // $AC14: bucle de countTeamsOnScreen.
   // @abstraccion Plantel
   public void countEntityTeam() {
      pc(44052, 2, 14);
      IX(TEAM_COUNTS);
      pc(44056, 1, 13);
      A(mem(ATTACKING_SIDE, 44056));
      pc(44059, 2, 19);
      int var1 = mem(IY() + ENTITY_IDENTITY, 44059);
      int var2 = A();
      A(alu("xor", var2, var1));
      pc(44062, 2, 8);
      int var3 = A();
      A(alu("sla", var3));
   }

   // $AC26: TEAM_COUNTS[equipo]++ y mira el estado de la entidad.
   // @abstraccion Plantel
   public void countTeamEntity() {
      pc(44070, 2, 23);
      int var1 = IX() + 0;
      int teamCount = mem(var1, 44070);
      int var3 = alu("inc", teamCount);
      wMem(var1, var3, 44070);
      pc(44073, 2, 19);
      A(mem(IY() + ENTITY_STATE, 44073));
      pc(44076, 1, 4);
      int var4 = A();
      int var5 = A();
      A(alu("and", var5, var4));
   }

   // $AC34: fuera de la camara...
   // @abstraccion Plantel
   public void testCountedEntityOffCamera() {
      pc(44084, 1, 17);
      push(44087);
      int var1 = SP();
      testEntityOutsideCamera();
      if(!returned(var1)) {
         ;
      }
   }

   // $AC39: ...y sin mando...
   // @abstraccion Plantel
   public void testCountedEntityNotHuman() {
      pc(44089, 2, 19);
      A(mem(IY() + ENTITY_CONTROL, 44089));
      pc(44092, 1, 7);
      int var1 = A();
      A(alu("and", var1, 192));
   }

   // $AC40: ...TEAM_COUNTS[equipo + 2]++: entidades de ese equipo que se pueden reasignar.
   // @abstraccion Plantel
   public void countTeamSpareEntity() {
      pc(44096, 2, 23);
      int var1 = IX() + 2;
      int spareCount = mem(var1, 44096);
      int var3 = alu("inc", spareCount);
      wMem(var1, var3, 44096);
   }

   // $AC47: C = -1, 0 o 1 segun los conteos: que equipo necesita una entidad mas cerca del arco.
   // INCIERTO: la regla exacta (umbral de 4 del equipo que ataca).
   // @abstraccion Plantel
   // @abstraccion IA
   public void chooseTeamToReinforce() {
      pc(44103, 2, 14);
      IY(37729);
      pc(44107, 1, 7);
      B(7);
      pc(44109, 1, 7);
      C(255);
      pc(44111, 1, 13);
      A(mem(TEAM_COUNTS + 1, 44111));
      pc(44114, 1, 7);
      int var1 = A();
      alu("cp", var1, 4);
   }

   // $AC56: el segundo equipo ya tiene 4 o mas: se le saca una si tiene reasignables (C = -1).
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Plantel
   public void testSecondTeamHasSpare() {
      pc(44118, 1, 13);
      A(mem(TEAM_COUNTS + 3, 44118));
      pc(44121, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $AC5C: C = 0: se le saca una al primer equipo si tiene reasignables.
   // @abstraccion Plantel
   public void testFirstTeamHasSpare() {
      pc(44124, 1, 4);
      int var1 = C();
      C(alu("inc", var1));
      pc(44125, 1, 13);
      A(mem(TEAM_COUNTS + 2, 44125));
      pc(44128, 1, 4);
      int var2 = A();
      int var3 = A();
      A(alu("and", var3, var2));
   }

   // $AC63: si no, C = -1 con reasignables del segundo equipo, o C = 1.
   // INCIERTO: el caso C = 1 (ningun equipo tiene reasignables fuera de camara).
   // @abstraccion Plantel
   public void fallBackToSecondTeamSpare() {
      pc(44131, 1, 4);
      int var1 = C();
      C(alu("dec", var1));
      pc(44132, 1, 13);
      A(mem(TEAM_COUNTS + 3, 44132));
      pc(44135, 1, 4);
      int var2 = A();
      int var3 = A();
      A(alu("and", var3, var2));
   }

   // $AC6C: bucle: busca una entidad sin humano, del equipo que sobra y fuera de camara.
   // @abstraccion Plantel
   public void findEntityToReassign() {
      pc(44140, 2, 19);
      A(mem(IY() + ENTITY_CONTROL, 44140));
      pc(44143, 1, 7);
      int var1 = A();
      A(alu("and", var1, 192));
   }

   // $AC73: compara el equipo de la entidad (identidad XOR ATTACKING_SIDE) con el signo de C.
   // @abstraccion Plantel
   public void testCandidateTeamMatchesChoice() {
      pc(44147, 1, 13);
      A(mem(ATTACKING_SIDE, 44147));
      pc(44150, 2, 19);
      int identity = mem(IY() + ENTITY_IDENTITY, 44150);
      int var2 = A();
      A(alu("xor", var2, identity));
   }

   // $AC8A: la candidata tiene que estar fuera de la camara.
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Plantel
   public void testReassignCandidateOffCamera() {
      pc(44170, 1, 17);
      testEntityOutsideCamera();
   }

   // $AC96: la reasigna (assignPlayerToEntity) con A = ATTACKING_SIDE.
   // @abstraccion Plantel
   public void reassignToAttackingSide() {
      pc(44182, 1, 13);
      A(mem(ATTACKING_SIDE, 44182));
      pc(44185, 1, 10);
   }

   // $AC9C: hay una entidad reciclable: con MATCH_STATE 0 (antes del saque inicial) los jugadores entran a la cancha de a uno.
   // @abstraccion Plantel
   public void testTeamsEntering() {
      pc(44188, 1, 13);
      A(mem(MATCH_STATE, 44188));
      pc(44191, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $ACA2: entra un jugador cada 30 ticks (ENTRY_LAST_TICK).
   // @abstraccion Plantel
   public void testEntryInterval() {
      pc(44194, 1, 13);
      A(mem(ENTRY_LAST_TICK, 44194));
      pc(44197, 1, 4);
      E(A());
      pc(44198, 1, 13);
      A(mem(TICKS, 44198));
      pc(44201, 1, 4);
      int var1 = E();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(44202, 1, 7);
      int var3 = A();
      alu("cp", var3, 30);
   }

   // $ACAE: busca en PLAYERS_ENTERED el primero de los 22 que todavia vale 0.
   // @abstraccion Plantel
   public void findPlayerNotEntered() {
      pc(44206, 1, 13);
      A(mem(TICKS, 44206));
      pc(44209, 1, 13);
      int var1 = A();
      wMem(ENTRY_LAST_TICK, var1, 44209);
      pc(44212, 1, 7);
      C(0);
      pc(44214, 1, 10);
      HL(PLAYERS_ENTERED);
   }

   // $ACBD: siguiente de los 22 de PLAYERS_ENTERED.
   // @abstraccion Plantel
   public void nextPlayerNotEntered() {
      pc(44221, 1, 6);
      HL(inc16(HL()));
      pc(44222, 1, 4);
      int var1 = C();
      C(alu("inc", var1));
      pc(44223, 1, 4);
      A(C());
      pc(44224, 1, 7);
      int var2 = A();
      alu("cp", var2, 22);
   }

   // $ACC6: lo marca (0xFF) y le da la entidad: identidad = indice / 2 con el equipo en el bit 7 (indice = numero * 2 + equipo), X = 306, Y = 25 (arriba de la cancha), direccion 0x40 y joystick abajo, velocidad 112: entra caminando.
   // Evidencia: 14 corridas en r4 y PLAYERS_ENTERED + n pasa de 0 a 0xFF de a uno; el informe de octubre tenia los valores al reves.
   // @abstraccion Plantel
   public void sendPlayerOntoPitch() {
      pc(44230, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
      pc(44231, 1, 7);
      int var2 = A();
      wMem(HL(), var2, 44231);
      pc(44232, 1, 4);
      A(C());
      pc(44233, 1, 4);
      int var3 = A();
      A(alu("rrca", var3));
      pc(44234, 2, 19);
      int var4 = IY() + ENTITY_IDENTITY;
      int var5 = A();
      wMem(var4, var5, 44234);
      pc(44237, 2, 19);
      wMem(IY() + ENTITY_DIRECTION, 64, 44237);
      pc(44241, 2, 19);
      wMem(IY() + ENTITY_X_LOW, 50, 44241);
      pc(44245, 2, 19);
      wMem(IY() + ENTITY_X_HIGH, 1, 44245);
      pc(44249, 2, 19);
      wMem(IY() + ENTITY_JOYSTICK, 2, 44249);
      pc(44253, 2, 19);
      wMem(IY() + ENTITY_Y, 25, 44253);
      pc(44257, 2, 19);
      wMem(IY() + ENTITY_SPEED, 112, 44257);
      pc(44261, 1, 12);
   }

   // $ACE7: en juego: llama a classifyCameraZone; si el jugador de la entidad no corresponde a la zona visible se le busca reemplazo.
   // @abstraccion Plantel
   public void testEntityBelongsToZone() {
      pc(44263, 1, 17);
      push(44266);
      int var1 = SP();
      classifyCameraZone();
      if(!returned(var1)) {
         ;
      }
   }

   // $ACEC: la entidad corresponde a la zona: solo con el bit 7 de MATCH_STATE (en juego) sigue la prueba del numero 7.
   // @abstraccion Plantel
   public void testInPlayForNumber7() {
      pc(44268, 1, 13);
      A(mem(MATCH_STATE, 44268));
      pc(44271, 1, 4);
      int var1 = A();
      A(alu("rla", var1));
   }

   // $ACF2: numero 8 o mas (delantero).
   // @abstraccion Plantel
   public void testEntityIsForward() {
      pc(44274, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 44274));
      pc(44277, 1, 7);
      int var1 = A();
      A(alu("and", var1, 127));
      pc(44279, 1, 7);
      int var2 = A();
      alu("cp", var2, 8);
   }

   // $ACFE: y CAMERA_ZONE = 2 (el medio).
   // @abstraccion Plantel
   public void testMidfieldZone() {
      pc(44286, 1, 13);
      A(mem(CAMERA_ZONE, 44286));
      pc(44289, 1, 7);
      int var1 = A();
      alu("cp", var1, 2);
   }

   // $AD05: busca en las 7 entidades al numero 7 del lado ATTACKING_SIDE.
   // @abstraccion Plantel
   public void beginSearchForNumber7() {
      pc(44293, 1, 13);
      A(mem(ATTACKING_SIDE, 44293));
      pc(44296, 1, 7);
      int var1 = A();
      A(alu("or", var1, 7));
      pc(44298, 2, 14);
      IX(37729);
      pc(44302, 1, 7);
      C(7);
   }

   // $AD10: si ya esta en pantalla no hace nada.
   // @abstraccion Plantel
   public void testNumber7OnScreen() {
      pc(44304, 2, 19);
      int identity = mem(IX() + ENTITY_IDENTITY, 44304);
      int var2 = A();
      alu("cp", var2, identity);
   }

   // $AD15: entidad anterior; si no aparecio, la entidad del delantero pasa a ser el 7 (assignPlayerToEntity).
   // Evidencia: 510 busquedas en r4.
   // @abstraccion Plantel
   public void nextEntityInNumber7Search() {
      pc(44309, 2, 10);
      IX(dec16(IX()));
      pc(44311, 1, 4);
      int var1 = C();
      C(alu("dec", var1));
   }

   // $AD21: A = R & 3: por cual numero del rango de la zona se empieza.
   // @abstraccion Plantel
   public void randomStartNumber() {
      pc(44321, 2, 9);
      A(ldAR());
      pc(44323, 1, 7);
      int var1 = A();
      A(alu("and", var1, 3));
   }

   // $AD27: elige un numero de jugador del rango de la zona (ZONE_NUMBER_RANGES), empezando por uno al azar (R & 3).
   // @abstraccion Plantel
   public void pickPlayerNumberForZone() {
      pc(44327, 1, 10);
      HL(ZONE_NUMBER_RANGES);
      pc(44330, 1, 7);
      D(0);
      pc(44332, 1, 13);
      A(mem(CAMERA_ZONE, 44332));
      pc(44335, 1, 4);
      E(A());
      pc(44336, 1, 11);
      int var1 = DE();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(44337, 1, 11);
      int var3 = DE();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(44338, 1, 7);
      A(mem(HL(), 44338));
      pc(44339, 1, 6);
      HL(inc16(HL()));
      pc(44340, 1, 4);
      int var5 = B();
      int var6 = A();
      A(alu("add", var6, var5));
      pc(44341, 1, 7);
      int var7 = mem(HL(), 44341);
      int var8 = A();
      alu("cp", var8, var7);
   }

   // $AD38: numero siguiente del rango (mod 4) hasta volver al primero.
   // @abstraccion Plantel
   public void nextNumberInZone() {
      pc(44344, 1, 4);
      int var1 = B();
      B(alu("inc", var1));
      pc(44345, 1, 4);
      A(B());
      pc(44346, 1, 7);
      int var2 = A();
      A(alu("and", var2, 3));
      pc(44348, 1, 4);
      B(A());
      pc(44349, 1, 4);
      int var3 = C();
      int var4 = A();
      alu("cp", var4, var3);
   }

   // $AD40: no quedan numeros libres de ese equipo: prueba con el otro equipo y la zona espejada (4 - zona).
   // @abstraccion Plantel
   public void switchZoneToOtherTeam() {
      pc(44352, 1, 13);
      A(mem(ATTACKING_SIDE, 44352));
      pc(44355, 1, 7);
      int var1 = A();
      A(alu("xor", var1, 128));
      pc(44357, 1, 13);
      int var2 = A();
      wMem(ATTACKING_SIDE, var2, 44357);
      pc(44360, 1, 13);
      A(mem(CAMERA_ZONE, 44360));
      pc(44363, 1, 4);
      int var3 = A();
      A(alu("cpl", var3));
      pc(44364, 1, 7);
      int var4 = A();
      A(alu("add", var4, 5));
      pc(44366, 1, 13);
      int var5 = A();
      wMem(CAMERA_ZONE, var5, 44366);
      pc(44369, 1, 4);
      E(A());
      pc(44370, 1, 12);
   }

   // $AD54: descarta el numero si alguna de las 7 entidades ya tiene esa identidad.
   // @abstraccion Plantel
   public void testNumberAlreadyOnScreen() {
      pc(44372, 1, 13);
      int var1 = A();
      wMem(SCRATCH_ENTITY, var1, 44372);
      pc(44375, 1, 4);
      D(A());
      pc(44376, 1, 13);
      A(mem(ATTACKING_SIDE, 44376));
      pc(44379, 1, 4);
      int var2 = D();
      int var3 = A();
      A(alu("or", var3, var2));
      pc(44380, 2, 14);
      IX(37729);
      pc(44384, 1, 7);
      E(7);
   }

   // $AD62: la identidad buscada ya esta en la entidad IX.
   // @abstraccion Plantel
   public void compareIdentityOnScreen() {
      pc(44386, 2, 19);
      int identity = mem(IX() + ENTITY_IDENTITY, 44386);
      int var2 = A();
      alu("cp", var2, identity);
   }

   // $AD67: entidad anterior (7 en total).
   // @abstraccion Plantel
   public void nextEntityInIdentityScan() {
      pc(44391, 2, 10);
      IX(dec16(IX()));
      pc(44393, 1, 4);
      int var1 = E();
      E(alu("dec", var1));
   }

   // $AD6C: ENTITY_IDENTITY = A y carga su posicion de formacion (loadFormationPosition). Si cae dentro de la ventana de la camara se la corre al borde, para que el jugador aparezca desde afuera.
   // @abstraccion Plantel
   public void assignPlayerToEntity() {
      pc(44396, 2, 19);
      int var1 = IY() + ENTITY_IDENTITY;
      int var2 = A();
      wMem(var1, var2, 44396);
      pc(44399, 1, 17);
      push(44402);
      int var3 = SP();
      loadFormationPosition();
      if(!returned(var3)) {
         pc(44402, 1, 16);
         HL(mem16(POSITION_B, 44402));
         pc(44405, 2, 20);
         BC(mem16(CAMERA_X, 44405));
         pc(44409, 1, 4);
         int var4 = A();
         int var5 = A();
         A(alu("and", var5, var4));
         pc(44410, 2, 15);
         int var6 = BC();
         int var7 = HL();
         HL(alu("sbc16", var7, var6));
      }
   }

   // $AD7E: posicion de formacion a 112 o mas de CAMERA_X: queda a la derecha de la ventana y sirve como esta.
   // @abstraccion Plantel
   public void testFormationRightOfCamera() {
      pc(44414, 1, 4);
      D(H());
      pc(44415, 1, 4);
      E(L());
      pc(44416, 1, 10);
      BC(112);
      pc(44419, 2, 15);
      int var1 = BC();
      int var2 = HL();
      HL(alu("sbc16", var2, var1));
   }

   // $AD87: cae dentro de la ventana: no puede aparecer a la vista; a menos de 55 prueba primero el borde izquierdo.
   // @abstraccion Plantel
   public void testFormationInLeftHalfOfWindow() {
      pc(44423, 1, 4);
      exHLDE();
      pc(44424, 1, 10);
      BC(55);
      pc(44427, 2, 15);
      int var1 = BC();
      int var2 = HL();
      HL(alu("sbc16", var2, var1));
   }

   // $AD8F: el borde izquierdo de la camara esta dentro de la cancha (CAMERA_X + Y / 2 de 97 en adelante).
   // @abstraccion Plantel
   public void testLeftEdgeInsidePitch() {
      pc(44431, 1, 13);
      A(mem(POSITION_B + 2, 44431));
      pc(44434, 2, 8);
      int var1 = A();
      A(alu("srl", var1));
      pc(44436, 1, 4);
      C(A());
      pc(44437, 1, 7);
      B(0);
      pc(44439, 1, 16);
      HL(mem16(CAMERA_X, 44439));
      pc(44442, 1, 11);
      int var2 = BC();
      int var3 = HL();
      HL(alu("add16", var3, var2));
      pc(44443, 1, 7);
      C(97);
      pc(44445, 2, 15);
      int var4 = BC();
      int var5 = HL();
      HL(alu("sbc16", var5, var4));
   }

   // $ADA1: POSITION_B.x = CAMERA_X.
   // @abstraccion Plantel
   public void placeAtLeftCameraEdge() {
      pc(44449, 1, 16);
      HL(mem16(CAMERA_X, 44449));
      pc(44452, 1, 16);
      int var1 = HL();
      wMem16(POSITION_B, var1, 44452);
      pc(44455, 1, 12);
   }

   // $ADA9: el borde derecho esta dentro de la cancha (CAMERA_X hasta 423 + Y / 2).
   // @abstraccion Plantel
   public void testRightEdgeInsidePitch() {
      pc(44457, 1, 13);
      A(mem(POSITION_B + 2, 44457));
      pc(44460, 2, 8);
      int var1 = A();
      A(alu("srl", var1));
      pc(44462, 1, 4);
      C(A());
      pc(44463, 1, 7);
      B(0);
      pc(44465, 1, 10);
      HL(423);
      pc(44468, 1, 11);
      int var2 = BC();
      int var3 = HL();
      HL(alu("add16", var3, var2));
      pc(44469, 2, 20);
      BC(mem16(CAMERA_X, 44469));
      pc(44473, 2, 15);
      int var4 = BC();
      int var5 = HL();
      HL(alu("sbc16", var5, var4));
   }

   // $ADBD: POSITION_B.x = CAMERA_X + 112.
   // @abstraccion Plantel
   public void placeAtRightCameraEdge() {
      pc(44477, 1, 16);
      HL(mem16(CAMERA_X, 44477));
      pc(44480, 1, 10);
      BC(112);
      pc(44483, 1, 11);
      int var1 = BC();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(44484, 1, 16);
      int var3 = HL();
      wMem16(POSITION_B, var3, 44484);
   }

   // $ADC7: copia POSITION_B a la entidad, la deja quieta (joystick, velocidad, temporizador y accion en 0) y recalcula su cansancio (refreshEntityFitness).
   // Evidencia: 123 corridas: 123 reasignaciones en r4.
   // @abstraccion Plantel
   public void placeEntityAtFormationPosition() {
      pc(44487, 1, 13);
      A(mem(POSITION_B, 44487));
      pc(44490, 2, 19);
      int var1 = IY() + ENTITY_X_LOW;
      int var2 = A();
      wMem(var1, var2, 44490);
      pc(44493, 1, 13);
      A(mem(POSITION_B + 1, 44493));
      pc(44496, 2, 19);
      int var3 = IY() + ENTITY_X_HIGH;
      int var4 = A();
      wMem(var3, var4, 44496);
      pc(44499, 1, 13);
      A(mem(POSITION_B + 2, 44499));
      pc(44502, 2, 19);
      int var5 = IY() + ENTITY_Y;
      int var6 = A();
      wMem(var5, var6, 44502);
      pc(44505, 1, 13);
      int var7 = A();
      wMem(ROLES_STALE, var7, 44505);
      pc(44508, 1, 7);
      A(0);
      pc(44510, 2, 19);
      int var8 = IY() + ENTITY_JOYSTICK;
      int var9 = A();
      wMem(var8, var9, 44510);
      pc(44513, 2, 19);
      int var10 = IY() + ENTITY_SPEED;
      int var11 = A();
      wMem(var10, var11, 44513);
      pc(44516, 2, 19);
      int var12 = IY() + ENTITY_ACTION_TIMER;
      int var13 = A();
      wMem(var12, var13, 44516);
      pc(44519, 2, 19);
      int var14 = IY() + ENTITY_ACTION;
      int var15 = A();
      wMem(var14, var15, 44519);
      pc(44522, 1, 17);
      push(44525);
      int var16 = SP();
      refreshEntityFitness();
      if(!returned(var16)) {
         pc(44525, 1, 10);
      }
   }

   // $ADF0: CAMERA_ZONE = zona de la cancha donde esta la camara (0 a 4 por CAMERA_ZONE_LIMITS: 109, 187, 305, 383), espejada para el equipo del bit 7; ATTACKING_SIDE = equipo de la entidad IY. Z = el numero del jugador esta en el rango de la zona.
   // Rangos (ZONE_NUMBER_RANGES): zona 0 numeros 0-3, zona 1 4-7, zona 2 7-10, zonas 3 y 4 8-10: es la formacion (defensa, medio, ataque) por numero de camiseta.
   // Evidencia: 37720 corridas.
   // @abstraccion Plantel
   // @abstraccion IA
   public void classifyCameraZone() {
      pc(44528, 1, 11);
      push(HL());
      pc(44529, 1, 11);
      push(DE());
      pc(44530, 1, 11);
      push(BC());
      pc(44531, 1, 7);
      A(255);
      pc(44533, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(44534, 1, 10);
      HL(CAMERA_ZONE_LIMITS);

      while(true) {
         pc(44537, 1, 4);
         int var3 = A();
         A(alu("inc", var3));
         pc(44538, 1, 7);
         C(mem(HL(), 44538));
         pc(44539, 1, 6);
         HL(inc16(HL()));
         pc(44540, 1, 7);
         B(mem(HL(), 44540));
         pc(44541, 1, 6);
         HL(inc16(HL()));
         pc(44542, 1, 4);
         exHLDE();
         pc(44543, 1, 16);
         HL(mem16(CAMERA_X, 44543));
         pc(44546, 2, 15);
         int var4 = BC();
         int var5 = HL();
         HL(alu("sbc16", var5, var4));
         pc(44548, 1, 4);
         exHLDE();
         pc(44549, 1, 7);
         if(!flag(1, true)) {
            pc(44551, 1, 4);
            E(A());
            pc(44552, 2, 19);
            A(mem(IY() + ENTITY_IDENTITY, 44552));
            pc(44555, 1, 11);
            push(AF());
            pc(44556, 1, 7);
            int var6 = A();
            A(alu("and", var6, 127));
            pc(44558, 1, 13);
            int var7 = A();
            wMem(SCRATCH_ENTITY, var7, 44558);
            pc(44561, 1, 10);
            AF(pop());
            pc(44562, 1, 7);
            int var8 = A();
            A(alu("and", var8, 128));
            pc(44564, 1, 13);
            int var9 = A();
            wMem(ATTACKING_SIDE, var9, 44564);
            pc(44567, 1, 4);
            A(E());
            pc(44568, 1, 10);
            if(!flag(128, true)) {
               pc(44571, 1, 7);
               A(4);
               pc(44573, 1, 4);
               int var25 = E();
               int var26 = A();
               A(alu("sub", var26, var25));
            }

            label30: {
               label29: {
                  pc(44574, 1, 4);
                  E(A());
                  pc(44575, 1, 13);
                  int var10 = A();
                  wMem(CAMERA_ZONE, var10, 44575);
                  pc(44578, 1, 13);
                  A(mem(MATCH_STATE, 44578));
                  pc(44581, 1, 7);
                  int var11 = A();
                  alu("cp", var11, 2);
                  pc(44583, 1, 7);
                  if(flag(64, true)) {
                     tstates(5);
                  } else {
                     pc(44585, 1, 13);
                     A(mem(KICKOFF_SIDE, 44585));
                     pc(44588, 2, 19);
                     int var12 = mem(IY() + ENTITY_IDENTITY, 44588);
                     int var13 = A();
                     A(alu("xor", var13, var12));
                     pc(44591, 1, 7);
                     int var14 = A();
                     alu("cp", var14, 135);
                     pc(44593, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                        break label29;
                     }
                  }

                  pc(44595, 1, 13);
                  A(mem(SCRATCH_ENTITY, 44595));
                  pc(44598, 1, 7);
                  D(0);
                  pc(44600, 1, 10);
                  HL(ZONE_NUMBER_RANGES);
                  pc(44603, 1, 11);
                  int var15 = DE();
                  int var16 = HL();
                  HL(alu("add16", var16, var15));
                  pc(44604, 1, 11);
                  int var17 = DE();
                  int var18 = HL();
                  HL(alu("add16", var18, var17));
                  pc(44605, 1, 7);
                  int var19 = mem(HL(), 44605);
                  int var20 = A();
                  alu("cp", var20, var19);
                  pc(44606, 1, 7);
                  if(flag(1, false)) {
                     tstates(5);
                  } else {
                     pc(44608, 1, 6);
                     HL(inc16(HL()));
                     pc(44609, 1, 7);
                     int var21 = mem(HL(), 44609);
                     int var22 = A();
                     alu("cp", var22, var21);
                     pc(44610, 1, 7);
                     if(!flag(1, true)) {
                        pc(44612, 1, 7);
                        A(0);
                        pc(44614, 1, 12);
                        break label30;
                     }

                     tstates(5);
                  }
               }

               pc(44616, 1, 7);
               A(1);
            }

            pc(44618, 1, 10);
            BC(pop());
            pc(44619, 1, 10);
            DE(pop());
            pc(44620, 1, 10);
            HL(pop());
            pc(44621, 1, 4);
            int var23 = A();
            int var24 = A();
            A(alu("and", var24, var23));
            pc(44622, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $B0EC: tarea 2: empieza por la entidad 6 (SCRATCH_ENTITY) el recorrido de ordenes pendientes.
   // @abstraccion Control.Seleccion
   public void beginOrderScan() {
      pc(45292, 1, 7);
      A(6);
      pc(45294, 1, 13);
      int var1 = A();
      wMem(SCRATCH_ENTITY, var1, 45294);
   }

   // $B0F1: por entidad: borra el candidato elegido (CHOSEN_ENTITY, BEST_ANGLE, MIN_DISTANCE); una entidad con ENTITY_FROZEN no recibe ordenes.
   // @abstraccion Control.Seleccion
   public void resetSwitchSearch() {
      pc(45297, 1, 7);
      A(255);
      pc(45299, 1, 13);
      int var1 = A();
      wMem(37484, var1, 45299);
      pc(45302, 1, 13);
      int var2 = A();
      wMem(CHOSEN_ENTITY, var2, 45302);
      pc(45305, 1, 13);
      int var3 = A();
      wMem(BEST_ANGLE, var3, 45305);
      pc(45308, 2, 19);
      A(mem(IY() + ENTITY_FROZEN, 45308));
      pc(45311, 1, 4);
      int var4 = A();
      int var5 = A();
      A(alu("and", var5, var4));
   }

   // $B102: POSITION_B = pelota; mira el bit 7 de ENTITY_ORDER (orden pendiente: el jugador solto el disparo sin tener la pelota).
   // @abstraccion Control.Seleccion
   public void testEntityOrderPending() {
      pc(45314, 2, 14);
      IX(37730);
      pc(45318, 1, 17);
      push(45321);
      int var1 = SP();
      copyEntityIXPosition();
      if(!returned(var1)) {
         pc(45321, 2, 19);
         A(mem(IY() + 0, 45321));
         pc(45324, 1, 4);
         int var2 = A();
         int var3 = A();
         A(alu("and", var3, var2));
      }
   }

   // $B110: sin orden pendiente: sigue en la prueba del humano que quedo fuera de camara ($B29E).
   // @abstraccion Control.Seleccion
   public void checkHumanLeftCamera() {
      pc(45328, 1, 10);
      pc(45726, 2, 19);
      A(mem(IY() + ENTITY_CONTROL, 45726));
      pc(45729, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
   }

   // $B115: guarda ENTITY_ORDER (0 = atendida) y pasa a la entidad anterior; al terminar las 7 sigue en testBallOwnerForControl.
   // @abstraccion Control.Seleccion
   public void storeOrderAndNextEntity() {
      pc(45333, 2, 19);
      int var1 = IY() + 0;
      int var2 = A();
      wMem(var1, var2, 45333);
      pc(45336, 2, 10);
      IY(dec16(IY()));
      pc(45338, 1, 10);
      HL(SCRATCH_ENTITY);
      pc(45341, 1, 11);
      int var3 = mem(HL(), 45341);
      int var4 = alu("dec", var3);
      wMem(HL(), var4, 45341);
   }

   // $B121: despues del recorrido: si la pelota tiene poseedor, el mando de su equipo pasa a el.
   // Regla: el humano (o el jugador activo de la computadora) siempre maneja al que lleva la pelota. 74 traspasos en r4 ($B149).
   // @abstraccion Control.Seleccion
   public void testBallOwnerForControl() {
      pc(45345, 1, 13);
      A(mem(BALL_OWNER, 45345));
      pc(45348, 1, 4);
      E(A());
      pc(45349, 2, 8);
      int var1 = E();
      E(alu("rl", var1));
   }

   // $B129: el poseedor es candidato (testSwitchCandidate) si no tiene ya el mando.
   // @abstraccion Control.Seleccion
   public void testOwnerCanTakeControl() {
      pc(45353, 1, 17);
      push(45356);
      int var1 = SP();
      entityIndexToIX();
      if(!returned(var1)) {
         pc(45356, 2, 15);
         push(IX());
         pc(45358, 2, 14);
         IY(pop());
         pc(45360, 1, 17);
         push(45363);
         int var2 = SP();
         testSwitchCandidate();
         if(!returned(var2)) {
            ;
         }
      }
   }

   // $B135: KICK_POWER = 0 y recorre las 7 entidades buscando la del equipo del poseedor que tiene el mando.
   // @abstraccion Control.Seleccion
   public void beginControlHolderScan() {
      pc(45365, 1, 7);
      A(0);
      pc(45367, 1, 13);
      int var1 = A();
      wMem(KICK_POWER, var1, 45367);
      pc(45370, 2, 14);
      IY(37729);
      pc(45374, 1, 7);
      B(7);
   }

   // $B140: la entidad IY es del equipo del poseedor (IX).
   // @abstraccion Control.Seleccion
   public void testSameTeamAsOwner() {
      pc(45376, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 45376));
      pc(45379, 2, 19);
      int var1 = mem(IX() + ENTITY_IDENTITY, 45379);
      int var2 = A();
      A(alu("xor", var2, var1));
   }

   // $B149: tiene alguno de los bits 7 y 6 de ENTITY_CONTROL: se lo pasa al poseedor (transferHumanControl).
   // @abstraccion Control.Seleccion
   public void testHoldsControl() {
      pc(45385, 2, 19);
      A(mem(IY() + ENTITY_CONTROL, 45385));
      pc(45388, 1, 7);
      int var1 = A();
      A(alu("and", var1, 192));
   }

   // $B158: orden pendiente: si el jugador ya tiene la pelota la orden se descarta (patear es de la fisica).
   // @abstraccion Control.Seleccion
   public void testOrderEntityOwnsBall() {
      pc(45400, 1, 13);
      A(mem(BALL_OWNER, 45400));
      pc(45403, 1, 4);
      B(A());
      pc(45404, 1, 13);
      A(mem(SCRATCH_ENTITY, 45404));
      pc(45407, 1, 4);
      int var1 = B();
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $B162: los 4 bits bajos de la orden son la direccion del joystick al soltar el disparo.
   // @abstraccion Control.Seleccion
   public void testOrderHasDirection() {
      pc(45410, 2, 19);
      A(mem(IY() + 0, 45410));
      pc(45413, 1, 7);
      int var1 = A();
      A(alu("and", var1, 15));
   }

   // $B169: orden sin direccion: suma 0x10 por pasada; a las 8 pasadas se desborda y la orden desaparece.
   // @abstraccion Control.Seleccion
   public void ageDirectionlessOrder() {
      pc(45417, 2, 19);
      A(mem(IY() + 0, 45417));
      pc(45420, 1, 7);
      int var1 = A();
      A(alu("add", var1, 16));
      pc(45422, 1, 12);
   }

   // $B170: direccion de la orden por JOYSTICK_TO_DIRECTION a WORK_DIRECTION; una combinacion invalida la descarta.
   // @abstraccion Control.Seleccion
   public void orderDirectionFromJoystick() {
      pc(45424, 1, 4);
      E(A());
      pc(45425, 1, 10);
      HL(JOYSTICK_TO_DIRECTION);
      pc(45428, 1, 7);
      D(0);
      pc(45430, 1, 11);
      int var1 = DE();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(45431, 1, 7);
      A(mem(HL(), 45431));
      pc(45432, 1, 13);
      int var3 = A();
      wMem(WORK_DIRECTION, var3, 45432);
      pc(45435, 1, 4);
      int var4 = A();
      int var5 = A();
      A(alu("and", var5, var4));
   }

   // $B17F: distancia del jugador a la pelota.
   // @abstraccion Control.Seleccion
   public void measureOrderDistanceToBall() {
      pc(45439, 1, 17);
      push(45442);
      int var1 = SP();
      copyEntityIYPosition();
      if(!returned(var1)) {
         pc(45442, 1, 17);
         push(45445);
         int var2 = SP();
         positionDeltaAndQuadrant();
         if(!returned(var2)) {
            pc(45445, 1, 17);
            push(45448);
            int var3 = SP();
            approximateDistance();
            if(!returned(var3)) {
               pc(45448, 1, 13);
               A(mem(37474, 45448));
               pc(45451, 1, 4);
               int var4 = A();
               int var5 = A();
               A(alu("and", var5, var4));
            }
         }
      }
   }

   // $B18E: a menos de 40 de la pelota la orden es una jugada sobre la pelota; mas lejos es un cambio de jugador.
   // @abstraccion Control.Seleccion
   public void testBallWithinChallengeRange() {
      pc(45454, 1, 13);
      A(mem(DISTANCE, 45454));
      pc(45457, 1, 7);
      int var1 = A();
      alu("cp", var1, 40);
   }

   // $B195: solo si ENTITY_ACTION = 0.
   // @abstraccion Control.Seleccion
   public void testIdleForChallenge() {
      pc(45461, 2, 19);
      A(mem(IY() + ENTITY_ACTION, 45461));
      pc(45464, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B19B: elige la jugada por la altura de la pelota (classifyBallHeight): baja = barrida, media = accion 12, alta = salto.
   // @abstraccion Control.Seleccion
   public void chooseChallengeByBallHeight() {
      pc(45467, 1, 17);
      push(45470);
      int var1 = SP();
      classifyBallHeight();
      if(!returned(var1)) {
         ;
      }
   }

   // $B1A1: el salto solo con la pelota suelta.
   // @abstraccion Control.Seleccion
   public void testBallLooseForJump() {
      pc(45473, 1, 4);
      E(A());
      pc(45474, 1, 13);
      A(mem(BALL_OWNER, 45474));
      pc(45477, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(45478, 1, 4);
      A(E());
   }

   // $B1AC: pelota alta: ENTITY_ACTION = 8 (salto a cabecear) por 16 ciclos, ENTITY_JUMP_PHASE = 13.
   // Evidencia: 2 corridas en r4.
   // @abstraccion Control.Seleccion
   public void startJump() {
      pc(45484, 1, 7);
      A(13);
      pc(45486, 2, 19);
      int var1 = IY() + ENTITY_JUMP_PHASE;
      int var2 = A();
      wMem(var1, var2, 45486);
      pc(45489, 1, 7);
      A(16);
      pc(45491, 1, 7);
      E(8);
      pc(45493, 1, 12);
   }

   // $B1B7: pelota baja: barrida (accion 11) solo con velocidad 32 o mas.
   // @abstraccion Control.Seleccion
   public void testSpeedForSlideTackle() {
      pc(45495, 2, 19);
      A(mem(IY() + ENTITY_SPEED, 45495));
      pc(45498, 1, 7);
      int var1 = A();
      alu("cp", var1, 32);
   }

   // $B1C4: el ultimo que toco la pelota no puede barrerse sobre ella.
   // @abstraccion Control.Seleccion
   public void testNotLastToucher() {
      pc(45508, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 45508));
      pc(45511, 2, 19);
      int var1 = mem(IY() + ENTITY_IDENTITY, 45511);
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $B1CE: ENTITY_ACTION = E (11 barrida, 12 pelota a media altura) por 11 ciclos.
   // Evidencia: 14 corridas en r4.
   // INCIERTO: que muestra la accion 12 (volea o cabezazo en palomita).
   // @abstraccion Control.Seleccion
   public void startTimedChallenge() {
      pc(45518, 2, 19);
      int var1 = IY() + ENTITY_ACTION_TIMER;
      int var2 = A();
      wMem(var1, var2, 45518);
      pc(45521, 2, 19);
      int var3 = IY() + ENTITY_ACTION;
      int var4 = E();
      wMem(var3, var4, 45521);
   }

   // $B1D7: lejos de la pelota: el cambio de jugador solo vale para la entidad que tiene el mando.
   // @abstraccion Control.Seleccion
   public void testOrderEntityHasControl() {
      pc(45527, 2, 19);
      A(mem(IY() + ENTITY_CONTROL, 45527));
      pc(45530, 1, 7);
      int var1 = A();
      A(alu("and", var1, 192));
   }

   // $B1DE: con OPTION_AUTO_RESELECT distinto de 0 no hay cambio manual.
   // @abstraccion Control.Seleccion
   public void testManualSwitchEnabled() {
      pc(45534, 1, 13);
      A(mem(OPTION_AUTO_RESELECT, 45534));
      pc(45537, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B1E6: recorre las otras entidades buscando a quien pasarle el mando en la direccion pedida.
   // @abstraccion Control.Seleccion
   public void scanSwitchCandidates() {
      pc(45542, 1, 13);
      A(mem(SCRATCH_ENTITY, 45542));
      pc(45545, 1, 4);
      int var1 = A();
      A(alu("inc", var1));
      pc(45546, 1, 4);
      int var2 = B();
      int var3 = A();
      alu("cp", var3, var2);
   }

   // $B1ED: la entidad B-1 es candidata (testSwitchCandidate).
   // @abstraccion Control.Seleccion
   public void testSwitchCandidateEntity() {
      pc(45549, 1, 4);
      A(B());
      pc(45550, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
      pc(45551, 1, 17);
      push(45554);
      int var2 = SP();
      entityIndexToIX();
      if(!returned(var2)) {
         pc(45554, 1, 17);
         push(45557);
         int var3 = SP();
         testSwitchCandidate();
         if(!returned(var3)) {
            ;
         }
      }
   }

   // $B1FC: y esta dentro de la camara.
   // @abstraccion Control.Seleccion
   public void testCandidateOnCamera() {
      pc(45564, 2, 20);
      int var1 = IY();
      wMem16(SCRATCH_VALUE, var1, 45564);
      pc(45568, 2, 15);
      push(IX());
      pc(45570, 2, 14);
      IY(pop());
      pc(45572, 1, 17);
      push(45575);
      int var2 = SP();
      testEntityOutsideCamera();
      if(!returned(var2)) {
         pc(45575, 2, 20);
         IY(mem16(SCRATCH_VALUE, 45575));
      }
   }

   // $B20D: angulo entre la direccion pedida (WORK_DIRECTION) y la direccion hacia el candidato: menos de 45 grados, o exactamente 45.
   // @abstraccion Control.Seleccion
   public void measureCandidateAngle() {
      pc(45581, 1, 17);
      push(45584);
      int var1 = SP();
      copyEntityIXPosition();
      if(!returned(var1)) {
         pc(45584, 1, 17);
         push(45587);
         int var2 = SP();
         copyEntityIYPosition();
         if(!returned(var2)) {
            pc(45587, 1, 17);
            push(45590);
            int var3 = SP();
            directionToTarget();
            if(!returned(var3)) {
               pc(45590, 1, 13);
               A(mem(WORK_DIRECTION, 45590));
               pc(45593, 1, 4);
               E(A());
               pc(45594, 1, 13);
               A(mem(DIRECTION_TO_TARGET, 45594));
               pc(45597, 1, 4);
               int var4 = E();
               int var5 = A();
               A(alu("sub", var5, var4));
            }
         }
      }
   }

   // $B22C: se queda con la clase de angulo mas chica (BEST_ANGLE).
   // @abstraccion Control.Seleccion
   public void compareCandidateAngle() {
      pc(45612, 1, 4);
      E(A());
      pc(45613, 1, 13);
      A(mem(BEST_ANGLE, 45613));
      pc(45616, 1, 4);
      int var1 = E();
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $B235: angulo mejor: lo guarda y reinicia la distancia minima.
   // @abstraccion Control.Seleccion
   public void storeBestAngle() {
      pc(45621, 1, 13);
      int var1 = A();
      wMem(BEST_ANGLE, var1, 45621);
      pc(45624, 1, 7);
      A(255);
      pc(45626, 1, 13);
      int var2 = A();
      wMem(37484, var2, 45626);
   }

   // $B23D: a igual angulo gana el mas cercano (approximateDistance).
   // @abstraccion Control.Seleccion
   public void testCandidateNearer() {
      pc(45629, 1, 17);
      push(45632);
      int var1 = SP();
      approximateDistance();
      if(!returned(var1)) {
         ;
      }
   }

   // $B242: CHOSEN_ENTITY = candidato.
   // Evidencia: 8 corridas en r4.
   // @abstraccion Control.Seleccion
   public void storeSwitchCandidate() {
      pc(45634, 1, 4);
      A(B());
      pc(45635, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
      pc(45636, 1, 13);
      int var2 = A();
      wMem(CHOSEN_ENTITY, var2, 45636);
      pc(45639, 1, 10);
   }

   // $B24A: la entidad IX puede recibir el mando o un rol: ENTITY_STATE menor que 5 (o marcando), sin mando, no es el que acaba de patear (KICKER_LOCKOUT), tiene numero (no es el arquero) y es del equipo de IY. Carry = no sirve.
   // @abstraccion Control.Seleccion
   public void testSwitchCandidate() {
      label29: {
         pc(45642, 2, 19);
         A(mem(IX() + ENTITY_STATE, 45642));
         pc(45645, 1, 4);
         int var1 = A();
         int var2 = A();
         A(alu("and", var2, var1));
         pc(45646, 1, 10);
         if(!flag(128, false)) {
            pc(45649, 1, 7);
            int var13 = A();
            alu("cp", var13, 5);
            pc(45651, 1, 7);
            if(flag(1, true)) {
               tstates(5);
               break label29;
            }
         }

         pc(45653, 2, 19);
         A(mem(IX() + ENTITY_CONTROL, 45653));
         pc(45656, 1, 7);
         int var3 = A();
         A(alu("and", var3, 192));
         pc(45658, 1, 7);
         if(flag(64, true)) {
            tstates(5);
         } else {
            label24: {
               pc(45660, 1, 13);
               A(mem(LAST_TOUCH_IDENTITY, 45660));
               pc(45663, 2, 19);
               int var4 = mem(IX() + ENTITY_IDENTITY, 45663);
               int var5 = A();
               alu("cp", var5, var4);
               pc(45666, 1, 7);
               if(flag(64, true)) {
                  tstates(5);
               } else {
                  pc(45668, 1, 13);
                  A(mem(KICKER_LOCKOUT, 45668));
                  pc(45671, 1, 4);
                  int var6 = A();
                  A(alu("rlca", var6));
                  pc(45672, 1, 7);
                  if(flag(1, false)) {
                     tstates(5);
                     break label24;
                  }
               }

               pc(45674, 2, 19);
               A(mem(IX() + ENTITY_IDENTITY, 45674));
               pc(45677, 1, 4);
               E(A());
               pc(45678, 1, 7);
               int var7 = A();
               A(alu("and", var7, 127));
               pc(45680, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  pc(45682, 1, 4);
                  A(E());
                  pc(45683, 2, 19);
                  int var8 = mem(IY() + ENTITY_IDENTITY, 45683);
                  int var9 = A();
                  A(alu("xor", var9, var8));
                  pc(45686, 1, 10);
                  if(!flag(128, false)) {
                     pc(45689, 1, 4);
                     int var11 = A();
                     int var12 = A();
                     A(alu("and", var12, var11));
                     pc(45690, 1, 10);
                     return;
                  }
               }
            }
         }
      }

      pc(45691, 1, 4);
      int var10 = A();
      alu("scf", var10);
      pc(45692, 1, 10);
   }

   // $B27D: si el recorrido eligio a alguien le pasa el mando.
   // @abstraccion Control.Seleccion
   public void testSwitchCandidateChosen() {
      pc(45693, 1, 13);
      A(mem(CHOSEN_ENTITY, 45693));
      pc(45696, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B284: IX = el elegido; sigue en transferHumanControl.
   // @abstraccion Control.Seleccion
   public void loadSwitchCandidate() {
      pc(45700, 1, 17);
      push(45703);
      int var1 = SP();
      entityIndexToIX();
      if(!returned(var1)) {
         ;
      }
   }

   // $B287: pasa el control humano de la entidad IY a la entidad IX: copia ENTITY_CONTROL, lo borra en la vieja y pone en 0 los dos joysticks y la orden de la nueva.
   // Evidencia: las cinco escrituras del cuerpo; 109 corridas.
   // @abstraccion Control
   // @abstraccion Jugador
   public void transferHumanControl() {
      pc(45703, 2, 19);
      A(mem(IY() + ENTITY_CONTROL, 45703));
      pc(45706, 2, 19);
      int var1 = IX() + ENTITY_CONTROL;
      int var2 = A();
      wMem(var1, var2, 45706);
      pc(45709, 1, 7);
      A(0);
      pc(45711, 2, 19);
      int var3 = IY() + ENTITY_CONTROL;
      int var4 = A();
      wMem(var3, var4, 45711);
      pc(45714, 2, 19);
      int var5 = IY() + ENTITY_JOYSTICK;
      int var6 = A();
      wMem(var5, var6, 45714);
      pc(45717, 2, 19);
      int var7 = IX() + ENTITY_JOYSTICK;
      int var8 = A();
      wMem(var7, var8, 45717);
      pc(45720, 2, 19);
      int var9 = IX() + ENTITY_ORDER;
      int var10 = A();
      wMem(var9, var10, 45720);
   }

   // $B2A4: la entidad con mando humano salio de la camara: hay que darle otra.
   // Evidencia: 191 corridas en r4, 96 candidatos.
   // @abstraccion Control.Seleccion
   public void testControlledEntityOffCamera() {
      pc(45732, 1, 17);
      push(45735);
      int var1 = SP();
      testEntityOutsideCamera();
      if(!returned(var1)) {
         ;
      }
   }

   // $B2A9: recorre las 7 entidades buscando un candidato en camara.
   // @abstraccion Control.Seleccion
   public void beginOnCameraSwitchScan() {
      pc(45737, 2, 14);
      IX(37729);
      pc(45741, 1, 7);
      B(7);
   }

   // $B2AF: saltea a la propia entidad.
   // @abstraccion Control.Seleccion
   public void testNotSameEntity() {
      pc(45743, 1, 13);
      A(mem(SCRATCH_ENTITY, 45743));
      pc(45746, 1, 4);
      int var1 = A();
      A(alu("inc", var1));
      pc(45747, 1, 4);
      int var2 = B();
      int var3 = A();
      alu("cp", var3, var2);
   }

   // $B2B6: candidata por testSwitchCandidate.
   // @abstraccion Control.Seleccion
   public void testOnCameraSwitchCandidate() {
      pc(45750, 1, 17);
      push(45753);
      int var1 = SP();
      testSwitchCandidate();
      if(!returned(var1)) {
         ;
      }
   }

   // $B2BB: dentro de la camara.
   // @abstraccion Control.Seleccion
   public void testOnCameraCandidateVisible() {
      pc(45755, 2, 20);
      int var1 = IY();
      wMem16(SCRATCH_VALUE, var1, 45755);
      pc(45759, 2, 15);
      push(IX());
      pc(45761, 2, 14);
      IY(pop());
      pc(45763, 1, 17);
      push(45766);
      int var2 = SP();
      testEntityOutsideCamera();
      if(!returned(var2)) {
         pc(45766, 2, 20);
         IY(mem16(SCRATCH_VALUE, 45766));
      }
   }

   // $B2CC: la mas cercana a la pelota.
   // @abstraccion Control.Seleccion
   public void testOnCameraCandidateNearer() {
      pc(45772, 1, 17);
      push(45775);
      int var1 = SP();
      positionDeltaAndQuadrant();
      if(!returned(var1)) {
         pc(45775, 1, 17);
         push(45778);
         int var2 = SP();
         approximateDistance();
         if(!returned(var2)) {
            ;
         }
      }
   }

   // $B2D4: CHOSEN_ENTITY = candidata.
   // @abstraccion Control.Seleccion
   public void storeOnCameraCandidate() {
      pc(45780, 1, 4);
      A(B());
      pc(45781, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
      pc(45782, 1, 13);
      int var2 = A();
      wMem(CHOSEN_ENTITY, var2, 45782);
   }

   // $B2E0: POSITION_A = posicion de la entidad IY (X de 16 bits, Y). Relee TICKS y repite si la ISR corrio en el medio (lectura sin bloqueo).
   // Evidencia: 99184 corridas.
   // @abstraccion Geometria
   public void copyEntityIYPosition() {
      pc(45792, 1, 11);
      push(HL());
      pc(45793, 1, 11);
      push(DE());
      pc(45794, 1, 10);
      HL(TICKS);

      while(true) {
         pc(45797, 1, 7);
         A(mem(HL(), 45797));
         pc(45798, 1, 11);
         push(AF());
         pc(45799, 2, 19);
         E(mem(IY() + ENTITY_X_LOW, 45799));
         pc(45802, 2, 19);
         D(mem(IY() + ENTITY_X_HIGH, 45802));
         pc(45805, 2, 20);
         int var1 = DE();
         wMem16(POSITION_A, var1, 45805);
         pc(45809, 2, 19);
         A(mem(IY() + ENTITY_Y, 45809));
         pc(45812, 1, 13);
         int var2 = A();
         wMem(POSITION_A + 2, var2, 45812);
         pc(45815, 1, 10);
         AF(pop());
         pc(45816, 1, 7);
         int var3 = mem(HL(), 45816);
         int var4 = A();
         alu("cp", var4, var3);
         pc(45817, 1, 7);
         if(!flag(64, true)) {
            pc(45819, 1, 10);
            DE(pop());
            pc(45820, 1, 10);
            HL(pop());
            pc(45821, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $B2FE: POSITION_B = posicion de la entidad IX, con la misma relectura de TICKS.
   // Evidencia: 78288 corridas.
   // @abstraccion Geometria
   public void copyEntityIXPosition() {
      pc(45822, 1, 11);
      push(HL());
      pc(45823, 1, 11);
      push(DE());
      pc(45824, 1, 10);
      HL(TICKS);

      while(true) {
         pc(45827, 1, 7);
         A(mem(HL(), 45827));
         pc(45828, 1, 11);
         push(AF());
         pc(45829, 2, 19);
         E(mem(IX() + ENTITY_X_LOW, 45829));
         pc(45832, 2, 19);
         D(mem(IX() + ENTITY_X_HIGH, 45832));
         pc(45835, 2, 20);
         int var1 = DE();
         wMem16(POSITION_B, var1, 45835);
         pc(45839, 2, 19);
         A(mem(IX() + ENTITY_Y, 45839));
         pc(45842, 1, 13);
         int var2 = A();
         wMem(POSITION_B + 2, var2, 45842);
         pc(45845, 1, 10);
         AF(pop());
         pc(45846, 1, 7);
         int var3 = mem(HL(), 45846);
         int var4 = A();
         alu("cp", var4, var3);
         pc(45847, 1, 7);
         if(!flag(64, true)) {
            pc(45849, 1, 10);
            DE(pop());
            pc(45850, 1, 10);
            HL(pop());
            pc(45851, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $B31C: de POSITION_A a POSITION_B: DELTA_Y y DELTA_X en valor absoluto y el cuadrante en DIRECTION_TO_TARGET (0 arriba-derecha, 1 abajo-derecha, 2 abajo-izquierda, 3 arriba-izquierda).
   // @abstraccion Geometria
   public void positionDeltaAndQuadrant() {
      pc(45852, 1, 7);
      A(1);
      pc(45854, 1, 13);
      int var1 = A();
      wMem(DIRECTION_TO_TARGET, var1, 45854);
      pc(45857, 1, 11);
      push(HL());
      pc(45858, 1, 11);
      push(DE());
      pc(45859, 1, 13);
      A(mem(POSITION_B + 2, 45859));
      pc(45862, 1, 10);
      HL(POSITION_A + 2);
      pc(45865, 1, 7);
      int var2 = mem(HL(), 45865);
      int var3 = A();
      A(alu("sub", var3, var2));
      pc(45866, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         pc(45868, 1, 4);
         int var4 = A();
         A(alu("cpl", var4));
         pc(45869, 1, 4);
         int var5 = A();
         A(alu("inc", var5));
         pc(45870, 1, 10);
         HL(DIRECTION_TO_TARGET);
         pc(45873, 1, 11);
         int var6 = mem(HL(), 45873);
         int var7 = alu("dec", var6);
         wMem(HL(), var7, 45873);
      }

      pc(45874, 1, 13);
      int var8 = A();
      wMem(DELTA_Y, var8, 45874);
      pc(45877, 1, 16);
      HL(mem16(POSITION_B, 45877));
      pc(45880, 2, 20);
      DE(mem16(POSITION_A, 45880));
      pc(45884, 1, 4);
      int var9 = A();
      int var10 = A();
      A(alu("and", var10, var9));
      pc(45885, 1, 11);
      push(HL());
      pc(45886, 2, 15);
      int var11 = DE();
      int var12 = HL();
      HL(alu("sbc16", var12, var11));
      pc(45888, 1, 7);
      if(flag(1, true)) {
         tstates(5);
         pc(45908, 1, 16);
         int var20 = HL();
         wMem16(DELTA_X, var20, 45908);
         pc(45911, 1, 10);
         HL(pop());
      } else {
         pc(45890, 1, 10);
         HL(pop());
         pc(45891, 1, 4);
         exHLDE();
         pc(45892, 1, 4);
         int var13 = A();
         int var14 = A();
         A(alu("and", var14, var13));
         pc(45893, 2, 15);
         int var15 = DE();
         int var16 = HL();
         HL(alu("sbc16", var16, var15));
         pc(45895, 1, 16);
         int var17 = HL();
         wMem16(DELTA_X, var17, 45895);
         pc(45898, 1, 13);
         A(mem(DIRECTION_TO_TARGET, 45898));
         pc(45901, 1, 7);
         int var18 = A();
         A(alu("xor", var18, 3));
         pc(45903, 1, 13);
         int var19 = A();
         wMem(DIRECTION_TO_TARGET, var19, 45903);
         pc(45906, 1, 12);
      }

      pc(45912, 1, 10);
      DE(pop());
      pc(45913, 1, 10);
      HL(pop());
      pc(45914, 1, 10);
   }

   // $B35B: DIRECTION_TO_TARGET = una de las 8 direcciones (0x00 a 0x70) de POSITION_A a POSITION_B: refina el cuadrante comparando 3 * dx con dy y 3 * dy con dx (o 4 veces, segun el bit 4 de $9275), tabla $B3B8.
   // Es la base de todo movimiento de la computadora: la direccion pasa despues por directionToJoystickBits.
   // @abstraccion Geometria
   // @abstraccion IA
   public void directionToTarget() {
      pc(45915, 1, 17);
      push(45918);
      int var1 = SP();
      positionDeltaAndQuadrant();
      if(!returned(var1)) {
         label36: {
            label35: {
               label34: {
                  pc(45918, 1, 11);
                  push(HL());
                  pc(45919, 1, 11);
                  push(DE());
                  pc(45920, 1, 16);
                  HL(mem16(DELTA_X, 45920));
                  pc(45923, 2, 20);
                  DE(mem16(DELTA_Y, 45923));
                  pc(45927, 1, 13);
                  A(mem(WORK_DIRECTION, 45927));
                  pc(45930, 1, 7);
                  int var2 = A();
                  A(alu("and", var2, 16));
                  pc(45932, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     pc(45952, 2, 20);
                     DE(mem16(DELTA_X, 45952));
                     pc(45956, 1, 11);
                     int var20 = HL();
                     int var21 = HL();
                     HL(alu("add16", var21, var20));
                     pc(45957, 1, 11);
                     int var22 = DE();
                     int var23 = HL();
                     HL(alu("add16", var23, var22));
                     pc(45958, 2, 20);
                     DE(mem16(DELTA_Y, 45958));
                     pc(45962, 2, 15);
                     int var24 = DE();
                     int var25 = HL();
                     HL(alu("sbc16", var25, var24));
                     pc(45964, 1, 7);
                     if(flag(1, false)) {
                        tstates(5);
                        break label35;
                     }

                     pc(45966, 1, 16);
                     HL(mem16(DELTA_Y, 45966));
                     pc(45969, 1, 4);
                     exHLDE();
                     pc(45970, 1, 11);
                     int var26 = HL();
                     int var27 = HL();
                     HL(alu("add16", var27, var26));
                     pc(45971, 1, 11);
                     int var28 = DE();
                     int var29 = HL();
                     HL(alu("add16", var29, var28));
                     pc(45972, 2, 20);
                     DE(mem16(DELTA_X, 45972));
                     pc(45976, 2, 15);
                     int var30 = DE();
                     int var31 = HL();
                     HL(alu("sbc16", var31, var30));
                     pc(45978, 1, 7);
                     if(flag(1, true)) {
                        tstates(5);
                        break label34;
                     }
                  } else {
                     pc(45934, 1, 11);
                     int var3 = HL();
                     int var4 = HL();
                     HL(alu("add16", var4, var3));
                     pc(45935, 1, 11);
                     int var5 = HL();
                     int var6 = HL();
                     HL(alu("add16", var6, var5));
                     pc(45936, 2, 15);
                     int var7 = DE();
                     int var8 = HL();
                     HL(alu("sbc16", var8, var7));
                     pc(45938, 1, 7);
                     if(flag(1, false)) {
                        tstates(5);
                        break label35;
                     }

                     pc(45940, 1, 16);
                     HL(mem16(DELTA_X, 45940));
                     pc(45943, 1, 4);
                     exHLDE();
                     pc(45944, 1, 11);
                     int var9 = HL();
                     int var10 = HL();
                     HL(alu("add16", var10, var9));
                     pc(45945, 1, 11);
                     int var11 = HL();
                     int var12 = HL();
                     HL(alu("add16", var12, var11));
                     pc(45946, 2, 15);
                     int var13 = DE();
                     int var14 = HL();
                     HL(alu("sbc16", var14, var13));
                     pc(45948, 1, 7);
                     if(!flag(1, false)) {
                        pc(45950, 1, 12);
                        break label34;
                     }

                     tstates(5);
                  }

                  pc(45980, 1, 7);
                  E(4);
                  pc(45982, 1, 12);
                  break label36;
               }

               pc(45988, 1, 7);
               E(0);
               break label36;
            }

            pc(45984, 1, 7);
            E(8);
            pc(45986, 1, 12);
         }

         pc(45990, 1, 7);
         D(0);
         pc(45992, 1, 13);
         A(mem(DIRECTION_TO_TARGET, 45992));
         pc(45995, 1, 4);
         int var15 = E();
         int var16 = A();
         A(alu("add", var16, var15));
         pc(45996, 1, 4);
         E(A());
         pc(45997, 1, 10);
         HL(46008);
         pc(46000, 1, 11);
         int var17 = DE();
         int var18 = HL();
         HL(alu("add16", var18, var17));
         pc(46001, 1, 7);
         A(mem(HL(), 46001));
         pc(46002, 1, 13);
         int var19 = A();
         wMem(DIRECTION_TO_TARGET, var19, 46002);
         pc(46005, 1, 10);
         DE(pop());
         pc(46006, 1, 10);
         HL(pop());
         pc(46007, 1, 10);
      }
   }

   // $B3C7: tarea 6: IY = entidad en turno (ROUND_ROBIN_ENTITY); con ENTITY_Y menor que 22 ya salio por arriba.
   // @abstraccion IA.Turno
   public void testTurnEntityLeftPitch() {
      pc(46023, 1, 17);
      push(46026);
      int var1 = SP();
      entityIndexToIY();
      if(!returned(var1)) {
         pc(46026, 2, 19);
         A(mem(IY() + ENTITY_Y, 46026));
         pc(46029, 1, 7);
         int var2 = A();
         alu("cp", var2, 22);
      }
   }

   // $B3D1: fuera de la cancha: velocidad y joystick en 0. En el fin del tiempo (MATCH_STATE 1) la entidad se recicla para sacar a otro jugador.
   // @abstraccion Partido
   public void stopEntityOffPitch() {
      pc(46033, 1, 7);
      A(0);
      pc(46035, 2, 19);
      int var1 = IY() + ENTITY_SPEED;
      int var2 = A();
      wMem(var1, var2, 46035);
      pc(46038, 2, 19);
      int var3 = IY() + ENTITY_JOYSTICK;
      int var4 = A();
      wMem(var3, var4, 46038);
      pc(46041, 1, 13);
      A(mem(MATCH_STATE, 46041));
      pc(46044, 1, 4);
      int var5 = A();
      A(alu("dec", var5));
   }

   // $B3DF: fin del tiempo: anota al jugador como salido en PLAYERS_ENTERED y busca otro que siga adentro.
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Partido
   public void markPlayerLeftPitch() {
      pc(46047, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 46047));
      pc(46050, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(46051, 1, 4);
      C(A());
      pc(46052, 1, 7);
      B(0);
      pc(46054, 1, 10);
      HL(PLAYERS_ENTERED);
      pc(46057, 1, 11);
      int var2 = BC();
      int var3 = HL();
      HL(alu("add16", var3, var2));
      pc(46058, 1, 7);
      int var4 = B();
      wMem(HL(), var4, 46058);
      pc(46059, 1, 7);
      C(22);
      pc(46061, 1, 10);
      DE(37571);
   }

   // $B3F4: el jugador que falta salir ya esta en una de las 7 entidades.
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Partido
   public void testLeavingPlayerOnScreen() {
      pc(46068, 1, 4);
      A(C());
      pc(46069, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
      pc(46070, 1, 4);
      int var2 = A();
      A(alu("rrca", var2));
      pc(46071, 1, 10);
      HL(37662);
      pc(46074, 1, 7);
      B(7);
   }

   // $B402: le da a la entidad la identidad del jugador que falta salir, en el borde de la camara de su lado.
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Partido
   public void assignLeavingPlayer() {
      pc(46082, 2, 19);
      int var1 = IY() + ENTITY_IDENTITY;
      int var2 = A();
      wMem(var1, var2, 46082);
      pc(46085, 1, 16);
      HL(mem16(CAMERA_X, 46085));
      pc(46088, 1, 10);
      DE(112);
      pc(46091, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 46091));
      pc(46094, 1, 4);
      int var3 = A();
      int var4 = A();
      A(alu("and", var4, var3));
   }

   // $B413: posicion X del borde y Y de formacion (FORMATION_Y).
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Partido
   public void placeLeavingPlayer() {
      pc(46099, 2, 19);
      int var1 = IY() + ENTITY_X_LOW;
      int var2 = L();
      wMem(var1, var2, 46099);
      pc(46102, 2, 19);
      int var3 = IY() + ENTITY_X_HIGH;
      int var4 = H();
      wMem(var3, var4, 46102);
      pc(46105, 1, 7);
      int var5 = A();
      A(alu("and", var5, 127));
      pc(46107, 1, 4);
      E(A());
      pc(46108, 1, 10);
      HL(FORMATION_Y);
      pc(46111, 1, 11);
      int var6 = DE();
      int var7 = HL();
      HL(alu("add16", var7, var6));
      pc(46112, 1, 7);
      A(mem(HL(), 46112));
      pc(46113, 2, 19);
      int var8 = IY() + ENTITY_Y;
      int var9 = A();
      wMem(var8, var9, 46113);
      pc(46116, 1, 12);
   }

   // $B42A: fin del turno: ROUND_ROBIN_ENTITY baja en 1. Todas las rutinas de estado terminan aca.
   // @abstraccion IA.Turno
   public void advanceRoundRobin() {
      pc(46122, 1, 10);
      HL(ROUND_ROBIN_ENTITY);
      pc(46125, 1, 11);
      int var1 = mem(HL(), 46125);
      int var2 = alu("dec", var1);
      wMem(HL(), var2, 46125);
   }

   // $B431: despues de la entidad 0 vuelve a la 6 y cuenta una vuelta en ROUND_ROBIN_LAPS (el reloj de las decisiones).
   // @abstraccion IA.Turno
   public void wrapRoundRobin() {
      pc(46129, 1, 10);
      wMem(HL(), 6, 46129);
      pc(46131, 1, 10);
      HL(ROUND_ROBIN_LAPS);
      pc(46134, 1, 11);
      int var1 = mem(HL(), 46134);
      int var2 = alu("inc", var1);
      wMem(HL(), var2, 46134);
   }

   // $B43E: con Y menor que 65 y MATCH_STATE 0 el jugador todavia esta entrando a la cancha: no se lo toca.
   // @abstraccion IA.Turno
   public void testEntityStillEntering() {
      pc(46142, 1, 13);
      A(mem(MATCH_STATE, 46142));
      pc(46145, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B444: con el disparo en el joystick sigue.
   // @abstraccion IA.Turno
   public void testTurnEntityFirePressed() {
      pc(46148, 2, 19);
      A(mem(IY() + ENTITY_JOYSTICK, 46148));
      pc(46151, 1, 7);
      int var1 = A();
      A(alu("and", var1, 16));
   }

   // $B44B: con ENTITY_FIRE_HELD (patada en carga) no se decide nada.
   // @abstraccion IA.Turno
   public void testTurnEntityFireHeld() {
      pc(46155, 2, 19);
      A(mem(IY() + ENTITY_FIRE_HELD, 46155));
      pc(46158, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B451: accion 0 o 13: puede recibir destino de formacion; cualquier otra accion va directo a la IA de juego.
   // @abstraccion IA.Turno
   public void testTurnEntityIdle() {
      pc(46161, 2, 19);
      A(mem(IY() + ENTITY_ACTION, 46161));
      pc(46164, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B45B: bit 7 de MATCH_STATE: en juego o en una reanudacion decide la IA ($C41C); si no, el destino sale de MATCH_STATE.
   // @abstraccion IA.Turno
   public void testPlayLive() {
      pc(46171, 1, 13);
      A(mem(MATCH_STATE, 46171));
      pc(46174, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B462: salta a la IA de juego ($C41C): arquero, arbitro, roles y rutina por ENTITY_STATE.
   // Evidencia: 14.054 corridas en r4.
   // @abstraccion IA.Turno
   public void runLiveTurn() {
      pc(46178, 1, 10);
      // arbitro de la pelota afuera y reparto de roles, antes del jugador en turno
      // IA de juego, una vez por turno: atajada del arquero (keeperTryToSave), y cada 8 ticks arbitro y reparto de roles (assignSupportRoles); despues la entidad en turno decide (loadTurnEntity)
      pc(50204, 1, 13);
      A(mem(BALL_TOUCH_COOLDOWN, 50204));
      pc(50207, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B470: MATCH_STATE 4: solo el goleador (LAST_KICKER_IDENTITY) festeja; el resto se queda donde esta.
   // @abstraccion Partido
   public void testTurnEntityIsScorer() {
      pc(46192, 1, 13);
      A(mem(LAST_KICKER_IDENTITY, 46192));
      pc(46195, 2, 19);
      int var1 = mem(IY() + ENTITY_IDENTITY, 46195);
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $B478: salta al festejo ($D178).
   // @abstraccion Partido
   public void gotoGoalCelebration() {
      pc(46200, 1, 10);
      // el goleador festeja (MATCH_STATE 4)
      // festejo del gol (MATCH_STATE 4): el goleador corre hacia el fondo, despues en diagonal a la tribuna, frena y salta; al terminar MATCH_STATE = 3
      pc(53624, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 53624));
      pc(53627, 1, 13);
      int var1 = A();
      wMem(SCRATCH_ENTITY, var1, 53627);
      pc(53630, 1, 13);
      int var2 = A();
      wMem(SOUND_TRIGGERS + 2, var2, 53630);
      pc(53633, 1, 13);
      A(mem(BALL_PLACED, 53633));
      pc(53636, 1, 4);
      int var3 = A();
      int var4 = A();
      A(alu("and", var4, var3));
   }

   // $B47B: MATCH_STATE 1: destino X = 306 (el medio de la cancha), arriba.
   // Evidencia: 166 corridas en r4, todas antes de llegar frente a la salida.
   // @abstraccion Partido
   public void targetTunnelAtHalfTime() {
      pc(46203, 1, 10);
      HL(306);
      pc(46206, 1, 16);
      int var1 = HL();
      wMem16(POSITION_B, var1, 46206);
      pc(46209, 1, 17);
      push(46212);
      int var2 = SP();
      copyEntityIYPosition();
      if(!returned(var2)) {
         pc(46212, 1, 16);
         HL(mem16(POSITION_A, 46212));
         pc(46215, 1, 10);
         DE(300);
         pc(46218, 1, 4);
         int var3 = A();
         int var4 = A();
         A(alu("and", var4, var3));
         pc(46219, 2, 15);
         int var5 = DE();
         int var6 = HL();
         HL(alu("sbc16", var6, var5));
      }
   }

   // $B48F: entre X 300 y 314 el destino pasa a Y = 20 (sale de la cancha); si no, Y = 65 (el borde de arriba).
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Partido
   public void testInFrontOfTunnel() {
      pc(46223, 1, 10);
      DE(15);
      pc(46226, 2, 15);
      int var1 = DE();
      int var2 = HL();
      HL(alu("sbc16", var2, var1));
   }

   // $B49C: guarda la Y del destino y conduce.
   // @abstraccion Partido
   public void storeTunnelTargetY() {
      pc(46236, 1, 13);
      int var1 = A();
      wMem(POSITION_B + 2, var1, 46236);
      pc(46239, 1, 10);
   }

   // $B4A2: destino = donde ya esta: el jugador frena y se queda (MATCH_STATE 3 y 4).
   // @abstraccion IA.Conduccion
   public void targetOwnPosition() {
      pc(46242, 2, 15);
      push(IY());
      pc(46244, 2, 14);
      IX(pop());
      pc(46246, 1, 17);
      push(46249);
      int var1 = SP();
      copyEntityIXPosition();
      if(!returned(var1)) {
         pc(46249, 1, 10);
      }
   }

   // $B4AC: destino = su posicion de formacion (MATCH_STATE 0 y 2: antes del saque del medio).
   // Evidencia: 6.116 corridas en r4.
   // @abstraccion IA.Conduccion
   public void targetFormationPosition() {
      pc(46252, 1, 17);
      push(46255);
      int var1 = SP();
      loadFormationPosition();
      if(!returned(var1)) {
         ;
      }
   }

   // $B641: deja en POSITION_B la posicion de formacion del jugador de la entidad IY: Y = FORMATION_Y[numero], X = FORMATION_X[numero] (16 bits; 22 bytes mas adelante para el equipo del bit 7).
   // Antes del saque (MATCH_STATE sin bit 7) dos jugadores van a puntos fijos cerca del centro (numeros 7 y 9 respecto de $92A6: los que sacan).
   // INCIERTO: cual es el arquero y el papel de $92A6.
   // Evidencia: 8697 corridas.
   // @abstraccion Plantel
   public void loadFormationPosition() {
      pc(46657, 1, 11);
      push(HL());
      pc(46658, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 46658));
      pc(46661, 1, 11);
      push(AF());
      pc(46662, 1, 7);
      int var1 = A();
      A(alu("and", var1, 127));
      pc(46664, 1, 4);
      E(A());
      pc(46665, 1, 7);
      D(0);
      pc(46667, 1, 10);
      HL(FORMATION_Y);
      pc(46670, 1, 11);
      int var2 = DE();
      int var3 = HL();
      HL(alu("add16", var3, var2));
      pc(46671, 1, 7);
      A(mem(HL(), 46671));
      pc(46672, 1, 13);
      int var4 = A();
      wMem(POSITION_B + 2, var4, 46672);
      pc(46675, 1, 10);
      AF(pop());
      pc(46676, 2, 8);
      int var5 = E();
      E(alu("sla", var5));
      pc(46678, 1, 10);
      HL(FORMATION_X);
      pc(46681, 1, 11);
      int var6 = DE();
      int var7 = HL();
      HL(alu("add16", var7, var6));
      pc(46682, 1, 4);
      int var8 = A();
      A(alu("rlca", var8));
      pc(46683, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         pc(46685, 1, 7);
         E(22);
         pc(46687, 1, 11);
         int var9 = DE();
         int var10 = HL();
         HL(alu("add16", var10, var9));
      }

      pc(46688, 1, 7);
      A(mem(HL(), 46688));
      pc(46689, 1, 13);
      int var11 = A();
      wMem(POSITION_B, var11, 46689);
      pc(46692, 1, 6);
      HL(inc16(HL()));
      pc(46693, 1, 7);
      A(mem(HL(), 46693));
      pc(46694, 1, 13);
      int var12 = A();
      wMem(POSITION_B + 1, var12, 46694);
      pc(46697, 1, 13);
      A(mem(MATCH_STATE, 46697));
      pc(46700, 1, 4);
      int var13 = A();
      A(alu("rlca", var13));
      pc(46701, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         label29: {
            pc(46703, 1, 13);
            A(mem(KICKOFF_SIDE, 46703));
            pc(46706, 2, 19);
            int var14 = mem(IY() + ENTITY_IDENTITY, 46706);
            int var15 = A();
            A(alu("xor", var15, var14));
            pc(46709, 1, 7);
            int var16 = A();
            alu("cp", var16, 7);
            pc(46711, 1, 7);
            if(flag(64, true)) {
               tstates(5);
               pc(46731, 1, 7);
               int var20 = A();
               alu("cp", var20, 137);
               pc(46733, 1, 7);
               if(flag(64, true)) {
                  tstates(5);
                  break label29;
               }

               pc(46735, 1, 10);
               HL(269);
               pc(46738, 1, 13);
               A(mem(KICKOFF_SIDE, 46738));
               pc(46741, 1, 4);
               int var21 = A();
               A(alu("rlca", var21));
               pc(46742, 1, 7);
               if(flag(1, false)) {
                  tstates(5);
               } else {
                  pc(46744, 1, 7);
                  L(86);
               }
            } else {
               pc(46713, 1, 7);
               A(108);
               pc(46715, 1, 13);
               int var17 = A();
               wMem(POSITION_B + 2, var17, 46715);
               pc(46718, 1, 10);
               HL(302);
               pc(46721, 1, 13);
               A(mem(KICKOFF_SIDE, 46721));
               pc(46724, 1, 4);
               int var18 = A();
               A(alu("rlca", var18));
               pc(46725, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
               } else {
                  pc(46727, 1, 7);
                  L(54);
                  pc(46729, 1, 12);
               }
            }

            pc(46746, 1, 16);
            int var19 = HL();
            wMem16(POSITION_B, var19, 46746);
         }
      }

      pc(46749, 1, 10);
      HL(pop());
      pc(46750, 1, 10);
   }

   // $B69F: carry = la entidad IY esta fuera de la ventana de la camara (X menor que CAMERA_X o a 112 o mas).
   // Evidencia: 41788 corridas.
   // @abstraccion Geometria
   // @abstraccion Camara
   public void testEntityOutsideCamera() {
      while(true) {
         pc(46751, 1, 17);
         push(46754);
         int var1 = SP();
         copyEntityIYPosition();
         if(returned(var1)) {
            return;
         }

         pc(46754, 1, 4);
         L(A());
         pc(46755, 2, 20);
         DE(mem16(CAMERA_X, 46755));
         pc(46759, 1, 13);
         A(mem(TICKS, 46759));
         pc(46762, 1, 4);
         int var2 = L();
         int var3 = A();
         alu("cp", var3, var2);
         pc(46763, 1, 7);
         if(!flag(64, true)) {
            pc(46765, 1, 16);
            HL(mem16(POSITION_A, 46765));
            pc(46768, 1, 4);
            int var4 = A();
            int var5 = A();
            A(alu("and", var5, var4));
            pc(46769, 2, 15);
            int var6 = DE();
            int var7 = HL();
            HL(alu("sbc16", var7, var6));
            pc(46771, 1, 7);
            if(flag(1, false)) {
               tstates(5);
            } else {
               pc(46773, 1, 10);
               DE(112);
               pc(46776, 2, 15);
               int var8 = DE();
               int var9 = HL();
               HL(alu("sbc16", var9, var8));
               pc(46778, 1, 7);
               if(!flag(1, true)) {
                  pc(46780, 1, 4);
                  int var10 = A();
                  int var11 = A();
                  A(alu("and", var11, var10));
                  pc(46781, 1, 10);
                  return;
               }

               tstates(5);
            }

            pc(46782, 1, 4);
            int var12 = A();
            alu("scf", var12);
            pc(46783, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $B6C0: DISTANCE = max(2 * DELTA_X, 3 * DELTA_Y); ademas guarda el minimo en MIN_DISTANCE y deja carry si esta distancia NO mejora el minimo.
   // Evidencia: 31283 corridas.
   // @abstraccion Geometria
   // @abstraccion IA
   public void approximateDistance() {
      pc(46784, 1, 16);
      HL(mem16(DELTA_Y, 46784));
      pc(46787, 2, 20);
      DE(mem16(DELTA_Y, 46787));
      pc(46791, 1, 11);
      int var1 = HL();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(46792, 1, 11);
      int var3 = DE();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(46793, 1, 4);
      exHLDE();
      pc(46794, 1, 16);
      HL(mem16(DELTA_X, 46794));
      pc(46797, 1, 11);
      int var5 = HL();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(46798, 1, 11);
      push(HL());
      pc(46799, 2, 15);
      int var7 = DE();
      int var8 = HL();
      HL(alu("sbc16", var8, var7));
      pc(46801, 1, 7);
      if(flag(1, false)) {
         tstates(5);
         pc(46809, 2, 20);
         int var15 = DE();
         wMem16(DISTANCE, var15, 46809);
         pc(46813, 1, 10);
         HL(pop());
      } else {
         pc(46803, 1, 10);
         HL(pop());
         pc(46804, 1, 16);
         int var9 = HL();
         wMem16(DISTANCE, var9, 46804);
         pc(46807, 1, 12);
      }

      pc(46814, 1, 16);
      HL(mem16(MIN_DISTANCE, 46814));
      pc(46817, 1, 4);
      int var10 = A();
      int var11 = A();
      A(alu("and", var11, var10));
      pc(46818, 2, 20);
      DE(mem16(DISTANCE, 46818));
      pc(46822, 2, 15);
      int var12 = DE();
      int var13 = HL();
      HL(alu("sbc16", var13, var12));
      pc(46824, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         pc(46826, 2, 20);
         int var14 = DE();
         wMem16(MIN_DISTANCE, var14, 46826);
      }

      pc(46830, 1, 10);
   }

   // $B6EF: $92C4 = TICKS (o 0xFF si es 0): arranca el temporizador general.
   // @abstraccion Partido
   public void startTimer() {
      pc(46831, 1, 13);
      A(mem(TICKS, 46831));
      pc(46834, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(46835, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         pc(46837, 1, 4);
         int var3 = A();
         A(alu("dec", var3));
      }

      pc(46838, 1, 13);
      int var4 = A();
      wMem(TIMER_START, var4, 46838);
      pc(46841, 1, 10);
   }

   // $B6FA: carry = pasaron A ticks desde startTimer; al cumplirse borra $92C4.
   // @abstraccion Partido
   public void testTimerElapsed() {
      pc(46842, 1, 11);
      push(DE());
      pc(46843, 1, 4);
      D(A());
      pc(46844, 1, 13);
      A(mem(TIMER_START, 46844));
      pc(46847, 1, 4);
      E(A());
      pc(46848, 1, 13);
      A(mem(TICKS, 46848));
      pc(46851, 1, 4);
      int var1 = E();
      int var2 = A();
      A(alu("sub", var2, var1));
      pc(46852, 1, 4);
      int var3 = D();
      int var4 = A();
      alu("cp", var4, var3);
      pc(46853, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         pc(46855, 1, 7);
         A(0);
         pc(46857, 1, 13);
         int var5 = A();
         wMem(TIMER_START, var5, 46857);
         pc(46860, 1, 4);
         int var6 = A();
         int var7 = A();
         A(alu("and", var7, var6));
      }

      pc(46861, 1, 10);
      DE(pop());
      pc(46862, 1, 4);
      int var8 = A();
      alu("ccf", var8);
      pc(46863, 1, 10);
   }

   // $B710: paso del arbitro, al final de la tarea de choques ($BF2B, periodo 6): despacha por MATCH_STATE con las tablas $B74C (valores 0, 1, 2, 3, 4, 0xC0) y $B752 (rutinas).
   // 0 y 2 -> $B7C7 espera del saque del medio; 1 -> $B8C7 fin del tiempo; 3 -> $BA29 festejo del gol; 4 -> nada (el goleador festeja, rutina $D178); 0xC0 y cualquier otro -> $B973 fin del tiempo y gol.
   // Antes, cuando TICKS acaba de dar la vuelta (menor que 8) y sale 1 de cada 8 del registro R, dispara un sonido de publico (canal 3 o 4).
   // Evidencia: MATCH_STATE en r4: 0 -> 0xC0 ($B83E, 6 saques), 0xC0 -> 3 o 4 ($BA1E, 4 goles), 3 -> 2 ($BA38), 0xC0 -> 1 ($B99C, cuadro 19625), 1 -> 0 ($B964).
   // @abstraccion Arbitro
   public void refereeStep() {
      pc(46864, 1, 13);
      A(mem(TICKS, 46864));
      pc(46867, 1, 7);
      int var1 = A();
      alu("cp", var1, 8);
   }

   // $B717: azar del publico: R & 7 distinto de 0 = nada.
   // @abstraccion Arbitro
   public void rollCrowdNoise() {
      pc(46871, 2, 9);
      A(ldAR());
      pc(46873, 1, 4);
      E(A());
      pc(46874, 1, 7);
      int var1 = A();
      A(alu("and", var1, 7));
   }

   // $B71E: el bit 4 de R elige el canal de sonido 3 o 4.
   // @abstraccion Arbitro
   public void chooseCrowdSound() {
      pc(46878, 1, 4);
      A(E());
      pc(46879, 1, 7);
      int var1 = A();
      A(alu("and", var1, 16));
      pc(46881, 1, 7);
      A(1);
   }

   // $B725: SOUND_TRIGGERS + 4 = 1.
   // @abstraccion Arbitro
   public void triggerCrowdSound4() {
      pc(46885, 1, 13);
      int var1 = A();
      wMem(SOUND_TRIGGERS + 4, var1, 46885);
      pc(46888, 1, 12);
   }

   // $B72A: SOUND_TRIGGERS + 3 = 1.
   // @abstraccion Arbitro
   public void triggerCrowdSound3() {
      pc(46890, 1, 13);
      int var1 = A();
      wMem(SOUND_TRIGGERS + 3, var1, 46890);
   }

   // $B72D: busca MATCH_STATE en los 6 valores de $B74C (de atras para adelante); si no esta sigue en la rutina de pelota en juego ($B973).
   // @abstraccion Arbitro
   public void dispatchMatchState() {
      pc(46893, 1, 13);
      A(mem(MATCH_STATE, 46893));
      pc(46896, 1, 10);
      HL(46929);
      pc(46899, 1, 10);
      BC(5);
   }

   // $B741: HL = rutina del estado, de la tabla $B752; el JP (HL) que sigue entra.
   // @abstraccion Arbitro
   public void loadMatchStateHandler() {
      pc(46913, 2, 8);
      int var1 = C();
      C(alu("sla", var1));
      pc(46915, 1, 10);
      HL(46930);
      pc(46918, 1, 11);
      int var2 = BC();
      int var3 = HL();
      HL(alu("add16", var3, var2));
      pc(46919, 1, 7);
      A(mem(HL(), 46919));
      pc(46920, 1, 6);
      HL(inc16(HL()));
      pc(46921, 1, 7);
      H(mem(HL(), 46921));
      pc(46922, 1, 4);
      L(A());
   }

   // $B75E: Space antes del saque: ROSTER_FROZEN = 0x80 y las 7 entidades aparecen de golpe en su lugar de formacion, mirando a la derecha o a la izquierda segun su lado, sin esperar a que entren caminando.
   // Los numeros que quedan en pantalla salen de la lista $B7B9 o $B7C0 segun KICKOFF_SIDE. Termina en markAllPlayersEntered.
   // Evidencia: 53 corridas (cuadros 8692 a 45044); llega desde testSpaceKey.
   // @abstraccion Partido
   public void skipTeamsEntry() {
      pc(46942, 1, 7);
      A(128);
      pc(46944, 1, 13);
      int var1 = A();
      wMem(ROSTER_FROZEN, var1, 46944);
      pc(46947, 2, 14);
      IY(ENTITIES);
      pc(46951, 1, 7);
      B(7);
      pc(46953, 1, 10);
      HL(47033);
      pc(46956, 1, 13);
      A(mem(KICKOFF_SIDE, 46956));
      pc(46959, 1, 4);
      int var2 = A();
      A(alu("rlca", var2));
   }

   // $B772: lista de identidades $B7C0 (saca el otro equipo).
   // @abstraccion Partido
   public void selectKickoffLineupB() {
      pc(46962, 1, 10);
      HL(47040);
   }

   // $B775: bucle de skipTeamsEntry: identidad de la lista, direccion 0x20 (derecha) o 0x60 (izquierda) por el bit 7.
   // @abstraccion Partido
   public void placeEntityForKickoff() {
      pc(46965, 1, 7);
      E(32);
      pc(46967, 1, 7);
      A(mem(HL(), 46967));
      pc(46968, 2, 19);
      int var1 = IY() + ENTITY_IDENTITY;
      int var2 = A();
      wMem(var1, var2, 46968);
      pc(46971, 1, 4);
      int var3 = A();
      A(alu("rlca", var3));
   }

   // $B780: velocidad, accion, estado y joystick en 0 y posicion = loadFormationPosition.
   // @abstraccion Partido
   public void resetPlacedEntity() {
      pc(46976, 2, 19);
      int var1 = IY() + ENTITY_DIRECTION;
      int var2 = E();
      wMem(var1, var2, 46976);
      pc(46979, 1, 7);
      A(0);
      pc(46981, 2, 19);
      int var3 = IY() + ENTITY_SPEED;
      int var4 = A();
      wMem(var3, var4, 46981);
      pc(46984, 2, 19);
      int var5 = IY() + ENTITY_ACTION;
      int var6 = A();
      wMem(var5, var6, 46984);
      pc(46987, 2, 19);
      int var7 = IY() + ENTITY_STATE;
      int var8 = A();
      wMem(var7, var8, 46987);
      pc(46990, 2, 19);
      int var9 = IY() + ENTITY_JOYSTICK;
      int var10 = A();
      wMem(var9, var10, 46990);
      pc(46993, 1, 17);
      push(46996);
      int var11 = SP();
      loadFormationPosition();
      if(!returned(var11)) {
         pc(46996, 2, 20);
         DE(mem16(POSITION_B, 46996));
         pc(47000, 2, 19);
         int var12 = IY() + ENTITY_X_LOW;
         int var13 = E();
         wMem(var12, var13, 47000);
         pc(47003, 2, 19);
         int var14 = IY() + ENTITY_X_HIGH;
         int var15 = D();
         wMem(var14, var15, 47003);
         pc(47006, 1, 13);
         A(mem(POSITION_B + 2, 47006));
         pc(47009, 2, 19);
         int var16 = IY() + ENTITY_Y;
         int var17 = A();
         wMem(var16, var17, 47009);
         pc(47012, 2, 10);
         IY(inc16(IY()));
         pc(47014, 1, 6);
         HL(inc16(HL()));
      }
   }

   // $B7A9: PLAYERS_ENTERED = 0xFF para los 22 y vuelve al planificador.
   // @abstraccion Plantel
   public void markAllPlayersEntered() {
      pc(47017, 1, 7);
      A(255);
      pc(47019, 1, 10);
      HL(PLAYERS_ENTERED);
      pc(47022, 1, 7);
      int var1 = A();
      wMem(HL(), var1, 47022);
      pc(47023, 1, 10);
      DE(37551);
      pc(47026, 1, 7);
      C(21);
      pc(47028, 2, 21);
      ldir(47028);
      pc(47030, 1, 10);
   }

   // $B7CD: pregunta por la tecla Space (semifila 0x7F, bit 0) con testKeyRow.
   // Fase 4e: antes del saque del medio, Space saltea la entrada de los equipos (skipTeamsEntry).
   // Evidencia: A = 0x7F, E = 1; 311 corridas.
   // @abstraccion Control
   public void testSpaceKey() {
      pc(47053, 1, 7);
      A(127);
      pc(47055, 1, 7);
      E(1);
      pc(47057, 1, 17);
      push(47060);
      int var1 = SP();
      testKeyRow();
      if(!returned(var1)) {
         ;
      }
   }

   // $B7D6: sin Space: recorre las 7 entidades; hasta que todas esten quietas (velocidad menor que 16), dentro de la cancha (Y 65 o mas) y sin joystick no hay saque.
   // @abstraccion Partido
   public void testTeamsReadyForKickoff() {
      pc(47062, 1, 7);
      B(7);
      pc(47064, 2, 14);
      IY(37729);
   }

   // $B7DC: bucle: velocidad de la entidad menor que 16.
   // @abstraccion Partido
   public void testEntityStopped() {
      pc(47068, 2, 19);
      A(mem(IY() + ENTITY_SPEED, 47068));
      pc(47071, 1, 7);
      int var1 = A();
      alu("cp", var1, 16);
   }

   // $B7E3: bucle: ENTITY_Y 65 o mas.
   // @abstraccion Partido
   public void testEntityOnPitch() {
      pc(47075, 2, 19);
      A(mem(IY() + ENTITY_Y, 47075));
      pc(47078, 1, 7);
      int var1 = A();
      alu("cp", var1, 65);
   }

   // $B7EA: bucle: joystick de la entidad en 0.
   // @abstraccion Partido
   public void testEntityJoystickIdle() {
      pc(47082, 2, 19);
      A(mem(IY() + ENTITY_JOYSTICK, 47082));
      pc(47085, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B7F4: la camara tiene que haber llegado a CAMERA_TARGET_X.
   // @abstraccion Partido
   public void testCameraArrived() {
      pc(47092, 1, 16);
      HL(mem16(CAMERA_X, 47092));
      pc(47095, 2, 20);
      DE(mem16(CAMERA_TARGET_X, 47095));
      pc(47099, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(47100, 2, 15);
      int var3 = DE();
      int var4 = HL();
      HL(alu("sbc16", var4, var3));
   }

   // $B800: todo listo: borra el cartel de abajo y arranca el temporizador (startTimer); el saque se habilita 50 ticks despues.
   // @abstraccion Partido
   public void startKickoffCountdown() {
      pc(47104, 1, 17);
      push(47107);
      int var1 = SP();
      clearBanner();
      if(!returned(var1)) {
         pc(47107, 1, 17);
         push(47110);
         int var2 = SP();
         startTimer();
         if(!returned(var2)) {
            ;
         }
      }
   }

   // $B809: borra el cartel de abajo: 31 espacios en BANNER_TEXT ($FF01) y los dibuja en $47A1 con drawText.
   // @abstraccion Cartel
   public void clearBanner() {
      pc(47113, 1, 10);
      HL(BANNER_TEXT);
      pc(47116, 1, 10);
      DE(65282);
      pc(47119, 1, 10);
      wMem(HL(), 32, 47119);
      pc(47121, 1, 10);
      BC(30);
      pc(47124, 2, 21);
      ldir(47124);
      pc(47126, 1, 10);
      HL(18337);
      pc(47129, 1, 10);
      DE(BANNER_TEXT);
      pc(47132, 1, 7);
      B(31);
      pc(47134, 1, 10);
      drawText();
   }

   // $B821: con el temporizador andando: espera 50 ticks (testTimerElapsed); a los 23 suena el silbato.
   // @abstraccion Partido
   public void waitKickoffCountdown() {
      pc(47137, 1, 7);
      A(50);
      pc(47139, 1, 17);
      push(47142);
      int var1 = SP();
      testTimerElapsed();
      if(!returned(var1)) {
         ;
      }
   }

   // $B82C: silbato del saque (SOUND_TRIGGERS + 0) y CLOCK_LAST_SECOND_TICK = TICKS: el reloj empieza a contar desde aca.
   // @abstraccion Partido
   public void blowKickoffWhistle() {
      pc(47148, 1, 13);
      int var1 = A();
      wMem(SOUND_TRIGGERS, var1, 47148);
      pc(47151, 1, 13);
      A(mem(TICKS, 47151));
      pc(47154, 1, 13);
      int var2 = A();
      wMem(CLOCK_LAST_SECOND_TICK, var2, 47154);
      pc(47157, 1, 12);
   }

   // $B837: saque del medio: ROSTER_FROZEN = 0, MATCH_STATE = 0xC0 (en juego) y un bucle sobre las 7 entidades que refresca su estado fisico, reparte el control humano y le da la pelota al numero 7 del equipo que saca.
   // Evidencia: $B83E escribe 0xC0 6 veces en r4 (cuadros 8792, 12677, 15278, 17513, 35650, 45153).
   // @abstraccion Partido
   public void startPlay() {
      pc(47159, 1, 7);
      A(0);
      pc(47161, 1, 13);
      int var1 = A();
      wMem(ROSTER_FROZEN, var1, 47161);
      pc(47164, 1, 7);
      A(192);
      pc(47166, 1, 13);
      int var2 = A();
      wMem(MATCH_STATE, var2, 47166);
      pc(47169, 1, 7);
      B(7);
      pc(47171, 2, 14);
      IY(37729);
   }

   // $B847: bucle del saque: refreshEntityFitness y control segun OPTION_GAME_MODE con la tabla $B8BB (3 filas de 4): los numeros 8 y 9 del primer equipo y el 9 del segundo reciben su byte de ENTITY_CONTROL.
   // Modo 0: 0, 0x80, 0xC1 (un humano contra la computadora); modo 1: 0, 0x80, 0x81 (dos humanos enfrentados); modo 2: 0x81, 0x80, 0x40 (dos humanos en el mismo equipo); modo 3: 0, 0xC0, 0xC1 (nadie: demostracion).
   // INCIERTO: el bit 6 de ENTITY_CONTROL: por esta tabla seria "jugador activo que maneja la computadora" (pista para la fase 4h). En r4 el modo es 0.
   // @abstraccion Partido
   // @abstraccion IA
   public void assignKickoffControl() {
      pc(47175, 1, 17);
      push(47178);
      int var1 = SP();
      refreshEntityFitness();
      if(!returned(var1)) {
         pc(47178, 1, 13);
         A(mem(OPTION_GAME_MODE, 47178));
         pc(47181, 1, 7);
         int var2 = A();
         A(alu("add", var2, 187));
         pc(47183, 1, 4);
         L(A());
         pc(47184, 1, 7);
         A(184);
         pc(47186, 1, 7);
         int var3 = A();
         A(alu("adc", var3, 0));
         pc(47188, 1, 4);
         H(A());
         pc(47189, 1, 11);
         push(HL());
         pc(47190, 2, 14);
         IX(pop());
         pc(47192, 1, 13);
         A(mem(FIRST_TEAM_SIDE, 47192));
         pc(47195, 2, 19);
         int var4 = mem(IY() + ENTITY_IDENTITY, 47195);
         int var5 = A();
         A(alu("xor", var5, var4));
         pc(47198, 1, 7);
         int var6 = A();
         alu("cp", var6, 8);
      }
   }

   // $B862: control del numero 8 del primer equipo.
   // @abstraccion Partido
   public void loadControlOfFirstTeam8() {
      pc(47202, 2, 19);
      A(mem(IX() + 0, 47202));
      pc(47205, 1, 12);
   }

   // $B86B: control del numero 9 del primer equipo.
   // @abstraccion Partido
   public void loadControlOfFirstTeam9() {
      pc(47211, 2, 19);
      A(mem(IX() + 4, 47211));
      pc(47214, 1, 12);
   }

   // $B874: control del numero 9 del segundo equipo.
   // @abstraccion Partido
   public void loadControlOfSecondTeam9() {
      pc(47220, 2, 19);
      A(mem(IX() + 8, 47220));
   }

   // $B877: ENTITY_CONTROL = A.
   // @abstraccion Partido
   public void storeKickoffControl() {
      pc(47223, 2, 19);
      int var1 = IY() + ENTITY_CONTROL;
      int var2 = A();
      wMem(var1, var2, 47223);
      pc(47226, 1, 12);
   }

   // $B87C: el numero 7 del equipo de KICKOFF_SIDE es el que saca.
   // @abstraccion Partido
   public void testKickoffTaker() {
      pc(47228, 1, 13);
      A(mem(KICKOFF_SIDE, 47228));
      pc(47231, 2, 19);
      int var1 = mem(IY() + ENTITY_IDENTITY, 47231);
      int var2 = A();
      A(alu("xor", var2, var1));
      pc(47234, 1, 7);
      int var3 = A();
      alu("cp", var3, 7);
   }

   // $B886: LAST_TOUCH_IDENTITY y LAST_KICKER_IDENTITY = su identidad; BALL_OWNER = su entidad.
   // Evidencia: $B891 escribe BALL_OWNER 6 veces en r4.
   // @abstraccion Partido
   public void giveBallToKickoffTaker() {
      pc(47238, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 47238));
      pc(47241, 1, 13);
      int var1 = A();
      wMem(LAST_TOUCH_IDENTITY, var1, 47241);
      pc(47244, 1, 13);
      int var2 = A();
      wMem(LAST_KICKER_IDENTITY, var2, 47244);
      pc(47247, 1, 4);
      A(B());
      pc(47248, 1, 4);
      int var3 = A();
      A(alu("dec", var3));
      pc(47249, 1, 13);
      int var4 = A();
      wMem(BALL_OWNER, var4, 47249);
   }

   // $B898: despues del bucle: $92CD = 0xFF, COMPUTER_KICK_DIRECTION = 0x28 o 0x58 segun el lado, KICK_TYPE = KICK_POWER = 1 y PITCH_TOP_LIMIT = 63.
   // INCIERTO: $92CD (lo leen rutinas de la IA).
   // @abstraccion Partido
   public void aimKickoffPass() {
      pc(47256, 1, 7);
      A(255);
      pc(47258, 1, 13);
      int var1 = A();
      wMem(KICKER_LOCKOUT, var1, 47258);
      pc(47261, 1, 7);
      E(40);
      pc(47263, 1, 13);
      A(mem(KICKOFF_SIDE, 47263));
      pc(47266, 1, 4);
      int var2 = A();
      A(alu("rlca", var2));
   }

   // $B8A7: guarda la direccion del saque y el resto.
   // @abstraccion Partido
   public void storeKickoffAim() {
      pc(47271, 1, 4);
      A(E());
      pc(47272, 1, 13);
      int var1 = A();
      wMem(COMPUTER_KICK_DIRECTION, var1, 47272);
      pc(47275, 1, 7);
      A(1);
      pc(47277, 1, 13);
      int var2 = A();
      wMem(KICK_TYPE, var2, 47277);
      pc(47280, 1, 13);
      int var3 = A();
      wMem(KICK_POWER, var3, 47280);
      pc(47283, 1, 7);
      A(63);
      pc(47285, 1, 13);
      int var4 = A();
      wMem(PITCH_TOP_LIMIT, var4, 47285);
   }

   // $B8CA: fin del tiempo (MATCH_STATE 1): cuando la camara llego al centro ROSTER_FROZEN = 0xFF.
   // @abstraccion Partido
   public void testCameraArrivedAtHalfEnd() {
      pc(47306, 2, 20);
      DE(mem16(CAMERA_TARGET_X, 47306));
      pc(47310, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(47311, 2, 15);
      int var3 = DE();
      int var4 = HL();
      HL(alu("sbc16", var4, var3));
   }

   // $B8D3: ROSTER_FROZEN = 0xFF.
   // @abstraccion Partido
   public void freezeRosterAtHalfEnd() {
      pc(47315, 1, 7);
      A(255);
      pc(47317, 1, 13);
      int var1 = A();
      wMem(ROSTER_FROZEN, var1, 47317);
   }

   // $B8D8: lee Space directo (semifila 0x7F, bit 0). NZ = suelta.
   // Fase 4e: en el fin del tiempo (MATCH_STATE 1) Space saltea la espera a que los 22 salgan de la cancha; sigue swapSides.
   // Evidencia: el in(; 4 lecturas, cuadros 19637-19675.
   // @abstraccion Control
   public void testSpaceKeyBeforeSideSwap() {
      pc(47320, 1, 7);
      A(127);
      pc(47322, 1, 11);
      A(in(A() << 8 | PORT_KEYBOARD, 47322));
      pc(47324, 1, 7);
      int var1 = A();
      A(alu("and", var1, 1));
   }

   // $B8E0: sin Space: espera a que los 22 PLAYERS_ENTERED esten en 0 (todos se fueron de la cancha).
   // @abstraccion Partido
   public void waitTeamsLeftPitch() {
      pc(47328, 1, 10);
      HL(PLAYERS_ENTERED);
      pc(47331, 1, 7);
      A(0);
      pc(47333, 1, 7);
      B(22);
   }

   // $B8ED: cambio de lado: intercambia los dos bytes de SCORE e invierte FIRST_TEAM_SIDE. Si quedo en 0x80 termino el primer tiempo y sigue en clearPlayersEntered (segundo tiempo).
   // Evidencia: $B8FB escribe 0x80 en el cuadro 19675 de r4.
   // @abstraccion Partido
   public void swapSides() {
      pc(47341, 1, 16);
      HL(mem16(SCORE, 47341));
      pc(47344, 1, 4);
      A(L());
      pc(47345, 1, 4);
      L(H());
      pc(47346, 1, 4);
      H(A());
      pc(47347, 1, 16);
      int var1 = HL();
      wMem16(SCORE, var1, 47347);
      pc(47350, 1, 13);
      A(mem(FIRST_TEAM_SIDE, 47350));
      pc(47353, 1, 7);
      int var2 = A();
      A(alu("xor", var2, 128));
      pc(47355, 1, 13);
      int var3 = A();
      wMem(FIRST_TEAM_SIDE, var3, 47355);
      pc(47358, 1, 4);
      int var4 = A();
      A(alu("rlca", var4));
   }

   // $B901: fin del segundo tiempo: si ya se jugo el alargue (EXTRA_TIME distinto de 0) termina el partido.
   // INCIERTO: el alargue entero: no corrio en r4.
   // @abstraccion Partido
   public void testExtraTimePlayed() {
      pc(47361, 1, 13);
      A(mem(EXTRA_TIME, 47361));
      pc(47364, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B907: sin la opcion de alargue (OPTION_EXTRA_TIME = 0) termina el partido.
   // @abstraccion Partido
   public void testExtraTimeOption() {
      pc(47367, 1, 13);
      A(mem(OPTION_EXTRA_TIME, 47367));
      pc(47370, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B911: empate con alargue: la duracion nueva es (OPTION_HALF_LENGTH + 2) / 3.
   // @abstraccion Partido
   public void computeExtraTimeLength() {
      pc(47377, 1, 13);
      A(mem(OPTION_HALF_LENGTH, 47377));
      pc(47380, 1, 7);
      int var1 = A();
      A(alu("add", var1, 2));
      pc(47382, 1, 7);
      E(255);
   }

   // $B918: bucle de la division por 3.
   // @abstraccion Partido
   public void divideByThree() {
      pc(47384, 1, 4);
      int var1 = E();
      E(alu("inc", var1));
      pc(47385, 1, 7);
      int var2 = A();
      A(alu("sub", var2, 3));
   }

   // $B91D: HALF_MINUTES = EXTRA_TIME = esa duracion; sigue como un tiempo nuevo.
   // @abstraccion Partido
   public void startExtraTime() {
      pc(47389, 1, 4);
      A(E());
      pc(47390, 1, 13);
      int var1 = A();
      wMem(HALF_MINUTES, var1, 47390);
      pc(47393, 1, 13);
      int var2 = A();
      wMem(EXTRA_TIME, var2, 47393);
      pc(47396, 1, 12);
   }

   // $B926: fin del partido: segun el byte alto de la direccion de retorno vuelve al menu o empieza otro partido.
   // INCIERTO: la comparacion con 0x78: el menu llama desde $6E0E, asi que siempre vuelve; el otro camino seria una llamada desde mas arriba de $7800 que no se encontro. No corrio en r4.
   // @abstraccion Partido
   public void endMatch() {
      pc(47398, 1, 13);
      A(mem(MENU_RETURN_ADDRESS + 1, 47398));
      pc(47401, 1, 7);
      int var1 = A();
      alu("cp", var1, 120);
   }

   // $B92D: DI, swapTeamBadges y otra vez matchMainLoop.
   // INCIERTO: ver endMatch.
   // @abstraccion Partido
   public void restartMatchWithoutMenu() {
      pc(47405, 1, 4);
      di();
      pc(47406, 1, 17);
      swapTeamBadges();
      pc(47409, 1, 10);
   }

   // $B934: E = 0, BC = SCORE y leaveMatch: el menu recibe el resultado.
   // @abstraccion Partido
   public void returnFinalScore() {
      pc(47412, 1, 7);
      E(0);
      pc(47414, 2, 20);
      BC(mem16(SCORE, 47414));
      pc(47418, 1, 10);
   }

   // $B93D: PLAYERS_ENTERED = 0 para los 22: en el segundo tiempo los equipos vuelven a entrar.
   // Evidencia: antes ($B8E7) espera a que los 22 esten en 0, intercambia los dos bytes de SCORE e invierte FIRST_TEAM_SIDE: el cambio de lado del entretiempo.
   // @abstraccion Plantel
   public void clearPlayersEntered() {
      pc(47421, 1, 7);
      A(0);
      pc(47423, 1, 10);
      HL(PLAYERS_ENTERED);
      pc(47426, 1, 7);
      B(22);
   }

   // $B948: bucle: accion, posicion y estado de las 7 entidades en 0.
   // @abstraccion Partido
   public void clearEntitiesForNewHalf() {
      pc(47432, 2, 14);
      IY(37729);
      pc(47436, 1, 7);
      B(7);
   }

   // $B94E: una entidad.
   // @abstraccion Partido
   public void clearEntityForNewHalf() {
      pc(47438, 2, 19);
      int var1 = IY() + ENTITY_ACTION;
      int var2 = A();
      wMem(var1, var2, 47438);
      pc(47441, 2, 19);
      int var3 = IY() + ENTITY_Y;
      int var4 = A();
      wMem(var3, var4, 47441);
      pc(47444, 2, 19);
      int var5 = IY() + ENTITY_X_LOW;
      int var6 = A();
      wMem(var5, var6, 47444);
      pc(47447, 2, 19);
      int var7 = IY() + ENTITY_X_HIGH;
      int var8 = A();
      wMem(var7, var8, 47447);
      pc(47450, 2, 19);
      int var9 = IY() + ENTITY_STATE;
      int var10 = A();
      wMem(var9, var10, 47450);
      pc(47453, 2, 10);
      IY(dec16(IY()));
   }

   // $B961: KICKOFF_SIDE = 0, MATCH_STATE = 0, ROSTER_FROZEN = 0 y CLOCK_MINUTES = 0; redibuja los nombres (drawTeamNames) porque los equipos cambiaron de lado.
   // Evidencia: $B964 escribe MATCH_STATE 1 -> 0 y $B96A CLOCK_MINUTES = 0 en el cuadro 19675.
   // @abstraccion Partido
   public void resetStateForNewHalf() {
      pc(47457, 1, 13);
      int var1 = A();
      wMem(KICKOFF_SIDE, var1, 47457);
      pc(47460, 1, 13);
      int var2 = A();
      wMem(MATCH_STATE, var2, 47460);
      pc(47463, 1, 13);
      int var3 = A();
      wMem(ROSTER_FROZEN, var3, 47463);
      pc(47466, 1, 13);
      int var4 = A();
      wMem(CLOCK_MINUTES, var4, 47466);
      pc(47469, 1, 17);
      push(47472);
      int var5 = SP();
      drawTeamNames();
      if(!returned(var5)) {
         pc(47472, 1, 10);
      }
   }

   // $B979: en juego: con el temporizador andando y MATCH_STATE 0xC0 no se examina nada.
   // @abstraccion Arbitro
   public void testRestartStillWaiting() {
      pc(47481, 1, 13);
      A(mem(MATCH_STATE, 47481));
      pc(47484, 1, 7);
      int var1 = A();
      alu("cp", var1, 193);
   }

   // $B983: fin del tiempo: CLOCK_SECONDS tiene que ser 0.
   // @abstraccion Arbitro
   public void testHalfTimeSeconds() {
      pc(47491, 1, 13);
      A(mem(CLOCK_SECONDS, 47491));
      pc(47494, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B989: y CLOCK_MINUTES igual a HALF_MINUTES.
   // @abstraccion Arbitro
   public void testHalfTimeMinutes() {
      pc(47497, 1, 13);
      A(mem(CLOCK_MINUTES, 47497));
      pc(47500, 1, 4);
      E(A());
      pc(47501, 1, 13);
      A(mem(HALF_MINUTES, 47501));
      pc(47504, 1, 4);
      int var1 = E();
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $B993: todavia no termina: sigue en el examen de gol ($B9AE).
   // @abstraccion Arbitro
   public void gotoGoalCheck() {
      pc(47507, 1, 10);
      // examen de gol: la pelota salio entre los palos y baja
      pc(47534, 1, 13);
      A(mem(BALL_OUT, 47534));
      pc(47537, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B996: fin del tiempo: MATCH_STATE = 1, silbato largo (SOUND_TRIGGERS + 1), resetEntitiesForRestart, pelota al centro y cartel borrado.
   // Evidencia: $B99C en el cuadro 19625 de r4, con el reloj en 2:00.
   // @abstraccion Arbitro
   public void endHalf() {
      pc(47510, 1, 7);
      A(0);
      pc(47512, 1, 13);
      int var1 = A();
      wMem(TIMER_START, var1, 47512);
      pc(47515, 1, 4);
      int var2 = A();
      A(alu("inc", var2));
      pc(47516, 1, 13);
      int var3 = A();
      wMem(MATCH_STATE, var3, 47516);
      pc(47519, 1, 13);
      int var4 = A();
      wMem(SOUND_TRIGGERS + 1, var4, 47519);
      pc(47522, 1, 17);
      push(47525);
      int var5 = SP();
      resetEntitiesForRestart();
      if(!returned(var5)) {
         pc(47525, 1, 17);
         push(47528);
         int var6 = SP();
         resetBallToCentre();
         if(!returned(var6)) {
            pc(47528, 1, 17);
            push(47531);
            int var7 = SP();
            clearBanner();
            if(!returned(var7)) {
               ;
            }
         }
      }
   }

   // $B9B9: gol: la pelota salio (BALL_OUT con bit 7, que no sea la falta 0x81) con altura menor que 30.
   // @abstraccion Arbitro
   public void testGoalHeight() {
      pc(47545, 1, 13);
      A(mem(BALL_OUT_HEIGHT, 47545));
      pc(47548, 1, 7);
      int var1 = A();
      alu("cp", var1, 30);
   }

   // $B9C0: gol: BALL_OUT_Y 94 o mas.
   // @abstraccion Arbitro
   public void testGoalMouthTop() {
      pc(47552, 1, 13);
      A(mem(BALL_OUT_Y, 47552));
      pc(47555, 1, 7);
      int var1 = A();
      alu("cp", var1, 94);
   }

   // $B9CB: gol: BALL_OUT_Y menor que 129 y MATCH_STATE con el nibble bajo en 0 (en juego).
   // @abstraccion Arbitro
   public void testGoalOnlyInPlay() {
      pc(47563, 1, 13);
      A(mem(MATCH_STATE, 47563));
      pc(47566, 1, 7);
      int var1 = A();
      A(alu("and", var1, 15));
   }

   // $B9D2: gol: suma 1 a SCORE (el byte $9253 si la pelota salio por el fondo derecho, $9254 por el izquierdo), silbato, BALL_OUT pasa a 0x7F (atendida) y resetEntitiesForRestart.
   // Evidencia: 4 goles en r4 ($BA1E, cuadros 11777, 14289, 16474 y 55103).
   // @abstraccion Arbitro
   // @abstraccion Marcador
   public void scoreGoal() {
      pc(47570, 1, 10);
      HL(SCORE);
      pc(47573, 1, 13);
      A(mem(BALL_OUT_X + 1, 47573));
      pc(47576, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $B9DC: INC del byte de SCORE elegido.
   // @abstraccion Marcador
   public void incrementScore() {
      pc(47580, 1, 11);
      int var1 = mem(HL(), 47580);
      int var2 = alu("inc", var1);
      wMem(HL(), var2, 47580);
      pc(47581, 1, 7);
      A(1);
      pc(47583, 1, 13);
      int var3 = A();
      wMem(SOUND_TRIGGERS, var3, 47583);
      pc(47586, 1, 13);
      A(mem(BALL_OUT, 47586));
      pc(47589, 2, 8);
      int var4 = A();
      A(alu("srl", var4));
      pc(47591, 1, 13);
      int var5 = A();
      wMem(BALL_OUT, var5, 47591);
      pc(47594, 1, 17);
      push(47597);
      int var6 = SP();
      resetEntitiesForRestart();
      if(!returned(var6)) {
         pc(47597, 1, 13);
         A(mem(LAST_KICKER_IDENTITY, 47597));
         pc(47600, 1, 4);
         E(A());
         pc(47601, 1, 13);
         A(mem(BALL_OUT_X + 1, 47601));
         pc(47604, 1, 7);
         int var7 = A();
         alu("cp", var7, 1);
         pc(47606, 1, 4);
         int var8 = A();
         A(alu("rra", var8));
         pc(47607, 1, 4);
         int var9 = E();
         int var10 = A();
         A(alu("xor", var10, var9));
      }
   }

   // $B9FB: si el gol no fue en contra, busca entre las 7 entidades al que pateo ultimo (LAST_KICKER_IDENTITY).
   // @abstraccion Arbitro
   public void findScorerOnScreen() {
      pc(47611, 1, 7);
      B(7);
      pc(47613, 2, 14);
      IX(37729);
      pc(47617, 1, 13);
      A(mem(LAST_KICKER_IDENTITY, 47617));
      pc(47620, 1, 13);
      int var1 = A();
      wMem(LAST_TOUCH_IDENTITY, var1, 47620);
   }

   // $BA07: bucle: compara la identidad.
   // @abstraccion Arbitro
   public void testEntityIsScorer() {
      pc(47623, 2, 19);
      int var1 = mem(IX() + ENTITY_IDENTITY, 47623);
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $BA10: gol sin goleador en pantalla (o en contra): arranca el temporizador y MATCH_STATE = 3.
   // @abstraccion Arbitro
   public void startGoalPause() {
      pc(47632, 1, 17);
      push(47635);
      int var1 = SP();
      startTimer();
      if(!returned(var1)) {
         pc(47635, 1, 7);
         A(3);
         pc(47637, 1, 12);
      }
   }

   // $BA17: goleador en pantalla: ROSTER_FROZEN = 0xFF y MATCH_STATE = 4 (el goleador festeja; endGoalCelebration lo pasa a 3).
   // Evidencia: 4 -> 3 en $D193, cuadros 14689 y 16899.
   // @abstraccion Arbitro
   public void startGoalCelebration() {
      pc(47639, 1, 7);
      A(255);
      pc(47641, 1, 13);
      int var1 = A();
      wMem(ROSTER_FROZEN, var1, 47641);
      pc(47644, 1, 7);
      A(4);
   }

   // $BA1E: MATCH_STATE = 3 o 4 y BALL_PLACED = 0.
   // @abstraccion Arbitro
   public void storeGoalState() {
      pc(47646, 1, 13);
      int var1 = A();
      wMem(MATCH_STATE, var1, 47646);
      pc(47649, 1, 7);
      A(0);
      pc(47651, 1, 13);
      int var2 = A();
      wMem(BALL_PLACED, var2, 47651);
      pc(47654, 1, 10);
   }

   // $BA2B: MATCH_STATE 3: sonido de publico (canal 2 = 125) y espera de 125 ticks.
   // @abstraccion Arbitro
   public void waitAfterGoal() {
      pc(47659, 1, 13);
      int var1 = A();
      wMem(SOUND_TRIGGERS + 2, var1, 47659);
      pc(47662, 1, 17);
      push(47665);
      int var2 = SP();
      testTimerElapsed();
      if(!returned(var2)) {
         ;
      }
   }

   // $BA33: pelota al centro y MATCH_STATE = 2 (vuelta al medio); KICKOFF_SIDE = 0x80 si la camara esta en la mitad derecha: saca el equipo que recibio el gol.
   // Evidencia: $BA38 escribe 2 en los cuadros 12062, 14801 y 17029.
   // @abstraccion Arbitro
   public void returnToCentreAfterGoal() {
      pc(47667, 1, 17);
      push(47670);
      int var1 = SP();
      resetBallToCentre();
      if(!returned(var1)) {
         pc(47670, 1, 7);
         A(2);
         pc(47672, 1, 13);
         int var2 = A();
         wMem(MATCH_STATE, var2, 47672);
         pc(47675, 1, 13);
         A(mem(37454, 47675));
         pc(47678, 1, 4);
         int var3 = A();
         int var4 = A();
         A(alu("and", var4, var3));
      }
   }

   // $BA43: guarda KICKOFF_SIDE.
   // @abstraccion Arbitro
   public void storeKickoffSide() {
      pc(47683, 1, 13);
      int var1 = A();
      wMem(KICKOFF_SIDE, var1, 47683);
   }

   // $BA49: pone la pelota en el centro: X = 306, altura 0, velocidad 0, fase de pique 20; CAMERA_LEAD = 0xC0, CAMERA_TARGET_X = 246, PITCH_TOP_LIMIT = 0 y BALL_OUT = 0. BALL_Y = 111 (el punto central) o 0 en un caso del segundo tiempo.
   // Fase 4e: BALL_Y = 0 es el fin del segundo tiempo sin alargue por jugar: la pelota se saca de la cancha.
   // Evidencia: 7 corridas, las de los saques del medio de r4.
   // @abstraccion Pelota
   public void resetBallToCentre() {
      label25: {
         label24: {
            pc(47689, 1, 7);
            A(0);
            pc(47691, 1, 13);
            int var1 = A();
            wMem(PITCH_TOP_LIMIT, var1, 47691);
            pc(47694, 1, 13);
            int var2 = A();
            wMem(BALL_HEIGHT, var2, 47694);
            pc(47697, 1, 13);
            int var3 = A();
            wMem(BALL_SPEED, var3, 47697);
            pc(47700, 1, 7);
            A(50);
            pc(47702, 1, 13);
            int var4 = A();
            wMem(BALL_X_LOW, var4, 47702);
            pc(47705, 1, 7);
            A(1);
            pc(47707, 1, 13);
            int var5 = A();
            wMem(BALL_X_HIGH, var5, 47707);
            pc(47710, 1, 7);
            A(20);
            pc(47712, 1, 13);
            int var6 = A();
            wMem(BALL_BOUNCE_PHASE, var6, 47712);
            pc(47715, 1, 7);
            A(192);
            pc(47717, 1, 13);
            int var7 = A();
            wMem(CAMERA_LEAD, var7, 47717);
            pc(47720, 1, 10);
            HL(246);
            pc(47723, 1, 16);
            int var8 = HL();
            camera.target(var8);
            pc(47726, 1, 13);
            A(mem(MATCH_STATE, 47726));
            pc(47729, 1, 4);
            int var9 = A();
            A(alu("dec", var9));
            pc(47730, 1, 7);
            if(flag(64, true)) {
               tstates(5);
            } else {
               pc(47732, 1, 13);
               A(mem(FIRST_TEAM_SIDE, 47732));
               pc(47735, 1, 4);
               int var10 = A();
               A(alu("rlca", var10));
               pc(47736, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
               } else {
                  pc(47738, 1, 13);
                  A(mem(OPTION_EXTRA_TIME, 47738));
                  pc(47741, 1, 4);
                  int var11 = A();
                  int var12 = A();
                  A(alu("and", var12, var11));
                  pc(47742, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     break label24;
                  }

                  pc(47744, 1, 13);
                  A(mem(EXTRA_TIME, 47744));
                  pc(47747, 1, 4);
                  int var13 = A();
                  int var14 = A();
                  A(alu("and", var14, var13));
                  pc(47748, 1, 7);
                  if(!flag(64, false)) {
                     break label24;
                  }

                  tstates(5);
               }
            }

            pc(47754, 1, 7);
            A(111);
            break label25;
         }

         pc(47750, 1, 7);
         A(0);
         pc(47752, 1, 12);
      }

      pc(47756, 1, 13);
      int var15 = A();
      wMem(BALL_Y, var15, 47756);
      pc(47759, 1, 7);
      A(0);
      pc(47761, 1, 13);
      int var16 = A();
      wMem(BALL_OUT, var16, 47761);
      pc(47764, 1, 10);
   }

   // $BA95: deja las 7 entidades sin control humano, joystick, disparo, giro, estado ni cansancio aplicado, y suelta la pelota (BALL_OWNER = 0xFF, velocidad 0) si alguien la tenia.
   // @abstraccion Jugador
   public void resetEntitiesForRestart() {
      pc(47765, 1, 7);
      B(7);
      pc(47767, 2, 14);
      IY(37729);

      while(true) {
         pc(47771, 1, 7);
         A(0);
         pc(47773, 2, 19);
         int var1 = IY() + ENTITY_CONTROL;
         int var2 = A();
         wMem(var1, var2, 47773);
         pc(47776, 2, 19);
         int var3 = IY() + ENTITY_JOYSTICK;
         int var4 = A();
         wMem(var3, var4, 47776);
         pc(47779, 2, 19);
         int var5 = IY() + ENTITY_FIRE_HELD;
         int var6 = A();
         wMem(var5, var6, 47779);
         pc(47782, 2, 19);
         int var7 = IY() + ENTITY_QUICK_TURN;
         int var8 = A();
         wMem(var7, var8, 47782);
         pc(47785, 2, 19);
         int var9 = IY() + ENTITY_STATE;
         int var10 = A();
         wMem(var9, var10, 47785);
         pc(47788, 2, 19);
         int var11 = IY() + ENTITY_SPEED_BANK;
         int var12 = A();
         wMem(var11, var12, 47788);
         pc(47791, 2, 19);
         int var13 = IY() + ENTITY_ACCELERATION;
         int var14 = A();
         wMem(var13, var14, 47791);
         pc(47794, 2, 19);
         A(mem(IY() + ENTITY_ACTION, 47794));
         pc(47797, 1, 4);
         int var15 = A();
         A(alu("dec", var15));
         pc(47798, 1, 7);
         if(flag(64, true)) {
            tstates(5);
         } else {
            pc(47800, 2, 19);
            int var16 = IY() + ENTITY_ACTION;
            int var17 = A();
            wMem(var16, var17, 47800);
         }

         pc(47803, 2, 10);
         IY(dec16(IY()));
         pc(47805, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(47807, 1, 13);
            A(mem(BALL_OWNER, 47807));
            pc(47810, 1, 4);
            int var18 = A();
            A(alu("rlca", var18));
            pc(47811, 1, 5);
            if(flag(1, false)) {
               tstates(6);
               return;
            }

            pc(47812, 1, 7);
            A(255);
            pc(47814, 1, 13);
            int var19 = A();
            wMem(BALL_OWNER, var19, 47814);
            pc(47817, 1, 4);
            int var20 = A();
            A(alu("inc", var20));
            pc(47818, 1, 13);
            int var21 = A();
            wMem(BALL_SPEED, var21, 47818);
            pc(47821, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $BACE: IY = ENTITIES + (A & 7).
   // Evidencia: 81371 corridas.
   // @abstraccion Jugador
   public void entityIndexToIY() {
      pc(47822, 1, 7);
      int var1 = A();
      A(alu("and", var1, 7));
      pc(47824, 1, 10);
      HL(ENTITIES);
      pc(47827, 1, 4);
      int var2 = L();
      int var3 = A();
      A(alu("add", var3, var2));
      pc(47828, 1, 4);
      L(A());
      pc(47829, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         pc(47831, 1, 4);
         int var4 = H();
         H(alu("inc", var4));
      }

      pc(47832, 1, 11);
      push(HL());
      pc(47833, 2, 14);
      IY(pop());
      pc(47835, 1, 10);
   }

   // $BADC: IX = ENTITIES + (A & 7).
   // Evidencia: 30755 corridas.
   // @abstraccion Jugador
   public void entityIndexToIX() {
      pc(47836, 1, 7);
      int var1 = A();
      A(alu("and", var1, 7));
      pc(47838, 1, 10);
      HL(ENTITIES);
      pc(47841, 1, 4);
      int var2 = L();
      int var3 = A();
      A(alu("add", var3, var2));
      pc(47842, 1, 4);
      L(A());
      pc(47843, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         pc(47845, 1, 4);
         int var4 = H();
         H(alu("inc", var4));
      }

      pc(47846, 1, 11);
      push(HL());
      pc(47847, 2, 14);
      IX(pop());
      pc(47849, 1, 10);
   }

   // $BAEA: calcula las tres cualidades de la entidad IY a partir de la energia de su jugador y de su byte de habilidad: ENTITY_ACCELERATION, ENTITY_TACKLE y ENTITY_SPEED_BANK.
   // Escalon de cansancio = cuantos umbrales (75, 50, 30, 15) quedaron por arriba del byte alto de la energia (0 fresco, 4 agotado). A cada cualidad se le suman 2 bits del byte de habilidad (bits 2-3, 4-5, 6-7), tope 5.
   // Fuera del juego (MATCH_STATE sin bit 7) o con la opcion $7FE9 en 0 el escalon es 0. Evidencia: 165 corridas; tabla $BB6D = 0, 16, 32, 48, 64, 80 y $BB73 = 0, 0x20, 0x40...
   // @abstraccion Plantel
   // @abstraccion Jugador
   public void refreshEntityFitness() {
      pc(47850, 1, 11);
      push(BC());
      pc(47851, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 47851));
      pc(47854, 1, 17);
      push(47857);
      int var1 = SP();
      locatePlayerRecord();
      if(!returned(var1)) {
         pc(47857, 1, 10);
         DE(12);
         pc(47860, 1, 11);
         int var2 = DE();
         int var3 = HL();
         HL(alu("add16", var3, var2));
         pc(47861, 1, 7);
         C(mem(HL(), 47861));
         pc(47862, 1, 13);
         A(mem(FIRST_TEAM_SIDE, 47862));
         pc(47865, 2, 19);
         int var4 = mem(IY() + ENTITY_IDENTITY, 47865);
         int var5 = A();
         A(alu("xor", var5, var4));
         pc(47868, 1, 10);
         if(!flag(128, true)) {
            pc(47871, 1, 7);
            int var22 = A();
            A(alu("add", var22, 139));
         }

         pc(47873, 1, 4);
         E(A());
         pc(47874, 1, 10);
         HL(PLAYER_ENERGY_HIGH);
         pc(47877, 1, 11);
         int var6 = DE();
         int var7 = HL();
         HL(alu("add16", var7, var6));
         pc(47878, 1, 7);
         A(mem(HL(), 47878));
         pc(47879, 1, 10);
         HL(47981);
         pc(47882, 1, 7);
         B(5);

         while(true) {
            pc(47884, 1, 6);
            HL(dec16(HL()));
            pc(47885, 1, 4);
            int var8 = B();
            B(alu("dec", var8));
            pc(47886, 1, 7);
            int var9 = mem(HL(), 47886);
            int var10 = A();
            alu("cp", var10, var9);
            pc(47887, 1, 7);
            if(!flag(1, true)) {
               pc(47889, 1, 17);
               push(47892);
               int var11 = SP();
               nextFitnessStep();
               if(returned(var11)) {
                  return;
               } else {
                  pc(47892, 2, 19);
                  int var12 = IY() + ENTITY_ACCELERATION;
                  int var13 = A();
                  wMem(var12, var13, 47892);
                  pc(47895, 1, 17);
                  push(47898);
                  int var14 = SP();
                  nextFitnessStep();
                  if(returned(var14)) {
                     return;
                  } else {
                     pc(47898, 2, 19);
                     int var15 = IY() + ENTITY_TACKLE;
                     int var16 = A();
                     wMem(var15, var16, 47898);
                     pc(47901, 1, 17);
                     push(47904);
                     int var17 = SP();
                     nextFitnessStep();
                     if(returned(var17)) {
                        return;
                     } else {
                        pc(47904, 1, 10);
                        DE(6);
                        pc(47907, 1, 11);
                        int var18 = DE();
                        int var19 = HL();
                        HL(alu("add16", var19, var18));
                        pc(47908, 1, 7);
                        A(mem(HL(), 47908));
                        pc(47909, 2, 19);
                        int var20 = IY() + ENTITY_SPEED_BANK;
                        int var21 = A();
                        wMem(var20, var21, 47909);
                        pc(47912, 1, 10);
                        BC(pop());
                        pc(47913, 1, 10);
                        return;
                     }
                  }
               }
            }

            tstates(5);
         }
      }
   }

   // $BB2A: HL = PLAYER_RECORDS + 13 * indice, con indice = numero del jugador para el equipo de $9283 y numero + 11 para el otro (A = identidad).
   // Cada registro tiene 12 caracteres de nombre y un byte de habilidad; el registro 0 de cada equipo es el nombre del equipo ("SOUTHAMPTON", "LIVERPOOL" en la imagen).
   // @abstraccion Plantel
   public void locatePlayerRecord() {
      pc(47914, 1, 4);
      L(A());
      pc(47915, 1, 13);
      A(mem(FIRST_TEAM_SIDE, 47915));
      pc(47918, 1, 4);
      int var1 = L();
      int var2 = A();
      A(alu("xor", var2, var1));
      pc(47919, 1, 10);
      if(!flag(128, true)) {
         pc(47922, 1, 7);
         int var15 = A();
         A(alu("add", var15, 139));
      }

      pc(47924, 1, 4);
      L(A());
      pc(47925, 1, 7);
      H(0);
      pc(47927, 1, 11);
      push(HL());
      pc(47928, 1, 11);
      int var3 = HL();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(47929, 1, 11);
      push(HL());
      pc(47930, 1, 11);
      int var5 = HL();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(47931, 1, 10);
      DE(pop());
      pc(47932, 1, 11);
      int var7 = DE();
      int var8 = HL();
      HL(alu("add16", var8, var7));
      pc(47933, 1, 11);
      int var9 = HL();
      int var10 = HL();
      HL(alu("add16", var10, var9));
      pc(47934, 1, 10);
      DE(pop());
      pc(47935, 1, 11);
      int var11 = DE();
      int var12 = HL();
      HL(alu("add16", var12, var11));
      pc(47936, 1, 10);
      DE(PLAYER_RECORDS);
      pc(47939, 1, 11);
      int var13 = DE();
      int var14 = HL();
      HL(alu("add16", var14, var13));
      pc(47940, 1, 10);
   }

   // $BB45: toma los 2 bits siguientes del byte de habilidad (C), les suma el escalon de cansancio (B), tope 5, y devuelve A = $BB6D[escalon].
   // @abstraccion Plantel
   public void nextFitnessStep() {
      pc(47941, 2, 8);
      int var1 = C();
      C(alu("srl", var1));
      pc(47943, 2, 8);
      int var2 = C();
      C(alu("srl", var2));
      pc(47945, 1, 4);
      A(C());
      pc(47946, 1, 7);
      int var3 = A();
      A(alu("and", var3, 3));
      pc(47948, 1, 4);
      int var4 = B();
      int var5 = A();
      A(alu("add", var5, var4));
      pc(47949, 1, 7);
      int var6 = A();
      alu("cp", var6, 6);
      pc(47951, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         pc(47953, 1, 7);
         A(5);
      }

      pc(47955, 1, 4);
      E(A());
      pc(47956, 1, 13);
      A(mem(MATCH_STATE, 47956));
      pc(47959, 1, 4);
      int var7 = A();
      A(alu("rlca", var7));
      pc(47960, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         pc(47962, 1, 4);
         E(D());
      }

      pc(47963, 1, 13);
      A(mem(OPTION_INDIVIDUAL_SKILLS, 47963));
      pc(47966, 1, 4);
      int var8 = A();
      int var9 = A();
      A(alu("and", var9, var8));
      pc(47967, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         pc(47969, 1, 4);
         E(A());
      }

      pc(47970, 1, 10);
      HL(47981);
      pc(47973, 1, 11);
      int var10 = DE();
      int var11 = HL();
      HL(alu("add16", var11, var10));
      pc(47974, 1, 7);
      A(mem(HL(), 47974));
      pc(47975, 1, 10);
   }

   // $BB79: resta ENERGY_DRAIN a la energia de 16 bits del jugador de identidad A (byte alto en PLAYER_ENERGY_HIGH + indice, bajo en PLAYER_ENERGY_LOW + indice), piso 0. Conserva A.
   // Evidencia: 248 corridas; lo llaman la disputa (Player.challenge) y drainAllPlayersEveryHalfMinute.
   // @abstraccion Plantel
   public void drainPlayerEnergy() {
      pc(47993, 1, 11);
      push(AF());
      pc(47994, 1, 4);
      E(A());
      pc(47995, 1, 13);
      A(mem(FIRST_TEAM_SIDE, 47995));
      pc(47998, 1, 4);
      int var1 = E();
      int var2 = A();
      A(alu("xor", var2, var1));
      pc(47999, 1, 10);
      if(!flag(128, true)) {
         pc(48002, 1, 7);
         int var13 = A();
         A(alu("add", var13, 139));
      }

      pc(48004, 1, 4);
      E(A());
      pc(48005, 1, 7);
      D(0);
      pc(48007, 1, 10);
      HL(PLAYER_ENERGY_LOW);
      pc(48010, 1, 11);
      int var3 = DE();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(48011, 1, 7);
      A(mem(HL(), 48011));
      pc(48012, 1, 11);
      push(HL());
      pc(48013, 1, 10);
      HL(PLAYER_ENERGY_HIGH);
      pc(48016, 1, 11);
      int var5 = DE();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(48017, 1, 7);
      D(mem(HL(), 48017));
      pc(48018, 1, 4);
      E(A());
      pc(48019, 1, 11);
      push(HL());
      pc(48020, 1, 4);
      exHLDE();
      pc(48021, 1, 4);
      int var7 = A();
      int var8 = A();
      A(alu("and", var8, var7));
      pc(48022, 2, 20);
      DE(mem16(ENERGY_DRAIN, 48022));
      pc(48026, 2, 15);
      int var9 = DE();
      int var10 = HL();
      HL(alu("sbc16", var10, var9));
      pc(48028, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         pc(48030, 1, 10);
         HL(0);
      }

      pc(48033, 1, 4);
      exHLDE();
      pc(48034, 1, 10);
      HL(pop());
      pc(48035, 1, 7);
      int var11 = D();
      wMem(HL(), var11, 48035);
      pc(48036, 1, 10);
      HL(pop());
      pc(48037, 1, 7);
      int var12 = E();
      wMem(HL(), var12, 48037);
      pc(48038, 1, 10);
      AF(pop());
      pc(48039, 1, 10);
   }

   // $BBA8: A = direccion de rebote al azar: la opuesta a BALL_DIRECTION mas un desvio de -16 a +24 sacado del registro R.
   // @abstraccion Pelota
   public void randomReboundDirection() {
      while(true) {
         pc(48040, 2, 9);
         A(ldAR());
         pc(48042, 1, 7);
         int var1 = A();
         A(alu("and", var1, 56));
         pc(48044, 1, 7);
         int var2 = A();
         alu("cp", var2, 48);
         pc(48046, 1, 7);
         if(!flag(1, true)) {
            pc(48048, 1, 7);
            int var3 = A();
            A(alu("sub", var3, 16));
            pc(48050, 1, 4);
            E(A());
            pc(48051, 1, 13);
            A(mem(BALL_DIRECTION, 48051));
            pc(48054, 1, 7);
            int var4 = A();
            A(alu("xor", var4, 64));
            pc(48056, 1, 4);
            int var5 = E();
            int var6 = A();
            A(alu("add", var6, var5));
            pc(48057, 1, 7);
            int var7 = A();
            A(alu("and", var7, 120));
            pc(48059, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $BBBC: busca al arquero en pantalla (numero 0) y prueba si la pelota le llega a las manos o al cuerpo. Corre en cada turno con MATCH_STATE 0xC0 y sin BALL_TOUCH_COOLDOWN.
   // Regla: solo ataja con ENTITY_ACTION 2 o mas (en guardia, saltando, volando o agachado). La altura de la pelota sobre el arquero se compara con KEEPER_REACH_HEIGHTS[accion]: arriba del primer valor pasa de largo; entre los dos la alcanzan las manos; abajo, el cuerpo.
   // Manos (testBallWithinKeeperReach, caja de 3 x 4): agachado (10) o ya volando (6 o mas) la agarra siempre; parado, saltando o empezando a volar la agarra o la desvia segun el bit 0 de R. Agarrar = ENTITY_STATE 10, BALL_OWNER = el, MATCH_STATE 0xCA.
   // Desviar: saltando o parado la pelota sube (fase de pique 11) y pierde 16 de velocidad; volando sale a 45 grados y pierde 32. Cuerpo (caja de KEEPER_REACH_BOX): rebote en direccion al azar (randomReboundDirection), 32 menos de velocidad.
   // Evidencia: 9.066 corridas en r4; 418 con el arquero en guardia; 2 agarradas ($BC26, cuadros 18614 y 36542), 3 rebotes en el cuerpo ($BC80).
   // INCIERTO: el desvio con las manos ($BC3F) no corrio en r4.
   // @abstraccion IA.Arquero
   public void keeperTryToSave() {
      match.keeperTriesToSave();
   }

   // $BD9E: clase de altura de la pelota: 0xFF baja (al pie), 1 media, 0 alta. Subiendo (BALL_BOUNCE_PHASE menor que 20): media desde 7, alta desde 15; bajando: media desde 16, alta desde 26.
   // @abstraccion Geometria
   public void classifyBallHeight() {
      label31: {
         label30: {
            pc(48542, 1, 13);
            A(mem(BALL_BOUNCE_PHASE, 48542));
            pc(48545, 1, 7);
            int var1 = A();
            alu("cp", var1, 20);
            pc(48547, 1, 13);
            A(mem(BALL_HEIGHT, 48547));
            pc(48550, 1, 7);
            if(flag(1, true)) {
               tstates(5);
               pc(48562, 1, 7);
               int var10 = A();
               alu("cp", var10, 26);
               pc(48564, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
                  break label30;
               }

               pc(48566, 1, 7);
               int var11 = A();
               alu("cp", var11, 16);
               pc(48568, 1, 7);
               if(!flag(1, true)) {
                  break label31;
               }

               tstates(5);
            } else {
               pc(48552, 1, 7);
               int var2 = A();
               alu("cp", var2, 15);
               pc(48554, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
                  break label30;
               }

               pc(48556, 1, 7);
               int var3 = A();
               alu("cp", var3, 7);
               pc(48558, 1, 7);
               if(!flag(1, true)) {
                  pc(48560, 1, 12);
                  break label31;
               }

               tstates(5);
            }

            pc(48578, 1, 7);
            A(1);
            pc(48580, 1, 4);
            int var6 = A();
            int var7 = A();
            A(alu("and", var7, var6));
            pc(48581, 1, 10);
            return;
         }

         pc(48574, 1, 7);
         A(0);
         pc(48576, 1, 4);
         int var8 = A();
         int var9 = A();
         A(alu("and", var9, var8));
         pc(48577, 1, 10);
         return;
      }

      pc(48570, 1, 7);
      A(255);
      pc(48572, 1, 4);
      int var4 = A();
      int var5 = A();
      A(alu("and", var5, var4));
      pc(48573, 1, 10);
   }

   // $BDC6: escalon de fineDirectionToTarget: compara DELTA_X con HL.
   // @abstraccion Geometria
   public void compareDeltaXWith() {
      pc(48582, 1, 4);
      exHLDE();
      pc(48583, 1, 16);
      HL(mem16(DELTA_X, 48583));
      stepSlopeClass();
      if(!unwinding()) {
         ;
      }
   }

   // $BDCA: A = clase siguiente; si DELTA_X (o 3 x DELTA_X) es menor que DE corta la escalera y busca en la tabla.
   // @abstraccion Geometria
   public void stepSlopeClass() {
      pc(48586, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(48587, 1, 4);
      int var3 = A();
      A(alu("inc", var3));
      pc(48588, 2, 15);
      int var4 = DE();
      int var5 = HL();
      HL(alu("sbc16", var5, var4));
      pc(48590, 1, 5);
      if(flag(1, true)) {
         tstates(6);
         unwind(pop());
      } else {
         pc(48591, 1, 10);
         unwind(48592, "HL");
      }
   }

   // $BDD0: salida de la escalera hacia lookupFineDirection.
   // @abstraccion Geometria
   public void leaveSlopeLadder() {
      pc(48592, 1, 10);
      lookupFineDirection();
   }

   // $BDD3: direccion de POSITION_A a POSITION_B en 16 rumbos (multiplos de 8): compara dy con 3 dx y dx con dy, 2,5 dy y 8 dy, y busca en FINE_DIRECTION_TABLE por clase y cuadrante.
   // La usan las patadas de la computadora y el arquero. directionToTarget da solo 8 rumbos.
   // @abstraccion Geometria
   public void fineDirectionToTarget() {
      int var1 = SP();
      pc(48595, 1, 11);
      push(HL());
      pc(48596, 1, 11);
      push(DE());
      pc(48597, 1, 17);
      push(48600);
      int var3 = SP();
      positionDeltaAndQuadrant();
      if(!returned(var3)) {
         pc(48600, 1, 16);
         HL(mem16(DELTA_X, 48600));
         pc(48603, 2, 20);
         DE(mem16(DELTA_X, 48603));
         pc(48607, 1, 11);
         int var4 = HL();
         int var5 = HL();
         HL(alu("add16", var5, var4));
         pc(48608, 1, 11);
         int var6 = DE();
         int var7 = HL();
         HL(alu("add16", var7, var6));
         pc(48609, 2, 20);
         DE(mem16(DELTA_Y, 48609));
         pc(48613, 1, 7);
         A(255);
         pc(48615, 1, 17);
         push(48618);
         int var8 = SP();
         stepSlopeClass();
         int var2;
         if(unwinding()) {
            var2 = var8 + 2;
            int[] var12 = new int[]{48592};
            if(ownAddress(var1, var2, var12) == 48592) {
               leaveSlopeLadder();
               return;
            }

            int[] var13 = new int[]{48618};
            if(ownAddress(var1, var2, var13) == -1) {
               return;
            }
         } else if(returned(var8)) {
            return;
         }

         testDeltaXBelowDeltaY();
         if(unwinding()) {
            var2 = var1;
            int[] var9 = new int[]{48592};
            if(ownAddress(var1, var1, var9) == 48592) {
               leaveSlopeLadder();
            } else {
               while(true) {
                  int[] var10 = new int[]{48618};
                  if(ownAddress(var1, var2, var10) != 48618) {
                     break;
                  }

                  testDeltaXBelowDeltaY();
                  if(!unwinding()) {
                     break;
                  }

                  var2 = var1;
                  int[] var11 = new int[]{48592};
                  if(ownAddress(var1, var1, var11) == 48592) {
                     leaveSlopeLadder();
                     return;
                  }
               }

            }
         }
      }
   }

   // $BDEA: segundo escalon: dx contra dy.
   // @abstraccion Geometria
   public void testDeltaXBelowDeltaY() {
      int var1 = SP();
      pc(48618, 1, 16);
      HL(mem16(DELTA_Y, 48618));
      pc(48621, 1, 17);
      push(48624);
      int var3 = SP();
      compareDeltaXWith();
      int var2;
      if(unwinding()) {
         var2 = var3 + 2;
         int[] var7 = new int[]{48592};
         if(ownAddress(var1, var2, var7) == 48592) {
            leaveSlopeLadder();
            return;
         }

         int[] var8 = new int[]{48624};
         if(ownAddress(var1, var2, var8) == -1) {
            return;
         }
      } else if(returned(var3)) {
         return;
      }

      testDeltaXBelowSteepSlope();
      if(unwinding()) {
         var2 = var1;
         int[] var4 = new int[]{48592};
         if(ownAddress(var1, var1, var4) == 48592) {
            leaveSlopeLadder();
         } else {
            while(true) {
               int[] var5 = new int[]{48624};
               if(ownAddress(var1, var2, var5) != 48624) {
                  break;
               }

               testDeltaXBelowSteepSlope();
               if(!unwinding()) {
                  break;
               }

               var2 = var1;
               int[] var6 = new int[]{48592};
               if(ownAddress(var1, var1, var6) == 48592) {
                  leaveSlopeLadder();
                  return;
               }
            }

         }
      }
   }

   // $BDF0: tercer escalon: dx contra 2,5 dy.
   // @abstraccion Geometria
   public void testDeltaXBelowSteepSlope() {
      int var1 = SP();
      pc(48624, 1, 4);
      H(D());
      pc(48625, 1, 4);
      L(E());
      pc(48626, 1, 11);
      int var3 = DE();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(48627, 2, 8);
      int var5 = E();
      E(alu("srl", var5));
      pc(48629, 1, 11);
      int var6 = DE();
      int var7 = HL();
      HL(alu("add16", var7, var6));
      pc(48630, 1, 17);
      push(48633);
      int var8 = SP();
      compareDeltaXWith();
      int var2;
      if(unwinding()) {
         var2 = var8 + 2;
         int[] var12 = new int[]{48592};
         if(ownAddress(var1, var2, var12) == 48592) {
            leaveSlopeLadder();
            return;
         }

         int[] var13 = new int[]{48633};
         if(ownAddress(var1, var2, var13) == -1) {
            return;
         }
      } else if(returned(var8)) {
         return;
      }

      testDeltaXBelowFlatSlope();
      if(unwinding()) {
         var2 = var1;
         int[] var9 = new int[]{48592};
         if(ownAddress(var1, var1, var9) == 48592) {
            leaveSlopeLadder();
         } else {
            while(true) {
               int[] var10 = new int[]{48633};
               if(ownAddress(var1, var2, var10) != 48633) {
                  break;
               }

               testDeltaXBelowFlatSlope();
               if(!unwinding()) {
                  break;
               }

               var2 = var1;
               int[] var11 = new int[]{48592};
               if(ownAddress(var1, var1, var11) == 48592) {
                  leaveSlopeLadder();
                  return;
               }
            }

         }
      }
   }

   // $BDF9: cuarto escalon: dx contra 8 dy.
   // @abstraccion Geometria
   public void testDeltaXBelowFlatSlope() {
      int var1 = SP();
      pc(48633, 1, 16);
      HL(mem16(DELTA_Y, 48633));
      pc(48636, 1, 11);
      int var3 = HL();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(48637, 1, 11);
      int var5 = HL();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(48638, 1, 11);
      int var7 = HL();
      int var8 = HL();
      HL(alu("add16", var8, var7));
      pc(48639, 1, 17);
      push(48642);
      int var9 = SP();
      compareDeltaXWith();
      if(unwinding()) {
         int var2 = var9 + 2;
         int[] var10 = new int[]{48592};
         if(ownAddress(var1, var2, var10) == 48592) {
            leaveSlopeLadder();
            return;
         }

         int[] var11 = new int[]{48642};
         if(ownAddress(var1, var2, var11) == -1) {
            return;
         }
      } else if(returned(var9)) {
         return;
      }

      slopeClassHorizontal();
   }

   // $BE02: clase 4: horizontal.
   // @abstraccion Geometria
   public void slopeClassHorizontal() {
      pc(48642, 1, 4);
      int var1 = A();
      A(alu("inc", var1));
      lookupFineDirection();
   }

   // $BE03: FINE_DIRECTION_TABLE[clase x 4 + cuadrante].
   // @abstraccion Geometria
   public void lookupFineDirection() {
      pc(48643, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(48644, 1, 4);
      int var2 = A();
      A(alu("rlca", var2));
      pc(48645, 1, 4);
      E(A());
      pc(48646, 1, 13);
      A(mem(DIRECTION_TO_TARGET, 48646));
      pc(48649, 1, 4);
      int var3 = E();
      int var4 = A();
      A(alu("add", var4, var3));
      pc(48650, 1, 4);
      E(A());
      pc(48651, 1, 7);
      D(0);
      pc(48653, 1, 10);
      HL(FINE_DIRECTION_TABLE);
      pc(48656, 1, 11);
      int var5 = DE();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(48657, 1, 7);
      A(mem(HL(), 48657));
      pc(48658, 1, 10);
      DE(pop());
      pc(48659, 1, 10);
      HL(pop());
      pc(48660, 1, 10);
   }

   // $BE29: POSITION_B = POSITION_A corrida E pasos en la direccion DIRECTION_TO_TARGET.
   // @abstraccion Geometria
   public void projectFromPositionA() {
      pc(48681, 1, 4);
      E(A());
      pc(48682, 1, 13);
      A(mem(POSITION_A + 2, 48682));
      pc(48685, 1, 16);
      HL(mem16(POSITION_A, 48685));
      pc(48688, 1, 13);
      int var1 = A();
      wMem(POSITION_B + 2, var1, 48688);
      pc(48691, 1, 16);
      int var2 = HL();
      wMem16(POSITION_B, var2, 48691);
      pc(48694, 1, 13);
      A(mem(DIRECTION_TO_TARGET, 48694));
      pc(48697, 1, 12);
      projectPositionB();
   }

   // $BE3B: adelanta POSITION_B E pasos (0 a 15) en la direccion en que se mueve la entidad IX: donde va a estar. Tabla LEAD_TABLE (4 filas de Y y 4 de X, por direccion).
   // Es la prediccion que usan el perseguidor (donde va a estar la pelota) y el pase (donde va a estar el companero).
   // @abstraccion Geometria
   public void projectPositionBAlongHeading() {
      pc(48699, 1, 4);
      E(A());
      pc(48700, 2, 19);
      A(mem(IX() + ENTITY_DIRECTION, 48700));
      projectPositionB();
   }

   // $BE3F: lo mismo con la direccion en A.
   // @abstraccion Geometria
   public void projectPositionB() {
      pc(48703, 1, 4);
      C(A());
      pc(48704, 1, 7);
      int var1 = A();
      A(alu("and", var1, 40));
      pc(48706, 1, 7);
      int var2 = A();
      alu("cp", var2, 40);
      pc(48708, 1, 4);
      A(C());
      pc(48709, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         pc(48711, 1, 7);
         int var3 = A();
         A(alu("xor", var3, 16));
      }

      pc(48713, 1, 7);
      int var4 = A();
      A(alu("and", var4, 24));
      pc(48715, 1, 4);
      int var5 = A();
      A(alu("rlca", var5));
      pc(48716, 1, 4);
      int var6 = E();
      int var7 = A();
      A(alu("or", var7, var6));
      pc(48717, 1, 4);
      E(A());
      pc(48718, 1, 7);
      D(0);
      pc(48720, 1, 10);
      HL(LEAD_TABLE);
      pc(48723, 1, 11);
      int var8 = DE();
      int var9 = HL();
      HL(alu("add16", var9, var8));
      pc(48724, 1, 4);
      A(C());
      pc(48725, 1, 7);
      int var10 = A();
      A(alu("sub", var10, 32));
      pc(48727, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         pc(48729, 1, 7);
         int var11 = A();
         alu("cp", var11, 64);
         pc(48731, 1, 13);
         A(mem(POSITION_B + 2, 48731));
         pc(48734, 1, 7);
         if(flag(1, true)) {
            tstates(5);
            pc(48746, 1, 7);
            int var26 = mem(HL(), 48746);
            int var27 = A();
            A(alu("sub", var27, var26));
            pc(48747, 1, 7);
            if(flag(1, true)) {
               tstates(5);
            } else {
               pc(48749, 1, 7);
               A(0);
            }

            pc(48751, 1, 13);
            int var28 = A();
            wMem(POSITION_B + 2, var28, 48751);
         } else {
            pc(48736, 1, 7);
            int var12 = mem(HL(), 48736);
            int var13 = A();
            A(alu("add", var13, var12));
            pc(48737, 1, 7);
            if(flag(1, true)) {
               tstates(5);
            } else {
               pc(48739, 1, 7);
               A(255);
            }

            pc(48741, 1, 13);
            int var14 = A();
            wMem(POSITION_B + 2, var14, 48741);
            pc(48744, 1, 12);
         }
      }

      pc(48754, 1, 4);
      A(C());
      pc(48755, 1, 4);
      int var15 = A();
      int var16 = A();
      A(alu("and", var16, var15));
      pc(48756, 1, 5);
      if(flag(64, false)) {
         tstates(6);
      } else {
         pc(48757, 1, 10);
         DE(64);
         pc(48760, 1, 11);
         int var17 = DE();
         int var18 = HL();
         HL(alu("add16", var18, var17));
         pc(48761, 1, 7);
         int var19 = A();
         alu("cp", var19, 64);
         pc(48763, 1, 7);
         E(mem(HL(), 48763));
         pc(48764, 1, 16);
         HL(mem16(POSITION_B, 48764));
         pc(48767, 1, 5);
         if(flag(64, false)) {
            tstates(6);
         } else {
            pc(48768, 1, 7);
            if(flag(1, true)) {
               tstates(5);
               pc(48775, 2, 15);
               int var23 = DE();
               int var24 = HL();
               HL(alu("sbc16", var24, var23));
               pc(48777, 1, 16);
               int var25 = HL();
               wMem16(POSITION_B, var25, 48777);
               pc(48780, 1, 10);
            } else {
               pc(48770, 1, 11);
               int var20 = DE();
               int var21 = HL();
               HL(alu("add16", var21, var20));
               pc(48771, 1, 16);
               int var22 = HL();
               wMem16(POSITION_B, var22, 48771);
               pc(48774, 1, 10);
            }
         }
      }
   }

   // $BF0D: lee la semifila A del teclado (puerto 0xFE) y la enmascara con E. Z = tecla apretada.
   // Evidencia: el in( y el and; 339 lecturas (325 de la semifila 0x7F, 14 de la 0xFE).
   // @abstraccion Teclado
   public void testKeyRow() {
      pc(48909, 1, 11);
      A(in(A() << 8 | PORT_KEYBOARD, 48909));
      pc(48911, 1, 4);
      int var1 = E();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(48912, 1, 10);
   }

   // $BF11: cuando CLOCK_SECONDS vale 0 o 30 descuenta energia a los 22 jugadores (numeros 10 a 0 de los dos equipos).
   // Evidencia: 250 corridas (una por segundo del reloj). El informe de octubre decia una vez por minuto: son dos.
   // @abstraccion Plantel
   public void drainAllPlayersEveryHalfMinute() {
      pc(48913, 1, 13);
      A(mem(CLOCK_SECONDS, 48913));
      pc(48916, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(48917, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         pc(48919, 1, 7);
         int var3 = A();
         alu("cp", var3, 30);
         pc(48921, 1, 5);
         if(flag(64, true)) {
            tstates(6);
            return;
         }
      }

      pc(48922, 1, 7);
      A(10);

      do {
         pc(48924, 1, 17);
         push(48927);
         int var4 = SP();
         drainPlayerEnergy();
         if(returned(var4)) {
            return;
         }

         pc(48927, 1, 7);
         int var5 = A();
         A(alu("or", var5, 128));
         pc(48929, 1, 17);
         push(48932);
         int var6 = SP();
         drainPlayerEnergy();
         if(returned(var6)) {
            return;
         }

         pc(48932, 1, 7);
         int var7 = A();
         A(alu("and", var7, 127));
         pc(48934, 1, 4);
         int var8 = A();
         A(alu("dec", var8));
         pc(48935, 1, 10);
      } while(flag(128, true));

      pc(48938, 1, 10);
   }

   // $C156: intercambia los dos escudos del marcador con sus buffers: pantalla $4001 con BADGE_LEFT_BUFFER y $4019 con BADGE_RIGHT_BUFFER.
   // Al entrar al partido los pone en pantalla; al salir los devuelve al buffer.
   // INCIERTO: por que es un intercambio y no una copia.
   // @abstraccion Marcador
   public void swapTeamBadges() {
      pc(49494, 1, 10);
      HL(16385);
      pc(49497, 1, 10);
      DE(BADGE_LEFT_BUFFER);
      pc(49500, 1, 17);
      push(49503);
      int var1 = SP();
      swapBadgeBlock();
      if(!returned(var1)) {
         pc(49503, 1, 10);
         HL(16409);
         pc(49506, 1, 10);
         DE(BADGE_RIGHT_BUFFER);
         swapBadgeBlock();
      }
   }

   // $C165: intercambia un bloque de 6 x 2 caracteres (48 x 16 pixeles, 96 bytes) entre la pantalla (HL) y un buffer (DE), por columnas de 8 lineas.
   // El LDI descuenta C ademas del DEC C: por eso C = 16 da 8 lineas.
   // Evidencia: 12 corridas, 96 escrituras de pixel cada una.
   // @abstraccion Marcador
   public void swapBadgeBlock() {
      pc(49509, 1, 7);
      A(2);
      pc(49511, 1, 4);
      exAF(AF());

      label33:
      while(true) {
         pc(49512, 1, 7);
         B(6);

         while(true) {
            pc(49514, 1, 7);
            C(16);
            pc(49516, 1, 11);
            push(HL());

            while(true) {
               pc(49517, 1, 7);
               A(mem(DE(), 49517));
               pc(49518, 2, 16);
               ldi();
               pc(49520, 1, 4);
               int var1 = L();
               L(alu("dec", var1));
               pc(49521, 1, 7);
               int var2 = A();
               wMem(HL(), var2, 49521);
               pc(49522, 1, 17);
               push(49525);
               int var3 = SP();
               nextPixelRow();
               if(returned(var3)) {
                  return;
               }

               pc(49525, 1, 4);
               int var4 = C();
               C(alu("dec", var4));
               pc(49526, 1, 7);
               if(!flag(64, true)) {
                  pc(49528, 1, 10);
                  HL(pop());
                  pc(49529, 1, 4);
                  int var5 = L();
                  L(alu("inc", var5));
                  pc(49530, 1, 8);
                  B(B() - 1 & 255);
                  if(B() == 0) {
                     pc(49532, 1, 4);
                     exAF(AF());
                     pc(49533, 1, 4);
                     int var6 = A();
                     A(alu("dec", var6));
                     pc(49534, 1, 5);
                     if(flag(64, false)) {
                        tstates(6);
                        return;
                     }

                     pc(49535, 1, 4);
                     exAF(AF());
                     pc(49536, 1, 4);
                     A(L());
                     pc(49537, 1, 7);
                     int var7 = A();
                     A(alu("add", var7, 26));
                     pc(49539, 1, 4);
                     L(A());
                     pc(49540, 1, 12);
                     continue label33;
                  }

                  tstates(5);
                  break;
               }

               tstates(5);
            }
         }
      }
   }

   // $C186: escribe en el marcador los nombres de los dos equipos (15 caracteres de $7D80 y $7D8F; a la izquierda en $4048 el del lado que indica $9283, el otro alineado a la derecha desde $4089) y 3 caracteres de $7FEB o $7FEE en $407A.
   // INCIERTO: que son los 3 caracteres de $7FEB/$7FEE.
   // @abstraccion Marcador
   public void drawTeamNames() {
      pc(49542, 1, 10);
      HL(32143);
      pc(49545, 1, 10);
      DE(MATCH_TEAM_NAMES);
      pc(49548, 1, 13);
      A(mem(FIRST_TEAM_SIDE, 49548));
      pc(49551, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(49552, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         pc(49554, 1, 4);
         exHLDE();
      }

      pc(49555, 1, 11);
      push(HL());
      pc(49556, 1, 10);
      HL(16456);
      pc(49559, 1, 7);
      B(15);
      pc(49561, 1, 17);
      push(49564);
      int var2 = SP();
      drawText();
      if(!returned(var2)) {
         pc(49564, 1, 10);
         HL(pop());
         pc(49565, 1, 11);
         push(HL());
         pc(49566, 1, 10);
         DE(15);
         pc(49569, 1, 11);
         int var3 = DE();
         int var4 = HL();
         HL(alu("add16", var4, var3));
         pc(49570, 1, 7);
         A(32);
         pc(49572, 1, 4);
         B(E());
         pc(49573, 1, 6);
         HL(dec16(HL()));

         while(true) {
            pc(49574, 1, 7);
            int var5 = mem(HL(), 49574);
            int var6 = A();
            alu("cp", var6, var5);
            pc(49575, 1, 7);
            if(flag(64, true)) {
               tstates(5);
               break;
            }

            pc(49577, 1, 4);
            int var7 = D();
            D(alu("inc", var7));
            pc(49578, 1, 6);
            HL(dec16(HL()));
            pc(49579, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               break;
            }

            tstates(5);
         }

         pc(49581, 1, 6);
         HL(inc16(HL()));
         pc(49582, 1, 11);
         push(BC());
         pc(49583, 1, 4);
         B(D());
         pc(49584, 1, 4);
         exHLDE();
         pc(49585, 1, 10);
         HL(16521);
         pc(49588, 1, 17);
         push(49591);
         int var8 = SP();
         drawText();
         if(!returned(var8)) {
            pc(49591, 1, 10);
            BC(pop());
            pc(49592, 1, 10);
            DE(pop());
            pc(49593, 1, 17);
            push(49596);
            int var9 = SP();
            drawText();
            if(!returned(var9)) {
               pc(49596, 1, 10);
               HL(16506);
               pc(49599, 1, 7);
               B(3);
               pc(49601, 1, 13);
               A(mem(FIRST_TEAM_SIDE, 49601));
               pc(49604, 1, 4);
               int var10 = A();
               A(alu("rlca", var10));
               pc(49605, 1, 10);
               DE(32747);
               pc(49608, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
                  drawText();
               } else {
                  pc(49610, 1, 10);
                  DE(32750);
                  drawText();
               }
            }
         }
      }
   }

   // $C1CD: escribe B caracteres del texto DE en la direccion de pantalla HL con la fuente de la ROM (ROM_FONT + codigo * 8), 8 lineas por caracter, sin atributos.
   // Evidencia: 7391 corridas, 52888 escrituras; lo usan el marcador, el reloj, los carteles del partido y la pantalla de teclas.
   // @abstraccion Pantalla
   public void drawText() {
      while(true) {
         pc(49613, 1, 4);
         A(B());
         pc(49614, 1, 4);
         int var1 = A();
         int var2 = A();
         A(alu("and", var2, var1));
         pc(49615, 1, 5);
         if(flag(64, false)) {
            tstates(6);
            return;
         }

         pc(49616, 1, 7);
         A(mem(DE(), 49616));
         pc(49617, 1, 11);
         push(DE());
         pc(49618, 1, 11);
         push(HL());
         pc(49619, 1, 4);
         L(A());
         pc(49620, 1, 7);
         H(0);
         pc(49622, 1, 11);
         int var3 = HL();
         int var4 = HL();
         HL(alu("add16", var4, var3));
         pc(49623, 1, 11);
         int var5 = HL();
         int var6 = HL();
         HL(alu("add16", var6, var5));
         pc(49624, 1, 11);
         int var7 = HL();
         int var8 = HL();
         HL(alu("add16", var8, var7));
         pc(49625, 1, 10);
         DE(ROM_FONT);
         pc(49628, 1, 11);
         int var9 = DE();
         int var10 = HL();
         HL(alu("add16", var10, var9));
         pc(49629, 1, 4);
         exHLDE();
         pc(49630, 1, 10);
         HL(pop());
         pc(49631, 1, 11);
         push(HL());
         pc(49632, 1, 7);
         C(8);

         while(true) {
            pc(49634, 1, 7);
            A(mem(DE(), 49634));
            pc(49635, 1, 7);
            int var11 = A();
            wMem(HL(), var11, 49635);
            pc(49636, 1, 6);
            DE(inc16(DE()));
            pc(49637, 1, 17);
            push(49640);
            int var12 = SP();
            nextPixelRow();
            if(returned(var12)) {
               return;
            }

            pc(49640, 1, 4);
            int var13 = C();
            C(alu("dec", var13));
            pc(49641, 1, 7);
            if(!flag(64, true)) {
               pc(49643, 1, 10);
               HL(pop());
               pc(49644, 1, 4);
               int var14 = L();
               L(alu("inc", var14));
               pc(49645, 1, 10);
               DE(pop());
               pc(49646, 1, 6);
               DE(inc16(DE()));
               pc(49647, 1, 4);
               int var15 = B();
               B(alu("dec", var15));
               pc(49648, 1, 12);
               break;
            }

            tstates(5);
         }
      }
   }

   // $C1F2: HL = la misma columna una linea de pixel mas abajo (INC H; al cruzar una fila de caracteres L += 32 y, si no cambia de tercio, H -= 8).
   // @abstraccion Pantalla
   public void nextPixelRow() {
      pc(49650, 1, 4);
      int var1 = H();
      H(alu("inc", var1));
      pc(49651, 1, 4);
      A(H());
      pc(49652, 1, 7);
      int var2 = A();
      A(alu("and", var2, 7));
      pc(49654, 1, 5);
      if(flag(64, true)) {
         tstates(6);
      } else {
         pc(49655, 1, 4);
         A(L());
         pc(49656, 1, 7);
         int var3 = A();
         A(alu("add", var3, 32));
         pc(49658, 1, 4);
         L(A());
         pc(49659, 1, 5);
         if(flag(1, false)) {
            tstates(6);
         } else {
            pc(49660, 1, 4);
            A(H());
            pc(49661, 1, 7);
            int var4 = A();
            A(alu("sub", var4, 8));
            pc(49663, 1, 4);
            H(A());
            pc(49664, 1, 10);
         }
      }
   }

   // $C265: tarea del cartel, sin pausa: busca MATCH_STATE en BANNER_STATES (0xC5, 0xC6, 0xCB, 0xCC, 0xC8, 3, 4).
   // Los 5 primeros tienen un texto de 12 letras en BANNER_MESSAGES: THROW-IN, CORNER, FREE-KICK, PENALTY, GOAL-KICK; 3 y 4 son el gol.
   // @abstraccion Cartel
   public void findBannerForState() {
      pc(49765, 1, 13);
      A(mem(MATCH_STATE, 49765));
      pc(49768, 1, 10);
      HL(BANNER_STATES);
      pc(49771, 1, 7);
      B(7);
   }

   // $C274: sin cartel: BANNER_STATE = 0 y escribe abajo el nombre del jugador que maneja cada humano.
   // @abstraccion Cartel
   public void showControlledPlayerNames() {
      pc(49780, 1, 4);
      A(B());
      pc(49781, 1, 13);
      int var1 = A();
      wMem(BANNER_STATE, var1, 49781);
      pc(49784, 1, 17);
      push(49787);
      int var2 = SP();
      showControlledPlayerName();
      if(!returned(var2)) {
         pc(49787, 1, 7);
         A(1);
         pc(49789, 1, 17);
         push(49792);
         int var3 = SP();
         showControlledPlayerName();
         if(!returned(var3)) {
            pc(49792, 1, 10);
         }
      }
   }

   // $C283: busca la entidad que maneja el humano A (ENTITY_CONTROL con bit 7 y bit 0 = A); si cambio respecto de SHOWN_PLAYER_IDENTITIES dibuja las 12 letras de su nombre (PLAYER_RECORDS) en $47A2 o $47B2.
   // Evidencia: $C2AC escribe SHOWN_PLAYER_IDENTITIES.
   // @abstraccion Cartel
   public void showControlledPlayerName() {
      pc(49795, 1, 13);
      int var1 = A();
      wMem(SCRATCH_VALUE, var1, 49795);
      pc(49798, 2, 14);
      IX(37729);
      pc(49802, 1, 7);
      B(7);
      pc(49804, 1, 4);
      E(A());

      while(true) {
         pc(49805, 2, 19);
         A(mem(IX() + ENTITY_CONTROL, 49805));
         pc(49808, 1, 4);
         int var2 = A();
         int var3 = A();
         A(alu("and", var3, var2));
         pc(49809, 1, 10);
         if(!flag(128, true)) {
            pc(49812, 1, 7);
            int var4 = A();
            A(alu("and", var4, 1));
            pc(49814, 1, 4);
            int var5 = E();
            int var6 = A();
            alu("cp", var6, var5);
            pc(49815, 1, 7);
            if(flag(64, false)) {
               tstates(5);
               pc(49822, 1, 10);
               HL(SHOWN_PLAYER_IDENTITIES);
               pc(49825, 2, 8);
               int var7 = E();
               E(alu("srl", var7));
               pc(49827, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
               } else {
                  pc(49829, 1, 6);
                  HL(inc16(HL()));
                  pc(49830, 1, 4);
                  int var8 = E();
                  E(alu("inc", var8));
               }

               pc(49831, 2, 19);
               A(mem(IX() + ENTITY_IDENTITY, 49831));
               pc(49834, 1, 7);
               int var9 = mem(HL(), 49834);
               int var10 = A();
               alu("cp", var10, var9);
               pc(49835, 1, 5);
               if(flag(64, false)) {
                  tstates(6);
                  return;
               }

               pc(49836, 1, 7);
               int var11 = A();
               wMem(HL(), var11, 49836);
               pc(49837, 2, 19);
               A(mem(IX() + ENTITY_IDENTITY, 49837));
               pc(49840, 1, 17);
               push(49843);
               int var12 = SP();
               locatePlayerRecord();
               if(returned(var12)) {
                  return;
               }

               pc(49843, 1, 4);
               exHLDE();
               pc(49844, 1, 17);
               push(49847);
               int var13 = SP();
               bannerHalfAddress();
               if(returned(var13)) {
                  return;
               }

               pc(49847, 1, 7);
               B(12);
               pc(49849, 1, 10);
               drawText();
               return;
            }
         }

         pc(49817, 2, 10);
         IX(dec16(IX()));
         pc(49819, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(49821, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $C2BC: indice menor que 5: cartel de reanudacion; 5 y 6: cartel de gol.
   // @abstraccion Cartel
   public void testRestartBanner() {
      pc(49852, 1, 4);
      int var1 = B();
      B(alu("dec", var1));
      pc(49853, 1, 4);
      A(B());
      pc(49854, 1, 7);
      int var2 = A();
      alu("cp", var2, 5);
   }

   // $C2C3: arma el mensaje: una flecha "<" o ">" en la punta del lado que saca.
   // @abstraccion Cartel
   public void buildRestartBanner() {
      pc(49859, 1, 4);
      L(A());
      pc(49860, 1, 7);
      H(0);
      pc(49862, 1, 11);
      int var1 = HL();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(49863, 1, 11);
      push(HL());
      pc(49864, 1, 10);
      DE(pop());
      pc(49865, 1, 11);
      int var3 = HL();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(49866, 1, 11);
      int var5 = DE();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(49867, 1, 11);
      int var7 = HL();
      int var8 = HL();
      HL(alu("add16", var8, var7));
      pc(49868, 1, 10);
      DE(BANNER_MESSAGES);
      pc(49871, 1, 11);
      int var9 = DE();
      int var10 = HL();
      HL(alu("add16", var10, var9));
      pc(49872, 1, 10);
      BC(8252);
      pc(49875, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 49875));
      pc(49878, 1, 4);
      int var11 = A();
      A(alu("rlca", var11));
   }

   // $C2D9: flecha a la derecha.
   // @abstraccion Cartel
   public void selectArrowRight() {
      pc(49881, 1, 10);
      BC(15904);
   }

   // $C2DC: escribe la flecha y el espacio en las dos puntas del texto.
   // @abstraccion Cartel
   public void storeBannerArrows() {
      pc(49884, 1, 7);
      int var1 = C();
      wMem(HL(), var1, 49884);
      pc(49885, 1, 11);
      push(HL());
      pc(49886, 1, 10);
      DE(11);
      pc(49889, 1, 11);
      int var2 = DE();
      int var3 = HL();
      HL(alu("add16", var3, var2));
      pc(49890, 1, 7);
      int var4 = B();
      wMem(HL(), var4, 49890);
      pc(49891, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 49891));
      pc(49894, 1, 4);
      E(A());
      pc(49895, 1, 13);
      A(mem(FIRST_TEAM_SIDE, 49895));
      pc(49898, 1, 4);
      int var5 = E();
      int var6 = A();
      A(alu("xor", var6, var5));
      pc(49899, 1, 4);
      int var7 = A();
      A(alu("rlca", var7));
      pc(49900, 1, 7);
      int var8 = A();
      A(alu("and", var8, 1));
      pc(49902, 1, 13);
      int var9 = A();
      wMem(SCRATCH_VALUE, var9, 49902);
      pc(49905, 1, 7);
      int var10 = A();
      A(alu("xor", var10, 1));
      pc(49907, 1, 13);
      int var11 = A();
      wMem(37495, var11, 49907);
      pc(49910, 1, 10);
      DE(SHOWN_PLAYER_IDENTITIES);
      pc(49913, 1, 4);
      int var12 = A();
      A(alu("rrca", var12));
   }

   // $C2FD: BANNER_STATE distinto de 0 = ya se dibujo.
   // @abstraccion Cartel
   public void testBannerAlreadyDrawn() {
      pc(49917, 1, 13);
      A(mem(BANNER_STATE, 49917));
      pc(49920, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $C303: dibuja el mensaje en la mitad del cartel del equipo que saca.
   // @abstraccion Cartel
   public void drawRestartBanner() {
      pc(49923, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
      pc(49924, 1, 7);
      int var2 = A();
      wMem(DE(), var2, 49924);
      pc(49925, 1, 17);
      push(49928);
      int var3 = SP();
      bannerHalfAddress();
      if(!returned(var3)) {
         pc(49928, 1, 10);
         DE(pop());
         pc(49929, 1, 7);
         B(12);
         pc(49931, 1, 17);
         push(49934);
         int var4 = SP();
         drawText();
         if(!returned(var4)) {
            ;
         }
      }
   }

   // $C30E: en la otra mitad sigue el nombre del jugador del otro humano.
   // @abstraccion Cartel
   public void showOtherSidePlayerName() {
      pc(49934, 1, 13);
      A(mem(37495, 49934));
      pc(49937, 1, 17);
      push(49940);
      int var1 = SP();
      showControlledPlayerName();
      if(!returned(var1)) {
         pc(49940, 1, 10);
      }
   }

   // $C317: HL = $47A2 o $47B2: la mitad izquierda o derecha del cartel segun $9276 y FIRST_TEAM_SIDE.
   // @abstraccion Cartel
   public void bannerHalfAddress() {
      pc(49943, 1, 10);
      HL(FIRST_TEAM_SIDE);
      pc(49946, 1, 13);
      A(mem(SCRATCH_VALUE, 49946));
      pc(49949, 1, 4);
      int var1 = A();
      A(alu("rrca", var1));
      pc(49950, 1, 7);
      int var2 = mem(HL(), 49950);
      int var3 = A();
      A(alu("xor", var3, var2));
      pc(49951, 1, 10);
      HL(18338);
      pc(49954, 1, 5);
      if(flag(64, false)) {
         tstates(6);
      } else {
         pc(49955, 1, 7);
         L(178);
         pc(49957, 1, 10);
      }
   }

   // $C326: en pausa: con MATCH_STATE menor que 5 no hay cartel.
   // @abstraccion Cartel
   public void testPausedBanner() {
      pc(49958, 1, 13);
      A(mem(MATCH_STATE, 49958));
      pc(49961, 1, 7);
      int var1 = A();
      alu("cp", var1, 5);
   }

   // $C32E: con el partido en pausa: reinicia el cartel ($92D4, $9258, $9259) y lee Space (semifila 0x7F, bit 0).
   // Con Space apretada el cartel es "WRITTEN BY GRAHAM BLIGHE BSC" ($C13A); si no, "GAME PAUSED" ($C24E) o "EXTRA TIME" ($C39E).
   // INCIERTO: el nombre "banner" para $92D4/$9258/$9259.
   // Evidencia: el in(; 15 lecturas, cuadros 36253-36689; los textos estan en la memoria inicial.
   // @abstraccion Control
   public void resetBannerAndTestSpaceKey() {
      pc(49966, 1, 7);
      A(0);
      pc(49968, 1, 13);
      int var1 = A();
      wMem(BANNER_STATE, var1, 49968);
      pc(49971, 1, 4);
      int var2 = A();
      A(alu("dec", var2));
      pc(49972, 1, 13);
      int var3 = A();
      wMem(SHOWN_PLAYER_IDENTITIES, var3, 49972);
      pc(49975, 1, 13);
      int var4 = A();
      wMem(SHOWN_PLAYER_IDENTITIES + 1, var4, 49975);
      pc(49978, 1, 7);
      E(0);
      pc(49980, 1, 7);
      A(127);
      pc(49982, 1, 11);
      A(in(A() << 8 | PORT_KEYBOARD, 49982));
      pc(49984, 1, 7);
      int var5 = A();
      A(alu("and", var5, 1));
   }

   // $C344: "GAME PAUSED" a la izquierda y a la derecha, o "EXTRA TIME" a la derecha si se juega el alargue.
   // @abstraccion Cartel
   public void drawPausedBanner() {
      pc(49988, 1, 10);
      DE(BANNER_MESSAGES + 60);
      pc(49991, 1, 10);
      HL(18338);
      pc(49994, 1, 7);
      B(16);
      pc(49996, 1, 17);
      push(49999);
      int var1 = SP();
      drawText();
      if(!returned(var1)) {
         pc(49999, 1, 10);
         HL(18354);
         pc(50002, 1, 10);
         DE(BANNER_MESSAGES + 60);
         pc(50005, 1, 13);
         A(mem(EXTRA_TIME, 50005));
         pc(50008, 1, 4);
         int var2 = A();
         int var3 = A();
         A(alu("and", var3, var2));
      }
   }

   // $C35B: texto "EXTRA TIME".
   // @abstraccion Cartel
   public void selectExtraTimeText() {
      pc(50011, 1, 10);
      DE(50078);
   }

   // $C362: gol en contra: el texto sigue con " AN OWN GOAL".
   // INCIERTO: no corrio en r4.
   // @abstraccion Cartel
   public void appendOwnGoalText() {
      pc(50018, 1, 10);
      BC(24);
      pc(50021, 2, 21);
      ldir(50021);
   }

   // $C367: dibuja las 31 letras de BANNER_TEXT en $47A1.
   // @abstraccion Cartel
   public void drawGoalBanner() {
      pc(50023, 1, 10);
      HL(18337);
      pc(50026, 1, 10);
      DE(BANNER_TEXT);
      pc(50029, 1, 7);
      B(31);
   }

   // $C36F: drawText y vuelta al planificador.
   // @abstraccion Cartel
   public void drawBannerAndReturn() {
      pc(50031, 1, 17);
      push(50034);
      int var1 = SP();
      drawText();
      if(!returned(var1)) {
         pc(50034, 1, 10);
      }
   }

   // $C375: pausa mas Space: "WRITTEN BY GRAHAM BLIGHE BSC".
   // Evidencia: 9 corridas (cuadros 36253 a 36689).
   // @abstraccion Cartel
   public void drawAuthorCredit() {
      pc(50037, 1, 10);
      DE(49466);
      pc(50040, 1, 7);
      B(28);
      pc(50042, 1, 10);
      HL(18338);
      pc(50045, 1, 12);
   }

   // $C3AA: gol: el cartel se arma una sola vez (bit 7 de BANNER_STATE).
   // @abstraccion Cartel
   public void testGoalBannerDrawn() {
      pc(50090, 1, 13);
      A(mem(BANNER_STATE, 50090));
      pc(50093, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
   }

   // $C3B1: cartel de gol: copia el nombre del que pateo ultimo (LAST_KICKER_IDENTITY) a BANNER_TEXT y le agrega " SCORES".
   // Evidencia: 3 corridas hasta el final ($C3F6, cuadros 11781 a 16491).
   // @abstraccion Cartel
   public void buildGoalBanner() {
      pc(50097, 1, 7);
      A(255);
      pc(50099, 1, 13);
      int var1 = A();
      wMem(BANNER_STATE, var1, 50099);
      pc(50102, 1, 13);
      int var2 = A();
      wMem(SHOWN_PLAYER_IDENTITIES, var2, 50102);
      pc(50105, 1, 13);
      int var3 = A();
      wMem(SHOWN_PLAYER_IDENTITIES + 1, var3, 50105);
      pc(50108, 1, 13);
      A(mem(LAST_KICKER_IDENTITY, 50108));
      pc(50111, 1, 17);
      push(50114);
      int var4 = SP();
      locatePlayerRecord();
      if(!returned(var4)) {
         pc(50114, 1, 10);
         DE(BANNER_TEXT);
         pc(50117, 1, 10);
         BC(255);
      }
   }

   // $C3C8: bucle: copia las 12 letras y recuerda la ultima que no es espacio.
   // @abstraccion Cartel
   public void copyScorerNameChar() {
      pc(50120, 1, 7);
      A(mem(HL(), 50120));
      pc(50121, 1, 7);
      int var1 = A();
      alu("cp", var1, 32);
   }

   // $C3CE: guarda la letra.
   // @abstraccion Cartel
   public void storeScorerNameChar() {
      pc(50126, 1, 7);
      int var1 = A();
      wMem(DE(), var1, 50126);
      pc(50127, 1, 6);
      HL(inc16(HL()));
      pc(50128, 1, 6);
      DE(inc16(DE()));
      pc(50129, 1, 4);
      int var2 = B();
      B(alu("inc", var2));
      pc(50130, 1, 4);
      A(B());
      pc(50131, 1, 7);
      int var3 = A();
      alu("cp", var3, 12);
   }

   // $C3D7: agrega " SCORES" despues del nombre; despues decide si fue en contra.
   // @abstraccion Cartel
   public void appendScoresText() {
      pc(50135, 1, 4);
      int var1 = C();
      C(alu("inc", var1));
      pc(50136, 1, 7);
      B(0);
      pc(50138, 1, 10);
      HL(BANNER_TEXT);
      pc(50141, 1, 11);
      int var2 = BC();
      int var3 = HL();
      HL(alu("add16", var3, var2));
      pc(50142, 1, 4);
      exHLDE();
      pc(50143, 1, 10);
      HL(50047);
      pc(50146, 1, 11);
      push(BC());
      pc(50147, 1, 7);
      C(7);
      pc(50149, 2, 21);
      ldir(50149);
      pc(50151, 1, 10);
      BC(pop());
      pc(50152, 1, 13);
      A(mem(37454, 50152));
      pc(50155, 1, 7);
      int var4 = A();
      alu("cp", var4, 1);
      pc(50157, 1, 13);
      A(mem(LAST_KICKER_IDENTITY, 50157));
      pc(50160, 1, 4);
      B(A());
      pc(50161, 1, 4);
      int var5 = A();
      A(alu("rra", var5));
      pc(50162, 1, 4);
      int var6 = B();
      int var7 = A();
      A(alu("xor", var7, var6));
   }

   // $C3F6: gol a favor: "!" y espacios hasta el final.
   // @abstraccion Cartel
   public void finishGoalBanner() {
      pc(50166, 1, 7);
      A(33);
      pc(50168, 1, 7);
      int var1 = A();
      wMem(DE(), var1, 50168);
      pc(50169, 1, 7);
      A(23);
      pc(50171, 1, 4);
      int var2 = C();
      int var3 = A();
      A(alu("sub", var3, var2));
      pc(50172, 1, 4);
      B(A());
      pc(50173, 1, 7);
      A(32);
   }

   // $C403: PLAYER_GOALS[jugador]++: la cuenta de goles por jugador que el menu muestra despues.
   // Evidencia: 3 corridas; $C418 suma en los cuadros 11781, 14306 y 16491 (el cuarto gol de r4, en el 55103, quedo sin anotar porque se abandono 7 cuadros despues).
   // @abstraccion Cartel
   // @abstraccion Plantel
   public void creditGoalToPlayer() {
      pc(50179, 1, 13);
      A(mem(LAST_KICKER_IDENTITY, 50179));
      pc(50182, 1, 4);
      B(A());
      pc(50183, 1, 13);
      A(mem(FIRST_TEAM_SIDE, 50183));
      pc(50186, 1, 4);
      int var1 = B();
      int var2 = A();
      A(alu("xor", var2, var1));
   }

   // $C410: INC del byte de PLAYER_GOALS.
   // @abstraccion Plantel
   public void incrementPlayerGoals() {
      pc(50192, 1, 7);
      int var1 = A();
      A(alu("add", var1, 158));
      pc(50194, 1, 4);
      L(A());
      pc(50195, 1, 7);
      A(0);
      pc(50197, 1, 7);
      int var2 = A();
      A(alu("adc", var2, 127));
      pc(50199, 1, 4);
      H(A());
      pc(50200, 1, 11);
      int var3 = mem(HL(), 50200);
      int var4 = alu("inc", var3);
      wMem(HL(), var4, 50200);
      pc(50201, 1, 10);
   }

   // $C422: tarea del jugador en turno, primer paso: en juego (MATCH_STATE 0xC0) y sin enfriamiento de toque corre la rutina del arquero ($BBBC).
   // @abstraccion Arbitro
   // @abstraccion IA
   public void testKeeperWhileInPlay() {
      pc(50210, 1, 13);
      A(mem(MATCH_STATE, 50210));
      pc(50213, 1, 7);
      int var1 = A();
      alu("cp", var1, 192);
      pc(50215, 1, 10);
      if(flag(64, false)) {
         tstates(7);
         push(50218);
         int var2 = SP();
         keeperTryToSave();
         if(returned(var2)) {
            return;
         }
      }

   }

   // $C42A: ATTACKING_SIDE = lado del ultimo que toco la pelota.
   // @abstraccion Arbitro
   public void loadLastTouchSide() {
      pc(50218, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 50218));
      pc(50221, 1, 7);
      int var1 = A();
      A(alu("and", var1, 128));
      pc(50223, 1, 13);
      int var2 = A();
      wMem(ATTACKING_SIDE, var2, 50223);
      pc(50226, 1, 13);
      A(mem(ROLES_STALE, 50226));
      pc(50229, 1, 4);
      int var3 = A();
      int var4 = A();
      A(alu("and", var4, var3));
   }

   // $C438: el arbitro mira la pelota 1 de cada 8 ticks, salvo pedido ($929F) o pelota recien salida.
   // @abstraccion Arbitro
   public void testRefereeTick() {
      pc(50232, 1, 13);
      A(mem(TICKS, 50232));
      pc(50235, 1, 7);
      int var1 = A();
      A(alu("and", var1, 7));
   }

   // $C43F: con BALL_OUT sin bit 7 saltea al jugador en turno ($C673).
   // @abstraccion Arbitro
   public void testBallJustOut() {
      pc(50239, 1, 13);
      A(mem(BALL_OUT, 50239));
      pc(50242, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
   }

   // $C446: deja ENTITY_STATE solo a quien tiene el rol de la reanudacion en curso (MATCH_STATE & 15) o el estado 1; el resto vuelve a 0.
   // @abstraccion Arbitro
   public void clearStaleRestartRoles() {
      pc(50246, 1, 7);
      A(0);
      pc(50248, 1, 13);
      int var1 = A();
      wMem(ROLES_STALE, var1, 50248);
      pc(50251, 1, 13);
      A(mem(MATCH_STATE, 50251));
      pc(50254, 1, 7);
      int var2 = A();
      A(alu("and", var2, 15));
      pc(50256, 1, 10);
      HL(37692);
      pc(50259, 1, 7);
      B(7);
      pc(50261, 1, 7);
      D(0);
   }

   // $C466: en juego: borra $938E-$9394 (un byte por entidad).
   // INCIERTO: ese arreglo (IY + 51): parece "ya llego a su destino".
   // @abstraccion Arbitro
   public void clearRunTargets() {
      pc(50278, 1, 7);
      B(7);
      pc(50280, 1, 10);
      HL(37780);
   }

   // $C46F: BALL_OUT: bit 7 = recien salio (decideRestart); 0x7F = salida atendida, se revisa otra vez despues de 10 pasadas (OUT_RECHECK_COUNTDOWN); 0 = adentro.
   // @abstraccion Arbitro
   public void testBallOutFlags() {
      pc(50287, 1, 13);
      A(mem(BALL_OUT, 50287));
      pc(50290, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
   }

   // $C478: OUT_RECHECK_COUNTDOWN--; al llegar a 0 vuelve a examinar la salida.
   // @abstraccion Arbitro
   public void countOutRecheck() {
      pc(50296, 1, 13);
      A(mem(OUT_RECHECK_COUNTDOWN, 50296));
      pc(50299, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
      pc(50300, 1, 13);
      int var2 = A();
      wMem(OUT_RECHECK_COUNTDOWN, var2, 50300);
   }

   // $C483: pelota adentro: OUT_RECHECK_COUNTDOWN = 10.
   // @abstraccion Arbitro
   public void resetOutRecheck() {
      pc(50307, 1, 7);
      A(10);
      pc(50309, 1, 13);
      int var1 = A();
      wMem(OUT_RECHECK_COUNTDOWN, var1, 50309);
   }

   // $C48B: la pelota salio: elige la reanudacion por donde salio y quien la toco ultimo. BALL_OUT 0x81 = falta (awardFoul).
   // BALL_OUT_Y fuera de 65 a 165 = lateral; entre los palos (94 a 128) y baja = gol, lo cobra refereeStep; por el fondo: corner si la toco ultimo el que defiende ese arco, saque de arco si fue el que ataca.
   // @abstraccion Arbitro
   public void decideRestart() {
      pc(50315, 1, 13);
      A(mem(BALL_OUT, 50315));
      pc(50318, 1, 7);
      int var1 = A();
      alu("cp", var1, 129);
   }

   // $C493: BALL_OUT_Y menor que 65 o desde 166: lateral.
   // @abstraccion Arbitro
   public void testOutOverTouchline() {
      pc(50323, 1, 13);
      A(mem(BALL_OUT_Y, 50323));
      pc(50326, 1, 7);
      int var1 = A();
      alu("cp", var1, 65);
   }

   // $C4A8: entre los palos: con altura menor que 30 es gol.
   // @abstraccion Arbitro
   public void testOutThroughGoalMouth() {
      pc(50344, 1, 13);
      A(mem(BALL_OUT_HEIGHT, 50344));
      pc(50347, 1, 7);
      int var1 = A();
      alu("cp", var1, 30);
   }

   // $C4AF: si OUT_RECHECK_COUNTDOWN no es 0 el gol es de refereeStep; si no, se trata como salida por el fondo.
   // @abstraccion Arbitro
   public void testGoalAlreadyCounted() {
      pc(50351, 1, 13);
      A(mem(OUT_RECHECK_COUNTDOWN, 50351));
      pc(50354, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $C4B6: salida por el fondo: cruza el lado del ultimo toque con el fondo por donde salio (byte alto de BALL_OUT_X).
   // @abstraccion Arbitro
   public void testLastTouchSideAtGoalLine() {
      pc(50358, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 50358));
      pc(50361, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
   }

   // $C4BC: ultimo toque del lado 0x80.
   // @abstraccion Arbitro
   public void testRightEndForSideB() {
      pc(50364, 1, 13);
      A(mem(BALL_OUT_X + 1, 50364));
      pc(50367, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $C4C4: ultimo toque del lado 0.
   // @abstraccion Arbitro
   public void testRightEndForSideA() {
      pc(50372, 1, 13);
      A(mem(BALL_OUT_X + 1, 50372));
      pc(50375, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $C4CA: saque de arco: arranca el temporizador y busca al arquero (numero 0) entre las 7 entidades; si no esta en pantalla prueba otra vez en la pasada siguiente.
   // Confirma que el arquero es el numero 0 de cada equipo (identidad & 0x7F = 0).
   // INCIERTO: no corrio en r4.
   // @abstraccion Arbitro
   public void awardGoalKick() {
      pc(50378, 1, 17);
      push(50381);
      int var1 = SP();
      startTimer();
      if(!returned(var1)) {
         pc(50381, 2, 14);
         IY(37729);
         pc(50385, 1, 7);
         B(7);
      }
   }

   // $C4D3: bucle: identidad & 0x7F = 0.
   // @abstraccion Arbitro
   public void findKeeperEntity() {
      pc(50387, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 50387));
      pc(50390, 1, 7);
      int var1 = A();
      A(alu("and", var1, 127));
   }

   // $C4E1: ENTITY_STATE del arquero = 8, posicion de la pelota para el saque desde la tabla $CC7E (X y Y por lado y mitad) y MATCH_STATE = 0xC8.
   // INCIERTO: no corrio en r4.
   // @abstraccion Arbitro
   public void placeGoalKick() {
      pc(50401, 2, 19);
      wMem(IY() + ENTITY_STATE, 8, 50401);
      pc(50405, 1, 17);
      push(50408);
      int var1 = SP();
      restartQuadrant();
      if(!returned(var1)) {
         pc(50408, 1, 10);
         HL(52350);
         pc(50411, 1, 11);
         int var2 = DE();
         int var3 = HL();
         HL(alu("add16", var3, var2));
         pc(50412, 1, 7);
         E(4);
         pc(50414, 1, 7);
         C(mem(HL(), 50414));
         pc(50415, 1, 11);
         int var4 = DE();
         int var5 = HL();
         HL(alu("add16", var5, var4));
         pc(50416, 1, 7);
         B(mem(HL(), 50416));
         pc(50417, 1, 11);
         int var6 = DE();
         int var7 = HL();
         HL(alu("add16", var7, var6));
         pc(50418, 1, 7);
         A(mem(HL(), 50418));
         pc(50419, 2, 20);
         int var8 = BC();
         wMem16(BALL_OUT_X, var8, 50419);
         pc(50423, 1, 13);
         int var9 = A();
         wMem(BALL_OUT_Y, var9, 50423);
         pc(50426, 1, 7);
         A(200);
         pc(50428, 1, 13);
         int var10 = A();
         wMem(MATCH_STATE, var10, 50428);
         pc(50431, 1, 12);
      }
   }

   // $C501: corner: elige la esquina por la mitad de arriba o de abajo (BALL_OUT_Y menor que 114) y por el fondo.
   // Evidencia: 1 corrida (cuadro 52440).
   // @abstraccion Arbitro
   public void awardCorner() {
      pc(50433, 1, 13);
      A(mem(BALL_OUT_Y, 50433));
      pc(50436, 1, 7);
      int var1 = A();
      alu("cp", var1, 114);
   }

   // $C508: esquina de arriba: X baja 0x3D o 0x27, direccion de apuntado 0x40.
   // @abstraccion Arbitro
   public void selectTopCorner() {
      pc(50440, 1, 10);
      BC(15680);
      pc(50443, 1, 13);
      A(mem(BALL_OUT_X + 1, 50443));
      pc(50446, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $C515: esquina de abajo: X baja 0x0B o 0x59, direccion de apuntado 0x10 o 0x70.
   // @abstraccion Arbitro
   public void selectBottomCorner() {
      pc(50453, 1, 10);
      BC(2832);
      pc(50456, 1, 13);
      A(mem(BALL_OUT_X + 1, 50456));
      pc(50459, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $C51E: esquina de abajo a la derecha.
   // @abstraccion Arbitro
   public void selectBottomRightCorner() {
      pc(50462, 1, 10);
      BC(22896);
   }

   // $C521: BALL_OUT_X (byte bajo) = la esquina, CORNER_AIM_DIRECTION = la direccion, temporizador y MATCH_STATE = 0xC6.
   // @abstraccion Arbitro
   public void storeCornerSpot() {
      pc(50465, 1, 4);
      A(B());
      pc(50466, 1, 13);
      int var1 = A();
      wMem(BALL_OUT_X, var1, 50466);
      pc(50469, 1, 4);
      A(C());
      pc(50470, 1, 13);
      int var2 = A();
      wMem(CORNER_AIM_DIRECTION, var2, 50470);
      pc(50473, 1, 17);
      push(50476);
      int var3 = SP();
      startTimer();
      if(!returned(var3)) {
         pc(50476, 1, 7);
         A(198);
         pc(50478, 1, 12);
      }
   }

   // $C532: MATCH_STATE = 0xC5 (lateral) o 0xC6 (corner); BALL_OUT_Y pasa a la linea: 64 arriba o 167 abajo.
   // Evidencia: $C532 escribe 0xC5 en el cuadro 50397 y 0xC6 en el 52440.
   // @abstraccion Arbitro
   public void storeRestartState() {
      pc(50482, 1, 13);
      int var1 = A();
      wMem(MATCH_STATE, var1, 50482);
      pc(50485, 1, 13);
      A(mem(BALL_OUT_Y, 50485));
      pc(50488, 1, 7);
      int var2 = A();
      alu("cp", var2, 114);
      pc(50490, 1, 7);
      A(64);
   }

   // $C540: guarda BALL_OUT_Y.
   // @abstraccion Arbitro
   public void storeRestartLineY() {
      pc(50496, 1, 13);
      int var1 = A();
      wMem(BALL_OUT_Y, var1, 50496);
      pc(50499, 1, 17);
      push(50502);
      int var2 = SP();
      pickRandomReceiverSlot();
      if(!returned(var2)) {
         ;
      }
   }

   // $C546: elige quien saca: la primera entidad del equipo contrario al ultimo toque, que no sea el arquero ni la maneje un humano.
   // @abstraccion Arbitro
   public void findRestartTaker() {
      pc(50502, 2, 14);
      IY(37729);
      pc(50506, 1, 7);
      B(7);
   }

   // $C54C: bucle de findRestartTaker.
   // @abstraccion Arbitro
   public void testRestartTakerCandidate() {
      pc(50508, 1, 13);
      A(mem(ATTACKING_SIDE, 50508));
      pc(50511, 2, 19);
      int var1 = mem(IY() + ENTITY_IDENTITY, 50511);
      int var2 = A();
      A(alu("xor", var2, var1));
   }

   // $C559: ENTITY_CONTROL = 0.
   // @abstraccion Arbitro
   public void testCandidateNotHuman() {
      pc(50521, 2, 19);
      A(mem(IY() + ENTITY_CONTROL, 50521));
      pc(50524, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $C566: ENTITY_STATE del elegido = MATCH_STATE & 15 (5 lateral, 6 corner, 11 tiro libre, 12 penal); BALL_PLACED = 0 y RESTART_KICK_READY = 0.
   // @abstraccion Arbitro
   public void assignRestartRole() {
      pc(50534, 1, 13);
      A(mem(MATCH_STATE, 50534));
      pc(50537, 1, 7);
      int var1 = A();
      A(alu("and", var1, 15));
      pc(50539, 2, 19);
      int var2 = IY() + ENTITY_STATE;
      int var3 = A();
      wMem(var2, var3, 50539);
      pc(50542, 1, 7);
      A(0);
      pc(50544, 1, 13);
      int var4 = A();
      wMem(BALL_PLACED, var4, 50544);
      pc(50547, 1, 13);
      int var5 = A();
      wMem(RESTART_KICK_READY, var5, 50547);
   }

   // $C576: LAST_TOUCH_IDENTITY ^= 0x90: desde aca "el ultimo toque" es del equipo que saca; silbato y pelota suelta y quieta.
   // @abstraccion Arbitro
   public void handBallToOtherTeam() {
      pc(50550, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 50550));
      pc(50553, 1, 7);
      int var1 = A();
      A(alu("xor", var1, 144));
      pc(50555, 1, 13);
      int var2 = A();
      wMem(LAST_TOUCH_IDENTITY, var2, 50555);
      pc(50558, 1, 7);
      int var3 = A();
      A(alu("and", var3, 128));
      pc(50560, 1, 13);
      int var4 = A();
      wMem(ATTACKING_SIDE, var4, 50560);
      pc(50563, 1, 7);
      A(1);
      pc(50565, 1, 13);
      int var5 = A();
      wMem(SOUND_TRIGGERS, var5, 50565);
      pc(50568, 1, 13);
      A(mem(BALL_OWNER, 50568));
      pc(50571, 1, 4);
      int var6 = A();
      A(alu("rlca", var6));
   }

   // $C58E: BALL_OWNER = 0xFF, BALL_SPEED = 0.
   // @abstraccion Arbitro
   public void freeBallForRestart() {
      pc(50574, 1, 7);
      A(255);
      pc(50576, 1, 13);
      int var1 = A();
      wMem(BALL_OWNER, var1, 50576);
      pc(50579, 1, 4);
      int var2 = A();
      A(alu("inc", var2));
      pc(50580, 1, 13);
      int var3 = A();
      wMem(BALL_SPEED, var3, 50580);
   }

   // $C59A: falta (BALL_OUT 0x81): dentro del area del que la cometio es penal; si no, tiro libre.
   // INCIERTO: no corrio en r4 (ver markFoulAtBall).
   // @abstraccion Arbitro
   public void awardFoul() {
      pc(50586, 1, 17);
      startTimer();
      pc(50589, 2, 14);
      IY(37730);
      pc(50593, 1, 17);
      testInsidePenaltyArea();
   }

   // $C5A6: el penal solo vale si la falta es del equipo que defiende ese fondo.
   // @abstraccion Arbitro
   public void testFoulByDefendingSide() {
      pc(50598, 1, 13);
      A(mem(BALL_OUT_X + 1, 50598));
      pc(50601, 1, 7);
      int var1 = A();
      alu("cp", var1, 1);
      pc(50603, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 50603));
      pc(50606, 1, 4);
      E(A());
      pc(50607, 1, 4);
      int var2 = A();
      A(alu("rra", var2));
      pc(50608, 1, 4);
      int var3 = E();
      int var4 = A();
      A(alu("xor", var4, var3));
   }

   // $C5B4: busca hacia atras una entidad del equipo favorecido con control humano o activo.
   // INCIERTO: no corrio.
   // @abstraccion Arbitro
   public void findPenaltyTaker() {
      pc(50612, 2, 14);
      IY(37730);
   }

   // $C5B8: bucle: equipo.
   // @abstraccion Arbitro
   public void testPenaltyTakerCandidate() {
      pc(50616, 2, 10);
      IY(dec16(IY()));
      pc(50618, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 50618));
      pc(50621, 2, 19);
      int var1 = mem(IY() + ENTITY_IDENTITY, 50621);
      int var2 = A();
      A(alu("xor", var2, var1));
   }

   // $C5C3: bucle: ENTITY_CONTROL con bit 6 o 7.
   // @abstraccion Arbitro
   public void testPenaltyTakerControlled() {
      pc(50627, 2, 19);
      A(mem(IY() + ENTITY_CONTROL, 50627));
      pc(50630, 1, 7);
      int var1 = A();
      A(alu("and", var1, 192));
   }

   // $C5CA: MATCH_STATE = 0xCC, BALL_OUT_Y = 111 y X = 528 o 84 (los puntos del penal).
   // INCIERTO: no corrio en r4.
   // @abstraccion Arbitro
   public void awardPenalty() {
      pc(50634, 1, 7);
      A(204);
      pc(50636, 1, 13);
      int var1 = A();
      wMem(MATCH_STATE, var1, 50636);
      pc(50639, 1, 7);
      A(111);
      pc(50641, 1, 13);
      int var2 = A();
      wMem(BALL_OUT_Y, var2, 50641);
      pc(50644, 1, 10);
      HL(528);
      pc(50647, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 50647));
      pc(50650, 1, 4);
      int var3 = A();
      A(alu("rlca", var3));
   }

   // $C5DD: X = 84.
   // @abstraccion Arbitro
   public void selectLeftPenaltySpot() {
      pc(50653, 1, 10);
      HL(84);
   }

   // $C5E0: guarda BALL_OUT_X.
   // @abstraccion Arbitro
   public void storePenaltySpot() {
      pc(50656, 1, 16);
      int var1 = HL();
      wMem16(BALL_OUT_X, var1, 50656);
      pc(50659, 1, 12);
   }

   // $C5E5: MATCH_STATE = 0xCB; la Y de la falta se recorta a 69-162 y la X se corre si quedo detras de la linea de fondo.
   // INCIERTO: no corrio en r4.
   // @abstraccion Arbitro
   public void awardFreeKick() {
      pc(50661, 1, 7);
      A(203);
      pc(50663, 1, 13);
      int var1 = A();
      wMem(MATCH_STATE, var1, 50663);
      pc(50666, 1, 13);
      A(mem(BALL_OUT_Y, 50666));
      pc(50669, 1, 13);
      int var2 = A();
      wMem(POSITION_B + 2, var2, 50669);
      pc(50672, 1, 4);
      E(A());
      pc(50673, 1, 7);
      A(69);
      pc(50675, 1, 4);
      int var3 = E();
      int var4 = A();
      alu("cp", var4, var3);
   }

   // $C5F6: Y minima 69.
   // @abstraccion Arbitro
   public void clampFreeKickTop() {
      pc(50678, 1, 13);
      int var1 = A();
      wMem(BALL_OUT_Y, var1, 50678);
   }

   // $C5F9: Y maxima 162.
   // @abstraccion Arbitro
   public void testFreeKickBottom() {
      pc(50681, 1, 7);
      A(162);
      pc(50683, 1, 4);
      int var1 = E();
      int var2 = A();
      alu("cp", var2, var1);
   }

   // $C5FE: Y = 162.
   // @abstraccion Arbitro
   public void clampFreeKickBottom() {
      pc(50686, 1, 13);
      int var1 = A();
      wMem(BALL_OUT_Y, var1, 50686);
   }

   // $C601: testBeyondSlantedLine con margen 4.
   // @abstraccion Arbitro
   public void adjustFreeKickX() {
      pc(50689, 1, 16);
      HL(mem16(BALL_OUT_X, 50689));
      pc(50692, 1, 16);
      int var1 = HL();
      wMem16(POSITION_B, var1, 50692);
      pc(50695, 1, 7);
      A(4);
      pc(50697, 1, 17);
      testBeyondSlantedLine();
   }

   // $C60E: guarda la X corregida.
   // @abstraccion Arbitro
   public void storeFreeKickX() {
      pc(50702, 1, 16);
      int var1 = HL();
      wMem16(BALL_OUT_X, var1, 50702);
   }

   // $C614: despues del arbitro: reparte roles alrededor de la pelota (estados 2, 3 y 4 para los mas cercanos de cada equipo, $929B = el elegido).
   // INCIERTO: es IA (fase 4h): solo se leyo que escribe ENTITY_STATE 2, 3, 4 y que el codigo modifica tres operandos ($C65F, $C667, $C66F).
   // @abstraccion IA
   public void assignSupportRoles() {
      code.enter(0xC614);
      ai.assignRoles();
   }

   // $C673: jugador en turno: POSITION_B = la pelota y sigue con la entidad ROUND_ROBIN_ENTITY.
   // @abstraccion IA
   public void beginTurnEntity() {
      pc(50803, 2, 14);
      IX(37730);
      pc(50807, 1, 17);
      push(50810);
      int var1 = SP();
      copyEntityIXPosition();
      if(!returned(var1)) {
         ;
      }
   }

   // $C67A: IY = entidad en turno; si la maneja un humano (ENTITY_CONTROL 0x80 justo) va por su rama.
   // @abstraccion IA
   public void loadTurnEntity() {
      pc(50810, 1, 13);
      A(mem(ROUND_ROBIN_ENTITY, 50810));
      pc(50813, 1, 17);
      push(50816);
      int var1 = SP();
      entityIndexToIY();
      if(!returned(var1)) {
         pc(50816, 2, 19);
         A(mem(IY() + ENTITY_CONTROL, 50816));
         pc(50819, 1, 7);
         int var2 = A();
         A(alu("and", var2, 192));
         pc(50821, 1, 7);
         int var3 = A();
         alu("cp", var3, 128);
      }
   }

   // $C689: la entidad en turno la maneja un humano (bit 7 sin el 6): la IA no decide por ella, salvo en algunas reanudaciones.
   // Regla: en corner (0xC6, 0xC7) y tiro libre (0xCB) la IA mueve al humano del equipo que NO saca (lo aparta de la pelota); en saque de arco (0xC8, 0xC9) y penal (0xCC) a cualquiera (lo saca del area). En juego, lateral y arquero con la pelota (0xCA) el humano no se toca.
   // Evidencia: 7.028 turnos de humano en r4, 111 con la IA al mando.
   // @abstraccion IA.Turno
   public void testHumanActsInRestart() {
      pc(50825, 1, 13);
      A(mem(MATCH_STATE, 50825));
      pc(50828, 1, 7);
      int var1 = A();
      alu("cp", var1, 198);
   }

   // $C694: el humano es del equipo contrario al que saca (LAST_TOUCH_IDENTITY).
   // @abstraccion IA.Turno
   public void testHumanOnDefendingSide() {
      pc(50836, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 50836));
      pc(50839, 2, 19);
      int var1 = mem(IY() + ENTITY_IDENTITY, 50839);
      int var2 = A();
      A(alu("xor", var2, var1));
   }

   // $C6AC: esta entidad no decide ahora: pasa a la anterior sin salir de la tarea (y cuenta la vuelta).
   // Evidencia: 35.435 corridas en r4: la tarea busca hasta dar con una entidad a la que le toque.
   // @abstraccion IA.Turno
   public void skipToNextTurnEntity() {
      pc(50860, 1, 13);
      A(mem(ROUND_ROBIN_ENTITY, 50860));
      pc(50863, 1, 4);
      int var1 = A();
      A(alu("dec", var1));
   }

   // $C6B3: despues de la 0 viene la 6; ROUND_ROBIN_LAPS + 1.
   // @abstraccion IA.Turno
   public void wrapTurnEntity() {
      pc(50867, 1, 13);
      A(mem(ROUND_ROBIN_LAPS, 50867));
      pc(50870, 1, 4);
      int var1 = A();
      A(alu("inc", var1));
      pc(50871, 1, 13);
      int var2 = A();
      wMem(ROUND_ROBIN_LAPS, var2, 50871);
      pc(50874, 1, 7);
      A(6);
   }

   // $C6BC: guarda ROUND_ROBIN_ENTITY y vuelve a loadTurnEntity.
   // @abstraccion IA.Turno
   public void storeTurnEntity() {
      pc(50876, 1, 13);
      int var1 = A();
      wMem(ROUND_ROBIN_ENTITY, var1, 50876);
      pc(50879, 1, 12);
   }

   // $CAD5: RESTART_KICK_READY: si es 0 lo decide: un humano del equipo que saca aprieta el disparo (testHumanFiresRestart) o, si no hay, pasa una espera al azar (testRandomDelayElapsed).
   // @abstraccion Reanudacion
   public void testRestartKickReady() {
      pc(51925, 1, 13);
      A(mem(RESTART_KICK_READY, 51925));
      pc(51928, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(51929, 1, 5);
      if(flag(64, true)) {
         tstates(6);
      } else {
         pc(51930, 1, 17);
         push(51933);
         int var3 = SP();
         testHumanFiresRestart();
         if(!returned(var3)) {
            pc(51933, 1, 10);
            if(!flag(128, true)) {
               pc(51936, 1, 17);
               push(51939);
               int var7 = SP();
               testRandomDelayElapsed();
               if(returned(var7)) {
                  return;
               }

               pc(51939, 1, 7);
               if(!flag(1, false)) {
                  pc(51941, 1, 7);
                  A(0);
                  pc(51943, 1, 4);
                  int var8 = A();
                  int var9 = A();
                  A(alu("and", var9, var8));
                  pc(51944, 1, 10);
                  return;
               }

               tstates(5);
            }

            pc(51945, 1, 7);
            A(1);
            pc(51947, 1, 13);
            int var4 = A();
            wMem(RESTART_KICK_READY, var4, 51947);
            pc(51950, 1, 4);
            int var5 = A();
            int var6 = A();
            A(alu("and", var6, var5));
            pc(51951, 1, 10);
         }
      }
   }

   // $CAF0: COMPUTER_KICK_DIRECTION y COMPUTER_KICK_POWER para el pase de la reanudacion.
   // INCIERTO: como elige (fase 4h).
   // @abstraccion Reanudacion
   // @abstraccion IA
   public void chooseRestartKick() {
      pc(51952, 2, 19);
      A(mem(IX() + ENTITY_SPEED, 51952));
      pc(51955, 2, 8);
      int var1 = A();
      A(alu("srl", var1));
      pc(51957, 2, 8);
      int var2 = A();
      A(alu("srl", var2));
      pc(51959, 2, 8);
      int var3 = A();
      A(alu("srl", var3));
      pc(51961, 2, 8);
      int var4 = A();
      A(alu("srl", var4));
      pc(51963, 1, 17);
      push(51966);
      int var5 = SP();
      aimKickAtLedTarget();
      if(!unwinding()) {
         if(!returned(var5)) {
            pc(51966, 1, 17);
            push(51969);
            int var6 = SP();
            addTenToKickPower();
            if(!returned(var6)) {
               pc(51969, 1, 13);
               int var7 = A();
               wMem(COMPUTER_KICK_POWER, var7, 51969);
               pc(51972, 1, 10);
            }
         }
      }
   }

   // $CB05: adelanta POSITION_B segun hacia donde corre el destinatario (projectPositionBAlongHeading) y apunta.
   // @abstraccion IA.Poseedor
   public void aimKickAtLedTarget() {
      pc(51973, 1, 17);
      push(51976);
      int var1 = SP();
      projectPositionBAlongHeading();
      if(!returned(var1)) {
         aimKickAtPositionB();
         if(!unwinding()) {
            ;
         }
      }
   }

   // $CB08: COMPUTER_KICK_DIRECTION = direccion fina hacia POSITION_B; COMPUTER_KICK_POWER por distancia: 0x70 a menos de 51, KICK_POWER_BY_DISTANCE hasta 171, 0xC0 mas lejos; se le resta la velocidad del jugador y 48, se divide por 4, entre 1 y 28.
   // Es la inversa de kickSpeedFromPower: la potencia justa para que la pelota llegue. Evidencia: 94 corridas en r4.
   // @abstraccion IA.Poseedor
   public void aimKickAtPositionB() {
      pc(51976, 1, 17);
      push(51979);
      int var1 = SP();
      fineDirectionToTarget();
      if(!unwinding()) {
         if(!returned(var1)) {
            pc(51979, 1, 13);
            int var2 = A();
            wMem(COMPUTER_KICK_DIRECTION, var2, 51979);
            pc(51982, 1, 17);
            push(51985);
            int var3 = SP();
            approximateDistance();
            if(!returned(var3)) {
               label50: {
                  pc(51985, 1, 13);
                  A(mem(37474, 51985));
                  pc(51988, 1, 4);
                  int var4 = A();
                  int var5 = A();
                  A(alu("and", var5, var4));
                  pc(51989, 1, 7);
                  if(flag(64, true)) {
                     tstates(5);
                  } else {
                     pc(51991, 1, 13);
                     A(mem(DISTANCE, 51991));
                     pc(51994, 1, 7);
                     int var6 = A();
                     alu("cp", var6, 171);
                     pc(51996, 1, 7);
                     if(!flag(1, true)) {
                        pc(51998, 1, 7);
                        int var7 = A();
                        alu("cp", var7, 51);
                        pc(52000, 1, 7);
                        if(flag(1, false)) {
                           tstates(5);
                           pc(52021, 1, 7);
                           A(112);
                        } else {
                           pc(52002, 1, 10);
                           HL(KICK_POWER_BY_DISTANCE + 8);
                           pc(52005, 1, 7);
                           B(4);

                           while(true) {
                              pc(52007, 1, 6);
                              HL(dec16(HL()));
                              pc(52008, 1, 7);
                              int var8 = mem(HL(), 52008);
                              int var9 = A();
                              alu("cp", var9, var8);
                              pc(52009, 1, 6);
                              HL(dec16(HL()));
                              pc(52010, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                                 break;
                              }

                              pc(52012, 1, 8);
                              B(B() - 1 & 255);
                              if(B() == 0) {
                                 break;
                              }

                              tstates(5);
                           }

                           pc(52014, 1, 7);
                           A(mem(HL(), 52014));
                           pc(52015, 1, 12);
                        }
                        break label50;
                     }

                     tstates(5);
                  }

                  pc(52017, 1, 7);
                  A(192);
                  pc(52019, 1, 12);
               }

               pc(52023, 2, 19);
               int var10 = mem(IY() + ENTITY_SPEED, 52023);
               int var11 = A();
               A(alu("sub", var11, var10));
               pc(52026, 1, 7);
               int var12 = A();
               A(alu("sub", var12, 48));
               pc(52028, 1, 7);
               if(flag(1, false)) {
                  tstates(5);
                  pc(52042, 1, 7);
                  A(1);
               } else {
                  pc(52030, 2, 8);
                  int var13 = A();
                  A(alu("srl", var13));
                  pc(52032, 2, 8);
                  int var14 = A();
                  A(alu("srl", var14));
                  pc(52034, 1, 7);
                  int var15 = A();
                  alu("cp", var15, 29);
                  pc(52036, 1, 7);
                  if(flag(1, false)) {
                     tstates(5);
                  } else {
                     pc(52038, 1, 7);
                     A(28);
                     pc(52040, 1, 12);
                  }
               }

               pc(52044, 1, 13);
               int var16 = A();
               wMem(COMPUTER_KICK_POWER, var16, 52044);
               pc(52047, 1, 10);
            }
         }
      }
   }

   // $CC8E: carry segun POSITION_B este mas alla de una paralela a la linea de fondo, a distancia A: la linea de fondo es inclinada (la X depende de la Y), a la izquierda o a la derecha segun el byte alto de la X.
   // INCIERTO: el sentido exacto del carry en cada fondo.
   // @abstraccion Cancha
   public void testBeyondSlantedLine() {
      pc(52366, 1, 4);
      E(A());
      pc(52367, 1, 7);
      D(0);
      pc(52369, 1, 13);
      A(mem(POSITION_B + 1, 52369));
      pc(52372, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(52373, 1, 7);
      if(flag(64, true)) {
         tstates(5);
         pc(52397, 1, 13);
         A(mem(POSITION_B + 2, 52397));
         pc(52400, 2, 8);
         int var8 = A();
         A(alu("srl", var8));
         pc(52402, 1, 7);
         int var9 = A();
         A(alu("add", var9, 6));
         pc(52404, 1, 4);
         L(A());
         pc(52405, 1, 7);
         A(2);
         pc(52407, 1, 7);
         int var10 = A();
         A(alu("adc", var10, 0));
         pc(52409, 1, 4);
         H(A());
         pc(52410, 2, 15);
         int var11 = DE();
         int var12 = HL();
         HL(alu("sbc16", var12, var11));
         pc(52412, 1, 17);
         push(52415);
         int var13 = SP();
         compareWithPositionBX();
         if(!returned(var13)) {
            pc(52415, 1, 4);
            int var14 = A();
            alu("ccf", var14);
            pc(52416, 1, 10);
         }
      } else {
         pc(52375, 1, 13);
         A(mem(POSITION_B + 2, 52375));
         pc(52378, 1, 4);
         int var3 = A();
         A(alu("cpl", var3));
         pc(52379, 1, 7);
         int var4 = A();
         A(alu("add", var4, 190));
         pc(52381, 2, 8);
         int var5 = A();
         A(alu("srl", var5));
         pc(52383, 1, 4);
         L(A());
         pc(52384, 1, 4);
         H(D());
         pc(52385, 1, 11);
         int var6 = DE();
         int var7 = HL();
         HL(alu("add16", var7, var6));
         compareWithPositionBX();
      }
   }

   // $CCA2: CCF de HL - X de POSITION_B.
   // @abstraccion Cancha
   public void compareWithPositionBX() {
      pc(52386, 1, 11);
      push(HL());
      pc(52387, 2, 20);
      DE(mem16(POSITION_B, 52387));
      pc(52391, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
      pc(52392, 2, 15);
      int var3 = DE();
      int var4 = HL();
      HL(alu("sbc16", var4, var3));
      pc(52394, 1, 10);
      HL(pop());
      pc(52395, 1, 4);
      int var5 = A();
      alu("ccf", var5);
      pc(52396, 1, 10);
   }

   // $CDCA: RECEIVER_SLOT = 3 bits de R, distinto del anterior.
   // Evidencia: 2 corridas en r4.
   // @abstraccion IA.Perseguidor
   public void pickRandomReceiverSlot() {
      while(true) {
         pc(52682, 1, 13);
         A(mem(RECEIVER_SLOT, 52682));
         pc(52685, 1, 4);
         E(A());
         pc(52686, 2, 9);
         A(ldAR());
         pc(52688, 1, 7);
         int var1 = A();
         A(alu("and", var1, 7));
         pc(52690, 1, 4);
         int var2 = E();
         int var3 = A();
         alu("cp", var3, var2);
         pc(52691, 1, 7);
         if(!flag(64, false)) {
            pc(52693, 1, 13);
            int var4 = A();
            wMem(RECEIVER_SLOT, var4, 52693);
            pc(52696, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $CDF9: POSITION_B = un companero manejado por un humano si hay; si no, el lider (POSSESSION_LEADER). Es a quien apuntan los saques.
   // @abstraccion Reanudacion
   public void aimAtHumanTeammateOrLeader() {
      pc(52729, 1, 7);
      B(7);
      pc(52731, 2, 14);
      IX(37729);

      while(true) {
         pc(52735, 2, 19);
         A(mem(IX() + ENTITY_IDENTITY, 52735));
         pc(52738, 2, 19);
         int var1 = mem(IY() + ENTITY_IDENTITY, 52738);
         int var2 = A();
         A(alu("xor", var2, var1));
         pc(52741, 1, 10);
         if(!flag(128, false)) {
            pc(52744, 2, 19);
            A(mem(IX() + ENTITY_CONTROL, 52744));
            pc(52747, 1, 4);
            int var3 = A();
            A(alu("rlca", var3));
            pc(52748, 1, 7);
            if(flag(1, false)) {
               tstates(5);
               break;
            }
         }

         pc(52750, 2, 10);
         IX(dec16(IX()));
         pc(52752, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(52754, 1, 13);
            A(mem(POSSESSION_LEADER, 52754));
            pc(52757, 1, 17);
            entityIndexToIX();
            break;
         }

         tstates(5);
      }

      pc(52760, 1, 10);
      copyEntityIXPosition();
   }

   // $CFB3: A + 10, tope 28.
   // @abstraccion IA.Poseedor
   public void addTenToKickPower() {
      pc(53171, 1, 7);
      int var1 = A();
      A(alu("add", var1, 10));
      pc(53173, 1, 7);
      int var2 = A();
      alu("cp", var2, 29);
      pc(53175, 1, 5);
      if(flag(1, false)) {
         tstates(6);
      } else {
         pc(53176, 1, 7);
         A(28);
         pc(53178, 1, 10);
      }
   }

   // $D11B: convierte una direccion (A = 0x00..0x70, de a 0x10) en bits de joystick con la tabla DIRECTION_TO_JOYSTICK.
   // Es lo que usa la computadora para darle ordenes a sus jugadores con el mismo byte que deja el teclado.
   // Evidencia: la tabla $B639 (01 09 08 0A 02 06 04 05) es la inversa de JOYSTICK_TO_DIRECTION ($A90D); 4 llamadores, todos escriben ENTITY_JOYSTICK.
   // @abstraccion IA
   // @abstraccion Control
   public void directionToJoystickBits() {
      pc(53531, 1, 7);
      int var1 = A();
      A(alu("and", var1, 112));
      pc(53533, 1, 4);
      int var2 = A();
      A(alu("rrca", var2));
      pc(53534, 1, 4);
      int var3 = A();
      A(alu("rrca", var3));
      pc(53535, 1, 4);
      int var4 = A();
      A(alu("rrca", var4));
      pc(53536, 1, 4);
      int var5 = A();
      A(alu("rrca", var5));
      pc(53537, 1, 4);
      E(A());
      pc(53538, 1, 7);
      D(0);
      pc(53540, 1, 10);
      HL(DIRECTION_TO_JOYSTICK);
      pc(53543, 1, 11);
      int var6 = DE();
      int var7 = HL();
      HL(alu("add16", var7, var6));
      pc(53544, 1, 7);
      A(mem(HL(), 53544));
      pc(53545, 1, 10);
   }

   // $D188: fase 0xFF: espera el fin del salto.
   // @abstraccion Partido
   public void testCelebrationTimer() {
      pc(53640, 2, 19);
      A(mem(IY() + ENTITY_ACTION_TIMER, 53640));
      pc(53643, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $D18E: el goleador termino su accion: ROSTER_FROZEN = 0 y MATCH_STATE = 3.
   // Evidencia: $D193 en los cuadros 14689 y 16899.
   // @abstraccion Arbitro
   public void endGoalCelebration() {
      pc(53646, 1, 13);
      int var1 = A();
      wMem(ROSTER_FROZEN, var1, 53646);
      pc(53649, 1, 7);
      A(3);
      pc(53651, 1, 13);
      int var2 = A();
      wMem(MATCH_STATE, var2, 53651);
   }

   // $D19B: fase 1: corre en diagonal hacia arriba (hacia la tribuna).
   // Evidencia: 217 corridas en r4.
   // @abstraccion Partido
   public void celebrationRun() {
      pc(53659, 2, 19);
      A(mem(IY() + ENTITY_Y, 53659));
      pc(53662, 1, 7);
      int var1 = A();
      alu("cp", var1, 166);
   }

   // $D1A6: joystick arriba e izquierda...
   // @abstraccion Partido
   public void celebrationDirectionBySide() {
      pc(53670, 1, 13);
      A(mem(SCRATCH_ENTITY, 53670));
      pc(53673, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(53674, 1, 10);
      BC(1392);
   }

   // $D1AF: ...o arriba y derecha, segun el equipo.
   // @abstraccion Partido
   public void celebrationDirectionForSideB() {
      pc(53679, 1, 10);
      BC(2320);
   }

   // $D1B2: mientras dura el temporizador mantiene ese joystick.
   // @abstraccion Partido
   public void testCelebrationStarted() {
      pc(53682, 2, 19);
      A(mem(IY() + ENTITY_ACTION_TIMER, 53682));
      pc(53685, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $D1B8: escribe el joystick.
   // @abstraccion Partido
   public void holdCelebrationJoystick() {
      pc(53688, 2, 19);
      int var1 = IY() + ENTITY_JOYSTICK;
      int var2 = B();
      wMem(var1, var2, 53688);
      pc(53691, 1, 12);
   }

   // $D1BD: despues frena.
   // @abstraccion Partido
   public void brakeBeforeCelebrating() {
      pc(53693, 1, 4);
      A(C());
      pc(53694, 1, 13);
      int var1 = A();
      wMem(WORK_DIRECTION, var1, 53694);
      pc(53697, 2, 19);
      A(mem(IY() + ENTITY_SPEED, 53697));
      pc(53700, 1, 7);
      int var2 = A();
      alu("cp", var2, 7);
   }

   // $D1C9: parado: ENTITY_ACTION = 13 por 20 ciclos (salto del festejo), fase 0xFF.
   // Evidencia: 2 corridas en r4 (los 2 goles con el goleador en pantalla).
   // @abstraccion Partido
   public void startCelebrationJump() {
      pc(53705, 1, 17);
      push(53708);
      int var1 = SP();
      startTimer();
      if(!returned(var1)) {
         pc(53708, 2, 19);
         wMem(IY() + ENTITY_ACTION_TIMER, 20, 53708);
         pc(53712, 2, 19);
         wMem(IY() + ENTITY_ACTION, 13, 53712);
         pc(53716, 1, 7);
         A(255);
      }
   }

   // $D1D6: guarda la fase en BALL_PLACED.
   // @abstraccion Partido
   public void storeCelebrationPhase() {
      pc(53718, 1, 13);
      int var1 = A();
      wMem(BALL_PLACED, var1, 53718);
   }

   // $D1D9: joystick = 0 y fin del turno.
   // @abstraccion Partido
   public void clearJoystickAndEndTurn() {
      pc(53721, 2, 19);
      wMem(IY() + ENTITY_JOYSTICK, 0, 53721);
      pc(53725, 1, 12);
   }

   // $D1DF: fase 0: espera el fin de la accion en curso.
   // @abstraccion Partido
   public void testScorerActionTimer() {
      pc(53727, 2, 19);
      A(mem(IY() + ENTITY_ACTION_TIMER, 53727));
      pc(53730, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $D1E5: y que suelte el disparo.
   // @abstraccion Partido
   public void testScorerFireHeld() {
      pc(53733, 2, 19);
      int var1 = mem(IY() + ENTITY_FIRE_HELD, 53733);
      int var2 = A();
      A(alu("or", var2, var1));
   }

   // $D1EA: fase 0: el goleador sigue corriendo hacia el fondo hasta 23 unidades del arco.
   // @abstraccion Partido
   public void scorerRunTarget() {
      pc(53738, 1, 10);
      HL(62);
      pc(53741, 1, 13);
      A(mem(SCRATCH_ENTITY, 53741));
      pc(53744, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(53745, 1, 11);
      push(AF());
   }

   // $D1F4: X = 550 para el que ataca a la derecha (62 para el otro).
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Partido
   public void scorerRunTargetForSideA() {
      pc(53748, 1, 10);
      HL(550);
   }

   // $D1F7: ya paso ese punto.
   // @abstraccion Partido
   public void testScorerPassedTarget() {
      pc(53751, 1, 16);
      int var1 = HL();
      wMem16(POSITION_B, var1, 53751);
      pc(53754, 1, 17);
      push(53757);
      int var2 = SP();
      copyEntityIYPosition();
      if(!returned(var2)) {
         pc(53757, 1, 16);
         HL(mem16(POSITION_A, 53757));
         pc(53760, 1, 17);
         push(53763);
         int var3 = SP();
         compareWithPositionBX();
         if(!returned(var3)) {
            ;
         }
      }
   }

   // $D20D: y esta de Y 88 para abajo.
   // @abstraccion Partido
   public void testScorerLowEnough() {
      pc(53773, 1, 13);
      A(mem(POSITION_A + 2, 53773));
      pc(53776, 1, 7);
      int var1 = A();
      alu("cp", var1, 88);
   }

   // $D214: ENTITY_ACTION_TIMER = 40 y fase 1.
   // @abstraccion Partido
   public void startCelebrationRun() {
      pc(53780, 2, 19);
      wMem(IY() + ENTITY_ACTION_TIMER, 40, 53780);
      pc(53784, 1, 10);
      HL(BALL_PLACED);
      pc(53787, 1, 11);
      int var1 = mem(HL(), 53787);
      int var2 = alu("inc", var1);
      wMem(HL(), var2, 53787);
      pc(53788, 1, 10);
   }

   // $D21F: todavia no: sigue hacia el arco.
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion Partido
   public void scorerRunsAtGoal() {
      pc(53791, 1, 17);
      loadAttackedGoalPosition();
      pc(53794, 1, 10);
   }

   // $D3AE: espera al azar: la primera vez guarda en $92CB un valor de R entre 75 y 229 y arranca el temporizador; carry = ya pasaron esos ticks.
   // @abstraccion Reanudacion
   // @abstraccion IA
   public void testRandomDelayElapsed() {
      while(true) {
         pc(54190, 1, 13);
         A(mem(TIMER_START, 54190));
         pc(54193, 1, 4);
         int var1 = A();
         int var2 = A();
         A(alu("and", var2, var1));
         pc(54194, 1, 7);
         if(flag(64, true)) {
            tstates(5);
            break;
         }

         pc(54196, 2, 9);
         A(ldAR());
         pc(54198, 1, 4);
         int var3 = A();
         A(alu("rlca", var3));
         pc(54199, 1, 7);
         int var4 = A();
         alu("cp", var4, 75);
         pc(54201, 1, 7);
         if(flag(1, true)) {
            tstates(5);
         } else {
            pc(54203, 1, 7);
            int var5 = A();
            A(alu("add", var5, 75));
         }

         pc(54205, 1, 7);
         int var6 = A();
         alu("cp", var6, 230);
         pc(54207, 1, 7);
         if(!flag(1, true)) {
            pc(54209, 1, 13);
            int var7 = A();
            wMem(RANDOM_DELAY, var7, 54209);
            pc(54212, 1, 17);
            push(54215);
            int var8 = SP();
            startTimer();
            if(returned(var8)) {
               return;
            }
            break;
         }

         tstates(5);
      }

      pc(54215, 1, 13);
      A(mem(RANDOM_DELAY, 54215));
      pc(54218, 1, 10);
      testTimerElapsed();
   }

   // $D3CD: DE = 0 a 3: bit 1 = lado del ultimo toque, bit 0 = mitad de abajo (BALL_OUT_Y 114 o mas). Indice de las tablas de reanudacion.
   // @abstraccion Reanudacion
   public void restartQuadrant() {
      pc(54221, 1, 13);
      A(mem(LAST_TOUCH_IDENTITY, 54221));
      pc(54224, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(54225, 1, 4);
      E(A());
      pc(54226, 1, 13);
      A(mem(BALL_OUT_Y, 54226));
      pc(54229, 1, 7);
      int var2 = A();
      alu("cp", var2, 114);
      pc(54231, 1, 4);
      int var3 = A();
      alu("ccf", var3);
      pc(54232, 1, 4);
      A(E());
      pc(54233, 1, 4);
      int var4 = A();
      A(alu("rla", var4));
      pc(54234, 1, 7);
      int var5 = A();
      A(alu("and", var5, 3));
      pc(54236, 1, 4);
      E(A());
      pc(54237, 1, 7);
      D(0);
      pc(54239, 1, 10);
   }

   // $D3E0: POSITION_B = punto de la reanudacion; Z = la entidad IY esta casi quieta y justo ahi.
   // @abstraccion Reanudacion
   public void testAtRestartSpot() {
      pc(54240, 1, 16);
      HL(mem16(BALL_OUT_X, 54240));
      pc(54243, 1, 16);
      int var1 = HL();
      wMem16(POSITION_B, var1, 54243);
      pc(54246, 1, 13);
      A(mem(BALL_OUT_Y, 54246));
      pc(54249, 1, 13);
      int var2 = A();
      wMem(POSITION_B + 2, var2, 54249);
      testStoppedAtPositionB();
   }

   // $D3EC: Z = el jugador esta casi parado (velocidad menor que 16) y exactamente en POSITION_B.
   // @abstraccion IA.Conduccion
   public void testStoppedAtPositionB() {
      pc(54252, 1, 17);
      push(54255);
      int var1 = SP();
      copyEntityIYPosition();
      if(!returned(var1)) {
         pc(54255, 2, 19);
         A(mem(IY() + ENTITY_SPEED, 54255));
         pc(54258, 1, 7);
         int var2 = A();
         A(alu("and", var2, 240));
         pc(54260, 1, 5);
         if(flag(64, true)) {
            tstates(6);
         } else {
            pc(54261, 1, 17);
            push(54264);
            int var3 = SP();
            positionDeltaAndQuadrant();
            if(!returned(var3)) {
               pc(54264, 1, 16);
               HL(mem16(DELTA_X, 54264));
               pc(54267, 1, 4);
               A(H());
               pc(54268, 1, 4);
               int var4 = L();
               int var5 = A();
               A(alu("or", var5, var4));
               pc(54269, 1, 5);
               if(flag(64, true)) {
                  tstates(6);
               } else {
                  pc(54270, 1, 13);
                  A(mem(DELTA_Y, 54270));
                  pc(54273, 1, 4);
                  int var6 = A();
                  int var7 = A();
                  A(alu("and", var7, var6));
                  pc(54274, 1, 10);
               }
            }
         }
      }
   }

   // $D403: POSITION_B = centro del arco propio: X 39 para el equipo sin el bit 7 (ataca a la derecha), 573 para el otro; Y 111.
   // @abstraccion Geometria
   public void loadOwnGoalPosition() {
      pc(54275, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 54275));
      pc(54278, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(54279, 1, 7);
      if(flag(1, false)) {
         tstates(5);
         loadRightGoalPosition();
      } else {
         pc(54281, 1, 12);
         loadLeftGoalPosition();
      }
   }

   // $D40B: POSITION_B = centro del arco rival.
   // @abstraccion Geometria
   public void loadAttackedGoalPosition() {
      pc(54283, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 54283));
      pc(54286, 1, 4);
      int var1 = A();
      A(alu("rlca", var1));
      pc(54287, 1, 7);
      if(flag(1, false)) {
         tstates(5);
         loadLeftGoalPosition();
      } else {
         loadRightGoalPosition();
      }
   }

   // $D411: X = 573.
   // @abstraccion Geometria
   public void loadRightGoalPosition() {
      pc(54289, 1, 10);
      HL(573);
      storeGoalPosition();
   }

   // $D414: guarda X y Y = 111.
   // @abstraccion Geometria
   public void storeGoalPosition() {
      pc(54292, 1, 16);
      int var1 = HL();
      wMem16(POSITION_B, var1, 54292);
      pc(54295, 1, 7);
      A(111);
      pc(54297, 1, 13);
      int var2 = A();
      wMem(POSITION_B + 2, var2, 54297);
      pc(54300, 1, 10);
   }

   // $D41D: X = 39.
   // @abstraccion Geometria
   public void loadLeftGoalPosition() {
      pc(54301, 1, 10);
      HL(39);
      pc(54304, 1, 12);
      storeGoalPosition();
   }

   // $D422: si COMPUTER_KICK_DIRECTION cae en el rango prohibido de la fila E o E + 1 (KICK_DIRECTION_MIN / MAX), la reemplaza por KICK_DIRECTION_REPLACEMENT: el saque no sale hacia afuera de la cancha.
   // @abstraccion Reanudacion
   public void clampRestartKickDirection() {
      pc(54306, 1, 4);
      E(A());
      pc(54307, 1, 13);
      A(mem(COMPUTER_KICK_DIRECTION, 54307));
      pc(54310, 1, 17);
      push(54313);
      int var1 = SP();
      clampKickDirectionByRow();
      if(!returned(var1)) {
         pc(54313, 1, 5);
         if(flag(1, false)) {
            tstates(6);
         } else {
            pc(54314, 1, 4);
            int var2 = E();
            E(alu("inc", var2));
            clampKickDirectionByRow();
         }
      }
   }

   // $D42B: una fila de las tablas.
   // @abstraccion Reanudacion
   public void clampKickDirectionByRow() {
      pc(54315, 1, 7);
      D(0);
      pc(54317, 1, 10);
      HL(KICK_DIRECTION_MIN);
      pc(54320, 1, 11);
      int var1 = DE();
      int var2 = HL();
      HL(alu("add16", var2, var1));
      pc(54321, 1, 7);
      int var3 = mem(HL(), 54321);
      int var4 = A();
      alu("cp", var4, var3);
      pc(54322, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         pc(54324, 1, 10);
         HL(KICK_DIRECTION_MAX);
         pc(54327, 1, 11);
         int var5 = DE();
         int var6 = HL();
         HL(alu("add16", var6, var5));
         pc(54328, 1, 7);
         int var7 = mem(HL(), 54328);
         int var8 = A();
         alu("cp", var8, var7);
         pc(54329, 1, 7);
         if(!flag(1, true)) {
            pc(54331, 1, 10);
            HL(KICK_DIRECTION_REPLACEMENT);
            pc(54334, 1, 11);
            int var9 = DE();
            int var10 = HL();
            HL(alu("add16", var10, var9));
            pc(54335, 1, 7);
            A(mem(HL(), 54335));
            pc(54336, 1, 13);
            int var11 = A();
            wMem(COMPUTER_KICK_DIRECTION, var11, 54336);
            pc(54339, 1, 4);
            int var12 = A();
            alu("scf", var12);
            pc(54340, 1, 10);
            return;
         }

         tstates(5);
      }

      pc(54341, 1, 4);
      int var13 = A();
      int var14 = A();
      A(alu("and", var14, var13));
      pc(54342, 1, 10);
   }

   // $D60A: negativo = a esta entidad se le aplica el nivel: cualquiera en demostracion, nadie en el modo 1, y en los demas modos el equipo contrario a FIRST_TEAM_SIDE.
   // @abstraccion IA.Nivel
   public void testSkillLimitedEntity() {
      pc(54794, 1, 13);
      A(mem(OPTION_GAME_MODE, 54794));
      pc(54797, 1, 7);
      int var1 = A();
      alu("cp", var1, 3);
      pc(54799, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         pc(54801, 1, 7);
         int var2 = A();
         alu("cp", var2, 1);
         pc(54803, 1, 5);
         if(flag(64, false)) {
            tstates(6);
            return;
         }

         pc(54804, 1, 13);
         A(mem(FIRST_TEAM_SIDE, 54804));
         pc(54807, 2, 19);
         int var3 = mem(IY() + ENTITY_IDENTITY, 54807);
         int var4 = A();
         A(alu("xor", var4, var3));
         pc(54810, 1, 5);
         if(flag(128, true)) {
            tstates(6);
            return;
         }
      }

      pc(54811, 1, 7);
      A(255);
      pc(54813, 1, 4);
      int var5 = A();
      int var6 = A();
      A(alu("and", var6, var5));
      pc(54814, 1, 10);
   }

   // $D61F: A = 0 si la entidad es del equipo de FIRST_TEAM_SIDE; si no, 1 y HL + 1.
   // @abstraccion IA.Nivel
   public void teamIndexFromFirstTeam() {
      pc(54815, 1, 13);
      A(mem(FIRST_TEAM_SIDE, 54815));
      pc(54818, 2, 19);
      int var1 = mem(IY() + ENTITY_IDENTITY, 54818);
      int var2 = A();
      A(alu("xor", var2, var1));
      pc(54821, 1, 4);
      int var3 = A();
      A(alu("rlca", var3));
      pc(54822, 1, 7);
      int var4 = A();
      A(alu("and", var4, 1));
      pc(54824, 1, 5);
      if(flag(64, false)) {
         tstates(6);
      } else {
         pc(54825, 1, 6);
         HL(inc16(HL()));
         pc(54826, 1, 10);
      }
   }

   // $D635: hay un rival mas cerca de la pelota que el, en la misma direccion (una de 8). Z = puesto libre.
   // INCIERTO: no corrio en r4; descrito solo por lectura del codigo.
   // @abstraccion IA.Perseguidor
   public void testReceiverSpotMarked() {
      pc(54837, 2, 14);
      IX(37730);
      testPassLaneBlocked();
      if(!unwinding()) {
         ;
      }
   }

   // $D639: hay un rival en la misma direccion (una de 8) que el destinatario (POSITION_B) y mas cerca. Z = linea libre.
   // Evidencia: 48 pruebas en el pase adelante en r4.
   // @abstraccion IA.Poseedor
   public void testPassLaneBlocked() {
      pc(54841, 1, 17);
      push(54844);
      int var1 = SP();
      copyEntityIXPosition();
      if(!returned(var1)) {
         pc(54844, 1, 17);
         push(54847);
         int var2 = SP();
         directionToTarget();
         if(!returned(var2)) {
            pc(54847, 1, 13);
            int var3 = A();
            wMem(LANE_DIRECTION_OPERAND, var3, 54847);
            pc(54850, 1, 17);
            push(54853);
            int var4 = SP();
            approximateDistance();
            if(!returned(var4)) {
               pc(54853, 1, 16);
               HL(mem16(DISTANCE, 54853));
               pc(54856, 1, 16);
               int var5 = HL();
               wMem16(MIN_DISTANCE, var5, 54856);
               pc(54859, 2, 15);
               push(IX());
               pc(54861, 1, 7);
               B(7);
               pc(54863, 2, 14);
               IX(37729);

               while(true) {
                  pc(54867, 1, 13);
                  A(mem(LAST_TOUCH_IDENTITY, 54867));
                  pc(54870, 2, 19);
                  int var6 = mem(IX() + ENTITY_IDENTITY, 54870);
                  int var7 = A();
                  A(alu("xor", var7, var6));
                  pc(54873, 1, 10);
                  if(!flag(128, true)) {
                     pc(54876, 1, 17);
                     push(54879);
                     int var9 = SP();
                     copyEntityIXPosition();
                     if(returned(var9)) {
                        return;
                     }

                     pc(54879, 1, 17);
                     push(54882);
                     int var10 = SP();
                     directionToTarget();
                     if(returned(var10)) {
                        return;
                     }

                     pc(54882, 1, 7);
                     int var11 = mem(LANE_DIRECTION_OPERAND, 54882);
                     int var12 = A();
                     alu("cp", var12, var11);
                     pc(54884, 1, 7);
                     if(flag(64, true)) {
                        tstates(5);
                     } else {
                        pc(54886, 1, 17);
                        push(54889);
                        int var13 = SP();
                        approximateDistance();
                        if(returned(var13)) {
                           return;
                        }

                        pc(54889, 1, 7);
                        if(!flag(1, false)) {
                           pc(54891, 1, 7);
                           A(1);
                           pc(54893, 1, 12);
                           break;
                        }

                        tstates(5);
                     }
                  }

                  pc(54895, 2, 10);
                  IX(dec16(IX()));
                  pc(54897, 1, 8);
                  B(B() - 1 & 255);
                  if(B() == 0) {
                     pc(54899, 1, 7);
                     A(0);
                     break;
                  }

                  tstates(5);
               }

               pc(54901, 2, 14);
               IX(pop());
               pc(54903, 1, 7);
               int var8 = A();
               alu("cp", var8, 0);
               pc(54905, 1, 10);
            }
         }
      }
   }

   // $D67A: como testInsidePenaltyArea pero ademas prueba un area mas chica (Y 86 a 139, margen 89).
   // Fase 4h: la segunda zona esta mas lejos de la linea (89 contra 76) y es mas angosta: es la medialuna. La IA usa esta prueba en el penal para sacar a los jugadores. INCIERTO: no corrio en r4.
   // @abstraccion Arbitro
   public void testInsideAreaOrArc() {
      pc(54906, 1, 7);
      A(255);
      pc(54908, 1, 12);
      testInsideBox();
   }

   // $D67E: carry = la entidad IY esta dentro del area: Y entre 76 y 153 y X mas alla de la linea del area (testBeyondSlantedLine con margen 76).
   // @abstraccion Arbitro
   public void testInsidePenaltyArea() {
      pc(54910, 1, 7);
      A(0);
      testInsideBox();
   }

   // $D680: cuerpo comun de las dos pruebas de area; $9276 = cual.
   // @abstraccion Arbitro
   public void testInsideBox() {
      pc(54912, 1, 13);
      int var1 = A();
      wMem(SCRATCH_VALUE, var1, 54912);
      pc(54915, 2, 15);
      push(IY());
      pc(54917, 2, 14);
      IX(pop());
      pc(54919, 1, 17);
      push(54922);
      int var2 = SP();
      copyEntityIXPosition();
      if(!returned(var2)) {
         label39: {
            pc(54922, 1, 13);
            A(mem(POSITION_B + 2, 54922));
            pc(54925, 1, 7);
            int var3 = A();
            alu("cp", var3, 76);
            pc(54927, 1, 7);
            if(flag(1, false)) {
               tstates(5);
            } else {
               pc(54929, 1, 7);
               int var4 = A();
               alu("cp", var4, 154);
               pc(54931, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
               } else {
                  pc(54933, 1, 7);
                  A(76);
                  pc(54935, 1, 17);
                  push(54938);
                  int var5 = SP();
                  testBeyondSlantedLine();
                  if(returned(var5)) {
                     return;
                  }

                  pc(54938, 1, 7);
                  if(flag(1, false)) {
                     tstates(5);
                     break label39;
                  }

                  pc(54940, 1, 13);
                  A(mem(SCRATCH_VALUE, 54940));
                  pc(54943, 1, 4);
                  int var6 = A();
                  A(alu("rlca", var6));
                  pc(54944, 1, 7);
                  if(flag(1, true)) {
                     tstates(5);
                  } else {
                     pc(54946, 1, 13);
                     A(mem(POSITION_B + 2, 54946));
                     pc(54949, 1, 7);
                     int var7 = A();
                     alu("cp", var7, 86);
                     pc(54951, 1, 7);
                     if(flag(1, false)) {
                        tstates(5);
                     } else {
                        pc(54953, 1, 7);
                        int var8 = A();
                        alu("cp", var8, 140);
                        pc(54955, 1, 7);
                        if(flag(1, true)) {
                           tstates(5);
                        } else {
                           pc(54957, 1, 7);
                           A(89);
                           pc(54959, 1, 17);
                           testBeyondSlantedLine();
                           pc(54962, 1, 7);
                           if(!flag(1, true)) {
                              break label39;
                           }

                           tstates(5);
                        }
                     }
                  }
               }
            }

            pc(54966, 1, 4);
            int var10 = A();
            int var11 = A();
            A(alu("and", var11, var10));
            pc(54967, 1, 10);
            return;
         }

         pc(54964, 1, 4);
         int var9 = A();
         alu("scf", var9);
         pc(54965, 1, 10);
      }
   }

   // $D6B8: busca un humano del equipo que saca con el disparo apretado solo (sin direccion); Z = lo hay, y le borra el joystick.
   // @abstraccion Reanudacion
   public void testHumanFiresRestart() {
      pc(54968, 2, 14);
      IX(37729);
      pc(54972, 1, 7);
      B(7);

      while(true) {
         pc(54974, 1, 13);
         A(mem(LAST_TOUCH_IDENTITY, 54974));
         pc(54977, 2, 19);
         int var1 = mem(IX() + ENTITY_IDENTITY, 54977);
         int var2 = A();
         A(alu("xor", var2, var1));
         pc(54980, 1, 10);
         if(!flag(128, false)) {
            pc(54983, 2, 19);
            A(mem(IX() + ENTITY_CONTROL, 54983));
            pc(54986, 1, 4);
            int var5 = A();
            A(alu("rlca", var5));
            pc(54987, 1, 7);
            if(flag(1, true)) {
               tstates(5);
            } else {
               pc(54989, 2, 19);
               A(mem(IX() + 0, 54989));
               pc(54992, 1, 4);
               int var6 = A();
               A(alu("rlca", var6));
               pc(54993, 1, 7);
               if(flag(1, true)) {
                  tstates(5);
               } else {
                  pc(54995, 1, 7);
                  int var7 = A();
                  A(alu("and", var7, 30));
                  pc(54997, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     pc(55007, 2, 19);
                     int var8 = IX() + 0;
                     int var9 = A();
                     wMem(var8, var9, 55007);
                     pc(55010, 1, 10);
                     return;
                  }
               }
            }
         }

         pc(54999, 2, 10);
         IX(dec16(IX()));
         pc(55001, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(55003, 1, 7);
            A(255);
            pc(55005, 1, 4);
            int var3 = A();
            int var4 = A();
            A(alu("and", var4, var3));
            pc(55006, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $DD52: pinta rectangulos de atributos desde una lista en HL: (atributo, direccion de 16 bits, ancho, alto), termina con 0xFF.
   // Evidencia: 30 corridas, 6238 escrituras de atributo; listas en MATCH_ATTRIBUTE_RECTS y en la pantalla de teclas.
   // @abstraccion Pantalla
   public void fillAttributeRects() {
      label28:
      while(true) {
         pc(56658, 1, 7);
         A(mem(HL(), 56658));
         pc(56659, 1, 6);
         HL(inc16(HL()));
         pc(56660, 1, 7);
         int var1 = A();
         alu("cp", var1, 255);
         pc(56662, 1, 5);
         if(flag(64, false)) {
            tstates(6);
            return;
         }

         pc(56663, 1, 7);
         E(mem(HL(), 56663));
         pc(56664, 1, 6);
         HL(inc16(HL()));
         pc(56665, 1, 7);
         D(mem(HL(), 56665));
         pc(56666, 1, 6);
         HL(inc16(HL()));
         pc(56667, 1, 7);
         B(mem(HL(), 56667));
         pc(56668, 1, 6);
         HL(inc16(HL()));
         pc(56669, 1, 7);
         C(mem(HL(), 56669));
         pc(56670, 1, 6);
         HL(inc16(HL()));

         while(true) {
            pc(56671, 1, 11);
            push(BC());
            pc(56672, 1, 11);
            push(DE());

            while(true) {
               pc(56673, 1, 7);
               int var2 = A();
               wMem(DE(), var2, 56673);
               pc(56674, 1, 6);
               DE(inc16(DE()));
               pc(56675, 1, 8);
               B(B() - 1 & 255);
               if(B() == 0) {
                  pc(56677, 1, 10);
                  DE(pop());
                  pc(56678, 1, 4);
                  exHLDE();
                  pc(56679, 1, 10);
                  BC(32);
                  pc(56682, 1, 11);
                  int var3 = BC();
                  int var4 = HL();
                  HL(alu("add16", var4, var3));
                  pc(56683, 1, 4);
                  exHLDE();
                  pc(56684, 1, 10);
                  BC(pop());
                  pc(56685, 1, 4);
                  int var5 = C();
                  C(alu("dec", var5));
                  pc(56686, 1, 7);
                  if(!flag(64, true)) {
                     pc(56688, 1, 12);
                     continue label28;
                  }

                  tstates(5);
                  break;
               }

               tstates(5);
            }
         }
      }
   }

   // $DD72: dibuja piezas fijas del marcador desde la lista de $DDED: por entrada (alto, direccion, largo) una barra vertical (byte 0xF0) y una horizontal de 4 lineas (0x0F y despues 0xFF), con atributo 0x50.
   // INCIERTO: que dibujan (parecen los palos y el travesano de los dos arcos del marcador, y una tercera pieza); se leyo el codigo, no se vio la pantalla.
   // Evidencia: 3 entradas por llamada, 3 llamadas.
   // @abstraccion Marcador
   public void drawScoreboardBars() {
      while(true) {
         pc(56690, 1, 7);
         A(mem(HL(), 56690));
         pc(56691, 1, 6);
         HL(inc16(HL()));
         pc(56692, 1, 7);
         int var1 = A();
         alu("cp", var1, 255);
         pc(56694, 1, 5);
         if(flag(64, false)) {
            tstates(6);
            return;
         }

         pc(56695, 1, 4);
         B(A());
         pc(56696, 1, 7);
         E(mem(HL(), 56696));
         pc(56697, 1, 6);
         HL(inc16(HL()));
         pc(56698, 1, 7);
         D(mem(HL(), 56698));
         pc(56699, 1, 6);
         HL(inc16(HL()));
         pc(56700, 1, 7);
         A(240);
         pc(56702, 1, 17);
         push(56705);
         int var2 = SP();
         drawVerticalStrip();
         if(returned(var2)) {
            return;
         }

         pc(56705, 1, 4);
         A(E());
         pc(56706, 1, 7);
         int var3 = mem(HL(), 56706);
         int var4 = A();
         A(alu("sub", var4, var3));
         pc(56707, 1, 4);
         int var5 = A();
         A(alu("dec", var5));
         pc(56708, 1, 4);
         E(A());
         pc(56709, 1, 4);
         A(D());
         pc(56710, 1, 7);
         int var6 = A();
         A(alu("sub", var6, 4));
         pc(56712, 1, 4);
         D(A());
         pc(56713, 1, 11);
         push(DE());
         pc(56714, 1, 7);
         B(4);
         pc(56716, 1, 7);
         A(15);
         pc(56718, 1, 17);
         push(56721);
         int var7 = SP();
         drawVerticalStrip();
         if(returned(var7)) {
            return;
         }

         pc(56721, 1, 10);
         DE(pop());
         pc(56722, 1, 7);
         C(mem(HL(), 56722));
         pc(56723, 1, 6);
         HL(inc16(HL()));

         while(true) {
            pc(56724, 1, 7);
            B(4);
            pc(56726, 1, 6);
            DE(inc16(DE()));
            pc(56727, 1, 7);
            A(255);
            pc(56729, 1, 11);
            push(DE());
            pc(56730, 1, 17);
            push(56733);
            int var8 = SP();
            drawVerticalStrip();
            if(returned(var8)) {
               return;
            }

            pc(56733, 1, 10);
            DE(pop());
            pc(56734, 1, 4);
            int var9 = C();
            C(alu("dec", var9));
            pc(56735, 1, 7);
            if(!flag(64, true)) {
               pc(56737, 1, 12);
               break;
            }

            tstates(5);
         }
      }
   }

   // $DDA3: escribe el byte A en B lineas de pixel seguidas hacia abajo desde DE, pintando el atributo de cada celda.
   // Evidencia: 504 escrituras de pixel y 504 de atributo.
   // @abstraccion Pantalla
   public void drawVerticalStrip() {
      while(true) {
         pc(56739, 1, 7);
         int var1 = A();
         wMem(DE(), var1, 56739);
         pc(56740, 1, 11);
         push(AF());
         pc(56741, 1, 17);
         push(56744);
         int var2 = SP();
         paintCellAndStepDown();
         if(returned(var2)) {
            return;
         }

         pc(56744, 1, 10);
         AF(pop());
         pc(56745, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(56747, 1, 10);
            return;
         }

         tstates(5);
      }
   }

   // $DDAC: pone el atributo 0x50 en la celda del pixel DE y baja DE una linea de pixel.
   // INCIERTO: el paso de fila de caracteres pone D = 0x40 fijo: solo sirve en el primer tercio.
   // @abstraccion Pantalla
   public void paintCellAndStepDown() {
      pc(56748, 1, 11);
      push(DE());
      pc(56749, 1, 4);
      A(D());
      pc(56750, 1, 7);
      int var1 = A();
      A(alu("and", var1, 24));
      pc(56752, 2, 8);
      int var2 = A();
      A(alu("srl", var2));
      pc(56754, 2, 8);
      int var3 = A();
      A(alu("srl", var3));
      pc(56756, 2, 8);
      int var4 = A();
      A(alu("srl", var4));
      pc(56758, 1, 7);
      int var5 = A();
      A(alu("or", var5, 88));
      pc(56760, 1, 4);
      D(A());
      pc(56761, 1, 7);
      A(80);
      pc(56763, 1, 7);
      int var6 = A();
      wMem(DE(), var6, 56763);
      pc(56764, 1, 10);
      DE(pop());
      pc(56765, 1, 4);
      int var7 = D();
      D(alu("inc", var7));
      pc(56766, 1, 4);
      A(D());
      pc(56767, 1, 7);
      int var8 = A();
      A(alu("and", var8, 7));
      pc(56769, 1, 5);
      if(flag(64, true)) {
         tstates(6);
      } else {
         pc(56770, 1, 7);
         D(64);
         pc(56772, 1, 4);
         A(E());
         pc(56773, 1, 7);
         int var9 = A();
         A(alu("add", var9, 32));
         pc(56775, 1, 4);
         E(A());
         pc(56776, 1, 10);
      }
   }

   // $DDFA: pausa mas B con la opcion $7FEA: si nadie lleva la pelota no hace nada.
   // INCIERTO: ver markFoulAtBall.
   // @abstraccion Arbitro
   public void testBallOwnedForFoul() {
      pc(56826, 1, 13);
      A(mem(BALL_OWNER, 56826));
      pc(56829, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $DE01: marca una falta contra el que lleva la pelota: anota la posicion de la pelota en BALL_OUT_X / BALL_OUT_Y, tira al poseedor (accion 14 por 20 ciclos), LAST_TOUCH_IDENTITY = su rival y BALL_OUT = BALL_OWNER = 0x81.
   // BALL_OUT 0x81 es la marca que awardFoul convierte en tiro libre (0xCB) o penal (0xCC).
   // Fase 4h: el otro escritor de 0x81 es callFoulForTackle ($BFE7), la falta del juego normal. INCIERTO: este camino solo se alcanza con pausa, B y la opcion $7FEA: parece una ayuda de prueba del autor. No corrio en r4.
   // @abstraccion Arbitro
   public void markFoulAtBall() {
      pc(56833, 1, 17);
      entityIndexToIY();
      pc(56836, 1, 13);
      A(mem(BALL_X_LOW, 56836));
      pc(56839, 1, 4);
      L(A());
      pc(56840, 1, 13);
      A(mem(BALL_X_HIGH, 56840));
      pc(56843, 1, 4);
      H(A());
      pc(56844, 1, 13);
      A(mem(BALL_Y, 56844));
      pc(56847, 1, 13);
      int var1 = A();
      wMem(BALL_OUT_Y, var1, 56847);
      pc(56850, 1, 16);
      int var2 = HL();
      wMem16(BALL_OUT_X, var2, 56850);
      pc(56853, 2, 19);
      wMem(IY() + ENTITY_ACTION, 14, 56853);
      pc(56857, 2, 19);
      wMem(IY() + ENTITY_ACTION_TIMER, 20, 56857);
      pc(56861, 2, 19);
      A(mem(IY() + ENTITY_IDENTITY, 56861));
      pc(56864, 1, 7);
      int var3 = A();
      A(alu("xor", var3, 128));
      pc(56866, 1, 13);
      int var4 = A();
      wMem(LAST_TOUCH_IDENTITY, var4, 56866);
      pc(56869, 1, 7);
      A(129);
      pc(56871, 1, 13);
      int var5 = A();
      wMem(BALL_OUT, var5, 56871);
      pc(56874, 1, 13);
      int var6 = A();
      wMem(BALL_OWNER, var6, 56874);
      pc(56877, 1, 10);
   }

   // $DE37: pregunta por la tecla B (semifila 0x7F, bit 4) con testKeyRow; solo cuando el partido no esta en pausa.
   // Fase 4e: B solo se mira en pausa; con la pelota parada por una reanudacion sale al menu con E = 1 (testDeadBallForMenuExit), o marca una falta con la opcion $7FEA (markFoulAtBall). INCIERTO: no corrio con B apretada en r4.
   // Evidencia: A = 0x7F, E = 0x10; 14 corridas.
   // @abstraccion Control
   public void testBKey() {
      pc(56887, 1, 7);
      A(127);
      pc(56889, 1, 7);
      E(16);
      pc(56891, 1, 17);
      push(56894);
      int var1 = SP();
      testKeyRow();
      if(!returned(var1)) {
         ;
      }
   }

   // $DE41: pausa mas B: con la opcion $7FEA distinta de 0 sigue en testBallOwnedForFoul.
   // INCIERTO: la opcion $7FEA (en r4 vale 0; no corrio).
   // @abstraccion Arbitro
   public void testFoulOption() {
      pc(56897, 1, 13);
      A(mem(32746, 56897));
      pc(56900, 1, 4);
      int var1 = A();
      int var2 = A();
      A(alu("and", var2, var1));
   }

   // $DE47: pausa mas B sin esa opcion: con la pelota parada por una reanudacion (MATCH_STATE 0xC1 o mas) sale al menu con E = 1; si no, solo refresca el marcador.
   // INCIERTO: que hace el menu con E = 1 (el codigo de $6E0E marca partido empezado y vuelve al menu: seria el cambio de equipo en medio del partido). No corrio en r4.
   // @abstraccion Partido
   public void testDeadBallForMenuExit() {
      pc(56903, 1, 13);
      A(mem(MATCH_STATE, 56903));
      pc(56906, 1, 7);
      int var1 = A();
      alu("cp", var1, 193);
   }

   // $c0_9AF7: version 0 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L).
   // Evidencia: 36629 corridas en r4 (las 8 versiones se usaron).
   // @abstraccion Cancha
   public void drawPitchDiagonalBodyV0() {
      boolean entry = false;
      if(isNextPC(58142)) {
         entry = true;
      }

      while(true) {
         if(entry) {
            entry = false;
         } else {
            pc(39671, 1, 7);
            int var2 = E();
            wMem(HL(), var2, 58120);
            pc(39672, 1, 4);
            int var3 = H();
            H(alu("inc", var3));
            pc(39673, 1, 7);
            int var4 = D();
            wMem(HL(), var4, 58122);
            pc(39674, 1, 4);
            int var5 = H();
            H(alu("inc", var5));
            pc(39675, 1, 10);
            wMem(HL(), 16, 58124);
            pc(39677, 1, 4);
            int var6 = H();
            H(alu("inc", var6));
            pc(39678, 1, 10);
            wMem(HL(), 32, 58127);
            pc(39680, 1, 4);
            int var7 = H();
            H(alu("inc", var7));
            pc(39681, 1, 10);
            wMem(HL(), 64, 58130);
            pc(39683, 1, 4);
            int var8 = H();
            H(alu("inc", var8));
            pc(39684, 1, 10);
            wMem(HL(), 128, 58133);
            pc(39686, 1, 4);
            int var9 = H();
            H(alu("inc", var9));
            pc(39687, 1, 4);
            int var10 = L();
            L(alu("dec", var10));
            pc(39688, 1, 10);
            wMem(HL(), 1, 58137);
            pc(39690, 1, 4);
            int var11 = H();
            H(alu("inc", var11));
            pc(39691, 1, 10);
            wMem(HL(), 2, 58140);
         }

         pc(39693, 1, 4);
         A(L());
         pc(39694, 1, 7);
         int var1 = A();
         A(alu("add", var1, 32));
         pc(39696, 1, 4);
         L(A());
         pc(39697, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            pc(39703, 1, 4);
            int var12 = H();
            H(alu("inc", var12));
            pc(39704, 1, 4);
            C(H());
            pc(39705, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39707, 1, 10);
               return;
            }

            tstates(5);
         } else {
            pc(39699, 1, 4);
            H(C());
            pc(39700, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39702, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $c1_9AF7: version 1 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L).
   // Evidencia: 36629 corridas en r4 (las 8 versiones se usaron).
   // @abstraccion Cancha
   public void drawPitchDiagonalBodyV1() {
      boolean entry = false;
      if(isNextPC(58182)) {
         entry = true;
      }

      while(true) {
         if(entry) {
            entry = false;
         } else {
            pc(39671, 1, 7);
            int var2 = E();
            wMem(HL(), var2, 58160);
            pc(39672, 1, 4);
            int var3 = H();
            H(alu("inc", var3));
            pc(39673, 1, 7);
            int var4 = D();
            wMem(HL(), var4, 58162);
            pc(39674, 1, 4);
            int var5 = H();
            H(alu("inc", var5));
            pc(39675, 1, 10);
            wMem(HL(), 64, 58164);
            pc(39677, 1, 4);
            int var6 = H();
            H(alu("inc", var6));
            pc(39678, 1, 10);
            wMem(HL(), 128, 58167);
            pc(39680, 1, 4);
            int var7 = H();
            H(alu("inc", var7));
            pc(39681, 1, 4);
            int var8 = L();
            L(alu("dec", var8));
            pc(39682, 1, 10);
            wMem(HL(), 1, 58171);
            pc(39684, 1, 4);
            int var9 = H();
            H(alu("inc", var9));
            pc(39685, 1, 10);
            wMem(HL(), 2, 58174);
            pc(39687, 1, 4);
            int var10 = H();
            H(alu("inc", var10));
            pc(39688, 1, 10);
            wMem(HL(), 4, 58177);
            pc(39690, 1, 4);
            int var11 = H();
            H(alu("inc", var11));
            pc(39691, 1, 10);
            wMem(HL(), 8, 58180);
         }

         pc(39693, 1, 4);
         A(L());
         pc(39694, 1, 7);
         int var1 = A();
         A(alu("add", var1, 32));
         pc(39696, 1, 4);
         L(A());
         pc(39697, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            pc(39703, 1, 4);
            int var12 = H();
            H(alu("inc", var12));
            pc(39704, 1, 4);
            C(H());
            pc(39705, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39707, 1, 10);
               return;
            }

            tstates(5);
         } else {
            pc(39699, 1, 4);
            H(C());
            pc(39700, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39702, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $c2_9AF7: version 2 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L).
   // Evidencia: 36629 corridas en r4 (las 8 versiones se usaron).
   // @abstraccion Cancha
   public void drawPitchDiagonalBodyV2() {
      boolean entry = false;
      if(isNextPC(58222)) {
         entry = true;
      }

      while(true) {
         if(entry) {
            entry = false;
         } else {
            pc(39671, 1, 7);
            int var2 = E();
            wMem(HL(), var2, 58200);
            pc(39672, 1, 4);
            int var3 = H();
            H(alu("inc", var3));
            pc(39673, 1, 7);
            int var4 = D();
            wMem(HL(), var4, 58202);
            pc(39674, 1, 4);
            int var5 = H();
            H(alu("inc", var5));
            pc(39675, 1, 4);
            int var6 = L();
            L(alu("dec", var6));
            pc(39676, 1, 10);
            wMem(HL(), 1, 58205);
            pc(39678, 1, 4);
            int var7 = H();
            H(alu("inc", var7));
            pc(39679, 1, 10);
            wMem(HL(), 2, 58208);
            pc(39681, 1, 4);
            int var8 = H();
            H(alu("inc", var8));
            pc(39682, 1, 10);
            wMem(HL(), 4, 58211);
            pc(39684, 1, 4);
            int var9 = H();
            H(alu("inc", var9));
            pc(39685, 1, 10);
            wMem(HL(), 8, 58214);
            pc(39687, 1, 4);
            int var10 = H();
            H(alu("inc", var10));
            pc(39688, 1, 10);
            wMem(HL(), 16, 58217);
            pc(39690, 1, 4);
            int var11 = H();
            H(alu("inc", var11));
            pc(39691, 1, 10);
            wMem(HL(), 32, 58220);
         }

         pc(39693, 1, 4);
         A(L());
         pc(39694, 1, 7);
         int var1 = A();
         A(alu("add", var1, 32));
         pc(39696, 1, 4);
         L(A());
         pc(39697, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            pc(39703, 1, 4);
            int var12 = H();
            H(alu("inc", var12));
            pc(39704, 1, 4);
            C(H());
            pc(39705, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39707, 1, 10);
               return;
            }

            tstates(5);
         } else {
            pc(39699, 1, 4);
            H(C());
            pc(39700, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39702, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $c3_9AF7: version 3 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L).
   // Evidencia: 36629 corridas en r4 (las 8 versiones se usaron).
   // @abstraccion Cancha
   public void drawPitchDiagonalBodyV3() {
      boolean entry = false;
      if(isNextPC(58262)) {
         entry = true;
      }

      while(true) {
         if(entry) {
            entry = false;
         } else {
            pc(39671, 1, 7);
            int var2 = E();
            wMem(HL(), var2, 58240);
            pc(39672, 1, 4);
            int var3 = H();
            H(alu("inc", var3));
            pc(39673, 1, 7);
            int var4 = D();
            wMem(HL(), var4, 58242);
            pc(39674, 1, 4);
            int var5 = H();
            H(alu("inc", var5));
            pc(39675, 1, 10);
            wMem(HL(), 4, 58244);
            pc(39677, 1, 4);
            int var6 = H();
            H(alu("inc", var6));
            pc(39678, 1, 10);
            wMem(HL(), 8, 58247);
            pc(39680, 1, 4);
            int var7 = H();
            H(alu("inc", var7));
            pc(39681, 1, 10);
            wMem(HL(), 16, 58250);
            pc(39683, 1, 4);
            int var8 = H();
            H(alu("inc", var8));
            pc(39684, 1, 10);
            wMem(HL(), 32, 58253);
            pc(39686, 1, 4);
            int var9 = H();
            H(alu("inc", var9));
            pc(39687, 1, 10);
            wMem(HL(), 64, 58256);
            pc(39689, 1, 4);
            int var10 = H();
            H(alu("inc", var10));
            pc(39690, 1, 10);
            wMem(HL(), 128, 58259);
            pc(39692, 1, 4);
            int var11 = L();
            L(alu("dec", var11));
         }

         pc(39693, 1, 4);
         A(L());
         pc(39694, 1, 7);
         int var1 = A();
         A(alu("add", var1, 32));
         pc(39696, 1, 4);
         L(A());
         pc(39697, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            pc(39703, 1, 4);
            int var12 = H();
            H(alu("inc", var12));
            pc(39704, 1, 4);
            C(H());
            pc(39705, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39707, 1, 10);
               return;
            }

            tstates(5);
         } else {
            pc(39699, 1, 4);
            H(C());
            pc(39700, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39702, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $c4_9AF7: version 4 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L).
   // Evidencia: 36629 corridas en r4 (las 8 versiones se usaron).
   // @abstraccion Cancha
   public void drawPitchDiagonalBodyV4() {
      boolean entry = false;
      if(isNextPC(58302)) {
         entry = true;
      }

      while(true) {
         if(entry) {
            entry = false;
         } else {
            pc(39671, 1, 7);
            int var2 = E();
            wMem(HL(), var2, 58280);
            pc(39672, 1, 4);
            int var3 = H();
            H(alu("inc", var3));
            pc(39673, 1, 7);
            int var4 = D();
            wMem(HL(), var4, 58282);
            pc(39674, 1, 4);
            int var5 = H();
            H(alu("inc", var5));
            pc(39675, 1, 4);
            int var6 = L();
            L(alu("inc", var6));
            pc(39676, 1, 10);
            wMem(HL(), 128, 58285);
            pc(39678, 1, 4);
            int var7 = H();
            H(alu("inc", var7));
            pc(39679, 1, 10);
            wMem(HL(), 64, 58288);
            pc(39681, 1, 4);
            int var8 = H();
            H(alu("inc", var8));
            pc(39682, 1, 10);
            wMem(HL(), 32, 58291);
            pc(39684, 1, 4);
            int var9 = H();
            H(alu("inc", var9));
            pc(39685, 1, 10);
            wMem(HL(), 16, 58294);
            pc(39687, 1, 4);
            int var10 = H();
            H(alu("inc", var10));
            pc(39688, 1, 10);
            wMem(HL(), 8, 58297);
            pc(39690, 1, 4);
            int var11 = H();
            H(alu("inc", var11));
            pc(39691, 1, 10);
            wMem(HL(), 4, 58300);
         }

         pc(39693, 1, 4);
         A(L());
         pc(39694, 1, 7);
         int var1 = A();
         A(alu("add", var1, 32));
         pc(39696, 1, 4);
         L(A());
         pc(39697, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            pc(39703, 1, 4);
            int var12 = H();
            H(alu("inc", var12));
            pc(39704, 1, 4);
            C(H());
            pc(39705, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39707, 1, 10);
               return;
            }

            tstates(5);
         } else {
            pc(39699, 1, 4);
            H(C());
            pc(39700, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39702, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $c5_9AF7: version 5 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L).
   // Evidencia: 36629 corridas en r4 (las 8 versiones se usaron).
   // @abstraccion Cancha
   public void drawPitchDiagonalBodyV5() {
      boolean entry = false;
      if(isNextPC(58342)) {
         entry = true;
      }

      while(true) {
         if(entry) {
            entry = false;
         } else {
            pc(39671, 1, 7);
            int var2 = E();
            wMem(HL(), var2, 58320);
            pc(39672, 1, 4);
            int var3 = H();
            H(alu("inc", var3));
            pc(39673, 1, 7);
            int var4 = D();
            wMem(HL(), var4, 58322);
            pc(39674, 1, 4);
            int var5 = H();
            H(alu("inc", var5));
            pc(39675, 1, 10);
            wMem(HL(), 2, 58324);
            pc(39677, 1, 4);
            int var6 = H();
            H(alu("inc", var6));
            pc(39678, 1, 10);
            wMem(HL(), 1, 58327);
            pc(39680, 1, 4);
            int var7 = H();
            H(alu("inc", var7));
            pc(39681, 1, 4);
            int var8 = L();
            L(alu("inc", var8));
            pc(39682, 1, 10);
            wMem(HL(), 128, 58331);
            pc(39684, 1, 4);
            int var9 = H();
            H(alu("inc", var9));
            pc(39685, 1, 10);
            wMem(HL(), 64, 58334);
            pc(39687, 1, 4);
            int var10 = H();
            H(alu("inc", var10));
            pc(39688, 1, 10);
            wMem(HL(), 32, 58337);
            pc(39690, 1, 4);
            int var11 = H();
            H(alu("inc", var11));
            pc(39691, 1, 10);
            wMem(HL(), 16, 58340);
         }

         pc(39693, 1, 4);
         A(L());
         pc(39694, 1, 7);
         int var1 = A();
         A(alu("add", var1, 32));
         pc(39696, 1, 4);
         L(A());
         pc(39697, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            pc(39703, 1, 4);
            int var12 = H();
            H(alu("inc", var12));
            pc(39704, 1, 4);
            C(H());
            pc(39705, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39707, 1, 10);
               return;
            }

            tstates(5);
         } else {
            pc(39699, 1, 4);
            H(C());
            pc(39700, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39702, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $c6_9AF7: version 6 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L).
   // Evidencia: 36629 corridas en r4 (las 8 versiones se usaron).
   // @abstraccion Cancha
   public void drawPitchDiagonalBodyV6() {
      boolean entry = false;
      if(isNextPC(58382)) {
         entry = true;
      }

      while(true) {
         if(entry) {
            entry = false;
         } else {
            pc(39671, 1, 7);
            int var2 = E();
            wMem(HL(), var2, 58360);
            pc(39672, 1, 4);
            int var3 = H();
            H(alu("inc", var3));
            pc(39673, 1, 7);
            int var4 = D();
            wMem(HL(), var4, 58362);
            pc(39674, 1, 4);
            int var5 = H();
            H(alu("inc", var5));
            pc(39675, 1, 10);
            wMem(HL(), 8, 58364);
            pc(39677, 1, 4);
            int var6 = H();
            H(alu("inc", var6));
            pc(39678, 1, 10);
            wMem(HL(), 4, 58367);
            pc(39680, 1, 4);
            int var7 = H();
            H(alu("inc", var7));
            pc(39681, 1, 10);
            wMem(HL(), 2, 58370);
            pc(39683, 1, 4);
            int var8 = H();
            H(alu("inc", var8));
            pc(39684, 1, 10);
            wMem(HL(), 1, 58373);
            pc(39686, 1, 4);
            int var9 = H();
            H(alu("inc", var9));
            pc(39687, 1, 4);
            int var10 = L();
            L(alu("inc", var10));
            pc(39688, 1, 10);
            wMem(HL(), 128, 58377);
            pc(39690, 1, 4);
            int var11 = H();
            H(alu("inc", var11));
            pc(39691, 1, 10);
            wMem(HL(), 64, 58380);
         }

         pc(39693, 1, 4);
         A(L());
         pc(39694, 1, 7);
         int var1 = A();
         A(alu("add", var1, 32));
         pc(39696, 1, 4);
         L(A());
         pc(39697, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            pc(39703, 1, 4);
            int var12 = H();
            H(alu("inc", var12));
            pc(39704, 1, 4);
            C(H());
            pc(39705, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39707, 1, 10);
               return;
            }

            tstates(5);
         } else {
            pc(39699, 1, 4);
            H(C());
            pc(39700, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39702, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $c7_9AF7: version 7 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L).
   // Evidencia: 36629 corridas en r4 (las 8 versiones se usaron).
   // @abstraccion Cancha
   public void drawPitchDiagonalBodyV7() {
      boolean entry = false;
      if(isNextPC(58422)) {
         entry = true;
      }

      while(true) {
         if(entry) {
            entry = false;
         } else {
            pc(39671, 1, 7);
            int var2 = E();
            wMem(HL(), var2, 58400);
            pc(39672, 1, 4);
            int var3 = H();
            H(alu("inc", var3));
            pc(39673, 1, 7);
            int var4 = D();
            wMem(HL(), var4, 58402);
            pc(39674, 1, 4);
            int var5 = H();
            H(alu("inc", var5));
            pc(39675, 1, 10);
            wMem(HL(), 32, 58404);
            pc(39677, 1, 4);
            int var6 = H();
            H(alu("inc", var6));
            pc(39678, 1, 10);
            wMem(HL(), 16, 58407);
            pc(39680, 1, 4);
            int var7 = H();
            H(alu("inc", var7));
            pc(39681, 1, 10);
            wMem(HL(), 8, 58410);
            pc(39683, 1, 4);
            int var8 = H();
            H(alu("inc", var8));
            pc(39684, 1, 10);
            wMem(HL(), 4, 58413);
            pc(39686, 1, 4);
            int var9 = H();
            H(alu("inc", var9));
            pc(39687, 1, 10);
            wMem(HL(), 2, 58416);
            pc(39689, 1, 4);
            int var10 = H();
            H(alu("inc", var10));
            pc(39690, 1, 10);
            wMem(HL(), 1, 58419);
            pc(39692, 1, 4);
            int var11 = L();
            L(alu("inc", var11));
         }

         pc(39693, 1, 4);
         A(L());
         pc(39694, 1, 7);
         int var1 = A();
         A(alu("add", var1, 32));
         pc(39696, 1, 4);
         L(A());
         pc(39697, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            pc(39703, 1, 4);
            int var12 = H();
            H(alu("inc", var12));
            pc(39704, 1, 4);
            C(H());
            pc(39705, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39707, 1, 10);
               return;
            }

            tstates(5);
         } else {
            pc(39699, 1, 4);
            H(C());
            pc(39700, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               pc(39702, 1, 10);
               return;
            }

            tstates(5);
         }
      }
   }

   // $FCFC: destino del vector IM 2 (la tabla de $FE00 esta llena de $FC): JP a matchInterruptHandler. Lo llama interruptTo.
   // @abstraccion Partido
   public void interruptVectorJump() {
      pc(64764, 1, 10);
      matchInterruptHandler();
      if(!unwinding()) {
         ;
      }
   }

   // $FD37: menu de control de un jugador: pregunta "Keyboard or joystick? (K/J)"; con K llama 5 veces a redefineOneKey (Fire, Right, Left, Down, Up).
   // INCIERTO: la rama de joystick (Kempston o Sinclair) no se leyo entera.
   // Evidencia: textos en $FDE0-$FE4B; las 5 llamadas a $FEA8.
   // @abstraccion Control
   public void defineControlsMenu() {
      int var20;
      do {
         pc(64823, 1, 17);
         push(64826);
         int var1 = SP();
         printKeyAnswer();
         if(returned(var1)) {
            return;
         }

         pc(64826, 1, 7);
         int var2 = A();
         alu("cp", var2, 75);
         pc(64828, 1, 7);
         if(flag(64, false)) {
            tstates(5);
            pc(64888, 1, 10);
            DE(65075);
            pc(64891, 1, 10);
            HL(18445);
            pc(64894, 1, 17);
            push(64897);
            int var30 = SP();
            redefineOneKey();
            if(unwinding()) {
               return;
            }

            if(returned(var30)) {
               return;
            }

            pc(64897, 1, 7);
            L(77);
            pc(64899, 1, 17);
            push(64902);
            int var31 = SP();
            redefineOneKey();
            if(unwinding()) {
               return;
            }

            if(returned(var31)) {
               return;
            }

            pc(64902, 1, 7);
            L(141);
            pc(64904, 1, 17);
            push(64907);
            int var32 = SP();
            redefineOneKey();
            if(unwinding()) {
               return;
            }

            if(returned(var32)) {
               return;
            }

            pc(64907, 1, 7);
            L(205);
            pc(64909, 1, 17);
            push(64912);
            int var33 = SP();
            redefineOneKey();
            if(unwinding()) {
               return;
            }

            if(returned(var33)) {
               return;
            }

            pc(64912, 1, 10);
            HL(20493);
            pc(64915, 1, 17);
            push(64918);
            int var34 = SP();
            redefineOneKey();
            if(unwinding()) {
               return;
            }

            if(returned(var34)) {
               return;
            }
         } else {
            pc(64830, 1, 10);
            DE(65026);
            pc(64833, 1, 7);
            B(27);
            pc(64835, 1, 10);
            HL(16576);
            pc(64838, 1, 17);
            push(64841);
            int var3 = SP();
            drawText();
            if(returned(var3)) {
               return;
            }

            pc(64841, 1, 10);
            DE(19283);
            pc(64844, 1, 17);
            push(64847);
            int var4 = SP();
            waitKeyOneOfTwo();
            if(returned(var4)) {
               return;
            }

            pc(64847, 1, 17);
            push(64850);
            int var5 = SP();
            printKeyAnswer();
            if(returned(var5)) {
               return;
            }

            pc(64850, 1, 17);
            push(64853);
            int var6 = SP();
            selectControlTableEntry();
            if(unwinding()) {
               return;
            }

            if(returned(var6)) {
               return;
            }

            pc(64853, 1, 11);
            push(HL());
            pc(64854, 1, 10);
            HL(65102);
            pc(64857, 1, 7);
            int var7 = A();
            alu("cp", var7, 75);
            pc(64859, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               pc(64861, 1, 10);
               HL(37417);
            }

            pc(64864, 1, 10);
            BC(10);
            pc(64867, 2, 21);
            ldir(64867);
            pc(64869, 1, 10);
            DE(pop());
            pc(64870, 1, 7);
            int var8 = A();
            A(alu("sub", var8, 75));
            pc(64872, 1, 7);
            int var9 = A();
            wMem(DE(), var9, 64872);
            pc(64873, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               pc(64875, 1, 4);
               A(E());
               pc(64876, 1, 7);
               int var10 = A();
               alu("cp", var10, 202);
               pc(64878, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  pc(64880, 1, 7);
                  L(61);
               }

               pc(64882, 1, 7);
               C(10);
               pc(64884, 2, 21);
               ldir(64884);
               pc(64886, 1, 12);
            }
         }

         pc(64918, 1, 10);
         DE(65053);
         pc(64921, 1, 7);
         B(22);
         pc(64923, 1, 10);
         HL(20704);
         pc(64926, 1, 17);
         push(64929);
         int var11 = SP();
         drawText();
         if(returned(var11)) {
            return;
         }

         pc(64929, 1, 10);
         DE(22862);
         pc(64932, 1, 17);
         push(64935);
         int var12 = SP();
         waitKeyOneOfTwo();
         if(returned(var12)) {
            return;
         }

         pc(64935, 1, 7);
         int var13 = A();
         alu("cp", var13, 89);
         pc(64937, 1, 10);
         if(!flag(64, true)) {
            pc(64940, 1, 10);
            HL(64998);
            pc(64943, 1, 11);
            int var21 = mem(HL(), 64943);
            int var22 = alu("inc", var21);
            wMem(HL(), var22, 64943);
            pc(64944, 1, 7);
            A(mem(HL(), 64944));
            pc(64945, 1, 7);
            int var23 = A();
            alu("cp", var23, 51);
            pc(64947, 1, 10);
            if(!flag(1, false)) {
               pc(64950, 1, 10);
               HL(64768);
               pc(64953, 1, 10);

               while(true) {
                  pc(56449, 1, 7);
                  B(8);
                  pc(56451, 1, 4);
                  A(L());

                  while(true) {
                     pc(56452, 1, 4);
                     int var24 = A();
                     A(alu("rrca", var24));
                     pc(56453, 2, 8);
                     int var25 = C();
                     C(alu("rl", var25));
                     pc(56455, 1, 8);
                     B(B() - 1 & 255);
                     if(B() == 0) {
                        pc(56457, 1, 7);
                        int var26 = C();
                        wMem(HL(), var26, 56457);
                        pc(56458, 1, 4);
                        int var27 = L();
                        L(alu("inc", var27));
                        pc(56459, 1, 4);
                        A(L());
                        pc(56460, 1, 4);
                        int var28 = A();
                        int var29 = A();
                        A(alu("and", var29, var28));
                        pc(56461, 1, 7);
                        if(!flag(64, true)) {
                           pc(56463, 1, 10);
                           pc(55650, 1, 10);
                           HL(55680);
                           pc(55653, 1, 10);
                           DE(23296);
                           pc(55656, 1, 10);
                           BC(768);
                           pc(55659, 2, 21);
                           ldir(55659);
                           pc(55661, 1, 10);
                           SP(56417);
                           pc(55664, 1, 10);
                           pc(23572, 1, 10);
                           menuStart();
                           if(unwinding()) {
                              return;
                           }

                           return;
                        }

                        tstates(5);
                        break;
                     }

                     tstates(5);
                  }
               }
            }
         }

         pc(64767, 1, 4);
         ei();
         pc(64768, 1, 10);
         HL(16384);
         pc(64771, 1, 4);
         A(L());
         pc(64772, 1, 13);
         int var14 = A();
         wMem(37415, var14, 64772);
         pc(64775, 1, 7);
         int var15 = A();
         wMem(HL(), var15, 64775);
         pc(64776, 1, 10);
         DE(16385);
         pc(64779, 1, 10);
         BC(6143);
         pc(64782, 2, 21);
         ldir(64782);
         pc(64784, 1, 10);
         HL(65310);
         pc(64787, 1, 17);
         push(64790);
         int var16 = SP();
         fillAttributeRects();
         if(returned(var16)) {
            return;
         }

         pc(64790, 1, 4);
         ei();
         pc(64791, 1, 10);
         DE(64956);
         pc(64794, 1, 10);
         HL(16416);
         pc(64797, 1, 7);
         B(43);
         pc(64799, 1, 17);
         push(64802);
         int var17 = SP();
         drawText();
         if(returned(var17)) {
            return;
         }

         pc(64802, 1, 10);
         DE(64999);
         pc(64805, 1, 7);
         L(128);
         pc(64807, 1, 7);
         B(27);
         pc(64809, 1, 17);
         push(64812);
         int var18 = SP();
         drawText();
         if(returned(var18)) {
            return;
         }

         pc(64812, 1, 7);
         A(32);
         pc(64814, 1, 13);
         int var19 = A();
         wMem(65101, var19, 64814);
         pc(64817, 1, 10);
         DE(19274);
         pc(64820, 1, 17);
         push(64823);
         var20 = SP();
         waitKeyOneOfTwo();
      } while(!returned(var20));

   }

   // $FE58: espera una tecla que sea E o D (waitKeyUppercase); la devuelve en A.
   // Evidencia: las preguntas "(K/S)" y "(Y/N)" de la pantalla de teclas.
   // @abstraccion Teclado
   public void waitKeyOneOfTwo() {
      label32: {
         label31: {
            int var1;
            int var2;
            int var3;
            int var4;
            if(isNextPC(65115)) {
               pc(65115, 1, 4);
               var1 = E();
               var2 = A();
               alu("cp", var2, var1);
               pc(65116, 1, 5);
               if(flag(64, false)) {
                  break label32;
               }

               pc(65117, 1, 4);
               var3 = D();
               var4 = A();
               alu("cp", var4, var3);
               pc(65118, 1, 7);
               if(!flag(64, true)) {
                  break label31;
               }

               tstates(5);
            }

            while(true) {
               pc(65112, 1, 17);
               push(65115);
               int var5 = SP();
               waitKeyUppercase();
               if(returned(var5)) {
                  return;
               }

               pc(65115, 1, 4);
               var1 = E();
               var2 = A();
               alu("cp", var2, var1);
               pc(65116, 1, 5);
               if(flag(64, false)) {
                  break label32;
               }

               pc(65117, 1, 4);
               var3 = D();
               var4 = A();
               alu("cp", var4, var3);
               pc(65118, 1, 7);
               if(!flag(64, true)) {
                  break;
               }

               tstates(5);
            }
         }

         pc(65120, 1, 10);
         return;
      }

      tstates(6);
   }

   // $FE61: menu: espera una tecla nueva de la ROM (bit 5 de FLAGS, IY+1), la toma de LAST_K ($5C08) y la pasa a mayuscula.
   // Evidencia: bit(5, IY+1), mem($5C08), comparaciones con "a" y "{".
   // @abstraccion Teclado
   public void waitKeyUppercase() {
      label26: {
         if(isNextPC(65125)) {
            pc(65125, 1, 7);
            if(!flag(64, false)) {
               break label26;
            }

            tstates(5);
         }

         while(true) {
            pc(65121, 2, 20);
            int var6 = mem(IY() + 1, 65121);
            bit(5, var6);
            pc(65125, 1, 7);
            if(!flag(64, false)) {
               break;
            }

            tstates(5);
         }
      }

      pc(65127, 2, 23);
      int var1 = IY() + 1;
      int var2 = mem(var1, 65127) & -33;
      wMem(var1, var2, 65127);
      pc(65131, 1, 13);
      A(mem(23560, 65131));
      pc(65134, 1, 7);
      int var3 = A();
      alu("cp", var3, 97);
      pc(65136, 1, 5);
      if(flag(1, false)) {
         tstates(6);
      } else {
         pc(65137, 1, 7);
         int var4 = A();
         alu("cp", var4, 123);
         pc(65139, 1, 5);
         if(flag(1, true)) {
            tstates(6);
         } else {
            pc(65140, 1, 7);
            int var5 = A();
            A(alu("sub", var5, 32));
            pc(65142, 1, 10);
         }
      }
   }

   // $FE77: escribe la tecla elegida en $FE4C y la dibuja al final de la linea de la pregunta (columna 28).
   // @abstraccion Teclado
   public void printKeyAnswer() {
      pc(65143, 1, 10);
      DE(65100);
      pc(65146, 1, 7);
      int var1 = A();
      wMem(DE(), var1, 65146);
      pc(65147, 1, 7);
      B(2);
      pc(65149, 1, 4);
      A(L());
      pc(65150, 1, 7);
      int var2 = A();
      A(alu("and", var2, 224));
      pc(65152, 1, 7);
      int var3 = A();
      A(alu("or", var3, 28));
      pc(65154, 1, 4);
      L(A());
      pc(65155, 1, 17);
      push(65158);
      int var4 = SP();
      drawText();
      if(!returned(var4)) {
         pc(65158, 1, 13);
         A(mem(65100, 65158));
         pc(65161, 1, 10);
      }
   }

   // $FE8A: menu: elige la tabla del jugador que se esta configurando ($FDE6 = "1" -> P1_CONTROL_TABLE y nombres en $7D6C; si no P2_CONTROL_TABLE y $7D76) y le suma el indice de tecla ($9227).
   // INCIERTO: el contenido de $7D6C/$7D76 (en la memoria inicial dice "SINCLAIR  KEMPSTON  ").
   // @abstraccion Control
   public void selectControlTableEntry() {
      pc(65162, 1, 13);
      int var1 = A();
      wMem(65181, var1, 65162);
      pc(65165, 2, 20);
      BC(mem16(37415, 65165));
      pc(65169, 1, 13);
      A(mem(64998, 65169));
      pc(65172, 1, 7);
      int var2 = A();
      alu("cp", var2, 49);
      pc(65174, 1, 10);
      DE(P1_CONTROL_TABLE);
      pc(65177, 1, 10);
      HL(CONTROL_NAMES);
      pc(65180, 1, 7);
      A(mem(65181, 65180));
      pc(65182, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         pc(65184, 1, 7);
         E(212);
         pc(65186, 1, 7);
         L(118);
      }

      pc(65188, 1, 11);
      int var3 = BC();
      int var4 = HL();
      HL(alu("add16", var4, var3));
      pc(65189, 1, 4);
      exHLDE();
      pc(65190, 1, 11);
      int var5 = BC();
      int var6 = HL();
      HL(alu("add16", var6, var5));
      pc(65191, 1, 10);
   }

   // $FEA8: menu de redefinir teclas: muestra un rotulo (Fire, Right, Left, Down, Up), espera una tecla, rechaza B, V y T (fijas del juego), busca en que semifila y bit esta (barre las 8 semifilas con las interrupciones cortadas) y guarda el par (semifila, mascara) en la tabla de control del jugador.
   // Entrada: DE = texto del rotulo, HL = posicion en pantalla. Acepta A-Z, 0-9, punto y Enter.
   // Evidencia: in( en $FEEC (36 lecturas, 10 corridas); escribe $7FCA.. desde $FF13/$FF15 (unicos escritores de la tabla en r4); comparaciones con 66, 86 y 84.
   // @abstraccion Control
   public void redefineOneKey() {
      pc(65192, 1, 7);
      B(5);
      pc(65194, 1, 17);
      push(65197);
      int var1 = SP();
      drawText();
      if(!returned(var1)) {
         pc(65197, 1, 11);
         push(DE());
         pc(65198, 1, 11);
         push(HL());

         while(true) {
            while(true) {
               pc(65199, 1, 17);
               push(65202);
               int var2 = SP();
               waitKeyUppercase();
               if(returned(var2)) {
                  return;
               }

               label86: {
                  label87: {
                     pc(65202, 1, 7);
                     int var3 = A();
                     alu("cp", var3, 65);
                     pc(65204, 1, 7);
                     if(flag(1, false)) {
                        tstates(5);
                     } else {
                        pc(65206, 1, 7);
                        int var4 = A();
                        alu("cp", var4, 91);
                        pc(65208, 1, 7);
                        if(flag(1, false)) {
                           tstates(5);
                           break label87;
                        }
                     }

                     pc(65210, 1, 7);
                     int var5 = A();
                     alu("cp", var5, 46);
                     pc(65212, 1, 7);
                     if(flag(64, false)) {
                        tstates(5);
                     } else {
                        label91: {
                           pc(65214, 1, 7);
                           int var6 = A();
                           alu("cp", var6, 48);
                           pc(65216, 1, 7);
                           if(flag(1, false)) {
                              tstates(5);
                           } else {
                              pc(65218, 1, 7);
                              int var7 = A();
                              alu("cp", var7, 58);
                              pc(65220, 1, 7);
                              if(flag(1, false)) {
                                 tstates(5);
                                 break label91;
                              }
                           }

                           pc(65222, 1, 7);
                           int var8 = A();
                           alu("cp", var8, 13);
                           pc(65224, 1, 7);
                           if(flag(64, true)) {
                              tstates(5);
                              continue;
                           }

                           pc(65226, 1, 7);
                           A(101);
                           pc(65228, 1, 13);
                           int var9 = A();
                           wMem(65100, var9, 65228);
                           pc(65231, 1, 7);
                           A(110);
                           pc(65233, 1, 12);
                           break label86;
                        }
                     }
                  }

                  pc(65235, 1, 7);
                  int var26 = A();
                  alu("cp", var26, 66);
                  pc(65237, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     continue;
                  }

                  pc(65239, 1, 7);
                  int var27 = A();
                  alu("cp", var27, 86);
                  pc(65241, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     continue;
                  }

                  pc(65243, 1, 7);
                  int var28 = A();
                  alu("cp", var28, 84);
                  pc(65245, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     continue;
                  }

                  pc(65247, 1, 13);
                  int var29 = A();
                  wMem(65100, var29, 65247);
                  pc(65250, 1, 7);
                  A(32);
               }

               pc(65252, 1, 13);
               int var10 = A();
               wMem(65101, var10, 65252);
               pc(65255, 1, 10);
               // barre las 8 semifilas desde 0x7F buscando la tecla apretada (bits 0-4)
               BC(2175);
               pc(65258, 1, 4);
               di();

               while(true) {
                  pc(65259, 1, 4);
                  A(C());
                  pc(65260, 1, 11);
                  A(in(A() << 8 | PORT_KEYBOARD, 65260));
                  pc(65262, 1, 7);
                  int var11 = A();
                  A(alu("or", var11, 224));
                  pc(65264, 1, 4);
                  int var12 = A();
                  A(alu("cpl", var12));
                  pc(65265, 1, 4);
                  int var13 = A();
                  int var14 = A();
                  A(alu("and", var14, var13));
                  pc(65266, 1, 7);
                  if(flag(64, true)) {
                     tstates(5);
                     pc(65275, 1, 4);
                     ei();
                     pc(65276, 1, 4);
                     B(A());
                     pc(65277, 1, 10);
                     HL(pop());
                     pc(65278, 1, 11);
                     push(HL());
                     pc(65279, 1, 11);
                     push(BC());
                     pc(65280, 1, 13);
                     A(mem(65100, 65280));
                     pc(65283, 1, 17);
                     push(65286);
                     int var16 = SP();
                     printKeyAnswer();
                     if(returned(var16)) {
                        return;
                     }

                     pc(65286, 1, 17);
                     push(65289);
                     int var17 = SP();
                     selectControlTableEntry();
                     if(unwinding()) {
                        return;
                     }

                     if(returned(var17)) {
                        return;
                     }

                     pc(65289, 1, 13);
                     A(mem(65100, 65289));
                     pc(65292, 1, 7);
                     int var18 = A();
                     wMem(DE(), var18, 65292);
                     pc(65293, 1, 6);
                     DE(inc16(DE()));
                     pc(65294, 1, 13);
                     A(mem(65101, 65294));
                     pc(65297, 1, 7);
                     int var19 = A();
                     wMem(DE(), var19, 65297);
                     pc(65298, 1, 10);
                     BC(pop());
                     pc(65299, 1, 7);
                     int var20 = C();
                     wMem(HL(), var20, 65299);
                     pc(65300, 1, 6);
                     HL(inc16(HL()));
                     pc(65301, 1, 7);
                     int var21 = B();
                     wMem(HL(), var21, 65301);
                     pc(65302, 1, 10);
                     HL(37415);
                     pc(65305, 1, 11);
                     int var22 = mem(HL(), 65305);
                     int var23 = alu("inc", var22);
                     wMem(HL(), var23, 65305);
                     pc(65306, 1, 11);
                     int var24 = mem(HL(), 65306);
                     int var25 = alu("inc", var24);
                     wMem(HL(), var25, 65306);
                     pc(65307, 1, 10);
                     HL(pop());
                     pc(65308, 1, 10);
                     DE(pop());
                     pc(65309, 1, 10);
                     return;
                  }

                  pc(65268, 2, 8);
                  int var15 = C();
                  C(alu("rrc", var15));
                  pc(65270, 1, 8);
                  B(B() - 1 & 255);
                  if(B() == 0) {
                     pc(65272, 1, 4);
                     ei();
                     pc(65273, 1, 12);
                     break;
                  }

                  tstates(5);
               }
            }
         }
      }
   }

   // $FE5B: reentrada de waitKeyOneOfTwo en su comparacion (tramo generado por el traductor).
   // @abstraccion Teclado
   public void reenterWaitKeyOneOfTwo() {
      setNextAddress(65115);
      waitKeyOneOfTwo();
   }

   // $FE65: reentrada de waitKeyUppercase (tramo generado por el traductor).
   // @abstraccion Teclado
   public void reenterWaitKeyUppercase() {
      setNextAddress(65125);
      waitKeyUppercase();
   }

   protected boolean runTranslated(int var1) {
      if(pagedCopy(var1) == 26125) {
         swapRegistersAndReturn();
         return true;
      } else {
         return false;
      }
   }

   protected void start(int var1) {
      if(pagedCopy(var1) == 65125) {
         reenterWaitKeyUppercase();
      } else {
         goOnFrom(var1);
      }
   }

   protected void interruptTo(int var1) {
      int var2 = pagedCopy(var1);
      if(var2 == 56) {
         romMaskableInterrupt();
      } else if(var2 == 64764) {
         interruptVectorJump();
      } else {
         jump(var1);
      }
   }

   protected void returnTo(int var1) {
      int var2 = pagedCopy(var1);
      if(var2 == 64823) {
         defineControlsMenu();
      } else if(var2 == 65115) {
         reenterWaitKeyOneOfTwo();
      } else {
         goOnFrom(var1);
      }
   }

   private int $93CB_1(int[] var1, Object[] var2) {
      pc(46869, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         rollCrowdNoise();
         pc(46876, 1, 7);
         if(flag(64, true)) {
            tstates(5);
         } else {
            chooseCrowdSound();
            pc(46883, 1, 7);
            if(flag(64, false)) {
               tstates(5);
               triggerCrowdSound3();
            } else {
               triggerCrowdSound4();
            }
         }
      }

      dispatchMatchState();

      label335: {
         while(true) {
            pc(46902, 1, 7);
            int var26 = mem(HL(), 46902);
            int var27 = A();
            alu("cp", var27, var26);
            pc(46903, 1, 7);
            if(flag(64, false)) {
               tstates(5);
               loadMatchStateHandler();
               pc(46923, 1, 4);
               if(HL() != 47475) {
                  if(HL() == 47047) {
                     label315: {
                        // MATCH_STATE 0 y 2: espera del saque del medio
                        pc(47047, 1, 13);
                        A(mem(TIMER_START, 47047));
                        pc(47050, 1, 4);
                        int var33 = A();
                        int var34 = A();
                        A(alu("and", var34, var33));
                        pc(47051, 1, 7);
                        if(flag(64, true)) {
                           tstates(5);
                           waitKickoffCountdown();
                           pc(47142, 1, 7);
                           if(flag(64, false)) {
                              tstates(5);
                              startPlay();

                              while(true) {
                                 label291: {
                                    assignKickoffControl();
                                    pc(47200, 1, 7);
                                    if(flag(64, true)) {
                                       tstates(5);
                                       pc(47207, 1, 7);
                                       int var36 = A();
                                       alu("cp", var36, 9);
                                       pc(47209, 1, 7);
                                       if(flag(64, true)) {
                                          tstates(5);
                                          pc(47216, 1, 7);
                                          int var37 = A();
                                          alu("cp", var37, 137);
                                          pc(47218, 1, 7);
                                          if(flag(64, true)) {
                                             tstates(5);
                                             testKickoffTaker();
                                             pc(47236, 1, 7);
                                             if(flag(64, true)) {
                                                tstates(5);
                                             } else {
                                                giveBallToKickoffTaker();
                                             }
                                             break label291;
                                          }

                                          loadControlOfSecondTeam9();
                                       } else {
                                          loadControlOfFirstTeam9();
                                       }
                                    } else {
                                       loadControlOfFirstTeam8();
                                    }

                                    storeKickoffControl();
                                 }

                                 pc(47252, 2, 10);
                                 IY(dec16(IY()));
                                 pc(47254, 1, 8);
                                 B(B() - 1 & 255);
                                 if(B() == 0) {
                                    aimKickoffPass();
                                    pc(47267, 1, 7);
                                    if(flag(1, true)) {
                                       tstates(5);
                                    } else {
                                       pc(47269, 1, 7);
                                       E(88);
                                    }

                                    storeKickoffAim();
                                    break label315;
                                 }

                                 tstates(5);
                              }
                           }

                           pc(47144, 1, 7);
                           int var35 = A();
                           alu("cp", var35, 23);
                           pc(47146, 1, 7);
                           if(flag(1, false)) {
                              tstates(5);
                           } else {
                              blowKickoffWhistle();
                           }
                        } else {
                           testSpaceKey();
                           pc(47060, 1, 7);
                           if(flag(64, false)) {
                              tstates(5);
                              skipTeamsEntry();
                              pc(46960, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                              } else {
                                 selectKickoffLineupB();
                              }

                              while(true) {
                                 placeEntityForKickoff();
                                 pc(46972, 1, 7);
                                 if(flag(1, true)) {
                                    tstates(5);
                                 } else {
                                    pc(46974, 1, 7);
                                    E(96);
                                 }

                                 resetPlacedEntity();
                                 pc(47015, 1, 8);
                                 B(B() - 1 & 255);
                                 if(B() == 0) {
                                    markAllPlayersEntered();
                                    return 2;
                                 }

                                 tstates(5);
                              }
                           }

                           testTeamsReadyForKickoff();

                           while(true) {
                              testEntityStopped();
                              pc(47073, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                                 break;
                              }

                              testEntityOnPitch();
                              pc(47080, 1, 7);
                              if(flag(1, false)) {
                                 tstates(5);
                                 break;
                              }

                              testEntityJoystickIdle();
                              pc(47086, 1, 7);
                              if(flag(64, true)) {
                                 tstates(5);
                                 break;
                              }

                              pc(47088, 2, 10);
                              IY(dec16(IY()));
                              pc(47090, 1, 8);
                              B(B() - 1 & 255);
                              if(B() == 0) {
                                 testCameraArrived();
                                 pc(47102, 1, 7);
                                 if(flag(64, true)) {
                                    tstates(5);
                                 } else {
                                    startKickoffCountdown();
                                 }
                                 break;
                              }

                              tstates(5);
                           }
                        }

                        pc(47110, 1, 10);
                        break;
                     }
                  } else {
                     label355: {
                        if(HL() != 47303) {
                           if(HL() != 47657) {
                              if(HL() != 38058) {
                                 jump(HL());
                                 if(unwinding()) {
                                    var1[1] = var1[0];
                                    return 3;
                                 }

                                 return 1;
                              }
                           } else {
                              // MATCH_STATE 3: espera despues del gol
                              pc(47657, 1, 7);
                              A(125);
                              waitAfterGoal();
                              pc(47665, 1, 7);
                              if(flag(64, true)) {
                                 tstates(5);
                              } else {
                                 returnToCentreAfterGoal();
                                 pc(47679, 1, 7);
                                 if(flag(64, false)) {
                                    tstates(5);
                                 } else {
                                    pc(47681, 1, 7);
                                    A(128);
                                 }

                                 storeKickoffSide();
                              }

                              pc(47686, 1, 10);
                           }
                           break;
                        }

                        // MATCH_STATE 1: fin del tiempo, los equipos salen y se cambia de lado
                        pc(47303, 1, 16);
                        HL(mem16(CAMERA_X, 47303));
                        testCameraArrivedAtHalfEnd();
                        pc(47313, 1, 7);
                        if(flag(64, true)) {
                           tstates(5);
                        } else {
                           freezeRosterAtHalfEnd();
                        }

                        testSpaceKeyBeforeSideSwap();
                        pc(47326, 1, 7);
                        if(flag(64, false)) {
                           tstates(5);
                        } else {
                           waitTeamsLeftPitch();

                           while(true) {
                              pc(47335, 1, 7);
                              int var38 = mem(HL(), 47335);
                              int var39 = A();
                              alu("cp", var39, var38);
                              pc(47336, 1, 7);
                              if(flag(64, true)) {
                                 tstates(5);
                                 break label355;
                              }

                              pc(47338, 1, 6);
                              HL(inc16(HL()));
                              pc(47339, 1, 8);
                              B(B() - 1 & 255);
                              if(B() == 0) {
                                 break;
                              }

                              tstates(5);
                           }
                        }

                        swapSides();
                        pc(47359, 1, 7);
                        if(flag(1, false)) {
                           tstates(5);
                        } else {
                           testExtraTimePlayed();
                           pc(47365, 1, 7);
                           if(flag(64, true)) {
                              tstates(5);
                              break label335;
                           }

                           testExtraTimeOption();
                           pc(47371, 1, 7);
                           if(flag(64, false)) {
                              tstates(5);
                              break label335;
                           }

                           pc(47373, 1, 4);
                           A(L());
                           pc(47374, 1, 4);
                           int var40 = H();
                           int var41 = A();
                           alu("cp", var41, var40);
                           pc(47375, 1, 7);
                           if(flag(64, true)) {
                              tstates(5);
                              break label335;
                           }

                           computeExtraTimeLength();

                           while(true) {
                              divideByThree();
                              pc(47387, 1, 7);
                              if(!flag(1, true)) {
                                 startExtraTime();
                                 break;
                              }

                              tstates(5);
                           }
                        }

                        clearPlayersEntered();

                        while(true) {
                           pc(47428, 1, 7);
                           int var42 = A();
                           wMem(HL(), var42, 47428);
                           pc(47429, 1, 6);
                           HL(inc16(HL()));
                           pc(47430, 1, 8);
                           B(B() - 1 & 255);
                           if(B() == 0) {
                              clearEntitiesForNewHalf();

                              while(true) {
                                 clearEntityForNewHalf();
                                 pc(47455, 1, 8);
                                 B(B() - 1 & 255);
                                 if(B() == 0) {
                                    resetStateForNewHalf();
                                    return 2;
                                 }

                                 tstates(5);
                              }
                           }

                           tstates(5);
                        }
                     }
                  }

                  pc(47288, 1, 10);
                  break;
               }
            } else {
               pc(46905, 1, 6);
               HL(dec16(HL()));
               pc(46906, 1, 4);
               int var28 = C();
               C(alu("dec", var28));
               pc(46907, 1, 10);
               if(flag(128, true)) {
                  continue;
               }

               pc(46910, 1, 10);
            }

            // MATCH_STATE 0xC0 y reanudaciones: fin del tiempo y gol
            pc(47475, 1, 13);
            A(mem(TIMER_START, 47475));
            pc(47478, 1, 4);
            int var29 = A();
            int var30 = A();
            A(alu("and", var30, var29));
            pc(47479, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               testRestartStillWaiting();
               pc(47486, 1, 7);
               if(!flag(1, true)) {
                  pc(47488, 1, 10);
                  break;
               }

               tstates(5);
            }

            label235: {
               testHalfTimeSeconds();
               pc(47495, 1, 7);
               if(flag(64, true)) {
                  tstates(5);
               } else {
                  testHalfTimeMinutes();
                  pc(47505, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                     endHalf();
                     break label235;
                  }
               }

               gotoGoalCheck();
               pc(47538, 1, 10);
               if(!flag(128, true)) {
                  pc(47541, 1, 7);
                  int var31 = A();
                  alu("cp", var31, 129);
                  pc(47543, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                  } else {
                     testGoalHeight();
                     pc(47550, 1, 7);
                     if(flag(1, true)) {
                        tstates(5);
                     } else {
                        testGoalMouthTop();
                        pc(47557, 1, 7);
                        if(flag(1, false)) {
                           tstates(5);
                        } else {
                           pc(47559, 1, 7);
                           int var32 = A();
                           alu("cp", var32, 129);
                           pc(47561, 1, 7);
                           if(flag(1, true)) {
                              tstates(5);
                           } else {
                              testGoalOnlyInPlay();
                              pc(47568, 1, 7);
                              if(!flag(64, true)) {
                                 scoreGoal();
                                 pc(47577, 1, 7);
                                 if(flag(64, true)) {
                                    tstates(5);
                                 } else {
                                    pc(47579, 1, 6);
                                    HL(inc16(HL()));
                                 }

                                 label221: {
                                    incrementScore();
                                    pc(47608, 1, 10);
                                    if(!flag(128, false)) {
                                       findScorerOnScreen();

                                       while(true) {
                                          testEntityIsScorer();
                                          pc(47626, 1, 7);
                                          if(flag(64, false)) {
                                             tstates(5);
                                             startGoalCelebration();
                                             break label221;
                                          }

                                          pc(47628, 2, 10);
                                          IX(dec16(IX()));
                                          pc(47630, 1, 8);
                                          B(B() - 1 & 255);
                                          if(B() == 0) {
                                             break;
                                          }

                                          tstates(5);
                                       }
                                    }

                                    startGoalPause();
                                 }

                                 storeGoalState();
                                 break;
                              }

                              tstates(5);
                           }
                        }
                     }
                  }
               }
            }

            pc(47531, 1, 10);
            break;
         }

         return 2;
      }

      endMatch();
      pc(47403, 1, 7);
      if(flag(1, false)) {
         tstates(5);
         returnFinalScore();
         if(unwinding()) {
            var1[1] = var1[0];
            return 4;
         } else {
            return 5;
         }
      } else {
         restartMatchWithoutMenu();
         return 6;
      }
   }


   private int $93CB_4(int[] var1, Object[] var2) {
      label249: {
         label288: {
            // tarea 5 (periodo 3): plantel; con ROSTER_FROZEN no hace nada
            pc(43964, 1, 13);
            A(mem(ROSTER_FROZEN, 43964));
            pc(43967, 1, 4);
            int var196 = A();
            int var197 = A();
            A(alu("and", var197, var196));
            pc(43968, 1, 10);
            if(!flag(128, false)) {
               label289: {
                  beginRosterScan();

                  label244:
                  while(true) {
                     testEntityRecyclable();
                     pc(43982, 1, 7);
                     if(flag(64, true)) {
                        tstates(5);
                     } else {
                        label241: {
                           testRecyclableState();
                           pc(43988, 1, 10);
                           if(!flag(128, false)) {
                              pc(43991, 1, 7);
                              int var198 = A();
                              alu("cp", var198, 5);
                              pc(43993, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                                 break label241;
                              }
                           }

                           testRecyclableOffCamera();
                           pc(43998, 1, 10);
                           if(flag(1, false)) {
                              testTeamsEntering();
                              pc(44192, 1, 7);
                              if(!flag(64, true)) {
                                 testEntryInterval();
                                 pc(44204, 1, 7);
                                 if(flag(1, false)) {
                                    tstates(5);
                                    break;
                                 } else {
                                    findPlayerNotEntered();

                                    while(true) {
                                       pc(44217, 1, 7);
                                       A(mem(HL(), 44217));
                                       pc(44218, 1, 4);
                                       int var204 = A();
                                       int var205 = A();
                                       A(alu("and", var205, var204));
                                       pc(44219, 1, 7);
                                       if(flag(64, false)) {
                                          tstates(5);
                                          sendPlayerOntoPitch();
                                          break label244;
                                       }

                                       nextPlayerNotEntered();
                                       pc(44226, 1, 7);
                                       if(!flag(1, false)) {
                                          pc(44228, 1, 12);
                                          break label244;
                                       }

                                       tstates(5);
                                    }
                                 }
                              }

                              tstates(5);
                              testEntityBelongsToZone();
                              pc(44266, 1, 7);
                              if(flag(64, true)) {
                                 tstates(5);
                                 pc(44317, 1, 4);
                                 A(E());
                                 pc(44318, 1, 4);
                                 int var206 = A();
                                 int var207 = A();
                                 A(alu("and", var207, var206));
                                 pc(44319, 1, 7);
                                 if(flag(64, false)) {
                                    tstates(5);
                                 } else {
                                    randomStartNumber();
                                 }

                                 pc(44325, 1, 4);
                                 C(A());
                                 pc(44326, 1, 4);
                                 B(A());

                                 while(true) {
                                    pickPlayerNumberForZone();
                                    pc(44342, 1, 7);
                                    if(flag(1, false)) {
                                       tstates(5);
                                       testNumberAlreadyOnScreen();

                                       while(true) {
                                          compareIdentityOnScreen();
                                          pc(44389, 1, 7);
                                          if(flag(64, false)) {
                                             tstates(5);
                                             break;
                                          }

                                          nextEntityInIdentityScan();
                                          pc(44394, 1, 7);
                                          if(!flag(64, true)) {
                                             break label249;
                                          }

                                          tstates(5);
                                       }
                                    }

                                    nextNumberInZone();
                                    pc(44350, 1, 7);
                                    if(flag(64, true)) {
                                       tstates(5);
                                    } else {
                                       switchZoneToOtherTeam();
                                    }
                                 }
                              }

                              testInPlayForNumber7();
                              pc(44272, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                              } else {
                                 testEntityIsForward();
                                 pc(44281, 1, 7);
                                 if(flag(1, true)) {
                                    tstates(5);
                                    testMidfieldZone();
                                    pc(44291, 1, 7);
                                    if(flag(64, true)) {
                                       tstates(5);
                                    } else {
                                       beginSearchForNumber7();

                                       while(true) {
                                          testNumber7OnScreen();
                                          pc(44307, 1, 7);
                                          if(flag(64, false)) {
                                             tstates(5);
                                             break;
                                          }

                                          nextEntityInNumber7Search();
                                          pc(44312, 1, 7);
                                          if(!flag(64, true)) {
                                             pc(44314, 1, 10);
                                             break label249;
                                          }

                                          tstates(5);
                                       }
                                    }
                                 }
                              }

                              pc(44283, 1, 10);
                           }
                        }
                     }

                     pc(44001, 2, 10);
                     IY(dec16(IY()));
                     pc(44003, 1, 8);
                     B(B() - 1 & 255);
                     if(B() == 0) {
                        testCameraNearGoalEnd();
                        pc(44023, 1, 7);
                        if(flag(1, false)) {
                           tstates(5);
                        } else {
                           testCameraNearRightEnd();
                           pc(44030, 1, 7);
                           if(!flag(1, true)) {
                              break label289;
                           }

                           tstates(5);
                        }

                        countTeamsOnScreen();

                        while(true) {
                           countEntityTeam();
                           pc(44064, 1, 7);
                           if(flag(64, false)) {
                              tstates(5);
                              break label289;
                           }

                           pc(44066, 1, 7);
                           if(flag(1, true)) {
                              tstates(5);
                           } else {
                              pc(44068, 2, 10);
                              IX(inc16(IX()));
                           }

                           label215: {
                              countTeamEntity();
                              pc(44077, 1, 10);
                              if(!flag(128, false)) {
                                 pc(44080, 1, 7);
                                 int var199 = A();
                                 alu("cp", var199, 5);
                                 pc(44082, 1, 7);
                                 if(flag(1, true)) {
                                    tstates(5);
                                    break label215;
                                 }
                              }

                              testCountedEntityOffCamera();
                              pc(44087, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                              } else {
                                 testCountedEntityNotHuman();
                                 pc(44094, 1, 7);
                                 if(flag(64, true)) {
                                    tstates(5);
                                 } else {
                                    countTeamSpareEntity();
                                 }
                              }
                           }

                           pc(44099, 2, 10);
                           IY(dec16(IY()));
                           pc(44101, 1, 8);
                           B(B() - 1 & 255);
                           if(B() == 0) {
                              label189: {
                                 chooseTeamToReinforce();
                                 pc(44116, 1, 7);
                                 if(flag(1, false)) {
                                    tstates(5);
                                 } else {
                                    testSecondTeamHasSpare();
                                    pc(44122, 1, 7);
                                    if(flag(64, true)) {
                                       tstates(5);
                                       break label189;
                                    }
                                 }

                                 testFirstTeamHasSpare();
                                 pc(44129, 1, 7);
                                 if(flag(64, true)) {
                                    tstates(5);
                                 } else {
                                    fallBackToSecondTeamSpare();
                                    pc(44136, 1, 7);
                                    if(flag(64, true)) {
                                       tstates(5);
                                    } else {
                                       pc(44138, 1, 7);
                                       C(1);
                                    }
                                 }
                              }

                              while(true) {
                                 findEntityToReassign();
                                 pc(44145, 1, 7);
                                 if(flag(64, true)) {
                                    tstates(5);
                                 } else {
                                    label272: {
                                       testCandidateTeamMatchesChoice();
                                       pc(44153, 1, 10);
                                       if(!flag(128, true)) {
                                          pc(44156, 1, 4);
                                          A(C());
                                          pc(44157, 1, 4);
                                          int var202 = A();
                                          int var203 = A();
                                          A(alu("and", var203, var202));
                                          pc(44158, 1, 10);
                                          if(flag(128, true)) {
                                             break label272;
                                          }

                                          pc(44161, 1, 12);
                                       } else {
                                          pc(44163, 1, 4);
                                          A(C());
                                          pc(44164, 1, 4);
                                          int var200 = A();
                                          int var201 = A();
                                          A(alu("and", var201, var200));
                                          pc(44165, 1, 10);
                                          if(flag(128, false)) {
                                             break label272;
                                          }

                                          pc(44168, 1, 7);
                                          if(flag(64, true)) {
                                             tstates(5);
                                             break label288;
                                          }
                                       }

                                       testReassignCandidateOffCamera();
                                       pc(44173, 1, 7);
                                       if(flag(1, false)) {
                                          tstates(5);
                                          break label288;
                                       }
                                    }
                                 }

                                 pc(44175, 2, 10);
                                 IY(dec16(IY()));
                                 pc(44177, 1, 8);
                                 B(B() - 1 & 255);
                                 if(B() == 0) {
                                    break label244;
                                 }

                                 tstates(5);
                              }
                           }

                           tstates(5);
                        }
                     }

                     tstates(5);
                  }

                  pc(44179, 1, 10);
                  return 2;
               }
            }

            pc(44032, 1, 10);
            return 2;
         }

         reassignToAttackingSide();
      }

      assignPlayerToEntity();
      pc(44412, 1, 7);
      if(flag(1, false)) {
         tstates(5);
         return 0;
      } else {
         return 3;
      }
   }

   private int $93CB_5(int[] var1, Object[] var2) {
      while(true) {
         pc(50263, 1, 7);
         int var77 = mem(HL(), 50263);
         int var78 = A();
         alu("cp", var78, var77);
         pc(50264, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(50266, 1, 7);
            E(mem(HL(), 50266));
            pc(50267, 1, 4);
            int var79 = E();
            E(alu("dec", var79));
            pc(50268, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               pc(50270, 1, 7);
               int var80 = D();
               wMem(HL(), var80, 50270);
            }
         }

         pc(50271, 1, 6);
         HL(dec16(HL()));
         pc(50272, 1, 8);
         B(B() - 1 & 255);
         if(B() == 0) {
            pc(50274, 1, 4);
            int var81 = A();
            int var82 = A();
            A(alu("and", var82, var81));
            pc(50275, 1, 10);
            if(!flag(64, true)) {
               clearRunTargets();

               while(true) {
                  pc(50283, 1, 7);
                  int var83 = A();
                  wMem(HL(), var83, 50283);
                  pc(50284, 1, 6);
                  HL(dec16(HL()));
                  pc(50285, 1, 8);
                  B(B() - 1 & 255);
                  if(B() == 0) {
                     testBallOutFlags();
                     pc(50291, 1, 7);
                     if(flag(1, false)) {
                        tstates(5);
                     } else {
                        label251: {
                           pc(50293, 1, 10);
                           if(flag(128, true)) {
                              resetOutRecheck();
                           } else {
                              countOutRecheck();
                              pc(50303, 1, 7);
                              if(flag(64, false)) {
                                 tstates(5);
                                 break label251;
                              }

                              pc(50305, 1, 12);
                           }

                           pc(50312, 1, 10);
                           break;
                        }
                     }

                     label214: {
                        label268: {
                           decideRestart();
                           pc(50320, 1, 10);
                           if(flag(64, false)) {
                              awardFoul();
                              pc(50596, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                              } else {
                                 testFoulByDefendingSide();
                                 pc(50609, 1, 10);
                                 if(!flag(128, true)) {
                                    findPenaltyTaker();

                                    while(true) {
                                       while(true) {
                                          testPenaltyTakerCandidate();
                                          pc(50624, 1, 10);
                                          if(!flag(128, true)) {
                                             testPenaltyTakerControlled();
                                             pc(50632, 1, 7);
                                             if(!flag(64, false)) {
                                                awardPenalty();
                                                pc(50651, 1, 7);
                                                if(flag(1, false)) {
                                                   tstates(5);
                                                } else {
                                                   selectLeftPenaltySpot();
                                                }

                                                storePenaltySpot();
                                                break label268;
                                             }

                                             tstates(5);
                                          }
                                       }
                                    }
                                 }
                              }

                              awardFreeKick();
                              pc(50676, 1, 7);
                              if(flag(1, false)) {
                                 tstates(5);
                              } else {
                                 clampFreeKickTop();
                              }

                              testFreeKickBottom();
                              pc(50684, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                              } else {
                                 clampFreeKickBottom();
                              }

                              adjustFreeKickX();
                              pc(50700, 1, 7);
                              if(flag(1, true)) {
                                 tstates(5);
                              } else {
                                 storeFreeKickX();
                              }

                              pc(50705, 1, 10);
                           } else {
                              label209: {
                                 testOutOverTouchline();
                                 pc(50328, 1, 10);
                                 if(!flag(1, false)) {
                                    pc(50331, 1, 7);
                                    int var175 = A();
                                    alu("cp", var175, 166);
                                    pc(50333, 1, 10);
                                    if(!flag(1, true)) {
                                       pc(50336, 1, 7);
                                       int var176 = A();
                                       alu("cp", var176, 94);
                                       pc(50338, 1, 7);
                                       if(flag(1, false)) {
                                          tstates(5);
                                       } else {
                                          pc(50340, 1, 7);
                                          int var177 = A();
                                          alu("cp", var177, 129);
                                          pc(50342, 1, 7);
                                          if(flag(1, true)) {
                                             tstates(5);
                                          } else {
                                             testOutThroughGoalMouth();
                                             pc(50349, 1, 7);
                                             if(flag(1, true)) {
                                                tstates(5);
                                             } else {
                                                testGoalAlreadyCounted();
                                                pc(50355, 1, 10);
                                                if(flag(64, true)) {
                                                   break;
                                                }
                                             }
                                          }
                                       }

                                       label247: {
                                          testLastTouchSideAtGoalLine();
                                          pc(50362, 1, 7);
                                          if(flag(1, true)) {
                                             tstates(5);
                                             testRightEndForSideA();
                                             pc(50376, 1, 7);
                                             if(flag(64, false)) {
                                                tstates(5);
                                                break label247;
                                             }
                                          } else {
                                             testRightEndForSideB();
                                             pc(50368, 1, 7);
                                             if(flag(64, true)) {
                                                tstates(5);
                                                break label247;
                                             }

                                             pc(50370, 1, 12);
                                          }

                                          awardGoalKick();

                                          while(true) {
                                             findKeeperEntity();
                                             pc(50392, 1, 7);
                                             if(flag(64, false)) {
                                                tstates(5);
                                                placeGoalKick();
                                                break label214;
                                             }

                                             pc(50394, 2, 10);
                                             IY(dec16(IY()));
                                             pc(50396, 1, 8);
                                             B(B() - 1 & 255);
                                             if(B() == 0) {
                                                pc(50398, 1, 10);
                                                return 4;
                                             }

                                             tstates(5);
                                          }
                                       }

                                       awardCorner();
                                       pc(50438, 1, 7);
                                       if(flag(1, true)) {
                                          tstates(5);
                                          selectBottomCorner();
                                          pc(50460, 1, 7);
                                          if(flag(64, false)) {
                                             tstates(5);
                                          } else {
                                             selectBottomRightCorner();
                                          }
                                       } else {
                                          selectTopCorner();
                                          pc(50447, 1, 7);
                                          if(flag(64, false)) {
                                             tstates(5);
                                          } else {
                                             pc(50449, 1, 7);
                                             B(39);
                                             pc(50451, 1, 12);
                                          }
                                       }

                                       storeCornerSpot();
                                       break label209;
                                    }
                                 }

                                 pc(50480, 1, 7);
                                 A(197);
                              }

                              storeRestartState();
                              pc(50492, 1, 7);
                              if(flag(1, false)) {
                                 tstates(5);
                              } else {
                                 pc(50494, 1, 7);
                                 A(167);
                              }

                              storeRestartLineY();
                           }

                           findRestartTaker();

                           while(true) {
                              testRestartTakerCandidate();
                              pc(50514, 1, 10);
                              if(!flag(128, true)) {
                                 pc(50517, 1, 7);
                                 int var174 = A();
                                 A(alu("and", var174, 127));
                                 pc(50519, 1, 7);
                                 if(flag(64, false)) {
                                    tstates(5);
                                 } else {
                                    testCandidateNotHuman();
                                    pc(50525, 1, 7);
                                    if(flag(64, false)) {
                                       tstates(5);
                                       break;
                                    }
                                 }
                              }

                              pc(50527, 2, 10);
                              IY(dec16(IY()));
                              pc(50529, 1, 8);
                              B(B() - 1 & 255);
                              if(B() == 0) {
                                 pc(50531, 1, 10);
                                 return 4;
                              }

                              tstates(5);
                           }
                        }

                        assignRestartRole();
                     }

                     handBallToOtherTeam();
                     pc(50572, 1, 7);
                     if(flag(1, false)) {
                        tstates(5);
                     } else {
                        freeBallForRestart();
                     }

                     pc(50583, 1, 10);
                     break;
                  }

                  tstates(5);
               }
            }

            assignSupportRoles();
            if(unwinding()) {
               var1[1] = var1[0];
               return 2;
            }

            return 3;
         }

         tstates(5);
      }
   }

   private int $93CB_8(int[] var1, Object[] var2) {
      // tarea 3 (periodo 12): cartel de abajo
      pc(49758, 1, 13);
      A(mem(PAUSE_STATE, 49758));
      pc(49761, 1, 4);
      int var208 = A();
      int var209 = A();
      A(alu("and", var209, var208));
      pc(49762, 1, 10);
      if(flag(64, true)) {
         testPausedBanner();
         pc(49963, 1, 10);
         if(flag(1, false)) {
            return 2;
         }

         resetBannerAndTestSpaceKey();
         pc(49986, 1, 7);
         if(flag(64, false)) {
            tstates(5);
            drawAuthorCredit();
         } else {
            drawPausedBanner();
            pc(50009, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               selectExtraTimeText();
            }

            pc(50014, 1, 7);
            B(12);
            pc(50016, 1, 12);
         }
      } else {
         findBannerForState();

         label100:
         while(true) {
            pc(49773, 1, 7);
            int var210 = mem(HL(), 49773);
            int var211 = A();
            alu("cp", var211, var210);
            pc(49774, 1, 10);
            if(flag(64, false)) {
               testRestartBanner();
               pc(49856, 1, 10);
               if(!flag(1, true)) {
                  buildRestartBanner();
                  pc(49879, 1, 7);
                  if(flag(1, false)) {
                     tstates(5);
                  } else {
                     selectArrowRight();
                  }

                  storeBannerArrows();
                  pc(49914, 1, 7);
                  if(flag(1, false)) {
                     tstates(5);
                  } else {
                     pc(49916, 1, 6);
                     DE(inc16(DE()));
                  }

                  testBannerAlreadyDrawn();
                  pc(49921, 1, 7);
                  if(flag(64, true)) {
                     tstates(5);
                  } else {
                     drawRestartBanner();
                  }

                  showOtherSidePlayerName();
                  return 2;
               }

               testGoalBannerDrawn();
               pc(50094, 1, 10);
               if(flag(1, false)) {
                  return 2;
               }

               buildGoalBanner();

               while(true) {
                  copyScorerNameChar();
                  pc(50123, 1, 7);
                  if(flag(64, false)) {
                     tstates(5);
                  } else {
                     pc(50125, 1, 4);
                     C(B());
                  }

                  storeScorerNameChar();
                  pc(50133, 1, 7);
                  if(!flag(1, false)) {
                     appendScoresText();
                     pc(50163, 1, 10);
                     if(flag(128, false)) {
                        appendOwnGoalText();
                     } else {
                        finishGoalBanner();

                        while(true) {
                           pc(50175, 1, 6);
                           DE(inc16(DE()));
                           pc(50176, 1, 7);
                           int var212 = A();
                           wMem(DE(), var212, 50176);
                           pc(50177, 1, 8);
                           B(B() - 1 & 255);
                           if(B() == 0) {
                              creditGoalToPlayer();
                              pc(50187, 1, 10);
                              if(!flag(128, true)) {
                                 pc(50190, 1, 7);
                                 int var213 = A();
                                 A(alu("add", var213, 139));
                              }

                              incrementPlayerGoals();
                              break;
                           }

                           tstates(5);
                        }
                     }

                     drawGoalBanner();
                     break label100;
                  }

                  tstates(5);
               }
            }

            pc(49777, 1, 6);
            HL(dec16(HL()));
            pc(49778, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               showControlledPlayerNames();
               return 2;
            }

            tstates(5);
         }
      }

      drawBannerAndReturn();
      return 2;
   }

   private int $93CB_11(int[] var1, Object[] var2) {
      pc(53637, 1, 10);
      if(!flag(128, true)) {
         testCelebrationTimer();
         pc(53644, 1, 7);
         if(flag(64, true)) {
            tstates(5);
         } else {
            endGoalCelebration();
         }
      } else {
         label81: {
            pc(53657, 1, 7);
            if(flag(64, false)) {
               tstates(5);
               testScorerActionTimer();
               pc(53731, 1, 7);
               if(flag(64, true)) {
                  tstates(5);
                  break label81;
               }

               testScorerFireHeld();
               pc(53736, 1, 7);
               if(!flag(64, true)) {
                  scorerRunTarget();
                  pc(53746, 1, 7);
                  if(flag(1, false)) {
                     tstates(5);
                  } else {
                     scorerRunTargetForSideA();
                  }

                  label87: {
                     testScorerPassedTarget();
                     pc(53763, 1, 7);
                     if(flag(1, false)) {
                        tstates(5);
                        pc(53770, 1, 10);
                        AF(pop());
                        pc(53771, 1, 7);
                        if(flag(1, false)) {
                           tstates(5);
                           break label87;
                        }
                     } else {
                        pc(53765, 1, 10);
                        AF(pop());
                        pc(53766, 1, 7);
                        if(flag(1, true)) {
                           tstates(5);
                           break label87;
                        }

                        pc(53768, 1, 12);
                     }

                     testScorerLowEnough();
                     pc(53778, 1, 7);
                     if(!flag(1, false)) {
                        startCelebrationRun();
                        return 2;
                     }

                     tstates(5);
                  }

                  scorerRunsAtGoal();
                  return 4;
               }

               tstates(5);
            } else {
               celebrationRun();
               pc(53664, 1, 7);
               if(flag(1, false)) {
                  tstates(5);
                  celebrationDirectionBySide();
                  pc(53677, 1, 7);
                  if(flag(1, true)) {
                     tstates(5);
                  } else {
                     celebrationDirectionForSideB();
                  }

                  testCelebrationStarted();
                  pc(53686, 1, 7);
                  if(!flag(64, false)) {
                     holdCelebrationJoystick();
                     break label81;
                  }

                  tstates(5);
                  brakeBeforeCelebrating();
                  pc(53702, 1, 10);
                  if(flag(1, true)) {
                     return 3;
                  }

                  startCelebrationJump();
               } else {
                  pc(53666, 1, 7);
                  A(0);
                  pc(53668, 1, 12);
               }

               storeCelebrationPhase();
            }

            clearJoystickAndEndTurn();
         }
      }

      pc(53654, 1, 10);
      return 2;
   }

   private int $93CB_12(int[] var1, Object[] var2) {
      pc(45408, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         testOrderHasDirection();
         pc(45415, 1, 7);
         if(!flag(64, true)) {
            ageDirectionlessOrder();
            return 3;
         }

         tstates(5);
         orderDirectionFromJoystick();
         pc(45436, 1, 10);
         if(!flag(128, false)) {
            label69: {
               measureOrderDistanceToBall();
               pc(45452, 1, 7);
               if(flag(64, true)) {
                  tstates(5);
               } else {
                  testBallWithinChallengeRange();
                  pc(45459, 1, 7);
                  if(!flag(1, true)) {
                     testIdleForChallenge();
                     pc(45465, 1, 7);
                     if(flag(64, true)) {
                        tstates(5);
                        break label69;
                     }

                     label76: {
                        chooseChallengeByBallHeight();
                        pc(45470, 1, 10);
                        if(flag(128, false)) {
                           testSpeedForSlideTackle();
                           pc(45500, 1, 7);
                           if(flag(1, false)) {
                              tstates(5);
                              break label69;
                           }

                           pc(45502, 1, 7);
                           E(11);
                           pc(45504, 1, 12);
                        } else {
                           testBallLooseForJump();
                           pc(45479, 1, 7);
                           if(flag(1, true)) {
                              tstates(5);
                              break label69;
                           }

                           pc(45481, 1, 4);
                           int var178 = A();
                           int var179 = A();
                           A(alu("and", var179, var178));
                           pc(45482, 1, 7);
                           if(!flag(64, true)) {
                              startJump();
                              break label76;
                           }

                           tstates(5);
                           pc(45506, 1, 7);
                           E(12);
                        }

                        testNotLastToucher();
                        pc(45514, 1, 7);
                        if(flag(64, false)) {
                           tstates(5);
                           break label69;
                        }

                        pc(45516, 1, 7);
                        A(11);
                     }

                     startTimedChallenge();
                     break label69;
                  }

                  tstates(5);
               }

               testOrderEntityHasControl();
               pc(45532, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  testManualSwitchEnabled();
                  pc(45538, 1, 7);
                  if(!flag(64, true)) {
                     pc(45540, 1, 7);
                     B(7);
                     return 0;
                  }

                  tstates(5);
               }
            }

            pc(45524, 1, 10);
         }
      }

      return 2;
   }

   private int $93CB_14(int[] var1, Object[] var2) {
      // tarea 0 (periodo 12): orden de dibujo por profundidad
      pc(43866, 1, 13);
      A(mem(DRAW_ORDER_READY, 43866));
      pc(43869, 1, 4);
      int var185 = A();
      int var186 = A();
      A(alu("and", var186, var185));
      pc(43870, 1, 10);
      if(!flag(64, true)) {
         clearDrawOrderNext();

         while(true) {
            pc(43880, 1, 7);
            int var187 = A();
            wMem(HL(), var187, 43880);
            pc(43881, 1, 6);
            HL(inc16(HL()));
            pc(43882, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               resetDrawSortMinimum();

               while(true) {
                  snapshotEntityYs();
                  pc(43907, 1, 7);
                  if(!flag(64, true)) {
                     beginDrawSort();
                     if(unwinding()) {
                        var1[1] = var1[0];
                        return 3;
                     }

                     while(true) {
                        beginMinimumScan();
                        if(unwinding()) {
                           var1[1] = var1[0];
                           return 4;
                        }

                        while(true) {
                           compareWithMinimum();
                           if(unwinding()) {
                              var1[1] = var1[0];
                              return 5;
                           }

                           pc(43925, 1, 7);
                           if(flag(1, true)) {
                              tstates(5);
                           } else {
                              storeNewMinimum();
                           }

                           pc(43931, 1, 6);
                           HL(dec16(HL()));
                           pc(43932, 1, 8);
                           B(B() - 1 & 255);
                           if(B() == 0) {
                              emitFarthestRemaining();
                              pc(43955, 1, 10);
                              if(!flag(128, true)) {
                                 markDrawOrderReady();
                                 return 2;
                              }
                              break;
                           }

                           tstates(5);
                        }
                     }
                  }

                  tstates(5);
               }
            }

            tstates(5);
         }
      } else {
         return 2;
      }
   }

   private int $93CB_16(int[] var1, Object[] var2) {
      markPlayerLeftPitch();

      while(true) {
         pc(46064, 1, 7);
         A(mem(DE(), 46064));
         pc(46065, 1, 4);
         int var65 = A();
         int var66 = A();
         A(alu("and", var66, var65));
         pc(46066, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            testLeavingPlayerOnScreen();

            while(true) {
               pc(46076, 1, 7);
               int var67 = mem(HL(), 46076);
               int var68 = A();
               alu("cp", var68, var67);
               pc(46077, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
                  break;
               }

               pc(46079, 1, 6);
               HL(dec16(HL()));
               pc(46080, 1, 8);
               B(B() - 1 & 255);
               if(B() == 0) {
                  assignLeavingPlayer();
                  pc(46095, 1, 10);
                  if(!flag(128, true)) {
                     pc(46098, 1, 11);
                     int var69 = DE();
                     int var70 = HL();
                     HL(alu("add16", var70, var69));
                  }

                  placeLeavingPlayer();
                  return 2;
               }

               tstates(5);
            }
         }

         pc(46118, 1, 6);
         DE(dec16(DE()));
         pc(46119, 1, 4);
         int var71 = C();
         C(alu("dec", var71));
         pc(46120, 1, 7);
         if(!flag(64, true)) {
            return 2;
         }

         tstates(5);
      }
   }

   private int $93CB_18(int[] var1, Object[] var2) {
      pc(45579, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         measureCandidateAngle();
         pc(45598, 1, 7);
         if(flag(1, true)) {
            tstates(5);
         } else {
            pc(45600, 1, 4);
            int var180 = A();
            A(alu("cpl", var180));
            pc(45601, 1, 4);
            int var181 = A();
            A(alu("inc", var181));
         }

         pc(45602, 1, 7);
         int var182 = A();
         alu("cp", var182, 32);
         pc(45604, 1, 7);
         if(flag(1, false)) {
            tstates(5);
         } else {
            pc(45606, 1, 7);
            int var183 = A();
            alu("cp", var183, 112);
            pc(45608, 1, 7);
            if(flag(1, false)) {
               tstates(5);
               return 2;
            }

            pc(45610, 1, 7);
            int var184 = A();
            A(alu("and", var184, 16));
         }

         compareCandidateAngle();
         pc(45617, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(45619, 1, 7);
            if(flag(1, false)) {
               tstates(5);
               return 2;
            }

            storeBestAngle();
         }

         testCandidateNearer();
         pc(45632, 1, 7);
         if(flag(1, false)) {
            tstates(5);
         } else {
            storeSwitchCandidate();
         }
      }

      return 2;
   }


   private int $93CB_21(int[] var1, Object[] var2) {
      pc(46183, 1, 4);
      int var74 = A();
      A(alu("dec", var74));
      pc(46184, 1, 7);
      if(!flag(64, false)) {
         pc(46186, 1, 4);
         int var75 = A();
         A(alu("dec", var75));
         pc(46187, 1, 7);
         if(flag(64, false)) {
            tstates(5);
            return 2;
         } else {
            pc(46189, 1, 4);
            int var76 = A();
            A(alu("dec", var76));
            pc(46190, 1, 7);
            if(flag(64, false)) {
               tstates(5);
            } else {
               testTurnEntityIsScorer();
               pc(46198, 1, 7);
               if(!flag(64, true)) {
                  gotoGoalCelebration();
                  return 4;
               }

               tstates(5);
            }

            targetOwnPosition();
            return 3;
         }
      } else {
         label34: {
            tstates(5);
            targetTunnelAtHalfTime();
            pc(46221, 1, 7);
            if(flag(1, false)) {
               tstates(5);
            } else {
               testInFrontOfTunnel();
               pc(46228, 1, 7);
               if(!flag(1, true)) {
                  pc(46230, 1, 7);
                  A(20);
                  pc(46232, 1, 12);
                  break label34;
               }

               tstates(5);
            }

            pc(46234, 1, 7);
            A(65);
         }

         storeTunnelTargetY();
         return 5;
      }
   }

   private int $93CB_24(int[] var1, Object[] var2) {
      pc(46138, 1, 7);
      int var72 = A();
      alu("cp", var72, 65);
      pc(46140, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         testEntityStillEntering();
         pc(46146, 1, 7);
         if(flag(64, false)) {
            tstates(5);
            return 2;
         }
      }

      testTurnEntityFirePressed();
      pc(46153, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         testTurnEntityFireHeld();
         pc(46159, 1, 7);
         if(flag(64, true)) {
            tstates(5);
            return 2;
         }
      }

      label38: {
         testTurnEntityIdle();
         pc(46165, 1, 7);
         if(flag(64, false)) {
            tstates(5);
         } else {
            pc(46167, 1, 7);
            int var73 = A();
            alu("cp", var73, 13);
            pc(46169, 1, 7);
            if(flag(64, true)) {
               tstates(5);
               break label38;
            }
         }

         testPlayLive();
         pc(46175, 1, 10);
         if(flag(128, true)) {
            pc(46181, 1, 7);
            if(flag(64, false)) {
               tstates(5);
               return 0;
            }

            return 4;
         }
      }

      runLiveTurn();
      return 3;
   }

   private int $93CB_25(int[] var1, Object[] var2) {
      pc(45730, 1, 7);
      if(flag(1, true)) {
         tstates(5);
      } else {
         testControlledEntityOffCamera();
         pc(45735, 1, 7);
         if(!flag(1, true)) {
            beginOnCameraSwitchScan();

            while(true) {
               testNotSameEntity();
               pc(45748, 1, 7);
               if(flag(64, false)) {
                  tstates(5);
               } else {
                  testOnCameraSwitchCandidate();
                  pc(45753, 1, 7);
                  if(flag(1, false)) {
                     tstates(5);
                  } else {
                     testOnCameraCandidateVisible();
                     pc(45770, 1, 7);
                     if(flag(1, false)) {
                        tstates(5);
                     } else {
                        testOnCameraCandidateNearer();
                        pc(45778, 1, 7);
                        if(flag(1, false)) {
                           tstates(5);
                        } else {
                           storeOnCameraCandidate();
                        }
                     }
                  }
               }

               pc(45785, 2, 10);
               IX(dec16(IX()));
               pc(45787, 1, 8);
               B(B() - 1 & 255);
               if(B() == 0) {
                  pc(45789, 1, 10);
                  return 3;
               }

               tstates(5);
            }
         }

         tstates(5);
      }

      return 2;
   }

   private int $93CB_32(int[] var1, Object[] var2) {
      storeOrderAndNextEntity();
      pc(45342, 1, 10);
      if(flag(128, true)) {
         return 2;
      } else {
         testBallOwnerForControl();
         pc(45351, 1, 7);
         if(flag(1, false)) {
            tstates(5);
         } else {
            testOwnerCanTakeControl();
            pc(45363, 1, 7);
            if(flag(1, false)) {
               tstates(5);
            } else {
               beginControlHolderScan();

               while(true) {
                  testSameTeamAsOwner();
                  pc(45382, 1, 10);
                  if(!flag(128, false)) {
                     testHoldsControl();
                     pc(45390, 1, 10);
                     if(flag(64, true)) {
                        transferHumanControl();
                        return 3;
                     }
                  }

                  pc(45393, 2, 10);
                  IY(dec16(IY()));
                  pc(45395, 1, 8);
                  B(B() - 1 & 255);
                  if(B() == 0) {
                     break;
                  }

                  tstates(5);
               }
            }
         }

         pc(45397, 1, 10);
         return 4;
      }
   }

   private int $93CB_33(int[] var1, Object[] var2) {
      pc(37835, 1, 4);
      di();
      enterMatch();
      pc(37957, 1, 7);
      if(flag(64, false)) {
         tstates(5);
      } else {
         selectEnergyDrain();

         while(true) {
            scanHalfLengthTable();
            pc(37969, 1, 7);
            if(!flag(1, false)) {
               break;
            }

            tstates(5);
         }
      }

      storeEnergyDrain();
      pc(37981, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         resetMatchVariables();

         while(true) {
            pc(38034, 1, 7);
            int var3 = A();
            wMem(HL(), var3, 38034);
            pc(38035, 1, 6);
            HL(inc16(HL()));
            pc(38036, 1, 8);
            B(B() - 1 & 255);
            if(B() == 0) {
               clearScore();
               break;
            }

            tstates(5);
         }
      }

      startMatchInterrupts();
      return 0;
   }

   private int $93CB_35(int[] var1, Object[] var2) {
      // tarea 4 (periodo 9): marcador, reloj y teclas de pausa
      pc(56880, 1, 13);
      A(mem(PAUSE_STATE, 56880));
      pc(56883, 1, 4);
      int var4 = A();
      int var5 = A();
      A(alu("and", var5, var4));
      pc(56884, 1, 10);
      if(!flag(64, false)) {
         testBKey();
         pc(56894, 1, 10);
         if(flag(64, true)) {
            testInPlayForClockSkip();
            return 3;
         }

         testFoulOption();
         pc(56901, 1, 7);
         if(flag(64, true)) {
            tstates(5);
            testBallOwnedForFoul();
            return 4;
         }

         testDeadBallForMenuExit();
         pc(56908, 1, 10);
         if(!flag(1, false)) {
            pc(56911, 1, 7);
            E(1);
            pc(56913, 1, 10);
            return 5;
         }
      }

      refreshScoreText();
      return 2;
   }


   private int $93CB_37(int[] var1, Object[] var2) {
      selectNextTask();
      pc(38084, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         testTaskPeriodElapsed();
         pc(38096, 1, 7);
         if(flag(1, false)) {
            tstates(5);
            return 2;
         }

         stampTaskRun();
      }

      loadTaskAddress();
      pc(38110, 1, 4);
      if(HL() != 56880) {
         if(HL() != 44643) {
            if(HL() != 46020) {
               if(HL() != 45288) {
                  if(HL() != 43866) {
                     if(HL() != 48939) {
                        if(HL() != 43964) {
                           if(HL() != 49758) {
                              jump(HL());
                              if(unwinding()) {
                                 var1[1] = var1[0];
                                 return 11;
                              } else {
                                 return 1;
                              }
                           } else {
                              return 10;
                           }
                        } else {
                           return 9;
                        }
                     } else {
                        return 8;
                     }
                  } else {
                     return 7;
                  }
               } else {
                  return 6;
               }
            } else {
               return 5;
            }
         } else {
            return 4;
         }
      } else {
         return 3;
      }
   }

   private int $93CB_42(int[] var1, Object[] var2) {
      pc(50848, 1, 7);
      int var169 = A();
      alu("cp", var169, 202);
      pc(50850, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         pc(50852, 1, 7);
         int var170 = A();
         alu("cp", var170, 203);
         pc(50854, 1, 7);
         if(flag(64, false)) {
            tstates(5);
            return 3;
         }

         pc(50856, 1, 7);
         int var171 = A();
         alu("cp", var171, 204);
         pc(50858, 1, 7);
         if(!flag(64, false)) {
            return 4;
         }

         tstates(5);
      }

      return 2;
   }

   private int $93CB_47(int[] var1, Object[] var2) {
      // tarea 1 (periodo 3): toma y disputa de la pelota
      match.contestBall();
      return 2;
   }

   private int $93CB_52(int[] var1, Object[] var2) {
      loadClock();
      pc(32248, 1, 7);
      if(flag(64, true)) {
         tstates(5);
      } else {
         testClockAtHalfEnd();
         pc(32254, 1, 7);
         if(flag(64, false)) {
            tstates(5);
            return 2;
         }
      }

      advanceClockSecond();
      pc(32260, 1, 7);
      if(flag(1, false)) {
         tstates(5);
      } else {
         advanceClockMinute();
      }

      storeClock();
      return 3;
   }

   private int $93CB_53(int[] var1, Object[] var2) {
      int[] var6 = new int[]{51182, 51311, 52501};
      int var7 = ownAddress(var1[0], var1[1], var6);
      return var7 != 51182?(var7 != 51311?(var7 != 52501?1:7):6):5;
   }

}
