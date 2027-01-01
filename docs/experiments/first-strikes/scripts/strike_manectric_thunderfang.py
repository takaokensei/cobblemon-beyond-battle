"""Manectric crouches, springs forward and bites with Thunder Fang.

Run with Blender's Python:
    ~/bpy/bin/python tools/blender/strike_manectric_thunderfang.py docs/experiments/strike-manectric
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05

# Wind the shoulders and hips back, then pitch the head and chest into the bite.
TURNS = {
    "hips": ((8, 0, 0), (-8, 0, 0)),
    "torso": ((12, 0, -8), (-10, 0, 12)),
    "torso2": ((6, 0, -4), (-7, 0, 8)),
    "neck": ((-5, 0, 0), (-5, 0, 0)),
    "head_angle": ((-4, 0, 0), (-12, 0, 0)),
    "jaw": ((0, 0, 0), (-46, 0, 0)),
    "tail": ((0, 0, -18), (0, 0, 24)),
    "tail2": ((0, 0, -12), (0, 0, 18)),
    "tail3": ((0, 0, -8), (0, 0, 12)),
}

# Recoil back, then drive the body forward through the bite.
MOVES = {"body": ((0, -0.24, 0.05), (0, 0.34, 0.08))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_front_left", ["leg_front_left", "leg_front_left2"], (STAY[0], (-0.12, 0.16, 0)), True),
    ("foot_front_right", ["leg_front_right", "leg_front_right2"], (STAY[0], (0.12, 0.16, 0)), True),
    ("foot_back_left", ["leg_back_left", "leg_back_left2", "leg_back_left3", "ankle_back_left"],
     (STAY[0], (0.12, -0.12, 0)), True),
    ("foot_back_right", ["leg_back_right", "leg_back_right2", "leg_back_right3", "ankle_back_right"],
     (STAY[0], (-0.12, -0.12, 0)), True),
]

VIEWS = {
    "side": ((7.2, 2.4, 3.0), (0, 0.15, 0.8)),
    "behind_high": ((-3.8, -6.2, 4.8), (0, 0.1, 0.75)),
}


if __name__ == "__main__":
    strike(
        __file__,
        lambda: Pokemon(JAR, "0310_manectric", "ground_idle"),
        IMPACT,
        TURNS,
        MOVES,
        REACHES,
        views=VIEWS,
        out=(sys.argv[1:] or [None])[0],
    )
