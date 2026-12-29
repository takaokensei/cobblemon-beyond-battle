"""Run with blender -b -P preview.py. Original unit proxy, front and side at three ages."""
import bpy
from math import sin, cos, pi
from pathlib import Path
from mathutils import Vector

scene = bpy.data.scenes.new("Charge study")
bpy.context.window.scene = scene
scene.render.engine = 'BLENDER_WORKBENCH'
scene.render.resolution_x, scene.render.resolution_y = 480, 300
scene.render.resolution_percentage = 100
scene.display.shading.color_type = 'OBJECT'
scene.display.shading.light = 'STUDIO'
scene.world = bpy.data.worlds.new("Stage")
scene.world.color = (0.02, 0.04, 0.07)
cam = bpy.data.objects.new("View", bpy.data.cameras.new("Ortho"))
scene.collection.objects.link(cam)
scene.camera = cam
cam.data.type = 'ORTHO'
cam.data.ortho_scale = 3.5

def point(label, pos, scale, color):
    import bmesh
    mesh = bpy.data.meshes.new(label)
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=2, radius=1)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(label, mesh)
    scene.collection.objects.link(obj)
    obj.location, obj.scale, obj.color = pos, scale, (*color, 1)
    return obj

point("Body", (0,0,.45), (.38,.39,.45), (.32,.35,.45))
point("Face", (.27,0,.7), (.22,.3,.26), (.5,.55,.65))
for step in range(12):
    u = step / 11
    a = 1.6*pi*u
    r = .85*(1-.62*u*u)
    for sign in (-1,1):
        start = Vector((.65*u*u + sign*r*sin(a), sign*r*cos(a), .1+.47*u))
        dot = point("Gather", start, (.05,)*3, (.05,.65,1))
        for age, size in [(-1,0),(0,.055),(4,.05),(8,0)]:
            dot.location = start.lerp(Vector((.65,0,.57)), max(age,0)/14)
            dot.scale = (size,)*3
            dot.keyframe_insert(data_path="location",frame=1+step*2+age)
            dot.keyframe_insert(data_path="scale",frame=1+step*2+age)
for view,pos in [('front',(5,0,1.7)), ('side',(0,-5,1.7))]:
    cam.location = pos
    cam.rotation_euler = (Vector((0,0,.45))-cam.location).to_track_quat('-Z','Y').to_euler()
    for frame in (7,15,23):
        scene.frame_set(frame)
        scene.render.filepath = str(Path.cwd()/f"charge-{view}-{frame}.png")
        bpy.ops.render.render(write_still=True, scene=scene.name)
