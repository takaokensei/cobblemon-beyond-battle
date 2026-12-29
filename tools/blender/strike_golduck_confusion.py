"""Golduck touches its forehead, then pushes its other hand toward the target.

    python tools/blender/strike_golduck_confusion.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 2.15
# Golduck draws back to focus, then leans into the push while keeping its bill on target.
TURNS = {
    "torso": ((8, 0, 0), (-5, 0, 0)),
    "chest": ((5, 0, 0), (-3, 0, 0)),
    "neck": ((2, 0, 0), (-1, 0, 0)),
    "head": ((5, 0, 0), (0, 0, 0)),
    "tail": ((0, 0, 12), (0, 0, -8)),
    "tail2": ((0, 0, 10), (0, 0, -6)),
    "tail3": ((0, 0, 8), (0, 0, -4)),
}
# The hips shift back during concentration and follow the palm forward on impact.
MOVES = {"body": ((0, -0.10, 0.04), (0, 0.12, 0.07))}
STAY = ((0, 0, 0), (0, 0, 0))
# The right hand reaches the temple; the left palm pushes forward from the chest.
REACHES = [
    ("locator_foot_primary", ["leg_right", "leg_right2"], STAY, True),
    ("locator_foot_secondary", ["leg_left", "leg_left2"], STAY, True),
    ("locator_hand_primary", ["arm_right", "forearm_right", "hand_right"],
     ((-0.24, 0.20, 0.87), (-0.18, 0.12, 0.72)), False),
    ("locator_hand_secondary", ["arm_left", "forearm_left", "hand_left"],
     ((0, 0, 0), (0.24, 0.82, 0.36)), False),
]
VIEWS = {
    "front": ((1.4, 4.4, 1.7), (0, 0.35, 0.8)),
    "behind": ((-2.2, -3.5, 2.5), (0, 0.0, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0055_golduck", "ground_idle"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
