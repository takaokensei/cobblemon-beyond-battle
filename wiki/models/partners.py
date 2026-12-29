"""Bake the wiki's articulated, vertex-painted partners with Blender 5.3.1."""
import math
import sys
from collections import defaultdict
from pathlib import Path
from winding import inward_face

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "tools/blender"))
from pokemon import FPS, Pokemon, Vector, bpy

CAST = ("0004_charmander", "0007_squirtle", "0001_bulbasaur", "0016_pidgey")
SOCKETS = {"locator_jaw_lower", "locator_jaw_upper", "locator_fire", "locator_mouth"}


def paint(p):
    """Turn opaque texel runs into flat painted faces, grouped by moving part."""
    image = p.material.node_tree.nodes["Image Texture"].image
    width, height = image.size
    pixels = image.pixels[:]
    parts = defaultdict(list)
    for obj in list(p.scene.objects):
        if obj.type != "MESH":
            continue
        if all(abs(s) > .001 for s in obj.matrix_world.to_scale()) and obj.parent.name not in ("fire", "fire2"):
            parts[obj.parent].append(obj.data)
        bpy.data.objects.remove(obj, do_unlink=True)

    for bone, meshes in parts.items():
        points, faces, colors = [], [], []
        for mesh in meshes:
            center = sum((v.co for v in mesh.vertices), Vector()) / len(mesh.vertices)
            for face in mesh.polygons:
                if face.area < 1e-6:
                    continue
                a, b, _, d = [mesh.vertices[i].co for i in face.vertices]
                inward = inward_face(a, b, d, face.center, center)
                uv = [mesh.uv_layers.active.data[i].uv for i in face.loop_indices]
                u, v = uv[0]
                du, dv = uv[1].x - u, uv[3].y - v
                nx, ny = max(1, round(abs(du) * width)), max(1, round(abs(dv) * height))
                right, down = (b - a) / nx, (d - a) / ny
                for y in range(ny):
                    row = []
                    for x in range(nx):
                        px = int((u + du * (x + .5) / nx) * width) % width
                        py = int((v + dv * (y + .5) / ny) * height) % height
                        i = 4 * (py * width + px)
                        row.append(pixels[i:i+3] if pixels[i+3] > .5 else None)
                    x = 0
                    while x < nx:
                        end = x + 1
                        while end < nx and row[end] == row[x]:
                            end += 1
                        if row[x]:
                            start = a + down * y + right * x
                            edge = right * (end - x)
                            indices = tuple(range(len(points), len(points) + 4))
                            faces.append(indices[::-1] if inward else indices)
                            points.extend((start, start + edge, start + edge + down, start + down))
                            colors.extend([(*row[x], 1)] * 4)
                        x = end
        if not faces:
            continue
        mesh = bpy.data.meshes.new(bone.name + "_paint")
        mesh.from_pydata(points, [], faces)
        attr = mesh.color_attributes.new(name="Color", type="BYTE_COLOR", domain="POINT")
        for item, color in zip(attr.data, colors):
            item.color_srgb = color
        part = bpy.data.objects.new(mesh.name, mesh)
        p.scene.collection.objects.link(part)
        part.parent = bone


def animate(p, flight, attack):
    scene = p.scene
    scene.render.fps = 30
    scene.frame_start = 0
    scene.frame_end = 40 if flight else 120
    # Sample first so Blender's action evaluation cannot overwrite later poses.
    samples = []
    for f in range(scene.frame_end + 1):
        phase = math.tau * f / scene.frame_end
        p.pose(FPS * f / 30)
        head = p.bones["head"]
        if attack:
            # Eight charge ticks, 24 emitting, eight recovery. Stagger the
            # upper body around the hips so the leg hierarchy stays planted.
            def ease(a, b):
                u = min(1, max(0, (f - a) / (b - a)))
                return u*u*(3 - 2*u)

            def effort(lag):
                return ease(8+lag, 13+lag) - ease(50+lag, 60+lag)

            inhale = ease(0, 8) - ease(8, 14)
            p.bones["torso2"].rotation_euler.x += math.radians(-12*inhale + 6*effort(0))
            p.bones["arms"].rotation_euler.x += math.radians(-16*inhale + 10*effort(1))
            p.bones["neck"].rotation_euler.x += math.radians(-4*inhale + 4*effort(1))
            head.rotation_euler.x += math.radians(4*effort(2) + 2*math.sin(phase*4)*effort(1))
            p.bones["jaw"].rotation_euler.x += math.radians(43*(ease(6,12)-ease(49,56)))
            p.bones["tail"].rotation_euler.x += math.radians(-10*effort(4))
        elif not flight:
            head.rotation_euler.y += math.radians(18 * math.sin(phase))
            head.rotation_euler.x += math.radians(7 * math.sin(phase * 2))
        if "tail" in p.bones and not flight:
            p.bones["tail"].rotation_euler.y += math.radians(14 * math.sin(phase - .7))
        if "bulb" in p.bones:
            p.bones["bulb"].rotation_euler.z += math.radians(5 * math.sin(phase - .5))
            p.bones["ear_left"].rotation_euler.x += math.radians(22 * max(0, math.sin(phase)) ** 6)
        samples.append({b: (b.location.copy(), b.rotation_euler.copy()) for b in p.bones.values()})
    samples[-1] = samples[0]
    for bone in samples[0]:
        for i, prop in enumerate(("location", "rotation_euler")):
            values = [sample[bone][i] for sample in samples]
            if all(v == values[0] for v in values):
                continue
            for f, value in enumerate(values):
                setattr(bone, prop, value)
                bone.keyframe_insert(data_path=prop, frame=f)
    scene.frame_set(0)


def build(jar, folder, attack=False):
    flight = folder.endswith("pidgey")
    p = Pokemon(jar, folder, "air_fly" if flight else "ground_idle",
                model="bulbasaur_male" if folder.endswith("bulbasaur") else None)
    for name in ("wings_closed", "face_ditto", "glasses", "vines"):
        if name in p.bones:
            p.idle.setdefault(name, {})["scale"] = 0
    p.pose(0)
    paint(p)
    animate(p, flight, attack)
    for bone in reversed(list(p.bones.values())):
        if not bone.children and bone.name not in SOCKETS:
            bpy.data.objects.remove(bone, do_unlink=True)
    name = p.name + ("-jet" if attack else "")
    bpy.ops.export_scene.gltf(
        filepath=str(HERE.parent / "public/partners" / (name + ".glb")),
        export_format="GLB", export_materials="NONE", export_active_vertex_color_when_no_material=True,
        export_animation_mode="SCENE", export_anim_scene_split_object=False, export_frame_range=True, export_force_sampling=True,
        export_copyright="Adapted from Cobblemon 1.8.4 contributors, CC BY-NC 3.0 https://creativecommons.org/licenses/by-nc/3.0/",
    )


if __name__ == "__main__":
    for folder in CAST:
        build(sys.argv[1], folder)
    build(sys.argv[1], CAST[0], attack=True)
