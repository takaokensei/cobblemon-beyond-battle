"""Shadow Ball timing study. Use bpy or blender -b -P tools/blender/shadow_ball.py -- /tmp/shadow.
One block per unit, 20 ticks per second. The contact plane is x=6.
"""
import math
from pathlib import Path
import random
import sys

import bpy
from mathutils import Vector

out = Path(sys.argv[sys.argv.index("--") + 1]).resolve()
out.mkdir(parents=True, exist_ok=True)
scene = bpy.data.scenes.new("Collapse")
scene.render.engine = "CYCLES"
scene.cycles.samples = 1
scene.cycles.use_denoising = False
scene.render.resolution_x, scene.render.resolution_y = 420, 210
scene.render.resolution_percentage = 100
scene.render.fps = 20
scene.view_settings.view_transform = "Standard"
scene.world = bpy.data.worlds.new("Twilight")
scene.world.use_nodes = True
scene.world.node_tree.nodes["Background"].inputs[0].default_value = (.045, .08, .11, 1)
camera = bpy.data.cameras.new("Profile")
camera.type = "ORTHO"
scene.camera = bpy.data.objects.new("Study", camera)
scene.collection.objects.link(scene.camera)


def ink(name, rgb):
    material = bpy.data.materials.new(name)
    material.use_nodes = True
    nodes = material.node_tree.nodes
    shader = nodes.new("ShaderNodeEmission")
    shader.inputs[0].default_value = (*rgb, 1)
    material.node_tree.links.new(shader.outputs[0], nodes["Material Output"].inputs[0])
    return material


palette = [ink("Abyss", (.005, .001, .012)), ink("Plum", (.065, .007, .14)),
           ink("Violet", (.31, .027, .65)), ink("Lilac", (.73, .46, 1)),
           ink("Glint", (.98, .89, 1)), ink("Stone", (.19, .24, .32))]


def box(center, extent, index):
    n = len(vertices)
    vertices.extend(center + Vector((i*extent[0], j*extent[1], k*extent[2]))
                    for i in (-1, 1) for j in (-1, 1) for k in (-1, 1))
    for side in ((0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)):
        faces.append([n+i for i in side])
        colors.append(index)


for tick in (8, 23, 32, 35, 38, 40, 43, 46, 52):
    vertices, faces, colors = [], [], []
    rng = random.Random(74)
    box(Vector((6.12, 0, 0)), (.12, 2, 1.85), 5)
    travel = min(1, max(0, (tick-33)/7))
    recoil = min(1, max(0, (tick-40)/7))
    wobble = math.sin(math.pi*travel)
    r = (.06 + .53*min(tick/31, 1)) * (1-recoil**2)
    center = Vector((.55 + travel*(5.45-r), .27*wobble, .26*wobble*math.sin(8*travel)))
    if r > 0:
        # Voxel shell with three twisted lobes, lit from the inside along the silhouette.
        for i in range(-9, 10):
            for j in range(-9, 10):
                for k in range(-9, 10):
                    depth = math.sqrt(i*i+j*j+k*k)
                    if not 8.48 < depth < 9.5:
                        continue
                    d = math.hypot(min(abs(i), abs(j)), k)/9.5
                    phase = math.atan2(k, i+j)*3 + d*7 - tick*.45
                    edge = d + .12*math.sin(phase)
                    color = 0 if edge < .48 else 1 if edge < .67 else 2 if edge < .83 else 3
                    box(center + Vector((i, j, k))*r/9.5, (r/18,)*3, color)
    if 40 <= tick < 47:
        for i in range(13):
            angle = i * math.tau/13 + .24*recoil
            tip = Vector((-rng.uniform(.05, .85), math.sin(angle), math.cos(angle)))
            for j in range(7):
                dist = (1.05+j*.093) * (1-recoil)**1.6
                box(center + tip*dist, ((.092-.009*j)*(1-recoil),)*3, 3 if j < 3 else 1)
    for i in range(36):
        angle = rng.random()*math.tau + tick*.09
        dist = rng.uniform(.65, 1.58) * (1-recoil)**1.6
        speed = rng.random()
        if tick < 40:
            f = (speed+tick*.065) % 1
            dist *= 1-f
            p = center + Vector((math.cos(angle)*dist - travel*speed, speed-.5, math.sin(angle)*dist))
        else:
            p = Vector((6-.26*(1-recoil)-speed*dist, math.cos(angle)*dist, math.sin(angle)*dist))
        size = rng.uniform(.022, .087)*(1-recoil)
        if size > .005:
            box(p, (size, size, size), rng.choice([0, 1, 2, 3, 4]))
    mesh = bpy.data.meshes.new(str(tick))
    mesh.from_pydata(vertices, [], faces)
    for material in palette:
        mesh.materials.append(material)
    for poly, index in zip(mesh.polygons, colors):
        poly.material_index = index
    obj = bpy.data.objects.new(str(tick), mesh)
    scene.collection.objects.link(obj)
    for view, target, offset, scale in [
        ("side", Vector((2.75, 0, 0)), Vector((0, -10, 0)), 8.5),
        ("face", center, Vector((-10, -2, 1)), 5),
    ]:
        camera.ortho_scale = scale
        scene.camera.location = target + offset
        scene.camera.rotation_euler = (-offset).to_track_quat("-Z", "Y").to_euler()
        scene.render.filepath = str(out / f"{view}_{tick:02}.png")
        bpy.ops.render.render(write_still=True, scene=scene.name)
    obj.hide_render = True
print("Blender", bpy.app.version_string, out)
