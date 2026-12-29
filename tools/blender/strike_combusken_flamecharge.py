"""Combusken uses Flame Charge: it crouches and scrapes the ground, then drives a blazing forward kick.

    python tools/blender/strike_combusken_flamecharge.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25
# bone: (turn while it gathers, turn at the hit). x pitches up, y rolls, z yaws to the left. The model faces +y.
TURNS = {
    "waist": ((-24, 0, -24), (24, -12, 34)),
    "torso": ((-14, 0, -18), (8, -6, 16)),
    "head": ((26, 0, 38), (-20, 12, -44)),
    "jaw": ((0, 0, 0), (-34, 0, 0)),
    "feathers": ((-18, 0, 0), (-28, 0, 0)),
    "comb_middle1": ((-12, 0, 0), (-22, 0, 0)),
    "comb_left1": ((-10, 10, 0), (-18, 16, 0)),
    "comb_right1": ((-10, -10, 0), (-18, -16, 0)),
    "tail1": ((34, 0, 18), (-20, 0, -22)),
    "tail2": ((22, 0, 12), (-14, 0, -16)),
    "arm_right": ((14, -44, -52), (16, -50, -68)),
    "forearm_right": ((24, -18, 42), (18, 0, 30)),
    "arm_left": ((12, 42, 46), (-8, 40, 44)),
    "forearm_left": ((24, 18, -42), (24, 0, -36)),
    "foot_right": ((72, 0, 0), (58, 0, 0)),
}
# The body drops and pulls back while scraping, then surges forward on the planted left foot.
MOVES = {"body": ((0.0, -0.20, -0.14), (-0.06, 0.16, -0.05))}
STAY = ((0, 0, 0), (0, 0, 0))
# Left foot stays planted; right foot scrapes back along the ground, then drives forward and high.
REACHES = [
    ("foot_left", ["leg_left", "leg_left_mid"], STAY, True),
    ("foot_right", ["leg_right", "leg_right_mid"], ((0.06, -0.44, 0.28), (0.02, 1.04, 0.80)), False),
]
VIEWS = {
    "side": ((3.9, 1.0, 1.4), (0, 0.15, 0.85)),
    "behind": ((-2.1, -3.4, 2.5), (0, 0.1, 0.85)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0256_combusken", "ground_idle", model="combusken_male"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
