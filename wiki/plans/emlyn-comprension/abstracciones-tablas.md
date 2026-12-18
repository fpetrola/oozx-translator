# Emlyn: tablas por abstraccion

Generado por `emlyn-tools/tablas.py` desde los comentarios y las etiquetas `@abstraccion` de la fuente anotada; no se edita a mano. La descripcion de cada abstraccion esta en `abstracciones.md`.

Columnas fijas. Metodos: direccion original, nombre, certeza (confirmado / incierto / numerado), que hace. Memoria: direccion (o desplazamiento del campo de entidad respecto de IX / IY = $935B + entidad), constante, clase (celda / campo / puerto), certeza, contenido.

## Arbitro

77 metodos (11 inciertos), 1 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $B710 | `refereeStep` | confirmado | paso del arbitro, al final de la tarea de choques ($BF2B, periodo 6): despacha por MATCH_STATE con las tablas $B74C (valores 0, 1, 2, 3, 4, 0xC0) y $B752 (rutinas). |
| $B717 | `rollCrowdNoise` | confirmado | azar del publico: R & 7 distinto de 0 = nada. |
| $B71E | `chooseCrowdSound` | confirmado | el bit 4 de R elige el canal de sonido 3 o 4. |
| $B725 | `triggerCrowdSound4` | confirmado | SOUND_TRIGGERS + 4 = 1. |
| $B72A | `triggerCrowdSound3` | confirmado | SOUND_TRIGGERS + 3 = 1. |
| $B72D | `dispatchMatchState` | confirmado | busca MATCH_STATE en los 6 valores de $B74C (de atras para adelante); si no esta sigue en la rutina de pelota en juego ($B973). |
| $B741 | `loadMatchStateHandler` | confirmado | HL = rutina del estado, de la tabla $B752; el JP (HL) que sigue entra. |
| $B979 | `testRestartStillWaiting` | confirmado | en juego: con el temporizador andando y MATCH_STATE 0xC0 no se examina nada. |
| $B983 | `testHalfTimeSeconds` | confirmado | fin del tiempo: CLOCK_SECONDS tiene que ser 0. |
| $B989 | `testHalfTimeMinutes` | confirmado | y CLOCK_MINUTES igual a HALF_MINUTES. |
| $B993 | `gotoGoalCheck` | confirmado | todavia no termina: sigue en el examen de gol ($B9AE). |
| $B996 | `endHalf` | confirmado | fin del tiempo: MATCH_STATE = 1, silbato largo (SOUND_TRIGGERS + 1), resetEntitiesForRestart, pelota al centro y cartel borrado. |
| $B9B9 | `testGoalHeight` | confirmado | gol: la pelota salio (BALL_OUT con bit 7, que no sea la falta 0x81) con altura menor que 30. |
| $B9C0 | `testGoalMouthTop` | confirmado | gol: BALL_OUT_Y 94 o mas. |
| $B9CB | `testGoalOnlyInPlay` | confirmado | gol: BALL_OUT_Y menor que 129 y MATCH_STATE con el nibble bajo en 0 (en juego). |
| $B9D2 | `scoreGoal` | confirmado | gol: suma 1 a SCORE (el byte $9253 si la pelota salio por el fondo derecho, $9254 por el izquierdo), silbato, BALL_OUT pasa a 0x7F (atendida) y resetEntitiesForRestart. |
| $B9FB | `findScorerOnScreen` | confirmado | si el gol no fue en contra, busca entre las 7 entidades al que pateo ultimo (LAST_KICKER_IDENTITY). |
| $BA07 | `testEntityIsScorer` | confirmado | bucle: compara la identidad. |
| $BA10 | `startGoalPause` | confirmado | gol sin goleador en pantalla (o en contra): arranca el temporizador y MATCH_STATE = 3. |
| $BA17 | `startGoalCelebration` | confirmado | goleador en pantalla: ROSTER_FROZEN = 0xFF y MATCH_STATE = 4 (el goleador festeja; endGoalCelebration lo pasa a 3). |
| $BA1E | `storeGoalState` | confirmado | MATCH_STATE = 3 o 4 y BALL_PLACED = 0. |
| $BA2B | `waitAfterGoal` | confirmado | MATCH_STATE 3: sonido de publico (canal 2 = 125) y espera de 125 ticks. |
| $BA33 | `returnToCentreAfterGoal` | confirmado | pelota al centro y MATCH_STATE = 2 (vuelta al medio); KICKOFF_SIDE = 0x80 si la camara esta en la mitad derecha: saca el equipo que recibio el gol. |
| $BA43 | `storeKickoffSide` | confirmado | guarda KICKOFF_SIDE. |
| $C422 | `testKeeperWhileInPlay` | confirmado | tarea del jugador en turno, primer paso: en juego (MATCH_STATE 0xC0) y sin enfriamiento de toque corre la rutina del arquero ($BBBC). |
| $C42A | `loadLastTouchSide` | confirmado | ATTACKING_SIDE = lado del ultimo que toco la pelota. |
| $C438 | `testRefereeTick` | confirmado | el arbitro mira la pelota 1 de cada 8 ticks, salvo pedido ($929F) o pelota recien salida. |
| $C43F | `testBallJustOut` | confirmado | con BALL_OUT sin bit 7 saltea al jugador en turno ($C673). |
| $C446 | `clearStaleRestartRoles` | confirmado | deja ENTITY_STATE solo a quien tiene el rol de la reanudacion en curso (MATCH_STATE & 15) o el estado 1; el resto vuelve a 0. |
| $C466 | `clearRunTargets` | incierto | en juego: borra $938E-$9394 (un byte por entidad). |
| $C46F | `testBallOutFlags` | confirmado | BALL_OUT: bit 7 = recien salio (decideRestart); 0x7F = salida atendida, se revisa otra vez despues de 10 pasadas (OUT_RECHECK_COUNTDOWN); 0 = adentro. |
| $C478 | `countOutRecheck` | confirmado | OUT_RECHECK_COUNTDOWN--; al llegar a 0 vuelve a examinar la salida. |
| $C483 | `resetOutRecheck` | confirmado | pelota adentro: OUT_RECHECK_COUNTDOWN = 10. |
| $C48B | `decideRestart` | confirmado | la pelota salio: elige la reanudacion por donde salio y quien la toco ultimo. BALL_OUT 0x81 = falta (awardFoul). |
| $C493 | `testOutOverTouchline` | confirmado | BALL_OUT_Y menor que 65 o desde 166: lateral. |
| $C4A8 | `testOutThroughGoalMouth` | confirmado | entre los palos: con altura menor que 30 es gol. |
| $C4AF | `testGoalAlreadyCounted` | confirmado | si OUT_RECHECK_COUNTDOWN no es 0 el gol es de refereeStep; si no, se trata como salida por el fondo. |
| $C4B6 | `testLastTouchSideAtGoalLine` | confirmado | salida por el fondo: cruza el lado del ultimo toque con el fondo por donde salio (byte alto de BALL_OUT_X). |
| $C4BC | `testRightEndForSideB` | confirmado | ultimo toque del lado 0x80. |
| $C4C4 | `testRightEndForSideA` | confirmado | ultimo toque del lado 0. |
| $C4CA | `awardGoalKick` | incierto | saque de arco: arranca el temporizador y busca al arquero (numero 0) entre las 7 entidades; si no esta en pantalla prueba otra vez en la pasada siguiente. |
| $C4D3 | `findKeeperEntity` | confirmado | bucle: identidad & 0x7F = 0. |
| $C4E1 | `placeGoalKick` | incierto | ENTITY_STATE del arquero = 8, posicion de la pelota para el saque desde la tabla $CC7E (X y Y por lado y mitad) y MATCH_STATE = 0xC8. |
| $C501 | `awardCorner` | confirmado | corner: elige la esquina por la mitad de arriba o de abajo (BALL_OUT_Y menor que 114) y por el fondo. |
| $C508 | `selectTopCorner` | confirmado | esquina de arriba: X baja 0x3D o 0x27, direccion de apuntado 0x40. |
| $C515 | `selectBottomCorner` | confirmado | esquina de abajo: X baja 0x0B o 0x59, direccion de apuntado 0x10 o 0x70. |
| $C51E | `selectBottomRightCorner` | confirmado | esquina de abajo a la derecha. |
| $C521 | `storeCornerSpot` | confirmado | BALL_OUT_X (byte bajo) = la esquina, CORNER_AIM_DIRECTION = la direccion, temporizador y MATCH_STATE = 0xC6. |
| $C532 | `storeRestartState` | confirmado | MATCH_STATE = 0xC5 (lateral) o 0xC6 (corner); BALL_OUT_Y pasa a la linea: 64 arriba o 167 abajo. |
| $C540 | `storeRestartLineY` | confirmado | guarda BALL_OUT_Y. |
| $C546 | `findRestartTaker` | confirmado | elige quien saca: la primera entidad del equipo contrario al ultimo toque, que no sea el arquero ni la maneje un humano. |
| $C54C | `testRestartTakerCandidate` | confirmado | bucle de findRestartTaker. |
| $C559 | `testCandidateNotHuman` | confirmado | ENTITY_CONTROL = 0. |
| $C566 | `assignRestartRole` | confirmado | ENTITY_STATE del elegido = MATCH_STATE & 15 (5 lateral, 6 corner, 11 tiro libre, 12 penal); BALL_PLACED = 0 y RESTART_KICK_READY = 0. |
| $C576 | `handBallToOtherTeam` | confirmado | LAST_TOUCH_IDENTITY ^= 0x90: desde aca "el ultimo toque" es del equipo que saca; silbato y pelota suelta y quieta. |
| $C58E | `freeBallForRestart` | confirmado | BALL_OWNER = 0xFF, BALL_SPEED = 0. |
| $C59A | `awardFoul` | incierto | falta (BALL_OUT 0x81): dentro del area del que la cometio es penal; si no, tiro libre. |
| $C5A6 | `testFoulByDefendingSide` | confirmado | el penal solo vale si la falta es del equipo que defiende ese fondo. |
| $C5B4 | `findPenaltyTaker` | incierto | busca hacia atras una entidad del equipo favorecido con control humano o activo. |
| $C5B8 | `testPenaltyTakerCandidate` | confirmado | bucle: equipo. |
| $C5C3 | `testPenaltyTakerControlled` | confirmado | bucle: ENTITY_CONTROL con bit 6 o 7. |
| $C5CA | `awardPenalty` | incierto | MATCH_STATE = 0xCC, BALL_OUT_Y = 111 y X = 528 o 84 (los puntos del penal). |
| $C5DD | `selectLeftPenaltySpot` | confirmado | X = 84. |
| $C5E0 | `storePenaltySpot` | confirmado | guarda BALL_OUT_X. |
| $C5E5 | `awardFreeKick` | incierto | MATCH_STATE = 0xCB; la Y de la falta se recorta a 69-162 y la X se corre si quedo detras de la linea de fondo. |
| $C5F6 | `clampFreeKickTop` | confirmado | Y minima 69. |
| $C5F9 | `testFreeKickBottom` | confirmado | Y maxima 162. |
| $C5FE | `clampFreeKickBottom` | confirmado | Y = 162. |
| $C601 | `adjustFreeKickX` | confirmado | testBeyondSlantedLine con margen 4. |
| $C60E | `storeFreeKickX` | confirmado | guarda la X corregida. |
| $D18E | `endGoalCelebration` | confirmado | el goleador termino su accion: ROSTER_FROZEN = 0 y MATCH_STATE = 3. |
| $D67A | `testInsideAreaOrArc` | incierto | como testInsidePenaltyArea pero ademas prueba un area mas chica (Y 86 a 139, margen 89). |
| $D67E | `testInsidePenaltyArea` | confirmado | carry = la entidad IY esta dentro del area: Y entre 76 y 153 y X mas alla de la linea del area (testBeyondSlantedLine con margen 76). |
| $D680 | `testInsideBox` | confirmado | cuerpo comun de las dos pruebas de area; $9276 = cual. |
| $DDFA | `testBallOwnedForFoul` | incierto | pausa mas B con la opcion $7FEA: si nadie lleva la pelota no hace nada. |
| $DE01 | `markFoulAtBall` | incierto | marca una falta contra el que lleva la pelota: anota la posicion de la pelota en BALL_OUT_X / BALL_OUT_Y, tira al poseedor (accion 14 por 20 ciclos), LAST_TOUCH_IDENTITY = su rival y BALL_OUT = BALL_OWNER = 0x81. |
| $DE41 | `testFoulOption` | incierto | pausa mas B: con la opcion $7FEA distinta de 0 sigue en testBallOwnedForFoul. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $92DA | `OUT_RECHECK_COUNTDOWN` | celda | confirmado | pasadas del arbitro que faltan para volver a examinar una salida ya atendida; 10 con la pelota adentro. |

## Camara

18 metodos (0 inciertos), 5 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $A594 | `testCameraFollowsBall` | confirmado | camara: el objetivo solo se recalcula con el bit 6 de MATCH_STATE (0xC0 a 0xCC: juego y saques). |
| $A59C | `cameraBallOffset` | confirmado | HL = X de la pelota - CAMERA_X (la ventana mide 112 unidades); C = CAMERA_LEAD. |
| $A5B5 | `classifyBallInCameraWindow` | confirmado | pelota dentro de la ventana (0 a 255): segun el lado de CAMERA_LEAD compara su posicion con las franjas 35 / 49 (adelanto a la izquierda) o 63 / 77 (a la derecha). |
| $A5C5 | `leadCameraLeft` | confirmado | CAMERA_LEAD = 0x80 y objetivo = X de la pelota - 35. |
| $A5D9 | `leadCameraRight` | confirmado | CAMERA_LEAD = 0 y objetivo = X de la pelota - 77. |
| $A5EC | `cameraTargetBallAt49` | confirmado | objetivo = X de la pelota - 49. |
| $A5F3 | `cameraTargetBallAt62` | confirmado | objetivo = X de la pelota - 62. |
| $A5F8 | `storeCameraTarget` | confirmado | guarda CAMERA_TARGET_X (0 si da negativo). |
| $A604 | `clampCameraTargetAtZero` | confirmado | objetivo negativo: CAMERA_TARGET_X = 0. |
| $A609 | `storeCameraTargetHigh` | confirmado | guarda el byte alto de CAMERA_TARGET_X. |
| $A612 | `holdCamera` | confirmado | la pelota esta dentro de la franja: objetivo = CAMERA_X. |
| $A618 | `cameraStepTowardTarget` | confirmado | diferencia entre CAMERA_TARGET_X y CAMERA_X, limitada a 3 unidades por ciclo en cada sentido. |
| $A62A | `clampCameraStepRight` | confirmado | diferencia positiva: hasta 3 pasa entera. |
| $A637 | `clampCameraStepLeft` | confirmado | diferencia negativa: hasta -3 pasa entera. |
| $A63E | `moveCamera` | confirmado | CAMERA_X += paso; despues se limita a 0..492. |
| $A64B | `clampCameraAtLeftEnd` | confirmado | CAMERA_X = 0. |
| $A653 | `testCameraRightEnd` | confirmado | compara CAMERA_X con 492. |
| $A65B | `clampCameraAtRightEnd` | confirmado | CAMERA_X = 492. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $924D | `CAMERA_X` | celda | confirmado | X de la camara en el mundo, 16 bits, 0 a 492; 1 unidad = 2 pixeles. La mueve la mitad de fisica de la ISR. |
| $924F | `CAMERA_TARGET_X` | celda | confirmado | X a la que va la camara; CAMERA_X se acerca de a 3 por ciclo. |
| $927E | `CAMERA_X_BYTE` | celda | confirmado | CAMERA_X / 4: columna de bytes del borde izquierdo de la ventana. |
| $927F | `CAMERA_X_PHASE` | celda | confirmado | CAMERA_X mod 4, la fase fina del scroll (pasos de 2 pixeles). Durante el volcado de sprites se pisa con la fase de cada entidad. |
| $92A1 | `CAMERA_LEAD` | celda | confirmado | adelanto de la camara: 0 deja ver mas campo a la derecha de la pelota, 0x80 a la izquierda, 0xC0 recien reiniciada. |

## Cancha

64 metodos (6 inciertos), 3 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $9689 | `beginClearPitchWindow` | confirmado | tramo de la ISR: prepara el borrado de la ventana de la cancha: DE = 0, HL = $40FD (fin de la fila de caracteres 7, columna 29), 3 tercios de pantalla (1 fila en el primero, 8 en los otros dos = 17 filas, 136 lineas). |
| $9698 | `clearPitchCharacterRow` | confirmado | borra una fila de caracteres de la ventana de la cancha: 8 lineas de pixeles, 26 bytes cada una (columnas 3 a 28), con SP = HL y 13 PUSH DE por linea. |
| $9714 | `nextPitchScreenThird` | confirmado | borrado de la ventana: pasa al tercio de pantalla siguiente (H += 7), 8 filas de caracteres por tercio; el contador de tercios esta en A'. |
| $971F | `locateHalfwayLine` | confirmado | tramo de la ISR: calcula la columna de pantalla de la linea de mitad de cancha: columna = 76 - CAMERA_X_BYTE (+1 segun la fase), visible si es menor que 29; E = el pixel de la linea segun CAMERA_X_PHASE (tabla HALFWAY_LINE_PIXELS). |
| $9736 | `beginHalfwayLine` | confirmado | linea de mitad de cancha a la vista (columna menor que 29): L = $60 + columna, D = $48 (linea 88), 5 filas de caracteres, C = 32 para bajar de fila. |
| $973E | `drawHalfwayLineCell` | confirmado | dibuja 8 lineas de la linea de mitad de cancha: el byte E en la columna L, y baja una fila de caracteres (L += C). |
| $9752 | `continueHalfwayLineNextThird` | confirmado | la linea de mitad pasa al tercio de pantalla de abajo: 7 filas mas si H llego a $50; si no, termina en drawHalfwayLineEnd. |
| $975C | `drawHalfwayLineEnd` | confirmado | las ultimas 4 lineas de la linea de mitad de cancha (termina sobre la linea de banda de abajo, y = 188). |
| $9767 | `drawBottomTouchline` | confirmado | dibuja la linea de banda de abajo (13 PUSH $FFFF en $54FD: y = 188, todo el ancho de la ventana) y deja SP en $4F5D (y = 87) para la linea de banda de arriba; C = CAMERA_X_BYTE comparado con 62. |
| $978B | `drawTopTouchlineLeftView` | incierto | tramo de la ISR: linea de banda de arriba cuando la camara NO esta en el extremo derecho (CAMERA_X_BYTE < 62): PUSH de $FFFF desde la derecha, con largo recortado cerca del arco izquierdo. |
| $9798 | `drawTopTouchlineRun` | confirmado | tramo de A bytes de la linea de banda de arriba: A / 2 PUSH de $FFFF y, si A es impar, un PUSH de $FF00 (medio). |
| $97A5 | `testLeftAreaVisible` | confirmado | con CAMERA_X_BYTE menor que 32 el area izquierda esta a la vista; si no, sigue en selectPitchEndDiagonals. |
| $97AC | `selectLeftAreaLines` | confirmado | HL = $911F, la tabla de bytes bajos de pantalla de las lineas del area izquierda; sigue en beginPenaltyAreaLines. |
| $97B2 | `drawTopTouchlineRightView` | incierto | tramo de la ISR: linea de banda de arriba con la camara cerca del extremo derecho (CAMERA_X_BYTE >= 62). |
| $97C6 | `drawTopTouchlineRightLinePart` | confirmado | vista derecha, despues del tramo en blanco de mas alla del fondo: DE = $FFFF y dibuja 8 - A - carry palabras de linea. |
| $97D2 | `drawTopTouchlineRightEnd` | confirmado | tramo de la ISR: los ultimos 6 PUSH de la linea de banda de arriba en la vista derecha; decide si el area derecha entra en la ventana. |
| $97E1 | `selectRightAreaLines` | confirmado | HL = $91A3, la tabla de las lineas del area derecha. |
| $97E4 | `beginPenaltyAreaLines` | incierto | tramo de la ISR: prepara las 4 lineas horizontales del area que esta a la vista; el bucle que sigue ($97F9) pinta cada una con PUSH. |
| $97F9 | `drawPenaltyAreaLine` | confirmado | una linea horizontal del area: SP = direccion de pantalla (byte alto de $FF2C, bajo de la tabla del area), largo de la tabla $FF30; largo / 2 PUSH de $FFFF y medio si es impar. |
| $980E | `nextPenaltyAreaLine` | confirmado | linea siguiente del area (IX++), 4 en total (contador en C'). |
| $9815 | `selectPitchEndDiagonals` | confirmado | tramo de la ISR: recupera SP (ISR_SAVED_SP) y elige las 3 lineas inclinadas del extremo a la vista: la tabla $9857 (izquierdo) si CAMERA_X_BYTE < 62, si no $9860 (derecho). |
| $9823 | `selectLeftEndDiagonals` | confirmado | vista izquierda (CAMERA_X_BYTE menor que 62): IX = $9857, las 3 lineas inclinadas del extremo izquierdo (columna, largo y linea de pantalla, 3 bytes de cada cosa). |
| $9827 | `testLeftDiagonalVisible` | confirmado | columna de la linea inclinada = tabla[0] - CAMERA_X_BYTE (+1 con la fase fina en 0); negativa = fuera de la ventana. Contador de las 3 lineas en A'. |
| $9839 | `clipLeftDiagonalLength` | confirmado | B = largo de la linea (tabla[3]) recortado a columna + 1; L = linea de pantalla donde empieza (tabla[6]). |
| $9844 | `drawLeftDiagonal` | confirmado | HL = direccion de pantalla (tabla de lineas $FB00 / $FC00 + columna) y llama a drawPitchDiagonal. |
| $984D | `nextLeftDiagonal` | confirmado | linea inclinada siguiente; despues de las 3 sigue en beginPitchCurves. |
| $9869 | `selectRightEndDiagonals` | confirmado | vista derecha: IX = $9860, las 3 lineas inclinadas del extremo derecho. |
| $986D | `testRightDiagonalVisible` | incierto | columna = tabla[0] - CAMERA_X_BYTE - 1; de 26 en adelante la linea queda fuera de la ventana por la derecha. |
| $987C | `clipRightDiagonalLength` | confirmado | HL = direccion de pantalla de la linea tabla[6] en la columna + 1; B = largo (tabla[3]) recortado a 26 - columna. |
| $9891 | `drawRightDiagonal` | confirmado | llama a drawPitchDiagonal con HL y B ya preparados. |
| $9894 | `nextRightDiagonal` | confirmado | linea inclinada siguiente del extremo derecho (3 en total). |
| $989B | `beginPitchCurves` | incierto | tramo de la ISR: SP = puntero a la franja de marcas curvas (operando automodificado en $989C, lo calcula la mitad de fisica desde la camara) y B' = 26 columnas. |
| $98A2 | `readPitchCurveRow` | confirmado | lee de la franja de marcas curvas (SP) la entrada de una fila de caracteres: un byte 0 = fila sin marcas. 26 filas, contador en B'. |
| $98AE | `drawPitchCurveRun` | confirmado | tramo de la ISR: un tramo vertical de una marca curva: calcula la direccion de pantalla (tabla de lineas $FB00/$FC00 + columna) y la cantidad de bytes; los escriben $98C2, $98CB y $98D1 con POP DE. |
| $98C2 | `drawCurveOddFirstByte` | confirmado | tramo de largo impar: escribe un byte suelto antes de los pares; con largo 1 vuelve a readPitchCurveRow. |
| $98CB | `drawCurveFirstByteOfPair` | confirmado | POP DE y escribe E; baja una linea de pixel (C cuenta las 8 lineas del caracter). |
| $98D1 | `drawCurveSecondByteOfPair` | confirmado | escribe D y baja una linea; B cuenta los pares. |
| $98DB | `curveRowDownAfterOddByte` | confirmado | fin del caracter despues del byte suelto: L += 32 (fila de caracteres siguiente); con acarreo ya esta en el tercio siguiente. |
| $98E4 | `curveSameThirdAfterOddByte` | confirmado | mismo tercio de pantalla: H -= 8. |
| $98EA | `curveRowDownAfterFirstByte` | confirmado | fin del caracter despues del primer byte del par: L += 32. |
| $98F3 | `curveSameThirdAfterFirstByte` | confirmado | mismo tercio de pantalla: H -= 8. |
| $98F9 | `curveRowDownAfterSecondByte` | confirmado | fin del caracter despues del segundo byte del par: L += 32. |
| $9902 | `curveSameThirdAfterSecondByte` | confirmado | mismo tercio de pantalla: H -= 8. |
| $9A7A | `followPitchStripPointer` | confirmado | tramo de la ISR (mitad de fisica): HL = puntero de la franja de marcas curvas (tabla de $8000, una entrada por cada 8 bytes de camara); despues saltea las columnas que quedaron a la izquierda de la ventana. |
| $9A84 | `readPitchStripRowHeader` | confirmado | mitad de fisica: saltea B filas de la franja de marcas curvas; un byte 0 es una fila vacia. |
| $9A89 | `skipPitchStripRowData` | confirmado | fila con marcas: el byte siguiente es su largo; HL += largo + 1. |
| $9A8F | `storePitchCurvePointer` | confirmado | tramo de la ISR: guarda el puntero de marcas en el operando de $989B (lo usa beginPitchCurves) y elige el sentido de las lineas inclinadas: D,E = RRCA, INC L si CAMERA_X_BYTE >= 70 (mitad derecha); si no RLCA, DEC L ($9A9E). |
| $9A9E | `selectLeftViewDiagonalOpcodes` | confirmado | con CAMERA_X_BYTE menor que 70: D = RLCA ($07), E = DEC L ($2D), C = 0 (en la otra vista RRCA / INC L y C = 4). Son los opcodes que generateDiagonalCode escribe. |
| $9AA3 | `generateDiagonalCode` | confirmado | genera el codigo de drawPitchDiagonal para este cuadro: escribe el opcode de rotacion en $9ACE/$9AD8, el de cambio de columna en $9AE0, el operando de LD DE,nn en $9AF4 (tabla DIAGONAL_MASKS segun la fase fina) y deja listo el bucle que emite 6 grupos INC H / LD (HL),mascara en $9AFB. |
| $9ACE | `emitDiagonalStep` | confirmado | un paso del generador: rota la mascara (RLCA o RRCA, opcode automodificado), si el bit salio del byte emite el cambio de columna (emitDiagonalColumnChange) y emite LD (HL),mascara. |
| $9AD8 | `emitDiagonalLastStep` | confirmado | ultimo paso del generador: rota la mascara y emite el cambio de columna si hace falta. |
| $9ADF | `emitDiagonalColumnChange` | confirmado | emite el opcode guardado en $9AE0 (INC L o DEC L) en el codigo generado. |
| $9AF3 | `drawPitchDiagonal` | confirmado | dibuja una linea inclinada de la cancha (un pixel por linea): carga DE con las dos primeras mascaras (operando generado en $9AF4) y entra en el cuerpo generado. |
| $9AF7 | `drawPitchDiagonalBody` | confirmado | cuerpo generado de la linea inclinada: 8 lineas por pasada (2 con DE y 6 LD (HL),n), corriendo un pixel por linea. Despacha a la version que coincide con los 18 bytes generados en $9AFB. |
| $CC8E | `testBeyondSlantedLine` | incierto | carry segun POSITION_B este mas alla de una paralela a la linea de fondo, a distancia A: la linea de fondo es inclinada (la X depende de la Y), a la izquierda o a la derecha segun el byte alto de la X. |
| $CCA2 | `compareWithPositionBX` | confirmado | CCF de HL - X de POSITION_B. |
| $c0_9AF7 | `drawPitchDiagonalBodyV0` | confirmado | version 0 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L). |
| $c1_9AF7 | `drawPitchDiagonalBodyV1` | confirmado | version 1 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L). |
| $c2_9AF7 | `drawPitchDiagonalBodyV2` | confirmado | version 2 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L). |
| $c3_9AF7 | `drawPitchDiagonalBodyV3` | confirmado | version 3 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L). |
| $c4_9AF7 | `drawPitchDiagonalBodyV4` | confirmado | version 4 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L). |
| $c5_9AF7 | `drawPitchDiagonalBodyV5` | confirmado | version 5 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L). |
| $c6_9AF7 | `drawPitchDiagonalBodyV6` | confirmado | version 6 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L). |
| $c7_9AF7 | `drawPitchDiagonalBodyV7` | confirmado | version 7 del cuerpo generado de la linea inclinada (drawPitchDiagonalBody, $9AF7): cambian los 18 bytes de $9AFB (las 6 mascaras de LD (HL),n y donde cae el INC L / DEC L). |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9260 | `PITCH_TOP_LIMIT` | celda | confirmado | Y minima de las entidades: 0x3F desde el saque hasta el final de la jugada, 0 fuera del juego (los jugadores entran desde arriba). |
| $9AE3 | `DIAGONAL_MASKS` | celda | confirmado | 8 pares de mascaras iniciales de las lineas inclinadas (4 fases por 2 sentidos). |
| $9D9E | `HALFWAY_LINE_PIXELS` | celda | confirmado | 4 bytes, el pixel de una linea vertical para cada fase fina (0x08, 0x20, 0x80, 0x02). |

## Cartel

26 metodos (1 inciertos), 5 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $B809 | `clearBanner` | confirmado | borra el cartel de abajo: 31 espacios en BANNER_TEXT ($FF01) y los dibuja en $47A1 con drawText. |
| $C265 | `findBannerForState` | confirmado | tarea del cartel, sin pausa: busca MATCH_STATE en BANNER_STATES (0xC5, 0xC6, 0xCB, 0xCC, 0xC8, 3, 4). |
| $C274 | `showControlledPlayerNames` | confirmado | sin cartel: BANNER_STATE = 0 y escribe abajo el nombre del jugador que maneja cada humano. |
| $C283 | `showControlledPlayerName` | confirmado | busca la entidad que maneja el humano A (ENTITY_CONTROL con bit 7 y bit 0 = A); si cambio respecto de SHOWN_PLAYER_IDENTITIES dibuja las 12 letras de su nombre (PLAYER_RECORDS) en $47A2 o $47B2. |
| $C2BC | `testRestartBanner` | confirmado | indice menor que 5: cartel de reanudacion; 5 y 6: cartel de gol. |
| $C2C3 | `buildRestartBanner` | confirmado | arma el mensaje: una flecha "<" o ">" en la punta del lado que saca. |
| $C2D9 | `selectArrowRight` | confirmado | flecha a la derecha. |
| $C2DC | `storeBannerArrows` | confirmado | escribe la flecha y el espacio en las dos puntas del texto. |
| $C2FD | `testBannerAlreadyDrawn` | confirmado | BANNER_STATE distinto de 0 = ya se dibujo. |
| $C303 | `drawRestartBanner` | confirmado | dibuja el mensaje en la mitad del cartel del equipo que saca. |
| $C30E | `showOtherSidePlayerName` | confirmado | en la otra mitad sigue el nombre del jugador del otro humano. |
| $C317 | `bannerHalfAddress` | confirmado | HL = $47A2 o $47B2: la mitad izquierda o derecha del cartel segun $9276 y FIRST_TEAM_SIDE. |
| $C326 | `testPausedBanner` | confirmado | en pausa: con MATCH_STATE menor que 5 no hay cartel. |
| $C344 | `drawPausedBanner` | confirmado | "GAME PAUSED" a la izquierda y a la derecha, o "EXTRA TIME" a la derecha si se juega el alargue. |
| $C35B | `selectExtraTimeText` | confirmado | texto "EXTRA TIME". |
| $C362 | `appendOwnGoalText` | incierto | gol en contra: el texto sigue con " AN OWN GOAL". |
| $C367 | `drawGoalBanner` | confirmado | dibuja las 31 letras de BANNER_TEXT en $47A1. |
| $C36F | `drawBannerAndReturn` | confirmado | drawText y vuelta al planificador. |
| $C375 | `drawAuthorCredit` | confirmado | pausa mas Space: "WRITTEN BY GRAHAM BLIGHE BSC". |
| $C3AA | `testGoalBannerDrawn` | confirmado | gol: el cartel se arma una sola vez (bit 7 de BANNER_STATE). |
| $C3B1 | `buildGoalBanner` | confirmado | cartel de gol: copia el nombre del que pateo ultimo (LAST_KICKER_IDENTITY) a BANNER_TEXT y le agrega " SCORES". |
| $C3C8 | `copyScorerNameChar` | confirmado | bucle: copia las 12 letras y recuerda la ultima que no es espacio. |
| $C3CE | `storeScorerNameChar` | confirmado | guarda la letra. |
| $C3D7 | `appendScoresText` | confirmado | agrega " SCORES" despues del nombre; despues decide si fue en contra. |
| $C3F6 | `finishGoalBanner` | confirmado | gol a favor: "!" y espacios hasta el final. |
| $C403 | `creditGoalToPlayer` | confirmado | PLAYER_GOALS[jugador]++: la cuenta de goles por jugador que el menu muestra despues. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9258 | `SHOWN_PLAYER_IDENTITIES` | celda | confirmado | $9258, $9259: identidad del jugador cuyo nombre esta escrito abajo, una por humano; 0xFF = hay que redibujar. |
| $92D4 | `BANNER_STATE` | celda | confirmado | cartel de abajo: 0 = nombres de los jugadores, distinto de 0 = mensaje ya dibujado, 0xFF = cartel de gol. |
| $C211 | `BANNER_STATES` | celda | confirmado | ultimo de los 7 valores de MATCH_STATE con cartel ($C20B-$C211: 0xC5, 0xC6, 0xCB, 0xCC, 0xC8, 3, 4); la busqueda va hacia atras. |
| $C212 | `BANNER_MESSAGES` | celda | confirmado | 5 mensajes de 12 letras: THROW-IN, CORNER, FREE-KICK, PENALTY, GOAL-KICK; sigue "GAME PAUSED" en $C24E. |
| $FF01 | `BANNER_TEXT` | celda | confirmado | 31 letras del cartel de abajo cuando no es un texto fijo (gol, borrado). |

