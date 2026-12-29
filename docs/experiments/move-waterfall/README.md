# Waterfall (`ai/move-waterfall`)

Custom move for Cobblemon 1.8.4 (which ships no Waterfall action effect).

## Timing & body

- `MoveCatalog.WATERFALL` / `data/companions/companions/moves/waterfall.json`:
  - `chargeTicks = 24`, `contactDelayTicks = 4` → exact hit at **`28` ticks (`1.4 s`)** to match `docs/queue/before-1.0.md`.
  - `emitTicks = 22`, `restTicks = 12`, `cooldownTicks = 40`, `maxRange = 10.0`, `sustainRange = 12.0`.
- Body clip: `ai/body-waterfall` is not on `origin` yet, so `WaterfallShow` looks up `companions_<species>:animation.companions_<species>.waterfall` automatically and falls back cleanly to `companions_body:animation.companions_body.<shape>_contact` (`serpentine_contact` for Gyarados) until the Blender body PR merges.

## Real-game capture (`ingame_waterfall.jpg`)

Captured with a disposable `WaterfallProbe` client mod (`build/fieldlab-probe-tlz0u1_s/waterfall-run`) — automated capture, not a manual playtest.

- **Partner / target:** `gyarados level=40` casting `waterfall` (held briefly to `power=0.325`) onto an iron-helmeted zombie (`NoAI`).
- **Observed log:**
  - `event=CHARGE age=18` → `event=FIRE age=43` → `event=contact age=47` (`damage=16.6105`, `vy=0.558`).
  - `FieldLab hydro hit=minecraft:entity.player.splash.high_speed`.
  - `FieldLab waterfall clip species=gyarados own=false` (generic `companions_body` fallback).
  - `FieldLab waterfall hit totalAge=49 power=0.32 height=6.72`.
  - `event=REST age=62` → `event=end age=72 phase=DONE fim`.
- **Frames:**
  1. **Charge telegraph:** hard-pixel `Sprite.FOAM` droplets swirl tightly around Gyarados without hiding its silhouette.
  2. **Launch surge:** stepped blue/white boiling ring under the zombie while Gyarados launches.
  3. **Column peak (`hit=1.4s`):** towering octagonal stepped water column with churning `Sprite.FOAM` crest cascading off the top (no rune circles, neon rings, smooth ribbons, or soft glow).
  4. **After column (`wf_04_puddle.png`):** clean grass with no block changes (note: the fading wet puddle had already expired or was past capture timing when the server burst through `Can't keep up!`).

## Not tested

- Manual in-game playtest and human listening to the water/splash sounds.
- Bespoke Blender `waterfall` clip (`ai/body-waterfall` is a separate task under `Without Java`).
- Side-by-side tap (`power=0`), half (`power=0.5`), and full (`power=1.0`) charge film.
- Mid-fade wet puddle frame.
