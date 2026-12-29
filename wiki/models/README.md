# 3D scenes

Made with code in Blender (`bpy` 5.3). The islands and fallback creatures are original. Keep raw game models and source textures out of the repository.

```sh
python wiki/models/build.py OUT_DIR            # or only some scenes: ... OUT_DIR moves life
npx gltfpack -i OUT_DIR/moves.glb -o wiki/public/models/moves.glb -cc -kn -km -kv -vc 10 -vp 14
```

Keep the `-kn` and `-km` options: the page moves objects by their names and picks materials by theirs (see `src/components/scene.js`).

## Animated partners

Use Python 3.13 with bpy 5.3.1 and a local Fabric 1.8.4 JAR matching
`reference/test-deps.json`. Run from the repository root with the wiki
dependencies installed. Building the website uses the committed GLBs and
does not require Blender or the game.

```sh
python wiki/models/partners.py local/cobblemon.jar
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
