"""Cubone taps its bone on the ground, then keeps it close.

    python tools/blender/habit_cubone.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# The body arm and its separate held-bone rig move together; the head follows the tap.
TURNS = {
    "upper_torso": ((-4, 0, 0), 0.0, (1.5, 0, 0)),
    "head": ((-14, 0, 0), 0.08, (4, 0, 0)),
    "right_upper_arm": ((0, 0, 0), 0.02, (0, 0, 0)),
    "right_lower_arm": ((15, 0, 0), 0.06, (70, 0, 0)),
    "right_thumb": ((0, 0, 0), 0.12, (0, 0, 4)),
    "bone_right_upper_arm": ((0, 0, 0), 0.02, (0, 0, 0)),
    "bone_right_lower_arm": ((15, 0, 0), 0.06, (70, 0, 0)),
    "bone": ((0, 0, 0), 0.12, (0, 0, 5)),
    "tail": ((0, 0, 0), 0.0, (0, 0, 5)),
}
MOVES = {
    # A small reach lets the club's end meet the floor during the downstroke.
    "right_upper_arm": ((0, 0, -0.11), 0.0),
    "bone_right_upper_arm": ((0, 0, -0.11), 0.0),
}
VIEWS = {
    "front": ((-1.0, 2.0, 1.35), (0, 0.05, 0.43)),
    "behind": ((1.0, -1.8, 1.15), (0, 0.05, 0.43)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0104_cubone", "idle"),
          TURNS, moves=MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=2.0)
