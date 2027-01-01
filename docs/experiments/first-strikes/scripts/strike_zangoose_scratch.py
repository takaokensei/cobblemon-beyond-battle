"""Zangoose uses Scratch: it coils low, raises its right claw, then rakes forward and down.

    python tools/blender/strike_zangoose_scratch.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.2
# Bone turns are in model space: x pitches up, y rolls, z yaws left. Zangoose faces +y.
TURNS = {
    "torso": ((-7, 0, -12), (7, 0, 14)),
    "torso2": ((-3, 0, -5), (5, 0, 9)),
    "head": ((-3, 0, 12), (5, 0, -16)),
    "tail": ((-16, 0, 14), (-12, 0, -20)),
    "tail2": ((-14, 0, 12), (-8, 0, -14)),
    "tail3": ((-10, 0, 8), (-6, 0, -10)),
    "arm_right": ((12, 0, 18), (-10, 0, -18)),
    "claws_right": ((0, 0, -18), (0, 0, 24)),
    "arm_left": ((-4, 0, -8), (6, 0, 8)),
}
# Whole body loads back before the swipe carries the chest forward.
MOVES = {"body": ((0, -0.22, 0.10), (0, 0.56, -0.04))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["leg_left", "leg_left2"], STAY, True),
    ("foot_right", ["leg_right", "leg_right2"], STAY, True),
    ("hand_right", ["arm_right", "arm_right2"], ((0.06, -0.26, 0.72), (0.12, 0.88, -0.52)), False),
]
VIEWS = {
    "side": ((5.2, 1.0, 2.3), (0, 0.1, 0.95)),
    "behind": ((-2.6, -4.8, 3.0), (0, 0.1, 0.95)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0335_zangoose", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
