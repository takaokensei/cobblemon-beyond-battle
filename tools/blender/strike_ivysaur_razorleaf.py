"""Ivysaur crouches on its planted front feet, then thrusts and shakes its bud for Razor Leaf.

    python tools/blender/strike_ivysaur_razorleaf.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.5
# The body loads backward and the bud leads the forward snap. x pitches up, z yaws left.
TURNS = {
    "torso": ((8, 0, -4), (-10, 0, 10)),
    "head": ((4, 0, -3), (-6, 0, 6)),
    "bulb_master": ((8, 0, -5), (-18, 0, 12)),
    "bulb": ((5, 0, -3), (-10, 0, 5)),
    "leaf_front": ((-5, 0, 0), (12, 0, 0)),
    "leaf_front2": ((-8, 0, 0), (20, 0, 0)),
    "leaf_front3": ((-10, 0, 0), (24, 0, 0)),
    "leaf_left": ((-4, 0, -3), (13, 0, 8)),
    "leaf_left2": ((-6, 0, -5), (16, 0, 12)),
    "leaf_right": ((-4, 0, 3), (13, 0, -8)),
    "leaf_right2": ((-6, 0, 5), (16, 0, -12)),
    "vines": ((-3, 0, 0), (8, 0, 0)),
    "leg_front_left": ((6, 0, 0), (-2, 0, 0)),
    "knee_front_left": ((-10, 0, 0), (4, 0, 0)),
    "leg_front_right": ((6, 0, 0), (-2, 0, 0)),
    "knee_front_right": ((-10, 0, 0), (4, 0, 0)),
}
# Dip the front half, then drive it forward. The planted feet bend with the crouch and extend on release.
MOVES = {
    "body": ((0, -0.30, 0), (0, 0.42, 0)),
    "torso": ((0, -0.05, 0), (0, 0.08, 0)),
    "bulb_master": ((0, -0.02, 0), (0, 0.12, 0)),
}
REACHES = [
    ("locator_foot_primary", ["leg_front_right", "knee_front_right"], ((0, -0.30, 0), (0, 0.42, 0)), True),
    ("locator_foot_secondary1", ["leg_front_left", "knee_front_left"], ((0, -0.30, 0), (0, 0.42, 0)), True),
    ("locator_foot_secondary2", ["leg_back_right", "knee_back_right"], ((0, -0.30, 0), (0, 0.42, 0)), True),
    ("locator_foot_secondary3", ["leg_back_left", "knee_back_left"], ((0, -0.30, 0), (0, 0.42, 0)), True),
]
VIEWS = {
    "side": ((3.5, 1.8, 1.35), (0, 0.15, 0.65)),
    "behind": ((-2.1, -3.0, 2.5), (0, 0.1, 0.65)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0002_ivysaur", "ground_idle", model="ivysaur_male"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
