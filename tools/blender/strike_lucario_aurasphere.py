"""Lucario braces at the hip and steps into a two-palm Aura Sphere release.

    python tools/blender/strike_lucario_aurasphere.py [preview folder]
"""
import math
import sys
from pathlib import Path

from charge_rig import Charge, strike
from pokemon import FPS, Pokemon
from mathutils import Vector

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.5

# Coil toward the right hip as in lucario_hold, keeping the gaze downrange.
TURNS = {
    "torso": ((-8, 0, -22), (-18, 0, 8)),
    "torso2": ((-5, 0, -18), (-10, 0, 6)),
    "torso3": ((-4, 0, -16), (-7, 0, -12)),
    "neck": ((4, 0, 18), (15, 0, -2)),
    "head": ((10, 0, 35), (17, 0, 0)),
    "tail": ((-22, 0, 12), (5, 0, -18)),
    "tail2": ((-14, 0, 8), (9, 0, -10)),
    "tail3": ((-8, 0, 6), (6, 0, -6)),
    "aura_sensors": ((-20, 0, 12), (40, 0, -8)),
    "hand_left": ((61, -31, -24), (-18, 104, 14)),
    "hand_right": ((44, -52, 12), (-10, -104, -12)),
}
MOVES = {"body": ((0.06, -0.14, -0.33), (-0.07, 0.31, -0.12))}
STAY = (0, 0, 0)
REACHES = [
    ("foot_right", ("leg_right", "leg_right3", "leg_right4"), (STAY, STAY), True),
    ("foot_left", ("leg_left", "leg_left3", "leg_left4"), ((0, 0, 0.11), (-0.12, 0.84, 0)), True),
    ("hand_right", ("arm_right", "arm_right2", "wrist_right"), ((-0.04, -0.08, -0.31), (-0.52, 1.47, 0.27)), False),
    ("hand_left", ("arm_left", "arm_left2", "wrist_left"), ((1.23, 0.36, -0.03), (0.42, 1.47, 0.27)), False),
]
VIEWS = {
    "front": ((4.2, 4.65, 2.25), (0, 0.1, 1.4)),
    "behind": ((-5.0, -3.7, 4.6), (0, 0.1, 1.4)),
}

class Lucario(Pokemon):
    def write(self, path, clip, seconds=None):
        # The standard strike interpolates straight back to rest. Raise the
        # leading paw on that return path, solving only the stepping leg.
        rig = Charge(self, {})
        foot, chain, (_, step), level = REACHES[1]
        for frame in range(round((self.seconds - 0.55) * FPS) + 1, round(self.seconds * FPS)):
            self.scene.frame_set(frame)
            x, y, z = self.keys["body"].location
            shift = Vector((-x, -z, y)) / 16
            weight = shift.y / MOVES["body"][1][1]
            target = Vector(step) * weight
            target.z += 0.14 * math.sin(math.pi * weight)
            rig.plants = [(foot, chain, target, level)]
            moves = {"body": shift}
            pose = rig.solve(rig.reach({}, moves, 1), moves)
            for bone in (*chain, foot):
                local = pose[rig.parent(bone)][0].inverted() @ pose[bone][0]
                rest = rig.still[bone][2]
                angles = local.to_euler("XYZ", self._euler(rest).to_euler())
                self.key(bone, frame / FPS, turn=[math.degrees(a) - b for a, b in zip(angles, rest)])
        super().write(path, clip, seconds)


if __name__ == "__main__":
    strike(__file__, lambda: Lucario(JAR, "0448_lucario"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
