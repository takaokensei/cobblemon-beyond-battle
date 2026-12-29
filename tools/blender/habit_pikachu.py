"""Pikachu at rest: it lifts both hands and rubs its cheeks.

    python tools/blender/habit_pikachu.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# bone: (turn, how late it starts, how far it swings while the gesture lasts)
TURNS = {
    "torso2": ((-5, 0, 0), 0.0, (0, 1.5, 0)),
    "ftorso2": ((-5, 0, 0), 0.0, (0, 1.5, 0)),
    # The hands stay in place and the head moves against them.
    "head": ((-12, 0, 0), 0.1, (4, 9, 0)),
    "ear_right": ((-20, 22, 0), 0.2, (7, 4, 0)),
    "ear_left": ((-20, -22, 0), 0.2, (7, 4, 0)),
    "tail": ((0, 0, 0), 0.0, (0, 0, 16)),
}
PLANTS = (
    ("locator_hand_primary", ("arm_right", "arm_right2"), (0.09, 0.09, 0.42), False),
    ("locator_hand_secondary", ("arm_left", "arm_left2"), (-0.09, 0.09, 0.42), False),
)
VIEWS = {"front": ((1.3, 3.4, 1.5), (0, 0, 0.75)), "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7))}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0025_pikachu", "ground_idle", model="pikachu_male"),
          TURNS, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0])
