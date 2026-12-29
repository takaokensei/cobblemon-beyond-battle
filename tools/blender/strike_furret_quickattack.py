"""Furret coils up, folds forward and darts through the Quick Attack impact.

    python tools/blender/strike_furret_quickattack.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.34
# Furret winds its upright torso back, then pitches its long body and head into the dash.
TURNS = {
    "torso": ((24, 0, 0), (-24, 0, 0)),
    "torso2": ((18, 0, 0), (-28, 0, 0)),
    "neck": ((-12, 0, 0), (10, 0, 0)),
    "head": ((-8, 0, 0), (18, 0, 0)),
    "arm_left": ((10, 0, -12), (-18, 0, 16)),
    "arm_right": ((10, 0, 12), (-18, 0, -16)),
    "tail": ((-24, 0, 0), (24, 0, 0)),
    "tail2": ((0, 0, 0), (0, 0, 0)),
    "tail3": ((0, 0, 0), (0, 0, 0)),
    "tail4": ((0, 0, 0), (0, 0, 0)),
}
# Its hips draw back, then travel forward with the head.
MOVES = {}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("locator_foot_primary", ["leg_right"], STAY, True),
    ("locator_foot_secondary", ["leg_left"], STAY, True),
]
VIEWS = {
    "front": ((2.2, 4.2, 1.7), (0, 0.1, 0.8)),
    "behind": ((-2.0, -3.4, 2.4), (0, 0.1, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0162_furret", "ground_idle"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
