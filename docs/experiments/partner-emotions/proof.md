# Partner emotions at eight blocks

## Minecraft

The same disposable scene runs with automatic defense off. The trainer orders the partner to stay, backs away eight blocks, and later calls it back. At server tick 85 the partner loses four HP, well above the low-health threshold. At tick 160 a stationary husk deals one point of damage to the trainer. The camera returns to eight blocks after knockback. No attack is requested.

![Full views of Arcanine and Lucario after injury and after the trainer was hit](distance.jpg)

Arcanine on 80802e6 above, revised build below. These are center crops of real client screenshots matched by event. Client frame numbers drift relative to server ticks during loading. Watch the crown drop below its resting height and the right paw lift before contact.

![Arcanine before and after](comparison.jpg)

Lucario uses the same clips. The lifted knee and the dust at contact make the stamp visible against grass. After the call the logged distance fell to 1.69 blocks for Arcanine and 1.25 for Lucario.

![Lucario raises its knee and stamps](lucario.jpg)

## Blender

The shared gestures animate the torso, head and ears. The stamp drives both right-leg naming conventions. Of 1,200 model files parsed in the pinned JAR, 1,093 have head or torso and 708 of those have a matching leg. These counts include alternate forms. They measure bone names, not visual validation.

![Arcanine and Lucario bending and stamping in Blender](study.jpg)

## Reproduce

Run from the root with the lab prerequisites. The optional export uses Python with bpy 5.3.1 and reads the local JAR. The camera writes a disposable copy of the probe under build and prints the screenshots directory.

```sh
python3 tools/lab.py prepare
python3 tools/idle-mood/partner_mood.py /tmp/mood-preview
./gradlew assemble
python3 tools/idle-mood/film.py
MOOD_SPECIES=lucario python3 tools/idle-mood/film.py
```

For a manual check, ask a partner to stay and spend 30 seconds at least seven blocks away in a loaded area. Return and pet with empty hands. Praise uses the existing pet interaction within eight seconds of completing a task. Comfort leaves HP unchanged. A fresh wound or a new hit on the trainer can interrupt it. Try a movement order during either reaction.
