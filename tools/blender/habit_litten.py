"""Litten lifts its paws and washes its face like a cat.

    blender -b --python tools/blender/habit_litten.py -- [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    "torso": ((-4, 0, 0), 0.0, (2, 0, 0)),
    "neck": ((5, 0, 0), 0.08, (3, 0, 0)),
    "head": ((7, 0, 0), 0.06, (2, 5, 0)),
    "ear_left1": ((-8, -10, 0), 0.12, (3, 5, 0)),
    "ear_right1": ((-8, 10, 0), 0.12, (3, -5, 0)),
    "leg_front_claws_left": ((0, 0, -22), 0.0, (0, 0, -42)),
    "leg_front_claws_right": ((0, 0, 22), 0.0, (0, 0, 42)),
    "tail4": ((0, 0, 6), 0.1, (0, 0, 5)),
}
PLANTS = (
    ("leg_front_claws_left", ("leg_front_left1", "leg_front_left2", "leg_front_left3"),
     (0.10, 0.2, 0.60), False),
    ("leg_front_claws_right", ("leg_front_right1", "leg_front_right2", "leg_front_right3"),
     (-0.10, 0.2, 0.9), False),
)
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.72)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    habit(__file__, lambda: Pokemon(JAR, "0725_litten", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(args or [None])[0], seconds=3.0)
