# Mewtwo Psychic (signature move)

Roadmap item 1 (**Signature moves — Psychic**): gives **Mewtwo** (which has no `special` attack animation in Cobblemon 1.8.4) a 5-beat **Blender-authored (`bpy==5.3.1`)** performance across its articulated 90-bone rig — torso chain, neck/head/ears, arms/forearms/wrists, **all 3 fingers on both hands**, legs/feet, and a delayed traveling S-wave across all **9 tail segments** — paired with a Cobblemon-style hard-pixel wave using Cobblemon's own sprites (read at runtime, never copied).

## What Blender caught and fixed
Across 3 Blender iterations (`~/bpy/bin/python tools/blender/mewtwo_psychic.py`):
1. First pass had `arm_*` dropping behind Mewtwo's hips during `snap`/`hold` and `arm_*2` hyperextending (`+28`).
2. Second pass raised `arm_*` to shoulder height (`Z: +46`), revealing `Y: +72` swung backward instead of forward.
3. Third pass flipped `Y` to `-76`, softened `torso`/`body` bow, and kept `arm_*2` gently bent (`-8`) — projecting both splayed palms straight at the target.

## Real-client crash caught and fixed
Running `psychicClient` caught a **Cobblemon 1.8.4 block-target crash**: `cobblemon:psychic_target` uses `DiscParticleEmitterShape` with `radius = q.entity_radius * 0.95`. When `OfficialEffect.kt` sends a position-based packet (no `PosableEntity`), `q.entity_radius` is `0.0` and crashes the client (`IllegalArgumentException: bound must be finite and positive`). Fixed in `OfficialEffect.kt` by skipping only `cobblemon:psychic_target` on non-entity targets while keeping it intact for Pokémon entities and advancing the timeline wait.

## Evidence

| Blender (`bpy 5.3.1`) | Real client (`psychicClient`) |
| --- | --- |
| ![Mewtwo 3/4 hero poses](blender-hero.jpg) ![Mewtwo side sequence](blender-side.jpg) | ![Day cast sequence](ingame-day.jpg) ![Night cast sequence](ingame-night.jpg) |

Cancel mid-charge (`/companions stop`): ![Cancel after](cancel-after.jpg) — `official canceled move=psychic started=true`.

Verified logs: `PSY scene_done day` (`official end move=psychic canceled=false error=null`, `impact_rock chips=17`, `psychic_impact`, `psychic_impactdots`), `PSY scene_done night`, `PSY scene_done cancel`, `PSY finished`.

## Reused vs built
- **Reused:** `tools/blender/pokemon.py`, `FieldWorkBadge.java` receiver-chaining pattern (`IceBeam`), Cobblemon 1.8.4 `psychic` action effect, `psyring1.png`, `psyring2.png`, `psyspiral.png`, `impact_psychic.png`, `glowingsparkle_pink.png`, Minecraft `AMETHYST_BLOCK_CHIME` / `AMETHYST_BLOCK_RESONATE`.
- **Built:** `tools/blender/mewtwo_psychic.py`, `companions_mewtwo.animation.json`, `PsychicWave.kt`, `MewtwoPsychicTest.kt`, `OfficialEffect.kt` `psychic_target` guard, disposable probe under `tools/psychic/`.

## Fixed in review
- The clip played twice: once by `AttackMotion`, which finds it by name, and once by `PsychicWave`. Only the first one stays.
- The palms snapped at 0.72 s and dropped at 1.9 s, but the wave leaves at 1.55 s and lasts until 2.8 s. The clip is now 3.35 s and follows the wave.
- The first cancel test stopped before the move began. It now stops in the middle of the charge. That showed the body finishing the gesture without an effect, so `FieldClient` now stops our own clip on a cancel.
- `tools/psychic/film.py` repeats the film and checks the cancel.

Not tested / notes: manual Windows/Prism play, shaders, 2+ players, mob target (entity `psychic_target`), and audio (**not heard**).
