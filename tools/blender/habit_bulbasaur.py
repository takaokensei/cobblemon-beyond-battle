"""Bulbasaur sniffs the ground, then lets its bulb wobble.

    blender -b --python tools/blender/habit_bulbasaur.py -- /tmp/bulbasaur-habit
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# The head dips first; the bulb and vines answer a beat later.
TURNS = {
    "torso": ((11, 0, 0), 0.0, (0, 1.8, 0)),
    "head": ((34, 0, 0), 0.08, (3, 3.5, 0)),
    "bulb": ((-24, 0, 12), 0.3, (5, 0, 17)),
    "vine_left": ((0, 0, -15), 0.42, (0, 0, 11)),
    "vine_right": ((0, 0, 15), 0.48, (0, 0, -11)),
}
MOVES = {"head": ((0, 0.08, -0.08), 0.12)}
VIEWS = {
    "front": ((1.7, 3.8, 1.6), (0, 0, 0.68)),
    "behind": ((-2.1, -3.2, 2.5), (0, 0, 0.68)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    habit(__file__, lambda: Pokemon(JAR, "0001_bulbasaur", "ground_idle", model="bulbasaur_male"),
          TURNS, moves=MOVES, views=VIEWS, out=(args or [None])[0], seconds=3.0)
