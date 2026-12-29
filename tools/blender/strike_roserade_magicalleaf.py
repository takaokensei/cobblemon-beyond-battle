"""Roserade crosses its bouquets, then opens them toward the target.

    python tools/blender/strike_roserade_magicalleaf.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.5
# The torso bows while the hands gather, then the chest and head open to the target.
TURNS = {
    "torso": ((12, 0, 0), (-6, 0, 0)),
    "upper_torso": ((10, 0, -4), (-4, 0, 4)),
    "neck": ((8, 0, 0), (-2, 0, 0)),
    "head": ((4, 0, 0), (0, 0, 0)),
    "cape": ((-6, 0, -5), (8, 0, 7)),
    "cape2": ((-4, 0, -4), (6, 0, 6)),
    "cape3": ((-3, 0, -3), (5, 0, 5)),
}
# Shift the weight back, then take one small dancing step toward the target.
MOVES = {"body": ((0, -0.10, 0), (0, 0.14, 0))}
STAY = ((0, 0, 0.04), (0, 0, 0.04))
# Cross the bouquet hands at the chest, then open wide and forward on impact.
REACHES = [
    ("locator_foot_primary", ["right_upper_leg", "right_lower_leg"], STAY, True),
    ("locator_foot_secondary", ["left_upper_leg", "left_lower_leg"], STAY, True),
    ("locator_hand_primary", ["right_upper_arm", "right_lower_arm", "right_flower"],
     ((-0.82, 0.12, 0.44), (0.42, 0.48, 0.24)), False),
    ("locator_hand_secondary", ["left_upper_arm", "left_lower_arm", "left_flower"],
     ((0.82, 0.12, 0.44), (-0.42, 0.48, 0.24)), False),
]
VIEWS = {
    "front": ((1.6, 4.4, 1.8), (0, 0.55, 0.9)),
    "behind": ((-2.3, -3.4, 2.8), (0, 0.05, 0.85)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0407_roserade", "ground_idle", model="roserade_male"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
