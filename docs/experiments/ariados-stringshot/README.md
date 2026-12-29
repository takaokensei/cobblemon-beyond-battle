# Ariados: String Shot

Big task from `docs/queue/big-tasks.md` (`ai/ariados-stringshot`).

## What changed

- **Body (`tools/blender/ariados_stringshot.py` -> `companions_ariados.animation.json`):**
  - `animation.companions_ariados.stringshot` (2.0 s): staggered leg plant, high abdomen lift (`thorax +36°`, `stinger +28°`, dorsal legs flare, thorax swells `1.14/1.18/1.14`), sharp shoot snap, front legs yank inward to pull the thread tight, then settle.
  - `animation.companions_ariados.hold` (5.6 s, full strength at 2.0 s): quadratic ease-in so half charge (1.0 s) and full charge (2.0 s) read clearly apart; alive tremble/bob from 2.0 s to 5.6 s; last key at 5.6 s holds the exact full pose and scale.
  - `animation.companions_ariados.release` (0.35 s): starts exactly from the last key of `.hold`, snaps down/forward to launch the web, and returns cleanly to rest.
- **Effect (`src/client/kotlin/dev/companions/spectacle/StringWeb.kt`, +1 register line in `FieldWorkBadge.java`):**
  - Hard-pixel sprites read directly at runtime (`orbshrink_white.png`, `impact_bug.png`, `minecraft:textures/block/cobweb.png`).
  - Pale pixel threads fly in uneven arcs (4 on tap up to 10 on full charge), pop an `impact_bug` burst on contact, and stick into a small sagging cobweb that fades out.
  - Scales with `CastFrame.power`. Visual only (no blocks, no slowness). Stops on cancel, recall, world change, or disconnect.

## Blender preview (Round 2)

Round 1 caught an inverted `thorax` X sign (rear abdomen dipped instead of lifting) and too-subtle hold 1 s vs 2 s contrast. Round 2 inverted `thorax`/`stinger`/`waist`, amplified the abdomen lift/swell and front-leg sweep, and steepened the hold ramp.

![Ariados String Shot Blender contact sheet](ariados-blender-sheet.jpg)
