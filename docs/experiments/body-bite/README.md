# One bite on 245 bodies

`tools/blender/retarget/bite.py` holds one performance as curves. The rig reading and the surface correction come from the Surf study (#16). Rebuild the asset with `~/bpy/bin/python tools/blender/retarget/bite.py` and bpy 5.3.1.

[Video, before and after at normal speed and then slower](before-after.mp4). In the picture each pair of rows is one species, the base on top.

![Seven moments of Bite, before and after](before-after.jpg)

## How far it reaches

258 implemented species learn Bite, Crunch, Hyper Fang, Super Fang or one of the four elemental fangs and have no contact attack of their own in Cobblemon. The same curves fit 245 of them: 107 bipeds, 88 quadrupeds, 21 floating, 16 flying and 13 serpentine bodies. Nothing in the generator names a species.

- 118 have a jaw bone, which opens and closes on the hit.
- 58 have no jaw but keep an open mouth hidden behind the face. The clip brings it forward for the snap and hides it on the hit.
- 69 have neither. They lunge and hit with the head, with the mouth as it is drawn.
- 13 did not pass and keep what they had: Girafarig, Grovyle, Mawile, Walrein, Yanmega, Cinccino, Haxorus, Charjabug, Komala, Salandit, Morgrem, Thievul and Maushold. A foot would go through the floor by more than one pixel of the model or slide more than 0.15 of a block, or the rig has no trunk or idle to start from.

The step is as long as the legs allow. Where a full lunge would lift or bury the feet, the generator asks for less of it. The [contact sheet](species.jpg) shows all 245 at rest, in the crouch, with the mouth open, on the hit and just after. Forms share the clip of the common model. Midnight Lycanroc, Hisuian Avalugg, three-segment Dudunsparce, Galarian Linoone and some Furfrou trims have other proportions, so their feet slide or sink more.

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

Nine more species, bitten from 2 and 5 blocks: Growlithe, Gyarados, Eevee, Snorlax, Umbreon, Trapinch, Lillipup, Lucario and Munchlax. All 18 casts played the full 42 ticks. [Video](more-species.mp4). Rayquaza left the scene in flight and never attacked, so it was not seen in the game. The other species were checked in Blender only.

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
