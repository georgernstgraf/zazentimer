---
type: Handoff
title: Handoff
description: Open tasks for the next agent session.
tags: [knowledge, handoff]
generated: { by: opencode/knowledge-persistence, at: 2026-12-22T13:32:22Z }
status: stable
sources:
  - id: issue-296
    resource: https://github.com/georgernstgraf/zazentimer/issues/296
    title: "Release 3.2.5: Swipe-Delete-Undo-Fix + Tests + R8/DEX-Optimierung"
  - id: issue-295
    resource: https://github.com/georgernstgraf/zazentimer/issues/295
    title: "Play Console: deprecated edge-to-edge APIs via Material dialogs (release 3020300 / 3.2.3)"
---

# Handoff

## Open Tasks
1. [ ] Owner: Play Console für **3020500 (3.2.5, R8-minifiziert)** sichten:
   - „Deprecated APIs": Material-Startpunkte (`BottomSheetDialog.onCreate`, `EdgeToEdgeUtils.applyEdgeToEdge`, `SheetDialog.onCreate`) und mögliche `androidx.*`-Startpunkte (`EdgeToEdgeApi*`, `WindowCompat`) leer? Bei `androidx.*`-Meldung separates Follow-up-Issue (#295).
   - **App-Bundle-Warnungen für 3020400 nachprüfen:** „Textcode-Optimierung" und „Obfuskations-Prozentsatz" (mit R8/minify behoben?), außerdem **DEX-Kompression** und **DEX-Obfuskation**. Lokale Belege für 3020500: DEX 1.636.952 B (vorher 13.127.056 B), `r8.json`: `noShrinkingPercentage` 7.87, `noOptimizationPercentage` 9.69, `noObfuscationPercentage` 7.52, alle Optionen-Flags true. Endgültige Play-Werte nur in Play Console (`android analyze` lokal nicht installiert; `r8.json` = lokaler Proxy).
   - **Deobfuscation-Datei für 3020500 vorhanden** (Play Console → App Bundle-Explorer → Deobfuscation): `mappingFile` ist in `release.yml` verdrahtet und der Upload-Schritt war grün, aber der Schritt hat `continue-on-error: true` und fehlende Datei erzeugt nur eine Action-Warnung — `check_status.py` zeigt Deobfuscation-Dateien nicht.
2. [ ] Beobachtung (extern/asynchron, nicht blockierend, Stand 2026-12-22 ungeklärt): F-Droid-Pickup von 3.2.5 — `fdroiddata`-Metadata `metadata/at.priv.graf.zazentimer.yml` listet Builds 3.2.2/3.2.3/3.2.4 (`CurrentVersion` 3.2.4 / 3020400, **kein 3.2.5-Eintrag**), `monitor.f-droid.org/builds/running` (Zyklus seit 2026-12-21 00:16 UTC) zeigt keinen `at.priv.graf.zazentimer`-Build — 3.2.5 ist **noch nicht aufgenommen/pending**. Referenz-APK `releases/download/v3.2.5/zazentimer.apk` liegt vor. Beobachtungspfad: fdroiddata-Metadata auf einen 3.2.5-Build prüfen, F-Droid-Monitor auf failed/non-reproducible Build.
3. [ ] #294: Melder-Bestätigung auf dem Samsung Galaxy A55 abwarten; im Namen des Eigentümers auf #294 kommentieren und das Issue erst danach schließen.
4. [ ] #296 Follow-ups aus Code-Review Runde 1 (non-blocking, siehe STATE.md: N1/N2 Test-Helfer + `performClick`-Assertions + Attempt-Logs; N3 `at.priv.graf.zazentimer.**.Hilt_*` + Invoke-Super-Audit als Release-Check, ART-API-23-Aussage ist Inferenz; N4 Java-Serialisierung `SessionBellVolume`/`Section` pinnen oder auf Parcelable/int-Array umstellen; N6 Build-Type `minifiedDebug` für R8-instrumentierte Tests).

## Current Branch
main
