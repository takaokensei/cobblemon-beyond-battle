# Shared breath

[Watch the approved pilot](breath.mp4) at full speed and one-third speed. [Open the alphabetical sheet](breath.png) at full size for all 692 exported bodies. Each triplet shows the inhale (tick 19), discharge (24) and sustained recoil (37). These are offline body previews. In-game effects and timing come with the runtime hookup.

One performance covers 692 of 698 eligible species in Cobblemon 1.8.4. The 33-move query finds 2,893 covered species–move pairs across 32 moves. No eligible learner remains for Pyro Ball after filtering for existing special clips. A body without a usable jaw or open-mouth plane relies on head and trunk motion.

## Rebuild with bpy 5.3.1

```sh
py=~/bpy/bin/python
$py tools/blender/retarget/breath.py
$py tools/blender/retarget/preview.py companions_breath.animation.json build/look mightyena feraligatr aerodactyl seviper sharpedo snorlax --at 0,9,19,24,27,37,46,54
```

The default hold lasts 16 ticks. A subset or a different duration, such as `breath.py --hold 32`, writes to `build/` and leaves the shipped pack intact. Inspect `build/breath-report.json` for contact measurements sampled twice per tick. The solver tries fixed supports when articulated legs fail, then retains finer keys for long levers.

## Exceptions

- Tangela and Charjabug have no compatible idle in the shared loader.
- Flabébé and Floette fail parent resolution at `root`.
- Maushold has several bodies without a shared trunk the solver recognizes.
- Trevenant still needs a joint rotation above the 85° guard after refitting.

Alternate models inherit the species clip. Seven species use less body travel to fit their forms. Of 177 alternate models checked, 169 pass floor and drift limits. Darmanitan Zen and Hisuian Decidueye lack a compatible idle. Alolan Exeggutor, Galarian Linoone, Galarian Mr. Mime, Galarian Rapidash, Acacia Torterra and three-segment Dudunsparce still exceed contact limits. Keep those forms on the fallback when wiring playback. Contact checks cannot verify missing bones, layered textures or visual quality in the game.
