"""Piplup puffs its chest and gives it a little pat.

    python tools/blender/habit_piplup.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# bone: (turn, how late it starts, how far it swings while the gesture lasts)
TURNS = {
    "torso": ((12, 0, 0), 0.0, (2, 0, 0)),
    "head": ((-13, 0, 0), 0.12, (3, 0, 0)),
    # One flipper stays lightly raised while the other taps the chest.
    "wing_left": ((0, 8, -4), 0.18, (0, 0, 3)),
    "wing_left2": ((0, 4, -2), 0.22, (0, 0, 2)),
    "wing_right2": ((0, 0, 0), 0.18, (0, 0, -55)),
}
PLANTS = (("wing_right2", ("wing_right",), (-0.18, 0.26, 0.1), False),)
VIEWS = {"front": ((1.3, 3.4, 1.5), (0, 0, 0.75)), "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7))}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0393_piplup", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=3.0)
