"""Starmie leans into Psybeam as its rear star spins, then snaps to a stop at impact.

    python tools/blender/strike_starmie_psybeam.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.43
# Tilt the whole core, then counter it at the hit. x pitches up, z yaws to the left.
TURNS = {
    "body": ((-10, 0, -10), (16, 0, 22)),
    "face": ((-2, 0, 6), (4, 0, -7)),
    # The back plate turns in its own plane, then reverses slightly into a sharp stop.
    "body_back": ((0, 45, -4), (0, -10, 8)),
    "body_back_limb_top": ((0, 0, -5), (0, 0, 6)),
    "body_back_limb_left": ((0, 0, -3), (0, 0, 4)),
    "body_back_limb_right": ((0, 0, 3), (0, 0, -4)),
    "body_back_limb_bottom_left": ((0, 0, 3), (0, 0, -4)),
    "body_back_limb_bottom_right": ((0, 0, -3), (0, 0, 4)),
}
# Pull back, drive the core through the hit, and give the crystal a short forward accent.
MOVES = {
    "body": ((0, -0.15, -0.03), (0, 0.22, 0.02)),
    "body_back": ((0, -0.04, 0), (0, 0.08, 0)),
}
VIEWS = {
    "side": ((3.4, 1.6, 1.8), (0, 0.1, 0.85)),
    "behind": ((-2.8, -3.2, 2.8), (0, 0.05, 0.85)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0121_starmie", "ground_idle"),
           IMPACT, TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
