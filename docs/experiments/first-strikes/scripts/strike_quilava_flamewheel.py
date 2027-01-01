"""Quilava curls into a compact shape, then lunges into Flame Wheel.

Run with Blender's Python, or inside Blender:
    python tools/blender/strike_quilava_flamewheel.py [path for review pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25

# Quilava tucks its long neck and paws in, then drives forward with its back flames spread.
TURNS = {
    "torso": ((-18, 0, 0), (28, 0, 0)),
    "torso2": ((22, 0, 0), (-18, 0, 0)),
    "torso3": ((12, 0, 0), (-14, 0, 0)),
    "head": ((32, 0, -8), (-26, 0, 18)),
    "leg_left": ((24, 0, 8), (-18, 0, -8)),
    "leg_right": ((24, 0, -8), (-18, 0, 8)),
    "fire_back_main": ((-12, 0, 0), (24, 0, 0)),
    "fire_back_left": ((-8, 0, 12), (20, 0, -16)),
    "fire_back_right": ((-8, 0, -12), (20, 0, 16)),
    "fire_back_middle": ((-6, 0, 0), (14, 0, 0)),
    "fire_head": ((8, 0, 0), (-10, 0, 0)),
}

MOVES = {
    "body": ((0, -0.18, 0.02), (0, 0.62, 0.1)),
}

REACHES = [
    ("foot_left2", ["leg_left", "foot_left"], ((0, 0, 0), (0, 0, 0)), True),
    ("foot_right2", ["leg_right", "foot_right"], ((0, 0, 0), (0, 0, 0)), True),
]

VIEWS = {
    "side": ((3.6, 2.4, 1.6), (0, 0.15, 0.65)),
    "behind": ((-2.0, -3.2, 2.1), (0, 0.1, 0.65)),
}


if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0156_quilava", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
