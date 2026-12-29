"""Render directional character loops with Blender 5.3.1. See README.md."""
import math
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "tools/blender"))
from pokemon import FPS, Pokemon, Vector, bpy

# Folder, camera diameter and camera target height in blocks.
CAST = {
    "0004_charmander": (2.55, .48),
    "0007_squirtle": (1.85, .47),
    "0001_bulbasaur": (1.75, .4),
    "0016_pidgey": (2.25, .45),
}
STEPS = 16


def render(jar, folder, diameter, height, out, preview):
    flying = folder.endswith("pidgey")
    p = Pokemon(jar, folder, "air_fly" if flying else "ground_idle",
                model="bulbasaur_male" if folder.endswith("bulbasaur") else None)
    p.stage(width=128, height=128)
    scene = p.scene
    scene.cycles.samples = 16
    scene.render.film_transparent = True
    scene.render.use_persistent_data = True
    scene.camera.data.type = "ORTHO"
    scene.camera.data.ortho_scale = diameter
    scene.objects["sun"].data.energy = 2.6
    # The flight poser hides the folded wings. Other forms use separate accessories.
    for name in ("wings_closed", "face_ditto", "glasses", "vines"):
        if name in p.bones:
            p.idle.setdefault(name, {})["scale"] = 0
    if p.name == "charmander":
        with zipfile.ZipFile(jar) as pack:
            flames = [p._material(pack.read(f"assets/cobblemon/textures/pokemon/{folder}/charmander_flame{i}.png"))
                      for i in range(1, 5)]
        for mat in flames:
            nodes = mat.node_tree.nodes
            shader = nodes["Principled BSDF"]
            shader.inputs["Emission Strength"].default_value = 1.2
            mat.node_tree.links.new(nodes["Image Texture"].outputs["Color"], shader.inputs["Emission Color"])
    for row in range(1 if preview else STEPS):
        if p.name == "charmander":
            for obj in scene.objects:
                if obj.type == "MESH" and obj.parent.name in ("fire", "fire2"):
                    obj.data.materials[0] = flames[row % 4]
        phase = math.tau * row / STEPS
        p.pose(FPS * row / STEPS * (2 / 3 if flying else 4))
        if not flying:
            # Look around, with a nod on the return and a delayed tail or ear accent.
            p.bones["head"].rotation_euler.y += math.radians(18 * math.sin(phase))
            p.bones["head"].rotation_euler.x += math.radians(7 * math.sin(phase * 2))
            if "tail" in p.bones:
                p.bones["tail"].rotation_euler.y += math.radians(14 * math.sin(phase - .7))
            if "bulb" in p.bones:
                p.bones["bulb"].rotation_euler.z += math.radians(5 * math.sin(phase - .5))
                p.bones["ear_left"].rotation_euler.x += math.radians(22 * max(0, math.sin(phase)) ** 6)
        for col in range(0, STEPS, 4 if preview else 1):
            angle = math.tau * col / STEPS
            eye = Vector((math.sin(angle), math.cos(angle), math.tan(.44)))
            scene.camera.location = Vector((0, 0, height)) + eye * 5
            scene.camera.rotation_euler = (-eye).to_track_quat("-Z", "Y").to_euler()
            scene.render.filepath = str(out / f"{p.name}-{row}-{col}.png")
            bpy.ops.render.render(write_still=True)
            if not preview and p.name == "charmander" and row == 0 and col == 2:
                scene.render.resolution_x = scene.render.resolution_y = 384
                scene.cycles.samples = 64
                scene.render.filepath = str(out / "logo.png")
                bpy.ops.render.render(write_still=True)
                scene.render.resolution_x = scene.render.resolution_y = 128
                scene.cycles.samples = 16


if __name__ == "__main__":
    jar = Path(sys.argv[1]).resolve()
    preview = "--preview" in sys.argv
    with tempfile.TemporaryDirectory() as tmp:
        out = Path(sys.argv[2]).resolve() if preview else Path(tmp)
        out.mkdir(exist_ok=True)
        for folder, dims in CAST.items():
            render(jar, folder, *dims, out, preview)
            if not preview:
                subprocess.run(["node", HERE / "pack.mjs", out, folder.split("_")[1], str(STEPS)], check=True)
