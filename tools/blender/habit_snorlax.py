"""Snorlax lazily scratches its belly, then gives a slow yawn.

    python tools/blender/habit_snorlax.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# The hand reaches across Snorlax's middle and the fingers make a small,
# repeating scratch. The head lifts as the scratch slows into a yawn.
TURNS = {
    "head": ((-9, 0, 0), 0.12, (2, 0, 1)),
    "finger_index_right": ((0, 0, 0), 0.16, (0, 0, 20)),
    "finger_middle_right": ((0, 0, 0), 0.19, (0, 0, -17)),
    "finger_thumb_right": ((0, 0, 0), 0.18, (0, 0, 10)),
}
# Snorlax's face uses separate closed and open mouth meshes. Pull them apart
# slightly through the centre of the gesture, matching its authored cry clip.
MOVES = {
    "mouth_closed": ((0, -0.10, 0), 0.35),
    "mouth_open": ((0, 0.10, 0), 0.35),
}
PLANTS = (
    ("locator_hand_primary", ("arm_right", "arm_right2"), (-0.65, 0.95, 0.12), False),
)
VIEWS = {
    "front": ((3.5, 9.0, 5.0), (0, 0, 1.8)),
    "behind": ((-3.5, -9.0, 5.0), (0, 0, 1.8)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    habit(__file__, lambda: Pokemon(JAR, "0143_snorlax", "ground_idle"),
          TURNS, moves=MOVES, plants=PLANTS, views=VIEWS,
          out=(args or [None])[0], seconds=3.8)
