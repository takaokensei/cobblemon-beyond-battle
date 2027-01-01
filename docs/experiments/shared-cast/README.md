# Shared cast on 777 species

[Watch six body shapes](cast.mp4) twice at full speed and once at one third speed. Read the video across the top row first. The sheet runs down from Mightyena through Feraligatr, Aerodactyl, Seviper, Sharpedo and Snorlax.

![Rest, rise, gather, release, follow-through, recovery and rest](cast.png)

Compare ticks 12 and 20 as the chin tucks and the body gathers. Head and chest open at tick 24 (1.20 s). Arms, wings, fins and tails follow. The last column shows the return to rest at tick 46.

## Coverage

Of 786 implemented species that learn at least one of the 33 casts and lack a special attack clip, 777 passed. The file holds one clip per species and 2,915,034 bytes. All 215 alternate models of included species passed with the same keys as their common form.

The first version was too quiet. In 263 species no bone turned by 15°. The gather and the opening are now wider and the legs fold while the power builds, which leaves 52. From the gather to the release, the outline of the median body travels 26% of its height instead of 16%.

The generator asks for the full gesture first, then for less from the hips, then for a smaller arc. Among the fits that pass it keeps the one that shows the most. 33 species move less than before because their full gesture did not fit. Toxapex, Azumarill, Salazzle, Articuno and Magneton remain the quietest.

Poses are checked every half tick. The largest slide was 0.1459 blocks and the deepest penetration 0.0624. The limits are 0.15 and 0.0625.

Nine species stay out because every readable fit went too far into the floor: Marill, Azurill, Dusclops, Mawile, Shiftry, Cinccino, Stoutland, Swirlix and Morgrem.

## Rebuild from the repository root

Use Python with bpy 5.3.1, the pinned local Cobblemon JAR, g++ and FFmpeg.

```sh
python tools/blender/retarget/cast.py
python tools/blender/retarget/preview.py companions_cast.animation.json docs/experiments/shared-cast/cast mightyena feraligatr aerodactyl seviper sharpedo snorlax --at 0,12,20,24,27,34,46
```

The full bake writes measurements to `build/cast-report.json`. Passing species names to `cast.py` writes a separate sample to `build/companions_cast.animation.json`. These previews show additive tracks in Blender. The reviewer connects game playback and other release times during integration.
