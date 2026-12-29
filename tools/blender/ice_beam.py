"""Ice Beam silhouette study. Run in a fresh Blender process with -b -P.
Compare the release and branching frost from the side and downrange.
The game computes these distances from the live mouth and contact every frame.
"""
import bpy
from math import cos, sin, tau
from mathutils import Vector

scene = bpy.data.scenes.new("Ice Beam")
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


edge = color("Glacier", (.11, .74, 1))
light = color("White ice", (.78, 1, 1))
shade = color("Facet", (.08, .32, .72))
stone = color("Wall", (.09, .12, .16))


def cube(material, at, size):
    bpy.ops.mesh.primitive_cube_add(size=2, location=at)
    ob = bpy.context.object
    ob.data.materials.append(material)
    ob.scale = size
    return ob


cube(stone, (5.1, 0, 0), (.1, 2, 2))
for i in range(40):
    x = (i + .5) / 8
    for lane in range(3):
        ob = cube((light, edge, shade)[lane], (x, 0, 0), (0, 0, 0))
        for tick in range(-3, 14):
            angle = i * .35 - tick * .65 + lane * 2.8
            r = .07 + .025 * x / 5
            side = .95 * r if lane else 0
            ob.location = (x, side * cos(angle), side * sin(angle))
            size = r * (.55 if lane else 1)
            ob.scale = (.065, size, size) if tick - 10 < x * .4 <= tick + 2 else (0, 0, 0)
            ob.keyframe_insert("location", frame=tick)
            ob.keyframe_insert("scale", frame=tick)

# Grow the stem before the two forks, with staggered peaks and short shadows.
for i in range(9):
    angle = 2.4 * i
    for j in range(4 + i % 5):
        for branch in ([0, -1, 1] if j >= 4 else [0]):
            distance = j * .137
            spread = branch * (j - 3) * .105
            y = distance * cos(angle) - spread * sin(angle)
            z = distance * sin(angle) + spread * cos(angle)
            ob = cube((edge, light, shade)[(j + branch) % 3], (4.97, y, z), (0, 0, 0))
            ob.rotation_euler.x = angle + branch * .6
            for tick, scale in ((j - 1, 0), (j + 1, 1.4), (j + 4, 1), (32, 1), (49 - j, 0)):
                ob.scale = (.03 * scale, .105 * scale, (.07 if not branch else .04) * scale)
                ob.keyframe_insert("scale", frame=tick)

bpy.ops.object.camera_add()
cam = scene.camera = bpy.context.object
cam.data.type = 'ORTHO'
for view, position, width in (("side", (2.5, -8, 1), 6.4), ("front", (-6, -2, 1), 5.6)):
    cam.location = position
    cam.rotation_euler = (Vector((2.5, 0, 0)) - cam.location).to_track_quat('-Z', 'Y').to_euler()
    cam.data.ortho_scale = width
    for tick in (-1, 2, 7, 13, 43):
        scene.frame_set(tick)
        scene.render.filepath = f"/tmp/ice-beam-{view}-{tick+1:02}.png"
        bpy.ops.render.render(write_still=True)
print("Rendered ten Ice Beam poses", bpy.app.version_string)
