"""Gastly recoils into its haze, then darts forward to lick with its tongue.

    python tools/blender/strike_gastly_lick.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.15
# The model faces +y. A broad backward coil makes the small face readable before the forward snap.
TURNS = {
    "torso": ((-30, 0, 0), (42, 0, 0)),
    "mouths": ((-10, 0, 0), (30, 0, 0)),
    "tongue2": ((0, 0, 0), (14, 0, 0)),
    "tongue3": ((0, 0, 0), (18, 0, 0)),
    "tongue4": ((0, 0, 0), (22, 0, 0)),
    "tongue5": ((0, 0, 0), (26, 0, 0)),
}
# Gastly floats: compress its body back, then drive it forward past its resting point.
MOVES = {"body": ((0, -0.20, -0.10), (0, 0.32, 0.16))}
VIEWS = {
    "side": ((2.3, 2.2, 1.2), (0, 0.1, 0.65)),
    "behind": ((-2.2, -2.4, 2.0), (0, 0.1, 0.65)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0092_gastly", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
