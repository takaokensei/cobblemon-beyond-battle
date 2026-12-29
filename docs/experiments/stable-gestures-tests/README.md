# Experiment: Stabilize Unstable GameTests (`ai/stable-gestures-tests`)

## Problem
In `docs/queue/play-test.md`, suite `A` flaked on several tests because unrelated arenas ran in the default batch close together, or partners started strolling / holding a `Turn` right before an event check.

## Changes (tests only, zero production code touched)
- **`DanceChecks.partnersDanceOnBeatWhileJukeboxPlaysAndStopWhenSilent`**: isolated in batch `dance_batch` (previously default batch, near other monster/partner tests).
- **`WorkChecks.partnerDefendsItsTrainer`**: isolated in batch `defense_batch` so monsters cannot alert neighboring arenas (`hurtComfortProtectAndObey` is already isolated in `protective_gaze` on `main`).
- **`LifeThunderChecks.closeStrikeReactsThenCoolsDown`**: stops navigation, zeroes horizontal velocity, clears `WALK_TARGET`, and calls `Turn.done()` on both `small` and `electric` right before `strike(h, small)`.
- **`HeatRestGameTest.hotRestStartsEndsAndYieldsToOrder`**: stops navigation, zeroes horizontal velocity, clears `WALK_TARGET`, and calls `Turn.done()` before `HeatRest.activate(...)`.
- **`MindChecks.firePartnerRestsNearMagmaThenWakes`**: stops navigation, zeroes horizontal velocity, clears `WALK_TARGET`, yields `PartnerMind`, and calls `Turn.done()` before `HotFloorRest.notice(...)`.
- **`WelcomeBackGameTest.welcomeRunsAndJumps`**: isolated in batch `welcome_1`, explicitly zeroes velocity and calls `setOnGround(true)` when teleporting the partner beside the trainer in `onStart`, and accepts either airborne state or positive upward velocity (`deltaMovement.y > 0.05`) after arrival.

## Verification
Suite `python3 tools/lab.py A` run **3 times back-to-back** to confirm stability.
