"""Munchlax rummages in its own fur for a snack, then sniffs its paw.

    blender -b -t 2 -P tools/blender/habit_munchlax.py -- docs/experiments/habit-munchlax
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Munchlax looks down and brings both paws together over its belly to search for a snack.
TURNS = {
    "torso": ((2, 0, 0), 0.0, (0, 1, 0)),
    "torso2": ((1, 0, 0), 0.06, (1, 2, 0)),
    "head": ((38, 0, 0), 0.10, (4, 5, 0)),
    "jaw": ((-7, 0, 0), 0.38, (2, 0, 0)),
    "fur_front": ((4, 0, 0), 0.28, (2, 0, 0)),
    "finger_index_right": ((0, 0, 12), 0.14, (0, 0, 18)),
    "finger_middle_right": ((0, 0, -9), 0.19, (0, 0, -15)),
    "finger_thumb_right": ((0, 0, 8), 0.16, (0, 0, 12)),
    "finger_index_left": ((0, 0, -9), 0.22, (0, 0, -14)),
    "finger_middle_left": ((0, 0, 11), 0.18, (0, 0, 16)),
    "finger_thumb_left": ((0, 0, -7), 0.20, (0, 0, -10)),
}
PLANTS = (
    ("locator_hand_primary", ("arm_right", "arm_right2"), (-0.03, 0.20, 0.22), False),
    ("locator_hand_secondary", ("arm_left", "arm_left2"), (0.03, 0.20, 0.22), False),
)
VIEWS = {
    "front": ((1.1, 2.8, 1.15), (0, 0, 0.72)),
    "behind": ((-1.35, -2.5, 1.65), (0, 0, 0.72)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    habit(__file__, lambda: Pokemon(JAR, "0446_munchlax", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(args or [None])[0], seconds=3.2)
