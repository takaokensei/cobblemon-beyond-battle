"""Ekans coils, holds still, then shoots its head forward for Bite.

    python tools/blender/strike_ekans_bite.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.05
# bone: (turn while it gathers, turn at the hit). x pitches up, y rolls, z yaws left.
TURNS = {
    "body": ((0, 0, -30), (0, 0, 22)),
    "neck": ((-10, 0, -10), (-14, 0, 14)),
    "neck2": ((-12, 0, -14), (-18, 0, 20)),
    "head": ((-6, 0, -12), (-14, 0, 15)),
    "jaw": ((0, 0, 0), (-45, 0, 0)),
    "tail": ((0, 0, 10), (0, 0, -8)),
    "tail2": ((0, 0, 12), (0, 0, -12)),
    "tail3": ((0, 0, 8), (0, 0, -8)),
    "tail4": ((0, 0, 5), (0, 0, -5)),
}
MOVES = {
    "body": ((0, -0.18, 0.0), (0, 0.24, 0.0)),
    "neck": ((0, -0.05, 0.0), (0, 0.18, 0.0)),
    "neck2": ((0, -0.04, 0.0), (0, 0.26, 0.0)),
    "head": ((0, -0.03, 0.0), (0, 0.34, 0.0)),
}
VIEWS = {
    "side": ((7.5, 0.0, 1.7), (0, 0.3, 0.45)),
    "behind": ((-2.0, -3.5, 2.4), (0, 0.0, 0.45)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0023_ekans", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
