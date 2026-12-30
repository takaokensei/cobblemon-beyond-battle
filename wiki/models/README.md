# 3D scenes

Made with code in Blender (`bpy` 5.3.1). The islands and fallback creatures are original. Keep raw game models and source textures out of the repository.

```sh
python wiki/models/build.py OUT_DIR            # or only some scenes: ... OUT_DIR moves life
npx gltfpack -i OUT_DIR/moves.glb -o wiki/public/models/moves.glb -cc -kn -km -kv -vc 10 -vp 14 -af 30
```

Keep the `-kn` and `-km` options: the page moves objects by their names and picks materials by theirs (see `src/components/scene.js`).

The home, install, field-work, farm-team, life and voice islands use four-second
prop loops from `environment.py`. Export frames 0 through 120 at 30 fps.
The browser samples these clips on the same clock as the existing performers.

## Animated partners

Use Python 3.13 with bpy 5.3.1 and a local Fabric 1.8.4 JAR matching
`reference/test-deps.json`. Run from the repository root with the wiki
dependencies installed. Building the website uses the committed GLBs and
does not require Blender or the game.

```sh
python wiki/models/partners.py local/cobblemon.jar
cp -R wiki/public/partners OUT_DIR/unpacked
GLTFPACK=/path/to/gltfpack node wiki/models/pack-partners.mjs OUT_DIR/unpacked wiki/public/partners
node wiki/tests/decode.mjs OUT_DIR/unpacked wiki/public/partners
node wiki/models/check-partners.mjs
```

Blender samples opaque colors from the local texture, merges adjacent
same-color pixels into painted strips and exports a hierarchy of rigid parts.
The GLBs contain no texture images. Three.js interpolates the baked transforms
each frame, using the same lights, shadows and material as the island.
The GLB anchors keep the original actors as a fallback if loading fails.

| Island anchor | Partner | Motion |
| --- | --- | --- |
| bob_ember | Charmander | Tail flame and a dedicated open-jaw attack on Moves |
| bob_tide | Squirtle | Pond ripple on Home and water droplets aimed at the crops on Farm team |
| bob_moss | Bulbasaur | Nod, ear flick and bulb movement |
| fly_gust | Pidgey | Wingbeats and banking along the island orbit |

Keep the locator nodes used by `src/components/partners.js`. The test samples
a full turn of the island while tracking both jaws and the start of the jet.
To refresh the static logo and favicon, run `python wiki/models/portrait.py local/cobblemon.jar`.

