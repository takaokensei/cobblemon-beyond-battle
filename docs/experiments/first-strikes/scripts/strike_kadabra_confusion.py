"""Kadabra steadies its spoon, focuses, and points Confusion at the target.

    python tools/blender/strike_kadabra_confusion.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 2.15
# A slow, deliberate gather folds the body and lifts the spoon; the hit extends the arm and neck to aim.
TURNS = {
    "torso": ((-10, 0, -12), (14, 0, 15)),
    "chest": ((-12, 0, -5), (18, 0, 8)),
    "head": ((-8, 0, 10), (12, 0, -8)),
    "arm_right": ((-18, 0, -18), (28, 0, 24)),
    "arm_right2": ((-26, 0, 0), (34, 0, 0)),
    "hand_right": ((0, 0, -8), (0, 0, 10)),
    "spoon": ((0, 0, -10), (0, 0, 16)),
    "spoon2": ((0, 0, -8), (0, 0, 12)),
    "arm_left": ((-10, 0, 8), (14, 0, -10)),
    "arm_left2": ((-12, 0, 0), (16, 0, 0)),
    "tail": ((-4, 0, -10), (-10, 0, 12)),
    "tail2": ((-2, 0, 6), (-8, 0, -8)),
    "tail3": ((0, 0, -5), (-6, 0, 6)),
    "tail4": ((0, 0, 4), (-4, 0, -5)),
}
# Hips draw back then carry the focused point forward.
MOVES = {"body": ((0, -0.12, 0.02), (0, 0.20, 0.02))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
]
VIEWS = {
    "side": ((4.0, 1.0, 1.7), (0, 0.1, 0.65)),
    "behind": ((-2.2, -3.6, 2.5), (0, 0.1, 0.65)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0064_kadabra", "ground_idle", model="kadabra_male"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
