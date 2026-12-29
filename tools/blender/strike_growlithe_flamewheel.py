"""Growlithe curls low, then drives forward into Flame Wheel with its head down.

    python tools/blender/strike_growlithe_flamewheel.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.25
# Model space: x pitches up, y rolls, z yaws left. Growlithe faces +y.
TURNS = {
    "body": ((-6, 0, 8), (0, 0, -4)),
    "torso": ((-10, 0, 12), (-8, 0, -6)),
    "upper_torso": ((-10, 0, 8), (-12, 0, -4)),
    "neck": ((-8, 0, 0), (-20, 0, 0)),
    "head": ((-10, 0, -4), (-16, 0, 4)),
    "tail": ((10, 0, 18), (-20, 0, -25)),
    "tail2": ((8, 0, 14), (-16, 0, -20)),
}
# Gather behind the paws, then drive the chest through the target.
MOVES = {"body": ((0, -0.1, 0.08), (0, -0.13, 0.04))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_front_left", ["leg_front_left", "leg_front_left2"], STAY, True),
    ("foot_front_right", ["leg_front_right", "leg_front_right2"], STAY, True),
    ("foot_back_left", ["leg_back_left", "leg_back_left2", "leg_back_left3"], STAY, True),
    ("foot_back_right", ["leg_back_right", "leg_back_right2", "leg_back_right3"], STAY, True),
]
VIEWS = {
    "side": ((3.8, 1.2, 1.7), (0, 0.1, 0.65)),
    "behind": ((-1.9, -3.1, 2.4), (0, 0.1, 0.65)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0058_growlithe", "idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
