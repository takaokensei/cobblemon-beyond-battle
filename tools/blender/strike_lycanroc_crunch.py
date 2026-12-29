"""Lycanroc lowers its chest, pulls its head back, then lunges into a heavy bite.

    python tools/blender/strike_lycanroc_crunch.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05
# The head winds up high and snaps down into the bite; the chest compresses before driving forward.
TURNS = {
    "hips": ((-4, 0, 0), (8, 0, 0)),
    "torso": ((-8, 0, 0), (20, 0, 0)),
    "torso2": ((-6, 0, 0), (18, 0, 0)),
    "neck": ((0, 0, 0), (20, 0, 0)),
    "head": ((0, 0, 0), (34, 0, 0)),
    "head_angle": ((0, 0, 0), (10, 0, 0)),
    "jaw_open": ((0, 0, 0), (45, 0, 0)),
    "tail": ((0, 0, -18), (0, 0, 16)),
    "tail2": ((0, 0, -12), (0, 0, 10)),
}
# Compress back, then put the whole body behind the bite.
MOVES = {"body": ((0, -0.48, -0.03), (0, 0.38, 0.08))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_front_left", ["leg_front_left", "leg_front_left2"], STAY, True),
    ("foot_front_right", ["leg_front_right", "leg_front_right2"], STAY, True),
    ("foot_back_left", ["leg_back_left", "leg_back_left2"], STAY, True),
    ("foot_back_right", ["leg_back_right", "leg_back_right2"], STAY, True),
]
VIEWS = {
    "side": ((5.8, 2.3, 2.2), (0, -0.1, 0.55)),
    "behind": ((-3.2, -5.2, 3.1), (0, -0.1, 0.55)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0745_lycanroc", "ground_idle", model="lycanroc_midday"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
