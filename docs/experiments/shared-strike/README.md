# Shared strike · six-body pilot

[Watch the six bodies together](strike.mp4) · [Open the pose sheet](strike.png)

The video plays twice at 20 ticks per second, then once at one third speed.
Read the grid across each row, or the sheet from top to bottom.
Mightyena lifts a paw, Feraligatr leads with its claw, Aerodactyl sweeps
a wing, Seviper and Sharpedo turn through the head and flank, and Snorlax
throws a punch. Watch the chest start to unwind while the weapon stays back.

The sheet samples ticks 0, 16, 21, 23, **24**, 29 and 44. The fifth column
is contact (1.2 s). One set of curves drives all six rigs. The support
solver releases the striking paw and plants the remaining feet or steps
them forward. Hand locators guide extension after the chest turns.
The generator checks exported playback every half tick for floor and
foot errors, and checks forward reach on whole ticks.

## Rebuild

Use Python 3.13 with bpy 5.3.1, the pinned local Cobblemon jar, g++ and FFmpeg.
From the repository root with that Python active, run

```sh
set -- mightyena feraligatr aerodactyl seviper sharpedo snorlax
python tools/blender/retarget/strike.py "$@"
python tools/blender/retarget/preview.py companions_strike.animation.json build/strike "$@" --at 0,16,21,23,24,29,44
```

This pilot has no game binding. Expansion to learners and runtime review are pending.
