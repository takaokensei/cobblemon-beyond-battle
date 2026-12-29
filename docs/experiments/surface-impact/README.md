# Surface impacts

Send out a partner that knows a supported attack, aim at a block and give the usual order. Try `/companions order usa choque do trovão` on copper or `/companions order usa ataque rápido` on snow. No extra switch or item is needed.

The block sheds a short burst of particles using its own texture. Contact moves displace more fragments. Water splashes, snow scatters and fire on snow gives off steam. Stone, metal, soil, plants and glass use Cobblemon effects at the point where the partner's shot reaches the surface. Minecraft plays the block's hit sound there. A second sound fades out over eight blocks, leaving the original move and the material hit at a distance.

The server uses the existing once-only contact callback after validating the target and line of sight. A canceled wind-up has no impact. This leaves entities, status moves, gathering and the custom Flamethrower alone. No health, PP, drops, fire or block state changes.

## Compare

The frames below come from separate disposable worlds with the same camera setup. Timing is measured from the client's receipt of the contact frame. Particle positions and idle poses vary.

| Move and target | Before | After |
| --- | --- | --- |
| Thunderbolt on copper | ![Copper before](copper-before.png) | ![Copper after](copper-after.png) |
| Water Gun on stone | ![Stone before](stone-before.png) | ![Stone after](stone-after.png) |
| Razor Leaf on oak | ![Oak before](wood-before.png) | ![Oak after](wood-after.png) |
| Quick Attack on snow | ![Snow before](snow-before.png) | ![Snow after](snow-after.png) |

## Reproduce

Run the regular client check first. On a Linux lab with the same display and microphone setup, run `python3 tools/surface-impact/capture.py` after assembling the mod. It adds material swaps and contact snapshots to a disposable copy of the demo. The original demo stays unchanged. The extra run retains the normal client assertions and checks the order of the five material hits and the final cancellation.

Look in the printed world's `run/screenshots` for `surface_<move>_<tick>.png`. The client log records the selected sound events under `FieldLab surface`. These traces verify event selection only. Listen in game to judge the balance.
