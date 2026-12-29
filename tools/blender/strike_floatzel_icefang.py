"""Floatzel twists like it is swimming, then snaps into a side bite with Ice Fang.

    python tools/blender/strike_floatzel_icefang.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05
# Floatzel faces +y. Roll the torso and counter-swing its head, floaties and split tail.
TURNS = {
    "body": ((-2, 6, -4), (0, -4, 4)),
    "torso": ((-4, 0, -10), (-6, 0, 10)),
    "torso2": ((-5, 0, -12), (-8, 0, 16)),
    "chest": ((-3, 0, -6), (-6, 0, 10)),
    "neck": ((5, 0, -4), (-10, 0, 12)),
    "head": ((-6, 0, 10), (8, 0, -24)),
    "jaw": ((0, 0, 0), (-30, 0, 0)),
    "arm_left": ((-5, 0, -8), (5, 0, 10)),
    "arm_right": ((5, 0, 8), (-5, 0, -10)),
    "tail": ((5, 0, 12), (-4, 0, -20)),
    "tail_pivot": ((4, 0, 6), (-3, 0, -10)),
    "tail_left": ((0, 0, 9), (0, 0, -12)),
    "tail_right": ((0, 0, -9), (0, 0, 12)),
}
# Shift the weight back into the coil, then through the target.
MOVES = {"body": ((0, -0.08, 0.04), (0, 0.14, 0.02))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left"], STAY, True),
    ("foot_right", ["leg_right"], STAY, True),
]
VIEWS = {
    "side": ((3.8, 1.2, 1.6), (0, 0.15, 0.8)),
    "behind": ((-1.9, -3.1, 2.4), (0, 0.1, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0419_floatzel", "ground_idle", model="floatzel_male"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
