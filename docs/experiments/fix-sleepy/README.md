# Fix: It sleeps too much (`ai/fix-sleepy`)

Play-test task from `docs/queue/play-test.md`.

## Cause

`PartnerPresence.besideTrainer()` triggered `showNap(still >= 72 && grounded)` and dipped the head at `still = 56`, so calm grounded partners nodded off in under 4 seconds every time the trainer stood still.

## Fix

- Added `PreNapIdle` (`LOOK_AROUND`, `SIT`, `STRETCH`, `HABIT`, `SHORT_WALK`) and pure policy helpers in `PartnerMood.kt`:
  - `MoodPolicy.napDelayTicks(isNight, natureId, roll)`: random delay strictly inside `1200..4800` ticks (1 to 4 minutes), weighted sooner at night (`*0.65`) and for sleepy natures (`relaxed`, `quiet`, `calm`, `gentle`, `sassy`, `bashful`, `docile`, `*0.72`), later by day (`*1.20`) and for energetic natures (`*1.25`).
  - `MoodPolicy.pickPreNapIdle(previous, roll)`: picks from all 5 idle behaviors, never repeating the same one twice in a row.
- Updated `PartnerPresence.kt`:
  - Replaced `still >= 72` with `still >= napAt` and shifted the head-dip ease-in to `napAt - 16`.
  - Runs one pre-nap idle gesture `PRE_NAP_LEAD_TICKS` (12 s) before `napAt`.
  - Re-rolls `napAt` and resets `preNapDone` on `release()` or when the trainer moves/turns.

## Checks run

- `PartnerMoodTest` (unit tests for delay bounds, night/day/nature weighting, non-repeating pre-nap choices)
- `prepare`, `./gradlew build`, Python unittest (11/11), `A`, `client`
