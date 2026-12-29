"""Wooper at rest: it gently bobs, tilts its head and stirs its gills and tail.

    python tools/blender/habit_wooper.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Small turns keep Wooper's feet planted while its head and gills move in a soft rhythm.
TURNS = {
    "body": ((0, 2, 0), 0.0, (0, 1.5, 0)),
    "torso": ((-2, -3, 0), 0.1, (2, -2, 0)),
    "head": ((-2, -3, 1), 0.1, (3, -3, 2)),
    "gills_left": ((0, 0, 7), 0.2, (0, 0, 8)),
    "gills_right": ((0, 0, -7), 0.2, (0, 0, -8)),
    "tail": ((0, 0, 8), 0.1, (0, 0, 12)),
    "tail2": ((0, 0, -8), 0.2, (0, 0, -12)),
}
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0194_wooper", "ground_idle", model="wooper_male"),
          TURNS, views=VIEWS, out=(sys.argv[1:] or [None])[0])
