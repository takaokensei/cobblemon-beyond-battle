"""Render the site's logo: python logo.py OUT.png"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import *  # noqa: F403

reset()
ember((0, 0, 0), 0)
scene = bpy.context.scene
for mat in bpy.data.materials:
    if mat.name == "glow":
        bsdf = mat.node_tree.nodes["Principled BSDF"]
        attr = next(n for n in mat.node_tree.nodes if n.type == "VERTEX_COLOR")
        mat.node_tree.links.new(attr.outputs[0], bsdf.inputs["Emission Color"])
        bsdf.inputs["Emission Strength"].default_value = 1.6
scene.world.use_nodes = True
scene.world.node_tree.nodes["Background"].inputs[0].default_value = (0.55, 0.75, 0.9, 1)
scene.world.node_tree.nodes["Background"].inputs[1].default_value = 0.7
sun = bpy.data.objects.new("sun", bpy.data.lights.new("sun", "SUN"))
sun.data.energy, sun.data.angle, sun.rotation_euler = 3.2, 0.2, (0.6, 0.25, 0.9)
scene.collection.objects.link(sun)
cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam"))
cam.location, cam.data.lens = (6.2, -3.6, 3.1), 130
cam.rotation_euler = (Vector((0.02, 0, 0.8)) - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.collection.objects.link(cam)
scene.camera = cam
scene.cycles.samples = 64
scene.render.film_transparent = True
scene.view_settings.view_transform = "Standard"
scene.render.resolution_x = scene.render.resolution_y = 256
scene.render.filepath = os.path.abspath(sys.argv[1])
bpy.ops.render.render(write_still=True)
