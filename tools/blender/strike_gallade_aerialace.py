"""Gallade draws one arm blade across its chest and cuts outward with its torso behind the slice.

    python tools/blender/strike_gallade_aerialace.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25
# Twist the waist and chest back, then cut across the target. x pitches up, z yaws left.
TURNS = {
    "torso": ((7, 0, -18), (-16, 0, 31)),
    "waist": ((0, 0, -24), (0, 0, 31)),
    "chest": ((8, 0, -22), (-14, 0, 38)),
    "head": ((-4, 0, 14), (5, 0, -8)),
    "arm_left": ((-8, 0, -28), (12, 0, -46)),
    "arm_left2": ((-5, 0, -20), (8, 0, -28)),
    "arm_right": ((12, 0, 32), (-8, 0, -44)),
    "arm_right2": ((8, 0, 46), (-12, 0, -58)),
    "arm_blade_right": ((0, 0, 14), (0, 0, -18)),
}
# Pull the hips back, then drive through the slash.
MOVES = {"body": ((0, -0.14, 0.05), (0, 0.22, 0.05))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("hand_right", ["arm_right", "arm_right2"], ((0.28, -0.10, 0.20), (-0.55, 0.18, 0.35)), False),
]
VIEWS = {
    "side": ((4.7, 2.5, 2.7), (0, 0.1, 1.0)),
    "behind": ((-3.9, -4.4, 3.2), (0, 0.05, 1.0)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0475_gallade", "ground_idle"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
