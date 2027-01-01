"""Hitmonlee balances on one leg, then drives the other through a wide kick.

    python tools/blender/strike_hitmonlee_closecombat.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.43
# Body (hips), torso (chest), and torso2 (upper torso/neck joint) load back, then drive forward.
TURNS = {
    "torso": ((18, 0, -12), (-28, 0, 20)),
    "torso2": ((12, 0, 8), (-20, 0, -12)),
    "arm_left": ((0, -6, -24), (0, 12, 28)),
    "arm_left2": ((0, 0, -12), (0, 0, 18)),
    "arm_right": ((0, 8, 24), (0, 15, -24)),
    "arm_right2": ((0, 0, 10), (0, 0, -16)),
}
# The hips load behind the planted foot, then pass forward with the kick.
MOVES = {"body": ((0, -0.34, -0.08), (0, 0.42, -0.10))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2", "leg_left3", "leg_left4"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2", "leg_right3", "leg_right4"],
     ((0.08, -0.30, 0.34), (0.12, 1.05, 0.5)), False),
]
VIEWS = {
    "side": ((5.0, 1.65, 1.75), (0, 0.15, 0.8)),
    "behind": ((-2.55, -4.15, 3.1), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0106_hitmonlee", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
