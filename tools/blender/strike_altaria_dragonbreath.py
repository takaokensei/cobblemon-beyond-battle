"""Altaria fluffs its wings, lifts its neck, then breathes Dragon Breath toward the target.

    python tools/blender/strike_altaria_dragonbreath.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.5
# Bone turns in model space: x pitches up, y rolls, z yaws left. Altaria faces +y.
TURNS = {
    "torso": ((12, 0, -18), (-24, 0, 30)),
    "neck": ((-24, 0, 0), (42, 0, 0)),
    "head": ((-18, 0, 0), (30, 0, 0)),
    "jaw": ((0, 0, 0), (20, 0, 0)),
    "wings": ((-8, 0, 0), (12, 0, 0)),
    "arm_left": ((-4, -10, -8), (8, 38, 14)),
    "elbow_left": ((-2, -8, -4), (4, 26, 8)),
    "arm_right": ((-4, 10, 8), (8, -38, -14)),
    "elbow_right": ((-2, 8, 4), (4, -26, -8)),
    "tail": ((0, 0, 12), (0, 0, -18)),
    "tail_left": ((0, 0, 8), (0, 0, -12)),
    "tail_right": ((0, 0, -8), (0, 0, 12)),
}
# Hips draw back on the inhale, then carry the chest forward through the exhale.
MOVES = {"body": ((0, -0.22, 0.04), (0, 0.30, 0.10))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_left", ["legs", "leg_left"], STAY, True),
    ("foot_right", ["legs", "leg_right"], STAY, True),
]
VIEWS = {
    "side": ((4.6, 1.4, 2.2), (0, 0.1, 0.65)),
    "behind": ((-3.4, -4.2, 2.8), (0, 0.1, 0.65)),
    "above": ((3.8, -2.8, 5.6), (0, 0.1, 0.65)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0334_altaria", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
