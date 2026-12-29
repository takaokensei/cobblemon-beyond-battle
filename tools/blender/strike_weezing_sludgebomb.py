"""Weezing's two heads inhale, swell, and cough Sludge Bomb forward together.

    python tools/blender/strike_weezing_sludgebomb.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 2.15
# Each face winds back before the two heads snap forward; the small head follows a beat later.
TURNS = {
    "mouth_open": ((0, 0, 0), (28, 0, 0)),
    "small_mouth_open": ((0, 0, 0), (26, 0, 0)),
}
# The main body and little head pull back, then cough past their rest positions.
MOVES = {
    "body": ((0, -0.34, -0.04), (0, 0.42, 0.14)),
    "middle_body": ((0, -0.16, 0.04), (0, 0.24, 0.12)),
}
# Inflate both visible heads during the breath and push them larger at release.
SCALES = {
    "main_body": ((0.04, 0.04, 0.04), (0.10, 0.10, 0.10)),
    "middle_body": ((0.05, 0.05, 0.05), (0.12, 0.12, 0.12)),
}
VIEWS = {
    "front": ((0, 4.8, 2.0), (0, 0.2, 1.1)),
    "behind": ((-3.7, -4.8, 2.8), (0, 0.1, 1.1)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0110_weezing", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0], scales=SCALES)
