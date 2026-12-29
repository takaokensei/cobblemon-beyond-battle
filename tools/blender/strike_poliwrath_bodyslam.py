"""Poliwrath coils its legs, hops forward, and drops belly-first into Body Slam.

    python tools/blender/strike_poliwrath_bodyslam.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2

# It loads its weight over bent knees, then throws its round torso into the hit.
# The arms and feet follow the body so the silhouette stays readable in the air.
TURNS = {
    "waist": ((-10, 0, -8), (14, 0, 8)),
    "torso": ((-24, 0, -10), (40, 0, 12)),
    "head": ((-10, 0, 12), (-26, 0, -16)),
    "arm_left1": ((-8, 0, -24), (20, 0, -38)),
    "arm_left2": ((-16, 0, -20), (22, 0, -28)),
    "hand_left": ((0, 0, -8), (0, 0, -16)),
    "arm_right1": ((-8, 0, 24), (20, 0, 38)),
    "arm_right2": ((-16, 0, 20), (22, 0, 28)),
    "hand_right": ((0, 0, 8), (0, 0, 16)),
    "leg_left": ((34, 0, -8), (-25, 0, -10)),
    "leg_left2": ((-42, 0, 0), (34, 0, 0)),
    "foot_left": ((-10, 0, 0), (10, 0, 0)),
    "leg_right": ((34, 0, 8), (-25, 0, 10)),
    "leg_right2": ((-42, 0, 0), (34, 0, 0)),
    "foot_right": ((-10, 0, 0), (10, 0, 0)),
}

# Lift the body as the knees tuck; at impact it surges toward the target but
# stays slightly above the floor while the belly leads the fall.
MOVES = {"body": ((0, -0.18, 0.34), (0, 0.40, 0.14))}

VIEWS = {
    "side": ((3.4, 2.0, 1.6), (0, 0.1, 0.8)),
    "behind_above": ((-2.7, -3.4, 3.0), (0, 0.1, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0062_poliwrath", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
