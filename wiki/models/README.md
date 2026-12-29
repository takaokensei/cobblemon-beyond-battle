# 3D scenes

Made with code in Blender (`bpy` 5.3). Every design is original: do not add models or textures from Cobblemon or Minecraft.

```sh
python wiki/models/build.py OUT_DIR            # or only some scenes: ... OUT_DIR moves life
npx gltfpack -i OUT_DIR/moves.glb -o wiki/public/models/moves.glb -cc -kn -km -kv -vc 10 -vp 14
python wiki/models/logo.py wiki/src/assets/logo.png
```

Keep the `-kn` and `-km` options: the page moves objects by their names and picks materials by theirs (see `src/components/scene.js`).
