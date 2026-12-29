# Sludge Bomb (Muk) — Signature Move Experiment

## Measured Official Timing
From `FieldLab` baseline and final runs on pinned Cobblemon `1.8.4+1.21.1`:
- `FieldLab official start move=sludgebomb impact=43 end=57 target=true`
- Launch delay matches Cobblemon `sludgebomb.json`: `1.25 s` (`25 ticks`)
- Flight duration: `18 ticks` (`0.9 s`), impact at `43 ticks` (`2.15 s`), end at `57 ticks` (`2.85 s`)

## Body Animation (Blender `bpy 5.3.1`)
- Generator: `tools/blender/muk_sludgebomb.py` (reads `0089_muk` locally from `local/cobblemon.jar`; never commits model or texture).
- Exported clip: `src/main/resources/assets/companions/bedrock/animations/companions_muk.animation.json` (`animation.companions_muk.sludgebomb`, `3.5 s` / `70 ticks`).
- Played and canceled automatically by `AttackMotion` (`own("muk", "sludgebomb")`); `SludgeBomb.kt` never calls `addActiveAnimation`.
- Beats: heavy sink & spread (`body.scale` squash, grounded base skirt), rising swell, coiled wind-up on `body2`, whole-body heave & arm throw timed to `t=25`, follow-through slump, and damped jelly wobble back to `ground_idle`.

![Blender 3/4 poses](blender-hero.jpg)
![Blender side poses](blender-side.jpg)

## Effect & Sound (`SludgeBomb.kt`)
- Reuses Cobblemon 1.8.4 sprites at runtime (never copied): `moves/sludgebomb.png`, `generic/goo/sludgesplash.png`, `generic/goo/ooze.png`, `generic/bubble/poisonbubble.png`, `generic/impact/impact_poison.png`.
- Arcing deforming blob with trailing drips, rising charge ooze droplets, heavy impact splat & `impact_poison` burst, popping `poisonbubble`s, dark glossy stepped-pixel puddle on floors, tapered teardrop runoff streaks creeping down walls, and a fading visual-only stain (`STAIN_TICKS = 68.0`, ~`3.4 s`).
- Surface vs. mob detection checks real block collision backing behind `frame.end - normal * 0.12`, because `Session.kt` defaults `hitNormal` to `(0, 1, 0)` on entity hits; no floating puddle renders mid-air on a mob.
- Vanilla sound cues: `SLIME_JUMP` at throw and `SLIME_SQUISH` at contact (**not heard** in headless VM).

## Before / After (Real Client Probe `tools/sludgebomb`)
### Before (official effect only, Muk motionless)
![Before](before.jpg)

### Wall — Day (`wall_day`)
![Wall day](ingame-wall-day.jpg)

### Wall — Night (`wall_night`)
![Wall night](ingame-wall-night.jpg)

### Ground (`ground`)
![Ground](ingame-ground.jpg)

### Mob (`mob`, Husk summoned at `base + (0, 0, 5.0)`)
![Mob](ingame-mob.jpg)
Log note: `event=contact age=47 phase=FIRE sludgebomb husk damage=12.125` (existing `Defense.hit` behavior for hostile mobs on `main`; block scenes remain `dry-run` with zero block changes).

### Cancel Mid-Charge (`cancel`, after `official start`)
![Cancel](cancel.jpg)
Logs:
- `FieldLab official start move=sludgebomb impact=43 end=57 target=true`
- `SB cancel_cmd t=36`
- `FieldLab official canceled move=sludgebomb started=true`
By `t=042..066`, Muk's body returns upright to idle with zero blob, zero splat, and zero stain.

## Limitations & Untested
- Sound cues (`SLIME_JUMP`, `SLIME_SQUISH`) are **not heard** (headless VM).
- Manual human playtesting (first-person view, moving camera, uneven terrain, stairs/slabs, multiplayer sync) was not run.
- `CarriedItemRendererMixin.java:24` warning is pre-existing on `main`.
- `docs/experiments/sludge-bomb/` holds curated frames from `build/fieldlab-probe-nfli8bl4/sludge-run/screenshots/`.