## Choque

52 metodos (11 inciertos), 0 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $BF32 | `beginCollisionScan` | confirmado | tarea 7 con la pelota en juego: recorre los pares de entidades (IY de la 5 a la 0, IX las de numero mayor). |
| $BF3B | `beginCollisionPairs` | confirmado | IX = entidad B; B = las que faltan comparar con IY. |
| $BF43 | `testPairCloseInY` | confirmado | los dos a 1 linea o menos en Y... |
| $BF4E | `testPairCloseInX` | confirmado | ...y a 3 unidades o menos en X (relee TICKS porque la ISR los mueve). |
| $BF6B | `testPairWithinSixUnits` | confirmado | dentro de esa ventana: hay choque. |
| $BF76 | `nextCollisionEntity` | confirmado | siguiente IY; al terminar sigue en refereeStep. |
| $BF82 | `testOneIsDodging` | confirmado | choque: si uno solo de los dos esta esquivando (bit 7 de ENTITY_QUICK_TURN) ese pasa a ser IY. |
| $BF8B | `testFirstIsDodging` | confirmado | el que esquiva es IY. |
| $BF95 | `testSlideTackleInPair` | confirmado | alguno de los dos esta barriendose (ENTITY_ACTION 11). |
| $BF9C | `testSecondIsSliding` | confirmado | es el segundo. |
| $BFA2 | `testTackleOnTopOfRival` | confirmado | barrida: solo cuenta si los dos estan a 1 unidad o menos en X. |
| $BFAA | `testFirstIsTackler` | incierto | IY tiene que ser el que se barre. |
| $BFB1 | `swapPairForTackler` | incierto | los intercambia. |
| $BFB4 | `testTacklerOwnsBall` | incierto | si el que se barre es el que tiene la pelota no pasa nada. |
| $BFC5 | `testVictimAlsoSliding` | incierto | si el otro tambien se barre, nada. |
| $BFCC | `testTackleOnOpponent` | incierto | tienen que ser de distinto equipo. |
| $BFD5 | `testVictimOwnsBall` | incierto | el otro tiene que ser el poseedor. |
| $BFDA | `testBallInForFoul` | incierto | la pelota tiene que estar adentro. |
| $BFE0 | `testOpenPlayForFoul` | incierto | y MATCH_STATE en 0xC0. |
| $BFE7 | `callFoulForTackle` | incierto | FALTA: barrida que llega al cuerpo del poseedor rival. El poseedor cae (accion 14 por 20 ciclos), se anota la posicion de la pelota, BALL_OUT = BALL_OWNER = 0x81 y LAST_TOUCH_IDENTITY = el infractor; decideRestart cobra tiro libre o penal (awardFoul). |
| $C01A | `compareCollidingSpeeds` | confirmado | choque comun: el mas rapido pasa a ser IY. |
| $C022 | `swapSoFasterIsFirst` | confirmado | los intercambia. |
| $C025 | `loadCollisionHeadings` | confirmado | posiciones y direcciones de los dos (WORK_DIRECTION = la de IY, BEST_ANGLE = la de IX), releyendo TICKS. |
| $C041 | `testRunningIntoRival` | confirmado | IY corre justo hacia IX. |
| $C04A | `testSameHeadingCollision` | confirmado | y el otro va para el mismo lado: lo alcanzo de atras, IY toma la velocidad de IX. |
| $C051 | `testHeadOnCollision` | confirmado | el otro viene de frente... |
| $C056 | `stopRivalHeadOn` | incierto | ...el otro queda parado. |
| $C05D | `testDodgingDuringCollision` | confirmado | si IY ya estaba esquivando y uno de los dos lleva la pelota, hay disputa. |
| $C063 | `testDodgerOwnsBall` | confirmado | IY es el poseedor. |
| $C068 | `testOtherOwnsBallInCollision` | confirmado | o lo es IX. |
| $C06D | `testOpenPlayForChallenge` | confirmado | solo con MATCH_STATE 0xC0. |
| $C074 | `testHeadingsAlignedForChallenge` | confirmado | y si los dos corren en la misma direccion o a 45 grados uno del otro. |
| $C07D | `testHeadingOneStepClockwise` | confirmado | 45 grados a un lado. |
| $C084 | `testHeadingOneStepAnticlockwise` | confirmado | 45 grados al otro. |
| $C090 | `looseBallAfterChallenge` | confirmado | la disputa (drainBothChallengers, resolveChallenge) la perdio el poseedor: BALL_OWNER = 0xFF, pelota suelta. |
| $C098 | `testFastEnoughToDodge` | confirmado | IY con velocidad 32 o mas, sin esquivar ya y con accion 0, esquiva. |
| $C09F | `testNotAlreadyDodging` | confirmado | no esta esquivando. |
| $C0A5 | `testIdleToDodge` | confirmado | accion 0. |
| $C0AB | `chooseDodgeSide` | confirmado | lado de la esquiva: el que lo aleja del otro. |
| $C0B8 | `dodgeSideFromAngle` | confirmado | mas o menos 0x10 segun el signo del angulo. |
| $C0C3 | `turnAsideToDodge` | confirmado | ENTITY_DIRECTION = la suya mas o menos 45 grados. |
| $C0D9 | `storeDodgeState` | incierto | ENTITY_QUICK_TURN = 0x80 + direccion original + cuenta: la fisica lo devuelve a su rumbo. |
| $C0E6 | `swapCollisionPair` | confirmado | intercambia IX e IY. |
| $C0EF | `matchSpeedOfRivalAhead` | confirmado | IY toma la velocidad del que tiene adelante. |
| $C0F2 | `storeCollisionSpeed` | confirmado | ENTITY_SPEED de IY = A. |
| $C0F5 | `randomPushDirection` | confirmado | la mitad de las veces (bit 0 de R) el empujon sale 45 grados a un lado, al otro, o derecho. |
| $C0FA | `rerollPushDirection` | confirmado | repite hasta que los bits 4 y 5 de R no sean 11. |
| $C100 | `applyPushDirection` | confirmado | DIRECTION_TO_TARGET corrida. |
| $C109 | `pushRivalOneStep` | confirmado | separa a los dos: IX queda un paso mas alla de IY en la direccion DIRECTION_TO_TARGET (projectFromPositionA). Es el unico sitio fuera de la fisica que escribe una posicion. |
| $C120 | `testSecondOwnsBall` | confirmado | IX es el poseedor de la pelota. |
| $C124 | `testFirstOwnsBall` | confirmado | IY es el poseedor de la pelota. |
| $C126 | `compareEntityWithBallOwner` | confirmado | numero de entidad (puntero - ENTITIES) contra BALL_OWNER. |

## Competencia

34 metodos (14 inciertos), 6 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $6224 | `testMatchArranged` | confirmado | NZ = hay un partido para jugar: un amistoso arreglado (testFriendlyArranged) o una competencia en curso (COMPETITION_TYPE). |
| $6228 | `loadCompetitionType` | confirmado | A = COMPETITION_TYPE; Z = no hay competencia. |
| $623D | `printCurrentWeek` | incierto | imprime $7D5B (la semana que se muestra). |
| $64AE | `currentFixturePointer` | confirmado | HL = el partido a jugar: FRIENDLY_FIXTURE si hay amistoso, si no CURRENT_FIXTURE (la lista de partidos de la competencia). |
| $64B9 | `drawFixtureIfSet` | confirmado | si el byte del partido no es 0 lo escribe en la fila 23. |
| $6579 | `nextFixtureOfSelectedTeams` | incierto | avanza por la lista de partidos salteando los que no son de los equipos pedidos. |
| $6595 | `fixtureOfWeek` | incierto | busca el partido numero A. |
| $65D3 | `drawFixtureLine` | confirmado | escribe "EQUIPO vs EQUIPO" del partido (HL) en la posicion DE. |
| $65D4 | `drawFixtureLineAtPosition` | confirmado | cuerpo de drawFixtureLine: un byte 0 o de 0xE0 en adelante no es un partido. |
| $6615 | `printVersus` | confirmado | imprime " vs ". |
| $66D8 | `formatFixtureScore` | incierto | pone los dos goles en el texto "LL -LL" ($66CF). |
| $66EA | `scoreDigitsOrBlank` | incierto | dos caracteres de un gol; "L " si todavia no se jugo. |
| $6B2E | `testFriendlyArranged` | confirmado | NZ = hay un amistoso arreglado (bit 0 de $5C34). |
| $6C9A | `printCompetitionWord` | confirmado | imprime la palabra A de la tabla $6C4E: TO BE ARRANGED, ASL, CUP, LEAGUE - WEEK, FRIENDLY, SEMI, QUARTER FINAL. |
| $6CBC | `printMatchTitle` | confirmado | titulo del partido: FRIENDLY, o el nombre de la competencia con la semana o la ronda. |
| $6CF9 | `testTeamHumanManaged` | confirmado | compara el nombre de quien maneja el equipo A con "COMPUTER" ($5C6C); carry = lo maneja un humano. |
| $6DDA | `playMatch` | confirmado | PLAY MATCH: si hay partido arreglado lo prepara (prepareMatch), muestra las formaciones y los controles y llama al partido: newMatchVector, resumeMatchVector si quedo uno empezado, o la simulacion $6F69 cuando juegan dos equipos de la computadora y no se pidio verlo. |
| $6E11 | `handleMatchResult` | incierto | vuelta del partido (E = como termino, BC = goles; la pila vuelve a $DC61): con T o un amistoso no se anota nada; E = 1 deja el partido marcado como empezado; si termino, pasa goles y partidos jugados al plantel, anota el resultado en la lista y actualiza la tabla. |
| $6E5C | `prepareMatch` | confirmado | arma el partido: HUMAN_TEAMS (bit 1 = el local lo maneja un humano, bit 0 = el visitante), MATCH_TEAMS, modo de juego, nombres a MATCH_TEAM_NAMES, las 11 opciones de OPTION_VALUES a $7FDF-$7FE9 y los planteles (copySquadsToMatch). |
| $6F24 | `showLineupsScreen` | confirmado | pantalla previa al partido: titulo (printMatchTitle), los 11 nombres de cada equipo desde PLAYER_RECORDS y el partido abajo. |
| $6F56 | `drawLineupColumn` | confirmado | columna de 11 nombres. |
| $6F63 | `printLineupName` | confirmado | renglon: 12 letras con printMenuTextFromHL y salta el byte de habilidad. |
| $6FB1 | `storeResultInFixture` | incierto | anota los dos goles despues del byte del partido y avanza CURRENT_FIXTURE; en copa un empate no avanza (se repite). |
| $7021 | `updateLeagueTable` | incierto | solo en liga: suma el resultado a los registros de los dos equipos en TEAM_LIST. |
| $7058 | `addResultToTeamRecord` | incierto | suma a un registro: D al byte 15, E al 14, B a los goles a favor, C a los goles en contra, y recalcula la diferencia. |
| $707B | `addDrawToTeamRecord` | incierto | empate: addResultToTeamRecord y un punto. |
| $7081 | `fixtureWinnerNibble` | incierto | lee un partido jugado y devuelve el equipo que gano. |
| $708D | `pairWinners` | incierto | arma el partido de la ronda siguiente de la copa con dos ganadores. |
| $70D0 | `chooseTeam` | confirmado | showTeamsAndManagersScreen y waitTeamChoice. |
| $70D6 | `waitTeamChoice` | confirmado | espera el disparo sobre uno de los 8 equipos (filas 5 a 12); A = numero de equipo con bit 7. |
| $70EC | `arrangeFriendly` | confirmado | ARRANGE FRIENDLY: se eligen los dos equipos en la pantalla de equipos (chooseTeam), se guardan en FRIENDLY_FIXTURE como dos nibbles, se confirma y se marca el amistoso. |
| $7143 | `resetAfterMatch` | incierto | despues de un partido terminado: $7D5A = 0, CURRENT_SCREEN = $65B6 (resultados) y banderas en 0. |
| $7151 | `clearMatchInProgress` | confirmado | borra el bit de partido empezado ($5C31). |
| $71B6 | `testSeasonStarted` | incierto | carry = todavia no se jugo nada (semana y partido en menos de 2); si no, segun COMPETITION_TYPE. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $5C0F | `HUMAN_TEAMS` | celda | confirmado | bit 1 = al local lo maneja un humano, bit 0 = al visitante. |
| $5C33 | `FRIENDLY_FIXTURE` | celda | confirmado | los dos equipos del amistoso arreglado, un nibble cada uno. |
| $6A25 | `MATCH_TEAMS` | celda | confirmado | $6A25, $6A26: numeros de los dos equipos del partido. |
| $7523 | `CURRENT_FIXTURE` | celda | confirmado | puntero al proximo partido de la lista de la competencia. |
| $7D5C | `COMPETITION_WEEK` | celda | confirmado | $7D5C, $7D5D: semana y partido dentro de la semana de la competencia. |
| $7D5F | `COMPETITION_TYPE` | celda | incierto | competencia en curso: 0 ninguna; bits 0-1 liga (se lleva tabla), bit 2 copa (alargue y repeticion). INCIERTO: no hubo competencia en r4. |

## Control

26 metodos (6 inciertos), 8 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $5ECD | `pollMenuControls` | incierto | menu: lee el control del jugador 1 y, si no hay nada apretado, el del jugador 2 (por readControlsVector); el resultado mueve la seleccion del menu. |
| $7156 | `swapTenBytes` | incierto | intercambia 10 bytes entre (HL) y (DE). |
| $7174 | `swapControlsScreen` | confirmado | "SPACE TO SWAP CONTROLS": muestra el control de cada humano (CONTROL_NAMES: SINCLAIR, KEMPSTON); Space intercambia las dos tablas de teclas y los dos nombres; cualquier control sigue. |
| $7DA4 | `testVKey` | confirmado | pregunta por la tecla V (semifila 0xFE, bit 4) con testKeyRow. |
| $7FF4 | `readControlsVector` | confirmado | entrada de la tabla de saltos de $7FF4 (JP $A939): es por donde el menu lee el control de un jugador. |
| $99EB | `testPauseKey` | confirmado | tramo de la ISR del partido: lee Caps Shift (semifila 0xFE, bit 0) y carga en A el estado de pausa (PAUSE_STATE). Z = tecla apretada. |
| $99FD | `nextPauseStateOnKeyRelease` | confirmado | tramo de la ISR: con Caps Shift suelta, decide el estado de pausa siguiente (0xC0 -> 0, cualquier otro -> 0x40). |
| $9A05 | `storePauseState` | confirmado | tramo de la ISR: guarda A en PAUSE_STATE. |
| $9A13 | `readBothPlayersControls` | confirmado | tramo de la ISR del partido: guarda la fase del parpadeo ($92D3) y lee el control de los dos jugadores a PLAYER1_CONTROLS y PLAYER2_CONTROLS. |
| $9E6C | `copyHumanControlsToEntity` | confirmado | tramo de la fisica: copia los bits de control del jugador humano (PLAYER1_CONTROLS + numero de jugador, sacado del bit 0 de ENTITY_CONTROL) al joystick de la entidad IX (ENTITY_JOYSTICK). |
| $A160 | `testTeam1SwitchCooldown` | confirmado | lee el enfriamiento del cambio de jugador del equipo 1 (SWITCH_COOLDOWNS). |
| $A166 | `decrementTeam1SwitchCooldown` | confirmado | SWITCH_COOLDOWNS--. |
| $A16A | `testTeam2SwitchCooldown` | confirmado | lee el enfriamiento del cambio de jugador del equipo 2 (SWITCH_COOLDOWNS + 1). |
| $A170 | `decrementTeam2SwitchCooldown` | confirmado | (SWITCH_COOLDOWNS + 1)--. |
| $A19F | `selectHumanControlsCell` | confirmado | tramo de la fisica de la pelota: HL = PLAYER1_CONTROLS y carry = bit 0 del control (con carry sigue un INC HL: PLAYER2_CONTROLS). |
| $A1B2 | `testFireOnSelectedControls` | confirmado | tramo de la fisica de la pelota: compara los controles del humano (HL) con 16. Carry = disparo suelto: se patea ($A20E); si sigue apretado se acumula potencia ($A28C). |
| $A674 | `prerenderEntities6To3AndReadQuitKey` | confirmado | tramo de la ISR del partido (mitad de fisica): pre-renderiza los sprites de las entidades 6 a 3 (prerenderSprites con IY = $9361, A = 4) y sigue en $9A42: lee la tecla T (semifila 0xFB, bit 4) y deja 0x10 en QUIT_REQUESTED si esta apretada; despues parte la X de la camara ($924D) en $927F/$927E. |
| $A939 | `readControls` | confirmado | lee el control de UN jugador y lo devuelve en A como 5 bits: bit0 arriba, bit1 abajo, bit2 izquierda, bit3 derecha, bit4 disparo. |
| $B287 | `transferHumanControl` | confirmado | pasa el control humano de la entidad IY a la entidad IX: copia ENTITY_CONTROL, lo borra en la vieja y pone en 0 los dos joysticks y la orden de la nueva. |
| $B7CD | `testSpaceKey` | confirmado | pregunta por la tecla Space (semifila 0x7F, bit 0) con testKeyRow. |
| $B8D8 | `testSpaceKeyBeforeSideSwap` | confirmado | lee Space directo (semifila 0x7F, bit 0). NZ = suelta. |
| $C32E | `resetBannerAndTestSpaceKey` | incierto | con el partido en pausa: reinicia el cartel ($92D4, $9258, $9259) y lee Space (semifila 0x7F, bit 0). |
| $DE37 | `testBKey` | incierto | pregunta por la tecla B (semifila 0x7F, bit 4) con testKeyRow; solo cuando el partido no esta en pausa. |
| $FD37 | `defineControlsMenu` | incierto | menu de control de un jugador: pregunta "Keyboard or joystick? (K/J)"; con K llama 5 veces a redefineOneKey (Fire, Right, Left, Down, Up). |
| $FE8A | `selectControlTableEntry` | incierto | menu: elige la tabla del jugador que se esta configurando ($FDE6 = "1" -> P1_CONTROL_TABLE y nombres en $7D6C; si no P2_CONTROL_TABLE y $7D76) y le suma el indice de tecla ($9227). |
| $FEA8 | `redefineOneKey` | confirmado | menu de redefinir teclas: muestra un rotulo (Fire, Right, Left, Down, Up), espera una tecla, rechaza B, V y T (fijas del juego), busca en que semifila y bit esta (barre las 8 semifilas con las interrupciones cortadas) y guarda el par (semifila, mascara) en la tabla de control del jugador. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $001F | `PORT_KEMPSTON` | puerto | confirmado | Puerto 0x1F: joystick Kempston (bit0 derecha, bit1 izquierda, bit2 abajo, bit3 arriba, bit4 disparo). |
| $7D6C | `CONTROL_NAMES` | celda | confirmado | $7D6C, $7D76: nombre de 10 letras del control de cada humano ("SINCLAIR  ", "KEMPSTON  "). |
| $7FCA | `P1_CONTROL_TABLE` | celda | confirmado | tabla de control del jugador 1, 10 bytes: 5 pares (semifila, mascara) en el orden disparo, derecha, izquierda, abajo, arriba; primer byte 0 = Kempston. La escribe el menu ($FEA8). |
| $7FD4 | `P2_CONTROL_TABLE` | celda | confirmado | tabla de control del jugador 2, mismo formato que la del 1 (en r4 su primer byte es 0: Kempston). |
| $9297 | `PLAYER1_CONTROLS` | celda | confirmado | bits de control leidos del jugador 1 en este cuadro (bit0 arriba, bit1 abajo, bit2 izquierda, bit3 derecha, bit4 disparo). Lo escribe readBothPlayersControls. |
| $9298 | `PLAYER2_CONTROLS` | celda | confirmado | lo mismo para el jugador 2 (va justo despues del 1: se indexa con el numero de jugador). |
| $92C9 | `SWITCH_COOLDOWNS` | celda | incierto | $92C9, $92CA: enfriamiento del cambio de jugador controlado, uno por humano; la ISR los descuenta. INCIERTO: quien los carga ($D559) es de la fase del cambio de jugador. |
| $A90D | `JOYSTICK_TO_DIRECTION` | celda | incierto | tabla de 16 bytes, bits de joystick (0-15) -> direccion (0x00 arriba, 0x20 derecha, 0x40 abajo, 0x60 izquierda, diagonales 0x10/0x30/0x50/0x70; 0xFF = combinacion sin direccion). INCIERTO: que 0x00 sea "arriba en pantalla" sale del bit de arriba del joystick, no se miro la tabla de movimiento. |

## Control.Seleccion

43 metodos (1 inciertos), 1 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $B0EC | `beginOrderScan` | confirmado | tarea 2: empieza por la entidad 6 (SCRATCH_ENTITY) el recorrido de ordenes pendientes. |
| $B0F1 | `resetSwitchSearch` | confirmado | por entidad: borra el candidato elegido (CHOSEN_ENTITY, BEST_ANGLE, MIN_DISTANCE); una entidad con ENTITY_FROZEN no recibe ordenes. |
| $B102 | `testEntityOrderPending` | confirmado | POSITION_B = pelota; mira el bit 7 de ENTITY_ORDER (orden pendiente: el jugador solto el disparo sin tener la pelota). |
| $B110 | `checkHumanLeftCamera` | confirmado | sin orden pendiente: sigue en la prueba del humano que quedo fuera de camara ($B29E). |
| $B115 | `storeOrderAndNextEntity` | confirmado | guarda ENTITY_ORDER (0 = atendida) y pasa a la entidad anterior; al terminar las 7 sigue en testBallOwnerForControl. |
| $B121 | `testBallOwnerForControl` | confirmado | despues del recorrido: si la pelota tiene poseedor, el mando de su equipo pasa a el. |
| $B129 | `testOwnerCanTakeControl` | confirmado | el poseedor es candidato (testSwitchCandidate) si no tiene ya el mando. |
| $B135 | `beginControlHolderScan` | confirmado | KICK_POWER = 0 y recorre las 7 entidades buscando la del equipo del poseedor que tiene el mando. |
| $B140 | `testSameTeamAsOwner` | confirmado | la entidad IY es del equipo del poseedor (IX). |
| $B149 | `testHoldsControl` | confirmado | tiene alguno de los bits 7 y 6 de ENTITY_CONTROL: se lo pasa al poseedor (transferHumanControl). |
| $B158 | `testOrderEntityOwnsBall` | confirmado | orden pendiente: si el jugador ya tiene la pelota la orden se descarta (patear es de la fisica). |
| $B162 | `testOrderHasDirection` | confirmado | los 4 bits bajos de la orden son la direccion del joystick al soltar el disparo. |
| $B169 | `ageDirectionlessOrder` | confirmado | orden sin direccion: suma 0x10 por pasada; a las 8 pasadas se desborda y la orden desaparece. |
| $B170 | `orderDirectionFromJoystick` | confirmado | direccion de la orden por JOYSTICK_TO_DIRECTION a WORK_DIRECTION; una combinacion invalida la descarta. |
| $B17F | `measureOrderDistanceToBall` | confirmado | distancia del jugador a la pelota. |
| $B18E | `testBallWithinChallengeRange` | confirmado | a menos de 40 de la pelota la orden es una jugada sobre la pelota; mas lejos es un cambio de jugador. |
| $B195 | `testIdleForChallenge` | confirmado | solo si ENTITY_ACTION = 0. |
| $B19B | `chooseChallengeByBallHeight` | confirmado | elige la jugada por la altura de la pelota (classifyBallHeight): baja = barrida, media = accion 12, alta = salto. |
| $B1A1 | `testBallLooseForJump` | confirmado | el salto solo con la pelota suelta. |
| $B1AC | `startJump` | confirmado | pelota alta: ENTITY_ACTION = 8 (salto a cabecear) por 16 ciclos, ENTITY_JUMP_PHASE = 13. |
| $B1B7 | `testSpeedForSlideTackle` | confirmado | pelota baja: barrida (accion 11) solo con velocidad 32 o mas. |
| $B1C4 | `testNotLastToucher` | confirmado | el ultimo que toco la pelota no puede barrerse sobre ella. |
| $B1CE | `startTimedChallenge` | incierto | ENTITY_ACTION = E (11 barrida, 12 pelota a media altura) por 11 ciclos. |
| $B1D7 | `testOrderEntityHasControl` | confirmado | lejos de la pelota: el cambio de jugador solo vale para la entidad que tiene el mando. |
| $B1DE | `testManualSwitchEnabled` | confirmado | con OPTION_AUTO_RESELECT distinto de 0 no hay cambio manual. |
| $B1E6 | `scanSwitchCandidates` | confirmado | recorre las otras entidades buscando a quien pasarle el mando en la direccion pedida. |
| $B1ED | `testSwitchCandidateEntity` | confirmado | la entidad B-1 es candidata (testSwitchCandidate). |
| $B1FC | `testCandidateOnCamera` | confirmado | y esta dentro de la camara. |
| $B20D | `measureCandidateAngle` | confirmado | angulo entre la direccion pedida (WORK_DIRECTION) y la direccion hacia el candidato: menos de 45 grados, o exactamente 45. |
| $B22C | `compareCandidateAngle` | confirmado | se queda con la clase de angulo mas chica (BEST_ANGLE). |
| $B235 | `storeBestAngle` | confirmado | angulo mejor: lo guarda y reinicia la distancia minima. |
| $B23D | `testCandidateNearer` | confirmado | a igual angulo gana el mas cercano (approximateDistance). |
| $B242 | `storeSwitchCandidate` | confirmado | CHOSEN_ENTITY = candidato. |
| $B24A | `testSwitchCandidate` | confirmado | la entidad IX puede recibir el mando o un rol: ENTITY_STATE menor que 5 (o marcando), sin mando, no es el que acaba de patear (KICKER_LOCKOUT), tiene numero (no es el arquero) y es del equipo de IY. Carry = no sirve. |
| $B27D | `testSwitchCandidateChosen` | confirmado | si el recorrido eligio a alguien le pasa el mando. |
| $B284 | `loadSwitchCandidate` | confirmado | IX = el elegido; sigue en transferHumanControl. |
| $B2A4 | `testControlledEntityOffCamera` | confirmado | la entidad con mando humano salio de la camara: hay que darle otra. |
| $B2A9 | `beginOnCameraSwitchScan` | confirmado | recorre las 7 entidades buscando un candidato en camara. |
| $B2AF | `testNotSameEntity` | confirmado | saltea a la propia entidad. |
| $B2B6 | `testOnCameraSwitchCandidate` | confirmado | candidata por testSwitchCandidate. |
| $B2BB | `testOnCameraCandidateVisible` | confirmado | dentro de la camara. |
| $B2CC | `testOnCameraCandidateNearer` | confirmado | la mas cercana a la pelota. |
| $B2D4 | `storeOnCameraCandidate` | confirmado | CHOSEN_ENTITY = candidata. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $926A | `BEST_ANGLE` | celda | confirmado | mejor clase de angulo de la busqueda de cambio de jugador; en los choques, la direccion del segundo. |

## Equipos

50 metodos (17 inciertos), 7 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $6259 | `locateTeamRecord` | confirmado | HL = TEAM_LIST + 16 * A. |
| $6262 | `locateSquad` | confirmado | HL = SQUADS + 0xD0 * SELECTED_TEAM. |
| $6265 | `addSquadOffset` | confirmado | HL += 0xD0 * SELECTED_TEAM: lleva un puntero del bloque del equipo 0 al equipo elegido. |
| $640A | `showPlayersScreen` | confirmado | pantalla SHOW PLAYERS: borra, lista los 16 nombres del plantel de SELECTED_TEAM, el nombre del equipo y "Played by:" con quien lo maneja. |
| $6431 | `locatePlayedByName` | confirmado | HL = PLAYED_BY_NAMES + 8 * A: el nombre (12 letras empaquetadas) de quien maneja el equipo A; "COMPUTER" = la computadora. |
| $6434 | `addEightTimesA` | confirmado | HL += 8 * A y lee el byte. |
| $643A | `printPlayedByLabel` | confirmado | imprime "Played by:" ($5BF2). |
| $6440 | `printTeamNameAndStep` | confirmado | renglon de la lista de equipos: imprime el nombre y avanza HL al equipo siguiente. |
| $6448 | `drawTeamNamesColumn` | confirmado | columna con los 8 nombres de TEAM_LIST. |
| $6474 | `showTeamsAndManagersScreen` | confirmado | borra y dibuja la columna de equipos y, al lado, la de quien maneja cada uno (PLAYED_BY_NAMES). |
| $650F | `teamRecordByte` | confirmado | HL += 16 * A y lee el byte. |
| $6743 | `drawSkillBar` | confirmado | dibuja una habilidad de 2 bits (mascara C sobre el byte de SQUAD_SKILLS) como 3 simbolos, llenos hasta el nivel. |
| $6759 | `drawSkillBarAndStep` | confirmado | renglon de la columna de barras. |
| $6761 | `drawSquadNumberColumn` | confirmado | columna de 16 numeros de un arreglo del plantel. |
| $6767 | `drawSquadSkillColumn` | confirmado | columna de 16 barras de SQUAD_SKILLS con la mascara C (0x40 SPD, 0x10 DEF, 0x04 ATT). |
| $6775 | `drawSquadColumn` | confirmado | comun: lleva HL al equipo elegido y llama a drawListColumn. |
| $6782 | `printSquadNumber` | confirmado | renglon: espacio y el byte en dos caracteres. |
| $678A | `stepSquadRow` | confirmado | POP DE; INC HL. |
| $678D | `printSquadNumberOrBlank` | confirmado | renglon: espacio y el byte, en blanco si es 0 (el numero en la formacion). |
| $67B3 | `showEditTeamScreenAsCurrent` | confirmado | setCurrentScreen y showEditTeamScreen. |
| $67B6 | `showEditTeamScreen` | confirmado | pantalla del plantel: showPlayersScreen mas las columnas SPD DEF ATT (barras), FIT, MAT y GLS de los 16 jugadores. |
| $6827 | `squadBackupArguments` | confirmado | HL = el plantel elegido, BC = 0xD0. |
| $682C | `teamBackupArguments` | confirmado | HL = TEAM_LIST, DE = TEAM_LIST_BACKUP, BC = 0xD0. |
| $6832 | `loadSquadBlockLength` | confirmado | BC = 0xD0. |
| $6836 | `testCursorOnPlayerRows` | incierto | sale del bucle de edicion si el cursor esta en las filas de arriba. |
| $683D | `editTeam` | confirmado | EDIT TEAM: solo si la temporada no empezo (testSeasonStarted). |
| $6859 | `editTeamLoop` | incierto | bucle de edicion: limites del cursor y espera del disparo; segun la celda edita un nombre (inputName), sube una habilidad o cambia el numero en la formacion. Antes copia TEAM_LIST y el plantel a TEAM_LIST_BACKUP para poder deshacer. |
| $693C | `inputName` | confirmado | lee un nombre de hasta B letras en TEXT_BUFFER, con DELETE y ENTER. |
| $6975 | `lineupNumberOfRow` | incierto | lee el numero de formacion (SQUAD_LINEUP) del jugador de la fila. |
| $697F | `lineupNumberAtOffset` | incierto | tramo final de lineupNumberOfRow. |
| $6982 | `printLineupNumberAtRow` | incierto | imprime el numero de formacion en la columna 13 de la fila. |
| $6D09 | `findPlayerAtLineupPosition` | confirmado | E = indice (0 a 15) del jugador del plantel cuyo numero de formacion (SQUAD_LINEUP) es 12 - B. |
| $6D1C | `copyLineupToMatch` | confirmado | para los 11 puestos: copia el nombre (12 letras desempaquetadas) y el byte de habilidad al registro de 13 bytes de PLAYER_RECORDS; con EQUAL SKILL la habilidad es 0. |
| $6D4C | `addMatchGoalsToPlayers` | incierto | recorre los 11 puestos sumando PLAYER_GOALS a los goles del plantel. |
| $6D55 | `copyEnergyBackToFitness` | incierto | recorre los 11 puestos guardando la energia del partido en la columna FIT. |
| $6D5F | `forEachLineupFitness` | confirmado | comun: DE = puntero de la columna FIT. |
| $6D62 | `forEachLineupPlayer` | confirmado | para los 11 puestos llama a la rutina IX (CALL $03F4 = JP (IX)) con DE = el byte del jugador en la columna elegida. |
| $6D7C | `copyByteToSquad` | incierto | (DE) = (HL). |
| $6D7F | `addByteToSquad` | incierto | (DE) += (HL); (HL) = 0. |
| $6D85 | `loadFitnessOrFull` | confirmado | (HL) = la columna FIT del jugador, o 99 con EQUAL SKILL: la energia inicial del partido. |
| $6D96 | `selectTeamPointers` | confirmado | SELECTED_TEAM = A y prepara los punteros del plantel: nombres ($6A19) y las 5 columnas de 16 bytes ($6A1B-$6A23: habilidades, FIT, MAT, GLS, formacion). |
| $6DCF | `copySquadToMatch` | confirmado | un equipo: selectTeamPointers, copyLineupToMatch y la energia inicial. |
| $6FE5 | `countMatchPlayed` | incierto | suma 1 a la columna MAT de los 11 de cada equipo. |
| $6FF4 | `incrementByteAtDE` | incierto | (DE)++. |
| $6FF8 | `storeEnergiesAsFitness` | incierto | guarda la energia final de los dos equipos en la columna FIT. |
| $7006 | `addGoalsToSquads` | incierto | suma PLAYER_GOALS a la columna GLS de los dos equipos. |
| $700C | `forBothMatchTeams` | incierto | llama a la rutina DE para los dos equipos de MATCH_TEAMS. |
| $709C | `recoverSquadsFitness` | incierto | entre partidos: FIT = FIT / 2 + 50 para los 16 jugadores de los 8 equipos. |
| $70B3 | `findOrReplaceLineupNumber` | incierto | busca el numero A en SQUAD_LINEUP; si no esta lo pone en el primer lugar libre. |
| $70C2 | `ensureLineupSubstitutes` | incierto | asegura los numeros 12 y 14 en la formacion. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $5C2F | `SELECTED_TEAM` | celda | confirmado | equipo elegido, 0 a 7. |
| $7682 | `PLAYED_BY_NAMES` | celda | confirmado | 8 nombres empaquetados de 8 bytes: quien maneja cada equipo ("COMPUTER" = la computadora). |
| $76CA | `SQUADS` | celda | confirmado | planteles, 0xD0 bytes por equipo: 16 nombres empaquetados de 8 bytes y 5 columnas de 16 bytes (habilidades, FIT, MAT, GLS y numero en la formacion). |
| $774A | `SQUAD_SKILLS` | celda | confirmado | columna de habilidades del equipo 0 (bits 6-7 SPD, 4-5 DEF, 2-3 ATT); $774B la misma desde el segundo byte. |
| $775A | `SQUAD_FITNESS` | celda | confirmado | columna FIT del equipo 0 (99 = entero); le siguen MAT ($776A) y GLS ($777A). |
| $778A | `SQUAD_LINEUP` | celda | confirmado | columna del numero en la formacion del equipo 0: 1 a 11 juegan, 0 = afuera. |
| $D962 | `TEAM_LIST_BACKUP` | celda | confirmado | copia de TEAM_LIST y del plantel en edicion (2 bloques de 0xD0) para deshacer EDIT TEAM; en el partido esa zona es de los sprites. |

