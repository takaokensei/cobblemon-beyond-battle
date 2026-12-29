"""Grookey at rest: it drums a short double beat on the ground with both hands.

    blender --background --python tools/blender/habit_grookey.py -- docs/experiments/habit-grookey
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Grookey braces its hands on the ground and bobs over the little stick.
TURNS = {
    "torso": ((-4, 0, 0), 0.0, (0, 1, 0)),
    "neck": ((-5, 0, 0), 0.08, (0, 1.5, 0)),
    "head": ((7, 0, 0), 0.12, (0, 3, 0)),
    "hand_left": ((0, 2, 0), 0.0, (0, 7, 0)),
    "hand_right": ((0, -2, 0), 0.08, (0, -7, 0)),
    "leaf_left": ((0, 0, 0), 0.18, (0, 0, 5)),
    "leaf_right": ((0, 0, 0), 0.24, (0, 0, -4)),
}
PLANTS = (
    ("hand_left", ("arm_left",), (-0.02, 0.04, 0.04), False),
    ("hand_right", ("arm_right",), (0.02, 0.04, 0.04), False),
)

VIEWS = {
    "front": ((1.2, 3.5, 1.55), (0.0, 0.0, 0.55)),
    "behind": ((-1.9, -3.1, 2.4), (0.0, 0.0, 0.55)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0810_grookey", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(sys.argv[sys.argv.index("--") + 1:] or [None])[0])
