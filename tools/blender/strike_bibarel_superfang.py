"""Bibarel gathers its weight, then lunges forward for a heavy Super Fang bite.

    python tools/blender/strike_bibarel_superfang.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05
# Body-led recoil and bite: Bibarel's model has no jaw bone, so the muzzle follows the head.
TURNS = {
    "torso": ((-14, 0, -10), (16, 0, 12)),
    "head": ((20, 0, 0), (-16, 0, 0)),
    "muzzle": ((8, 0, 0), (-10, 0, 0)),
    "tail": ((0, 0, -18), (0, 0, 24)),
    "tail2": ((0, 0, -12), (0, 0, 18)),
    "tail3": ((0, 0, -10), (0, 0, 14)),
}
# Load the hips back and slightly up, then drive the body and muzzle toward the target.
MOVES = {"body": ((0, -0.44, 0.06), (0, 0.48, 0.10))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_front_left"], STAY, True),
    ("foot_right", ["leg_front_right"], STAY, True),
    ("foot_back_left2", ["leg_back_left", "foot_back_left"], STAY, True),
    ("foot_back_right2", ["leg_back_right", "foot_back_right"], STAY, True),
]
VIEWS = {
    "side": ((4.8, 1.2, 2.1), (0, 0.1, 0.75)),
    "behind": ((-2.5, -4.2, 3.0), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0400_bibarel", "ground_idle", model="bibarel_male"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
