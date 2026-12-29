# Experiment: Distinct Petting Spots (`ai/fix-touch`)

## Problem
In `docs/queue/play-test.md`, petting worked "more or less" because the three touch places (`HEAD`, `BACK`, `CHIN`) did not feel distinct at a glance:
- When petting a partner's favorite spot, all three played the exact same `Gesture.HAPPY` clip and showed the exact same hearts + note.
- When not preferred, `BACK` sent only `"cry"` with no body gesture and `CHIN` mixed `Gesture.HAPPY` with `"cry"`.
- Petting did not coordinate with `Turn`, so gestures could fight other idle reactions.
- The 60-tick double-fire guard silently ignored clicks for 3 seconds when trying the three spots back-to-back.

## Change
- **`Petting.Reaction` & `Petting.reactionFor(place, preferred)`** (`src/main/kotlin/dev/companions/Petting.kt`):
  - **`HEAD`**: `Gesture.HAPPY` (hop), `HAPPY_VILLAGER` sparkles overhead, `AMETHYST_BLOCK_CHIME` (`1.45f` liked / `1.20f` normal), slight upward look (`-8°`).
  - **`BACK`**: `Gesture.SHAKE` (ruffle/wiggle), `CLOUD` puffs along the back, `WOLF_SHAKE` (`1.00f` liked / `0.85f` normal), level tilt (`+4°`), cry only when not preferred.
  - **`CHIN`**: `Gesture.CURIOUS` (head tilt into hand), `END_ROD` gentle motes beneath the chin, `CAT_PURREOW` (`1.65f` liked / `1.30f` normal), deeper upward look (`-14°`) and `12°` head yaw tilt, cry.
- Preferred spots always spawn more hearts and a `NOTE` particle above the head.
- **`Turn.take(actor, reaction.turnTicks)`** guards the animation packet so petting never fights another voluntary gesture.
- Double-fire guard reduced from `60` ticks (3.0 s) to `30` ticks (1.5 s).
- **`EyeContactPolicy`** left untouched (`holdTicks = 40`, `cooldownTicks = 80`) to preserve existing timing contract.

## One-minute repro
1. Summon any partner with empty hands (e.g. a Modest partner whose favorite spot is `CHIN`).
2. Right-click high on its **head**: cheerful hop, green sparkles overhead, bright chime.
3. Wait 1.5 s and right-click its **back**: shoulder shake/ruffle, cloud puffs along the back, lower shake sound.
4. Wait 1.5 s and right-click low in **front (chin)**: curious head tilt into your hand, glowing motes beneath the chin, purring sound, extra hearts, and a music note.
