"""Sudowoodo drops its tree-like guard, checks around, then hurls a Rock Throw.

    python tools/blender/strike_sudowoodo_rockthrow.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.75
# It leans away from the trainer's aim while looking aside, then twists its trunk into the throw.
TURNS = {
    "torso": ((12, 0, -24), (-18, 0, 24)),
    "torso2": ((8, 0, -16), (-12, 0, 18)),
    "head": ((-6, 0, 46), (16, 0, -40)),
    "arm_left": ((-8, 0, -18), (10, 0, 20)),
}
# The trunk draws back, then drives the throw forward.
MOVES = {"body": ((0, -0.22, -0.04), (0, 0.32, -0.05))}
STAY = ((0, 0, 0), (0, 0, 0))
# Feet stay planted; the right hand gathers at the side and releases toward the target.
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_right", ["arm_right", "arm_right2"], ((0.2, -0.65, 0.32), (-0.05, 1.3, 0.48)), False),
    ("hand_left", ["arm_left", "arm_left2"], ((0.1, 0.1, 0.05), (-0.1, -0.45, 0.3)), False),
]
VIEWS = {
    "side": ((5.7, 1.5, 2.5), (0, 0.15, 1.0)),
    "behind": ((-2.0, -6.4, 3.3), (0, 0.1, 1.0)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0185_sudowoodo", "ground_idle", "sudowoodo_male"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