## Geometria

24 metodos (0 inciertos), 9 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $B2E0 | `copyEntityIYPosition` | confirmado | POSITION_A = posicion de la entidad IY (X de 16 bits, Y). Relee TICKS y repite si la ISR corrio en el medio (lectura sin bloqueo). |
| $B2FE | `copyEntityIXPosition` | confirmado | POSITION_B = posicion de la entidad IX, con la misma relectura de TICKS. |
| $B31C | `positionDeltaAndQuadrant` | confirmado | de POSITION_A a POSITION_B: DELTA_Y y DELTA_X en valor absoluto y el cuadrante en DIRECTION_TO_TARGET (0 arriba-derecha, 1 abajo-derecha, 2 abajo-izquierda, 3 arriba-izquierda). |
| $B35B | `directionToTarget` | confirmado | DIRECTION_TO_TARGET = una de las 8 direcciones (0x00 a 0x70) de POSITION_A a POSITION_B: refina el cuadrante comparando 3 * dx con dy y 3 * dy con dx (o 4 veces, segun el bit 4 de $9275), tabla $B3B8. |
| $B69F | `testEntityOutsideCamera` | confirmado | carry = la entidad IY esta fuera de la ventana de la camara (X menor que CAMERA_X o a 112 o mas). |
| $B6C0 | `approximateDistance` | confirmado | DISTANCE = max(2 * DELTA_X, 3 * DELTA_Y); ademas guarda el minimo en MIN_DISTANCE y deja carry si esta distancia NO mejora el minimo. |
| $BD9E | `classifyBallHeight` | confirmado | clase de altura de la pelota: 0xFF baja (al pie), 1 media, 0 alta. Subiendo (BALL_BOUNCE_PHASE menor que 20): media desde 7, alta desde 15; bajando: media desde 16, alta desde 26. |
| $BDC6 | `compareDeltaXWith` | confirmado | escalon de fineDirectionToTarget: compara DELTA_X con HL. |
| $BDCA | `stepSlopeClass` | confirmado | A = clase siguiente; si DELTA_X (o 3 x DELTA_X) es menor que DE corta la escalera y busca en la tabla. |
| $BDD0 | `leaveSlopeLadder` | confirmado | salida de la escalera hacia lookupFineDirection. |
| $BDD3 | `fineDirectionToTarget` | confirmado | direccion de POSITION_A a POSITION_B en 16 rumbos (multiplos de 8): compara dy con 3 dx y dx con dy, 2,5 dy y 8 dy, y busca en FINE_DIRECTION_TABLE por clase y cuadrante. |
| $BDEA | `testDeltaXBelowDeltaY` | confirmado | segundo escalon: dx contra dy. |
| $BDF0 | `testDeltaXBelowSteepSlope` | confirmado | tercer escalon: dx contra 2,5 dy. |
| $BDF9 | `testDeltaXBelowFlatSlope` | confirmado | cuarto escalon: dx contra 8 dy. |
| $BE02 | `slopeClassHorizontal` | confirmado | clase 4: horizontal. |
| $BE03 | `lookupFineDirection` | confirmado | FINE_DIRECTION_TABLE[clase x 4 + cuadrante]. |
| $BE29 | `projectFromPositionA` | confirmado | POSITION_B = POSITION_A corrida E pasos en la direccion DIRECTION_TO_TARGET. |
| $BE3B | `projectPositionBAlongHeading` | confirmado | adelanta POSITION_B E pasos (0 a 15) en la direccion en que se mueve la entidad IX: donde va a estar. Tabla LEAD_TABLE (4 filas de Y y 4 de X, por direccion). |
| $BE3F | `projectPositionB` | confirmado | lo mismo con la direccion en A. |
| $D403 | `loadOwnGoalPosition` | confirmado | POSITION_B = centro del arco propio: X 39 para el equipo sin el bit 7 (ataca a la derecha), 573 para el otro; Y 111. |
| $D40B | `loadAttackedGoalPosition` | confirmado | POSITION_B = centro del arco rival. |
| $D411 | `loadRightGoalPosition` | confirmado | X = 573. |
| $D414 | `storeGoalPosition` | confirmado | guarda X y Y = 111. |
| $D41D | `loadLeftGoalPosition` | confirmado | X = 39. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9261 | `DISTANCE` | celda | confirmado | distancia aproximada de A a B: max(2 * dx, 3 * dy). |
| $9263 | `POSITION_A` | celda | confirmado | $9263-$9265: posicion de trabajo A (X de 16 bits, Y): la de la entidad IY. |
| $9266 | `POSITION_B` | celda | confirmado | $9266-$9268: posicion de trabajo B: la de la entidad IX o un destino. |
| $926B | `MIN_DISTANCE` | celda | confirmado | la menor DISTANCE vista en la busqueda en curso. |
| $926D | `DELTA_X` | celda | confirmado | /X de B - X de A/, 16 bits. |
| $926F | `DELTA_Y` | celda | confirmado | /Y de B - Y de A/. |
| $9271 | `DIRECTION_TO_TARGET` | celda | confirmado | cuadrante y despues direccion (0x00 a 0x70) de A hacia B. |
| $BE15 | `FINE_DIRECTION_TABLE` | celda | confirmado | 5 clases de pendiente x 4 cuadrantes: direccion en 16 rumbos. |
| $BE8D | `LEAD_TABLE` | celda | confirmado | 4 filas de 16 de adelanto en Y y, 64 bytes despues, 4 de adelanto en X, por direccion y cantidad. |

## IA

7 metodos (2 inciertos), 5 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $B549 | `oppositeDirectionToJoystickBits` | incierto | IA: bits de joystick de la direccion opuesta a la que mira la entidad IY (direccion xor 0x40). |
| $B59F | `setEntityJoystick` | confirmado | IA: escribe A en el joystick de la entidad IY. |
| $B604 | `setEntityJoystickFromDirection` | confirmado | IA: convierte la direccion A en bits de joystick y los escribe en el joystick de la entidad IY; deja en A el numero de jugador (identidad sin el bit de equipo). |
| $C614 | `assignSupportRoles` | incierto | despues del arbitro: reparte roles alrededor de la pelota (estados 2, 3 y 4 para los mas cercanos de cada equipo, $929B = el elegido). |
| $C673 | `beginTurnEntity` | confirmado | jugador en turno: POSITION_B = la pelota y sigue con la entidad ROUND_ROBIN_ENTITY. |
| $C67A | `loadTurnEntity` | confirmado | IY = entidad en turno; si la maneja un humano (ENTITY_CONTROL 0x80 justo) va por su rama. |
| $D11B | `directionToJoystickBits` | confirmado | convierte una direccion (A = 0x00..0x70, de a 0x10) en bits de joystick con la tabla DIRECTION_TO_JOYSTICK. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $92A7 | `ROUND_ROBIN_ENTITY` | celda | confirmado | entidad en turno de la tarea $B3C4, de 6 a 0. Pista para la fase 4h. |
| $92CE | `COMPUTER_KICK_DIRECTION` | celda | incierto | direccion con que sale la pelota cuando patea un jugador que no maneja un humano; la decide la computadora antes de soltar. INCIERTO: quien la calcula (fase 4h). |
| $92CF | `COMPUTER_KICK_POWER` | celda | incierto | potencia que eligio la computadora para la patada; va a KICK_POWER al soltar. INCIERTO: quien la calcula (fase 4h). |
| $92D2 | `ROUND_ROBIN_LAPS` | celda | confirmado | vueltas completas del turno de entidades; reloj de los periodos por rol de $FB1E. Pista para la fase 4h. |
| $B639 | `DIRECTION_TO_JOYSTICK` | celda | confirmado | tabla de 8 bytes, direccion / 0x10 -> bits de joystick (inversa de JOYSTICK_TO_DIRECTION); la usa la computadora. |

## IA.Apoyo

25 metodos (3 inciertos), 1 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $C843 | `runSupportRole` | confirmado | rol de apoyo: A = corrimiento en X respecto del que lleva el juego (POSSESSION_LEADER): +35 el estado 2 (adelantado), 0 el 3 (al costado), -35 el 4 (atras). El signo se invierte para el equipo que ataca hacia la izquierda. |
| $C850 | `supporterReleasesFire` | confirmado | si tenia el disparo apretado lo suelta y termina. |
| $C857 | `chooseSupportBehaviourByMatchState` | confirmado | reparte por MATCH_STATE. |
| $C865 | `supporterKeepsDistanceFromBall` | confirmado | corner y tiro libre: keepDistanceFromRestartBall. |
| $C87F | `supporterLeavesBoxForPenalty` | incierto | penal: fuera del area y de la medialuna (testInsideAreaOrArc). |
| $C885 | `testSupporterNearGoalLine` | confirmado | el jugador paso la linea inclinada a 19 unidades del fondo (testBeyondSlantedLine). |
| $C893 | `chooseGoalLineEscape` | incierto | cerca del fondo: elige volver por arriba o por abajo segun su Y y hacia donde mira. |
| $C89E | `testSupporterFacingDown` | confirmado | mira hacia abajo. |
| $C8A7 | `escapeTowardBottom` | confirmado | destino Y = 159. |
| $C8B5 | `escapeTowardTop` | confirmado | destino Y = 72. |
| $C8C1 | `storeEscapeTarget` | confirmado | guarda el destino y conduce. |
| $C8CB | `targetBesidePossessionLeader` | confirmado | POSITION_B = posicion del lider (POSSESSION_LEADER) mas el corrimiento. |
| $C8DF | `testSupportOffsetMirrored` | confirmado | equipo con el bit 7... |
| $C8E5 | `mirrorSupportOffset` | confirmado | ...corrimiento con el signo cambiado. |
| $C8EB | `addSupportOffset` | confirmado | X = X del lider + corrimiento. |
| $C8F3 | `clampSupportXToZero` | incierto | no menos que 0. |
| $C8F6 | `chooseSupportY` | confirmado | el estado 3 usa SQUARE_SUPPORT_Y. |
| $C904 | `keepOwnY` | confirmado | los demas, su propia Y. |
| $C907 | `storeSupportY` | confirmado | guarda la Y del destino. |
| $C90A | `releaseHumanAndSteer` | confirmado | ENTITY_FROZEN = 0 (el humano recupera el mando) y conduce. |
| $C9C8 | `alignWithPossessionLeader` | confirmado | estado 3: mira la diferencia de Y con el lider. |
| $C9DE | `chooseSquareSide` | confirmado | a menos de 33 lineas elige el lado: 50 lineas hacia donde ya esta, sin salir de 65 a 166. |
| $C9E5 | `squareBelowLeader` | confirmado | Y del lider + 50. |
| $C9EB | `squareAboveLeader` | confirmado | Y del lider - 50. |
| $C9F1 | `storeSquareSupportY` | confirmado | guarda la Y en SQUARE_SUPPORT_Y y sigue en runSupportRole con corrimiento 0. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $C901 | `SQUARE_SUPPORT_Y` | celda | confirmado | operando de LD A,n: Y del destino del rol de apoyo 3 (codigo automodificado). |

## IA.Arquero

63 metodos (7 inciertos), 6 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $BBBC | `keeperTryToSave` | incierto | busca al arquero en pantalla (numero 0) y prueba si la pelota le llega a las manos o al cuerpo. Corre en cada turno con MATCH_STATE 0xC0 y sin BALL_TOUCH_COOLDOWN. |
| $BCAE | `testBallWithinKeeperReach` | confirmado | la pelota esta dentro de la caja de alcance ($9276 ancho, $9277 alto) alrededor de las manos; el punto de las manos sale de KEEPER_HAND_OFFSETS por accion y direccion. Carry = no llega. |
| $D24B | `testKeeperActionRunning` | confirmado | estado 10: mientras dura la accion o esta en el aire sigue la rutina del arquero (estado 0). |
| $D251 | `testKeeperOnGround` | confirmado | en el suelo. |
| $D25B | `testKeeperHoldStarted` | confirmado | temporizador general ya iniciado. |
| $D261 | `startKeeperHold` | confirmado | empieza a contar: ENTITY_ACTION = 0, la camara se adelanta hacia su ataque (CAMERA_LEAD) y startTimer. |
| $D26D | `keeperFacesUpfield` | confirmado | gira hacia el campo rival. |
| $D277 | `testKeeperFacingUpfield` | confirmado | ya mira. |
| $D280 | `testKeeperHoldElapsed` | confirmado | espera 100 ticks con la pelota. |
| $D288 | `startKeeperPunt` | confirmado | saque: ENTITY_ACTION = 9 por 24 ciclos (la fisica suelta la pelota a toda velocidad, releaseBallAtFullSpeed). |
| $D290 | `testKeeperPuntDone` | confirmado | al terminar la accion, resumePlay. |
| $D297 | `keeperRunsUpfield` | confirmado | mientras tanto corre hacia el arco rival. |
| $D6EB | `testKeeperLanded` | confirmado | estado 0: solo actua el arquero (numero 0); un jugador de campo en estado 0 no recibe ordenes y sigue como venia. Aca: el arquero ya bajo del salto. |
| $D6F1 | `testKeeperJumpFinished` | confirmado | ENTITY_JUMP_PHASE en 20 o mas. |
| $D6F8 | `testKeeperJumpAction` | confirmado | si la accion era el salto (3)... |
| $D6FF | `keeperBackToReady` | incierto | ...vuelve a en guardia (2). |
| $D706 | `testKeeperCrouching` | confirmado | agachado sobre la pelota (accion 10): espera. |
| $D711 | `testKeeperDiveTimer` | confirmado | acciones 6 o mas: espera el temporizador. |
| $D717 | `testKeeperPuntAction` | confirmado | despues del saque (9) vuelve a 0; de las demas, a en guardia (2). |
| $D724 | `storeKeeperAction` | confirmado | guarda ENTITY_ACTION y termina. |
| $D72E | `testDiveInFlight` | confirmado | volando (4 o 5): cuando al temporizador le quedan menos de 13... |
| $D735 | `advanceDivePhase` | confirmado | ...pasa a 6 o 7 (estirado) y se desplaza otro tramo. |
| $D744 | `testPlayForKeeper` | confirmado | fuera de juego (MATCH_STATE sin bit 7) queda en accion 0. |
| $D74B | `testKeeperRestartState` | confirmado | tambien en saque de arco y arquero con la pelota (nibble 8 a 10). |
| $D755 | `keeperStandsIdle` | confirmado | ENTITY_ACTION = 0. |
| $D75C | `testBallHeadingForGoal` | confirmado | la pelota se mueve hacia el fondo que se esta viendo: en el izquierdo, direccion 0 o de 0x50 en adelante; en el derecho, menor que 0x40. |
| $D778 | `storeKeeperStance` | confirmado | KEEPER_STANCE = 2 (viene: en guardia) o 0 (se aleja). |
| $D77F | `testOpenPlayForKeeper` | confirmado | solo en juego abierto reacciona a la pelota. |
| $D786 | `testKeeperOfComputerSide` | confirmado | el arquero de la computadora se tira solo. |
| $D78C | `testAutoGoalie` | incierto | el del humano tambien si OPTION_AUTO_GOALIE no es 0. |
| $D792 | `testHumanFiresForKeeper` | incierto | sin arquero automatico: se tira cuando un humano de su equipo aprieta el disparo (testHumanFiresRestart). |
| $D7A6 | `aimKeeperAtBall` | incierto | POSITION_B = pelota. |
| $D7B7 | `testBallNearKeeper` | confirmado | automatico: reacciona con la pelota a menos de 24. |
| $D7CD | `testBallWithinDiveRange` | confirmado | distancia menor que 24. |
| $D7D4 | `keeperReactToBall` | confirmado | reaccion del arquero: suelta el joystick y mira de donde viene la pelota. |
| $D7DB | `testBallStraightAtKeeper` | confirmado | direccion fina a la pelota contra la direccion de la pelota. |
| $D7E7 | `keeperFacesBall` | confirmado | de frente: gira hacia la pelota y se para. |
| $D80F | `keeperJumpsUp` | incierto | pelota alta: ENTITY_ACTION = 3, ENTITY_JUMP_PHASE = 14. |
| $D81A | `testGroundBallLevel` | confirmado | pelota baja que viaja horizontal... |
| $D825 | `testBallAlignedInY` | confirmado | ...tiene que estar a menos de 2 lineas de su Y; si no, se reubica. |
| $D836 | `testKeeperFreeToCrouch` | confirmado | sin accion en curso. |
| $D83C | `keeperCrouchesToCollect` | confirmado | ENTITY_ACTION = 10 por 13 ciclos. |
| $D847 | `chooseDiveSide` | confirmado | pelota cruzada: lado de la volada por el signo del angulo entre la pelota y el. |
| $D854 | `diveSideFromAngle` | confirmado | accion 4 o 5. |
| $D862 | `startKeeperDive` | confirmado | volada: velocidad 0, mira contra la pelota, 20 ciclos, ENTITY_JUMP_PHASE = 17. |
| $D882 | `testLowDiveByBounce` | confirmado | pelota baja... |
| $D889 | `testLowDiveByHeight` | confirmado | ...menos de 3 de altura subiendo, o bajando... |
| $D890 | `shortenDiveForLowBall` | confirmado | ...volada corta: 15 ciclos. |
| $D894 | `shiftKeeperForDive` | confirmado | desplaza al arquero: KEEPER_DIVE_SHIFT[(accion - 4) x 2 + direccion / 2] sumado a X e Y. |
| $D8BA | `positionKeeperOnLine` | incierto | ubicacion del arquero sin peligro inmediato: se mueve frente al arco siguiendo la Y de la pelota. |
| $D8D4 | `testBallCrossingHorizontally` | confirmado | pelota suelta que viaja horizontal: no achica la diferencia. |
| $D8DD | `scaleKeeperOffsetByDistance` | confirmado | 12 x dx / 256 = cuantas veces dividir por 2. |
| $D8ED | `shiftKeeperOffset` | confirmado | divide. |
| $D8F6 | `storeKeeperOffset` | confirmado | guarda. |
| $D8F9 | `capKeeperOffset` | confirmado | tope 15. |
| $D902 | `signKeeperOffset` | confirmado | signo segun la pelota este arriba o abajo del centro del arco. |
| $D90F | `storeKeeperTargetY` | confirmado | Y del destino. |
| $D91C | `keeperAdvanceForLeftGoal` | confirmado | X para el arco izquierdo. |
| $D923 | `storeKeeperTargetX` | confirmado | X del destino; direccion hacia el. |
| $D93F | `testKeeperAtTargetX` | confirmado | a menos de 2 en X... |
| $D946 | `testKeeperAtTargetY` | confirmado | ...y en Y. |
| $D94D | `keeperSettlesInStance` | confirmado | en su lugar: ENTITY_ACTION = KEEPER_STANCE y frena. |
| $D956 | `keeperWalksToTarget` | confirmado | todavia no: ENTITY_ACTION = 0 y camina. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $92A5 | `KEEPER_STANCE` | celda | confirmado | 2 = la pelota viaja hacia el fondo que se ve (el arquero queda en guardia, accion 2), 0 = se aleja. En r4 paso a 2 16 veces. |
| $BD14 | `KEEPER_FACING_ROWS` | celda | confirmado | 8 bytes por direccion del arquero: fila de KEEPER_HAND_OFFSETS. |
| $BD1C | `KEEPER_REACH_HEIGHTS` | celda | confirmado | por accion del arquero (2 a 10), 2 bytes: altura desde la que la pelota le pasa por arriba y altura desde la que la alcanza con las manos. En guardia 15 y 10; saltando 21 y 15; volando 17 y 13; estirado 5 y 0; agachado 12 y 0. |
| $BD2E | `KEEPER_REACH_BOX` | celda | confirmado | por accion, caja (ancho, alto) en la que el cuerpo del arquero para la pelota. |
| $BD3A | `KEEPER_HAND_OFFSETS` | celda | confirmado | corrimiento en X de las manos del arquero (y, 50 bytes despues, en Y) por accion y direccion. |
| $FBC0 | `KEEPER_DIVE_SHIFT` | celda | confirmado | pares (dx, dy) que desplazan al arquero al volar, por accion y direccion. |

## IA.Conduccion

42 metodos (1 inciertos), 2 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $B4A2 | `targetOwnPosition` | confirmado | destino = donde ya esta: el jugador frena y se queda (MATCH_STATE 3 y 4). |
| $B4AC | `targetFormationPosition` | confirmado | destino = su posicion de formacion (MATCH_STATE 0 y 2: antes del saque del medio). |
| $B4AF | `steerFromEntityPosition` | confirmado | POSITION_A = la entidad; sigue en steerTowardPositionB. Entrada comun de casi todas las rutinas de estado: dejan el destino en POSITION_B y saltan aca. |
| $B4B2 | `steerTowardPositionB` | confirmado | conduce al jugador hacia POSITION_B: WORK_DIRECTION = hacia donde mira, DIRECTION_TO_TARGET = hacia el destino. |
| $B4BB | `testAlwaysArrivedState` | confirmado | con ENTITY_STATE 7 (apuntando el corner) no camina: solo gira. |
| $B4C2 | `measureDistanceToTarget` | confirmado | distancia al destino; con mas de 255 sigue corriendo. |
| $B4CB | `testWithinStoppingDistance` | confirmado | compara la distancia con STOPPING_DISTANCE_BY_SPEED[velocidad / 16] (2, 3, 6, 11, 18, 21...): mas rapido, frena desde mas lejos. |
| $B4E4 | `testArrivalDuringPlay` | confirmado | llego: en juego (bit 7 de MATCH_STATE) algunos roles no frenan. |
| $B4EB | `testArrivedEntityOwnsBall` | confirmado | el que lleva la pelota frena al llegar. |
| $B4F6 | `testOpenPlayOnArrival` | confirmado | en juego abierto (nibble bajo de MATCH_STATE = 0)... |
| $B4FB | `testChaserNeverStops` | confirmado | ...el perseguidor (ENTITY_STATE 1) nunca frena: sigue de largo hacia la pelota. |
| $B502 | `testStateStopsOnArrival` | confirmado | frenan al llegar los estados menores que 5, los que marcan, el 8 y el 11; los de las reanudaciones (5 a 10) siguen. |
| $B517 | `testPenaltyPhaseKeepsRunning` | incierto | el que patea el penal (estado 12) frena solo en las fases 0 y 1 de BALL_PLACED. |
| $B521 | `brakeAtTarget` | confirmado | frena en el destino. Entrada comun de las rutinas que quieren al jugador parado. |
| $B528 | `testRestartTakerState` | confirmado | el que ejecuta la reanudacion (ENTITY_STATE = nibble bajo de MATCH_STATE)... |
| $B52D | `testExactlyAtTarget` | confirmado | ...justo en el punto... |
| $B537 | `testSlowEnoughToPlant` | confirmado | ...y con velocidad menor que 48... |
| $B53E | `plantEntityAtTarget` | confirmado | ...queda clavado: velocidad 0. |
| $B542 | `testStillMoving` | confirmado | con velocidad 16 o mas pide la direccion contraria (oppositeDirectionToJoystickBits) para frenar. |
| $B553 | `stopAndChooseFacing` | confirmado | parado: velocidad 0 y elige hacia donde mirar. |
| $B561 | `testKeepsTargetFacing` | confirmado | los estados 5, 7 y 10 o mas quedan mirando hacia DIRECTION_TO_TARGET. |
| $B570 | `faceTargetDirection` | confirmado | mira hacia el destino. |
| $B575 | `faceBall` | confirmado | los demas miran a la pelota. |
| $B581 | `faceOpponentHalf` | confirmado | antes del saque del medio (MATCH_STATE 0 o 2) mira al campo rival: 0x20 (derecha) o 0x60 (izquierda) segun el bit 7 de la identidad. |
| $B58B | `testFacingReached` | confirmado | si todavia no mira hacia ahi, gira (chooseTurnStyle). |
| $B593 | `testSlowAfterFacing` | confirmado | ya mira: con velocidad menor que 32 suelta el joystick. |
| $B59C | `clearSpeedAfterFacing` | confirmado | velocidad 0. |
| $B5A5 | `chooseTurnStyle` | confirmado | elige entre giro en arco y giro directo. En arco pide una direccion a 45 grados de la actual, y la fisica gira un paso sin frenar; directo pide la direccion del destino, y la fisica frena para girar si el angulo es grande. |
| $B5AB | `testKeeperStanceTurn` | confirmado | estado 0: en arco solo con KEEPER_STANCE distinto de 0. |
| $B5B6 | `testSmoothTurnByMode` | confirmado | estado 1: en arco siempre en los modos 3 (demostracion) y 1. |
| $B5C1 | `testOwnTeamSmoothTurn` | confirmado | en arco si es del equipo de FIRST_TEAM_SIDE (el del humano). |
| $B5D1 | `measureTurnAngle` | confirmado | angulo entre hacia donde mira (WORK_DIRECTION) y el destino. |
| $B5DD | `testSmallTurn` | confirmado | menos de 90 grados: va directo. |
| $B5E7 | `randomHalfTurnSide` | confirmado | media vuelta exacta: el lado sale del bit 0 del registro R. |
| $B5EE | `turnSideFromAngle` | confirmado | lado del giro por el signo del angulo. |
| $B5F9 | `stepHeadingTowardTarget` | confirmado | pide WORK_DIRECTION mas o menos 0x10 (un paso de 45 grados). |
| $B601 | `headStraightToTarget` | confirmado | pide DIRECTION_TO_TARGET. |
| $B612 | `testComputerEntityOffCamera` | confirmado | despues de escribir el joystick: un jugador de campo fuera de la camara no espera a la fisica. |
| $B617 | `snapOffCameraHeading` | confirmado | fuera de camara: ENTITY_DIRECTION = DIRECTION_TO_TARGET de una vez. |
| $B623 | `testOffCameraFar` | confirmado | y si el destino esta a 8 o mas... |
| $B62A | `sprintOffCamera` | confirmado | ...velocidad 112 de golpe. |
| $D3EC | `testStoppedAtPositionB` | confirmado | Z = el jugador esta casi parado (velocidad menor que 16) y exactamente en POSITION_B. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9275 | `WORK_DIRECTION` | celda | confirmado | direccion de trabajo: casi siempre hacia donde mira el jugador en turno, contra la que se compara DIRECTION_TO_TARGET; runSupportRole la usa para el corrimiento en X. |
| $B631 | `STOPPING_DISTANCE_BY_SPEED` | celda | confirmado | 8 bytes, distancia a la que el jugador empieza a frenar por velocidad / 16: 2, 3, 6, 11, 18, 21, 21, 21. |

## IA.Marca

15 metodos (3 inciertos), 2 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $C794 | `markEntity` | confirmado | marca a la entidad A: se para entre ella y la pelota. Guarda A en MARKED_ENTITY_OPERAND. |
| $C7A1 | `markerReleasesFire` | confirmado | si tenia el disparo apretado lo suelta y termina. |
| $C7A9 | `testPractiseForMarker` | confirmado | con OPTION_PRACTISE... |
| $C7AF | `testMarkerIsOpponent` | incierto | ...el rival del primer equipo no marca. |
| $C7B4 | `standStill` | incierto | destino = su propia posicion: se queda parado. |
| $C7BE | `testMarkerBelongsToZone` | confirmado | fuera de su zona vuelve a la formacion. |
| $C7C6 | `testHumanMarkerInKeeperRestart` | confirmado | saque de arco o arquero con la pelota: un humano al mando de la IA sale del area; el resto vuelve a la formacion. |
| $C7CE | `chooseMarkerBehaviourByMatchState` | confirmado | reparte por MATCH_STATE. |
| $C7DB | `markerLeavesBoxForPenalty` | incierto | penal: fuera del area. |
| $C7E8 | `markerKeepsDistanceFromBall` | confirmado | corner y tiro libre: keepDistanceFromRestartBall. |
| $C7F0 | `loadMarkedEntityPosition` | confirmado | POSITION_A = posicion del marcado. |
| $C800 | `aimMarkAtOwnGoal` | confirmado | zona 0: POSITION_B = arco propio. |
| $C803 | `placeMarkBesideAttacker` | confirmado | destino = marcado + MARK_OFFSETS[direccion del marcado hacia POSITION_B]. |
| $C821 | `storeMarkTargetX` | confirmado | guarda la X del destino y conduce. |
| $C83B | `returnToFormation` | confirmado | destino = posicion de formacion (loadFormationPosition). |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $C7EF | `MARKED_ENTITY_OPERAND` | celda | confirmado | operando de LD A,n: la entidad que marca el jugador en turno (codigo automodificado). |
| $C82B | `MARK_OFFSETS` | celda | confirmado | 8 pares (dy, dx) por direccion: donde se para el que marca respecto del marcado. |

## IA.Nivel

