"""Popplio claps its flippers and lifts its nose in a little balancing trick.

    ~/bpy/bin/python tools/blender/habit_popplio.py docs/experiments/habit-popplio
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# The flippers meet beneath the lifted muzzle; the tail and ruff keep the pose lively.
TURNS = {
    "body": ((0, 0, 0), 0.0, (0, 1.0, 0)),
    "torso": ((1, 0, 0), 0.06, (0, 1.0, 0)),
    "head": ((18, 0, 0), 0.10, (4, 0, 2)),
    "muzzle": ((10, 0, 0), 0.16, (2, 0, 1)),
    "arm_left": ((0, 0, -8), 0.06, (0, 0, 9)),
    "arm_right": ((0, 0, 8), 0.08, (0, 0, -9)),
    "arm_left3": ((0, 0, 5), 0.14, (0, 0, 8)),
    "arm_right3": ((0, 0, -5), 0.12, (0, 0, -8)),
    "front_ruff": ((0, 0, 0), 0.14, (0, 0, 4)),
    "ear_left": ((-4, 0, -3), 0.12, (2, 0, 6)),
    "ear_right": ((5, 0, 3), 0.15, (2, 0, -5)),
}

PLANTS = (
    # Bring both flippers together below the muzzle while the rest of the body stays balanced.
    ("locator_hand_primary", ("arm_right", "arm_right2", "arm_right3"), (-0.31, 0.18, 0.34), False),
    ("locator_hand_secondary", ("arm_left", "arm_left2", "arm_left3"), (0.31, 0.18, 0.34), False),
)

VIEWS = {
    "front": ((0.4, 1.8, 0.95), (0, 0.05, 0.35)),
    "behind": ((-0.4, -1.8, 1.1), (0, 0.0, 0.3)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0728_popplio", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=3.2)
