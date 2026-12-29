"""Solar Beam, 22 ticks of charge, 15 of emission and 11 of recovery.
Run with bpy 5.3.1: python tools/blender/solar_beam.py /tmp/solar
The preview is an original mechanical test rig. Only additive channels are exported.
"""
from pathlib import Path
import math
import sys
import bpy
from pokemon import Pokemon, FPS

EXPORT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/companions/bedrock/animations/companions_solar.animation.json"


def motion(rig):
    # Plant the feet, lift in three breaths, thrust, then push back against the beam.
    # Pitch, height and longitudinal travel are independent of world aim.
    for tick, pitch, lift, back in [
        (0, 0, 0, 0), (4, 6, -0.42, 0.4), (8, -5, 0.18, 0.75),
        (11, -3, 0.05, 0.5), (15, -9, 0.32, 1.05), (17, -7, 0.2, 0.9),
        (20, -14, 0.65, 1.65), (22, 10, -0.45, -2.2), (24, 5, -0.25, -1.1),
        (26, -9, -0.5, 2.2), (29, -2, -0.4, 1.15), (32, -4, -0.48, 1.45),
        (36, -3, -0.33, 1.18), (39, 4, -0.22, -0.35), (43, -1.5, 0.14, 0.1),
        (48, 0, 0, 0),
    ]:
        rig.key("root_part", tick / FPS, (pitch, 0, 0), (0, lift, back))
    # Head counter-rotates to keep aim. The collector flexes late, then rings down.
    for part, delay, values in [
        ("head", 0.5, [-2, 2, 4, 7, -11, 9, 2, 4, -3, 1]),
        ("flower", 1, [-9, -14, -20, -24, 18, -14, 6, 2, 10, -4]),
        ("arm_left", 1, [-5, -12, -19, -26, 11, -11, -4, -6, 6, -3]),
        ("arm_right", 1.5, [-4, -10, -17, -23, 10, -10, -5, -7, 5, -2]),
        ("tail", 2.5, [7, -6, -9, -11, 18, -9, 9, -5, 10, -5]),
    ]:
        rig.key(part, 0, (0, 0, 0))
        for tick, angle in zip([4, 8, 15, 20, 22, 26, 29, 35, 39, 43], values):
            rig.key(part, (tick + delay) / FPS, (angle, 0, 0))
        rig.key(part, 48 / FPS, (0, 0, 0))


class TestStand(Pokemon):
    def __init__(self):
        self.scene = bpy.data.scenes.new("Solar motion")
        bpy.context.window.scene = self.scene
        self.scene.render.fps = FPS
        self.keys = {}
        self.bones = dict.fromkeys(("root_part", "head", "flower", "tail", "arm_left", "arm_right"))

    def preview(self, folder):
        # Model coordinates in sixteenths of a block. No game assets are needed.
        self.stage(eye=(43, -15, 18), look=(0, 0, 7), width=360, height=260)
        self.scene.cycles.samples = 6
        self.scene.camera.data.type = 'ORTHO'
        self.scene.camera.data.ortho_scale = 32
        for name, offset in dict(root_part=(0,0,6), head=(0,4,2), flower=(0,-1,3),
                                 tail=(0,-5,0), arm_left=(-4,2,0), arm_right=(4,2,0)).items():
            obj = self.bones[name] = bpy.data.objects.new(name, None)
            self.scene.collection.objects.link(obj)
            if name != "root_part":
                obj.parent = self.bones["root_part"]
            obj.location = offset
        def box(parent, center, size, rgb):
            bpy.ops.mesh.primitive_cube_add(size=1)
            block = bpy.context.object
            block.parent = self.bones.get(parent)
            block.location = center
            block.dimensions = size
            mat = bpy.data.materials.new("paint")
            mat.use_nodes = True
            mat.node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = (*rgb, 1)
            block.data.materials.append(mat)
        teal, brass, ink = (0.06, 0.44, 0.38), (1.0, 0.52, 0.04), (0.024, 0.04, 0.08)
        box(None, (0,0,-0.35), (96,96,0.7), (0.12,0.17,0.23))
        for x in (-3,3):
            for y in (-3,3):
                box(None, (x,y,1.8), (3,4,3.6), ink)
        box("root_part", (0,0,0), (8,10,6), teal)
        box("head", (0,1,0), (6,5,4), ink)
        box("head", (0,4,0), (4,1.2,2), brass)
        box("flower", (0,0,1.5), (2,2,3), ink)
        for x in (-3,0,3):
            box("flower", (x,0,3.4), (2.6,6,1), brass)
        box("tail", (0,-3,0), (1,7,1.6), ink)
        for side in ("arm_left", "arm_right"):
            box(side, (0,1,-1), (2,6,2), brass)
        for frame in range(0, 49, 2):
            self.scene.frame_set(frame)
            for name, obj in self.bones.items():
                ctrl = self.keys[name]
                obj.rotation_euler.x = -ctrl.rotation_euler.x
            travel = self.keys["root_part"].location
            self.bones["root_part"].location = (0, -travel.z, 6 + travel.y)
            from mathutils import Vector
            camera = self.scene.camera
            for label, eye in (("pose", (43,-15,18)), ("front", (4,45,16))):
                camera.location = eye
                camera.rotation_euler = (Vector((0,0,7)) - camera.location).to_track_quat("-Z", "Y").to_euler()
                self.scene.render.filepath = str(folder / f"{label}_{frame:02}.png")
                bpy.ops.render.render(write_still=True)


def build(folder):
    folder.mkdir(parents=True, exist_ok=True)
    rig = TestStand()
    motion(rig)
    rig.write(EXPORT, "animation.companions_solar.solarbeam", 48 / FPS)
    rig.preview(folder)


if __name__ == "__main__":
    build(Path(sys.argv[-1]).resolve())
