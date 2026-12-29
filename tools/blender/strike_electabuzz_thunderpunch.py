"""Electabuzz uses Thunder Punch: it winds up from the hips and drives its right fist through the target.

    python tools/blender/strike_electabuzz_thunderpunch.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.17
# bone: (turn while it gathers, turn at the hit). x pitches up, y rolls, z yaws to the left. The model faces +y.
TURNS = {
    "torso": ((8, 0, -42), (-24, 0, 38)),
    "head": ((-6, 0, 36), (18, 0, -34)),
    "jaw": ((0, 0, 0), (-20, 0, 0)),
    "tail": ((0, 0, 24), (24, 0, -30)),
    "tail2": ((0, 0, 16), (14, 0, -20)),
}
# The hips sink back, then push forward.
MOVES = {"body": ((0, -0.16, -0.08), (0, 0.24, -0.06))}
STAY = ((0, 0, 0), (0, 0, 0))
# Where hands and feet go, in blocks from where they rest: (while it gathers, at the hit). The feet stay.
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_right", ["arm_right", "arm_right2"], ((-0.05, -0.55, 0.45), (-0.75, 1.25, 0.5)), False),
    ("hand_left", ["arm_left", "arm_left2"], ((0.45, 0.6, 0.45), (0.0, -0.45, 0.35)), False),
]
VIEWS = {
    "side": ((3.6, 1.2, 1.5), (0, 0.15, 0.8)),
    "behind": ((-1.9, -3.1, 2.4), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0125_electabuzz", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
