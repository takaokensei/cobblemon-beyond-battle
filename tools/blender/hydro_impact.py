"""Pressure spray study. Run blender -b -P tools/blender/hydro_impact.py -- /tmp/hydro
One unit is a block. Frames are ticks. The two rows compare floor and wall rebounds.
"""
import math
from pathlib import Path
import random
import sys

import bpy
from mathutils import Vector

out = Path(sys.argv[sys.argv.index("--") + 1])
out.mkdir(parents=True, exist_ok=True)
scene = bpy.data.scenes.new("Spray study")
bpy.context.window.scene = scene
scene.render.engine = 'CYCLES'
scene.cycles.samples = 1
scene.cycles.use_denoising = False
scene.render.resolution_x, scene.render.resolution_y = 400, 300
scene.render.fps = 20
scene.view_settings.view_transform = 'Standard'
scene.world = bpy.data.worlds.new("Sky")
scene.world.color = (.028, .045, .07)


def paint(name, color):
    material = bpy.data.materials.new(name)
    material.use_nodes = True
    nodes = material.node_tree.nodes
    shader = nodes.new("ShaderNodeEmission")
    shader.inputs[0].default_value = (*color, 1)
    material.node_tree.links.new(shader.outputs[0], nodes["Material Output"].inputs[0])
    return material


def box(material):
    bpy.ops.mesh.primitive_cube_add(size=2)
    ob = bpy.context.object
    ob.data.materials.append(material)
    return ob


foam = paint("Foam", (.76, 1, 1))
crest = paint("Crest", (.18, .72, 1))
water = paint("Runoff", (.025, .28, .74))
stone = paint("Stone", (.12, .15, .2))
bpy.ops.object.camera_add()
cam = scene.camera = bpy.context.object
cam.data.type = 'ORTHO'
cam.data.ortho_scale = 5.3
for wall in (False, True):
    rng = random.Random(13)
    n = Vector((0, -1, 0) if wall else (0, 0, 1))
    across = Vector((1, 0, 0))
    along = n.cross(across)
    cam.location = (6, -4, 2) if wall else (0, -7, 3)
    cam.rotation_euler = (Vector((0, 0, 0 if wall else .7)) - cam.location).to_track_quat('-Z', 'Y').to_euler()
    surface = box(stone)
    surface.location = -n * .11
    surface.scale = (4, .1, 4) if wall else (4, 4, .1)
    for i in range(40):
        angle = i * 2.4
        tangent = across * math.cos(angle) + along * math.sin(angle)
        velocity = n * rng.uniform(.15, .34) + tangent * rng.uniform(.09, .22)
        delay = i % 3 * 4
        for k, mat in enumerate((foam, crest, water)):
            drop = box(mat)
            for frame in range(32):
                t = frame - delay - k * .52
                pos = velocity * t + Vector((0, 0, -.021 * t * t))
                size = (.076 + .012 * k) * (1 - t / 15)
                drop.location = pos
                drop.scale = (size if 0 <= t < 15 and pos.dot(n) >= 0 else 0,) * 3
                drop.keyframe_insert("location", frame=frame)
                drop.keyframe_insert("scale", frame=frame)
    for frame in range(1, 18, 3):
        scene.frame_set(frame)
        scene.render.filepath = str(out / f"{'wall' if wall else 'floor'}-{frame:02}.png")
        bpy.ops.render.render(write_still=True)
    for obj in list(scene.objects):
        if obj != cam:
            bpy.data.objects.remove(obj, do_unlink=True)
