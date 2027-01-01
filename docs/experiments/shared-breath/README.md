# Shared breath · six-body pilot

[Watch both angles](breath.mp4) at full speed and one-third speed. Read the [sheet](breath.png) from top to bottom in the order below. These are body previews from the exported clips. The game hookup and effects come later.

```sh
bodies="mightyena feraligatr aerodactyl seviper sharpedo snorlax"
py=~/bpy/bin/python
$py tools/blender/retarget/breath.py $bodies
$py tools/blender/retarget/preview.py companions_breath.animation.json build/side $bodies --at 0,9,19,24,27,37,46,54
$py tools/blender/retarget/preview.py companions_breath.animation.json build/front $bodies --front
```

Watch the chest lead the inhale, the muzzle drive forward at tick 24 and the jaw stay open as the body recoils. The default hold lasts 16 ticks. Append `--hold 32` to the bake command to double it without moving the shot. Rebuild with the default before committing.

The first revision staggered the inhale, kept the coils grounded and brought the hidden mouth past the closed face. The second deepened the recoil and widened the jaw arc, especially on bodies without a neck. The front view makes the short muzzle easier to read.
