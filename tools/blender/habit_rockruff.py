"""Rockruff rubs its thick neck fluff on the ground, then lifts its head again.

    python tools/blender/habit_rockruff.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    # A low chest and dipped neck bring Rockruff's thick collar down to the ground.
    "torso2": ((8, 0, 0), 0.0, (1, 2, 0)),
    "ftorso2": ((10, 0, 0), 0.04, (1, 2, 0)),
    "neck": ((38, 4, 0), 0.05, (3, 10, 0)),
    "neck_fluff": ((16, 6, 0), 0.12, (2, 15, 8)),
    "head": ((40, 14, 0), 0.1, (3, 24, 14)),
    "ear_left": ((-6, 0, 10), 0.18, (3, 0, 8)),
    "ear_right": ((-6, 0, -10), 0.2, (3, 0, -8)),
    "tail": ((0, 0, 12), 0.12, (0, 0, 16)),
    "tail2": ((0, 0, -8), 0.2, (0, 0, -12)),
}
PLANTS = (
    ("locator_foot_primary", ("leg_front_right", "leg_front_right2", "foot_front_right"), (0, 0, 0.06), True),
    ("locator_foot_secondary1", ("leg_front_left", "leg_front_left2", "foot_front_left"), (0, 0, 0.06), True),
    ("locator_foot_secondary2", ("leg_back_right", "leg_back_right2", "foot_back_right"), (0, 0, 0.03), True),
    ("locator_foot_secondary3", ("leg_back_left", "leg_back_left2", "foot_back_left"), (0, 0, 0.03), True),
)
MOVES = {
    "neck_fluff": ((0, 0, -0.09), 0.08),
    "head": ((0, 0, -0.16), 0.12),
}
VIEWS = {
    "front": ((1.5, 2.8, 1.1), (0, 0, 0.55)),
    "behind": ((-2.0, -2.5, 1.7), (0, 0, 0.55)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0744_rockruff", "ground_idle"),
          TURNS, moves=MOVES, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=3.0)
