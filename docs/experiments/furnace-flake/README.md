# Investigation: `fireFeedsOnlyAnIdleFurnace` (`ai/furnace-flake`)

## Status: **Not reproduced / NOT FIXED**
Per `docs/queue/big-tasks.md`, ran `python3 tools/lab.py A` **15 times** on `origin/main` (`b83b39a`) without a single failure in `workchecks.firefeedsonlyanidlefurnace`.

## Summary of 15 reproduction runs
- **15 / 15 runs**: `fireFeedsOnlyAnIdleFurnace` **passed**.
- Runs passing the entire suite: 1, 2, 7, 9, 11, 12, 13, 14 (8/15).
- Other failures observed (unrelated to furnace, already addressed in PR #420 `ai/stable-gestures-tests`):
  - Run 3: `lifethunderchecks.closestrikereactsthencoolsdown`
  - Run 4: `mindchecks.firepartnerrestsnearmagmathenwakes`
  - Run 5: `mindchecks.firepartnerrestsnearmagmathenwakes`, `dancechecks.partnersdanceonbeatwhilejukeboxplaysandstopwhensilent`, `mindchecks.hurtcomfortprotectandobey`
  - Run 6: `welcomebackgametest.welcomerunsandjumps`
  - Run 8: `dancechecks.partnersdanceonbeatwhilejukeboxplaysandstopwhensilent`, `welcomebackgametest.welcomerunsandjumps`, `mindchecks.hurtcomfortprotectandobey`
  - Run 10: `welcomebackgametest.welcomerunsandjumps`, `lifethunderchecks.closestrikereactsthencoolsdown`
  - Run 15: non-zero exit (disk filled by accumulated `build/fieldlab-*` disposable worlds; cleaned afterward).

## Diagnostic logging added
Because the flake did not reproduce in 15 runs, **no behavior was changed** and no timeouts or assertions were relaxed. Instead, trace-gated logging (`-Dcompanions.trace=true`, already enabled in `lab.py`) was added to pinpoint the cause on the next failure:
- `Helping.kt`: logs `FieldLab furnace scan`, `skip reason=retry|plan_null`, and `pick` for every furnace considered (plus `coal=none` when no eligible fuel drop is found).
- `FieldPlan.kt`: logs `FieldLab furnace reject reason=los_miss|check_zero` when a fuel job is refused.
- `WorkChecks.java`: `fireFeedsOnlyAnIdleFurnace` now reports `loadedLit`, `emptyLit`, `coal.isAlive()`, `dropCount`, and `trainerCoal` on failure.
