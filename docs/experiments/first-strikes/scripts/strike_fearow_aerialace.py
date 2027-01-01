"""Fearow uses Aerial Ace: it pulls its long neck back, then stabs forward with its beak.

    python tools/blender/strike_fearow_aerialace.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25

# The neck folds back into the body, then straightens into a fast beak-first stab.
TURNS = {
    "torso": ((16, 0, -10), (-35, 0, 18)),
    "chest": ((14, 0, -8), (-30, 0, 14)),
    "neck": ((-18, 0, 0), (27, 0, -8)),
    "neck_2": ((-22, 0, 0), (32, 0, -8)),
    "neck3": ((-26, 0, 0), (37, 0, -8)),
    "head": ((-10, 0, 10), (18, 0, -14)),
    "jaw": ((0, 0, 0), (14, 0, 0)),
    "tail": ((0, 0, 12), (0, 0, -16)),
    "tail2": ((0, 0, 8), (0, 0, -12)),
    "tail3": ((0, 0, 5), (0, 0, -8)),
}
# Fearow loads its weight over planted feet, then darts its body forward with the neck.
MOVES = {"body": ((0, -0.22, 0.04), (0, 0.70, -0.04))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
]
VIEWS = {
    "side": ((7.0, 1.5, 3.0), (0, 0.15, 1.0)),
    "behind": ((-4.8, -7.0, 4.5), (0, 0.1, 1.0)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0022_fearow", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
