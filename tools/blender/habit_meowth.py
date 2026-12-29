"""Meowth flicks its forehead coin up and follows it with its eyes.

    ~/bpy/bin/python tools/blender/habit_meowth.py docs/experiments/habit-meowth
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Bone turns are in model space: x pitches up, y rolls, z yaws left.
TURNS = {
    "torso": ((-5, 0, 0), 0.0, (0, 1.5, 0)),
    "head": ((30, 0, 4), 0.25, (10, 3, 0)),
    "arm_right": ((115, 100, 0), 0.04, (8, 0, 0)),
    "forearm_right": ((-40, 0, 0), 0.16, (-12, 0, 0)),
    "hand_right": ((18, 0, 0), 0.27, (18, 0, 0)),
    "tail1": ((-10, 0, 0), 0.1, (0, 0, 9)),
    "tail2": ((7, 0, 0), 0.18, (0, 0, 12)),
    "tail3": ((8, 0, 0), 0.28, (0, 0, 16)),
}
PLANTS = (
    ("locator_foot_primary", ("leg_right", "foot_right"), (0, 0, 0), True),
    ("locator_foot_secondary", ("leg_left", "foot_left"), (0, 0, 0), True),
)
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "trainer": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0052_meowth", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0])
