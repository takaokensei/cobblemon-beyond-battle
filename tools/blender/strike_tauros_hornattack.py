"""Tauros plants its feet, lowers its horns and drives into a Horn Attack.

    ~/bpy/bin/python tools/blender/strike_tauros_hornattack.py /tmp/strike-tauros-v1
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.49
TURNS = {
    "hips": ((8, 0, 0), (-4, 0, 0)),
    "torso": ((14, 0, 0), (-8, 0, 0)),
    "torso2": ((9, 0, 0), (-6, 0, 0)),
    "torso3": ((4, 0, 0), (-3, 0, 0)),
    "head": ((-2, 0, 0), (6, 0, 0)),
    "head_angle": ((-3, 0, 0), (10, 0, 0)),
    "tail_middle": ((-6, 0, 0), (10, 0, 0)),
}
MOVES = {
    "body": ((0, -0.20, 0.10), (0, 0.52, 0.10)),
}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("leg_front_left3", ["leg_front_left", "leg_front_left2"], STAY, True),
    ("leg_front_right3", ["leg_front_right", "leg_front_right2"], STAY, True),
    ("leg_back_left3", ["leg_back_left", "leg_back_left2"], STAY, True),
    ("leg_back_right3", ["leg_back_right", "leg_back_right2"], STAY, True),
]
VIEWS = {
    "side": ((5.4, 2.0, 2.1), (0, 0.15, 0.8)),
    "behind_above": ((-3.0, -5.0, 3.8), (0, 0.1, 0.75)),
}


if __name__ == "__main__":
    strike(
        __file__,
        lambda: Pokemon(JAR, "0128_tauros", "ground_idle"),
        IMPACT,
        TURNS,
        MOVES,
        REACHES,
        views=VIEWS,
        out=(sys.argv[1:] or [None])[0],
    )
