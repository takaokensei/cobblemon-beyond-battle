"""Graveler winds both arms overhead, then throws forward for Rock Throw.

    ~/bpy/bin/python tools/blender/strike_graveler_rockthrow.py docs/experiments/strike-graveler
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.75
# Graveler rocks its torso back to load both hands, then drives its weight forward.
TURNS = {
    "body_roll": ((0, 0, -12), (0, 0, 12)),
    "torso": ((0, 0, -14), (0, 0, 14)),
    "arm_right": ((24, -8, -12), (-18, 6, 12)),
    "arm_right2": ((18, -5, -8), (-22, 4, 8)),
    "arm_left": ((24, 8, 12), (-18, -6, -12)),
    "arm_left2": ((18, 5, 8), (-22, -4, -8)),
    "thumb_right": ((0, 0, -20), (0, 0, 12)),
    "thumb_left": ((0, 0, 20), (0, 0, -12)),
}
MOVES = {}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left2", ["leg_left", "foot_left1"], STAY, True),
    ("foot_right2", ["leg_right", "foot_right1"], STAY, True),
    ("hand_right", ["arm_right", "arm_right2"],
     ((-0.35, -0.30, 1.00), (-1.30, 0.50, 1.25)), False),
    ("hand_left", ["arm_left", "arm_left2"],
     ((0.35, -0.30, 1.00), (1.30, 0.50, 1.25)), False),
]
VIEWS = {
    "side": ((1.5, 5.0, 2.5), (0, 0.3, 1.2)),
    "behind": ((-3.0, -5.6, 4.0), (0, 0.2, 1.2)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0075_graveler", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
