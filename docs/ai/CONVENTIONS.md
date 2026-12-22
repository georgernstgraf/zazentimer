---
type: Conventions
title: Conventions
description: Coding patterns, naming rules, and style agreements to follow.
tags: [knowledge, conventions]
generated: { by: opencode/knowledge-persistence, at: 2026-12-22T13:32:22Z }
status: stable
---

# Conventions

Coding patterns, naming rules, and style agreements for this project.
Follow these without question. Do not deviate unless explicitly told.

## Naming
- Use `ZMT_` prefix for Log tags in ViewModels and Services.

## State Management
- Use `MeditationRepository` for all timer-related state.
- UI components should observe `MeditationRepository.meditationState` via `StateFlow` (collected in ViewModels).
- Never use UI-level polling (e.g. `Handler.postDelayed` or `delay()` loops) to update timer views.

## Testing
- Use `ZazenClock` for all time-related logic.
- Instrumented tests must register `IdlingResourceManager.countingIdlingResource`.
- Prefer `StateFlow` over `LiveData` for new state streams to better support coroutine-based testing.
- **Always use pure Kotlin fakes** instead of heavy MockK mocks for core timer dependencies (`BellPlayer`, `MeditationRepository`, `AlarmScheduler`) to avoid OutOfMemoryErrors and JVM proxy-generation leaks in large test suites.
- **Always use `replaceText()` in Espresso tests**, never `clearText() + typeText()`. The latter causes a race condition where `typeText()` starts before `clearText()` finishes, resulting in duplicated characters (e.g., "UUpdated Session Name"). `replaceText()` atomically replaces the entire field content without going through the IME.
- **Call `meditation.release()` in `tearDown()` and at the end of each `runTest` block** to properly cancel Meditation's coroutine scope and clean up timer tasks.
- **Use `runCurrent()` between sequential `meditation.pause()` calls** to let the cooperative coroutine cancellations complete on the test dispatcher before launching a new ticker.
- **Jede Room-Migration braucht einen Test:** Zu jeder neuen `Migration(X, Y)` muss ein `RoomMigrationTest`-Fall existieren, der die Migration auf einer temporären V1-Datenbank mit realistischen Daten ausführt und Daten-Integrität + Schema-Korrektheit prüft. Die Migration muss direkt via `.migrate(db)` aufgerufen werden (nicht über Room Builder), um das exakte Laufzeitverhalten zu testen. Die Tests müssen zumindest umfassen: Daten-Erhalt, Schema-Korrektheit (PK NOT NULL, Indices, Default-Werte), und Indices-Existenz.
- **Deno-Tests unter `prisma/` müssen DB-free sein:** Pure Module unter `prisma/lib/` (z.B. `settlement.ts`) dürfen `db.ts` NICHT importieren — `db.ts:3` führt `await getPrisma()` beim Import aus und öffnet eine DB-Verbindung, wodurch jeder `deno test`-Import eine Live-DB benötigt. Halte testbare Logik in separaten puren Modulen; `deno test` läuft aus `prisma/` heraus.

