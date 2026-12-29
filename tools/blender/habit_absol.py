"""Absol quietly raises its head and watches the horizon while its fur stirs."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
# bone: (turn in model space, how late it starts, how far it sways)
TURNS = {
    "torso2": ((2, 0, 0), 0.00, (0.6, 0, 0.45)),
    "neck": ((10, 0, 0), 0.12, (1.7, 0.3, 0.7)),
    "head": ((19, 0, 0), 0.24, (1.0, 0.4, 1.0)),
    "horn": ((-3, 0, -2), 0.32, (0.3, 0, 0.5)),
    "neck_fluff": ((-4, 0, 0), 0.40, (2.2, 0.4, 1.0)),
    "neck_fluff_left": ((-5, 0, -2), 0.48, (3.4, 1.0, 1.8)),
    "neck_fluff_right": ((-5, 0, 2), 0.54, (3.0, -0.9, -1.6)),
    "neck_fluff_back": ((-3, 0, 0), 0.60, (2.0, 0.5, 1.1)),
    "neck_fluff_back2": ((-3, 0, 0), 0.66, (2.2, -0.5, -1.2)),
    "chest_fluff": ((-2, 0, 0), 0.42, (0.8, 0.2, 0.5)),
    "chest_fluff_left": ((-2, 0, -1), 0.48, (1.1, 0.4, 0.7)),
    "chest_fluff_right": ((-2, 0, 1), 0.54, (1.0, -0.4, -0.6)),
    "hair": ((-4, 0, -4), 0.36, (2.0, 0.5, 1.4)),
    "hair2": ((-4, 1, 4), 0.44, (2.8, 1.0, -1.8)),
    "hair3": ((-3, -1, 3), 0.52, (2.4, -0.8, 1.6)),
    "tail": ((-5, 0, 8), 0.36, (3.8, 0.9, 4.5)),
}
VIEWS = {
    "front": ((4.5, 5.0, 2.5), (0, 0, 1.0)),
    "behind": ((-4.5, -5.5, 3.7), (0, 0, 1.0)),
}

if __name__ == "__main__":
    habit(__file__, lambda: Pokemon(JAR, "0359_absol", "ground_idle"),
          TURNS, views=VIEWS, out=(sys.argv[1:] or [None])[0], seconds=3.0)
