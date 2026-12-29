"""Run blender -b --factory-startup -P preview.py in an empty output directory.
Original motion study of the emission cone, in blocks and ticks. The game
supplies the actual particle sprites, drag, lighting and collisions.
"""
import math
from pathlib import Path

import bpy
from mathutils import Vector

scene = bpy.data.scenes.new("Hot fragments")
bpy.context.window.scene = scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 2
scene.cycles.use_denoising = False
scene.render.resolution_x = scene.render.resolution_y = 340
scene.render.resolution_percentage = 100
scene.view_settings.view_transform = "Standard"


def box(center, size, color):
    bpy.ops.mesh.primitive_cube_add(size=1, location=center)
    part = bpy.context.object
    part.dimensions = size
    material = bpy.data.materials.new("Emission")
    material.use_nodes = True
    nodes = material.node_tree.nodes
    glow = nodes.new("ShaderNodeEmission")
    glow.inputs[0].default_value = (*color, 1)
    material.node_tree.links.new(glow.outputs[0], nodes.get("Material Output").inputs[0])
    part.data.materials.append(material)
    return part


box((0, .1, 0), (3, .2, 4), (.04, .055, .08))
box((0, -1.65, 0), (.12, 3, .12), (1, .22, .01))
bpy.ops.object.camera_add()
camera = scene.camera = bpy.context.object
camera.data.type = "ORTHO"
camera.data.ortho_scale = 4
for i in range(24):
    angle = i * math.tau / 24 + .09 * math.sin(i * 7)
    radial = Vector((math.cos(angle), 0, math.sin(angle)))
    speed = .10 + .11 * (i % 5) / 4
    velocity = radial * speed + Vector((0, -.07 - .035 * (i % 4), .09))
    part = box((0, 0, 0), (.06, .06, .06), (1, .7 - .2 * (i % 3), .05))
    for tick in (1, 3, 6):
        part.location = radial * .19 + Vector((0, -.19, -.012 * tick**2)) + velocity * tick
        part.keyframe_insert(data_path="location", frame=tick)

for name, location in (("front", (0, -6, 0)), ("side", (6, -.3, 0))):
    camera.location = location
    camera.rotation_euler = (Vector((0, -.55, 0)) - camera.location).to_track_quat("-Z", "Y").to_euler()
    for tick in (1, 3, 6):
        scene.frame_set(tick)
        output = Path.cwd() / f"{name}-{tick}.png"
        if output.exists():
            raise FileExistsError(output)
        scene.render.filepath = str(output)
        bpy.ops.render.render(write_still=True, scene=scene.name)
