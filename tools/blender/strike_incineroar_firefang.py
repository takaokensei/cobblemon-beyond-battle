"""Incineroar braces, steps forward and snaps its jaws shut with Fire Fang.

    python tools/blender/strike_incineroar_firefang.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05

# Sink and brace the shoulders, then drive the muzzle and both arms into the bite.
TURNS = {
    "waist": ((-8, 0, -8), (-8, 0, 10)),
    "torso2": ((-12, 0, -12), (-16, 0, 18)),
    "chest": ((-8, 0, -10), (-14, 0, 16)),
    "neck": ((-8, 0, -8), (-8, 0, 10)),
    "head": ((-4, 0, 4), (-4, 0, -6)),
    "jaw": ((0, 0, 0), (36, 0, 0)),
    "arm_left1": ((-8, 0, -20), (18, 0, -36)),
    "arm_left2": ((-18, 0, -12), (12, 0, -10)),
    "arm_right1": ((-8, 0, 20), (18, 0, 36)),
    "arm_right2": ((-18, 0, 12), (12, 0, 10)),
    "tail1": ((0, 0, -18), (0, 0, 20)),
    "tail2": ((0, 0, -14), (0, 0, 16)),
    "tail3": ((0, 0, -10), (0, 0, 12)),
}

# Pull the chest back, then drive it forward behind the leading foot.
MOVES = {"body": ((0, -0.18, 0.0), (0, 0.32, 0.02))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left1", ["leg_left1", "leg_left2"], STAY, True),
    ("foot_right1", ["leg_right1", "leg_right2"],
     ((0, 0, 0), (0, 0.28, 0)), True),
]

VIEWS = {
    "side": ((5.5, 2.6, 3.4), (0, 0.1, 1.5)),
    "front": ((0.8, 5.5, 2.4), (0, 0.1, 1.4)),
    "behind_above": ((-4.0, -5.7, 4.0), (0, 0.1, 1.5)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0727_incineroar", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
