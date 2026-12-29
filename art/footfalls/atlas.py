"""From the repo root: blender -b -t 2 -P art/footfalls/atlas.py"""
from math import cos, sin, pi
from pathlib import Path

import bpy

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 8
scene.cycles.use_denoising = False
scene.render.resolution_x = 192
scene.render.resolution_y = 64
scene.render.resolution_percentage = 100
scene.render.film_transparent = True
scene.view_settings.view_transform = "Standard"
bpy.ops.object.camera_add(location=(2, 0, 6))
scene.camera = bpy.context.object
scene.camera.data.type = "ORTHO"
scene.camera.data.ortho_scale = 6


def ink(name, value):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    light = nodes.new("ShaderNodeEmission")
    light.inputs[0].default_value = (value, value, value, 1)
    mat.node_tree.links.new(light.outputs[0], nodes.get("Material Output").inputs[0])
    return mat


dark = ink("Compacted ground", 0.012)
bright = ink("Catching the light", 1)


def oval(x, y, w, h, angle=0):
    for edge in (True, False):
        bpy.ops.mesh.primitive_cylinder_add(vertices=10, radius=1, depth=0.01,
            location=(x, y - (0.06 if edge else 0), 0 if edge else 0.05))
        pad = bpy.context.object
        pad.scale = (w, h, 1)
        pad.rotation_euler.z = angle
        pad.data.materials.append(bright if edge else dark)


# Toe tips face the top of the atlas. Leave a clear gutter for texture filtering.
oval(0, -0.31, 0.48, 0.38)
for side in (-1, 1):
    oval(0.25 * side, 0.49, 0.19, 0.26, -0.18 * side)
    oval(0.63 * side, 0.16, 0.17, 0.23, -0.48 * side)
oval(2, -0.36, 0.43, 0.36)
oval(2, 0.46, 0.16, 0.39)
for side in (-1, 1):
    oval(2 + 0.48 * side, 0.24, 0.16, 0.35, -0.56 * side)

# Two broken arcs, slightly squashed by the direction of travel.
for radius, start, sweep in [(0.79, 0.18, 2.6), (0.79, 3.2, 2.9), (0.57, 3.9, 1.7)]:
    for i in range(15):
        t = start + sweep * i / 14
        bpy.ops.mesh.primitive_cylinder_add(vertices=8, depth=0.01,
            location=(4 + radius*cos(t), 1.07*radius*sin(t), i*0.001))
        dot = bpy.context.object
        dot.scale = (0.06, 0.12, 1)
        dot.rotation_euler.z = t
        dot.data.materials.append(bright)

scene.render.filepath = str(Path("src/main/resources/assets/companions/textures/footfalls/steps.png").resolve())
bpy.ops.render.render(write_still=True)
