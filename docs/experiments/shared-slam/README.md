# Shared slam

531 of 534 physical learners passed on Cobblemon 1.8.4. The 3,521,239-byte resource covers the common models for Bulldoze, Seismic Toss, Mud Sport, Water Sport, Rock Slide, Stomp, Body Slam, Lava Plume and Eruption. Contact is at tick 24 (1.2 s). The reviewer will connect playback and adjust the other timings.

[Watch the video](slam.mp4) twice at game speed and once at one-third speed. The grid and sheet follow the command order below. Columns show rest, crouch, hang, descent, contact, compression, rebound and rest.

![Twelve examples of the shared jump and landing](slam.png)

One set of curves drives all bodies. Forefeet tuck, the chest folds after contact and the tail catches up. Swimmers and floaters without planted feet brake above the floor. The first two preview passes changed arm swing, paw tuck, tail delay and clearance. The roster review caught angle wraps near rest and detached props. Parallel prop skeletons now follow the trunk.

The exporter checks reduced keys every quarter tick. It tries a smaller fold and tuck without lowering the jump. 477 models kept full amplitude and 54 needed less. Across accepted models the conservative bounds were 0.147 block for foot target error and 0.062 block for floor penetration. These measurements use the idle snapshot. Alternate forms and in-game blending were not validated.

## Left out

- Kadabra exceeded the floor limit even at the smallest fold (0.0638 versus 0.0625).
- Tangela has no usable idle clip in the shared loader.
- Pyukumuku lacks the animation file expected by the shared loader.

## Rebuild

Run with the pinned local JAR and bpy 5.3.1. Passing model names to the generator replaces the output with only that subset.

```sh
~/bpy/bin/python tools/blender/retarget/slam.py
~/bpy/bin/python tools/blender/retarget/preview.py companions_slam.animation.json build/final mightyena feraligatr aerodactyl seviper sharpedo snorlax conkeldurr krabby rayquaza abra haxorus mudsdale --at 0,7,17,23,24,27,33,44
```
