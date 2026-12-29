# Charged Flamethrower — Charizard & Charmeleon

Holding **G** now gives both **Charizard** and **Charmeleon** Blender-authored `hold` and `release` clips (`ChargeUp.kt` picks them up automatically on top of `ground_idle`), leaks fire past their open jaws as they breathe in and swell their chest, and enlarges the released Flamethrower from the server-authoritative `frame.power` (`0..1`). Charge time and damage are unchanged.

## Blender Clips (`bpy 5.3.1`)
- `tools/blender/charizard_hold.py` → `animation.companions_charizard.hold` (`5.6 s`) & `.release` (`0.35 s`)
  - Axis signs verified directly in Blender renders: positive `jaw` X (`+22°`) opens the jaw cleanly with fangs visible, positive `wing_*` Y (`+28*s` base, `+14*s` bend, `+10*s` mid) flares both wings wide back without clipping the chest, and `shoulder`/`arm` brace wide clear.
  - `torso2` swells via Bedrock `scale` up to `[1.18, 1.16, 1.22]` (`torso` up to `[1.08, 1.06, 1.10]`), pulsing with each breath and fiery tremble; `release` unwinds smoothly in `0.35 s` while `flamethrower` loads into its lunge.
- `tools/blender/charmeleon_hold.py` → `animation.companions_charmeleon.hold` (`5.6 s`) & `.release` (`0.35 s`)
  - Crouches back with open toothy jaw (`+26°`), tight belly seam, braced arms, lifted curling tail, and `torso2` swelling up to `[1.20, 1.18, 1.24]` (`torso` up to `[1.09, 1.07, 1.12]`).

![Charizard Blender hold poses](blender-charizard.jpg)
![Charmeleon Blender hold poses](blender-charmeleon.jpg)

## Flamethrower Scaling (`FlameShow.kt`)
- `FieldClient.kt` forwards the server-authoritative `frame.power` (1 line) into `FlameShow.update(..., charge = frame.power)`.
- At `power = 0f` (quick tap), every formula multiplies by `1.0` or adds `0.0`, keeping quick taps identical to `origin/main`.
- While holding (`AIM`, `power > 0`), `gather()` leaks extra flames and sparks forward from the mouth and brightens the mouth light (`8 + 5 * power`).
- On release (`FIRE`), `girth` (`+75%`), puff size (`+50%`), density (`+90%`), core ratio, impact splash (`+80%` rate / `+65%` spread), sparks, ground kick, and camera shake scale up smoothly with `power`.

## Real-Game Capture (`tools/charged-flame`)
Sends the real `DirectOrder` `TRIGGER_PRIMARY`, `HOLD_PRIMARY`, and `RELEASE_PRIMARY` packets for both species:
| Scene | Server log |
|---|---|
| `charizard_tap` | `held=0 power=0.0` |
| `charizard_half` | `held=29 power=0.6` |
| `charizard_full` | `held=51 power=1.0` |
| `charmeleon_tap` | `held=0 power=0.0` |
| `charmeleon_half` | `held=26 power=0.525` |
| `charmeleon_full` | `held=50 power=1.0` |

![Charizard tap, half, and full charge](charizard-compare.jpg)
![Charmeleon tap, half, and full charge](charmeleon-compare.jpg)

## Limitations & Untested
- Sound cues (`AMETHYST_BLOCK_CHIME`, `AMETHYST_CLUSTER_BREAK`, Flamethrower voice/impact) are **not heard** (headless VM).
- Manual playtest (first-person view, moving camera, uneven terrain, multiplayer spectator view, auto-release at 100 ticks) was not run.
- `charizard_flamethrower.py` itself was left untouched; only `hold` and `release` were added to `companions_charizard.animation.json`.
