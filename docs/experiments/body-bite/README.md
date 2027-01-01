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

## After a run-up

The client still moves the partner for a few ticks after the server starts the attack. The pose then changes between standing and walking. Cobblemon blends the two poses as a main animation, and a main animation drops every clip that is not marked to survive it. `AttackHold` keeps the clips through a pose change while the attack lasts. A faint still replaces them.

Ticks the attack clip played, three casts per cell, same world and order. A full bite has 42, the generic contact clip has 16.

| Partner and move | Distance | Before | After |
| --- | --- | --- | --- |
| Mightyena, Bite | 2 blocks | 42, 42, 42 | 42, 42, 42 |
| | 5 blocks | 4, 4, 4 | 42, 42, 42 |
| | 10 blocks | 4, 4, 3 | 42, 42, 42 |
| Arcanine, Fire Fang | 2 blocks | 42, 42, 42 | 42, 42, 42 |
| | 5 blocks | 42, 42, 5 | 42, 42, 42 |
| | 10 blocks | 5, 5, 5 | 42, 42, 42 |
| Luxray, Thunder Fang (generic clip) | 2 blocks | 16, 16, 16 | 16, 16, 16 |
| | 5 blocks | 5, 16, 16 | 16, 16, 16 |
| | 10 blocks | 5, 16, 16 | 16, 16, 16 |

[Video, the same run before and after](run-up.mp4).

## Known limits

- A small partner can stop too far to touch the target. After a run, Mightyena closes its jaws almost a block short, although the hit lands.
- A partner that already overlaps the target bites past it. Seen with Seviper and Aerodactyl.
- Feet can miss their planned step by up to 0.12 of the body height, worst on Feraligatr.
- Psychic Fangs is not in the official move catalog, and Leech Life connects later, so neither uses the clip.
