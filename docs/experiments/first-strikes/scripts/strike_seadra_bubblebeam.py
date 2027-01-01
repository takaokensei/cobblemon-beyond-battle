"""Seadra draws back its neck and cheeks, then points its snout and recoils for Bubble Beam.

    python tools/blender/strike_seadra_bubblebeam.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.82
# bone: (turn while it gathers, turn at the hit). x pitches up, y rolls, z yaws left.
TURNS = {
    "torso": ((-5, 0, -9), (7, 0, 8)),
    "neck": ((-10, 0, 7), (12, 0, -9)),
    "head": ((-6, 0, 6), (9, 0, -8)),
    "mouth": ((0, 0, 0), (9, 0, 0)),
    "tail": ((0, 0, 10), (0, 0, -12)),
    "tail2": ((0, 0, 9), (0, 0, -10)),
    "tail3": ((0, 0, 6), (0, 0, -7)),
    "fin_left": ((0, -9, -4), (0, 13, 8)),
    "fin_right": ((0, 9, 4), (0, -13, -8)),
}
# The body recoils, then thrusts toward the target at the Bubble Beam hit.
MOVES = {"body": ((0, -0.42, 0.10), (0, 0.52, -0.04))}
VIEWS = {
    "side": ((4.0, 1.1, 1.65), (0, 0.05, 0.8)),
    "behind": ((-2.8, -4.0, 2.45), (0, 0.0, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0117_seadra", "ground_idle"), IMPACT,
           TURNS, MOVES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
