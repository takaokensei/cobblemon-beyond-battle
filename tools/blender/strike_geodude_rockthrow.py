"""Geodude leans back onto one hand and throws with the other.

Run with Blender's Python:
    ~/bpy/bin/python tools/blender/strike_geodude_rockthrow.py docs/experiments/strike-geodude
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.75

# The torso winds back over the left support hand, then the right shoulder drives forward.
TURNS = {
    "torso": ((22, 0, -16), (-8, 0, 20)),
    "head": ((-12, 0, 0), (6, 0, 0)),
    "arm_left": ((15, 0, 12), (8, 0, -8)),
    "arm_right": ((-24, 0, -18), (20, 0, 24)),
    "arm_right2": ((-12, 0, -10), (15, 0, 15)),
    "finger_right_index": ((0, 0, 0), (0, 0, 16)),
    "finger_right_index2": ((0, 0, 0), (0, 0, 10)),
}

MOVES = {"body": ((0, -0.22, 0.08), (0, 0.28, 0.02))}
REACHES = [
    # The left hand braces near the ground while the right hand gathers and throws forward.
    ("hand_left", ["arm_left", "arm_left2"], ((0.0, -0.1, 0.12), (0.0, -0.1, 0.12)), False),
    ("hand_right", ["arm_right", "arm_right2"], ((-0.15, -0.2, 0.15), (-0.2, 0.85, 0.2)), False),
]

VIEWS = {
    "front": ((1.9, 3.8, 1.8), (0, 0.1, 0.55)),
    "behind_high": ((-2.4, -3.8, 2.4), (0, 0.1, 0.55)),
}


if __name__ == "__main__":
    strike(
        __file__,
        lambda: Pokemon(JAR, "0074_geodude", "ground_idle"),
        IMPACT,
        TURNS,
        MOVES,
        REACHES,
        views=VIEWS,
        out=(sys.argv[1:] or [None])[0],
    )
