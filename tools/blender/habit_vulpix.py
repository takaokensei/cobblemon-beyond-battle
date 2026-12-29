"""Vulpix at rest: it lifts a front paw to lick it as the tails unfurl and sway.

    python tools/blender/habit_pikachu.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    "torso": ((3, 0, 0), 0.05, (1.2, 0, 0)),
    "neck": ((-5, 0, 0), 0.12, (2.5, 0, 0)),
    "head_rotation": ((-50, 0, -9), 0.24, (4, 1.5, 2)),
    # The six brush tails spread apart in a staggered ripple, then draw in again.
    "tail_left1": ((0, 0, -18), 0.05, (0, 0, 5)),
    "tail_left1_2": ((0, 0, -10), 0.10, (0, 0, 4)),
    "tail_left1_3": ((0, 0, -7), 0.15, (0, 0, 3)),
    "tail_left2_rotation": ((0, 0, -15), 0.08, (0, 0, 5)),
    "tail_left2_2": ((0, 0, -9), 0.13, (0, 0, 3.5)),
    "tail_left2_3": ((0, 0, -6), 0.18, (0, 0, 3)),
    "tail_left3_rotation": ((0, 0, -12), 0.12, (0, 0, 4)),
    "tail_left3_2": ((0, 0, -8), 0.17, (0, 0, 3)),
    "tail_left3_3": ((0, 0, -5), 0.22, (0, 0, 2.5)),
    "tail_right1": ((0, 0, 18), 0.07, (0, 0, -5)),
    "tail_right1_2": ((0, 0, 10), 0.12, (0, 0, -4)),
    "tail_right1_3": ((0, 0, 7), 0.17, (0, 0, -3)),
    "tail_right2_rotation": ((0, 0, 15), 0.10, (0, 0, -5)),
    "tail_right2_2": ((0, 0, 9), 0.15, (0, 0, -3.5)),
    "tail_right2_3": ((0, 0, 6), 0.20, (0, 0, -3)),
    "tail_right3_rotation": ((0, 0, 12), 0.14, (0, 0, -4)),
    "tail_right3_2": ((0, 0, 8), 0.19, (0, 0, -3)),
    "tail_right3_3": ((0, 0, 5), 0.24, (0, 0, -2.5)),
}
PLANTS = (
    ("locator_foot_primary", ("leg_front_right", "leg_front_right2", "foot_front_right"), (-0.10, 0.16, 0.22), False),
    ("locator_foot_secondary1", ("leg_front_left", "leg_front_left2", "foot_front_left"), (0, 0, 0), True),
    ("locator_foot_secondary2", ("leg_back_right", "leg_back_right2", "foot_back_right"), (0, 0, 0), True),
    ("locator_foot_secondary3", ("leg_back_left", "leg_back_left2", "foot_back_left"), (0, 0, 0), True),
)
VIEWS = {"front": ((1.3, 3.4, 1.5), (0, 0, 0.65)), "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.65))}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0037_vulpix", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0])
