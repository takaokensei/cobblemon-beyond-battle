"""Grovyle uses Absorb: it draws its arm leaves across its chest, then opens them toward the target.

    python tools/blender/strike_grovyle_absorb.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2
# The body coils around the gathered leaves, then turns and pitches into the opening gesture.
TURNS = {
    "torso": ((8, 0, -24), (-18, 0, 34)),
    "torso2": ((6, 0, -12), (-14, 0, 20)),
    "head": ((-4, 0, 20), (16, 0, -24)),
    "tail_left": ((0, 0, 14), (0, 0, -18)),
    "tail_right": ((0, 0, 14), (0, 0, -18)),
    "arm_leaves_left": ((0, 0, 48), (0, 0, -58)),
    "arm_leaves_right": ((0, 0, -48), (0, 0, 58)),
}
# Grovyle braces low, then drives its shoulders and chest toward the target.
MOVES = {"body": ((0, -0.12, -0.04), (0, 0.20, -0.02))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_left", ["arm_left", "arm_left2"], ((0.28, -0.22, 0.12), (-0.30, 0.70, 0.18)), False),
    ("hand_right", ["arm_right", "arm_right2"], ((-0.28, -0.22, 0.12), (0.30, 0.70, 0.18)), False),
]
VIEWS = {
    "side": ((3.6, 1.2, 1.5), (0, 0.15, 0.8)),
    "behind": ((-1.9, -3.1, 2.4), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0253_grovyle", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
