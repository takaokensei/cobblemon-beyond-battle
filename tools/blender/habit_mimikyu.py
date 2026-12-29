"""Mimikyu smooths its cloth with both hands, then straightens its mask.

    python tools/blender/habit_mimikyu.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# Both hands rise to the lower sides of the cloth. The head roll eases toward level,
# while the long ears and the flower settle after the hands do.
TURNS = {
    "body": ((0, 0, 0), 0.0, (0, 1.0, 0)),
    "torso_bottom": ((0, 0, 0), 0.05, (0, 1.2, 0)),
    "torso_top": ((-3, 0, 0), 0.08, (1.5, 0, 0)),
    "head": ((0, 0, -14), 0.12, (0, 1, 2)),
    # The thin cloth arms rest along the hem. Bend them up in sequence to pat the mask.
    "hand_right": ((0, -34, 0), 0.10, (0, -4, 0)),
    "hand_right2": ((0, -25, 0), 0.14, (0, -5, 0)),
    "hand_right3": ((0, -15, 0), 0.18, (0, -4, 0)),
    "hand_right4": ((0, -8, 0), 0.22, (0, -3, 0)),
    "hand_left": ((0, 34, 0), 0.38, (0, 4, 0)),
    "hand_left2": ((0, 25, 0), 0.42, (0, 5, 0)),
    "hand_left3": ((0, 15, 0), 0.46, (0, 4, 0)),
    "hand_left4": ((0, 8, 0), 0.50, (0, 3, 0)),
    "finger_right1": ((0, 0, -12), 0.28, (0, 0, 4)),
    "finger_right2": ((0, 0, 0), 0.28, (0, 0, 4)),
    "finger_right3": ((0, 0, 12), 0.28, (0, 0, 4)),
    "finger_left1": ((0, 0, 12), 0.52, (0, 0, -4)),
    "finger_left2": ((0, 0, 0), 0.52, (0, 0, -4)),
    "finger_left3": ((0, 0, -12), 0.52, (0, 0, -4)),
    "ear_right1": ((0, 0, 7), 0.24, (0, 0, 4)),
    "ear_right2": ((0, 0, 14), 0.28, (2, 0, 4)),
    "ear_right3": ((0, 0, 8), 0.32, (2, 0, 3)),
    "ear_left1": ((0, 0, -7), 0.26, (0, 0, -4)),
    "ear_left2": ((0, 0, -14), 0.30, (-2, 0, -4)),
    "ear_left3": ((0, 0, -8), 0.34, (-2, 0, -3)),
    "flower": ((0, 0, 5), 0.38, (0, 2, 4)),
    "flower_leaf1": ((0, 0, -5), 0.4, (0, 0, -5)),
    "flower_leaf2": ((0, 0, 5), 0.42, (0, 0, 5)),
    "tail1": ((0, 0, -3), 0.24, (2, 0, 3)),
    "tail_bend": ((0, 0, 5), 0.30, (2, 0, 6)),
}

VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}


if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0778_mimikyu", "ground_idle"),
          TURNS, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=3.4)
