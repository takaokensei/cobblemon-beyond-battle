"""Blender 5.3.1 motion study for a metal striker. No character meshes.
Run with bpy Python. The printed samples drive the rush in BulletPunch.kt.
"""
import bpy
from math import pi

scene = bpy.data.scenes.new("Steel striker")
bpy.context.window.scene = scene
scene.render.fps = 60
scene.frame_start, scene.frame_end = 1, 40

# The empty represents the leading edge, measured along the collision-clipped lane.
tip = bpy.data.objects.new("Leading edge", None)
scene.collection.objects.link(tip)
for frame, distance in [(1, .14), (10, .055), (16, .0), (19, .08), (23, .84), (25, 1.)]:
    tip.location.x = distance
    tip.keyframe_insert(data_path="location", frame=frame)

# Three opposing steel teeth make it easy to inspect contact in the viewport.
for i in range(3):
    bpy.ops.mesh.primitive_cone_add(vertices=4, radius1=.065, radius2=0, depth=.24)
    tooth = bpy.context.object
    tooth.name = "Tooth %d" % i
    tooth.parent = tip
    tooth.rotation_euler.y = pi / 2
    tooth.location = (-.12, (i-1)*.095, .04 if i == 1 else 0)

bpy.ops.mesh.primitive_cube_add(size=1, location=(1.05, 0, 0))
bpy.context.object.scale = (.1, 1, 1)
samples = []
for frame in range(1, 26):
    scene.frame_set(frame)
    samples.append(round(tip.location.x, 4))
assert min(samples) >= 0 and max(samples) <= 1 and samples[-1] == 1
print("Steel travel", samples)
