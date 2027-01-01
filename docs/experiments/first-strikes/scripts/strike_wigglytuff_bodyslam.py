"""Wigglytuff puffs up, bounces, and drops its full weight into Body Slam.

    python tools/blender/strike_wigglytuff_bodyslam.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2
# Model space: x pitches up, y rolls, z yaws left. Wigglytuff faces +y.
TURNS = {
    "body": ((0, 0, -12), (8, 0, 10)),
    "torso": ((0, 0, -18), (14, 0, 16)),
    "torso2": ((8, 0, 4), (-8, 0, -4)),
    "neck": ((0, 0, 0), (12, 0, 0)),
    "puff": ((-6, 0, -4), (8, 0, 4)),
    "puff2": ((-4, 0, -3), (6, 0, 3)),
    "arm_left": ((-12, 0, 24), (18, 0, -18)),
    "arm_left2": ((-8, 0, 12), (12, 0, -10)),
    "arm_right1": ((-12, 0, -24), (18, 0, 18)),
    "arm_right2": ((-8, 0, -12), (12, 0, 10)),
    "ear_left": ((-8, 0, -16), (12, 0, 8)),
    "ear_left2": ((-6, 0, -12), (10, 0, 6)),
    "ear_left3": ((-4, 0, -8), (8, 0, 4)),
    "ear_right": ((-8, 0, 16), (12, 0, -8)),
    "ear_right2": ((-6, 0, 12), (10, 0, -6)),
    "ear_right3": ((-4, 0, 8), (8, 0, -4)),
}
# The inhale rocks back; the bounce drives down through the hit.
MOVES = {"body": ((0, -0.08, -0.04), (0, -0.14, 0.02))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left2", ["feet", "foot_left"], STAY, True),
    ("foot_right2", ["feet", "foot_right"], STAY, True),
    ("arm_left2", ["arm_left", "arm_left2"], ((0.1, 0.0, 0.0), (0.0, -0.15, 0.05)), False),
    ("arm_right2", ["arm_right1", "arm_right2"], ((-0.1, 0.0, 0.0), (0.0, -0.15, 0.05)), False),
]
VIEWS = {
    "side": ((3.8, 1.2, 1.7), (0, 0.1, 0.75)),
    "behind": ((-1.9, -3.1, 2.4), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0040_wigglytuff", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
