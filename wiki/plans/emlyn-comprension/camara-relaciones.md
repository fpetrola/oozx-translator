# Cámara de Emlyn Hughes: evidencia cruda para buscar patrones

Documento para mirar a ojo, sin conclusiones. Marcas de procedencia: **[D]** = dato del programa (grabación RZX + traductor: `acc.txt`, `evidencia.json`, `rutinas.json`, desensamblado de `dz.py`); **[F]** = nombre, comentario o agrupación puesta por Fable (`Emlyn.java` anotado, `abstracciones.md`, `Camera.java`). Los PC son hexadecimales; las direcciones de memoria también (`$924D`).

**Fuentes y límites.** Matriz de accesos de `datos/s0/acc.txt` (solo accesos directos de datos; la pila no se cuenta). Cada contador es **por byte**: una lectura `LD HL,(924D)` suma 1 a `$924D` y 1 a `$924E`; en las tablas uso el contador de la celda (no el doble). "Tajadas" = tramos de 256 cuadros RZX en que corrió la instrucción, de 280 posibles; entre paréntesis, la primera y la última. La ISR del partido corrió 8937 veces en la grabación (4470 mitades de física + 4467 de dibujo, ver §6): dividí por **4467** para "por cuadro".

**Una rareza de los datos que no sé explicar:** las instrucciones de la ISR están activas en 94 tajadas (94 × 256 = 24 064 cuadros RZX) pero corren solo ~4470 veces cada una. [D] Los dos números no cuadran si la ISR corriera una vez por cuadro; los dejo tal cual.

## 1. Resumen

| Celda | Dirección | Ancho | Qué dice Fable [F] | Valores escritos en la grabación [D] |
|---|---|---|---|---|
| `CAMERA_X` | $924D–$924E | 16 | X de la ventana, 0 a 492 | bajo: 256 valores distintos, 0..255; alto: {0,1} |
| `CAMERA_TARGET_X` | $924F–$9250 | 16 | X a la que va la cámara; CAMERA_X se acerca de a 3 por ciclo | bajo: 256 valores distintos, 0..255; alto: {0,1} |
| `CAMERA_LEAD` | $92A1 | 8 | de qué lado de la ventana se mantiene la pelota (0 / $80 / $C0) | {0,128,192} |
| `CAMERA_X_BYTE` | $927E | 8 | CAMERA_X / 4: columna de bytes del borde izquierdo | 110 valores distintos, 0..109 |
| `CAMERA_X_PHASE` | $927F | 8 | CAMERA_X mod 4, fase fina del scroll; "durante el volcado de sprites se pisa con la fase de cada entidad" | 253 valores distintos, 0..255 |

`abstracciones.md`, sección "Camara" [F]:

> **Estado:** `CAMERA_X` $924D (16 bits, 0 a 492), `CAMERA_TARGET_X` $924F, `CAMERA_LEAD` $92A1, y derivados `CAMERA_X_BYTE` $927E (X / 4) y `CAMERA_X_PHASE` $927F (X mod 4).
>
> **Comportamiento** (mitad de física): `testCameraFollowsBall` $A594 (solo con el bit 6 de `MATCH_STATE`), `cameraBallOffset` $A59C, `classifyBallInCameraWindow` $A5B5 (mantiene la pelota en el tercio de atrás de la ventana, franjas 35 / 49 o 63 / 77 según `CAMERA_LEAD`, y cambia de lado cuando el juego se da vuelta), `storeCameraTarget` $A5F8, `cameraStepTowardTarget` $A618 (3 unidades por ciclo como máximo), `moveCamera` $A63E.
>
> **Relaciones.** Sigue a `Pelota`; la leen `Cancha`, `Sprite`, `Plantel` (zona) y la IA (zona, fuera de cámara).

Fuera de esa sección, `Emlyn.java` también nombra `CAMERA_ZONE` $9273 y `CAMERA_ZONE_LIMITS` $AE59 (109, 187, 305, 383), que no están entre las 5 celdas pedidas pero aparecen en las rutinas que leen la cámara.

Métodos de `Camera.java` (clase a mano [F]) y los PC que dicen cubrir:

| Método | PC que marca con `code.at` / `code.jump` | Qué hace |
|---|---|---|
| `follow(ball)` | $A594, salto $A599→$A618 | con bit 6 de MATCH_STATE llama `aim`; si no, salta a `step`; después siempre `step` |
| `aim(ball)` | $A59C, $A5A0, $A5A4, $A5A8, saltos $A5B0, $A5B3, $A5B8, $A5BB, $A5BF, $A5C3, $A5C7 | offset = BALL_X − CAMERA_X; elige franja según CAMERA_LEAD |
| `leadsLeft` / `leadsRight` | $A5D3, $A5D7, $A5DB, $A610 | umbrales 63 y 77; en $A5DB deja LEAD = 0 |
| `target(ball, read, distance)` | $A5F8, $A5FB, $A606, $A609 | CAMERA_TARGET_X = BALL_X − distancia (35, 49, 62 o 77); 0 si da negativo |
| `hold()` | $A612, $A615 | CAMERA_TARGET_X = CAMERA_X |
| `step()` | $A618, $A61B, $A63E, $A643, $A64E, $A65B | CAMERA_X += clamp(TARGET − X, −3, 3); luego limita a 0..492 |
| `split()` | $9A4D, $9A53, $9A60 | PHASE = X & 3; BYTE = X >> 2 (no la llama `follow`: corre en el fin de la mitad de física) |

## 2. Quién escribe y quién lee cada celda

**Aviso sobre nombres [F]:** la rutina se asigna por dirección (la anotada más cercana por debajo). Los PC $9A42–$9A6E (corte de CAMERA_X en BYTE y PHASE) caen bajo `$9A2C finishMatchInterrupt`, pero el comentario de `$A674 prerenderEntities6To3AndReadQuitKey` dice que esa rutina "sigue en $9A42" y hace esa cuenta; por conteos [D] ($9A4D corre 4470 veces, la mitad de física; `finishMatchInterrupt` completa corre 8937) pertenece al camino de la mitad de física. Lo mismo pasa con otros cortes que Fable hizo en medio de un tramo.

Columnas: **hilo** [D] (ISR = dentro de la interrupción; principal = bucle principal); **accesos** = veces que la instrucción tocó la celda en la grabación; **por cuadro** = accesos / 4467; **tipo** = dirección fija `(nnnn)` o indexada/`(HL)`/bloque. **Rutina** = rutina anotada que contiene el PC (la más cercana por dirección en `Emlyn.java`) [F]. Las celdas de 16 bits muestran ambas mitades juntas; "bytes" dice cuáles toca la instrucción.

### CAMERA_X ($924D, $924E)

