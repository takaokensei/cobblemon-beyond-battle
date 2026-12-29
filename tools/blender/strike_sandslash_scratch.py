"""Sandslash curls low, then opens and rakes forward with both claws.

    python tools/blender/strike_sandslash_scratch.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2

# Coil the torso and tail; open the shoulders and sweep both hands forward together.
TURNS = {
    "torso": ((-14, 0, -10), (14, 0, 10)),
    "torso2": ((-18, 0, -8), (15, 0, 8)),
    "head": ((-8, 0, 8), (8, 0, -8)),
    "arm_left": ((-10, 0, -22), (20, 0, 52)),
    "hand_left": ((0, 0, -10), (0, 0, -20)),
    "claws_left": ((-8, 0, -8), (18, 0, 30)),
    "arm_right": ((-10, 0, 22), (20, 0, -52)),
    "hand_right": ((0, 0, 10), (0, 0, 20)),
    "claws_right": ((-8, 0, 8), (18, 0, -30)),
    "tail": ((0, 0, -16), (0, 0, 12)),
    "tail2": ((0, 0, -12), (0, 0, 8)),
    "leg_left": ((18, 0, -5), (-8, 0, -5)),
    "leg_right": ((18, 0, 5), (-8, 0, 5)),
}
MOVES = {"body": ((0, -0.18, 0.07), (0, 0.28, 0.27))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left"], STAY, True),
    ("foot_right", ["leg_right"], STAY, True),
]

VIEWS = {
    "front": ((0.8, 3.8, 1.7), (0, 0.1, 0.8)),
    "behind_above": ((-2.7, -3.3, 2.8), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0028_sandslash", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
