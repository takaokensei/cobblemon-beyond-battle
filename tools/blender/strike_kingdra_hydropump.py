"""Kingdra coils its tail, aims its snout, then recoils after Hydro Pump.

    python tools/blender/strike_kingdra_hydropump.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.55

# Curl the long tail in preparation, then uncoil it as the neck and snout drive forward.
TURNS = {
    "body": ((0, 0, -4), (0, 0, 4)),
    "torso": ((-4, 0, -6), (4, 0, 6)),
    "neck": ((-4, 0, -8), (0, 0, 8)),
    "neck2": ((-2, 0, -6), (0, 0, 6)),
    "head": ((-2, 0, 0), (6, 0, 0)),
    "tail": ((0, 0, 28), (0, 0, -18)),
    "tail2": ((0, 0, 42), (0, 0, -28)),
    "tail3": ((0, 0, 50), (0, 0, -30)),
    "tail4": ((0, 0, 36), (0, 0, -20)),
    "dorsal_fin": ((0, 0, -12), (0, 0, 16)),
}

# Pull the coil back, drive the snout forward, and let the tail whip behind it.
MOVES = {"body": ((0, -0.31, 0.22), (0, 0.54, 0.12))}

VIEWS = {
    "side": ((5.7, 2.3, 3.2), (0, 0.1, 1.3)),
    "behind_above": ((-4.3, -5.3, 3.7), (0, 0.1, 1.3)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0230_kingdra", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