## Test Infrastructure
- API levels for instrumentation tests are defined in `gradle.properties` (`zazentimer.test.apis`).
- `scripts/run-instrumentation.sh` reads API levels dynamically — never hardcode them.
- Hostname-specific API lists use `zazentimer.test.apis.<hostname>` keys in `gradle.properties` (e.g., `zazentimer.test.apis.claw=34`).
- Shared test utilities (ScreenRobot, IdlingResource, PreFlightRule) live in `src/testFixtures/`.
- `DevicePreFlightRule` is applied in `HiltTestRunner.onStart()` to ensure screen is awake and animations disabled.
- Android Test utilities use `java-test-fixtures` via `testFixtures { enable = true }` in AGP, NOT the standalone plugin.
- **`am instrument` over `connectedDebugAndroidTest`**: Always use `am instrument -w -e class <classes> <test_package>/<runner>` instead of `connectedDebugAndroidTest`. The Gradle runner ignores `ANDROID_SERIAL` and runs on ALL connected devices simultaneously. `am instrument` targets exactly one device via `adb -s $SERIAL`.
- **Dynamic runner discovery**: Extract `TEST_PACKAGE` and `RUNNER` from `adb shell pm list instrumentation | grep zazentimer` after APK install. Never hardcode `HiltTestRunner` or test package names — they depend on build variant (debug suffix).
- **Two-phase test execution**: Phase 1 runs all tests except `BackupRestoreInstrumentedTest`. Phase 2 runs `BackupRestoreInstrumentedTest` last. A corrupted DB from backup restore must not block other tests.
- **Physical device preferred**: `resolve_physical_device()` checks `adb devices` for non-emulator devices first. If found, uses that device. Only falls back to emulator if no physical device is connected.
- **Source-tree class discovery**: Phase 1 classes are discovered from `app/src/androidTest/kotlin/at/priv/graf/zazentimer/*Test.kt`, excluding `AbstractZazenTest`, `BackupRestoreInstrumentedTest`, and `BackupTest`. No hardcoded class lists.
- **Backup test self-provisions fixture**: `BackupRestoreInstrumentedTest` copies the fixture from `app/src/androidTest/res/raw/zentimer_backup_room_v2.zip` to the test's `zipFile` in `@Before`. No `adb push` needed (the old push to `/sdcard/Download/` failed on API 30 scoped storage — see #289). The raw resource is accessed via `InstrumentationRegistry.getInstrumentation().context.resources.openRawResource(TestR.raw.zentimer_backup_room_v2)` (test context, aliased `TestR`).
- **Launching long-running instrumentation test runs**: Use `nohup` with background execution for full 14-API matrix runs:
  ```
  nohup scripts/run-instrumentation.sh > logs/full-run-$(date +%Y-%m-%d).log 2>&1 &
  ```
  Monitor with:
  - `ps aux | grep run-instrumentation | grep -v grep` — is it still running?
  - `fuser logs/* 2>/dev/null` — which log file is actively being written (identifies current API level)
  - `tail -20 logs/full-run-$(date +%Y-%m-%d).log` — latest combined output
  - `ls -la logs/api*-$(date +%Y-%m-%d)*.log` — which per-API logs exist and their sizes
  - `scripts/summarize-tests.sh` — formatted report after completion
  - The script prints a heads-up banner on full green runs (no auto-tag — commit first, then tag manually: `git tag tested-$(date +%F)`)
  - The script is fail-fast by default; use `--continue-on-error` to run all levels even if some fail
  - The repo must be clean (no dirty git) before the script starts
  - **Never use the `echo ... | at now` pattern from the bash tool** — `nohup &` works because the background process outlives the tool's shell
- **Monitoring test runs**: Use `scripts/summarize-tests.sh --date YYYY-MM-DD` to get an at-a-glance report. Check process liveness with `ps aux | grep -E "(gradle|emulator|run-instrument)" | grep -v grep`.

## Database
- All asynchronous DB operations in `DbOperations` must be wrapped with `withIdling { ... }` to ensure Espresso synchronization.
- Bell references use the `bells` table (`id`, `name`, `uri`, `is_builtin`). Sections and session_bell_volumes reference bells via `bellId` FK exclusively — no `bell`/`bellUri` duplicate columns.
- New sections must have a valid `bellId` before insert. `DbOperations.insertSection()` defaults `bellId=0` to the demo bell via `getBellByUri()` to satisfy FK constraint.
- Sessions use `rank` column for persistent ordering. Query: `ORDER BY rank, name COLLATE NOCASE`. New sessions get `rank = MAX(rank) + 1`.
- `sanitizeBellUris()` runs at every startup in `ZazenTimerActivity.onCreate()` (and after manual restores). It is the sole bell-sync function. Syncs builtin bells with `BuiltinBells.definitions()` (pure config), removes orphaned bells (reassigning sections to demo), and enforces strict 1:1 mapping for custom bells with disk.
- **FK constraint testing**: Any unit test that creates sections must first insert a bell row and set `bellId` to the valid ID.
- **Migration snapshots**: Every Room migration that modifies table schemas must include index creation statements for all indices in `@Entity`. Room validates full schema after migration.
- Column order in SQLite is cosmetic — Room maps by column name, not position. Reordering columns in a migration is harmless.
- **Session rank persistence**: Session ranks are saved in TWO places: (1) `MainFragment.onPause()` via an application-scoped `CoroutineScope` — the lifecycle safety net that fires on navigation/pause; (2) `MainFragment.suspendUpdateSessionList()` at the TOP (before clearing and reloading from DB) — prevents the in-memory drag order from being overwritten by stale DB data when actions like Add/Delete/Duplicate call `updateSessionList()`. Both assign `sessions[i].rank = i` and call `sessionRepo.updateSession()`.
- **Session list selection**: Use full-list refresh (`for (i in items.indices) notifyItemChanged(i)`) instead of tracking `previous`/`selectedPosition` for targeted `notifyItemChanged`. This avoids stale-index bugs when `removeItem`/`insertItem`/`moveItem` shift the backing list without updating selection state. The cost (N rebinds) is negligible for typical session counts (~10). Applies to both `setSelectedPosition()` and the in-adapter click listener.
- **After backup restore, call `sanitizeBellUris()`**: `SettingsFragment.doRestore()` calls `dbOperations.sanitizeBellUris()` after a successful backup restore. This ensures bell URIs are normalized for the current app's package name, builtin bells match `BuiltinBells`, and custom bells have a strict 1:1 mapping with files on disk. Never skip this step — the database may have stale URIs from a different build type or app version.

