# One bite on six bodies

`tools/blender/retarget/bite.py` holds one performance as curves. The rig reading and the surface correction come from the Surf study (#16). Rebuild the asset with `~/bpy/bin/python tools/blender/retarget/bite.py` and bpy 5.3.1.

[Video, before and after at normal speed and then slower](before-after.mp4). In the picture each pair of rows is one species, the base on top.

![Seven moments of Bite, before and after](before-after.jpg)

## What the client played

Bite against a husk, partner already beside it. One capture per client tick, one cast per species and build. The clip name comes from the active animations of the entity.

| Species | Body | Base 31ee976 | This change | Ticks seen |
| --- | --- | --- | --- | --- |
| Mightyena | quadruped | its cry | shared bite | 42 |
| Arcanine | quadruped | its cry | shared bite | 42 |
| Feraligatr | biped | its cry | shared bite | 41 |
| Aerodactyl | flying | its cry | shared bite | 42 |
| Seviper | serpentine | its cry | shared bite | 42 |
| Sharpedo | floating | floating_contact | shared bite | 41 |

## Known limits

- **After a run-up the clip can be cut.** One cast each from about 5.5 blocks: Mightyena kept it for 5 of 42 ticks, Feraligatr and Seviper for all 42. #18 reports the same for Luxray. The cause is not fixed here.
- A partner that already overlaps the target bites past it. Seen with Seviper and Aerodactyl.
- Feet can miss their planned step by up to 0.12 of the body height, worst on Feraligatr.
- Psychic Fangs is not in the official move catalog, and Leech Life connects later, so neither uses the clip.
