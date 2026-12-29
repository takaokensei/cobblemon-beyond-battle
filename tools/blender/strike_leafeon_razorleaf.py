"""Leafeon pivots on its front paws and flicks its tail leaf to send Razor Leaf forward.

    python tools/blender/strike_leafeon_razorleaf.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.5
# x pitches up, y rolls, z yaws left. Leafeon faces +y.
TURNS = {
    "waist": ((0, 0, -14), (0, 0, 18)),
    "torso": ((0, 0, -22), (0, 0, 30)),
    "torso2": ((0, 0, -10), (0, 0, 16)),
    "torso3": ((0, 0, -6), (0, 0, 10)),
    "head": ((0, 0, 12), (0, 0, -18)),
    "tail": ((0, 0, 10), (0, 0, -12)),
    "tail2": ((0, 0, 8), (0, 0, -10)),
    "tail3": ((0, 0, 6), (0, 0, -8)),
}
# Gather over the planted forepaws, then twist the hips through the snap.
MOVES = {"body": ((0, -0.08, 0.02), (0, 0.14, 0.01))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("frontpaw_left", ["front_leg_left", "elbow_left"], STAY, True),
    ("frontpaw_right", ["front_leg_right", "elbow_right"], STAY, True),
]
VIEWS = {
    "side": ((4.2, 1.2, 1.6), (0, -0.1, 0.62)),
    "behind": ((-3.6, -4.2, 2.6), (0, -0.1, 0.62)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0470_leafeon", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
