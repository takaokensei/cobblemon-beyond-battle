"""Clefairy winds one small arm in a circle and throws a proud Pound.

Run with Blender's Python, or inside Blender:
    python tools/blender/strike_clefairy_pound.py [path for review pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25

# Clefairy winds its right arm back and up, then pitches its little body through the hit.
TURNS = {
    "torso": ((-8, 0, -12), (12, 0, 16)),
    "arm_right": ((-30, 0, -20), (25, 0, 25)),
    "arm_right2": ((20, 0, 14), (-35, 0, -24)),
    "arm_left": ((0, 0, 8), (0, 0, -6)),
    "arm_left2": ((5, 0, 4), (-4, 0, -4)),
    "wing_left": ((15, 0, 0), (-18, 0, 0)),
    "wing_right": ((-15, 0, 0), (18, 0, 0)),
    "tail": ((0, 0, 0), (0, 0, -28)),
    "tail2": ((0, 0, 0), (0, 0, -45)),
}

MOVES = {
    "body": ((0, -0.14, 0.22), (0, 0.28, 0.2)),
    "tail": ((0, 0, 0), (0, 0, 0.18)),
    "tail2": ((0, 0, 0), (0, 0, 0.3)),
}
REACHES = [
    ("hand_right", ["arm_right", "arm_right2"], ((-0.15, -0.55, 0.5), (0.1, 1.0, -0.15)), False),
]

VIEWS = {
    "side": ((2.7, 2.1, 1.3), (0, 0.1, 0.55)),
    "behind": ((-1.6, -2.8, 1.8), (0, 0.1, 0.6)),
}


if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0035_clefairy", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