**Escriben** (2 instrucciones, 4457 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| A643 | `LD (924D),HL` | $A63E moveCamera | ISR | 4454 | 0.997 | 94 (31–215) | fija (nnnn) | $924D,$924E |
| 947A | `LD (924D),HL` | $945F resetMatchVariables | principal | 3 | 0.001 | 3 (31–175) | fija (nnnn) | $924D,$924E |

**Leen** (24 instrucciones, 223028 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| ADFF | `LD HL,(924D)` | $ADF0 classifyCameraZone | principal | 91244 | 20.426 | 82 (34–215) | fija (nnnn) | $924D,$924E |
| B6A3 | `LD DE,(924D)` | $B69F testEntityOutsideCamera | principal | 41788 | 9.355 | 90 (31–215) | fija (nnnn) | $924D,$924E |
| 9930 | `LD DE,(924D)` | $990D selectSpriteInDrawOrder | ISR | 35736 | 8.000 | 94 (31–215) | fija (nnnn) | $924D,$924E |
| 9B64 | `LD A,(924D)` | $9B23 prerenderSpritesLoop | ISR | 31281 | 7.003 | 94 (31–215) | fija (nnnn) | $924D |
| 9A4D | `LD HL,(924D)` | $9A2C finishMatchInterrupt | ISR | 4470 | 1.001 | 94 (31–215) | fija (nnnn) | $924D,$924E |
| A61B | `LD DE,(924D)` | $A618 cameraStepTowardTarget | ISR | 4454 | 0.997 | 94 (31–215) | fija (nnnn) | $924D,$924E |
| A63E | `LD HL,(924D)` | $A63E moveCamera | ISR | 4454 | 0.997 | 94 (31–215) | fija (nnnn) | $924D,$924E |
| A5A8 | `LD DE,(924D)` | $A59C cameraBallOffset | ISR | 3691 | 0.826 | 80 (34–215) | fija (nnnn) | $924D,$924E |
| ABE5 | `LD HL,(924D)` | $ABE5 testCameraNearGoalEnd | principal | 3685 | 0.825 | 85 (33–215) | fija (nnnn) | $924D,$924E |
| A612 | `LD HL,(924D)` | $A612 holdCamera | ISR | 896 | 0.201 | 51 (34–214) | fija (nnnn) | $924D,$924E |
| D75C | `LD A,(924E)` | $D75C testBallHeadingForGoal | principal | 803 | 0.180 | 30 (38–215) | fija (nnnn) | $924E |
| AD75 | `LD BC,(924D)` | $AD6C assignPlayerToEntity | principal | 123 | 0.028 | 44 (35–203) | fija (nnnn) | $924D,$924E |
| AFC2 | `LD A,(924E)` | $AFC2 testToucherSideAgainstCameraHalf | principal | 110 | 0.025 | 49 (34–214) | fija (nnnn) | $924E |
| B7F4 | `LD HL,(924D)` | $B7F4 testCameraArrived | principal | 90 | 0.020 | 12 (33–175) | fija (nnnn) | $924D,$924E |
| AD97 | `LD HL,(924D)` | $AD8F testLeftEdgeInsidePitch | principal | 34 | 0.008 | 25 (36–203) | fija (nnnn) | $924D,$924E |
| ADA1 | `LD HL,(924D)` | $ADA1 placeAtLeftCameraEdge | principal | 33 | 0.007 | 24 (36–203) | fija (nnnn) | $924D,$924E |
| C916 | `LD A,(924E)` | $C916 walkOutOfArea | principal | 33 | 0.007 | 4 (72–143) | fija (nnnn) | $924E |
| C8A9 | `LD A,(924E)` | $C8A7 escapeTowardBottom | principal | 27 | 0.006 | 11 (64–214) | fija (nnnn) | $924E |
| ADB5 | `LD BC,(924D)` | $ADA9 testRightEdgeInsidePitch | principal | 25 | 0.006 | 17 (35–199) | fija (nnnn) | $924D,$924E |
| ADBD | `LD HL,(924D)` | $ADBD placeAtRightCameraEdge | principal | 25 | 0.006 | 17 (35–199) | fija (nnnn) | $924D,$924E |
| C8B7 | `LD A,(924E)` | $C8B5 escapeTowardTop | principal | 16 | 0.004 | 6 (63–214) | fija (nnnn) | $924E |
| B8C7 | `LD HL,(924D)` | $B8A7 storeKickoffAim | principal | 4 | 0.001 | 1 (76–76) | fija (nnnn) | $924D,$924E |
| BA3B | `LD A,(924E)` | $BA33 returnToCentreAfterGoal | principal | 3 | 0.001 | 3 (47–66) | fija (nnnn) | $924E |
| C3E8 | `LD A,(924E)` | $C3D7 appendScoresText | principal | 3 | 0.001 | 3 (46–64) | fija (nnnn) | $924E |

**Aparecen en el código pero NO corrieron en la grabación** [D, por el desensamblado]: A64E `LD (924D),HL` ($A64B clampCameraAtLeftEnd); A65B `LD (924D),DE` ($A65B clampCameraAtRightEnd); B405 `LD HL,(924D)` ($B402 assignLeavingPlayer); CD31 `LD A,(924E)` ($CD31 testReceiverSlotForEnd)

### CAMERA_TARGET_X ($924F, $9250)

**Escriben** (5 instrucciones, 7101 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| A5F8 | `LD (924F),A` | $A5F8 storeCameraTarget | ISR | 2795 | 0.626 | 72 (34–215) | fija (nnnn) | $924F |
| A609 | `LD (9250),A` | $A609 storeCameraTargetHigh | ISR | 2795 | 0.626 | 72 (34–215) | fija (nnnn) | $9250 |
| A615 | `LD (924F),HL` | $A612 holdCamera | ISR | 896 | 0.201 | 51 (34–214) | fija (nnnn) | $924F,$9250 |
| A606 | `LD (924F),A` | $A604 clampCameraTargetAtZero | ISR | 608 | 0.136 | 20 (45–215) | fija (nnnn) | $924F |
| BA6B | `LD (924F),HL` | $BA49 resetBallToCentre | principal | 7 | 0.002 | 7 (31–175) | fija (nnnn) | $924F,$9250 |

**Leen** (3 instrucciones, 4548 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| A618 | `LD HL,(924F)` | $A618 cameraStepTowardTarget | ISR | 4454 | 0.997 | 94 (31–215) | fija (nnnn) | $924F,$9250 |
| B7F7 | `LD DE,(924F)` | $B7F4 testCameraArrived | principal | 90 | 0.020 | 12 (33–175) | fija (nnnn) | $924F,$9250 |
| B8CA | `LD DE,(924F)` | $B8CA testCameraArrivedAtHalfEnd | principal | 4 | 0.001 | 1 (76–76) | fija (nnnn) | $924F,$9250 |

### CAMERA_LEAD ($92A1)

**Escriben** (5 instrucciones, 38 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| A5C7 | `LD (92A1),A` | $A5C5 leadCameraLeft | ISR | 16 | 0.004 | 16 (35–204) | fija (nnnn) | $92A1 |
| A5DB | `LD (92A1),A` | $A5D9 leadCameraRight | ISR | 10 | 0.002 | 10 (34–204) | fija (nnnn) | $92A1 |
| BA65 | `LD (92A1),A` | $BA49 resetBallToCentre | principal | 7 | 0.002 | 7 (31–175) | fija (nnnn) | $92A1 |
| 9469 | `LDIR` | $945F resetMatchVariables | principal | 3 | 0.001 | 3 (31–175) | bloque (LDIR) | $92A1 |
| D267 | `LD (92A1),A` | $D261 startKeeperHold | principal | 2 | 0.000 | 2 (72–142) | fija (nnnn) | $92A1 |

**Leen** (2 instrucciones, 3694 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| A59C | `LD A,(92A1)` | $A59C cameraBallOffset | ISR | 3691 | 0.826 | 80 (34–215) | fija (nnnn) | $92A1 |
| 9469 | `LDIR` | $945F resetMatchVariables | principal | 3 | 0.001 | 3 (31–175) | bloque (LDIR) | $92A1 |

**Aparecen en el código pero NO corrieron en la grabación** [D, por el desensamblado]: CC46 `LD (92A1),A` ($CC43 startGoalKickRunUp)

### CAMERA_X_BYTE ($927E)

**Escriben** (2 instrucciones, 4473 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| 9A60 | `LD (927E),A` | $9A2C finishMatchInterrupt | ISR | 4470 | 1.001 | 94 (31–215) | fija (nnnn) | $927E |
| 9469 | `LDIR` | $945F resetMatchVariables | principal | 3 | 0.001 | 3 (31–175) | bloque (LDIR) | $927E |

**Leen** (7 instrucciones, 31275 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| 9828 | `LD A,(927E)` | $9827 testLeftDiagonalVisible | ISR | 11559 | 2.588 | 89 (31–215) | fija (nnnn) | $927E |
| 9A95 | `LD A,(927E)` | $9A8F storePitchCurvePointer | ISR | 4470 | 1.001 | 94 (31–215) | fija (nnnn) | $927E |
| 972C | `LD A,(927E)` | $971F locateHalfwayLine | ISR | 4467 | 1.000 | 94 (31–215) | fija (nnnn) | $927E |
| 9782 | `LD A,(927E)` | $9767 drawBottomTouchline | ISR | 4467 | 1.000 | 94 (31–215) | fija (nnnn) | $927E |
| 9819 | `LD A,(927E)` | $9815 selectPitchEndDiagonals | ISR | 4467 | 1.000 | 94 (31–215) | fija (nnnn) | $927E |
| 986E | `LD A,(927E)` | $986D testRightDiagonalVisible | ISR | 1842 | 0.412 | 17 (34–201) | fija (nnnn) | $927E |
| 9469 | `LDIR` | $945F resetMatchVariables | principal | 3 | 0.001 | 3 (31–175) | bloque (LDIR) | $927E |

### CAMERA_X_PHASE ($927F)

**Escriben** (3 instrucciones, 38493 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| 993A | `LD (927F),A` | $9939 spriteScreenColumn | ISR | 34020 | 7.616 | 94 (31–215) | fija (nnnn) | $927F |
| 9A53 | `LD (927F),A` | $9A2C finishMatchInterrupt | ISR | 4470 | 1.001 | 94 (31–215) | fija (nnnn) | $927F |
| 9469 | `LDIR` | $945F resetMatchVariables | principal | 3 | 0.001 | 3 (31–175) | bloque (LDIR) | $927F |

**Leen** (6 instrucciones, 28373 accesos en total)

| PC | Instrucción | Rutina [F] | Hilo | Accesos | Por cuadro | Tajadas | Tipo | Bytes |
|---|---|---|---|---|---|---|---|---|
| 982C | `LD A,(927F)` | $9827 testLeftDiagonalVisible | ISR | 11559 | 2.588 | 89 (31–215) | fija (nnnn) | $927F |
| 9AB1 | `LD A,(927F)` | $9AA3 generateDiagonalCode | ISR | 4470 | 1.001 | 94 (31–215) | fija (nnnn) | $927F |
| 971F | `LD A,(927F)` | $971F locateHalfwayLine | ISR | 4467 | 1.000 | 94 (31–215) | fija (nnnn) | $927F |
| 9CA0 | `LD A,(927F)` | $9C9F locateBallImage | ISR | 4266 | 0.955 | 94 (31–215) | fija (nnnn) | $927F |
| 9DB7 | `LD A,(927F)` | $9DAF locateControlMarker | ISR | 3608 | 0.808 | 80 (34–215) | fija (nnnn) | $927F |
| 9469 | `LDIR` | $945F resetMatchVariables | principal | 3 | 0.001 | 3 (31–175) | bloque (LDIR) | $927F |

## 3. Contexto de cada instrucción que escribe

Ocho instrucciones antes y siete después, en orden de dirección (no de ejecución: los saltos están a la vista). A la derecha, las celdas que esa instrucción tocó en la grabación [D] (R/W y cantidad; nombre de constante [F] si existe, `ENT[i].±d` = campo `d` de la fila `i` de la tabla de entidades que detectó `registros` [D]; `$HHHH` sin nombre). `►` marca la escritora. `···` = hueco entre instrucciones del listado (bytes que no se ejecutaron).

### 9469 `LDIR`: escribe CAMERA_X_BYTE, CAMERA_X_PHASE, CAMERA_LEAD
Rutina [F]: $945F resetMatchVariables — partido nuevo: pone en 0 los 0x150 bytes de variables desde QUIT_REQUESTED ($925C-$93AB), fase de salto 20 (en el suelo) para las 7 entidades, CAMERA_X = 246, BALL_OWNER = 0xFF, pelota al centro, HALF_MINUTES = OPTION_HALF_LENGTH y PLAYER_GOALS en 0. Evidenci…
```
  9457  LD (925A),DE         ENERGY_DRAIN W 3; ENERGY_DRAIN+1 W 3
  945B  POP AF               
  945C  AND A                
  945D  JR NZ,949C           
  945F  LD HL,925C           
  9462  LD DE,925D           
  9465  LD (HL),A            QUIT_REQUESTED W 3
  9466  LD BC,014F           
► 9469  LDIR                 QUIT_REQUESTED R 3; BALL_ROLL_FRAME RW 6; BALL_ROLL_FRAME+1 RW 6; SPRITE_LOOP_COUNTER RW 6; PITCH_TOP_LIMIT RW 6; …+331 celdas
  946B  LD HL,937F           
  946E  LD (HL),14           BALL_HEIGHT+1 W 3
  9470  LD DE,9380           
  9473  LD C,06              
  9475  LDIR                 BALL_HEIGHT+1 R 3; BALL_HEIGHT+2 RW 6; BALL_HEIGHT+3 RW 6; BALL_HEIGHT+4 RW 6; BALL_HEIGHT+5 RW 6; …+2 celdas
  9477  LD HL,00F6           
  947A  LD (924D),HL         CAMERA_X W 3
```

### 947A `LD (924D),HL`: escribe CAMERA_X, CAMERA_X+1
Rutina [F]: $945F resetMatchVariables — partido nuevo: pone en 0 los 0x150 bytes de variables desde QUIT_REQUESTED ($925C-$93AB), fase de salto 20 (en el suelo) para las 7 entidades, CAMERA_X = 246, BALL_OWNER = 0xFF, pelota al centro, HALF_MINUTES = OPTION_HALF_LENGTH y PLAYER_GOALS en 0. Evidenci…
```
  9466  LD BC,014F           
  9469  LDIR                 QUIT_REQUESTED R 3; BALL_ROLL_FRAME RW 6; BALL_ROLL_FRAME+1 RW 6; SPRITE_LOOP_COUNTER RW 6; PITCH_TOP_LIMIT RW 6; …+331 celdas
  946B  LD HL,937F           
  946E  LD (HL),14           BALL_HEIGHT+1 W 3
  9470  LD DE,9380           
  9473  LD C,06              
  9475  LDIR                 BALL_HEIGHT+1 R 3; BALL_HEIGHT+2 RW 6; BALL_HEIGHT+3 RW 6; BALL_HEIGHT+4 RW 6; BALL_HEIGHT+5 RW 6; …+2 celdas
  9477  LD HL,00F6           
► 947A  LD (924D),HL         CAMERA_X W 3
  947D  LD A,FF              
  947F  LD (9296),A          BALL_OWNER W 3
  9482  CALL BA49            
  9485  LD A,(7FE1)          OPTION_HALF_LENGTH R 3
  9488  LD (9282),A          HALF_MINUTES W 3
  948B  LD A,00              
  948D  LD HL,7F9E           
```

### 993A `LD (927F),A`: escribe CAMERA_X_PHASE
Rutina [F]: $9939 spriteScreenColumn — tramo de la ISR: de la X relativa a la camara saca la fase fina (byte bajo, a CAMERA_X_PHASE: la usan la pelota y el indicador) y la columna de pantalla (X/4); fuera si es 30 o mas. @abstraccion Sprite
```
  9925  LD IX,0000           $9927 R 35736; $9928 R 35736
  9929  LD L,(IX-114)        BALL_Y+1 R 4509; BALL_Y+2 R 4461; BALL_Y+3 R 4461; BALL_Y+4 R 4461; BALL_Y+5 R 4461; …+3 celdas
  992C  LD H,(IX-106)        BALL_X_LOW+1 R 4509; BALL_X_LOW+2 R 4461; BALL_X_LOW+3 R 4461; BALL_X_LOW+4 R 4461; BALL_X_LOW+5 R 4461; …+3 celdas
  992F  AND A                
  9930  LD DE,(924D)         CAMERA_X R 35736
  9934  SBC HL,DE            
  9936  JP C,99B9            
  9939  LD A,L               
► 993A  LD (927F),A          CAMERA_X_PHASE W 34020
  993D  SRL H                
  993F  RRA                  
  9940  SRL H                
  9942  RRA                  
  9943  CP 1E                
  9945  JP NC,99B9           
  9948  SUB 02               
```

### 9A53 `LD (927F),A`: escribe CAMERA_X_PHASE
Rutina [F]: $9A2C finishMatchInterrupt — fin de la ISR del partido: si no hay pausa llama al sonido ($954F), pone el puerto 0xFE en 0, recupera los registros y habilita interrupciones. El sonido es playSoundEffects ($954F), confirmado en la fase 4. El out de 0 al final apaga el parlante y deja el bo…
```
  9A42  LD A,FB              
  9A44  IN A,(FE)            
  9A46  AND 10               
  9A48  XOR 10               
  9A4A  LD (925C),A          QUIT_REQUESTED W 4470
  9A4D  LD HL,(924D)         CAMERA_X R 4470
  9A50  LD A,L               
  9A51  AND 03               
► 9A53  LD (927F),A          CAMERA_X_PHASE W 4470
  9A56  LD C,A               
  9A57  SRL H                
  9A59  RR L                 
  9A5B  SRL H                
  9A5D  RR L                 
  9A5F  LD A,L               
  9A60  LD (927E),A          CAMERA_X_BYTE W 4470
```

### 9A60 `LD (927E),A`: escribe CAMERA_X_BYTE
Rutina [F]: $9A2C finishMatchInterrupt — fin de la ISR del partido: si no hay pausa llama al sonido ($954F), pone el puerto 0xFE en 0, recupera los registros y habilita interrupciones. El sonido es playSoundEffects ($954F), confirmado en la fase 4. El out de 0 al final apaga el parlante y deja el bo…
```
  9A51  AND 03               
  9A53  LD (927F),A          CAMERA_X_PHASE W 4470
  9A56  LD C,A               
  9A57  SRL H                
  9A59  RR L                 
  9A5B  SRL H                
  9A5D  RR L                 
  9A5F  LD A,L               
► 9A60  LD (927E),A          CAMERA_X_BYTE W 4470
  9A63  AND 07               
  9A65  XOR 07               
  9A67  LD B,A               
  9A68  SRL L                
  9A6A  SRL L                
  9A6C  RES 0,L              
  9A6E  LD H,80              
```

### A5C7 `LD (92A1),A`: escribe CAMERA_LEAD
Rutina [F]: $A5C5 leadCameraLeft — CAMERA_LEAD = 0x80 y objetivo = X de la pelota - 35. @abstraccion Camara
```
  A5B7  LD A,L               
  A5B8  JP M,A5C1            
  A5BB  JR C,A5D1            
  A5BD  CP 31                
  A5BF  JR NC,A5EC           
  A5C1  CP 23                
  A5C3  JR NC,A60E           
  A5C5  LD A,80              
► A5C7  LD (92A1),A          CAMERA_LEAD W 16
  A5CA  LD A,(92F0)          BALL_X_LOW R 16
  A5CD  SUB 23               
  A5CF  JR A5F8              
  A5D1  CP 3F                
  A5D3  JR C,A5F3            
  A5D5  CP 4D                
  A5D7  JR C,A612            
```

### A5DB `LD (92A1),A`: escribe CAMERA_LEAD
Rutina [F]: $A5D9 leadCameraRight — CAMERA_LEAD = 0 y objetivo = X de la pelota - 77. @abstraccion Camara
```
  A5CA  LD A,(92F0)          BALL_X_LOW R 16
  A5CD  SUB 23               
  A5CF  JR A5F8              
  A5D1  CP 3F                
  A5D3  JR C,A5F3            
  A5D5  CP 4D                
  A5D7  JR C,A612            
  A5D9  LD A,00              
► A5DB  LD (92A1),A          CAMERA_LEAD W 10
  A5DE  LD A,(92F0)          BALL_X_LOW R 10
  A5E1  SUB 4D               
  A5E3  JR A5F8              
   ···  (salto de 7 bytes: no se ejecutó/otra imagen)
  A5EC  LD A,(92F0)          BALL_X_LOW R 838
  A5EF  SUB 31               
  A5F1  JR A5F8              
  A5F3  LD A,(92F0)          BALL_X_LOW R 1931
```

### A5F8 `LD (924F),A`: escribe CAMERA_TARGET_X
Rutina [F]: $A5F8 storeCameraTarget — guarda CAMERA_TARGET_X (0 si da negativo). @abstraccion Camara
```
  A5DE  LD A,(92F0)          BALL_X_LOW R 10
  A5E1  SUB 4D               
  A5E3  JR A5F8              
   ···  (salto de 7 bytes: no se ejecutó/otra imagen)
  A5EC  LD A,(92F0)          BALL_X_LOW R 838
  A5EF  SUB 31               
  A5F1  JR A5F8              
  A5F3  LD A,(92F0)          BALL_X_LOW R 1931
  A5F6  SUB 3E               
► A5F8  LD (924F),A          CAMERA_TARGET_X W 2795
  A5FB  LD A,(92F8)          BALL_X_HIGH R 2795
  A5FE  SBC A,00             
  A600  CP 80                
  A602  JR C,A609            
  A604  LD A,00              
  A606  LD (924F),A          CAMERA_TARGET_X W 608
  A609  LD (9250),A          CAMERA_TARGET_X+1 W 2795
```

### A606 `LD (924F),A`: escribe CAMERA_TARGET_X
Rutina [F]: $A604 clampCameraTargetAtZero — objetivo negativo: CAMERA_TARGET_X = 0. @abstraccion Camara
```
  A5F3  LD A,(92F0)          BALL_X_LOW R 1931
  A5F6  SUB 3E               
  A5F8  LD (924F),A          CAMERA_TARGET_X W 2795
  A5FB  LD A,(92F8)          BALL_X_HIGH R 2795
  A5FE  SBC A,00             
  A600  CP 80                
  A602  JR C,A609            
  A604  LD A,00              
► A606  LD (924F),A          CAMERA_TARGET_X W 608
  A609  LD (9250),A          CAMERA_TARGET_X+1 W 2795
  A60C  JR A618              
  A60E  RL C                 
  A610  JR C,A5D5            
  A612  LD HL,(924D)         CAMERA_X R 896
  A615  LD (924F),HL         CAMERA_TARGET_X W 896
  A618  LD HL,(924F)         CAMERA_TARGET_X R 4454
```

### A609 `LD (9250),A`: escribe CAMERA_TARGET_X+1
Rutina [F]: $A609 storeCameraTargetHigh — guarda el byte alto de CAMERA_TARGET_X. @abstraccion Camara
```
  A5F6  SUB 3E               
  A5F8  LD (924F),A          CAMERA_TARGET_X W 2795
  A5FB  LD A,(92F8)          BALL_X_HIGH R 2795
  A5FE  SBC A,00             
  A600  CP 80                
  A602  JR C,A609            
  A604  LD A,00              
  A606  LD (924F),A          CAMERA_TARGET_X W 608
► A609  LD (9250),A          CAMERA_TARGET_X+1 W 2795
  A60C  JR A618              
  A60E  RL C                 
  A610  JR C,A5D5            
  A612  LD HL,(924D)         CAMERA_X R 896
  A615  LD (924F),HL         CAMERA_TARGET_X W 896
  A618  LD HL,(924F)         CAMERA_TARGET_X R 4454
  A61B  LD DE,(924D)         CAMERA_X R 4454
```

### A615 `LD (924F),HL`: escribe CAMERA_TARGET_X, CAMERA_TARGET_X+1
Rutina [F]: $A612 holdCamera — la pelota esta dentro de la franja: objetivo = CAMERA_X. @abstraccion Camara
```
  A602  JR C,A609            
  A604  LD A,00              
  A606  LD (924F),A          CAMERA_TARGET_X W 608
  A609  LD (9250),A          CAMERA_TARGET_X+1 W 2795
  A60C  JR A618              
  A60E  RL C                 
  A610  JR C,A5D5            
  A612  LD HL,(924D)         CAMERA_X R 896
► A615  LD (924F),HL         CAMERA_TARGET_X W 896
  A618  LD HL,(924F)         CAMERA_TARGET_X R 4454
  A61B  LD DE,(924D)         CAMERA_X R 4454
  A61F  AND A                
  A620  SBC HL,DE            
  A622  LD D,00              
  A624  LD A,H               
  A625  JR C,A633            
```

### A643 `LD (924D),HL`: escribe CAMERA_X, CAMERA_X+1
Rutina [F]: $A63E moveCamera — CAMERA_X += paso; despues se limita a 0..492. Evidencia: unico escritor de CAMERA_X fuera de los reinicios. @abstraccion Camara
```
  A635  JR NZ,A63C           
  A637  LD A,L               
  A638  CP FD                
  A63A  JR NC,A63E           
  A63C  LD A,FD              
  A63E  LD HL,(924D)         CAMERA_X R 4454
  A641  LD E,A               
  A642  ADD HL,DE            
► A643  LD (924D),HL         CAMERA_X W 4454
  A646  LD A,H               
  A647  AND A                
  A648  JP P,A653            
  A64B  LD HL,0000           [no corrió] 
  A64E  LD (924D),HL         [no corrió] 
  A651  JR A65F              [no corrió] 
  A653  LD DE,01EC           
```

### A64E `LD (924D),HL`: escribe CAMERA_X (no corrió en la grabación)
Rutina [F]: $A64B clampCameraAtLeftEnd — CAMERA_X = 0. @abstraccion Camara
```
  A63E  LD HL,(924D)         CAMERA_X R 4454
  A641  LD E,A               
  A642  ADD HL,DE            
  A643  LD (924D),HL         CAMERA_X W 4454
  A646  LD A,H               
  A647  AND A                
  A648  JP P,A653            
  A64B  LD HL,0000           [no corrió] 
► A64E  LD (924D),HL         [no corrió] 
  A651  JR A65F              [no corrió] 
  A653  LD DE,01EC           
  A656  SCF                  
  A657  SBC HL,DE            
  A659  JR C,A65F            
  A65B  LD (924D),DE         [no corrió] 
  A65F  LD A,(9294)          DRAW_ORDER_READY R 4470
```

### A65B `LD (924D),DE`: escribe CAMERA_X (no corrió en la grabación)
Rutina [F]: $A65B clampCameraAtRightEnd — CAMERA_X = 492. @abstraccion Camara
```
  A648  JP P,A653            
  A64B  LD HL,0000           [no corrió] 
  A64E  LD (924D),HL         [no corrió] 
  A651  JR A65F              [no corrió] 
  A653  LD DE,01EC           
  A656  SCF                  
  A657  SBC HL,DE            
  A659  JR C,A65F            
► A65B  LD (924D),DE         [no corrió] 
  A65F  LD A,(9294)          DRAW_ORDER_READY R 4470
  A662  AND A                
  A663  JR Z,A674            
  A665  LD HL,9284           
  A668  LD DE,928C           
  A66B  LD BC,0008           
  A66E  LDIR                 DRAW_ORDER_NEXT R 1130; DRAW_ORDER_NEXT+1 R 1130; DRAW_ORDER_NEXT+2 R 1130; DRAW_ORDER_NEXT+3 R 1130; DRAW_ORDER_NEXT+4 R 1130; …+11 celdas
```

### BA65 `LD (92A1),A`: escribe CAMERA_LEAD
Rutina [F]: $BA49 resetBallToCentre — pone la pelota en el centro: X = 306, altura 0, velocidad 0, fase de pique 20; CAMERA_LEAD = 0xC0, CAMERA_TARGET_X = 246, PITCH_TOP_LIMIT = 0 y BALL_OUT = 0. BALL_Y = 111 (el punto central) o 0 en un caso del segundo tiempo. Fase 4e: BALL_Y = 0 es el fin del …
```
  BA51  LD (932D),A          BALL_SPEED W 7
  BA54  LD A,32              
  BA56  LD (92F0),A          BALL_X_LOW W 7
  BA59  LD A,01              
  BA5B  LD (92F8),A          BALL_X_HIGH W 7
  BA5E  LD A,14              
  BA60  LD (9386),A          BALL_BOUNCE_PHASE W 7
  BA63  LD A,C0              
► BA65  LD (92A1),A          CAMERA_LEAD W 7
  BA68  LD HL,00F6           
  BA6B  LD (924F),HL         CAMERA_TARGET_X W 7
  BA6E  LD A,(92A0)          MATCH_STATE R 7
  BA71  DEC A                
  BA72  JR NZ,BA8A           
  BA74  LD A,(9283)          FIRST_TEAM_SIDE R 1
  BA77  RLCA                 
```

### BA6B `LD (924F),HL`: escribe CAMERA_TARGET_X, CAMERA_TARGET_X+1
Rutina [F]: $BA49 resetBallToCentre — pone la pelota en el centro: X = 306, altura 0, velocidad 0, fase de pique 20; CAMERA_LEAD = 0xC0, CAMERA_TARGET_X = 246, PITCH_TOP_LIMIT = 0 y BALL_OUT = 0. BALL_Y = 111 (el punto central) o 0 en un caso del segundo tiempo. Fase 4e: BALL_Y = 0 es el fin del …
```
  BA56  LD (92F0),A          BALL_X_LOW W 7
  BA59  LD A,01              
  BA5B  LD (92F8),A          BALL_X_HIGH W 7
  BA5E  LD A,14              
  BA60  LD (9386),A          BALL_BOUNCE_PHASE W 7
  BA63  LD A,C0              
  BA65  LD (92A1),A          CAMERA_LEAD W 7
  BA68  LD HL,00F6           
► BA6B  LD (924F),HL         CAMERA_TARGET_X W 7
  BA6E  LD A,(92A0)          MATCH_STATE R 7
  BA71  DEC A                
  BA72  JR NZ,BA8A           
  BA74  LD A,(9283)          FIRST_TEAM_SIDE R 1
  BA77  RLCA                 
  BA78  JR NC,BA8A           
  BA7A  LD A,(7FE7)          [no corrió] 
```

### CC46 `LD (92A1),A`: escribe CAMERA_LEAD (no corrió en la grabación)
Rutina [F]: $CC43 startGoalKickRunUp — saque de arco: CAMERA_LEAD = lado del que saca, BALL_OUT atendida, y el arquero va hasta la pelota. INCIERTO: no corrio. @abstraccion Reanudacion
```
  CC30  LD (92D1),A          BALL_PLACED W 1
  CC33  LD A,00              
  CC35  LD (IY-74),A         BALL_DIRECTION+7 W 1
  CC38  LD (932D),A          BALL_SPEED W 1
  CC3B  LD A,(92A0)          MATCH_STATE R 1
  CC3E  CP C8                
  CC40  JP NZ,B42A           
  CC43  LD A,(92C8)          [no corrió] 
► CC46  LD (92A1),A          [no corrió] 
  CC49  LD A,(92A8)          [no corrió] 
  CC4C  SRL A                [no corrió] 
  CC4E  LD (92A8),A          [no corrió] 
  CC51  CALL D3CD            [no corrió] 
  CC54  LD HL,CC8A           [no corrió] 
  CC57  ADD HL,DE            [no corrió] 
  CC58  LD A,(HL)            [no corrió] 
```

### D267 `LD (92A1),A`: escribe CAMERA_LEAD
Rutina [F]: $D261 startKeeperHold — empieza a contar: ENTITY_ACTION = 0, la camara se adelanta hacia su ataque (CAMERA_LEAD) y startTimer. Evidencia: 2 corridas en r4. @abstraccion IA.Arquero
```
  D254  AND A                
  D255  JP Z,D25B            
  D258  JP D6E3              
  D25B  LD A,(92C4)          TIMER_START R 86
  D25E  AND A                
  D25F  JR NZ,D26D           
  D261  LD (IY-29),A         ENT[0].-29 W 1; ENT[1].-29 W 1
  D264  LD A,(92C8)          LAST_TOUCH_IDENTITY R 2
► D267  LD (92A1),A          CAMERA_LEAD W 2
  D26A  CALL B6EF            
  D26D  LD A,(IY-67)         ENT[0].-67 R 30; ENT[1].-67 R 56
  D270  RLCA                 
  D271  LD A,20              
  D273  JR NC,D277           
  D275  LD A,60              [no corrió] 
  D277  LD (9271),A          DIRECTION_TO_TARGET W 86
```

## 4. Matriz celda × rutina

R = lee, W = escribe, RW = ambas. Rutina [F] = la anotada que contiene el PC; entre paréntesis, los accesos. `—` = no la toca. Las rutinas anotadas son chicas (a veces 3 instrucciones): una "rutina" no es una función del programa sino un corte de Fable.

| Rutina [F] | Hilo [D] | CAMERA_X | CAMERA_TARGET_X | CAMERA_LEAD | CAMERA_X_BYTE | CAMERA_X_PHASE | Anotación de Fable [F] |
|---|---|---|---|---|---|---|---|
| $945F resetMatchVariables | principal | W (3) | — | RW (6) | RW (6) | RW (6) | partido nuevo: pone en 0 los 0x150 bytes de variables desde QUIT_REQUESTED ($925C-$93AB), fase de salto 20 (e… |
| $971F locateHalfwayLine | ISR | — | — | — | R (4467) | R (4467) | tramo de la ISR: calcula la columna de pantalla de la linea de mitad de cancha: columna = 76 - CAMERA_X_BYTE … |
| $9767 drawBottomTouchline | ISR | — | — | — | R (4467) | — | dibuja la linea de banda de abajo (13 PUSH $FFFF en $54FD: y = 188, todo el ancho de la ventana) y deja SP en… |
| $9815 selectPitchEndDiagonals | ISR | — | — | — | R (4467) | — | tramo de la ISR: recupera SP (ISR_SAVED_SP) y elige las 3 lineas inclinadas del extremo a la vista: la tabla … |
| $9827 testLeftDiagonalVisible | ISR | — | — | — | R (11559) | R (11559) | columna de la linea inclinada = tabla[0] - CAMERA_X_BYTE (+1 con la fase fina en 0); negativa = fuera de la v… |
| $986D testRightDiagonalVisible | ISR | — | — | — | R (1842) | — | columna = tabla[0] - CAMERA_X_BYTE - 1; de 26 en adelante la linea queda fuera de la ventana por la derecha. … |
| $990D selectSpriteInDrawOrder | ISR | R (35736) | — | — | — | — | toma la entidad que toca dibujar: indice = DRAW_ORDER[SPRITE_LOOP_COUNTER] (el contador baja de 7 a 0: el lug… |
| $9939 spriteScreenColumn | ISR | — | — | — | — | W (34020) | tramo de la ISR: de la X relativa a la camara saca la fase fina (byte bajo, a CAMERA_X_PHASE: la usan la pelo… |
| $9A2C finishMatchInterrupt | ISR | R (4470) | — | — | W (4470) | W (4470) | fin de la ISR del partido: si no hay pausa llama al sonido ($954F), pone el puerto 0xFE en 0, recupera los re… |
| $9A8F storePitchCurvePointer | ISR | — | — | — | R (4470) | — | tramo de la ISR: guarda el puntero de marcas en el operando de $989B (lo usa beginPitchCurves) y elige el sen… |
| $9AA3 generateDiagonalCode | ISR | — | — | — | — | R (4470) | genera el codigo de drawPitchDiagonal para este cuadro: escribe el opcode de rotacion en $9ACE/$9AD8, el de c… |
| $9B23 prerenderSpritesLoop | ISR | R (31281) | — | — | — | — | pre-render de un sprite por vuelta: arma en el buffer propio de la entidad su imagen ya desplazada, espejada … |
| $9C9F locateBallImage | ISR | — | — | — | — | R (4266) | prepara el dibujo de la pelota (entidad 7): SP = BALL_IMAGES + 40 * fase de bote ($925D, 0-2) + 10 * fase fin… |
| $9DAF locateControlMarker | ISR | — | — | — | — | R (3608) | prepara el indicador del jugador controlado: SP = imagen en $9DFF + 6 * (fase fina + 4 si es el jugador 2), H… |
| $A59C cameraBallOffset | ISR | R (3691) | — | R (3691) | — | — | HL = X de la pelota - CAMERA_X (la ventana mide 112 unidades); C = CAMERA_LEAD. CAMERA_LEAD = 0 mantiene la p… |
| $A5C5 leadCameraLeft | ISR | — | — | W (16) | — | — | CAMERA_LEAD = 0x80 y objetivo = X de la pelota - 35. @abstraccion Camara |
| $A5D9 leadCameraRight | ISR | — | — | W (10) | — | — | CAMERA_LEAD = 0 y objetivo = X de la pelota - 77. @abstraccion Camara |
| $A5F8 storeCameraTarget | ISR | — | W (2795) | — | — | — | guarda CAMERA_TARGET_X (0 si da negativo). @abstraccion Camara |
| $A604 clampCameraTargetAtZero | ISR | — | W (608) | — | — | — | objetivo negativo: CAMERA_TARGET_X = 0. @abstraccion Camara |
| $A609 storeCameraTargetHigh | ISR | — | W (2795) | — | — | — | guarda el byte alto de CAMERA_TARGET_X. @abstraccion Camara |
| $A612 holdCamera | ISR | R (896) | W (896) | — | — | — | la pelota esta dentro de la franja: objetivo = CAMERA_X. @abstraccion Camara |
| $A618 cameraStepTowardTarget | ISR | R (4454) | R (4454) | — | — | — | diferencia entre CAMERA_TARGET_X y CAMERA_X, limitada a 3 unidades por ciclo en cada sentido. @abstraccion Ca… |
| $A63E moveCamera | ISR | RW (8908) | — | — | — | — | CAMERA_X += paso; despues se limita a 0..492. Evidencia: unico escritor de CAMERA_X fuera de los reinicios. @… |
| $A64B clampCameraAtLeftEnd | - | — | — | — | — | — | CAMERA_X = 0. @abstraccion Camara |
| $A65B clampCameraAtRightEnd | - | — | — | — | — | — | CAMERA_X = 492. @abstraccion Camara |
| $ABE5 testCameraNearGoalEnd | principal | R (3685) | — | — | — | — | ATTACKING_SIDE = mitad de la cancha donde esta la camara; solo con la camara cerca de un fondo (X menor que 4… |
| $AD6C assignPlayerToEntity | principal | R (123) | — | — | — | — | ENTITY_IDENTITY = A y carga su posicion de formacion (loadFormationPosition). Si cae dentro de la ventana de … |
| $AD8F testLeftEdgeInsidePitch | principal | R (34) | — | — | — | — | el borde izquierdo de la camara esta dentro de la cancha (CAMERA_X + Y / 2 de 97 en adelante). @abstraccion P… |
| $ADA1 placeAtLeftCameraEdge | principal | R (33) | — | — | — | — | POSITION_B.x = CAMERA_X. @abstraccion Plantel |
| $ADA9 testRightEdgeInsidePitch | principal | R (25) | — | — | — | — | el borde derecho esta dentro de la cancha (CAMERA_X hasta 423 + Y / 2). @abstraccion Plantel |
| $ADBD placeAtRightCameraEdge | principal | R (25) | — | — | — | — | POSITION_B.x = CAMERA_X + 112. @abstraccion Plantel |
| $ADF0 classifyCameraZone | principal | R (91244) | — | — | — | — | CAMERA_ZONE = zona de la cancha donde esta la camara (0 a 4 por CAMERA_ZONE_LIMITS: 109, 187, 305, 383), espe… |
| $AFC2 testToucherSideAgainstCameraHalf | principal | R (110) | — | — | — | — | compara el bit 7 de la identidad del que toco (lado de la cancha) con la mitad donde esta la camara. INCIERTO… |
| $B402 assignLeavingPlayer | - | — | — | — | — | — | le da a la entidad la identidad del jugador que falta salir, en el borde de la camara de su lado. INCIERTO: n… |
| $B69F testEntityOutsideCamera | principal | R (41788) | — | — | — | — | carry = la entidad IY esta fuera de la ventana de la camara (X menor que CAMERA_X o a 112 o mas). Evidencia: … |
| $B7F4 testCameraArrived | principal | R (90) | R (90) | — | — | — | la camara tiene que haber llegado a CAMERA_TARGET_X. @abstraccion Partido |
| $B8A7 storeKickoffAim | principal | R (4) | — | — | — | — | guarda la direccion del saque y el resto. @abstraccion Partido |
| $B8CA testCameraArrivedAtHalfEnd | principal | — | R (4) | — | — | — | fin del tiempo (MATCH_STATE 1): cuando la camara llego al centro ROSTER_FROZEN = 0xFF. @abstraccion Partido |
| $BA33 returnToCentreAfterGoal | principal | R (3) | — | — | — | — | pelota al centro y MATCH_STATE = 2 (vuelta al medio); KICKOFF_SIDE = 0x80 si la camara esta en la mitad derec… |
| $BA49 resetBallToCentre | principal | — | W (7) | W (7) | — | — | pone la pelota en el centro: X = 306, altura 0, velocidad 0, fase de pique 20; CAMERA_LEAD = 0xC0, CAMERA_TAR… |
| $C3D7 appendScoresText | principal | R (3) | — | — | — | — | agrega " SCORES" despues del nombre; despues decide si fue en contra. @abstraccion Cartel |
| $C8A7 escapeTowardBottom | principal | R (27) | — | — | — | — | destino Y = 159. @abstraccion IA.Apoyo |
| $C8B5 escapeTowardTop | principal | R (16) | — | — | — | — | destino Y = 72. @abstraccion IA.Apoyo |
| $C916 walkOutOfArea | principal | R (33) | — | — | — | — | dentro del area: camina 3 unidades hacia afuera por vez. @abstraccion Reanudacion |
| $CC43 startGoalKickRunUp | - | — | — | — | — | — | saque de arco: CAMERA_LEAD = lado del que saca, BALL_OUT atendida, y el arquero va hasta la pelota. INCIERTO:… |
| $CD31 testReceiverSlotForEnd | - | — | — | — | — | — | puesto valido para ese fondo (6 o 7 en el izquierdo, 0 o 1 en el derecho). INCIERTO: no corrio en r4. @abstra… |
| $D261 startKeeperHold | principal | — | — | W (2) | — | — | empieza a contar: ENTITY_ACTION = 0, la camara se adelanta hacia su ataque (CAMERA_LEAD) y startTimer. Eviden… |
| $D75C testBallHeadingForGoal | principal | R (803) | — | — | — | — | la pelota se mueve hacia el fondo que se esta viendo: en el izquierdo, direccion 0 o de 0x50 en adelante; en … |

### Otras celdas que tocan esas mismas rutinas

Todas las instrucciones de cada rutina anotada que toca la cámara (de su dirección de inicio hasta la siguiente rutina anotada), sin contar las celdas de la cámara ni la pila; no cuento las instrucciones que tocan más de 16 direcciones distintas (LDIR, bucles de tabla), que se informan aparte. Accesos = lecturas + escrituras en la grabación [D]; nombres [F].

- **$945F resetMatchVariables** (11 celdas distintas, 2 instr. de bloque omitidas): BALL_HEIGHT+4 6; BALL_HEIGHT+1 6; BALL_HEIGHT+6 6; BALL_HEIGHT+3 6; BALL_HEIGHT+5 6; BALL_HEIGHT+2 6; OPTION_HALF_LENGTH 3; BALL_HEIGHT+7 3
- **$971F locateHalfwayLine** (4 celdas distintas, 0 instr. de bloque omitidas): HALFWAY_LINE_PIXELS 1606; HALFWAY_LINE_PIXELS+2 1202; HALFWAY_LINE_PIXELS+3 982; HALFWAY_LINE_PIXELS+1 677
- **$9767 drawBottomTouchline** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$9815 selectPitchEndDiagonals** (2 celdas distintas, 0 instr. de bloque omitidas): ISR_SAVED_SP 4467; ISR_SAVED_SP+1 4467
- **$9827 testLeftDiagonalVisible** (3 celdas distintas, 0 instr. de bloque omitidas): $9858 3853; $9857 3853; $9859 3853
- **$986D testRightDiagonalVisible** (3 celdas distintas, 0 instr. de bloque omitidas): $9860 614; $9862 614; $9861 614
- **$990D selectSpriteInDrawOrder** (28 celdas distintas, 0 instr. de bloque omitidas): $9927 71472; $9928 71472; SPRITE_LOOP_COUNTER 35736; BALL_ROLL_FRAME+1 35736; BALL_X_LOW+1 4509; BALL_Y+1 4509; DRAW_ORDER+1 4467; DRAW_ORDER+6 4467
- **$9939 spriteScreenColumn** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$9A2C finishMatchInterrupt** (2 celdas distintas, 0 instr. de bloque omitidas): PAUSE_STATE 8937; QUIT_REQUESTED 4470
- **$9A8F storePitchCurvePointer** (2 celdas distintas, 0 instr. de bloque omitidas): $989D 4470; $989C 4470
- **$9AA3 generateDiagonalCode** (31 celdas distintas, 0 instr. de bloque omitidas): $9AF4 4470; $9AF5 4470; $9AE0 4470; $9AD8 4470; $9ACE 4470; $9B0A 3807; $9B00 2862; $9AFD 2862
- **$9B23 prerenderSpritesLoop** (83 celdas distintas, 14 instr. de bloque omitidas): PRERENDER_ROWS 125124; SPRITE_LOOP_COUNTER 62562; $9BDA 31281; $9BDC 31281; $9BDE 31281; $9BDB 31281; $9BDD 31281; $9BED 31281
- **$9C9F locateBallImage** (2 celdas distintas, 0 instr. de bloque omitidas): BALL_Y 4266; BALL_ROLL_FRAME 4266
- **$9DAF locateControlMarker** (11 celdas distintas, 2 instr. de bloque omitidas): CONTROL_MARKER_COLUMN_OPERAND 3608; ENT[2].-122 1425; ENT[2].-60 1425; ENT[3].-122 1124; ENT[3].-60 1124; SOUND_TRIGGERS+7 476; ENT[1].-60 476; ENT[5].-122 336
- **$A59C cameraBallOffset** (2 celdas distintas, 0 instr. de bloque omitidas): BALL_X_LOW 3691; BALL_X_HIGH 3691
- **$A5C5 leadCameraLeft** (1 celdas distintas, 0 instr. de bloque omitidas): BALL_X_LOW 16
- **$A5D9 leadCameraRight** (1 celdas distintas, 0 instr. de bloque omitidas): BALL_X_LOW 10
- **$A5F8 storeCameraTarget** (1 celdas distintas, 0 instr. de bloque omitidas): BALL_X_HIGH 2795
- **$A604 clampCameraTargetAtZero** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$A609 storeCameraTargetHigh** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$A612 holdCamera** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$A618 cameraStepTowardTarget** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$A63E moveCamera** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$A64B clampCameraAtLeftEnd** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$A65B clampCameraAtRightEnd** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$ABE5 testCameraNearGoalEnd** (1 celdas distintas, 0 instr. de bloque omitidas): ATTACKING_SIDE 3685
- **$AD6C assignPlayerToEntity** (9 celdas distintas, 0 instr. de bloque omitidas): POSITION_B 123; POSITION_B+1 123; ENT[2].-67 28; ENT[3].-67 25; ENT[1].-67 23; ENT[0].-67 18; ENT[5].-67 13; ENT[4].-67 10
- **$AD8F testLeftEdgeInsidePitch** (1 celdas distintas, 0 instr. de bloque omitidas): POSITION_B+2 34
- **$ADA1 placeAtLeftCameraEdge** (2 celdas distintas, 0 instr. de bloque omitidas): POSITION_B 33; POSITION_B+1 33
- **$ADA9 testRightEdgeInsidePitch** (1 celdas distintas, 0 instr. de bloque omitidas): POSITION_B+2 25
- **$ADBD placeAtRightCameraEdge** (2 celdas distintas, 0 instr. de bloque omitidas): POSITION_B 25; POSITION_B+1 25
- **$ADF0 classifyCameraZone** (33 celdas distintas, 0 instr. de bloque omitidas): SCRATCH_ENTITY 75440; CAMERA_ZONE_LIMITS 37720; CAMERA_ZONE_LIMITS+1 37720; CAMERA_ZONE 37720; ATTACKING_SIDE 37720; MATCH_STATE 37720; CAMERA_ZONE_LIMITS+2 29696; CAMERA_ZONE_LIMITS+3 29696
- **$AFC2 testToucherSideAgainstCameraHalf** (7 celdas distintas, 0 instr. de bloque omitidas): ENT[5].-67 29; ENT[6].-67 27; ENT[4].-67 18; ENT[3].-67 14; ENT[2].-67 13; ENT[0].-67 6; ENT[1].-67 3
- **$B402 assignLeavingPlayer** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$B69F testEntityOutsideCamera** (3 celdas distintas, 0 instr. de bloque omitidas): TICKS 41788; POSITION_A+1 41701; POSITION_A 41701
- **$B7F4 testCameraArrived** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$B8A7 storeKickoffAim** (4 celdas distintas, 0 instr. de bloque omitidas): COMPUTER_KICK_DIRECTION 6; KICK_POWER 6; PITCH_TOP_LIMIT 6; KICK_TYPE 6
- **$B8CA testCameraArrivedAtHalfEnd** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$BA33 returnToCentreAfterGoal** (1 celdas distintas, 0 instr. de bloque omitidas): MATCH_STATE 3
- **$BA49 resetBallToCentre** (10 celdas distintas, 0 instr. de bloque omitidas): BALL_BOUNCE_PHASE 7; BALL_OUT 7; BALL_Y 7; PITCH_TOP_LIMIT 7; BALL_HEIGHT 7; MATCH_STATE 7; BALL_X_LOW 7; BALL_X_HIGH 7
- **$C3D7 appendScoresText** (17 celdas distintas, 0 instr. de bloque omitidas): $C384 3; $FF0E 3; $C381 3; $FF0B 3; $C383 3; $FF0D 3; $C380 3; $FF0A 3
- **$C8A7 escapeTowardBottom** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$C8B5 escapeTowardTop** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$C916 walkOutOfArea** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$CC43 startGoalKickRunUp** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$CD31 testReceiverSlotForEnd** (0 celdas distintas, 0 instr. de bloque omitidas): ninguna
- **$D261 startKeeperHold** (3 celdas distintas, 0 instr. de bloque omitidas): LAST_TOUCH_IDENTITY 2; ENT[1].-29 1; ENT[0].-29 1
- **$D75C testBallHeadingForGoal** (1 celdas distintas, 0 instr. de bloque omitidas): BALL_DIRECTION 803

**Agregado de todas las rutinas que tocan la cámara — top 20 por frecuencia** (234 celdas distintas, 18 instr. de bloque omitidas):

| # | Celda | Dirección | Accesos | Por cuadro |
|---|---|---|---|---|
| 1 | PRERENDER_ROWS | $9248 | 125124 | 28.01 |
| 2 | SPRITE_LOOP_COUNTER | $925F | 98298 | 22.01 |
| 3 | SCRATCH_ENTITY | $9274 | 75440 | 16.89 |
| 4 | $9927 | $9927 | 71472 | 16.00 |
| 5 | $9928 | $9928 | 71472 | 16.00 |
| 6 | TICKS | $9280 | 41788 | 9.35 |
| 7 | POSITION_A+1 | $9264 | 41701 | 9.34 |
| 8 | POSITION_A | $9263 | 41701 | 9.34 |
| 9 | ATTACKING_SIDE | $9272 | 41405 | 9.27 |
| 10 | MATCH_STATE | $92A0 | 37730 | 8.45 |
| 11 | CAMERA_ZONE_LIMITS | $AE59 | 37720 | 8.44 |
| 12 | CAMERA_ZONE_LIMITS+1 | $AE5A | 37720 | 8.44 |
| 13 | CAMERA_ZONE | $9273 | 37720 | 8.44 |
| 14 | BALL_ROLL_FRAME+1 | $925E | 35736 | 8.00 |
| 15 | FIRST_TEAM_SIDE | $9283 | 31282 | 7.00 |
| 16 | $9BDA | $9BDA | 31281 | 7.00 |
| 17 | $9BDC | $9BDC | 31281 | 7.00 |
| 18 | $9BDE | $9BDE | 31281 | 7.00 |
| 19 | $9BDB | $9BDB | 31281 | 7.00 |
| 20 | $9BDD | $9BDD | 31281 | 7.00 |

## 5. Flujo de valores visible

Salen de leer las instrucciones de §3 (de atrás hacia adelante para las escritoras, hacia adelante para las lectoras) y de los desensamblados; el seguimiento de registros lo hice linealmente por dirección e ignora saltos, así que donde hay ramas anoto las cantidades por rama (cada una es un dato de la grabación [D]). Los nombres de celdas son de Fable [F].

### 5a. De dónde sale lo que se escribe

| Celda | PC escritor (veces) | Valor escrito = | Origen (cadena de PC) | Clase |
|---|---|---|---|---|
| CAMERA_X | A643 (4454) | CAMERA_X + paso, con paso = clamp(TARGET − X, −3, +3) | A63E lee `(924D)` → HL; DE = (D=0, E=A) viene de A61B/A618 (lee `(924F)` y `(924D)`, SBC HL,DE) y de los topes A62D..A63C (CP 04 / CP FD) | dos celdas de cámara + constantes ±3 |
| CAMERA_X | 947A (3) | constante $00F6 (246) | LD HL,00F6 en 9477; el mismo $F6 se escribe en TARGET (BA6B) | constante |
| CAMERA_X | A64E (0), A65B (0) | $0000 / $01EC (492) | no corrieron: topes de A63E | constante |
| CAMERA_TARGET_X (bajo) | A5F8 (2795) | BALL_X_LOW − k | `LD A,(92F0)` + `SUB k` en una de 4 ramas: k=$3E (62) vía A5F3: 1931; k=$31 (49) vía A5EC: 838; k=$23 (35) vía A5CA: 16; k=$4D (77) vía A5DE: 10. Total 2795 | otra celda (pelota) − constante |
| CAMERA_TARGET_X (bajo) | A606 (608) | 0 (cero) | A604 `LD A,00` cuando BALL_X_HIGH − borrow ≥ $80 (resultado negativo); 608 de las 2795 | constante |
| CAMERA_TARGET_X (alto) | A609 (2795) | BALL_X_HIGH − borrow (o 0) | A5FB `LD A,(92F8)`; A5FE `SBC A,0` (acarreo de la resta de A5F8); si ≥ $80 pasa por A604 | otra celda (pelota) |
| CAMERA_TARGET_X | A615 (896) | CAMERA_X (16 bits) | A612 `LD HL,(924D)` → A615 `LD (924F),HL`: copia directa | otra celda de cámara |
| CAMERA_TARGET_X | BA6B (7) | constante $00F6 | BA68 `LD HL,00F6` | constante |
| CAMERA_LEAD | A5C7 (16) | $80 | A5C5 `LD A,80` | constante |
| CAMERA_LEAD | A5DB (10) | $00 | A5D9 `LD A,00` | constante |
| CAMERA_LEAD | BA65 (7) | $C0 | BA63 `LD A,C0` | constante |
| CAMERA_LEAD | D267 (2) | LAST_TOUCH_IDENTITY ($92C8) | D264 `LD A,(92C8)`; otra escritora no corrida, CC46, hace lo mismo desde CC43 | otra celda (no de cámara) |
| CAMERA_LEAD | 9469 LDIR (3) | 0 | LDIR de $925D sobre $925C..$93AB (inicio de partido) | relleno |
| CAMERA_X_BYTE | 9A60 (4470) | (CAMERA_X >> 2) & $FF | 9A4D `LD HL,(924D)`; 9A57..9A5D dos veces `SRL H; RR L`; 9A5F `LD A,L` | derivado de CAMERA_X |
| CAMERA_X_PHASE | 9A53 (4470) | CAMERA_X & 3 | 9A4D `LD HL,(924D)`; 9A50 `LD A,L`; 9A51 `AND 03` | derivado de CAMERA_X |
| CAMERA_X_PHASE | 993A (34020) | byte bajo de (X de la entidad − CAMERA_X) | 992C `LD H,(IX-106)` y 9929 `LD L,(IX-114)` (X de la entidad i del orden de dibujo); 9930 `LD DE,(924D)`; 9934 `SBC HL,DE`; 9939 `LD A,L` | dos celdas (entidad − cámara) |

Observación de datos: `$927F` se escribe 4470 veces por 9A53 (derivado de la cámara) y **34 020** por 993A (derivado de cada entidad); 34020 / 4467 = 7.6 por cuadro, no 8 (las que quedan fuera de la ventana saltan en 9936 antes de 993A: 35736 − 34020 = 1716). [D]

### 5b. Adónde va lo que se lee

| Celda leída | PC (veces) | Rutina [F] | Qué se hace con el valor después | Destino |
|---|---|---|---|---|
| CAMERA_X | A5A8 (3691) | cameraBallOffset | HL = BALL_X − CAMERA_X (A5AC); A5AE..A5BD comparan con 35, 49, 62/63, 77 (`CP $23/$31/$3F/$4D`) para elegir rama → decide cuál `SUB k` va a TARGET | una resta de 16 bits; decisión de rama → CAMERA_TARGET_X |
| CAMERA_X | A612 (896) | holdCamera | se copia a CAMERA_TARGET_X (A615) | celda de cámara |
| CAMERA_X | A61B (4454) | cameraStepTowardTarget | DE; A620 `SBC HL,DE` (HL = TARGET); A62A/A638 comparan el byte bajo con 4 y con $FD → paso | decide el paso de A63E |
| CAMERA_X | A63E (4454) | moveCamera | HL += paso; A643 lo vuelve a escribir; A646..A648 prueba el signo de H; A653..A659 compara con $01EC | CAMERA_X |
| CAMERA_X | 9A4D (4470) | finishMatchInterrupt | A: AND 3 → PHASE; HL >> 2 → BYTE; luego (9A63..9A6E) `AND 07; XOR 07` → B, `SRL L ×2; RES 0,L; LD H,80`: forma una dirección de $80xx (tabla en la imagen) | 2 celdas de cámara + puntero (HL=$80xx) y contador B |
| CAMERA_X | 9930 (35736) | selectSpriteInDrawOrder | DE; HL (X entidad) − DE → byte bajo a PHASE (993A); `SRL H; RRA ×2` → A = columna en bytes; 9943 `CP 1E` (30): ≥ 30 = fuera de la ventana (salta a 99B9) | CAMERA_X_PHASE + decisión de dibujar + columna de pantalla |
| CAMERA_X (bajo) | 9B64 (31281) | prerenderSpritesLoop | E = byte bajo de X; A = X de la entidad (IY−114); `SUB E; AND 3` → E (fase 0..3); `RLCA ×3` → D = 8·fase; `RLCA; ADD A,D` → 24·fase | índice (24·fase) a la imagen desplazada → buffer de la entidad |
| CAMERA_X_BYTE | 972C (4467) | locateHalfwayLine | `CPL; ADC A,4D` = 76 − byte (+acarreo); `CP 1D` (29): ≥ 29 → no se dibuja; `ADD A,60; LD L,A; LD D,48` → dirección $48xx | dirección de pantalla; 13 escrituras `LD (HL),E` de los píxeles de la línea (HALFWAY_LINE_PIXELS[fase]) |
| CAMERA_X_PHASE | 971F (4467) | locateHalfwayLine | `LD E,A; ADD HL,DE` índice a HALFWAY_LINE_PIXELS ($9D9E); `LD E,(HL)` | píxel de la línea → bytes de pantalla |
| CAMERA_X_BYTE | 9782 (4467) | drawBottomTouchline | C = byte; `CP 3E` (62): ≥ 62 salta a 97B2 (variante derecha); si no, `INC A` y largo recortado `CP 0F` (15) | elige entre drawTopTouchlineLeft/Right y recorta largo de PUSH |
| CAMERA_X_BYTE | 9819 (4467) | selectPitchEndDiagonals | `CP 3E`: < 62 → IX = $9857 (tabla izquierda); ≥ 62 → IX = $9860 (derecha) | puntero IX de tabla |
| CAMERA_X_BYTE | 9828 (11559) / 986E (1842) | testLeft/RightDiagonalVisible | columna = tabla[0] − byte (9831/9836, `+1` con fase 0) / `CPL; ADD A,(IX+0)`; `CP 1A` (26) corta; `ADD A,(HL)` con HL = $FBxx (tabla de líneas de pantalla) | columna → dirección de pantalla de la línea inclinada |
| CAMERA_X_PHASE | 982C (11559) | testLeftDiagonalVisible | `CP 01` fija el acarreo → `ADC A,0` sobre tabla[0] | +1 en la columna |
| CAMERA_X_BYTE | 9A95 (4470) | storePitchCurvePointer | `CP 46` (70): < 70 → DE=$072D,C=0; ≥ 70 → DE=$0F2C,C=4; escribe D/E en $9ACE, $9AD8, $9AE0 (código automodificado) | **opcodes de otra rutina** ($9AAx→ drawPitchDiagonal) y C |
| CAMERA_X_PHASE | 9AB1 (4470) | generateDiagonalCode | `ADD A,C; RLCA` → índice a DIAGONAL_MASKS; E/D = máscara; 9ABD `LD (9AF4),DE` | **operando de código** $9AF4/$9AF5 (automodificado) |
| CAMERA_X_PHASE | 9CA0 (4266) | locateBallImage | `AND 3; RLCA; E=2·fase; RLCA ×2; ADD A,E` → 10·fase → índice a imagen de pelota (BALL_IMAGES + 40·fase de bote + 10·fase) | puntero de SP a la imagen |
| CAMERA_X_PHASE | 9DB7 (3608) | locateControlMarker | `AND 3; OR D; RLCA…; ADD A,FF` → L | índice a imagen del indicador |
| CAMERA_LEAD | A59C (3691) | cameraBallOffset | C = lead; A5B5 `SLA C` y chequeo de bits 6/7 (JP M/JR C) en A5B8..A5BB, A610 | selecciona rama (franja 35/49 vs 62/77) |
| CAMERA_TARGET_X | A618 (4454) | cameraStepTowardTarget | HL = TARGET; `SBC HL,DE` (DE = X) → H/L del paso | → CAMERA_X |
| CAMERA_TARGET_X | B7F7 (90), B8CA (4) | testCameraArrived… | `SBC HL,DE` con CAMERA_X (B7FC); `JR NZ`: si iguales llama B809 (texto de cartel `BANNER_TEXT`) y B6EF | espera a que la cámara llegue (igualdad exacta) |
| CAMERA_X | ABE5 (3685) | testCameraNearGoalEnd | `LD A,H; CP 01; CCF; RRA; AND 80` → `LD (9272),A`; después HL − $28 y HL − $01A6 | ATTACKING_SIDE ($9272) = $80 si CAMERA_X ≥ 256, 0 si no; y compara con los extremos 40 y 422 |
| CAMERA_X | ADFF (91244) | classifyCameraZone | dentro de un bucle: HL = X − límite (AE59..: 109,187,305,383) hasta NC; A cuenta; 2.4 lecturas por llamada (37720 llamadas) | **CAMERA_ZONE ($9273)** (AE1F) y, aparte, ATTACKING_SIDE (AE14) desde la entidad |
| CAMERA_X | AD75, AD97, ADB5 (123, 34, 25) | assignPlayerToEntity y vecinos | POSITION_B (la X de la formación) − X: dentro/fuera de la ventana (límite $70 = 112) | decisión de ramas; ADA1 y ADBD escriben POSITION_B = X y X + 112 (y de ahí a los campos −114 / −106 de la entidad, su X, por ADCA..ADD0) |
| CAMERA_X | B6A3 (41788) | testEntityOutsideCamera | `CALL B2E0` → L; `LD A,(9280); CP L; JR NZ,B69F` reintenta (87 de las 41788 pasadas, por 41701 lecturas de POSITION_A); después `POSITION_A − X` y `− $70` | guarda con TICKS (reintenta) + prueba de ventana de 112 unidades (el nombre de Fable solo describe la segunda parte) |
| CAMERA_X+1 | AFC2 (110), BA3B (3), C3E8 (3), C8A9 (27), C8B7 (16), C916 (33), D75C (803) | varias (IA, Cartel, Reanudación) | solo el byte alto: `AND A` / `CP 01` ⇒ mitad izquierda (0) o derecha (1) de la cancha; después ramas (D75C: BALL_DIRECTION $50 / $40; C8A9: destino 0x41 vs 0x34; BA3B: KICKOFF_SIDE = $80 o 0; AFC2: `RRA; XOR (IX-67)` con la identidad) | decisión de rama por mitad de cancha |

## 6. Orden temporal

**Qué dice el programa [D]:** el contador de ejecuciones por instrucción permite distinguir las dos mitades de la ISR: la de dibujo corre 4467 veces (`$971F`, `$9815`, `$990D` ...), la de física 4470 (`$9A4D`, `$9A95`, `$9AB1`); entre las dos suman 8937, que es lo que dice la anotación de `matchInterruptHandler` ("8937 corridas en 4467 cuadros"). **No hay timestamps dentro de un cuadro en `acc.txt`**: el único eje de tiempo son las tajadas de 256 cuadros; el orden *dentro* de la ISR sale de la estructura del código, no de una medición.

**Orden estático dentro de la ISR [F, de la fuente anotada `matchInterruptHandler` en orden de aparición]** (índice = posición de la llamada en el cuerpo; las rutinas cercanas se muestran para dar contexto; `…` = omitidas):

- 2 `toggleIsrPhase` ($965C)
- 3 `beginPhysicsHalf` ($9E2F)
- …
- 195 `testCameraFollowsBall` ($A594)
- 196 `cameraBallOffset` ($A59C) **◄ toca la cámara**
- 197 `classifyBallInCameraWindow` ($A5B5)
- 198 `leadCameraLeft` ($A5C5) **◄ toca la cámara**
- 199 `leadCameraRight` ($A5D9) **◄ toca la cámara**
- 200 `cameraTargetBallAt49` ($A5EC)
- 201 `cameraTargetBallAt62` ($A5F3)
- 202 `storeCameraTarget` ($A5F8) **◄ toca la cámara**
- 203 `clampCameraTargetAtZero` ($A604) **◄ toca la cámara**
- 204 `storeCameraTargetHigh` ($A609) **◄ toca la cámara**
- 205 `holdCamera` ($A612) **◄ toca la cámara**
- 206 `cameraStepTowardTarget` ($A618) **◄ toca la cámara**
- 207 `clampCameraStepLeft` ($A637)
- 208 `clampCameraStepRight` ($A62A)
- 209 `moveCamera` ($A63E) **◄ toca la cámara**
- 210 `testCameraRightEnd` ($A653)
- 211 `clampCameraAtRightEnd` ($A65B) **◄ toca la cámara**
- 212 `clampCameraAtLeftEnd` ($A64B) **◄ toca la cámara**
- 213 `testDrawOrderReady` ($A65F)
- …
- 216 `followPitchStripPointer` ($9A7A)
- 217 `storePitchCurvePointer` ($9A8F) **◄ toca la cámara**
- 218 `selectLeftViewDiagonalOpcodes` ($9A9E)
- 219 `generateDiagonalCode` ($9AA3) **◄ toca la cámara**
- 220 `emitDiagonalStep` ($9ACE)
- …
- 228 `nextPitchScreenThird` ($9714)
- 229 `locateHalfwayLine` ($971F) **◄ toca la cámara**
- 230 `beginHalfwayLine` ($9736)
- …
- 233 `drawHalfwayLineEnd` ($975C)
- 234 `drawBottomTouchline` ($9767) **◄ toca la cámara**
- 235 `drawTopTouchlineRightView` ($97B2)
- …
- 245 `nextPenaltyAreaLine` ($980E)
- 246 `selectPitchEndDiagonals` ($9815) **◄ toca la cámara**
- 247 `selectLeftEndDiagonals` ($9823)
- 248 `testLeftDiagonalVisible` ($9827) **◄ toca la cámara**
- 249 `clipLeftDiagonalLength` ($9839)
- …
- 252 `selectRightEndDiagonals` ($9869)
- 253 `testRightDiagonalVisible` ($986D) **◄ toca la cámara**
- 254 `clipRightDiagonalLength` ($987C)
- …
- 259 `beginSpriteLoop` ($98AB)
- 260 `selectSpriteInDrawOrder` ($990D) **◄ toca la cámara**
- 261 `spriteScreenColumn` ($9939) **◄ toca la cámara**
- 262 `testSpriteIsBall` ($9948)
- 263 `locateBallImage` ($9C9F) **◄ toca la cámara**
- 264 `drawBallShadow` ($9CD1)
- …
- 273 `testMarkerBlinkPhase` ($9DA8)
- 274 `locateControlMarker` ($9DAF) **◄ toca la cámara**
- 275 `drawControlMarkerRow` ($9DDC)
- …
- 306 `curveSameThirdAfterSecondByte` ($9902)
- 307 `finishMatchInterrupt` ($9A2C) **◄ toca la cámara**
- 308 `prerenderSprites` ($9B1C)

Lectura de ese orden: **mitad de física** = `beginPhysicsHalf` (#3) → bucle de entidades → … → `advanceBallSpin` (#194) → bloque de cámara #195–#212 → `testDrawOrderReady`/`publishDrawOrder` (#213–214) → `prerenderEntities6To3AndReadQuitKey` (#215, que contiene el tramo $9A42–$9A6E que parte CAMERA_X en BYTE y PHASE) → `followPitchStripPointer`, `storePitchCurvePointer` (lee BYTE), `generateDiagonalCode` (lee PHASE) (#216–#219) → `finishMatchInterrupt` (#307, último). **Mitad de dibujo** = `prerenderEntities2To0` (#224) → `beginClearPitchWindow` (#226) → línea de mitad de cancha ($971F, BYTE y PHASE) → bandas ($9767, BYTE) → diagonales ($9815–$986D) → sprites (`selectSpriteInDrawOrder` #260, lee CAMERA_X y pisa PHASE).

Consecuencia de ese orden [D, lectura del desensamblado]: en la mitad de física, BYTE y PHASE se escriben (9A53/9A60) **después** de que A63E mueve CAMERA_X, y se leen en la misma mitad (9A95, 9AB1) y en la mitad de dibujo siguiente (971F...986E). En la mitad de dibujo, 993A pisa PHASE por cada sprite (hasta 8), así que 9CA0 y 9DB7 (pelota y marcador, que corren dentro del bucle de sprites) leen la fase **de la entidad**, mientras que 971F y 982C (antes del bucle) leen la de la cámara.

### Veces por cuadro y tajadas activas

| PC | Celda y operación | Rutina [F] | Hilo [D] | Accesos | Por cuadro (÷4467) | Tajadas (primera–última) |
|---|---|---|---|---|---|---|
| ADFF | CAMERA_X R | $ADF0 classifyCameraZone | principal | 91244 | 20.426 | 82 (34–215) |
| B6A3 | CAMERA_X R | $B69F testEntityOutsideCamera | principal | 41788 | 9.355 | 90 (31–215) |
| 9930 | CAMERA_X R | $990D selectSpriteInDrawOrder | ISR | 35736 | 8.000 | 94 (31–215) |
| 993A | CAMERA_X_PHASE W | $9939 spriteScreenColumn | ISR | 34020 | 7.616 | 94 (31–215) |
| 9B64 | CAMERA_X R | $9B23 prerenderSpritesLoop | ISR | 31281 | 7.003 | 94 (31–215) |
| 9828 | CAMERA_X_BYTE R | $9827 testLeftDiagonalVisible | ISR | 11559 | 2.588 | 89 (31–215) |
| 982C | CAMERA_X_PHASE R | $9827 testLeftDiagonalVisible | ISR | 11559 | 2.588 | 89 (31–215) |
| 9A4D | CAMERA_X R | $9A2C finishMatchInterrupt | ISR | 4470 | 1.001 | 94 (31–215) |
| 9A53 | CAMERA_X_PHASE W | $9A2C finishMatchInterrupt | ISR | 4470 | 1.001 | 94 (31–215) |
| 9A60 | CAMERA_X_BYTE W | $9A2C finishMatchInterrupt | ISR | 4470 | 1.001 | 94 (31–215) |
| 9A95 | CAMERA_X_BYTE R | $9A8F storePitchCurvePointer | ISR | 4470 | 1.001 | 94 (31–215) |
| 9AB1 | CAMERA_X_PHASE R | $9AA3 generateDiagonalCode | ISR | 4470 | 1.001 | 94 (31–215) |
| 971F | CAMERA_X_PHASE R | $971F locateHalfwayLine | ISR | 4467 | 1.000 | 94 (31–215) |
| 972C | CAMERA_X_BYTE R | $971F locateHalfwayLine | ISR | 4467 | 1.000 | 94 (31–215) |
| 9782 | CAMERA_X_BYTE R | $9767 drawBottomTouchline | ISR | 4467 | 1.000 | 94 (31–215) |
| 9819 | CAMERA_X_BYTE R | $9815 selectPitchEndDiagonals | ISR | 4467 | 1.000 | 94 (31–215) |
| A618 | CAMERA_TARGET_X R | $A618 cameraStepTowardTarget | ISR | 4454 | 0.997 | 94 (31–215) |
| A61B | CAMERA_X R | $A618 cameraStepTowardTarget | ISR | 4454 | 0.997 | 94 (31–215) |
| A63E | CAMERA_X R | $A63E moveCamera | ISR | 4454 | 0.997 | 94 (31–215) |
| A643 | CAMERA_X W | $A63E moveCamera | ISR | 4454 | 0.997 | 94 (31–215) |
| 9CA0 | CAMERA_X_PHASE R | $9C9F locateBallImage | ISR | 4266 | 0.955 | 94 (31–215) |
| A59C | CAMERA_LEAD R | $A59C cameraBallOffset | ISR | 3691 | 0.826 | 80 (34–215) |
| A5A8 | CAMERA_X R | $A59C cameraBallOffset | ISR | 3691 | 0.826 | 80 (34–215) |
| ABE5 | CAMERA_X R | $ABE5 testCameraNearGoalEnd | principal | 3685 | 0.825 | 85 (33–215) |
| 9DB7 | CAMERA_X_PHASE R | $9DAF locateControlMarker | ISR | 3608 | 0.808 | 80 (34–215) |
| A5F8 | CAMERA_TARGET_X W | $A5F8 storeCameraTarget | ISR | 2795 | 0.626 | 72 (34–215) |
| A609 | CAMERA_TARGET_X W | $A609 storeCameraTargetHigh | ISR | 2795 | 0.626 | 72 (34–215) |
| 986E | CAMERA_X_BYTE R | $986D testRightDiagonalVisible | ISR | 1842 | 0.412 | 17 (34–201) |
| A612 | CAMERA_X R | $A612 holdCamera | ISR | 896 | 0.201 | 51 (34–214) |
| A615 | CAMERA_TARGET_X W | $A612 holdCamera | ISR | 896 | 0.201 | 51 (34–214) |
| D75C | CAMERA_X R | $D75C testBallHeadingForGoal | principal | 803 | 0.180 | 30 (38–215) |
| A606 | CAMERA_TARGET_X W | $A604 clampCameraTargetAtZero | ISR | 608 | 0.136 | 20 (45–215) |
| AD75 | CAMERA_X R | $AD6C assignPlayerToEntity | principal | 123 | 0.028 | 44 (35–203) |
| AFC2 | CAMERA_X R | $AFC2 testToucherSideAgainstCameraHalf | principal | 110 | 0.025 | 49 (34–214) |
| B7F4 | CAMERA_X R | $B7F4 testCameraArrived | principal | 90 | 0.020 | 12 (33–175) |
| B7F7 | CAMERA_TARGET_X R | $B7F4 testCameraArrived | principal | 90 | 0.020 | 12 (33–175) |
| AD97 | CAMERA_X R | $AD8F testLeftEdgeInsidePitch | principal | 34 | 0.008 | 25 (36–203) |
| ADA1 | CAMERA_X R | $ADA1 placeAtLeftCameraEdge | principal | 33 | 0.007 | 24 (36–203) |
| C916 | CAMERA_X R | $C916 walkOutOfArea | principal | 33 | 0.007 | 4 (72–143) |
| C8A9 | CAMERA_X R | $C8A7 escapeTowardBottom | principal | 27 | 0.006 | 11 (64–214) |
| ADB5 | CAMERA_X R | $ADA9 testRightEdgeInsidePitch | principal | 25 | 0.006 | 17 (35–199) |
| ADBD | CAMERA_X R | $ADBD placeAtRightCameraEdge | principal | 25 | 0.006 | 17 (35–199) |
| A5C7 | CAMERA_LEAD W | $A5C5 leadCameraLeft | ISR | 16 | 0.004 | 16 (35–204) |
| C8B7 | CAMERA_X R | $C8B5 escapeTowardTop | principal | 16 | 0.004 | 6 (63–214) |
| A5DB | CAMERA_LEAD W | $A5D9 leadCameraRight | ISR | 10 | 0.002 | 10 (34–204) |
| BA65 | CAMERA_LEAD W | $BA49 resetBallToCentre | principal | 7 | 0.002 | 7 (31–175) |
| BA6B | CAMERA_TARGET_X W | $BA49 resetBallToCentre | principal | 7 | 0.002 | 7 (31–175) |
| B8C7 | CAMERA_X R | $B8A7 storeKickoffAim | principal | 4 | 0.001 | 1 (76–76) |
| B8CA | CAMERA_TARGET_X R | $B8CA testCameraArrivedAtHalfEnd | principal | 4 | 0.001 | 1 (76–76) |
| 947A | CAMERA_X W | $945F resetMatchVariables | principal | 3 | 0.001 | 3 (31–175) |
| BA3B | CAMERA_X R | $BA33 returnToCentreAfterGoal | principal | 3 | 0.001 | 3 (47–66) |
| C3E8 | CAMERA_X R | $C3D7 appendScoresText | principal | 3 | 0.001 | 3 (46–64) |
| D267 | CAMERA_LEAD W | $D261 startKeeperHold | principal | 2 | 0.000 | 2 (72–142) |

**Línea de tiempo** (cada carácter = 4 tajadas = 1024 cuadros RZX; `#` = alguna actividad; 70 caracteres = 280 tajadas) [D]:

```
947A .......#..........................#........#..........................  CAMERA_X <- $F6 (partido nuevo)
BA6B .......#...#..#.#..#..............#........#..........................  TARGET <- $F6 (pelota al centro)
A5A8 ........############..............###.......##########................  lee X (con bit 6 de MATCH_STATE: sigue la pelota)
A612 ........###.#######...............##........########.#................  hold: TARGET <- X
A5C7 ........#.#.##.####................#........##.#..##..................  LEAD <- $80
A5DB ........##..#..#............................#.###..#..................  LEAD <- 0
D267 ..................#................#..................................  LEAD <- LAST_TOUCH
A63E .......#############..............###......###########................  moveCamera (física)
9A4D .......#############..............###......###########................  BYTE/PHASE <- X (física)
9930 .......#############..............###......###########................  sprites (dibujo)
ABE5 ........############..............###.......##########................  ATTACKING_SIDE <- X (principal)
ADFF ........############..............###.......##########................  classifyCameraZone (principal)
B7F4 ........#..##.#.##................#........#..........................  cámara llegó? (principal)
AD75 ........######.#.###...............##.......#######...................  asigna jugador (principal)
```

Sobre la línea de tiempo [D]: `A63E` (moveCamera) tiene actividad en las tajadas 31–76, 138–144, 175–215; `947A` (partido nuevo) corre en las tajadas 31, 138, 175. Es decir, hay tres bloques de actividad de cámara y cada uno empieza con un `947A`: lo que parece ser tres partidos en la grabación (inferencia mía, no dato). `BA6B` (pelota al centro) corre en las tajadas 31, 47, 57, 66, 76, 138, 175.

**Aritmética de conteos** [D]: física 4470; cámara con bit 6 (`A5A8`) 3691 = 2795 (objetivo = pelota − k, `A5F8`) + 896 (`hold`, `A615`); sin bit 6: 4454 − 3691 = 763 que saltan de A599 a A618 sin tocar el objetivo; `A618`/`A63E` 4454; 4470 − 4454 = **16** mitades de física que no llegan a `moveCamera` (coincide numéricamente con las 16 escrituras de `A5C7`, que puede ser casualidad: no lo verifiqué).

Por cuadro: dibujo 1.0× en 971F, 9767, 9815, 972C, 9782, 9819; 9828 2.6×; sprites 8.0× (9930, 8 sprites); física 1.0× (9A4D, 9A95, 9AB1), 1.0× `A63E`. Bucle principal (no sincronizado con el cuadro): `classifyCameraZone` ADFF 20.4× (≈ 8.4 llamadas × 2.4 lecturas), `B6A3` 9.4×, `ABE5` 0.8×.
