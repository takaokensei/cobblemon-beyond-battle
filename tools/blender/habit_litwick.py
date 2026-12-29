"""Litwick at rest: its flame leans, then its wick and body follow.

    blender --background --python tools/blender/habit_litwick.py -- [folder for preview]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# A slow, narrow tilt travels from the body up through the wick into the flame.
TURNS = {
    "body": ((0, 2, 0), 0.0, (0, 4, 0)),
    "head": ((0, 2, 0), 0.04, (0, 4, 0)),
    "hair": ((0, 3, 0), 0.10, (0, 8, 0)),
    "flame": ((0, 6, 0), 0.18, (0, 18, 0)),
    "arm_left": ((0, 0, 0), 0.14, (0, 0, 3)),
    "arm_right": ((0, 0, 0), 0.14, (0, 0, -3)),
}
VIEWS = {
    "front": ((1.6, 3.7, 1.7), (0, 0, 0.75)),
    "behind": ((-1.8, -3.3, 2.2), (0, 0, 0.75)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0607_litwick", "ground_idle"),
          TURNS, moves={"body": ((0, 0, 0.055), 0.0)}, views=VIEWS,
          out=(sys.argv[sys.argv.index("--") + 1:] or [None])[0]
          if "--" in sys.argv else None)
