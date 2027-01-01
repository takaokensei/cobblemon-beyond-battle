# Shared breath

[Watch the recovered bodies and alternate forms](breath.mp4) at full speed and one-third speed. [Open the alphabetical sheet](breath.png) for all 698 species. Each triplet shows the inhale (tick 19), discharge (24) and sustained recoil (37). These are offline body previews. The reviewer connects playback and effects separately.

The 33-move query finds 2,900 species–move pairs across 32 moves in Cobblemon 1.8.4. No eligible learner remains for Pyro Ball after filtering existing special clips.

Hippowdon stands on a patch of sand that belongs to its body bone. A flat patch under the feet, wider than all of them, now stays on the floor while the body moves. The sheet above shows it before this change, and the strip below shows it now.

![Hippowdon at ticks 0, 14, 20, 24, 30, 40 and 54](hippowdon.png)

## Rebuild with bpy 5.3.1

```sh
py=~/bpy/bin/python
$py tools/blender/retarget/breath.py
$py tools/blender/retarget/breath.py --preview companions_breath.animation.json build/look tangela flabebe floette charjabug maushold trevenant --at 0,9,19,24,27,37,46,54
```

The default hold lasts 16 ticks. A subset or a different duration such as `--hold 32` writes to `build/` and leaves the shipped pack intact. Inspect `build/breath-report.json` for half-tick measurements.

## Fitting unusual rigs

The preview wrapper uses the same loader as the baker. Missing and empty idles use the bind pose. The loader separates a real root bone from the scene origin and recognizes grouped bodies. Parallel heads share the beat. The solver can keep the hips still when turning a support would cause an extreme rotation.

When forms disagree on leg structure, the solver tries a stationary stance and moves the impulse up to the chest or muzzle. It checks the lowest coil across all segment counts. Models use only the bones they have. Zen Darmanitan relies on its torso and three-member Maushold omits the fourth head and torso. Contact checks cannot verify layered textures, gameplay timing or the appearance of every inherited track.
