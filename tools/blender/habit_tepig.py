"""Tepig sneezes and hops back in surprise.

    python tools/blender/habit_tepig.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Each ear and front leg reacts a little after Tepig's chest.
TURNS = {
    "body": ((-14, 0, 0), 0.0, (3, 0, 0)),
    "torso": ((-23, 0, 0), 0.05, (7, 1, 0)),
    "head": ((18, 0, -4), 0.1, (15, 3, 7)),
    "snout": ((-18, 0, 0), 0.15, (12, 0, 0)),
    "ear_left": ((-10, 0, 28), 0.18, (12, 0, 15)),
    "ear_right": ((-10, 0, -28), 0.18, (12, 0, -15)),
    "leg_front_left": ((-54, 0, 10), 0.12, (9, 0, 5)),
    "leg_front_right": ((-54, 0, -10), 0.12, (9, 0, -5)),
    "leg_back_left": ((23, 0, 6), 0.2, (6, 0, 3)),
    "leg_back_right": ((23, 0, -6), 0.2, (6, 0, -3)),
    "tail": ((9, 0, 20), 0.2, (10, 0, 14)),
}
MOVES = {"tepig": ((0, -0.24, 0.38), 0.05)}
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0498_tepig", "ground_idle"),
          TURNS, moves=MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=3.0)
