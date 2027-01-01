# Shared fling · Stage 1

[Watch two throws at speed and one in slow motion](fling.mp4) · [Compare the poses](fling.png)

Read across at ticks 0, 16, 21, **24**, 27, 32 and 44. The rows follow the command below. The hips unwind before the chest. Watch the tail change sides at release (1.20 s), then trace the same beat through the fins and the turn of the heavy flank. The preview shows body motion only.

1. After the side view, I widened the tail arc and changed the wing sweep so the wings could clear the floor without shrinking the whole turn.
2. After the front view, I added chest follow-through, turned the blade to keep its face visible and let the arm lead the elbow on bodies without a tail.

Half-tick playback of the compact clips gave a maximum slide of 0.0696 block and a maximum sink of 0.0534 block. The floor check reduced Aerodactyl to 85% after the chest change. The other five kept the full turn.

```sh
set -- mightyena feraligatr aerodactyl seviper sharpedo snorlax
~/bpy/bin/python tools/blender/retarget/fling.py "$@"
~/bpy/bin/python tools/blender/retarget/preview.py companions_fling.animation.json docs/experiments/shared-fling/fling "$@" --front --at 0,16,21,24,27,32,44
```
