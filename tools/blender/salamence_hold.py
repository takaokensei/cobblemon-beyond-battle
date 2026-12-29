"""Salamence gathers Dragon Breath with a wide wing brace and a coiling tail.

    blender -b --python tools/blender/salamence_hold.py -- [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import run
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"

# Each wing unfolds from the shoulder out through its three long bones. The
# head draws back as the tail winds up behind it, while the feet stay planted.
TURNS = {
    "torso": ((-4, 0, 0), 0.0, (0.8, 0, 0)),
    "waist": ((2, 0, 0), 0.04, (0.6, 0, 0)),
    "chest": ((-7, 0, 0), 0.03, (1.0, 0, 0)),
    "neck": ((14, 0, 0), 0.08, (1.4, 0, 0)),
    "neck2": ((10, 0, 0), 0.13, (1.5, 0, 0)),
    "neck3": ((-18, 0, 0), 0.19, (1.8, 0, 0)),
    "head": ((-8, 0, 0), 0.25, (1.5, 0, 0)),
    "jaw": ((10, 0, 0), 0.26, (1.2, 0, 0)),
}

for side, s in (("left", 1), ("right", -1)):
    # Follow the model's built-in outward Z spread, then lift each trailing section.
    TURNS[f"wing_{side}"] = ((-7, 0, 22 * s), 0.28, (0, 0, 4 * s))
    TURNS[f"wing_{side}_rotation"] = ((-5, 0, 8 * s), 0.34, (0, 0, 2 * s))
    TURNS[f"wing_{side}2"] = ((-4, 0, 5 * s), 0.40, (0, 0, 2 * s))
    TURNS[f"wing_{side}3"] = ((-3, 0, 4 * s), 0.46, (0, 0, 2 * s))
    TURNS[f"wing_{side}_front"] = ((-2, 0, 2 * s), 0.50, (0, 0, 1 * s))
    TURNS[f"wing_{side}_back"] = ((-2, 0, 2 * s), 0.50, (0, 0, 1 * s))

for i in range(1, 9):
    name = "tail" if i == 1 else f"tail{i}"
    TURNS[name] = ((-7 if i < 5 else 5, 8 if i % 2 else -7, 0), 0.05 + i * 0.045,
                   (1.5, 2.0 if i % 2 else -2.0, 0.8))

VIEWS = {
    "side": ((5.8, 2.3, 2.5), (0, -0.2, 1.35)),
    "behind": ((-3.8, -6.4, 4.4), (0, -0.3, 1.4)),
}
MOVES = {
    # The chest settles into the brace while the neck draws back under tension.
    "chest": ((0, -0.12, 0), 0.05),
    "neck": ((0, -0.05, 0.06), 0.12),
}


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    run(__file__, lambda: Pokemon(JAR, "0373_salamence", "ground_idle"), TURNS, MOVES, (), VIEWS,
        args[0] if args else None)
