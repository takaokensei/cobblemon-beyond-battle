# Shared strike

[Watch six bodies together](strike.mp4) · [Open the pose sheet](strike.png)

The video plays twice at 20 ticks per second, then once at one third speed.
Read across the video grid or down the sheet. Mightyena lifts a paw,
Feraligatr leads with its claw, Aerodactyl sweeps a wing, Seviper and
Sharpedo turn through the head and flank, and Snorlax throws a punch.
The sheet samples ticks 0, 16, 21, 23, **24**, 29 and 44. Watch the chest
start to unwind while the weapon stays back. Contact is in column five.

## Coverage

One set of curves fits **357 of 358** implemented learners of the ten
strike moves without their own physical clip. The asset is 3,169,701 bytes.
343 use a front limb and 14 swing the head or flank. **Maushold** stays out.
Its separate bodies have no shared body, torso or chest for the rig to drive.

The solver releases the striking paw and plants or steps the other feet.
On 22 bodies it reduces hip travel to keep the feet under the chest.
Playback checks at half-tick intervals measured at most 0.14939 block of
support error and 0.06179 block of floor penetration. The limits are 0.15
and 0.0625. Every track starts and ends at zero. The selected strike point
reaches furthest forward on tick 24 (1.2 s), measured on whole ticks.

## Alternate forms

**72 of 76** alternate models passed, including all 58 that passed before.
Each species keeps one clip. The generator tests every model at half ticks
and only replaces a clip when all its forms pass. It can use a shared wrist,
raise a wing during wind-up, reduce wrist rotation or shorten the step.
It also reads idle poses with empty tracks or a base-species animation key.

Four forms still need separate playback selection. Their shared bones
cannot drive the same striking limb. The common models keep their clips.
The numbers below describe the failed playback of those clips.

| Blocked form | Reason |
| --- | --- |
| Alolan Golem | A single arm replaces the upper arm, lower arm and hand. Reach peaks at tick 23. |
| Zen Darmanitan | Its idle is static. Its hands lack the shared arm chain. Support error reaches 0.706 block and reach peaks at tick 23. |
| Midnight Lycanroc | Arms replace the front legs. Support error reaches 0.602 block and reach peaks at tick 27. |
| Zero Form Palafin | The arm chain is absent. The body sinks 0.104 block and reach peaks at tick 25. |

## Rebuild

Use Python 3.13 with bpy 5.3.1, the pinned local Cobblemon jar, g++ and FFmpeg.
From the repository root with that Python active, run

```sh
python tools/blender/retarget/strike.py
python tools/blender/retarget/preview.py companions_strike.animation.json build/strike hitmonchan arcanine staraptor sharpedo
```

The generator writes the asset and `build/strike-report.json`. The `forms`
entries list the missing bones, peak tick and errors per model. To reproduce
the six-body study, pass the six names below. This replaces the asset with
the selection, so regenerate the full set afterwards.

```sh
set -- mightyena feraligatr aerodactyl seviper sharpedo snorlax
python tools/blender/retarget/strike.py "$@"
python tools/blender/retarget/preview.py companions_strike.animation.json build/pilot "$@" --at 0,16,21,23,24,29,44
python tools/blender/retarget/strike.py
```

Mightyena and Seviper are pilot examples outside the learner set.
The reviewer connects playback in the game and fits other impact times.
