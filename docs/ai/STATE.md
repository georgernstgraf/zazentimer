---
type: State
title: Project Status
description: Current project status and pointers to open threads.
tags: [knowledge, state]
generated: { by: opencode/knowledge-persistence, at: 2026-12-21T23:35:00Z }
status: stable
sources:
  - id: issue-295
    resource: https://github.com/georgernstgraf/zazentimer/issues/295
    title: "Play Console: deprecated edge-to-edge APIs via Material dialogs (release 3020300 / 3.2.3)"
---

# Project State

Current status as of 2026-12-22.

## Current Focus
#294 (gestreckte erste Gong-Wiedergabe auf Samsung Galaxy A55/One UI). Defensive Mitigation A+B implementiert (PlaybackParams(1.0) + Silent-AudioTrack-Warm-up im `Audio.playAbsVolume`-Erzeugungspfad). Auf dem SM-A032F nicht reproduzierbar; Regressionscheck dort **bestanden** (siehe Completed). **Issue bleibt offen bis zur Melder-Bestätigung auf dem Galaxy A55.**

**#295: closing** — Arbeit vollständig (Fix, Release 3.2.4, Verifikation, Review-Follow-up, OKF-Migration); das Issue schließt mit diesem Knowledge-Commit. Die Play-Console-Sichtung für 3020400 bleibt eine Owner-Prüfung und blockiert das Schließen nicht.

## Completed (this cycle)
- [x] **#294 fix**: `Audio.configurePlayer()`-Konsolidierung, `PlaybackParams(1.0f)` nach `start()`, `@Volatile player`, `ensureActive()` nach Warm-up; neuer `AudioWarmup` (dynamischer Buffer `max(getMinBufferSize, 60 ms)`, ein voller Stille-Buffer, Position-Warten mit Deadline `max(250 ms, 4×Buffer-Dauer)`, Skip/Fehler mit `Log.w`, Erfolgs-Log `ZMT_AudioWarmup`).
- [x] **Unit-Tests**: `AudioTest` (Rate/Pitch nach `start()`, Fehlerpfad, Warm-up 1× vor `prepare`/0× auf Reuse-Pfad) + neuer `AudioWarmupTest` (Buffer-Dynamik, volle Buffer-Schreibmenge, Position-Kriterium, Deadline, `write <= 0`, Exception, State-Skip, Negativ-MinBuffer, Builder-Attribute/Format).
- [x] **Verifikation**: Unit-Tests 259 run / 0 failures (07:21:04); `detekt` 0 Violations, `ktlintCheck` grün, `assembleDebug` grün; Instrumentierung `scripts/run-instrumentation.sh --api 23,33` auf Emulatoren: Unit Tests PASS, API 23 PASS (40 + 4 Tests), API 33 PASS (40 + 4 Tests) (`logs/instrumentation-2026-12-19.log`).
- [x] **SM-A032F-Regressionscheck** (Logcat-Wall-Clock `Start playing Bell` → `onCompletion called`, ±10 % der Dateilänge; kein Bug-Nachweis): Baseline Release 3.2.2 tang164 (30,076 s): erst 30,300 s, erneut 30,221 s, Reuse 30,175 s. Debug-Build `9bba8ae`: dharma107 (29,953 s) in Section-Edit 30,051 s (erst) / 30,048 s (erneut) / 30,047 s (Reuse); `BellVolumeConfigDialog` 30,046 s; Meditation erster Gong am Section-Ende tib230 (50,080 s) 50,200 s. Jeder Lauf zeigt genau ein `Warm-up completed: frames=2646 durationMs=60` und **keine** `ZMT_AudioWarmup`-Warnung; keine FATAL/Exceptions im Debug-Logcat.
- [x] **#295 fix**: `com.google.android.material:material` 1.13.0 → 1.14.0 (`app/build.gradle.kts`:152, Commit `7f6713b`) — die deprecated Aufrufe `Window.setStatusBarColor`/`setNavigationBarColor` in `com.google.android.material` sind in 1.14.0 über `EdgeToEdgeUtils.setStatusBarColor/setNavigationBarColor` mit `SDK_INT < 35`-Guard gekapselt, `BottomSheetDialog`/`SheetDialog` rufen nur diese Helper. Kein R8 (`isMinifyEnabled = false` unverändert), keine Material-Entfernung. Restlage: `androidx.activity` 1.13.0 (`EdgeToEdgeApi23/26/29/35.setUp`) und `androidx.core` 1.18.0 (`WindowCompat.enableEdgeToEdge`) rufen die Setter weiterhin unguarded auf; im 3.2.3-Report nicht gelistet — bei `androidx.*`-Meldungen in Play Console Follow-up-Issue.
- [x] **#295 Release 3.2.4**: Version-Bump `3020400` / `3.2.4` (`eeadb42`), `.fdroid.yml` synchron, `whatsnew-en-GB` aktualisiert; Tag `v3.2.4` gepusht; Play-Release-Workflow Run 50907014048 erfolgreich (Play-Upload bestätigt, Production `completed` 3020400 via `check_status.py`), F-Droid-Reproducible-Workflow Run 50907014060 erfolgreich, GitHub Release `v3.2.4` mit `app-release.aab` + `zazentimer.apk`.
- [x] **#295 Verifikation**: Erzwungener JVM-Lauf (`testDebugUnitTest detekt ktlintCheck --rerun-tasks`) grün: Tests 259 / 0 failures; erzwungenes Instrumentierungs-Matrix-API 23/33/35/36 mit exportierter X-Umgebung (`DISPLAY=:0`, `XAUTHORITY`): `Display: real`, Unit PASS, alle APIs PASS (44+4 Tests je API), vier nicht-leere Logcat-Dateien ohne `FATAL EXCEPTION`/`TestRunner: failed:`/Retry (`logs/issue295-review1-instrumentation.log`, `logs/api{23,33,35,36}-2026-12-21-logcat.txt`); Release-APK enthält Material 1.14.0, DEX-Guard-Nachweis (Helper mit `if-ge` gegen 35, Dialoge rufen Helper), Release-Smoke auf API 35 (Main, Session-Edit, Bell-Volume-Dialog, Settings; keine Crashes). Post-Flight durch Orchestrator: erzwungener JVM-Lauf grün, Baum sauber, nichts ungepusht.
- [x] **#295 Review-Follow-up**: Instrumentierte Snackbar-Undo-Tests (`swipeDeleteSession_undoRestoresSession`, `swipeDeleteSession_withoutUndoKeepsSessionDeleted`, `deleteSection_undoRestoresSection`, `deleteSection_withoutUndoKeepsSectionDeleted` in `SessionCrudTest`/`SectionEditTest`, Nachweis über DB und UI) + Snackbar-Helfer in `ScreenRobot`, `MainPage`, `SessionEditPage` (`01eebd1`). Dabei einen UI-Bug behoben: nach Swipe-Delete + Undo blieb das wiederverwendete RecyclerView-Item um die Zeilenbreite nach links verschoben (`translationX`) — `onBindViewHolder` in `SessionListAdapter`/`SectionListAdapter` setzt `translationX = 0f` (`faa4529`). **Nicht in Release 3.2.4** — #296 entscheidet über 3.2.5.
- [x] **#295 Doku & OKF**: `AGENTS.md` Pre-Flight #2 korrigiert (X-Umgebung inkl. `XAUTHORITY` exportieren, kein Xvfb auf `think`, stiller Skip bei leerem `$DISPLAY`) und Pre-Flight #4 präzisiert (nur echtes `$DISPLAY`); `PITFALLS.md` (Skip-Drift, X-Umgebung, Swipe-Undo/clearView, API-23-Logcat-Pruning), `DECISIONS.md` (Material-1.14.0-Mindeststand, Release-3.2.4/kein Retag), `docs/ai/` auf OKF v0.2 migriert (Frontmatter-Envelopes, `index.md`, `log.md`); Plan-Review bestanden (Runde 3, 5 Top-Issues, 3 Runden), Code-Review bestanden (Runde 2).

