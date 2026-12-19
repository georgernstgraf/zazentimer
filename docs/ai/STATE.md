# Project State

Current status as of 2026-12-19.

## Current Focus
#294 (gestreckte erste Gong-Wiedergabe auf Samsung Galaxy A55/One UI). Defensive Mitigation A+B implementiert (PlaybackParams(1.0) + Silent-AudioTrack-Warm-up im `Audio.playAbsVolume`-Erzeugungspfad). Auf dem SM-A032F nicht reproduzierbar; Regressionscheck dort **bestanden** (siehe Completed). **Issue bleibt offen bis zur Melder-Bestätigung auf dem Galaxy A55.**

## Completed (this cycle)
- [x] **#294 fix**: `Audio.configurePlayer()`-Konsolidierung, `PlaybackParams(1.0f)` nach `start()`, `@Volatile player`, `ensureActive()` nach Warm-up; neuer `AudioWarmup` (dynamischer Buffer `max(getMinBufferSize, 60 ms)`, ein voller Stille-Buffer, Position-Warten mit Deadline `max(250 ms, 4×Buffer-Dauer)`, Skip/Fehler mit `Log.w`, Erfolgs-Log `ZMT_AudioWarmup`).
- [x] **Unit-Tests**: `AudioTest` (Rate/Pitch nach `start()`, Fehlerpfad, Warm-up 1× vor `prepare`/0× auf Reuse-Pfad) + neuer `AudioWarmupTest` (Buffer-Dynamik, volle Buffer-Schreibmenge, Position-Kriterium, Deadline, `write <= 0`, Exception, State-Skip, Negativ-MinBuffer, Builder-Attribute/Format).
- [x] **Verifikation**: Unit-Tests 259 run / 0 failures (07:21:04); `detekt` 0 Violations, `ktlintCheck` grün, `assembleDebug` grün; Instrumentierung `scripts/run-instrumentation.sh --api 23,33` auf Emulatoren: Unit Tests PASS, API 23 PASS (40 + 4 Tests), API 33 PASS (40 + 4 Tests) (`logs/instrumentation-2026-12-19.log`).
- [x] **SM-A032F-Regressionscheck** (Logcat-Wall-Clock `Start playing Bell` → `onCompletion called`, ±10 % der Dateilänge; kein Bug-Nachweis): Baseline Release 3.2.2 tang164 (30,076 s): erst 30,300 s, erneut 30,221 s, Reuse 30,175 s. Debug-Build `9bba8ae`: dharma107 (29,953 s) in Section-Edit 30,051 s (erst) / 30,048 s (erneut) / 30,047 s (Reuse); `BellVolumeConfigDialog` 30,046 s; Meditation erster Gong am Section-Ende tib230 (50,080 s) 50,200 s. Jeder Lauf zeigt genau ein `Warm-up completed: frames=2646 durationMs=60` und **keine** `ZMT_AudioWarmup`-Warnung; keine FATAL/Exceptions im Debug-Logcat.
- [x] **Doku**: `PITFALLS.md`, `DECISIONS.md`, `DOMAIN.md:27` (BellCollection-Drift korrigiert).

## Pending
- [x] **Release v3.2.3**: getaggt und gepusht; live im Play-Store-Production-Track (status completed, versionCode 3020300, Release Notes en-GB), GitHub Release vorhanden, F-Droid-Auto-Update über den Tag. Testing-Tracks alpha (Closed Testing) und beta (Open Testing) deaktiviert (Release 3020300 durch leeren „Deactivated“-Release ersetzt); internal unverändert. Release-Workflow veröffentlicht künftig im Production-Track.
- [ ] **User-Aktion**: Melder-Bestätigung auf dem Galaxy A55; im Namen des Eigentümers auf Issue #294 kommentieren.
- [ ] Issue #294 erst nach der A55-Bestätigung schließen.

## Blockers
None.

## Next Session Suggestion
- Nach Melder-Rückmeldung: bei weiterhin gestreckter Wiedergabe gezielte Fragen (Tonlage verändert oder nur länger? nach jedem App-Start oder nur nach Telefon-Neustart? auch beim ersten Gong nach langer Stille in der Meditation?) und Diagnose-Folgelauf.
