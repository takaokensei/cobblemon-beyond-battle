# Slam · six-body pilot

[Watch the preview](slam.mp4) twice at game speed and once at one-third speed.
Read the sheet from left to right at ticks 0, 6, 13, 18, 23, 24, 27, 32 and 44.
Rows match the video in reading order: Mightyena, Feraligatr, Aerodactyl, Seviper, Sharpedo and Snorlax.

![Six bodies gathering, rising, landing and recovering](slam.png)

One set of curves drives the jump. Watch the forefeet tuck and the arms lift during the pause. The feet return on tick 24 (1.2 s), then the chest folds and the tail catches up. Bodies without planted feet brake above the floor.

After the first preview I reversed the arm swing, tucked the front paws higher and delayed the tail. After the second I kept the hands forward through contact, deepened the compression and added a clearance check for unsupported bodies. Aerodactyl's wing follow-through is still subtle in the ground pose.

Quarter-tick sampling found a maximum foot target error of 0.131 block and maximum floor penetration of 0.029 block. From ticks 24 to 28, minimum clearance was 0.198 block for Seviper and 0.151 for Sharpedo (rounded). These are offline measurements over idle, without in-game blending.

```sh
~/bpy/bin/python tools/blender/retarget/slam.py mightyena feraligatr aerodactyl seviper sharpedo snorlax
~/bpy/bin/python tools/blender/retarget/preview.py companions_slam.animation.json build/look mightyena feraligatr aerodactyl seviper sharpedo snorlax --at 0,6,13,18,23,24,27,32,44
```
