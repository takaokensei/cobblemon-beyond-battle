"""Bagon crouches, thrusts its helmeted head forward, and braces with its arms.

    ~/bpy/bin/python tools/blender/habit_bagon.py -- docs/experiments/habit-bagon
"""
import shutil
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    "neck": ((-12, 0, 0), 0.04, (-8, 0, 0)),
    "head": ((-24, 0, 0), 0.07, (-16, 0, 0)),
    "arm_left": ((0, 24, 10), 0.04, (0, 20, 8)),
    "arm_left2": ((0, 12, 5), 0.09, (0, 16, 6)),
    "arm_right": ((0, -24, -10), 0.04, (0, -20, -8)),
    "arm_right2": ((0, -12, -5), 0.09, (0, -16, -6)),
    "hair_back": ((3, 0, 0), 0.16, (3, 0, 0)),
}
MOVES = {
    # Bagon stretches its helmet forward and down during each practice thrust.
    "head": ((0, 0.1, -0.02), 0.05),
}
PLANTS = (
    ("foot_left", ("leg_left", "leg_left2"), (0, 0, 0), False),
    ("foot_right", ("leg_right", "leg_right2"), (0, 0, 0), False),
)
VIEWS = {
    "front": ((1.2, 1.9, 0.95), (0.0, 0.03, 0.48)),
    "behind": ((-1.35, -1.85, 1.0), (0.0, 0.0, 0.48)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    output = Path(args[0]).resolve() if args else None
    if output:
        with tempfile.TemporaryDirectory(prefix="bagon-habit-") as preview:
            habit(__file__, lambda: Pokemon(JAR, "0371_bagon", "ground_idle"),
                  TURNS, moves=MOVES, plants=PLANTS, views=VIEWS, out=preview)
            output.mkdir(parents=True, exist_ok=True)
            shutil.copy2(Path(preview) / "companions_habit_bagon.jpg", output / "bagon-habit.jpg")
    else:
        habit(__file__, lambda: Pokemon(JAR, "0371_bagon", "ground_idle"),
              TURNS, moves=MOVES, plants=PLANTS, views=VIEWS)
