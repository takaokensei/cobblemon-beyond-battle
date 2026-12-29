"""Bayleef winds up with its head leaf, then whips it forward for Razor Leaf.

    python tools/blender/strike_bayleef_razorleaf.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.50
# Bone turns in model space: x pitches up, y rolls, z yaws left. Bayleef faces +y.
TURNS = {
    "torso": ((12, 0, -10), (-8, 0, 6)),
    "neck": ((-12, 0, 0), (-10, 0, 0)),
    "neck2": ((-10, 0, 0), (-8, 0, 0)),
    "head": ((-12, 0, -6), (-6, 0, 4)),
    "head_leaf": ((-25, 0, -8), (52, 0, 14)),
    "head_leaf2": ((-18, 0, -6), (38, 0, 10)),
    "head_leaf3": ((-12, 0, -4), (27, 0, 6)),
    "head_leaf4": ((-8, 0, -2), (20, 0, 4)),
    "tail": ((0, 0, 12), (0, 0, -14)),
    "tail2": ((0, 0, 10), (0, 0, -12)),
}
# Body and neck draw back, then follow the leaf's forward whip.
MOVES = {"body": ((0, -0.28, 0.18), (0, 0.34, 0.08))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("locator_foot_primary1", ["leg_front_right", "leg_front_right2"], STAY, True),
    ("locator_foot_primary2", ["leg_front_left", "leg_front_left2"], STAY, True),
    ("locator_foot_secondary1", ["leg_back_right", "leg_back_right2"], STAY, True),
    ("locator_foot_secondary2", ["leg_back_left", "leg_back_left2"], STAY, True),
]
VIEWS = {
    "side": ((7.0, 2.5, 3.0), (0, 0.0, 1.0)),
    "behind": ((-4.5, -6.5, 4.0), (0, 0.0, 1.0)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0153_bayleef", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
