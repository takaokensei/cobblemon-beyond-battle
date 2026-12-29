---
name: signature-move
description: How to make a move spectacular in Companions while it still looks like Cobblemon. Read it before you create or change a body animation, a move effect or an impact.
---

# Signature moves

Flamethrower is the approved standard. The owner rejected the first version and approved the second, so both lessons are here. See it in [docs/experiments/flamethrower](../../../docs/experiments/flamethrower/README.md).

## Two halves

| Half | Made with | Why |
|---|---|---|
| The body: breath, lunge, recoil, wings, tail | Blender, exported as a Bedrock clip | Curves, weight and delays are quick to pose and see |
| The effect: fire, splash, embers, burn | Code in `src/client/kotlin/dev/companions/spectacle` | It must follow the mouth and stop at the real target in every frame |

Do not animate a body by typing keyframes into JSON or by moving bones in Kotlin. Do not try to bake the effect in Blender.

## Style: Cobblemon, not a magic mod

- Draw with the sprites Cobblemon ships: `Sprite.PUFF` and `Sprite.EMBER` today, and more under `assets/cobblemon/textures/particle/generic`. Read them from the installed mod and never copy them.
- Hard pixels, solid colors, and the color steps of the official particle files.
- **Rejected:** rune circles on the ground, smooth glowing ribbons, neon rings, lens flashes, soft additive glow. They look like a magic mod.
- Power comes from quantity, rhythm and the body, not from glow. Real block light around the move sells it at night.

## The story of a move

1. **Preparation, about 0.4 s.** The Pokemon does it, not the ground. It leans back, coils the neck and closes the wings while small sprites are drawn in.
2. **Release, 2 or 3 ticks.** The whole body snaps forward and past the final pose. Wings open, the ground kicks up a little dust, the camera shakes lightly.
3. **Hold.** The body settles behind the overshoot and trembles against the push. The stream is thin and pale at the mouth, then thick and dark at the end.
4. **Impact.** A burst in the same tick as the contact. What follows rolls over the surface and up, and never goes through it.
5. **Mark.** Something small stays for a few seconds and fades by itself: a burn, a puddle, frost. No real block changes.

## The body in Blender

If Blender is missing, install it in your own cloud machine, never on the owner's computer. It needs about 1 GB of disk, and bpy 5.3.1 needs Python 3.13:

```sh
python3.13 -m venv ~/bpy && ~/bpy/bin/pip install --no-cache-dir bpy==5.3.1
python3 tools/lab.py prepare   # puts Cobblemon in local/
mkdir -p /tmp/preview && ~/bpy/bin/python tools/blender/charizard_flamethrower.py /tmp/preview 3
```

`tools/blender/pokemon.py` loads any species from the jar with its texture and idle pose, renders it in seconds and writes the clip. Copy `charizard_flamethrower.py` as a start for a new species.

- Pose on top of the idle one. A clip made this way is added to it, so breathing and looking at the target keep working.
- `p.act(bone, inhale, snap, hold, late, shake)` sets the main poses. `late` grows with the distance from the chest: 0.02 for the neck, 0.11 for the wing tips, 0.17 for the end of the tail. This delay is what stops it from looking mechanical.
- Go a little the other way before each big move, pass the final pose, then settle.
- Give the parts different rhythms (`beat`), so they never tremble together.
- In the hold, the head must point at the target and the mouth must be open.
- Positive x bends the neck forward and down. Left bones mirror y and z. Render and look instead of guessing.
- Name the clip `animation.companions_<species>.<move>` in `companions_<species>.animation.json`. For Flamethrower the client finds it by that name.
- Only the script and the exported clip go into the repository. Never a Cobblemon model or texture, not even inside a .blend file.

## Traps that cost time

- **A new effect on the old body is not a signature move.** Thunderbolt was merged like that and the owner disliked it. Both halves go in the same PR.
- **The charge hid the Pokemon.** Look at every frame of the preparation. If you cannot read the pose, remove particles.
- **One thickness for all.** A bolt that suits a Zapdos is a brick next to a Pikachu. Scale strokes by the width of the body.
- **The clip played twice.** The mod already plays `animation.companions_<species>.<move>` when the official move starts. Mewtwo's Psychic also added it from the effect class, so the body moved twice. The effect class only draws.
- **The arms dropped before the wave ended.** Time the clip from the log line `official start move=... impact=...`: the snap goes on the impact tick, and the hold lasts until the effect stops.
- **A clip for one official move** is found by its name, `animation.companions_<species>.<move>`. See `AttackMotion.own`. Use `p.flow` for your own timing and `p.snap` for eyelids and mouths.

- **The neck bent twice.** Cobblemon's own `special`, `physical` and `status` clips hold a whole pose and must replace the idle one, through `PrimaryAnimation`. Only our own clips go through `addActiveAnimation`.
- **Freezing a clip** to hold a pose looks stuck. Make the hold part of the animation.
- **Fire left the place where the mouth was.** A lunging head moves far between two ticks. Read the mouth locator when drawing the frame, not only in the tick.
- **Sprites with solid pixels** write depth, so nothing needs sorting. Do not blend them.
- **Light left by a move** can disturb checks that measure light. `-Dcompanions.disablePartnerGlow` turns off both.

## Check it with your eyes

1. Render a sheet in Blender with every second or third frame from the side, and fix the poses there first.
2. `python3 tools/lab.py flame` films the real game tick by tick in slow motion. Put your species and move in `tools/flame/FlameProbe.java`.
3. Make a sheet of frames and look at it: breath, release, first contact, hold, end and mark, by day and by night, on the ground, on a wall and on a mob.
4. Ask whether a player would take it for part of Cobblemon. If it looks like another mod, it is wrong even when it is pretty.
5. Join the frames into a short video at 20 frames per second and put it, or a sheet of frames, in the PR.
