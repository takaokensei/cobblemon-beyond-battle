# One fling on 427 species

[Watch twelve bodies](fling.mp4) · [Compare all 427 in alphabetical order](fling.jpg)

Read each strip at ticks 0, 17, **24** and 27. Watch the hips unwind before the tail changes sides at 1.20 seconds. Compare the sweep of Chikorita's leaf with Omanyte's shell and Snorlax's flank. The video plays twice at speed and once at one-third speed. These are rendered previews of the exported body motion. The game does not play it yet.

## Fit

The 21 moves select 433 implemented learners without a special attack clip of their own. The final file contains 188 bipeds, 101 quadrupeds, 68 floating bodies, 57 fliers and 13 serpentine bodies. Forms share one clip. Sampling all 549 included models every half tick gave a maximum slide of 0.1486 block and maximum sink of 0.0621 block. The file takes 2,906,596 bytes.

The first two reviews widened the lash, adjusted the wing sweep, kept the blade visible and staggered the chest, arm and elbow. The full review exposed rotation jumps on the return to idle and stiff legs that could not follow the hips. The fitter now uses a short rotation for those joints and reduces travel through the support chain. If a low wing or a carried object still clips the floor, the feet stay still while the free trunk and tail turn.

On 63 quadrupeds the leg joints do not follow the torso. Keeping the chest closer to the forelegs lets the head leaf or upright tail carry the sweep. The maximum drift between the front leg roots and the corresponding points on the torso fell from 0.256 to 0.041 block on Chikorita and from 0.249 to 0.040 on Leafeon.

## Six exclusions

- Tangela only has a cry. Bounsweet lacks a model animation file.
- The shared loader cannot resolve the idle of Hisuian Decidueye because the animation keys use the common form's prefix.
- Flabébé and Floette have a bone named `root` that conflicts with the scene root during the initial pose solve.
- Maushold has several bodies and no single trunk the solver recognizes.

Rebuild the full asset with `~/bpy/bin/python tools/blender/retarget/fling.py` using bpy 5.3.1 and the pinned local JAR. Passing species names instead replaces the asset with a preview subset.
