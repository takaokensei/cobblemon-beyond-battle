"""Quaxly combs the feathers on its head with a wing while it waits.

    ~/bpy/bin/python tools/blender/habit_quaxly.py -- docs/experiments/habit-quaxly
"""
import sys
import shutil
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    # Quaxly leans into the grooming wing and sweeps its thumb over the crest.
    "head": ((0, 30, 0), 0.05, (0, 4, 0)),
    "wing_right": ((0, -70, -22), 0.0, (0, -10, -7)),
    "wing_right2": ((0, -48, -24), 0.08, (0, -30, -28)),
    "thumb_right": ((0, -12, 0), 0.1, (0, -16, 0)),
    "hair_front": ((0, 0, -12), 0.16, (0, 0, 12)),
    "hair_messy": ((0, 0, 12), 0.18, (0, 0, -10)),
}
MOVES = {
    # Nudge the head toward the short wing so its tip brushes the side of the crest.
    "head": ((0.03, 0.04, -0.04), 0.06),
}
PLANTS = (
    ("thumb_right", ("wing_right", "wing_right2"), (-0.12, 0.04, 0.05), False),
)
VIEWS = {
    "front": ((1.55, 2.7, 1.25), (0.0, 0.05, 0.63)),
    "behind": ((-1.75, -2.4, 1.55), (0.0, 0.0, 0.63)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    output = Path(args[0]).resolve() if args else None
    if output:
        with tempfile.TemporaryDirectory(prefix="quaxly-habit-") as preview:
            habit(__file__, lambda: Pokemon(JAR, "0912_quaxly", "ground_idle"),
                  TURNS, moves=MOVES, plants=PLANTS, views=VIEWS, out=preview)
            output.mkdir(parents=True, exist_ok=True)
            shutil.copy2(Path(preview) / "companions_habit_quaxly.jpg", output / "quaxly-habit.jpg")
    else:
        habit(__file__, lambda: Pokemon(JAR, "0912_quaxly", "ground_idle"),
              TURNS, moves=MOVES, plants=PLANTS, views=VIEWS)
