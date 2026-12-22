## Knowledge Bootstrap
Before starting any task, read the following files in order:
1. `docs/ai/HANDOFF.md` ← **read first, act on it**
2. `docs/ai/CONVENTIONS.md`
3. `docs/ai/DECISIONS.md`
4. `docs/ai/ARCHITECTURE.md`
5. `docs/ai/PITFALLS.md`
6. `docs/ai/STATE.md`
7. `docs/ai/DOMAIN.md` (if task involves business logic)
8. `docs/ai/ONBOARDING.md` (if setting up the development environment)
9. `docs/ai/HISTORY.md` (reference only — read last, as needed)

**Active vs Historical Knowledge Rule:** Active files (1–7) represent the current, absolute truth of the codebase at HEAD. No stale/superseded narrative is allowed in these files. All historical choices, superseded decisions, and fixed-bug pitfall logs are moved to `HISTORY.md` (9) to keep active documentation compact, accurate, and free of clutter.

If `HANDOFF.md` contains open tasks, complete them before starting

## Mandatory Pre-Flight Checks
Before running any emulator or test command:
1. **Read `docs/ai/` knowledge files first** (per the bootstrap order above)
2. **Export the X environment first** — `DISPLAY` **and** `XAUTHORITY` (subagent shells start without either): `export DISPLAY=:0; export XAUTHORITY="$(systemctl --user show-environment | sed -n 's/^XAUTHORITY=//p')"`; verify with `xdpyinfo >/dev/null`. `scripts/run-instrumentation.sh` does **not** start Xvfb automatically on `think` (Xvfb is not installed there): with an empty `$DISPLAY` it silently reports `Instrumented tests SKIPPED` and exits 0 with the unit-test result — always check the `Test Summary` for `Display: real` and per-API `PASS` plus the logcat files (see PITFALLS). Missing X access = stop and report.
3. **Use `scripts/run-instrumentation.sh`** — never manually reimplement emulator/gradle/test logic inline
4. **Never use `-no-window`** with the Android emulator — use a real `$DISPLAY` (Xvfb is not installed on `think`, see #2) instead
5. **Never use `-target google_apis`** — removed in emulator 36.5.10 (PITFALLS #73)

## Workflow Skills
- **Issue management:** Use the `issue-workflow` skill for all GitHub issue operations (start, commit, finish).
- **Knowledge persistence:** Use the `knowledge-persistence` skill to persist session context into `docs/ai/` files after meaningful changes or when wrapping up.

## Project-Specific Constraints
- **Trunk-based development with tag-based releases.** Commit directly to `main`. No branches, no PRs. Push a `v*` tag to trigger release workflow.
- Agent work is considered complete only if the application successfully starts in the emulator.
- **The main agent must not create any code.** Its sole task is to orchestrate sub-agents that solve sub-issues. Delegate all implementation work to Task agents.

## Destructive Git Operations — STRICT RULES

- **NEVER run `git checkout -- <file>` or `git restore <file>`** to discard uncommitted changes, unless the changes were made by the agent itself in the current task.
- **NEVER run `git stash drop`, `git reset --hard`, `git clean -fd`, or any command that permanently discards work.**
- If you find unexpected dirty files that don't belong to the current task, **stop and ask the user** before touching them. The user may have pending work.
- When orchestrating multiple sub-agents, each agent must only modify files within its scope. Review `git diff` output carefully and **preserve any unrelated changes**.

## Fixing Instrumented Test Failures

1. Run: `scripts/run-instrumentation.sh`
2. If exit code 0: all tests green, done
3. If exit code 1: build failure, analyze and fix
4. If exit code 2: test failure at specific API level
   - Analyze the failure output
   - Run targeted: `scripts/run-instrumentation.sh --api <level>`
   - Fix the issue
   - Commit with issue reference
   - Go to step 1 (full fail-fast run to verify)
5. Maximum 100 iterations. If not green after 100, report remaining failures.

Guard rails:
- If the SAME test fails with the SAME error twice in a row, the fix was wrong. Stop and escalate instead of looping.
- Commit after each verified fix.
- No auto-tag: `tested-YYYY-MM-DD` tags are created manually on the verified commit (after a full green run with real display and no `--api` switch); the auto-tag mechanism was removed in #289 (see `docs/ai/DECISIONS.md`).

