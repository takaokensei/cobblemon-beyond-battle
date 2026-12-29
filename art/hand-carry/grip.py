"""Run from the project root with blender -b --factory-startup -P art/hand-carry/grip.py.
An abstract gripper studies the item silhouette at pickup and on the return stride.
One Blender unit is one block. No game geometry or textures are needed.
"""
from pathlib import Path
from math import radians
import bpy
from mathutils import Vector

if not bpy.app.background or bpy.data.filepath:
    raise RuntimeError("Use a fresh background session with --factory-startup")

scene = bpy.context.scene
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)
scene.render.engine = 'CYCLES'
scene.cycles.samples = 6
scene.cycles.use_denoising = False
scene.render.resolution_x, scene.render.resolution_y = 640, 340
scene.render.resolution_percentage = 100
scene.world.color = (0.085, 0.12, 0.21)
out = Path('build/grip').resolve()
out.mkdir(parents=True, exist_ok=True)


def part(name, parent, pos, size, color, angle=0):
    bpy.ops.mesh.primitive_cube_add()
    obj = bpy.context.object
    obj.name, obj.parent, obj.location = name, parent, pos
    obj.scale = Vector(size) / 2
    obj.rotation_euler.y = radians(angle)
    mat = bpy.data.materials.new(name)
    mat.diffuse_color = (*color, 1)
    obj.data.materials.append(mat)
    return obj


indigo, gold, mint = (0.14, 0.19, 0.44), (1.0, 0.46, 0.08), (0.02, 0.95, 0.77)
palm = part('Grip', None, (0, 0, 0), (.23, .25, .14), indigo)
bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
part('Forearm', palm, (0, .31, .055), (.16, .42, .16), indigo)
part('Cuff', palm, (0, .17, .025), (.21, .08, .21), gold)
for x in (-.08, 0, .08):
    part('Fingertip', palm, (x, -.13, .035), (.057, .08, .15), gold)
part('Pickup', palm, (0, -.035, .18), (.236, .095, .236), mint, 45)
for frame, z, pitch in ((1, 0, 12), (5, .32, -14), (8, .28, -6)):
    palm.location.z = z
    palm.rotation_euler.x = radians(pitch)
    for prop in ('location', 'rotation_euler'):
        palm.keyframe_insert(prop, frame=frame)
scene.frame_end = 8
bpy.ops.object.light_add(type='AREA', location=(1.2, -1.8, 2.5))
light = bpy.context.object
light.rotation_euler = (-light.location).to_track_quat('-Z', 'Y').to_euler()
light.data.energy, light.data.shape, light.data.size = 140, 'DISK', 2
bpy.ops.object.camera_add()
cam = scene.camera = bpy.context.object
cam.data.type, cam.data.ortho_scale = 'ORTHO', 1.55
for frame in (1, 8):
    scene.frame_set(frame)
    target = palm.location + Vector((0, .12, .13))
    for view, delta in [('front', (0, -3, .7)), ('side', (3, -.35, .5))]:
        cam.location = target + Vector(delta)
        cam.rotation_euler = (target - cam.location).to_track_quat('-Z', 'Y').to_euler()
        scene.render.filepath = str(out / f'{view}-{frame}.png')
        bpy.ops.render.render(write_still=True)
