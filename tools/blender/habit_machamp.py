"""Machamp flexes its upper arms, then the lower pair.

    python tools/blender/habit_machamp.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Machamp idles with the rear pair already lifted. The chest pair curls toward the
# shoulders first; the rear pair tightens its flex in a delayed second beat.
TURNS = {
    "body": ((-4, 0, 0), 0.0, (2, 0, 0)),
    "torso": ((-9, 0, 0), 0.05, (3, 1, 0)),
    "chest": ((-8, 0, 0), 0.05, (3, 0, 1)),
    "arm_back_right": ((-48, 0, -15), 1.25, (5, 0, 7)),
    "arm_back_left": ((-48, 0, 15), 1.25, (5, 0, -7)),
    "forearm_back_right": ((64, 0, 18), 1.35, (7, 0, -3)),
    "forearm_back_left": ((64, 0, -18), 1.35, (7, 0, 3)),
    "head": ((-4, 0, 0), 0.15, (3, 0, 7)),
}
PLANTS = (
    ("locator_hand_primary1", ("arm_right", "forearm_right"), (-0.16, 0, 0.42), False),
    ("locator_hand_primary2", ("arm_left", "forearm_left"), (0.16, 0, 0.42), False),
)
VIEWS = {
    "front": ((1.9, 5.0, 2.1), (0, 0, 0.8)),
    "behind": ((-2.7, -4.2, 3.0), (0, 0, 0.75)),
}
MOVES = {"machamp": ((0, 0, 0.04), 0.0)}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0068_machamp", "ground_idle"),
          TURNS, moves=MOVES, plants=PLANTS, views=VIEWS,
          out=(sys.argv[1:] or [None])[0], seconds=3.0)
