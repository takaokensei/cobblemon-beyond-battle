# 3D scenes

Made with code in Blender (`bpy` 5.3). The islands and fallback creatures are original. Keep game models and source textures out of the repository.

```sh
python wiki/models/build.py OUT_DIR            # or only some scenes: ... OUT_DIR moves life
npx gltfpack -i OUT_DIR/moves.glb -o wiki/public/models/moves.glb -cc -kn -km -kv -vc 10 -vp 14
```

Keep the `-kn` and `-km` options: the page moves objects by their names and picks materials by theirs (see `src/components/scene.js`).

## Animated partners

Run from the repository root with the wiki dependencies installed, Node.js and
Python 3.13 with bpy 5.3.1. Supply the local Fabric 1.8.4 JAR matching
`reference/test-deps.json`. No game files are needed for a normal Astro build.

```sh
~/bpy/bin/python wiki/models/partners.py local/cobblemon.jar /tmp/partner-preview --preview
~/bpy/bin/python wiki/models/partners.py local/cobblemon.jar
```

The first command previews four angles. The second renders all angles, packs
transparent WebP sheets with Sharp, and refreshes the Charmander logo and favicon.
The older `logo.py` renders only the fallback mascot.

| Island anchor | Partner | Motion |
| --- | --- | --- |
| bob_ember | Charmander | Look around, tail sweep and four emissive flame frames |
| bob_tide | Squirtle | Head tilt and tail sway |
| bob_moss | Bulbasaur | Nod, ear flick and bulb movement |
| fly_gust | Pidgey | Open-wing flight along the island orbit |

Each sheet has 16 columns of views and 16 rows of poses. The camera tilt matches
the Three.js scene. To add a species, set its folder and framing in `CAST`,
check its poser and animation names, then map the GLB anchor in
`src/components/partners.js`. Verify that all frames have transparent margins
and that the feet meet the ground when rotating the scene.

The renders adapt the models, textures and animation poses in
[Cobblemon 1.8.4](https://modrinth.com/mod/cobblemon) by the Cobblemon team
and contributors. Each of these four model folders includes the same
[CC BY-NC 3.0](https://creativecommons.org/licenses/by-nc/3.0/) terms.
The rendered adaptations retain those terms. Only the rendered images are shipped.
