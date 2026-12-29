"""Meganium circles its neck low, then sweeps its leaf collar forward with Razor Leaf.

    python tools/blender/strike_meganium_razorleaf.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.5
# Meganium faces +y. The neck folds back, circles down, then snaps forward; the leaf collar follows in a fan.
TURNS = {
    "torso": ((10, 0, -20), (-16, 0, 26)),
    "neck": ((-24, 0, -8), (36, 0, 14)),
    "neck2": ((-30, 0, -12), (44, 0, 18)),
    "neck3": ((-22, 0, -14), (36, 0, 20)),
    "head": ((-12, 0, -18), (24, 0, 24)),
    "leaves": ((-12, 0, -6), (28, 0, 8)),
    "leaf": ((-8, 0, -8), (22, 0, 24)),
    "leaf_end": ((-10, 0, -6), (20, 0, 18)),
    "leaf2": ((8, 0, 14), (-18, 0, -30)),
    "leaf_end2": ((8, 0, 10), (-16, 0, -24)),
    "leaf3": ((-8, 0, -14), (18, 0, 30)),
    "leaf_end3": ((-8, 0, -10), (16, 0, 24)),
    "leaf4": ((8, 0, 18), (-18, 0, -28)),
    "leaf_end4": ((6, 0, 12), (-16, 0, -22)),
    "leaf5": ((-8, 0, -18), (18, 0, 28)),
    "leaf_end5": ((-6, 0, -12), (16, 0, 22)),
    "leaf6": ((-10, 0, 0), (24, 0, 0)),
    "leaf_end6": ((-8, 0, 0), (20, 0, 0)),
    "tail": ((4, 0, 20), (-14, 0, -24)),
    "tail2": ((4, 0, 16), (-12, 0, -20)),
    "tail3": ((2, 0, 12), (-10, 0, -16)),
}
# The body compresses back, then drives the neck through the strike. The four feet stay planted.
MOVES = {}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("locator_foot_primary1", ["leg_front_right", "leg_front_right2"], STAY, True),
    ("locator_foot_primary2", ["leg_front_left", "leg_front_left2"], STAY, True),
    ("locator_foot_secondary1", ["leg_back_right", "leg_back_right2"], STAY, True),
    ("locator_foot_secondary2", ["leg_back_left", "leg_back_left2"], STAY, True),
]
VIEWS = {
    "side": ((7.5, 6.0, 4.2), (0, 0.2, 1.3)),
    "behind": ((-6.0, -6.5, 5.0), (0, 0.2, 1.3)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0154_meganium", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
