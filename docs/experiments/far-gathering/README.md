# Far gathering

"Charizard, pega madeira" with no tree near. The partner crouches, takes off, beats its wings to shoot forward, lands, cuts and flies home with the logs. Frames from the real game:

![Charizard goes for wood](charizard.jpg)

- **Body:** takeoff, boost and landing clips made in Blender by [`charizard_flight.py`](../../../tools/blender/charizard_flight.py). The normal wing beat is Cobblemon's own `fly` pose. Other flyers use only that pose for now, and the rest run.
- **Search:** [`Scout.kt`](../../../src/main/kotlin/dev/companions/work/Scout.kt) skips the parts of the world whose block list lacks the wanted kind, and for stone and ore visits only the surface. 3 to 77 ms per order in the automated client, on a busy machine. It runs once per order.
- **Way there:** [`Trip.kt`](../../../src/main/kotlin/dev/companions/work/Trip.kt). If a place cannot be reached, it tries up to three others. If the way back fails, the partner appears next to its trainer with what it carries.
- **Check it:** `python3 tools/lab.py trip` plays three orders in a natural world and films them.
- **Not checked:** two players at once, the sound of the wings, and the Nether.

## Working in the air

With no ground next to the tree, or when it cannot get down to it, a flyer hovers, cuts from the air and flies down for the logs. Frames from `TRIP_SCENES=pillar python3 tools/lab.py trip`:

![Charizard hovers next to a birch on a pillar and cuts it](in-the-air.jpg)
