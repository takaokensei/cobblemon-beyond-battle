"""Turtwig digs one front foot into the ground and basks with its head up.

    blender --background --python tools/blender/habit_turtwig.py -- docs/experiments/habit-turtwig
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# bone: (turn, how late it starts, how far it swings while the gesture lasts)
TURNS = {
    "head": ((18, 0, 0), 0.12, (4, 2, 0)),
    "leg_front_left": ((38, 0, 0), 0.08, (12, 0, 22)),
    "twig": ((-7, 0, 0), 0.2, (3, 2, 0)),
    "leaf_left": ((4, 0, -5), 0.2, (0, 0, 5)),
    "leaf_right": ((4, 0, 5), 0.2, (0, 0, -5)),
}
MOVES = {"leg_front_left": ((0.24, -0.07, 0.10), 0.08)}
PLANTS = (
    ("locator_foot_primary2", ("leg_front_right",), (0, 0, 0), False),
    ("locator_foot_secondary1", ("leg_back_left",), (0, 0, 0), False),
    ("locator_foot_secondary2", ("leg_back_right",), (0, 0, 0), False),
)
VIEWS = {"front": ((3.5, 2.2, 1.6), (0, 0, 0.75)), "behind": ((4.0, -2.5, 2.4), (0, 0, 0.7))}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    habit(__file__, lambda: Pokemon(JAR, "0387_turtwig", "ground_idle"),
          TURNS, moves=MOVES, plants=PLANTS, views=VIEWS, out=(args or [None])[0])
