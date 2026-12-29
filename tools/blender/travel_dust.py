"""Study loose terrain at push-off, stride and braking. Run with bpy and an output folder."""
from pathlib import Path
from random import Random
import sys

import bpy
from mathutils import Vector

out = Path(sys.argv[-1]).resolve()
out.mkdir(parents=True, exist_ok=True)
scene = bpy.data.scenes.new("Ground contact")
scene.world = bpy.data.worlds.new("Shade")
scene.world.color = (0.04, 0.067, 0.09)
scene.view_settings.view_transform = "Standard"
scene.render.engine = "CYCLES"
scene.cycles.samples = 2
scene.cycles.use_denoising = False
scene.render.resolution_x, scene.render.resolution_y = 380, 192
scene.render.resolution_percentage = 100
lens = bpy.data.cameras.new("Lens")
lens.type = "ORTHO"
lens.ortho_scale = 4.4
scene.camera = bpy.data.objects.new("Camera", lens)
scene.collection.objects.link(scene.camera)


def pigment(rgb):
    m = bpy.data.materials.new("Soil")
    m.use_nodes = True
    emit = m.node_tree.nodes.new("ShaderNodeEmission")
    emit.inputs[0].default_value = (*rgb, 1)
    m.node_tree.links.new(emit.outputs[0], m.node_tree.nodes.get("Material Output").inputs[0])
    return m


palette = [pigment(rgb) for rgb in ((.08,.15,.08), (.46,.29,.11), (.3,.49,.1), (.85,.77,.59))]


def chip(at, size, color):
    n = len(points)
    points.extend(tuple(at[i] + size[i]*offset[i] for i in range(3))
                  for offset in [(x,y,z) for z in (-1,1) for y in (-1,1) for x in (-1,1)])
    for quad in ((0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(1,5,7,3),(0,2,6,4)):
        faces.append(tuple(n+i for i in quad))
        colors.append(color)


for phase, count, push, spread in (("launch", 12, -.23, .085), ("step", 5, -.09, .025), ("stop", 18, .11, .21)):
    for t in (2, 6, 10):
        points, faces, colors = [], [], []
        chip((0, 0, -.1), (3, 2, .1), 0)
        rng = Random(7)
        for side in (-1,1):
            for i in range(count):
                v = rng.uniform(.15,1.35)
                height = rng.uniform(.05,.19)*t - .013*t*t
                if height < 0:
                    continue
                radius = rng.uniform(.03,.085)
                chip((push*t*v, side*(.43+spread*t*rng.random()), height), (radius,)*3, rng.choice((1,2,3)))
        mesh = bpy.data.meshes.new("Clods")
        mesh.from_pydata(points, [], faces)
        for mat in palette:
            mesh.materials.append(mat)
        for face, index in zip(mesh.polygons, colors):
            face.material_index = index
        obj = bpy.data.objects.new("Sample", mesh)
        scene.collection.objects.link(obj)
        for name, pos in (("side", (0,-5,.83)), ("front", (5,0,1.05))):
            scene.camera.location = pos
            scene.camera.rotation_euler = (Vector((0,0,.35))-Vector(pos)).to_track_quat("-Z","Y").to_euler()
            scene.render.filepath = str(out / f"{name}_{phase}_{t:02}.png")
            bpy.ops.render.render(write_still=True, scene=scene.name)
        bpy.data.objects.remove(obj, do_unlink=True)
print("Blender", bpy.app.version_string, out)
