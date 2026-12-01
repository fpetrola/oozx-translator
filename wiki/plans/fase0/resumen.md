# Fase 0: entradas por causa (Sir Fred, Turbo Esprit, Emlyn)

Generado con -Dtranslation.reportRoutines=true (líneas ENTRY/RT/CALLER en *.report), traducción sin cambios, batería 346/0. Una entrada con varias causas cuenta en cada una; ENTRY/CALLER se repiten por regeneración (se toma la última generación por (rutina,dirección), y se deduplica (sitio,destino)). tail = bytes Z80 a copiar (para una parte, su tamaño en bloques). Cause 4 incluye todas las entradas de rutinas que son partes; cause 5 depende de emulatedTargets, que se llena durante la generación. emlyn.report se midió con la primera versión de tail (el tamaño de una parte se contaba por instrucciones, no por bloques): los tail de Emlyn son comparables salvo por ese detalle.

### sirfred

raw lines {'ENTRY': 775, 'CALLER': 642, 'RT': 138, 'RUNONE': 1}; distinct (routine,address) entries 228; distinct entry addresses 203; distinct (site,target) call sites 365; distinct call targets 194; RT cases 138

Entries by cause (an entry with several causes counts in each; call sites = distinct (site,target) pairs whose target is an entry of that cause; tail of the last generation of the routine, bytes; a part counts its block size).

| cause | entries | call sites | tail p50 | p90 | max | <=64 | <=128 | <=256 | <=512 |
|---|---|---|---|---|---|---|---|---|---|
| 1 | 131 | 255 | 597 | 2392 | 4758 | 19 | 19 | 20 | 40 |
| 2 | 55 | 72 | 71 | 3297 | 4758 | 26 | 30 | 30 | 38 |
| 3 | 144 | 294 | 594 | 2392 | 4761 | 21 | 23 | 23 | 46 |
| 4 | 176 | 312 | 593 | 3297 | 4761 | 27 | 30 | 31 | 60 |
| 5 | 34 | 41 | 25 | 1009 | 4761 | 26 | 27 | 27 | 28 |
| only 1 (no 2-5) | 11 | 11 | 8 | 35 | 39 | 11 | 11 | 11 | 11 |
| only 3 (no 1,2,4,5) | 3 | 5 | 25 | 304 | 304 | 2 | 2 | 2 | 3 |
| 1 without 2 | 124 | 239 | 602 | 2392 | 4716 | 18 | 18 | 19 | 37 |
| 2 only | 6 | 0 | 33 | 116 | 116 | 5 | 6 | 6 | 6 |

RT cases by origin set:

| from | cases |
|---|---|
| externalEntries | 49 |
| landingsOf | 47 |
| virtualPop | 13 |
| externalEntries,dynamicInvocation | 10 |
| externalEntries,emulatedTargets | 7 |
| emulatedTargets | 5 |
| externalEntries,dynamicInvocation,landingsOf | 2 |
| externalEntries,landingsOf | 2 |
| landingsOf,virtualPop | 2 |
| externalEntries,emulatedTargets,dynamicInvocation,landingsOf | 1 |

entry addresses that are call targets: 193; call targets with no ENTRY: 1

### turboesprit

raw lines {'CALLER': 596, 'ENTRY': 584, 'RT': 256, 'RUNONE': 1}; distinct (routine,address) entries 128; distinct entry addresses 124; distinct (site,target) call sites 269; distinct call targets 118; RT cases 128

Entries by cause (an entry with several causes counts in each; call sites = distinct (site,target) pairs whose target is an entry of that cause; tail of the last generation of the routine, bytes; a part counts its block size).

