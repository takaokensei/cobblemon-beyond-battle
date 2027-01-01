"""Froslass hides behind one sleeve, then blows Icy Wind from an open hand.

    python tools/blender/strike_froslass_icywind.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.85
# Turns are in model space: x pitches up, y rolls, z yaws left. Froslass faces +y.
TURNS = {
    "torso": ((-16, 0, -14), (16, 0, 8)),
    "torso2": ((12, 0, 8), (-10, 0, -5)),
    "torso3": ((-8, 0, -8), (14, 0, 10)),
    "neck": ((-8, 0, 0), (8, 0, 0)),
    "head": ((-12, 0, -6), (16, 0, 8)),
    "arm_left": ((-10, 0, 36), (-4, 0, -12)),
    "arm_left2": ((-12, 0, 24), (4, 0, -10)),
    "arm_left3": ((-8, 0, 12), (0, 0, -4)),
    "arm_right": ((-10, 0, -36), (-18, 0, 24)),
    "arm_right2": ((-12, 0, -24), (-16, 0, 18)),
    "arm_right3": ((-8, 0, -12), (-10, 0, 12)),
    "skirt": ((0, 0, -8), (0, 0, 12)),
    "skirt_back": ((0, 0, 5), (0, 0, -8)),
    "skirt_front": ((0, 0, -4), (0, 0, 6)),
}
# A small retreat, then a floating push into the gust.
MOVES = {"torso": ((0, -0.12, -0.04), (0, 0.18, 0.05))}
# The left hand stays near the face as a sleeve cover; the right hand opens into the wind.
REACHES = [
    ("finger2_left", ["arm_left", "arm_left2", "arm_left3", "fingers_left", "finger2_left"],
     ((0.2, 0.12, 0.0), (-0.25, 0.0, 0.0)), False),
    ("finger2_right", ["arm_right", "arm_right2", "arm_right3", "fingers_right", "finger2_right"],
     ((-0.15, 0.1, 0.0), (-0.2, 0.95, 0.45)), False),
]
VIEWS = {
    "side": ((3.8, 1.2, 1.7), (0, 0.1, 0.75)),
    "behind": ((-1.9, -3.1, 2.4), (0, 0.1, 0.75)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0478_froslass", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
