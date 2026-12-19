# Project State

Current status as of 2026-12-19.

## Current Focus
#294 (gestreckte erste Gong-Wiedergabe auf Samsung Galaxy A55/One UI). Defensive Mitigation A+B implementiert (PlaybackParams(1.0) + Silent-AudioTrack-Warm-up im `Audio.playAbsVolume`-Erzeugungspfad). Auf dem SM-A032F nicht reproduzierbar; Regressionscheck dort bestanden/ausstehend (siehe unten). **Issue bleibt offen bis zur Melder-Bestätigung auf dem Galaxy A55.**

## Completed (this cycle)
- [x] **#294 fix**: `Audio.configurePlayer()`-Konsolidierung, `PlaybackParams(1.0f)` nach `start()`, `@Volatile player`, `ensureActive()` nach Warm-up; neuer `AudioWarmup` (dynamischer Buffer `max(getMinBufferSize, 60 ms)`, ein voller Stille-Buffer, Position-Warten mit Deadline `max(250 ms, 4×Buffer-Dauer)`, Skip/Fehler mit `Log.w`, Erfolgs-Log `ZMT_AudioWarmup`).
- [x] **Unit-Tests**: `AudioTest` (Rate/Pitch nach `start()`, Fehlerpfad, Warm-up 1× vor `prepare`/0× auf Reuse-Pfad) + neuer `AudioWarmupTest` (Buffer-Dynamik, volle Buffer-Schreibmenge, Position-Kriterium, Deadline, `write <= 0`, Exception, State-Skip, Negativ-MinBuffer, Builder-Attribute/Format).
- [x] **Verifikation**: audio-Unit-Tests, `detekt`, `ktlintCheck`, `assembleDebug` grün; Instrumentierung + SM-A032F-Regressionscheck (Logcat-Wall-Clock ±10 % von `bell2` ≈ 12,8 s, keine `ZMT_AudioWarmup`-Warnungen) siehe Logs.
- [x] **Doku**: `PITFALLS.md`, `DECISIONS.md`, `DOMAIN.md:27` (BellCollection-Drift korrigiert).

## Pending
- [ ] **User-Aktion**: Melder-Bestätigung auf dem Galaxy A55; dafür Build bereitstellen (Release via Version-Bump+Tag oder Debug-APK am Issue) und im Namen des Eigentümers kommentieren.
- [ ] Issue #294 erst nach der A55-Bestätigung schließen.

## Blockers
None.

## Next Session Suggestion
- Nach Melder-Rückmeldung: bei weiterhin gestreckter Wiedergabe gezielte Fragen (Tonlage verändert oder nur länger? nach jedem App-Start oder nur nach Telefon-Neustart? auch beim ersten Gong nach langer Stille in der Meditation?) und Diagnose-Folgelauf.
