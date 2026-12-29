"""Galvantula lifts its back, plants its front legs and fires String Shot.

    ~/bpy/bin/python tools/blender/strike_galvantula_stringshot.py docs/experiments/strike-galvantula
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25
# Galvantula draws its abdomen back, then snaps the torso and forearms toward the target.
TURNS = {
    "torso": ((46, 0, -25), (8, 0, 20)),
    "abdomen": ((-48, 0, 16), (-8, 0, -16)),
    "front_arms": ((-8, 0, -4), (14, 0, 7)),
    "front_arm_right": ((-18, -8, 12), (24, 10, -18)),
    "front_arm_right2": ((-12, -4, 8), (18, 5, -12)),
    "front_arm_left": ((-12, 5, -8), (18, -6, 12)),
    "front_arm_left2": ((-8, 4, -6), (14, -5, 9)),
    "abdomen_fluff_back": ((10, 0, 0), (-14, 0, 0)),
    "front_leghair_left2": ((-20, 0, 0), (24, 0, 0)),
    "front_leghair_right2": ((-20, 0, 0), (24, 0, 0)),
}
# Pull the body back, then drive it forward through the silk release.
MOVES = {"body": ((0, -0.16, 0.12), (0, 0.52, 0.10))}
STAY = ((0, 0, 0.08), (0, 0, 0.08))
REACHES = [
    ("front_toe_left", ["front_leg_left", "front_leg_left2", "front_leg_left3"], STAY, True),
    ("front_toe_right", ["front_leg_right", "front_leg_right2", "front_leg_right3"], STAY, True),
    ("front_forearm_right", ["front_arm_right", "front_arm_right2"],
     ((-0.12, -0.30, 0.28), (0.08, 0.65, 0.35)), False),
]
VIEWS = {
    "side": ((5.6, 1.0, 2.7), (0, 0.3, 1.25)),
    "behind": ((-3.2, -5.8, 4.3), (0, 0.3, 1.35)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0596_galvantula", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
