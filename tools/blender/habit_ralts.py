"""Ralts holds the sides of its dress and bows to its trainer.

    blender -b --python tools/blender/habit_ralts.py -- build/previews/habit-ralts
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Verified in 0280_ralts/ralts.geo.json: torso, head, both arm chains and dress hem bones.
TURNS = {
    "torso": ((17, 0, 0), 0.0, (0, 1.6, 0)),
    "head": ((34, 0, 0), 0.08, (3, 3.0, 0)),
    "arm_left": ((0, 12, -2), 0.12, (0, 2, 1)),
    "arm_left2": ((0, 8, 0), 0.2, (0, 2, 0)),
    "arm_right": ((0, -12, 2), 0.12, (0, -2, -1)),
    "arm_right2": ((0, -8, 0), 0.2, (0, -2, 0)),
    "leg_robe_left": ((0, 0, -2), 0.28, (0, 0, 2)),
    "leg_robe_right": ((0, 0, 2), 0.3, (0, 0, -2)),
}
VIEWS = {
    "front": ((1.5, 3.8, 1.5), (0, 0, 0.7)),
    "behind": ((-2.1, -3.2, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    habit(__file__, lambda: Pokemon(JAR, "0280_ralts", "ground_idle"),
          TURNS, views=VIEWS, out=(args or [None])[0], seconds=3.0)
