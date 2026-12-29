"""Rock Slide timing study. Run in a fresh Blender process at 20 fps."""
import bpy
from math import cos, sin
from mathutils import Vector

scene = bpy.data.scenes.new("Rock Slide")
bpy.context.window.scene = scene
scene.render.engine = 'CYCLES'
scene.cycles.samples = 2
scene.render.resolution_x = 400
scene.render.resolution_y = 300
scene.render.fps = 20
scene.world = bpy.data.worlds.new("Sky")
scene.world.color = (.16, .2, .28)
bpy.ops.object.light_add(type="SUN", rotation=(.48, -.6, 0))
bpy.context.object.data.energy = 5


def stone(rgb):
    bpy.ops.mesh.primitive_cube_add(size=2)
    obj = bpy.context.object
    mat = bpy.data.materials.new("Basalt")
    mat.diffuse_color = (*rgb, 1)
    obj.data.materials.append(mat)
    bevel = obj.modifiers.new("Chips", "BEVEL")
    bevel.width = .34
    return obj


ground = stone((.1, .17, .15))
ground.location.z = -.04
ground.scale = (8, 8, .04)
for i, delay in enumerate((0, 4, 8, 13, 18)):
    obj = stone((.34, .19, .11))
    radius = .61 if not i else .42
    for tick in range(10, 87):
        age = tick - 21 - delay
        t = min(1, max(0, age / 8))
        d = (.86 if i else 0) + .48 * t
        height = 4 * (1 - (1 + age / 10)**2) if age < 0 else 1.7 * t * (1 - t)
        size = radius * min(1, max(0, 1 + age / 10) * 5) * (1 - .72 * t)
        obj.location = (cos(2.4*i)*d, sin(2.4*i)*d, size + height)
        obj.scale = (size, size, size)
        obj.rotation_euler = (age * .17 if age < 0 else t, 0, i + t)
        for key in ("location", "scale", "rotation_euler"):
            obj.keyframe_insert(key, frame=tick)
bpy.ops.object.camera_add()
cam = scene.camera = bpy.context.object
cam.data.type = 'ORTHO'
cam.data.ortho_scale = 6
for view, pos in (("front", (0,-9,3)), ("side", (9,0,4))):
    cam.location = pos
    cam.rotation_euler = (Vector((0,0,1.75)) - cam.location).to_track_quat('-Z','Y').to_euler()
    for tick in (15, 19, 21, 25, 32, 49):
        scene.frame_set(tick)
        scene.render.filepath = f"/tmp/rock-slide-{view}-{tick}.png"
        bpy.ops.render.render(write_still=True)
print("Rock Slide", bpy.app.version_string)
