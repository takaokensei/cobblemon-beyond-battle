"""Sobble hides its face with both hands, then peeks out twice.

    python tools/blender/habit_sobble.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Hands stay raised near the eyes while Sobble ducks and peeks between them.
TURNS = {
    "torso": ((-4, 0, 0), 0.0, (0, 1.5, 0)),
    "arm_left": ((0, 68, -65), 0.0, (0, 5, -5)),
    "arm_left2": ((0, 42, -48), 0.05, (0, 4, -4)),
    "arm_right": ((0, -68, 65), 0.0, (0, -5, 5)),
    "arm_right2": ((0, -42, 48), 0.05, (0, -4, 4)),
    "head": ((-8, 0, 0), 0.08, (3, 8, 0)),
    "fin": ((0, 0, 0), 0.0, (0, 0, 12)),
    "tail": ((0, 0, 0), 0.0, (0, 0, 14)),
}
PLANTS = ()
MOVES = {
    # Sobble's short hands need a little help to reach the eyes without pulling the elbows out.
    "arm_left": ((0.04, 0.0, 0.12), 0.05),
    "arm_left2": ((0.10, 0.0, 0.18), 0.05),
    "arm_right": ((-0.04, 0.0, 0.12), 0.05),
    "arm_right2": ((-0.10, 0.0, 0.18), 0.05),
    "hand_left": ((-0.11, 0.20, 0.09), 0.05),
    "hand_left2": ((-0.03, 0.20, 0.09), 0.05),
    "hand_right": ((0.18, 0.20, 0.09), 0.05),
    "hand_right2": ((0.10, 0.20, 0.09), 0.05),
    "head": ((0.0, -0.03, -0.04), 0.05),
}
VIEWS = {"front": ((0.45, 1.85, 0.9), (0, 0, 0.65)), "behind": ((-0.8, -1.7, 1.15), (0, 0, 0.65))}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0816_sobble", "ground_idle"),
          TURNS, moves=MOVES, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=3.2)
