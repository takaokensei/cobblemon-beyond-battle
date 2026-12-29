# Glowing partners

Send out a luminous partner in a dark area, then use Follow and walk away. The light follows the partner. Recall it and the terrain returns to its previous lighting. No field-work switch is needed because neither the server light level nor a block changes. This light does not prevent hostile spawns.

The client reads Cobblemon's form lighting data, including the land and underwater rules. For example, a Charmander gives level 11 on land, a Ponyta gives 15 and an Umbreon gives 7 in either environment. The source follows the block at the centre of the partner within 32 blocks. Multiple sources in the same block use the strongest one. With LambDynamicLights installed, Cobblemon's own provider handles lighting instead. Use the JVM option `-Dcompanions.disablePartnerGlow=true` to disable the built-in effect.

## Night comparison

| Glow disabled | Default glow |
| --- | --- |
| ![Charmeleon with partner lighting off](glow_before.png) | ![Charmeleon with partner lighting on](glow_after.png) |

In client run 52141732331 on `72b9655`, the stone floor and wall brighten around Charmeleon. The last Flamethrower sparks are still visible in the first frame. Both samples were taken at the same block (-41, 73, 57). Client block light went from 0 to 12, while the integrated server read 0 both times. After recall the old position read 0 again.

This automated comparison covers one land form. Movement, underwater forms, multiplayer, shaders and LambDynamicLights were not checked in play.

## Reproduce

Build the mod and run `python3 tools/lab.py client`. The disposable client starts with the glow disabled so the first terrain mesh is unlit. During the recovery pause it sets its sky to midnight, captures `glow_before.png`, restores normal lighting and captures `glow_after.png`. Check the GLOW samples in `client.log` against the integrated server and the first partner's old position after recall. The probe restores the clock and never places a light block.
