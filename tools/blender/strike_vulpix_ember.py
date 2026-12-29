"""Vulpix coils its small body, then sneezes Ember with its six tails fanned wide.

    python tools/blender/strike_vulpix_ember.py [folder for preview pictures]
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from charge_rig import strike
from pokemon import Pokemon

JAR = Path(__file__).resolve().parents[2] / "local/cobblemon.jar"
IMPACT = 1.75
# Model space: x pitches up, y rolls, z yaws left. Vulpix faces +y.
TURNS = {
    "torso": ((12, 0, -18), (-18, 0, 30)),
    "chest": ((-8, 0, 0), (12, 0, 0)),
    "neck": ((-6, 0, 0), (14, 0, 0)),
    "head_rotation": ((-12, 0, -6), (20, 0, 8)),
    "ear_left_rotation": ((-10, 0, -8), (16, 0, -14)),
    "ear_right_rotation": ((-10, 0, 8), (16, 0, 14)),
    "tail_left1": ((-10, 0, 8), (12, 0, 26)),
    "tail_left1_2": ((-4, 0, 4), (8, 0, 14)),
    "tail_left2_rotation": ((-6, 0, 14), (10, 0, 30)),
    "tail_left2_2": ((-4, 0, 3), (8, 0, 12)),
    "tail_left3_rotation": ((-6, 0, 8), (10, 0, 24)),
    "tail_left3_2": ((-4, 0, 3), (8, 0, 12)),
    "tail_right1": ((-10, 0, -8), (12, 0, -26)),
    "tail_right1_2": ((-4, 0, -4), (8, 0, -14)),
    "tail_right2_rotation": ((-6, 0, -14), (10, 0, -30)),
    "tail_right2_2": ((-4, 0, -3), (8, 0, -12)),
    "tail_right3_rotation": ((-6, 0, -8), (10, 0, -24)),
    "tail_right3_2": ((-4, 0, -3), (8, 0, -12)),
}
# Coil back, then snap the whole body forward.
MOVES = {"body": ((0, -0.16, -0.04), (0, 0.14, -0.06))}
STAY = ((0, 0, 0), (0, 0, 0))
REACHES = [
    ("foot_front_left", ["leg_front_left", "leg_front_left2"], STAY, True),
    ("foot_front_right", ["leg_front_right", "leg_front_right2"], STAY, True),
    ("foot_back_left", ["leg_back_left", "leg_back_left2"], STAY, True),
    ("foot_back_right", ["leg_back_right", "leg_back_right2"], STAY, True),
]
VIEWS = {
    "side": ((3.8, 1.2, 1.7), (0, 0.1, 0.55)),
    "behind": ((-1.9, -3.1, 2.4), (0, 0.1, 0.55)),
}

if __name__ == "__main__":
    strike(__file__, lambda: Pokemon(JAR, "0037_vulpix", "ground_idle"), IMPACT,
           TURNS, MOVES, REACHES, views=VIEWS, out=(sys.argv[1:] or [None])[0])
