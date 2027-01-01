# Shared cast on 776 species

[Watch six body shapes](cast.mp4) twice at full speed and once at one third speed. Read the video across the top row first. The sheet runs down from Mightyena through Feraligatr, Aerodactyl, Seviper, Sharpedo and Snorlax.

![Rest, rise, gather, release, follow-through, recovery and rest](cast.png)

Compare ticks 12 and 20 as the chin tucks and the body gathers. Head and chest open at tick 24 (1.20 s). Arms, wings, fins and tails follow. The last column shows the return to rest at tick 46.

## Coverage

Of 786 implemented species that learn at least one of the 33 casts and lack a special attack clip, 776 passed. They include 327 bipeds, 166 quadrupeds, 161 floating bodies, 95 fliers and 27 serpentine bodies. The 2,676,068-byte file holds one clip per species. All 215 alternate models of included species passed with the same keys as their common form.

The generator checks exported poses every half tick. It keeps the feet planted, can anchor a long tail, and lets a low jaw open from a shallower bow. Independent heads and trunks follow in sequence. Where the archive lacks a usable idle, the geometry supplies the rest pose. The largest measured slide was 0.1454 blocks and the deepest penetration was 0.06233 blocks. The limits are 0.15 and 0.0625 respectively.

Ten species stay out. Every readable fit went too far into the floor. The table gives the smallest penetration measured in blocks for each common model.

| Species | Depth | Species | Depth |
| --- | ---: | --- | ---: |
| Azumarill | 0.0701 | Marill | 0.1009 |
| Azurill | 0.1897 | Dusclops | 0.0626 |
| Mawile | 0.2062 | Shiftry | 0.1187 |
| Cinccino | 0.0845 | Stoutland | 0.1523 |
| Swirlix | 0.0777 | Morgrem | 0.1168 |

## Rebuild from the repository root

Use Python with bpy 5.3.1, the pinned local Cobblemon JAR, g++ and FFmpeg.

```sh
python tools/blender/retarget/cast.py
python tools/blender/retarget/preview.py companions_cast.animation.json docs/experiments/shared-cast/cast mightyena feraligatr aerodactyl seviper sharpedo snorlax --at 0,12,20,24,27,34,46
```

The full bake writes measurements to `build/cast-report.json`. Passing species names to `cast.py` writes a separate sample to `build/companions_cast.animation.json`. These previews show additive tracks in Blender. The reviewer connects game playback and other release times during integration.
