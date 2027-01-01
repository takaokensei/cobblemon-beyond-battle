# Shared `ram` motion — Stage 1

`tools/blender/retarget/ram.py` holds one procedural `ram` performance as curves, fitted to any Cobblemon rig without naming any species. It reuses `bite.py`'s rig loader, surface-correction loop (`fitted`), thinning (`compact`) and pass limits (`passes`: `sink <= 1/16`, `miss <= 0.15`).

- **Tooling:** `bpy 5.3.1`
- **Impact timing:** `HIT = 24` (`1.20 s` at `20 FPS`), `END = HIT + 22` (`2.30 s`). Every pre-hit keyframe scales with `HIT` (`_pre(u)`), and every post-hit keyframe offsets from `HIT` (`_post(d)`), so other impact times (`0.05`–`1.50 s`) can be re-baked by changing `HIT` alone.
- **Rebuild Stage 1:** `~/bpy/bin/python tools/blender/retarget/ram.py --stage1`
- **Rebuild preview:** `~/bpy/bin/python tools/blender/retarget/preview.py companions_ram.animation.json build/look mightyena feraligatr aerodactyl seviper sharpedo snorlax --at 0,10,16,20,24,31,46`

[Stage 1 video at normal speed and 3x slower](stage1.mp4).

![Stage 1 ram contact sheet (ticks 0, 10, 16, 20, 24, 31, 46)](stage1.png)

## Stage 1 metrics (six bodies)

All six reference bodies pass `passes()` at full `pride = 0.3` (`companions_ram.animation.json`, 84 KB):

| Species | Family | Feet | Bones | `miss` | `sink` | `overlap` | `jump` | `least` |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Mightyena | quadruped | 4 | 22 | 0.078 | 0.042 | 0.020 | 0.111 | 0.76 |
| Feraligatr | biped | 2 | 16 | 0.064 | 0.027 | 0.088 | 0.070 | 0.76 |
| Aerodactyl | flying | 2 | 23 | 0.081 | 0.000 | 0.027 | 0.151 | 1.00 |
| Seviper | serpentine | 0 | 15 | 0.000 | 0.010 | 0.000 | 0.215 | 1.00 |
| Sharpedo | floating | 0 | 5 | 0.000 | 0.015 | 0.000 | 0.155 | 1.00 |
| Snorlax | biped | 2 | 12 | 0.107 | 0.009 | 0.000 | 0.062 | 0.88 |

## Visual iterations (`preview.py`)

1. **v1 → v2 (horizontal drive & visible limbs):** Stacking negative pitch across trunk, torso, neck and head caused bipeds, floaters and serpents to bow toward the floor on `HIT`, while `wing_air_*` bones were hidden at scale `0` in `ground_idle`. Fixed by keeping impact pitch horizontal, adding counter-pitched biped heads behind the leading shoulder, selecting visible `wing`/`arm`/`fin` chains (and `tail_1` roots), and scaling ground travel with leg stride.
2. **v2 → v3 (wing clearance & silhouette contrast):** Aerodactyl's ground-idle wings touched the floor during gather (`least = 0.48`), so wing roll now stays lifted above the floor (`sink = 0.000`, `least = 1.00`). Increased floater torpedo sweep (`Sharpedo`), quadruped low gather and forward drive (`Mightyena`), and asymmetric shoulder-check arms (`Feraligatr`, `Snorlax`).
3. **v3 → v4 (serpentine spear lunge):** Collected numbered `neck_?\d+` descendants across intermediate helper/squish bones so serpentine bodies pull their raised forebody back like a coiled viper in gather and drive horizontally straight forward like a spear into `HIT` while streaming rear coils behind.

## Status

Stage 1 stops here for visual approval. Stage 2 (`learners(MOVES, "physical")`) has not been run yet.
