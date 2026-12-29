"""Primeape uses Close Combat: it stamps in anger, jabs with its left fist, then drives the right through.

    python tools/blender/strike_primeape_closecombat.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.43

# The left jab is the held gathered pose; Primeape shifts its weight forward for the right-hand finisher.
TURNS = {
    "torso": ((12, 0, -22), (-24, 0, 30)),
    "head": ((-6, 0, 18), (16, 0, -20)),
    "hair": ((0, 0, -10), (0, 0, 16)),
    "leg_left": ((8, 0, -6), (-10, 0, 10)),
    "leg_right": ((-6, 0, 4), (8, 0, -8)),
}
# A stamp gathers force; the body drives toward the target with the second punch.
MOVES = {"body": ((0, -0.18, -0.02), (0, 0.24, -0.06))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "knee_left"], STAY, True),
    ("foot_right", ["leg_right", "knee_right"], STAY, True),
    ("hand_left", ["arm_left", "forearm_left"], ((-0.05, 0.58, 0.02), (-0.05, 0.10, 0.02)), False),
    ("hand_right", ["arm_right", "forearm_right"], ((0.05, -0.28, 0.04), (0.05, 0.68, 0.04)), False),
]
VIEWS = {
    "side": ((3.0, 1.1, 1.4), (0, 0.15, 0.75)),
    "behind": ((-1.7, -2.6, 1.9), (0, 0.1, 0.72)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0057_primeape", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
