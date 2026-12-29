"""Export additive flight clips with bpy. Optional argument: directory for the pose sheets."""
from math import pi, sin
from pathlib import Path
import sys

import bpy
from mathutils import Vector
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_dragonair.animation.json"


def flight(name, pose, duration, times, lift, pitch, bend, roll, wave):
    rig = Pokemon(ROOT / "local/cobblemon.jar", "0148_dragonair", pose)

    def curve(bone, values, delay=0, move=False):
        for frame, value in zip((0, *(t + delay for t in times), duration), [(0, 0, 0), *values, (0, 0, 0)]):
            rig.key(bone, frame / 20, **{"move" if move else "turn": value})

    curve("body", [(0, y, 0) for y in lift], move=True)
    curve("body", [(x, 0, z) for x, z in zip(pitch, roll)])
    for i, bone in enumerate(("neck", "neck2", "neck3", "neck4")):
        curve(bone, [(a * .25, 0, -b * .26) for a, b in zip(bend, roll)], .32 * i)
    curve("head", [(-.72 * a - b * .72, 0, 0) for a, b in zip(bend, pitch)], 1)
    for side, sign in (("left", 1), ("right", -1)):
        curve("wing_" + side, [(0, sign * b * .7, sign * a * .55) for a, b in zip(bend, pitch)], 1.6)

    # A pulse travels down the spine. The last pearl settles after the rest of the tail.
    for i in range(1, 12):
        for tick in range(duration + 1):
            u = (tick - .56 * (i - 1)) / (duration - 5.6)
            if not 0 < u < 1:
                rot = (0, 0, 0)
            else:
                amp = wave * sin(pi * u) ** 2 * (.68 + .032 * i)
                rot = (amp * sin(2*pi*u), 0, .55 * amp * sin(2*pi*u + .9))
            rig.key(f"segment{i}", tick / 20, turn=rot)
    rig.write(CLIP, "animation.companions_dragonair." + name, duration / 20)
    if len(sys.argv) < 2:
        return
    out = Path(sys.argv[-1])
    out.mkdir(parents=True, exist_ok=True)
    # The generic preview loader samples translation and rotation only. Honor hidden wing meshes too.
    for bone, channel in rig.idle.items():
        if channel.get("scale") == 0 and bone in rig.bones:
            rig.bones[bone].scale = (0, 0, 0)
    rig.stage(width=480, height=300)
    rig.scene.cycles.samples = 6
    camera = rig.scene.camera
    camera.data.type = 'ORTHO'
    camera.data.ortho_scale = 7.4 if name == "takeoff" else 9.4
    for view, eye in (("side", (-8, 2, 3)), ("front", (-2, 8, 3))):
        camera.location = eye
        camera.rotation_euler = (Vector((0, -.82, 1.48))-Vector(eye)).to_track_quat("-Z", "Y").to_euler()
        for tick in range(0, duration + 1, 3):
            rig.shoot(tick, str(out / f"{name}_{view}_{tick:02}.png"))


# Trip leaves the ground on tick eight. Boost follows eleven ticks later.
flight("takeoff", "ground_idle", 18, (5, 8, 11, 15), (-1, 1, 4, 1), (7, -9, -15, 3),
       (19, -16, -12, 6), (-6, 7, 10, -3), 7)
flight("boost", "water_swim", 15, (3, 6, 9, 12), (-1, 2, 1, -.5), (-12, 12, 7, -3),
       (5, -15, -9, 4), (-13, 16, 8, -4), -10)
flight("landing", "water_swim", 21, (4, 8, 13, 18), (2, 1, -1, .5), (-12, -21, 9, -2),
       (-9, 12, 18, -5), (9, -7, -4, 2), 9)
print("Blender", bpy.app.version_string)
