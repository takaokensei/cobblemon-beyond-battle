"""Gible opens its mouth very wide and shuts it again.

Run with Blender, or with Python that has bpy installed:
    blender -b --python tools/blender/habit_gible.py -- /path/to/previews
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    # The large jaw opens first; arms and tail answer a little later so it reads as a deliberate bite.
    "jaw": ((34, 0, 0), 0.0, (7, 0, 0)),
    "torso": ((-4, 0, 0), 0.08, (1.5, 0, 0)),
    "arm_left": ((0, 11, 0), 0.12, (0, 3, 0)),
    "arm_right": ((0, -11, 0), 0.12, (0, -3, 0)),
    "tail": ((0, 0, 0), 0.08, (0, 0, 7)),
    "tail2": ((0, 0, 0), 0.2, (0, 0, -9)),
}
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}


def output_arg():
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    return args[0] if args else None


if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0443_gible", "ground_idle", model="gible_male"),
          TURNS, views=VIEWS, out=output_arg(), seconds=3.0)
