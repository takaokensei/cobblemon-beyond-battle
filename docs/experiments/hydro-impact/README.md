# Hydro Pump at the point of contact

The original jet finishes with a burst in the air. It leaves the ground dry. This pass gives the water a direction after contact and leaves a short-lived patch of wet pixels. It uses the normal of the face the server actually hit. An entity gets spray alone. The existing move timeline, damage policy, pose and beam are unchanged.

## Motion study

![Rebound in Blender, floor above wall](rebound.jpg)

The top row looks across the floor. The lower row looks along the wall. Frames 1, 4, 7, 10, 13 and 16 show three pulses spaced four ticks apart. The water moves away from the struck face and falls under gravity. To repeat the study in an empty Blender process, run `blender -b -P tools/blender/hydro_impact.py -- /tmp/hydro`. The game replaces these proxy cubes with Cobblemon's installed fish splash frames.

## In the game

Run `HYDRO_PROBE=1 python3 tools/lab.py flame` after building. The disposable client presses G and takes one screenshot per tick. For the baseline use the same probe with the mod built from `9e86e86096f67a33a85a45a9dd9a13bb92dd05a8`. Both runs generate fresh worlds.

Read across each pair of rows for grass in daylight and stone after dark. The last row shows a husk at dusk. The action is slowed to four ticks per second for capture. At normal speed the residue dries in 3.6 seconds. It only paints full faces and never places water.

### Before

![Baseline in the real client](before.jpg)

### After

![Hydro Pump in the real client](after.jpg)

### Drying

![Full mark, partly dry and clear again](drying.jpg)

Frames 85, 110 and 134 from the final run. Only solid blocks receive a projected mark. Partial shapes can still throw spray. No block, fluid, item or persistent data is written.

### Sound

The existing actor and target cues still play. The server sends a material hit with a per-cast pitch variation. Distance lowers that pitch and the near splash fades to zero at eight blocks. The disposable client logged the grass and stone hit events with distinct pitch and gain settings. This checks selection and dispatch only. Sound not heard.
