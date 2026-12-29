"""Grimmsnarl winds up its oversized right fist and swings through Play Rough.

Run with Blender's Python, or inside Blender:
    python tools/blender/strike_grimmsnarl_playrough.py [path for review pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.32

# The model faces +y. Its torso loads behind the planted legs, then drives forward with the punch.
TURNS = {
    "torso": ((13, 0, -32), (-28, 0, 40)),
    "waist": ((6, 0, -16), (-13, 0, 23)),
    "chest": ((-6, 0, 16), (15, 0, -23)),
    "head": ((-12, 0, 22), (18, 0, -32)),
    "jaw": ((0, 0, 0), (-9, 0, 0)),
    "arm_right": ((25, 0, -32), (-36, 0, 15)),
    "arm_right2": ((-24, 0, 18), (46, 0, -22)),
    "arm_right3": ((20, 0, -10), (-24, 0, 10)),
    "arm_right4": ((-12, 0, 0), (18, 0, 0)),
    "arm_left": ((4, 0, 24), (-4, 0, -18)),
    "arm_left2": ((18, 0, 18), (-10, 0, -12)),
    "arm_left3": ((-12, 0, 0), (12, 0, 0)),
    "back_hair": ((5, 0, -16), (-14, 0, 22)),
    "back_hair2": ((0, 0, -12), (-12, 0, 18)),
    "back_hair_left": ((0, 0, -10), (12, 0, 15)),
    "back_hair_right": ((0, 0, 10), (-12, 0, -15)),
    "head_hair_left2": ((0, 0, -8), (12, 0, 12)),
    "head_hair_right2": ((0, 0, 8), (-12, 0, -12)),
}

# Body weight follows the punch; the face and hands are solved to their planted/striking positions.
MOVES = {"body": ((0, -0.18, -0.05), (0, 0.24, 0.04))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2", "leg_left3"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2", "leg_right3"], STAY, True),
    ("hand_right", ["arm_right", "arm_right2", "arm_right3", "arm_right4", "wrist_right"],
     ((-0.08, -0.7, 0.32), (-0.12, 1.35, 0.34)), False),
]

VIEWS = {
    "side": ((4.2, 3.0, 1.7), (0, 0.1, 1.2)),
    "behind": ((-2.2, -4.2, 3.1), (0, 0.1, 1.4)),
}


if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0861_grimmsnarl", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
