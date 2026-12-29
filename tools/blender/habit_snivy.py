"""Snivy crosses its arms and lifts its nose, looking proud.

    python tools/blender/habit_snivy.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# bone: (turn, how late it starts, how far it swings while the gesture lasts)
TURNS = {
    "torso_top2": ((6, 0, 0), 0.0, (0, 1.8, 0)),
    "neck": ((10, 0, 0), 0.08, (3, 2, 0)),
    "head": ((22, 0, 8), 0.12, (5, 6, 3)),
    "tail": ((0, 0, 4), 0.15, (0, 0, 4)),
    "tail2": ((0, 0, -4), 0.2, (0, 0, -5)),
    "tail_leaves": ((0, 0, 6), 0.22, (0, 0, 5)),
}
PLANTS = (
    ("arm_left3", ("arm_left", "arm_left2"), (0.32, 0.1, 0.25), False),
    ("arm_right3", ("arm_right", "arm_right2"), (-0.43, 0.5, 0.2), False),
)
VIEWS = {
    "front": ((3.0, -0.2, 1.8), (0, 0, 0.65)),
    "behind": ((-3.0, 0.2, 1.8), (0, 0, 0.65)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0495_snivy", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS,
          out=(sys.argv[1:] or [None])[0], seconds=3.0)
