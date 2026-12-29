"""Squirtle ducks into its shell, peeks out twice and settles at rest.

    python tools/blender/habit_squirtle.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# Squirtle lowers its head behind the shell rim; the paired arm bends tuck its hands in.
TURNS = {
    "torso": ((8, 0, 0), 0.0, (0, 1.0, 0)),
    "neck": ((-8, 0, 0), 0.06, (19, 1.5, 0)),
    "head_rotation": ((-8, 0, 0), 0.12, (33, 1.5, 0)),
    "arm_left": ((12, 14, 0), 0.08, (0, 3, 0)),
    "arm_right": ((12, -14, 0), 0.12, (0, -3, 0)),
    "elbow_left": ((-8, -12, 0), 0.14, (0, 5, 0)),
    "elbow_right": ((-8, 12, 0), 0.18, (0, -5, 0)),
    "tail": ((0, 0, 8), 0.22, (0, 0, 6)),
}
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.55)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.55)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    habit(__file__, lambda: Pokemon(JAR, "0007_squirtle", "ground_idle"),
          TURNS, moves={"head": ((0, -0.16, -0.03), 0.0)},
          views=VIEWS, out=(args or [None])[0])
