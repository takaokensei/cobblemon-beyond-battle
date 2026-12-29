"""Dragonair while the trainer holds G: it leaves the ground, the neck draws back like a bow and the tail curls up high.

    python tools/blender/dragonair_hold.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import run
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
TURNS = {
    "neck": ((34, 0, 0), 0.0, (1.5, 0, 0)),
    "neck2": ((26, 0, 0), 0.06, (1.5, 0, 0)),
    "neck3": ((-24, 0, 0), 0.12, (2.0, 0, 0)),
    "neck4": ((-34, 0, 0), 0.18, (2.0, 0, 0)),
    "head": ((-6, 0, 0), 0.24, (1.5, 0, 0)),
    "wing_left": ((0, -38, 20), 0.34, (0, 8, 0)),
    "wing_right": ((0, 38, -20), 0.38, (0, 8, 0)),
}
for i in range(1, 12):
    # The back of the body rises first. Each segment follows the one before, so a wave runs to the pearls.
    TURNS[f"segment{i}"] = ((-13 if 2 <= i <= 6 else -4, 0, 0), 0.10 + 0.06 * i, (2.4, 0, 1.6))
MOVES = {"body": ((0, 0.10, 0.62), 0.0)}
VIEWS = {"side": ((6.2, 1.2, 2.0), (0, -0.5, 1.3)), "behind": ((-3.2, -6.0, 4.0), (0, -0.3, 1.2))}

if __name__ == "__main__":
    run(__file__, lambda: Pokemon(JAR, "0148_dragonair", "ground_idle"), TURNS, MOVES, (), VIEWS, *sys.argv[1:])
