# Cleanup: Remove Simulated Cut and `tools/mine-probe` (`ai/solid-cleanup`)

## Removed dead code (no change in gameplay)
- Deleted `tools/mine-probe/` (`MineProbe.java` and `fabric.mod.json`).
- `Session.kt`: removed `gatherTarget`, `gatherStage`, `requiresReturn = gatherTarget != null` (now `false`), the unreachable `else if (gatherTarget != null)` branch, and the `sim_done` / `cut_sim_done` messages.
- `Targeting.kt`: removed the dead `gatherMode` parameter and `if (gatherMode)` block.
- `Companions.kt`: removed the dead `gatherMode` parameter from `start()` and its call sites.
- `VoiceHud.kt`: simplified the `session.*` filter (no longer excluding removed `sim_done` / `cut_sim_done`).
- `lang/{en_us,pt_br,es_es}.json`: removed unused `msg.companions.session.sim_done` and `msg.companions.session.cut_sim_done`.
- `tools/gametest/FieldChecks.java`: updated `gatherCutDryRunAndFireWoodDenied` to call `Session` without the removed `GatherTarget` argument (fire-for-wood denial and safe-mode log immutability remain tested).

## Kept intact
- `FieldAction.kt` (`requiresReturn`, `Phase.RETURN`) and `FieldActionTest.kt` / `ResourceConsistencyTest.kt` remain untouched.
