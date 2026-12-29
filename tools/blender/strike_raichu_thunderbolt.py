"""Raichu gathers Thunderbolt at its cheeks, then throws both arms wide.

    python tools/blender/strike_raichu_thunderbolt.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.32
# Bone turns in model space: x pitches up, y rolls, z yaws left. Raichu faces +y.
TURNS = {
    "torso": ((10, 0, -10), (-8, 0, 4)),
    "torso2": ((8, 0, -6), (-6, 0, 4)),
    "head": ((-6, 0, 0), (12, 0, 0)),
    "arm_right": ((0, 0, 35), (0, -40, -10)),
    "arm_right2": ((0, 0, 12), (0, -18, -4)),
    "arm_left": ((0, 0, -35), (0, 40, 10)),
    "arm_left2": ((0, 0, -12), (0, 18, 4)),
    "tail": ((0, 0, 12), (0, 0, -14)),
    "tail2": ((0, 0, 10), (0, 0, -12)),
    "tail3": ((0, 0, 8), (0, 0, -10)),
    "tail4": ((0, 0, 6), (0, 0, -8)),
    "tail5": ((0, 0, 4), (0, 0, -6)),
}
# The body recoils, then drives into the hit while both hands leave the cheeks.
MOVES = {"body": ((0, -0.16, 0.05), (0, 0.28, 0.15))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("toes_right", ["leg_right", "foot_right", "foot_right2"], STAY, True),
    ("toes_left", ["leg_left", "foot_left", "foot_left2"], STAY, True),
]
VIEWS = {
    "side": ((4.8, 1.5, 2.2), (0, 0.05, 1.1)),
    "behind": ((-2.8, -5.0, 3.2), (0, 0.0, 1.1)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0026_raichu", "ground_idle", model="raichu_male"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