11 metodos (0 inciertos), 3 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $B5CA | `testSkillSmoothTurn` | confirmado | el rival gira en arco con OPTION_SKILL_LEVEL 7 o mas. |
| $C70A | `testChaserSkillLimited` | confirmado | perseguidor (estado 1): el del equipo del humano decide en cada turno; el rival, segun el nivel. |
| $C710 | `loadSkillLevel` | confirmado | nivel: 10 en el modo demostracion (OPTION_GAME_MODE 3)... |
| $C719 | `loadOptionSkillLevel` | confirmado | ...o OPTION_SKILL_LEVEL. |
| $C71D | `applySkillLevel` | confirmado | copia los 3 bytes del nivel desde SKILL_TABLE: SKILL_LUCK_LIMIT, PUSH_AHEAD_CHANCE y el periodo del perseguidor en DECISION_PERIODS. |
| $D0BF | `randomPushAhead` | confirmado | R x 2 menor que PUSH_AHEAD_CHANCE (10 en el nivel 1, 64 en el 10). |
| $D164 | `testSkillLuck` | confirmado | sorteo del nivel: A = R x 2. Sale bien (sin carry) si A es menor que la velocidad del jugador, o si esta entre 0x80 y SKILL_LUCK_LIMIT (0x90 en el nivel 1, 0xD0 en el 10). |
| $D2BE | `loadSkillForWindUp` | confirmado | nivel (10 en demostracion). |
| $D2C1 | `computeWindUp` | confirmado | la computadora carga la patada igual que un humano: arranca KICK_POWER en nivel - 1 y mantiene el disparo los ciclos que faltan (3 de potencia por ciclo) hasta COMPUTER_KICK_POWER. |
| $D60A | `testSkillLimitedEntity` | confirmado | negativo = a esta entidad se le aplica el nivel: cualquiera en demostracion, nadie en el modo 1, y en los demas modos el equipo contrario a FIRST_TEAM_SIDE. |
| $D61F | `teamIndexFromFirstTeam` | confirmado | A = 0 si la entidad es del equipo de FIRST_TEAM_SIDE; si no, 1 y HL + 1. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $D0C3 | `PUSH_AHEAD_CHANCE` | celda | confirmado | operando del CP de randomPushAhead, escrito por applySkillLevel (codigo automodificado). |
| $D16D | `SKILL_LUCK_LIMIT` | celda | confirmado | operando del CP de testSkillLuck, escrito por applySkillLevel (codigo automodificado). |
| $FAFD | `SKILL_TABLE` | celda | confirmado | 11 niveles x 3 bytes: limite del sorteo (SKILL_LUCK_LIMIT), probabilidad de empujar la pelota (PUSH_AHEAD_CHANCE) y periodo del perseguidor en vueltas. Nivel 1: 0x90, 10, 20; nivel 10: 0xD0, 64, 1. |

## IA.Perseguidor

49 metodos (11 inciertos), 4 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $CCC7 | `testChaserPractiseOpponent` | incierto | con OPTION_PRACTISE el rival del primer equipo se queda parado. |
| $CCCD | `testChaserOwnsBall` | confirmado | estado 1: con la pelota decide que hacer con ella (carryBallDecision); sin ella, la busca. |
| $CCD8 | `testChaserInOpenPlay` | confirmado | en juego abierto persigue (chaseBall); en una reanudacion se ubica. |
| $CCE4 | `chaserBehaviourInRestart` | confirmado | reanudacion: saque de arco y arquero con la pelota, fuera del area; penal, fuera del area y de la medialuna. |
| $CCF6 | `chaserLeavesBoxForPenalty` | incierto | penal. |
| $CCFC | `testChaserTeamTakesRestart` | confirmado | el equipo que saca es el de LAST_TOUCH_IDENTITY. |
| $CD05 | `defendingChaserInRestart` | confirmado | su equipo no saca: se aleja de la pelota (corner, tiro libre) y marca al lider rival (markEntity con POSSESSION_LEADER). |
| $CD1B | `attackingChaserInRestart` | confirmado | su equipo saca: va a un puesto para recibir. |
| $CD24 | `testReceiverNearGoalEnd` | confirmado | lateral o tiro libre: en las zonas 0 y 4 limita los puestos posibles. |
| $CD31 | `testReceiverSlotForEnd` | incierto | puesto valido para ese fondo (6 o 7 en el izquierdo, 0 o 1 en el derecho). |
| $CD44 | `rerollReceiverSlotForEnd` | incierto | otro puesto al azar. |
| $CD49 | `testFreeKickReceiverSlot` | confirmado | tiro libre: el puesto depende del equipo. |
| $CD50 | `testReceiverSlotForTeam` | incierto | puestos 0 a 3 o 4 a 7 segun el bit 7 de la identidad. |
| $CD5F | `rerollReceiverSlotForFreeKick` | incierto | otro puesto al azar. |
| $CD67 | `targetReceiverSlot` | confirmado | destino = punto de la reanudacion (BALL_OUT_X, BALL_OUT_Y) + RECEIVER_SLOT_OFFSETS[RECEIVER_SLOT] (la Y espejada en la mitad de abajo). Al llegar, si un rival esta mas cerca de la pelota en la misma direccion, cambia de puesto. |
| $CD7D | `storeReceiverSlotY` | confirmado | guarda la Y. |
| $CD88 | `storeReceiverSlotX` | confirmado | guarda la X y prueba si ya llego. |
| $CD9B | `rerollMarkedReceiverSlot` | incierto | puesto marcado: elige otro. |
| $CDA0 | `targetCornerReceiverSlot` | confirmado | corner a favor: destino = arco atacado + CORNER_SLOT_OFFSETS[RECEIVER_SLOT]. |
| $CDBF | `storeCornerReceiverX` | confirmado | guarda la X y conduce. |
| $CDCA | `pickRandomReceiverSlot` | confirmado | RECEIVER_SLOT = 3 bits de R, distinto del anterior. |
| $CE1B | `chaseBall` | confirmado | perseguidor en juego abierto: si esta en una accion temporizada o con el disparo apretado mantiene el rumbo; si no, planea la intercepcion. |
| $CE21 | `testChaserFirePressed` | confirmado | disparo apretado. |
| $CE28 | `holdHeading` | confirmado | joystick = la direccion en que ya mira, sin disparo. Es tambien como suelta el disparo para que salga la patada. |
| $CE34 | `planInterception` | confirmado | va a donde va a estar la pelota: adelanta la posicion de la pelota por su rumbo (projectPositionBAlongHeading) una cantidad que crece con la distancia: 1,5 x distancia / 8, la mitad si la pelota va a menos de 192 y un cuarto a menos de 64, tope 15. |
| $CE4E | `leadFromDistance` | confirmado | adelanto por distancia. |
| $CE57 | `scaleLeadByBallSpeed` | confirmado | divide por 8 y compara la velocidad de la pelota con 192. |
| $CE65 | `halveLeadForSlowBall` | confirmado | pelota lenta: la mitad. |
| $CE6D | `capLead` | confirmado | tope 15. |
| $CE74 | `projectBallAhead` | confirmado | POSITION_B = pelota adelantada. |
| $CE81 | `testBallHeightForChallenge` | confirmado | altura de la pelota (classifyBallHeight): alta, va a testHighBallComing. |
| $CE8A | `testCloseToInterception` | confirmado | a 20 o mas del punto solo corre hacia el. |
| $CE91 | `testFacingInterception` | confirmado | cerca: tiene que estar mirando hacia el punto. |
| $CE9F | `testDistanceUnchanged` | incierto | vuelve a medir la distancia. |
| $CEB0 | `testBallHasOwner` | confirmado | la pelota tiene poseedor. |
| $CEB6 | `testOwnerIsRival` | incierto | no se le tira a un companero. |
| $CEBF | `testTouchCooldownForChallenge` | confirmado | con BALL_TOUCH_COOLDOWN 2 o mas no. |
| $CEC6 | `testBallNotRunningAway` | confirmado | si la pelota va en la misma direccion que el, la corre. |
| $CED0 | `testLowBallForSlide` | confirmado | pelota baja. |
| $CED7 | `testBallNotHeadOn` | confirmado | si viene justo de frente no se barre: la espera. |
| $CEE1 | `steerToInterception` | confirmado | corre hacia el punto de intercepcion. |
| $CEE7 | `testVolleyFacing` | incierto | pelota a media altura: aprieta el disparo solo mirando hacia el centro de la cancha. |
| $CF03 | `testSpeedForSlide` | confirmado | barrida: con velocidad 64 o mas... |
| $CF0A | `testBallFastForSlide` | confirmado | ...y la pelota a 80 o mas. |
| $CF11 | `pressFireToChallenge` | confirmado | joystick = 0x11 (disparo y arriba): al soltarlo queda la orden y la tarea 2 elige barrida, accion 12 o salto por la altura de la pelota. |
| $CF18 | `testHighBallComing` | confirmado | pelota alta: salta solo si viene hacia el (la direccion de la pelota es la contraria a DIRECTION_TO_BALL_OPERAND). |
| $CF23 | `testFacingHighBall` | confirmado | y la mira de frente (menos de 47 de diferencia). |
| $CF30 | `testHighBallInJumpRange` | confirmado | y esta a menos de 40. |
| $D635 | `testReceiverSpotMarked` | incierto | hay un rival mas cerca de la pelota que el, en la misma direccion (una de 8). Z = puesto libre. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $92CC | `RECEIVER_SLOT` | celda | confirmado | puesto (0 a 7) elegido al azar para recibir una reanudacion. |
| $CDD9 | `RECEIVER_SLOT_OFFSETS` | celda | confirmado | 8 pares (dy, dx) alrededor del punto de la reanudacion: puestos para recibir un lateral o un tiro libre. |
| $CDE9 | `CORNER_SLOT_OFFSETS` | celda | confirmado | 8 pares (dy, dx) alrededor del arco: puestos para esperar un corner. |
| $CF19 | `DIRECTION_TO_BALL_OPERAND` | celda | confirmado | operando de LD A,n: direccion del perseguidor a la pelota (codigo automodificado). |

## IA.Poseedor

57 metodos (2 inciertos), 5 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $CB05 | `aimKickAtLedTarget` | confirmado | adelanta POSITION_B segun hacia donde corre el destinatario (projectPositionBAlongHeading) y apunta. |
| $CB08 | `aimKickAtPositionB` | confirmado | COMPUTER_KICK_DIRECTION = direccion fina hacia POSITION_B; COMPUTER_KICK_POWER por distancia: 0x70 a menos de 51, KICK_POWER_BY_DISTANCE hasta 171, 0xC0 mas lejos; se le resta la velocidad del jugador y 48, se divide por 4, entre 1 y 28. |
| $CF39 | `carryBallDecision` | confirmado | el jugador de la computadora que lleva la pelota. Si esta cargando una patada espera el fin de la carga y suelta el disparo. |
| $CF40 | `testKickWindUpDone` | confirmado | carga de la patada: mientras ENTITY_ACTION_TIMER no llega a 0 mantiene el disparo; despues holdHeading lo suelta. |
| $CF4A | `testCarrierDodging` | confirmado | si esta esquivando (bit 7 de ENTITY_QUICK_TURN) o en una gambeta, la termina. |
| $CF50 | `testSidestepHeld` | confirmado | ENTITY_SIDESTEP distinto de 0. |
| $CF56 | `endSidestep` | confirmado | ENTITY_SIDESTEP = 0 y joystick = 0. |
| $CF61 | `testCarrierIdle` | confirmado | con una accion en curso no decide. |
| $CF67 | `chooseCarrierPlanByZone` | confirmado | classifyCameraZone: reparte por CAMERA_ZONE. |
| $CF70 | `testFacingUpfieldToClear` | confirmado | zona 0: direccion de ataque 0x20 o 0x60. |
| $CF7A | `testCarrierFacesUpfield` | confirmado | mira justo hacia ahi. |
| $CF7F | `clearUpfield` | confirmado | despeje: COMPUTER_KICK_DIRECTION = hacia adelante; con velocidad 48 o mas, potencia 24. |
| $CF8E | `runAtGoal` | confirmado | corre hacia el arco rival (loadAttackedGoalPosition). |
| $CF94 | `planInAttackingZones` | confirmado | zonas 1 a 4. |
| $CFA4 | `aimShotAtGoal` | confirmado | zona 4: POSITION_B = arco rival; direccion y potencia por aimKickAtPositionB. |
| $CFAA | `boostShotPower` | confirmado | 10 de potencia de mas para el remate. |
| $CFB3 | `addTenToKickPower` | confirmado | A + 10, tope 28. |
| $CFBB | `testPassTargetChosen` | confirmado | bit 7 de PASS_TARGET: ya hay destinatario. |
| $CFC2 | `aimPassAtTarget` | confirmado | POSITION_B = destinatario; adelanto = distancia / 16 (tope 15) en la direccion en que corre; aimKickAtLedTarget. |
| $CFD6 | `leadFromPassDistance` | confirmado | adelanto por distancia. |
| $CFEA | `testFacingKickDirection` | confirmado | patea solo si mira a menos de 45 grados de COMPUTER_KICK_DIRECTION; si no, sigue girando hacia el destino. |
| $CFF9 | `kickAsAimed` | confirmado | PASS_TARGET = 0 y patea con la potencia ya calculada (chooseKickType). |
| $D001 | `findForwardPassTarget` | confirmado | busca al companero con ENTITY_STATE 2 (el adelantado). |
| $D009 | `testForwardMateAhead` | confirmado | tiene que estar mas adelante que el en X, segun hacia donde ataca su equipo. |
| $D02A | `coinFlipForPass` | confirmado | bit 0 de R: la mitad de las veces no pasa. |
| $D034 | `choosePassTarget` | confirmado | PASS_TARGET = entidad + 0x80. |
| $D03F | `findTeammateWithRole` | confirmado | busca la entidad con ENTITY_STATE = A; deja el numero en SCRATCH_ENTITY. Negativo = no hay o es del otro equipo. |
| $D05E | `findRivalInFront` | confirmado | sin pase: busca al rival mas cercano que lo enfrenta. |
| $D06C | `testRivalTeam` | confirmado | es del otro equipo. |
| $D075 | `testRivalHeadOn` | confirmado | el rival mira justo hacia el (su direccion es la contraria a la que va de mi a el). |
| $D082 | `testRivalCloseInY` | confirmado | a menos de 14 lineas. |
| $D089 | `testRivalDeltaXHigh` | confirmado | y a menos de 256 en X... |
| $D08F | `testRivalCloseInX` | confirmado | ...menos de 22 unidades. |
| $D096 | `testRivalNearest` | confirmado | el mas cercano. |
| $D09B | `storeRivalInFront` | confirmado | CHOSEN_ENTITY = rival. |
| $D0A4 | `testRivalFound` | confirmado | hay rival de frente. |
| $D0AB | `testFacingGoalToPushAhead` | confirmado | sin rival de frente: si mira justo hacia el campo rival puede empujar la pelota. |
| $D0C6 | `testSpeedToPushAhead` | confirmado | con velocidad 32 o mas. |
| $D0CD | `pushBallAhead` | confirmado | patada hacia adelante con potencia 1: se adelanta la pelota para correrla. |
| $D0DD | `testSpeedToSidestep` | confirmado | gambeta: con velocidad 64 o mas. |
| $D0E4 | `testRivalWithinSidestepRange` | confirmado | y el rival dentro de SIDESTEP_RANGE (en X)... |
| $D0FC | `testRivalWithinSidestepY` | confirmado | ...y en Y. |
| $D103 | `randomSidestepSide` | incierto | lado al azar (bit 0 de R). |
| $D10C | `sidestep` | incierto | gambeta: joystick a 90 grados de su rumbo, guardado en ENTITY_SIDESTEP hasta el turno siguiente. |
| $D137 | `tryPassToAdvancedSupporter` | confirmado | rival de frente: prueba el pase al estado 2 si no tiene un rival en la linea (testPassLaneBlocked). |
| $D144 | `tryPassToSquareSupporter` | confirmado | despues al estado 3. |
| $D151 | `tryPassToTrailingSupporter` | confirmado | despues al estado 4. |
| $D29D | `startComputerKick` | confirmado | patada de la computadora: COMPUTER_KICK_POWER = A y elige el tipo. |
| $D2A0 | `chooseKickType` | confirmado | KICK_TYPE: con la pelota en el aire 1 (rasante); si no, 2 bits de R: 0 media altura, 1 rasante, 2 o 3 de globo. |
| $D2AA | `capKickType` | confirmado | 3 pasa a 2. |
| $D2B2 | `storeKickTypeAndWindUp` | confirmado | guarda KICK_TYPE y calcula la carga. |
| $D2CB | `beginWindUpCount` | confirmado | cuenta de ciclos. |
| $D2CF | `windUpCountStep` | confirmado | un ciclo cada 3 de potencia. |
| $D2D4 | `holdFireForWindUp` | confirmado | ENTITY_ACTION_TIMER = ciclos y joystick = 0x10 (disparo). |
| $D2DE | `kickAtOnce` | confirmado | joystick = 0 y KICK_POWER = COMPUTER_KICK_POWER. |
| $D2E5 | `storeComputerKickPower` | confirmado | guarda KICK_POWER y termina el turno. |
| $D639 | `testPassLaneBlocked` | confirmado | hay un rival en la misma direccion (una de 8) que el destinatario (POSITION_B) y mas cerca. Z = linea libre. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $929C | `PASS_TARGET` | celda | confirmado | destinatario del pase decidido: bit 7 = hay, bits 0-2 = entidad. En r4: 38 pases ($D039). |
| $CB50 | `KICK_POWER_BY_DISTANCE` | celda | confirmado | 4 pares (velocidad de la pelota, distancia) recorridos desde el final: 0x80 desde 51, 0x90 desde 79, 0xA0 desde 108, 0xB0 desde 139. |
| $D12A | `SIDESTEP_RANGE` | celda | confirmado | 4 pares (dx, dy) por direccion del que lleva la pelota: distancia maxima del rival para gambetear. |
| $D663 | `LANE_DIRECTION_OPERAND` | celda | confirmado | operando de CP n: direccion hacia el destinatario, contra la que se compara la de cada rival (codigo automodificado). |
| -7 | `ENTITY_SIDESTEP` | campo | incierto | Campo de entidad, desplazamiento -7: (arreglo en $9354) joystick de la gambeta en curso de un jugador de la computadora (sidestep); 0 = ninguna. INCIERTO: no corrio en r4. |

## IA.Roles

3 metodos (0 inciertos), 5 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $C6C1 | `assignDefenderRole` | confirmado | rol de un defensor (IX): A = entidad del atacante que le toca. Con atacante, ENTITY_STATE = 0x80 + su numero de entidad (lo marca). Sin atacante (A = 7): estado 3, o 4 si un companero ya tiene el 3. |
| $D46B | `chooseChaser` | confirmado | elige al jugador que va a la pelota (ENTITY_STATE 1) del equipo ATTACKING_SIDE; devuelve su entidad en CHOSEN_ENTITY. |
| $D5AD | `findMostAdvancedFreeTeammate` | confirmado | entre los de ATTACKING_SIDE con ENTITY_STATE 0 y numero, el mas adelantado en X segun hacia donde ataca el equipo que tiene la pelota (LAST_TOUCH_IDENTITY). IX = el elegido, A = su entidad (7 = ninguno). |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9269 | `CHOSEN_ENTITY` | celda | confirmado | ---- Constantes de la fase 4h: la IA del equipo de la computadora ---- $9269: entidad elegida por la ultima busqueda (0xFF = ninguna). |
| $9274 | `SCRATCH_ENTITY` | celda | confirmado | entidad en proceso en los recorridos (y la identidad del goleador en el festejo). |
| $929B | `POSSESSION_LEADER` | celda | confirmado | entidad que lleva el juego del equipo que tiene la pelota (su perseguidor, elegido por chooseChaser): la referencia de los roles de apoyo y de las marcas. |
| $929F | `ROLES_STALE` | celda | confirmado | distinto de 0 = hay que repartir los roles ya (entro una entidad nueva, $ADD9), sin esperar el tick multiplo de 8. |
| $C65F | `MARKED_ATTACKER_OPERANDS` | celda | confirmado | $C65F, $C667, $C66F: operandos de LD A,n en assignSupportRoles: entidades de los atacantes con estado 2, 3 y 4, que los tres defensores van a marcar (codigo automodificado). |

## IA.Turno

22 metodos (0 inciertos), 3 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $B3C7 | `testTurnEntityLeftPitch` | confirmado | tarea 6: IY = entidad en turno (ROUND_ROBIN_ENTITY); con ENTITY_Y menor que 22 ya salio por arriba. |
| $B42A | `advanceRoundRobin` | confirmado | fin del turno: ROUND_ROBIN_ENTITY baja en 1. Todas las rutinas de estado terminan aca. |
| $B431 | `wrapRoundRobin` | confirmado | despues de la entidad 0 vuelve a la 6 y cuenta una vuelta en ROUND_ROBIN_LAPS (el reloj de las decisiones). |
| $B43E | `testEntityStillEntering` | confirmado | con Y menor que 65 y MATCH_STATE 0 el jugador todavia esta entrando a la cancha: no se lo toca. |
| $B444 | `testTurnEntityFirePressed` | confirmado | con el disparo en el joystick sigue. |
| $B44B | `testTurnEntityFireHeld` | confirmado | con ENTITY_FIRE_HELD (patada en carga) no se decide nada. |
| $B451 | `testTurnEntityIdle` | confirmado | accion 0 o 13: puede recibir destino de formacion; cualquier otra accion va directo a la IA de juego. |
| $B45B | `testPlayLive` | confirmado | bit 7 de MATCH_STATE: en juego o en una reanudacion decide la IA ($C41C); si no, el destino sale de MATCH_STATE. |
| $B462 | `runLiveTurn` | confirmado | salta a la IA de juego ($C41C): arquero, arbitro, roles y rutina por ENTITY_STATE. |
| $C689 | `testHumanActsInRestart` | confirmado | la entidad en turno la maneja un humano (bit 7 sin el 6): la IA no decide por ella, salvo en algunas reanudaciones. |
| $C694 | `testHumanOnDefendingSide` | confirmado | el humano es del equipo contrario al que saca (LAST_TOUCH_IDENTITY). |
| $C6AC | `skipToNextTurnEntity` | confirmado | esta entidad no decide ahora: pasa a la anterior sin salir de la tarea (y cuenta la vuelta). |
| $C6B3 | `wrapTurnEntity` | confirmado | despues de la 0 viene la 6; ROUND_ROBIN_LAPS + 1. |
| $C6BC | `storeTurnEntity` | confirmado | guarda ROUND_ROBIN_ENTITY y vuelve a loadTurnEntity. |
| $C6F2 | `testComputerEntityRole` | confirmado | entidad de la computadora: el estado 0 y los de reanudacion (5 o mas) deciden en cada turno; los demas, cada tantas vueltas. |
| $C6FB | `markerPeriodIndex` | confirmado | el que marca usa el periodo numero entidad + 5 (los 7 valen 6 vueltas). |
| $C739 | `testSupportBelongsToZone` | confirmado | roles 2, 3, 4 y marcas: si el numero del jugador no corresponde a la zona de la camara (classifyCameraZone) vuelve a su posicion de formacion. |
| $C744 | `testDecisionPeriodElapsed` | confirmado | ROUND_ROBIN_LAPS - DECISION_STAMPS[indice] contra DECISION_PERIODS[indice]: si no paso el periodo, la entidad no decide. |
| $C75A | `stampDecision` | confirmado | anota la vuelta de la decision. |
| $C760 | `dispatchByEntityState` | confirmado | IX = pelota; con el bit 7 de ENTITY_STATE va a marcar (markEntity); si no, salta por la tabla $C778. |
| $C76B | `jumpToStateRoutine` | confirmado | salto por la tabla $C778 (13 rutinas, ver el comentario de ENTITY_STATE). |
| $C93C | `testEntityIsHumanPlayer` | confirmado | bits 7 y 6 de ENTITY_CONTROL == 0x80: la maneja un humano. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $C743 | `PERIOD_INDEX_OPERAND` | celda | confirmado | operando de LD A,n: indice del periodo de la entidad en turno (codigo automodificado). |
| $FB1E | `DECISION_STAMPS` | celda | confirmado | 12 bytes, vuelta (ROUND_ROBIN_LAPS) de la ultima decision por indice: 0 y 1 perseguidor de cada equipo, 2 a 4 roles de apoyo, 5 a 11 marca por entidad. |
| $FB2A | `DECISION_PERIODS` | celda | confirmado | 12 bytes, vueltas entre decisiones: perseguidores segun el nivel, apoyo 5, 6 y 7, marcas 6. |

## Jugador

