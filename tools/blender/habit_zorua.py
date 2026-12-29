"""Zorua looks over its shoulder and hides a laugh behind a lifted paw.

    blender --background --python tools/blender/habit_zorua.py -- docs/experiments/habit-zorua
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# A head turn, a paw held at the muzzle and a small tail flick sell Zorua's private joke.
TURNS = {
    "torso": ((0, 0, -16), 0.0, (0, 0, 8)),
    "head": ((10, 0, 54), 0.12, (5, 0, 14)),
    "jaw": ((-10, 0, 0), 0.08, (0, 0, -4)),
    "ear_left": ((-10, 0, -7), 0.10, (2, 0, 6)),
    "ear_right": ((8, 0, 10), 0.14, (3, 0, -5)),
    "ruff": ((0, 0, 4), 0.16, (0, 0, 5)),
    "tail": ((0, 0, -8), 0.04, (0, 0, 24)),
    "tail_end": ((0, 0, 10), 0.08, (0, 0, -30)),
}

PLANTS = (
    # Lift the right front paw to the muzzle while the other three paws stay planted.
    ("locator_foot_primary", ("leg_front_right", "leg_front_right2"), (-0.02, 0.30, 0.43), False),
    ("locator_foot_secondary1", ("leg_front_left", "leg_front_left2"), (0, 0, 0), True),
    ("locator_foot_secondary2", ("leg_back_right", "leg_back_right2"), (0, 0, 0), True),
    ("locator_foot_secondary3", ("leg_back_left", "leg_back_left2"), (0, 0, 0), True),
)

VIEWS = {
    "front": ((0.9, 2.15, 1.15), (0, 0, 0.68)),
    "behind": ((-0.9, -2.0, 1.25), (0, 0, 0.62)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    habit(__file__, lambda: Pokemon(JAR, "0570_zorua", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(args or [None])[0])
