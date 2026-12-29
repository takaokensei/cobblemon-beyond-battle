"""Wartortle draws back, fills its cheeks and snaps its head forward to fire Water Gun.

    ~/bpy/bin/python tools/blender/strike_wartortle_watergun.py docs/experiments/strike-wartortle
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.54
# Turn pairs are (gather, hit), in degrees. Wartortle faces +y.
TURNS = {
    "torso": ((6, 0, -12), (-10, 0, 16)),
    "head": ((-10, 0, -8), (21, 0, 8)),
    "arm_left": ((-18, 14, 24), (22, 28, -36)),
    "elbow_left": ((-12, 0, -8), (26, 0, -12)),
    "fingers_left": ((0, 0, 0), (8, 0, -8)),
    "arm_right": ((-18, -14, -24), (22, -28, 36)),
    "elbow_right": ((-12, 0, 8), (26, 0, 12)),
    "fingers_right": ((0, 0, 0), (8, 0, 8)),
    "ear_left": ((-4, 6, -4), (10, -8, 6)),
    "ear_right": ((-4, -6, 4), (10, 8, -6)),
}
# Weight pulls back, then pushes into the shot. The lower mouth mesh opens at release.
MOVES = {
    "body": ((0, -0.20, 0.04), (0, 0.31, 0.05)),
    "mouth_open": ((0, 0, 0), (0, 0, -0.1)),
}
REACHES = [
    ("locator_foot_secondary", ["leg_left", "knee_left", "knee_left2"],
     ((0, 0, 0.12), (0, 0, 0.12)), True),
    ("locator_foot_primary", ["leg_right", "knee_right", "knee_right2"],
     ((0, 0, 0.12), (0, 0, 0.12)), True),
    ("fingers_left", ["arm_left", "elbow_left", "fingers_left"],
     ((0.12, -0.38, 0.32), (0.08, 0.42, 0.16)), False),
    ("fingers_right", ["arm_right", "elbow_right", "fingers_right"],
     ((-0.12, -0.38, 0.32), (-0.08, 0.42, 0.16)), False),
]
VIEWS = {
    "side": ((-3.0, 1.6, 1.45), (0, 0.1, 0.62)),
    "behind": ((-1.9, -3.2, 2.2), (0, 0.08, 0.68)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0008_wartortle", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
