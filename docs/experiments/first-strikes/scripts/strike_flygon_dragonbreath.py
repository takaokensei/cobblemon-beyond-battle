"""Flygon draws its neck back, then breathes forward as its wings open for Dragon Breath.

    python tools/blender/strike_flygon_dragonbreath.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.50
# Bone turns in model space: x pitches up, y rolls, z yaws left. Flygon faces +y.
TURNS = {
    "torso": ((0, 0, -10), (-10, 0, 8)),
    "chest": ((-4, 0, 0), (4, 0, 0)),
    "neck": ((12, 0, 0), (-10, 0, 0)),
    "neck2": ((10, 0, 0), (-8, 0, 0)),
    "neck3": ((8, 0, 0), (-6, 0, 0)),
    "head": ((6, 0, 0), (-4, 0, 0)),
    "head_angle": ((4, 0, 0), (-2, 0, 0)),
    "wing_left": ((0, 0, -16), (0, 0, 24)),
    "wing_left2": ((0, 0, -10), (0, 0, 18)),
    "wing_right": ((0, 0, 16), (0, 0, -24)),
    "wing_right2": ((0, 0, 10), (0, 0, -18)),
    "tail": ((0, 0, 0), (0, 0, 0)),
    "tail2": ((0, 0, 0), (0, 0, 0)),
    "tail3": ((0, 0, 0), (0, 0, 0)),
}
# Weight draws back, then the chest drives toward the target at impact.
MOVES = {"body": ((0, -0.54, 0.12), (0, 0.78, 0.10))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left2", ["leg_left", "leg_left2", "foot_left"], STAY, True),
    ("foot_right2", ["leg_right", "leg_right2", "foot_right"], STAY, True),
]
VIEWS = {
    "side": ((8.5, 2.0, 3.2), (0, 0.05, 1.35)),
    "behind": ((-6.5, -9.0, 4.8), (0, 0.0, 1.35)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0330_flygon", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
