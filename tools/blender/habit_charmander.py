"""Charmander brings its tail flame close and blows softly toward it.

    blender -b --python tools/blender/habit_charmander.py -- [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# The tail curls around toward Charmander's muzzle while its jaw opens for a soft breath.
TURNS = {
    "torso2": ((-2, 0, 0), 0.0, (0.5, 0, 1)),
    "neck": ((3, 0, 0), 0.12, (1, 0, 1.5)),
    "head": ((-10, 0, 0), 0.18, (1.5, 0, 2)),
    "jaw": ((34, 0, 0), 0.12, (3, 0, 2)),
    "fire": ((1, 0, 0), 0.18, (4, 0, 2)),
    "fire2": ((0, 0, 0), 0.16, (0, 0, 8)),
}

# The locator lands a little in front of and above the muzzle, not inside it.
PLANTS = (
    ("locator_fire", ("tail", "tail2", "tail3"), (0.15, 1.55, 0.48), False),
)

VIEWS = {
    "front": ((3.0, 3.2, 1.6), (0, 0, 0.75)),
    "behind": ((2.1, -3.0, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    habit(__file__, lambda: Pokemon(JAR, "0004_charmander", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=(args or [None])[0])
