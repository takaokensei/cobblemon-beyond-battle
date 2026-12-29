"""Psyduck holds its head and sways, trying to settle a headache."""
import shutil
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import habit
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "local/cobblemon.jar"

# Both hands come up to the sides of Psyduck's head. Its small head roll and
# uneven hair movement keep the hold readable without making it look hurt.
TURNS = {
    "torso": ((2, 0, 0), 0.0, (0, 1.5, 0)),
    "neck": ((3, 0, 0), 0.05, (2, 0, 0)),
    "head": ((4, 5, 0), 0.12, (4, 12, 2)),
    "hair2": ((0, -4, 7), 0.20, (2, -3, 5)),
    "hair3": ((0, 4, -8), 0.27, (2, 3, -6)),
    "tail": ((0, 0, 3), 0.18, (0, 0, 8)),
    "tail2": ((0, 0, -4), 0.27, (0, 0, -7)),
}

PLANTS = (
    ("locator_hand_primary", ("arm_right", "forearm_right"), (-0.06, 0.14, 0.28), False),
    ("locator_hand_secondary", ("arm_left", "forearm_left"), (0.06, 0.14, 0.28), False),
    ("locator_foot_primary", ("foot_left",), (0, 0, 0), True),
    ("locator_foot_secondary", ("foot_right",), (0, 0, 0), True),
)

VIEWS = {
    "front": ((1.3, 3.4, 1.6), (0, 0, 0.75)),
    "behind": ((-1.8, -2.8, 2.3), (0, 0, 0.7)),
}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    out = Path(args[0]) if args else None
    habit(__file__, lambda: Pokemon(JAR, "0054_psyduck", "ground_idle"),
          TURNS, plants=PLANTS, views=VIEWS, out=out, seconds=3.2)
    if out:
        proof = ROOT / "docs/experiments/habit-psyduck/habit-psyduck.jpg"
        proof.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(out / "companions_habit_psyduck.jpg", proof)
