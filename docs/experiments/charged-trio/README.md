# Charged Hydro Pump, Shadow Ball & Psychic — Blastoise, Gengar & Mewtwo

Holding **G** now gives **Blastoise**, **Gengar**, and **Mewtwo** Blender-authored `hold` and `release` clips (`ChargeUp.kt` picks them up automatically on top of `ground_idle`) and scales each strike from the server-authoritative `frame.power` (`0..1`). Quick taps (`power=0`), charge time, and damage are unchanged.

## Blender Clips (`bpy 5.3.1`)
- `tools/blender/blastoise_hold.py` → `animation.companions_blastoise.hold` (`5.6 s`) & `.release` (`0.35 s`): braces low and wide, pushes twin cannons forward (`+Z`) while they shudder harder as pressure builds.
- `tools/blender/gengar_hold.py` → `animation.companions_gengar.hold` (`5.6 s`) & `.release` (`0.34 s`): hunches forward with a wide grin and narrowed eyes while both cupping hands widen around the growing orb.
- `tools/blender/mewtwo_hold.py` → `animation.companions_mewtwo.hold` (`5.6 s`) & `.release` (`0.35 s`): rises smoothly into a balanced hovering pose with relaxed hanging legs, poised hands, and a rippling 9-segment tail (refined after inspecting the first Blender sheet to soften spine/thigh pitch).

![Blastoise Blender hold](blender-blastoise.jpg)
![Gengar Blender hold](blender-gengar.jpg)
![Mewtwo Blender hold](blender-mewtwo.jpg)

## Effect Scaling (Tap Identical, Hold Alive, Full Strike Bigger)
- **`HydroPump.kt`:** Accepts `Phase.AIM` when `frame.power > 0f` so both cannon tips drip falling water droplets and hiss pressurized mist while holding. Locks `chargeBorn` on `CHARGE`/`FIRE` to preserve exact timeline timing. Scales beam girth (`+78%`), outer spray lobes, density, drips, and adds a charged wall splash ring (`holdPower > 0` only).
- **`ShadowBall.kt` (+ 1 line in `Stage.kt`):** `Stage.shadow` spawns during `AIM && power > 0f` so the real pixel-art orb grows between Gengar's grinning hands while holding, pulling violet/lilac motes inward. Locks `chargeBorn` on `CHARGE`. Scales flying radius (`+72%`), wobble, wake strands, implosion, ink flecks, and camera shake.
- **`PsychicWave.kt`:** Adds inward-warping telekinetic halo rings and rising pink sparkles around hovering Mewtwo while holding (`AIM && power > 0f`). Scales wave ring count, ring radius (`+78%`), echo rings, expanding impact halo (`+85%`), spiral, flash, sparkles, and shake.

## Real-Game Capture (`tools/charged-trio`)
Sends real `DirectOrder` `TRIGGER_PRIMARY`, `HOLD_PRIMARY`, and `RELEASE_PRIMARY` packets:
| Scene | Server log |
|---|---|
| `blastoise_tap` / `half` / `full` | `held=0 power=0.0` / `held=27 power=0.55` / `held=52 power=1.0` |
| `gengar_tap` / `half` / `full` | `held=0 power=0.0` / `held=25 power=0.5` / `held=50 power=1.0` (all `implosion surface=true`) |
| `mewtwo_tap` / `half` / `full` | `held=0 power=0.0` / `held=25 power=0.5` / `held=49 power=1.0` |

![Blastoise tap, half, and full charge](blastoise-compare.jpg)
![Gengar tap, half, and full charge](gengar-compare.jpg)
![Mewtwo tap, half, and full charge](mewtwo-compare.jpg)

## Limitations & Untested
- Sound cues (`AMETHYST_BLOCK_CHIME`, `AMETHYST_BLOCK_RESONATE`, move audio) are **not heard** (headless VM).
- Manual playtest (first-person view, moving camera, mob targets, multiplayer spectator view, auto-release at 100 ticks) was not run.
