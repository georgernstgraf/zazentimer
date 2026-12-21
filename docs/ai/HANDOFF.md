---
type: Handoff
title: Handoff
description: Open tasks for the next agent session.
tags: [knowledge, handoff]
generated: { by: opencode/knowledge-persistence, at: 2026-12-21T23:35:00Z }
status: stable
sources:
  - id: issue-295
    resource: https://github.com/georgernstgraf/zazentimer/issues/295
    title: "Play Console: deprecated edge-to-edge APIs via Material dialogs (release 3020300 / 3.2.3)"
---

# Handoff

## Open Tasks
1. [ ] Owner: Play Console „Deprecated APIs“ für 3020400 sichten — Material-Startpunkte (`BottomSheetDialog.onCreate`, `EdgeToEdgeUtils.applyEdgeToEdge`, `SheetDialog.onCreate`) müssen leer sein; bei `androidx.*`-Startpunkten (`EdgeToEdgeApi*`, `WindowCompat`) separates Follow-up-Issue anlegen (#295).
2. [ ] Owner-Entscheidung / bei Freigabe umsetzen: Release 3.2.5 schneiden, um `faa4529` (Swipe-Undo-Adapter-Fix) + `01eebd1` (Undo-Tests) auszuliefern; vorher volle 14-API-Matrix verifizieren (siehe #296).
3. [ ] #294: Melder-Bestätigung auf dem Samsung Galaxy A55 abwarten; im Namen des Eigentümers auf #294 kommentieren und das Issue erst danach schließen.

## Current Branch
main
