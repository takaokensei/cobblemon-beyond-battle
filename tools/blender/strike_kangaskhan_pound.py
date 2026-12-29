"""Kangaskhan guards its pouch, then punches forward with its free arm.

    python tools/blender/strike_kangaskhan_pound.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25
# x pitches up, y rolls, z yaws to the left. Kangaskhan faces +y.
TURNS = {
    "torso": ((12, 0, -24), (-18, 0, 34)),
    "chest": ((6, 0, -10), (-12, 0, 16)),
    "neck": ((-4, 0, -12), (10, 0, 18)),
    "head": ((-8, 0, -18), (14, 0, 24)),
    "tail": ((-10, 0, 0), (-13, 0, 0)),
    "tail2": ((-6, 0, 0), (-8, 0, 0)),
    "tail3": ((-4, 0, 0), (-5, 0, 0)),
    "tail4": ((-2, 0, 0), (-3, 0, 0)),
    "tail5": ((-1, 0, 0), (-2, 0, 0)),
}
MOVES = {"body": ((0, -0.14, 0.12), (0, 0.24, 0.20))}
STAY = ((0, 0, 0), (0, 0, 0))
# The left hand stays near the pouch as a guard; the right fist pulls back and lands forward.
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_right", ["arm_right", "arm_right2"], ((0.0, -0.45, 0.18), (-0.8, 1.45, -0.45)), False),
]
VIEWS = {
    "side": ((7.4, 1.8, 3.0), (0, 0.25, 1.35)),
    "behind": ((-5.4, -6.8, 5.1), (0, 0.2, 1.25)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0115_kangaskhan", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