86 metodos (12 inciertos), 29 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $9E36 | `beginEntityPhysicsLoop` | confirmado | arranca el bucle de fisica: IX = ENTITIES + 7 (la pelota), B = 7; el signo de BALL_OWNER decide si la pelota se mueve sola (bit 7 = suelta) o se saltea (alguien la lleva). |
| $9E56 | `skipOwnedBallEntity` | confirmado | la pelota tiene poseedor: no se mueve sola; pasa a la entidad 6 (IX--, B--). |
| $9E59 | `testEntityIsHuman` | confirmado | tramo de la fisica: carga el byte de control de la entidad IX (ENTITY_CONTROL). Signo = la maneja un humano. |
| $9E60 | `controlToPlayerIndexTimes2` | incierto | tramo de la fisica: A = control * 2 y lo deja en E. Signo (bit 6 del control) = no copiar el joystick. |
| $9E66 | `testEntityFrozen` | incierto | tramo de la fisica: carga (IX+51). Distinto de 0 = no se le copia el joystick. |
| $9E78 | `testFireHeldCounter` | incierto | tramo de la fisica: compara (IX+7) con 16. |
| $9E7F | `testEntityOwnsBall` | incierto | tramo de la fisica: compara el poseedor de la pelota ($9296) con el numero de entidad (B). |
| $9E85 | `testOrderPending` | confirmado | tramo de la fisica: carry = bit 7 de la orden de la entidad (ENTITY_ORDER) = orden pendiente. |
| $9E8B | `testEntityFireButton` | confirmado | tramo de la fisica: compara el joystick de la entidad con 16. Carry = disparo suelto. |
| $9E92 | `setPendingOrderFromJoystick` | incierto | tramo de la fisica: al soltar el disparo (sin tener la pelota y con el contador en 16 o mas) deja como orden pendiente la direccion del joystick con el bit 7. |
| $9E97 | `testTurnCooldown` | confirmado | tramo de la fisica: lee ENTITY_TURN_COOLDOWN; si no es 0 se le resta 3 por ciclo (piso 0). |
| $9EA3 | `storeTurnCooldown` | confirmado | guarda ENTITY_TURN_COOLDOWN. |
| $9EA6 | `testActionTimer` | confirmado | tramo de la fisica: lee ENTITY_ACTION_TIMER; si no es 0 baja 1 por ciclo. |
| $9EAC | `decrementActionTimer` | confirmado | ENTITY_ACTION_TIMER--. |
| $9EAF | `testTimedAction` | incierto | tramo de la fisica: las acciones 8 y 10 en adelante (salvo la 13) son temporizadas: mientras ENTITY_ACTION_TIMER no llega a 0 la entidad no obedece al joystick; al llegar a 0 la accion y ENTITY_FIRE_HELD vuelven a 0. |
| $9EBE | `testTimedActionFinished` | confirmado | Z = el temporizador de la accion temporizada llego a 0. |
| $9EC4 | `clearFinishedAction` | confirmado | fin de la accion temporizada: ENTITY_ACTION = 0 y ENTITY_FIRE_HELD = 0. |
| $9ECA | `testFireHeld` | confirmado | tramo de la fisica: lee ENTITY_FIRE_HELD. Con el disparo apretado el jugador no gira ni acelera: las direcciones eligen el tipo de patada (accumulateKickPower). |
| $9ED0 | `testJoystickWhileFireHeld` | confirmado | con ENTITY_FIRE_HELD distinto de 0: lee el joystick de la entidad. |
| $9EDE | `storeFireHeld` | confirmado | ENTITY_FIRE_HELD = A (el byte de joystick con disparo, o 0). |
| $9EE4 | `testSameDirectionAsFireHeld` | confirmado | compara las direcciones guardadas en ENTITY_FIRE_HELD con el joystick actual (sin disparo). |
| $9EEE | `testJoystickMatchesFacing` | confirmado | Z = la direccion del joystick (JOYSTICK_TO_DIRECTION) es la direccion actual de la entidad. |
| $9F00 | `testFirePressed` | confirmado | sin disparo retenido: si el joystick trae el disparo (16 o mas) se guarda en ENTITY_FIRE_HELD y este ciclo no hay giro. |
| $9F07 | `testQuickTurn` | incierto | lee ENTITY_QUICK_TURN (giro rapido en curso, bit 7 = activo). |
| $9F12 | `testQuickTurnFrameInRange` | confirmado | giro rapido activo: el cuadro de regreso (bits 0-3) tiene que ser menor que 6; si no se cancela. |
| $9F17 | `testSpeedKeepsQuickTurn` | confirmado | con velocidad menor que 16 el giro rapido se cancela. |
| $9F1E | `testQuickTurnFrameReached` | confirmado | espera a que el cuadro de la animacion de correr (ENTITY_SPRITE_FRAME & 7) sea el guardado. |
| $9F26 | `restoreDirectionAfterQuickTurn` | incierto | ENTITY_DIRECTION = la direccion guardada en los bits 4-6 de ENTITY_QUICK_TURN (la que tenia antes del paso al costado). |
| $9F2E | `clearQuickTurn` | confirmado | ENTITY_QUICK_TURN = 0. |
| $9F38 | `testJoystickReleasedAfterTap` | confirmado | giro rapido armado (sin el bit 7): C = direccion pedida (bits 4-6); solo sigue si el joystick ya esta suelto. |
| $9F41 | `quickTurnReturnFrame` | confirmado | cuadro de regreso = (cuadro de animacion & 7) - 3, mas 5 si da negativo. |
| $9F4C | `activateQuickTurn` | confirmado | ENTITY_QUICK_TURN = 0x80 / direccion actual / cuadro de regreso, y gira un paso hacia la direccion pedida (turnTowardDirection). |
| $9F58 | `testJoystickIdle` | confirmado | lee los bits del joystick de la entidad: 0 = sin pedido. |
| $9F5F | `testCoastingSpeed` | confirmado | sin pedido de joystick: con velocidad 16 o mas el jugador SIGUE corriendo igual (no frena solo); por debajo de 16 frena hasta parar. |
| $9F69 | `joystickAngleFromFacing` | confirmado | angulo entre la direccion pedida (JOYSTICK_TO_DIRECTION[joystick]) y ENTITY_DIRECTION, plegado a 0, 16, 32, 48 o 64 (0 a 180 grados). |
| $9F75 | `negateJoystickAngle` | confirmado | diferencia negativa: la niega (& 0x70). |
| $9F7D | `foldAngleOverHalfTurn` | confirmado | mas de media vuelta: angulo = 0x80 - angulo. |
| $9F84 | `accelerateEntity` | confirmado | acelera: ENTITY_SPEED += ACCELERATION_BY_FITNESS[ENTITY_ACCELERATION / 16], tope 127. |
| $9FA1 | `testTurnCooldownForStep` | confirmado | pedido a 45 grados: Z = ENTITY_TURN_COOLDOWN en 0, se puede girar un paso. |
| $9FAE | `testMovingBeforeReverse` | confirmado | pedido a 135 o 180 grados: si todavia se mueve frena; parado, gira. |
| $9FB4 | `brakeEntity` | confirmado | frena: ENTITY_SPEED -= BRAKING_BY_FITNESS[ENTITY_ACCELERATION / 16], piso 0. |
| $9FCA | `storeEntitySpeed` | confirmado | guarda ENTITY_SPEED. |
| $9FD0 | `testSpeedForQuickTurn` | incierto | pedido a 90 grados: con velocidad 32 o mas prueba el giro rapido. |
| $9FD7 | `countQuickTurnTap` | confirmado | cuenta los ciclos del pedido a 90 grados (bits 0-3 + 1); con 3 o mas ya no es un toque y sigue el giro normal. |
| $9FE1 | `startQuickTurn` | incierto | guarda en ENTITY_QUICK_TURN la direccion pedida y la cuenta de pasos. |
| $9FF1 | `testTurnCooldownExpired` | confirmado | NZ = todavia no puede girar (ENTITY_TURN_COOLDOWN distinto de 0). |
| $9FF8 | `startTurnCooldown` | confirmado | ENTITY_TURN_COOLDOWN = ENTITY_ACCELERATION / 16 + 4: un jugador cansado tarda mas entre dos pasos de giro. |
| $A004 | `loadRequestedDirection` | confirmado | borra ENTITY_QUICK_TURN y deja en A la direccion pedida por el joystick (JOYSTICK_TO_DIRECTION). |
| $A012 | `turnTowardDirection` | confirmado | gira un paso hacia la direccion A: calcula la diferencia con ENTITY_DIRECTION; si es media vuelta exacta (64) el lado sale del azar (bit 0 del registro R), si no del signo. |
| $A01E | `chooseRandomTurnSide` | confirmado | media vuelta: el sentido del giro sale del bit 0 del registro R. |
| $A026 | `chooseTurnSide` | confirmado | el sentido del giro sale del signo de la diferencia de direcciones. |
| $A034 | `applyTurnStep` | confirmado | ENTITY_DIRECTION = (direccion + A) & 0x70 con A = +16 o -16; ENTITY_SPEED -= 16 (piso 0). |
| $A045 | `storeSpeedAfterTurn` | confirmado | guarda ENTITY_SPEED despues del paso de giro. |
| $A048 | `updateEntitySpriteFrame` | confirmado | llama a selectEntitySpriteFrame para la entidad IX y sigue en moveEntity. |
| $A04B | `moveEntity` | confirmado | mueve la entidad IX (jugador o pelota) un paso segun ENTITY_DIRECTION y ENTITY_SPEED. Aca calcula el indice de las tablas de paso. |
| $A05D | `stepTableIndex` | confirmado | indice de paso = banco / (ENTITY_SPEED / 8 & 0x1E) / ENTITY_SPEED_BANK. |
| $A07B | `moveEntityY` | confirmado | lee el paso en Y (Y_STEP_TABLE) y lo aplica a ENTITY_Y con su fraccion: suma si la direccion va hacia abajo (0x30 a 0x50), resta si va hacia arriba, nada en 0x20 y 0x60. |
| $A09C | `testTopLimit` | confirmado | compara la Y nueva con PITCH_TOP_LIMIT. |
| $A0A4 | `stopAtTopLimit` | confirmado | Y = PITCH_TOP_LIMIT y velocidad 0. |
| $A0AD | `addYStep` | confirmado | Y += paso; carry si queda por arriba de 168. |
| $A0B3 | `stopAtBottomLimit` | confirmado | Y = 168 y velocidad 0. |
| $A0B9 | `storeEntityY` | confirmado | guarda ENTITY_Y y ENTITY_Y_FRACTION. |
| $A0BF | `moveEntityX` | confirmado | lee el paso en X (X_STEP_TABLE) y lo aplica a la X de 16 bits con su fraccion: suma si la direccion va a la derecha (menor que 0x40), resta si va a la izquierda, nada en 0x00 y 0x40. |
| $A0D5 | `testEntityMovesVertically` | confirmado | direccion 0x00 o 0x40 (vertical pura): no hay paso en X. A = ENTITY_X_HIGH; carry = va hacia la derecha. |
| $A0DE | `subtractXStep` | confirmado | X -= paso. |
| $A0E4 | `clampXAtZero` | confirmado | X = 0 si paso por debajo. |
| $A0EA | `addXStep` | confirmado | X += paso. |
| $A0ED | `storeEntityX` | confirmado | guarda ENTITY_X_FRACTION, ENTITY_X_LOW y ENTITY_X_HIGH. |
| $A0F6 | `testEntityIsBall` | confirmado | Z = la entidad es la pelota (B = 7): no tiene limites de cancha ni salto propios. |
| $A0FB | `testStateKeepsPlayerOnPitch` | incierto | los jugadores en los estados 0 a 4 o con el bit 7 no pueden cruzar las lineas de fondo; del estado 5 en adelante si (saques). |
| $A106 | `testEntityInLeftHalf` | confirmado | ENTITY_X_HIGH en 0 = mitad izquierda de la cancha: elige contra cual linea de fondo se limita. |
| $A10C | `testRightGoalLine` | confirmado | mitad derecha (X alto distinto de 0): la linea de fondo es la recta inclinada X = 518 + Y / 2. |
| $A123 | `clampToRightGoalLine` | confirmado | X = 518 + Y / 2. |
| $A12B | `testLeftGoalLine` | confirmado | mitad izquierda: la linea de fondo es la recta X = (187 - Y) / 2. |
| $A137 | `clampToLeftGoalLine` | confirmado | X = (187 - Y) / 2 + 1. |
| $A13B | `stopEntity` | confirmado | ENTITY_SPEED = 0 (choco con la linea de fondo). |
| $A13F | `updateEntityJump` | confirmado | salto del jugador: ENTITY_HEIGHT += HEIGHT_STEPS[ENTITY_JUMP_PHASE + 1] y la fase avanza; si la altura queda negativa aterriza. |
| $A152 | `landEntity` | confirmado | aterriza: altura 0 y ENTITY_JUMP_PHASE = 20. |
| $A157 | `storeEntityHeight` | confirmado | guarda ENTITY_HEIGHT. |
| $A15A | `nextEntityInPhysicsLoop` | confirmado | fin del cuerpo del bucle de fisica: IX--, B--; sigue mientras B no sea negativo. |
| $A196 | `testEntityIsHumanOnly` | confirmado | tramo de la fisica de la pelota: bits 7 y 6 de ENTITY_CONTROL == 0x80 (humano sin el bit 6). |
| $A682 | `selectEntitySpriteFrame` | incierto | elige ENTITY_SPRITE_FRAME de la entidad IX segun ENTITY_ACTION, la direccion y la animacion. |
| $B0AB | `drainBothChallengers` | confirmado | descuenta energia al poseedor y al que entra, y mira si el poseedor esta casi parado. |
| $BA95 | `resetEntitiesForRestart` | confirmado | deja las 7 entidades sin control humano, joystick, disparo, giro, estado ni cansancio aplicado, y suelta la pelota (BALL_OWNER = 0xFF, velocidad 0) si alguien la tenia. |
| $BACE | `entityIndexToIY` | confirmado | IY = ENTITIES + (A & 7). |
| $BADC | `entityIndexToIX` | confirmado | IX = ENTITIES + (A & 7). |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $935B | `ENTITIES` | celda | confirmado | base de los arreglos de entidades: IX o IY = ENTITIES + indice (0-6 jugadores, 7 pelota) y cada campo es un desplazamiento. |
| $A91D | `ACCELERATION_BY_FITNESS` | celda | confirmado | 6 bytes, aceleracion por escalon de cansancio (15, 12, 9, 6, 3, 3). |
| $A923 | `BRAKING_BY_FITNESS` | celda | confirmado | 6 bytes, frenado por escalon (24, 18, 12, 9, 6, 3). |
| $A972 | `X_STEP_TABLE` | celda | confirmado | pasos en X (palabras) con el mismo indice. |
| $AA52 | `Y_STEP_TABLE` | celda | confirmado | pasos en Y (palabras, punto fijo 8.8) por banco y velocidad. |
| +0 | `ENTITY_ORDER` | campo | confirmado | Campo de entidad: desplazamiento 0 (arreglo en $935B) = orden para el jugador; bit 7 = pendiente. Fase 4h: bits 0-3 = direccion del joystick al soltar el disparo sin pelota, bits 4-6 = pasadas esperando una direccion; la atiende la tarea 2 (barrida, salto o cambio de jugador). Solo se nombro en los accesos leidos en el piloto. |
| +14 | `ENTITY_QUICK_TURN` | campo | incierto | Campo de entidad, desplazamiento 14: (arreglo en $9369) giro rapido: bit 7 activo, bits 4-6 direccion pedida, bits 0-3 cuenta. Fase 4h: tambien lo pone la tarea de choques cuando un jugador esquiva a otro (storeDodgeState). INCIERTO el nombre. |
| +21 | `ENTITY_TACKLE` | campo | confirmado | Campo de entidad, desplazamiento 21: (arreglo en $9370) cualidad para la disputa (0 a 80, mas alto = peor); sale de refreshEntityFitness. |
| +28 | `ENTITY_HEIGHT` | campo | confirmado | Campo de entidad, desplazamiento 28: (arreglo en $9377) altura sobre el suelo en pixeles (salto); $937E es la de la pelota. |
| +36 | `ENTITY_JUMP_PHASE` | campo | confirmado | Campo de entidad, desplazamiento 36: (arreglo en $937F) fase del salto, indice en HEIGHT_STEPS + 1; 20 = en el suelo. $9386 es la del pique de la pelota. |
| +44 | `ENTITY_ACTION_TIMER` | campo | confirmado | Campo de entidad, desplazamiento 44: (arreglo en $9387) temporizador de la accion; la ISR lo descuenta. |
| +51 | `ENTITY_FROZEN` | campo | confirmado | Campo de entidad, desplazamiento 51: (arreglo en $938E) distinto de 0 = el indicador del humano parpadea. Fase 4h: 0x80 = la IA le saco el mando al humano para apartarlo en una reanudacion (takeOverHumanEntity); vuelve a 0 cuando ya no hace falta. |
| +58 | `ENTITY_ACCELERATION` | campo | confirmado | Campo de entidad, desplazamiento 58: (arreglo en $9395) escalon de aceleracion * 16 (0 fresco a 80 agotado); indice de ACCELERATION_BY_FITNESS y BRAKING_BY_FITNESS. |
| +7 | `ENTITY_FIRE_HELD` | campo | confirmado | Campo de entidad, desplazamiento 7: (arreglo en $9362) joystick con disparo retenido: mientras no es 0 el jugador no gira. |
| -106 | `ENTITY_X_HIGH` | campo | confirmado | Campo de entidad, desplazamiento -106: (arreglo en $92F1) byte alto de la X en el mundo. |
| -114 | `ENTITY_X_LOW` | campo | confirmado | Campo de entidad, desplazamiento -114: (arreglo en $92E9) byte bajo de la X en el mundo (1 unidad = 2 pixeles). |
| -122 | `ENTITY_Y` | campo | incierto | Campo de entidad, desplazamiento -122: (arreglo en $92E1) Y en pantalla en pixeles de la linea de arriba del sprite de 24 filas (los pies quedan 24 lineas mas abajo: 87 a 188 son las lineas de banda). $92E8 es la de la pelota. INCIERTO: que sea tambien la clave del orden de profundidad (pista del informe). |
| -14 | `ENTITY_TURN_COOLDOWN` | campo | confirmado | Campo de entidad, desplazamiento -14: (arreglo en $934D) espera antes del proximo paso de giro; baja 3 por ciclo. |
| -22 | `ENTITY_ANIMATION` | campo | confirmado | Campo de entidad, desplazamiento -22: (arreglo en $9345) acumulador de la animacion de correr. |
| -29 | `ENTITY_ACTION` | campo | incierto | Campo de entidad, desplazamiento -29: (arreglo en $933E) accion en curso: 0 correr, 1 pelota en alto con las manos, Fase 4h: 2 arquero en guardia, 3 arquero salta, 4 y 5 arquero vuela (a cada lado), 6 y 7 estirado, 8 salto a cabecear, 9 saque largo del arquero, 10 arquero agachado sobre la pelota, 11 barrida, 12 jugada a media altura (INCIERTO: volea o palomita), 13 salto del festejo, 14 caido por una falta. |
| -37 | `ENTITY_STATE` | campo | confirmado | Campo de entidad, desplazamiento -37: (arreglo en $9336) estado del jugador, 13 valores; bit 7 = marcado. Fase 4h, rutina por estado (tabla $C778): 0 sin rol (solo actua el arquero), 1 va a la pelota o la lleva, 2 apoyo adelantado, 3 apoyo al costado, 4 apoyo retrasado, 0x80 + n marca a la entidad n, 5 lateral, 6 y 7 corner, 8 colocar la pelota, 9 saque de arco, 10 arquero con la pelota, 11 tiro libre, 12 penal. Los roles 0 a 4 y las marcas se reparten cada 8 ticks (assignSupportRoles). |
| -45 | `ENTITY_SPEED_BANK` | campo | confirmado | Campo de entidad, desplazamiento -45: (arreglo en $932E) banco de las tablas de paso segun cansancio y habilidad: 0, 0x20 o 0x40 (mas alto = mas lento). |
| -53 | `ENTITY_SPEED` | campo | confirmado | Campo de entidad, desplazamiento -53: (arreglo en $9326) velocidad, 0 a 127 (tope 80 con la pelota). $932D es la de la pelota. |
| -60 | `ENTITY_CONTROL` | campo | confirmado | Campo de entidad: desplazamiento -60 (arreglo en $931F) = control: bit 7 tiene el mando (indicador en pantalla), bit 0 cual jugador (0 = 1, 1 = 2). Fase 4h: bit 6 = ese mando lo ejerce la computadora: 0x80 / 0x81 es un humano, 0xC1 el jugador activo del equipo rival (lo recibe el perseguidor, chooseChaser; 18 veces en la entidad 0 en r4), 0xC0 / 0xC1 los dos en demostracion. |
| -67 | `ENTITY_IDENTITY` | campo | incierto | Campo de entidad, desplazamiento -67: (arreglo en $9318) identidad: bit 7 = equipo (el pre-render lo compara con $9283 para el color), bits 0-6 = numero, 0 = vacio. INCIERTO: el detalle del numero; solo se leyo su uso en el pre-render. |
| -74 | `ENTITY_JOYSTICK` | campo | confirmado | Campo de entidad (IX o IY = $935B + numero de entidad, 0-6 jugadores en pantalla): desplazamiento -74 (arreglo en $9311) = byte de joystick de la entidad, con los mismos bits que PLAYER1_CONTROLS. Lo escribe la fisica para un humano y la IA para el resto. |
| -82 | `ENTITY_DIRECTION` | campo | confirmado | Campo de entidad, desplazamiento -82: (arreglo en $9309) direccion en que mira y avanza: 0x00 arriba, 0x10 arriba-derecha, 0x20 derecha, 0x30 abajo-derecha, 0x40 abajo, 0x50 abajo-izquierda, 0x60 izquierda, 0x70 arriba-izquierda. $9310 es la de la pelota. |
| -90 | `ENTITY_X_FRACTION` | campo | confirmado | Campo de entidad, desplazamiento -90: (arreglo en $9301) fraccion de la X. |
| -98 | `ENTITY_Y_FRACTION` | campo | confirmado | Campo de entidad, desplazamiento -98: (arreglo en $92F9) fraccion de la Y (punto fijo 8.8). |

## Marcador

21 metodos (4 inciertos), 10 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $7D60 | `byteToTwoDigits` | confirmado | convierte A (0-99) en dos caracteres ASCII: E = decena, A = unidad. |
| $7DB8 | `refreshScoreText` | confirmado | tramo de la tarea del marcador: actualiza el texto de los dos equipos (updateScoreDigits 0 y 1); Z = no cambio nada. |
| $7DCB | `drawScore` | confirmado | tramo: escribe los 5 caracteres de SCORE_TEXT ("00-00") en $406E. |
| $7DD6 | `testClockRunning` | confirmado | el reloj solo corre con MATCH_STATE 2 o mas (no antes del saque inicial ni en el fin del tiempo). |
| $7DDD | `testSecondElapsed` | confirmado | tramo del reloj: compara TICKS con CLOCK_LAST_SECOND_TICK; pasaron 50 ticks = un segundo de partido. |
| $7DE9 | `loadClock` | confirmado | tramo del reloj: adelanta CLOCK_LAST_SECOND_TICK en 50 y carga E = minutos, D = segundos. |
| $7DFA | `testClockAtHalfEnd` | confirmado | con los segundos en 0 y los minutos iguales a HALF_MINUTES el reloj queda quieto. |
| $7E00 | `advanceClockSecond` | confirmado | tramo del reloj: segundos + 1, compara con 60. |
| $7E06 | `advanceClockMinute` | confirmado | tramo del reloj: minutos + 1, segundos = 0. |
| $7E09 | `storeClock` | incierto | tramo del reloj: guarda CLOCK_SECONDS y CLOCK_MINUTES y llama a $BF11 (una vez por minuto). |
| $7E13 | `formatClockMinutes` | confirmado | tramo del reloj: pasa los minutos a texto (CLOCK_TEXT + 1; la decena en CLOCK_TEXT la escribe el tramo siguiente, $7E23). |
| $7E23 | `formatClockSeconds` | confirmado | tramo del reloj: escribe la decena de minutos y pasa los segundos a texto (CLOCK_TEXT + 3 y + 4). |
| $7E36 | `testClockTextChanged` | confirmado | si el texto del reloj cambio lo dibuja (drawClock); despues vuelve al planificador. |
| $7E3C | `drawClock` | confirmado | tramo del reloj: escribe los 5 caracteres de CLOCK_TEXT ("mm:ss") en $4081. |
| $7E4A | `updateScoreDigits` | confirmado | marcador de un equipo (A = 0 o 1): si SCORE + A cambio respecto de la copia en pantalla (SCORE_SHOWN + A), la actualiza, escribe los dos digitos en SCORE_TEXT (+0 o +3; el cero a la izquierda queda como espacio del lado de afuera) y marca $9276 = 1. |
| $9496 | `clearScore` | confirmado | SCORE = 0 a 0. |
| $B9DC | `incrementScore` | confirmado | INC del byte de SCORE elegido. |
| $C156 | `swapTeamBadges` | incierto | intercambia los dos escudos del marcador con sus buffers: pantalla $4001 con BADGE_LEFT_BUFFER y $4019 con BADGE_RIGHT_BUFFER. |
| $C165 | `swapBadgeBlock` | confirmado | intercambia un bloque de 6 x 2 caracteres (48 x 16 pixeles, 96 bytes) entre la pantalla (HL) y un buffer (DE), por columnas de 8 lineas. |
| $C186 | `drawTeamNames` | incierto | escribe en el marcador los nombres de los dos equipos (15 caracteres de $7D80 y $7D8F; a la izquierda en $4048 el del lado que indica $9283, el otro alineado a la derecha desde $4089) y 3 caracteres de $7FEB o $7FEE en $407A. |
| $DD72 | `drawScoreboardBars` | incierto | dibuja piezas fijas del marcador desde la lista de $DDED: por entrada (alto, direccion, largo) una barra vertical (byte 0xF0) y una horizontal de 4 lineas (0x0F y despues 0xFF), con atributo 0x50. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9253 | `SCORE` | celda | confirmado | $9253, $9254: goles de cada equipo. |
| $9255 | `SCORE_SHOWN` | celda | confirmado | $9255, $9256: copia de SCORE que esta en pantalla (0xFF = redibujar). |
| $9257 | `CLOCK_LAST_SECOND_TICK` | celda | confirmado | valor de TICKS en el ultimo segundo contado. |
| $92A3 | `CLOCK_MINUTES` | celda | confirmado | minutos del reloj del partido. |
| $92A4 | `CLOCK_SECONDS` | celda | confirmado | segundos del reloj del partido (0-59). |
| $C201 | `SCORE_TEXT` | celda | confirmado | texto del marcador, 5 caracteres "00-00". |
| $C206 | `CLOCK_TEXT` | celda | confirmado | texto del reloj, 5 caracteres "mm:ss". |
| $DC92 | `BADGE_RIGHT_BUFFER` | celda | confirmado | 96 bytes, escudo de la derecha del marcador. |
| $DCF2 | `BADGE_LEFT_BUFFER` | celda | confirmado | 96 bytes, escudo de la izquierda del marcador. |
| $DDC9 | `MATCH_ATTRIBUTE_RECTS` | celda | confirmado | lista de rectangulos de atributos de la pantalla del partido (formato de fillAttributeRects). |

## Menu

39 metodos (4 inciertos), 8 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $0 | `romStart` | incierto | direccion 0 de la ROM (arranque): metodo vacio, sin ninguna llamada en la fuente. |
| $5C55 | `waitFrames` | confirmado | espera B interrupciones (HALT; DJNZ). |
| $5C5D | `multiplyBy16` | confirmado | A = A * 16. |
| $5C9E | `menuPageHandlersAsCode` | incierto | no es codigo: son los bytes de la tabla MENU_PAGE_HANDLERS traducidos como instrucciones; nadie lo llama y termina en untranslated. |
| $5D78 | `inlineTableByte` | confirmado | A = byte numero A de la tabla cuya direccion esta escrita en los 2 bytes que siguen al CALL (parametro en linea: la rutina corrige su direccion de retorno). HL queda apuntando al byte. |
| $5D7F | `byteAtHLPlusA` | confirmado | HL += A; A = (HL). Conserva DE. |
| $5D99 | `wordAtHLPlus2A` | confirmado | HL += 2 * A y sigue en loadWordFromHL. |
| $5D9E | `loadWordFromHL` | confirmado | DE = palabra en (HL); HL += 2. |
| $5E29 | `multiplyHLBy32` | confirmado | HL = HL * 32. |
| $5E2A | `multiplyHLBy16` | confirmado | HL = HL * 16. |
| $5F2E | `storeMenuCursor` | confirmado | MENU_CURSOR_POS = HL. |
| $5F32 | `restoreMenuCursor` | confirmado | MENU_CURSOR_POS = MENU_CURSOR_SAVED: deshace el movimiento que hizo pollMenuControls. |
| $5F37 | `resetMenuCursor` | confirmado | cursor en su posicion inicial ($6480). |
| $5F3A | `setMenuCursor` | confirmado | MENU_CURSOR_SAVED = MENU_CURSOR_POS = HL. |
| $5F62 | `cursorToCell` | confirmado | convierte MENU_CURSOR_POS (pixeles) en celda de texto: H = fila ((175 - Y) / 8), L = columna de 6 pixeles. |
| $5F65 | `cursorYToRow` | confirmado | la misma cuenta desde H. |
| $5F79 | `testFireJustPressed` | confirmado | Z = el disparo se acaba de apretar (MENU_FIRE_PREVIOUS en 0 y MENU_FIRE_CURRENT en 1). |
| $5F84 | `menuStart` | confirmado | entrada al menu (JP desde $5C14 al arrancar y al volver de un partido): cursor al inicio y runCurrentScreen. |
| $5F89 | `pollMenuCursor` | confirmado | un paso del cursor: pollMenuControls, moveMenuCursor, cursorToCell; D = fila actual, E = fila anterior (se guardan en $5C3F/$5C40), A = 0. |
| $5FEE | `runCurrentScreen` | confirmado | llama a la rutina de pantalla guardada en CURRENT_SCREEN (CALL $162C = JP (HL) de la ROM) y sigue en el bucle de la barra de arriba, que dibuja las 4 pestanas "OPTIONS COLOURS GAME DISPLAYS". |
| $5FF9 | `setTabBarCursorLimits` | confirmado | limites del cursor para toda la pantalla del menu principal. |
| $5FFF | `setCursorLimits` | confirmado | MENU_CURSOR_LIMITS = HL (maximos) y DE (minimos); los usa pollMenuControls. |
| $6031 | `enterMenuPage` | confirmado | dibuja la pagina A (drawMenuPage) y entra en menuPageLoop. |
| $603C | `menuPageLoop` | confirmado | bucle de una pagina: mueve el cursor, resalta el renglon donde esta (paintMenuItemRow con 0x39) y apaga el anterior (0x0F); con el disparo en la fila 0 vuelve a la barra; en un renglon llama a su rutina. |
| $608A | `drawMenuPage` | confirmado | dibuja la pagina A: de su descriptor (MENU_PAGE_DESCRIPTORS) saca cantidad de renglones, columna del valor y columna inicial; por renglon imprime una vineta, el rotulo (texto empaquetado, printPackedLabel) y el valor (drawMenuItemValue); al final el marco de abajo y los limites del cursor. |
| $6101 | `paintMenuItemRow` | confirmado | pinta con el atributo A el renglon B de la pagina (paintMenuAttributeRun); B = 0 no pinta. |
| $6140 | `setValuePrintPosition` | confirmado | columna de impresion = la columna del valor de la pagina actual (tabla en linea por MENU_PAGE). |
| $63FE | `setCurrentScreen` | confirmado | la rutina que la llama queda como CURRENT_SCREEN (POP HL; guarda; JP (HL)): al volver al menu se redibuja esa pantalla. |
| $6459 | `drawPackedColumn` | confirmado | drawListColumn con printPackedText como rutina de renglon. |
| $645D | `drawListColumn` | confirmado | columna de B renglones desde la posicion DE: en cada uno llama a la rutina IX y baja una fila. |
| $6515 | `highNibble` | confirmado | A = A >> 4. |
| $660D | `swapRegistersAndReturn` | confirmado | EXX final de drawMenuItemValue. |
| $660F | `xorCursorKeepingRegisters` | confirmado | xorMenuCursorAtPosition entre dos EXX. |
| $6BF8 | `drawConfirmBox` | confirmado | dibuja el cuadro de confirmacion (atributo 0x27, textos en linea). |
| $6C27 | `confirmChoice` | incierto | cuadro de confirmacion: mueve el cursor entre las respuestas y devuelve cual se eligio en las banderas (carry, Z). |
| $701F | `callDE` | incierto | PUSH DE; RET. |
| $714A | `setCurrentScreenTo` | confirmado | CURRENT_SCREEN = HL y borra las banderas de amistoso arreglado ($5C34) y de partido empezado ($5C31). |
| $72AC | `pollControlsKeepingCursor` | confirmado | lee los controles (pollMenuControls) sin mover el cursor; NZ = hay algo apretado. |
| $7414 | `compareBytes` | confirmado | Z = los B bytes de (DE) y (HL) son iguales. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $5C0B | `MENU_CURSOR_LIMITS` | celda | confirmado | ---- Constantes de la fase 4f: menus ---- $5C0B-$5C0E: limites del cursor del menu (maximos X, Y y minimos X, Y), en el lugar de variables del sistema de la ROM. |
| $5C21 | `MENU_CURSOR_SAVED` | celda | confirmado | posicion del cursor antes del ultimo movimiento. |
| $5C28 | `MENU_PAGE` | celda | confirmado | pagina del menu principal: 0 OPTIONS, 1 COLOURS, 2 GAME, 3 DISPLAYS. |
| $5C2C | `CURRENT_SCREEN` | celda | confirmado | rutina que dibuja la pantalla actual del menu; runCurrentScreen la llama al entrar. |
| $5C7F | `MENU_FIRE_PREVIOUS` | celda | confirmado | disparo en la lectura anterior. |
| $5C80 | `MENU_FIRE_CURRENT` | celda | confirmado | disparo en esta lectura; $5C81 = bit 0 izquierda, bit 1 derecha. |
| $5C96 | `MENU_PAGE_DESCRIPTORS` | celda | confirmado | 4 punteros al descriptor de cada pagina: cantidad de renglones, 2 bytes de columnas y los rotulos empaquetados. |
| $5C9E | `MENU_PAGE_HANDLERS` | celda | confirmado | 4 punteros a la tabla de rutinas de cada pagina ($66F5, $5C42, $6713, $672F), una por renglon. |

## MenuTexto

52 metodos (4 inciertos), 7 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $5CC0 | `clearMenuScreen` | confirmado | borra la pantalla del menu: atributo 0x39 (papel blanco, tinta azul), borde blanco y romClearLines. |
| $5CCC | `setNormalMenuAttribute` | confirmado | atributo de texto normal (0x0F) por setMenuAttribute. |
| $5CD0 | `setHighlightMenuAttribute` | confirmado | atributo de texto resaltado (0x39) por setMenuAttribute. |
| $5CD2 | `setMenuAttribute` | incierto | fija A como atributo del menu (MENU_ATTR y ATTR_P de la ROM, $5C8D) y apaga el bit 0 de (IY+84). |
| $5CD8 | `clearInverseVideo` | incierto | RES 0,(IY+84): apaga el bit 0 de $5C8E. |
| $5CDD | `paintGlyphAttribute` | confirmado | pone MENU_ATTR en la celda de atributos del glifo que se acaba de ubicar (HL = direccion de pixel) y en la siguiente si el glifo cruza de celda. |
| $5CF5 | `printMenuTextFromHL` | confirmado | printMenuText con el texto en HL. |
| $5CF6 | `printMenuText` | confirmado | imprime BC caracteres del texto DE con printMenuChar. |
| $5D01 | `byteToDecimalChars` | confirmado | A (0 a 99) -> E = caracter de las decenas, D = el de las unidades. |
| $5D1A | `printMenuSpace` | confirmado | imprime un espacio. |
| $5D1E | `printMenuBackspace` | confirmado | retrocede una columna la posicion de impresion (caracter 8). |
| $5D24 | `printMenuChar` | confirmado | imprime el caracter A en MENU_PRINT_POS (C = columna de 0 a 41, B = fila) y avanza: 13 baja de linea, 8 retrocede, a la columna 42 pasa a la fila siguiente (tope 24). |
| $5D5D | `byteToDecimalCharsBlankZero` | confirmado | como byteToDecimalChars pero la decena 0 sale como espacio. |
| $5D67 | `printTwoDigitsOrBlank` | confirmado | imprime A en dos caracteres; si A es 0 imprime dos espacios. |
| $5D6D | `printTwoDigits` | confirmado | imprime A en dos caracteres, sin cero a la izquierda. |
| $5D70 | `printCharsED` | confirmado | imprime el caracter E y despues el D. |
| $5D87 | `shiftGlyphBufferRight4` | confirmado | corre GLYPH_BUFFER 4 pixeles a la derecha. |
| $5D8A | `shiftGlyphBufferRight2` | confirmado | corre GLYPH_BUFFER 2 pixeles a la derecha. |
| $5D8D | `shiftGlyphBufferRight` | confirmado | corre GLYPH_BUFFER (33 bytes) un pixel a la derecha (RR encadenado). |
| $5DA3 | `writeGlyphRow` | confirmado | escribe una fila de glifo de 2 bytes (E, D) en la pantalla (HL). |
| $5DA8 | `setMenuPrintPosition` | confirmado | MENU_PRINT_POS = DE (E = columna, D = fila). |
| $5DAD | `drawMenuGlyph` | incierto | dibuja el caracter A en la columna C (de 6 pixeles), fila B: copia sus 8 filas de MENU_FONT a GLYPH_BUFFER (16 bits por fila), las corre segun x mod 8, pinta el atributo y las combina con la pantalla (AND con la mascara de $DB68, XOR con el glifo). |
| $5E1C | `menuCellPixelAddress` | confirmado | direccion de pantalla de la celda de texto del menu: x = C * 6, y = B * 8, por romPixelAddress. |
| $5E2F | `moveMenuCursor` | incierto | espera un cuadro (HALT) y una demora segun la fila, borra el cursor de su posicion anterior ($5C21) y lo dibuja en la nueva (MENU_CURSOR_POS), las dos veces con xorMenuCursor. |
| $5E5C | `xorMenuCursorAtPosition` | confirmado | xorMenuCursor en MENU_CURSOR_POS. |
| $5E60 | `xorMenuCursor` | confirmado | dibuja o borra el cursor del menu con XOR: copia la imagen de MENU_CURSOR_IMAGE (11 filas de 3 bytes) a GLYPH_BUFFER, la corre segun x mod 8 y la aplica en el pixel (C, B) con romPixelAddress. |
| $5F4E | `paintMenuAttributeRun` | confirmado | pinta D celdas de atributo con el color E desde la columna de texto C (pasada a bytes con menuColumnToByteColumn), fila B. |
| $6027 | `padToColumn` | confirmado | imprime espacios hasta la columna D. |
| $631C | `alphabetChar` | confirmado | A (0 a 31) -> caracter del alfabeto de 32 simbolos PACKED_ALPHABET: espacio, apostrofe, A-Z, 1, 2, & y "!" (fin de texto). |
| $6324 | `unpackedCodesToChars` | confirmado | pasa D, E y C por alphabetChar. |
| $632A | `charsToPackedCodes` | confirmado | pasa D, E y C por charToAlphabetCode. |
| $632E | `mapDECThroughHL` | confirmado | aplica la rutina HL (CALL $162C) a D, E y C. |
| $633F | `unpackTextToBuffer` | confirmado | desempaqueta B letras de (HL) a TEXT_BUFFER y agrega dos espacios; DE = TEXT_BUFFER. |
| $6346 | `appendTwoSpaces` | confirmado | escribe dos espacios en (DE) y recupera DE. |
| $634D | `unpackTextOfLengthC` | confirmado | B = C y unpackText. |
| $634E | `unpackText` | confirmado | desempaqueta de (HL) a (DE): cada palabra de 16 bits lleva 3 codigos de 5 bits (bits 0-4, 5-9 y 10-14); B = letras; corta en el "!". |
| $637C | `charToAlphabetCode` | confirmado | caracter -> su indice en PACKED_ALPHABET (31 si no esta). |
| $638F | `packTextFromBuffer` | confirmado | empaqueta B letras de TEXT_BUFFER en (DE): la inversa de unpackText. |
| $63B9 | `printPackedName` | confirmado | imprime 12 letras empaquetadas desde (HL). |
| $63BC | `printPackedText` | confirmado | imprime C letras empaquetadas desde (HL). |
| $63BF | `printUnpackedBuffer` | confirmado | JP printMenuText con el texto ya desempaquetado. |
| $63C2 | `unpackCLetters` | confirmado | unpackTextToBuffer con B = C, conservando BC. |
| $63C7 | `restoreBCAfterUnpack` | confirmado | POP BC final de unpackCLetters. |
| $63C9 | `printPackedTextTrimmed` | confirmado | como printPackedText pero sin los espacios del final. |
| $63DC | `printPackedLabelAt` | confirmado | (HL) = posicion (2 bytes) y despues texto empaquetado hasta "!": lo imprime con mayuscula inicial (pone en minuscula cada letra que sigue a otra letra). |
| $63E2 | `printPackedLabel` | confirmado | lo mismo sin la posicion. |
| $6910 | `drawTextCursor` | confirmado | dibuja el cursor de escritura ("_" en inverso) y la letra que sigue. |
| $7204 | `printTextAt` | confirmado | (HL) = posicion (2 bytes) y texto ASCII hasta "!". |
| $720A | `printTextUntilBang` | confirmado | imprime el texto ASCII de (HL) hasta "!"; C = letras impresas. |
| $7218 | `printInlineText` | confirmado | imprime el texto ASCII que sigue al CALL (parametro en linea) y vuelve despues del "!". |
| $721D | `printInlineTextAt` | confirmado | lo mismo con la posicion en los 2 primeros bytes. |
| $7222 | `menuColumnToByteColumn` | confirmado | pasa una columna de texto de 6 pixeles a columna de bytes: A = A * 3 / 4. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $5C1E | `MENU_PRINT_POS` | celda | confirmado | posicion de impresion del menu (byte bajo columna 0-41, alto fila). |
| $5C20 | `MENU_ATTR` | celda | confirmado | atributo con que imprime el menu. |
| $5C76 | `MENU_CURSOR_POS` | celda | confirmado | posicion en pixeles del cursor del menu (C = x, B = y). |
| $70C4 | `MENU_FONT` | celda | confirmado | fuente del menu menos 256, 8 bytes por caracter, 6 pixeles de ancho. |
| $7494 | `MENU_CURSOR_IMAGE` | celda | confirmado | imagen del cursor del menu, 11 filas de 3 bytes. |
| $DB56 | `GLYPH_BUFFER` | celda | confirmado | buffer de trabajo de 33 bytes donde el menu arma y desplaza un glifo o el cursor. |
| $DB88 | `TEXT_BUFFER` | celda | confirmado | texto desempaquetado en curso (hasta 14 letras). |

