"""Kirlia turns on one planted foot and opens both arms to release Psybeam.

    python tools/blender/strike_kirlia_psybeam.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.43
# bone: (turn while gathering, turn at impact). x pitches up, y rolls, z yaws left.
TURNS = {
    "body": ((0, 0, -30), (0, 0, 190)),
    "torso": ((-22, 0, -28), (12, 0, 18)),
    "head": ((-12, 0, 18), (0, 0, -8)),
    "skirt": ((0, 0, 28), (0, 0, -18)),
    "hair": ((0, 0, 16), (0, 0, -10)),
    "leg_right": ((-12, 0, 0), (18, 0, 0)),
    "leg_right2": ((18, 0, 0), (-28, 0, 0)),
}
# Settle backward into the turn, then drive the body around the planted foot.
MOVES = {"body": ((0, -0.18, -0.03), (0, 0.23, 0.04))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("leg_left2", ["leg_left", "leg_left2"], STAY, True),
    ("leg_right2", ["leg_right", "leg_right2"], ((0.0, 0.0, 0.25), (0.0, 0.0, 0.34)), False),
    ("arm_left3", ["arm_left", "arm_left2", "arm_left3"], ((0.10, -0.20, 0.08), (-0.86, 0.02, 0.40)), False),
    ("arm_right3", ["arm_right", "arm_right2", "arm_right3"], ((-0.10, -0.20, 0.08), (0.86, 0.02, 0.40)), False),
]
VIEWS = {
    "side": ((3.2, 1.1, 1.5), (0, 0.1, 0.65)),
    "behind": ((-2.2, -3.0, 2.2), (0, 0.0, 0.65)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0281_kirlia", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
