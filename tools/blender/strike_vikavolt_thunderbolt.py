"""Vikavolt braces its body, lowers its jaws and recoils from a Thunderbolt shot.

    python tools/blender/strike_vikavolt_thunderbolt.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.32
# Vikavolt's wide jaw line dips toward the target as its heavy torso drives forward.
TURNS = {
    "torso": ((14, 0, 0), (-28, 0, 0)),
    "neck": ((-10, 0, 0), (22, 0, 0)),
    "head": ((-8, 0, 0), (20, 0, 0)),
    "mandibles": ((0, 0, 0), (0, 0, 0)),
    "mandible_left": ((0, 0, 0), (0, 0, 0)),
    "mandible_right": ((0, 0, 0), (0, 0, 0)),
    "wings": ((0, 0, 0), (0, 0, 0)),
    "wing_left": ((0, -10, -6), (0, 16, 8)),
    "wing_right": ((0, 10, 6), (0, -16, -8)),
    "abdomen1": ((8, 0, 0), (-12, 0, 0)),
    "abdomen2": ((10, 0, 0), (-16, 0, 0)),
}
# Pull the body back while it charges, then thrust toward the target and recoil slightly.
MOVES = {"body": ((0, -0.4, 0.08), (0, 0.72, 0.16))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_front_left", ["leg_front_left1", "leg_front_left2"], STAY, True),
    ("foot_front_right", ["leg_front_right1", "leg_front_right2"], STAY, True),
    ("toe_left1", ["leg_back_left1", "leg_back_left2"], STAY, True),
    ("toe_right1", ["leg_back_right1", "leg_back_right2"], STAY, True),
]
VIEWS = {
    "side": ((3.5, 1.2, 1.5), (0, 0.1, 0.8)),
    "behind": ((-1.9, -3.1, 2.4), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0738_vikavolt", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
