"""Bisharp turns its shoulder and cuts across with its bladed forearm.

Run with Blender's Python, or inside Blender:
    python tools/blender/strike_bisharp_scratch.py [path for review pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2

# The model faces +y. The shoulder turns back, then cuts across the target line.
TURNS = {
    "torso": ((16, 0, -40), (-23, 0, 45)),
    "neck": ((-6, 0, 14), (10, 0, -22)),
    "head": ((-8, 0, 18), (10, 0, -28)),
    "arm_right": ((25, 0, -38), (-36, 0, 45)),
    "arm_right2": ((-24, 0, 25), (48, 0, -60)),
    "arm_left": ((2, 0, 12), (-2, 0, -6)),
    "arm_left2": ((5, 0, -8), (-3, 0, 8)),
}

# The torso draws back before driving through the cut.
MOVES = {"body": ((0, -0.2, -0.04), (0, 0.24, 0.04))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left3", ["leg_left", "leg_left2", "foot_left", "foot_left2"], STAY, True),
    ("foot_right3", ["leg_right", "leg_right2", "foot_right", "foot_right2"], STAY, True),
    ("arm_right2", ["arm_right"], ((-0.3, -0.7, 0.3), (0.2, 1.3, 0.38)), False),
]

VIEWS = {
    "side": ((3.5, 2.6, 1.6), (0, 0.1, 0.95)),
    "behind": ((-2.1, -3.7, 2.3), (0, 0.1, 0.9)),
}


if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0625_bisharp", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
