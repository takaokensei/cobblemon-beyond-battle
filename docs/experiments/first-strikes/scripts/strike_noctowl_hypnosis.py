"""Noctowl opens its wings and leans forward into Hypnosis with a steady head.

Run with Blender's Python, or inside Blender:
    python tools/blender/strike_noctowl_hypnosis.py [path for review pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 2.15

# Open the wings in a slow fan while the chest moves forward; the neck and head counterbalance the lean.
TURNS = {
    "waist": ((-20, 0, 0), (18, 0, 0)),
    "torso": ((-34, 0, 0), (48, 0, 0)),
    "neck": ((42, 0, 0), (-44, 0, 0)),
    "head": ((12, 0, 0), (-24, 0, 0)),
    "wing_open_left1": ((-12, 26, -32), (-56, 14, -119)),
    "wing_open_right1": ((-12, -26, 32), (-56, -14, 119)),
    "wing_open_left2": ((0, 20, 0), (0, 50, 10)),
    "wing_open_right2": ((0, -20, 0), (0, -50, -10)),
    "wing_open_left3": ((2, 20, -50), (5, 15, -47)),
    "wing_open_right3": ((2, -20, 50), (5, -15, 47)),
    "wing_open_left4": ((0, -15, 0), (0, 49, 0)),
    "wing_open_right4": ((0, 15, 0), (0, -49, 0)),
    "tail": ((0, 0, -8), (0, 0, 8)),
}

MOVES = {
    "body": ((0, -0.3, 0.02), (0, 0.75, 0.16)),
}

STILL = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left"], STILL, True),
    ("foot_right", ["leg_right"], STILL, True),
]

VIEWS = {
    "side": ((3.8, 2.2, 1.8), (0, 0.15, 0.8)),
    "behind": ((-2.2, -3.8, 2.3), (0, 0.1, 0.8)),
    "front": ((0.2, 4.0, 1.9), (0, 0.1, 0.8)),
}


if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0164_noctowl", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
