"""Nidoking lowers its horn, stamps, then drives its whole body upward into Horn Attack.

    python tools/blender/strike_nidoking_hornattack.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.49
# Bone turns are in model space: x pitches up, y rolls, z yaws left. Nidoking faces +y.
TURNS = {
    "torso": ((14, 0, -25), (-30, 0, 42)),
    "upper_torso": ((15, 0, -20), (-34, 0, 30)),
    "neck": ((-32, 0, 0), (58, 0, 0)),
    "head": ((-20, 0, 0), (44, 0, 0)),
    "jaw": ((0, 0, 0), (-12, 0, 0)),
    "horn": ((-8, 0, 0), (22, 0, 0)),
    "tail": ((-20, 0, 0), (10, 0, 0)),
    "tail2": ((-16, 0, 0), (8, 0, 0)),
    "tail3": ((-12, 0, 0), (6, 0, 0)),
    "arm_left1": ((-5, 0, -12), (8, 0, 12)),
    "arm_right1": ((-5, 0, 12), (8, 0, -12)),
}
# Hips draw back into the stamp, then surge forward and upward behind the horn.
MOVES = {"body": ((0, -0.30, 0.10), (0, 0.38, 0.18))}
REACHES = []
VIEWS = {
    "side": ((5.7, 2.1, 2.7), (0, 0.15, 0.85)),
    "behind": ((-3.3, -4.8, 3.75), (0, 0.15, 0.8)),
    "above": ((4.5, -3.0, 7.8), (0, 0.1, 0.65)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0034_nidoking", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
