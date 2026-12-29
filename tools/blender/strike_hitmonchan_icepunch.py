"""Hitmonchan measures with its lead jab, retracts to guard and drives a straight Ice Punch.

    python tools/blender/strike_hitmonchan_icepunch.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.17
# The torso winds behind the guard, then follows the straight right punch.
TURNS = {
    "torso": ((20, 0, -27), (-22, 0, 30)),
    "torso2": ((15, 0, -16), (-16, 0, 18)),
    "head": ((4, 0, -9), (8, 0, 14)),
    "skirt_right": ((0, 0, -8), (0, 0, 10)),
    "skirt_left": ((0, 0, 8), (0, 0, -10)),
}
# Hips settle back, then turn through the punch.
MOVES = {}
STAY = ((0, 0, 0), (0, 0, 0))
# The lead left glove makes the measuring jab as the right fist stays in guard and then punches.
REACHES = [
    ("locator_foot_primary", ["leg_right", "leg_right2", "foot_right"], STAY, True),
    ("locator_foot_secondary", ["leg_left", "leg_left2", "foot_left"], STAY, True),
    ("locator_hand_secondary", ["arm_left", "arm_left2", "hand_left"],
     ((0.0, 0.58, 0.28), (-0.05, 0.20, 0.34)), False),
    ("locator_hand_primary", ["arm_right", "arm_right2", "hand_right"],
     ((0.05, 0.14, 0.48), (0.10, 0.92, 0.42)), False),
]
VIEWS = {
    "front": ((2.8, 4.2, 1.8), (0, 0.2, 0.85)),
    "behind": ((-2.2, -3.5, 2.5), (0, 0.0, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0107_hitmonchan", "ground_idle"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