| cause | entries | call sites | tail p50 | p90 | max | <=64 | <=128 | <=256 | <=512 |
|---|---|---|---|---|---|---|---|---|---|
| 1 | 48 | 83 | 23 | 154 | 1083 | 39 | 43 | 46 | 47 |
| 2 | 51 | 153 | 33 | 325 | 650 | 32 | 39 | 45 | 47 |
| 3 | 75 | 224 | 30 | 218 | 650 | 53 | 61 | 69 | 72 |
| 4 | 37 | 70 | 38 | 488 | 2198 | 25 | 28 | 32 | 34 |
| 5 | 17 | 22 | 20 | 154 | 650 | 14 | 15 | 16 | 16 |
| only 1 (no 2-5) | 21 | 11 | 17 | 116 | 1083 | 18 | 19 | 19 | 20 |
| only 3 (no 1,2,4,5) | 16 | 28 | 25 | 112 | 329 | 14 | 15 | 15 | 16 |
| 1 without 2 | 39 | 47 | 24 | 154 | 1083 | 32 | 35 | 37 | 38 |
| 2 only | 12 | 0 | 7 | 96 | 562 | 10 | 11 | 11 | 11 |

RT cases by origin set:

| from | cases |
|---|---|
| externalEntries | 47 |
| landingsOf | 46 |
| externalEntries,emulatedTargets | 11 |
| externalEntries,dynamicInvocation | 8 |
| landingsOf,virtualPop | 5 |
| externalEntries,landingsOf | 4 |
| emulatedTargets | 3 |
| virtualPop | 2 |
| externalEntries,dynamicInvocation,landingsOf | 1 |
| dynamicInvocation,landingsOf | 1 |

entry addresses that are call targets: 92; call targets with no ENTRY: 26

### emlyn

raw lines {'ENTRY': 802, 'CALLER': 656, 'RT': 238, 'RUNONE': 1}; distinct (routine,address) entries 141; distinct entry addresses 123; distinct (site,target) call sites 263; distinct call targets 103; RT cases 126

Entries by cause (an entry with several causes counts in each; call sites = distinct (site,target) pairs whose target is an entry of that cause; tail of the last generation of the routine, bytes; a part counts its block size).

| cause | entries | call sites | tail p50 | p90 | max | <=64 | <=128 | <=256 | <=512 |
|---|---|---|---|---|---|---|---|---|---|
| 1 | 60 | 151 | 114 | 5424 | 5424 | 18 | 31 | 37 | 40 |
| 2 | 23 | 41 | 5424 | 5424 | 5456 | 5 | 6 | 7 | 7 |
| 3 | 91 | 235 | 84 | 5424 | 5424 | 40 | 51 | 62 | 66 |
| 4 | 86 | 180 | 80 | 336 | 5424 | 39 | 62 | 75 | 78 |
| 5 | 68 | 140 | 37 | 214 | 953 | 40 | 55 | 63 | 64 |
| only 1 (no 2-5) | 8 | 7 | 26 | 57 | 57 | 8 | 8 | 8 | 8 |
| only 3 (no 1,2,4,5) | 4 | 7 | 230 | 498 | 498 | 2 | 2 | 3 | 4 |
| 1 without 2 | 48 | 126 | 92 | 5424 | 5424 | 17 | 30 | 36 | 39 |
| 2 only | 3 | 0 | 24 | 5456 | 5456 | 2 | 2 | 2 | 2 |

RT cases by origin set:

| from | cases |
|---|---|
| externalEntries | 76 |
| landingsOf | 24 |
| externalEntries,dynamicInvocation | 18 |
| dynamicInvocation | 7 |
| virtualPop | 1 |

entry addresses that are call targets: 102; call targets with no ENTRY: 1

## Control contra SirFred.java del catálogo

204 destinos distintos de setNextAddress en la fuente. De ellos, 203 son direcciones con ENTRY y 194 son destinos de CALLER (los 194 están todos en la fuente; 10 destinos de la fuente no salen de un sitio de llamada: los emite StateBytecodeGenerator.enterThrough en runTranslated). Único destino de la fuente sin ENTRY: 78FC. ENTRY y CALLER que no estén en la fuente: 0.

## Lectura de los números

- La dirección 9F25 concentra 660 de las 775 líneas ENTRY de Sir Fred (regeneraciones incluidas).
- Los 145 ENTRY de Sir Fred con tail=4830 eran todos de la rutina 9F25 (el bucle principal): es el tamaño real del ciclo (cabeza + partes hermanas) de la primera generación, no un fallback. El error era tomar el máximo entre regeneraciones; al partirse 9F25 en partes en las siguientes, el tail baja (p. ej. 308 en la última). Ahora se usa la última generación.
