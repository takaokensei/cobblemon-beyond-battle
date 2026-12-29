"""Persian uses Scratch: it stretches low, flicks its tail and swipes once with its right forepaw.

    python tools/blender/strike_persian_scratch.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2
# bone: (turn while it gathers, turn at the hit). x pitches up, y rolls, z yaws to the left. The model faces +y.
# Note: tail points toward -y, so negative x lifts the tail UP above the back.
TURNS = {
    "torso": ((-18, 0, -16), (26, -12, 36)),
    "neck": ((-10, 0, 12), (6, 0, -16)),
    "head": ((26, 0, 8), (-18, 10, -18)),
    "jaw": ((0, 0, 0), (-34, 0, 0)),
    "ear_left": ((-26, 0, 14), (-40, 0, 22)),
    "ear_right": ((-26, 0, -14), (-40, 0, -22)),
    "leg_front_right3": ((-28, 0, 0), (40, -18, 20)),
    "tail1": ((-24, 0, -22), (-16, 0, 18)),
    "tail2": ((-18, 0, -24), (-12, 0, 20)),
    "tail3": ((-12, 0, -20), (-8, 0, 18)),
    "tail4": ((-6, 0, -16), (-4, 0, 14)),
    "tail5": ((6, 0, -12), (4, 0, 10)),
    "tail6": ((10, 0, -8), (8, 0, 8)),
}
# The body stretches low and back in gather, then lunges forward while keeping planted paws grounded.
MOVES = {"body": ((0, -0.26, -0.30), (0, 0.28, 0.04))}
STAY = ((0, 0, 0), (0, 0, 0))
# Back legs and left front leg stay planted; right front paw coils back, then swipes high and wide across.
REACHES = [
    ("leg_back_left3", ["leg_back_left1", "leg_back_left2"], STAY, True),
    ("leg_back_right3", ["leg_back_right1", "leg_back_right2"], STAY, True),
    ("leg_front_left3", ["leg_front_left1", "leg_front_left2"], ((0.0, 0.18, 0.0), (0.0, 0.0, 0.0)), True),
    ("leg_front_right3", ["leg_front_right1", "leg_front_right2"], ((0.26, -0.32, 0.34), (-0.78, 1.02, 0.96)), False),
]
VIEWS = {
    "side": ((4.4, 0.5, 1.6), (0, 0.1, 0.8)),
    "behind": ((-2.3, -3.9, 2.7), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0053_persian", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
