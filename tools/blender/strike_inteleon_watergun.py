"""Inteleon sights down one finger, fires Water Gun, and recoils from the shot.

Run with Blender's Python:
    ~/bpy/bin/python tools/blender/strike_inteleon_watergun.py docs/experiments/strike-inteleon
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.54

# Inteleon coils its long frame behind the shot, then drives its chest through the release.
TURNS = {
    "torso": ((0, 0, -22), (0, 0, 30)),
    "waist": ((0, 0, -8), (0, 0, 11)),
    "chest": ((7, 0, -14), (-12, 0, 24)),
    "neck": ((-5, 0, -6), (8, 0, 12)),
    "head": ((-6, 0, 0), (10, 0, 0)),
    "finger1_right": ((0, 0, 0), (0, 0, 25)),
    "finger1_right2": ((0, 0, 0), (0, 0, 13)),
    "finger2_right": ((0, 0, -4), (0, 0, -17)),
    "finger3_right": ((0, 0, -4), (0, 0, -17)),
    "finger4_right": ((0, 0, -4), (0, 0, -17)),
    "tail": ((0, 0, 0), (0, 0, 0)),
    "tail2": ((0, 0, 0), (0, 0, 0)),
    "tail3": ((0, 0, 0), (0, 0, 0)),
}

MOVES = {
    "body": ((0, -0.34, 0.02), (0, 0.40, 0.02)),
    # Cobblemon brings the closed eye over the open one by one tenth of a model pixel.
    "eye_closed_left": ((0.00625, 0, 0), (0.00625, 0, 0)),
}

STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    # The right index finger lines up with the target; the left hand braces the shot.
    ("hand_right", ["arm_right", "arm_right2"], ((-0.05, 0.18, 0.35), (-0.12, 0.95, 0.2)), False),
    ("hand_left", ["arm_left", "arm_left2"], ((0.35, 0.25, 0.2), (0.45, 0.25, 0.18)), False),
]

VIEWS = {
    "aim": ((3.6, 7.2, 3.1), (0, 0.3, 1.25)),
    "behind_high": ((-4.2, -6.8, 4.8), (0, 0.45, 1.2)),
}


if __name__ == "__main__":
    strike(
        __file__,
        lambda: Pokemon(JAR, "0818_inteleon", "ground_idle"),
        IMPACT,
        TURNS,
        MOVES,
        REACHES,
        views=VIEWS,
        out=(sys.argv[1:] or [None])[0],
    )
