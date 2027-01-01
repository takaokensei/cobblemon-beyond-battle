"""Venomoth lifts its wings, drives one broad beat through Psybeam, and settles.

Run with Blender's Python:
    ~/bpy/bin/python tools/blender/strike_venomoth_psybeam.py docs/experiments/strike-venomoth
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.43

# The wings gather upward, then sweep down as the chest and head push into the beam.
TURNS = {
    "torso": ((8, 0, -8), (-16, 0, 14)),
    "abdomen": ((-5, 0, -8), (10, 0, 16)),
    "head": ((-5, 0, 0), (10, 0, 0)),
    "left_wings": ((0, -18, 0), (0, 30, 0)),
    "right_wings": ((0, 18, 0), (0, -30, 0)),
    "left_top_wing": ((-8, 0, -3), (8, 0, 5)),
    "right_top_wing": ((-8, 0, 3), (8, 0, -5)),
    "left_bottom_wing": ((-5, 0, 3), (6, 0, -5)),
    "right_bottom_wing": ((-5, 0, -3), (6, 0, 5)),
    "left_pincer": ((0, 0, -8), (0, 0, 14)),
    "right_pincer": ((0, 0, 8), (0, 0, -14)),
}

# The light body draws back, then leans into the release.
MOVES = {"body": ((0, -0.22, -0.02), (0, 0.28, 0.02))}

VIEWS = {
    "front_high": ((2.4, 5.2, 2.9), (0, 0.1, 0.7)),
    "behind_high": ((-2.5, -5.0, 3.0), (0, 0.1, 0.7)),
}


if __name__ == "__main__":
    strike(
        __file__,
        lambda: Pokemon(JAR, "0049_venomoth", "air_fly"),
        IMPACT,
        TURNS,
        MOVES,
        views=VIEWS,
        out=(sys.argv[1:] or [None])[0],
    )
