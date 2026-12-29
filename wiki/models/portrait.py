"""Regenerate the static wiki logo from the local model with Blender."""
import math
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "tools/blender"))
from pokemon import Pokemon, Vector, bpy


def portrait(jar, out):
    p = Pokemon(jar, "0004_charmander")
    eye = Vector((math.sqrt(.5), math.sqrt(.5), math.tan(.44)))
    center = Vector((0, 0, .48))
    p.stage(eye=center + eye * 5, look=center, width=384, height=384)
    p.scene.cycles.samples = 64
    p.scene.render.film_transparent = True
    p.scene.camera.data.type = "ORTHO"
    p.scene.camera.data.ortho_scale = 2.55
    p.scene.objects["sun"].data.energy = 2.6
    with zipfile.ZipFile(jar) as pack:
        flame = p._material(pack.read("assets/cobblemon/textures/pokemon/0004_charmander/charmander_flame1.png"))
    nodes = flame.node_tree.nodes
    shader = nodes["Principled BSDF"]
    shader.inputs["Emission Strength"].default_value = 1.2
    flame.node_tree.links.new(nodes["Image Texture"].outputs["Color"], shader.inputs["Emission Color"])
    for obj in p.scene.objects:
        if obj.type == "MESH" and obj.parent.name in ("fire", "fire2"):
            obj.data.materials[0] = flame
    p.pose(0)
    p.bones["tail"].rotation_euler.y += math.radians(14 * math.sin(-.7))
    p.scene.render.filepath = str(out)
    bpy.ops.render.render(write_still=True)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as folder:
        path = Path(folder) / "logo.png"
        portrait(sys.argv[1], path)
        subprocess.run(["node", HERE / "pack.mjs", path], check=True)
