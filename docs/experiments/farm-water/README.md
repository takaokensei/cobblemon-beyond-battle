# Experiment: Blastoise Waters (`ai/farm-water`)

## Problem
In `docs/queue/play-test.md`, Water-type farm partners only hydrated the field one block at a time instead of keeping the whole field wet with a wide spray.

## Change
- **`FarmWaterPolicy`** (`src/main/kotlin/dev/companions/work/FarmWater.kt`): Pure, Minecraft-free rules triggering on farmland with `moisture <= 5` (`LOW_MOISTURE_TRIGGER`), selecting the dry tile whose `5×5` spray square (`SPRAY_RADIUS = 2`) covers the largest cluster of dry tiles (deterministic tie-break).
- **`FarmWater`** (`src/main/kotlin/dev/companions/work/FarmWater.kt`): Scans `6×2×6` around the marked field center, claims the spray patch via `FarmTeam.claimBlock`, walks within `4.5` blocks, plays `Gesture.HAPPY` when `Turn.free(actor)`, sets every unclaimed dry farmland tile in the patch to `moisture = 7`, spawns wide `SPLASH`, `DRIPPING_WATER`, and `CLOUD` particles, plays `SoundEvents.PLAYER_SPLASH`, and releases claims on finish or `stop()`.
- **`FarmTeam.kt` & `Companions.kt`**: Attaches `FarmWater` to every `FarmRole.WATER` member, ticks it in `advanceTeam`, and stops it cleanly in `FarmTeam.stop()`.

## One-minute repro
1. Summon Blastoise (with another partner, e.g. Bulbasaur) beside a dry patch of farmland (`moisture = 0`) and a chest.
2. Turn field work on and order `farm here` on the field.
3. On the team sync / order wheel, Blastoise takes `water`. It walks near the driest cluster, plays `Gesture.HAPPY`, and hydrates up to a `5×5` patch at once with splash/drip/cloud particles and splash sound.
4. Order `stop` or turn field work off: Blastoise halts and releases block claims.

## Safety
- Honors `FieldSwitch.isOn` / `FieldSwitch.allowed`, `world.isPositionEntityTicking`, `Farmhand.canTouch` (claims/protection), and `FarmTeam.canClaimBlock` / `claimBlock`.
- Audio (`SoundEvents.PLAYER_SPLASH`) is wired server-side; not heard in headless tests.
