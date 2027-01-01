"""Ludicolo steps twice, raises its hands, and blows Bubble Beam on the beat.

Run with Blender's Python:
    ~/bpy/bin/python tools/blender/strike_ludicolo_bubblebeam.py docs/experiments/strike-ludicolo
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.82

# The first step rocks left, then the right step and torso drive the breath forward.
TURNS = {
    "torso": ((8, 0, -12), (-12, 0, 16)),
    "leg_left": ((0, 0, -12), (0, 0, 14)),
    "leg_right": ((0, 0, 12), (0, 0, -14)),
    "arm_left": ((24, 0, -8), (16, 0, 12)),
    "arm_right": ((24, 0, 8), (16, 0, -12)),
    "jaw": ((0, 0, 0), (-28, 0, 0)),
}

MOVES = {"body": ((0, -0.18, 0.10), (0, 0.24, 0.02))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("leg_left", [], STAY, True),
    ("leg_right", [], STAY, True),
    # Bring both hands up beside the mouth, then push them forward with the breath.
    ("hand_left", ["arm_left", "arm_left2"], ((-0.9, 0.3, 0.75), (-0.8, 0.9, 0.6)), False),
    ("hand_right", ["arm_right", "arm_right2"], ((0.9, 0.3, 0.75), (0.8, 0.9, 0.6)), False),
]

VIEWS = {
    "front": ((0.8, 7.0, 3.2), (0, 0.3, 1.1)),
    "behind_high": ((-0.8, -6.5, 4.5), (0, 0.3, 1.1)),
}


if __name__ == "__main__":
    strike(
        __file__,
        lambda: Pokemon(JAR, "0272_ludicolo", "ground_idle", model="ludicolo_male"),
        IMPACT,
        TURNS,
        MOVES,
        REACHES,
        views=VIEWS,
        out=(sys.argv[1:] or [None])[0],
    )
