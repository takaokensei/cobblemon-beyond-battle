"""Riolu throws two quick punches, then settles into a light guard while waiting.

    python tools/blender/habit_riolu.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Riolu raises its guard, then alternates small shoulder and forearm snaps.
TURNS = {
    "torso2": ((-5, 0, 0), 0.0, (1, 0, 1)),
    "head": ((-5, 0, 0), 0.08, (1, 0, 1)),
    "arm_left": ((-22, 24, -56), 0.04, (8, 16, -40)),
    "arm_left2": ((-48, 0, 24), 0.12, (0, 0, -48)),
    "arm_right": ((-22, -24, 56), 0.18, (-8, -16, 40)),
    "arm_right2": ((-48, 0, -24), 0.26, (0, 0, 48)),
}
MOVES = {
    "arm_left": ((0, 0.20, 0.03), 0.05),
    "arm_right": ((0, 0.20, 0.03), 0.24),
}
PLANTS = (
    ("locator_foot_primary", ("leg_right", "leg_right2", "leg_right3", "leg_right4", "foot_right"), (0, 0, 0), True),
    ("locator_foot_secondary", ("leg_left", "leg_left2", "leg_left3", "leg_left4", "foot_left"), (0, 0, 0), True),
)
VIEWS = {
    "front": ((1.35, 3.4, 1.5), (0, 0, 0.72)),
    "behind": ((-1.8, -3.0, 2.2), (0, 0, 0.72)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0447_riolu", "ground_idle"),
          TURNS, moves=MOVES, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=2.5)
