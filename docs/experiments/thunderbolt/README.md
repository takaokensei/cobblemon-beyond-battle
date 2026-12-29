# Thunderbolt in the field

Select Thunderbolt and press G while aiming at a surface or hostile monster. Watch for twin sparks at the source, a forked discharge, then smaller arcs that jump across the struck face and shrink away.

## Pikachu's body

![Curl, tremble, leap and landing](body.jpg)

The first version kept Cobblemon's own clip, and the owner found it weak. This one is made in Blender with `tools/blender/pikachu_thunderbolt.py`: Pikachu curls up with its eyes shut, trembles harder and harder, leaps open with a shout when the bolt lands, and falls with weight. Other species keep the official clip.

Two effects also hid the body. The cloud of dust around the charge is gone, and thin arcs now leave the two cheek locators. `python3 tools/nap/film.py` films it from the front.

## Magnitude

![Meadow at noon, frames 30 to 60](magnitude.jpg)

![Stone wall at night and a husk](magnitude-wall-and-mob.jpg)

After playing it, the owner liked the body and found the strike far too small next to the anime. The bolt no longer shrinks with the partner: its core went from 0.03 to 0.2 blocks in radius, three thinner strands wind around it, and it strikes again twice while Pikachu hangs in the air (11 ticks). Arcs crawl over the ground during the charge and burst out of the body on release, always from beside it so the pose stays in view. Impact rays reach up to 3.6 blocks. Light, camera shake and Minecraft's own lightning sound follow. Lines taper to a point, because an even width read as branches.

## Contact

These two sheets show the first version.

The left column uses the original mod at `b44b7fb` with the same camera probe. The right column uses the new effect. Each run creates a fresh world. The rows show grass at noon, stone bricks at midnight and a husk at noon.

![Before and after at contact](contact.jpg)

The old bolt was still growing when the husk reacted. The client now uses the server's contact flag for the bright core and local white burst. Cobblemon still plays its pose, sounds, particles and thinner trailing bolts. Only a confirmed impact adds block light. The new effect reads the installed electric sprite and the current special or mouth locator, with the eyes as fallback.

## Sequence

![Charge, contact, follow-through and fading arcs](sequence.jpg)

Read each row from left to right. The grass frames are 32, 53, 57 and 73. The wall frames are 33, 52, 56 and 74. The husk frames are 33, 51, 56 and 60.

On solid faces, the last arcs can persist for 38 ticks. On a mob, the burst follows the server's target updates and dissipates within 12 ticks. Canceling during charge cannot trigger a contact. Neither the renderer nor the light effect writes to the world.

## Reproduce

Run after building the mod. The probe uses the order key in a disposable client at four ticks per second. It writes one image per tick under the printed screenshots directory. Compare frames relative to each contact because the approach time varies.

```sh
THUNDER_PROBE=1 python3 tools/lab.py flame
```

The separate Blender study uses only the electrical shapes. Run `python tools/blender/thunderbolt.py /tmp/discharge` with bpy 5.3.1. It renders eight timing studies. The game draws the bolt from live positions.
