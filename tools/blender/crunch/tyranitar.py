"""Crunch, 20 fps. Load the installed Tyranitar in a fresh Blender process."""
import sys
from math import sin
from pathlib import Path

import bpy
from mathutils import Vector

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from pokemon import Pokemon

root = Path(__file__).resolve().parents[3]
out = root / "src/main/resources/assets/companions/bedrock/animations/companions_tyranitar.animation.json"
preview = Path(sys.argv[-1]) if "--" in sys.argv and sys.argv[-1] != "--" else None


def export(rig, name, length, frames):
    rig.write(out, "animation.companions_tyranitar." + name, length / 20)
    if not preview:
        return
    preview.mkdir(parents=True, exist_ok=True)
    rig.stage(width=400, height=300)
    rig.scene.cycles.samples = 8
    camera = rig.scene.camera
    camera.data.type = 'ORTHO'
    camera.data.ortho_scale = 5.7
    for view, eye in (("side", (-7, 2, 2.6)), ("front", (2, 8, 2.5))):
        camera.location = eye
        camera.rotation_euler = (Vector((0, 0, 1.72)) - Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for frame in frames:
            rig.shoot(frame, str(preview / f"{name}_{view}_{frame:03}.png"))


def model():
    return Pokemon(root / "local/cobblemon.jar", "0248_tyranitar")


def pose(rig, t, pitch, neck, jaw, roll, shake, brace, down, reach, lag=0):
    def turn(bone, x, y=0, z=0, delay=0):
        rig.key(bone, (t + delay * lag) / 20, turn=(x, y, z))

    rig.key("body", t/20, move=(0, -down, 0))
    rig.key("torso", t/20, move=(0, 0, -reach))
    turn("torso", pitch * .65, shake * .16, roll)
    turn("chest", pitch * .35, shake * .24)
    turn("neck", neck * .52, shake * .28, -roll * .3, .35)
    turn("neck2", neck * .48, shake * .32, -roll * .45, .6)
    turn("head_rotation", -.55 * pitch, 0, shake * .35, .7)
    turn("jaw_closed", jaw)
    for side, sign in (("right", 1), ("left", -1)):
        turn("arm_" + side, -brace, sign * brace * .36, sign * brace * .55, .65)
        turn("hand_" + side, brace * .5, 0, sign * brace * .16, 1)
    for i, tail in enumerate(("tail", "tail2", "tail3", "tail4")):
        turn(tail, pitch * .19, -shake * .21 - roll, 0, 1 + i * .55)


p = model()
# Two deliberate footfalls. The hips compress over each planted leg, then the neck draws back.
for tick, height, stride in ((0, 0, 0), (3, 4, -1), (6, 0, -2), (25, 0, -2), (35, 0, 0)):
    for side, delay in (("right", 0), ("left", 5)):
        at = min(38, tick + delay if tick else 0)
        p.key("leg_" + side, at/20, move=(0, height, stride), turn=(height * 3, 0, 0))
        p.key("foot_" + side, at/20, turn=(-height * 4, 0, 0))
# Tick, torso, neck, jaw, roll, head shake, arms, compression, forward offset, lag.
for key in ((0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
            (3, 4, 2, 5, 5, 0, 6, 0, 0, 1), (6, 8, 6, 9, -3, 0, 10, 1.6, 1, 1),
            (8, 0, -5, 10, -6, 0, 12, 0, 1, 1), (11, 6, 3, 15, 3, 0, 14, 1.8, 2, 1),
            (16, -14, -20, 53, 0, 0, 29, .3, 0, 1), (18, -16, -26, 62, 0, 0, 34, .1, -1, 1),
            (20, 15, 13, 55, 0, 0, 19, 1, 3, .7), (21, 24, 17, 0, 0, 0, 6, 2, 5, .7),
            (23, 18, 6, 3, 3, 21, -6, 1, 4, .8), (26, 15, 8, 0, -4, -27, 5, 1, 3, .8),
            (29, 12, 2, 2, 2, 15, 4, .5, 3, .8), (32, 7, 6, 0, -1, -6, 6, 1, 2, .8),
            (36, -2, -3, 3, 0, 0, -2, 0, 0, .5), (39, 0, 0, 0, 0, 0, 0, 0, 0, 0)):
    pose(p, *key)
export(p, "crunch", 39, [0, 3, 6, 8, 11, 15, 18, 20, 21, 23, 26, 29, 32, 36, 39])

# The charged posture breathes until the five-second timeout. Release unloads it under the first step.
p = model()
def brace(t, power, tremor):
    pose(p, t, -9 * power, -12 * power, 29 * power + tremor, tremor * .3, 0,
         18 * power + tremor, 1.3 * power, -power)


brace(0, 0, 0)
brace(5, .48, 0)
for t in range(10, 113, 3):
    brace(t, .82 + .18 * min(1, t/40) + .07 * sin(t * .36), 2.1 * sin(t * .74))
export(p, "hold", 112, [0, 5, 10, 25, 40, 70])
p = model()
brace(0, 1, 0)
brace(3, .38, 0)
brace(6, 0, 0)
export(p, "release", 6, [0, 2, 4, 6])
print(bpy.app.version_string)
