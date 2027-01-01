"""Machoke grabs with both arms, lifts over its head, and hurls down with Seismic Toss.

    python tools/blender/strike_machoke_seismictoss.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 0.78
# x pitches up, y rolls, z yaws left. Machoke faces +y.
TURNS = {
    "torso": ((-10, 0, -14), (20, 0, 18)),
    "chest": ((-8, 0, -8), (16, 0, 12)),
    "head": ((8, 0, -12), (-14, 0, 16)),
    "jaw": ((0, 0, 0), (-10, 0, 0)),
}
# Sink back to load its legs, then drive its weight forward into the throw.
MOVES = {"body": ((0, -0.12, 0.02), (0, 0.18, -0.03))}
STAY = ((0, 0, 0), (0, 0, 0))
# Feet stay planted. Both hands clasp overhead during the lift, then come down together in front.
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_left", ["arm_left", "arm_left2"], ((0.10, 0.25, 0.95), (0.19, 0.57, -0.20)), False),
    ("hand_right", ["arm_right", "arm_right2"], ((-0.10, 0.25, 0.95), (-0.19, 0.57, -0.20)), False),
]
VIEWS = {
    "side": ((4.0, 1.3, 1.5), (0, 0.15, 0.82)),
    "behind": ((-2.6, -3.8, 2.7), (0, 0.1, 0.78)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0067_machoke", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