## Bell Data Architecture
- **DB is the single source of truth for bells.** No in-memory cache (the old `BellCollection` singleton was removed in #270 — it raced with the DB and caused FK crashes). All bell reads go through `BellDao`/`BellRepository`/`DbOperations` (all `suspend`).
- **`BuiltinBells` is pure config, not state.** `audio/BuiltinBells.kt` is an `object` with `definitions(): List<BellSeed>` (8 built-in bells mapping raw resource IDs to name string resources), `resourceUri(context, rawResId)`, and demo-bell constants. No `initialize()`, no mutable fields, no `Context` state.
- **`BellEntity` is the only bell representation.** There is no separate `Bell` business object. `GongListAdapter` is `ArrayAdapter<BellEntity>`, `Audio.playAbsVolume(uri: Uri?, volume: Int)` takes the URI directly, and `BellPlayer` uses `BellEntity.uri` from `getBellById`.
- **Demo bell fallback throws, never returns 0.** `SessionRepository.fallbackBellId()` and `SectionRepository.fallbackBellId()` throw `error("No builtin bells in database")` if no demo bell exists. The old `?: 0` silently corrupted FK references.
- **Demo bell lookup by name.** `BellDao.getBuiltinByName(name)` finds the demo bell via `context.getString(BuiltinBells.DEMO_BELL_NAME_RES)`. No extra DB column needed.

## Release Workflow
Manual process (no release script — the historical `scripts/release.sh` reference was a stub that was never created).

1. Bump `versionCode` + `versionName` in `app/build.gradle.kts`. versionCode follows `<major><minor 2-digit><patch 2-digit>00` (e.g. 3.2.0 → 3020000). `.github/workflows/release.yml` computes versionCode from the tag with the same formula — keep them in sync.
2. Sync `.fdroid.yml`: update `CurrentVersion`, `CurrentVersionCode`, and the single `Builds:` entry (`versionName`, `versionCode`, `commit: vX.Y.Z`). Version is static in `build.gradle.kts` (no `gradleprops` — the dynamic-version era ended in #242). Do NOT quote `versionName:` or `CurrentVersion:` (per F-Droid Metadata conventions below).
3. Update `distribution/whatsnew/whatsnew-en-GB` with curated "What's new" text (Play Store reads this via `r0adkll/upload-google-play@v1`'s `whatsNewDirectory` parameter). Keep lines ≤80 chars; the file is plain text.
4. `git add . && git commit -m "chore: bump version to X.Y.Z"`
5. `git tag vX.Y.Z`
6. `git push origin main vX.Y.Z` — pushing the tag triggers `.github/workflows/release.yml` → build → sign → upload to Play Store production track (status: completed, full rollout, live to all users immediately) **and** `.github/workflows/fdroid-apk.yml` (signed reference APK for the GitHub release). The Play upload step carries `continue-on-error: true`, so verify the run manually with `gh run view` **and** confirm the upload with `.venv/bin/python3 scripts/play_store/check_status.py` (production `completed`, expected versionCode/versionName) rather than relying on the workflow's overall green status.
7. F-Droid's `AutoUpdateMode: Version` + `UpdateCheckMode: Tags` picks up the new tag automatically; the in-repo `.fdroid.yml` is the build recipe. An MR in `fdroiddata` is only needed for the initial submission (done in #242) or metadata config changes — not for routine version bumps.
8. **Release minimum standard (since 3.2.5, #296):** `isMinifyEnabled = true` + `isShrinkResources = true` in `app/build.gradle.kts`; `app/proguard-rules.pro` keeps `SourceFile,LineNumberTable`, renames the source file to `SourceFile`, and keeps the Navigation fragments plus the `Hilt_*` generated base classes (never add `-dontobfuscate`/`-dontoptimize`, never hollow out shrinking/obfuscation); `.github/workflows/release.yml` uploads `mappingFile: app/build/outputs/mapping/release/mapping.txt` to Play and archives it as `release-mapping`. After a release build, verify on the artifacts: fresh outputs (delete `app/build/outputs/*/release` first), `r8.json` in the AAB (`noShrinkingPercentage`/`noOptimizationPercentage`/`noObfuscationPercentage` ≤ 75, `isShrinkingEnabled`/`isOptimizationsEnabled`/`isObfuscationEnabled` = true), `mapping.txt` with line ranges, unminified DEX size, deterministic double build (identical SHA-256 of AAB and APK), and a release smoke on **API 35 and API 23** (all nav targets; uninstall the release package before stopping the emulator). Workflow changes must be in the tagged commit (tagged-tree rule); `-PversionCode`/`-PversionName` in `release.yml` are ineffective — the hardcoded bump in the tagged tree is authoritative.

## F-Droid Metadata
- **Active submission MR:** https://gitlab.com/fdroid/fdroiddata/-/merge_requests/39945 (New App: Zazen Meditation Timer). Use `glab` CLI (authenticated as `schurlix`) for all GitLab API access — `gh` only works for GitHub. The MR metadata lives at `metadata/at.priv.graf.zazentimer.yml` in the fdroiddata repo; the app repo's `.fdroid.yml` is the build-recipe template that `AutoUpdateMode: Version` reads on new tags.
- `.fdroid.yml` in project root contains the F-Droid build recipe.
- `prebuild:` must be a single line (not a YAML list).
- `versionName:` and `CurrentVersion:` must NOT be quoted.
- Use `gradle: - yes` (not explicit task names) — F-Droid handles task selection.
- `subdir: app` is required so F-Droid finds the APK output.
- `scandelete:` must list `app/src/androidTest/res/raw` and `app/src/test/resources/backups` — these contain binary blobs (backup ZIPs, audio fixtures) that F-Droid's scanner flags.
- Reproducible builds: `Binaries:` (signed reference APK URL) + `AllowedAPKSigningKeys:` (release signing key hash). The reference APK is published from `.github/workflows/fdroid-apk.yml`, separate from the Play AAB pipeline.
- `AutoUpdateMode: Version` + `UpdateCheckMode: Tags ^v` + `UpdateCheckData` regex extracts versionCode/versionName from `app/build.gradle.kts` on new tags.
- `SOUND_LICENSES.md` documents audio asset licensing for F-Droid compliance.
- Backup test ZIP files live in `app/src/test/resources/backups/` with `_old` suffix. Do NOT place ZIP files in `databases/` — F-Droid scanner flags them as binary blobs.
- **Fastlane `short_description.txt` must be < 80 characters** (F-Droid enforces this; Play Store allows 80). The summary is pulled from the app repo's `fastlane/metadata/android/en-US/` structure, NOT from the fdroiddata metadata file.

## Prisma — Device DB
- `prisma/desired/schema.prisma` is **human-only** — hand-crafted SOLL schema. Never auto-generate or edit by agent.
- `prisma/current/schema.prisma` is auto-generated by `prisma db pull --force` from the device DB (IST schema).
- `prismaCheckSchema` diffs the two — a non-zero exit signals that the device DB has drifted from the desired schema. This is expected after migrations until the human updates `desired/`.

## Voting API + Frontend
- `prisma/voting_api.tsx` enthält alles: API-Routes + JSX-Komponenten + htmx-Fragmente. Eine Datei, solange es kompakt bleibt.
- JSX-Import: `compilerOptions: { jsx: "precompile", jsxImportSource: "hono/jsx" }` in `deno.json`.
- CDN-Dependencies: Pico CSS (`@picocss/pico@2`) + htmx (`htmx.org@2.0.4`). Keine npm-Installation.
- DB-Pattern: Lazy Singleton aus `lib/prisma.ts` — `getPrisma()` cached den Client, WAL Mode aktiviert.
- htmx-Fragment-Routes erben denselben Host/Port, unterscheiden sich nur im Pfad.
- Alle Frontend-Seiten nutzen `<Layout>` als Wrapper (Navigation + CDN-Imports).
- `LevelBadge`: 1=red, 2=orange, 3=yellow, 4=light-green, 5=green (Pico CSS Farb-Variablen).

## Prisma — Translation DB
- `prisma/translations/schema.prisma` uses Prisma Client generator with `runtime = "deno"` and `output = "../generatedprismaclient"`. Never use Node.js/npm.
- Deno import map alias: `"prismaclient": "./generatedprismaclient/client.ts"` in `prisma/deno.json`.
- **Type-checking**: Always run `deno task check` from within `prisma/` (uses `--config=deno.json`). Never use standalone `deno check` from the project root — it cannot resolve the `prismaclient` alias.
- `prisma generate --schema=translations/schema.prisma` outputs client to `prisma/generatedprismaclient/`.
- All Prisma CLI operations use `deno run -A npm:prisma@^6.19.3` (via `prisma/deno.json` tasks).
- Translation DB is NOT auto-pulled from device — schema evolves by hand (like `desired/`).
- Confidence `CHECK(confidence BETWEEN 1 AND 5)` is raw SQL in init migration's `CREATE TABLE`, not Prisma-level constraint.
- Seed scripts must be idempotent: use `upsert` (unique fields only), never `create`. Run multiple times safely.
- `supported_languages.json` is the single source of truth for supported languages — manually curated, shape `{ bcp_47, posix_code, iso_639_3, directory, english_name, whisper_response }[]`. Add/remove languages by editing this file and running `deno task seed`.
- `llmmodels_master.json` is the single source of truth for LLM models and their providers — manually curated, shape `{ name: string, providers: string[] }[]`. Both `seed.ts` and `translate.ts` import it via `import masterModels from "..." with { type: "json" }` (static import, no runtime file reading). The seed reads model names and `deleteMany`s DB models not in the list (cascade-deletes votes + proficiencies). `translate.ts` builds `MODEL_PROVIDERS` from the `providers` arrays.
- `whisper_languages.json` is a static 100-entry map from Whisper `tokenizer.py` — update only if Whisper adds languages.
- Three non-unique columns by design: `iso_639_3` (por/srp/zho have multiple regions), `whisper_response` (regional variants share same response), and confidence `Int` with CHECK (not enum, avoids alphabetical sort).

## Database — SQLite CHECK constraints
- CHECK constraints on `CREATE TABLE` only. `ALTER TABLE ADD CHECK` is NOT supported by SQLite in Prisma's migration engine.
- Put CHECK constraints directly in the init migration's SQL, not in separate migration files.
- Confidence `Int` with CHECK — never use Prisma enum for numeric ranges (SQLite sorts enums alphabetically).

## Translation Pipeline (#202)
- Shared Prisma DB queries in `prisma/lib/db.ts` — verwendet von `translate.ts`.
- Orchestrator at `prisma/translate.ts` — nistete Loop `for model × for locale → dispatch → verify → store`.
- `prisma/lib/opencode_client.ts` — HTTP Client für opencode Server (`createSession`, `sendMessage`, `closeSession`).
- `prisma/lib/verify.ts` — Output-Verifikation: JSON-Struktur, Keys, null erlaubt, Placeholder-Check.
- One opencode session per (model, locale) pair. `terminateSession()` (abort + delete) is called via `try/finally` on ALL exit paths (success, timeout, quota, retry exhaustion). `abortSession()` sends `POST /session/{id}/abort` to interrupt the running fiber; `closeSession()` sends `DELETE` to remove session storage.
- `--all` runs haben 10 Minuten Timeout. Erreichte Sessions sind dauerhaft in DB (Idempotenz via `getExistingVotes`-Check).
- Output-JSON erlaubt `"translation": null` für unbekannte Strings → kein Vote, kein Fehler.
- Proficiency (1-5) ist Pflicht. Fehlt sie → `Deno.exit(1)`. Keine halben Sachen in der DB.
- Translate-Ergebnis-Log: `stringCount` (Votes mit nicht-leerem Text) / `emptyCount` (Votes mit `""`) / `skippedMasterString` (nur geloggt wenn >0). Null-Responses vom LLM zählen auf `emptyCount`.
- Provider-Label-Format im Language-Start-Log: `"to only provider (opencode-go)"` wenn das Model nur einen Provider hat, sonst `"to opencode (rank 1/4)/gemini-3.5-flash"`.
- `MODEL_PROVIDERS` in `prisma/translate.ts` is built from `llmmodels_master.json` at import time — no hardcoded model-provider mapping in code. `buildFallbackChain()` durchläuft diese Liste und filtert gegen `fetchAvailableModels()`.
- Verify-Fehler bei Translate/Proficiency enthalten den Roh-Output (erste 200 Zeichen) + den eigentlichen Fehlertext, damit das Model auf Retry seinen Fehler selbst diagnostizieren kann.
- Translate/Proficiency Skills erlauben jetzt das Lesen der Output-Dateien (`translate-output.json`, `proficiency-output.json`) für Retry-Diagnose.
- `validateDatabaseConsistency()` runs unconditionally at translate startup: checks models, languages, and master strings against DB. Aborts only if source files have items MISSING from DB (not for extras in DB). Shared consistency functions (`checkModelConsistency`, `checkLanguageConsistency`, `checkMasterStringConsistency`) live in `db.ts`, used by both `translate.ts` and `seed.ts`.

## Translation Scoring Constants
- `SETTLED_SCORE_THRESHOLD = 7`: string is "settled" (no more votes needed) when best translation score >= 7. Override via `--settled-threshold <N>` CLI flag. Lives in `prisma/lib/settlement.ts` (pure, DB-free) as the single source of truth alongside `isSettled(score)`; `db.ts` re-exports it and `voting_api.tsx` imports `isSettled` from there, so the dashboard and data layer cannot diverge (#271).
- `TRANSLATION_SCORE_THRESHOLD = 3`: minimum score to export a translation or return it from `getTranslation()`.
- `MIN_VOTE_PROFICIENCY = 2`: default for `--min-proficiency` — models below this are never asked to translate.
- `byScoreThenCount`: shared comparator (score primary, modelCount tiebreak) used in all ranking sorts. Never duplicate sort logic.
- Proficiency filter removed from scoring: all models with a proficiency record contribute their level to the score. The `--min-proficiency` gate at request time is the single control.

## Translation Export
- `prisma/export.ts` generiert ALLE `values-*`-Verzeichnisse im Target komplett neu aus der Voting-DB.
  Vorherige `values-*`-Verzeichnisse werden gelöscht — der Export ist die autoritative Quelle.
- `--target=<pfad>` ist Pflicht (z.B. `../app/src/main/res`).
- Languages are exported if they have at least one translation scoring >= `TRANSLATION_SCORE_THRESHOLD`. Languages with no qualifying translations are skipped (no directory created).
- A language NOT in `supported_languages.json` CAN still be exported if its translations meet the threshold.
- Ausgabe ist alphabetisch nach Key sortiert für deterministische, diff-freundliche Deltas.

## Detekt
- `./gradlew detekt` must exit 0 before any commit. Zero violations policy.
- Use `@Suppress("TooManyFunctions")` for classes that are cohesive but exceed function limits (e.g., main Activity, core business logic).
- Extract helper classes when extraction improves readability; don't extract purely to satisfy detekt thresholds.
- Use `@Suppress("MagicNumber")` sparingly — prefer extracting to named constants even for color/dimension values.
- Use `@Suppress("ConstructorParameterNaming")` for Room Entity classes where snake_case column names (such as `fk_session`) are conventional.

## Instrumented Test Reliability
- Grant `POST_NOTIFICATIONS` via `adb shell pm grant` in test `@Before` for APIs 33+.
- Never use `Dispatchers.Main` inside `runBlocking` on the main thread — use `withContext(Dispatchers.Main) { }` inside a non-dispatched `runBlocking` instead.
- Call `DevicePreFlightRule.execute()` in `HiltTestRunner.onStart()` wrapped in try-catch for resilience.
- Use `execution = "HOST"` in `build.gradle.kts` when the `am instrument` path is used (no orchestrator APK).
- Keep emulator memory at `-memory 2048` to avoid `systemd-oomd` kills.
- **Never use `SystemClock.sleep()` in tests**: Use `Espresso.onIdle()` after UI actions, `UiAutomator Until.hasObject()` for polling. `SystemClock.sleep` blocks the main thread and prevents JUnit `Timeout` rule from working.
- **Never call `Espresso.onIdle()` in `@Before`**: Causes `TestLooperManager already held`. DB ops in `onActivity {}` are synchronous — no idle wait needed.
- **All test classes must extend `AbstractZazenTest`**: Provides `Timeout(2, MINUTES)`, `hiltRule`, and `activityRule`. Never duplicate these rules.
- **Overflow-menu interactions use retry-based opening**: `ScreenRobot.clickToolbarOverflowItem` calls `onIdle()` first, then retries the open-and-find sequence 3 times (re-opening the overflow if the target item isn't found). After screen-transition navigations that precede overflow interactions (e.g. `SettingsPage.clickManageBells`, `SessionEditPage.clickAddSection`), call `onIdle()` so fragment transactions settle before the next overflow open. (See #293.)
- **`@HiltAndroidTest` annotation is NOT inherited**: Every test class needs its own `@HiltAndroidTest` annotation AND the `import dagger.hilt.android.testing.HiltAndroidTest`. ktlintFormat removes the import as "unused" — always verify with `compileDebugAndroidTestKotlin` after `ktlintFormat`.
- **Use `inRoot(isDialog())` for AlertDialog interactions**: On API 36+, the system enforces edge-to-edge (`EDGE_TO_EDGE_ENFORCED`), which can cause activity windows to lose focus when `AlertDialog` appears. Espresso's default root matcher requires window focus, causing `RootViewWithoutFocusException`. Use `.inRoot(isDialog())` to target the dialog root directly. Import: `import androidx.test.espresso.matcher.RootMatchers.isDialog`. **Apply to EVERY dialog-button click**, not just the obvious ones — `android.R.id.button1`/`button2` (AlertDialog positive/negative), `R.string.action_delete`/`action_ok`/`action_cancel` (text-matched dialog buttons), and any `TimePickerDialog`/`DatePickerDialog` confirmation. Existing violations: `SectionEditTest.kt:70` and `MeditationServiceTest.kt:100-108` were fixed in #292. Audit any new dialog click via `rg "withId\(android\.R\.id\.button[12]\)|withText\(R\.string\.action_(delete|ok|cancel)\)" app/src/androidTest/` — every match must chain `.inRoot(isDialog())`.
- **Negative assertions need positive corroboration**: a `verifyBellNotListed(name)` alone does NOT prove "import failed correctly" — it could pass if the import never started (button click missed, SAF intent never delivered, etc.). Pair every negative assertion with positive evidence: (1) production catch block must `Log.w(TAG, "...", e)`; (2) test asserts a side effect that ONLY the failure path produces (e.g., partial file deleted by importer's `finally`, logcat contains the `Log.w` line, no process crash). Reaching assertions without process crash IS proof the catch ran (uncaught exceptions crash the test process). (See #291.)
- **Indirect Toast verification pattern (API 31+)**: Android Toast windows are invisible to UiAutomator (PITFALLS). To verify a Toast-based failure path: (1) production catch block writes `Log.w(TAG, "Bell import failed", e)`; (2) test asserts side effects (bell NOT in list + partial file absent); (3) `rg "ZMT_<TAG>" logs/api<level>-<date>-logcat.txt` shows the catch-block log fired. No need for Toast-text assertion; the log + side effects are sufficient and far more reliable.
- **Catch `BellImportException` around every `BellValidator.validate()` in background paths**: `BellValidator.validate` throws on invalid audio. In UI-initiated flows (e.g., `ManageBellsFragment` import handler) the catch shows a toast — fine. In background startup flows (`BellSanitizer.importOrphanedBellFiles`, future sanitize paths) the catch must `Log.w`, delete the corrupt file, and continue — an uncaught throw here bricks the app on every launch. (See #291.)
- **Bell DB tests**: Always seed at least one builtin bell via direct `bellDao.insert(BellEntity(...))` or `dbOperations.insertBell(...)`. For `fallbackBellId`/demo-bell tests, seed the demo bell by name: `context.getString(BuiltinBells.DEMO_BELL_NAME_RES)` with `isBuiltin=true`. Insert custom bells with `isBuiltin=false` and `file://` URIs.
- **ManageBellsPage pattern**: Use `RecyclerViewActions.actionOnItem<ViewHolder>(withBellName(name), clickChildViewWithId(R.id.deleteButton))` to find and click delete for a specific bell. Custom matcher `withBellName()` checks `R.id.bellName` text on each item. `hasSibling()` from Hamcrest is NOT available — use custom TypeSafeMatcher instead.
- **Fresh PrismaClient for blocking endpoints**: In `prisma/lib/db.ts`, `getLanguageById()` and `getMasterStringById()` call `prisma = await getPrisma()` on every invocation (not just module-level init). This avoids Prisma v6 library engine's intermittent internal blocking with a singleton.
- **getEvaluation() return includes modelDetails**: Each entry contains `modelDetails: {name, level}[]` for tooltips, plus `modelNames: string` (comma-joined, backwards compatible).
- **getVotesGrouped() returns master_stringsId**: Enables linking to `/strings/{id}` detail pages.
- **WAL checkpoint after translate batches**: `dispatchTranslate()` runs `PRAGMA wal_checkpoint(TRUNCATE)` after each successful store cycle to prevent WAL bloat and reader blocking.


## Play Store Automation
- Service Account key is located at `google/play-api-key.json` in the repo root (resolved by `scripts/play_store/*.py` as `../../google/play-api-key.json` relative to the script; verified 2026-12-22, #296) or provided via GitHub Secrets for CI.
- The Python environment is managed in the project root under `.venv/`.
- Automation scripts are located in `scripts/play_store/`:
    - `setup.sh`: Bootstraps the local `.venv`.
    - `check_status.py`: Lists current tracks and releases.
    - `update_notes.py`: Updates release notes for a specific track. Usage: `.venv/bin/python3 scripts/play_store/update_notes.py <track> <notes> [language]`
    - `activate_bundle.py`: Re-activates a specific version code in a Play track if it was deactivated (defaults to `production`; pass e.g. `--track alpha` for a still-configured testing track).

- **No Automated Blind Scripts**: The LLM performs translations interactively with explicit Zen meditation context. Script-based, context-free automated translation of meditation-specific strings (e.g. via Google Translate API, MyMemory, or any batch script) is **strictly forbidden**. Every locale must be translated by an LLM sub-agent that understands Zazen, Kinhin, mindfulness, and singing-bowl terminology.
- **Extremely Strict LLM Instructions**: When using LLMs for translation, you **MUST** provide extremely precise instructions regarding XML tags and placeholders (`%s`, `%1$d`, `&lt;`, `&gt;`). LLMs often corrupt these in low-resource languages, leading to runtime formatting crashes.
- **Explicit Fallback Rule**: Explicitly prompt any translation sub-agent: *"If you do not have high confidence in this specific language, or if you cannot guarantee that EVERY placeholder will be preserved exactly, you MUST leave the string in English. Guessing or hallucinating will cause the application to crash."*
- **Translation Workflow**: `prisma/translate.ts` liest den englischen Master `strings.xml`, seeded die Strings in die Voting-DB und führt autonom das LLM-Voting durch (per-skill Sub-Agents). Die DB ist die zentrale Autorität für alle Übersetzungen. Nach einem Translate-Lauf wird die DB via `deno task savetranslationstogit` als SQL-Dump versioniert. `prisma/export.ts` regeneriert die `values-*`-Verzeichnisse komplett aus der DB.
- Always use `R.string` — never hardcode user-facing text in Kotlin, XML, or navigation graphs
- Mark programmatic strings as `translatable="false"` in XML
- Never add `abc_*` strings — those come from AndroidX automatically
- Use `@string/` references in layout XML and navigation graphs
- Verify placeholder counts match after translation

## Opencode HTTP API
- System prompt und Model werden **per Message** gesendet (`POST /session/{id}/message`), nicht bei Session-Erstellung (`POST /session {}`).
- Model-Ref Format: `{ providerID: "opencode", modelID: "gpt-5.5" }` — getrennt von Provider, nicht der Gesamt-Slug.
- `sendMessage()` response: aus `parts[]` den Eintrag mit `type: "text"` extrahieren (nicht `parts[0]`).
- Bei Retry in derselben Session: `system` wird **immer** mitgesendet (SKILL_TRANSLATE/SKILL_PROFICIENCY), nicht nur beim ersten Request. Das Model behält so auch auf Retry vollen Kontext.
- Auth: Basic Auth mit `OPENCODE_SERVER_USERNAME`/`OPENCODE_SERVER_PASSWORD`.

## Emulator Scripts
- `start-emulator.sh` and `stop-emulator.sh` are sourceable libraries. Use `[[ "${BASH_SOURCE[0]}" == "${0}" ]]` guard for standalone mode.
- `emulator_launch(avd, serial, logfile, ...flags)` requires a logfile parameter. Callers pass `-noaudio`, `-wipe-data` etc. explicitly.
- By default, `run-instrumentation.sh` starts emulators with no snapshot flags (`SNAPSHOT_FLAG=""`) — emulators load existing `default_boot` snapshots on startup and save state on shutdown, preserving system configuration changes. Use `--cold-boot` for `-no-snapshot` (no snapshots at all, full cold boot).
- `-noaudio` must be passed by callers based on display state (Xvfb vs real X11); it is NOT auto-detected in emulator_launch.
- New emulator-management scripts (`run-instrumentation.sh`, `create-emulator-snapshots.sh`) source `start-emulator.sh` and `stop-emulator.sh` — do NOT duplicate functions.
