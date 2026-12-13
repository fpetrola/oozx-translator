# Fase 1 completa: turnos de JVM pesada y corridas en paralelo

Fecha: 2026-12-12. Solo `investigacion/tools/traduccion/nightly/`; el repo no cambia (neto 0). Copias previas en
`*.bak-1212` (`check-all.sh`, `game.sh`, `dev.sh`, `games.txt`, `runs/speed-prof/prof.sh`).

## Qué cambió

| Archivo | Cambio |
|---|---|
| `slot.sh` (nuevo, 15 líneas) | `slot.sh <comando...>`: toma uno de `SLOTS` (2) turnos y espera `MemAvailable >= MIN_FREE_MB` (1300). Turno 0 = `/tmp/claude-1000/jvm-pesado.lock` (el de la otra sesión), turnos 1.. = `jvm-pesado.lock.1`, …; prueba 1.. y al final 0, siempre `flock -n`, reintenta cada 2 s. `SLOT=none`: solo la guardia de memoria (locksteps). `SLOT=all`: toma todos los turnos, bloqueante (banco). `SLOT_LOCK=<ruta>`: candados en otro lado (pruebas) |
| `translate.sh` (nuevo, 9 líneas) | La traducción que `game.sh` y `check-all.sh` repetían, ahora una sola: `-Xmx${HEAP:-1500m}`, dentro de `slot.sh` y de `/usr/bin/time`; deja `translate-<juego>.time` (`<pared> s <RSS máx> KB`) e imprime la línea de `summary.txt` de siempre. Iba en `game.sh`, pero `check-all.sh` y `bench.sh` no pueden llamar a `game.sh` (hace también el lockstep) |
| `check-all.sh` | `JOBS` (2) obreros sobre una cola común (`queue.txt`, sacada con `flock`); por juego, traducción (con turno) y lockstep (`SLOT=none`). Cada obrero tiene una JVM viva a la vez. `all done` va después del `wait` de los obreros. Cada línea de `summary.txt` es un solo `echo >>`. Al empezar borra huellas con `-mtime +30` |
| `game.sh` | Usa `translate.sh` (con `-Dtranslation.reportRoutines=true` como antes) y el lockstep con `SLOT=none` |
| `dev.sh battery` | `slot.sh` en lugar de `flock`. `dev.sh build` sigue en el turno 0 bloqueante |
| `bench.sh` (nuevo, 9 líneas) | `bench.sh <run> <juego> cold\|warm` (ver abajo) |
| `games.txt` | Rainbow Islands, Sir Fred y Head over Heels primero |
| `runs/speed-prof/prof.sh` | `slot.sh` y `-Xmx${HEAP:-1500m}` |

Los `run.sh` viejos siguen andando: `check-all.sh` y `game.sh` reciben los mismos argumentos y variables (`GAMES`,
`DECOMPILE`, `TRANSLATE`, `QUICK`, `SOURCES`, `COMMITTED`). Nuevas: `JOBS`, `SLOTS`, `MIN_FREE_MB`, `HEAP`.

## Cómo usar `bench.sh`

```
bash nightly/bench.sh <run dir> <juego> cold    # huellas vacías propias en <run dir>/bench/target/footprints
bash nightly/bench.sh <run dir> <juego> warm    # reusa las que dejó el último cold
```

- Si `<run dir>` no tiene `commit.txt`, corre `prepare.sh` antes.
- Espera todos los turnos (bloqueante, también el 0) y corre solo. Imprime la línea de `summary.txt` y
  `<juego> cold: <pared> s <RSS> KB`.
- No toca `nightly/footprints`. Escribe `translate-<juego>.log`/`.time` en `<run dir>`.

## Prueba (`runs/speed-f1-test`, snapshot `dm-close` = `cc849f4`)

- **En seco** (`runs/speed-f1-test/dry`, `java` falso de 4 s, candados privados con `SLOT_LOCK=<ruta>`, 4 juegos,
  `JOBS=2`): las dos traducciones arrancan juntas en los turnos 1 y 0. Un `flock` bloqueante sobre el turno 0, lanzado a
  mitad de la primera tanda, lo consigue 13 ms después de que lo soltamos. La segunda tanda vuelve a tomar el 0 recién
  cuando ese `flock` lo suelta. `summary.txt`: 8 líneas con el formato de siempre y `all done` al final.
- **Real** (manicminer y brucelee, `JOBS=2`, candados reales): la otra sesión tuvo el turno 0 durante toda la prueba,
  con otros dos procesos esperándolo. Nuestras dos traducciones usaron el turno 1, una detrás de otra, y el lockstep de
  la primera se solapó con la traducción de la segunda. Nunca tocamos el 0 ni bloqueamos a la otra sesión. Todo tardó
  50 s, y los dos dieron los mismos últimos cuadros que `dm-f9-a` (67812 y 31264, `rzx finished`). `game.sh brucelee`
  también da lo mismo.
- **El caso real con los dos turnos a la vez no se pudo ver:** en 12 minutos, el turno 0 no quedó libre ni 3 s seguidos.
- `bench.sh` (con candados privados): manicminer en frío tarda 65,4 s con 640 MB de RSS; en tibio, 6,1 s con 636 MB.

## Memoria medida

- **Traducción con `-Xmx1500m`:** RSS máximo de 607 a 640 MB en los juegos chicos y 706 MB en Sir Fred en frío (61 s).
  El heap comprometido de Sir Fred llegó como máximo a 477 MB. Las pausas de GC fueron el 1,4 % de la pared, sin Full GC.
- **Lockstep (`-Xmx1g`):** unos 570 MB.
- **Dos JVM nuestras a la vez** (traducción y lockstep, o dos locksteps), con la otra sesión corriendo su `mvn test`:
  `MemAvailable` bajó de 3327 a 2258 MB como mínimo, unos 1,07 GB. La swap usada pasó de 194 a 213 MB.
- Falta Rainbow Islands en frío con `-Xmx1500m`: hay que mirar su log de GC la primera noche (criterio: pausas por
  debajo del 2 %).

## Para la otra sesión

- No hace falta cambiar nada: su `flock /tmp/claude-1000/jvm-pesado.lock` bloqueante sigue siendo el turno 0, y
  nosotros solo lo tomamos si está libre y nadie lo espera.
- Si quiere entrar en el esquema: con `bash nightly/slot.sh <comando>` toma cualquier turno libre (con la guardia de
  memoria), y con `SLOT=all` los toma todos. No conviene que use los `jvm-pesado.lock.N` con un `flock` bloqueante
  propio, porque nos dejaría esperando en el turno 1.
- Si lanza más de una JVM a la vez, la guardia de 1300 MB nos frena. La guardia no la frena a ella.
