"""Banette gathers between its hands, then tosses a Shadow Ball.

    python tools/blender/strike_banette_shadowball.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 2.02

# Banette floats. It leans back around its stitched torso, then follows through as
# the hands release; the small head and trailing points lag behind the throw.
TURNS = {
    "body": ((-8, 0, -6), (-12, 0, 6)),
    "torso": ((-16, 0, -15), (32, 0, 20)),
    "chest": ((18, 0, 0), (-32, 0, 0)),
    "head": ((-12, 0, 24), (24, 0, -35)),
    "arm_left": ((0, 55, -24), (0, 70, -30)),
    "arm_left1": ((0, -24, 10), (0, -18, 12)),
    "arm_right": ((0, -55, 24), (0, -70, 30)),
    "arm_right1": ((0, 24, -10), (0, 18, -12)),
    "tail": ((10, 0, 0), (-18, 0, 0)),
    "tail1": ((12, 0, 0), (-22, 0, 0)),
    "tendril2": ((0, 0, -12), (0, 0, 22)),
    "tendril3": ((8, 0, -14), (-12, 0, 22)),
    "tendril4": ((-8, 0, -10), (12, 0, 18)),
    "tendril5": ((10, 0, -12), (-14, 0, 20)),
    "tendril6": ((-8, 0, -8), (12, 0, 16)),
    "tendril7": ((8, 0, -10), (-12, 0, 18)),
    "tendril8": ((-8, 0, -6), (12, 0, 14)),
    "leg_left": ((-10, 0, -8), (12, 0, 10)),
    "leg_right": ((-10, 0, 8), (12, 0, -10)),
}

# The body rocks away from the ball, then drives it forward with the toss.
MOVES = {"body": ((0, -0.20, 0.06), (0, 0.30, 0.04))}

# The named finger tips are the end of each short arm chain. Bring both hands
# inward to frame the growing ball, then push them forward and slightly apart.
REACHES = [
    ("finger_left_front2", ["arm_left", "arm_left1", "arm_left2", "fingers_left", "finger_left_front"],
     ((0.35, 0.55, 0.48), (-0.05, 0.85, 0.45)), False),
    ("finger_right_front2", ["arm_right", "arm_right1", "arm_right2", "fingers_right", "finger_right_front"],
     ((-0.35, 0.55, 0.48), (0.05, 0.85, 0.45)), False),
]

VIEWS = {
    "front": ((0, 4.4, 1.8), (0, 0.1, 0.8)),
    "behind_above": ((-2.5, -3.6, 3.0), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0354_banette", "ground_idle_placeholder"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
