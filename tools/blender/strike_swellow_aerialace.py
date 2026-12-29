"""Swellow folds its wings, tips forward, and cuts through with Aerial Ace.

    ~/bpy/bin/python tools/blender/strike_swellow_aerialace.py docs/experiments/strike-swellow
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25
TURNS = {
    "torso": ((22, 0, -5), (-22, 0, 8)),
    "chest": ((5, 0, 0), (-8, 0, 0)),
    "neck": ((-8, 0, 0), (18, 0, 0)),
    "neck2": ((-4, 0, 0), (8, 0, 0)),
    "head": ((-5, 0, 0), (10, 0, 0)),
    "wing_closed_left": ((-12, 0, -24), (-3, 0, 28)),
    "wing_closed_left2": ((-10, 0, -18), (-3, 0, 22)),
    "wing_closed_right": ((-12, 0, 24), (-3, 0, -28)),
    "wing_closed_right2": ((-10, 0, 18), (-3, 0, -22)),
    "tail": ((0, 0, 8), (0, 0, -10)),
    "tail2": ((0, 0, 5), (0, 0, -8)),
}
MOVES = {"body": ((0, -0.22, 0.04), (0, 0.38, -0.04))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2", "foot_left"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2", "foot_right"], STAY, True),
]
VIEWS = {
    "side": ((4.4, 1.4, 1.6), (0.0, 0.1, 0.7)),
    "behind": ((-2.3, -3.8, 2.6), (0.0, 0.1, 0.7)),
}


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    strike(__file__, lambda: Pokemon(JAR, "0277_swellow", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(args or [None])[0])
