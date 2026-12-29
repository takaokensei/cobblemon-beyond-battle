"""Togekiss lifts both wings, then sweeps them down in a broad Fairy Wind beat.

    python tools/blender/strike_togekiss_fairywind.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.65
# bone: (turn while it gathers, turn at the hit). x pitches, y rolls, z yaws.
TURNS = {
    "body2": ((0, 0, -10), (0, 0, 16)),
    "body": ((0, 0, -8), (0, 0, 12)),
    "torso": ((0, 0, -8), (0, 0, 14)),
    "neck": ((-8, 0, 0), (10, 0, 0)),
    "head": ((0, 0, -8), (0, 0, 8)),
    "wings": ((0, 0, -4), (0, 0, 8)),
    "wing_left": ((0, 50, 0), (0, -55, 0)),
    "wing_left2": ((0, 24, 0), (0, -38, 0)),
    "wing_left3": ((0, 14, 0), (0, -26, 0)),
    "wing_right": ((0, -50, 0), (0, 55, 0)),
    "wing_right2": ((0, -24, 0), (0, 38, 0)),
    "wing_right3": ((0, -14, 0), (0, 26, 0)),
    "tail": ((0, 0, -8), (0, 0, 12)),
    "tail2": ((0, 0, -12), (0, 0, 18)),
}
MOVES = {
    "body2": ((0, -0.20, 0.0), (0, 0.30, 0.0)),
    "body": ((0, -0.12, 0.0), (0, 0.16, 0.0)),
}
VIEWS = {
    "side": ((4.2, 3.2, 2.4), (0, 0, 0.8)),
    "behind": ((-3.5, -5.2, 3.0), (0, 0, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0468_togekiss", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