## Opciones

13 metodos (1 inciertos), 11 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $6115 | `adjustValueWithControls` | confirmado | cambia el byte (HL) de una opcion: con el disparo recien apretado o izquierda / derecha ($5C81: 1 baja, 2 sube) lo mueve de a 1 entre E (minimo) y D (maximo, sin incluir). |
| $616E | `drawMenuItemValue` | confirmado | dibuja el valor del renglon $5C1F de la pagina MENU_PAGE: opciones con su descriptor (loadOptionDescriptor), colores, o el dato del renglon de GAME / DISPLAYS (equipo elegido, semana). |
| $6215 | `durationIndexToDoubleMinutes` | confirmado | duracion elegida -> el doble de los minutos por tiempo: menos de 10 = A * 2; desde 10 = (A - 8) * 10. |
| $622D | `printToggleValue` | confirmado | imprime el valor de una opcion si / no: el caracter 0x5C menos el byte (0 o 0xFF). |
| $622E | `printToggleChar` | confirmado | cuerpo de printToggleValue con el byte en A. |
| $6242 | `printOptionByte` | confirmado | imprime el byte (HL) en dos caracteres. |
| $6243 | `printOptionNumber` | confirmado | JP printTwoDigits. |
| $6246 | `loadOptionDescriptor` | confirmado | A = descriptor de la opcion A (tabla $6274, un byte: nibble alto tipo, nibble bajo indice) y HL = su byte en OPTION_VALUES. |
| $62A3 | `changeOption` | confirmado | rutina de los 14 renglones de OPTIONS: segun el descriptor invierte un si / no o ajusta un numero entre sus limites mientras se mantenga apretado (adjustValueWhileHeld). |
| $62CC | `printInlineTextThenReturn` | confirmado | tramo de changeOption: imprime un texto en linea. |
| $62E7 | `adjustValueWhileHeld` | confirmado | repite adjustValueWithControls, redibuja el valor y espera 12 cuadros hasta que se suelten los controles. |
| $6D8E | `testIndividualSkills` | confirmado | NZ = valen las habilidades de cada jugador (bit 0 de $7FE9). |
| $6EDD | `storeGameMode` | incierto | OPTION_GAME_MODE = tabla $5C7B por HUMAN_TEAMS; el valor 2 se filtra con la opcion "1 OR 2 VS C" ($7D55). |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $7D4A | `OPTION_VALUES` | celda | incierto | valores de las opciones del menu; los 11 primeros se copian a $7FDF-$7FE9 al armar el partido ($7D4B direcciones de patada, $7D4C duracion, $7D4F nivel, $7D50 / $7D51 colores, $7D52 alargue, $7D53 tacos, $7D54 EQUAL SKILL). INCIERTO: $7D4A, $7D4D y $7D4E. |
| $7FDE | `OPTION_GAME_MODE` | celda | incierto | modo de juego, 0 a 3: 0 un humano contra la computadora, 1 dos humanos enfrentados, 2 dos humanos en el mismo equipo, 3 demostracion (ver assignKickoffControl). INCIERTO: 2 y 3 salen de leer la tabla $B8BB; en r4 vale 0. |
| $7FDF | `OPTION_PRACTISE` | celda | incierto | distinto de 0 = el equipo rival del primero se queda parado. INCIERTO: que sea la opcion PRACTISE del menu; en r4 valio 0. |
| $7FE1 | `OPTION_HALF_LENGTH` | celda | confirmado | minutos de cada tiempo (2 en r4). |
| $7FE2 | `OPTION_AUTO_GOALIE` | celda | incierto | distinto de 0 = el arquero del humano se tira solo; 0 = se tira cuando el humano aprieta el disparo. INCIERTO: el nombre de la opcion; en r4 valio 0xFF. |
| $7FE3 | `OPTION_AUTO_RESELECT` | celda | incierto | distinto de 0 = el mando del humano pasa solo al jugador mas cercano a la pelota; 0 = lo cambia el humano con disparo mas direccion lejos de la pelota. INCIERTO: el nombre de la opcion; en r4 valio 0. |
| $7FE4 | `OPTION_SKILL_LEVEL` | celda | confirmado | nivel de la computadora, indice de la tabla $FAFD (el modo 3 usa 10). Pista para la fase 4h. |
| $7FE5 | `OPTION_PITCH_PAPER` | celda | confirmado | color de fondo de la cancha. |
| $7FE6 | `OPTION_PITCH_INK` | celda | confirmado | color de tinta de la cancha. |
| $7FE7 | `OPTION_EXTRA_TIME` | celda | confirmado | distinto de 0 = con empate se juega alargue. |
| $7FE9 | `OPTION_INDIVIDUAL_SKILLS` | celda | confirmado | distinto de 0 = valen las habilidades y el cansancio de cada jugador; 0 = todos iguales y sin cansancio (opcion EQUAL SKILL, o un amistoso). |

## Pantalla

9 metodos (1 inciertos), 1 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $22B0 | `romPixelAddress` | confirmado | ROM PIXEL-ADD (entrada en $22B0, despues del chequeo de rango): de C = x y A = y en pixeles deja HL = direccion de pantalla y A = x mod 8. |
| $C1CD | `drawText` | confirmado | escribe B caracteres del texto DE en la direccion de pantalla HL con la fuente de la ROM (ROM_FONT + codigo * 8), 8 lineas por caracter, sin atributos. |
| $C1F2 | `nextPixelRow` | confirmado | HL = la misma columna una linea de pixel mas abajo (INC H; al cruzar una fila de caracteres L += 32 y, si no cambia de tercio, H -= 8). |
| $DD52 | `fillAttributeRects` | confirmado | pinta rectangulos de atributos desde una lista en HL: (atributo, direccion de 16 bits, ancho, alto), termina con 0xFF. |
| $DDA3 | `drawVerticalStrip` | confirmado | escribe el byte A en B lineas de pixel seguidas hacia abajo desde DE, pintando el atributo de cada celda. |
| $DDAC | `paintCellAndStepDown` | incierto | pone el atributo 0x50 en la celda del pixel DE y baja DE una linea de pixel. |
| $E44 | `romClearLines` | confirmado | ROM CL-LINE: borra las B lineas de texto de abajo de la pantalla con el atributo permanente (ATTR_P). |
| $E88 | `romAttributeAddress` | confirmado | CL-ATTR de la ROM: direccion de atributos de una linea. |
| $E9B | `romLineAddress` | confirmado | CL-ADDR de la ROM: direccion de pantalla de la linea B. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $3C00 | `ROM_FONT` | celda | confirmado | fuente de la ROM menos 256 (codigo * 8 da el glifo). |

## Partido

84 metodos (15 inciertos), 12 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $7D9E | `testInPlayForClockSkip` | confirmado | en pausa y sin B: solo con la pelota en juego (bit 7 de MATCH_STATE) mira la tecla V. |
| $7DAD | `skipClockToEndOfHalf` | confirmado | pausa mas V: CLOCK_SECONDS = 0 y CLOCK_MINUTES = HALF_MINUTES: el tiempo termina en la proxima pasada del arbitro. |
| $7FF7 | `newMatchVector` | confirmado | vector de la tabla de saltos: JP $93BD, que pone A = 0 (partido nuevo) y entra en callMatchFromMenu. El menu lo llama con CALL $162C (JP (HL) de la ROM). |
| $7FFA | `resumeMatchVector` | confirmado | vector de la tabla de saltos: JP $93C1, que pone A = 1 (reanudar el partido que se dejo con T) y entra en callMatchFromMenu. |
| $93C3 | `callMatchFromMenu` | confirmado | el partido es una subrutina del menu: saca la direccion de retorno a MENU_RETURN_ADDRESS, guarda la pila del menu en MENU_SAVED_SP y sigue en matchMainLoop. A = 0 partido nuevo, distinto de 0 reanudar. |
| $93CC | `enterMatch` | incierto | entrada al partido: pila en $0000, guarda I y IY del menu ($9544, $954B), arma la tabla de vectores IM 2 en $FE00 (257 bytes $FC -> salta a $FCFC -> ISR), borra los pixeles de pantalla, pinta los atributos y arma el marcador. |
| $945F | `resetMatchVariables` | confirmado | partido nuevo: pone en 0 los 0x150 bytes de variables desde QUIT_REQUESTED ($925C-$93AB), fase de salto 20 (en el suelo) para las 7 entidades, CAMERA_X = 246, BALL_OWNER = 0xFF, pelota al centro, HALF_MINUTES = OPTION_HALF_LENGTH y PLAYER_GOALS en 0. |
| $949C | `startMatchInterrupts` | confirmado | dibuja los nombres de los equipos, ISR_PHASE = 0, OUT_RECHECK_COUNTDOWN = 10 y EI: desde aca corre la ISR del partido. Sigue el planificador. |
| $9534 | `leaveMatch` | confirmado | salida del partido al menu: DI, swapTeamBadges, recupera SP ($924B), HL ($9249), I, IM 1 e IY del menu, EI. |
| $963E | `matchInterruptHandler` | incierto | rutina de interrupcion del partido: guarda los registros y SP ($9251); si no hay pausa avanza los ticks ($9280); en interrupciones alternadas ($9281) mueve las 7 entidades y la pelota (fisica) o dibuja; lee la pausa, los controles y la tecla T; sale por finishMatchInterrupt. |
| $9640 | `saveRegistersAndTestPause` | confirmado | tramo de la ISR: guarda IY, HL, DE, BC, AF y SP (ISR_SAVED_SP) y lee PAUSE_STATE: con pausa los ticks no avanzan. |
| $9650 | `advanceTicks` | confirmado | tramo de la ISR: TICKS += 1 + bit 7 de ISR_PHASE (1 en una interrupcion, 2 en la siguiente: 1,5 en promedio). |
| $965C | `toggleIsrPhase` | confirmado | tramo de la ISR: invierte ISR_PHASE; con el bit 7 nuevo en 1 toca la mitad de fisica (beginPhysicsHalf), si no la de dibujo. |
| $9A2C | `finishMatchInterrupt` | confirmado | fin de la ISR del partido: si no hay pausa llama al sonido ($954F), pone el puerto 0xFE en 0, recupera los registros y habilita interrupciones. |
| $9E2F | `beginPhysicsHalf` | confirmado | mitad de fisica de la ISR del partido: con pausa (PAUSE_STATE distinto de 0) no hay fisica y se salta a publicar el orden de dibujo. |
| $B3D1 | `stopEntityOffPitch` | confirmado | fuera de la cancha: velocidad y joystick en 0. En el fin del tiempo (MATCH_STATE 1) la entidad se recicla para sacar a otro jugador. |
| $B3DF | `markPlayerLeftPitch` | incierto | fin del tiempo: anota al jugador como salido en PLAYERS_ENTERED y busca otro que siga adentro. |
| $B3F4 | `testLeavingPlayerOnScreen` | incierto | el jugador que falta salir ya esta en una de las 7 entidades. |
| $B402 | `assignLeavingPlayer` | incierto | le da a la entidad la identidad del jugador que falta salir, en el borde de la camara de su lado. |
| $B413 | `placeLeavingPlayer` | incierto | posicion X del borde y Y de formacion (FORMATION_Y). |
| $B470 | `testTurnEntityIsScorer` | confirmado | MATCH_STATE 4: solo el goleador (LAST_KICKER_IDENTITY) festeja; el resto se queda donde esta. |
| $B478 | `gotoGoalCelebration` | confirmado | salta al festejo ($D178). |
| $B47B | `targetTunnelAtHalfTime` | confirmado | MATCH_STATE 1: destino X = 306 (el medio de la cancha), arriba. |
| $B48F | `testInFrontOfTunnel` | incierto | entre X 300 y 314 el destino pasa a Y = 20 (sale de la cancha); si no, Y = 65 (el borde de arriba). |
| $B49C | `storeTunnelTargetY` | confirmado | guarda la Y del destino y conduce. |
| $B6EF | `startTimer` | confirmado | $92C4 = TICKS (o 0xFF si es 0): arranca el temporizador general. |
| $B6FA | `testTimerElapsed` | confirmado | carry = pasaron A ticks desde startTimer; al cumplirse borra $92C4. |
| $B75E | `skipTeamsEntry` | confirmado | Space antes del saque: ROSTER_FROZEN = 0x80 y las 7 entidades aparecen de golpe en su lugar de formacion, mirando a la derecha o a la izquierda segun su lado, sin esperar a que entren caminando. |
| $B772 | `selectKickoffLineupB` | confirmado | lista de identidades $B7C0 (saca el otro equipo). |
| $B775 | `placeEntityForKickoff` | confirmado | bucle de skipTeamsEntry: identidad de la lista, direccion 0x20 (derecha) o 0x60 (izquierda) por el bit 7. |
| $B780 | `resetPlacedEntity` | confirmado | velocidad, accion, estado y joystick en 0 y posicion = loadFormationPosition. |
| $B7D6 | `testTeamsReadyForKickoff` | confirmado | sin Space: recorre las 7 entidades; hasta que todas esten quietas (velocidad menor que 16), dentro de la cancha (Y 65 o mas) y sin joystick no hay saque. |
| $B7DC | `testEntityStopped` | confirmado | bucle: velocidad de la entidad menor que 16. |
| $B7E3 | `testEntityOnPitch` | confirmado | bucle: ENTITY_Y 65 o mas. |
| $B7EA | `testEntityJoystickIdle` | confirmado | bucle: joystick de la entidad en 0. |
| $B7F4 | `testCameraArrived` | confirmado | la camara tiene que haber llegado a CAMERA_TARGET_X. |
| $B800 | `startKickoffCountdown` | confirmado | todo listo: borra el cartel de abajo y arranca el temporizador (startTimer); el saque se habilita 50 ticks despues. |
| $B821 | `waitKickoffCountdown` | confirmado | con el temporizador andando: espera 50 ticks (testTimerElapsed); a los 23 suena el silbato. |
| $B82C | `blowKickoffWhistle` | confirmado | silbato del saque (SOUND_TRIGGERS + 0) y CLOCK_LAST_SECOND_TICK = TICKS: el reloj empieza a contar desde aca. |
| $B837 | `startPlay` | confirmado | saque del medio: ROSTER_FROZEN = 0, MATCH_STATE = 0xC0 (en juego) y un bucle sobre las 7 entidades que refresca su estado fisico, reparte el control humano y le da la pelota al numero 7 del equipo que saca. |
| $B847 | `assignKickoffControl` | incierto | bucle del saque: refreshEntityFitness y control segun OPTION_GAME_MODE con la tabla $B8BB (3 filas de 4): los numeros 8 y 9 del primer equipo y el 9 del segundo reciben su byte de ENTITY_CONTROL. |
| $B862 | `loadControlOfFirstTeam8` | confirmado | control del numero 8 del primer equipo. |
| $B86B | `loadControlOfFirstTeam9` | confirmado | control del numero 9 del primer equipo. |
| $B874 | `loadControlOfSecondTeam9` | confirmado | control del numero 9 del segundo equipo. |
| $B877 | `storeKickoffControl` | confirmado | ENTITY_CONTROL = A. |
| $B87C | `testKickoffTaker` | confirmado | el numero 7 del equipo de KICKOFF_SIDE es el que saca. |
| $B886 | `giveBallToKickoffTaker` | confirmado | LAST_TOUCH_IDENTITY y LAST_KICKER_IDENTITY = su identidad; BALL_OWNER = su entidad. |
| $B898 | `aimKickoffPass` | incierto | despues del bucle: $92CD = 0xFF, COMPUTER_KICK_DIRECTION = 0x28 o 0x58 segun el lado, KICK_TYPE = KICK_POWER = 1 y PITCH_TOP_LIMIT = 63. |
| $B8A7 | `storeKickoffAim` | confirmado | guarda la direccion del saque y el resto. |
| $B8CA | `testCameraArrivedAtHalfEnd` | confirmado | fin del tiempo (MATCH_STATE 1): cuando la camara llego al centro ROSTER_FROZEN = 0xFF. |
| $B8D3 | `freezeRosterAtHalfEnd` | confirmado | ROSTER_FROZEN = 0xFF. |
| $B8E0 | `waitTeamsLeftPitch` | confirmado | sin Space: espera a que los 22 PLAYERS_ENTERED esten en 0 (todos se fueron de la cancha). |
| $B8ED | `swapSides` | confirmado | cambio de lado: intercambia los dos bytes de SCORE e invierte FIRST_TEAM_SIDE. Si quedo en 0x80 termino el primer tiempo y sigue en clearPlayersEntered (segundo tiempo). |
| $B901 | `testExtraTimePlayed` | incierto | fin del segundo tiempo: si ya se jugo el alargue (EXTRA_TIME distinto de 0) termina el partido. |
| $B907 | `testExtraTimeOption` | confirmado | sin la opcion de alargue (OPTION_EXTRA_TIME = 0) termina el partido. |
| $B911 | `computeExtraTimeLength` | confirmado | empate con alargue: la duracion nueva es (OPTION_HALF_LENGTH + 2) / 3. |
| $B918 | `divideByThree` | confirmado | bucle de la division por 3. |
| $B91D | `startExtraTime` | confirmado | HALF_MINUTES = EXTRA_TIME = esa duracion; sigue como un tiempo nuevo. |
| $B926 | `endMatch` | incierto | fin del partido: segun el byte alto de la direccion de retorno vuelve al menu o empieza otro partido. |
| $B92D | `restartMatchWithoutMenu` | incierto | DI, swapTeamBadges y otra vez matchMainLoop. |
| $B934 | `returnFinalScore` | confirmado | E = 0, BC = SCORE y leaveMatch: el menu recibe el resultado. |
| $B948 | `clearEntitiesForNewHalf` | confirmado | bucle: accion, posicion y estado de las 7 entidades en 0. |
| $B94E | `clearEntityForNewHalf` | confirmado | una entidad. |
| $B961 | `resetStateForNewHalf` | confirmado | KICKOFF_SIDE = 0, MATCH_STATE = 0, ROSTER_FROZEN = 0 y CLOCK_MINUTES = 0; redibuja los nombres (drawTeamNames) porque los equipos cambiaron de lado. |
| $D188 | `testCelebrationTimer` | confirmado | fase 0xFF: espera el fin del salto. |
| $D19B | `celebrationRun` | confirmado | fase 1: corre en diagonal hacia arriba (hacia la tribuna). |
| $D1A6 | `celebrationDirectionBySide` | confirmado | joystick arriba e izquierda... |
| $D1AF | `celebrationDirectionForSideB` | confirmado | ...o arriba y derecha, segun el equipo. |
| $D1B2 | `testCelebrationStarted` | confirmado | mientras dura el temporizador mantiene ese joystick. |
| $D1B8 | `holdCelebrationJoystick` | confirmado | escribe el joystick. |
| $D1BD | `brakeBeforeCelebrating` | confirmado | despues frena. |
| $D1C9 | `startCelebrationJump` | confirmado | parado: ENTITY_ACTION = 13 por 20 ciclos (salto del festejo), fase 0xFF. |
| $D1D6 | `storeCelebrationPhase` | confirmado | guarda la fase en BALL_PLACED. |
| $D1D9 | `clearJoystickAndEndTurn` | confirmado | joystick = 0 y fin del turno. |
| $D1DF | `testScorerActionTimer` | confirmado | fase 0: espera el fin de la accion en curso. |
| $D1E5 | `testScorerFireHeld` | confirmado | y que suelte el disparo. |
| $D1EA | `scorerRunTarget` | confirmado | fase 0: el goleador sigue corriendo hacia el fondo hasta 23 unidades del arco. |
| $D1F4 | `scorerRunTargetForSideA` | incierto | X = 550 para el que ataca a la derecha (62 para el otro). |
| $D1F7 | `testScorerPassedTarget` | confirmado | ya paso ese punto. |
| $D20D | `testScorerLowEnough` | confirmado | y esta de Y 88 para abajo. |
| $D214 | `startCelebrationRun` | confirmado | ENTITY_ACTION_TIMER = 40 y fase 1. |
| $D21F | `scorerRunsAtGoal` | incierto | todavia no: sigue hacia el arco. |
| $DE47 | `testDeadBallForMenuExit` | incierto | pausa mas B sin esa opcion: con la pelota parada por una reanudacion (MATCH_STATE 0xC1 o mas) sale al menu con E = 1; si no, solo refresca el marcador. |
| $FCFC | `interruptVectorJump` | confirmado | destino del vector IM 2 (la tabla de $FE00 esta llena de $FC): JP a matchInterruptHandler. Lo llama interruptTo. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9249 | `MENU_RETURN_ADDRESS` | celda | confirmado | ---- Constantes de la fase 4e: estado del partido ---- $9249: direccion del menu a la que vuelve leaveMatch. |
| $924B | `MENU_SAVED_SP` | celda | confirmado | pila del menu mientras dura el partido. |
| $9251 | `ISR_SAVED_SP` | celda | confirmado | SP al entrar a la ISR (adentro SP se usa como puntero de datos y se recupera de aca). |
| $925C | `QUIT_REQUESTED` | celda | confirmado | 0x10 si la tecla T esta apretada (pedido de salir del partido); el bucle principal sale cuando no es 0. Es tambien el primer byte de la zona de variables del partido que borra $945F. |
| $9280 | `TICKS` | celda | confirmado | contador de ticks del partido; avanza 1 o 2 por interrupcion sin pausa (1,5 en promedio). 50 ticks = 1 segundo del reloj. |
| $9281 | `ISR_PHASE` | celda | confirmado | alterna 0x00 / 0xFF en cada interrupcion: mitad de dibujo o mitad de fisica. |
| $9282 | `HALF_MINUTES` | celda | incierto | duracion de un tiempo en minutos. INCIERTO: de donde se copia (pista: opcion $7FE1). |
| $92A0 | `MATCH_STATE` | celda | confirmado | estado del partido. Valores de r4: 0 antes del saque, 0xC0 en juego, 3 y 4 gol (pelota en la red), 2 vuelta al centro, 0xC5 lateral, 0xC6 / 0xC7 corner, 0xCA arquero con la pelota, 1 fin del tiempo. Bit 7 = se puede disputar la pelota; bit 6 = la camara sigue a la pelota. Fase 4e: 0xC7 = el del corner ya apunta; 0xC8 saque de arco, 0xC9 el arquero ya corre a patearlo, 0xCB tiro libre, 0xCC penal (por el codigo de decideRestart y la tabla del cartel; no aparecieron en r4). El nibble bajo es el ENTITY_STATE del que ejecuta la reanudacion. Las transiciones estan en refereeStep, decideRestart y resumePlay. |
| $92A6 | `KICKOFF_SIDE` | celda | confirmado | bit 7 = lado del equipo que saca del medio (0 al empezar cada tiempo; despues de un gol, el que lo recibio). |
| $92C4 | `TIMER_START` | celda | confirmado | valor de TICKS cuando arranco el temporizador general (startTimer); 0 = parado. |
| $92C5 | `EXTRA_TIME` | celda | confirmado | distinto de 0 = se juega el alargue (guarda su duracion). |
| $92C7 | `PAUSE_STATE` | celda | confirmado | estado de pausa: 0 jugando, 0x80 pausado con Caps Shift apretada, 0x40 pausado, 0xC0 saliendo de la pausa. |

## Pelota

