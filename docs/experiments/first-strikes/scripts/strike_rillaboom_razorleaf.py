"""Rillaboom gathers both hands at its chest, then swings them down for Razor Leaf.

    ~/bpy/bin/python tools/blender/strike_rillaboom_razorleaf.py docs/experiments/strike-rillaboom
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.5
# Rillaboom braces on the inhale and drives its chest and shoulders through the two arm swing.
TURNS = {
    "body": ((8, 0, -8), (-3, 0, 3)),
    "torso": ((16, 0, -14), (-6, 0, 5)),
    "torso2": ((12, 0, -10), (-5, 0, 4)),
    "torso3": ((8, 0, -7), (-4, 0, 3)),
    "neck": ((-8, 0, 8), (5, 0, -4)),
    "head": ((-10, 0, 10), (6, 0, -5)),
    "arm_right": ((-12, -8, -18), (12, 10, 15)),
    "arm_right2": ((-18, -6, -12), (16, 8, 12)),
    "arm_right3": ((-10, -4, -8), (10, 6, 10)),
    "arm_left": ((-12, 8, 18), (12, -10, -15)),
    "arm_left2": ((-18, 6, 12), (16, -8, -12)),
    "arm_left3": ((-10, 4, 8), (10, -6, -10)),
    "arm_leaf4": ((-10, 0, -8), (18, 0, 8)),
    "arm_leaf7": ((-10, 0, 8), (18, 0, -8)),
    "hair": ((4, 0, -4), (-6, 0, 5)),
    "hair2": ((3, 0, -3), (-5, 0, 4)),
}
MOVES = {"body": ((0, -0.18, 0.08), (0, 0.30, 0.02))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_right", ["arm_right", "arm_right2", "arm_right3"],
     ((-0.28, 0.45, 0.10), (-0.42, 0.75, 0.10)), False),
    ("hand_left", ["arm_left", "arm_left2", "arm_left3"],
     ((0.28, 0.45, 0.10), (0.42, 0.75, 0.10)), False),
]
VIEWS = {
    "side": ((4.5, 2.3, 2.7), (0, 0.25, 1.25)),
    "behind": ((-3.0, -5.8, 4.0), (0, 0.25, 1.35)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0812_rillaboom", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
