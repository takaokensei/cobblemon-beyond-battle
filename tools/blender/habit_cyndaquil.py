"""Cyndaquil curls up, trembles, then opens back out with its flames up.

    blender -b --python tools/blender/habit_cyndaquil.py -- [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    "torso2": ((22, 0, 0), 0.0, (2, 0, 2)),
    "head": ((-18, 0, 0), 0.16, (2, 0, 1)),
    "arm_left": ((6, 0, -34), 0.08, (2, 3, -5)),
    "arm_right": ((6, 0, 34), 0.08, (-2, -3, 5)),
    "fire": ((14, 0, 0), 0.18, (5, 0, 3)),
}
MOVES = {"fire": ((0, 0, 0.15), 0.1)}
PLANTS = (
    ("locator_foot_primary", ("leg_right", "foot_right", "toe_right"), (0, 0, 0), True),
    ("locator_foot_secondary", ("leg_left", "foot_left", "toe_left"), (0, 0, 0), True),
)
VIEWS = {
    "front": ((1.4, 3.5, 1.4), (0, 0, 0.7)),
    "behind": ((-1.8, -3.1, 2.0), (0, 0, 0.7)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    habit(__file__, lambda: Pokemon(JAR, "0155_cyndaquil", "ground_idle"),
          TURNS, moves=MOVES, plants=PLANTS, views=VIEWS, out=(args or [None])[0], seconds=2.5)
