# Shared cast · Stage 1

[Watch the six casts](cast.mp4) twice at full speed and once at one third speed. The video reads across the top row first. The sheet reads down from Mightyena through Feraligatr, Aerodactyl, Seviper, Sharpedo and Snorlax.

![Rest, rise, gather, release, follow-through, recovery and rest](cast.png)

Compare ticks 12 and 20. The chin tucks as the body gathers. Head and chest open at tick 24 (1.20 s), followed by the arms, wings, fins and tail. The feet keep their idle targets and the coils turn around a fixed base. The last column shows the return to rest at tick 46.

The first pass dragged wing tips and a tail below the floor. Sweeping the wings back and countering chest pitch with the tail fixed that. A front view prompted a wider opening with delayed elbows and wing tips. The last pass deepened the neck fold on coiled bodies and lifted the hands so the gesture reads in profile.

## Reproduce from the repository root

Use Python with bpy 5.3.1, the pinned local Cobblemon JAR, g++ and FFmpeg.

```sh
bodies="mightyena feraligatr aerodactyl seviper sharpedo snorlax"
python tools/blender/retarget/cast.py $bodies
python tools/blender/retarget/preview.py companions_cast.animation.json docs/experiments/shared-cast/cast $bodies --at 0,12,20,24,27,34,46
```

These are Blender previews of the exported additive tracks. Game playback and other species await review.