159 metodos (41 inciertos), 30 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $9E43 | `applyBallFriction` | confirmado | rozamiento de la pelota suelta: BALL_SPEED baja 1 o 2 por ciclo (1 mas el bit 0 de TICKS), con piso en 0. Despues la pelota se mueve con el mismo moveEntity de los jugadores. |
| $9E50 | `storeBallSpeed` | confirmado | guarda BALL_SPEED despues del rozamiento. |
| $A057 | `ballStepBank` | confirmado | la entidad es la pelota: banco de tabla = (direccion & 0x18) * 4 + 0x60. |
| $A077 | `mirrorBallStepIndex` | confirmado | pelota en un cuadrante impar: cambia de banco (XOR 0x40) para espejar las direcciones intermedias. |
| $A174 | `testBallOwned` | confirmado | fisica de la pelota: el signo de BALL_OWNER separa pelota llevada (0 a 6 = entidad que la tiene) de pelota suelta (bit 7). |
| $A17B | `testPenaltyState` | incierto | pelota suelta: mira si MATCH_STATE es 0xCC. |
| $A182 | `testPenaltyBallPlaced` | incierto | penal: solo con BALL_PLACED en 2 o mas. |
| $A189 | `findEntityInState12` | incierto | busca desde la entidad 6 hacia abajo la que tiene ENTITY_STATE = 12. |
| $A18F | `scanForEntityInState12` | incierto | bucle de findEntityInState12: IX-- hasta la entidad con ENTITY_STATE = 12 (el que patea el penal). |
| $A1A9 | `testPenaltyChargeStart` | incierto | penal: al empezar la carga (KICK_POWER en 0)... |
| $A1AF | `clearPenaltyKickType` | incierto | ...KICK_TYPE = 0. |
| $A1B7 | `chargeKickFromHumanControls` | incierto | clasifica los bits de control del humano (kickClassFromControlBits) y sigue en la acumulacion de potencia. |
| $A1C0 | `carryBallWithOwner` | confirmado | pelota llevada: IX = entidad poseedora; BALL_DIRECTION = su direccion; su velocidad se limita a 80 y BALL_SPEED la copia. |
| $A1D9 | `storeOwnerAndBallSpeed` | confirmado | guarda la velocidad limitada en el poseedor y en BALL_SPEED; mira si el poseedor esta en el estado 9. |
| $A1E6 | `testOwnerLongThrowAction` | confirmado | el poseedor esta en la accion 9 (saque largo del arquero). |
| $A1ED | `testLongThrowTimerAtRelease` | confirmado | y su ENTITY_ACTION_TIMER llego a 3: ahi suelta la pelota (releaseBallAtFullSpeed). |
| $A1F4 | `releaseBallAtFullSpeed` | incierto | suelta la pelota a toda velocidad y con el arco mas alto: BALL_BOUNCE_PHASE = 0, BALL_OWNER = 0xFF, BALL_SPEED = 255, BALL_TOUCH_COOLDOWN = 5 y sonido del canal 5. |
| $A20B | `kickClassFromJoystick` | confirmado | clasifica la direccion del joystick de la entidad contra la direccion en que mira: A = KICK_CLASS_BY_RELATIVE_DIRECTION[(pedida - actual) / 16], o el indice 8 sin direccion. |
| $A20E | `kickClassFromControlBits` | confirmado | entrada de kickClassFromJoystick con los bits de control ya en A. |
| $A234 | `testBallReachable` | confirmado | con poseedor: si la accion es 1 la pelota va en la mano; si no compara BALL_HEIGHT con la altura del jugador. |
| $A23A | `ballHeightAboveOwner` | confirmado | A = BALL_HEIGHT - ENTITY_HEIGHT; negativa cuenta como 0; con 40 o mas el poseedor la pierde (dropBallOutOfReach). |
| $A246 | `dropBallOutOfReach` | confirmado | BALL_OWNER = 0xFF: la pelota quedo demasiado alta para el poseedor. |
| $A250 | `placeBallAtOwner` | confirmado | ubica la pelota junto al poseedor (carryBall) con A = diferencia de altura; con 12 o mas no se puede patear. |
| $A259 | `clearKickPower` | confirmado | KICK_POWER = 0 (pelota fuera del alcance del pie). |
| $A261 | `testOwnerFire` | confirmado | bit 4 del joystick del poseedor: apretado carga la patada, soltado la dispara si hay carga. |
| $A268 | `testKickChargeStart` | confirmado | al empezar la carga (KICK_POWER en 0) borra KICK_TYPE. |
| $A26E | `clearKickType` | confirmado | KICK_TYPE = 0. |
| $A271 | `testActionAllowsCharge` | confirmado | las acciones 8 a 12 no cargan patada. |
| $A27D | `classifyKickDirection` | confirmado | llama a kickClassFromJoystick para sumar la direccion apretada al tipo de patada. |
| $A284 | `clearKickForwardBit` | confirmado | con direccion hacia atras borra el bit de adelante de KICK_TYPE. |
| $A28C | `accumulateKickPower` | incierto | tramo de la fisica de la pelota: mientras el disparo sigue apretado suma los bits del control al tipo de patada ($929A) y 3 a la potencia ($9299), con tope 28. |
| $A29E | `storeKickPower` | confirmado | guarda KICK_POWER (tope 28). |
| $A2A4 | `testKickCharged` | confirmado | disparo suelto: hay patada si KICK_POWER no es 0. |
| $A2AA | `testPenaltyAtRelease` | confirmado | E = potencia cargada; mira si MATCH_STATE es 0xCC (penal). |
| $A2B2 | `testPenaltyBallPlacedForKick` | incierto | penal: no se patea hasta que BALL_PLACED llegue a 4. |
| $A2B9 | `releaseKick` | confirmado | patea: KICK_POWER vuelve a 0 y la potencia (tope 28) pasa a velocidad. |
| $A2C5 | `kickSpeedFromPower` | confirmado | A = potencia * 4 + 48 + ENTITY_SPEED. |
| $A2D1 | `storeKickSpeed` | confirmado | guarda BALL_SPEED y BALL_TOUCH_COOLDOWN = 5; la accion 1 (pelota en la mano) pasa a 0. |
| $A2DF | `clearBallInHandsAction` | confirmado | ENTITY_ACTION pasa de 1 (pelota en las manos) a 0. |
| $A2E2 | `selectKickHeight` | confirmado | bits 0 y 1 de KICK_TYPE: 1 = solo adelante. |
| $A2EB | `lowKick` | confirmado | patada rasante: no cambia la fase del pique; dispara el sonido del canal 5. |
| $A2F6 | `testBackHeelOption` | incierto | adelante y atras a la vez: lee la opcion $7FE8. |
| $A2FC | `backHeelSpeed` | incierto | velocidad del taco: ENTITY_SPEED - (potencia * 4 + 64). |
| $A310 | `reverseBallForBackHeel` | incierto | velocidad negativa: la niega, invierte BALL_DIRECTION (XOR 0x40) y los bits de costado de KICK_TYPE. |
| $A327 | `testBallAirborneAtKick` | confirmado | patada con altura: si la pelota esta a menos de 12 es una patada (sonido); si esta mas alta cuenta como cabezazo o volea (tipo 4). |
| $A331 | `triggerKickSound` | confirmado | pelota a menos de 12 de altura: sonido del canal 5 y A = tipo de patada. |
| $A337 | `kickLoftIndex` | confirmado | indice del arco: potencia / 2 para el globo, / 8 para la media altura, / 16 para la pelota alta. |
| $A343 | `quarterLoftIndex` | confirmado | indice del arco /= 4. |
| $A347 | `setKickLoft` | confirmado | BALL_BOUNCE_PHASE = KICK_LOFT_BY_POWER[indice]: cuanto mas baja la fase inicial, mas alto el arco. |
| $A351 | `releaseBallAsKicked` | confirmado | BALL_OWNER = 0xC0: suelta y recien pateada. Si el que patea no es un humano la direccion sale de COMPUTER_KICK_DIRECTION. |
| $A35D | `testKickSideBits` | incierto | humano: bits 2 y 3 de KICK_TYPE (costados). Con uno solo de los dos la pelota sale desviada. |
| $A368 | `testSwerveOption` | incierto | un solo costado apretado: E = ese bit; la opcion $7FE0 en 0 no desvia, negativa (0x80) mide contra el joystick. |
| $A372 | `testKickerFrozenForSwerve` | incierto | opcion positiva (0x40): con ENTITY_FROZEN distinto de 0 tambien mide contra el joystick. |
| $A378 | `swerveFullStep` | incierto | desvio fijo: +16 a la derecha (bit 3), -16 a la izquierda. |
| $A383 | `compareSideWithJoystick` | incierto | vuelve a clasificar el joystick (kickClassFromJoystick): se sigue apretando el mismo costado? |
| $A38D | `swerveSmallStep` | incierto | otro costado o ninguno: desvio de +8 o -8. |
| $A396 | `swerveWideStep` | incierto | el mismo costado: desvio de +24 o -24. |
| $A39F | `kickDirectionFromFacing` | confirmado | BALL_DIRECTION = (direccion del jugador + desvio) & 0x78. |
| $A3A6 | `loadComputerKickDirection` | confirmado | A = COMPUTER_KICK_DIRECTION. |
| $A3A9 | `storeBallDirection` | confirmado | guarda BALL_DIRECTION. |
| $A3AC | `testBallTouchCooldown` | confirmado | lee BALL_TOUCH_COOLDOWN (ciclos en que nadie puede tomar la pelota despues de una patada o un toque). |
| $A3B2 | `decrementBallTouchCooldown` | confirmado | BALL_TOUCH_COOLDOWN--. |
| $A3B6 | `testBallOutPending` | confirmado | bit 7 de BALL_OUT: la pelota ya esta marcada como fuera y no se vuelve a examinar. |
| $A3BD | `testPostReboundCooldown` | confirmado | despues de un rebote en un palo se saltea el examen de fuera durante POST_REBOUND_COOLDOWN ciclos. |
| $A3C3 | `decrementPostReboundCooldown` | confirmado | POST_REBOUND_COOLDOWN--. |
| $A3CA | `testBallInsidePitch` | confirmado | la pelota esta en la cancha si BALL_Y esta entre 65 y 165 y su X entre las dos lineas de fondo inclinadas. |
| $A3D6 | `loadBallX` | confirmado | L = BALL_X_LOW; Z = mitad izquierda (BALL_X_HIGH en 0). |
| $A3E0 | `testBallBeyondLeftGoalLine` | confirmado | mitad izquierda: fuera si X <= (189 - Y) / 2. |
| $A3EA | `testBallBeyondRightGoalLine` | confirmado | mitad derecha: fuera si X > 518 + Y / 2. |
| $A3FB | `markBallInPlay` | confirmado | BALL_OUT = 0. |
| $A403 | `testBallOutRecorded` | confirmado | bit 6 de BALL_OUT: la salida ya fue anotada. |
| $A40D | `recordBallOut` | confirmado | anota donde salio la pelota: BALL_OUT_Y, BALL_OUT_X, BALL_OUT_HEIGHT y BALL_OUT = 0xFF. Despues, si va a mas de 16 de velocidad y sale por la zona del arco (Y entre 92 y 131), examina palos y travesano. |
| $A42F | `testBallInGoalMouthBand` | confirmado | Y de salida entre 92 y 131: la franja del arco con sus palos. |
| $A438 | `testCrossbarHeight` | confirmado | altura de salida: 30 o mas pasa por arriba del travesano; 24 a 29 pega en el travesano; menos de 24 mira los palos. |
| $A44B | `testBallRisingAtCrossbarTop` | incierto | altura 28 o 29 (canto de arriba del travesano): subiendo (fase menor que 20) solo pierde velocidad; bajando rebota (reflectBouncePhase). |
| $A452 | `reflectBouncePhase` | confirmado | rebote vertical: BALL_BOUNCE_PHASE = 40 - fase (lo que subia baja y al reves). |
| $A45C | `reflectBallDirection` | confirmado | rebote de frente: BALL_DIRECTION = (0x80 - direccion) & 0x70 (espejo en X). |
| $A467 | `slowBallAfterRebound` | confirmado | BALL_SPEED -= 16 (piso 0). |
| $A470 | `storeBallSpeedAfterRebound` | confirmado | guarda BALL_SPEED. |
| $A475 | `testBallFallingAtCrossbarBottom` | incierto | altura 24 o 25 (canto de abajo): bajando solo pierde velocidad; subiendo rebota. |
| $A47E | `testGoalposts` | confirmado | por debajo del travesano: Y 92 y 127 = canto de un palo (desvia 22 grados), 93-95 y 128-130 = palo de frente (rebota), 96 y 131 = canto interno; 97 a 126 = adentro del arco, no rebota. |
| $A497 | `deflectOffPostOuterSide` | confirmado | desvio de un paso de direccion, sentido segun la mitad de la cancha. |
| $A4A4 | `deflectOffPostInnerSide` | confirmado | desvio de un paso de direccion en el otro sentido. |
| $A4AF | `storeDeflectedDirection` | confirmado | guarda BALL_DIRECTION & 0x70. |
| $A4B4 | `markPostRebound` | confirmado | rebote en el arco: BALL_OUT = 3, POST_REBOUND_COOLDOWN = 3 y sonido del canal 5. |
| $A4BF | `testBallInNet` | confirmado | con MATCH_STATE 3 o mas y sin el bit 7 (gol marcado) la pelota queda encerrada en la red. |
| $A4CA | `clampBallYInsideNet` | confirmado | BALL_Y entre 97 y 126. |
| $A4DB | `storeBallYInsideNet` | confirmado | guarda BALL_Y y carga la X para limitarla al fondo de la red. |
| $A4EA | `clampBallAtLeftNet` | confirmado | red izquierda: X no menor que (168 - Y) / 2. |
| $A4F2 | `storeBallXAtLeftNet` | confirmado | BALL_X_LOW = fondo de la red izquierda. |
| $A4F7 | `clampBallAtRightNet` | confirmado | red derecha: X no mayor que 528 + Y / 2. |
| $A509 | `storeBallXAtRightNet` | incierto | BALL_X = fondo de la red derecha. |
| $A511 | `testNetRoof` | confirmado | con altura 24 o mas y la pelota subiendo, rebota en el techo de la red. |
| $A518 | `testBallRisingUnderNetRoof` | incierto | solo si la pelota sube (fase menor que 20). |
| $A51F | `reflectBounceOffNetRoof` | incierto | BALL_BOUNCE_PHASE = 40 - fase: pasa a bajar. |
| $A527 | `advanceBallBounce` | confirmado | pique de la pelota: BALL_BOUNCE_PHASE avanza (tope 39) y BALL_HEIGHT += HEIGHT_STEPS[fase], piso 0. |
| $A531 | `applyBounceHeightStep` | confirmado | guarda la fase y suma a BALL_HEIGHT el paso de HEIGHT_STEPS. |
| $A545 | `storeBallHeight` | confirmado | guarda BALL_HEIGHT; Z = en el suelo. |
| $A54B | `testBallLanded` | confirmado | en el suelo: si la fase paso de 20 venia bajando. |
| $A552 | `reboundFromGround` | confirmado | nueva fase = 20 - (fase - 20) / 2; si no es 20 hay otro pique. |
| $A55E | `triggerBounceSound` | confirmado | sonido del canal 5 (el pique). |
| $A561 | `testBallRolls` | confirmado | la pelota no gira con MATCH_STATE 3 o 4, ni en manos del arquero (poseedor en estado 10). |
| $A56C | `testBallOwnedForRoll` | confirmado | pelota suelta (BALL_OWNER negativo): gira. |
| $A573 | `testOwnerIsKeeperHolding` | confirmado | IX = poseedor; en el estado 10 (arquero con la pelota) no gira. |
| $A57D | `advanceBallSpin` | confirmado | animacion de rodar: suma a BALL_SPIN_ACCUMULATOR la velocidad (hasta tres acarreos por ciclo); cada acarreo avanza BALL_ROLL_FRAME. |
| $A802 | `carryBall` | confirmado | ubica la pelota junto a su poseedor IX: BALL_X = X del jugador + BALL_CARRY_X_OFFSETS[i], BALL_Y = Y + BALL_CARRY_Y_OFFSETS[i], con i = direccion / 16 (pelota al pie, adelante) u otro indice segun la accion. |
| $A962 | `advanceBallRollFrame` | confirmado | BALL_ROLL_FRAME = (cuadro + 1) mod 3. Conserva A. |
| $AE6C | `testBallContactAllowed` | confirmado | tarea de contacto con la pelota (entrada $AE63 del planificador, periodo 3): solo corre con BALL_TOUCH_COOLDOWN en 0 y con el bit 7 de MATCH_STATE. |
| $AE72 | `beginBallContactScan` | confirmado | IX = entidad 6, contador en $9274. |
| $AE7B | `testEntityIsBallOwner` | confirmado | el poseedor no se examina. |
| $AE88 | `testEntityMayTouchBall` | incierto | descarta al que acaba de soltarla (LAST_TOUCH_IDENTITY con el bit 7 de $92CD), a los que no estan en el estado que pide el saque en curso y a las entidades vacias. |
| $AE8E | `testEntityIsLastToucher` | confirmado | con el bit 7 de KICKER_LOCKOUT: el de LAST_TOUCH_IDENTITY no se examina. |
| $AE96 | `testRestartInProgress` | confirmado | MATCH_STATE & 0x0F distinto de 0: hay una reanudacion. |
| $AE9D | `testEntityIsRestartTaker` | confirmado | en una reanudacion solo toca la pelota la entidad cuyo ENTITY_STATE es ese numero; nadie en las 8 y 11; la 12 (penal) sigue en la prueba de BALL_PLACED. |
| $AEAE | `testPenaltyBallPlacedForTouch` | incierto | penal: solo con BALL_PLACED en 3 o mas. |
| $AEB5 | `testEntityHasNumber` | confirmado | en juego: el numero 0 (el arquero) no pasa por aca. |
| $AEBC | `testBallHeightInReach` | confirmado | la pelota tiene que estar a menos de 27 por encima de la altura del jugador; la diferencia queda en $9276. |
| $AEC6 | `testEntityIsHeading` | incierto | acciones 11 y 12 (en el aire): camino del cabezazo; el resto va al control con el pie. |
| $AED7 | `testAirActionTimer` | confirmado | barrida o jugada a media altura: con ENTITY_ACTION_TIMER menor que 3 (terminando)... |
| $AEDE | `testBallLevelWhileLanding` | confirmado | ...solo cuenta una pelota a menos de 6 de altura sobre el jugador, y como rebote en el cuerpo. |
| $AEE7 | `testActionIsMidHeight` | confirmado | accion 12 (media altura) o 11 (barrida). |
| $AEEE | `testBallLowForSlide` | confirmado | barrida: pelota a menos de 6 de altura y dentro del alcance largo (testBallInLongReach). |
| $AEFA | `slideTackleChallenge` | confirmado | la barrida llega a la pelota: disputa (resolveChallenge) con el azar reducido (CHALLENGE_RANDOM_MASK_OPERAND = 7); si gana el poseedor sigue con ella. |
| $AF04 | `testSlideOnRival` | incierto | gano la barrida: contra un companero no pasa nada. |
| $AF0D | `testSlideFromBehind` | incierto | si el que barre mira igual que la pelota (la misma direccion que el poseedor) tampoco. |
| $AF15 | `randomSlideOutcome` | incierto | 1 de cada 4 (R & 3 = 0) el que barre se queda con la pelota. |
| $AF1B | `knockBallLoose` | incierto | el resto: BALL_OWNER = 0xFF y la pelota sale golpeada (strikeBallSpeed). |
| $AF23 | `testMidHeightWindow` | confirmado | accion 12: pelota entre 13 y 22 de altura y en el alcance largo = golpe; menos de 13 = rebote en el cuerpo; 23 o mas no llega. |
| $AF3D | `deflectBallOffPlayer` | incierto | la pelota rebota en el jugador con direccion al azar hacia atras (randomReboundDirection), queda suelta y suena el canal 5. |
| $AF4E | `strikeBallSpeed` | incierto | golpe: la pelota sale por lo menos a ENTITY_SPEED + 32. |
| $AF5A | `raiseBallSpeedToStrike` | incierto | BALL_SPEED = ENTITY_SPEED + 32. |
| $AF5E | `strikeBallInFacingDirection` | incierto | BALL_DIRECTION = ENTITY_DIRECTION y sigue en triggerTouchSound. |
| $AF6C | `testBallLowEnoughToControl` | confirmado | con la pelota al pie: por debajo de 23 de altura se la puede tomar; mas alta rebota en el cuerpo ($AFF9). |
| $AF79 | `ownerKeepsBall` | confirmado | el poseedor (IY) gano la disputa: IX = IY y se le vuelve a dar la pelota (renueva el enfriamiento). |
| $AF83 | `testTouchCooldownBeforePossession` | confirmado | vuelve a mirar BALL_TOUCH_COOLDOWN antes de dar la pelota; E = enfriamiento nuevo (5 normal, 3 tras una disputa sin poseedor). |
| $AF89 | `giveBallToEntity` | confirmado | posesion: BALL_OWNER = numero de la entidad IX (IX - ENTITIES) y BALL_TOUCH_COOLDOWN = E. |
| $AFA0 | `resetKickForNewOwner` | confirmado | KICK_POWER = 0 salvo con MATCH_STATE 0xCC. |
| $AFA9 | `storeClearedKickPower` | confirmado | KICK_POWER = 0 (fuera del penal). |
| $AFAC | `clearNewOwnerInput` | confirmado | borra $929C, el joystick de la entidad y $92CD. |
| $AFB5 | `recordLastTouch` | confirmado | LAST_TOUCH_IDENTITY = identidad del que toco la pelota (el arbitro la usa para corner o saque de arco). |
| $AFC2 | `testToucherSideAgainstCameraHalf` | incierto | compara el bit 7 de la identidad del que toco (lado de la cancha) con la mitad donde esta la camara. |
| $AFCE | `testToucherOwnsBall` | confirmado | del otro lado: se anota igual si quedo como poseedor... |
| $AFDD | `testToucherActing` | confirmado | ...o si esta en una accion (ENTITY_ACTION distinto de 0). |
| $AFE3 | `storeLastKicker` | confirmado | LAST_KICKER_IDENTITY = identidad del que toco. |
| $AFEA | `nextEntityInContactScan` | confirmado | entidad anterior; al terminar vuelve al planificador. |
| $AFF9 | `testBallComingAtPlayer` | confirmado | pelota alta (23 o mas sobre el jugador): rebota en el cuerpo solo si viene de frente, a menos de 48 de la direccion opuesta a la que mira. |
| $B009 | `reboundDirectionFromJoystick` | confirmado | direccion del rebote = la que pide el joystick del jugador (JOYSTICK_TO_DIRECTION). |
| $B01A | `halveSpeedForRandomRebound` | incierto | sin direccion valida: BALL_SPEED / 2 y direccion al azar hacia atras (randomReboundDirection). |
| $B025 | `storeReboundDirection` | confirmado | guarda BALL_DIRECTION; la velocidad minima del rebote es 32. |
| $B02F | `raiseReboundSpeed` | incierto | BALL_SPEED = 32. |
| $B034 | `testReboundOffHead` | confirmado | con la pelota a 26 o mas sobre el jugador (en la cabeza)... |
| $B03B | `loftReboundFromHead` | incierto | ...BALL_BOUNCE_PHASE = 13: sale hacia arriba. |
| $B040 | `triggerTouchSound` | confirmado | toque: sonido del canal 5 y BALL_TOUCH_COOLDOWN = 3. |
| $B04B | `testBallInLongReach` | incierto | testBallNearEntity con la variante 8 de las tablas (alcance mas largo, para el cabezazo). |
| $B04F | `testBallAtFeet` | confirmado | testBallNearEntity con la variante 0: la pelota esta al pie del jugador IX. |
| $B051 | `testBallNearEntity` | confirmado | carry = la pelota esta junto a la entidad IX: su Y a menos de 6 del punto (Y del jugador + REACH_Y_OFFSETS[variante + direccion / 16]) y su X a menos de 4 de (X + REACH_X_OFFSETS[direccion / 16]). |
| $B09A | `resolveChallenge` | confirmado | disputa entre la entidad IX y el poseedor (IY): carry = gana IX. Sin poseedor sale por el camino de toma con enfriamiento 3. |
| $BA49 | `resetBallToCentre` | confirmado | pone la pelota en el centro: X = 306, altura 0, velocidad 0, fase de pique 20; CAMERA_LEAD = 0xC0, CAMERA_TARGET_X = 246, PITCH_TOP_LIMIT = 0 y BALL_OUT = 0. BALL_Y = 111 (el punto central) o 0 en un caso del segundo tiempo. |
| $BBA8 | `randomReboundDirection` | confirmado | A = direccion de rebote al azar: la opuesta a BALL_DIRECTION mas un desvio de -16 a +24 sacado del registro R. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $925D | `BALL_ROLL_FRAME` | celda | confirmado | cuadro de la animacion de rodar (0 a 2). |
| $9296 | `BALL_OWNER` | celda | confirmado | ---- Constantes de la fase 4c/4d: pelota, jugadores y equipos ---- $9296: poseedor de la pelota: 0 a 6 = entidad que la lleva; bit 7 = suelta (0xFF nadie, 0xC0 recien pateada). En r4: 107 tomas ($AF9B 99, saque $B891 6, arquero $BC35 2) y 74 patadas ($A353). |
| $9299 | `KICK_POWER` | celda | confirmado | potencia de la patada que se esta cargando: +3 por ciclo con el disparo apretado, tope 28; 0 = sin carga. |
| $929A | `KICK_TYPE` | celda | confirmado | tipo de la patada en carga, bits acumulados de kickClassFromJoystick: bit 0 adelante, bit 1 atras, bit 2 izquierda, bit 3 derecha (relativos a donde mira el jugador). Tambien lo escribe la computadora ($D2B2: 0, 1 o 2). |
| $929E | `BALL_TOUCH_COOLDOWN` | celda | confirmado | ciclos de fisica en que nadie puede tomar la pelota (5 tras una patada o una toma, 3 tras un toque); la ISR lo descuenta. |
| $92A8 | `BALL_OUT` | celda | confirmado | pelota fuera de la cancha: 0 adentro, 0xFF salio (posicion anotada), 0x7F salida ya atendida por el arbitro, 3 reboto en un palo. |
| $92A9 | `BALL_OUT_X` | celda | confirmado | $92A9, $92AA: X de la pelota cuando salio. |
| $92AB | `BALL_OUT_Y` | celda | confirmado | Y de la pelota cuando salio. |
| $92AC | `BALL_OUT_HEIGHT` | celda | confirmado | altura de la pelota cuando salio (contra el travesano: 24 a 29). |
| $92AD | `LAST_KICKER_IDENTITY` | celda | incierto | identidad del ultimo que pateo la pelota: es el goleador del cartel y de PLAYER_GOALS. INCIERTO: la diferencia exacta con LAST_TOUCH_IDENTITY, que el arbitro invierte al dar una reanudacion. |
| $92C8 | `LAST_TOUCH_IDENTITY` | celda | confirmado | identidad (equipo y numero) del ultimo jugador que toco la pelota. |
| $92CD | `KICKER_LOCKOUT` | celda | confirmado | bit 7 = el ultimo que toco la pelota (LAST_TOUCH_IDENTITY) no puede volver a tomarla ni ser elegido para ir a buscarla. |
| $92D5 | `POST_REBOUND_COOLDOWN` | celda | confirmado | ciclos sin examinar si la pelota salio, despues de un rebote en el arco. |
| $92E8 | `BALL_Y` | celda | confirmado | Y de la pelota en pantalla (ENTITY_Y de la entidad 7). La cancha va de 65 a 165; el arco de 97 a 126. |
| $92F0 | `BALL_X_LOW` | celda | confirmado | byte bajo de la X de la pelota (ENTITY_X_LOW de la entidad 7). |
| $92F8 | `BALL_X_HIGH` | celda | confirmado | byte alto de la X de la pelota; 0 = mitad izquierda. |
| $9310 | `BALL_DIRECTION` | celda | confirmado | direccion de la pelota, 16 valores (pasos de 8): 0x00 arriba, 0x20 derecha, 0x40 abajo, 0x60 izquierda. |
| $932D | `BALL_SPEED` | celda | confirmado | velocidad de la pelota, 0 a 255; suelta pierde 1 o 2 por ciclo. |
| $934C | `BALL_SPIN_ACCUMULATOR` | celda | confirmado | acumulador de la animacion de rodar. |
| $937E | `BALL_HEIGHT` | celda | confirmado | altura de la pelota sobre el suelo en pixeles (0 a 50 en r4). |
| $9386 | `BALL_BOUNCE_PHASE` | celda | confirmado | fase del pique, indice en HEIGHT_STEPS: 0 a 19 sube, 20 es el punto mas alto o el reposo, 21 a 39 baja. |
| $A22B | `KICK_CLASS_BY_RELATIVE_DIRECTION` | celda | confirmado | 9 bytes (1, 9, 8, 10, 2, 6, 4, 5, 0): bits adelante / atras / izquierda / derecha por direccion relativa. |
| $A8C3 | `BALL_CARRY_X_OFFSETS` | celda | confirmado | desplazamiento en X de la pelota respecto de su poseedor, por direccion o accion. |
| $A8E8 | `BALL_CARRY_Y_OFFSETS` | celda | confirmado | lo mismo en Y. |
| $A929 | `KICK_LOFT_BY_POWER` | celda | confirmado | 16 bytes, fase inicial del pique segun la potencia (18 la mas floja, 0 la mas fuerte). |
| $AB31 | `HEIGHT_STEPS` | celda | confirmado | 40 pasos de altura con signo: la curva de salto de los jugadores (desde $AB32) y de pique de la pelota. |
| $B066 | `REACH_VARIANT_OPERAND` | celda | confirmado | operando de ADD A,n en testBallNearEntity: variante de las tablas de alcance (0 pie, 8 largo, 16 cuerpo). |
| $B0C9 | `CHALLENGE_RANDOM_MASK_OPERAND` | celda | confirmado | operando de AND n en resolveChallenge: mascara del azar del poseedor, 15 normal y 7 en una barrida (codigo automodificado). |
| $FC00 | `REACH_Y_OFFSETS` | celda | confirmado | 3 variantes de 8 bytes: desplazamiento en Y del punto de contacto con la pelota, por direccion del jugador. |
| $FC18 | `REACH_X_OFFSETS` | celda | confirmado | 8 bytes con signo: desplazamiento en X del punto de contacto, por direccion. |

## Planificador

6 metodos (0 inciertos), 4 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $93CB | `matchMainLoop` | confirmado | el partido entero visto desde el bucle principal: DI, enterMatch (pantalla y variables), EI y el planificador de 8 tareas ($94AA), que no vuelve hasta leaveMatch. |
| $94AD | `testQuitRequested` | confirmado | planificador, en cada vuelta: con QUIT_REQUESTED distinto de 0 (tecla T, la lee la ISR) sale por leaveMatch con E = 0xFF. |
| $94B3 | `selectNextTask` | confirmado | planificador: CURRENT_TASK = (CURRENT_TASK + 1) & 7; BC = indice * 2. Con PAUSE_STATE distinto de 0 no mira periodos: todas las tareas corren en cada vuelta. |
| $94C6 | `testTaskPeriodElapsed` | confirmado | planificador: si TICKS - ultimo tick de la tarea es menor que su periodo, pasa a la tarea siguiente. |
| $94D2 | `stampTaskRun` | confirmado | planificador: ultimo tick de la tarea += periodo. |
| $94D6 | `loadTaskAddress` | confirmado | planificador: HL = TASK_ADDRESSES[tarea]; el JP (HL) que sigue entra a la tarea, que termina con JP $94AA. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9276 | `SCRATCH_VALUE` | celda | confirmado | ---- Fase 4g: celdas de trabajo y operandos automodificados que faltaban ---- $9276: celda de trabajo general de 1 u 8 bytes: la diferencia de altura entre la pelota y el jugador en la tarea de contacto, la copia de las 8 Y en la tarea del orden de dibujo, y otros usos sueltos del menu y de la IA. |
| $9295 | `CURRENT_TASK` | celda | confirmado | tarea del planificador en curso, 0 a 7. |
| $94DF | `TASK_TIMING` | celda | confirmado | 8 pares (ultimo tick, periodo) del planificador; periodos 12, 3, 3, 12, 9, 3, 0, 6. |
| $94EF | `TASK_ADDRESSES` | celda | confirmado | 8 direcciones de tarea: $AB5A, $AE63, $B0E8, $C25E, $DE30, $ABBC, $B3C4, $BF2B. |

## Plantel

62 metodos (5 inciertos), 19 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $6256 | `locateTeamListEntry` | confirmado | menu: HL = registro de TEAM_LIST del equipo SELECTED_TEAM (16 bytes por equipo; el 15 que carga en BC no se usa); sigue en teamRecordByte. |
| $6DBC | `copySquadsToMatch` | confirmado | menu, al armar el partido: prepara PLAYER_RECORDS y PLAYER_ENERGY_HIGH de los dos equipos elegidos (registros desde $7E80 y $7F0F, energia desde $7FB4 y $7FBF) con la rutina $6DCF. |
| $9447 | `selectEnergyDrain` | confirmado | con cansancio activado (OPTION_INDIVIDUAL_SKILLS distinto de 0): busca OPTION_HALF_LENGTH en la tabla $94FF-$950F para elegir el descuento de energia. |
| $944D | `scanHalfLengthTable` | confirmado | bucle: retrocede en la tabla de duraciones (HL) y en la de descuentos (DE, de a 2) hasta la primera duracion que no supera la elegida. |
| $9453 | `storeEnergyDrain` | confirmado | ENERGY_DRAIN = la palabra elegida; despues, con A distinto de 0 (reanudar) saltea el reinicio de variables. |
| $ABC3 | `beginRosterScan` | confirmado | tarea del plantel (entrada $ABBC del planificador, periodo 3): recorre las 7 entidades buscando una que se pueda reciclar. |
| $ABC9 | `testEntityRecyclable` | confirmado | reciclable = sin control humano (ENTITY_CONTROL & 0xC0 = 0), estado menor que 5 o con bit 7, y fuera de la camara. |
| $ABD0 | `testRecyclableState` | confirmado | reciclable: ENTITY_STATE menor que 5 o con el bit 7. |
| $ABDB | `testRecyclableOffCamera` | confirmado | y fuera de la camara (testEntityOutsideCamera): sigue en testTeamsEntering. |
| $ABE5 | `testCameraNearGoalEnd` | confirmado | ATTACKING_SIDE = mitad de la cancha donde esta la camara; solo con la camara cerca de un fondo (X menor que 40 o desde 462) sigue al balance de equipos. |
| $ABF9 | `testCameraNearRightEnd` | confirmado | CAMERA_X de 462 en adelante: cerca del fondo derecho. |
| $AC03 | `countTeamsOnScreen` | confirmado | camara cerca de un fondo: cuenta por equipo cuantas de las 7 entidades hay (TEAM_COUNTS + 0 y + 1) y cuantas de ellas son reciclables (+ 2 y + 3: fuera de camara, estado libre, sin humano). |
| $AC14 | `countEntityTeam` | confirmado | bucle de countTeamsOnScreen. |
| $AC26 | `countTeamEntity` | confirmado | TEAM_COUNTS[equipo]++ y mira el estado de la entidad. |
| $AC34 | `testCountedEntityOffCamera` | confirmado | fuera de la camara... |
| $AC39 | `testCountedEntityNotHuman` | confirmado | ...y sin mando... |
| $AC40 | `countTeamSpareEntity` | confirmado | ...TEAM_COUNTS[equipo + 2]++: entidades de ese equipo que se pueden reasignar. |
| $AC47 | `chooseTeamToReinforce` | incierto | C = -1, 0 o 1 segun los conteos: que equipo necesita una entidad mas cerca del arco. |
| $AC56 | `testSecondTeamHasSpare` | incierto | el segundo equipo ya tiene 4 o mas: se le saca una si tiene reasignables (C = -1). |
| $AC5C | `testFirstTeamHasSpare` | confirmado | C = 0: se le saca una al primer equipo si tiene reasignables. |
| $AC63 | `fallBackToSecondTeamSpare` | incierto | si no, C = -1 con reasignables del segundo equipo, o C = 1. |
| $AC6C | `findEntityToReassign` | confirmado | bucle: busca una entidad sin humano, del equipo que sobra y fuera de camara. |
| $AC73 | `testCandidateTeamMatchesChoice` | confirmado | compara el equipo de la entidad (identidad XOR ATTACKING_SIDE) con el signo de C. |
| $AC8A | `testReassignCandidateOffCamera` | incierto | la candidata tiene que estar fuera de la camara. |
| $AC96 | `reassignToAttackingSide` | confirmado | la reasigna (assignPlayerToEntity) con A = ATTACKING_SIDE. |
| $AC9C | `testTeamsEntering` | confirmado | hay una entidad reciclable: con MATCH_STATE 0 (antes del saque inicial) los jugadores entran a la cancha de a uno. |
| $ACA2 | `testEntryInterval` | confirmado | entra un jugador cada 30 ticks (ENTRY_LAST_TICK). |
| $ACAE | `findPlayerNotEntered` | confirmado | busca en PLAYERS_ENTERED el primero de los 22 que todavia vale 0. |
| $ACBD | `nextPlayerNotEntered` | confirmado | siguiente de los 22 de PLAYERS_ENTERED. |
| $ACC6 | `sendPlayerOntoPitch` | confirmado | lo marca (0xFF) y le da la entidad: identidad = indice / 2 con el equipo en el bit 7 (indice = numero * 2 + equipo), X = 306, Y = 25 (arriba de la cancha), direccion 0x40 y joystick abajo, velocidad 112: entra caminando. |
| $ACE7 | `testEntityBelongsToZone` | confirmado | en juego: llama a classifyCameraZone; si el jugador de la entidad no corresponde a la zona visible se le busca reemplazo. |
| $ACEC | `testInPlayForNumber7` | confirmado | la entidad corresponde a la zona: solo con el bit 7 de MATCH_STATE (en juego) sigue la prueba del numero 7. |
| $ACF2 | `testEntityIsForward` | confirmado | numero 8 o mas (delantero). |
| $ACFE | `testMidfieldZone` | confirmado | y CAMERA_ZONE = 2 (el medio). |
| $AD05 | `beginSearchForNumber7` | confirmado | busca en las 7 entidades al numero 7 del lado ATTACKING_SIDE. |
| $AD10 | `testNumber7OnScreen` | confirmado | si ya esta en pantalla no hace nada. |
| $AD15 | `nextEntityInNumber7Search` | confirmado | entidad anterior; si no aparecio, la entidad del delantero pasa a ser el 7 (assignPlayerToEntity). |
| $AD21 | `randomStartNumber` | confirmado | A = R & 3: por cual numero del rango de la zona se empieza. |
| $AD27 | `pickPlayerNumberForZone` | confirmado | elige un numero de jugador del rango de la zona (ZONE_NUMBER_RANGES), empezando por uno al azar (R & 3). |
| $AD38 | `nextNumberInZone` | confirmado | numero siguiente del rango (mod 4) hasta volver al primero. |
| $AD40 | `switchZoneToOtherTeam` | confirmado | no quedan numeros libres de ese equipo: prueba con el otro equipo y la zona espejada (4 - zona). |
| $AD54 | `testNumberAlreadyOnScreen` | confirmado | descarta el numero si alguna de las 7 entidades ya tiene esa identidad. |
| $AD62 | `compareIdentityOnScreen` | confirmado | la identidad buscada ya esta en la entidad IX. |
| $AD67 | `nextEntityInIdentityScan` | confirmado | entidad anterior (7 en total). |
| $AD6C | `assignPlayerToEntity` | confirmado | ENTITY_IDENTITY = A y carga su posicion de formacion (loadFormationPosition). Si cae dentro de la ventana de la camara se la corre al borde, para que el jugador aparezca desde afuera. |
| $AD7E | `testFormationRightOfCamera` | confirmado | posicion de formacion a 112 o mas de CAMERA_X: queda a la derecha de la ventana y sirve como esta. |
| $AD87 | `testFormationInLeftHalfOfWindow` | confirmado | cae dentro de la ventana: no puede aparecer a la vista; a menos de 55 prueba primero el borde izquierdo. |
| $AD8F | `testLeftEdgeInsidePitch` | confirmado | el borde izquierdo de la camara esta dentro de la cancha (CAMERA_X + Y / 2 de 97 en adelante). |
| $ADA1 | `placeAtLeftCameraEdge` | confirmado | POSITION_B.x = CAMERA_X. |
| $ADA9 | `testRightEdgeInsidePitch` | confirmado | el borde derecho esta dentro de la cancha (CAMERA_X hasta 423 + Y / 2). |
| $ADBD | `placeAtRightCameraEdge` | confirmado | POSITION_B.x = CAMERA_X + 112. |
| $ADC7 | `placeEntityAtFormationPosition` | confirmado | copia POSITION_B a la entidad, la deja quieta (joystick, velocidad, temporizador y accion en 0) y recalcula su cansancio (refreshEntityFitness). |
| $ADF0 | `classifyCameraZone` | confirmado | CAMERA_ZONE = zona de la cancha donde esta la camara (0 a 4 por CAMERA_ZONE_LIMITS: 109, 187, 305, 383), espejada para el equipo del bit 7; ATTACKING_SIDE = equipo de la entidad IY. Z = el numero del jugador esta en el rango de la zona. |
| $B641 | `loadFormationPosition` | incierto | deja en POSITION_B la posicion de formacion del jugador de la entidad IY: Y = FORMATION_Y[numero], X = FORMATION_X[numero] (16 bits; 22 bytes mas adelante para el equipo del bit 7). |
| $B7A9 | `markAllPlayersEntered` | confirmado | PLAYERS_ENTERED = 0xFF para los 22 y vuelve al planificador. |
| $B93D | `clearPlayersEntered` | confirmado | PLAYERS_ENTERED = 0 para los 22: en el segundo tiempo los equipos vuelven a entrar. |
| $BAEA | `refreshEntityFitness` | confirmado | calcula las tres cualidades de la entidad IY a partir de la energia de su jugador y de su byte de habilidad: ENTITY_ACCELERATION, ENTITY_TACKLE y ENTITY_SPEED_BANK. |
| $BB2A | `locatePlayerRecord` | confirmado | HL = PLAYER_RECORDS + 13 * indice, con indice = numero del jugador para el equipo de $9283 y numero + 11 para el otro (A = identidad). |
| $BB45 | `nextFitnessStep` | confirmado | toma los 2 bits siguientes del byte de habilidad (C), les suma el escalon de cansancio (B), tope 5, y devuelve A = $BB6D[escalon]. |
| $BB79 | `drainPlayerEnergy` | confirmado | resta ENERGY_DRAIN a la energia de 16 bits del jugador de identidad A (byte alto en PLAYER_ENERGY_HIGH + indice, bajo en PLAYER_ENERGY_LOW + indice), piso 0. Conserva A. |
| $BF11 | `drainAllPlayersEveryHalfMinute` | confirmado | cuando CLOCK_SECONDS vale 0 o 30 descuenta energia a los 22 jugadores (numeros 10 a 0 de los dos equipos). |
| $C410 | `incrementPlayerGoals` | confirmado | INC del byte de PLAYER_GOALS. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $7602 | `TEAM_LIST` | celda | confirmado | lista de los 8 equipos, registros de 16 bytes: nombre de 12 letras empaquetado en 8 bytes (ENGLAND, SCOTLAND, WEST GERMANY, SPAIN, ITALY...) y 8 bytes de la tabla de la liga (ver updateLeagueTable). Los 0xD0 bytes por equipo del informe de octubre son los planteles (SQUADS). |
| $7D80 | `MATCH_TEAM_NAMES` | celda | confirmado | nombres de los dos equipos del partido, 15 caracteres cada uno (los copia el menu). |
| $7E80 | `PLAYER_RECORDS` | celda | incierto | plantel, 22 registros de 13 bytes (11 por equipo): 12 caracteres de nombre y un byte de habilidad (bits 2-3 aceleracion, 4-5 disputa, 6-7 velocidad; mas alto = peor). El registro 0 de cada equipo lleva el nombre del equipo. INCIERTO: los bits 0-1. |
| $7F9E | `PLAYER_GOALS` | celda | confirmado | 22 bytes, goles de cada jugador en este partido. |
| $7FB4 | `PLAYER_ENERGY_HIGH` | celda | confirmado | 22 bytes altos de la energia de cada jugador (99 al empezar; umbrales de cansancio 75, 50, 30, 15). |
| $925A | `ENERGY_DRAIN` | celda | incierto | cuanto se descuenta de la energia de un jugador en cada evento (16 bits). INCIERTO: sale de la tabla $9510 segun una opcion del menu (pista del informe). |
| $9272 | `ATTACKING_SIDE` | celda | incierto | bit 7 = equipo en estudio (el de la entidad o el de la mitad donde esta la camara). INCIERTO: el nombre; el informe lo llama equipo que ataca. |
| $9273 | `CAMERA_ZONE` | celda | confirmado | zona de la cancha (0 a 4) donde esta la camara, vista desde el equipo en estudio. |
| $9283 | `FIRST_TEAM_SIDE` | celda | incierto | bit de equipo (bit 7 de la identidad) que corresponde al primer equipo de PLAYER_RECORDS; cambia en el entretiempo (0 -> 0x80 en el cuadro 19675 de r4): el bit 7 de la identidad es el lado de la cancha, no el equipo. INCIERTO: el nombre. |
| $92A2 | `ENTRY_LAST_TICK` | celda | confirmado | valor de TICKS cuando entro el ultimo jugador a la cancha. |
| $92AE | `PLAYERS_ENTERED` | celda | confirmado | $92AE-$92C3: 22 bytes, uno por jugador (indice = numero * 2 + equipo): 0 = fuera de la cancha (todavia no entro, o ya salio en el entretiempo), 0xFF = adentro. |
| $92C6 | `ROSTER_FROZEN` | celda | confirmado | con bit 7 la tarea del plantel no recicla entidades: 0x80 durante el salto de la entrada con Space, 0xFF en el fin del tiempo y mientras festeja el goleador. |
| $92D6 | `TEAM_COUNTS` | celda | confirmado | $92D6-$92D9: entidades por equipo en pantalla (2 bytes) y cuantas de ellas son reciclables (2 bytes). |
| $9510 | `ENERGY_DRAIN_TABLE` | celda | confirmado | 16 palabras de descuento de energia, una por duracion de la tabla $94FF, mas un 0 final en $9532 para "sin cansancio". |
| $AE4F | `ZONE_NUMBER_RANGES` | celda | confirmado | 5 pares (desde, hasta): numeros de jugador que corresponden a cada zona de la cancha. |
| $AE59 | `CAMERA_ZONE_LIMITS` | celda | confirmado | 5 palabras: limite derecho de cada zona en X de camara (109, 187, 305, 383, 4000). |
| $FCC0 | `FORMATION_Y` | celda | confirmado | 11 bytes, Y de formacion por numero de jugador. |
| $FCCB | `FORMATION_X` | celda | confirmado | X de formacion, 11 palabras por equipo (22 bytes cada uno). |
| $FFB4 | `PLAYER_ENERGY_LOW` | celda | confirmado | 22 bytes bajos de la energia. |

