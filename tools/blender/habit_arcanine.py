"""Arcanine stretches into a play bow, then shakes its mane.

    blender --background --python tools/blender/habit_arcanine.py -- [preview folder]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# Arcanine lowers its shoulders and neck while the hindquarters stay high.
# The delayed head and mane sway reads as a shake after the stretch settles.
TURNS = {
    "upper_torso": ((-13, 0, 0), 0.08, (1, 0, 0)),
    "neck": ((-17, 0, 0), 0.14, (2, 0, 7)),
    "head": ((-6, 0, 0), 0.22, (1, 0, 15)),
    "head_fluff": ((0, 0, 0), 0.28, (0, 0, 10)),
    "head_fluff_top": ((0, 0, 0), 0.30, (0, 0, 12)),
    "chest_fluff": ((0, 0, 0), 0.24, (0, 0, 5)),
    "tail": ((0, 0, 0), 0.15, (0, 0, 12)),
}

MOVES = {
    # A small lift clears the rear leg fluff during Arcanine's idle sway.
    "body": ((0, 0, 0.06), 0.0),
    "upper_torso": ((0, 0.06, -0.05), 0.08),
    "neck": ((0, 0.04, -0.02), 0.14),
}

PLANTS = ()

VIEWS = {
    "profile": ((5.5, 0.0, 2.8), (0, 0, 1.0)),
    "behind_above": ((-2.2, -5.2, 4.0), (0, 0, 1.0)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0059_arcanine", "ground_idle"),
          TURNS, moves=MOVES, plants=PLANTS, views=VIEWS, seconds=3.2,
          out=(sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else [None])[0])