The web meshes, animations and renders adapt assets from
[Cobblemon 1.8.4](https://modrinth.com/mod/cobblemon) by the Cobblemon team
and contributors. Each of these four model folders includes the same
[CC BY-NC 3.0](https://creativecommons.org/licenses/by-nc/3.0/) terms.
The adaptations retain those terms.

## Scene contract and attribution

Use the node names `flame_tail_*` for fallback tail embers, `flame_jet_*` for fallback jet geometry, `flame_impact_*` for arrival effects and `target_flame` for the impact point. The articulated model already supplies `locator_fire`. Leave the target empty in the Blender export and retain named nodes during optimization. Use gltfpack 1.3.0 with the options above. Rebuild the wiki so the asset manifest and content revisions follow the new GLBs.

The public inventory comes from [credits.json](credits.json) at the wiki's `credits.json` endpoint. The four model directory licenses match the noncommercial terms in NOTICE. The pinned JAR and supplied GLB metadata credit the Cobblemon team collectively. Individual artists were not independently identified. Do not infer commercial clearance or a blanket license for third-party game footage. Review attribution with the upstream team before redistributing outside this context.

The current `wiki-preview.jpg` and `interaction.jpg` were captured with Chromium at 1440 × 940, DPR 1 and reduced motion, from the wiki audit branch based on 36f8f64. The homepage shows light and dark themes. The interaction sheet uses dark mode. Keep `review.jpg` solely for comparison with the historical sprite implementation. It is not a deployed resource.

Run `python wiki/models/check-winding.py` in the same bpy environment to check
12 synthetic flat, thin, mirrored and reversed faces. This test needs no JAR.
The projection checks in `check-partners.mjs` share the production camera and
orbit. They test the eight corners of actor bounds, the flame envelope and
the target at eight angles and five aspect ratios. Buttons occupy a separate
strip below the viewport.

## Living Island overlays

The home branch is named `sway_bough`. Keep its pivot at the trunk. The gust acts on
parent nodes so the two Blender canopy clips remain independent. In island coordinates
Blender Z is up and Blender Y maps to negative Z. Keep the six cells in `pond.js`
aligned with `build.home`. The leaf underside crosses the oscillating top at about
2.65 seconds. The two rings and the lean share one interpolated contact time.
Use **Stir leaves** after recovery to replay the sequence.

The four-second illustrative attack uses the Flamethrower data at 20 ticks per second.
Charge lasts eight ticks, emission lasts 24, and the front travels for four ticks.
Recovery overlaps the departing flame. The remaining idle time is illustrative.
Farm team samples the mouth at launch and sweeps the tallest ears of wheat groups
5–7 over a 3.6-second loop. Splash bends use parent pivots to preserve the wind clips.
These changes reuse the credited partners and retain the CC BY-NC 3.0 terms above.

### On-demand track library

Use Blender's Python API 5.3.1 with ctypes support, Node, the pinned local
Cobblemon 1.8.4 JAR and gltfpack 1.3.0 on PATH (or set GLTFPACK to its binary).
The Blender environment, JAR, intermediate exports and textures stay local.
Only the adapted GLBs and credits belong in Git.

```sh
python3 tools/lab.py prepare
~/bpy/bin/python wiki/models/build-previews.py
(cd wiki && npm run build && node tests/integrity.mjs && node models/check-previews.mjs)
```

Pass `--species pikachu lapras` for a partial bake. The exporter samples the
shared importer and active Bedrock tracks at 30 Hz, converts local rotations
to glTF axes, and packs one vertex-painted rig per species with the same
compression settings as the home partners. Keep named locators and update
credits.json when changing the species list. The decoder test samples every
clip and checks the world transforms of painted geometry.

The preview dialog fetches one species on demand. It frames the envelope
of the clips, switches actions in place, and releases the renderer on close.
The three gameplay recordings are separate. Effects are illustrative and
can be hidden. A hold without a named attack uses a representative element.
The lake shares the Lapras GLB and retains the poster for reduced motion,
static mode, data saving and unavailable WebGL.

### Campfire sequence

The home island starts with the pond gust. Six seconds later the fire dims.
Charmander leans in, opens its jaw and lights the fire. Squirtle jumps and
leaves a wake. Pidgey skims the water before the next gust. Press the campfire
to replay the fire beat. The same mixer clock drives the sockets, light and
water. Restore additive poses before sampling again, including on paused turns.
Run `node models/check-partners.mjs` from the wiki directory to check the jet
against both jaw locators and the wake against the landing time.

The Lapras cutout was derived from the historical credited Surf preview.
Refresh the home posters after rebuilding with `node tests/posters.mjs home`
against the production preview. The Surf gameplay still comes from 0.16 s in
`public/clips/surf.mp4`.

## Field move demonstrations

From wiki, run `python3 models/battle.py` with the pinned archive present.
The resolver intersects default species learnsets (excluding legacy-only entries),
painted rigs, useful sockets and numeric Bedrock tracks. The ordered animation
candidates follow the action timeline and AttackMotion category fallbacks.
A cry or a status clip is never counted as a dedicated attack. The selected
learnset entry, source paths and track are recorded in [battle.json](../src/data/battle.json).

Use Blender Python 5.3.1 for `models/anticipation.py` and the optional
`models/build-previews.py --battle --species charmander` reference export
(with gltfpack on PATH). The reference GLBs stay in ../build/battle-reference.
Production keeps the existing geometry intact. The browser adapts verified
animation ranges relative to the painted idle pose. This approximation may
differ from Blender on nonzero rest rotations, discontinuities and easing.
The small, locally authored anticipation curve works without the archive.
No extracted models or animation files should be added to the site.
