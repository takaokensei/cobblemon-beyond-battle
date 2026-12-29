"""Fennekin brushes the fur at one ear while waiting.

    python tools/blender/habit_fennekin.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Lower the head toward the raised paw and let the ear fur softly sway against it.
TURNS = {
    "torso2": ((-4, 0, 0), 0.0, (0, 1.2, 0)),
    "neck": ((-7, 0, 0), 0.0, (2, 0, 0)),
    "head": ((-14, 0, 0), 0.08, (4, 0, 0)),
    "ear_right_main": ((-34, 0, -4), 0.12, (4, 0, 3)),
    "ear_right": ((-8, 0, 0), 0.18, (3, 0, 2)),
    "ear_left_main": ((-3, 0, 2), 0.14, (3, 0, 2)),
    "tail": ((0, 0, 0), 0.0, (0, 0, 8)),
}
PLANTS = (
    # Fennekin's short front leg reaches the cheek while its head lowers toward the paw.
    ("locator_foot_primary", ("leg_front_right", "leg_front_right2", "leg_front_right3"),
     (0.035, 0.04, 0.84), False),
)
VIEWS = {
    "front": ((3.4, 2.4, 1.55), (0, 0.35, 0.8)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0653_fennekin", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0])
