# Gyarados: Hydro Pump

Signature move from `docs/queue/moves.md` (`ai/move-gyarados-pump`).

## What changed

- Added `tools/blender/gyarados_hydropump.py` to generate `animation.companions_gyarados.hydropump` (2.0 s) on Cobblemon's `0130_gyarados` (`gyarados_male`, `ground_idle`).
- Appended `animation.companions_gyarados.hydropump` to `src/main/resources/assets/companions/bedrock/animations/companions_gyarados.animation.json`, preserving the existing `.hold` (5.6 s) and `.release` (0.35 s) clips intact.
- Reused the existing `HydroPump.kt` spectacle effect (no change to `FieldWorkBadge.java` or `HydroPump.kt`).

## Motion beats

1. `0.00 → 0.25 s` coil: brief forward/down anticipation across the neck chain while bracing the tail.
2. `0.25 → 0.66 s` full rise: body lifts up to `+10.5`, neck arches tall (`-10..-16`), jaw opens wide (`+34`), head fins flare, `neck5` swells (`1.06, 1.07, 1.06`).
3. `0.66 → 1.38 s` blast & recoil: neck whips forward/level (`head` `-3`, `jaw` `+42`), pulsing recoil waves ripple down `segment..segment9` and `tail1..tail3` late.
4. `1.38 → 2.00 s` settle: lowers back to rest (`y = 0`), jaw closes, fins and whiskers return smoothly.

## Blender preview

![Gyarados Hydro Pump contact sheet](gyarados-hydropump-sheet.jpg)
