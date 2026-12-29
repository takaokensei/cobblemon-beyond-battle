"""Side elevation of the discharge, in ticks relative to contact. Run with bpy, passing an output directory."""
import math
from pathlib import Path
import random
import sys

import bpy

out = Path(sys.argv[-1]).resolve()
out.mkdir(parents=True, exist_ok=True)
scene = bpy.data.scenes.new("Discharge")
scene.world = bpy.data.worlds.new("Dusk")
scene.world.use_nodes = True
scene.world.node_tree.nodes.get("Background").inputs[0].default_value = (.006, .014, .035, 1)
scene.view_settings.view_transform = 'Standard'
scene.render.engine = 'CYCLES'
scene.cycles.samples = 1
scene.cycles.use_denoising = False
scene.render.resolution_x, scene.render.resolution_y = 480, 180
scene.render.resolution_percentage = 100
camera = bpy.data.cameras.new("Side")
camera.type = 'ORTHO'
camera.ortho_scale = 12
scene.camera = bpy.data.objects.new("Side", camera)
scene.camera.location = (4, 0, 10)
scene.collection.objects.link(scene.camera)


def ink(name, rgb):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nodes = m.node_tree.nodes
    emit = nodes.new('ShaderNodeEmission')
    emit.inputs[0].default_value = (*rgb, 1)
    m.node_tree.links.new(emit.outputs[0], nodes.get("Material Output").inputs[0])
    return m


inks = [ink("Gold", (1, .61, .015)), ink("Core", (1, .98, .76)), ink("Contact", (1, 1, 1))]


def stroke(points, radius, color=1):
    for a, b in zip(points, points[1:]):
        count = math.ceil(abs(b-a) / radius)
        for i in range(count):
            p = a + (b-a) * i / count
            for layer, r in [(0, radius*1.65), (color, radius)]:
                k = len(vertices)
                vertices.extend((p.real+x*r, p.imag+y*r, layer*.01) for x, y in
                                [(-1, -1), (1, -1), (1, 1), (-1, 1)])
                faces.append((k, k+1, k+2, k+3))
                colors.append(layer)


for tick in (-12, -3, 0, 3, 7, 15, 25, 35):
    vertices, faces, colors = [], [], []
    rng = random.Random(tick)
    if tick < 0:
        for sign in (-1, 1):
            stroke([0j, -.14+sign*.21j, .12+sign*.15j, -.08+sign*.49j], .04)
    if -3 <= tick < 8:
        width = .125 if tick == 0 else .065
        span = 2 if tick < 0 else 8
        path = [0j]
        for i in range(1, span):
            p = i + 1j*rng.uniform(-.47, .47)
            path.extend([p, p - .18 + 1j*rng.uniform(-.38, .38)])
            if i % 2 and i + 1 < span:
                d = 1j if p.imag > 0 else -1j
                stroke([p, p+.28+.55*d, p+.68+.56*d, p+1.1+d], width*.48)
        stroke(path+[complex(span)], width)
    if 0 <= tick < 10:
        for i in range(13):
            a = math.tau*i/13
            d = complex(math.cos(a), math.sin(a))
            stroke([8+d*tick*.125, 8+d*rng.uniform(.95, 1.65)], .095/(1+tick*.65), 2)
    if tick >= 7:
        for sign in (-1, 1):
            w = (40-tick)/30
            stroke([8, 8+sign*.34*w+.44j*w, 8+sign*.67*w+.18j*w, 8+sign*1.2*w], .034)
    mesh = bpy.data.meshes.new(str(tick))
    mesh.from_pydata(vertices, [], faces)
    for m in inks:
        mesh.materials.append(m)
    for face, index in zip(mesh.polygons, colors):
        face.material_index = index
    sheet = bpy.data.objects.new(str(tick), mesh)
    scene.collection.objects.link(sheet)
    scene.render.filepath = str(out / f"discharge_{tick+12:02}.png")
    bpy.ops.render.render(write_still=True, scene=scene.name)
    sheet.hide_render = True
print("Blender", bpy.app.version_string, out)
