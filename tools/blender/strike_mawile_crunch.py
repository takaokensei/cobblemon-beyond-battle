"""Mawile turns away as the jaw on its head winds up and snaps over.

    python tools/blender/strike_mawile_crunch.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05
# Mawile twists away while the head jaw folds back, then sweeps across in one sharp bite.
TURNS = {
    "torso": ((0, 0, 34), (0, 0, -22)),
    "head": ((8, 0, 12), (-10, 0, -16)),
    "head_mouth_neck": ((-6, 0, 8), (6, 0, -14)),
    "head_mouth_neck2": ((-7, 0, 8), (8, 0, -14)),
    "head_mouth": ((-8, 0, 10), (8, 0, -18)),
    "head_mouth2": ((5, 0, 0), (-5, 0, -12)),
    "head_mouth3": ((4, 0, 0), (-4, 0, -14)),
    "head_jaw": ((-5, 0, -6), (8, 0, 22)),
    "head_jaw2": ((-3, 0, -6), (6, 0, 16)),
    "head_jaw3": ((-3, 0, -6), (8, 0, 18)),
}
MOVES = {
    "body": ((0, -0.12, 0.02), (0, 0.25, 0.42)),
    "head_mouth": ((0, -0.08, 0.02), (0, 0.20, 0.12)),
}
VIEWS = {
    "side": ((6.2, 4.2, 2.7), (0, 0.0, 0.75)),
    "behind": ((-4.8, -6.0, 3.5), (0, 0.0, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0303_mawile", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
