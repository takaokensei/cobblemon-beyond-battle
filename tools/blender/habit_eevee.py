"""Eevee sits to scratch behind one ear with its back paw, then relaxes.

    blender --background --python tools/blender/habit_eevee.py -- docs/experiments/habit-eevee
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# Eevee leans back onto one haunch, keeps its front paws on the ground, and
# holds the right back paw beside its ear for a quick scratch.
TURNS = {
    "body": ((22, 0, 0), 0.02, (0, 1.5, 0)),
    "torso": ((15, 0, 0), 0.02, (0, 1, 1)),
    "torso2": ((8, 0, 0), 0.04, (0, 0, 1)),
    "head": ((-5, 0, 6), 0.10, (2, 0, 3)),
    "ear_right": ((-14, 0, -8), 0.15, (7, 0, 12)),
    "ear2_right": ((-12, 0, -5), 0.19, (8, 0, 10)),
    "ear_left": ((-6, 0, 3), 0.15, (4, 0, 6)),
    "tail1": ((0, 0, -8), 0.08, (0, 0, 10)),
    "tail2": ((0, 0, 7), 0.13, (0, 0, -12)),
    "tail3": ((0, 0, -5), 0.18, (0, 0, 9)),
    "tail4": ((0, 0, 4), 0.23, (0, 0, -8)),
    "backpaw_right": ((4, 0, -4), 0.15, (18, 0, 0)),
}
PLANTS = (
    ("frontpaw_left", ("front_leg_left", "elbow_left"), (-0.015, 0.025, 0.01), False),
    ("frontpaw_right", ("front_leg_right", "elbow_right"), (0.015, 0.025, 0.01), False),
    ("backpaw_left", ("back_leg_left", "knee_left", "ankle_left"), (0, 0, 0), True),
    # From the ground pose, Eevee's paw reaches toward its ear above and forward.
    ("backpaw_right", ("back_leg_right", "knee_right", "ankle_right"), (0.01, 0.05, 0.90), False),
)
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    habit(__file__, lambda: Pokemon(JAR, "0133_eevee", "ground_idle", model="eevee_male"),
          TURNS, plants=PLANTS, views=VIEWS, out=(args or [None])[0], seconds=3.2)
