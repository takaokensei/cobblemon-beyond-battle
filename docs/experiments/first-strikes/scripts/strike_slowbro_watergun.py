"""Slowbro looks away, remembers its order, then leans into a strong Water Gun.

    python tools/blender/strike_slowbro_watergun.py [folder for preview pictures]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.54
# The head glances away during the long gather. The torso and muzzle then turn back together at the hit.
TURNS = {
    "body": ((0, 0, 0), (-6, 0, 0)),
    "torso": ((-3, 0, 0), (-12, 0, 0)),
    "torso2": ((-4, 0, 0), (-8, 0, 0)),
    "head_ai": ((0, 0, 72), (0, 0, -8)),
    "head_angle": ((10, 0, 0), (0, 0, 0)),
    "jaw": ((0, 0, 0), (-20, 0, 0)),
    "arm_left": ((-8, 0, -26), (12, 0, 15)),
    "arm_right": ((-8, 0, 26), (12, 0, -15)),
    "tail": ((0, 0, 0), (0, 0, 0)),
}
MOVES = {"body": ((0, -0.24, 0.04), (0, 0.38, -0.03))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2", "foot_left"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2", "foot_right"], STAY, True),
]
VIEWS = {
    "side": ((4.2, 1.5, 1.6), (0, 0.15, 0.8)),
    "behind": ((-2.8, -4.0, 2.5), (0, 0.1, 0.8)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0080_slowbro", "ground_idle"),
           IMPACT, TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
