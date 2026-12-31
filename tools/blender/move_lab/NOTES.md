# Reviewing the move queue

Open the lab from either language of the move guide. Select Roadmap, try Surf and Waterfall, then pause at Impact. Toggle Effects and scrub at quarter speed. Search by partner, move or type. A link ending in `?lang=pt&move=surf#blastoise-surf` selects a specific pairing. Motion starts paused for reduced-motion users.

The wiki serves static files from `wiki/public/move-lab`. It needs neither Blender nor the experimental Surf branch at runtime. Each selection loads one WebP sheet holding up to four actors. Keep the existing 3D and game viewers available for comparison.

## Rebuild the studies

Run at the repository root on Linux with the pinned Cobblemon JAR, bpy 5.3.1, g++, and a separate Python with NumPy and Pillow. Keep extracted source art local.

Only the 14 Surf pilot rows need additional inputs. In a **separate checkout** of #16 at `43b7508c26f14b49ee7606b483f8b3a6b0d5a424`, prepare the same JAR and run

```sh
~/bpy/bin/python tools/blender/retarget/run.py dev --out build/pilot
~/bpy/bin/python tools/blender/retarget/run.py test --out build/pilot
```

Copy the resulting dev and test directories into this checkout under `build/pilot/`. The bake checks the D clip hashes in surf.json. Keep failures visible when comparing motion, including weak results from the pilot.

```sh
python3 tools/lab.py prepare
mkdir -p build/lab
g++ -O3 -shared -std=c++17 -fPIC tools/blender/move_lab/shade.cpp -o build/lab/shade.so
~/bpy/bin/python tools/blender/move_lab/bake.py
python3 tools/blender/move_lab/publish.py
(cd wiki && node tests/move-lab.mjs)
python3 tools/blender/move_lab/publish.py --offline
```

For a quick iteration pass zero-based row indices to bake.py, for example `0 1`. Run catalog.py to see queue order. Rebuild the full set after changing the queue, rig logic or timing. The publisher checks case identity and expects all rows. The offline HTML in build/lab embeds all sheets. Never commit the build directory.

## How to refine a move

- catalog.py expands moves and strikes before filling uncovered field IDs. Queue impacts take precedence. Very short timings have a preview minimum. EXTRA provides timings for unregistered concepts.
- bake.py reads 13 authored clips, 14 Surf pilot results and produces 176 experimental clips locally. The procedural path uses the existing Pokemon and Charge helpers. Adjust family selection, anticipation and limb delays there. A change to a shared family requires review on different body shapes.
- The rasterizer projects one view at 24 poses per cast. The player uses per-frame sockets and aligns the lowest opaque pixel to the stage. This can move the feet when a tail swings low. It cannot prove grounding, reach or socket accuracy in the game.
- For changes to silhouettes, waves, projectile paths or contact bursts edit effects.js. Keep timing deterministic under scrubbing. Repack the offline version after changing the player. The Node test checks queue coverage, sheet references, timing and finite draw arguments. Review the actual pixels separately.
- These are silent web studies. Many actions share choreography and effects. The lab does not simulate a held charge, terrain, game physics or Minecraft rendering. Check the release and recovery against a real target in the client before promoting a clip. Never bulk-copy the experimental JSON into mod resources.
