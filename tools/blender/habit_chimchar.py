"""Chimchar scratches its head and side together, then settles back to idle.

    python tools/blender/habit_chimchar.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# The right hand reaches its temple; the left hand rubs its ribs while Chimchar
# tips its head and flicks its fingers and tail to keep the gesture alive.
TURNS = {
    "torso_top": ((3, 0, -2), 0.04, (1, 0, 3)),
    "head": ((-4, 0, 6), 0.08, (1, 0, 3)),
    "hair_top": ((2, 0, 0), 0.12, (0, 0, 4)),
    "finger_index_right": ((0, 0, 0), 0.08, (0, 0, 34)),
    "finger_middle_right": ((0, 0, 0), 0.11, (0, 0, -27)),
    "finger_thumb_right": ((0, 0, 0), 0.09, (0, 0, 18)),
    "finger_index_left": ((0, 0, 0), 0.1, (0, 0, 21)),
    "finger_middle_left": ((0, 0, 0), 0.13, (0, 0, -18)),
    "tail": ((0, 0, -12), 0.15, (0, 0, 24)),
}
PLANTS = (
    ("locator_hand_primary", ("arm_right", "arm_right2", "hand_right"), (-0.15, 0.02, 0.45), False),
    ("locator_hand_secondary", ("arm_left", "arm_left2", "hand_left"), (0.18, 0.04, 0.14), False),
)
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0390_chimchar", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0])
