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

## Recorded playback

Recordings take priority over simulations for the exact actor and move. The guide links to the recorded pair when possible. The initial three videos come from the existing wiki guide and may predate the current mod. The player shows a single Minecraft video with native controls, 20 fps frame stepping and slow playback. It hides the Canvas stage and all simulation timing controls during replay. The comparison button switches to the independent study. The two modes can have different durations, camera angles and charge levels.

With the normal lab dependencies, a built project, a working graphical client and ffmpeg, run from the project root

```sh
python3 tools/blender/move_lab/record.py --missing --plan
# Replace PAIR with an eligible key from the plan.
python3 tools/blender/move_lab/record.py PAIR
```

Use `--missing --plan` to list the publication backlog. Select at most four
explicit pairs for one launch. Check `reviews.json` before selecting them.
Each attempted scene appends a build SHA, status and reason. Keep the
disposable directory for every pending clip until review. Inspect preparation,
release, contact and recovery and check framing throughout the clip.
For Surf, verify the wave visually even when there is no contact trace.
Review each pending entry separately and write the frame numbers and
reason in reviews.json. Use approved, redo or blocked. See HANDOVER.md for
the camera reset and special retry limits. The plan omits pending and
exhausted pairs. A failed process can leave valid pending siblings. Check
the disposable folder and ledger even on nonzero exit. Missing frames and
encoder failures do not count. Run python3 tools/blender/move_lab/test_record.py
to check these guards.

Each group starts a disposable world through the existing flameClient task. The probe teaches one move in slot zero, summons a stationary husk, clicks G and records 120 consecutive screenshots (160 for Thunder and 200 for Draco Meteor and Will-O-Wisp). The encoder requires every image, restores the intended 20 fps and writes silent MP4s under the disposable build directory. It never changes published files. A complete frame sequence alone does not prove that the move fired. Check the log and visually verify the correct partner, launch, contact, framing and recovery. Target restrictions, a different primary action or a long cast may require a custom scene. Charged studies require separate recordings.

Only after review, copy the approved clip to wiki/public/clips, register its exact actor-move key and filename stem in wiki/public/move-lab/recordings.js and credit the video in wiki/models/credits.json with the build revision. Keep the registry object valid JSON. Run the wiki test and repack the offline file. Never substitute another species or label a Blender render as a game recording.
