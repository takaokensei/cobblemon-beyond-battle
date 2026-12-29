"""Pawniard sharpens one blade against the other while it waits.

    python tools/blender/habit_pawniard.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    "head": ((-7, 0, 0), 0.08, (2, 0, 1)),
    "arm_left": ((0, 0, 16), 0.04, (0, 0, 10)),
    "arm_left2": ((0, 0, -18), 0.10, (0, 0, 35)),
    "arm_blade_left": ((0, 0, -22), 0.14, (0, 0, 55)),
    "arm_right": ((0, 0, -4), 0.02, (0, 1, 1)),
    "arm_right2": ((0, 0, 4), 0.08, (0, 1, 1)),
}
PLANTS = (
    ("locator_hand_primary", ("arm_right", "arm_right2", "arm_blade_right"), (-0.42, 0.10, 0.14), False),
)
VIEWS = {
    "front": ((1.55, 2.05, 1.0), (0, 0, 0.62)),
    "behind": ((-1.55, -2.0, 1.15), (0, 0, 0.62)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0624_pawniard", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0])
