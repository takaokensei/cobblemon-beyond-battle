"""Regenerate the static wiki logo from the local model with Blender."""
import math
from PIL import Image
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
    if out.suffix == ".webp":
        assert bpy.app.version[:3] == (5, 3, 1)
        p.scene.cycles.samples = 6
        p.scene.render.threads_mode = 'FIXED'
        p.scene.render.threads = 2
        frames = []
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "pose.png"
            p.scene.render.filepath = str(path)
            for i in range(12):
                t = i * math.tau / 12
                p.pose(0)
                p.bones["tail"].rotation_euler.y += math.radians(14 * math.sin(t - .7))
                p.bones["head"].location.y += .33 * math.sin(t)
                for name in ("fire", "fire2"):
                    p.bones[name].scale.y *= 1 + .14 * math.sin(3*t)
                shader.inputs["Emission Strength"].default_value = 1.2 + .45 * math.cos(3*t)
                bpy.ops.render.render(write_still=True)
                frames.append(Image.open(path).convert("RGBA").copy())
        boxes = [frame.getbbox() for frame in frames]
        left, top, right, bottom = [fn(values) for fn, values in zip((min,min,max,max),zip(*boxes))]
        size = max(right-left, bottom-top) + 6
        x, y = (right+left-size)//2, (bottom+top-size)//2
        strip = Image.new("RGBA", (96*12, 96))
        for i, frame in enumerate(frames):
            strip.paste(frame.crop((x,y,x+size,y+size)).resize((96,96), Image.Resampling.LANCZOS), (i*96,0))
        strip.putalpha(strip.getchannel("A").point(lambda a: round(a / 51) * 51))
        strip.save(out, quality=68, method=6)
        strip.crop((0,0,96,96)).save(out.with_name("logo.webp"), quality=90)
        return
    p.pose(0)
    p.bones["tail"].rotation_euler.y += math.radians(14 * math.sin(-.7))
    p.scene.render.filepath = str(out)
    bpy.ops.render.render(write_still=True)


if __name__ == "__main__":
    if "--strip" in sys.argv:
        portrait(sys.argv[1], HERE / "../src/assets/logo-strip.webp")
        sys.exit(0)
    with tempfile.TemporaryDirectory() as folder:
        path = Path(folder) / "logo.png"
        portrait(sys.argv[1], path)
        subprocess.run(["node", HERE / "pack.mjs", path], check=True)
