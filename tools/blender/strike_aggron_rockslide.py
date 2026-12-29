"""Aggron uses Rock Slide: it raises its chest and both arms, then stamps down with its weight.

    python tools/blender/strike_aggron_rockslide.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05

# Aggron draws a breath with its armor high, then pitches forward and drops its arms on the hit.
TURNS = {
    "torso": ((24, 0, -10), (-28, 0, 16)),
    "torso2": ((18, 0, -8), (-20, 0, 12)),
    "neck": ((-10, 0, 10), (14, 0, -10)),
    "head": ((-10, 0, 10), (16, 0, -12)),
    "jaw": ((0, 0, 0), (18, 0, 0)),
    "tail": ((-42, 0, 12), (-24, 0, -20)),
    "tail2": ((-20, 0, 8), (-12, 0, -14)),
    "tail3": ((-12, 0, 6), (-8, 0, -10)),
    "tail4": ((-6, 0, 4), (-4, 0, -8)),
}
# Its hips settle backward, then surge forward and down as both arms strike the ground.
MOVES = {"body": ((0, -0.20, 0.02), (0, 0.28, -0.08))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_left", ["arm_left", "arm_left2"], ((-0.12, -0.35, 0.42), (-0.10, 0.25, -0.40)), False),
    ("hand_right", ["arm_right", "arm_right2"], ((0.12, -0.35, 0.42), (0.10, 0.25, -0.40)), False),
]
VIEWS = {
    "side": ((7.0, 2.5, 3.5), (0, 0.15, 1.2)),
    "behind": ((-4.2, -6.5, 4.8), (0, 0.1, 1.3)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0306_aggron", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
