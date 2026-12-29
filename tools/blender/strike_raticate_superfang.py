"""Raticate pulls back, opens its teeth and lunges into Super Fang.

    python tools/blender/strike_raticate_superfang.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05
# bone: (turn while gathering, turn at impact). The model faces +y; x pitches up, z yaws left.
TURNS = {
    "torso": ((0, 0, -12), (0, 0, 12)),
    "head": ((24, 0, -12), (-24, 0, 14)),
    "jaw": ((-42, 0, 0), (25, 0, 0)),
    "tail": ((-10, 0, 12), (-16, 0, -14)),
    "tail2": ((-12, 0, 10), (-16, 0, -12)),
    "tail3": ((-12, 0, 8), (-14, 0, -10)),
    "tail4": ((-10, 0, 5), (-10, 0, -7)),
    "ear_left": ((0, 0, -10), (0, 0, 14)),
    "ear_right": ((0, 0, 10), (0, 0, -14)),
    "whiskers_left": ((0, -12, -8), (0, 18, 10)),
    "whiskers_right": ((0, 12, 8), (0, -18, -10)),
}
# The chest recoils slightly; the head pulls much farther back before surging forward.
MOVES = {
    "torso": ((0, -0.16, -0.02), (0, 0.20, -0.02)),
    "head": ((0, -0.25, 0.06), (0, 0.45, -0.04)),
}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["body"], STAY, True),
    ("foot_right", ["body"], STAY, True),
]
VIEWS = {
    "front": ((5.6, 1.6, 1.9), (0, -0.8, 0.7)),
    "behind": ((-2.7, -5.1, 2.8), (0, -0.8, 0.65)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0020_raticate", "ground_idle", model="raticate_male"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
