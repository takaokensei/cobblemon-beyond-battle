"""Mamoswine lowers its tusks, swings its trunk up and blasts Powder Snow.

    python tools/blender/strike_mamoswine_powdersnow.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.83
# bone: (turn while it gathers, turn at the hit). x pitches, y rolls, z yaws.
TURNS = {
    "waist": ((0, 0, -4), (0, 0, 4)),
    "torso": ((0, 0, -12), (0, 0, 18)),
    "chest": ((0, 0, -10), (0, 0, 14)),
    "snout": ((-6, 0, 0), (34, 0, 0)),
    "nose": ((-3, 0, 0), (14, 0, 0)),
    "tail": ((-4, 0, -4), (8, 0, 8)),
}
MOVES = {
    "waist": ((0, -0.08, 0.0), (0, 0.10, 0.0)),
    "torso": ((0, -0.24, 0.0), (0, 0.32, 0.0)),
    "chest": ((0, -0.10, 0.0), (0, 0.14, 0.0)),
}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_front_left", ["leg_front_left", "knee_front_left"], STAY, True),
    ("foot_front_right", ["leg_front_right", "knee_front_right"], STAY, True),
    ("foot_back_left", ["leg_back_left", "knee_back_left"], STAY, True),
    ("foot_back_right", ["leg_back_right", "knee_back_right"], STAY, True),
]
VIEWS = {
    "front": ((7, 12, 6.2), (0, 0, 1.0)),
    "behind": ((-10, -13, 7.0), (0, 0, 1.0)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0473_mamoswine", "ground_idle", model="mamoswine_male"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
