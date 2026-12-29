"""Blender 4.3: blender -b -t 2 -P art/partner-presence/layout.py -- /tmp/presence
Frame 1 is the spawn layout. Frame 9 estimates drift for framing only.
The grey body is a bounding box proxy, one block wide and 1.35 tall.
"""
import math
import pathlib
import sys

import bpy

out = pathlib.Path(sys.argv[sys.argv.index("--") + 1])
out.mkdir(exist_ok=True, parents=True)
scene = bpy.data.scenes.new("Return cues")
bpy.context.window.scene = scene
scene.render.engine = "CYCLES"
scene.cycles.samples = 2
scene.cycles.use_denoising = False
scene.render.resolution_x, scene.render.resolution_y = 400, 340
scene.render.resolution_percentage = 100
scene.view_settings.view_transform = "Standard"
scene.world = bpy.data.worlds.new("Slate")
scene.world.color = (.026, .041, .075)
scene.frame_start, scene.frame_end = 1, 9

def mark(name, xyz, scale, color, rise=0):
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=2, location=xyz)
    obj = bpy.context.object
    obj.name = name
    obj.scale = scale
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    shader = mat.node_tree.nodes["Principled BSDF"]
    shader.inputs["Emission Color"].default_value = (*color, 1)
    shader.inputs["Emission Strength"].default_value = 1
    obj.data.materials.append(mat)
    if rise:
        obj.keyframe_insert("location", frame=1)
        obj.location.z += rise
        obj.keyframe_insert("location", frame=9)

mark("Body", (0, 0, .675), (.5, .5, .675), (.18, .26, .34))
mark("Facing", (0, -.43, .94), (.16, .14, .12), (.45, .57, .63))
# Keep the nameplate and the centre of the face clear in first person.
for side in (-1, 1):
    for i in range(3):
        mark("Spark", (side*(.68+.14*i), 0, 1.35-.24-.09*i*i), (.05,)*3, (1, .86, .61), .09)
    mark("Heart", (side*.78, 0, 1.35-.08), (.12,)*3, (1, .09, .18), .33)
bpy.ops.object.camera_add()
cam = scene.camera = bpy.context.object
cam.data.type = "ORTHO"
cam.data.ortho_scale = 3.1
for label, angle in [("front", 0), ("side", math.pi/2)]:
    cam.location = (5*math.sin(angle), -5*math.cos(angle), 1.15)
    cam.rotation_euler = (math.pi/2, 0, angle)
    for frame in (1, 9):
        scene.frame_set(frame)
        scene.render.filepath = str(out / f"{label}-{frame}.png")
        bpy.ops.render.render(write_still=True)
