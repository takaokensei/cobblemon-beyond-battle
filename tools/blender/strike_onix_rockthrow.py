"""Onix winds its long body, then whips its head forward for Rock Throw.

    python tools/blender/strike_onix_rockthrow.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.75
# bone: (turn while it gathers, turn at the hit). x pitches up, y rolls, z yaws left.
TURNS = {
    "body": ((0, 0, -24), (0, 0, 30)),
    "head": ((18, 0, -18), (-8, 0, 18)),
    "segment1": ((0, 0, -18), (0, 0, 24)),
    "segment2": ((0, 0, -14), (0, 0, 18)),
    "segment3": ((0, 0, -10), (0, 0, 14)),
}
# Lift and pull the head into the coil, then snap it forward as the stone body uncoils.
MOVES = {
    "body": ((0, -0.25, 0.02), (0, 0.30, -0.02)),
    "segment1": ((0, -0.16, 0.04), (0, 0.22, -0.02)),
    "segment2": ((0, -0.12, 0.03), (0, 0.18, -0.02)),
    "segment3": ((0, -0.08, 0.02), (0, 0.14, -0.01)),
    "head": ((0, -0.20, 0.12), (0, 0.55, -0.02)),
}
VIEWS = {
    "side": ((12, 12, 6.0), (0, 0.2, 3.0)),
    "behind": ((-9, -15, 6.0), (0, 0.2, 3.0)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0095_onix", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