## Reanudacion

42 metodos (7 inciertos), 7 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $C911 | `testInsideAreaDuringKeeperRestart` | confirmado | saque de arco o arquero con la pelota: mira si el jugador esta dentro del area (testInsidePenaltyArea). |
| $C916 | `walkOutOfArea` | confirmado | dentro del area: camina 3 unidades hacia afuera por vez. |
| $C91D | `stepOutTowardRight` | confirmado | en el fondo izquierdo, hacia la derecha. |
| $C922 | `stepOutTowardLeft` | incierto | en el fondo derecho, hacia la izquierda. |
| $C925 | `storeWalkOutTarget` | confirmado | guarda el destino y toma el mando del humano (takeOverHumanEntity). |
| $C944 | `takeOverHumanEntity` | incierto | si es de un humano, ENTITY_FROZEN = 0x80: el humano pierde el mando mientras la IA lo aparta (la ISR deja de copiarle los controles y su indicador parpadea). |
| $C94C | `keepDistanceFromRestartBall` | confirmado | reanudacion del rival: a menos de 65 de la pelota se aleja de ella (direccion contraria; cerca de los bordes, de costado) y la IA toma el mando si es un humano. |
| $C9B2 | `steerKeepingHeading` | confirmado | WORK_DIRECTION = hacia donde mira y conduce sin recalcular el destino. |
| $C9FC | `testThrowInTakerOwnsBall` | confirmado | estado 5: el que saca el lateral ya tiene la pelota. |
| $CA03 | `runToBallForRestart` | confirmado | todavia no tiene la pelota: corre hacia la pelota (entidad 7). |
| $CA0B | `testThrowInStance` | confirmado | lateral (ENTITY_STATE 5), ya con la pelota: si todavia no la levanto tiene que llegar al punto de salida. |
| $CA11 | `walkToRestartSpot` | confirmado | testAtRestartSpot; si falta, sigue caminando. |
| $CA19 | `aimThrowIn` | confirmado | lateral: gira hacia adentro de la cancha (direccion 0x40 desde arriba, 0 desde abajo), elige a quien tirarle ($CDF9, $CAF0: direccion y potencia de la computadora) y cuando mira bien levanta la pelota (accion 1). |
| $CA2B | `clampThrowInDirection` | confirmado | ajusta la direccion del saque de lateral al cuadrante (clampRestartKickDirection) y mira si ya puede sacar. |
| $CA41 | `testFacingRestartDirection` | confirmado | compara la direccion del jugador con la del saque. |
| $CA4B | `raiseBallForThrow` | confirmado | ENTITY_ACTION = 1 (pelota en alto) y espera RESTART_KICK_READY. |
| $CA57 | `loadRestartKick` | confirmado | KICK_TYPE = A (0 lateral y tiro libre, 2 corner) y KICK_POWER = COMPUTER_KICK_POWER. |
| $CA60 | `resumePlay` | confirmado | la reanudacion se ejecuto: BALL_OUT pasa a 0x7F (o 0), MATCH_STATE = 0xC0, temporizador en 0, ENTITY_STATE = 0 y BALL_TOUCH_COOLDOWN = 5. |
| $CA87 | `testCornerTakerOwnsBall` | confirmado | corner (ENTITY_STATE 6): sin la pelota corre a buscarla. |
| $CA97 | `testCornerTakerAtSpot` | confirmado | con la pelota: tiene que llegar a la esquina. |
| $CA9D | `startCornerAim` | confirmado | en la esquina: MATCH_STATE = 0xC7 y ENTITY_STATE = 7; gira hacia CORNER_AIM_DIRECTION. |
| $CAA9 | `testFacingCornerAim` | confirmado | estado 7: gira hasta mirar hacia CORNER_AIM_DIRECTION. |
| $CAB5 | `testCornerKickReady` | confirmado | ya apunta: espera RESTART_KICK_READY. |
| $CABE | `kickCorner` | confirmado | elige destino y potencia ($CDF9, $CAF0, $D422) y patea de globo (KICK_TYPE 2). |
| $CAC7 | `clampCornerDirection` | confirmado | ajusta la direccion del corner al cuadrante y patea de globo (KICK_TYPE 2). |
| $CAD5 | `testRestartKickReady` | confirmado | RESTART_KICK_READY: si es 0 lo decide: un humano del equipo que saca aprieta el disparo (testHumanFiresRestart) o, si no hay, pasa una espera al azar (testRandomDelayElapsed). |
| $CAF0 | `chooseRestartKick` | incierto | COMPUTER_KICK_DIRECTION y COMPUTER_KICK_POWER para el pase de la reanudacion. |
| $CBFA | `testKeeperBusy` | confirmado | ENTITY_STATE 8 (colocar la pelota): el arquero con una accion en curso sigue con su rutina normal. |
| $CC03 | `testPlacementTimer` | confirmado | con el temporizador andando espera 100 ticks antes de colocar la pelota. |
| $CC09 | `waitBeforePlacingBall` | confirmado | testTimerElapsed con 100. |
| $CC10 | `holdPositionWhileWaiting` | confirmado | mientras tanto el jugador se queda donde esta. |
| $CC1A | `placeBallAtRestartSpot` | incierto | pone la pelota en el punto anotado (BALL_Y, BALL_X = BALL_OUT_Y, BALL_OUT_X), quieta, y BALL_PLACED++. |
| $CC43 | `startGoalKickRunUp` | incierto | saque de arco: CAMERA_LEAD = lado del que saca, BALL_OUT atendida, y el arquero va hasta la pelota. |
| $CC62 | `startGoalKick` | incierto | MATCH_STATE = 0xC9 y ENTITY_STATE = 9: el arquero patea; cuando la pelota se mueve, resumePlay. |
| $CC6E | `runToBallForGoalKick` | incierto | estado 9: corre a la pelota; cuando la pelota se mueve, resumePlay. |
| $CDF9 | `aimAtHumanTeammateOrLeader` | confirmado | POSITION_B = un companero manejado por un humano si hay; si no, el lider (POSSESSION_LEADER). Es a quien apuntan los saques. |
| $D3AE | `testRandomDelayElapsed` | confirmado | espera al azar: la primera vez guarda en $92CB un valor de R entre 75 y 229 y arranca el temporizador; carry = ya pasaron esos ticks. |
| $D3CD | `restartQuadrant` | confirmado | DE = 0 a 3: bit 1 = lado del ultimo toque, bit 0 = mitad de abajo (BALL_OUT_Y 114 o mas). Indice de las tablas de reanudacion. |
| $D3E0 | `testAtRestartSpot` | confirmado | POSITION_B = punto de la reanudacion; Z = la entidad IY esta casi quieta y justo ahi. |
| $D422 | `clampRestartKickDirection` | confirmado | si COMPUTER_KICK_DIRECTION cae en el rango prohibido de la fila E o E + 1 (KICK_DIRECTION_MIN / MAX), la reemplaza por KICK_DIRECTION_REPLACEMENT: el saque no sale hacia afuera de la cancha. |
| $D42B | `clampKickDirectionByRow` | confirmado | una fila de las tablas. |
| $D6B8 | `testHumanFiresRestart` | confirmado | busca un humano del equipo que saca con el disparo apretado solo (sin direccion); Z = lo hay, y le borra el joystick. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $929D | `CORNER_AIM_DIRECTION` | celda | confirmado | direccion hacia la que tiene que mirar el que saca el corner. |
| $92CB | `RANDOM_DELAY` | celda | confirmado | espera al azar (75 a 229 ticks) de testRandomDelayElapsed. |
| $92D0 | `RESTART_KICK_READY` | celda | confirmado | 1 = el que saca ya puede soltar la pelota (un humano apreto el disparo o paso la espera al azar). |
| $92D1 | `BALL_PLACED` | celda | incierto | cuenta de veces que se coloco la pelota para la reanudacion en curso; 0 = todavia no. INCIERTO: el uso del bit 7 en el festejo ($D178). |
| $D447 | `KICK_DIRECTION_MIN` | celda | confirmado | 12 limites inferiores de direccion prohibida para un saque, por cuadrante. |
| $D453 | `KICK_DIRECTION_MAX` | celda | confirmado | 12 limites superiores. |
| $D45F | `KICK_DIRECTION_REPLACEMENT` | celda | confirmado | 12 direcciones de reemplazo. |

## Sonido

11 metodos (2 inciertos), 5 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $954F | `playSoundEffects` | incierto | sonido del partido, una pasada por interrupcion: descuenta los 6 canales activos de SOUND_CHANNELS y hace sonar SOLO el primero activo (el de indice mas bajo gana). |
| $95DA | `soundRhythmGate` | incierto | compuerta ritmica de los canales 3 y 4: con D = contador del canal devuelve C (acarreo) = suena en este tick. |
| $95F4 | `loadTableWord` | confirmado | HL = palabra de 16 bits en HL + 2*A (indexa una tabla de punteros). |
| $95FD | `addAToHL` | confirmado | HL = HL + A (suma de 8 bits a 16 sin tocar otros registros). |
| $9603 | `stepNoiseGenerator` | confirmado | generador de ruido: registro de desplazamiento de 32 bits en NOISE_LFSR ($961B-$961E); la realimentacion sale de los bits 3 y 6 de $961B. Deja en el acarreo el bit que sale. |
| $961F | `toggleSpeaker` | confirmado | saca SPEAKER_STATE por el puerto 0xFE y le invierte el bit 4: medio periodo de un tono. |
| $962A | `outputNoiseBit` | confirmado | pone el parlante segun el acarreo (C = bit 4 en 1, NC = en 0) y lo saca por el puerto 0xFE: un bit de ruido. |
| $9638 | `delayLoop` | confirmado | espera activa: cuenta BC hasta 0 (el retardo entre dos medios periodos de un tono). |
| $99C0 | `beginSoundTriggerScan` | confirmado | tramo de la ISR (mitad de dibujo), entra en $99D6: prepara el paso de SOUND_TRIGGERS a SOUND_CHANNELS. El bucle que sigue ($99DE/$99E4) copia, por cada disparador distinto de 0, la duracion inicial del canal a su contador y borra el disparador. |
| $99DE | `testSoundTrigger` | confirmado | por canal (6): lee SOUND_TRIGGERS[i] y el primer byte del canal en SOUND_CHANNELS. |
| $99E4 | `restartSoundChannel` | confirmado | hay disparo: copia el primer byte del canal al segundo (el efecto vuelve a empezar) y borra el disparo. |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9247 | `SPEAKER_STATE` | celda | confirmado | ---- Constantes de la fase 4a/4b: pantalla y sonido ---- $9247: ultimo valor sacado por el puerto 0xFE; el bit 4 es el parlante. |
| $92DB | `SOUND_TRIGGERS` | celda | incierto | $92DB-$92E0: 6 disparadores de sonido, uno por canal: el juego escribe un valor distinto de 0 y la ISR arranca el canal y lo borra. Escritores en r4: canal 0 (tono corto) $B82C, $B9DF, $C585; canal 1 (tono con trino, 50 ticks) $B99F; canal 2 (rafaga de ruido) $BA2B, $D17E; canal 3 (tono con ritmo) $B72A; canal 4 (ruido con ritmo) $B725; canal 5 (golpe) $A2ED, $A333, $A55E, $B042 (la fisica de la pelota). Corridas en r4: $B82C 28 (tambien reinicia el segundo del reloj: reanudacion del juego), $B9DF 4 (junto al incremento de SCORE + 1: gol), $B99F 1 (cuadro 19625, justo antes de salir del partido), $BA2B 44, $D17E 294 (cuadros 14291-16899), $B725 6 (la primera en el cuadro 7999, el arranque del partido). INCIERTO: el evento de cada canal; por esos datos y la forma serian 0 = silbato, 1 = silbato largo del final, 2 = tribuna, 3 y 4 = canto y palmas, 5 = pique o patada de la pelota. |
| $9572 | `SOUND_HANDLERS` | celda | confirmado | tabla de 6 punteros, el generador de cada canal ($958A, $958F, $95AC, $95B3, $95BC, $95A3). |
| $957E | `SOUND_CHANNELS` | celda | confirmado | 6 canales de 2 bytes (duracion inicial en ticks, contador en curso). Duraciones: 14, 50, 75, 119, 119, 3. |
| $961B | `NOISE_LFSR` | celda | confirmado | $961B-$961E: registro de 32 bits del generador de ruido. |

## Sprite

46 metodos (3 inciertos), 14 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $9667 | `prerenderEntities2To0` | confirmado | tramo de la ISR (mitad de dibujo): pone en 0 PRERENDER_ROWS y pre-renderiza los sprites de las entidades 2, 1 y 0 (IY = $935D, A = 3). Las otras cuatro (6 a 3) se hacen en la mitad de fisica. |
| $9680 | `burnEqualizerCycle` | confirmado | tramo de la ISR: una vuelta del igualador de tiempo (RLC (HL); RRC (HL) no cambia nada, solo gasta ciclos). |
| $98AB | `beginSpriteLoop` | confirmado | tramo de la ISR, entra en $9908: empieza el volcado de los 8 sprites, SPRITE_LOOP_COUNTER = 7. |
| $990D | `selectSpriteInDrawOrder` | confirmado | toma la entidad que toca dibujar: indice = DRAW_ORDER[SPRITE_LOOP_COUNTER] (el contador baja de 7 a 0: el lugar 7 es la Y mas chica, el mas lejano, ver emitFarthestRemaining), IX = ENTITIES + indice (por el operando automodificado de $9925), HL = X de la entidad - CAMERA_X. |
| $9939 | `spriteScreenColumn` | confirmado | tramo de la ISR: de la X relativa a la camara saca la fase fina (byte bajo, a CAMERA_X_PHASE: la usan la pelota y el indicador) y la columna de pantalla (X/4); fuera si es 30 o mas. |
| $9948 | `testSpriteIsBall` | confirmado | columna -= 2; la entrada 7 de la lista (la pelota) sigue en locateBallImage. |
| $9951 | `testEntityIsHumanForMarker` | confirmado | tramo de la ISR: E = columna; pregunta si la entidad la maneja un humano (ENTITY_CONTROL & 0xC0 == 0x80) para dibujarle el indicador encima. |
| $995C | `spriteTopScreenY` | confirmado | tramo de la ISR: linea de pantalla de arriba del sprite = ENTITY_Y - ENTITY_HEIGHT (altura del salto); fuera si es menor que 33; lo que sigue recorta contra el borde de arriba de la ventana (linea 56). |
| $9967 | `testSpriteAboveWindow` | confirmado | B = linea de arriba del sprite, C = 0; por encima de la linea 56 (borde de arriba de la ventana) hay que recortar. |
| $996E | `clipSpriteRowsAbove` | confirmado | C = 56 - linea: filas del sprite que quedan arriba de la ventana. |
| $9973 | `testSpriteLeadingRows` | incierto | compara C con ENTITY_SPRITE_ROWS. |
| $9979 | `skipSpriteLeadingRows` | confirmado | C = ENTITY_SPRITE_ROWS: se saltean por lo menos esas filas de arriba del buffer. |
| $997C | `locateSpriteRows` | confirmado | prepara el volcado de un sprite: SP = buffer pre-renderizado de la entidad + 6 * C (filas recortadas arriba), HL = direccion de pantalla (tabla de lineas + columna E), B' = 24 - C filas. |
| $999A | `blitSpriteRow` | confirmado | vuelca una fila de sprite de 3 bytes con mascara: primer byte (HL) = (HL) AND E XOR D; los otros dos = (HL) AND NOT mascara, XOR/OR dato. Baja una linea de pixel. |
| $99B9 | `nextSpriteInLoop` | confirmado | tramo de la ISR: decrementa SPRITE_LOOP_COUNTER; el bucle de sprites sigue mientras no sea negativo. |
| $99C2 | `spriteRowDown` | confirmado | fin del caracter en blitSpriteRow: L += 32; con acarreo paso al tercio siguiente. |
| $99C8 | `spriteSameScreenThird` | confirmado | mismo tercio de pantalla: H -= 8 y sigue con la fila siguiente. |
| $99CF | `testSpriteReachedAttributes` | confirmado | H = $58: se termino la pantalla; el sprite queda cortado abajo. |
| $9A08 | `advanceBlinkPhase` | confirmado | tramo de la ISR: decrementa BLINK_PHASE y la vuelve a 3 cuando pasa de 0 (ciclo 3,2,1,0 por cuadro de dibujo; readBothPlayersControls la guarda). |
| $9B1C | `prerenderSprites` | confirmado | pre-renderiza A sprites empezando por la entidad de IY y bajando: guarda SP en el operando de $9C1A (lo va a usar como puntero de escritura) y A en SPRITE_LOOP_COUNTER, y entra en prerenderSpritesLoop. |
| $9B23 | `prerenderSpritesLoop` | incierto | pre-render de un sprite por vuelta: arma en el buffer propio de la entidad su imagen ya desplazada, espejada y con mascara, lista para blitSpriteRow. |
| $9C9F | `locateBallImage` | confirmado | prepara el dibujo de la pelota (entidad 7): SP = BALL_IMAGES + 40 * fase de bote ($925D, 0-2) + 10 * fase fina (0-3); A = Y de la sombra ($92E8 + 22) comparada con 56. |
| $9CD1 | `drawBallShadow` | confirmado | dibuja la sombra de la pelota: una fila de 2 bytes con OR en la linea A, columna C; vuelve a dejar SP en la misma fila (la pelota la usa otra vez). |
| $9CE3 | `ballScreenY` | confirmado | tramo de la ISR: linea de pantalla de la pelota = $92E8 (Y en el suelo) + 19 - altura ($937E); fuera si queda arriba de la ventana. |
| $9CF4 | `ballScreenAddress` | confirmado | HL = direccion de pantalla de la linea L en la columna C (tabla de lineas); B = 5 filas de pelota. |
| $9CFD | `drawBallRow` | confirmado | una fila de la pelota: POP DE y OR de 2 bytes sobre la pantalla; baja una linea de pixel (5 filas). |
| $9D11 | `ballRowDown` | confirmado | fin del caracter en drawBallRow: L += 32. |
| $9D17 | `ballSameScreenThird` | confirmado | mismo tercio de pantalla: H -= 8. |
| $9D1E | `testBallReachedAttributes` | confirmado | H = $58: se termino la pantalla. |
| $9DA2 | `testMarkerHidden` | confirmado | tramo de la ISR: si la entidad esta congelada (ENTITY_FROZEN distinto de 0) el indicador parpadea con BLINK_PHASE (se dibuja solo en las fases 0 y 1). |
| $9DA8 | `testMarkerBlinkPhase` | confirmado | con ENTITY_FROZEN distinto de 0 el indicador parpadea: solo se dibuja con BLINK_PHASE menor que 2. |
| $9DAF | `locateControlMarker` | confirmado | prepara el indicador del jugador controlado: SP = imagen en $9DFF + 6 * (fase fina + 4 si es el jugador 2), HL = pantalla 4 lineas arriba de la Y de la entidad, B = 3 filas de 2 bytes. |
| $9DDC | `drawControlMarkerRow` | confirmado | una fila del indicador: POP DE y OR de 2 bytes sobre la pantalla; baja una linea de pixel. |
| $9DF2 | `markerRowDown` | confirmado | fin del caracter en drawControlMarkerRow: L += 32. |
| $9DF8 | `markerSameScreenThird` | confirmado | mismo tercio de pantalla: H -= 8. |
| $A65F | `testDrawOrderReady` | confirmado | tramo de la ISR (mitad de fisica): pregunta si la tarea que ordena por profundidad dejo una lista nueva (DRAW_ORDER_READY). |
| $A665 | `publishDrawOrder` | confirmado | tramo de la ISR: copia DRAW_ORDER_NEXT a DRAW_ORDER (8 bytes) y baja DRAW_ORDER_READY: el dibujo nunca ve una lista a medio ordenar. |
| $AB61 | `clearDrawOrderNext` | confirmado | tarea del orden de dibujo (solo si DRAW_ORDER_READY esta en 0): llena DRAW_ORDER_NEXT con 0xFF. |
| $AB6C | `resetDrawSortMinimum` | confirmado | minimo = 0xFF (operando de la comparacion, DRAW_SORT_MINIMUM_OPERAND); IX = TICKS. |
| $AB73 | `snapshotEntityYs` | confirmado | copia las 8 Y (7 entidades y la pelota, desde $92E1) a SCRATCH_VALUE; repite si TICKS cambio mientras copiaba (entro la ISR). |
| $AB85 | `beginDrawSort` | confirmado | DE = ultimo lugar de DRAW_ORDER_NEXT; contador de 8 pasadas en DIRECTION_TO_TARGET (aca es solo una celda de trabajo). |
| $AB8D | `beginMinimumScan` | confirmado | una pasada: recorre las 8 Y copiadas desde la ultima. |
| $AB92 | `compareWithMinimum` | confirmado | compara la Y con el minimo de la pasada. |
| $AB97 | `storeNewMinimum` | confirmado | minimo nuevo: lo guarda en el operando y C = su posicion. |
| $AB9E | `emitFarthestRemaining` | incierto | tacha la Y elegida (0xFF) y anota su indice en DRAW_ORDER_NEXT de atras hacia adelante: el ultimo lugar queda con la Y mas chica. |
| $ABB6 | `markDrawOrderReady` | confirmado | DRAW_ORDER_READY = 0xFF: la ISR puede copiar la lista (publishDrawOrder). |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $9248 | `PRERENDER_ROWS` | celda | confirmado | costo acumulado del pre-render de este ciclo; el igualador de tiempo quema lo que falta hasta 56. |
| $925F | `SPRITE_LOOP_COUNTER` | celda | confirmado | contador de los bucles de sprites de la ISR (pre-render y volcado). |
| $9284 | `DRAW_ORDER_NEXT` | celda | confirmado | 8 indices de entidad ordenados por profundidad, recien calculados por el bucle principal. |
| $928C | `DRAW_ORDER` | celda | confirmado | la lista de 8 indices que usa el dibujo (copia de DRAW_ORDER_NEXT). |
| $9294 | `DRAW_ORDER_READY` | celda | confirmado | distinto de 0 = hay una lista nueva en DRAW_ORDER_NEXT. |
| $92D3 | `BLINK_PHASE` | celda | confirmado | fase del parpadeo del indicador (3,2,1,0 por cuadro de dibujo). |
| $9D26 | `BALL_IMAGES` | celda | confirmado | 12 imagenes de la pelota (3 fases de bote por 4 fases finas), 5 filas de 2 bytes. |
| $9DEE | `CONTROL_MARKER_COLUMN_OPERAND` | celda | confirmado | operando de LD E,n al final del indicador: repone en E la columna del sprite (codigo automodificado). |
| $AB94 | `DRAW_SORT_MINIMUM_OPERAND` | celda | confirmado | operando de CP n en compareWithMinimum: la Y mas chica vista en la pasada (codigo automodificado). |
| $DE56 | `SPRITE_IMAGE_POINTERS` | celda | confirmado | tabla de imagenes de sprite por numero de cuadro (2 bytes: 12 bits de desplazamiento / 2 desde esta base, 4 bits de alto). |
| +65 | `ENTITY_SPRITE_FRAME` | campo | confirmado | Campo de entidad, desplazamiento 65: (arreglo en $939C) numero de cuadro de sprite; bit 7 = espejado. |
| +73 | `ENTITY_SPRITE_ROWS` | campo | confirmado | Campo de entidad, desplazamiento 73: (arreglo en $93A4) alto en filas del sprite pre-renderizado. |
| +82 | `ENTITY_SPRITE_BUFFER_LOW` | campo | confirmado | Campo de entidad, desplazamiento 82: (arreglo en $93AD) byte bajo del puntero al buffer pre-renderizado de la entidad. |
| +90 | `ENTITY_SPRITE_BUFFER_HIGH` | campo | confirmado | Campo de entidad, desplazamiento 90: (arreglo en $93B5) byte alto del puntero al buffer pre-renderizado. |

## Teclado

15 metodos (0 inciertos), 1 constantes.

| Direccion | Metodo | Certeza | Que hace |
|---|---|---|---|
| $28E | `romKeyScan` | confirmado | ROM KEY-SCAN: barre las 8 semifilas del teclado y deja el codigo de tecla en DE. |
| $2BF | `romKeyboard` | confirmado | ROM KEYBOARD: rutina de teclado de la interrupcion de la ROM (llama a KEY-SCAN y actualiza LAST_K $5C08). |
| $2C8D | `romIsAlpha` | confirmado | ALPHA de la ROM: carry = A es una letra. |
| $31E | `romKeyTest` | confirmado | K-TEST de la ROM: convierte la tecla de KEY-SCAN en el codigo principal. |
| $333 | `romKeyDecode` | confirmado | K-DECODE de la ROM: aplica mayusculas y modo al codigo de la tecla. |
| $38 | `romMaskableInterrupt` | confirmado | ROM MASK-INT: interrupcion enmascarable de la ROM (incrementa FRAMES $5C78 y llama a KEYBOARD). |
| $5D0C | `waitRomKey` | confirmado | espera una tecla nueva de la ROM (bit 5 de FLAGS) y devuelve LAST_K en A. |
| $6929 | `waitKeyTestDelete` | confirmado | espera una tecla (waitRomKey); Z = es DELETE (12). |
| $692F | `acceptNameChar` | confirmado | acepta espacio, apostrofe o una letra (ALPHA de la ROM), que pasa a mayuscula; carry = rechazada. |
| $BF0D | `testKeyRow` | confirmado | lee la semifila A del teclado (puerto 0xFE) y la enmascara con E. Z = tecla apretada. |
| $FE58 | `waitKeyOneOfTwo` | confirmado | espera una tecla que sea E o D (waitKeyUppercase); la devuelve en A. |
| $FE5B | `reenterWaitKeyOneOfTwo` | confirmado | reentrada de waitKeyOneOfTwo en su comparacion (tramo generado por el traductor). |
| $FE61 | `waitKeyUppercase` | confirmado | menu: espera una tecla nueva de la ROM (bit 5 de FLAGS, IY+1), la toma de LAST_K ($5C08) y la pasa a mayuscula. |
| $FE65 | `reenterWaitKeyUppercase` | confirmado | reentrada de waitKeyUppercase (tramo generado por el traductor). |
| $FE77 | `printKeyAnswer` | confirmado | escribe la tecla elegida en $FE4C y la dibuja al final de la linea de la pregunta (columna 28). |

| Direccion | Constante | Clase | Certeza | Contenido |
|---|---|---|---|---|
| $00FE | `PORT_KEYBOARD` | puerto | confirmado | ---- Constantes del piloto de teclado/control (direccion original en hexadecimal en cada una) ---- Puerto 0xFE: teclado de la ULA; el byte alto de la direccion elige la semifila. |
