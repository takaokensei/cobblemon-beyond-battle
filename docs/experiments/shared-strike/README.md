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
strike moves without their own physical clip. The asset is 3,173,301 bytes.
343 use a front limb and 14 swing the head or flank. **Maushold** stays out.
Its separate bodies have no shared body, torso or chest for the rig to drive.

The solver releases the striking paw and plants or steps the other feet.
On 22 bodies it reduces hip travel to keep the feet under the chest.
Playback checks at half-tick intervals measured at most 0.14914 block of
support error and 0.06179 block of floor penetration. The limits are 0.15
and 0.0625. Every track starts and ends at zero. The selected strike point
reaches furthest forward on tick 24 (1.2 s), measured on whole ticks.

Alternate forms share the common clip. Of 76 additional models checked,
58 passed. These need review before runtime playback, grouped by one
issue per form.

- Missing keyed bones on Alolan Golem and Raticate, Galarian Meowth and
  Mr. Mime, Hisuian Braviary, Zoroark and Goodra, Midnight Lycanroc,
  female Indeedee and Zero Form Palafin.
- Excess support error or floor penetration on Galarian Farfetch’d and
  Linoone, female Kadabra, Alolan Marowak and Hisuian Typhlosion.
- Alolan Sandslash peaks on tick 23. Zen Darmanitan and Hisuian Decidueye
  have no usable idle clip for this loader.

## Rebuild

Use Python 3.13 with bpy 5.3.1, the pinned local Cobblemon jar, g++ and FFmpeg.
From the repository root with that Python active, run

```sh
python tools/blender/retarget/strike.py
python tools/blender/retarget/preview.py companions_strike.animation.json build/strike hitmonchan arcanine staraptor sharpedo
```

The generator writes the asset and `build/strike-report.json`. To reproduce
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
