# Machamp — Close Combat

Signature remake of **Close Combat** for **Machamp**, built in Blender (`tools/blender/machamp_closecombat.py`) and rendered with Cobblemon's hard-pixel sprite strips (`src/client/kotlin/dev/companions/spectacle/CloseCombat.kt`). Integrates with charged moves (holding **G**) from `#139` via `CastFrame.power` and bespoke `.hold` / `.release` clips.

## What changed

- **Body leads:** Cobblemon's default `animation.closecombat.actor` scales `root_part` to `[0, 0, 0]` for ~2.1 s (visible in `before.jpg` at `t=060..090`). `CloseCombat.kt` strips only that generic hide animation client-side so Machamp stays solid and drives every beat: planted stance (`0.36 s`), accelerating 12-beat four-arm flurry (`0.42–1.45 s`), deep coil (`1.70 s`), all-body twin-right haymaker (`1.86 s`, aligned with `move.closecombat.actor_2`), and recovery past `end=77` (`4.15 s`).
- **Charged moves (hold G):** `hold` braces Machamp low with increasing tremble while **G** is held, and `release` unwinds smoothly in `0.36 s`. Higher `CastFrame.power` adds extra barrage fists (`+4` at `>=0.35`, `+2` at `>=0.75`), a staggered second comic echo `bigfist` (`>=0.60`), wider rock bursts, and longer branching cracks — instead of inflating one sprite.
- **Hard pixels only:** Uses Cobblemon's `fist`, `hollowfist`, `bigfist`, `dashburst`, `impact_fighting`, `hit`, `hit_yellow`, `large_rock`, and `smoke` strips at runtime (never copied). Zero soft glow, zero magic circles, zero block changes.
- **Cracks that fade:** Block-backed stepped fissures with a stone-chip edge bevel appear under the haymaker, stay intact across `Phase.DONE` (where `Session.kt` sets `canceled=true`), and fade cleanly over ~4.2 s (`84` ticks). Never float mid-air on mob hits.
- **Mid-flurry cancel:** Canceling before the haymaker stops the cast immediately with no `bigfist`, no `dashburst`, and no cracks.

## Measured log timeline (`closeCombatClient`)

- Wall/ground: `FieldLab official start move=closecombat impact=29 end=77 target=true`, `CHARGE age=30`, `contact age=59`, `official target2 age=33`, `REST age=99`, `end age=107`, `canceled=false error=null`.
- Mob (`husk`): `CHARGE age=4`, `contact age=33 closecombat husk damage=28.55`, `end age=81`, `canceled=false error=null`.
- Cancel: `CC cancel_cmd t=48`, `FieldLab official canceled move=closecombat started=true`, `event=end age=46 phase=DONE cancelado`.
- Charged (hold G): `CC hold_start t=0`, `CC hold_release t=54`, `CHARGE age=56 held=55 power=1.0`, `contact age=85`, `end age=133`, `canceled=false error=null`.

## Evidence

### Before (Machamp hidden by Cobblemon's `closecombat.actor`)
![Before](before.jpg)

### Blender previews
![Blender hero poses](blender-hero.jpg)
![Blender side timeline](blender-side.jpg)
![Blender hold pose](blender-hold.jpg)

### Real game (automated disposable client probe)
![Wall day](ingame-wall-day.jpg)
![Wall night](ingame-wall-night.jpg)
![Ground](ingame-ground.jpg)
![Mob (husk)](ingame-mob.jpg)
![Cancel mid-flurry](cancel.jpg)
![Charged (hold G)](ingame-charged.jpg)

## Limits & what was not tested

- **Sound:** Vanilla local impact sounds (`STONE_STEP`, `PLAYER_ATTACK_STRONG`, `ANVIL_LAND`, `GENERIC_EXPLODE`) were triggered in code but **not heard** (headless VM).
- **Manual in-game play:** Not performed; all captures come from the disposable `closeCombatClient` probe under Xvfb.
- **Re-running the probe:** `python3 tools/lab.py probe` and `./gradlew -PprobeDir=<dir> -I tools/closecombat/scene.gradle closeCombatClient` (requires `-Dfieldlab.disposableDemo=true`).
