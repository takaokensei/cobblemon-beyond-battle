# Flamethrower on different surfaces

Aim at a solid block with a partner that knows Flamethrower. Use the usual move order. Compare stone with copper, oak and snow. Stone sounds lower, metal rings higher, wood throws embers and snow releases a puff of steam. The same target recording varies slightly between hits and softens with distance. There is no second hit sound. The effect places no fire and leaves blocks, health and PP alone.

## Real order on the stone wall

| Before | After |
| --- | --- |
| ![Original jet](stone-before.png) | ![Jet with rock fragments at the wall](stone-after.png) |

Both are `flame_contact_16.png` from the first real order. Before used the original effect on `4cc0577`. After used `2c8d1e0`. These disposable worlds have different backgrounds and server timing. Contact was late in the first run, so the frames alone do not isolate the new particles.

Minecraft's sound listener reported volume 0.800 and pitch 1.000 before, then volume 0.771 and pitch 0.791 on stone. The log resolved the same installed Cobblemon target file once in each run. The second cast was canceled before contact. Sound not heard.

## Isolated client comparison

| Before contact | After contact |
| --- | --- |
| ![Copper, oak and snow columns](materials-before.png) | ![Metal fragments, embers and steam](materials-after.png) |

After the normal orders, the disposable client draws three temporary columns and calls the same contact renderer directly. It checks the material returned for each face. This comparison shows the particles separately from the jet. It does not send orders or play sounds.

Run `python3 tools/lab.py client` on the assembled mod. Look for `PROBE_FLAME`, `surface=ROCK`, and the three `PROBE_MATERIAL` entries. Compare `flame_materials_25.png` with frames 35 and 39. Software rendering can repeat frames. The current probe takes one extra cast image, `flame_impact_8.png`, eight ticks after the target sound to reduce readback stalls. The [editable Blender study](../../art/flame-surfaces/preview.py) sketches the emission angles. Cobblemon and Minecraft supply the in-game effects at runtime.
