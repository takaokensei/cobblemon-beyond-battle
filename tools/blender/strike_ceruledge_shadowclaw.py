"""Ceruledge draws one arm blade back and cuts across with Shadow Claw.

Run with Blender's Python, or inside Blender:
    python tools/blender/strike_ceruledge_shadowclaw.py [path for review pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2

# Ceruledge turns its torso to load the blade arm, then cuts across the target and recoils.
TURNS = {
    "torso": ((4, 0, -28), (-12, 0, 28)),
    "waist": ((8, 0, -36), (-18, 0, 48)),
    "chest": ((0, 0, -15), (-18, 0, 32)),
    "head": ((-2, 0, 14), (8, 0, -20)),
    "arm_right": ((-18, 0, -38), (22, 0, 58)),
    "arm_right2": ((12, 0, -20), (-18, 0, 30)),
    "blade_right": ((0, 0, -10), (0, 0, 20)),
    "arm_left": ((-8, 0, 16), (12, 0, -22)),
    "arm_left2": ((4, 0, 8), (-8, 0, -12)),
    "tail": ((0, 0, -14), (0, 0, 22)),
}

MOVES = {
    "body": ((0, -0.28, 0.05), (0, 0.36, 0.04)),
}

STILL = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left_rotation", ["leg_left", "leg_left2", "leg_left2_rotation", "foot_left"], STILL, True),
    ("foot_right_rotation", ["leg_right", "leg_right2", "leg_right2_rotation", "foot_right"], STILL, True),
    ("blade_right", ["arm_right", "arm_right2", "arm_right3"], ((-0.2, -0.5, 0.4), (0.45, 0.95, 0.25)), False),
]

VIEWS = {
    "side": ((5.8, 3.6, 2.6), (0, 0.1, 0.9)),
    "behind": ((-3.2, -5.8, 3.1), (0, 0.1, 0.9)),
    "front": ((0.2, 6.5, 2.9), (0, 0.1, 0.9)),
}


if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0937_ceruledge", "ground_idle", texture="ceruledge_1"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
