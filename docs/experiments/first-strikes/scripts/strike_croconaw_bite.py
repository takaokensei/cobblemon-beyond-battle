"""Croconaw draws its head back and snaps its jaw forward for Bite.

    python tools/blender/strike_croconaw_bite.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05
# Bone turns in model space: x pitches up, y rolls, z yaws left. Croconaw faces +y.
TURNS = {
    "torso": ((10, 0, -10), (-14, 0, 12)),
    "chest": ((-6, 0, 0), (10, 0, 0)),
    "head": ((10, 0, -12), (-22, 0, 14)),
    "jaw": ((0, 0, 0), (60, 0, 0)),
    "tail": ((0, 0, 12), (0, 0, -16)),
    "tail2": ((0, 0, 10), (0, 0, -12)),
    "tail3": ((0, 0, 8), (0, 0, -10)),
}
# Croconaw coils back, then drives its chest and jaws toward the target.
MOVES = {"body": ((0, -0.18, 0.04), (0, 0.34, 0.08))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left2", ["leg_left", "foot_left"], STAY, True),
    ("foot_right2", ["leg_right", "foot_right"], STAY, True),
]
VIEWS = {
    "side": ((4.0, 1.5, 1.8), (0, 0.05, 0.7)),
    "behind": ((-3.0, -4.0, 2.5), (0, 0.0, 0.7)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0159_croconaw", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