## Pending
- [ ] **Owner-Aktion (#295)**: Play Console „Deprecated APIs“ nach dem Upload von 3020400 sichten — die Material-Startpunkte (`BottomSheetDialog.onCreate`, `EdgeToEdgeUtils.applyEdgeToEdge`, `SheetDialog.onCreate`) müssen leer sein; falls `androidx.*`-Startpunkte (`EdgeToEdgeApi*`, `WindowCompat`) auftauchen → separates Follow-up-Issue.
- [ ] **Owner-Entscheidung (#296)**: Release 3.2.5 schneiden, um `faa4529` (Adapter-Fix) + `01eebd1` (Undo-Tests) auszuliefern — beide sind auf `main`, nicht in 3.2.4/3020400. 3.2.4 wurde auf 4 von 14 konfigurierten APIs verifiziert (kein `tested-*`-Tag); vor dem nächsten Release-Cut volle Matrix fahren.
- [ ] **User-Aktion (#294)**: Melder-Bestätigung auf dem Galaxy A55; im Namen des Eigentümers auf Issue #294 kommentieren. Issue #294 erst nach der A55-Bestätigung schließen.
- [ ] **Nicht-blockierende Review-Notizen (#295)**: N4 JVM-Unit-Test, der `material >= 1.14.0` pinnt; N5 DEX-Guard nur auf lokalem APK bewiesen, nicht auf geliefertem AAB; N7 `SectionListAdapter`-Swipe-Delete+Undo-Variante ungetestet und kanonische `ItemTouchHelper`-Ursache (`clearView` ohne `super.clearView`, auch `translationY`); N8 API-23-Logcat-Pruning (siehe PITFALLS); N1 Release-Smoke-UI-Nachweis nicht im Repo persistiert.

## Blockers
None.

## Next Session Suggestion
- Nach Melder-Rückmeldung (#294): bei weiterhin gestreckter Wiedergabe gezielte Fragen (Tonlage verändert oder nur länger? nach jedem App-Start oder nur nach Telefon-Neustart? auch beim ersten Gong nach langer Stille in der Meditation?) und Diagnose-Folgelauf.
- Bei Owner-Freigabe (#296): 3.2.5 vorbereiten und vorher die volle API-Matrix (14 APIs) verifizieren.
