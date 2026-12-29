"""Wooloo rolls onto its side, curls its legs, then rocks upright again.

Run with the Blender Python used by the companion animation tools:
    python tools/blender/habit_wooloo.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# A short, relaxed roll with a small tuck. The wool and braids follow their parent,
# while the head keeps just enough lift to read as Wooloo through the whole turn.
TURNS = {
    "body": ((0, 54, 0), 0.02, (0, 5, 0)),
    "torso": ((-5, -4, 0), 0.06, (1.2, 1.0, 0)),
    "neck": ((-8, 0, 0), 0.10, (1.5, 0, 0)),
    "head": ((-12, -4, 0), 0.14, (2, 1, 0)),
    "ear_left": ((0, 0, 10), 0.20, (1, 0, 1)),
    "ear_right": ((0, 0, -10), 0.20, (1, 0, -1)),
    "leg_front_left": ((-8, 0, -8), 0.08, (1, 0, 1)),
    "leg_front_left2": ((12, 0, 0), 0.14, (1, 0, 0)),
    "leg_front_right": ((-8, 0, 8), 0.08, (1, 0, -1)),
    "leg_front_right2": ((12, 0, 0), 0.14, (1, 0, 0)),
    "leg_back_left": ((-5, 0, -6), 0.10, (1, 0, 1)),
    "leg_back_left2": ((10, 0, 0), 0.18, (1, 0, 0)),
    "leg_back_right": ((-5, 0, 6), 0.10, (1, 0, -1)),
    "leg_back_right2": ((10, 0, 0), 0.18, (1, 0, 0)),
    "tail": ((4, 0, 0), 0.12, (1, 0, 0)),
    "tail2": ((6, 0, 0), 0.18, (1, 0, 0)),
}

# The two legs on the low side stay at their real ground contacts while the
# woolly body tips over them; the far legs are free to curl up.
PLANTS = (
    ("leg_front_left3", ("leg_front_left", "leg_front_left2"), (0, 0, 0), True),
    ("leg_back_left3", ("leg_back_left", "leg_back_left2"), (0, 0, 0), True),
)
MOVES = {"body": ((0, 0, 0.30), 0.02)}

VIEWS = {
    "front": ((1.6, 3.5, 1.6), (0, 0.1, 0.55)),
    "behind_high": ((-1.8, -3.1, 2.6), (0, 0.1, 0.55)),
}


if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0831_wooloo", "ground_idle"),
          TURNS, moves=MOVES, plants=PLANTS, views=VIEWS,
          out=(sys.argv[1:] or [None])[0], seconds=3.2)
