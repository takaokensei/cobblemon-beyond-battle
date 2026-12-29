"""Magneton's three bodies draw inward, turn together, and spring apart on Thunder Shock.

    python tools/blender/strike_magneton_thundershock.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.22
# The cluster turns one way as its three bodies gather, then unwinds into the strike.
TURNS = {
    "allbodies": ((0, 0, 24), (0, 0, -32)),
    "body2": ((0, 0, -22), (0, 0, 34)),
    "body3": ((0, 0, 22), (0, 0, -34)),
    "magnets": ((0, 0, 16), (0, 0, -24)),
    "magnets2": ((0, 0, -18), (0, 0, 28)),
    "magnets3": ((0, 0, 18), (0, 0, -28)),
}
# The two outer bodies close their gaps to the center body, then all three spring out.
MOVES = {
    "body": ((0, 0.28, 0.04), (0, -0.34, 0.08)),
    "body2": ((-0.22, 0.04, 0.02), (-0.38, 0.08, 0.08)),
    "body3": ((0.22, 0.04, 0.02), (0.38, 0.08, 0.08)),
}
VIEWS = {
    "front": ((0, 4.2, 1.7), (0, 0, 0.75)),
    "side": ((4.4, 2.8, 2.2), (0, 0, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0082_magneton", "air_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
