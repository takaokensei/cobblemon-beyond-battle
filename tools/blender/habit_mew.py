"""Mew curls into a ball, tumbles through the air once, and unfurls.

    python tools/blender/habit_mew.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# Mew's body makes the full roll. The torso, paws and tail coil inward first,
# then follow the spin with small delays so the body still reads as one creature.
TURNS = {
    "body": ((0, 360, 0), 1.4, (0, 0, 0)),
    "torso": ((-12, 0, 0), 0.0, (0, 0, 3)),
    "torso2": ((-22, 0, 0), 0.07, (0, 0, 5)),
    "torso3": ((-28, 0, 0), 0.14, (0, 0, 6)),
    "head": ((16, 0, 0), 0.20, (0, 0, 5)),
    "arm_right": ((-35, 0, -42), 0.08, (0, 0, 3)),
    "arm_right2": ((-45, 0, -25), 0.13, (0, 0, 4)),
    "arm_left": ((-35, 0, 42), 0.11, (0, 0, -3)),
    "arm_left2": ((-45, 0, 25), 0.16, (0, 0, -4)),
    "leg_right": ((-35, 0, -28), 0.13, (0, 0, 4)),
    "leg_right2": ((-38, 0, -18), 0.18, (0, 0, 3)),
    "foot_right": ((-18, 0, -10), 0.23, (0, 0, 2)),
    "leg_left": ((-35, 0, 28), 0.16, (0, 0, -4)),
    "leg_left2": ((-38, 0, 18), 0.21, (0, 0, -3)),
    "foot_left": ((-18, 0, 10), 0.26, (0, 0, -2)),
}

# Curve the long tail around the tucked body, with the tip arriving last.
for segment in range(1, 12):
    bone = "tail" if segment == 1 else f"tail{segment}"
    bend = -2 - segment * 0.35
    TURNS[bone] = ((-2, 0, bend), 0.025 * segment, (0, 0, 2.5))

VIEWS = {
    "front": ((1.0, 4.3, 2.2), (0, 0, 1.0)),
    "behind_above": ((-3.2, -3.6, 4.0), (0, 0, 1.1)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0151_mew", "ground_idle"), TURNS,
          moves={"body": ((0, 0, 0.72), 0.0)}, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=3.2)
