"""Water Gun silhouette study. Run in a fresh Blender process with -b -P.
Compare a narrow front and the expanding pulse from the side and downrange.
The game computes these distances from the live mouth and contact every frame.
"""
import bpy
from math import cos, sin, tau
from mathutils import Vector

scene = bpy.data.scenes.new("Water Gun")
bpy.context.window.scene = scene
scene.render.engine = 'CYCLES'
scene.cycles.samples = 1
scene.cycles.use_denoising = False
scene.render.resolution_x = 480
scene.render.resolution_y = 240
scene.render.fps = 20
scene.view_settings.view_transform = 'Standard'
scene.world = bpy.data.worlds.new("Dusk")
scene.world.color = (.025, .05, .09)


def color(name, rgb):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    emit = nodes.new("ShaderNodeEmission")
    emit.inputs[0].default_value = (*rgb, 1)
    mat.node_tree.links.new(emit.outputs[0], nodes["Material Output"].inputs[0])
    return mat


water = color("Core", (.01, .29, 1))
crest = color("Crest", (.12, .72, 1))
foam = color("Foam", (.76, .97, 1))
stone = color("Wall", (.09, .12, .16))


def cube(material):
    bpy.ops.mesh.primitive_cube_add(size=2)
    ob = bpy.context.object
    ob.data.materials.append(material)
    return ob


wall = cube(stone)
wall.location = (5.1, 0, 0)
wall.scale = (.1, 2, 2)
for i in range(50):
    x = i * .1
    for lane in range(5):
        ob = cube(water if lane == 0 else (foam if lane == 1 else crest))
        for tick in range(20):
            wave = .5 + .5 * cos(tau * (x / 1.6 - tick / 4))
            r = (.09 + .11 * x / 5) * (.82 + .48 * wave)
            angle = lane * 1.57 + x * 2 - tick * .38
            side = r * .94 if lane else 0
            ob.location = (x, side * cos(angle), side * sin(angle) + .12 * sin(x * .628))
            size = r * (.44 if lane else 1)
            ob.scale = (.07, size, size) if tick - 12 <= x * 1.4 <= tick else (0, 0, 0)
            ob.keyframe_insert("location", frame=tick)
            ob.keyframe_insert("scale", frame=tick)

for i in range(34):
    ob = cube(foam if i % 3 else crest)
    for tick in range(20):
        t = tick - 7 - i % 4
        radius = (.08 + i % 6 * .023) * t
        ob.location = (4.87 - .07 * t, radius * cos(2.4 * i), radius * sin(2.4 * i) - .012 * t * t)
        ob.scale = (max(0, .11 - .01 * t) if t >= 0 else 0,) * 3
        ob.keyframe_insert("location", frame=tick)
        ob.keyframe_insert("scale", frame=tick)

bpy.ops.object.camera_add()
cam = scene.camera = bpy.context.object
cam.data.type = 'ORTHO'
for view, position, width in (("side", (2.5, -8, 1), 6.4), ("front", (-6, -2, 1), 5.6)):
    cam.location = position
    cam.rotation_euler = (Vector((2.5, 0, 0)) - cam.location).to_track_quat('-Z', 'Y').to_euler()
    cam.data.ortho_scale = width
    for tick in (3, 7, 10, 13, 17):
        scene.frame_set(tick)
        scene.render.filepath = f"/tmp/water-gun-{view}-{tick:02}.png"
        bpy.ops.render.render(write_still=True)
print("Rendered ten Water Gun poses", bpy.app.version_string)
