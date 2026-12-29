"""Electivire winds its whole back into a huge right Thunder Punch.

    python tools/blender/strike_electivire_thunderpunch.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.17
# Body and torso load the windup through Electivire's hips and chest. Its head
# counters the turn so it keeps sight of the target while the right fist draws back.
TURNS = {
    "body": ((8, 0, -10), (-10, 0, 16)),
    "torso": ((10, 0, -22), (-18, 0, 22)),
    "head": ((-4, 0, 20), (12, 0, -18)),
    "tail_left": ((0, 0, -12), (0, 0, 20)),
    "tail_right": ((0, 0, 12), (0, 0, -20)),
}
MOVES = {"body": ((0, -0.16, 0), (0, 0.22, 0.06))}
STAY = ((0, 0, 0), (0, 0, 0))
# Feet stay planted. The right fist winds behind Electivire, then crosses forward;
# its left fist stays in front of the chest as a guard.
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("arm_right2", ["arm_right", "arm_right2"], ((0.4, -0.4, 0.4), (0.55, 1.25, 0.65)), False),
    ("arm_left2", ["arm_left", "arm_left2"], ((-0.1, 0.25, 0.3), (-0.15, 0.45, 0.25)), False),
]
VIEWS = {
    "side": ((4.6, 1.9, 2.0), (0, 0.1, 0.9)),
    "behind": ((-2.8, -4.7, 2.9), (0, 0.1, 0.9)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0466_electivire", "ground_idle"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
