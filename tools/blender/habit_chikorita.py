"""Chikorita at rest: it swings the leaf on its head in circles.

    python tools/blender/habit_chikorita.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# The two upper leaf joints trace offset arcs; their phase difference makes the
# long leaf visibly sweep around instead of simply nodding back and forth.
TURNS = {
    "torso": ((-2, 0, 0), 0.0, (0, 0.8, 0)),
    "head": ((-2, 0, 0), 0.08, (1.5, 1, 0)),
    "leaf": ((0, 0, 0), 0.0, (32, 0, 42)),
    "leaf2": ((0, 0, 0), 0.05, (0, 42, 0)),
    "leaf3": ((0, 0, 0), 0.12, (0, -16, 0)),
}
VIEWS = {
    "front": ((1.3, 3.4, 1.5), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0152_chikorita", "ground_idle"),
          TURNS, views=VIEWS, out=(sys.argv[1:] or [None])[0])
