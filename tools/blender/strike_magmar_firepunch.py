"""Magmar breathes in, twists its hips and drives a fist upward with Fire Punch.

    ~/bpy/bin/python tools/blender/strike_magmar_firepunch.py docs/experiments/strike-magmar
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.17
# Twist the hips and chest back on the inhale, then unwind into the rising punch.
TURNS = {
    "body": ((8, 0, -12), (-10, 0, 16)),
    "torso": ((12, 0, -28), (-20, 0, 32)),
    "neck": ((-8, 0, 12), (14, 0, -12)),
    "head": ((-10, 0, 16), (18, 0, -16)),
    "jaw": ((0, 0, 0), (-14, 0, 0)),
    "arm_right": ((30, -8, -12), (-32, 8, 16)),
    "arm_right2": ((26, -6, -8), (-42, 4, 10)),
    "arm_right3": ((12, -4, -6), (-20, 4, 8)),
    "arm_left": ((-8, 5, 8), (12, -5, -10)),
    "arm_left2": ((-10, 4, 6), (14, -4, -8)),
    "tail": ((-18, 0, -10), (-10, 0, 14)),
    "tail2": ((-14, 0, -8), (-8, 0, 11)),
    "tail3": ((-10, 0, -6), (-6, 0, 8)),
    "tail4": ((-8, 0, -4), (-4, 0, 6)),
}
# Hips settle back, then move forward and up into the strike.
MOVES = {"body": ((0, -0.18, 0.04), (0, 0.22, 0.08))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left2", ["leg_left", "leg_left2", "foot_left"], STAY, True),
    ("foot_right2", ["leg_right", "leg_right2", "foot_right"], STAY, True),
    ("hand_right", ["arm_right", "arm_right2", "arm_right3"],
     ((-0.10, -0.32, 0.18), (-0.12, 0.22, 0.92)), False),
]
VIEWS = {
    "side": ((5.2, 1.0, 2.2), (0, 0.2, 1.0)),
    "behind": ((-2.8, -5.2, 3.5), (0, 0.2, 1.0)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0126_magmar", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
